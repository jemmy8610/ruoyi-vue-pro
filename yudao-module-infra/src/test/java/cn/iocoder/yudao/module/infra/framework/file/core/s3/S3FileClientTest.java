package cn.iocoder.yudao.module.infra.framework.file.core.s3;

import cn.hutool.core.io.resource.ResourceUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.util.http.HttpUtils;
import cn.iocoder.yudao.framework.common.util.validation.ValidationUtils;
import cn.iocoder.yudao.module.infra.framework.file.core.client.s3.S3FileClient;
import cn.iocoder.yudao.module.infra.framework.file.core.client.s3.S3FileClientConfig;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SuppressWarnings("resource")
public class S3FileClientTest {

    @Test
    public void testPresignGetUrl_publicAccess_encodeUrlPath() {
        // 準備引數
        S3FileClientConfig config = new S3FileClientConfig();
        config.setDomain("https://static.iocoder.cn");
        config.setEnablePublicAccess(true);
        S3FileClient client = new S3FileClient(0L, config);

        // 呼叫
        String result = client.presignGetUrl("avatar/中文 100%+檔案.jpg", 300);

        // 斷言
        assertEquals("https://static.iocoder.cn/avatar/%E4%B8%AD%E6%96%87%20100%25+%E6%96%87%E4%BB%B6.jpg", result);
    }

    @Test
    public void testPresignGetUrl_publicAccess_decodeDomainUrl() {
        // 準備引數
        S3FileClientConfig config = new S3FileClientConfig();
        config.setDomain("https://static.iocoder.cn");
        config.setEnablePublicAccess(true);
        S3FileClient client = new S3FileClient(0L, config);

        // 呼叫
        String result = client.presignGetUrl("https://static.iocoder.cn/avatar/%E4%B8%AD%E6%96%87%20100%25+%E6%96%87%E4%BB%B6.jpg?token=1", 300);

        // 斷言
        assertEquals("https://static.iocoder.cn/avatar/%E4%B8%AD%E6%96%87%20100%25+%E6%96%87%E4%BB%B6.jpg", result);
    }

    @Test
    public void testPresignGetUrl_privateAccess_rawPath() {
        // 準備引數
        S3FileClientConfig config = new S3FileClientConfig();
        config.setAccessKey("admin");
        config.setAccessSecret("password");
        config.setBucket("yudao");
        config.setDomain("http://127.0.0.1:9000/yudao");
        config.setEndpoint("http://127.0.0.1:9000");
        config.setEnablePathStyleAccess(true);
        config.setEnablePublicAccess(false);
        S3FileClient client = new S3FileClient(0L, config);
        client.init();

        // 呼叫
        String result = client.presignGetUrl("avatar/中文 100%+檔案.jpg", 300);

        // 斷言
        assertTrue(result.contains("/yudao/avatar/%E4%B8%AD%E6%96%87%20100%25"));
        assertTrue(result.contains("%E6%96%87%E4%BB%B6.jpg"));
        assertFalse(result.contains("%25E4%25B8%25AD"));
        assertFalse(result.contains("response-content-disposition"));
    }

    @Test
    public void testPresignUrl_privateAccess_scriptableAttachment() {
        // 準備引數
        S3FileClientConfig config = new S3FileClientConfig();
        config.setAccessKey("admin");
        config.setAccessSecret("password");
        config.setBucket("yudao");
        config.setDomain("http://127.0.0.1:9000/yudao");
        config.setEndpoint("http://127.0.0.1:9000");
        config.setEnablePathStyleAccess(true);
        config.setEnablePublicAccess(false);
        S3FileClient client = new S3FileClient(0L, config);
        client.init();

        // 呼叫：新上傳的 SVG、已儲存的歷史簽名 URL 重新簽名
        String result = client.presignGetUrl("avatar/圖示.svg", 300);
        String historyResult = client.presignGetUrl(
                "http://127.0.0.1:9000/yudao/avatar/%E5%9B%BE%E6%A0%87.svg?X-Amz-Signature=old", 300);
        String putResult = client.presignPutUrl("avatar/圖示.svg");

        // 斷言：GET 簽名要求按附件下載；PUT 簽名不額外約束請求頭，相容前端直傳
        assertTrue(result.contains("/yudao/avatar/%E5%9B%BE%E6%A0%87.svg"));
        assertTrue(result.contains("response-content-disposition=attachment"));
        assertTrue(historyResult.contains("/yudao/avatar/%E5%9B%BE%E6%A0%87.svg"));
        assertTrue(historyResult.contains("response-content-disposition=attachment"));
        assertFalse(historyResult.contains("X-Amz-Signature=old"));
        assertFalse(StrUtil.containsIgnoreCase(putResult, "content-disposition"));
    }

    @Test
    public void testPresignGetUrl_privateAccess_customDomainSignedUrl() {
        // 準備引數：阿里雲 OSS 配置自定義域名，預簽名地址使用服務商的域名
        S3FileClientConfig config = new S3FileClientConfig();
        config.setAccessKey("access-key");
        config.setAccessSecret("access-secret");
        config.setBucket("test-bucket");
        config.setDomain("https://custom.example.com");
        config.setEndpoint("oss-cn-beijing.aliyuncs.com");
        config.setEnablePathStyleAccess(false);
        config.setEnablePublicAccess(false);
        S3FileClient client = new S3FileClient(0L, config);
        client.init();
        // 上傳時返回的預簽名地址（庫裡儲存的地址）
        String uploaded = client.presignGetUrl("ai1/ppt/中文 100%+幻燈片.png", 300);
        String uploadedSvg = client.presignGetUrl("ai1/ppt/圖示.svg", 300);

        // 呼叫：已簽發的預簽名地址再次簽名（帶上 fragment）
        String result = client.presignGetUrl(uploaded + "#page", null);
        String svgResult = client.presignGetUrl(uploadedSvg, null);

        // 斷言：物件名不變，不會把整個服務商地址當作物件名
        assertTrue(uploaded.startsWith("https://test-bucket.oss-cn-beijing.aliyuncs.com/ai1/ppt/%E4%B8%AD%E6%96%87%20100%25"), uploaded);
        assertEquals(HttpUtils.removeUrlPathQueryAndFragment(uploaded), HttpUtils.removeUrlPathQueryAndFragment(result));
        assertEquals(1, StrUtil.count(result, "X-Amz-Signature="));
        assertFalse(result.contains("#page"));
        // 斷言：SVG 重新簽名後仍按附件下載，簽名引數不重複
        assertTrue(svgResult.startsWith("https://test-bucket.oss-cn-beijing.aliyuncs.com/ai1/ppt/%E5%9B%BE%E6%A0%87.svg?"), svgResult);
        assertEquals(1, StrUtil.count(svgResult, "response-content-disposition=attachment"));
        assertEquals(1, StrUtil.count(svgResult, "X-Amz-Signature="));
    }

    @Test
    public void testUpload_scriptableContentDisposition() {
        // 準備引數
        S3FileClientConfig config = new S3FileClientConfig();
        config.setAccessKey("admin");
        config.setAccessSecret("password");
        config.setBucket("yudao");
        config.setDomain("http://127.0.0.1:9000/yudao");
        config.setEndpoint("http://127.0.0.1:9000");
        config.setEnablePathStyleAccess(true);
        config.setEnablePublicAccess(true);
        S3FileClient client = new S3FileClient(0L, config);
        client.init();
        // mock S3 客戶端
        S3Client s3Client = mock(S3Client.class);
        ReflectUtil.setFieldValue(client, "client", s3Client);

        // 呼叫
        client.upload(new byte[]{1}, "avatar/圖示.svg", "image/svg+xml");
        client.upload(new byte[]{1}, "avatar/頁面.html", "text/html");
        client.upload(new byte[]{1}, "avatar/頭像.jpg", "image/jpeg");

        // 斷言：可攜帶指令碼的物件按附件下載，普通圖片不設定
        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client, times(3)).putObject(requestCaptor.capture(), any(RequestBody.class));
        assertEquals("image/svg+xml", requestCaptor.getAllValues().get(0).contentType());
        assertEquals("attachment", requestCaptor.getAllValues().get(0).contentDisposition());
        assertEquals("attachment", requestCaptor.getAllValues().get(1).contentDisposition());
        assertEquals("image/jpeg", requestCaptor.getAllValues().get(2).contentType());
        assertNull(requestCaptor.getAllValues().get(2).contentDisposition());
    }

    @Test
    public void testPresignPutUrl_aliyunUsesEndpointInsteadOfCustomDomain() {
        S3FileClientConfig config = new S3FileClientConfig();
        config.setAccessKey("access-key");
        config.setAccessSecret("access-secret");
        config.setBucket("test-bucket");
        config.setDomain("https://custom.example.com");
        config.setEndpoint("oss-cn-beijing.aliyuncs.com");
        config.setEnablePathStyleAccess(false);
        config.setEnablePublicAccess(false);
        S3FileClient client = new S3FileClient(0L, config);
        client.init();

        String result = client.presignPutUrl("avatar.jpg");

        assertTrue(result.startsWith("https://test-bucket.oss-cn-beijing.aliyuncs.com/"));
    }

    @Test
    public void testPresignPutUrl_qiniuUsesEndpointInsteadOfCustomDomain() {
        S3FileClientConfig config = new S3FileClientConfig();
        config.setAccessKey("access-key");
        config.setAccessSecret("access-secret");
        config.setBucket("test-bucket");
        config.setDomain("https://custom.example.com");
        config.setEndpoint("s3-cn-south-1.qiniucs.com");
        config.setEnablePathStyleAccess(false);
        config.setEnablePublicAccess(false);
        S3FileClient client = new S3FileClient(0L, config);
        client.init();

        String result = client.presignPutUrl("avatar.jpg");

        assertTrue(result.startsWith("https://test-bucket.s3-cn-south-1.qiniucs.com/"));
    }

    @Test
    @Disabled // MinIO，如果要整合測試，可以註解本行
    public void testMinIO() throws Exception {
        S3FileClientConfig config = new S3FileClientConfig();
        // 配置成你自己的
        config.setAccessKey("admin");
        config.setAccessSecret("password");
        config.setBucket("yudaoyuanma");
        config.setDomain(null);
        // 預設 9000 endpoint
        config.setEndpoint("http://127.0.0.1:9000");

        // 執行上傳
        testExecuteUpload(config);
    }

    @Test
    @Disabled // 阿里雲 OSS，如果要整合測試，可以註解本行
    public void testAliyun() throws Exception {
        S3FileClientConfig config = new S3FileClientConfig();
        // 配置成你自己的
        config.setAccessKey(System.getenv("ALIYUN_ACCESS_KEY"));
        config.setAccessSecret(System.getenv("ALIYUN_SECRET_KEY"));
        config.setBucket("yunai-aoteman");
        config.setDomain(null); // 如果有自定義域名，則可以設定。http://ali-oss.iocoder.cn
        // 預設北京的 endpoint
        config.setEndpoint("oss-cn-beijing.aliyuncs.com");

        // 執行上傳
        testExecuteUpload(config);
    }

    @Test
    @Disabled // 騰訊雲 COS，如果要整合測試，可以註解本行
    public void testQCloud() throws Exception {
        S3FileClientConfig config = new S3FileClientConfig();
        // 配置成你自己的
        config.setAccessKey(System.getenv("QCLOUD_ACCESS_KEY"));
        config.setAccessSecret(System.getenv("QCLOUD_SECRET_KEY"));
        config.setBucket("aoteman-1255880240");
        config.setDomain(null); // 如果有自定義域名，則可以設定。http://tengxun-oss.iocoder.cn
        // 預設上海的 endpoint
        config.setEndpoint("cos.ap-shanghai.myqcloud.com");

        // 執行上傳
        testExecuteUpload(config);
    }

    @Test
    @Disabled // 七牛雲端儲存，如果要整合測試，可以註解本行
    public void testQiniu() throws Exception {
        S3FileClientConfig config = new S3FileClientConfig();
        // 配置成你自己的
//        config.setAccessKey(System.getenv("QINIU_ACCESS_KEY"));
//        config.setAccessSecret(System.getenv("QINIU_SECRET_KEY"));
        config.setAccessKey("b7yvuhBSAGjmtPhMFcn9iMOxUOY_I06cA_p0ZUx8");
        config.setAccessSecret("kXM1l5ia1RvSX3QaOEcwI3RLz3Y2rmNszWonKZtP");
        config.setBucket("ruoyi-vue-pro");
        config.setDomain("http://test.yudao.iocoder.cn"); // 如果有自定義域名，則可以設定。http://static.yudao.iocoder.cn
        config.setEnablePathStyleAccess(false);
        // 預設上海的 endpoint
        config.setEndpoint("s3-cn-south-1.qiniucs.com");

        // 執行上傳
        testExecuteUpload(config);
    }

    @Test
    @Disabled // 七牛雲端儲存（讀私有桶），如果要整合測試，可以註解本行
    public void testQiniu_privateGet() {
        S3FileClientConfig config = new S3FileClientConfig();
        // 配置成你自己的
//        config.setAccessKey(System.getenv("QINIU_ACCESS_KEY"));
//        config.setAccessSecret(System.getenv("QINIU_SECRET_KEY"));
        config.setAccessKey("b7yvuhBSAGjmtPhMFcn9iMOxUOY_I06cA_p0ZUx8");
        config.setAccessSecret("kXM1l5ia1RvSX3QaOEcwI3RLz3Y2rmNszWonKZtP");
        config.setBucket("ruoyi-vue-pro-private");
        config.setDomain("http://t151glocd.hn-bkt.clouddn.com"); // 如果有自定義域名，則可以設定。http://static.yudao.iocoder.cn
        config.setEnablePathStyleAccess(false);
        // 預設上海的 endpoint
        config.setEndpoint("s3-cn-south-1.qiniucs.com");

        // 驗證配置
        ValidationUtils.validate(Validation.buildDefaultValidatorFactory().getValidator(), config);
        // 建立 Client
        S3FileClient client = new S3FileClient(0L, config);
        client.init();
        // 執行生成 URL 簽名
        String path = "output.png";
        String presignedUrl = client.presignGetUrl(path, 300);
        System.out.println(presignedUrl);
    }

    @Test
    @Disabled // 華為雲端儲存，如果要整合測試，可以註解本行
    public void testHuaweiCloud() throws Exception {
        S3FileClientConfig config = new S3FileClientConfig();
        // 配置成你自己的
//        config.setAccessKey(System.getenv("HUAWEI_CLOUD_ACCESS_KEY"));
//        config.setAccessSecret(System.getenv("HUAWEI_CLOUD_SECRET_KEY"));
        config.setBucket("yudao");
        config.setDomain(null); // 如果有自定義域名，則可以設定。
        // 預設上海的 endpoint
        config.setEndpoint("obs.cn-east-3.myhuaweicloud.com");

        // 執行上傳
        testExecuteUpload(config);
    }

    private void testExecuteUpload(S3FileClientConfig config) {
        // 驗證配置
        ValidationUtils.validate(Validation.buildDefaultValidatorFactory().getValidator(), config);
        // 建立 Client
        S3FileClient client = new S3FileClient(0L, config);
        client.init();
        // 上傳檔案
        String path = IdUtil.fastSimpleUUID() + ".jpg";
        byte[] content = ResourceUtil.readBytes("file/erweima.jpg");
        String fullPath = client.upload(content, path, "image/jpeg");
        System.out.println("訪問地址：" + fullPath);
        // 讀取檔案
        if (true) {
            byte[] bytes = client.getContent(path);
            System.out.println("檔案內容：" + bytes.length);
        }
        // 刪除檔案
        if (false) {
            client.delete(path);
        }
    }

}
