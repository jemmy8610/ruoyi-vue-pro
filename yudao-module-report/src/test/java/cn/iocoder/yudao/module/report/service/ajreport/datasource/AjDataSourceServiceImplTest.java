package cn.iocoder.yudao.module.report.service.ajreport.datasource;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.biz.system.dict.dto.DictDataRespDTO;
import cn.iocoder.yudao.framework.common.core.KeyValue;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo.AjDataSourcePageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo.AjDataSourceSaveReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo.AjDataSourceTestReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.datasource.AjDataSourceMapper;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.cache.AjDataSetResultCache;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.http.AjHttpExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.http.AjHttpRequestConfig;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc.AjJdbcConnectionConfig;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc.AjJdbcManager;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.mongodb.AjMongoConnectionConfig;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.mongodb.AjMongoExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.redis.AjRedisConnectionConfig;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.redis.AjRedisExecutor;
import cn.iocoder.yudao.module.system.api.dict.DictDataApi;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import tools.jackson.core.JacksonException;
import jakarta.annotation.Resource;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceExceptionCode;
import static cn.iocoder.yudao.module.report.enums.DictTypeConstants.AJ_DATA_SOURCE_TYPE;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * {@link AjDataSourceServiceImpl} 的單元測試類：H2 + Mock 的 4 個資料來源執行器、DictDataApi。
 * 執行器的配置驗證、測試連線按真實方法執行，只 mock 建立連線、發請求的低層方法。
 * 字典是資料來源型別的唯一來源：每個用例預設 mock 字典啟用全部 15 種型別（同初始化 SQL），需要時再覆蓋
 *
 * @author 芋道原始碼
 */
@Import({AjDataSourceServiceImpl.class, AjDataSetResultCache.class,
        AjDataSourceServiceImplTest.PropertiesConfig.class, AjDataSourceServiceImplTest.ExecutorConfig.class})
public class AjDataSourceServiceImplTest extends BaseDbUnitTest {

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AjReportProperties.class)
    static class PropertiesConfig {
    }

    /**
     * 資料來源執行器的 Mock：Service 初始化時按 getFamily 建立路由，@MockitoBean 建立時還沒有打樁，所以這裡手工建立並預先打樁
     */
    @Configuration(proxyBeanMethods = false)
    static class ExecutorConfig {

        @Bean
        public AjJdbcManager jdbcManager() {
            return mockExecutor(AjJdbcManager.class, AjDataSourceTypeEnum.Family.JDBC);
        }

        @Bean
        public AjHttpExecutor httpExecutor() {
            return mockExecutor(AjHttpExecutor.class, AjDataSourceTypeEnum.Family.HTTP);
        }

        @Bean
        public AjMongoExecutor mongoExecutor() {
            return mockExecutor(AjMongoExecutor.class, AjDataSourceTypeEnum.Family.MONGODB);
        }

        @Bean
        public AjRedisExecutor redisExecutor() {
            return mockExecutor(AjRedisExecutor.class, AjDataSourceTypeEnum.Family.REDIS);
        }

    }

    /**
     * 建立執行器的 Mock：getFamily 返回指定值，配置驗證、測試連線按真實方法執行（最終呼叫被 mock 的低層方法）
     */
    private static <T extends AjDataSourceExecutor> T mockExecutor(Class<T> clazz, AjDataSourceTypeEnum.Family family) {
        T executor = mock(clazz);
        stubExecutor(executor, family);
        return executor;
    }

    private static void stubExecutor(AjDataSourceExecutor executor, AjDataSourceTypeEnum.Family family) {
        when(executor.getFamily()).thenReturn(family);
        doCallRealMethod().when(executor).validateConfig(any(), any());
        doCallRealMethod().when(executor).testConnection(any(), any());
    }

    private static final String MYSQL_DRIVER = "com.mysql.cj.jdbc.Driver";
    private static final String MYSQL_URL = "jdbc:mysql://127.0.0.1:3306/db";

    @Resource
    private AjDataSourceServiceImpl service;
    @Resource
    private AjDataSourceMapper mapper;
    @Resource
    private AjReportProperties properties;
    @Resource
    private DataSource dataSource;

    @Resource
    private AjJdbcManager jdbcManager;
    @Resource
    private AjHttpExecutor httpExecutor;
    @Resource
    private AjMongoExecutor mongoExecutor;
    @Resource
    private AjRedisExecutor redisExecutor;
    @MockitoBean
    private DictDataApi dictDataApi;

    @BeforeEach
    public void setUp() {
        Mockito.reset(jdbcManager, httpExecutor, mongoExecutor, redisExecutor, dictDataApi);
        stubExecutor(jdbcManager, AjDataSourceTypeEnum.Family.JDBC);
        stubExecutor(httpExecutor, AjDataSourceTypeEnum.Family.HTTP);
        stubExecutor(mongoExecutor, AjDataSourceTypeEnum.Family.MONGODB);
        stubExecutor(redisExecutor, AjDataSourceTypeEnum.Family.REDIS);
        mockAllTypesEnabled();
    }

    /**
     * 斷言沒有建立連線、發出請求：配置驗證會經過執行器，但不呼叫它們建立連線、發請求的方法
     */
    private void verifyNoConnection() {
        verify(jdbcManager, never()).testConnection(any());
        verify(jdbcManager, never()).query(any(), any(AjJdbcConnectionConfig.class), any(), any());
        verify(httpExecutor, never()).execute(any(), any(), any(), any());
        verify(httpExecutor, never()).execute(any(), any(), any(), any(), any());
        verify(mongoExecutor, never()).testConnection(any());
        verify(redisExecutor, never()).testConnection(any());
    }

    // ========== 構造引數 ==========

    private static String jdbcConfig(String url, String username, String password) {
        JSONObject config = new JSONObject();
        config.put("driverName", MYSQL_DRIVER);
        config.put("jdbcUrl", url);
        config.put("username", username);
        if (password != null) {
            config.put("password", password);
        }
        return config.toJSONString();
    }

    private static String httpConfig(String apiUrl, String method, String header, String body) {
        JSONObject config = new JSONObject();
        config.put("apiUrl", apiUrl);
        config.put("method", method);
        config.put("header", header);
        config.put("body", body);
        return config.toJSONString();
    }

    private static AjDataSourceSaveReqVO saveReq(String code, String type, String config) {
        AjDataSourceSaveReqVO reqVO = new AjDataSourceSaveReqVO();
        reqVO.setCode(code);
        reqVO.setName("名稱-" + code);
        reqVO.setDescription("描述");
        reqVO.setType(type);
        reqVO.setConfig(config);
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        return reqVO;
    }

    private Long createMysql(String code, String password) {
        return service.createDataSource(saveReq(code, "mysql", jdbcConfig(MYSQL_URL, "root", password)));
    }

    private Long createHttp(String code, String header) {
        return service.createDataSource(saveReq(code, "http",
                httpConfig("http://api.example.com/data", "POST", header, "{\"k\":\"v\"}")));
    }

    private JSONObject storedConfig(Long id) {
        return JSONObject.parseObject(mapper.selectById(id).getConfig());
    }

    private AjDataSourceSaveReqVO updateReq(Long id, String config) {
        AjDataSourceDO db = mapper.selectById(id);
        AjDataSourceSaveReqVO reqVO = saveReq(db.getCode(), db.getType(), config);
        reqVO.setId(id);
        reqVO.setVersion(db.getVersion());
        reqVO.setStatus(db.getStatus()); // 同前端：修改時帶上詳情裡的狀態
        return reqVO;
    }

    // ========== 新增 ==========

    @Test
    public void testCreate_mysql_configStoredAsIs() {
        // 準備引數：連線串首尾帶空白、口令為明文
        AjDataSourceSaveReqVO reqVO = saveReq("ds1", "mysql", jdbcConfig("  " + MYSQL_URL + " ", "root", "s3cr3t"));

        // 呼叫
        Long id = service.createDataSource(reqVO);

        // 斷言
        AjDataSourceDO db = mapper.selectById(id);
        assertEquals("ds1", db.getCode());
        assertEquals("名稱-ds1", db.getName());
        assertEquals("描述", db.getDescription());
        assertEquals("mysql", db.getType());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), db.getStatus());
        assertEquals(0, db.getVersion());
        assertFalse(db.getDeleted());
        assertNotNull(db.getCreateTime());
        assertNotNull(db.getUpdateTime());
        // 連線配置直接以 JSON 原文儲存，口令不加密
        JSONObject stored = JSONObject.parseObject(db.getConfig());
        assertEquals("s3cr3t", stored.getString("password"));
        // 其他鍵原樣儲存（連線串使用時才去首尾空白，不追加安全引數），不要求鍵順序
        assertEquals("  " + MYSQL_URL + " ", stored.getString("jdbcUrl"));
        assertEquals("root", stored.getString("username"));
        assertEquals(MYSQL_DRIVER, stored.getString("driverName"));
        assertEquals(new HashSet<>(Arrays.asList("driverName", "jdbcUrl", "username", "password")), stored.keySet());
        assertEquals(MYSQL_URL, queryJdbcConfig(db).getJdbcUrl());
    }

    @Test
    public void testCreate_requestIdIgnored() {
        // 準備引數：已有一個資料來源；新增請求帶著它的編號
        Long existsId = service.createDataSource(saveReq("ds1", "mysql", jdbcConfig(MYSQL_URL, "root", "p1")));
        AjDataSourceSaveReqVO reqVO = saveReq("ds2", "mysql", jdbcConfig(MYSQL_URL, "root", "p2"));
        reqVO.setId(existsId);

        // 呼叫
        Long id = service.createDataSource(reqVO);

        // 斷言：編號由資料庫生成，已有資料來源不受影響（連線池按資料來源編號複用）
        assertNotEquals(existsId, id);
        assertEquals("ds1", mapper.selectById(existsId).getCode());
        assertEquals("ds2", mapper.selectById(id).getCode());
    }

    @Test
    public void testCreate_status() {
        // 準備引數：一個關閉、一個開啟的資料來源
        AjDataSourceSaveReqVO disabled = saveReq("d1", "mysql", jdbcConfig(MYSQL_URL, "root", "p"));
        disabled.setStatus(CommonStatusEnum.DISABLE.getStatus());
        AjDataSourceSaveReqVO enabled = saveReq("d0", "mysql", jdbcConfig(MYSQL_URL, "root", "p"));
        enabled.setStatus(CommonStatusEnum.ENABLE.getStatus());

        // 呼叫，並斷言：狀態按請求儲存
        assertEquals(CommonStatusEnum.DISABLE.getStatus(), mapper.selectById(service.createDataSource(disabled)).getStatus());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), mapper.selectById(service.createDataSource(enabled)).getStatus());
    }

    @Test
    public void testCreate_emptyOrAbsentPassword() {
        // 呼叫：口令分別為空串、不傳
        Long emptyId = createMysql("e1", "");
        Long absentId = createMysql("e2", null);

        // 斷言：空串原樣儲存，不傳則不寫入 password 鍵
        assertEquals("", storedConfig(emptyId).getString("password"));
        assertFalse(storedConfig(absentId).containsKey("password"));
    }

    @Test
    public void testCreate_encLikeValue_storedAsIs() {
        // 呼叫
        // 不再加密：形如 ENC(...) 的口令、請求體也只是普通文字，原樣儲存
        Long jdbcId = createMysql("enc1", "ENC(abc)");
        Long httpId = service.createDataSource(saveReq("enc2", "http",
                httpConfig("http://api.example.com/data", "POST", "", "ENC(abc)")));

        // 斷言
        assertEquals("ENC(abc)", storedConfig(jdbcId).getString("password"));
        assertEquals("ENC(abc)", storedConfig(httpId).getString("body"));
    }

    @Test
    public void testCreate_http_headerBodyStoredAsIs() {
        // 準備引數
        String header = "{\"Authorization\":\"Bearer t0ken\"}";

        // 呼叫
        Long id = createHttp("h1", header);

        // 斷言：請求頭、請求體等原樣儲存
        JSONObject stored = storedConfig(id);
        assertEquals(header, stored.getString("header"));
        assertEquals("{\"k\":\"v\"}", stored.getString("body"));
        assertEquals("http://api.example.com/data", stored.getString("apiUrl"));
        assertEquals("POST", stored.getString("method"));
    }

    @Test
    public void testCreate_http_headerAsJsonObject_storedAsString() {
        // 準備引數：請求頭傳 JSON 物件而非字串
        JSONObject config = new JSONObject();
        config.put("apiUrl", "http://api.example.com/data");
        config.put("method", "GET");
        config.put("header", JSONObject.parseObject("{\"X-Token\":\"abc123\"}"));
        config.put("body", "");

        // 呼叫
        Long id = service.createDataSource(saveReq("h2", "http", config.toJSONString()));

        // 請求頭物件按 JSON 字串儲存
        assertEquals("{\"X-Token\":\"abc123\"}", storedConfig(id).getString("header"));
    }

    @Test
    public void testCreate_http_emptyHeaderKeptEmpty() {
        // 呼叫：請求頭為空串
        Long id = createHttp("h3", "");

        // 斷言：空串保持為空
        assertEquals("", storedConfig(id).getString("header"));
    }

    @Test
    public void testCreate_elasticsearch_http() {
        // 呼叫：Elasticsearch SQL 型別使用 HTTP 配置
        Long id = service.createDataSource(saveReq("es1", "elasticsearch_sql",
                httpConfig("http://api.example.com/_xpack/sql?format=json", "POST", "{\"Content-Type\":\"application/json\"}", "{\"query\":\"select 1\"}")));

        // 斷言
        assertEquals("elasticsearch_sql", mapper.selectById(id).getType());
    }

    @Test
    public void testCreate_codeDuplicate() {
        // mock 資料：透過 Service 先建立一個開啟、一個關閉的資料來源
        createMysql("dup", "p");
        AjDataSourceSaveReqVO disabled = saveReq("dup2", "mysql", jdbcConfig(MYSQL_URL, "root", "p"));
        disabled.setStatus(CommonStatusEnum.DISABLE.getStatus());
        service.createDataSource(disabled);

        // 呼叫，並斷言異常
        // 應用層驗證編碼唯一；關閉的資料來源同樣佔用編碼
        assertServiceException(() -> createMysql("dup", "p"), AJ_DATA_SOURCE_CODE_DUPLICATE);
        assertServiceException(() -> createMysql("dup2", "p"), AJ_DATA_SOURCE_CODE_DUPLICATE);
        assertEquals(2, mapper.selectCount());
    }

    @Test
    public void testCreate_typeNotSupported() {
        // 呼叫，並斷言異常：不支援的型別
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("t1", "sqlite", "{}")), AJ_DATA_SOURCE_TYPE_NOT_SUPPORTED);
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("t1", "MySQL", "{}")), AJ_DATA_SOURCE_TYPE_NOT_SUPPORTED); // 區分大小寫
        // 斷言：均未落庫
        assertEquals(0, mapper.selectCount());
    }

    @Test
    public void testCreate_configNotJson() {
        // 呼叫，並斷言異常
        // 非法 JSON、非物件直接拋解析異常，不翻譯
        for (String bad : Arrays.asList("not json", "[1,2]", "\"str\"", "{\"a\":", "123")) {
            assertThrows(JSONException.class, () -> service.createDataSource(saveReq("j1", "mysql", bad)), bad);
        }
        // 呼叫，並斷言異常
        // 文字 null 解析出空物件，按空配置拒絕，不能靜默透過
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("j1", "mysql", "null")), AJ_DATA_SOURCE_CONFIG_INVALID);
        // 斷言：均未落庫
        assertEquals(0, mapper.selectCount());
    }

    @Test
    public void testCreate_jdbc_missingRequiredKeys() {
        // 準備引數：分別缺少 driverName、jdbcUrl 為空白
        JSONObject noDriver = JSONObject.parseObject(jdbcConfig(MYSQL_URL, "root", "p"));
        noDriver.remove("driverName");
        JSONObject noUrl = JSONObject.parseObject(jdbcConfig(MYSQL_URL, "root", "p"));
        noUrl.put("jdbcUrl", "   ");

        // 呼叫，並斷言異常：缺必填鍵報引數必填，提示資訊指出具體的鍵
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("r1", "mysql", noDriver.toJSONString())), AJ_PARAM_REQUIRED);
        ServiceExceptionHolder.assertMessageContains(() -> service.createDataSource(saveReq("r1", "mysql", noDriver.toJSONString())), "driverName");
        ServiceExceptionHolder.assertMessageContains(() -> service.createDataSource(saveReq("r1", "mysql", noUrl.toJSONString())), "jdbcUrl");
        // 斷言：未落庫
        assertEquals(0, mapper.selectCount());
    }

    @Test
    public void testCreate_http_missingRequiredKeys() {
        // 準備引數：完整的 HTTP 配置
        String full = httpConfig("http://api.example.com/x", "GET", "", "");
        // 呼叫，並斷言異常：逐個去掉必填鍵，提示資訊指出缺失的鍵
        for (String key : Arrays.asList("apiUrl", "method", "header", "body")) {
            JSONObject config = JSONObject.parseObject(full);
            config.remove(key);
            ServiceExceptionHolder.assertMessageContains(() -> service.createDataSource(saveReq("m_" + key, "http", config.toJSONString())), key);
        }
        // 呼叫，並斷言不拋異常
        // header、body 只要鍵存在，空串也可以
        assertDoesNotThrow(() -> service.createDataSource(saveReq("m_ok", "http", full)));
        // 斷言：僅成功建立 1 條
        assertEquals(1, mapper.selectCount());
    }

    @Test
    public void testCreate_http_methodNotAllowed() {
        // 呼叫，並斷言異常
        // 同 AJ：後端按 HttpMethod 列舉接受 GET、HEAD、POST、PUT、PATCH、DELETE、OPTIONS、TRACE，其他方式拒絕
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("m1", "http",
                httpConfig("http://api.example.com/x", "CONNECT", "", ""))), AJ_DATA_SOURCE_CONFIG_INVALID);
    }

    @Test
    public void testReqVO_configTooLong() {
        // 準備引數：超長配置與恰好等於上限的配置
        // 連線配置的長度由請求 VO 驗證（不超過 config 列長度 2048），儲存、測試連線都覆蓋；Service 不再判斷長度
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        String tooLong = jdbcConfig(MYSQL_URL, "root", StrUtil.repeat('p', AjDataSourceDO.CONFIG_MAX_LENGTH));
        assertTrue(tooLong.length() > AjDataSourceDO.CONFIG_MAX_LENGTH);
        String maxLength = StrUtil.repeat('x', AjDataSourceDO.CONFIG_MAX_LENGTH);

        // 呼叫，並斷言：儲存請求 VO 超長被拒，恰好等於上限透過
        Set<ConstraintViolation<AjDataSourceSaveReqVO>> saveViolations = validator.validateProperty(
                saveReq("long1", "mysql", tooLong), "config");
        assertEquals(1, saveViolations.size());
        assertEquals("連線配置長度不能超過 2048", saveViolations.iterator().next().getMessage());
        assertTrue(validator.validateProperty(saveReq("long1", "mysql", maxLength), "config").isEmpty());

        // 呼叫，並斷言：測試連線請求 VO 同樣驗證長度
        AjDataSourceTestReqVO testReqVO = new AjDataSourceTestReqVO();
        testReqVO.setType("mysql");
        testReqVO.setConfig(tooLong);
        Set<ConstraintViolation<AjDataSourceTestReqVO>> testViolations = validator.validateProperty(testReqVO, "config");
        assertEquals(1, testViolations.size());
        assertEquals("連線配置長度不能超過 2048", testViolations.iterator().next().getMessage());
        testReqVO.setConfig(maxLength);
        assertTrue(validator.validateProperty(testReqVO, "config").isEmpty());
    }

    @Test
    public void testCreate_basicConfigRejected() {
        // 呼叫，並斷言異常
        // JDBC：driverName、jdbcUrl 必填
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("o1", "mysql",
                "{\"driverName\":\"" + MYSQL_DRIVER + "\",\"jdbcUrl\":\" \"}")), AJ_PARAM_REQUIRED);
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("o2", "mysql",
                "{\"jdbcUrl\":\"" + MYSQL_URL + "\"}")), AJ_PARAM_REQUIRED);
        // HTTP：四個鍵都要有，請求方式受限，請求頭必須是 JSON
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("o3", "http",
                "{\"apiUrl\":\"http://api.example.com/x\",\"method\":\"GET\",\"body\":\"\"}")), AJ_PARAM_REQUIRED);
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("o4", "http",
                httpConfig("http://api.example.com/x", "CONNECT", "", ""))), AJ_DATA_SOURCE_CONFIG_INVALID);
        assertHeaderParseError(() -> service.createDataSource(saveReq("o7", "http",
                httpConfig("http://api.example.com/x", "GET", "not json", ""))));
        assertHeaderParseError(() -> service.createDataSource(saveReq("o8", "http",
                httpConfig("http://api.example.com/x", "GET", "[1]", ""))));
        // 斷言：未落庫，也沒有建立連線、發出 HTTP 請求
        assertEquals(0, mapper.selectCount());
        verifyNoConnection();
    }

    @Test
    public void testCreate_noOutboundCheck() {
        // 呼叫，並斷言
        // 不再驗證主機、埠、驅動、協議和請求頭內容：同 AJ-Report，由使用者自行填寫
        assertNotNull(service.createDataSource(saveReq("n1", "mysql", jdbcConfig("jdbc:mysql://8.8.8.8:3306/db", "root", "p"))));
        JSONObject otherDriver = JSONObject.parseObject(jdbcConfig(MYSQL_URL, "root", "p"));
        otherDriver.put("driverName", "org.postgresql.Driver");
        assertNotNull(service.createDataSource(saveReq("n2", "mysql", otherDriver.toJSONString())));
        assertNotNull(service.createDataSource(saveReq("n3", "http", httpConfig("http://other.example.org/x", "GET",
                "{\"Host\":\"other.example.org\"}", ""))));
        // 斷言：三條均建立成功，且沒有觸發外部連線
        assertEquals(3, mapper.selectCount());
        verifyNoConnection();
    }

    @Test
    public void testCreate_http_placeholdersAllowedInUrlAndHeader() {
        // 呼叫
        // 儲存時還沒有引數值：地址、請求頭裡的 ${引數} 佔位符原樣儲存，請求頭先替換再驗證 JSON
        Long id = service.createDataSource(saveReq("ph1", "http", httpConfig("http://api.example.com/x/${id}?q=${q}", "GET",
                "{\"X-Token\":\"${token}\"}", "${body}")));

        // 斷言
        assertEquals("http://api.example.com/x/${id}?q=${q}", storedConfig(id).getString("apiUrl"));
        assertEquals("{\"X-Token\":\"${token}\"}", storedConfig(id).getString("header"));
    }

    @Test
    public void testCreate_genericJdbcType_anyDriver() {
        // 呼叫，並斷言
        // 通用 JDBC：驅動類由使用者填寫，不限制
        assertNotNull(service.createDataSource(saveReq("g1", "jdbc", jdbcConfigFor("org.postgresql.Driver", "jdbc:postgresql://127.0.0.1:3306/x"))));
        assertNotNull(service.createDataSource(saveReq("g2", "jdbc", jdbcConfigFor("com.example.Custom", "jdbc:postgresql://127.0.0.1:3306/x"))));
    }

    @Test
    public void testCreate_http_passwordKeyStored() {
        // 準備引數
        // HTTP 型別的配置裡帶了 password 鍵：原樣儲存（返回前端時由 Controller 清空）
        JSONObject config = JSONObject.parseObject(httpConfig("http://api.example.com/x", "GET", "", ""));
        config.put("password", "http-pass");
        // 呼叫
        Long id = service.createDataSource(saveReq("hp1", "http", config.toJSONString()));

        // 斷言
        assertEquals("http-pass", storedConfig(id).getString("password"));
    }

    // ========== 修改 ==========

    @Test
    public void testUpdate_success() {
        // mock 資料：先建立資料來源
        Long id = createMysql("up1", "old-pass");
        // 準備引數：修改名稱、描述、狀態和連線配置
        AjDataSourceSaveReqVO reqVO = updateReq(id, jdbcConfig("jdbc:mysql://10.1.2.3:3306/db2", "admin", "new-pass"));
        reqVO.setName("新名稱");
        reqVO.setDescription(null);
        reqVO.setStatus(CommonStatusEnum.DISABLE.getStatus());

        // 呼叫
        service.updateDataSource(reqVO);

        // 斷言
        AjDataSourceDO db = mapper.selectById(id);
        assertEquals("新名稱", db.getName());
        assertEquals("", db.getDescription());
        assertEquals(CommonStatusEnum.DISABLE.getStatus(), db.getStatus());
        assertEquals(1, db.getVersion());
        assertEquals("up1", db.getCode());
        assertEquals("mysql", db.getType());
        JSONObject stored = JSONObject.parseObject(db.getConfig());
        assertEquals("jdbc:mysql://10.1.2.3:3306/db2", stored.getString("jdbcUrl"));
        assertEquals("admin", stored.getString("username"));
        assertEquals("new-pass", stored.getString("password"));
        // 斷言：修改後清理該資料來源的連線池
        verify(jdbcManager).removePool(id);
    }

    @Test
    public void testUpdate_versionConflict() {
        // mock 資料：建立資料來源並先成功修改一次（版本 0 -> 1）
        Long id = createMysql("up2", "p");
        AjDataSourceSaveReqVO reqVO = updateReq(id, jdbcConfig(MYSQL_URL, "root", "p2"));
        reqVO.setName("第一次");
        service.updateDataSource(reqVO); // 版本 0 -> 1
        Mockito.reset(jdbcManager);

        // 呼叫，並斷言異常
        // 再用舊版本號提交：樂觀鎖不更新，內容保持第一次修改的結果
        reqVO.setVersion(0);
        reqVO.setName("第二次");
        assertServiceException(() -> service.updateDataSource(reqVO), AJ_DATA_VERSION_CONFLICT);

        // 斷言：內容保持第一次修改的結果，且未清理連線池
        AjDataSourceDO db = mapper.selectById(id);
        assertEquals(1, db.getVersion());
        assertEquals("第一次", db.getName());
        verify(jdbcManager, never()).removePool(anyLong());
    }

    @Test
    public void testUpdate_versionRequired() {
        // mock 資料
        Long id = createMysql("up3", "p");
        // 準備引數：版本號為空
        AjDataSourceSaveReqVO reqVO = updateReq(id, jdbcConfig(MYSQL_URL, "root", "p2"));
        reqVO.setVersion(null);

        // 呼叫，並斷言異常：版本號必填，且不清理連線池
        assertServiceException(() -> service.updateDataSource(reqVO), AJ_DATA_SOURCE_VERSION_REQUIRED);
        verify(jdbcManager, never()).removePool(anyLong());
    }

    @Test
    public void testUpdate_status() {
        // 狀態必填，修改時按提交的值更新
        // mock 資料：先建立一個關閉狀態的資料來源
        AjDataSourceSaveReqVO createReqVO = saveReq("up4", "mysql", jdbcConfig(MYSQL_URL, "root", "p"));
        createReqVO.setStatus(CommonStatusEnum.DISABLE.getStatus());
        Long id = service.createDataSource(createReqVO);
        assertEquals(CommonStatusEnum.DISABLE.getStatus(), mapper.selectById(id).getStatus());
        // 準備引數：修改時把狀態改為開啟
        AjDataSourceSaveReqVO reqVO = updateReq(id, jdbcConfig(MYSQL_URL, "root", "p2"));
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());

        // 呼叫
        service.updateDataSource(reqVO);

        // 斷言
        AjDataSourceDO db = mapper.selectById(id);
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), db.getStatus());
        assertEquals(1, db.getVersion());
    }

    @Test
    public void testReqVO_statusRequiredAndTypeInEnum() {
        // 呼叫，並斷言
        // 狀態必填、型別必須是列舉取值（區分大小寫），由請求 VO 驗證
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        AjDataSourceSaveReqVO reqVO = saveReq("v1", "mysql", "{}");
        assertTrue(validator.validate(reqVO).isEmpty());
        reqVO.setStatus(null);
        Set<ConstraintViolation<AjDataSourceSaveReqVO>> statusViolations = validator.validateProperty(reqVO, "status");
        assertEquals(1, statusViolations.size());
        assertEquals("狀態不能為空", statusViolations.iterator().next().getMessage());
        for (String type : Arrays.asList("sqlite", "MySQL")) {
            reqVO.setType(type);
            assertEquals(1, validator.validateProperty(reqVO, "type").size(), type);
        }

        // 呼叫，並斷言：測試連線請求的型別同樣限定為列舉取值
        AjDataSourceTestReqVO testReqVO = new AjDataSourceTestReqVO();
        testReqVO.setType("nope");
        assertEquals(1, validator.validateProperty(testReqVO, "type").size());
        testReqVO.setType("http");
        assertTrue(validator.validateProperty(testReqVO, "type").isEmpty());
    }

    @Test
    public void testUpdate_notExists() {
        // 準備引數：不存在的編號
        AjDataSourceSaveReqVO reqVO = saveReq("none", "mysql", jdbcConfig(MYSQL_URL, "root", "p"));
        reqVO.setId(404L);
        reqVO.setVersion(1);
        // 呼叫，並斷言異常：編號不存在
        assertServiceException(() -> service.updateDataSource(reqVO), AJ_DATA_SOURCE_NOT_EXISTS);

        // 呼叫，並斷言異常：編號為空同樣視為不存在
        reqVO.setId(null);
        assertServiceException(() -> service.updateDataSource(reqVO), AJ_DATA_SOURCE_NOT_EXISTS);
    }

    @Test
    public void testUpdate_codeAndTypeImmutable() {
        // mock 資料
        Long id = createMysql("up5", "p");
        // 準備引數：分別修改編碼、修改型別
        AjDataSourceSaveReqVO changeCode = updateReq(id, jdbcConfig(MYSQL_URL, "root", "p"));
        changeCode.setCode("up5-new");
        AjDataSourceSaveReqVO changeType = updateReq(id, jdbcConfig(MYSQL_URL, "root", "p"));
        changeType.setType("postgresql");

        // 呼叫，並斷言異常：編碼、型別不可修改
        assertServiceException(() -> service.updateDataSource(changeCode), AJ_DATA_SOURCE_IMMUTABLE);
        assertServiceException(() -> service.updateDataSource(changeType), AJ_DATA_SOURCE_IMMUTABLE);

        // 斷言：庫內編碼、型別、版本均未變，也未清理連線池
        AjDataSourceDO db = mapper.selectById(id);
        assertEquals("up5", db.getCode());
        assertEquals("mysql", db.getType());
        assertEquals(0, db.getVersion());
        verify(jdbcManager, never()).removePool(anyLong());
    }

    @Test
    public void testUpdate_blankPassword_savedAsEmpty_notReused() {
        // 同 infra 資料來源：修改時按提交的值儲存，留空即空口令，不沿用已儲存的口令
        // mock 資料
        Long id = createMysql("up6", "old-pass");

        // 呼叫，並斷言：提交空串列埠令即儲存為空串，不沿用舊口令
        service.updateDataSource(updateReq(id, jdbcConfig(MYSQL_URL, "root", "")));
        assertEquals("", storedConfig(id).getString("password"));

        // 呼叫，並斷言：重設回舊口令後提交不帶口令，則不寫入 password 鍵
        updateMysqlPassword(id, "old-pass");
        service.updateDataSource(updateReq(id, jdbcConfig(MYSQL_URL, "root", null)));
        assertFalse(storedConfig(id).containsKey("password"));
        // 斷言：共三次成功修改，版本為 3
        assertEquals(3, mapper.selectById(id).getVersion());
    }

    private void updateMysqlPassword(Long id, String password) {
        service.updateDataSource(updateReq(id, jdbcConfig(MYSQL_URL, "root", password)));
        assertEquals(password, storedConfig(id).getString("password"));
    }

    @Test
    public void testUpdate_changedTarget_oldHadNoPassword_ok() {
        // mock 資料：舊口令為空的資料來源
        Long id = createMysql("up8", "");

        // 呼叫：修改連線地址和使用者名稱
        service.updateDataSource(updateReq(id, jdbcConfig("jdbc:mysql://10.9.9.9:3306/db", "other", "")));

        // 斷言
        assertEquals("jdbc:mysql://10.9.9.9:3306/db", storedConfig(id).getString("jdbcUrl"));
    }

    @Test
    public void testUpdate_http_headerReplaced_andMethodValidated() {
        // mock 資料：建立帶舊請求頭的 HTTP 資料來源
        Long id = createHttp("up9", "{\"Authorization\":\"Bearer old\"}");
        String newHeader = "{\"Authorization\":\"Bearer new\"}";

        // 呼叫：修改地址與請求頭
        service.updateDataSource(updateReq(id, httpConfig("http://api.example.com/v2", "GET", newHeader, "")));

        // 斷言：地址、請求頭已替換，並清理連線池
        JSONObject stored = storedConfig(id);
        assertEquals("http://api.example.com/v2", stored.getString("apiUrl"));
        assertEquals(newHeader, stored.getString("header"));
        verify(jdbcManager).removePool(id);
        // 呼叫，並斷言異常：修改時請求方式仍受驗證
        assertServiceExceptionCode(() -> service.updateDataSource(updateReq(id,
                httpConfig("http://api.example.com/v2", "CONNECT", "", ""))), AJ_DATA_SOURCE_CONFIG_INVALID);
    }

    @Test
    public void testUpdate_validationFailure_leavesRowUntouched() {
        // mock 資料：建立資料來源並記下原配置
        Long id = createMysql("up10", "p");
        String before = mapper.selectById(id).getConfig();

        // 呼叫，並斷言異常：缺必填鍵、配置非 JSON 均失敗
        assertServiceExceptionCode(() -> service.updateDataSource(updateReq(id, "{\"driverName\":\"" + MYSQL_DRIVER + "\"}")), AJ_PARAM_REQUIRED);
        assertThrows(JSONException.class, () -> service.updateDataSource(updateReq(id, "oops")));

        // 斷言：庫中記錄未變，版本仍為 0，未清理連線池
        assertEquals(before, mapper.selectById(id).getConfig());
        assertEquals(0, mapper.selectById(id).getVersion());
        verify(jdbcManager, never()).removePool(anyLong());
    }

    // ========== 刪除 ==========

    @Test
    public void testDelete_success() {
        // mock 資料
        Long id = createMysql("del1", "p");

        // 呼叫
        service.deleteDataSource(id);

        // 斷言
        // 邏輯刪除：查不到，但行仍在，deleted = 1
        assertNull(mapper.selectById(id));
        assertNull(service.getDataSource(id));
        assertEquals(0, mapper.selectCount());
        assertTrue(service.getDataSourceList(CommonStatusEnum.ENABLE.getStatus(), ALL_TYPES).isEmpty());
        assertEquals(0, service.getDataSourcePage(new AjDataSourcePageReqVO()).getTotal());
        assertServiceException(() -> service.getRequiredDataSourceByCode("del1"), AJ_DATA_SOURCE_NOT_EXISTS);
        assertEquals(Boolean.TRUE, new JdbcTemplate(dataSource).queryForObject(
                "select \"deleted\" from \"report_aj_data_source\" where \"id\" = ?", Boolean.class, id));
        verify(jdbcManager).removePool(id);
        // 呼叫，並斷言異常
        // 已刪除的不能再刪除、修改
        assertServiceException(() -> service.deleteDataSource(id), AJ_DATA_SOURCE_NOT_EXISTS);
        AjDataSourceSaveReqVO updateReqVO = saveReq("del1", "mysql", jdbcConfig(MYSQL_URL, "root", "p"));
        updateReqVO.setId(id);
        updateReqVO.setVersion(0);
        assertServiceException(() -> service.updateDataSource(updateReqVO), AJ_DATA_SOURCE_NOT_EXISTS);

        // 同編碼可以重新建立，並且只查到新的那條
        Long newId = createMysql("del1", "p");
        assertNotEquals(id, newId);
        assertEquals(newId, service.getRequiredDataSourceByCode("del1").getId());
    }

    @Test
    public void testDelete_notExists() {
        // 呼叫，並斷言異常：不存在的編號、空編號均報不存在
        assertServiceException(() -> service.deleteDataSource(404L), AJ_DATA_SOURCE_NOT_EXISTS);
        assertServiceException(() -> service.deleteDataSource(null), AJ_DATA_SOURCE_NOT_EXISTS);
        // 斷言：未清理連線池
        verify(jdbcManager, never()).removePool(anyLong());
    }

    @Test
    public void testDeleteList_success() {
        // mock 資料：建立三個資料來源，dl3 保留不刪
        Long id1 = createMysql("dl1", "p");
        Long id2 = createMysql("dl2", "p");
        Long keep = createMysql("dl3", "p");

        // 呼叫：批次刪除前兩個
        service.deleteDataSourceList(Arrays.asList(id1, id2));

        // 斷言：前兩個被刪除並清理連線池，保留的不受影響
        assertNull(mapper.selectById(id1));
        assertNull(mapper.selectById(id2));
        assertNotNull(mapper.selectById(keep));
        verify(jdbcManager).removePool(id1);
        verify(jdbcManager).removePool(id2);
        verify(jdbcManager, never()).removePool(keep);
    }

    @Test
    public void testDeleteList_emptyAndNotExists() {
        // 呼叫，並斷言：空列表、null 直接返回，不觸達連線池
        service.deleteDataSourceList(null);
        service.deleteDataSourceList(Collections.emptyList());
        verifyNoInteractions(jdbcManager);

        // 呼叫，並斷言異常：列表中含不存在的編號
        assertServiceException(() -> service.deleteDataSourceList(Collections.singletonList(404L)), AJ_DATA_SOURCE_NOT_EXISTS);
    }

    // ========== 查詢 ==========

    @Test
    public void testGetDataSource() {
        // mock 資料
        Long id = createMysql("get1", "p");

        // 呼叫，並斷言：存在則返回記錄，不存在返回 null
        assertEquals("get1", service.getDataSource(id).getCode());
        assertNull(service.getDataSource(404L));
    }

    @Test
    public void testGetDataSourcePage_filtersAndOrder() {
        // mock 資料：建立三個資料來源，並設定不同的更新時間
        Long a = createMysql("page_a", "p");
        Long b = createMysql("page_b", "p");
        Long c = service.createDataSource(saveReq("other_c", "postgresql",
                jdbcConfigFor("org.postgresql.Driver", "jdbc:postgresql://127.0.0.1:3306/x")));
        // 更新時間：b 最新，a 最舊
        setUpdateTime(a, LocalDateTime.of(2024, 1, 1, 0, 0));
        setUpdateTime(c, LocalDateTime.of(2024, 6, 1, 0, 0));
        setUpdateTime(b, LocalDateTime.of(2024, 12, 1, 0, 0));

        // 呼叫，並斷言：無條件查詢按更新時間倒序
        PageResult<AjDataSourceDO> all = service.getDataSourcePage(new AjDataSourcePageReqVO());
        assertEquals(3, all.getTotal());
        assertEquals(Arrays.asList(b, c, a), idsOf(all));

        // 呼叫，並斷言：編碼模糊匹配
        AjDataSourcePageReqVO byCode = new AjDataSourcePageReqVO();
        byCode.setCode("page_");
        assertEquals(Arrays.asList(b, a), idsOf(service.getDataSourcePage(byCode)));

        // 呼叫，並斷言：名稱模糊匹配
        AjDataSourcePageReqVO byName = new AjDataSourcePageReqVO();
        byName.setName("other");
        assertEquals(Collections.singletonList(c), idsOf(service.getDataSourcePage(byName)));

        // 呼叫，並斷言：型別等值匹配
        AjDataSourcePageReqVO byType = new AjDataSourcePageReqVO();
        byType.setType("postgresql");
        assertEquals(Collections.singletonList(c), idsOf(service.getDataSourcePage(byType)));
        byType.setType("post"); // 型別是等值，不模糊
        assertEquals(0, service.getDataSourcePage(byType).getTotal());

        // 呼叫，並斷言：每頁 2 條取第 2 頁，只剩更新時間最舊的一條
        AjDataSourcePageReqVO paged = new AjDataSourcePageReqVO();
        paged.setPageNo(2);
        paged.setPageSize(2);
        PageResult<AjDataSourceDO> page2 = service.getDataSourcePage(paged);
        assertEquals(3, page2.getTotal());
        assertEquals(Collections.singletonList(a), idsOf(page2));
    }

    private static String jdbcConfigFor(String driver, String url) {
        JSONObject config = new JSONObject();
        config.put("driverName", driver);
        config.put("jdbcUrl", url);
        config.put("username", "u");
        config.put("password", "p");
        return config.toJSONString();
    }

    private void setUpdateTime(Long id, LocalDateTime time) {
        AjDataSourceDO update = new AjDataSourceDO();
        update.setId(id);
        update.setUpdateTime(time);
        mapper.updateById(update);
    }

    private static List<Long> idsOf(PageResult<AjDataSourceDO> page) {
        List<Long> ids = new ArrayList<>();
        page.getList().forEach(item -> ids.add(item.getId()));
        return ids;
    }

    @Test
    public void testGetEnabledDataSourceList() {
        // mock 資料：兩個開啟、一個關閉的資料來源
        Long enabled1 = createMysql("en1", "p");
        AjDataSourceSaveReqVO disabledReq = saveReq("en2", "mysql", jdbcConfig(MYSQL_URL, "root", "p"));
        disabledReq.setStatus(CommonStatusEnum.DISABLE.getStatus());
        service.createDataSource(disabledReq);
        Long enabled3 = createHttp("en3", "");

        // 呼叫
        List<AjDataSourceDO> list = service.getDataSourceList(CommonStatusEnum.ENABLE.getStatus(), ALL_TYPES);

        // 斷言：只返回開啟的兩個
        assertEquals(2, list.size());
        List<Long> ids = new ArrayList<>();
        list.forEach(item -> ids.add(item.getId()));
        assertTrue(ids.containsAll(Arrays.asList(enabled1, enabled3)));
        for (AjDataSourceDO item : list) {
            // Service 返回完整 DO，精簡列表只返回編碼、名稱、型別由 Controller 手動 set 決定
            assertNotNull(item.getCode());
            assertNotNull(item.getName());
            assertNotNull(item.getType());
            assertNotNull(item.getConfig());
            assertEquals(CommonStatusEnum.ENABLE.getStatus(), item.getStatus());
        }
    }

    @Test
    public void testGetRequiredDataSourceByCode() {
        // mock 資料
        Long id = createMysql("byc", "p");

        // 呼叫，並斷言：按編碼取到；不存在、空白、null 均報不存在
        assertEquals(id, service.getRequiredDataSourceByCode("byc").getId());
        assertServiceException(() -> service.getRequiredDataSourceByCode("nope"), AJ_DATA_SOURCE_NOT_EXISTS);
        assertServiceException(() -> service.getRequiredDataSourceByCode(" "), AJ_DATA_SOURCE_NOT_EXISTS);
        assertServiceException(() -> service.getRequiredDataSourceByCode(null), AJ_DATA_SOURCE_NOT_EXISTS);

        // 同源，關閉的資料來源仍按編碼取到、解析連線配置：只是不出現在新選列表裡，已繫結的資料集照常取數
        AjDataSourceSaveReqVO offReq = saveReq("bycOff", "mysql", jdbcConfig(MYSQL_URL, "root", "p"));
        offReq.setStatus(CommonStatusEnum.DISABLE.getStatus());
        Long offId = service.createDataSource(offReq);
        AjDataSourceDO off = service.getRequiredDataSourceByCode("bycOff");
        assertEquals(offId, off.getId());
        assertEquals("p", queryJdbcConfig(off).getPassword());
    }

    // ========== 測試連線 ==========

    private static AjDataSourceTestReqVO testReq(String type, String config) {
        AjDataSourceTestReqVO reqVO = new AjDataSourceTestReqVO();
        reqVO.setType(type);
        reqVO.setConfig(config);
        return reqVO;
    }

    @Test
    public void testTestConnection_jdbc_passesTypedConfig() {
        // 呼叫：用請求中的配置測試連線
        service.testConnection(testReq("mysql", jdbcConfig("  " + MYSQL_URL + " ", "root", "typed-pass")));

        // 斷言：傳給連線管理器的配置欄位正確，且不觸達 HTTP 執行器
        ArgumentCaptor<AjJdbcConnectionConfig> captor = ArgumentCaptor.forClass(AjJdbcConnectionConfig.class);
        verify(jdbcManager).testConnection(captor.capture());
        AjJdbcConnectionConfig config = captor.getValue();
        assertEquals("mysql", config.getSourceType());
        assertEquals(MYSQL_DRIVER, config.getDriverName());
        assertEquals(MYSQL_URL, config.getJdbcUrl());
        assertEquals("root", config.getUsername());
        assertEquals("typed-pass", config.getPassword());
        verifyNoInteractions(httpExecutor);
    }

    @Test
    public void testTestConnection_jdbc_editing_blankPasswordNotReused() {
        // 編輯已有資料來源時測試：請求只有型別、配置，按提交的空口令測試
        // mock 資料
        createMysql("tc1", "stored-pass");

        // 呼叫
        service.testConnection(testReq("mysql", jdbcConfig(MYSQL_URL, "root", "")));

        // 斷言
        ArgumentCaptor<AjJdbcConnectionConfig> captor = ArgumentCaptor.forClass(AjJdbcConnectionConfig.class);
        verify(jdbcManager).testConnection(captor.capture());
        assertEquals("", captor.getValue().getPassword()); // 按提交的空口令測試，不用庫裡的口令
    }

    @Test
    public void testTestConnection_jdbc_editing_typedPasswordWins() {
        // mock 資料：庫裡已有口令為 stored-pass 的資料來源
        createMysql("tc2", "stored-pass");

        // 呼叫：提交另一個地址、使用者名稱和口令
        service.testConnection(testReq("mysql", jdbcConfig("jdbc:mysql://10.0.0.1:3306/db", "other", "typed")));

        // 斷言：使用提交的口令
        ArgumentCaptor<AjJdbcConnectionConfig> captor = ArgumentCaptor.forClass(AjJdbcConnectionConfig.class);
        verify(jdbcManager).testConnection(captor.capture());
        assertEquals("typed", captor.getValue().getPassword());
    }

    @Test
    public void testTestConnection_otherTypeThanSaved_testsSubmittedConfig() {
        // 同源：測試連線只看提交的型別、配置，與已儲存的資料來源無關（原先帶編號時要求型別一致）；修改時型別不可變仍由 updateDataSource 驗證
        // mock 資料
        createMysql("tc4", "p");

        // 呼叫
        service.testConnection(testReq("postgresql", jdbcConfigFor("org.postgresql.Driver", "jdbc:postgresql://127.0.0.1:3306/x")));

        // 斷言
        ArgumentCaptor<AjJdbcConnectionConfig> captor = ArgumentCaptor.forClass(AjJdbcConnectionConfig.class);
        verify(jdbcManager).testConnection(captor.capture());
        assertEquals("postgresql", captor.getValue().getSourceType());
        assertEquals("jdbc:postgresql://127.0.0.1:3306/x", captor.getValue().getJdbcUrl());
    }

    @Test
    public void testTestConnection_invalidInputs() {
        // 呼叫，並斷言異常：型別不支援、配置非 JSON、缺必填鍵
        assertServiceExceptionCode(() -> service.testConnection(testReq("nope", "{}")), AJ_DATA_SOURCE_TYPE_NOT_SUPPORTED);
        assertThrows(JSONException.class, () -> service.testConnection(testReq("mysql", "not json")));
        assertServiceExceptionCode(() -> service.testConnection(testReq("mysql", "{}")), AJ_PARAM_REQUIRED);
        // 呼叫，並斷言異常
        // 基礎設定驗證失敗時不觸發任何連線
        assertServiceExceptionCode(() -> service.testConnection(testReq("http", httpConfig("http://api.example.com/", "CONNECT", "", ""))), AJ_DATA_SOURCE_CONFIG_INVALID);
        assertHeaderParseError(() -> service.testConnection(testReq("http", httpConfig("http://api.example.com/", "GET", "[1]", ""))));
        // 斷言：沒有觸發任何連線
        verifyNoConnection();
    }

    @Test
    public void testTestConnection_jdbcFailurePropagates() {
        // mock 方法：JDBC 測試連線丟擲連線失敗異常
        doThrow(cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception(AJ_DATA_SOURCE_CONNECTION_FAILED, "refused"))
                .when(jdbcManager).testConnection(any());

        // 呼叫，並斷言異常：異常原樣向上丟擲
        assertServiceExceptionCode(() -> service.testConnection(testReq("mysql", jdbcConfig(MYSQL_URL, "root", "p"))), AJ_DATA_SOURCE_CONNECTION_FAILED);
    }

    @Test
    public void testTestConnection_http() {
        // 呼叫：請求方式為小寫，請求頭含數字值
        service.testConnection(testReq("http", httpConfig("http://api.example.com/ping", "post",
                "{\"X-A\":\"1\",\"X-B\":2}", "{\"q\":1}")));

        // 斷言：HTTP 執行器收到的地址、方式、請求頭、請求體，且不觸達 JDBC 管理器
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        verify(httpExecutor).execute(eq("http://api.example.com/ping"), eq("post"), headers.capture(), eq("{\"q\":1}"));
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("X-A", "1");
        expected.put("X-B", "2");
        assertEquals(expected, headers.getValue()); // 不要求順序；數字值轉成字串
        verifyNoInteractions(jdbcManager);
    }

    @Test
    public void testTestConnection_http_acceptText_readsStringLikeDataSet() {
        // 呼叫：HTTP 資料來源的請求頭 Accept 允許文字（同 AjHttpExecutor#acceptsText，資料集取數用同一判斷）
        service.testConnection(testReq("http", httpConfig("http://api.example.com/text", "GET",
                "{\"accept\":\"text/html\"}", "")));

        // 斷言：按 String 接收響應體，不按 Object 接收
        verify(httpExecutor).execute(eq("http://api.example.com/text"), eq("GET"),
                eq(Collections.singletonMap("accept", "text/html")), eq(""), eq(String.class));
        verify(httpExecutor, never()).execute(any(), any(), any(), any());
    }

    @Test
    public void testTestConnection_acceptNotTextOrElasticsearch_keepsObjectResponse() {
        // 呼叫：Accept 為 q=0 的 text、application/json 的 HTTP 資料來源；Accept 為 text 的 Elasticsearch SQL 資料來源
        service.testConnection(testReq("http", httpConfig("http://api.example.com/a", "GET",
                "{\"Accept\":\"text/html;q=0, application/json\"}", "")));
        service.testConnection(testReq("http", httpConfig("http://api.example.com/b", "GET",
                "{\"Accept\":\"application/json\"}", "")));
        service.testConnection(testReq("elasticsearch_sql", httpConfig("http://api.example.com/_sql", "POST",
                "{\"Accept\":\"text/plain\"}", "{\"query\":\"select 1\"}")));

        // 斷言：都同源按 Object 接收
        verify(httpExecutor).execute(eq("http://api.example.com/a"), eq("GET"), any(), eq(""));
        verify(httpExecutor).execute(eq("http://api.example.com/b"), eq("GET"), any(), eq(""));
        verify(httpExecutor).execute(eq("http://api.example.com/_sql"), eq("POST"), any(), eq("{\"query\":\"select 1\"}"));
        verify(httpExecutor, never()).execute(any(), any(), any(), any(), eq(String.class));
    }

    /**
     * 請求頭由 JsonUtils 解析：失敗時拋 RuntimeException，原因是 Jackson 的解析異常
     */
    private static void assertHeaderParseError(org.junit.jupiter.api.function.Executable executable) {
        RuntimeException ex = assertThrows(RuntimeException.class, executable);
        assertInstanceOf(JacksonException.class, ex.getCause(), String.valueOf(ex));
    }

    @Test
    public void testTestConnection_http_emptyHeader_savedHeaderNotReused() {
        // mock 資料：已儲存帶請求頭的 HTTP 資料來源
        createHttp("tc5", "{\"Authorization\":\"x\"}");

        // 已儲存的請求頭不沿用：按提交的空請求頭測試
        service.testConnection(testReq("http", httpConfig("http://api.example.com/ping", "GET", "", "")));

        // 斷言
        verify(httpExecutor).execute(eq("http://api.example.com/ping"), eq("GET"), eq(new LinkedHashMap<>()), eq(""));
    }

    @Test
    public void testTestConnection_http_failurePropagates() {
        // mock 方法：HTTP 執行器丟擲連線失敗異常
        when(httpExecutor.execute(any(), any(), any(), any())).thenThrow(
                cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception(AJ_DATA_SOURCE_CONNECTION_FAILED, "HTTP 500"));

        // 呼叫，並斷言異常：異常原樣向上丟擲
        assertServiceExceptionCode(() -> service.testConnection(testReq("http", httpConfig("http://api.example.com/p", "GET", "", ""))), AJ_DATA_SOURCE_CONNECTION_FAILED);
    }

    // ========== 取數 ==========

    /**
     * 取數，並返回執行器收到的已儲存連線配置
     */
    private JSONObject queryConfig(AjDataSourceExecutor executor, AjDataSourceDO dataSource) {
        AjDataSourceQuery query = new AjDataSourceQuery().setQuery("q");
        service.query(dataSource, query);
        ArgumentCaptor<JSONObject> captor = ArgumentCaptor.forClass(JSONObject.class);
        verify(executor).query(eq(dataSource.getId()), eq(AjDataSourceTypeEnum.of(dataSource.getType())), captor.capture(), same(query));
        return captor.getValue();
    }

    /**
     * 取數，並按 JDBC 執行器的規則轉換它收到的已儲存連線配置
     */
    private AjJdbcConnectionConfig queryJdbcConfig(AjDataSourceDO dataSource) {
        return AjJdbcConnectionConfig.of(AjDataSourceTypeEnum.of(dataSource.getType()), queryConfig(jdbcManager, dataSource));
    }

    private void query(AjDataSourceDO dataSource) {
        service.query(dataSource, new AjDataSourceQuery());
    }

    @Test
    public void testQuery_jdbc() {
        // mock 資料
        Long id = createMysql("res1", "plain-pass");

        // 呼叫
        AjJdbcConnectionConfig config = queryJdbcConfig(mapper.selectById(id));

        // 斷言：已儲存的配置交給 JDBC 執行器，不觸達其他執行器
        assertEquals("mysql", config.getSourceType());
        assertEquals(MYSQL_DRIVER, config.getDriverName());
        assertEquals(MYSQL_URL, config.getJdbcUrl());
        assertEquals("root", config.getUsername());
        assertEquals("plain-pass", config.getPassword());
        verifyNoInteractions(httpExecutor, mongoExecutor, redisExecutor);
    }

    @Test
    public void testQuery_jdbc_storedPasswordAndMissingPassword() {
        // 準備引數：配置帶口令，連線串首尾有空白
        AjDataSourceDO stored = new AjDataSourceDO().setType("mysql")
                .setConfig(jdbcConfig(" " + MYSQL_URL + " ", "root", "stored-pass"));
        // 呼叫，並斷言：口令取配置中的值，連線串去除首尾空白
        assertEquals("stored-pass", queryJdbcConfig(stored).getPassword());
        assertEquals(MYSQL_URL, queryJdbcConfig(stored).getJdbcUrl());

        // 呼叫，並斷言：配置裡沒有 password 鍵時口令為 null
        AjDataSourceDO noPwd = new AjDataSourceDO().setType("mysql").setConfig(jdbcConfig(MYSQL_URL, "root", null));
        assertNull(queryJdbcConfig(noPwd).getPassword());
    }

    @Test
    public void testQuery_storedConfigNotValidatedLikeSave() {
        // 已儲存的配置按取數時的規則讀取，不按儲存時的規則驗證：配置為空、缺必填項時照常交給執行器，由執行器在連線時報錯
        // 呼叫，並斷言：JDBC、HTTP 的空配置都交給執行器，且不經過儲存時的驗證
        assertTrue(queryConfig(jdbcManager, new AjDataSourceDO().setType("mysql").setConfig("")).isEmpty());
        assertTrue(queryConfig(httpExecutor, new AjDataSourceDO().setType("http").setConfig("{}")).isEmpty());
        verify(jdbcManager, never()).validateConfig(any(), any());
        verify(httpExecutor, never()).validateConfig(any(), any());
    }

    @Test
    public void testQuery_routesByFamily() {
        // mock 資料：HTTP、Elasticsearch SQL 兩個資料來源
        Long http = createHttp("res2", "");
        Long es = service.createDataSource(saveReq("res3", "elasticsearch_sql",
                httpConfig("http://es.example.com/_sql", "POST", "", "")));

        // 呼叫：都交給 HTTP 執行器，型別原樣傳入（執行器按型別區分 Elasticsearch SQL 的解析）
        assertEquals("http://api.example.com/data", queryConfig(httpExecutor, mapper.selectById(http)).getString("apiUrl"));
        assertEquals("http://es.example.com/_sql", queryConfig(httpExecutor, mapper.selectById(es)).getString("apiUrl"));
        // 斷言：不觸達 JDBC 執行器
        verify(jdbcManager, never()).query(any(), any(AjDataSourceTypeEnum.class), any(), any());

        // 呼叫，並斷言異常：列舉以外的型別不支援
        assertServiceExceptionCode(() -> query(new AjDataSourceDO().setType("nope").setConfig("{}")), AJ_DATA_SOURCE_TYPE_NOT_SUPPORTED);
    }

    @Test
    public void testQuery_http() {
        String header = "{\"Authorization\":\"Bearer t0ken\"}";
        // mock 資料：建立帶請求頭的 HTTP 資料來源
        Long id = createHttp("res3", header);

        // 呼叫
        AjHttpRequestConfig config = AjHttpRequestConfig.of(queryConfig(httpExecutor, mapper.selectById(id)));

        // 斷言
        assertEquals("http://api.example.com/data", config.getApiUrl());
        assertEquals("POST", config.getMethod());
        assertEquals(header, config.getHeader());
        assertEquals("{\"k\":\"v\"}", config.getBody());
        assertFalse(config.toString().contains("t0ken")); // toString 不輸出請求頭
    }

    @Test
    public void testQuery_withConfig_noDictCheck() {
        // HTTP 資料集沒有已儲存的資料來源：按給定的配置交給 HTTP 執行器，同源不驗證字典
        // mock 方法：字典沒有任何型別
        mockTypeDict();
        // 準備引數
        JSONObject config = JSONObject.parseObject(httpConfig("http://api.example.com/x", "GET", "", ""));
        AjDataSourceQuery query = new AjDataSourceQuery().setQuery("{}");

        // 呼叫
        service.query(AjDataSourceTypeEnum.HTTP, config, query);

        // 斷言：編號為 null，配置、請求原樣傳入；沒有讀取字典
        verify(httpExecutor).query(isNull(), eq(AjDataSourceTypeEnum.HTTP), same(config), same(query));
        verify(dictDataApi, never()).getDictDataList(any());
    }

    // ========== MongoDB、Redis ==========

    private static String mongoConfig(String connectUrl, String database, String username, String password) {
        JSONObject config = new JSONObject();
        config.put("connectUrl", connectUrl);
        config.put("database", database);
        config.put("username", username);
        config.put("password", password);
        return config.toJSONString();
    }

    private static String redisConfig(String host, String port, String database, String ssl) {
        JSONObject config = new JSONObject();
        config.put("host", host);
        config.put("port", port);
        config.put("database", database);
        config.put("username", "");
        config.put("password", "redis-pass");
        config.put("ssl", ssl);
        return config.toJSONString();
    }

    @Test
    public void testCreate_mongodb_credentialsInUrlRejected() {
        // 呼叫，並斷言異常：連線地址帶使用者名稱、口令（含 +srv）時拒絕，錯誤資訊不回顯口令
        ServiceException ex = assertServiceExceptionCode(() -> service.createDataSource(saveReq("m1", "mongodb",
                mongoConfig("mongodb://u:s3cret@127.0.0.1:27017/?authSource=admin", "db", "", ""))), AJ_DATA_SOURCE_CONFIG_INVALID);
        assertFalse(ex.getMessage().contains("s3cret"));
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("m2", "mongodb",
                mongoConfig("mongodb+srv://u@cluster0.example.com/", "db", "", ""))), AJ_DATA_SOURCE_CONFIG_INVALID);
        // 呼叫，並斷言異常：不是 MongoDB 連線串、缺資料庫
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("m3", "mongodb",
                mongoConfig("http://127.0.0.1:27017", "db", "", ""))), AJ_DATA_SOURCE_CONFIG_INVALID);
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("m4", "mongodb",
                mongoConfig("mongodb://127.0.0.1:27017", "", "", ""))), AJ_PARAM_REQUIRED);
        // 斷言：均未落庫
        assertEquals(0, mapper.selectCount());
    }

    @Test
    public void testTestConnection_mongodb() {
        // 呼叫：連線地址不帶帳號，帳號、口令單獨填寫
        service.testConnection(testReq("mongodb", mongoConfig(" mongodb://127.0.0.1:27017/?authSource=admin ", "report", "reader", "p")));

        // 斷言：傳給 MongoDB 執行器的配置；toString 不輸出連線地址、口令
        ArgumentCaptor<AjMongoConnectionConfig> captor = ArgumentCaptor.forClass(AjMongoConnectionConfig.class);
        verify(mongoExecutor).testConnection(captor.capture());
        AjMongoConnectionConfig config = captor.getValue();
        assertEquals("mongodb://127.0.0.1:27017/?authSource=admin", config.getConnectUrl());
        assertEquals("report", config.getDatabase());
        assertEquals("reader", config.getUsername());
        assertEquals("p", config.getPassword());
        assertFalse(config.toString().contains("127.0.0.1"));
        verifyNoInteractions(jdbcManager, httpExecutor, redisExecutor);
    }

    @Test
    public void testMongodb_driverMissing() {
        // 準備引數：模擬沒有安裝 MongoDB 驅動，AjMongoExecutor 未建立，路由裡沒有 MongoDB
        @SuppressWarnings("unchecked")
        Map<AjDataSourceTypeEnum.Family, AjDataSourceExecutor> executors =
                (Map<AjDataSourceTypeEnum.Family, AjDataSourceExecutor>) ReflectionTestUtils.getField(service, "executorMap");
        executors.remove(AjDataSourceTypeEnum.Family.MONGODB);
        try {
            // 呼叫，並斷言異常：選擇 MongoDB 時測試連線、儲存都提示未安裝驅動
            ServiceException ex = assertServiceExceptionCode(() -> service.testConnection(testReq("mongodb",
                    mongoConfig("mongodb://127.0.0.1:27017", "report", "", ""))), AJ_DATA_SOURCE_CONNECTION_FAILED);
            assertTrue(ex.getMessage().contains("未安裝 MongoDB 驅動"));
            assertServiceExceptionCode(() -> service.createDataSource(saveReq("m1", "mongodb",
                    mongoConfig("mongodb://127.0.0.1:27017", "report", "", ""))), AJ_DATA_SOURCE_CONNECTION_FAILED);
            assertEquals(0, mapper.selectCount());
            // 呼叫，並斷言異常：取數時同樣提示未安裝驅動；型別停用時先報停用（同原先先驗證字典，再判斷驅動）
            AjDataSourceDO stored = new AjDataSourceDO().setType("mongodb")
                    .setConfig(mongoConfig("mongodb://127.0.0.1:27017", "report", "", ""));
            assertServiceExceptionCode(() -> query(stored), AJ_DATA_SOURCE_CONNECTION_FAILED);
            mockTypeDict(dictData("redis", "Redis", CommonStatusEnum.ENABLE));
            assertServiceExceptionCode(() -> query(stored), AJ_DATA_SOURCE_TYPE_DISABLED);
            // 呼叫，並斷言：其他型別不受影響
            service.testConnection(testReq("redis", redisConfig("10.0.0.2", "6379", "", "")));
            verify(redisExecutor).testConnection(any());
            verifyNoInteractions(mongoExecutor);
        } finally {
            executors.put(AjDataSourceTypeEnum.Family.MONGODB, mongoExecutor);
        }
    }

    @Test
    public void testTestConnection_redis() {
        // 呼叫：庫編號為空時為 0，ssl 為空時為 false
        service.testConnection(testReq("redis", redisConfig(" 10.0.0.2 ", "6380", "", "")));

        // 斷言：傳給 Redis 執行器的配置；toString 不輸出口令
        ArgumentCaptor<AjRedisConnectionConfig> captor = ArgumentCaptor.forClass(AjRedisConnectionConfig.class);
        verify(redisExecutor).testConnection(captor.capture());
        AjRedisConnectionConfig config = captor.getValue();
        assertEquals("10.0.0.2", config.getHost());
        assertEquals(6380, config.getPort());
        assertEquals(0, config.getDatabase());
        assertFalse(config.getSsl());
        assertEquals("redis-pass", config.getPassword());
        assertFalse(config.toString().contains("redis-pass"));
        verifyNoInteractions(jdbcManager, httpExecutor, mongoExecutor);
    }

    @Test
    public void testCreate_redis_invalidConfig() {
        // 呼叫，並斷言異常：缺主機、埠不合法、庫編號為負數、ssl 不是 true/false
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("r1", "redis", redisConfig("", "6379", "0", "false"))), AJ_PARAM_REQUIRED);
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("r2", "redis", redisConfig("h", "70000", "0", "false"))), AJ_DATA_SOURCE_CONFIG_INVALID);
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("r3", "redis", redisConfig("h", "6379", "-1", "false"))), AJ_DATA_SOURCE_CONFIG_INVALID);
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("r4", "redis", redisConfig("h", "6379", "0", "yes"))), AJ_DATA_SOURCE_CONFIG_INVALID);
        // 呼叫，並斷言異常：主機不能帶使用者名稱、路徑（主機會拼進 redis:// 地址）
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("r6", "redis", redisConfig("u:p@h", "6379", "0", "false"))), AJ_DATA_SOURCE_CONFIG_INVALID);
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("r7", "redis", redisConfig("h/0", "6379", "0", "false"))), AJ_DATA_SOURCE_CONFIG_INVALID);
        // 呼叫：合法配置儲存成功，取數時交給 Redis 執行器，解析出同樣的配置
        Long id = service.createDataSource(saveReq("r5", "redis", redisConfig("h", "6379", "2", "true")));
        AjRedisConnectionConfig config = AjRedisConnectionConfig.of(queryConfig(redisExecutor, mapper.selectById(id)));
        assertEquals(2, config.getDatabase());
        assertTrue(config.getSsl());
        // 斷言：不觸達 MongoDB、JDBC 執行器
        verifyNoInteractions(jdbcManager, mongoExecutor);
    }

    @Test
    public void testCreate_lenientConfigJson() {
        // 呼叫：同遷移前 fastjson 1.x API 的寬鬆解析，連線配置的鍵不帶引號、單引號也可以儲存，儲存成標準 JSON
        Long id = service.createDataSource(saveReq("r8", "redis", "{host:'localhost',port:6379,database:1,ssl:false}"));

        // 斷言：取數時解析出同樣的配置
        AjRedisConnectionConfig config = AjRedisConnectionConfig.of(queryConfig(redisExecutor, mapper.selectById(id)));
        assertEquals("localhost", config.getHost());
        assertEquals(6379, config.getPort());
        assertEquals(1, config.getDatabase());
        assertTrue(mapper.selectById(id).getConfig().contains("\"host\":\"localhost\""));
        // 斷言：已儲存的寬鬆寫法（如從 AJ-Report 遷移來的）取數時同樣可以解析
        AjDataSourceDO stored = new AjDataSourceDO().setType("redis").setConfig("{host:'h2',port:6380}");
        assertEquals("h2", AjRedisConnectionConfig.of(queryConfig(redisExecutor, stored)).getHost());
        // 呼叫，並斷言異常：寬鬆寫法不放寬結構驗證
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("r9", "redis", "{host:'h',port:70000}")),
                AJ_DATA_SOURCE_CONFIG_INVALID);
    }

    // ========== 型別與宿主字典 ==========

    private static DictDataRespDTO dictData(String value, String label, CommonStatusEnum status) {
        return new DictDataRespDTO().setDictType(AJ_DATA_SOURCE_TYPE).setValue(value).setLabel(label).setStatus(status.getStatus());
    }

    /**
     * 模擬字典 report_aj_data_source_type：列表順序即字典 sort 順序（宿主 DictDataApi 已排好序）
     */
    private void mockTypeDict(DictDataRespDTO... list) {
        when(dictDataApi.getDictDataList(AJ_DATA_SOURCE_TYPE)).thenReturn(Arrays.asList(list));
    }

    /**
     * 模擬初始化 SQL 的字典：15 種型別全部啟用，名稱、順序與列舉一致（見 AjDataSourceTypeDictSeedTest）
     */
    /**
     * 全部列舉型別的編碼，用於 {@link AjDataSourceService#getDataSourceList(Integer, java.util.Collection)}
     */
    private static final List<String> ALL_TYPES = Arrays.stream(AjDataSourceTypeEnum.values())
            .map(AjDataSourceTypeEnum::getType).collect(Collectors.toList());

    private void mockAllTypesEnabled() {
        mockTypeDict(Arrays.stream(AjDataSourceTypeEnum.values()).sorted(Comparator.comparing(AjDataSourceTypeEnum::getSort))
                .map(type -> dictData(type.getType(), type.getName(), CommonStatusEnum.ENABLE)).toArray(DictDataRespDTO[]::new));
    }

    private static List<String> types(List<KeyValue<AjDataSourceTypeEnum, String>> list) {
        return list.stream().map(item -> item.getKey().getType()).collect(Collectors.toList());
    }

    @Test
    public void testGetDataSourceTypeList_seedDict_allTypes() {
        // 初始化 SQL 的字典：15 種型別全部啟用，名稱、順序取字典
        // 呼叫
        List<KeyValue<AjDataSourceTypeEnum, String>> list = service.getDataSourceTypeList();

        // 斷言：型別編碼、順序、名稱取字典，且讀取了字典
        assertEquals(Arrays.asList("mysql", "oracle", "mssqlserver", "postgresql", "dameng", "openGauss", "Kingbase", "sap_hana",
                "elasticsearch_sql", "kudu_impala", "jdbc", "http", "tdengine", "mongodb", "redis"), types(list));
        assertEquals("達夢", list.get(4).getValue());
        assertEquals("人大金倉", list.get(6).getValue());
        assertEquals("SAP HANA", list.get(7).getValue());
        assertEquals("kudu impala", list.get(9).getValue());
        assertEquals("TDengine", list.get(12).getValue());
        assertEquals("MongoDB", list.get(13).getValue());
        assertEquals("Redis", list.get(14).getValue());
        verify(dictDataApi).getDictDataList(AJ_DATA_SOURCE_TYPE);
    }

    @Test
    public void testTdengineType_jdbcFamilyWithWebSocketDefaultForm() {
        // 呼叫
        AjDataSourceTypeEnum type = AjDataSourceTypeEnum.of("tdengine");

        // 斷言：走 JDBC 連線方式；連線表單預設 WebSocket 驅動、taosAdapter 的 6041 埠
        assertSame(AjDataSourceTypeEnum.TDENGINE, type);
        assertTrue(type.isJdbc());
        assertEquals(Arrays.asList("driverName", "jdbcUrl", "username", "password"),
                type.getFormItems().stream().map(AjDataSourceTypeEnum.FormItem::getLabel).collect(Collectors.toList()));
        assertEquals("com.taosdata.jdbc.ws.WebSocketDriver", type.getFormItems().get(0).getValue());
        assertEquals("jdbc:TAOS-WS://127.0.0.1:6041/資料庫名", type.getFormItems().get(1).getValue());
    }

    @Test
    public void testGetDataSourceTypeList_dictEmpty_noTypes() {
        // 字典是唯一來源：字典沒有資料時沒有可用型別，不降級為列舉；新建、取數都按型別未啟用拒絕
        // mock 資料：字典正常時先建立一個資料來源
        Long id = createMysql("dictEmpty", "p");
        // mock 方法：字典改為沒有資料
        mockTypeDict();

        // 呼叫，並斷言：沒有可用型別；新建、取數均按型別未啟用拒絕
        assertTrue(service.getDataSourceTypeList().isEmpty());
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("dictEmpty2", "mysql", jdbcConfig(MYSQL_URL, "root", "p"))), AJ_DATA_SOURCE_TYPE_DISABLED);
        assertServiceExceptionCode(() -> query(mapper.selectById(id)), AJ_DATA_SOURCE_TYPE_DISABLED);
    }

    @Test
    public void testGetDataSourceTypeList_dictError_throws() {
        // 讀取字典失敗：直接丟擲，不按「沒有可用型別」降級，也不降級為列舉；新增、測試連線、取數都失敗，不會靜默放行
        // mock 資料
        Long id = createMysql("dictErr", "p");
        // mock 方法：讀取字典丟擲異常
        when(dictDataApi.getDictDataList(AJ_DATA_SOURCE_TYPE)).thenThrow(new IllegalStateException("db down"));

        // 呼叫，並斷言異常：讀型別列表、新增、測試連線、取數都直接丟擲
        assertThrows(IllegalStateException.class, () -> service.getDataSourceTypeList());
        assertThrows(IllegalStateException.class,
                () -> service.createDataSource(saveReq("dictErr2", "mysql", jdbcConfig(MYSQL_URL, "root", "p"))));
        assertThrows(IllegalStateException.class, () -> service.testConnection(testReq("mysql", jdbcConfig(MYSQL_URL, "root", "p"))));
        assertThrows(IllegalStateException.class, () -> query(mapper.selectById(id)));
        // 斷言：沒有新增資料來源，也沒有建立連線（準備資料時的新增只經過配置驗證）
        assertEquals(1, mapper.selectCount());
        verifyNoConnection();
    }

    @Test
    public void testGetDataSourceTypeList_dictEnabled_dictOrderAndLabel() {
        // 字典是唯一來源：啟用、名稱、順序都取字典；缺失的列舉值不可用；字典值對應不到列舉的沒有連線表單，忽略
        // mock 方法：字典裡混有啟用、停用以及列舉以外的取值，且順序與列舉不同
        mockTypeDict(dictData("http", "HTTP 介面", CommonStatusEnum.ENABLE),
                dictData("sqlite", "SQLite", CommonStatusEnum.ENABLE), // 列舉沒有：忽略
                dictData("mysql", "MySQL", CommonStatusEnum.ENABLE),
                dictData("oracle", "Oracle", CommonStatusEnum.DISABLE), // 停用：不返回
                dictData("dameng", "達夢資料庫", CommonStatusEnum.ENABLE));

        // 呼叫
        List<KeyValue<AjDataSourceTypeEnum, String>> list = service.getDataSourceTypeList();

        // 斷言：只返回啟用且在列舉內的型別，順序、名稱取字典
        assertEquals(Arrays.asList("http", "mysql", "dameng"), types(list));
        assertEquals(Arrays.asList("HTTP 介面", "MySQL", "達夢資料庫"),
                list.stream().map(KeyValue::getValue).collect(Collectors.toList()));
    }

    @Test
    public void testGetDataSourceTypeList_allDisabled_empty() {
        // 字典有資料但全部停用：沒有可用型別
        // mock 方法：字典全部停用
        mockTypeDict(dictData("mysql", "MySQL", CommonStatusEnum.DISABLE), dictData("http", "HTTP", CommonStatusEnum.DISABLE));

        // 呼叫，並斷言：沒有可用型別，新建也被拒絕
        assertTrue(service.getDataSourceTypeList().isEmpty());
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("allOff", "mysql", jdbcConfig(MYSQL_URL, "root", "p"))), AJ_DATA_SOURCE_TYPE_DISABLED);
    }

    @Test
    public void testCreate_typeEnabledInDict_ok() {
        // mock 方法：字典只啟用 mysql
        mockTypeDict(dictData("mysql", "MySQL", CommonStatusEnum.ENABLE));

        // 呼叫
        Long id = createMysql("dictOn", "p");

        // 斷言
        assertEquals("mysql", mapper.selectById(id).getType());
    }

    @Test
    public void testCreate_typeDisabledOrMissingInDict_rejected() {
        // mock 方法：mysql 停用，oracle 啟用
        mockTypeDict(dictData("mysql", "MySQL", CommonStatusEnum.DISABLE), dictData("oracle", "Oracle", CommonStatusEnum.ENABLE));

        // 呼叫，並斷言異常
        // 停用
        assertServiceExceptionCode(() -> createMysql("dictOff", "p"), AJ_DATA_SOURCE_TYPE_DISABLED);
        // 字典裡沒有該取值
        assertServiceExceptionCode(() -> createHttp("dictMissing", "{}"), AJ_DATA_SOURCE_TYPE_DISABLED);
        // 斷言：兩次均未落庫
        assertNull(mapper.selectByCode("dictOff"));
        assertNull(mapper.selectByCode("dictMissing"));
    }

    @Test
    public void testCreate_unknownTypeEnabledInDict_rejectedByEnum() {
        // 字典啟用了列舉以外的取值：仍按列舉拒絕，字典不能新增型別
        // mock 方法：字典啟用了列舉以外的 sqlite
        mockTypeDict(dictData("sqlite", "SQLite", CommonStatusEnum.ENABLE), dictData("mysql", "MySQL", CommonStatusEnum.ENABLE));

        // 呼叫，並斷言異常：列舉沒有的型別仍不被支援
        assertServiceExceptionCode(() -> service.createDataSource(saveReq("sqlite1", "sqlite",
                jdbcConfig("jdbc:sqlite:/tmp/a.db", "", ""))), AJ_DATA_SOURCE_TYPE_NOT_SUPPORTED);
        // 斷言：型別列表不含 sqlite，也未落庫
        assertFalse(types(service.getDataSourceTypeList()).contains("sqlite"));
        assertNull(mapper.selectByCode("sqlite1"));
    }

    @Test
    public void testUpdate_typeDisabledInDict_rejected() {
        // mock 資料：先建立資料來源並記下原值
        Long id = createMysql("upOff", "p");
        AjDataSourceDO before = mapper.selectById(id);
        // mock 方法：字典停用 mysql
        mockTypeDict(dictData("mysql", "MySQL", CommonStatusEnum.DISABLE));

        // 準備引數：修改名稱
        AjDataSourceSaveReqVO reqVO = updateReq(id, jdbcConfig(MYSQL_URL, "root", ""));
        reqVO.setName("改名");
        // 呼叫，並斷言異常：型別停用時不能修改
        assertServiceExceptionCode(() -> service.updateDataSource(reqVO), AJ_DATA_SOURCE_TYPE_DISABLED);

        // 未修改；詳情、刪除不驗證字典，仍可檢視
        AjDataSourceDO after = service.getDataSource(id);
        assertEquals(before.getName(), after.getName());
        assertEquals(before.getVersion(), after.getVersion());
    }

    @Test
    public void testTestConnection_typeDisabledInDict_driverNotCalled() {
        // mock 方法：mysql 停用，http 啟用
        mockTypeDict(dictData("mysql", "MySQL", CommonStatusEnum.DISABLE), dictData("http", "HTTP", CommonStatusEnum.ENABLE));
        // 準備引數：JDBC 測試連線請求
        AjDataSourceTestReqVO jdbcReq = new AjDataSourceTestReqVO();
        jdbcReq.setType("mysql");
        jdbcReq.setConfig(jdbcConfig(MYSQL_URL, "root", "p"));

        // 呼叫，並斷言異常：型別停用時不呼叫驅動
        assertServiceExceptionCode(() -> service.testConnection(jdbcReq), AJ_DATA_SOURCE_TYPE_DISABLED);
        verify(jdbcManager, never()).testConnection(any());

        // 啟用的型別照常測試
        AjDataSourceTestReqVO httpReq = new AjDataSourceTestReqVO();
        httpReq.setType("http");
        httpReq.setConfig(httpConfig("http://api.example.com/data", "POST", "{}", "{}"));
        // 呼叫
        service.testConnection(httpReq);
        // 斷言
        verify(httpExecutor).execute(eq("http://api.example.com/data"), eq("POST"), any(), eq("{}"));
    }

    @Test
    public void testQuery_typeDisabledInDict_rejected() {
        // mock 資料：建立 JDBC、HTTP 兩個資料來源
        Long jdbc = createMysql("resOff1", "p");
        Long http = createHttp("resOff2", "{\"X-Key\":\"k\"}");
        // mock 方法：字典停用 mysql、http
        mockTypeDict(dictData("mysql", "MySQL", CommonStatusEnum.DISABLE), dictData("http", "HTTP", CommonStatusEnum.DISABLE),
                dictData("oracle", "Oracle", CommonStatusEnum.ENABLE));

        // 取數時也拒絕：停用的型別不會交給 JDBC 連線池或 HTTP 客戶端
        // 呼叫，並斷言異常
        assertServiceExceptionCode(() -> query(mapper.selectById(jdbc)), AJ_DATA_SOURCE_TYPE_DISABLED);
        assertServiceExceptionCode(() -> query(mapper.selectById(http)), AJ_DATA_SOURCE_TYPE_DISABLED);
        // 列舉以外的取值，仍報不支援
        assertServiceExceptionCode(() -> query(new AjDataSourceDO().setType("sqlite").setConfig("{}")), AJ_DATA_SOURCE_TYPE_NOT_SUPPORTED);
        // 斷言：沒有交給執行器
        verify(jdbcManager, never()).query(any(), any(AjDataSourceTypeEnum.class), any(), any());
        verify(httpExecutor, never()).query(any(), any(), any(), any());
    }

    @Test
    public void testGetDataSourceList_statusAndTypeFiltered() {
        // Service、Mapper 按 status + type in (types) 過濾；狀態、可用型別由呼叫方（Controller 讀字典）傳入，Service 不讀字典
        // mock 資料：開啟的 mysql、http，關閉的資料來源，以及列舉以外型別的記錄
        Long mysql = createMysql("selMysql", "p");
        Long http = createHttp("selHttp", "");
        AjDataSourceSaveReqVO offReq = saveReq("selOff", "http", httpConfig("http://api.example.com/data", "POST", "", "{}"));
        offReq.setStatus(CommonStatusEnum.DISABLE.getStatus());
        service.createDataSource(offReq); // 資料來源本身關閉：不返回
        mapper.insert(new AjDataSourceDO().setCode("selUnknown").setName("selUnknown").setType("sqlite")
                .setConfig("{}").setStatus(CommonStatusEnum.ENABLE.getStatus())); // 列舉以外的型別：不在 types 裡，不返回
        reset(dictDataApi);

        // 呼叫，並斷言：按狀態與型別集合過濾
        assertEquals(new HashSet<>(Arrays.asList(mysql, http)), ids(service.getDataSourceList(CommonStatusEnum.ENABLE.getStatus(), ALL_TYPES)));
        assertEquals(Collections.singleton(http), ids(service.getDataSourceList(CommonStatusEnum.ENABLE.getStatus(), Collections.singletonList("http"))));
        assertTrue(service.getDataSourceList(CommonStatusEnum.ENABLE.getStatus(), Collections.singletonList("postgresql")).isEmpty());
        // 沒有可用型別：直接返回空列表，不查庫也不拼 in ()
        assertTrue(service.getDataSourceList(CommonStatusEnum.ENABLE.getStatus(), Collections.emptyList()).isEmpty());
        assertTrue(service.getDataSourceList(CommonStatusEnum.ENABLE.getStatus(), null).isEmpty());
        // 狀態由呼叫方傳入：查關閉的只返回關閉的
        assertEquals(1, service.getDataSourceList(CommonStatusEnum.DISABLE.getStatus(), ALL_TYPES).size());
        assertEquals("selOff", service.getDataSourceList(CommonStatusEnum.DISABLE.getStatus(), ALL_TYPES).get(0).getCode());
        verifyNoInteractions(dictDataApi);
    }

    private static Set<Long> ids(List<AjDataSourceDO> list) {
        return list.stream().map(AjDataSourceDO::getId).collect(Collectors.toSet());
    }

    @Test
    public void testValidateDataSourceQueryable_followsDictNotSourceStatus() {
        // mock 資料：資料來源自身關閉（status），型別 mysql
        Long jdbc = createMysql("resQueryable", "p");
        AjDataSourceDO dataSource = mapper.selectById(jdbc).setStatus(CommonStatusEnum.DISABLE.getStatus());

        // 呼叫：字典啟用 mysql，可以取數；資料來源自身的狀態不影響（同 query）
        mockTypeDict(dictData("mysql", "MySQL", CommonStatusEnum.ENABLE));
        assertEquals(AjDataSourceTypeEnum.MYSQL, service.validateDataSourceQueryable(dataSource));
        // 呼叫：同一資料來源，字典停用 mysql，拒絕，與 query 的錯誤碼相同
        mockTypeDict(dictData("mysql", "MySQL", CommonStatusEnum.DISABLE));
        assertServiceExceptionCode(() -> service.validateDataSourceQueryable(dataSource), AJ_DATA_SOURCE_TYPE_DISABLED);
        assertServiceExceptionCode(() -> query(dataSource), AJ_DATA_SOURCE_TYPE_DISABLED);
        // 列舉以外的取值，仍報不支援
        assertServiceExceptionCode(() -> service.validateDataSourceQueryable(new AjDataSourceDO().setType("sqlite")),
                AJ_DATA_SOURCE_TYPE_NOT_SUPPORTED);
    }

    @Test
    public void testQuery_dictReEnabled_ok() {
        // mock 資料
        Long jdbc = createMysql("resOn", "p");
        // mock 方法：字典重新啟用 mysql
        mockTypeDict(dictData("mysql", "MySQL", CommonStatusEnum.ENABLE));

        // 呼叫，並斷言
        assertEquals("p", queryJdbcConfig(mapper.selectById(jdbc)).getPassword());
    }

    /**
     * 斷言提示裡包含某段文字的小工具
     */
    private static class ServiceExceptionHolder {

        static void assertMessageContains(org.junit.jupiter.api.function.Executable executable, String text) {
            cn.iocoder.yudao.framework.common.exception.ServiceException ex = assertThrows(
                    cn.iocoder.yudao.framework.common.exception.ServiceException.class, executable);
            assertTrue(ex.getMessage().contains(text), ex.getMessage());
        }

    }

}
