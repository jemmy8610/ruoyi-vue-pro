package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.http;

import cn.hutool.core.io.IoUtil;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceExceptionCode;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjHttpExecutor} 第三方權限驗證的單元測試類
 *
 * 不訪問外網：在本機迴環的隨機埠起一個臨時 HttpServer，同時充當權限驗證介面、業務介面
 *
 * @author 芋道原始碼
 */
public class AjHttpExecutorAuthTest {

    /**
     * 權限驗證介面發放的權杖：測試用的固定文字
     */
    private static final String FIXTURE_TOKEN = "fixture-token-1";
    /**
     * 權限驗證介面失敗時的響應內容，不能出現在錯誤提示裡
     */
    private static final String FIXTURE_ERROR_BODY = "fixture-auth-error-detail";

    private HttpServer server;
    private String base;
    /**
     * 其他地址（同一迴環地址的另一埠，不同源）：重定向的目標，不能收到任何請求
     */
    private HttpServer otherServer;
    private String otherBase;
    private AjHttpExecutor executor;

    private final AtomicInteger tokenHits = new AtomicInteger();
    private final AtomicReference<String> tokenMethod = new AtomicReference<>();
    private final AtomicReference<Headers> tokenHeaders = new AtomicReference<>();
    private final AtomicReference<String> tokenBody = new AtomicReference<>();
    private final AtomicInteger dataHits = new AtomicInteger();
    private final AtomicReference<Headers> dataHeaders = new AtomicReference<>();
    private final AtomicReference<String> dataQuery = new AtomicReference<>();
    private final AtomicReference<String> dataBody = new AtomicReference<>();
    private final AtomicInteger otherHits = new AtomicInteger();

    @BeforeEach
    public void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        otherServer = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        otherBase = "http://127.0.0.1:" + otherServer.getAddress().getPort();
        otherServer.createContext("/", exchange -> {
            otherHits.incrementAndGet();
            IoUtil.readBytes(exchange.getRequestBody());
            if (exchange.getRequestURI().getPath().equals("/token")) {
                respond(exchange, 200, "application/json", "{\"data\":{\"token\":\"" + FIXTURE_TOKEN + "\"}}");
            } else {
                respond(exchange, 200, "application/json", "[{\"a\":1}]");
            }
        });
        otherServer.start();
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String body = new String(IoUtil.readBytes(exchange.getRequestBody()), StandardCharsets.UTF_8);
            if (path.startsWith("/token")) {
                tokenHits.incrementAndGet();
                tokenMethod.set(exchange.getRequestMethod());
                tokenHeaders.set(exchange.getRequestHeaders());
                tokenBody.set(body);
            }
            switch (path) {
                case "/token": // 正常發放權杖
                    respond(exchange, 200, "application/json", "{\"code\":0,\"data\":{\"token\":\"" + FIXTURE_TOKEN + "\"}}");
                    break;
                case "/tokenList": // 權杖在巢狀陣列裡
                    respond(exchange, 200, "application/json",
                            "{\"data\":{\"list\":[{\"token\":\"other\"},{\"token\":\"fixture-token-2\"}]}}");
                    break;
                case "/token401": // 權限驗證失敗
                    respond(exchange, 401, "application/json", "{\"msg\":\"" + FIXTURE_ERROR_BODY + "\"}");
                    break;
                case "/tokenMissing": // 成功響應，但沒有權杖
                    respond(exchange, 200, "application/json", "{\"code\":0,\"data\":{\"msg\":\"" + FIXTURE_ERROR_BODY + "\"}}");
                    break;
                case "/tokenText": // 不是 JSON 響應
                    respond(exchange, 200, "text/html", "<html>" + FIXTURE_ERROR_BODY + "</html>");
                    break;
                case "/tokenRedirect": // 權限驗證介面重定向到其他地址：GET 的 302
                    redirect(exchange, 302, otherBase + "/token");
                    break;
                case "/tokenSeeOther": // 權限驗證介面重定向到其他地址：303，任何請求方式都會被跟隨
                    redirect(exchange, 303, otherBase + "/token");
                    break;
                case "/dataRedirect": // 業務介面重定向到其他地址
                    redirect(exchange, 302, otherBase + "/data");
                    break;
                case "/dataError": // 業務介面失敗，響應體裡有第三方的內容、回顯的權杖
                    respond(exchange, 500, "application/json", "{\"msg\":\"" + FIXTURE_ERROR_BODY + "\",\"echo\":\""
                            + exchange.getRequestHeaders().getFirst("Authorization") + "\"}");
                    break;
                case "/dataText": // 業務介面不是 JSON 響應
                    respond(exchange, 200, "text/html", "<html>" + FIXTURE_ERROR_BODY + "</html>");
                    break;
                case "/dataBadJson": // 業務介面按文字返回的 JSON 不完整
                    respond(exchange, 200, "text/plain", "{\"msg\":\"" + FIXTURE_ERROR_BODY);
                    break;
                case "/data": // 業務介面
                    dataHits.incrementAndGet();
                    dataHeaders.set(exchange.getRequestHeaders());
                    dataQuery.set(exchange.getRequestURI().getRawQuery());
                    dataBody.set(body);
                    respond(exchange, 200, "application/json", "[{\"a\":1},{\"a\":2}]");
                    break;
                default:
                    respond(exchange, 404, "text/plain", "no");
            }
        });
        server.start();
        executor = new AjHttpExecutor(new AjReportProperties());
    }

    @AfterEach
    public void tearDown() {
        executor.destroy();
        server.stop(0);
        otherServer.stop(0);
    }

    private static void respond(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
        exchange.close();
    }

    private static void redirect(HttpExchange exchange, int status, String location) throws IOException {
        exchange.getResponseHeaders().add("Location", location);
        exchange.sendResponseHeaders(status, -1);
        exchange.close();
    }

    /**
     * HTTP 資料來源的連線配置：業務介面 /data，權限驗證介面按 tokenPath 指定
     */
    private JSONObject buildConfig(String dataUrl, String header, String tokenPath) {
        JSONObject config = new JSONObject();
        config.put("apiUrl", dataUrl);
        config.put("method", "GET");
        config.put("header", header);
        config.put("body", "");
        if (tokenPath != null) {
            JSONObject auth = new JSONObject();
            auth.put("apiUrl", base + tokenPath);
            auth.put("method", "POST");
            auth.put("header", "{\"Content-Type\":\"application/json\",\"X-App-Key\":\"fixture-key\"}");
            auth.put("body", "{\"appSecret\":\"fixture-secret\"}");
            auth.put("tokenPath", "data.token");
            auth.put("tokenHeader", "Authorization");
            auth.put("tokenPrefix", "Bearer ");
            config.put("auth", auth);
        }
        return config;
    }

    private static AjDataSourceQuery buildQuery(Map<String, Object> params) {
        return new AjDataSourceQuery().setQuery("{}").setParams(params);
    }

    // ========== 取數 ==========

    @Test
    public void testQuery_authInjectsToken() {
        // 準備引數
        JSONObject config = buildConfig(base + "/data", "{\"X-Biz\":\"1\"}", "/token");

        // 呼叫
        PageResult<JSONObject> result = executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>()));

        // 斷言：權限驗證請求按配置發出
        assertEquals(1, tokenHits.get());
        assertEquals("POST", tokenMethod.get());
        assertEquals("fixture-key", tokenHeaders.get().getFirst("X-App-Key"));
        assertEquals("{\"appSecret\":\"fixture-secret\"}", tokenBody.get());
        // 斷言：業務請求帶上權杖，原有請求頭保留
        assertEquals(1, dataHits.get());
        assertEquals("Bearer " + FIXTURE_TOKEN, dataHeaders.get().getFirst("Authorization"));
        assertEquals("1", dataHeaders.get().getFirst("X-Biz"));
        assertEquals(2, result.getList().size());
    }

    @Test
    public void testQuery_credentialBody_utf8() {
        // 準備引數：權限驗證請求體沒有 Content-Type、有中文；業務請求 POST JSON、有中文
        JSONObject config = buildConfig(base + "/data", "{\"Content-Type\":\"application/json\"}", "/token");
        config.put("method", "POST");
        config.getJSONObject("auth").put("header", "{\"X-App-Key\":\"fixture-key\"}");
        config.getJSONObject("auth").put("body", "name=中文-fixture");

        // 呼叫
        executor.query(1L, AjDataSourceTypeEnum.HTTP, config,
                new AjDataSourceQuery().setQuery("{\"q\":\"中文\"}").setParams(new HashMap<>()));

        // 斷言：權限驗證請求同 StringHttpMessageConverter，預設 text/plain;charset=UTF-8
        assertEquals("name=中文-fixture", tokenBody.get());
        assertEquals("text/plain;charset=UTF-8", tokenHeaders.get().getFirst("Content-Type"));
        // 斷言：業務請求保留原 Content-Type，按 UTF-8 編碼
        assertEquals("{\"q\":\"中文\"}", dataBody.get());
        assertEquals("application/json", dataHeaders.get().getFirst("Content-Type"));
        assertEquals("Bearer " + FIXTURE_TOKEN, dataHeaders.get().getFirst("Authorization"));
    }

    @Test
    public void testQuery_noAuth_unchanged() {
        // 準備引數：沒有配置權限驗證
        JSONObject config = buildConfig(base + "/data", "{\"X-Biz\":\"1\"}", null);

        // 呼叫
        PageResult<JSONObject> result = executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>()));

        // 斷言：不發權限驗證請求，業務請求同原來
        assertEquals(0, tokenHits.get());
        assertEquals(1, dataHits.get());
        assertNull(dataHeaders.get().getFirst("Authorization"));
        assertEquals("1", dataHeaders.get().getFirst("X-Biz"));
        assertEquals(2, result.getList().size());
    }

    @Test
    public void testQuery_authNull_unchanged() {
        // 準備引數：權限驗證為 null，同沒有配置
        JSONObject config = buildConfig(base + "/data", "", null);
        config.put("auth", null);

        // 呼叫
        executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>()));

        // 斷言
        assertEquals(0, tokenHits.get());
        assertEquals(1, dataHits.get());
    }

    @Test
    public void testQuery_tokenPathNestedIndex() {
        // 準備引數：權杖路徑帶陣列下標
        JSONObject config = buildConfig(base + "/data", "", "/tokenList");
        config.getJSONObject("auth").put("tokenPath", "data.list[1].token");

        // 呼叫
        executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>()));

        // 斷言
        assertEquals("Bearer fixture-token-2", dataHeaders.get().getFirst("Authorization"));

        // 呼叫，並斷言：下標越界時按沒有找到權杖，不發業務請求
        config.getJSONObject("auth").put("tokenPath", "data.list[5].token");
        assertServiceExceptionCode(() -> executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>())),
                AJ_DATA_SOURCE_AUTH_FAILED);
        assertEquals(1, dataHits.get());
    }

    @Test
    public void testQuery_authFailed_noBusinessRequest() {
        // 準備引數：權限驗證介面返回 401
        JSONObject config = buildConfig(base + "/data", "", "/token401");

        // 呼叫，並斷言：權限驗證失敗，提示不帶權限驗證響應的內容
        ServiceException ex = assertServiceExceptionCode(
                () -> executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>())),
                AJ_DATA_SOURCE_AUTH_FAILED);
        assertFalse(ex.getMessage().contains(FIXTURE_ERROR_BODY), ex.getMessage());
        // 斷言：不發業務請求
        assertEquals(1, tokenHits.get());
        assertEquals(0, dataHits.get());
    }

    @Test
    public void testQuery_tokenMissing_noBusinessRequest() {
        // 準備引數：權限驗證響應裡沒有權杖
        JSONObject config = buildConfig(base + "/data", "", "/tokenMissing");

        // 呼叫，並斷言
        ServiceException ex = assertServiceExceptionCode(
                () -> executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>())),
                AJ_DATA_SOURCE_AUTH_FAILED);
        assertFalse(ex.getMessage().contains(FIXTURE_ERROR_BODY), ex.getMessage());
        assertEquals(0, dataHits.get());
    }

    @Test
    public void testQuery_tokenNotJson_noBusinessRequest() {
        // 準備引數：權限驗證響應不是 JSON
        JSONObject config = buildConfig(base + "/data", "", "/tokenText");

        // 呼叫，並斷言
        ServiceException ex = assertServiceExceptionCode(
                () -> executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>())),
                AJ_DATA_SOURCE_AUTH_FAILED);
        assertFalse(ex.getMessage().contains(FIXTURE_ERROR_BODY), ex.getMessage());
        assertEquals(0, dataHits.get());
    }

    @Test
    public void testQuery_paramsIsolated() {
        // 準備引數：業務請求頭、地址有引數；引數試圖覆蓋權杖請求頭，並帶上佔位符文字
        JSONObject config = buildConfig(base + "/data?q=${q}", "{\"authorization\":\"${t}\",\"X-Q\":\"${q}\"}", "/token");
        Map<String, Object> params = new HashMap<>();
        params.put("t", "visitor-token");
        params.put("q", "v1");

        // 呼叫
        executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(params));

        // 斷言：權限驗證請求不替換引數，原樣按配置發出
        assertEquals("{\"appSecret\":\"fixture-secret\"}", tokenBody.get());
        assertEquals("fixture-key", tokenHeaders.get().getFirst("X-App-Key"));
        // 斷言：引數照常替換業務請求，但不能覆蓋權杖（同名請求頭不區分大小寫，只保留注入的權杖）
        assertEquals("q=v1", dataQuery.get());
        assertEquals("v1", dataHeaders.get().getFirst("X-Q"));
        assertEquals(1, dataHeaders.get().get("Authorization").size());
        assertEquals("Bearer " + FIXTURE_TOKEN, dataHeaders.get().getFirst("Authorization"));
    }

    @Test
    public void testQuery_httpDataSet_noAuth() {
        // 準備引數：HTTP 資料集沒有資料來源，請求資訊裡即使有 auth 也不權限驗證
        JSONObject config = buildConfig(base + "/data", "", "/token");

        // 呼叫
        executor.query(null, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>()));

        // 斷言
        assertEquals(0, tokenHits.get());
        assertEquals(1, dataHits.get());
        assertNull(dataHeaders.get().getFirst("Authorization"));
    }

    @Test
    public void testQuery_dynamicOrigin_rejectedBeforeRequest() {
        // 準備引數：已儲存的配置繞過了儲存時的驗證，業務地址的主機來自引數
        JSONObject config = buildConfig("http://${host}/data", "", "/token");
        Map<String, Object> params = new HashMap<>();
        params.put("host", "127.0.0.1:" + server.getAddress().getPort());

        // 呼叫，並斷言：不發權限驗證請求、業務請求
        assertServiceExceptionCode(() -> executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(params)),
                AJ_DATA_SOURCE_CONFIG_INVALID);
        assertEquals(0, tokenHits.get());
        assertEquals(0, dataHits.get());
    }

    @Test
    public void testQuery_authRedirect_notFollowed() {
        // 權限驗證介面重定向到其他地址：GET 的 302、POST 的 303（普通請求都會跟隨）
        for (String[] item : new String[][]{{"GET", "/tokenRedirect"}, {"POST", "/tokenSeeOther"}}) {
            // 準備引數
            JSONObject config = buildConfig(base + "/data", "", "/token");
            config.getJSONObject("auth").put("method", item[0]);
            config.getJSONObject("auth").put("apiUrl", base + item[1]);

            // 呼叫，並斷言：權限驗證失敗，權限驗證金鑰不發往其他地址，不發業務請求
            ServiceException ex = assertServiceExceptionCode(
                    () -> executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>())),
                    AJ_DATA_SOURCE_AUTH_FAILED);
            assertFalse(ex.getMessage().contains(otherBase), ex.getMessage());
            assertEquals(0, otherHits.get(), item[1]);
            assertEquals(0, dataHits.get(), item[1]);
        }
        assertEquals(2, tokenHits.get());
    }

    @Test
    public void testQuery_businessRedirect_notFollowed() {
        // 準備引數：權杖寫入自定義請求頭，業務介面重定向到其他地址
        JSONObject config = buildConfig(base + "/dataRedirect", "", "/token");
        config.getJSONObject("auth").put("tokenHeader", "X-Opaque-Token");

        // 呼叫，並斷言：3xx 按失敗，提示不帶權杖、跳轉地址；權杖不發往其他地址
        ServiceException ex = assertServiceExceptionCode(
                () -> executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>())),
                AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertTrue(ex.getMessage().contains("302"), ex.getMessage());
        assertFalse(ex.getMessage().contains(FIXTURE_TOKEN), ex.getMessage());
        assertFalse(ex.getMessage().contains(otherBase), ex.getMessage());
        assertEquals(1, tokenHits.get());
        assertEquals(0, otherHits.get());
    }

    @Test
    public void testQuery_noAuth_redirectStillFollowed() {
        // 準備引數：沒有配置權限驗證，業務介面重定向
        JSONObject config = buildConfig(base + "/dataRedirect", "", null);

        // 呼叫
        PageResult<JSONObject> result = executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>()));

        // 斷言：同原來，GET 的 302 跟隨
        assertEquals(1, otherHits.get());
        assertEquals(1, result.getList().size());
    }

    @Test
    public void testQuery_hostHeaderIgnored() {
        // 準備引數：引數試圖透過請求頭 Host 改變業務請求的目的地
        JSONObject config = buildConfig(base + "/data", "{\"X-Biz\":\"${v}\",\"host\":\"${h}\"}", "/token");
        Map<String, Object> params = new HashMap<>();
        params.put("v", "1");
        params.put("h", "other.example");

        // 呼叫
        executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(params));

        // 斷言：Host 由配置的地址生成，引數不能改變
        assertEquals(1, dataHits.get());
        assertEquals("1", dataHeaders.get().getFirst("X-Biz"));
        assertEquals(base.substring("http://".length()), dataHeaders.get().getFirst("Host"));
    }

    @Test
    public void testQuery_businessError_desensitized() {
        // 準備引數：業務介面 500，響應體裡有第三方的內容、回顯的權杖
        JSONObject config = buildConfig(base + "/dataError", "", "/token");

        // 呼叫，並斷言：開啟權限驗證時只有狀態碼
        ServiceException ex = assertServiceExceptionCode(
                () -> executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>())),
                AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertTrue(ex.getMessage().contains("500"), ex.getMessage());
        assertFalse(ex.getMessage().contains(FIXTURE_ERROR_BODY), ex.getMessage());
        assertFalse(ex.getMessage().contains(FIXTURE_TOKEN), ex.getMessage());

        // 呼叫，並斷言：沒有開啟權限驗證時同原來，帶響應體
        JSONObject noAuth = buildConfig(base + "/dataError", "", null);
        ServiceException noAuthEx = assertServiceExceptionCode(
                () -> executor.query(1L, AjDataSourceTypeEnum.HTTP, noAuth, buildQuery(new HashMap<>())),
                AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertTrue(noAuthEx.getMessage().contains(FIXTURE_ERROR_BODY), noAuthEx.getMessage());
    }

    @Test
    public void testQuery_businessNotJson_desensitized() {
        // 業務介面不是 JSON 響應：按 Object 轉換失敗
        JSONObject config = buildConfig(base + "/dataText", "", "/token");
        ServiceException ex = assertServiceExceptionCode(
                () -> executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(new HashMap<>())),
                AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertFalse(ex.getMessage().contains(FIXTURE_ERROR_BODY), ex.getMessage());

        // 按文字接收，JSON 不完整：解析失敗
        JSONObject textConfig = buildConfig(base + "/dataBadJson", "{\"Accept\":\"text/plain\"}", "/token");
        ServiceException textEx = assertServiceExceptionCode(
                () -> executor.query(1L, AjDataSourceTypeEnum.HTTP, textConfig, buildQuery(new HashMap<>())),
                AJ_DATA_SET_RESULT_PARSE_FAILED);
        assertFalse(textEx.getMessage().contains(FIXTURE_ERROR_BODY), textEx.getMessage());
    }

    @Test
    public void testQuery_trimmedHeaderNames() {
        // 準備引數：引數替換後的請求頭名稱帶首尾空白，試圖繞過權杖請求頭、Host 的覆蓋
        JSONObject config = buildConfig(base + "/data", "{\" Authorization \":\"${t}\",\" Host \":\"${h}\"}", "/token");
        Map<String, Object> params = new HashMap<>();
        params.put("t", "visitor-token");
        params.put("h", "other.example");

        // 呼叫
        executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(params));

        // 斷言：都被去掉，只有注入的權杖；Host 由配置的地址生成
        assertEquals(1, dataHits.get());
        assertEquals(1, dataHeaders.get().get("Authorization").size());
        assertEquals("Bearer " + FIXTURE_TOKEN, dataHeaders.get().getFirst("Authorization"));
        assertEquals(base.substring("http://".length()), dataHeaders.get().getFirst("Host"));
    }

    @Test
    public void testQuery_noFixedHost_rejectedBeforeRequest() {
        // 已儲存的配置繞過了儲存時的驗證：沒有固定主機、只有原始 authority（解析不出主機）
        String[][] cases = {{"http:///${p}", "127.0.0.1:" + server.getAddress().getPort() + "/data"},
                {"http://under_score.example/data", ""}};
        for (String[] item : cases) {
            JSONObject config = buildConfig(item[0], "", "/token");
            Map<String, Object> params = new HashMap<>();
            params.put("p", item[1]);
            assertServiceExceptionCode(() -> executor.query(1L, AjDataSourceTypeEnum.HTTP, config, buildQuery(params)),
                    AJ_DATA_SOURCE_CONFIG_INVALID);
        }
        // 斷言：不發權限驗證請求、業務請求
        assertEquals(0, tokenHits.get());
        assertEquals(0, dataHits.get());
    }

    // ========== 測試連線 ==========

    @Test
    public void testTestConnection_withAuth() {
        // 準備引數
        JSONObject config = buildConfig(base + "/data", "", "/token");

        // 呼叫
        executor.testConnection(AjDataSourceTypeEnum.HTTP, config);

        // 斷言
        assertEquals(1, tokenHits.get());
        assertEquals("Bearer " + FIXTURE_TOKEN, dataHeaders.get().getFirst("Authorization"));
    }

    @Test
    public void testTestConnection_businessRedirect_notFollowed() {
        // 準備引數
        JSONObject config = buildConfig(base + "/dataRedirect", "", "/token");
        config.getJSONObject("auth").put("tokenHeader", "X-Opaque-Token");

        // 呼叫，並斷言
        assertServiceExceptionCode(() -> executor.testConnection(AjDataSourceTypeEnum.HTTP, config),
                AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertEquals(0, otherHits.get());
    }

    @Test
    public void testTestConnection_authFailed_noBusinessRequest() {
        // 準備引數
        JSONObject config = buildConfig(base + "/data", "", "/token401");

        // 呼叫，並斷言
        assertServiceExceptionCode(() -> executor.testConnection(AjDataSourceTypeEnum.HTTP, config),
                AJ_DATA_SOURCE_AUTH_FAILED);
        assertEquals(0, dataHits.get());
    }

    // ========== 驗證配置 ==========

    @Test
    public void testValidateConfig_success() {
        // 準備引數：儲存後再解析，同 AjDataSourceServiceImpl
        JSONObject config = JSON.parseObject(buildConfig(base + "/data?q=${q}", "{\"X-Q\":\"${q}\"}", "/token").toJSONString());

        // 呼叫，不丟擲異常
        executor.validateConfig(AjDataSourceTypeEnum.HTTP, config);
    }

    @Test
    public void testValidateConfig_requiredKey() {
        for (String key : new String[]{"apiUrl", "method", "tokenPath", "tokenHeader"}) {
            JSONObject config = buildConfig(base + "/data", "", "/token");
            config.getJSONObject("auth").put(key, " ");
            assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.HTTP, config), AJ_PARAM_REQUIRED);
        }
    }

    @Test
    public void testValidateConfig_invalid() {
        // 權限驗證請求有 ${引數}
        String[][] placeholders = {{"apiUrl", base + "/token?x=${p}"}, {"header", "{\"a\":\"${p}\"}"}, {"body", "${p}"}};
        for (String[] placeholder : placeholders) {
            JSONObject config = buildConfig(base + "/data", "", "/token");
            config.getJSONObject("auth").put(placeholder[0], placeholder[1]);
            assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.HTTP, config), AJ_DATA_SOURCE_CONFIG_INVALID);
        }
        // 業務地址的主機、協議有 ${引數}
        for (String url : new String[]{"http://${host}/data", "${base}/data", "http://127.0.0.1:${port}/data",
                "http://${user}@127.0.0.1/data"}) {
            JSONObject config = buildConfig(url, "", "/token");
            assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.HTTP, config), AJ_DATA_SOURCE_CONFIG_INVALID);
        }
        // 權限驗證方式、權杖請求頭名稱不合法，auth 不是物件
        JSONObject badMethod = buildConfig(base + "/data", "", "/token");
        badMethod.getJSONObject("auth").put("method", "CONNECT");
        assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.HTTP, badMethod), AJ_DATA_SOURCE_CONFIG_INVALID);
        JSONObject badHeader = buildConfig(base + "/data", "", "/token");
        badHeader.getJSONObject("auth").put("tokenHeader", "Bad Header:");
        assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.HTTP, badHeader), AJ_DATA_SOURCE_CONFIG_INVALID);
        JSONObject notObject = buildConfig(base + "/data", "", null);
        notObject.put("auth", "on");
        assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.HTTP, notObject), AJ_DATA_SOURCE_CONFIG_INVALID);
        // 只有 HTTP 資料來源支援
        JSONObject elastic = buildConfig(base + "/data", "", "/token");
        assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.ELASTIC_SEARCH_SQL, elastic), AJ_DATA_SOURCE_CONFIG_INVALID);
    }

    @Test
    public void testValidateConfig_authHeaderInvalid_noLeak() {
        // 權限驗證請求頭不是 JSON 物件：提示不帶內容
        String[] headers = {"{\"X-App-Key\":\"fixture-secret\"", "[\"fixture-secret\"]",
                "{\"X-App-Key\":{\"k\":\"fixture-secret\"}}", "fixture-secret"};
        for (String header : headers) {
            JSONObject config = buildConfig(base + "/data", "", "/token");
            config.getJSONObject("auth").put("header", header);
            ServiceException ex = assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.HTTP, config),
                    AJ_DATA_SOURCE_CONFIG_INVALID);
            assertFalse(ex.getMessage().contains("fixture-secret"), ex.getMessage());
        }
        // 有 ${引數} 時先於解析檢查：不合法的 JSON 也提示不支援引數
        JSONObject config = buildConfig(base + "/data", "", "/token");
        config.getJSONObject("auth").put("header", "{\"X-App-Key\":\"${p}\"");
        ServiceException ex = assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.HTTP, config),
                AJ_DATA_SOURCE_CONFIG_INVALID);
        assertTrue(ex.getMessage().contains("${引數}"), ex.getMessage());
    }

    @Test
    public void testValidateConfig_tokenHeaderHost() {
        for (String tokenHeader : new String[]{"Host", " host ", "HOST"}) {
            JSONObject config = buildConfig(base + "/data", "", "/token");
            config.getJSONObject("auth").put("tokenHeader", tokenHeader);
            assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.HTTP, config), AJ_DATA_SOURCE_CONFIG_INVALID);
        }
    }

    @Test
    public void testValidateConfig_originBoundary() {
        // 業務地址：只有原始 authority（解析不出主機）、沒有固定主機、沒有協議、不是 http(s)、埠不合法
        for (String url : new String[]{"http://under_score.example/data", "http:///${p}", "http:///data",
                "127.0.0.1/data", "ftp://127.0.0.1/data", "http://127.0.0.1:abc/data"}) {
            JSONObject config = buildConfig(url, "", "/token");
            assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.HTTP, config), AJ_DATA_SOURCE_CONFIG_INVALID);
        }
        // 權限驗證地址：同樣須是帶主機的 http、https 地址
        for (String authUrl : new String[]{"http://under_score.example/token", "ftp://127.0.0.1/token", "/token"}) {
            JSONObject config = buildConfig(base + "/data", "", "/token");
            config.getJSONObject("auth").put("apiUrl", authUrl);
            assertServiceExceptionCode(() -> executor.validateConfig(AjDataSourceTypeEnum.HTTP, config), AJ_DATA_SOURCE_CONFIG_INVALID);
        }
    }

    @Test
    public void testGetStaticOrigin() {
        assertEquals("http://127.0.0.1:8080", AjHttpExecutor.getStaticOrigin("http://127.0.0.1:8080/data/${id}?q=${q}"));
        assertEquals("https://api.example.com:443", AjHttpExecutor.getStaticOrigin("https://API.example.com?q=${q}"));
        assertEquals("https://api.example.com:443", AjHttpExecutor.getStaticOrigin("https://api.example.com#${q}"));
        assertEquals("http://api.example.com:80", AjHttpExecutor.getStaticOrigin("HTTP://api.example.com"));
        assertNull(AjHttpExecutor.getStaticOrigin("https://api.example.com${path}"));
        assertNull(AjHttpExecutor.getStaticOrigin("${scheme}://api.example.com/data"));
        assertNull(AjHttpExecutor.getStaticOrigin("https://${host}/data"));
        assertNull(AjHttpExecutor.getStaticOrigin("${url}"));
        assertNull(AjHttpExecutor.getStaticOrigin("http:///${p}"));
        assertNull(AjHttpExecutor.getStaticOrigin("http://under_score.example/data"));
    }

}
