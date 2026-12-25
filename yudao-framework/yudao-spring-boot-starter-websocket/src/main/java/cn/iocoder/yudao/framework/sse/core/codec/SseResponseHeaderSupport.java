package cn.iocoder.yudao.framework.sse.core.codec;

import cn.hutool.core.util.StrUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.nio.charset.StandardCharsets;

/**
 * SSE 響應頭，避免代理（例如說 Nginx）緩衝或壓縮事件流
 *
 * 1. Content-Type: text/event-stream;charset=UTF-8
 * 2. Cache-Control: no-cache, no-transform
 * 3. X-Accel-Buffering: no
 * 4. Connection: keep-alive，僅 HTTP/1.x 設定，HTTP/2 禁止設定
 *
 * @author 芋道原始碼
 */
public class SseResponseHeaderSupport {

    public static final MediaType TEXT_EVENT_STREAM_UTF8 = new MediaType(MediaType.TEXT_EVENT_STREAM, StandardCharsets.UTF_8);

    private static final String HEADER_X_ACCEL_BUFFERING = "X-Accel-Buffering";

    /**
     * 構建 SSE 響應頭
     *
     * @param request 請求
     * @return 響應頭
     */
    public static HttpHeaders buildHeaders(HttpServletRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(TEXT_EVENT_STREAM_UTF8);
        headers.setCacheControl("no-cache, no-transform");
        headers.set(HEADER_X_ACCEL_BUFFERING, "no");
        if (StrUtil.startWithIgnoreCase(request.getProtocol(), "HTTP/1")) {
            headers.setConnection("keep-alive");
        }
        return headers;
    }

}
