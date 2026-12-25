package cn.iocoder.yudao.module.infra.framework.file.core.client.s3;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClientConfig;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/**
 * S3 檔案客戶端的配置類
 *
 * @author 芋道原始碼
 */
@Data
public class S3FileClientConfig implements FileClientConfig {

    public static final String ENDPOINT_QINIU = "qiniucs.com";
    public static final String ENDPOINT_ALIYUN = "aliyuncs.com";
    public static final String ENDPOINT_TENCENT = "myqcloud.com";
    public static final String ENDPOINT_VOLCES = "volces.com"; // 火山雲（位元組）

    /**
     * 節點地址
     * 1. MinIO：https://www.iocoder.cn/Spring-Boot/MinIO 。例如說，http://127.0.0.1:9000
     * 2. 阿里雲：https://help.aliyun.com/document_detail/31837.html
     * 3. 騰訊雲：https://cloud.tencent.com/document/product/436/6224
     * 4. 七牛雲：https://developer.qiniu.com/kodo/4088/s3-access-domainname
     * 5. 華為雲：https://console.huaweicloud.com/apiexplorer/#/endpoint/OBS
     * 6. 火山雲：https://www.volcengine.com/docs/6349/107356
     * 7. RustFS：https://docs.rustfs.com/en/administration/protocols/s3/ 。例如說，http://127.0.0.1:9000（S3 API 埠，不是 9001 控制台埠）
     */
    @NotNull(message = "endpoint 不能為空")
    private String endpoint;
    /**
     * 自定義域名
     * 1. MinIO：透過 Nginx 配置
     * 2. 阿里雲：https://help.aliyun.com/document_detail/31836.html
     * 3. 騰訊雲：https://cloud.tencent.com/document/product/436/11142
     * 4. 七牛雲：https://developer.qiniu.com/kodo/8556/set-the-custom-source-domain-name
     * 5. 華為雲：https://support.huaweicloud.com/usermanual-obs/obs_03_0032.html
     * 6. 火山雲：https://www.volcengine.com/docs/6349/128983
     * 7. RustFS：不填寫時為 endpoint/bucket；PathStyle 訪問時需帶上 /bucket，例如說 http://127.0.0.1:9000/ruoyi-vue-pro，且需前端可存取
     */
    @URL(message = "domain 必須是 URL 格式")
    private String domain;
    /**
     * 儲存 Bucket
     */
    @NotNull(message = "bucket 不能為空")
    private String bucket;

    /**
     * 訪問 Key
     * 1. MinIO：https://www.iocoder.cn/Spring-Boot/MinIO
     * 2. 阿里雲：https://ram.console.aliyun.com/manage/ak
     * 3. 騰訊雲：https://console.cloud.tencent.com/cam/capi
     * 4. 七牛雲：https://portal.qiniu.com/user/key
     * 5. 華為雲：https://support.huaweicloud.com/qs-obs/obs_qs_0005.html
     * 6. 火山雲：https://console.volcengine.com/iam/keymanage/
     * 7. RustFS：https://docs.rustfs.com/en/installation/container/docker/ 。例如說，啟動時配置的 RUSTFS_ACCESS_KEY
     */
    @NotNull(message = "accessKey 不能為空")
    private String accessKey;
    /**
     * 訪問 Secret
     */
    @NotNull(message = "accessSecret 不能為空")
    private String accessSecret;

    /**
     * 是否啟用 PathStyle 訪問
     *
     * MinIO、RustFS：建議 true。其中，RustFS 預設使用 PathStyle，虛擬主機風格需服務端額外配置 RUSTFS_SERVER_DOMAINS
     */
    @NotNull(message = "enablePathStyleAccess 不能為空")
    private Boolean enablePathStyleAccess;

    /**
     * 是否公開訪問
     *
     * true：公開訪問，所有人都可以訪問
     * false：私有訪問，只有配置的 accessKey 才可以訪問
     */
    @NotNull(message = "是否公開訪問不能為空")
    private Boolean enablePublicAccess;

    /**
     * 區域
     * 1. AWS S3：https://docs.aws.amazon.com/general/latest/gr/s3.html 例如說，us-east-1、us-west-2
     * 2. MinIO：可以填任意值，通常使用 us-east-1
     * 3. 阿里雲：不需要填寫，會自動識別
     * 4. 騰訊雲：不需要填寫，會自動識別
     * 5. 七牛雲：不需要填寫，會自動識別
     * 6. 華為雲：不需要填寫，會自動識別
     * 7. 火山雲：不需要填寫，會自動識別
     * 8. RustFS：需與服務端的 RUSTFS_REGION 一致，預設 us-east-1；不填寫時，也使用 us-east-1
     */
    private String region;

    @SuppressWarnings("RedundantIfStatement")
    @AssertTrue(message = "domain 不能為空")
    @JsonIgnore
    public boolean isDomainValid() {
        // 如果是七牛，必須帶有 domain
        if (StrUtil.contains(endpoint, ENDPOINT_QINIU) && StrUtil.isEmpty(domain)) {
            return false;
        }
        return true;
    }

}
