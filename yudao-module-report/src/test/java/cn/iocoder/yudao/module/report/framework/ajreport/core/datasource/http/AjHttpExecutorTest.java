package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.http;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import org.apache.hc.client5.http.HttpRoute;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.protocol.HttpClientContext;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http.message.BasicHttpResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Collections;
import java.util.Arrays;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import cn.hutool.core.io.IoUtil;
import tools.jackson.core.JacksonException;

import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceExceptionCode;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjHttpExecutor} 的單元測試類
 *
 * 不訪問外網：在本機迴環的隨機埠起一個臨時 HttpServer；HTTPS 用例另起自簽名證書的 HttpsServer
 *
 * @author 芋道原始碼
 */
public class AjHttpExecutorTest {

    private HttpServer server;
    /**
     * 只在 HTTPS 用例裡啟動
     */
    private HttpsServer httpsServer;
    private int port;
    private String base;

    private AjReportProperties properties;
    private AjHttpExecutor executor;

    /**
     * 最近一次 /echo 收到的請求
     */
    private final AtomicReference<String> lastMethod = new AtomicReference<>();
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private final AtomicReference<com.sun.net.httpserver.Headers> lastHeaders = new AtomicReference<>();
    private final AtomicInteger targetHits = new AtomicInteger();
    private final AtomicInteger allHits = new AtomicInteger();

    @BeforeEach
    public void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        port = server.getAddress().getPort();
        base = "http://127.0.0.1:" + port;
        server.createContext("/", exchange -> {
            allHits.incrementAndGet();
            String path = exchange.getRequestURI().getPath();
            switch (path) {
                case "/echo":
                    lastMethod.set(exchange.getRequestMethod());
                    lastHeaders.set(exchange.getRequestHeaders());
                    lastBody.set(new String(IoUtil.readBytes(exchange.getRequestBody()), StandardCharsets.UTF_8));
                    respond(exchange, 200, "application/json;charset=UTF-8", ("{\"ok\":true,\"query\":\"" + exchange.getRequestURI().getRawQuery() + "\"}")
                            .getBytes(StandardCharsets.UTF_8));
                    break;
                case "/redirect":
                case "/redirect301":
                case "/redirect303":
                case "/redirect307":
                case "/redirect308":
                    int redirectStatus = path.equals("/redirect") ? 302 : Integer.parseInt(path.substring("/redirect".length()));
                    IoUtil.readBytes(exchange.getRequestBody());
                    exchange.getResponseHeaders().add("Location", base + "/target");
                    respond(exchange, redirectStatus, null, new byte[0]);
                    break;
                case "/target":
                    targetHits.incrementAndGet();
                    lastMethod.set(exchange.getRequestMethod());
                    respond(exchange, 200, "text/plain", ("target-" + exchange.getRequestMethod()).getBytes(StandardCharsets.UTF_8));
                    break;
                case "/gzip":
                    exchange.getResponseHeaders().add("Content-Encoding", "gzip");
                    java.io.ByteArrayOutputStream zipped = new java.io.ByteArrayOutputStream();
                    try (java.util.zip.GZIPOutputStream gzip = new java.util.zip.GZIPOutputStream(zipped)) {
                        gzip.write("{\"zipped\":true}".getBytes(StandardCharsets.UTF_8));
                    }
                    respond(exchange, 200, "application/json", zipped.toByteArray());
                    break;
                case "/status404":
                    respond(exchange, 404, "text/plain", "not\n  found here".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/status500":
                    respond(exchange, 500, "text/plain", StrUtil.repeat('e', 900).getBytes(StandardCharsets.UTF_8));
                    break;
                case "/status204":
                    respond(exchange, 204, null, new byte[0]);
                    break;
                case "/big":
                    respond(exchange, 200, "text/plain", StrUtil.repeat('a', 2000).getBytes(StandardCharsets.UTF_8));
                    break;
                case "/exact":
                    respond(exchange, 200, "text/plain", StrUtil.repeat('a', 1024).getBytes(StandardCharsets.UTF_8));
                    break;
                case "/bigerror": // 非 2xx 且響應體也超限
                    respond(exchange, 500, "text/plain", StrUtil.repeat('a', 2000).getBytes(StandardCharsets.UTF_8));
                    break;
                case "/gbk":
                    respond(exchange, 200, "text/plain; charset=GBK", "中文".getBytes(Charset.forName("GBK")));
                    break;
                case "/slow":
                    try {
                        Thread.sleep(1500);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                    respond(exchange, 200, "text/plain", "late".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/redirect302NoLocation": { // 302 沒有 Location，帶響應體
                    byte[] moved = "moved-without-location".getBytes(StandardCharsets.UTF_8);
                    IoUtil.readBytes(exchange.getRequestBody());
                    exchange.getResponseHeaders().add("Content-Type", "text/plain");
                    exchange.sendResponseHeaders(302, moved.length);
                    try (OutputStream out = exchange.getResponseBody()) {
                        out.write(moved);
                    }
                    exchange.close();
                    break;
                }
                case "/setcookie":
                    exchange.getResponseHeaders().add("Set-Cookie", "SESSION=aj-secret; Path=/");
                    respond(exchange, 200, "text/plain", "cookie-set".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/setcookieRedirect": // 設定 Cookie 並重定向到 /echo
                    exchange.getResponseHeaders().add("Set-Cookie", "SESSION=aj-redirect; Path=/");
                    exchange.getResponseHeaders().add("Location", base + "/echo");
                    respond(exchange, 302, null, new byte[0]);
                    break;
                // 響應體轉換：各種 Content-Type 與正文
                case "/jsonArray":
                    respond(exchange, 200, "application/json", "[{\"a\":1},{\"a\":2}]".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/plusJson":
                    respond(exchange, 200, "application/vnd.api+json", "{\"a\":1}".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/gbkJson":
                    respond(exchange, 200, "application/json;charset=GBK", "{\"a\":\"中文\"}".getBytes(Charset.forName("GBK")));
                    break;
                case "/jsonNumber":
                    respond(exchange, 200, "application/json", "123".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/jsonString":
                    respond(exchange, 200, "application/json", "\"abc\"".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/jsonBoolean":
                    respond(exchange, 200, "application/json", "true".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/jsonNull":
                    respond(exchange, 200, "application/json", "null".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/jsonEmpty":
                    respond(exchange, 200, "application/json", new byte[0]);
                    break;
                case "/badJson":
                    respond(exchange, 200, "application/json", "{\"a\":".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/textJson": // 內容是 JSON，但 Content-Type 是 text/plain
                    respond(exchange, 200, "text/plain", "{\"a\":1}".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/noContentType":
                    respond(exchange, 200, null, "{\"a\":1}".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/textHtmlJson": // 內容是 JSON 陣列，但 Content-Type 是 text/html；記下請求頭
                    lastHeaders.set(exchange.getRequestHeaders());
                    respond(exchange, 200, "text/html;charset=UTF-8", "[{\"a\":\"中\"},{\"a\":2}]".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/loginPage": // 登入頁
                    respond(exchange, 200, "text/html", "<html><body>login</body></html>".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/noContentTypeEmpty":
                    respond(exchange, 200, null, new byte[0]);
                    break;
                case "/yaml": // 宿主有 YAML 轉換器，源沒有：不讀
                    respond(exchange, 200, "application/yaml", "a: 1".getBytes(StandardCharsets.UTF_8));
                    break;
                case "/bigJson": // 超過上限的 JSON
                    respond(exchange, 200, "application/json", ("[\"" + StrUtil.repeat('a', 2000) + "\"]").getBytes(StandardCharsets.UTF_8));
                    break;
                case "/chunkedPaddedJson": // 分塊：先發完整的 JSON，再分塊發 4000 個空白，Jackson 讀完根節點就不再讀
                case "/chunkedSmallJson": { // 同上，空白共 500 個，不超限
                    exchange.getResponseHeaders().add("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, 0);
                    try (OutputStream out = exchange.getResponseBody()) {
                        out.write("{\"a\":1}".getBytes(StandardCharsets.UTF_8));
                        out.flush();
                        int padding = path.equals("/chunkedPaddedJson") ? 1000 : 125;
                        for (int i = 0; i < 4; i++) {
                            out.write(StrUtil.repeat(' ', padding).getBytes(StandardCharsets.UTF_8));
                            out.flush();
                        }
                    }
                    exchange.close();
                    break;
                }
                case "/gzipBig": { // 壓縮後很小、解壓後超過上限的 JSON
                    exchange.getResponseHeaders().add("Content-Encoding", "gzip");
                    java.io.ByteArrayOutputStream bigZipped = new java.io.ByteArrayOutputStream();
                    try (java.util.zip.GZIPOutputStream gzip = new java.util.zip.GZIPOutputStream(bigZipped)) {
                        gzip.write(("{\"a\":1}" + StrUtil.repeat(' ', 4000)).getBytes(StandardCharsets.UTF_8));
                    }
                    respond(exchange, 200, "application/json", bigZipped.toByteArray());
                    break;
                }
                case "/keepAliveHeader": // 響應頭 Keep-Alive 帶 timeout
                    exchange.getResponseHeaders().add("Keep-Alive", "timeout=1, max=100");
                    respond(exchange, 200, "text/plain", "ok".getBytes(StandardCharsets.UTF_8));
                    break;
                default:
                    respond(exchange, 404, "text/plain", "no".getBytes(StandardCharsets.UTF_8));
            }
        });
        server.start();
        properties = new AjReportProperties();
        properties.getHttp().setMaxResponseBytes(1024);
        rebuild();
    }

    private void rebuild() {
        if (executor != null) {
            executor.destroy();
        }
        executor = new AjHttpExecutor(properties);
    }

    private PoolingHttpClientConnectionManager connectionManager() {
        return (PoolingHttpClientConnectionManager) ReflectionTestUtils.getField(executor, "connectionManager");
    }

    /**
     * 請求結束後沒有佔用中的連線：響應已關閉，連線歸還或已關閉
     */
    private void assertNoLeasedConnection() {
        assertEquals(0, connectionManager().getTotalStats().getLeased());
    }

    @AfterEach
    public void tearDown() {
        executor.destroy();
        server.stop(0);
        if (httpsServer != null) {
            httpsServer.stop(0);
        }
    }

    /**
     * /echo 的響應體轉換後的 Map
     */
    private static Map<String, Object> echoResult(String query) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("query", query);
        return result;
    }

    private static void respond(HttpExchange exchange, int status, String contentType, byte[] body) throws IOException {
        if (contentType != null) {
            exchange.getResponseHeaders().add("Content-Type", contentType);
        }
        exchange.sendResponseHeaders(status, status == 204 || (status >= 300 && status < 400) ? -1 : body.length);
        if (body.length > 0 && status != 204) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        }
        exchange.close();
    }

    // ========== 正常請求 ==========

    @Test
    public void testGet_success() {
        // 準備引數：自定義 X-Token 與 User-Agent 請求頭
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("X-Token", "t-123");
        headers.put("User-Agent", "aj-test");

        // 呼叫：GET 請求，另傳請求體（應被忽略）
        Object result = executor.execute(base + "/echo?a=1&b=%E4%B8%AD", "GET", headers, "ignored-body");

        // 斷言
        // application/json 的響應體同 RestTemplate.exchange(..., Object.class)，由 Jackson 轉成 Map
        assertEquals(echoResult("a=1&b=%E4%B8%AD"), result);
        assertEquals("GET", lastMethod.get());
        assertEquals("t-123", lastHeaders.get().getFirst("X-Token"));
        assertEquals("aj-test", lastHeaders.get().getFirst("User-Agent"));
        assertEquals("", lastBody.get(), "GET 不傳送請求體");
    }

    @Test
    public void testDefaultHeaders_sameAsAj() {
        // 呼叫：不帶任何請求頭
        executor.execute(base + "/echo", "GET", null, null);

        // 斷言：服務端收到的預設請求頭與 AJ-Report 一致，且沒有 Cookie
        assertEquals(AjHttpExecutor.DEFAULT_USER_AGENT, lastHeaders.get().getFirst("User-Agent"));
        assertEquals("gzip,deflate", lastHeaders.get().getFirst("Accept-Encoding"));
        assertEquals("zh-CN", lastHeaders.get().getFirst("Accept-Language"));
        assertEquals("application/json, application/*+json", lastHeaders.get().getFirst("Accept"));
        assertNull(lastHeaders.get().getFirst("Cookie"));
    }

    @Test
    public void testGzipResponse_decompressed() {
        // 呼叫，並斷言：gzip 響應被解壓並轉成 Map
        assertEquals(Collections.singletonMap("zipped", true), executor.execute(base + "/gzip", "GET", null, null));
    }

    @Test
    public void testPost_bodyAndDefaultContentType() {
        // 呼叫：POST 帶 JSON 文字請求體，不指定 Content-Type
        Object result = executor.execute(base + "/echo", "POST", null, "{\"name\":\"張三\"}");

        // 斷言：響應轉換結果、請求方式、請求體
        assertEquals(echoResult("null"), result);
        assertEquals("POST", lastMethod.get());
        assertEquals("{\"name\":\"張三\"}", lastBody.get());
        // 同 AJ-Report 的 RestTemplate + StringHttpMessageConverter(UTF-8)
        assertEquals("text/plain;charset=UTF-8", lastHeaders.get().getFirst("Content-Type"));
    }

    @Test
    public void testPost_customContentTypeAndHeaders() {
        // 準備引數：自定義 Content-Type（鍵名小寫）和 Authorization
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("content-type", "text/plain;charset=UTF-8");
        headers.put("Authorization", "Bearer abc");

        // 呼叫：請求方式寫成小寫 post
        executor.execute(base + "/echo", "post", headers, "hello");

        // 斷言：請求方式、請求體與請求頭
        assertEquals("POST", lastMethod.get()); // 請求方式不區分大小寫
        assertEquals("hello", lastBody.get());
        assertTrue(lastHeaders.get().getFirst("Content-Type").startsWith("text/plain"), lastHeaders.get().getFirst("Content-Type"));
        assertEquals("Bearer abc", lastHeaders.get().getFirst("Authorization"));
        // Content-Type 由請求體攜帶，只出現一次
        assertEquals(1, lastHeaders.get().get("Content-Type").size());
    }

    @Test
    public void testPost_nullBody_sendsEmpty() {
        // 呼叫：POST 不帶請求體
        executor.execute(base + "/echo", "POST", null, null);

        // 斷言：傳送空請求體
        assertEquals("", lastBody.get());
    }

    @Test
    public void testOtherMethods_bodyOnlyForPostPutPatch() {
        // 呼叫，並斷言：PUT 帶請求體
        executor.execute(base + "/echo", "PUT", null, "p");
        assertEquals("PUT", lastMethod.get());
        assertEquals("p", lastBody.get());

        // 呼叫，並斷言：PATCH 帶請求體
        executor.execute(base + "/echo", "PATCH", null, "q");
        assertEquals("PATCH", lastMethod.get());
        assertEquals("q", lastBody.get());

        // DELETE、OPTIONS、TRACE、HEAD 不帶請求體（源的 DELETE 帶請求體，已確認保持不帶）
        executor.execute(base + "/echo", " delete ", null, "ignored");
        assertEquals("DELETE", lastMethod.get());
        assertEquals("", lastBody.get());
        for (String method : new String[]{"OPTIONS", "TRACE", "HEAD"}) {
            executor.execute(base + "/echo", method, null, "ignored");
            assertEquals(method, lastMethod.get());
            assertEquals("", lastBody.get());
        }
    }

    @Test
    public void testBodyMethods_blankOrNullContentType_usesDefault() {
        // 空白、null 的 Content-Type 同沒有設定：POST、PUT、PATCH 都按預設 text/plain;charset=UTF-8 傳送，不拋 NPE
        for (String method : new String[]{"POST", "PUT", "PATCH"}) {
            for (String contentType : new String[]{"", "   ", null}) {
                // 準備引數：Content-Type 為空串、空白或 null
                Map<String, String> headers = new LinkedHashMap<>();
                headers.put("Content-Type", contentType);
                // 呼叫
                Object result = executor.execute(base + "/echo", method, headers, "中文");

                // 斷言：按預設 text/plain;charset=UTF-8 傳送，Content-Type 只出現一次
                assertEquals(echoResult("null"), result, method + " [" + contentType + "]");
                assertEquals(method, lastMethod.get());
                assertEquals("中文", lastBody.get());
                assertEquals("text/plain;charset=UTF-8", lastHeaders.get().getFirst("Content-Type"));
                assertEquals(1, lastHeaders.get().get("Content-Type").size());
            }
        }
    }

    @Test
    public void testHeaders_nullValueAndBlankName() {
        // 準備引數
        // null 值按空串傳送；null、空、空白名稱的請求頭跳過，不拋異常
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put(null, "a");
        headers.put("", "b");
        headers.put("  ", "c");
        headers.put("X-Null", null);
        headers.put("X-Token", "t");
        for (String method : new String[]{"GET", "POST", "PUT", "PATCH", "DELETE"}) {
            // 呼叫
            executor.execute(base + "/echo", method, headers, "x");

            // 斷言：null 值按空串傳送，名稱為空的請求頭被跳過
            assertEquals(method, lastMethod.get());
            assertEquals("", lastHeaders.get().getFirst("X-Null"));
            assertEquals("t", lastHeaders.get().getFirst("X-Token"));
            assertFalse(lastHeaders.get().containsValue(Collections.singletonList("a")));
            assertFalse(lastHeaders.get().containsValue(Collections.singletonList("b")));
            assertFalse(lastHeaders.get().containsValue(Collections.singletonList("c")));
        }
    }

    @Test
    public void testResponse_emptyAndCharset() {
        // 呼叫，並斷言
        // 沒有響應體為 null（源的 executeHttp 再轉成一個空物件）
        assertNull(executor.execute(base + "/status204", "GET", null, null));
        assertNull(executor.execute(base + "/jsonEmpty", "GET", null, null));
        assertNull(executor.execute(base + "/noContentTypeEmpty", "GET", null, null));
        // 呼叫，並斷言
        // 按 Content-Type 的字符集解碼：JSON 由 Jackson 解碼，指定 String 時由 StringHttpMessageConverter 解碼
        assertEquals(Collections.singletonMap("a", "中文"), executor.execute(base + "/gbkJson", "GET", null, null));
        assertEquals("中文", executor.execute(base + "/gbk", "GET", null, null, String.class));
    }

    @Test
    public void testResponse_jsonByContentType_likeRestTemplateObject() {
        // 呼叫，並斷言
        // 同源 restTemplate.exchange(..., Object.class)：application/json、application/*+json 由 Jackson 轉換
        assertEquals(Arrays.asList(Collections.singletonMap("a", 1), Collections.singletonMap("a", 2)),
                executor.execute(base + "/jsonArray", "GET", null, null));
        assertEquals(Collections.singletonMap("a", 1), executor.execute(base + "/plusJson", "GET", null, null));
        // 標量原樣，JSON 的 null 為 null
        assertEquals(123, executor.execute(base + "/jsonNumber", "GET", null, null));
        assertEquals("abc", executor.execute(base + "/jsonString", "GET", null, null));
        assertEquals(true, executor.execute(base + "/jsonBoolean", "GET", null, null));
        assertNull(executor.execute(base + "/jsonNull", "GET", null, null));
        // 同源 Elasticsearch SQL 按 JSONObject 接收
        assertEquals(1, executor.execute(base + "/plusJson", "GET", null, null, JSONObject.class).getIntValue("a"));
    }

    @Test
    public void testResponse_stringType_readsAnyContentType() {
        // 呼叫：按 String 接收（HTTP 資料集的請求頭 Accept 含 text 時這樣取），text/plain、沒有 Content-Type 的 JSON 內容原樣返回
        assertEquals("{\"a\":1}", executor.execute(base + "/textJson", "GET", null, null, String.class));
        assertEquals("{\"a\":1}", executor.execute(base + "/noContentType", "GET", null, null, String.class));
    }

    @Test
    public void testAcceptsText() {
        // 呼叫，並斷言：有 q 大於 0 的 text 型別才允許，請求頭名稱不區分大小寫
        assertTrue(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "text/html")));
        assertTrue(AjHttpExecutor.acceptsText(Collections.singletonMap("accept", "TEXT/PLAIN; charset=UTF-8")));
        assertTrue(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "application/json, text/plain;q=0.5, */*")));
        assertTrue(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "text/*")));
        // 呼叫，並斷言：沒有 Accept、非 text 型別、*/*、名稱或子型別裡含 text 的、q=0 的都不允許
        assertFalse(AjHttpExecutor.acceptsText(null));
        assertFalse(AjHttpExecutor.acceptsText(Collections.emptyMap()));
        assertFalse(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "")));
        assertFalse(AjHttpExecutor.acceptsText(Collections.singletonMap("X-Accept", "text/html")));
        assertFalse(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "application/json")));
        assertFalse(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "*/*")));
        assertFalse(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "application/x-text")));
        assertFalse(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "textual/html")));
        assertFalse(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "text/html;q=0")));
        assertFalse(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "text/html;q=0.0, application/json")));
        // 呼叫，並斷言：Accept 不合法同沒有設定
        assertFalse(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "text")));
        assertFalse(AjHttpExecutor.acceptsText(Collections.singletonMap("Accept", "text/html;q=abc")));
    }

    @Test
    public void testAcceptText_textHtmlJson_readAsStringWithSameHeaders() {
        // 準備引數：資料集取數、資料來源測試連線用的同一份請求頭
        Map<String, String> headers = Collections.singletonMap("Accept", "text/html");
        assertTrue(AjHttpExecutor.acceptsText(headers));

        // 呼叫：允許文字時按 String 接收；斷言：text/html 返回的 JSON 原樣取到（UTF-8 解碼），Accept 原樣發出
        assertEquals("[{\"a\":\"中\"},{\"a\":2}]", executor.execute(base + "/textHtmlJson", "GET", headers, null, String.class));
        assertEquals("text/html", lastHeaders.get().getFirst("Accept"));
        // 呼叫：登入頁按 String 也能讀到（是否 JSON 由資料集解析判斷）
        assertEquals("<html><body>login</body></html>", executor.execute(base + "/loginPage", "GET", headers, null, String.class));
        // 呼叫，並斷言：同一介面不允許文字時（同源按 Object 接收）無法轉換
        assertServiceExceptionCode(() -> executor.execute(base + "/textHtmlJson", "GET", null, null), AJ_DATA_SOURCE_CONNECTION_FAILED);
    }

    @Test
    public void testResponse_notJsonContentType_failsLikeRestTemplate() {
        // 同源：只有 Jackson 能讀 Object；text/plain（即使內容是 JSON）、沒有 Content-Type 但有內容、源沒有的 YAML 都無法轉換
        // 準備引數：請求路徑，以及錯誤資訊中應出現的響應 Content-Type
        String[][] cases = {
                {"/textJson", "text/plain"},
                {"/noContentType", "application/octet-stream"},
                {"/yaml", "application/yaml"},
                {"/redirect302NoLocation", "text/plain"},
        };
        for (String[] item : cases) {
            // 呼叫，並斷言異常：無法轉換，錯誤資訊不帶請求地址
            ServiceException ex = assertServiceExceptionCode(() -> executor.execute(base + item[0], "GET", null, null), AJ_DATA_SOURCE_CONNECTION_FAILED);
            assertTrue(ex.getMessage().contains("no suitable HttpMessageConverter found for response type [class java.lang.Object]"
                    + " and content type [" + item[1] + "]"), ex.getMessage());
            assertFalse(ex.getMessage().contains("127.0.0.1"), "錯誤資訊不帶地址：" + ex.getMessage());
        }
        // Elasticsearch SQL 的 JSONObject：JSON 陣列無法轉換
        ServiceException ex = assertServiceExceptionCode(() -> executor.execute(base + "/jsonArray", "GET", null, null, JSONObject.class), AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertTrue(ex.getMessage().contains("Error while extracting response for type [" + JSONObject.class + "]"), ex.getMessage());
    }

    @Test
    public void testResponse_badJson_failsWithCause() {
        // 呼叫，並斷言異常：JSON 不完整
        ServiceException ex = assertServiceExceptionCode(() -> executor.execute(base + "/badJson", "GET", null, null), AJ_DATA_SOURCE_CONNECTION_FAILED);
        // RestTemplate 的資訊附上 Jackson 的原因（同 Spring 5 的 nested exception）
        assertTrue(ex.getMessage().contains("Error while extracting response for type [class java.lang.Object] and content type [application/json]"),
                ex.getMessage());
        assertTrue(ex.getMessage().contains("Unexpected end-of-input"), ex.getMessage());
    }

    @Test
    public void testResponse_exactlyAtLimit() {
        // 呼叫，並斷言：響應體恰好等於上限 1024 位元組，不報錯
        assertEquals(1024, executor.execute(base + "/exact", "GET", null, null, String.class).length());
    }

    // ========== 失敗 ==========

    @Test
    public void testNon2xx_throws() {
        // 呼叫，並斷言異常
        // 同 Spring 5 的格式「狀態碼 狀態描述: "響應體"」，空白被壓縮；不帶請求地址（Spring 6 的資訊帶地址）
        ServiceException ex = assertServiceExceptionCode(() -> executor.execute(base + "/status404", "GET", null, null), AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertTrue(ex.getMessage().endsWith("404 Not Found: \"not found here\""), ex.getMessage());
        assertFalse(ex.getMessage().contains("127.0.0.1"), ex.getMessage());

        // 呼叫，並斷言異常：500 且響應體很長，錯誤資訊被截斷
        ServiceException ex500 = assertServiceExceptionCode(() -> executor.execute(base + "/status500", "GET", null, null), AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertTrue(ex500.getMessage().contains("500 Internal Server Error: \"eee"), ex500.getMessage());
        assertTrue(ex500.getMessage().length() < 400, "錯誤體被截斷：" + ex500.getMessage().length());
    }

    @Test
    public void testRedirect_getFollowedLikeHttpClient4() {
        // 呼叫，並斷言：GET 對 301、302、303、307、308 都跟隨到目標地址
        for (String path : new String[]{"/redirect", "/redirect301", "/redirect303", "/redirect307", "/redirect308"}) {
            assertEquals("target-GET", executor.execute(base + path, "GET", null, null, String.class), path);
        }
        // 斷言：目標地址共被訪問 5 次
        assertEquals(5, targetHits.get());
    }

    @Test
    public void testRedirect_postOnlyFollows303AsGet() {
        // 303：改為 GET 跟隨
        assertEquals("target-GET", executor.execute(base + "/redirect303", "POST", null, "x", String.class));
        assertEquals(1, targetHits.get());
        // 301、302、307、308：POST 不跟隨，按普通響應返回空內容（null），不報錯（RestTemplate 只把 4xx、5xx 當錯誤）
        for (String path : new String[]{"/redirect", "/redirect301", "/redirect307", "/redirect308"}) {
            assertNull(executor.execute(base + path, "POST", null, "x"), path);
        }
        // 斷言：未跟隨的請求沒有再訪問目標地址
        assertEquals(1, targetHits.get());
    }

    @Test
    public void testRetry_ioExceptionRetriedTwiceIncludingPost() throws Exception {
        // 服務端收到請求後直接斷開，客戶端得到 NoHttpResponseException（IO 異常），同源重試 2 次，共 3 次
        // 準備引數：本地 ServerSocket，收到請求後直接斷開，統計接受的連線數
        AtomicInteger accepted = new AtomicInteger();
        try (ServerSocket socket = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))) {
            Thread acceptor = new Thread(() -> {
                while (!socket.isClosed()) {
                    try (java.net.Socket client = socket.accept()) {
                        accepted.incrementAndGet();
                        client.getInputStream().read(new byte[1024]);
                    } catch (IOException ignored) {
                        // 關閉時退出
                    }
                }
            });
            acceptor.setDaemon(true);
            acceptor.start();
            String url = "http://127.0.0.1:" + socket.getLocalPort() + "/x";

            // 呼叫，並斷言異常：POST 也重試 2 次
            assertServiceExceptionCode(() -> executor.execute(url, "POST", null, "x"), AJ_DATA_SOURCE_CONNECTION_FAILED);
            // 斷言：共接受 3 次連線
            assertEquals(3, accepted.get());

            // 準備引數：重試次數設為 0，重建執行器
            properties.getHttp().setRetryTimes(0);
            rebuild();
            accepted.set(0);
            // 呼叫，並斷言異常：不重試
            assertServiceExceptionCode(() -> executor.execute(url, "GET", null, null), AJ_DATA_SOURCE_CONNECTION_FAILED);
            // 斷言：只接受 1 次連線
            assertEquals(1, accepted.get());
        }
    }

    @Test
    public void testResponseSize_unlimitedByDefault() {
        // 準備引數：使用預設配置（不限制響應大小）
        properties = new AjReportProperties();
        assertEquals(0, properties.getHttp().getMaxResponseBytes());
        rebuild();
        // 呼叫，並斷言：2000 位元組的響應正常返回
        assertEquals(2000, executor.execute(base + "/big", "GET", null, null, String.class).length());
    }

    @Test
    public void testResponseTooLarge() {
        // 呼叫，並斷言異常：響應超過上限 1024
        ServiceException ex = assertServiceExceptionCode(() -> executor.execute(base + "/big", "GET", null, null, String.class), AJ_HTTP_RESPONSE_TOO_LARGE);
        // 斷言：錯誤資訊含上限值
        assertTrue(ex.getMessage().contains("1024"), ex.getMessage());
        // Jackson 轉換中、無法轉換（RestTemplate 讀出響應體放進異常）、非 2xx（錯誤處理讀響應體）同樣受限
        assertServiceExceptionCode(() -> executor.execute(base + "/bigJson", "GET", null, null), AJ_HTTP_RESPONSE_TOO_LARGE);
        assertServiceExceptionCode(() -> executor.execute(base + "/big", "GET", null, null), AJ_HTTP_RESPONSE_TOO_LARGE);
        assertServiceExceptionCode(() -> executor.execute(base + "/bigerror", "GET", null, null), AJ_HTTP_RESPONSE_TOO_LARGE);
        assertNoLeasedConnection();
        // 超限後連線池仍可用
        assertEquals(1024, executor.execute(base + "/exact", "GET", null, null, String.class).length());
        assertNoLeasedConnection();
    }

    @Test
    public void testResponseTooLarge_chunkedJsonCountsWholeBody() {
        // 呼叫，並斷言異常
        // Jackson 讀完 {"a":1} 就停，剩餘空白原本在關閉響應時才讀掉：按完整響應體計算，超限報錯，超限的連線關閉不復用
        assertServiceExceptionCode(() -> executor.execute(base + "/chunkedPaddedJson", "GET", null, null), AJ_HTTP_RESPONSE_TOO_LARGE);
        assertNoLeasedConnection();
        assertEquals(0, connectionManager().getTotalStats().getAvailable());
        // 不超限的分塊響應正常轉換，連線歸還連線池
        assertEquals(Collections.singletonMap("a", 1), executor.execute(base + "/chunkedSmallJson", "GET", null, null));
        assertNoLeasedConnection();
        assertEquals(1, connectionManager().getTotalStats().getAvailable());
    }

    @Test
    public void testResponseTooLarge_gzipCountsDecompressedBody() {
        // 呼叫，並斷言異常
        // 按解壓之後的大小計算
        assertServiceExceptionCode(() -> executor.execute(base + "/gzipBig", "GET", null, null), AJ_HTTP_RESPONSE_TOO_LARGE);
        assertNoLeasedConnection();
        // 不超限的壓縮響應正常解壓、轉換，連線歸還連線池
        assertEquals(Collections.singletonMap("zipped", true), executor.execute(base + "/gzip", "GET", null, null));
        assertNoLeasedConnection();
        assertEquals(1, connectionManager().getTotalStats().getAvailable());
    }

    // ========== 長連線保持時間 ==========

    @Test
    public void testKeepAliveStrategy_priorityLikeAj() {
        // 準備引數：目標主機 API.Example.com 配置 5 秒，路由主機寫成 api.example.COM
        AjReportProperties.Http http = new AjReportProperties.Http();
        http.getKeepAliveTargetHost().put("API.Example.com", 5);
        AjHttpExecutor.AjKeepAliveStrategy strategy = new AjHttpExecutor.AjKeepAliveStrategy(http);
        HttpClientContext context = HttpClientContext.create();
        context.setRoute(new HttpRoute(new HttpHost("http", "api.example.COM", 80)));
        // 呼叫，並斷言：按優先順序逐條驗證
        // 1. 響應頭 Keep-Alive 的 timeout 優先（引數名不區分大小寫）；不合法時跳過
        BasicHttpResponse withTimeout = new BasicHttpResponse(200);
        withTimeout.addHeader("Keep-Alive", "max=100, Timeout=7");
        assertEquals(7, strategy.getKeepAliveDuration(withTimeout, context).toSeconds());
        BasicHttpResponse invalidTimeout = new BasicHttpResponse(200);
        invalidTimeout.addHeader("Keep-Alive", "timeout=abc");
        assertEquals(5, strategy.getKeepAliveDuration(invalidTimeout, context).toSeconds());
        // 2. 目標主機的配置，主機名不區分大小寫
        assertEquals(5, strategy.getKeepAliveDuration(new BasicHttpResponse(200), context).toSeconds());
        // 3. 其他主機、沒有路由時用預設 60 秒
        HttpClientContext otherContext = HttpClientContext.create();
        otherContext.setRoute(new HttpRoute(new HttpHost("http", "other.example.com", 80)));
        assertEquals(60, strategy.getKeepAliveDuration(new BasicHttpResponse(200), otherContext).toSeconds());
        assertEquals(60, strategy.getKeepAliveDuration(new BasicHttpResponse(200), HttpClientContext.create()).toSeconds());
    }

    @Test
    public void testKeepAlive_appliedToPooledConnections() throws InterruptedException {
        // 呼叫，並斷言：分三段驗證連線保持時間
        // 1. 預設 60 秒：1.5 秒後連線仍在池裡
        executor.execute(base + "/echo", "GET", null, null);
        Thread.sleep(1500);
        connectionManager().closeExpired();
        assertEquals(1, connectionManager().getTotalStats().getAvailable());

        // 2. 目標主機配置 1 秒：到期後關閉
        properties.getHttp().getKeepAliveTargetHost().put("127.0.0.1", 1);
        rebuild();
        executor.execute(base + "/echo", "GET", null, null);
        assertEquals(1, connectionManager().getTotalStats().getAvailable());
        Thread.sleep(1500);
        connectionManager().closeExpired();
        assertEquals(0, connectionManager().getTotalStats().getAvailable());

        // 3. 響應頭 timeout=1 優先於目標主機配置的 60 秒
        properties.getHttp().getKeepAliveTargetHost().put("127.0.0.1", 60);
        rebuild();
        executor.execute(base + "/keepAliveHeader", "GET", null, null, String.class);
        assertEquals(1, connectionManager().getTotalStats().getAvailable());
        Thread.sleep(1500);
        connectionManager().closeExpired();
        assertEquals(0, connectionManager().getTotalStats().getAvailable());
    }

    @Test
    public void testInvalidUrl_rejected() {
        // 呼叫，並斷言異常：地址為 null、空白、不是完整 URL
        assertServiceExceptionCode(() -> executor.execute(null, "GET", null, null), AJ_PARAM_REQUIRED);
        assertServiceExceptionCode(() -> executor.execute(" ", "GET", null, null), AJ_PARAM_REQUIRED);
        assertServiceExceptionCode(() -> executor.execute("/echo", "GET", null, null), AJ_DATA_SOURCE_CONFIG_INVALID);
        // 斷言：請求沒有發出
        assertEquals(0, allHits.get());
    }

    @Test
    public void testUrl_illegalCharsEncodedLikeRestTemplate() {
        // 呼叫，並斷言
        // 未編碼的空格、中文由執行器編碼；已編碼的 %XX 保持不變
        assertEquals(echoResult("q=%E4%B8%AD%20%E6%96%87&r=%E4%B8%AD&s=100%25"),
                executor.execute(base + "/echo?q=中 文&r=%E4%B8%AD&s=100%", "GET", null, null));
        assertEquals("http://h/a%20b?x=%22y%22", AjHttpExecutor.encodeIllegalChars("http://h/a b?x=\"y\""));
        assertEquals("http://h/%F0%9F%98%80", AjHttpExecutor.encodeIllegalChars("http://h/😀"));
        assertEquals("http://h/x?a=1&b=2", AjHttpExecutor.encodeIllegalChars("http://h/x?a=1&b=2"));
        // % 後面是全形數字：不是合法的 %XX，% 編碼為 %25，全形數字按 UTF-8 編碼
        assertEquals("http://h/%25%EF%BC%90%EF%BC%91", AjHttpExecutor.encodeIllegalChars("http://h/%０１"));
    }

    @Test
    public void testMethodNotAllowed() {
        // 同 Spring HttpMethod.valueOf：只認 GET、HEAD、POST、PUT、PATCH、DELETE、OPTIONS、TRACE
        // 呼叫，並斷言異常：不支援的請求方式
        for (String method : new String[]{"CONNECT", "FOO", "", null, "GET POST"}) {
            assertServiceExceptionCode(() -> executor.execute(base + "/echo", method, null, null), AJ_DATA_SOURCE_CONFIG_INVALID);
        }
        // 斷言：請求沒有發出
        assertEquals(0, allHits.get());
    }

    @Test
    public void testInvalidContentType_rejectedBeforeRequest() {
        // 呼叫，並斷言異常：Content-Type 的字符集非法，請求發出前就被拒絕
        assertServiceExceptionCode(() -> executor.execute(base + "/echo", "POST", Collections.singletonMap("Content-Type", "a;charset=nope-x"), "x"), AJ_DATA_SOURCE_CONFIG_INVALID);
        // 斷言：請求沒有發出
        assertEquals(0, allHits.get());
    }

    @Test
    public void testConnectionRefused() throws IOException {
        // 準備引數：取一個已關閉的本地埠
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            closedPort = socket.getLocalPort();
        }
        // 呼叫，並斷言異常：連線被拒絕
        ServiceException ex = assertServiceExceptionCode(() -> executor.execute("http://127.0.0.1:" + closedPort + "/x?token=secret", "GET", null, null), AJ_DATA_SOURCE_CONNECTION_FAILED);
        // 只取 IO 異常本身的資訊，不帶 RestTemplate 資訊裡的地址（可能有權杖）
        assertFalse(ex.getMessage().contains("secret"), ex.getMessage());
        assertFalse(ex.getMessage().contains("I/O error on GET request"), ex.getMessage());
    }

    @Test
    public void testReadTimeout() {
        // 準備引數：讀取超時設為 300 毫秒，重建執行器
        properties.getHttp().setReadTimeoutMs(300);
        rebuild();

        // 呼叫，並斷言異常：/slow 響應超時
        assertServiceExceptionCode(() -> executor.execute(base + "/slow", "GET", null, null), AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertEquals(1, allHits.get(), "讀取超時不重試");
    }

    @Test
    public void testNon2xx_notRetried() {
        // 呼叫，並斷言異常
        // 同 HttpClient 4：不按狀態碼重試，4xx、5xx 各只請求一次
        assertServiceExceptionCode(() -> executor.execute(base + "/status404", "GET", null, null), AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertEquals(1, allHits.get());
        assertServiceExceptionCode(() -> executor.execute(base + "/status500", "POST", null, "x"), AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertEquals(2, allHits.get());
    }

    @Test
    public void testRetry_recoversOnSecondAttempt() throws Exception {
        // 第一次連線收到請求後直接斷開（IO 異常），第二次正常響應：重試後成功
        // 準備引數：本地 ServerSocket，第一次連線直接斷開，第二次起返回 200
        AtomicInteger accepted = new AtomicInteger();
        try (ServerSocket socket = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))) {
            Thread acceptor = new Thread(() -> {
                while (!socket.isClosed()) {
                    try (java.net.Socket client = socket.accept()) {
                        int n = accepted.incrementAndGet();
                        client.getInputStream().read(new byte[4096]);
                        if (n >= 2) {
                            client.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: 9\r\n"
                                    + "Connection: close\r\n\r\nrecovered").getBytes(StandardCharsets.US_ASCII));
                            client.getOutputStream().flush();
                        }
                    } catch (IOException ignored) {
                        // 關閉時退出
                    }
                }
            });
            acceptor.setDaemon(true);
            acceptor.start();
            String url = "http://127.0.0.1:" + socket.getLocalPort() + "/x";

            // 呼叫，並斷言：重試後成功
            assertEquals("recovered", executor.execute(url, "POST", null, "x", String.class));
            // 斷言：共接受 2 次連線
            assertEquals(2, accepted.get());
        }
    }

    @Test
    public void testRetryStrategy_sameAsDefaultHttpRequestRetryHandler() {
        // 準備引數：最多重試 2 次的策略，一個已傳送的 POST 請求
        AjHttpExecutor.AjRetryStrategy strategy = new AjHttpExecutor.AjRetryStrategy(2);
        org.apache.hc.core5.http.HttpRequest request = new org.apache.hc.client5.http.classic.methods.HttpPost("http://127.0.0.1/x");
        // 不重試：連線被拒、域名解析失敗、SSL 異常、超時（InterruptedIOException 及其子類）
        IOException[] nonRetriable = {
                new java.net.ConnectException("refused"),
                new java.net.UnknownHostException("no.such.host"),
                new javax.net.ssl.SSLException("ssl"),
                new javax.net.ssl.SSLHandshakeException("handshake"),
                new java.io.InterruptedIOException("interrupted"),
                new java.net.SocketTimeoutException("timeout"),
                new org.apache.hc.client5.http.ConnectTimeoutException("connect timeout"),
        };
        for (IOException ex : nonRetriable) {
            assertFalse(strategy.retryRequest(request, ex, 1, null), ex.getClass().getName());
        }
        // 其他 IO 異常重試，含已傳送的 POST；第 3 次執行後不再重試
        IOException[] retriable = {
                new IOException("reset"),
                new java.net.SocketException("Connection reset"),
                new org.apache.hc.core5.http.NoHttpResponseException("no response"),
        };
        for (IOException ex : retriable) {
            assertTrue(strategy.retryRequest(request, ex, 1, null), ex.getClass().getName());
            assertTrue(strategy.retryRequest(request, ex, 2, null), ex.getClass().getName());
            assertFalse(strategy.retryRequest(request, ex, 3, null), ex.getClass().getName());
        }
        // 斷言：重試次數為 0 時不重試
        assertFalse(new AjHttpExecutor.AjRetryStrategy(0).retryRequest(request, new IOException("reset"), 1, null));
        // 不按響應重試
        org.apache.hc.core5.http.message.BasicHttpResponse response = new org.apache.hc.core5.http.message.BasicHttpResponse(503);
        assertFalse(strategy.retryRequest(response, 1, null));
        assertEquals(0, strategy.getRetryInterval(response, 1, null).toMilliseconds());
    }

    @Test
    public void testRedirect_302WithoutLocation_returnsBody() {
        // 呼叫，並斷言
        // 同 HttpClient 4.5：302 沒有 Location 不跟隨，按普通響應返回
        assertEquals("moved-without-location", executor.execute(base + "/redirect302NoLocation", "GET", null, null, String.class));
        assertEquals("moved-without-location", executor.execute(base + "/redirect302NoLocation", "POST", null, "x", String.class));
        // 斷言：兩次請求都已發出，且沒有跟隨到目標地址
        assertEquals(2, allHits.get());
        assertEquals(0, targetHits.get());
    }

    @Test
    public void testRedirect_headPutPatchDelete() {
        // 呼叫，並斷言
        // HEAD 同 GET：跟隨 301、302、307、308、303，跟隨後仍為 HEAD
        for (String path : new String[]{"/redirect", "/redirect301", "/redirect303", "/redirect307", "/redirect308"}) {
            assertNull(executor.execute(base + path, "HEAD", null, null, String.class), path);
            assertEquals("HEAD", lastMethod.get(), path);
        }
        assertEquals(5, targetHits.get());
        // PUT、PATCH、DELETE：只有 303 改為 GET 跟隨，其他 3xx 按普通響應返回
        for (String method : new String[]{"PUT", "PATCH", "DELETE"}) {
            targetHits.set(0);
            assertEquals("target-GET", executor.execute(base + "/redirect303", method, null, "x", String.class), method);
            assertEquals(1, targetHits.get(), method);
            for (String path : new String[]{"/redirect", "/redirect301", "/redirect307", "/redirect308"}) {
                assertNull(executor.execute(base + path, method, null, "x", String.class), method + " " + path);
            }
            assertEquals(1, targetHits.get(), method);
        }
    }

    @Test
    public void testSetCookie_notSentBack() {
        // 呼叫，並斷言
        // 與源的差異：不儲存 Cookie，避免串到其他使用者的請求
        assertEquals("cookie-set", executor.execute(base + "/setcookie", "GET", null, null, String.class));
        executor.execute(base + "/echo", "GET", null, null);
        assertNull(lastHeaders.get().getFirst("Cookie"));
        // 重定向鏈內同樣不帶上一跳的 Cookie
        executor.execute(base + "/setcookieRedirect", "GET", null, null);
        assertEquals("GET", lastMethod.get());
        assertNull(lastHeaders.get().getFirst("Cookie"));
        // 呼叫方顯式傳的 Cookie 原樣傳送
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Cookie", "own=1");
        executor.execute(base + "/echo", "GET", headers, null);
        assertEquals("own=1", lastHeaders.get().getFirst("Cookie"));
    }

    @Test
    public void testSystemProxy_notUsed() {
        // 準備引數
        // 同源：直連配置的地址，不按系統代理設定走 HTTP 代理。系統 ProxySelector 指向不可達的 HTTP 代理，請求仍直達本機服務，
        // 且沒有按 http/https 地址查詢過它（JDK Socket 自身會按 socket:// 查詢 SOCKS 代理，源的 HttpClient 4 也一樣，不在此列）
        java.util.List<String> schemes = new java.util.concurrent.CopyOnWriteArrayList<>();
        java.net.ProxySelector original = java.net.ProxySelector.getDefault();
        java.net.ProxySelector.setDefault(new java.net.ProxySelector() {

            @Override
            public java.util.List<java.net.Proxy> select(java.net.URI uri) {
                schemes.add(uri.getScheme());
                return Collections.singletonList(new java.net.Proxy(java.net.Proxy.Type.HTTP,
                        new InetSocketAddress("127.0.0.1", 9)));
            }

            @Override
            public void connectFailed(java.net.URI uri, java.net.SocketAddress sa, IOException ioe) {
            }

        });
        try {
            rebuild();
            // 呼叫，並斷言：直連本機服務，不走系統代理
            assertEquals(echoResult("null"), executor.execute(base + "/echo", "GET", null, null));
            // 斷言：沒有按 http、https 地址查詢過系統代理
            assertFalse(schemes.contains("http") || schemes.contains("https"), schemes.toString());
            assertEquals(1, allHits.get());
        } finally {
            java.net.ProxySelector.setDefault(original);
        }
    }

    // ========== 域名 ==========

    @Test
    public void testDomain_resolvedByDefaultDns() {
        // 呼叫，並斷言：大小寫不同的域名 LocalHost 經預設 DNS 解析後可存取
        assertEquals(echoResult("null"), executor.execute("http://LocalHost:" + port + "/echo", "GET", null, null));
        assertEquals(1, allHits.get());
    }

    // ========== HTTPS：自簽名證書 ==========

    private static final char[] STORE_PASSWORD = "aj-test-only".toCharArray();

    @Test
    public void testHttps_selfSignedTrustedByDefault(@TempDir Path tempDir) throws Exception {
        // 準備引數：同源 HttpClientConfig，預設信任所有證書、不驗證主機名
        AtomicInteger hits = new AtomicInteger();
        String httpsBase = startSelfSignedHttpsServer(tempDir, hits);
        assertTrue(properties.getHttp().isTrustAllSsl());

        // 呼叫，並斷言：text/plain 按字串讀取
        assertEquals("secure-ok", executor.execute(httpsBase + "/x", "GET", null, null, String.class));
        assertEquals("secure-ok", executor.execute(httpsBase + "/y", "POST", null, "x", String.class));
        assertEquals(2, hits.get());
    }

    @Test
    public void testHttps_selfSignedRejectedWhenTrustAllDisabled(@TempDir Path tempDir) throws Exception {
        // 準備引數
        AtomicInteger hits = new AtomicInteger();
        String httpsBase = startSelfSignedHttpsServer(tempDir, hits);
        properties.getHttp().setTrustAllSsl(false);
        rebuild();

        // 呼叫，並斷言：證書不受信任，SSL 握手失敗，不重試，請求不會到達服務端
        ServiceException ex = assertServiceExceptionCode(() -> executor.execute(httpsBase + "/x", "GET", null, null), AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertNotNull(ex.getMessage());
        assertEquals(0, hits.get());
    }

    /**
     * 起一個自簽名證書的本地 HTTPS 服務，只在 HTTPS 用例裡呼叫，由 {@link #tearDown()} 停止。
     * 證書用目前 JDK 的 keytool 生成，主機名故意與訪問地址 127.0.0.1 不一致
     *
     * @return 訪問地址
     */
    private String startSelfSignedHttpsServer(Path tempDir, AtomicInteger hits) throws Exception {
        Path keystore = tempDir.resolve("self-signed.p12");
        String keytool = System.getProperty("java.home") + File.separator + "bin" + File.separator + "keytool";
        List<String> command = Arrays.asList(keytool, "-genkeypair", "-alias", "aj", "-keyalg", "RSA", "-keysize", "2048",
                "-dname", "CN=aj-self-signed.invalid", "-validity", "2", "-storetype", "PKCS12",
                "-keystore", keystore.toString(), "-storepass", new String(STORE_PASSWORD), "-keypass", new String(STORE_PASSWORD));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        assertTrue(process.waitFor(60, TimeUnit.SECONDS), "keytool 超時");
        assertEquals(0, process.exitValue(), "keytool 生成證書失敗");

        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = Files.newInputStream(keystore)) {
            store.load(in, STORE_PASSWORD);
        }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(store, STORE_PASSWORD);
        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(kmf.getKeyManagers(), null, null);

        httpsServer = HttpsServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        httpsServer.setHttpsConfigurator(new HttpsConfigurator(sslContext));
        httpsServer.createContext("/", exchange -> {
            hits.incrementAndGet();
            respond(exchange, 200, "text/plain", "secure-ok".getBytes(StandardCharsets.UTF_8));
        });
        httpsServer.start();
        return "https://127.0.0.1:" + httpsServer.getAddress().getPort();
    }

    // ========== 靜態方法 ==========

    @Test
    public void testAllowedMethodHelpers() {
        // 呼叫，並斷言：請求方式不區分大小寫、忽略首尾空白，CONNECT、null、空串不允許，共 8 種
        assertTrue(AjHttpExecutor.isAllowedMethod("get"));
        assertTrue(AjHttpExecutor.isAllowedMethod(" POST "));
        assertTrue(AjHttpExecutor.isAllowedMethod("Put"));
        assertTrue(AjHttpExecutor.isAllowedMethod("DELETE"));
        assertTrue(AjHttpExecutor.isAllowedMethod("PATCH"));
        assertTrue(AjHttpExecutor.isAllowedMethod("trace"));
        assertFalse(AjHttpExecutor.isAllowedMethod("CONNECT"));
        assertFalse(AjHttpExecutor.isAllowedMethod(null));
        assertFalse(AjHttpExecutor.isAllowedMethod(""));
        assertEquals(8, AjHttpExecutor.allowedMethods().size());
    }

    // ========== 取數：引數替換、結果解析 ==========

    private static Map<String, Object> ctx(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    @Test
    public void testResolveParams_likeAj() {
        // 呼叫，並斷言：空文字、空上下文的處理
        assertNull(AjHttpExecutor.resolveParams(ctx(), null));
        assertEquals(" ", AjHttpExecutor.resolveParams(ctx(), " "));
        assertEquals("select 1", AjHttpExecutor.resolveParams(null, "select 1"));
        // 引數不存在、引數為 null、contextData 為 null：都替換成 "null"
        assertEquals("a=null,b=null", AjHttpExecutor.resolveParams(ctx("b", null), "a=${a},b=${b}"));
        assertEquals("a=null", AjHttpExecutor.resolveParams(null, "a=${a}"));
        // 非字串的值按 toString
        assertEquals("a=5,b=true", AjHttpExecutor.resolveParams(ctx("a", 5, "b", true), "a=${a},b=${b}"));
    }


    @Test
    public void testParseHttpResult_nullAndBlank() {
        // 呼叫，並斷言
        // 空響應（響應體為 null 時轉成的 "null"，以及 null、空白）：同非 JSON，返回一個空物件
        for (String text : new String[]{"null", null, "", "   "}) {
            List<JSONObject> data = AjHttpExecutor.parseHttpResult(text);
            assertEquals(1, data.size());
            assertTrue(data.get(0).isEmpty());
        }
    }


    @Test
    public void testParseHttpText_validJsonSameAsObjectResponse() {
        // 呼叫，並斷言：物件一行，物件陣列每個元素一行
        assertEquals(Collections.singletonList(JSON.parseObject("{\"a\":1}")), AjHttpExecutor.parseHttpText(" {\"a\":1} "));
        assertEquals(2, AjHttpExecutor.parseHttpText("[{\"a\":1},{\"a\":2}]").size());
        assertTrue(AjHttpExecutor.parseHttpText("[]").isEmpty());
        // 呼叫，並斷言：字串、數字、布林、null，以及空響應體（null、空串、空白）：同按 Object 接收，一個空物件
        for (String text : new String[]{"\"abc\"", "123", "true", "null", null, "", "  \r\n"}) {
            assertEquals(Collections.singletonList(new JSONObject()), AjHttpExecutor.parseHttpText(text), String.valueOf(text));
        }
        // 呼叫，並斷言：陣列元素不是物件，同 parseHttpResult 按解析失敗
        assertServiceExceptionCode(() -> AjHttpExecutor.parseHttpText("[1,2]"), AJ_DATA_SET_RESULT_PARSE_FAILED);
    }

    @Test
    public void testParseHttpText_lenientJson() {
        // 呼叫，並斷言：同遷移前 fastjson 1.x API 的寬鬆解析，物件的鍵不帶引號、單引號也可以取數
        assertEquals("[{\"amount\":1}]", JSON.toJSONString(AjHttpExecutor.parseHttpText("{amount:1}")));
        assertEquals("[{\"name\":\"a\"},{\"name\":\"b\"}]", JSON.toJSONString(AjHttpExecutor.parseHttpText("[{name:'a'},{name:'b'}]")));
        // 呼叫，並斷言：高精度小數、值為 null 的欄位原樣保留
        JSONObject row = AjHttpExecutor.parseHttpText("{amount:12345678901234567890.123456789,remark:null}").get(0);
        assertEquals(new BigDecimal("12345678901234567890.123456789"), row.get("amount"));
        assertTrue(row.containsKey("remark") && row.get("remark") == null);
        // 呼叫，並斷言異常：不是 JSON、後面有多餘內容的，仍按解析失敗
        assertServiceExceptionCode(() -> AjHttpExecutor.parseHttpText("{amount:1} tail"), AJ_DATA_SET_RESULT_PARSE_FAILED);
        assertServiceExceptionCode(() -> AjHttpExecutor.parseHttpText("<html>login</html>"), AJ_DATA_SET_RESULT_PARSE_FAILED);
    }


    @Test
    public void testParseConfigHeaders() {
        // 呼叫，並斷言
        // 空串、null 文字：沒有請求頭
        assertTrue(AjHttpExecutor.parseConfigHeaders("").isEmpty());
        assertTrue(AjHttpExecutor.parseConfigHeaders(" ").isEmpty());
        assertTrue(AjHttpExecutor.parseConfigHeaders("null").isEmpty());
        // 宿主 JsonUtils 解析：數字、布林轉成字串，null 保留（由 AjHttpExecutor 按空串傳送）
        Map<String, String> headers = AjHttpExecutor.parseConfigHeaders(
                "{\"a\":1,\"b\":true,\"e\":null,\"f\":\"x\",\"g\":1.5}");
        assertEquals("1", headers.get("a"));
        assertEquals("true", headers.get("b"));
        assertTrue(headers.containsKey("e"));
        assertNull(headers.get("e"));
        assertEquals("x", headers.get("f"));
        assertEquals("1.5", headers.get("g"));
        // 巢狀物件、陣列：按 JsonUtils（Jackson）規則不能轉成字串，報解析異常
        assertConfigHeaderParseError("{\"c\":{\"d\":2}}");
        assertConfigHeaderParseError("{\"c\":[1]}");
        // 不是 JSON 物件：直接拋解析異常
        assertConfigHeaderParseError("[1]");
        assertConfigHeaderParseError("x");
        assertConfigHeaderParseError("{\"a\":");
    }

    /**
     * 請求頭由 JsonUtils 解析：失敗時拋 RuntimeException，原因是 Jackson 的解析異常
     */
    private static void assertConfigHeaderParseError(String header) {
        RuntimeException ex = assertThrows(RuntimeException.class, () -> AjHttpExecutor.parseConfigHeaders(header));
        assertInstanceOf(JacksonException.class, ex.getCause(), String.valueOf(ex));
    }

}
