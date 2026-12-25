package cn.iocoder.yudao.framework.common.util.servlet;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link ServletUtils} 的單元測試類：輸出檔案時，響應頭要在寫內容之前設定
 *
 * @author 芋道原始碼
 */
public class ServletUtilsTest {

    private static final byte[] CONTENT = {1, 2, 3};

    @Test
    public void testWriteAttachment_defaultContentType() throws IOException {
        // 準備引數
        RecordingResponse response = new RecordingResponse();

        // 呼叫
        ServletUtils.writeAttachment(response, "憑證匯入範本.xlsx", CONTENT);
        // 斷言：寫內容時，預設的內容型別、中文附件名、內容長度都已設定
        assertEquals("application/octet-stream", response.contentTypeOnWrite);
        assertEquals("attachment;filename=%E6%86%91%E8%AD%89%E5%8C%AF%E5%85%A5%E7%AF%84%E6%9C%AC.xlsx",
                response.contentDispositionOnWrite);
        assertEquals(CONTENT.length, response.contentLengthOnWrite);
        assertArrayEquals(CONTENT, response.mock.getContentAsByteArray());
    }

    @Test
    public void testWriteAttachment_contentType() throws IOException {
        // 準備引數
        RecordingResponse response = new RecordingResponse();

        // 呼叫
        ServletUtils.writeAttachment(response, "銷售報表 2026.pdf", "application/pdf", CONTENT);
        // 斷言：使用指定的內容型別，附件名按 UTF-8 編碼（空格編碼為 +）
        assertEquals("application/pdf", response.contentTypeOnWrite);
        assertEquals("attachment;filename=%E9%8A%B7%E5%94%AE%E5%A0%B1%E8%A1%A8+2026.pdf",
                response.contentDispositionOnWrite);
        assertEquals(CONTENT.length, response.contentLengthOnWrite);
        assertArrayEquals(CONTENT, response.mock.getContentAsByteArray());
    }

    @Test
    public void testWriteInline() throws IOException {
        // 準備引數
        RecordingResponse response = new RecordingResponse();

        // 呼叫
        ServletUtils.writeInline(response, "列印預覽.pdf", "application/pdf", CONTENT);
        // 斷言：Content-Disposition 為 inline，瀏覽器直接開啟
        assertEquals("application/pdf", response.contentTypeOnWrite);
        assertEquals("inline;filename=%E5%88%97%E5%8D%B0%E9%A0%90%E8%A6%BD.pdf", response.contentDispositionOnWrite);
        assertEquals(CONTENT.length, response.contentLengthOnWrite);
        assertArrayEquals(CONTENT, response.mock.getContentAsByteArray());
    }

    /**
     * 第一次寫內容時，記錄當時已設定的響應頭
     */
    private static class RecordingResponse extends HttpServletResponseWrapper {

        private final MockHttpServletResponse mock;

        private boolean written;
        private String contentTypeOnWrite;
        private String contentDispositionOnWrite;
        private Integer contentLengthOnWrite;

        private RecordingResponse() {
            this(new MockHttpServletResponse());
        }

        private RecordingResponse(MockHttpServletResponse mock) {
            super(mock);
            this.mock = mock;
        }

        @Override
        public ServletOutputStream getOutputStream() throws IOException {
            ServletOutputStream delegate = mock.getOutputStream();
            return new ServletOutputStream() {

                @Override
                public void write(int b) throws IOException {
                    recordHeaders();
                    delegate.write(b);
                }

                @Override
                public void write(byte[] b, int off, int len) throws IOException {
                    recordHeaders();
                    delegate.write(b, off, len);
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setWriteListener(WriteListener writeListener) {
                }

            };
        }

        private void recordHeaders() {
            if (written) {
                return;
            }
            written = true;
            contentTypeOnWrite = mock.getContentType();
            contentDispositionOnWrite = mock.getHeader("Content-Disposition");
            contentLengthOnWrite = mock.getHeader("Content-Length") == null ? null : mock.getContentLength();
        }

    }

}
