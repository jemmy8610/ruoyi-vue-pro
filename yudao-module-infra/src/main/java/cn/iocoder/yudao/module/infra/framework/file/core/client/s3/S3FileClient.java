package cn.iocoder.yudao.module.infra.framework.file.core.client.s3;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.iocoder.yudao.framework.common.util.http.HttpUtils;
import cn.iocoder.yudao.module.infra.framework.file.core.client.AbstractFileClient;
import cn.iocoder.yudao.module.infra.framework.file.core.utils.FileTypeUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URL;
import java.time.Duration;

/**
 * 基於 S3 協議的檔案客戶端，實現 MinIO、RustFS、阿里雲、騰訊雲、七牛雲、華為雲等雲服務
 *
 * @author 芋道原始碼
 */
public class S3FileClient extends AbstractFileClient<S3FileClientConfig> {

    private static final Duration EXPIRATION_DEFAULT = Duration.ofHours(24);

    private static final String CONTENT_DISPOSITION_ATTACHMENT = "attachment";

    private S3Client client;
    private S3Presigner presigner;
    /**
     * 預簽名 URL 的 Domain，例如 https://bucket.oss-cn-beijing.aliyuncs.com
     *
     * 為什麼需要：阿里雲 OSS、七牛雲配置自定義域名後，domain 是自定義域名，但 presigner 只能用服務商的 endpoint 簽名，
     * 所以私有訪問返回的預簽名 URL 是服務商的域名，與 domain 不同。業務把這個 URL 入庫後，再呼叫 {@link #presignGetUrl(String, Integer)}
     * 重新簽名時，要靠它識別出 URL 並還原物件名；否則會把整個 URL 當作物件名，簽出一個不存在的檔案
     *
     * 怎麼得到：建立 presigner 時，對任意物件名本地簽名一次（不訪問儲存），去掉物件名、簽名引數，剩下的就是 Domain。
     * 這樣與 SDK 實際生成的 URL 完全一致，不用自己按虛擬主機、路徑風格拼接
     */
    private String presignDomain;

    public S3FileClient(Long id, S3FileClientConfig config) {
        super(id, config);
    }

    @Override
    protected void doInit() {
        // 補全 domain
        if (StrUtil.isEmpty(config.getDomain())) {
            config.setDomain(buildDomain());
        }
        // 初始化 S3 客戶端
        // 優先順序：配置的 region > 從 endpoint 解析的 region > 預設值 us-east-1
        String regionStr = resolveRegion();
        Region region = Region.of(regionStr);
        AwsCredentialsProvider credentialsProvider = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(config.getAccessKey(), config.getAccessSecret()));
        URI endpoint = URI.create(buildEndpoint());
        URI presignerEndpoint = URI.create(buildPresignerEndpoint());
        S3Configuration serviceConfiguration = S3Configuration.builder() // Path-style 訪問
                .pathStyleAccessEnabled(Boolean.TRUE.equals(config.getEnablePathStyleAccess()))
                .chunkedEncodingEnabled(false) // 禁用分塊編碼，參見 https://t.zsxq.com/kBy57
                .build();
        client = S3Client.builder()
                .credentialsProvider(credentialsProvider)
                .region(region)
                .endpointOverride(endpoint)
                .serviceConfiguration(serviceConfiguration)
                .build();
        presigner = S3Presigner.builder()
                .credentialsProvider(credentialsProvider)
                .region(region)
                .endpointOverride(presignerEndpoint)
                .serviceConfiguration(serviceConfiguration)
                .build();
        String signedUrl = presigner.presignGetObject(GetObjectPresignRequest.builder()
                        .signatureDuration(EXPIRATION_DEFAULT)
                        .getObjectRequest(b -> b.bucket(config.getBucket()).key("presign-domain")).build())
                .url().toString();
        presignDomain = StrUtil.removeSuffix(HttpUtils.removeUrlPathQueryAndFragment(signedUrl), "/presign-domain");
    }

    @Override
    public String upload(byte[] content, String path, String type) {
        // 構造 PutObjectRequest
        PutObjectRequest putRequest = buildPutObjectRequest(path, type, content.length);
        // 上傳檔案
        client.putObject(putRequest, RequestBody.fromBytes(content));
        // 拼接返回路徑
        return presignGetUrl(path, null);
    }

    @Override
    public String upload(InputStream content, long size, String path, String type) {
        // 已關閉分塊編碼，SDK 會先讀取請求體計算簽名或驗證和、再重新讀取傳送，而檔案流只能回退有限長度；
        // 因此先邊讀邊寫到本地臨時檔案，再按檔案上傳，不把整個檔案讀入記憶體
        File tempFile = FileUtil.createTempFile();
        try {
            FileUtil.writeFromStream(content, tempFile, false);
            // 構造 PutObjectRequest，以實際寫入的長度為準
            PutObjectRequest putRequest = buildPutObjectRequest(path, type, tempFile.length());
            // 上傳檔案
            client.putObject(putRequest, RequestBody.fromFile(tempFile));
        } finally {
            FileUtil.del(tempFile);
        }
        // 拼接返回路徑
        return presignGetUrl(path, null);
    }

    /**
     * 構建上傳請求
     *
     * byte[] 和流兩種上傳方式共用，保證可攜帶指令碼的檔案都按附件下載。
     */
    private PutObjectRequest buildPutObjectRequest(String path, String type, long contentLength) {
        return PutObjectRequest.builder()
                .bucket(config.getBucket())
                .key(path)
                .contentType(type)
                // SVG 等可攜帶指令碼的檔案：直鏈直接開啟時按附件下載；頁面中作為圖片引用時不受影響
                .contentDisposition(FileTypeUtils.isScriptable(type) ? CONTENT_DISPOSITION_ATTACHMENT : null)
                .contentLength(contentLength)
                .build();
    }

    @Override
    public void delete(String path) {
        DeleteObjectRequest deleteRequest = DeleteObjectRequest.builder()
                .bucket(config.getBucket())
                .key(path)
                .build();
        client.deleteObject(deleteRequest);
    }

    @Override
    public byte[] getContent(String path) {
        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(config.getBucket())
                .key(path)
                .build();
        // 讀取完成後關閉響應流，釋放 HTTP 連線
        try (ResponseInputStream<GetObjectResponse> input = client.getObject(getRequest)) {
            return IoUtil.readBytes(input, false);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public InputStream getStream(String path) {
        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(config.getBucket())
                .key(path)
                .build();
        // 返回 SDK 響應流，呼叫方關閉時釋放 HTTP 連線
        return client.getObject(getRequest);
    }

    @Override
    public String presignPutUrl(String path) {
        return presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(EXPIRATION_DEFAULT)
                .putObjectRequest(b -> b.bucket(config.getBucket()).key(path)).build())
                .url().toString();
    }

    @Override
    public String presignGetUrl(String url, Integer expirationSeconds) {
        // 1. 將 url 轉換為 path
        // 完整 URL（domain 開頭，或 presignDomain 開頭的已簽發預簽名 URL）會解碼還原為原始物件名；裸 path 約定已經是未編碼的物件名
        String urlDomain = null;
        if (StrUtil.startWith(url, config.getDomain() + "/")) {
            urlDomain = config.getDomain();
        } else if (StrUtil.startWith(url, presignDomain + "/")) {
            urlDomain = presignDomain;
        }
        String path = url;
        if (urlDomain != null) {
            path = StrUtil.removePrefix(url, urlDomain + "/");
            path = HttpUtils.removeUrlPathQueryAndFragment(path);
            path = HttpUtils.decodeUrlPath(path);
        }

        // 2.1 情況一：公開訪問：無需簽名
        // 考慮到老版本的相容，所以必須是 config.getEnablePublicAccess() 為 false 時，才進行簽名
        if (!BooleanUtil.isFalse(config.getEnablePublicAccess())) {
            return config.getDomain() + "/" + HttpUtils.encodeUrlPath(path);
        }

        // 2.2 情況二：私有訪問：生成 GET 預簽名 URL
        String finalPath = path;
        Duration expiration = expirationSeconds != null ? Duration.ofSeconds(expirationSeconds) : EXPIRATION_DEFAULT;
        // 新簽發的私有 URL：物件 key 副檔名為 SVG 等可攜帶指令碼的型別時，要求按附件下載
        // 注意：不覆蓋公開訪問、已簽發的 URL，以及副檔名與 Content-Type 不一致的直傳物件
        String contentDisposition = FileTypeUtils.isScriptable(FileTypeUtils.getMineType(finalPath))
                ? CONTENT_DISPOSITION_ATTACHMENT : null;
        URL signedUrl = presigner.presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(expiration)
                .getObjectRequest(b -> b.bucket(config.getBucket()).key(finalPath)
                        .responseContentDisposition(contentDisposition)).build())
                .url();
        return signedUrl.toString();
    }

    /**
     * 基於 bucket + endpoint 構建訪問的 Domain 地址
     *
     * @return Domain 地址
     */
    private String buildDomain() {
        // 如果已經是 http 或者 https，則不進行拼接.主要適配 MinIO、RustFS
        if (HttpUtil.isHttp(config.getEndpoint()) || HttpUtil.isHttps(config.getEndpoint())) {
            return StrUtil.format("{}/{}", config.getEndpoint(), config.getBucket());
        }
        // 阿里雲、騰訊雲、華為雲都適合。七牛雲比較特殊，必須有自定義域名
        return StrUtil.format("https://{}.{}", config.getBucket(), config.getEndpoint());
    }

    /**
     * 節點地址補全協議頭
     *
     * @return 節點地址
     */
    private String buildEndpoint() {
        // 如果已經是 http 或者 https，則不進行拼接
        if (HttpUtil.isHttp(config.getEndpoint()) || HttpUtil.isHttps(config.getEndpoint())) {
            return config.getEndpoint();
        }
        return StrUtil.format("https://{}", config.getEndpoint());
    }

    /**
     * presigner 節點地址
     *
     * @return 節點地址
     */
    private String buildPresignerEndpoint() {
        // 阿里雲 OSS、七牛雲的自定義域名僅用於檔案訪問，不能作為 S3 簽名節點。
        // Presigner 必須使用服務商提供的 endpoint，否則生成的簽名無法用於直傳。
        if (StrUtil.contains(config.getEndpoint(), S3FileClientConfig.ENDPOINT_ALIYUN)
                || StrUtil.contains(config.getEndpoint(), S3FileClientConfig.ENDPOINT_QINIU)) {
            return buildEndpoint();
        }
        // 補全 domain
        if (StrUtil.isEmpty(config.getDomain())) {
            config.setDomain(buildDomain());
        }

        if (Boolean.TRUE.equals(config.getEnablePathStyleAccess())) {
            return StrUtil.removeSuffix(config.getDomain(), StrUtil.format("/{}", config.getBucket()));
        }
        return StrUtil.replace(config.getDomain(), StrUtil.format("://{}.", config.getBucket()), "://");
    }

    /**
     * 解析 AWS 區域
     * 優先順序：配置的 region > 從 endpoint 解析的 region > 預設值 us-east-1
     *
     * @return 區域字串
     */
    private String resolveRegion() {
        // 1. 如果配置了 region，直接使用
        if (StrUtil.isNotEmpty(config.getRegion())) {
            return config.getRegion();
        }

        // 2.1 嘗試從 endpoint 中解析 region
        String endpoint = config.getEndpoint();
        if (StrUtil.isEmpty(endpoint)) {
            return "us-east-1";
        }

        // 2.2 移除協議頭（http:// 或 https://）
        String host = endpoint;
        if (HttpUtil.isHttp(endpoint) || HttpUtil.isHttps(endpoint)) {
            try {
                host = URI.create(endpoint).getHost();
            } catch (Exception e) {
                // 解析失敗，使用預設值
                return "us-east-1";
            }
        }
        if (StrUtil.isEmpty(host)) {
            return "us-east-1";
        }

        // 3.1 AWS S3 格式：s3.us-west-2.amazonaws.com 或 s3.amazonaws.com
        if (host.contains("amazonaws.com")) {
            // 匹配 s3.{region}.amazonaws.com 格式
            if (host.startsWith("s3.") && host.contains(".amazonaws.com")) {
                String regionPart = host.substring(3, host.indexOf(".amazonaws.com"));
                if (StrUtil.isNotEmpty(regionPart) && !regionPart.equals("accelerate")) {
                    return regionPart;
                }
            }
            // s3.amazonaws.com 或 s3-accelerate.amazonaws.com 使用預設值
            return "us-east-1";
        }
        // 3.2 阿里雲 OSS 格式：oss-cn-beijing.aliyuncs.com
        if (host.contains(S3FileClientConfig.ENDPOINT_ALIYUN)) {
            // 匹配 oss-{region}.aliyuncs.com 格式
            if (host.startsWith("oss-") && host.contains("." + S3FileClientConfig.ENDPOINT_ALIYUN)) {
                String regionPart = host.substring(4, host.indexOf("." + S3FileClientConfig.ENDPOINT_ALIYUN));
                if (StrUtil.isNotEmpty(regionPart)) {
                    return regionPart;
                }
            }
        }
        // 3.3 騰訊雲 COS 格式：cos.ap-shanghai.myqcloud.com
        if (host.contains(S3FileClientConfig.ENDPOINT_TENCENT)) {
            // 匹配 cos.{region}.myqcloud.com 格式
            if (host.startsWith("cos.") && host.contains("." + S3FileClientConfig.ENDPOINT_TENCENT)) {
                String regionPart = host.substring(4, host.indexOf("." + S3FileClientConfig.ENDPOINT_TENCENT));
                if (StrUtil.isNotEmpty(regionPart)) {
                    return regionPart;
                }
            }
        }

        // 3.4 其他情況（MinIO、RustFS、七牛雲等）使用預設值
        return "us-east-1";
    }

}
