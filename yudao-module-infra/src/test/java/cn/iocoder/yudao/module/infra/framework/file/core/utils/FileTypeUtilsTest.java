package cn.iocoder.yudao.module.infra.framework.file.core.utils;

import cn.hutool.core.io.resource.ResourceUtil;
import org.apache.tika.Tika;
import org.apache.tika.detect.CompositeDetector;
import org.apache.tika.detect.Detector;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.mime.MediaType;
import org.apache.tika.parser.ParseContext;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link FileTypeUtils} 的單元測試
 */
public class FileTypeUtilsTest {

    @Test
    public void testWriteAttachment_contentDispositionEncodeFilename() throws Exception {
        // 準備引數
        MockHttpServletResponse response = new MockHttpServletResponse();
        byte[] content = "test".getBytes(StandardCharsets.UTF_8);

        // 呼叫
        FileTypeUtils.writeAttachment(response, "中文 100%+檔案.txt", content);

        // 斷言
        assertEquals("attachment;filename=\"__ 100%+__.txt\";"
                + "filename*=UTF-8''%E4%B8%AD%E6%96%87%20100%25+%E6%96%87%E4%BB%B6.txt",
                response.getHeader("Content-Disposition"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertNull(response.getHeader("Content-Security-Policy"));
        assertArrayEquals(content, response.getContentAsByteArray());
    }

    @Test
    public void testGetMineType_streamKeepsPrefix() throws Exception {
        // 準備引數：圖片後追加超過探測上限的內容
        byte[] image = ResourceUtil.readBytes("file/erweima.jpg");
        byte[] content = Arrays.copyOf(image, image.length + 1024 * 1024);
        InputStream input = new BufferedInputStream(new ByteArrayInputStream(content));

        // 呼叫
        String type = FileTypeUtils.getMineType(input, "QR Code.jpg");

        // 斷言：按檔案頭部識別型別，探測後流回到起點，後續讀取得到完整內容
        assertEquals("image/jpeg", type);
        assertArrayEquals(content, input.readAllBytes());
    }

    @Test
    public void testGetMineType_streamWithoutMarkRejected() {
        // 不支援 mark / reset 的流會在探測時吞掉頭部，直接拒絕
        InputStream input = new InputStream() {

            @Override
            public int read() {
                return -1;
            }

        };

        assertThrows(IllegalArgumentException.class, () -> FileTypeUtils.getMineType(input, "a.txt"));
    }

    @Test
    public void testGetMineType_streamResetFailedThrows() {
        // 準備引數：重設失敗的流
        InputStream input = new BufferedInputStream(new ByteArrayInputStream("test".getBytes(StandardCharsets.UTF_8))) {

            @Override
            public synchronized void reset() throws IOException {
                throw new IOException("reset failed");
            }

        };

        // 呼叫，並斷言：直接丟擲，不按檔名兜底，避免後續輸出缺失頭部的內容
        assertThrows(IOException.class, () -> FileTypeUtils.getMineType(input, "a.txt"));
    }

    @Test
    public void testGetMineType_streamReadFailedThrows() {
        // 準備引數：讀取檔案頭失敗的流
        InputStream input = new InputStream() {

            @Override
            public int read() throws IOException {
                throw new IOException("read failed");
            }

            @Override
            public boolean markSupported() {
                return true;
            }

            @Override
            public void mark(int readlimit) {
            }

            @Override
            public void reset() {
            }

        };

        // 呼叫，並斷言：直接丟擲，不按檔名兜底
        assertThrows(IOException.class, () -> FileTypeUtils.getMineType(input, "a.txt"));
    }

    @Test
    public void testDetectContent_incompatibleDetectorFallbackName() {
        // 準備引數：與 Tika 預設相同，組合全部 Detector，其中一個與 Tika 4 介面不相容
        Tika tika = new Tika(new CompositeDetector(new IncompatibleDetector()));
        byte[] image = ResourceUtil.readBytes("file/erweima.jpg");
        assertThrows(AbstractMethodError.class, () -> tika.detect(image, "QR Code.jpg"));

        // 呼叫，並斷言：不丟擲，按副檔名識別；副檔名不區分大小寫
        assertEquals("image/jpeg", FileTypeUtils.detectContent(tika, image, "QR Code.jpg"));
        assertEquals("application/pdf", FileTypeUtils.detectContent(tika, image, "2026/11/REPORT.PDF"));
        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                FileTypeUtils.detectContent(tika, image, "合同.docx"));
        // 呼叫，並斷言：沒有檔名、沒有副檔名、副檔名未知時，返回 application/octet-stream
        assertEquals("application/octet-stream", FileTypeUtils.detectContent(tika, image, null));
        assertEquals("application/octet-stream", FileTypeUtils.detectContent(tika, image, ""));
        assertEquals("application/octet-stream", FileTypeUtils.detectContent(tika, image, " "));
        assertEquals("application/octet-stream", FileTypeUtils.detectContent(tika, image, "附件"));
        assertEquals("application/octet-stream", FileTypeUtils.detectContent(tika, image, "a.unknown-ext"));
    }

    @Test
    public void testGetMineType_name() {
        // 只按副檔名識別，不呼叫 Tika 的 Detector
        assertEquals("image/png", FileTypeUtils.getMineType("頭像.PNG"));
        assertEquals("image/svg+xml", FileTypeUtils.getMineType("2026/11/圖示.svg"));
        assertEquals("video/mp4", FileTypeUtils.getMineType("演示.mp4"));
        assertEquals("application/octet-stream", FileTypeUtils.getMineType("附件"));
        assertEquals("application/octet-stream", FileTypeUtils.getMineType((String) null));
        assertEquals("application/octet-stream", FileTypeUtils.getMineType(""));
    }

    @Test
    public void testWriteAttachment_streamImageInline() throws Exception {
        // 準備引數
        MockHttpServletResponse response = new MockHttpServletResponse();
        byte[] content = ResourceUtil.readBytes("file/erweima.jpg");

        // 呼叫
        FileTypeUtils.writeAttachment(response, "QR Code.jpg", new ByteArrayInputStream(content));

        // 斷言：普通點陣圖 inline 展示，不加沙箱，非 ASCII 檔名編碼，正文完整
        assertEquals("image/jpeg", response.getContentType());
        assertEquals("inline;filename=\"___.jpg\";filename*=UTF-8''%E4%BA%8C%E7%BB%B4%E7%A0%81.jpg",
                response.getHeader("Content-Disposition"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertNull(response.getHeader("Content-Security-Policy"));
        assertArrayEquals(content, response.getContentAsByteArray());
    }

    @Test
    public void testWriteAttachment_streamVideoWithoutFakeLength() throws Exception {
        // 準備引數：超過探測上限的影片內容
        MockHttpServletResponse response = new MockHttpServletResponse();
        byte[] content = new byte[3 * 1024 * 1024 + 7];
        Arrays.fill(content, (byte) 1);

        // 呼叫
        FileTypeUtils.writeAttachment(response, "演示.mp4", new ByteArrayInputStream(content));

        // 斷言：流式輸出完整正文；長度未知且不支援 Range，不宣告 Content-Length / Accept-Ranges
        assertEquals("video/mp4", response.getContentType());
        assertTrue(response.getHeader("Content-Disposition").startsWith("attachment;"));
        assertNull(response.getHeader("Content-Length"));
        assertNull(response.getHeader("Accept-Ranges"));
        assertArrayEquals(content, response.getContentAsByteArray());
    }

    @Test
    public void testWriteAttachment_streamScriptableAttachment() throws Exception {
        // 檔案下載介面走流式輸出：SVG、HTML、XML 檔案同樣按附件下載
        for (String[] document : new String[][]{
                {"圖示.svg", "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>",
                        "image/svg+xml", "attachment;filename=\"__.svg\";filename*=UTF-8''%E5%9B%BE%E6%A0%87.svg"},
                {"頁面.html", "<html><script>alert(1)</script></html>",
                        "text/html", "attachment;filename=\"__.html\";filename*=UTF-8''%E9%A1%B5%E9%9D%A2.html"},
                {"資料.xml", "<?xml version=\"1.0\"?><root>test</root>",
                        "application/xml", "attachment;filename=\"__.xml\";filename*=UTF-8''%E6%95%B0%E6%8D%AE.xml"}}) {
            // 準備引數
            MockHttpServletResponse response = new MockHttpServletResponse();
            byte[] content = document[1].getBytes(StandardCharsets.UTF_8);

            // 呼叫
            FileTypeUtils.writeAttachment(response, document[0], new ByteArrayInputStream(content));

            // 斷言：保留原型別，直接開啟時按附件下載，嵌入時按沙箱執行，正文完整
            assertEquals(document[2], response.getContentType());
            assertEquals(document[3], response.getHeader("Content-Disposition"));
            assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
            assertEquals("sandbox", response.getHeader("Content-Security-Policy"));
            assertArrayEquals(content, response.getContentAsByteArray());
        }
    }

    @Test
    public void testWriteAttachment_streamFakeImageNameDetectContent() throws Exception {
        // 準備引數：SVG 內容偽裝成 png 檔名，正文超過探測上限，且檔案流不支援 mark / reset
        MockHttpServletResponse response = new MockHttpServletResponse();
        byte[] content = ("<svg xmlns=\"http://www.w3.org/2000/svg\"><desc>" + "a".repeat(512 * 1024)
                + "</desc><script>alert(1)</script></svg>").getBytes(StandardCharsets.UTF_8);
        InputStream input = new FilterInputStream(new ByteArrayInputStream(content)) {

            @Override
            public boolean markSupported() {
                return false;
            }

        };

        // 呼叫
        FileTypeUtils.writeAttachment(response, "圖示.png", input);

        // 斷言：以內容識別的 SVG 型別為準，按附件下載；兩次探測都不吞掉頭部，正文完整
        assertEquals("image/svg+xml", response.getContentType());
        assertEquals("attachment;filename=\"__.png\";filename*=UTF-8''%E5%9B%BE%E6%A0%87.png",
                response.getHeader("Content-Disposition"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertEquals("sandbox", response.getHeader("Content-Security-Policy"));
        assertArrayEquals(content, response.getContentAsByteArray());
    }

    @Test
    public void testWriteAttachment_streamImageNameHintDetectContent() throws Exception {
        // 準備引數：XML 內容，檔名提示會把型別識別為圖片（image/vnd.adobe.premiere）
        MockHttpServletResponse response = new MockHttpServletResponse();
        byte[] content = "<?xml version=\"1.0\"?><root>test</root>".getBytes(StandardCharsets.UTF_8);

        // 呼叫
        FileTypeUtils.writeAttachment(response, "test.ppj", new ByteArrayInputStream(content));

        // 斷言：僅按內容識別為 XML 時以內容為準，不按圖片 inline
        assertEquals("application/xml", response.getContentType());
        assertEquals("attachment;filename=\"test.ppj\";filename*=UTF-8''test.ppj",
                response.getHeader("Content-Disposition"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertEquals("sandbox", response.getHeader("Content-Security-Policy"));
        assertArrayEquals(content, response.getContentAsByteArray());
    }

    @Test
    public void testWriteAttachment_imageInline() throws Exception {
        // 準備引數
        MockHttpServletResponse response = new MockHttpServletResponse();
        byte[] content = ResourceUtil.readBytes("file/erweima.jpg");

        // 呼叫
        FileTypeUtils.writeAttachment(response, "頭像.jpg", content);

        // 斷言：普通點陣圖保持 inline，可直接預覽
        assertEquals("image/jpeg", response.getContentType());
        assertEquals("inline;filename=\"__.jpg\";filename*=UTF-8''%E5%A4%B4%E5%83%8F.jpg",
                response.getHeader("Content-Disposition"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertNull(response.getHeader("Content-Security-Policy"));
        assertArrayEquals(content, response.getContentAsByteArray());
    }

    @Test
    public void testWriteAttachment_scriptableAttachment() throws Exception {
        // 歷史已上傳的 SVG、HTML、XML 檔案，沒有檔案記錄時按路徑中的檔名下載
        for (String[] document : new String[][]{
                {"圖示.svg", "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>",
                        "image/svg+xml", "attachment;filename=\"__.svg\";filename*=UTF-8''%E5%9B%BE%E6%A0%87.svg"},
                {"頁面.html", "<html><script>alert(1)</script></html>",
                        "text/html", "attachment;filename=\"__.html\";filename*=UTF-8''%E9%A1%B5%E9%9D%A2.html"},
                {"資料.xml", "<?xml version=\"1.0\"?><root>test</root>",
                        "application/xml", "attachment;filename=\"__.xml\";filename*=UTF-8''%E6%95%B0%E6%8D%AE.xml"}}) {
            // 準備引數
            MockHttpServletResponse response = new MockHttpServletResponse();
            byte[] content = document[1].getBytes(StandardCharsets.UTF_8);

            // 呼叫
            FileTypeUtils.writeAttachment(response, document[0], content);

            // 斷言：保留原型別，直接開啟時按附件下載，嵌入時按沙箱執行
            assertEquals(document[2], response.getContentType());
            assertEquals(document[3], response.getHeader("Content-Disposition"));
            assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
            assertEquals("sandbox", response.getHeader("Content-Security-Policy"));
            assertArrayEquals(content, response.getContentAsByteArray());
        }
    }

    @Test
    public void testWriteAttachment_fakeImageNameDetectContent() throws Exception {
        // 準備引數：SVG 內容偽裝成 png 檔名
        MockHttpServletResponse response = new MockHttpServletResponse();
        byte[] content = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>"
                .getBytes(StandardCharsets.UTF_8);

        // 呼叫
        FileTypeUtils.writeAttachment(response, "圖示.png", content);

        // 斷言：以內容識別的 SVG 型別為準，按附件下載
        assertEquals("image/svg+xml", response.getContentType());
        assertEquals("attachment;filename=\"__.png\";filename*=UTF-8''%E5%9B%BE%E6%A0%87.png",
                response.getHeader("Content-Disposition"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertEquals("sandbox", response.getHeader("Content-Security-Policy"));
    }

    @Test
    public void testWriteAttachment_imageNameHintDetectContent() throws Exception {
        // 準備引數：XML 內容，檔名提示會把型別識別為圖片（image/vnd.adobe.premiere）
        MockHttpServletResponse response = new MockHttpServletResponse();
        byte[] content = "<?xml version=\"1.0\"?><root>test</root>".getBytes(StandardCharsets.UTF_8);

        // 呼叫
        FileTypeUtils.writeAttachment(response, "test.ppj", content);

        // 斷言：僅按內容識別為 XML 時以內容為準，不按圖片 inline
        assertEquals("application/xml", response.getContentType());
        assertEquals("attachment;filename=\"test.ppj\";filename*=UTF-8''test.ppj",
                response.getHeader("Content-Disposition"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertEquals("sandbox", response.getHeader("Content-Security-Policy"));
        assertArrayEquals(content, response.getContentAsByteArray());
    }

    @Test
    public void testIsScriptable() {
        assertTrue(FileTypeUtils.isScriptable("image/svg+xml"));
        assertTrue(FileTypeUtils.isScriptable("text/html"));
        assertTrue(FileTypeUtils.isScriptable("application/xhtml+xml"));
        assertTrue(FileTypeUtils.isScriptable("application/xml"));
        assertTrue(FileTypeUtils.isScriptable("text/xml"));
        assertFalse(FileTypeUtils.isScriptable("image/png"));
        assertFalse(FileTypeUtils.isScriptable("application/pdf"));
        assertFalse(FileTypeUtils.isScriptable("application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
        assertFalse(FileTypeUtils.isScriptable(null));
    }

    /**
     * 模擬舊的 {@code org.gagravarr.tika.OggDetector}：按 Tika 2.x 介面編譯，只實現了 detect(InputStream, Metadata)，
     * Tika 4 呼叫 detect(TikaInputStream, Metadata, ParseContext) 時，JVM 丟擲 AbstractMethodError
     */
    private static class IncompatibleDetector implements Detector {

        @Override
        public MediaType detect(TikaInputStream input, Metadata metadata, ParseContext parseContext) {
            throw new AbstractMethodError("Receiver class org.gagravarr.tika.OggDetector does not define or inherit "
                    + "an implementation of the resolved method 'abstract org.apache.tika.mime.MediaType "
                    + "detect(org.apache.tika.io.TikaInputStream, org.apache.tika.metadata.Metadata, "
                    + "org.apache.tika.parser.ParseContext)' of interface org.apache.tika.detect.Detector.");
        }

    }

}
