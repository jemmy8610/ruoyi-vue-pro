package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.http;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.CharUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import tools.jackson.core.type.TypeReference;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.ConnectionKeepAliveStrategy;
import org.apache.hc.client5.http.HttpRequestRetryStrategy;
import org.apache.hc.client5.http.RouteInfo;
import org.apache.hc.client5.http.classic.ExecChain;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.DefaultRedirectStrategy;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.protocol.HttpClientContext;
import org.apache.hc.client5.http.ssl.NoopHostnameVerifier;
import org.apache.hc.client5.http.ssl.SSLConnectionSocketFactoryBuilder;
import org.apache.hc.client5.http.ssl.TrustAllStrategy;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HeaderElement;
import org.apache.hc.core5.http.HeaderElements;
import org.apache.hc.core5.http.HttpException;
import org.apache.hc.core5.http.HttpRequest;
import org.apache.hc.core5.http.HttpResponse;
import org.apache.hc.core5.http.HttpStatus;
import org.apache.hc.core5.http.io.entity.ByteArrayEntity;
import org.apache.hc.core5.http.message.MessageSupport;
import org.apache.hc.core5.http.protocol.HttpContext;
import org.apache.hc.core5.ssl.SSLContexts;
import org.apache.hc.core5.util.TimeValue;
import org.apache.hc.core5.util.Timeout;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.stereotype.Component;
import org.springframework.util.PropertyPlaceholderHelper;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import javax.net.ssl.SSLException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.*;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.AUTH_KEY_TOKEN_HEADER;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.AUTH_KEY_TOKEN_PATH;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.AUTH_KEY_TOKEN_PREFIX;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_API_URL;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_AUTH;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_BODY;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_HEADER;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_METHOD;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceExecutor.requireKey;

/**
 * AJ-Report 的 HTTP 請求：HTTP 資料來源、HTTP 資料集、Elasticsearch SQL，移植自 AJ-Report 的 DataSourceServiceImpl（含取數的引數替換、
 * 結果解析，見 {@link #query(Long, AjDataSourceTypeEnum, JSONObject, AjDataSourceQuery)}）、
 * HttpClientConfig（RestTemplate + HttpClient 4 連線池）。同源用 Spring RestTemplate 發請求、按響應 Content-Type 轉換響應體，
 * 底層是本類自己的 HttpClient 5 連線池，行為對齊如下（設定項 yudao.report.ajreport.http）：
 *
 * 1. 連線超時 2 秒、讀取超時 30 秒、連線池取得 200 毫秒；連線池總數 1000、單路由 200；長連線保持時間同源：
 *    響應頭 Keep-Alive 的 timeout > 按目標主機配置的 keep-alive-target-host > 預設 60 秒
 * 2. 重試 2 次，同 HttpClient 4 的 DefaultHttpRequestRetryHandler(2, true)：IO 異常重試（含已傳送的 POST），
 *    超時、連線被拒、域名解析失敗、SSL 異常不重試；不按狀態碼重試
 * 3. 重定向同 HttpClient 4 的 DefaultRedirectStrategy：GET、HEAD 跟隨 301、302、307、308，303 一律改為 GET（HEAD 仍為 HEAD）跟隨；
 *    其他方法的 3xx 不跟隨，按普通響應返回（RestTemplate 只把 4xx、5xx 當錯誤）
 * 4. 信任所有 HTTPS 證書、不驗證主機名；預設請求頭 User-Agent、Accept-Encoding、Accept-Language、Connection，
 *    以及 RestTemplate 按響應型別加的 Accept；呼叫方傳了同名請求頭時以呼叫方為準
 * 5. 請求體只隨 POST、PUT、PATCH 傳送；沒有 Content-Type（或為空白）時同 StringHttpMessageConverter 用 text/plain;charset=UTF-8；
 *    請求頭的值為 null 時按空串傳送，名稱為空的請求頭不傳送
 * 6. 地址同 RestTemplate 對字串地址的處理：非法字元（空格、中文等）按 UTF-8 編碼；已編碼的 %XX 保持不變
 * 7. 響應體同 RestTemplate.exchange(..., Object.class)：只有 Jackson 能讀 Object，按響應 Content-Type 轉換：
 *    application/json、application/*+json 轉成 Map、List、String、數字等，空響應體為 null；
 *    其他型別（text/plain 即使內容是 JSON、沒有 Content-Type 但有內容）、JSON 不合法、4xx、5xx 都按連線失敗報錯
 *
 * 與源的差異：
 * 1. 不儲存 Cookie（源的 HttpClient 全域性共享 Cookie）；不使用系統代理，同源
 *    為什麼不對齊？共享 Cookie 會把一個請求收到的 Cookie 帶到其他使用者的請求
 * 2. 可選的響應體上限 max-response-bytes，預設 0 不限制（同源），只在部署方配置後生效；
 *    配置後先把完整的最終響應體（解壓之後）讀進不超過上限的快取，再交給 RestTemplate 轉換
 *    為什麼不對齊？預設同源，只是給部署方的可選資源保護
 * 3. 源的 DELETE 也帶請求體、GET 也帶 Content-Type 請求頭（Spring 5 + HttpClient 4 的行為），這裡按已確認的行為不帶
 * 4. 源的 RestTemplate 還有 CBOR 轉換器（Accept 多一個 application/cbor，能讀 CBOR 響應），宿主沒有 jackson-dataformat-cbor，
 *    暫不引入，是否對齊待確認
 * 5. 錯誤資訊不帶請求地址：IO 異常只取異常本身的資訊；4xx、5xx 按 Spring 5 的格式「狀態碼 狀態描述: "響應體"」；
 *    壓縮空白並限長 {@link #MAX_ERROR_LENGTH}（源原樣帶上異常資訊、響應體）
 *    為什麼不對齊？地址裡可能有權杖；4xx、5xx 的響應體可能是整頁 HTML，原樣放進提示沒法看。JDBC、指令碼的錯誤資訊同樣限長
 * 6. HTTP 資料來源可選的第三方權限驗證（參考上游 AJ-Report PR !91 的權限驗證流程）：先發權限驗證請求，從 JSON 響應中取出權杖，
 *    寫入業務請求的請求頭，見 {@link #withAuthToken}。源的 HTTP 資料來源沒有權限驗證。
 *    攜帶憑據的請求（權限驗證請求、寫入權杖的業務請求）不跟隨重定向，3xx 按失敗處理，憑據不會被轉發到其他地址
 *
 * @author 芋道原始碼
 */
@Slf4j
@Component
public class AjHttpExecutor implements AjDataSourceExecutor {

    /**
     * 允許的請求方式，同 AJ-Report 用的 Spring HttpMethod.valueOf
     */
    public static final Set<String> ALLOWED_METHODS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            "GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "TRACE")));
    /**
     * 帶請求體的請求方式
     */
    private static final Set<String> BODY_METHODS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "POST", "PUT", "PATCH")));

    /**
     * 預設請求頭，同 AJ-Report 的 HttpClientConfig#getDefaultHeaders
     */
    static final String DEFAULT_USER_AGENT = "Mozilla/5.0 (Windows NT 6.1) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/31.0.1650.16 Safari/537.36";
    private static final String[][] DEFAULT_HEADERS = {
            {HttpHeaders.USER_AGENT, DEFAULT_USER_AGENT},
            {HttpHeaders.ACCEPT_ENCODING, "gzip,deflate"},
            {HttpHeaders.ACCEPT_LANGUAGE, "zh-CN"},
            {HttpHeaders.CONNECTION, "Keep-Alive"}
    };
    /**
     * 錯誤提示裡響應內容、異常資訊的最大長度
     */
    private static final int MAX_ERROR_LENGTH = 300;
    /**
     * 動態引數佔位符 ${引數名}：儲存時還沒有引數值，驗證請求頭 JSON 前先替換成固定文字
     */
    private static final Pattern CONFIG_PLACEHOLDER = Pattern.compile("\\$\\{[^}]*}");
    /**
     * 引數佔位符，同 AJ-Report 的 ParamsResolverHelper
     */
    private static final String PLACEHOLDER_PREFIX = "${";
    /**
     * 引數佔位符解析器：${引數名}
     */
    private static final PropertyPlaceholderHelper PLACEHOLDER_HELPER = new PropertyPlaceholderHelper(PLACEHOLDER_PREFIX, "}");
    /**
     * 請求頭名稱，同 RFC 7230 的 token：第三方權限驗證的權杖請求頭使用
     */
    private static final Pattern HEADER_NAME = Pattern.compile("[!#$%&'*+.^_`|~0-9A-Za-z-]+");
    /**
     * 第三方權限驗證的提示：業務請求地址須有固定的源
     */
    private static final String STATIC_ORIGIN_REQUIRED = "開啟第三方權限驗證時，請求地址須以固定的 http、https 協議和主機開頭，協議、主機、埠不能使用 ${引數}";
    /**
     * 第三方權限驗證的提示：權限驗證請求頭不合法
     */
    private static final String AUTH_HEADER_INVALID = "權限驗證請求頭須是 JSON 物件，值為文字";
    /**
     * 第三方權限驗證的提示：攜帶憑據的請求失敗時，不顯示響應內容、異常資訊
     */
    private static final String CREDENTIAL_DETAIL_HIDDEN = "已開啟第三方權限驗證，不顯示詳情";

    /**
     * AJ 報表配置，取超時、響應體上限等
     */
    private final AjReportProperties properties;
    /**
     * 連線池，銷燬時關閉
     */
    private final PoolingHttpClientConnectionManager connectionManager;
    /**
     * HTTP 客戶端
     */
    private final CloseableHttpClient client;
    /**
     * 發請求、轉換響應體，底層是 {@link #client}
     */
    private final RestTemplate restTemplate;
    /**
     * 發攜帶憑據的請求（第三方權限驗證的權限驗證請求、寫入權杖的業務請求）：同 {@link #restTemplate}，但不跟隨重定向，3xx 按錯誤處理
     */
    private final RestTemplate noRedirectRestTemplate;

    @SuppressWarnings("deprecation") // SSLConnectionSocketFactoryBuilder 在 httpclient5 5.4 起標記過時，用它相容 5.2、5.3
    public AjHttpExecutor(AjReportProperties properties) {
        this.properties = properties;
        // 1.1 連線池：總數、單路由上限，連線超時、讀取超時
        AjReportProperties.Http http = properties.getHttp();
        Timeout connectTimeout = Timeout.ofMilliseconds(http.getConnectTimeoutMs());
        Timeout readTimeout = Timeout.ofMilliseconds(http.getReadTimeoutMs());
        PoolingHttpClientConnectionManagerBuilder connectionManagerBuilder = PoolingHttpClientConnectionManagerBuilder.create()
                .setMaxConnTotal(http.getMaxTotalConnect()).setMaxConnPerRoute(http.getMaxConnectPerRoute())
                .setDefaultConnectionConfig(ConnectionConfig.custom()
                        .setConnectTimeout(connectTimeout).setSocketTimeout(readTimeout).build());
        // 1.2 同源：信任所有 HTTPS 證書、不驗證主機名（trust-all-ssl 預設開啟，可關閉）
        if (http.isTrustAllSsl()) {
            try {
                connectionManagerBuilder.setSSLSocketFactory(SSLConnectionSocketFactoryBuilder.create()
                        .setSslContext(SSLContexts.custom().loadTrustMaterial(TrustAllStrategy.INSTANCE).build())
                        .setHostnameVerifier(NoopHostnameVerifier.INSTANCE).build());
            } catch (GeneralSecurityException ex) {
                throw new IllegalStateException("初始化信任所有證書的 SSL 上下文失敗", ex);
            }
        }
        this.connectionManager = connectionManagerBuilder.build();
        // 2. 客戶端：重試、重定向、長連線保持時間同 HttpClient 4；不存 Cookie、不快取認證；不呼叫 useSystemProperties，不使用系統代理；
        //    最外層限制響應體大小（重定向、解壓之後的最終響應體）
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectionRequestTimeout(Timeout.ofMilliseconds(http.getConnectionRequestTimeoutMs()))
                .setResponseTimeout(readTimeout)
                .setRedirectsEnabled(true).setCircularRedirectsAllowed(false).setMaxRedirects(50)
                .build();
        this.client = HttpClients.custom()
                .setConnectionManager(connectionManager)
                .setRetryStrategy(new AjRetryStrategy(http.getRetryTimes()))
                .setRedirectStrategy(new AjRedirectStrategy())
                .disableCookieManagement()
                .disableAuthCaching()
                .addExecInterceptorFirst("aj-max-response-bytes", this::limitResponse)
                .setKeepAliveStrategy(new AjKeepAliveStrategy(http))
                .setDefaultRequestConfig(requestConfig)
                .build();
        // 3. RestTemplate：同源 HttpClientConfig#createRestTemplate 的訊息轉換器裡與本類有關的兩個，順序同源。
        //    請求體是字串，由 UTF-8 的 StringHttpMessageConverter 寫；響應體按 Object 讀，源的轉換器裡只有 Jackson 能讀。
        //    不用宿主 RestTemplate 的預設轉換器：它還帶 YAML 等轉換器，會多讀 application/yaml 等響應。
        //    超時、連線池都由 client 提供，工廠不再設定；錯誤處理同源用預設的 DefaultResponseErrorHandler
        this.restTemplate = new RestTemplate(Arrays.asList(
                new StringHttpMessageConverter(StandardCharsets.UTF_8), new MappingJackson2HttpMessageConverter()));
        this.restTemplate.setRequestFactory(new HttpComponentsClientHttpRequestFactory(client));
        // 4. 攜帶憑據的請求：同一個客戶端，按請求關閉重定向（HttpClient 5 跨主機重定向只去掉 Authorization 等標準請求頭，
        //    自定義的權杖請求頭、權限驗證請求的金鑰仍會轉發）；3xx 不當作成功響應，按錯誤處理。
        //    請求體按 byte[] 寫（見 execute）：RestTemplate 的 DEBUG 日誌會原樣列印 String 請求體，byte[] 只列印型別
        RequestConfig noRedirectConfig = RequestConfig.copy(requestConfig).setRedirectsEnabled(false).build();
        HttpComponentsClientHttpRequestFactory noRedirectFactory = new HttpComponentsClientHttpRequestFactory(client);
        noRedirectFactory.setHttpContextFactory((httpMethod, uri) -> {
            HttpClientContext context = HttpClientContext.create();
            context.setRequestConfig(noRedirectConfig);
            return context;
        });
        this.noRedirectRestTemplate = new RestTemplate(Arrays.asList(new ByteArrayHttpMessageConverter(),
                new StringHttpMessageConverter(StandardCharsets.UTF_8), new MappingJackson2HttpMessageConverter()));
        this.noRedirectRestTemplate.setRequestFactory(noRedirectFactory);
        this.noRedirectRestTemplate.setErrorHandler(new DefaultResponseErrorHandler() {

            @Override
            protected boolean hasError(HttpStatusCode statusCode) {
                return statusCode.is3xxRedirection() || super.hasError(statusCode);
            }

        });
    }

    @Override
    public AjDataSourceTypeEnum.Family getFamily() {
        return AjDataSourceTypeEnum.Family.HTTP;
    }

    /**
     * 驗證連線配置（HTTP、Elasticsearch SQL）：四個鍵都要有，請求方式受限，請求頭必須是 JSON 物件
     */
    @Override
    public void validateConfig(AjDataSourceTypeEnum type, JSONObject config) {
        // 1. 四個鍵都要有
        requireKey(config, CONFIG_KEY_API_URL);
        requireKey(config, CONFIG_KEY_METHOD);
        if (!config.containsKey(CONFIG_KEY_HEADER)) {
            throw exception(AJ_PARAM_REQUIRED, CONFIG_KEY_HEADER);
        }
        if (!config.containsKey(CONFIG_KEY_BODY)) {
            throw exception(AJ_PARAM_REQUIRED, CONFIG_KEY_BODY);
        }
        // 2. 請求方式
        if (!isAllowedMethod(config.getString(CONFIG_KEY_METHOD))) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "請求方式只支援 " + String.join("、", allowedMethods()));
        }
        // 3. 請求頭必須是 JSON 物件：可以有 ${引數} 佔位符，取數時才替換；儲存時先替換成固定文字再解析
        parseConfigHeaders(CONFIG_PLACEHOLDER.matcher(StrUtil.nullToEmpty(config.getString(CONFIG_KEY_HEADER))).replaceAll("0"));
        // 4. 第三方權限驗證（可選）
        JSONObject auth = getAuthConfig(config);
        if (auth != null) {
            validateAuthConfig(type, config, auth);
        }
    }

    /**
     * 測試連線：按配置發一次請求，不替換引數、不解析響應；配置了第三方權限驗證時，先按提交的權限驗證配置取得權杖
     */
    @Override
    public void testConnection(AjDataSourceTypeEnum type, JSONObject config) {
        String url = config.getString(CONFIG_KEY_API_URL);
        String method = config.getString(CONFIG_KEY_METHOD);
        Map<String, String> headers = parseConfigHeaders(config.getString(CONFIG_KEY_HEADER));
        String body = config.getString(CONFIG_KEY_BODY);
        // 第三方權限驗證：寫入權杖，按攜帶憑據發出業務請求（不跟隨重定向，錯誤提示脫敏）
        JSONObject auth = type == AjDataSourceTypeEnum.HTTP ? getAuthConfig(config) : null;
        if (auth != null) {
            headers = withAuthToken(auth, url, url, headers);
            if (acceptsText(headers, false)) {
                execute(true, url, method, headers, body, String.class);
            } else {
                execute(true, url, method, headers, body, Object.class);
            }
            return;
        }
        // HTTP 的請求頭 Accept 允許文字時，同資料集取數按文字接收響應體（只測連線，不解析）
        if (type == AjDataSourceTypeEnum.HTTP && acceptsText(headers)) {
            execute(url, method, headers, body, String.class);
            return;
        }
        execute(url, method, headers, body);
    }

    /**
     * 解析儲存、測試連線時提交的請求頭：JSON 物件，值轉成字串；空串表示沒有請求頭。
     * 用宿主 JsonUtils（Jackson）解析，巢狀物件、陣列、非 JSON 物件都丟擲解析異常；取數時同源用 fastjson 解析，見 {@link #parseHeaders}
     */
    static Map<String, String> parseConfigHeaders(String header) {
        if (StrUtil.isBlank(header)) {
            return Collections.emptyMap();
        }
        Map<String, String> headers = JsonUtils.parseObject(header, new TypeReference<Map<String, String>>() {});
        return headers != null ? headers : Collections.emptyMap();
    }

    // ========== 取數 ==========

    /**
     * 同源 executeHttp、executeElasticsearchSql（analysisHttpConfig）：
     * 請求地址、請求頭文字里的 ${引數} 先用查詢引數替換，再把請求頭解析成 JSON；請求體是替換後的 query，由 {@link #execute} 發出
     *
     * @param dataSourceId 資料來源編號：不為空、且為 HTTP 資料來源時，按配置做第三方權限驗證；HTTP 資料集沒有資料來源，為 null
     * @param type         資料來源型別：http（含 HTTP 資料集）、elasticsearch_sql，用於分頁判斷和結果解析
     * @param config       請求配置：HTTP 類資料來源的連線配置，或 HTTP 資料集的請求資訊；取其中的地址、請求方式、請求頭
     * @param query        取數請求：請求體為 query
     * @return 資料：分頁時 Elasticsearch SQL 的 total 為 0
     */
    @Override
    public PageResult<JSONObject> query(Long dataSourceId, AjDataSourceTypeEnum type, JSONObject config, AjDataSourceQuery query) {
        AjHttpRequestConfig request = AjHttpRequestConfig.of(config);
        boolean elastic = type == AjDataSourceTypeEnum.ELASTIC_SEARCH_SQL;
        Map<String, Object> params = query.getParams();
        // 1. 分頁：同源 total，Elasticsearch SQL 的 total 為 0；HTTP 型別不支援（源在 default 分支拋錯）。不解析 pageNo、pageSize 的值
        PageResult<JSONObject> result = PageResult.empty();
        if (query.containsPage()) {
            if (!elastic) {
                throw exception(AJ_DATA_SET_PAGE_NOT_SUPPORTED, type.getType());
            }
            result.setTotal(0L);
        }
        // 2. 引數替換：請求體、請求地址、請求頭；同源，請求頭先替換文字，再解析 JSON
        String requestBody = resolveParams(params, query.getQuery());
        String url = resolveParams(params, StrUtil.trim(request.getApiUrl()));
        Map<String, String> headers = parseHeaders(resolveParams(params, request.getHeader()));
        // 2.1 第三方權限驗證：只有已儲存的 HTTP 資料來源（HTTP 資料集的請求資訊沒有資料來源，不權限驗證）。在引數替換之後寫入權杖，引數無法覆蓋
        JSONObject auth = dataSourceId != null && type == AjDataSourceTypeEnum.HTTP ? getAuthConfig(config) : null;
        if (auth != null) {
            headers = withAuthToken(auth, request.getApiUrl(), url, headers);
        }
        // 3. 發出請求，解析結果：同源 Elasticsearch SQL 按 JSONObject 接收；HTTP 按 Object 接收，再轉成 JSON 文字解析。
        //    請求頭 Accept 允許文字時（如介面按 text/html、text/plain 返回 JSON），按文字接收響應體，須是完整的 JSON。
        //    開啟第三方權限驗證時（只有 HTTP），按攜帶憑據發出，見 queryWithAuth
        String method = request.getMethod();
        if (elastic) {
            result.setList(parseElasticsearchResult(execute(url, method, headers, requestBody, JSONObject.class)));
        } else if (auth != null) {
            result.setList(queryWithAuth(url, method, headers, requestBody));
        } else if (acceptsText(headers)) {
            result.setList(parseHttpText(execute(url, method, headers, requestBody, String.class)));
        } else {
            result.setList(parseHttpResult(JSON.toJSONString(execute(url, method, headers, requestBody))));
        }
        return result;
    }

    /**
     * 引數替換（HTTP、Elasticsearch SQL 的請求使用；SQL 資料集改為繫結值，見 AjSqlTemplate），
     * 同 AJ-Report 的 DataSetParamServiceImpl#transform、ParamsResolverHelper#resolveParams：
     * 1. 空白文字原樣返回；含 ${ 時用 Spring 的 PropertyPlaceholderHelper 替換，引數值按 {@code param.get(key) + ""} 取，
     *    不存在的引數替換成字串 "null"；引數值裡的佔位符會繼續解析
     * 2. 替換後仍含 ${（例如佔位符沒有閉合），報引數替換不完整
     *
     * 注意：與源一致，引數值不做任何轉義、邊界驗證。匿名分享（{@code AjShareAccessController}，PermitAll）取數時
     * 訪問者傳入的查詢引數會進入請求地址、請求頭和請求體，Elasticsearch SQL 的語句同樣可以被引數改變結構
     *
     * @param context     引數；可為 null（源為 null 時含佔位符會空指標，這裡按引數不存在處理）
     * @param query       待替換的文字
     * @return 替換後的文字
     */
    static String resolveParams(Map<String, Object> context, String query) {
        if (StrUtil.isBlank(query)) {
            return query;
        }
        if (query.contains(PLACEHOLDER_PREFIX)) {
            try {
                query = PLACEHOLDER_HELPER.replacePlaceholders(query,
                        key -> String.valueOf(context == null ? null : context.get(key)));
            } catch (IllegalArgumentException ex) { // 佔位符迴圈引用
                throw exception(AJ_DATA_SET_PARAM_INCOMPLETE);
            }
        }
        if (query.contains(PLACEHOLDER_PREFIX)) {
            throw exception(AJ_DATA_SET_PARAM_INCOMPLETE);
        }
        return query;
    }

    /**
     * 解析取數時的請求頭：JSON 物件，值轉成字串（null 為空串）；空白表示沒有請求頭
     */
    private static Map<String, String> parseHeaders(String header) {
        Map<String, String> headers = new HashMap<>();
        if (StrUtil.isBlank(header)) {
            return headers;
        }
        // 同源用 fastjson 解析：請求頭裡的 JSON 寫法（如單引號）與源一致
        try {
            JSONObject json = JSON.parseObject(header, JSONReader.Feature.AllowUnQuotedFieldNames);
            if (json != null) {
                json.forEach((key, value) -> headers.put(key, value == null ? "" : String.valueOf(value)));
            }
        } catch (JSONException | ClassCastException ex) {
            throw exception(AJ_DATA_SET_HTTP_CONFIG_INVALID, "請求頭不是合法的 JSON 物件");
        }
        return headers;
    }

    /**
     * 按文字接收的響應體（請求頭 Accept 允許文字時，見 {@link #acceptsText}）的解析：須是完整的 JSON，
     * 之後同 {@link #parseHttpResult}：物件一行、物件陣列每個元素一行，字串、數字、布林、null 與空響應體是一個空物件。
     * 不是 JSON（如 text/html 的登入頁）、被截斷、後面還有多餘內容的，按解析失敗，不當作一個空物件；
     * 同 fastjson 1.x API 的寬鬆解析，物件的鍵可以不帶引號、可以用單引號
     *
     * @param text 響應體，可為 null
     * @return 資料行
     */
    static List<JSONObject> parseHttpText(String text) {
        String json = StrUtil.trim(text);
        if (StrUtil.isNotEmpty(json)) {
            try {
                JSON.parse(json, JSONReader.Feature.AllowUnQuotedFieldNames);
            } catch (RuntimeException ex) {
                throw exception(AJ_DATA_SET_RESULT_PARSE_FAILED, StrUtil.maxLength(ex.getMessage(), 200));
            }
        }
        return parseHttpResult(json);
    }

    /**
     * 同源 executeHttp 的結果解析：響應體（Object）先轉成 JSON 文字，{} 開頭結尾是單個物件；[] 開頭結尾是物件陣列；
     * 其他（空響應體為 null、字串、數字、布林）是一個空物件。陣列元素不是物件時源丟擲未處理的異常，這裡按解析失敗
     *
     * @param text 響應體轉成的 JSON 文字，可為 null
     * @return 資料行
     */
    static List<JSONObject> parseHttpResult(String text) {
        String json = StrUtil.trimToEmpty(text);
        try {
            // 1.1 單個物件：作為一行；同 fastjson 1.x API 的寬鬆解析（按文字接收的響應體，鍵可以不帶引號）
            if (json.startsWith("{") && json.endsWith("}")) {
                List<JSONObject> result = new ArrayList<>();
                result.add(JSON.parseObject(json, JSONReader.Feature.AllowUnQuotedFieldNames));
                return result;
            }
            // 1.2 物件陣列：每個元素一行
            if (json.startsWith("[") && json.endsWith("]")) {
                return JSON.parseArray(json, JSONObject.class, JSONReader.Feature.AllowUnQuotedFieldNames);
            }
        } catch (RuntimeException ex) {
            throw exception(AJ_DATA_SET_RESULT_PARSE_FAILED, StrUtil.maxLength(ex.getMessage(), 200));
        }
        // 2. 其他：一個空物件，同源
        List<JSONObject> result = new ArrayList<>();
        result.add(new JSONObject());
        return result;
    }

    /**
     * 同源 executeElasticsearchSql 的結果解析：columns 的 name 作鍵，rows 的每個值取字串
     *
     * @param body 響應體，null（空響應體）時沒有資料（源返回 null，這裡統一為空列表）
     * @return 資料行
     */
    static List<JSONObject> parseElasticsearchResult(JSONObject body) {
        List<JSONObject> result = new ArrayList<>();
        if (body == null) {
            return result;
        }
        try {
            // 按列名把每行的值拼成物件，列順序即欄位順序
            JSONArray columns = body.getJSONArray("columns");
            JSONArray rows = body.getJSONArray("rows");
            for (int i = 0; i < rows.size(); i++) {
                JSONArray row = rows.getJSONArray(i);
                JSONObject jsonObject = new JSONObject();
                for (int j = 0; j < row.size(); j++) {
                    // 同源 fastjson 1 的 getString：非 null 取 toString（Fastjson2 的 getString 會把巢狀物件轉成 JSON 文字）
                    Object value = row.get(j);
                    jsonObject.put(columns.getJSONObject(j).getString("name"), value == null ? null : value.toString());
                }
                result.add(jsonObject);
            }
        } catch (RuntimeException ex) {
            throw exception(AJ_DATA_SET_RESULT_PARSE_FAILED, StrUtil.maxLength(String.valueOf(ex.getMessage()), 200));
        }
        return result;
    }

    // ========== 第三方權限驗證 ==========

    /**
     * 獲得第三方權限驗證配置
     *
     * @param config 連線配置
     * @return 權限驗證配置；沒有配置（或為 null）時返回 null
     */
    private static JSONObject getAuthConfig(JSONObject config) {
        Object auth = config.get(CONFIG_KEY_AUTH);
        if (auth == null) {
            return null;
        }
        if (!(auth instanceof Map)) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "第三方權限驗證必須是 JSON 物件");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) auth;
        return auth instanceof JSONObject ? (JSONObject) auth : new JSONObject(map);
    }

    /**
     * 驗證第三方權限驗證配置，提示都是固定文字，不帶配置內容：
     * 1. 只有 HTTP 資料來源支援；權限驗證請求的地址、請求方式、權杖路徑、目標請求頭必填
     * 2. 權限驗證請求不替換引數，不能有 ${引數}：訪問者的查詢引數不能改變權限驗證請求。先於下面的解析檢查，提示明確
     * 3. 請求方式；目標請求頭名稱合法、且不是 Host；請求頭是 JSON 物件；權限驗證地址是帶主機的 http、https 地址
     * 4. 業務請求地址有固定的源（協議、主機、埠），見 {@link #getStaticOrigin}：否則查詢引數可以把帶權杖的請求發往其他地址
     */
    private static void validateAuthConfig(AjDataSourceTypeEnum type, JSONObject config, JSONObject auth) {
        if (type != AjDataSourceTypeEnum.HTTP) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "只有 HTTP 資料來源支援第三方權限驗證");
        }
        // 1. 必填項
        for (String key : new String[]{CONFIG_KEY_API_URL, CONFIG_KEY_METHOD, AUTH_KEY_TOKEN_PATH, AUTH_KEY_TOKEN_HEADER}) {
            if (StrUtil.isBlank(auth.getString(key))) {
                throw exception(AJ_PARAM_REQUIRED, CONFIG_KEY_AUTH + "." + key);
            }
        }
        // 2. 權限驗證請求不能有 ${引數}
        for (String key : new String[]{CONFIG_KEY_API_URL, CONFIG_KEY_HEADER, CONFIG_KEY_BODY}) {
            if (StrUtil.contains(auth.getString(key), PLACEHOLDER_PREFIX)) {
                throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "權限驗證請求不支援 ${引數}");
            }
        }
        // 3.1 請求方式、目標請求頭名稱
        if (!isAllowedMethod(auth.getString(CONFIG_KEY_METHOD))) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "權限驗證請求方式只支援 " + String.join("、", allowedMethods()));
        }
        validateTokenHeader(auth);
        // 3.2 請求頭、權限驗證地址
        parseAuthHeaders(auth.getString(CONFIG_KEY_HEADER));
        if (getOrigin(auth.getString(CONFIG_KEY_API_URL)) == null) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "權限驗證請求地址須是帶主機的 http、https 地址");
        }
        // 4. 業務請求地址有固定的源
        if (getStaticOrigin(config.getString(CONFIG_KEY_API_URL)) == null) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, STATIC_ORIGIN_REQUIRED);
        }
    }

    /**
     * 驗證權杖請求頭名稱：合法的請求頭名稱，且不是 Host（不區分大小寫，去掉首尾空白後比較）
     *
     * @return 去掉首尾空白的名稱
     */
    private static String validateTokenHeader(JSONObject auth) {
        String tokenHeader = StrUtil.trimToEmpty(auth.getString(AUTH_KEY_TOKEN_HEADER));
        if (!HEADER_NAME.matcher(tokenHeader).matches() || HttpHeaders.HOST.equalsIgnoreCase(tokenHeader)) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "權杖請求頭名稱不合法，且不能是 Host");
        }
        return tokenHeader;
    }

    /**
     * 解析權限驗證請求頭：JSON 物件，值轉成字串（null 為空串），值不能是物件、陣列；空白表示沒有請求頭。
     *
     * 權限驗證請求頭裡有帳號、金鑰：不用宿主 JsonUtils（解析失敗時會把原文記入日誌），解析失敗只給固定提示，不列印、不回顯原文和底層異常
     */
    private static Map<String, String> parseAuthHeaders(String header) {
        Map<String, String> headers = new LinkedHashMap<>();
        if (StrUtil.isBlank(header)) {
            return headers;
        }
        Object json;
        try {
            json = JSON.parse(header, JSONReader.Feature.AllowUnQuotedFieldNames); // 同 fastjson 1.x API 的寬鬆解析
        } catch (RuntimeException ex) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, AUTH_HEADER_INVALID);
        }
        if (!(json instanceof Map)) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, AUTH_HEADER_INVALID);
        }
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) json).entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Map || value instanceof Collection) {
                throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, AUTH_HEADER_INVALID);
            }
            headers.put(String.valueOf(entry.getKey()), value == null ? "" : String.valueOf(value));
        }
        return headers;
    }

    /**
     * 請求地址的源：小寫的協議、主機，以及埠（沒有時 http 為 80、https 為 443）
     *
     * @param url 請求地址
     * @return 源；不是帶主機的 http、https 地址時（含解析不出主機、只有原始 authority 的地址）返回 null
     */
    static String getOrigin(String url) {
        URI uri;
        try {
            uri = parseUri(url);
        } catch (ServiceException ex) {
            return null;
        }
        String scheme = StrUtil.nullToEmpty(uri.getScheme()).toLowerCase(Locale.ROOT);
        int port = uri.getPort();
        if ("http".equals(scheme)) {
            port = port >= 0 ? port : 80;
        } else if ("https".equals(scheme)) {
            port = port >= 0 ? port : 443;
        } else {
            return null;
        }
        return scheme + "://" + uri.getHost().toLowerCase(Locale.ROOT) + ":" + port;
    }

    /**
     * 開啟第三方權限驗證時，業務請求地址固定的源：協議、主機、埠所在的部分（:// 之後第一個 /、?、# 之前）不能有 ${引數}，
     * 且這部分本身能解析出 http、https 協議和主機，見 {@link #getOrigin}
     *
     * 這部分固定時，引數替換隻會改變路徑、查詢串；取數時還會比較替換之後的地址，見 {@link #withAuthToken}
     *
     * @param apiUrl 請求地址，引數替換之前
     * @return 源；不滿足時返回 null
     */
    static String getStaticOrigin(String apiUrl) {
        String url = StrUtil.trimToEmpty(apiUrl);
        int schemeEnd = url.indexOf("://");
        if (schemeEnd < 0) {
            return null;
        }
        int end = schemeEnd + 3;
        while (end < url.length() && "/?#".indexOf(url.charAt(end)) < 0) {
            end++;
        }
        String prefix = url.substring(0, end);
        return prefix.contains(PLACEHOLDER_PREFIX) ? null : getOrigin(prefix);
    }

    /**
     * 第三方權限驗證：先按配置的權限驗證請求取得權杖，再寫入業務請求的目標請求頭，覆蓋同名（不區分大小寫、去掉首尾空白比較）的請求頭
     *
     * 權限驗證請求不替換引數，權杖也不放入引數，訪問者的查詢引數不能改變權限驗證請求、讀取或覆蓋權杖；權杖不快取，每次取數都重新請求。
     * 權限驗證失敗時丟擲異常，不發業務請求。業務請求的目的地只由配置的地址決定：配置的地址有固定的源，引數替換後仍是同一個源；
     * 去掉請求頭 Host（引數替換後的請求頭可能帶有），由請求地址生成；業務請求由呼叫方按攜帶憑據發出（不跟隨重定向）
     *
     * @param auth    權限驗證配置，見 {@link #getAuthConfig}
     * @param apiUrl  業務請求地址，引數替換之前
     * @param url     業務請求地址，引數替換之後
     * @param headers 業務請求的請求頭，引數替換之後
     * @return 寫入權杖後的請求頭
     */
    private Map<String, String> withAuthToken(JSONObject auth, String apiUrl, String url, Map<String, String> headers) {
        // 1. 已儲存的配置也再驗證一次：業務請求地址有固定的源，引數替換後仍是同一個源，才傳送權杖
        String origin = getStaticOrigin(apiUrl);
        if (origin == null) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, STATIC_ORIGIN_REQUIRED);
        }
        if (!origin.equals(getOrigin(url))) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "引數替換後，請求地址的協議、主機、埠與配置的不一致");
        }
        String tokenHeader = validateTokenHeader(auth);
        // 2. 取得權杖，寫入目標請求頭；去掉 Host 請求頭
        String token = requestToken(auth);
        Map<String, String> result = new LinkedHashMap<>(headers);
        result.keySet().removeIf(name -> name != null
                && (tokenHeader.equalsIgnoreCase(name.trim()) || HttpHeaders.HOST.equalsIgnoreCase(name.trim())));
        result.put(tokenHeader, StrUtil.nullToEmpty(auth.getString(AUTH_KEY_TOKEN_PREFIX)) + token);
        return result;
    }

    /**
     * 發出權限驗證請求，按權杖路徑從 JSON 響應中讀取權杖
     *
     * 失敗時的提示、日誌都不帶權限驗證響應的內容、權限驗證配置：取數可能來自匿名分享，第三方的響應、憑據不能經錯誤提示外洩
     *
     * @param auth 權限驗證配置
     * @return 權杖
     */
    private String requestToken(JSONObject auth) {
        // 1. 發出權限驗證請求：同業務請求，只認 JSON 響應；不跟隨重定向，3xx 按失敗
        Object response;
        try {
            response = execute(true, StrUtil.trim(auth.getString(CONFIG_KEY_API_URL)), auth.getString(CONFIG_KEY_METHOD),
                    parseAuthHeaders(auth.getString(CONFIG_KEY_HEADER)), auth.getString(CONFIG_KEY_BODY), Object.class);
        } catch (ServiceException ex) {
            log.warn("[requestToken][權限驗證請求失敗，錯誤碼({})]", ex.getCode());
            throw exception(AJ_DATA_SOURCE_AUTH_FAILED, "權限驗證請求失敗，請檢查權限驗證配置");
        }
        // 2. 按權杖路徑讀取：只接受非空白的字串、數字
        Object token = null;
        if (response instanceof Map || response instanceof List) {
            try {
                token = BeanUtil.getProperty(response, StrUtil.trim(auth.getString(AUTH_KEY_TOKEN_PATH)));
            } catch (RuntimeException ex) { // 路徑與響應結構不符，例如說下標越界
                log.debug("[requestToken][按權杖路徑讀取失敗：{}]", ex.getClass().getSimpleName());
            }
        }
        if (!(token instanceof CharSequence || token instanceof Number) || StrUtil.isBlank(token.toString())) {
            throw exception(AJ_DATA_SOURCE_AUTH_FAILED, "權限驗證響應中沒有找到權杖，請檢查權杖路徑");
        }
        return token.toString();
    }

    /**
     * 開啟第三方權限驗證時發出業務請求、解析結果：同 {@link #query} 的 HTTP 分支，但按攜帶憑據發出（不跟隨重定向，錯誤提示脫敏）；
     * 解析失敗的提示同樣不帶響應內容
     */
    private List<JSONObject> queryWithAuth(String url, String method, Map<String, String> headers, String body) {
        if (acceptsText(headers, false)) {
            String text = execute(true, url, method, headers, body, String.class);
            try {
                return parseHttpText(text);
            } catch (ServiceException ex) {
                throw exception(AJ_DATA_SET_RESULT_PARSE_FAILED, CREDENTIAL_DETAIL_HIDDEN);
            }
        }
        Object response = execute(true, url, method, headers, body, Object.class);
        try {
            return parseHttpResult(JSON.toJSONString(response));
        } catch (ServiceException ex) {
            throw exception(AJ_DATA_SET_RESULT_PARSE_FAILED, CREDENTIAL_DETAIL_HIDDEN);
        }
    }

    // ========== 發出請求 ==========

    /**
     * 發出請求，同源 restTemplate.exchange(..., Object.class)：按響應 Content-Type 轉換響應體
     *
     * @param url     引數替換之後的地址
     * @param method  請求方式
     * @param headers 引數替換之後的請求頭，可為 null
     * @param body    請求體，可為 null；只在 POST、PUT、PATCH 時傳送
     * @return 響應體：JSON 物件為 Map，陣列為 List，字串、數字、布林原樣；空響應體為 null
     */
    public Object execute(String url, String method, Map<String, String> headers, String body) {
        return execute(url, method, headers, body, Object.class);
    }

    /**
     * 發出請求，按指定型別轉換響應體；同源 Elasticsearch SQL 用 JSONObject 接收
     *
     * @param url          引數替換之後的地址
     * @param method       請求方式
     * @param headers      引數替換之後的請求頭，可為 null
     * @param body         請求體，可為 null；只在 POST、PUT、PATCH 時傳送
     * @param responseType 響應體型別
     * @return 響應體；空響應體為 null
     */
    public <T> T execute(String url, String method, Map<String, String> headers, String body, Class<T> responseType) {
        return execute(false, url, method, headers, body, responseType);
    }

    /**
     * 發出請求，按指定型別轉換響應體
     *
     * @param credential   是否攜帶第三方權限驗證的憑據（權限驗證請求、寫入權杖的業務請求）：用 {@link #noRedirectRestTemplate} 發出，不跟隨重定向；
     *                     失敗的提示、日誌只有狀態碼、異常型別等通用診斷，不帶響應內容、異常資訊
     * @param url          引數替換之後的地址
     * @param method       請求方式
     * @param headers      引數替換之後的請求頭，可為 null
     * @param body         請求體，可為 null；只在 POST、PUT、PATCH 時傳送
     * @param responseType 響應體型別
     * @return 響應體；空響應體為 null
     */
    private <T> T execute(boolean credential, String url, String method, Map<String, String> headers, String body,
                          Class<T> responseType) {
        // 1. 驗證地址、請求方式
        URI uri = parseUri(url);
        String upperMethod = StrUtil.nullToEmpty(method).trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_METHODS.contains(upperMethod)) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "請求方式只支援 " + String.join("、", ALLOWED_METHODS));
        }

        // 2. 請求頭、請求體：請求體只隨 POST、PUT、PATCH 傳送，null 按空串
        boolean withBody = BODY_METHODS.contains(upperMethod);
        HttpHeaders requestHeaders = buildHeaders(headers, withBody);
        HttpEntity<?> request;
        if (credential && withBody) {
            // 攜帶憑據：請求體按 byte[] 寫，RestTemplate 的 DEBUG 日誌不列印內容。編碼、Content-Type 同 StringHttpMessageConverter：
            // 按 Content-Type 的字符集編碼，沒有字符集時 UTF-8；沒有 Content-Type 時為 text/plain;charset=UTF-8
            MediaType contentType = requestHeaders.getContentType();
            if (contentType == null) {
                contentType = new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8);
                requestHeaders.setContentType(contentType);
            }
            Charset charset = contentType.getCharset() != null ? contentType.getCharset() : StandardCharsets.UTF_8;
            request = new HttpEntity<>(StrUtil.nullToEmpty(body).getBytes(charset), requestHeaders);
        } else {
            request = new HttpEntity<>(withBody ? StrUtil.nullToEmpty(body) : null, requestHeaders);
        }

        // 3. 發出請求：按 Content-Type 轉換響應體；失敗都按連線失敗返回，資訊不帶請求地址
        RestTemplate template = credential ? noRedirectRestTemplate : restTemplate;
        try {
            return template.exchange(uri, HttpMethod.valueOf(upperMethod), request, responseType).getBody();
        } catch (RestClientResponseException ex) {
            // 3.1 攜帶憑據：只有狀態碼；3xx 不跟隨重定向，按失敗
            int status = ex.getStatusCode().value();
            if (credential) {
                log.warn("[execute][攜帶權限驗證憑據的請求失敗，狀態碼({})]", status);
                throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, ex.getStatusCode().is3xxRedirection()
                        ? "HTTP " + status + "，攜帶權限驗證憑據的請求不跟隨重定向" : "HTTP " + status + "，" + CREDENTIAL_DETAIL_HIDDEN);
            }
            // 3.2 4xx、5xx：同 Spring 5 的格式「狀態碼 狀態描述: "響應體"」，Spring 6 的資訊還帶請求地址
            String responseBody = ex.getResponseBodyAsString();
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, brief(status + " " + ex.getStatusText()
                    + ": " + (responseBody.isEmpty() ? "[no body]" : "\"" + responseBody + "\"")));
        } catch (ResourceAccessException ex) {
            // 3.3 IO 異常（連線被拒、超時等）：只取異常本身的資訊，RestTemplate 的資訊帶完整地址；攜帶憑據時只有異常型別
            Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
            if (credential) {
                log.warn("[execute][攜帶權限驗證憑據的請求失敗：{}]", cause.getClass().getSimpleName());
                throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, "請求失敗（" + cause.getClass().getSimpleName() + "），"
                        + CREDENTIAL_DETAIL_HIDDEN);
            }
            log.warn("[execute][HTTP 請求失敗：{}]", cause.getMessage());
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, brief(StrUtil.blankToDefault(cause.getMessage(), cause.getClass().getSimpleName())));
        } catch (RestClientException ex) {
            // 3.4 響應體無法轉換：Content-Type 不是 JSON、JSON 不合法等；附上最內層原因（Spring 5 的資訊裡有，Spring 6 不再拼接）。
            //     攜帶憑據時不帶原因
            if (credential) {
                throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, "響應無法按 JSON 轉換，" + CREDENTIAL_DETAIL_HIDDEN);
            }
            String message = ex.getMessage();
            Throwable root = ex.getMostSpecificCause();
            if (root != ex && StrUtil.isNotBlank(root.getMessage())) {
                message = message + "; " + root.getMessage();
            }
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, brief(message));
        }
    }

    /**
     * 請求頭 Accept（名稱不區分大小寫）是否允許文字：其中有 text 型別（如 text/html、text/plain、text/*）且 q 大於 0 的媒體型別。
     * 允許時 HTTP 資料集取數、HTTP 資料來源測試連線都按 String 接收響應體，不看響應的 Content-Type（參考上游 AJ-Report PR !118）；
     * 不允許時同源，只認 JSON 響應。*&#47;* 等非 text 型別、q=0、Accept 不合法都按不允許
     *
     * @param headers 引數替換之後的請求頭，可為 null
     */
    public static boolean acceptsText(Map<String, String> headers) {
        return acceptsText(headers, true);
    }

    /**
     * 同 {@link #acceptsText(Map)}
     *
     * @param headers     引數替換之後的請求頭，可為 null
     * @param logInvalid  Accept 不合法時是否在 DEBUG 日誌裡記錄原值、異常資訊；攜帶第三方權限驗證憑據的請求不記錄
     *                    （權杖可以寫入 Accept 等任意目標請求頭）
     */
    private static boolean acceptsText(Map<String, String> headers, boolean logInvalid) {
        if (headers == null) {
            return false;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (!HttpHeaders.ACCEPT.equalsIgnoreCase(entry.getKey()) || StrUtil.isBlank(entry.getValue())) {
                continue;
            }
            try {
                for (MediaType mediaType : MediaType.parseMediaTypes(entry.getValue())) {
                    if ("text".equalsIgnoreCase(mediaType.getType()) && mediaType.getQualityValue() > 0) {
                        return true;
                    }
                }
            } catch (IllegalArgumentException ex) { // InvalidMediaTypeException：Accept 不合法，同沒有設定
                if (logInvalid) {
                    log.debug("[acceptsText][Accept({}) 不合法：{}]", entry.getValue(), ex.getMessage());
                }
            }
        }
        return false;
    }

    /**
     * 請求頭：呼叫方的優先，名稱為空的不傳送，值為 null 的按空串；Content-Type 只隨請求體傳送，空白同沒有設定；
     * 再補上呼叫方沒傳的預設請求頭。Accept 由 RestTemplate 按響應型別設定，呼叫方傳了時以呼叫方為準
     */
    private static HttpHeaders buildHeaders(Map<String, String> headers, boolean withBody) {
        HttpHeaders requestHeaders = new HttpHeaders();
        if (headers != null) {
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                if (StrUtil.isBlank(entry.getKey())) {
                    continue;
                }
                String value = StrUtil.nullToEmpty(entry.getValue());
                if (HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(entry.getKey())) {
                    if (!withBody || StrUtil.isBlank(value)) {
                        continue; // 沒有設定時由 StringHttpMessageConverter 補 text/plain;charset=UTF-8
                    }
                    try {
                        MediaType.parseMediaType(value);
                    } catch (InvalidMediaTypeException ex) {
                        throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "請求頭 Content-Type 不合法");
                    }
                }
                requestHeaders.set(entry.getKey(), value);
            }
        }
        for (String[] header : DEFAULT_HEADERS) {
            if (!requestHeaders.containsHeader(header[0])) {
                requestHeaders.set(header[0], header[1]);
            }
        }
        return requestHeaders;
    }

    /**
     * 錯誤資訊：壓縮空白並限長
     */
    private static String brief(String message) {
        return StrUtil.maxLength(StrUtil.nullToEmpty(message).replaceAll("\\s+", " ").trim(), MAX_ERROR_LENGTH);
    }

    /**
     * 響應體大小限制：配置了 max-response-bytes 時，把最終響應體（重定向、解壓之後）完整讀進不超過上限的快取，
     * 再交給 RestTemplate 轉換；超過上限時丟擲 AJ_HTTP_RESPONSE_TOO_LARGE，4xx、5xx 的響應體同樣受限。
     * 不能邊轉換邊計數：Jackson 讀完根節點就停，剩餘內容在關閉響應時被讀掉、不計數。上限按每次請求時的配置讀取
     */
    private ClassicHttpResponse limitResponse(ClassicHttpRequest request, ExecChain.Scope scope, ExecChain chain)
            throws IOException, HttpException {
        ClassicHttpResponse response = chain.proceed(request, scope);
        int maxBytes = properties.getHttp().getMaxResponseBytes();
        org.apache.hc.core5.http.HttpEntity entity = response.getEntity();
        if (maxBytes <= 0 || entity == null) {
            return response;
        }
        InputStream in = null;
        byte[] content;
        try {
            // 1. Content-Length 已超過上限時不讀
            if (entity.getContentLength() > maxBytes) {
                throw exception(AJ_HTTP_RESPONSE_TOO_LARGE, maxBytes);
            }
            // 2. 讀到末尾，累計超過上限立即停止；讀完後關閉，連線歸還連線池
            in = entity.getContent();
            content = in != null ? readLimited(in, maxBytes) : new byte[0];
            if (in != null) {
                in.close();
            }
        } catch (IOException | RuntimeException ex) {
            // 3. 超限、讀取失敗：先關閉連線、不再複用，避免關閉流時把剩餘內容讀完
            scope.execRuntime.discardEndpoint();
            IoUtil.close(in);
            throw ex;
        }
        // 4. 換成快取的響應體；Content-Type 等由 RestTemplate 從響應頭讀取
        response.setEntity(new ByteArrayEntity(content, (ContentType) null));
        return response;
    }

    /**
     * 讀取全部內容，累計超過上限時丟擲 AJ_HTTP_RESPONSE_TOO_LARGE
     */
    private static byte[] readLimited(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            if ((long) out.size() + read > maxBytes) {
                throw exception(AJ_HTTP_RESPONSE_TOO_LARGE, maxBytes);
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /**
     * 解析請求地址：只驗證格式和主機，不限制協議、主機、埠
     */
    private static URI parseUri(String url) {
        // 1. 必填
        if (StrUtil.isBlank(url)) {
            throw exception(AJ_PARAM_REQUIRED, "apiUrl");
        }
        // 2. 先編碼非法字元再解析，同 RestTemplate 對字串地址的處理
        URI uri;
        try {
            uri = new URI(encodeIllegalChars(url.trim()));
        } catch (URISyntaxException ex) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "請求地址格式不正確");
        }
        // 3. 必須有主機：相對地址、file: 這類沒有主機的地址不傳送
        if (StrUtil.isBlank(uri.getHost())) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "請求地址缺少主機");
        }
        return uri;
    }

    /**
     * 地址裡 URI 不允許的字元（空格、中文、引號等）按 UTF-8 百分號編碼；合法的 %XX 保持不變，其他 % 編碼為 %25。
     * 對齊 AJ-Report 的 RestTemplate：字串地址裡未編碼的字元由它編碼，引數替換進地址的值不需要呼叫方編碼
     */
    static String encodeIllegalChars(String url) {
        StringBuilder builder = null; // 遇到第一個要編碼的字元才建立，地址全部合法時原樣返回
        for (int i = 0; i < url.length(); i++) {
            // 1. 合法字元、後跟兩位十六進位制數字的 % 原樣保留
            char ch = url.charAt(i);
            boolean keep = isUriChar(ch) || (ch == '%' && i + 2 < url.length()
                    && CharUtil.isHexChar(url.charAt(i + 1)) && CharUtil.isHexChar(url.charAt(i + 2)));
            if (keep) {
                if (builder != null) {
                    builder.append(ch);
                }
                continue;
            }
            // 2. 其餘字元按 UTF-8 編碼成 %XX；代理對（如 emoji）作為一個字元一起編碼
            if (builder == null) {
                builder = new StringBuilder(url.length() + 16).append(url, 0, i);
            }
            int end = i + 1;
            if (Character.isHighSurrogate(ch) && end < url.length() && Character.isLowSurrogate(url.charAt(end))) {
                end++;
            }
            for (byte b : url.substring(i, end).getBytes(StandardCharsets.UTF_8)) {
                builder.append('%').append(Character.toUpperCase(Character.forDigit((b >> 4) & 0xF, 16)))
                        .append(Character.toUpperCase(Character.forDigit(b & 0xF, 16)));
            }
            i = end - 1;
        }
        return builder == null ? url : builder.toString();
    }

    /**
     * RFC 3986 的非保留字元與保留字元
     */
    private static boolean isUriChar(char ch) {
        return (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')
                || "-._~:/?#[]@!$&'()*+,;=".indexOf(ch) >= 0;
    }

    @PreDestroy
    public void destroy() {
        try {
            client.close();
        } catch (IOException ex) {
            log.debug("[destroy][關閉 HTTP 客戶端失敗：{}]", ex.getMessage());
        }
        connectionManager.close();
    }

    /**
     * @return 請求方式是否被允許
     */
    public static boolean isAllowedMethod(String method) {
        return method != null && ALLOWED_METHODS.contains(method.trim().toUpperCase(Locale.ROOT));
    }

    /**
     * @return 允許的請求方式，用於提示
     */
    public static List<String> allowedMethods() {
        return Collections.unmodifiableList(new ArrayList<>(ALLOWED_METHODS));
    }

    /**
     * 長連線保持時間，同 AJ-Report 的 HttpClientConfig#connectionKeepAliveStrategy：
     * 響應頭 Keep-Alive 的 timeout（秒）> 目標主機的配置 keep-alive-target-host（主機名不區分大小寫）> keep-alive-seconds
     */
    static class AjKeepAliveStrategy implements ConnectionKeepAliveStrategy {

        /**
         * HTTP 資料來源設定
         */
        private final AjReportProperties.Http http;

        AjKeepAliveStrategy(AjReportProperties.Http http) {
            this.http = http;
        }

        @Override
        public TimeValue getKeepAliveDuration(HttpResponse response, HttpContext context) {
            // 1. 響應頭 Keep-Alive 的 timeout
            Iterator<HeaderElement> iterator = MessageSupport.iterate(response, HeaderElements.KEEP_ALIVE);
            while (iterator.hasNext()) {
                HeaderElement element = iterator.next();
                if (element.getValue() != null && "timeout".equalsIgnoreCase(element.getName())) {
                    try {
                        return TimeValue.ofSeconds(Long.parseLong(element.getValue()));
                    } catch (NumberFormatException ex) {
                        log.warn("[getKeepAliveDuration][響應頭 Keep-Alive 的 timeout 不合法：{}]", element.getValue());
                    }
                }
            }
            // 2. 目標主機單獨配置的保持時間
            RouteInfo route = context instanceof HttpClientContext ? ((HttpClientContext) context).getHttpRoute() : null;
            Map<String, Integer> targetHosts = http.getKeepAliveTargetHost();
            if (route != null && route.getTargetHost() != null && targetHosts != null) {
                String hostName = route.getTargetHost().getHostName();
                for (Map.Entry<String, Integer> entry : targetHosts.entrySet()) {
                    if (entry.getValue() != null && hostName.equalsIgnoreCase(entry.getKey())) {
                        return TimeValue.ofSeconds(entry.getValue());
                    }
                }
            }
            // 3. 預設保持時間
            return TimeValue.ofSeconds(http.getKeepAliveSeconds());
        }

    }

    /**
     * 重試策略，同 HttpClient 4 的 DefaultHttpRequestRetryHandler(retryCount, requestSentRetryEnabled = true)
     */
    static class AjRetryStrategy implements HttpRequestRetryStrategy {

        private static final List<Class<? extends IOException>> NON_RETRIABLE = Arrays.asList(
                InterruptedIOException.class, UnknownHostException.class, ConnectException.class, SSLException.class);

        /**
         * 最大重試次數
         */
        private final int retryTimes;

        AjRetryStrategy(int retryTimes) {
            this.retryTimes = retryTimes;
        }

        @Override
        public boolean retryRequest(HttpRequest request, IOException exception, int execCount, HttpContext context) {
            if (execCount > retryTimes) {
                return false;
            }
            for (Class<? extends IOException> clazz : NON_RETRIABLE) {
                if (clazz.isInstance(exception)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public boolean retryRequest(HttpResponse response, int execCount, HttpContext context) {
            return false;
        }

        @Override
        public TimeValue getRetryInterval(HttpResponse response, int execCount, HttpContext context) {
            return TimeValue.ZERO_MILLISECONDS;
        }

    }

    /**
     * 重定向判斷，同 HttpClient 4.5 的 DefaultRedirectStrategy#isRedirected；
     * 重定向後的請求方式由 HttpClient 5 處理：303 改為 GET（HEAD 不變），其他保持原方式
     */
    static class AjRedirectStrategy extends DefaultRedirectStrategy {

        @Override
        public boolean isRedirected(HttpRequest request, HttpResponse response, HttpContext context) {
            String method = request.getMethod();
            boolean redirectable = "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method);
            switch (response.getCode()) {
                case HttpStatus.SC_MOVED_TEMPORARILY:
                    return redirectable && response.containsHeader(HttpHeaders.LOCATION);
                case HttpStatus.SC_MOVED_PERMANENTLY:
                case HttpStatus.SC_TEMPORARY_REDIRECT:
                case HttpStatus.SC_PERMANENT_REDIRECT:
                    return redirectable;
                case HttpStatus.SC_SEE_OTHER:
                    return true;
                default:
                    return false;
            }
        }

    }

}
