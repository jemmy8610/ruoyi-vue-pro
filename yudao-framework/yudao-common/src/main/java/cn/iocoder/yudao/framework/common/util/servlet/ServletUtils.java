package cn.iocoder.yudao.framework.common.util.servlet;

import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.servlet.JakartaServletUtil;
import cn.iocoder.yudao.framework.common.util.http.HttpUtils;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.util.Map;

/**
 * 客戶端工具類
 *
 * @author 芋道原始碼
 */
public class ServletUtils {

    /**
     * 返回 JSON 字串
     *
     * @param response 響應
     * @param object   物件，會序列化成 JSON 字串
     */
    public static void writeJSON(HttpServletResponse response, Object object) {
        String content = JsonUtils.toJsonString(object);
        JakartaServletUtil.write(response, content, MediaType.APPLICATION_JSON_VALUE + ";charset=UTF-8");
    }

    /**
     * @param request 請求
     * @return ua
     */
    public static String getUserAgent(HttpServletRequest request) {
        String ua = request.getHeader("User-Agent");
        return ua != null ? ua : "";
    }

    /**
     * 獲得指定名稱的 Cookie
     *
     * @param request 請求
     * @param name Cookie 名稱
     * @return Cookie，不存在時返回 null
     */
    public static Cookie getCookie(HttpServletRequest request, String name) {
        return JakartaServletUtil.getCookie(request, name);
    }

    /**
     * 寫入 Cookie
     *
     * @param response 響應
     * @param cookie Cookie
     */
    public static void addCookie(HttpServletResponse response, Cookie cookie) {
        JakartaServletUtil.addCookie(response, cookie);
    }

    /**
     * 獲得請求
     *
     * @return HttpServletRequest
     */
    public static HttpServletRequest getRequest() {
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        if (!(requestAttributes instanceof ServletRequestAttributes)) {
            return null;
        }
        return ((ServletRequestAttributes) requestAttributes).getRequest();
    }

    public static String getUserAgent() {
        HttpServletRequest request = getRequest();
        if (request == null) {
            return null;
        }
        return getUserAgent(request);
    }

    public static String getClientIP() {
        HttpServletRequest request = getRequest();
        if (request == null) {
            return null;
        }
        return JakartaServletUtil.getClientIP(request);
    }

    public static boolean isJsonRequest(ServletRequest request) {
        return StrUtil.startWithIgnoreCase(request.getContentType(), MediaType.APPLICATION_JSON_VALUE);
    }

    public static String getBody(HttpServletRequest request) {
        // 只有在 json 請求在讀取，因為只有 CacheRequestBodyFilter 才會進行快取，支援重複讀取
        if (isJsonRequest(request)) {
            return JakartaServletUtil.getBody(request);
        }
        return null;
    }

    public static byte[] getBodyBytes(HttpServletRequest request) {
        // 只有在 json 請求在讀取，因為只有 CacheRequestBodyFilter 才會進行快取，支援重複讀取
        if (isJsonRequest(request)) {
            return JakartaServletUtil.getBodyBytes(request);
        }
        return null;
    }

    public static String getClientIP(HttpServletRequest request) {
        return JakartaServletUtil.getClientIP(request);
    }

    public static Map<String, String> getParamMap(HttpServletRequest request) {
        return JakartaServletUtil.getParamMap(request);
    }

    public static Map<String, String> getHeaderMap(HttpServletRequest request) {
        return JakartaServletUtil.getHeaderMap(request);
    }

    /**
     * 輸出附件，內容型別為 application/octet-stream
     *
     * @param response 響應
     * @param filename 附件名
     * @param content  檔案內容
     */
    public static void writeAttachment(HttpServletResponse response, String filename, byte[] content)
            throws IOException {
        writeAttachment(response, filename, MediaType.APPLICATION_OCTET_STREAM_VALUE, content);
    }

    /**
     * 輸出附件，由瀏覽器下載
     *
     * @param response    響應
     * @param filename    附件名
     * @param contentType 內容型別
     * @param content     檔案內容
     */
    public static void writeAttachment(HttpServletResponse response, String filename, String contentType,
                                       byte[] content) throws IOException {
        writeContent(response, "attachment", filename, contentType, content);
    }

    /**
     * 輸出在瀏覽器裡直接開啟的檔案，例如列印用的 PDF
     *
     * @param response    響應
     * @param filename    檔名
     * @param contentType 內容型別
     * @param content     檔案內容
     */
    public static void writeInline(HttpServletResponse response, String filename, String contentType,
                                   byte[] content) throws IOException {
        writeContent(response, "inline", filename, contentType, content);
    }

    /**
     * 設定內容型別、Content-Disposition（檔名按 UTF-8 編碼）、內容長度後，再輸出檔案內容
     *
     * 響應頭必須在寫內容之前設定：內容超過響應緩衝區時，響應會被提交，之後再設定的響應頭不生效
     */
    private static void writeContent(HttpServletResponse response, String dispositionType, String filename,
                                     String contentType, byte[] content) throws IOException {
        response.setContentType(contentType);
        response.addHeader("Content-Disposition", dispositionType + ";filename=" + HttpUtils.encodeUtf8(filename));
        response.setContentLength(content.length);
        response.getOutputStream().write(content);
    }

}
