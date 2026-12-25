package cn.iocoder.yudao.module.infra.framework.file.core.local;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.resource.ResourceUtil;
import cn.hutool.core.util.IdUtil;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.infra.framework.file.core.client.local.LocalFileClient;
import cn.iocoder.yudao.module.infra.framework.file.core.client.local.LocalFileClientConfig;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomString;
import static org.junit.jupiter.api.Assertions.*;

public class LocalFileClientTest {

    @TempDir
    public File tempDir;

    @Test
    public void testUpload_success() {
        // 準備引數
        LocalFileClient client = createClient();
        byte[] content = "test".getBytes(StandardCharsets.UTF_8);
        String path = "avatar/test.txt";

        // 呼叫
        String url = client.upload(content, path, "text/plain");

        // 斷言
        assertEquals("http://127.0.0.1:48080/admin-api/infra/file/0/get/avatar/test.txt", url);
        assertArrayEquals(content, FileUtil.readBytes(new File(tempDir, path)));
        assertArrayEquals(content, client.getContent(path));

        // 刪除
        client.delete(path);
        assertFalse(FileUtil.exist(new File(tempDir, path)));
    }

    @Test
    public void testUpload_encodeUrlPath() {
        // 準備引數
        LocalFileClient client = createClient();
        byte[] content = "test".getBytes(StandardCharsets.UTF_8);
        String path = "avatar/中文 100%+檔案.txt";

        // 呼叫
        String url = client.upload(content, path, "text/plain");

        // 斷言
        assertEquals("http://127.0.0.1:48080/admin-api/infra/file/0/get/avatar/%E4%B8%AD%E6%96%87%20100%25+%E6%AA%94%E6%A1%88.txt", url);
        assertArrayEquals(content, FileUtil.readBytes(new File(tempDir, path)));
    }

    @Test
    public void testUpload_stream() throws Exception {
        // 準備引數：3MB 的檔案流
        LocalFileClient client = createClient();
        byte[] content = new byte[3 * 1024 * 1024];
        Arrays.fill(content, (byte) 'a');
        String path = "avatar/大檔案.txt";

        // 呼叫
        String url = client.upload(new ByteArrayInputStream(content), content.length, path, "text/plain");

        // 斷言：邊讀邊寫到目標檔案，開啟的檔案流讀取到完整內容
        assertEquals("http://127.0.0.1:48080/admin-api/infra/file/0/get/avatar/%E5%A4%A7%E6%AA%94%E6%A1%88.txt", url);
        assertArrayEquals(content, FileUtil.readBytes(new File(tempDir, path)));
        try (InputStream input = client.getStream(path)) {
            assertArrayEquals(content, input.readAllBytes());
        }
    }

    @Test
    public void testGetStream_notExists() {
        // 準備引數
        LocalFileClient client = createClient();

        // 呼叫，並斷言：檔案不存在時返回 null，沿用 404 規則；路徑越界仍拒絕
        assertNull(client.getStream("avatar/missing.txt"));
        assertThrows(ServiceException.class, () -> client.getStream("../test.txt"));
    }

    @Test
    public void testUpload_pathInvalid() {
        // 準備引數
        LocalFileClient client = createClient();
        byte[] content = "test".getBytes(StandardCharsets.UTF_8);

        // 呼叫，並斷言異常
        assertThrows(ServiceException.class, () -> client.upload(content, "../test.txt", "text/plain"));
        assertFalse(FileUtil.exist(new File(tempDir.getParentFile(), "test.txt")));
    }

    @Test
    @Disabled
    public void test() {
        // 建立客戶端
        LocalFileClientConfig config = new LocalFileClientConfig();
        config.setDomain("http://127.0.0.1:48080");
        config.setBasePath("/Users/yunai/file_test");
        LocalFileClient client = new LocalFileClient(0L, config);
        client.init();
        // 上傳檔案
        String path = IdUtil.fastSimpleUUID() + ".jpg";
        byte[] content = ResourceUtil.readBytes("file/erweima.jpg");
        String fullPath = client.upload(content, path, "image/jpeg");
        System.out.println("訪問地址：" + fullPath);
        client.delete(path);
    }

    @Test
    @Disabled
    public void testGetContent_notFound() {
        // 建立客戶端
        LocalFileClientConfig config = new LocalFileClientConfig();
        config.setDomain("http://127.0.0.1:48080");
        config.setBasePath("/Users/yunai/file_test");
        LocalFileClient client = new LocalFileClient(0L, config);
        client.init();
        // 上傳檔案
        byte[] content = client.getContent(randomString());
        System.out.println();
    }

    private LocalFileClient createClient() {
        LocalFileClientConfig config = new LocalFileClientConfig();
        config.setDomain("http://127.0.0.1:48080");
        config.setBasePath(tempDir.getAbsolutePath());
        LocalFileClient client = new LocalFileClient(0L, config);
        client.init();
        return client;
    }

}
