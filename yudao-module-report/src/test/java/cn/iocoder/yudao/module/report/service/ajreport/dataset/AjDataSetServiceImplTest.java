package cn.iocoder.yudao.module.report.service.ajreport.dataset;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.validation.ValidationUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.AjDataSetController;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.*;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset.AjDataSetDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset.AjDataSetParamDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset.AjDataSetTransformDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.dataset.AjDataSetMapper;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.dataset.AjDataSetParamMapper;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.dataset.AjDataSetTransformMapper;
import cn.iocoder.yudao.module.report.enums.PermissionConstants;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.cache.AjDataSetResultCache;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.http.AjHttpExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc.AjJdbcManager;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.mongodb.AjMongoConnectionConfig;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.mongodb.AjMongoExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.redis.AjRedisConnectionConfig;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.redis.AjRedisExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc.AjSqlTemplate;
import cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjScriptExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.bo.AjDataSetDefinitionBO;
import cn.iocoder.yudao.module.report.service.ajreport.datasource.AjDataSourceService;
import cn.iocoder.yudao.module.report.service.ajreport.datasource.AjDataSourceQueryTestUtils;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import cn.iocoder.yudao.module.system.api.user.dto.AdminUserRespDTO;
import com.alibaba.druid.pool.DruidDataSource;
import com.alibaba.druid.wall.spi.SQLServerWallProvider;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.apache.ibatis.mapping.BoundSql;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtensionConfig;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import javax.sql.DataSource;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceExceptionCode;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link AjDataSetServiceImpl} 的單元測試：增刪改查、複製、指令碼授權、匯出匯入、取數
 *
 * H2 + 真實 Mapper、真實的引數替換；資料來源服務、JDBC 執行、HTTP 執行、許可權、指令碼執行用 Mock。
 * 需要真實 SQL 的取數用例顯式準備另一個 H2 記憶體庫（MySQL 模式）的業務表：{@code AjJdbcManager#query} 的 Mock 把收到的 SQL 交給它執行，
 * 走通 引數驗證 → 引數替換 → 執行 → 資料轉換 的完整鏈路，並記錄實際執行的 SQL；其它用例只用宿主 H2 和真實 Mapper。
 * 「真實指令碼執行器」一節把指令碼執行器的 Mock 委託給真實例項，走通 JS 引數驗證和 JS → 字典 → Groovy 轉換鏈。
 * 另有兩個 @Nested 分組，各自按 OVERRIDE 獨立裝配 Spring 上下文：{@link ProTest}（Pro 能力，真實指令碼執行器）、
 * {@link MysqlIntegrationTest}（真實 AjJdbcManager + 真實 MySQL，沒有 AJ_IT_MYSQL_URL 環境變數時只跳過這一組）
 *
 * @author 芋道原始碼
 */
@SpringExtensionConfig(useTestClassScopedExtensionContext = true)
@Import({AjDataSetServiceImpl.class, AjDataSetResultCache.class, AjDataSetServiceImplTest.TestConfig.class, AjDataSetServiceImplTest.ExecutorConfig.class})
public class AjDataSetServiceImplTest extends BaseDbUnitTest {

    @TestConfiguration
    static class TestConfig {

        @Bean
        public AjReportProperties ajReportProperties() {
            return new AjReportProperties();
        }

    }

    /**
     * 資料來源執行器的 Mock：取數、分頁按真實方法執行，建立連線、發請求的低層方法是 Mock，見 {@link AjDataSourceQueryTestUtils}
     */
    @TestConfiguration
    static class ExecutorConfig {

        @Bean
        public AjJdbcManager jdbcManager(AjReportProperties properties) {
            return AjDataSourceQueryTestUtils.mockExecutor(AjJdbcManager.class, properties);
        }

        @Bean
        public AjHttpExecutor httpExecutor(AjReportProperties properties) {
            return AjDataSourceQueryTestUtils.mockExecutor(AjHttpExecutor.class, properties);
        }

        @Bean
        public AjMongoExecutor mongoExecutor(AjReportProperties properties) {
            return AjDataSourceQueryTestUtils.mockExecutor(AjMongoExecutor.class, properties);
        }

        @Bean
        public AjRedisExecutor redisExecutor(AjReportProperties properties) {
            return AjDataSourceQueryTestUtils.mockExecutor(AjRedisExecutor.class, properties);
        }

    }

    /**
     * {@link MysqlIntegrationTest} 每個用例一個資料來源編號：連線池按編號快取，且建立時讀取 read-only 配置
     */
    private static final AtomicLong MYSQL_IT_SOURCE_ID = new AtomicLong(9000);

    @Resource
    private AjDataSetServiceImpl dataSetService;
    @Resource
    private AjDataSetMapper dataSetMapper;
    @Resource
    private AjDataSetParamMapper dataSetParamMapper;
    @Resource
    private AjDataSetTransformMapper dataSetTransformMapper;
    @Resource
    private AjReportProperties properties;

    @MockitoBean
    private AjDataSourceService dataSourceService;
    @Resource
    private AjJdbcManager jdbcManager;
    @Resource
    private AjHttpExecutor httpExecutor;
    @Resource
    private AjMongoExecutor mongoExecutor;
    @Resource
    private AjRedisExecutor redisExecutor;
    @MockitoBean
    private SecurityFrameworkService securityFrameworkService;
    @MockitoBean
    private AdminUserApi adminUserApi;
    @MockitoBean
    private PermissionApi permissionApi;
    @MockitoBean
    private AjScriptExecutor scriptExecutor;

    @BeforeEach
    public void resetProperties() {
        AjReportProperties defaults = new AjReportProperties();
        properties.getSql().setMaxRows(defaults.getSql().getMaxRows());
        properties.getSql().setQueryTimeoutSeconds(defaults.getSql().getQueryTimeoutSeconds());
        properties.getSql().setReadOnly(defaults.getSql().isReadOnly());
    }

    @BeforeEach
    public void resetExecutors() {
        // 執行器的 Mock 不是 @MockitoBean，需要手動重設；Mock 的資料來源 Service 按真實規則把取數路由到執行器
        reset(jdbcManager, httpExecutor, mongoExecutor, redisExecutor);
        for (AjDataSourceExecutor executor : Arrays.asList(jdbcManager, httpExecutor, mongoExecutor, redisExecutor)) {
            AjDataSourceQueryTestUtils.stubExecutor(executor);
        }
        AjDataSourceQueryTestUtils.routeQuery(dataSourceService, jdbcManager, httpExecutor, mongoExecutor, redisExecutor);
    }

    private void grantScriptPermission(boolean granted) {
        when(securityFrameworkService.hasPermission(anyString())).thenAnswer(invocation ->
                PermissionConstants.AJ_DATA_SET_SCRIPT.equals(invocation.getArgument(0)) && granted);
    }

    /**
     * 匹配 JS 引數驗證入參的示例項（引數值）
     */
    private static AjScriptExecutor.VerificationParam sampleItem(String value) {
        return argThat(param -> param != null && java.util.Objects.equals(value, param.getSampleItem()));
    }

    // ========== 構造請求 ==========

    private static AjDataSetSaveReqVO.Param param(String name, String sampleValue, String validationScript) {
        AjDataSetSaveReqVO.Param param = new AjDataSetSaveReqVO.Param();
        param.setName(name).setDescription(name + " 描述").setType("string").setSampleValue(sampleValue)
                .setRequired(true).setValidationScript(validationScript);
        return param;
    }

    private static AjDataSetSaveReqVO.Transform transform(String type, String transformScript) {
        AjDataSetSaveReqVO.Transform transform = new AjDataSetSaveReqVO.Transform();
        transform.setType(type).setTransformScript(transformScript);
        return transform;
    }

    private static AjDataSetSaveReqVO sqlReq(String code, String sql) {
        AjDataSetSaveReqVO reqVO = new AjDataSetSaveReqVO();
        reqVO.setCode(code).setName(code + " 名稱").setDescription(code + " 描述").setType("sql")
                .setSourceCode("ds1").setQuery(sql).setStatus(CommonStatusEnum.ENABLE.getStatus());
        return reqVO;
    }

    private static AjDataSetSaveReqVO httpReq(String code, String query) {
        AjDataSetSaveReqVO reqVO = new AjDataSetSaveReqVO();
        reqVO.setCode(code).setName(code + " 名稱").setType("http").setQuery(query).setStatus(CommonStatusEnum.ENABLE.getStatus());
        return reqVO;
    }

    private static List<AjDataSetSaveReqVO.Param> params(AjDataSetSaveReqVO.Param... params) {
        return new ArrayList<>(Arrays.asList(params));
    }

    /**
     * 模擬 AjHttpExecutor 的返回值：同 RestTemplate 用 Jackson 把 application/json 響應體轉成指定型別
     * （Object 時為 Map、List、字串、數字等）
     */
    private static <T> T jsonBody(String json, Class<T> type) {
        try {
            return new ObjectMapper().readValue(json, type);
        } catch (JacksonException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    private static Object jsonBody(String json) {
        return jsonBody(json, Object.class);
    }

    private static List<AjDataSetSaveReqVO.Transform> transforms(AjDataSetSaveReqVO.Transform... transforms) {
        return new ArrayList<>(Arrays.asList(transforms));
    }

    @Resource
    private DataSource dataSource;

    /**
     * 直接查庫：含已邏輯刪除的行
     */
    private int countRows(String table, String setCode, boolean deleted) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"" + table
                + "\" where \"" + ("report_aj_data_set".equals(table) ? "code" : "set_code")
                + "\" = ? and \"deleted\" = ?", Integer.class, setCode, deleted);
    }

    private Long create(AjDataSetSaveReqVO reqVO) {
        grantScriptPermission(true);
        return dataSetService.createDataSet(reqVO);
    }

    // ========== 建立 ==========

    @Test
    public void testCreateDataSet_success() {
        // 準備引數：SQL 資料集帶 2 個引數、1 個字典轉換
        AjDataSetSaveReqVO reqVO = sqlReq("order_list", "select * from t where status = '${status}'");
        reqVO.setParams(params(param("status", "A", null), param("size", "10", null)));
        reqVO.setTransforms(transforms(transform("dict", "{\"status\":{\"A\":\"正常\"}}")));

        // 呼叫
        Long id = dataSetService.createDataSet(reqVO);

        // 斷言：主表欄位、版本號、狀態
        AjDataSetDO dataSet = dataSetMapper.selectById(id);
        assertEquals("order_list", dataSet.getCode());
        assertEquals("order_list 名稱", dataSet.getName());
        assertEquals("sql", dataSet.getType());
        assertEquals("ds1", dataSet.getSourceCode());
        assertEquals("select * from t where status = '${status}'", dataSet.getQuery());
        assertEquals(0, dataSet.getVersion());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), dataSet.getStatus());
        assertFalse(dataSet.getDeleted());
        assertNotNull(dataSet.getCreateTime());
        assertNotNull(dataSet.getUpdateTime());
        // 斷言：引數、轉換按提交內容落庫
        List<AjDataSetParamDO> params = dataSetParamMapper.selectListBySetCode("order_list");
        assertEquals(2, params.size());
        assertEquals("status", params.get(0).getName());
        assertEquals("size", params.get(1).getName());
        assertEquals(1, dataSetTransformMapper.selectListBySetCode("order_list").size());
        verify(dataSourceService).getRequiredDataSourceByCode("ds1"); // 驗證引用的資料來源
    }

    @Test
    public void testCreateDataSet_ignoresClientId() {
        // 準備：已有資料集 a
        Long existingId = dataSetService.createDataSet(sqlReq("cid_a", "select 1"));

        // 呼叫：新增時帶上已有資料集的編號、一個不存在的編號
        AjDataSetSaveReqVO sameIdReq = sqlReq("cid_b", "select 2");
        sameIdReq.setId(existingId).setVersion(5);
        Long idB = dataSetService.createDataSet(sameIdReq);
        AjDataSetSaveReqVO otherIdReq = sqlReq("cid_c", "select 3");
        otherIdReq.setId(existingId + 1000);
        Long idC = dataSetService.createDataSet(otherIdReq);

        // 斷言：編號由資料庫生成，不採用請求裡的編號；已有資料集沒被覆蓋
        assertNotEquals(existingId, idB);
        assertNotEquals(existingId + 1000, idC);
        assertNull(dataSetMapper.selectById(existingId + 1000));
        assertEquals("cid_a", dataSetMapper.selectById(existingId).getCode());
        assertEquals("select 1", dataSetMapper.selectById(existingId).getQuery());
        assertEquals("cid_b", dataSetMapper.selectById(idB).getCode());
        assertEquals(0, dataSetMapper.selectById(idB).getVersion()); // 版本號同樣不採用請求裡的
        assertEquals("cid_c", dataSetMapper.selectById(idC).getCode());
        assertEquals(3, dataSetMapper.selectCount());
    }

    @Test
    public void testCreateDataSet_codeDuplicate() {
        // mock 資料：已有 dup、dup2（關閉狀態）兩個資料集
        dataSetService.createDataSet(sqlReq("dup", "select 1"));
        AjDataSetSaveReqVO disabled = sqlReq("dup2", "select 1");
        disabled.setStatus(CommonStatusEnum.DISABLE.getStatus());
        dataSetService.createDataSet(disabled);

        // 呼叫，並斷言異常
        // 應用層驗證編碼唯一；關閉的資料集同樣佔用編碼
        AjDataSetSaveReqVO dup = sqlReq("dup", "select 2");
        dup.setParams(params(param("status", "A", null)));
        dup.setTransforms(transforms(transform("dict", "{\"status\":{\"A\":\"正常\"}}")));
        assertServiceException(() -> dataSetService.createDataSet(dup), AJ_DATA_SET_CODE_DUPLICATE);
        assertServiceException(() -> dataSetService.createDataSet(sqlReq("dup2", "select 2")), AJ_DATA_SET_CODE_DUPLICATE);
        // 斷言：沒有新增資料集
        assertEquals(2, dataSetMapper.selectCount());
        // 查重在寫主表、引數、轉換之前：重複時什麼都不寫
        assertEquals(0, countRows("report_aj_data_set_param", "dup", false));
        assertEquals(0, countRows("report_aj_data_set_transform", "dup", false));
    }

    @Test
    public void testCreateDataSet_sampleResultKeepsOneRow() {
        // 準備引數：示例結果有 3 行
        AjDataSetSaveReqVO reqVO = sqlReq("case1", "select 1");
        reqVO.setSampleResult("[{\"a\":1,\"b\":null},{\"a\":2,\"b\":\"x\"},{\"a\":3}]");

        // 呼叫
        Long id = dataSetService.createDataSet(reqVO);

        // 斷言：只保留第一行，空值保留
        AjDataSetDO dataSet = dataSetMapper.selectById(id);
        assertEquals(1, JSON.parseArray(dataSet.getSampleResult()).size());
        assertEquals(1, JSON.parseArray(dataSet.getSampleResult()).getJSONObject(0).getIntValue("a"));
        assertTrue(dataSet.getSampleResult().contains("\"b\":null"), "保留空值：" + dataSet.getSampleResult());
    }

    @Test
    public void testCreateDataSet_sampleResultOneRowOrInvalidKeptAsIs() {
        // 呼叫，並斷言：只有一行的示例結果原樣儲存
        AjDataSetSaveReqVO one = sqlReq("case2", "select 1");
        one.setSampleResult("[{\"a\":1}]");
        assertEquals("[{\"a\":1}]", dataSetMapper.selectById(dataSetService.createDataSet(one)).getSampleResult());

        // 呼叫，並斷言：不是 JSON 的示例結果原樣儲存
        AjDataSetSaveReqVO invalid = sqlReq("case3", "select 1");
        invalid.setSampleResult("not json");
        assertEquals("not json", dataSetMapper.selectById(dataSetService.createDataSet(invalid)).getSampleResult());
    }

    @Test
    public void testSaveDataSet_sampleResultLongerThanText() {
        // 準備引數：第一行帶長中文文字，超過原 21845 個字元、text 的 65535 位元組；第二行儲存時丟棄
        String firstRow = "[{\"a\":\"" + StrUtil.repeat('中', 30000) + "\"}]";
        assertTrue(firstRow.length() > 21845 && firstRow.getBytes(StandardCharsets.UTF_8).length > 65535);
        AjDataSetSaveReqVO createReq = sqlReq("long_case", "select 1");
        createReq.setSampleResult(firstRow.substring(0, firstRow.length() - 1) + ",{\"a\":\"x\"}]");

        // 呼叫，並斷言：新增透過長度驗證，只保留第一行，原樣讀回
        ValidationUtils.validate(createReq);
        Long id = dataSetService.createDataSet(createReq);
        assertEquals(firstRow, dataSetService.getDataSetDetail(id).getSampleResult());

        // 呼叫，並斷言：修改為新上限的結果樣例，原樣讀回
        String maxSample = "[{\"a\":\"" + StrUtil.repeat('文', AjDataSetSaveReqVO.SAMPLE_RESULT_MAX_LENGTH - 10) + "\"}]";
        assertEquals(AjDataSetSaveReqVO.SAMPLE_RESULT_MAX_LENGTH, maxSample.length());
        AjDataSetSaveReqVO updateReq = sqlReq("long_case", "select 1");
        updateReq.setId(id).setVersion(dataSetMapper.selectById(id).getVersion()).setSampleResult(maxSample);
        ValidationUtils.validate(updateReq);
        dataSetService.updateDataSet(updateReq);
        assertEquals(maxSample, dataSetService.getDataSetDetail(id).getSampleResult());

        // 呼叫，並斷言：匯入定義同樣放行，匯出與匯入一致
        dataSetService.importDataSetDefinitionList(Arrays.asList(sqlDefinition("long_import").setSampleResult(firstRow)));
        assertEquals(firstRow, dataSetMapper.selectByCode("long_import").getSampleResult());
        assertEquals(firstRow, dataSetService.exportDataSetDefinitionList(Arrays.asList("long_import")).get(0).getSampleResult());

        // 呼叫，並斷言：超過新上限時按長度驗證攔下，匯入時整批不匯入
        updateReq.setSampleResult(maxSample + " ");
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(updateReq));
        AjDataSetDefinitionBO tooLong = sqlDefinition("too_long_case").setSampleResult(maxSample + " ");
        assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(tooLong)), AJ_DATA_SET_DEFINITION_INVALID);
        assertNull(dataSetMapper.selectByCode("too_long_case"));
    }

    @Test
    public void testCreateDataSet_transformOrderFollowsSubmission() {
        // 準備引數：三個轉換，前兩個帶亂序的排序號，第三個不帶
        AjDataSetSaveReqVO reqVO = sqlReq("order1", "select 1");
        AjDataSetSaveReqVO.Transform t1 = transform("dict", "{\"a\":{\"1\":\"x\"}}");
        t1.setSort(9);
        AjDataSetSaveReqVO.Transform t2 = transform("dict", "{\"b\":{\"1\":\"y\"}}");
        t2.setSort(3);
        AjDataSetSaveReqVO.Transform t3 = transform("dict", "{\"c\":{\"1\":\"z\"}}");
        reqVO.setTransforms(transforms(t1, t2, t3));

        // 呼叫
        dataSetService.createDataSet(reqVO);

        // 斷言：排序號按提交順序重排為 1、2、3
        List<AjDataSetTransformDO> list = dataSetTransformMapper.selectListBySetCode("order1");
        assertEquals(3, list.size());
        for (int i = 0; i < 3; i++) {
            assertEquals(i + 1, list.get(i).getSort());
        }
        assertTrue(list.get(0).getTransformScript().contains("\"a\""));
        assertTrue(list.get(2).getTransformScript().contains("\"c\""));
    }

    @Test
    public void testCreateDataSet_paramSortFollowsSubmissionAndRequiredDefaultsTrue() {
        // 準備引數：p1 排序 9；p2 不傳排序和必填；p3 排序 1、非必填
        AjDataSetSaveReqVO reqVO = sqlReq("psort1", "select 1");
        AjDataSetSaveReqVO.Param p1 = param("p1", "1", null).setSort(9);
        AjDataSetSaveReqVO.Param p2 = param("p2", "2", null).setSort(null).setRequired(null); // 前端不傳排序、必填
        AjDataSetSaveReqVO.Param p3 = param("p3", "3", null).setSort(1).setRequired(false);
        reqVO.setParams(params(p1, p2, p3));

        // 呼叫
        dataSetService.createDataSet(reqVO);

        // 斷言：引數順序和排序號按提交順序，必填為空按必填
        List<AjDataSetParamDO> list = dataSetParamMapper.selectListBySetCode("psort1");
        assertEquals(Arrays.asList("p1", "p2", "p3"), list.stream().map(AjDataSetParamDO::getName).collect(Collectors.toList()));
        assertEquals(Arrays.asList(1, 2, 3), list.stream().map(AjDataSetParamDO::getSort).collect(Collectors.toList()));
        assertEquals(java.util.Arrays.asList(true, true, false),
                list.stream().map(AjDataSetParamDO::getRequired).collect(Collectors.toList())); // 為空按必填
    }

    @Test
    public void testCreateDataSet_status() {
        // 準備引數：狀態為關閉
        AjDataSetSaveReqVO disabled = sqlReq("flag0", "select 1");
        disabled.setStatus(CommonStatusEnum.DISABLE.getStatus());
        // 呼叫，並斷言：狀態按提交值儲存
        assertEquals(CommonStatusEnum.DISABLE.getStatus(),
                dataSetMapper.selectById(dataSetService.createDataSet(disabled)).getStatus());
    }

    @Test
    public void testCreateAndUpdateDataSet_dataSourceReference() {
        // mock 方法：資料來源服務對 missing 丟擲資料來源不存在
        when(dataSourceService.getRequiredDataSourceByCode("missing")).thenThrow(exception(AJ_DATA_SOURCE_NOT_EXISTS));
        // 準備引數：引用不存在的資料來源
        AjDataSetSaveReqVO missing = sqlReq("ref1", "select 1");
        missing.setSourceCode("missing");

        // 呼叫，並斷言
        // SQL 資料集引用不存在（或已刪除）的資料來源：新增、修改都拒絕
        assertServiceException(() -> dataSetService.createDataSet(missing), AJ_DATA_SOURCE_NOT_EXISTS);
        assertEquals(0, dataSetMapper.selectCount());
        Long id = dataSetService.createDataSet(sqlReq("ref1", "select 1"));
        missing.setId(id).setVersion(0);
        assertServiceException(() -> dataSetService.updateDataSet(missing), AJ_DATA_SOURCE_NOT_EXISTS);
        assertEquals("ds1", dataSetMapper.selectById(id).getSourceCode());
        assertEquals(0, dataSetMapper.selectById(id).getVersion());

        // 呼叫，並斷言
        // HTTP 資料集不需要資料來源，不做驗證
        clearInvocations(dataSourceService);
        dataSetService.createDataSet(httpReq("ref2", "{\"apiUrl\":\"http://h/x\",\"method\":\"GET\"}"));
        verifyNoInteractions(dataSourceService);
    }

    @Test
    public void testCreateDataSet_invalidContent() {
        // 呼叫，並斷言異常
        // 資料集型別、轉換型別由 VO 的 @InEnum 驗證，見 testSaveReqVO_validation
        assertServiceExceptionCode(() -> dataSetService.createDataSet(httpReq("bad4", "not json")), AJ_DATA_SET_HTTP_CONFIG_INVALID);
        assertServiceExceptionCode(() -> dataSetService.createDataSet(httpReq("bad5", "{\"method\":\"GET\"}")), AJ_DATA_SET_HTTP_CONFIG_INVALID);
        assertEquals(0, dataSetMapper.selectCount());
    }

    @Test
    public void testCreateDataSet_contentCheckedAtRuntimeLikeAj() {
        // 呼叫：這些內容儲存時都不驗證
        // 同源：字典轉換配置、請求方式儲存時不驗證，執行時再報錯
        AjDataSetSaveReqVO badDict = sqlReq("bad3", "select 1");
        badDict.setTransforms(transforms(transform("dict", "not json")));
        dataSetService.createDataSet(badDict);
        AjDataSetSaveReqVO badDict2 = sqlReq("bad3b", "select 1");
        badDict2.setTransforms(transforms(transform("dict", "{\"a\":\"x\"}")));
        dataSetService.createDataSet(badDict2);
        dataSetService.createDataSet(httpReq("bad6", "{\"apiUrl\":\"http://h/x\",\"method\":\"TRACE\"}"));
        // 斷言：三個資料集都儲存成功
        assertEquals(3, dataSetMapper.selectCount());
    }

    @Test
    public void testSaveReqVO_validation() {
        // 準備引數：驗證器和一個合法的 SQL 資料集請求
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        AjDataSetSaveReqVO reqVO = sqlReq("v1", "select 1");
        // 呼叫，並斷言：合法請求驗證透過，再逐項改成非法值後驗證不透過
        assertTrue(validator.validate(reqVO).isEmpty());
        // 資料集型別
        reqVO.setType("excel");
        assertFalse(validator.validateProperty(reqVO, "type").isEmpty());
        // 狀態：必填，且必須是 CommonStatusEnum 的值
        reqVO.setType("sql").setStatus(null);
        assertFalse(validator.validateProperty(reqVO, "status").isEmpty());
        reqVO.setStatus(9);
        assertFalse(validator.validateProperty(reqVO, "status").isEmpty());
        reqVO.setStatus(CommonStatusEnum.DISABLE.getStatus());
        assertTrue(validator.validate(reqVO).isEmpty());
        // 轉換型別：級聯驗證
        reqVO.setTransforms(transforms(transform("python", "x")));
        assertFalse(validator.validate(reqVO).isEmpty());
        // 引數、轉換裡的空元素：驗證不透過（不會進到 Service 裡空指標）
        reqVO.setTransforms(transforms(transform("dict", "{}"), null));
        assertFalse(validator.validate(reqVO).isEmpty());
        reqVO.setTransforms(null).setParams(params(param("p1", "1", null), null));
        assertFalse(validator.validate(reqVO).isEmpty());
        reqVO.setParams(params(param("p1", "1", null)));
        assertTrue(validator.validate(reqVO).isEmpty());

        // 呼叫，並斷言：測試請求 AjDataSetTestReqVO 的驗證
        // 測試請求的資料集型別
        AjDataSetTestReqVO testReqVO = new AjDataSetTestReqVO().setType("excel");
        assertFalse(validator.validateProperty(testReqVO, "type").isEmpty());
        testReqVO.setType("http");
        assertTrue(validator.validateProperty(testReqVO, "type").isEmpty());
        // 測試請求裡的空元素
        testReqVO.setParams(params((AjDataSetSaveReqVO.Param) null));
        assertFalse(validator.validate(testReqVO).isEmpty());
        testReqVO.setParams(null).setTransforms(transforms((AjDataSetSaveReqVO.Transform) null));
        assertFalse(validator.validate(testReqVO).isEmpty());
    }

    @Test
    public void testCreateDataSet_httpType() {
        // 呼叫，並斷言：HTTP 型別資料集儲存成功
        Long id = dataSetService.createDataSet(httpReq("http1", "{\"apiUrl\":\"http://h/x\",\"method\":\"GET\",\"header\":\"{}\",\"body\":\"\"}"));
        assertEquals("http", dataSetMapper.selectById(id).getType());
    }

    // ========== 修改 ==========

    @Test
    public void testUpdateDataSet_success_replacesParamsAndTransforms() {
        // mock 資料：先建立帶 3 個引數、2 個轉換的資料集
        AjDataSetSaveReqVO createReq = sqlReq("upd1", "select 1");
        createReq.setParams(params(param("a", "1", null), param("b", "2", null), param("c", "3", null)));
        createReq.setTransforms(transforms(transform("dict", "{\"x\":{\"1\":\"y\"}}"),
                transform("dict", "{\"z\":{\"1\":\"w\"}}")));
        Long id = dataSetService.createDataSet(createReq);
        AjDataSetDO old = dataSetMapper.selectById(id);

        // 準備引數：換成 1 個引數、1 個轉換，描述置空、狀態關閉
        AjDataSetSaveReqVO updateReq = sqlReq("upd1", "select 2");
        updateReq.setId(id).setVersion(old.getVersion()).setName("新名稱").setDescription(null)
                .setStatus(CommonStatusEnum.DISABLE.getStatus());
        updateReq.setParams(params(param("d", "4", null)));
        updateReq.setTransforms(transforms(transform("dict", "{\"q\":{\"1\":\"r\"}}")));
        // 呼叫
        dataSetService.updateDataSet(updateReq);

        // 斷言：主表欄位更新、版本號加 1
        AjDataSetDO updated = dataSetMapper.selectById(id);
        assertEquals("新名稱", updated.getName());
        assertEquals("select 2", updated.getQuery());
        assertNull(updated.getDescription()); // 清空的描述寫入庫裡（updateForSave 顯式寫 null）
        assertEquals(CommonStatusEnum.DISABLE.getStatus(), updated.getStatus());
        assertEquals(old.getVersion() + 1, updated.getVersion());
        // 提交的引數、轉換都沒有編號：庫裡舊的邏輯刪除，提交的按新增插入；查詢只返回新提交的
        List<AjDataSetParamDO> params = dataSetParamMapper.selectListBySetCode("upd1");
        assertEquals(1, params.size());
        assertEquals("d", params.get(0).getName());
        assertEquals(1, dataSetParamMapper.selectCount());
        List<AjDataSetTransformDO> transforms = dataSetTransformMapper.selectListBySetCode("upd1");
        assertEquals(1, transforms.size());
        assertEquals(1, transforms.get(0).getSort());
        assertEquals(1, dataSetTransformMapper.selectCount());
        // 舊明細仍在庫裡，標記為已刪除；不依賴唯一索引，同名引數可以再次插入
        assertEquals(3, countRows("report_aj_data_set_param", "upd1", true));
        assertEquals(1, countRows("report_aj_data_set_param", "upd1", false));
        assertEquals(2, countRows("report_aj_data_set_transform", "upd1", true));
        // 再次呼叫，並斷言：同名引數可以再次插入
        AjDataSetSaveReqVO again = sqlReq("upd1", "select 2");
        again.setId(id).setVersion(updated.getVersion()).setStatus(CommonStatusEnum.ENABLE.getStatus());
        again.setParams(params(param("d", "5", null)));
        dataSetService.updateDataSet(again);
        assertEquals("5", dataSetParamMapper.selectListBySetCode("upd1").get(0).getSampleValue());
        assertEquals(4, countRows("report_aj_data_set_param", "upd1", true));
        // 狀態按提交的值儲存
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), dataSetMapper.selectById(id).getStatus());
    }

    @Test
    public void testUpdateDataSet_diffById() {
        // 準備：三個引數、兩個轉換；另一個資料集的一個引數
        AjDataSetSaveReqVO createReq = sqlReq("diff1", "select 1");
        createReq.setParams(params(param("a", "1", RULE), param("b", "2", null), param("c", "3", null)));
        createReq.setTransforms(transforms(transform("dict", "{\"x\":{}}"), transform("js", JS_SCRIPT)));
        Long id = create(createReq);
        AjDataSetSaveReqVO otherReq = sqlReq("diff2", "select 1");
        otherReq.setParams(params(param("o", "1", null)));
        dataSetService.createDataSet(otherReq);
        Long otherParamId = dataSetParamMapper.selectListBySetCode("diff2").get(0).getId();
        // 詳情返回引數、轉換的編號，前端儲存時帶回
        AjDataSetRespVO detail = dataSetService.getDataSetDetail(id);
        Long idA = detail.getParams().get(0).getId();
        Long idC = detail.getParams().get(2).getId();
        Long dictId = detail.getTransforms().get(0).getId();
        Long jsId = detail.getTransforms().get(1).getId();
        assertNotNull(idA);
        assertNotNull(dictId);

        // 呼叫：c 排到最前；a 改示例值並清空驗證規則；b 刪除；新增 d；e 帶的是別的資料集的編號。轉換調換順序、改 dict 內容
        AjDataSetSaveReqVO updateReq = sqlReq("diff1", "select 1");
        updateReq.setId(id).setVersion(0);
        updateReq.setParams(params(param("c", "3", null).setId(idC), param("a", "9", null).setId(idA),
                param("d", "4", null), param("e", "5", null).setId(otherParamId)));
        updateReq.setTransforms(transforms(transform("js", JS_SCRIPT).setId(jsId),
                transform("dict", "{\"y\":{}}").setId(dictId)));
        dataSetService.updateDataSet(updateReq);

        // 斷言：引數按編號修改，編號不變；排序按提交順序
        List<AjDataSetParamDO> paramList = dataSetParamMapper.selectListBySetCode("diff1");
        assertEquals(Arrays.asList("c", "a", "d", "e"), paramList.stream().map(AjDataSetParamDO::getName).collect(Collectors.toList()));
        assertEquals(Arrays.asList(1, 2, 3, 4), paramList.stream().map(AjDataSetParamDO::getSort).collect(Collectors.toList()));
        assertEquals(idC, paramList.get(0).getId());
        assertEquals(idA, paramList.get(1).getId());
        assertEquals("9", paramList.get(1).getSampleValue());
        assertNull(paramList.get(1).getValidationScript()); // 清空的驗證規則不能留在庫裡（DO 欄位 FieldStrategy.ALWAYS）
        assertNotEquals(otherParamId, paramList.get(3).getId()); // 別的資料集的編號不採用，按新增插入
        assertEquals("o", dataSetParamMapper.selectById(otherParamId).getName()); // 別的資料集的引數沒被改動
        assertEquals("diff2", dataSetParamMapper.selectById(otherParamId).getSetCode());
        assertEquals(1, countRows("report_aj_data_set_param", "diff1", true)); // 只有 b 邏輯刪除
        // 斷言：轉換按編號修改，順序號跟隨提交順序
        List<AjDataSetTransformDO> transformList = dataSetTransformMapper.selectListBySetCode("diff1");
        assertEquals(jsId, transformList.get(0).getId());
        assertEquals(1, transformList.get(0).getSort());
        assertEquals(dictId, transformList.get(1).getId());
        assertEquals("{\"y\":{}}", transformList.get(1).getTransformScript());
        assertEquals(0, countRows("report_aj_data_set_transform", "diff1", true));
    }

    @Test
    public void testUpdateDataSet_duplicateChildIdRejected() {
        // 準備：引數 p1（帶驗證規則）、p2；轉換 js、dict、javaBean
        Long id = create(scriptReq("dup1"));
        AjDataSetRespVO detail = dataSetService.getDataSetDetail(id);
        Long p1Id = detail.getParams().get(0).getId();
        Long jsId = detail.getTransforms().get(0).getId();
        Long dictId = detail.getTransforms().get(1).getId();
        Long groovyId = detail.getTransforms().get(2).getId();

        // 呼叫：無指令碼許可權，引數編號重複。指令碼特徵和庫裡一致（p1 的規則還在），但第二條會按 p1 的編號覆蓋、清掉規則
        grantScriptPermission(false);
        AjDataSetSaveReqVO paramReq = scriptReq("dup1");
        paramReq.setId(id).setVersion(0);
        paramReq.setParams(params(param("p1", "1", RULE).setId(p1Id), param("p2", "2", null).setId(p1Id)));
        assertServiceExceptionCode(() -> dataSetService.updateDataSet(paramReq), AJ_DATA_SET_CHILD_ID_DUPLICATE);
        // 呼叫：有指令碼許可權也拒絕，轉換編號重複
        grantScriptPermission(true);
        AjDataSetSaveReqVO transformReq = scriptReq("dup1");
        transformReq.setId(id).setVersion(0);
        transformReq.setTransforms(transforms(transform("js", JS_SCRIPT).setId(jsId),
                transform("dict", "{}").setId(jsId), transform("javaBean", GROOVY_SCRIPT).setId(groovyId)));
        assertServiceExceptionCode(() -> dataSetService.updateDataSet(transformReq), AJ_DATA_SET_CHILD_ID_DUPLICATE);

        // 斷言：主表、引數、轉換都沒動
        assertEquals(0, dataSetMapper.selectById(id).getVersion());
        List<AjDataSetParamDO> paramList = dataSetParamMapper.selectListBySetCode("dup1");
        assertEquals(Arrays.asList("p1", "p2"), paramList.stream().map(AjDataSetParamDO::getName).collect(Collectors.toList()));
        assertEquals(RULE, paramList.get(0).getValidationScript());
        List<AjDataSetTransformDO> transformList = dataSetTransformMapper.selectListBySetCode("dup1");
        assertEquals(Arrays.asList(jsId, dictId, groovyId), transformList.stream().map(AjDataSetTransformDO::getId).collect(Collectors.toList()));
        assertEquals(JS_SCRIPT, transformList.get(0).getTransformScript());
        assertEquals(0, countRows("report_aj_data_set_param", "dup1", true));
        assertEquals(0, countRows("report_aj_data_set_transform", "dup1", true));

        // 呼叫，並斷言
        // 新增項編號為空，多條為空不算重複
        AjDataSetSaveReqVO okReq = scriptReq("dup1");
        okReq.setId(id).setVersion(0);
        okReq.setParams(params(param("p1", "1", RULE).setId(p1Id), param("n1", "1", null), param("n2", "2", null)));
        dataSetService.updateDataSet(okReq);
        assertEquals(3, dataSetParamMapper.selectListBySetCode("dup1").size());
    }

    @Test
    public void testUpdateDataSet_clearsOptionalFields() {
        // 準備：主表、引數、轉換的可選欄位都有值，含驗證規則、JS 轉換指令碼
        AjDataSetSaveReqVO createReq = sqlReq("clr1", "select 1").setSampleResult("[{\"a\":1}]");
        createReq.setParams(params(param("p", "1", RULE)));
        createReq.setTransforms(transforms(transform("js", JS_SCRIPT)));
        Long id = create(createReq);
        AjDataSetRespVO detail = dataSetService.getDataSetDetail(id);
        Long paramId = detail.getParams().get(0).getId();
        Long transformId = detail.getTransforms().get(0).getId();

        // 呼叫：有指令碼許可權，可選欄位都清空（null），引數、轉換按編號修改
        AjDataSetSaveReqVO clearReq = sqlReq("clr1", "select 1").setDescription(null).setSampleResult(null);
        clearReq.setId(id).setVersion(0);
        clearReq.setParams(params(new AjDataSetSaveReqVO.Param().setId(paramId).setName("p")));
        clearReq.setTransforms(transforms(transform("js", null).setId(transformId)));
        dataSetService.updateDataSet(clearReq);

        // 斷言：清空的值都寫入庫裡，舊值、舊指令碼不會留下（主表靠 updateForSave 顯式寫 null，引數、轉換靠 DO 欄位的 FieldStrategy.ALWAYS）
        AjDataSetDO dataSet = dataSetMapper.selectById(id);
        assertNull(dataSet.getDescription());
        assertNull(dataSet.getSampleResult());
        AjDataSetParamDO param = dataSetParamMapper.selectListBySetCode("clr1").get(0);
        assertEquals(paramId, param.getId());
        assertNull(param.getDescription());
        assertNull(param.getType());
        assertNull(param.getSampleValue());
        assertNull(param.getValidationScript());
        AjDataSetTransformDO transform = dataSetTransformMapper.selectListBySetCode("clr1").get(0);
        assertEquals(transformId, transform.getId());
        assertNull(transform.getTransformScript());

        // 呼叫，並斷言：無指令碼許可權時的修改
        // 無指令碼許可權：庫裡為 null、提交空串，算沒有改指令碼，可以修改其它欄位
        grantScriptPermission(false);
        AjDataSetSaveReqVO emptyReq = sqlReq("clr1", "select 2");
        emptyReq.setId(id).setVersion(1);
        emptyReq.setParams(params(param("p", "1", "").setId(paramId)));
        emptyReq.setTransforms(transforms(transform("js", "").setId(transformId)));
        dataSetService.updateDataSet(emptyReq);
        assertEquals("select 2", dataSetMapper.selectById(id).getQuery());
        // 但不能借修改把指令碼寫回去
        AjDataSetSaveReqVO scriptBack = sqlReq("clr1", "select 3");
        scriptBack.setId(id).setVersion(2);
        scriptBack.setParams(params(param("p", "1", RULE).setId(paramId)));
        assertServiceException(() -> dataSetService.updateDataSet(scriptBack), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        AjDataSetSaveReqVO transformBack = sqlReq("clr1", "select 3");
        transformBack.setId(id).setVersion(2);
        transformBack.setTransforms(transforms(transform("js", JS_SCRIPT).setId(transformId)));
        assertServiceException(() -> dataSetService.updateDataSet(transformBack), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        assertEquals("", dataSetTransformMapper.selectById(transformId).getTransformScript()); // 仍是上一次提交的空串，指令碼沒寫回
    }

    @Test
    public void testUpdateDataSet_clearsParamsWhenListEmpty() {
        // mock 資料：帶 1 個引數、1 個轉換的資料集
        AjDataSetSaveReqVO createReq = sqlReq("upd2", "select 1");
        createReq.setParams(params(param("a", "1", null)));
        createReq.setTransforms(transforms(transform("dict", "{}")));
        Long id = dataSetService.createDataSet(createReq);

        // 準備引數：修改請求不帶引數、轉換
        AjDataSetSaveReqVO updateReq = sqlReq("upd2", "select 1");
        updateReq.setId(id).setVersion(0);
        // 呼叫
        dataSetService.updateDataSet(updateReq);

        // 斷言：引數、轉換都被清空
        assertEquals(0, dataSetParamMapper.selectCount());
        assertEquals(0, dataSetTransformMapper.selectCount());
    }

    @Test
    public void testUpdateDataSet_optimisticLock() {
        // mock 資料：建立後修改一次，版本號 0 -> 1
        Long id = dataSetService.createDataSet(sqlReq("lock1", "select 1"));
        AjDataSetSaveReqVO first = sqlReq("lock1", "select 2");
        first.setId(id).setVersion(0);
        dataSetService.updateDataSet(first); // version 0 -> 1

        // 呼叫，並斷言異常
        // 仍拿著舊版本號的提交：衝突，且不動引數、轉換
        AjDataSetSaveReqVO stale = sqlReq("lock1", "select 3");
        stale.setId(id).setVersion(0);
        stale.setParams(params(param("a", "1", null)));
        assertServiceException(() -> dataSetService.updateDataSet(stale), AJ_DATA_VERSION_CONFLICT);

        // 斷言：主表、引數都沒被改動
        assertEquals("select 2", dataSetMapper.selectById(id).getQuery());
        assertEquals(1, dataSetMapper.selectById(id).getVersion());
        assertEquals(0, dataSetParamMapper.selectCount());
        assertEquals(0, countRows("report_aj_data_set_param", "lock1", false));
    }

    @Test
    public void testUpdateDataSet_versionRequired() {
        // mock 資料：建立資料集
        Long id = dataSetService.createDataSet(sqlReq("ver1", "select 1"));
        // 準備引數：版本號為空
        AjDataSetSaveReqVO reqVO = sqlReq("ver1", "select 2");
        reqVO.setId(id).setVersion(null);

        // 呼叫，並斷言異常
        assertServiceException(() -> dataSetService.updateDataSet(reqVO), AJ_DATA_SET_VERSION_REQUIRED);
    }

    @Test
    public void testUpdateDataSet_codeImmutable() {
        // mock 資料：建立資料集 imm1
        Long id = dataSetService.createDataSet(sqlReq("imm1", "select 1"));
        // 準備引數：編碼改成 imm2
        AjDataSetSaveReqVO reqVO = sqlReq("imm2", "select 1");
        reqVO.setId(id).setVersion(0);

        // 呼叫，並斷言異常：編碼不可修改，庫裡編碼不變
        assertServiceException(() -> dataSetService.updateDataSet(reqVO), AJ_DATA_SET_IMMUTABLE);
        assertEquals("imm1", dataSetMapper.selectById(id).getCode());
    }

    @Test
    public void testUpdateDataSet_notExists() {
        // 準備引數：編號不存在的修改請求
        AjDataSetSaveReqVO reqVO = sqlReq("none", "select 1");
        reqVO.setId(9999L).setVersion(1);
        // 呼叫，並斷言異常：編號不存在、編號為空都報資料集不存在
        assertServiceException(() -> dataSetService.updateDataSet(reqVO), AJ_DATA_SET_NOT_EXISTS);
        reqVO.setId(null);
        assertServiceException(() -> dataSetService.updateDataSet(reqVO), AJ_DATA_SET_NOT_EXISTS);
    }


    // ========== 刪除 ==========

    @Test
    public void testDeleteDataSet_cascade() {
        // mock 資料：另一個資料集 keep（1 個引數）和待刪除的 del1（2 個引數、1 個轉換）
        AjDataSetSaveReqVO keep = sqlReq("keep", "select 1");
        keep.setParams(params(param("k", "1", null)));
        dataSetService.createDataSet(keep);
        AjDataSetSaveReqVO reqVO = sqlReq("del1", "select 1");
        reqVO.setParams(params(param("a", "1", null), param("b", "2", null)));
        reqVO.setTransforms(transforms(transform("dict", "{}")));
        Long id = dataSetService.createDataSet(reqVO);

        // 呼叫
        dataSetService.deleteDataSet(id);

        // 斷言
        // 邏輯刪除：主表、引數、轉換都查不到，行仍在庫裡
        assertNull(dataSetMapper.selectById(id));
        assertNull(dataSetService.getDataSetDetail(id));
        assertNull(dataSetService.getDataSetByCode("del1"));
        assertServiceException(() -> dataSetService.getDataSetDataPage("del1", null), AJ_DATA_SET_NOT_EXISTS);
        assertTrue(dataSetParamMapper.selectListBySetCode("del1").isEmpty());
        assertTrue(dataSetTransformMapper.selectListBySetCode("del1").isEmpty());
        assertEquals(1, countRows("report_aj_data_set", "del1", true));
        assertEquals(2, countRows("report_aj_data_set_param", "del1", true));
        assertEquals(1, countRows("report_aj_data_set_transform", "del1", true));
        // 別的資料集不受影響
        assertEquals(1, dataSetMapper.selectCount());
        assertEquals(1, dataSetParamMapper.selectCount());
        // 呼叫，並斷言異常
        // 已刪除的不能再刪除、修改
        assertServiceException(() -> dataSetService.deleteDataSet(id), AJ_DATA_SET_NOT_EXISTS);
        AjDataSetSaveReqVO updateReq = sqlReq("del1", "select 1");
        updateReq.setId(id).setVersion(0);
        assertServiceException(() -> dataSetService.updateDataSet(updateReq), AJ_DATA_SET_NOT_EXISTS);

        // 呼叫，並斷言：同編碼重新建立
        // 同編碼可以重新建立，且不會帶出舊的引數、轉換
        AjDataSetSaveReqVO recreate = sqlReq("del1", "select 2");
        recreate.setParams(params(param("n", "1", null)));
        Long newId = dataSetService.createDataSet(recreate);
        assertNotEquals(id, newId);
        assertEquals(newId, dataSetMapper.selectByCode("del1").getId());
        assertEquals(1, dataSetParamMapper.selectListBySetCode("del1").size());
        assertEquals("n", dataSetParamMapper.selectListBySetCode("del1").get(0).getName());
        assertTrue(dataSetTransformMapper.selectListBySetCode("del1").isEmpty());
    }

    @Test
    public void testDeleteDataSet_notExists() {
        // 呼叫，並斷言異常
        assertServiceException(() -> dataSetService.deleteDataSet(9999L), AJ_DATA_SET_NOT_EXISTS);
    }

    @Test
    public void testDeleteDataSetList() {
        // mock 資料：三個資料集，第一個帶引數
        AjDataSetSaveReqVO a = sqlReq("la", "select 1");
        a.setParams(params(param("a", "1", null)));
        Long id1 = dataSetService.createDataSet(a);
        Long id2 = dataSetService.createDataSet(sqlReq("lb", "select 1"));
        Long id3 = dataSetService.createDataSet(sqlReq("lc", "select 1"));

        // 呼叫：刪除前兩個
        dataSetService.deleteDataSetList(Arrays.asList(id1, id2));

        // 斷言：前兩個及其引數被刪除，第三個保留
        assertNull(dataSetMapper.selectById(id1));
        assertNull(dataSetMapper.selectById(id2));
        assertNotNull(dataSetMapper.selectById(id3));
        assertEquals(0, dataSetParamMapper.selectCount());
        // 呼叫，並斷言
        dataSetService.deleteDataSetList(null); // 空列表不報錯
        dataSetService.deleteDataSetList(new ArrayList<>());
    }

    // ========== 複製 ==========

    @Test
    public void testCopyDataSet_copiesParamsAndTransformsAndResetsVersion() {
        // mock 資料：源資料集 src（2 個引數、2 個轉換、示例結果）
        AjDataSetSaveReqVO reqVO = sqlReq("src", "select * from t where a = ${a}");
        reqVO.setParams(params(param("a", "1", null), param("b", "2", null)));
        reqVO.setTransforms(transforms(transform("dict", "{\"x\":{\"1\":\"y\"}}"),
                transform("dict", "{\"z\":{\"1\":\"w\"}}")));
        reqVO.setSampleResult("[{\"x\":1}]");
        Long id = dataSetService.createDataSet(reqVO);
        // 把源資料集的版本號推到 2
        for (int i = 0; i < 2; i++) {
            AjDataSetSaveReqVO update = sqlReq("src", "select * from t where a = ${a}");
            update.setId(id).setVersion(i).setParams(reqVO.getParams())
                    .setTransforms(reqVO.getTransforms()).setSampleResult("[{\"x\":1}]");
            dataSetService.updateDataSet(update);
        }
        assertEquals(2, dataSetMapper.selectById(id).getVersion());

        // 準備引數：複製請求只給新編碼和新名稱
        AjDataSetCopyReqVO copyReq = new AjDataSetCopyReqVO();
        copyReq.setId(id).setCode("src_copy").setName("副本");
        // 呼叫
        Long copyId = dataSetService.copyDataSet(copyReq);

        // 斷言：主表欄位複製，版本號從 0 開始，源資料集不變
        AjDataSetDO copy = dataSetMapper.selectById(copyId);
        assertEquals("src_copy", copy.getCode());
        assertEquals("副本", copy.getName());
        assertEquals("select * from t where a = ${a}", copy.getQuery());
        assertEquals("ds1", copy.getSourceCode());
        assertEquals("[{\"x\":1}]", copy.getSampleResult());
        assertEquals(0, copy.getVersion());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), copy.getStatus());
        assertEquals(2, dataSetMapper.selectById(id).getVersion()); // 源不變
        List<AjDataSetParamDO> params = dataSetParamMapper.selectListBySetCode("src_copy");
        assertEquals(2, params.size());
        assertEquals("a", params.get(0).getName());
        assertEquals("1", params.get(0).getSampleValue());
        List<AjDataSetTransformDO> transforms = dataSetTransformMapper.selectListBySetCode("src_copy");
        assertEquals(2, transforms.size());
        assertEquals(1, transforms.get(0).getSort());
        assertEquals(2, transforms.get(1).getSort());
        // 源的引數、轉換仍在
        assertEquals(2, dataSetParamMapper.selectListBySetCode("src").size());
        assertEquals(2, dataSetTransformMapper.selectListBySetCode("src").size());
    }

    @Test
    public void testCopyDataSet_codeDuplicateAndNotExists() {
        // mock 資料：c1、c2 兩個資料集
        Long id = dataSetService.createDataSet(sqlReq("c1", "select 1"));
        dataSetService.createDataSet(sqlReq("c2", "select 1"));
        // 呼叫，並斷言異常：編碼重複，以及源資料集不存在
        AjDataSetCopyReqVO dup = new AjDataSetCopyReqVO();
        dup.setId(id).setCode("c2").setName("x");
        assertServiceException(() -> dataSetService.copyDataSet(dup), AJ_DATA_SET_CODE_DUPLICATE);
        AjDataSetCopyReqVO missing = new AjDataSetCopyReqVO();
        missing.setId(9999L).setCode("c3").setName("x");
        assertServiceException(() -> dataSetService.copyDataSet(missing), AJ_DATA_SET_NOT_EXISTS);
        // 呼叫，並斷言
        // 複製成已刪除資料集的編碼：允許
        dataSetService.deleteDataSet(dataSetMapper.selectByCode("c2").getId());
        dup.setCode("c2");
        assertNotNull(dataSetService.copyDataSet(dup));
        assertEquals(2, dataSetMapper.selectCount());
    }

    // ========== 查詢 ==========

    @Test
    public void testGetDataSetDetail() {
        // mock 資料：帶示例結果、引數（含驗證規則）、轉換的資料集，並授予指令碼許可權
        AjDataSetSaveReqVO reqVO = sqlReq("detail1", "select 1");
        reqVO.setSampleResult("[{\"id\":1,\"name\":\"a\"}]");
        reqVO.setParams(params(param("p1", "x", "function verification(v){return true}")));
        reqVO.setTransforms(transforms(transform("dict", "{\"id\":{\"1\":\"一\"}}")));
        grantScriptPermission(true);
        Long id = dataSetService.createDataSet(reqVO);

        // 呼叫
        AjDataSetRespVO respVO = dataSetService.getDataSetDetail(id);

        // 斷言：詳情欄位、引數、轉換；編號不存在或為空返回 null
        assertEquals("detail1", respVO.getCode());
        assertEquals(0, respVO.getVersion());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), respVO.getStatus());
        assertEquals(1, respVO.getParams().size());
        assertEquals("p1", respVO.getParams().get(0).getName());
        assertEquals("function verification(v){return true}", respVO.getParams().get(0).getValidationScript());
        assertEquals(1, respVO.getTransforms().size());
        assertEquals("dict", respVO.getTransforms().get(0).getType());
        assertNull(dataSetService.getDataSetDetail(9999L));
        assertNull(dataSetService.getDataSetDetail(null));
    }

    @Test
    public void testGetDataSetPage() {
        // mock 資料：兩個 SQL 資料集 order_*、一個 HTTP 資料集 user_c
        dataSetService.createDataSet(sqlReq("order_a", "select 1"));
        dataSetService.createDataSet(sqlReq("order_b", "select 1"));
        AjDataSetSaveReqVO http = httpReq("user_c", "{\"apiUrl\":\"http://h/x\",\"method\":\"GET\"}");
        dataSetService.createDataSet(http);

        // 呼叫，並斷言：按編碼模糊查詢
        AjDataSetPageReqVO reqVO = new AjDataSetPageReqVO();
        reqVO.setCode("order");
        PageResult<AjDataSetDO> page = dataSetService.getDataSetPage(reqVO);
        assertEquals(2, page.getTotal());

        // 呼叫，並斷言：按名稱、型別查詢
        reqVO = new AjDataSetPageReqVO();
        reqVO.setName("user_c");
        reqVO.setType("http");
        assertEquals(1, dataSetService.getDataSetPage(reqVO).getTotal());

        // 呼叫，並斷言：按資料來源查詢，再疊加型別過濾
        reqVO = new AjDataSetPageReqVO();
        reqVO.setSourceCode("ds1");
        assertEquals(2, dataSetService.getDataSetPage(reqVO).getTotal());
        reqVO.setType("http");
        assertEquals(0, dataSetService.getDataSetPage(reqVO).getTotal());
    }

    @Test
    public void testGetDataSetListByStatus() {
        // mock 資料：一個啟用、一個關閉的資料集
        dataSetService.createDataSet(sqlReq("en1", "select 1"));
        AjDataSetSaveReqVO disabled = sqlReq("en2", "select 1");
        disabled.setStatus(CommonStatusEnum.DISABLE.getStatus());
        dataSetService.createDataSet(disabled);

        // 呼叫
        List<AjDataSetDO> list = dataSetService.getDataSetListByStatus(CommonStatusEnum.ENABLE.getStatus());

        // 斷言：只返回啟用的
        assertEquals(1, list.size());
        assertEquals("en1", list.get(0).getCode());
    }

    @Test
    public void testGetDataSetByCode_minimalDisclosure() {
        // mock 資料：帶查詢語句、示例結果、引數驗證規則、JS 轉換的資料集
        AjDataSetSaveReqVO reqVO = sqlReq("min1", "select secret from t");
        reqVO.setSampleResult("[{\"a\":1,\"b\":2}]");
        reqVO.setParams(params(param("p1", "x", "function verification(v){return true}")));
        reqVO.setTransforms(transforms(transform("js", "function dataTransform(d){return d}")));
        grantScriptPermission(true);
        dataSetService.createDataSet(reqVO);

        // 呼叫
        AjDataSetCodeRespVO respVO = dataSetService.getDataSetByCode("min1");

        // 斷言：只披露編碼、名稱、描述、型別、示例欄位和查詢引數
        assertEquals("min1", respVO.getCode());
        assertEquals("min1 名稱", respVO.getName());
        assertEquals("min1 描述", respVO.getDescription());
        assertEquals("sql", respVO.getType());
        assertEquals(new java.util.HashSet<>(Arrays.asList("a", "b")), respVO.getSampleFields());
        assertEquals(1, respVO.getDataSetParams().size());
        AjDataSetCodeRespVO.Param param = respVO.getDataSetParams().get(0);
        assertEquals("p1", param.getName());
        assertEquals("p1 描述", param.getDescription());
        assertEquals("string", param.getType());
        assertEquals("x", param.getSampleValue());
        assertTrue(param.getRequired());
        // 序列化後不含 query、sourceCode、指令碼、sampleResult
        String json = JSON.toJSONString(respVO);
        for (String forbidden : new String[]{"query", "sourceCode", "select secret", "validationScript", "function",
                "sampleResult", "transform", "ds1"}) {
            assertFalse(json.contains(forbidden), "不應披露 " + forbidden + "：" + json);
        }
        // 鍵名：樣例欄位 sampleFields、查詢引數 dataSetParams，不再用 setParamList、dataSetParamDtoList
        JSONObject jsonObject = JSON.parseObject(json);
        assertTrue(jsonObject.containsKey("sampleFields"), json);
        assertTrue(jsonObject.containsKey("dataSetParams"), json);
        assertFalse(json.contains("setParamList") || json.contains("dataSetParamDtoList"), json);
        // 斷言：編碼不存在或為空返回 null
        assertNull(dataSetService.getDataSetByCode("none"));
        assertNull(dataSetService.getDataSetByCode(null));
    }

    @Test
    public void testGetDataSetByCode_lenientSampleResult() {
        // mock 資料：示例結果是鍵不帶引號、單引號的寬鬆 JSON（AJ-Report 匯入、此前儲存的寫法），按原文儲存
        AjDataSetSaveReqVO reqVO = sqlReq("lenient1", "select 1");
        reqVO.setSampleResult("[{a:1,b:'x'}]");
        dataSetService.createDataSet(reqVO);

        // 呼叫
        AjDataSetCodeRespVO respVO = dataSetService.getDataSetByCode("lenient1");

        // 斷言：同遷移前 fastjson 1.x API 的寬鬆解析，示例欄位照常取得
        assertEquals(new java.util.HashSet<>(Arrays.asList("a", "b")), respVO.getSampleFields());
    }

    // ========== 指令碼授權 ==========

    private static final String JS_SCRIPT = "function dataTransform(data){return data}";
    private static final String GROOVY_SCRIPT = "class A implements cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjGroovyHandler"
            + " { List transform(List d){d} }";
    private static final String RULE = "function verification(v){return true}";
    private static final String RULE_2 = "function verification(v){return 'id'}";

    private AjDataSetSaveReqVO scriptReq(String code) {
        AjDataSetSaveReqVO reqVO = sqlReq(code, "select 1");
        reqVO.setParams(params(param("p1", "1", RULE), param("p2", "2", null)));
        reqVO.setTransforms(transforms(transform("js", JS_SCRIPT), transform("dict", "{}"),
                transform("javaBean", GROOVY_SCRIPT)));
        return reqVO;
    }

    @Test
    public void testScriptAuth_create() {
        // 呼叫，並斷言異常
        // 無指令碼許可權：含 JS 轉換、Groovy 轉換、引數驗證規則的任一種都拒絕
        grantScriptPermission(false);
        assertServiceException(() -> dataSetService.createDataSet(scriptReq("s1")), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        AjDataSetSaveReqVO onlyJs = sqlReq("s2", "select 1");
        onlyJs.setTransforms(transforms(transform("js", JS_SCRIPT)));
        assertServiceException(() -> dataSetService.createDataSet(onlyJs), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        AjDataSetSaveReqVO onlyGroovy = sqlReq("s3", "select 1");
        onlyGroovy.setTransforms(transforms(transform("javaBean", GROOVY_SCRIPT)));
        assertServiceException(() -> dataSetService.createDataSet(onlyGroovy), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        AjDataSetSaveReqVO onlyRule = sqlReq("s4", "select 1");
        onlyRule.setParams(params(param("p1", "1", RULE)));
        assertServiceException(() -> dataSetService.createDataSet(onlyRule), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        assertEquals(0, dataSetMapper.selectCount());

        // 呼叫，並斷言
        // 無指令碼許可權：不含指令碼的（空指令碼的 js 轉換、dict、空白驗證規則）放行
        AjDataSetSaveReqVO noScript = sqlReq("s5", "select 1");
        noScript.setParams(params(param("p1", "1", "  "), param("p2", "2", "")));
        noScript.setTransforms(transforms(transform("js", ""), transform("javaBean", null),
                transform("dict", "{\"a\":{\"1\":\"x\"}}")));
        assertNotNull(dataSetService.createDataSet(noScript));

        // 呼叫，並斷言
        // 有指令碼許可權：放行
        grantScriptPermission(true);
        assertNotNull(dataSetService.createDataSet(scriptReq("s6")));
        assertEquals(2, dataSetMapper.selectCount());
    }

    @Test
    public void testScriptAuth_update_withoutPermission_unchangedScriptsAllowed() {
        // mock 資料：建立帶指令碼的資料集 u1
        Long id = create(scriptReq("u1"));
        // mock 方法：取消指令碼許可權
        grantScriptPermission(false);

        // 呼叫
        // 指令碼一字不改，只改別的欄位：放行（引數順序不同也算沒變）
        AjDataSetSaveReqVO reqVO = scriptReq("u1");
        reqVO.setId(id).setVersion(0).setName("改名").setQuery("select 2");
        reqVO.setParams(params(param("p2", "changed", null), param("p1", "changed", RULE)));
        dataSetService.updateDataSet(reqVO);

        // 斷言
        assertEquals("改名", dataSetMapper.selectById(id).getName());
        assertEquals(2, dataSetParamMapper.selectListBySetCode("u1").size());
        assertEquals(3, dataSetTransformMapper.selectListBySetCode("u1").size());
    }

    @Test
    public void testScriptAuth_update_withoutPermission_changedScriptsRejected() {
        // mock 資料：建立帶指令碼的資料集 u2
        Long id = create(scriptReq("u2"));
        // mock 方法：取消指令碼許可權
        grantScriptPermission(false);

        // 呼叫，並斷言異常：以下每種指令碼變化都被拒絕
        // 改了轉換指令碼
        AjDataSetSaveReqVO changedJs = scriptReq("u2");
        changedJs.setId(id).setVersion(0);
        changedJs.getTransforms().get(0).setTransformScript(JS_SCRIPT + " ");
        assertServiceException(() -> dataSetService.updateDataSet(changedJs), AJ_DATA_SET_SCRIPT_FORBIDDEN);

        // 改了驗證規則
        AjDataSetSaveReqVO changedRule = scriptReq("u2");
        changedRule.setId(id).setVersion(0);
        changedRule.getParams().get(0).setValidationScript("function verification(v){return false}");
        assertServiceException(() -> dataSetService.updateDataSet(changedRule), AJ_DATA_SET_SCRIPT_FORBIDDEN);

        // 新增指令碼（原來是 dict 的轉換改成 js）
        AjDataSetSaveReqVO addedScript = scriptReq("u2");
        addedScript.setId(id).setVersion(0);
        addedScript.getTransforms().set(1, transform("js", JS_SCRIPT));
        assertServiceException(() -> dataSetService.updateDataSet(addedScript), AJ_DATA_SET_SCRIPT_FORBIDDEN);

        // 新增一個帶規則的引數
        AjDataSetSaveReqVO addedRule = scriptReq("u2");
        addedRule.setId(id).setVersion(0);
        addedRule.getParams().get(1).setValidationScript("function verification(v){return true}");
        assertServiceException(() -> dataSetService.updateDataSet(addedRule), AJ_DATA_SET_SCRIPT_FORBIDDEN);

        // 刪掉一條指令碼：不一致，同樣拒絕
        AjDataSetSaveReqVO removed = scriptReq("u2");
        removed.setId(id).setVersion(0);
        removed.getTransforms().remove(2);
        assertServiceException(() -> dataSetService.updateDataSet(removed), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        AjDataSetSaveReqVO removedRule = scriptReq("u2");
        removedRule.setId(id).setVersion(0);
        removedRule.getParams().get(0).setValidationScript(null);
        assertServiceException(() -> dataSetService.updateDataSet(removedRule), AJ_DATA_SET_SCRIPT_FORBIDDEN);

        // 調換兩個指令碼的執行順序：也是變化
        AjDataSetSaveReqVO reordered = scriptReq("u2");
        reordered.setId(id).setVersion(0);
        reordered.setTransforms(transforms(transform("javaBean", GROOVY_SCRIPT), transform("dict", "{}"),
                transform("js", JS_SCRIPT)));
        assertServiceException(() -> dataSetService.updateDataSet(reordered), AJ_DATA_SET_SCRIPT_FORBIDDEN);

        // 型別變了、指令碼內容沒變
        AjDataSetSaveReqVO retyped = scriptReq("u2");
        retyped.setId(id).setVersion(0);
        retyped.getTransforms().get(0).setType("javaBean");
        assertServiceException(() -> dataSetService.updateDataSet(retyped), AJ_DATA_SET_SCRIPT_FORBIDDEN);

        // 全部被拒絕：庫裡沒有任何變化
        assertEquals(0, dataSetMapper.selectById(id).getVersion());
        assertEquals(JS_SCRIPT, dataSetTransformMapper.selectListBySetCode("u2").get(0).getTransformScript());
    }

    @Test
    public void testScriptAuth_update_withoutPermission_dictPositionInScriptChain() {
        // mock 資料
        // 庫裡：js → dict → javaBean
        Long id = create(scriptReq("u5"));
        // mock 方法：取消指令碼許可權
        grantScriptPermission(false);

        // 呼叫，並斷言異常：指令碼鏈裡 dict 的位置、數量變化都被拒絕
        // 1. dict 挪到 js 前面：js 的輸入變了，拒絕（直接調介面重排，指令碼內容未改）
        AjDataSetSaveReqVO dictFirst = scriptReq("u5");
        dictFirst.setId(id).setVersion(0);
        dictFirst.setTransforms(transforms(transform("dict", "{}"), transform("js", JS_SCRIPT),
                transform("javaBean", GROOVY_SCRIPT)));
        assertServiceException(() -> dataSetService.updateDataSet(dictFirst), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        // 2. dict 挪到最後：javaBean 的輸入變了，拒絕
        AjDataSetSaveReqVO dictLast = scriptReq("u5");
        dictLast.setId(id).setVersion(0);
        dictLast.setTransforms(transforms(transform("js", JS_SCRIPT), transform("javaBean", GROOVY_SCRIPT),
                transform("dict", "{}")));
        assertServiceException(() -> dataSetService.updateDataSet(dictLast), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        // 3. 刪掉 dict、再加一個 dict：都改變了指令碼鏈，拒絕
        AjDataSetSaveReqVO dictRemoved = scriptReq("u5");
        dictRemoved.setId(id).setVersion(0);
        dictRemoved.getTransforms().remove(1);
        assertServiceException(() -> dataSetService.updateDataSet(dictRemoved), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        AjDataSetSaveReqVO dictAdded = scriptReq("u5");
        dictAdded.setId(id).setVersion(0);
        dictAdded.getTransforms().add(0, transform("dict", "{}"));
        assertServiceException(() -> dataSetService.updateDataSet(dictAdded), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        // 4. 測試預覽同樣攔截重排
        // mock 方法：只有修改許可權、沒有指令碼許可權
        when(securityFrameworkService.hasPermission(anyString())).thenAnswer(invocation ->
                PermissionConstants.AJ_DATA_SET_UPDATE.equals(invocation.getArgument(0)));
        AjDataSetTestReqVO previewReordered = testReqFrom(dictFirst).setId(id);
        assertServiceException(() -> dataSetService.testDataSet(previewReordered), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        assertEquals(0, dataSetMapper.selectById(id).getVersion());

        // 呼叫，並斷言
        // 5. 位置不變、只改 dict 的字典配置：放行（字典配置不是指令碼）
        AjDataSetSaveReqVO dictEdited = scriptReq("u5");
        dictEdited.setId(id).setVersion(0);
        dictEdited.getTransforms().get(1).setTransformScript("{\"region\":{\"1\":\"華東\"}}");
        dataSetService.updateDataSet(dictEdited);
        List<AjDataSetTransformDO> saved = dataSetTransformMapper.selectListBySetCode("u5");
        assertEquals(Arrays.asList("js", "dict", "javaBean"),
                saved.stream().map(AjDataSetTransformDO::getType).collect(Collectors.toList()));
        assertEquals("{\"region\":{\"1\":\"華東\"}}", saved.get(1).getTransformScript());
    }

    @Test
    public void testScriptAuth_update_withoutPermission_dictFreeWithoutScriptTransform() {
        // 只有引數驗證規則、沒有指令碼轉換：dict 不影響任何指令碼，增刪、調整 dict 都放行
        // mock 資料：只有引數驗證規則和一個 dict 轉換
        AjDataSetSaveReqVO createReq = sqlReq("u6", "select 1");
        createReq.setParams(params(param("p1", "1", RULE)));
        createReq.setTransforms(transforms(transform("dict", "{}")));
        Long id = create(createReq);
        // mock 方法：取消指令碼許可權
        grantScriptPermission(false);

        // 準備引數：dict 內容、數量調整，另加一個空指令碼的 js 轉換
        AjDataSetSaveReqVO reqVO = sqlReq("u6", "select 1");
        reqVO.setId(id).setVersion(0);
        reqVO.setParams(params(param("p1", "1", RULE)));
        reqVO.setTransforms(transforms(transform("dict", "{\"a\":{}}"), transform("dict", "{}"), transform("js", "")));
        // 呼叫
        dataSetService.updateDataSet(reqVO);
        // 斷言：dict 增刪調整都放行
        assertEquals(3, dataSetTransformMapper.selectListBySetCode("u6").size());
    }

    @Test
    public void testScriptAuth_withoutPermission_newlineInParamNameNotCollide() {
        // 準備：引數 p 的規則是兩行 "A\nB"
        String ruleA = "function verification(v){return true}";
        String ruleB = "// second line";
        AjDataSetSaveReqVO createReq = sqlReq("nl1", "select 1");
        createReq.setParams(params(param("p", "1", ruleA + "\n" + ruleB)));
        Long id = create(createReq);
        Long paramId = dataSetParamMapper.selectListBySetCode("nl1").get(0).getId();
        // mock 方法：只有修改許可權、沒有指令碼許可權
        when(securityFrameworkService.hasPermission(anyString())).thenAnswer(invocation ->
                PermissionConstants.AJ_DATA_SET_UPDATE.equals(invocation.getArgument(0)));

        // 呼叫：把規則的第一行挪進引數名，規則只剩第二行。用換行直接拼接時兩者的指令碼特徵相同，會被當成沒改
        AjDataSetSaveReqVO updateReq = sqlReq("nl1", "select 1");
        updateReq.setId(id).setVersion(0);
        updateReq.setParams(params(param("p\n" + ruleA, "1", ruleB).setId(paramId)));
        assertServiceException(() -> dataSetService.updateDataSet(updateReq), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        // 測試預覽同樣按指令碼特徵攔截
        AjDataSetTestReqVO testReqVO = testReqFrom(updateReq).setId(id);
        assertServiceException(() -> dataSetService.testDataSet(testReqVO), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        // 斷言：規則沒被改
        AjDataSetParamDO param = dataSetParamMapper.selectById(paramId);
        assertEquals("p", param.getName());
        assertEquals(ruleA + "\n" + ruleB, param.getValidationScript());

        // 呼叫，並斷言
        // 引數名、規則都原樣提交（規則帶換行）：放行
        AjDataSetSaveReqVO sameReq = sqlReq("nl1", "select 1");
        sameReq.setId(id).setVersion(0).setName("改名");
        sameReq.setParams(params(param("p", "2", ruleA + "\n" + ruleB).setId(paramId)));
        dataSetService.updateDataSet(sameReq);
        // 斷言：放行且改名生效
        assertEquals("改名", dataSetMapper.selectById(id).getName());
    }

    @Test
    public void testScriptAuth_update_withoutPermission_noScriptDataSetEditable() {
        // mock 資料：建立不含指令碼的資料集 u3
        Long id = dataSetService.createDataSet(sqlReq("u3", "select 1"));
        // mock 方法：取消指令碼許可權
        grantScriptPermission(false);

        // 準備引數：改查詢並新增一個不帶指令碼的引數
        AjDataSetSaveReqVO reqVO = sqlReq("u3", "select 2");
        reqVO.setId(id).setVersion(0);
        reqVO.setParams(params(param("a", "1", null)));
        // 呼叫
        dataSetService.updateDataSet(reqVO);
        // 斷言
        assertEquals("select 2", dataSetMapper.selectById(id).getQuery());

        // 呼叫，並斷言異常
        // 但不能借修改塞進指令碼
        AjDataSetSaveReqVO withScript = sqlReq("u3", "select 3");
        withScript.setId(id).setVersion(1);
        withScript.setTransforms(transforms(transform("js", JS_SCRIPT)));
        assertServiceException(() -> dataSetService.updateDataSet(withScript), AJ_DATA_SET_SCRIPT_FORBIDDEN);
    }

    @Test
    public void testScriptAuth_update_withPermission_anyChangeAllowed() {
        // mock 資料：建立帶指令碼的資料集 u4
        Long id = create(scriptReq("u4"));
        // mock 方法：授予指令碼許可權
        grantScriptPermission(true);

        // 準備引數：修改 JS 轉換指令碼和引數驗證規則
        AjDataSetSaveReqVO reqVO = scriptReq("u4");
        reqVO.setId(id).setVersion(0);
        reqVO.getTransforms().get(0).setTransformScript("function dataTransform(d){return []}");
        reqVO.getParams().get(0).setValidationScript("function verification(v){return v}");
        // 呼叫
        dataSetService.updateDataSet(reqVO);

        // 斷言：新指令碼已儲存
        assertEquals("function dataTransform(d){return []}",
                dataSetTransformMapper.selectListBySetCode("u4").get(0).getTransformScript());
    }

    @Test
    public void testScriptAuth_copy() {
        // mock 資料：含指令碼的資料集 cs1、不含指令碼的資料集 cs2
        Long scriptId = create(scriptReq("cs1"));
        Long plainId = dataSetService.createDataSet(sqlReq("cs2", "select 1"));

        // 被複制的資料集含指令碼：無許可權拒絕
        // mock 方法：取消指令碼許可權
        grantScriptPermission(false);
        // 呼叫，並斷言異常
        AjDataSetCopyReqVO copyScript = new AjDataSetCopyReqVO();
        copyScript.setId(scriptId).setCode("cs1_copy").setName("x");
        assertServiceException(() -> dataSetService.copyDataSet(copyScript), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        assertNull(dataSetMapper.selectByCode("cs1_copy"));
        // 呼叫，並斷言
        // 不含指令碼：無許可權也能複製
        AjDataSetCopyReqVO copyPlain = new AjDataSetCopyReqVO();
        copyPlain.setId(plainId).setCode("cs2_copy").setName("x");
        assertNotNull(dataSetService.copyDataSet(copyPlain));

        // 有許可權：含指令碼的也能複製，指令碼連同複製
        // mock 方法：授予指令碼許可權
        grantScriptPermission(true);
        // 呼叫，並斷言
        Long copyId = dataSetService.copyDataSet(copyScript);
        assertNotNull(copyId);
        assertEquals(3, dataSetTransformMapper.selectListBySetCode("cs1_copy").size());
        assertEquals(JS_SCRIPT, dataSetTransformMapper.selectListBySetCode("cs1_copy").get(0).getTransformScript());
        assertEquals(RULE, dataSetParamMapper.selectListBySetCode("cs1_copy").get(0).getValidationScript());
    }

    @Test
    public void testScriptAuth_testPreview() {
        // mock 方法：資料來源服務拋異常，用來識別已越過授權進入取數；指令碼驗證返回透過
        when(dataSourceService.getRequiredDataSourceByCode(anyString())).thenThrow(new IllegalStateException("預覽不應走到取數"));
        when(scriptExecutor.validateParam(anyString(), any())).thenReturn(true);

        // 無指令碼許可權：請求裡帶 JS 轉換、Groovy 轉換、驗證規則都拒絕，且不會執行指令碼
        // mock 方法：取消指令碼許可權
        grantScriptPermission(false);
        // 呼叫，並斷言異常
        AjDataSetTestReqVO js = testReq();
        js.setTransforms(transforms(transform("js", JS_SCRIPT)));
        assertServiceException(() -> dataSetService.testDataSet(js), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        AjDataSetTestReqVO groovy = testReq();
        groovy.setTransforms(transforms(transform("javaBean", GROOVY_SCRIPT)));
        assertServiceException(() -> dataSetService.testDataSet(groovy), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        AjDataSetTestReqVO rule = testReq();
        rule.setParams(params(param("p1", "1", RULE)));
        assertServiceException(() -> dataSetService.testDataSet(rule), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        // 斷言：沒有執行指令碼，也沒有取數
        verifyNoInteractions(scriptExecutor);
        verifyNoInteractions(jdbcManager);

        // 有指令碼許可權：放行（這裡資料來源服務按上面的設定拋異常，說明已經越過授權進入取數）
        // mock 方法：授予指令碼許可權
        grantScriptPermission(true);
        // 呼叫，並斷言
        assertThrows(IllegalStateException.class, () -> dataSetService.testDataSet(js));
        assertThrows(IllegalStateException.class, () -> dataSetService.testDataSet(rule));

        // 無指令碼許可權、請求裡沒有指令碼：不檢查指令碼許可權，直接進入取數
        // mock 方法：取消指令碼許可權
        grantScriptPermission(false);
        // 準備引數：請求裡不含指令碼
        AjDataSetTestReqVO plain = testReq();
        plain.setParams(params(param("p1", "1", "  ")));
        plain.setTransforms(transforms(transform("dict", "{}"), transform("js", "")));
        // 呼叫，並斷言：進入取數（異常來自資料來源服務的 Mock）
        assertThrows(IllegalStateException.class, () -> dataSetService.testDataSet(plain));
    }

    @Test
    public void testScriptAuth_testPreview_existingDataSetWithUnchangedScripts() {
        // mock 資料：建立帶指令碼的資料集 tp1
        Long id = create(scriptReq("tp1"));
        // mock 方法：資料來源服務拋異常，用來識別已越過授權進入取數；指令碼驗證返回透過
        when(dataSourceService.getRequiredDataSourceByCode(anyString())).thenThrow(new IllegalStateException("已越過授權進入取數"));
        when(scriptExecutor.validateParam(anyString(), any())).thenReturn(true);
        // mock 方法：有修改許可權、沒有指令碼許可權
        // 有修改許可權、沒有指令碼許可權
        when(securityFrameworkService.hasPermission(anyString())).thenAnswer(invocation ->
                PermissionConstants.AJ_DATA_SET_UPDATE.equals(invocation.getArgument(0)));

        // 呼叫，並斷言
        // 1. 修改已有資料集：帶編號、指令碼未改動（改了 SQL、引數順序）：放行，進入取數
        AjDataSetTestReqVO unchanged = testReqFrom(scriptReq("tp1")).setId(id).setQuery("select 2");
        java.util.Collections.reverse(unchanged.getParams());
        assertThrows(IllegalStateException.class, () -> dataSetService.testDataSet(unchanged));

        // 2. 帶編號、指令碼改了：拒絕
        AjDataSetTestReqVO changed = testReqFrom(scriptReq("tp1")).setId(id);
        changed.getTransforms().get(0).setTransformScript(JS_SCRIPT + " ");
        assertServiceException(() -> dataSetService.testDataSet(changed), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        // 3. 不帶編號（新增時的測試）：拒絕
        AjDataSetTestReqVO noId = testReqFrom(scriptReq("tp1"));
        assertServiceException(() -> dataSetService.testDataSet(noId), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        // 4. 編號不存在
        AjDataSetTestReqVO notExists = testReqFrom(scriptReq("tp1")).setId(9999L);
        assertServiceException(() -> dataSetService.testDataSet(notExists), AJ_DATA_SET_NOT_EXISTS);
        // 5. 只有新增許可權（沒有修改、指令碼許可權）：即使指令碼未改動也拒絕
        when(securityFrameworkService.hasPermission(anyString())).thenAnswer(invocation ->
                PermissionConstants.AJ_DATA_SET_CREATE.equals(invocation.getArgument(0)));
        assertServiceException(() -> dataSetService.testDataSet(unchanged), AJ_DATA_SET_SCRIPT_FORBIDDEN);
    }

    @Test
    public void testScriptAuth_withoutPermission_sqlFragmentUnchanged_allowed() {
        // mock 資料：帶指令碼的引數 p1 已宣告為 sql 片段
        AjDataSetSaveReqVO createReq = scriptReq("sf1");
        createReq.getParams().get(0).setType("sql");
        Long id = create(createReq);
        // mock 方法：有修改許可權、沒有指令碼許可權
        when(securityFrameworkService.hasPermission(anyString())).thenAnswer(invocation ->
                PermissionConstants.AJ_DATA_SET_UPDATE.equals(invocation.getArgument(0)));

        // 呼叫：指令碼原文不變，sql 只是大小寫、空白不同；無指令碼的 p2 改型別、改名稱
        AjDataSetSaveReqVO updateReq = scriptReq("sf1");
        updateReq.setId(id).setVersion(0).setName("改名");
        updateReq.getParams().get(0).setType(" SQL ");
        updateReq.getParams().get(1).setType("int");
        dataSetService.updateDataSet(updateReq);
        // 斷言：儲存放行
        assertEquals("改名", dataSetMapper.selectById(id).getName());

        // 呼叫，並斷言：測試預覽同樣放行，進入取數（異常來自資料來源服務的 Mock）
        when(dataSourceService.getRequiredDataSourceByCode(anyString())).thenThrow(new IllegalStateException("已越過授權進入取數"));
        when(scriptExecutor.validateParam(anyString(), any())).thenReturn(true);
        assertThrows(IllegalStateException.class, () -> dataSetService.testDataSet(testReqFrom(updateReq).setId(id)));
    }

    @Test
    public void testScriptAuth_withoutPermission_scriptParamToSqlFragment_rejected() {
        // mock 資料：帶指令碼的引數 p1 是普通型別（string）
        Long id = create(scriptReq("sf2"));
        // mock 方法：有修改許可權、沒有指令碼許可權
        when(securityFrameworkService.hasPermission(anyString())).thenAnswer(invocation ->
                PermissionConstants.AJ_DATA_SET_UPDATE.equals(invocation.getArgument(0)));

        // 呼叫，並斷言異常：指令碼原文不變、只把 p1 改為 sql 片段，儲存與測試預覽都拒絕（指令碼返回值會變成 SQL 結構）
        AjDataSetSaveReqVO toSql = scriptReq("sf2");
        toSql.setId(id).setVersion(0);
        toSql.getParams().get(0).setType(" Sql ");
        assertServiceException(() -> dataSetService.updateDataSet(toSql), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        assertServiceException(() -> dataSetService.testDataSet(testReqFrom(toSql).setId(id)), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        assertEquals("string", dataSetParamMapper.selectListBySetCode("sf2").stream()
                .filter(param -> "p1".equals(param.getName())).findFirst().get().getType());

        // 呼叫，並斷言：普通型別之間的修改不影響指令碼語義，放行
        AjDataSetSaveReqVO toInt = scriptReq("sf2");
        toInt.setId(id).setVersion(0);
        toInt.getParams().get(0).setType("int");
        dataSetService.updateDataSet(toInt);
        assertEquals(1, dataSetMapper.selectById(id).getVersion());
    }

    private static AjDataSetTestReqVO testReqFrom(AjDataSetSaveReqVO saveReqVO) {
        return testReq().setParams(saveReqVO.getParams()).setTransforms(saveReqVO.getTransforms());
    }

    private static AjDataSetTestReqVO testReq() {
        AjDataSetTestReqVO reqVO = new AjDataSetTestReqVO();
        reqVO.setType("sql").setSourceCode("ds1").setQuery("select 1");
        return reqVO;
    }

    @Test
    public void testScriptAuth_getDataDoesNotCheckPermission() {
        // mock 資料：建立帶指令碼的資料集 run1
        create(scriptReq("run1"));
        // mock 方法：取數的人沒有指令碼許可權，資料來源、指令碼執行器放行
        grantScriptPermission(false); // 取數的人沒有指令碼許可權
        JSONObject row = new JSONObject();
        row.put("a", 1);
        prepareSqlSource(Arrays.asList(row));
        when(scriptExecutor.validateParam(anyString(), any())).thenReturn(true);
        when(scriptExecutor.transformJs(anyString(), any())).thenAnswer(inv -> inv.getArgument(1));
        when(scriptExecutor.transformGroovy(anyString(), any())).thenAnswer(inv -> inv.getArgument(1));
        clearInvocations(securityFrameworkService);

        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("run1", Collections.singletonMap("p1", "1"));

        // 斷言：取數成功，指令碼驗證、轉換都執行，且沒有檢查任何許可權
        assertEquals(1, result.getList().size());
        verify(scriptExecutor).validateParam(eq(RULE), argThat(param -> "run1".equals(param.getSetCode())
                && "p1".equals(param.getParamName()) && "1".equals(param.getSampleItem())));
        verify(scriptExecutor).transformJs(eq(JS_SCRIPT), any());
        verify(scriptExecutor).transformGroovy(eq(GROOVY_SCRIPT), any());
        verify(securityFrameworkService, never()).hasPermission(anyString());
    }

    // ========== 引數驗證 ==========

    @Test
    public void testVerifyParam_fullParamPassedToScript() {
        // 準備引數：完整的引數驗證請求
        AjDataSetParamVerifyReqVO reqVO = new AjDataSetParamVerifyReqVO();
        reqVO.setSetCode("v1").setName("orderNo").setDescription("訂單號").setType("string").setSampleValue("abc")
                .setRequired(true).setValidationScript(RULE).setSort(2);
        // mock 方法：指令碼驗證返回 ABC，並捕獲傳給指令碼的引數
        ArgumentCaptor<AjScriptExecutor.VerificationParam> captor = ArgumentCaptor.forClass(AjScriptExecutor.VerificationParam.class);
        when(scriptExecutor.validateParam(eq(RULE), captor.capture())).thenReturn("ABC");

        // 呼叫，並斷言：返回指令碼的驗證結果
        assertEquals("ABC", dataSetService.verifyDataSetParam(reqVO));
        // 斷言：請求欄位完整傳給了指令碼
        // 同源 DataSetParamDto 的欄位
        AjScriptExecutor.VerificationParam param = captor.getValue();
        assertEquals("v1", param.getSetCode());
        assertEquals("orderNo", param.getParamName());
        assertEquals("訂單號", param.getParamDesc());
        assertEquals("string", param.getParamType());
        assertEquals("abc", param.getSampleItem());
        assertEquals(1, param.getRequiredFlag());
        assertEquals(RULE, param.getValidationRules());
        assertEquals(2, param.getOrderNum());

        // mock 方法：指令碼驗證返回 false
        when(scriptExecutor.validateParam(eq(RULE), any())).thenReturn(false);
        // 呼叫，並斷言
        assertEquals(false, dataSetService.verifyDataSetParam(reqVO));
        // 呼叫，並斷言
        // 只有示例項和驗證規則也可以
        AjDataSetParamVerifyReqVO minimal = new AjDataSetParamVerifyReqVO();
        minimal.setSampleValue("x").setValidationScript(RULE);
        assertEquals(false, dataSetService.verifyDataSetParam(minimal));
    }

    @Test
    public void testParamVerifyReqVO_validation() {
        // 準備引數：驗證器
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        // 呼叫，並斷言：下面各項驗證
        // name 等欄位可選：只有驗證指令碼即可透過
        AjDataSetParamVerifyReqVO minimal = new AjDataSetParamVerifyReqVO().setValidationScript(RULE);
        assertTrue(validator.validate(minimal).isEmpty());
        // 新增欄位在上限內透過
        AjDataSetParamVerifyReqVO full = new AjDataSetParamVerifyReqVO().setSetCode(repeat('c', 50)).setName(repeat('n', 50))
                .setDescription(repeat('d', 100)).setType(repeat('t', 255)).setSampleValue(repeat('s', 1080))
                .setRequired(true).setValidationScript(repeat('r', 2048)).setSort(1);
        assertTrue(validator.validate(full).isEmpty());
        // 驗證指令碼必填
        for (String script : new String[]{null, "", "  "}) {
            assertEquals(Arrays.asList("validationScript"), violationPaths(validator, new AjDataSetParamVerifyReqVO().setValidationScript(script)));
        }
        // 各欄位長度上限，同 AjDataSetSaveReqVO.Param 與資料集編碼
        assertEquals(Arrays.asList("setCode"), violationPaths(validator, new AjDataSetParamVerifyReqVO().setValidationScript(RULE).setSetCode(repeat('c', 51))));
        assertEquals(Arrays.asList("name"), violationPaths(validator, new AjDataSetParamVerifyReqVO().setValidationScript(RULE).setName(repeat('n', 51))));
        assertEquals(Arrays.asList("description"), violationPaths(validator, new AjDataSetParamVerifyReqVO().setValidationScript(RULE).setDescription(repeat('d', 101))));
        assertEquals(Arrays.asList("type"), violationPaths(validator, new AjDataSetParamVerifyReqVO().setValidationScript(RULE).setType(repeat('t', 256))));
        assertEquals(Arrays.asList("sampleValue"), violationPaths(validator, new AjDataSetParamVerifyReqVO().setValidationScript(RULE).setSampleValue(repeat('s', 1081))));
        assertEquals(Arrays.asList("validationScript"), violationPaths(validator, new AjDataSetParamVerifyReqVO().setValidationScript(repeat('r', 2049))));
    }

    private static List<String> violationPaths(Validator validator, Object bean) {
        List<String> paths = new ArrayList<>();
        validator.validate(bean).forEach(violation -> paths.add(violation.getPropertyPath().toString()));
        Collections.sort(paths);
        return paths;
    }

    private static String repeat(char ch, int count) {
        char[] chars = new char[count];
        Arrays.fill(chars, ch);
        return new String(chars);
    }

    // ========== 匯出、匯入 ==========

    /**
     * 按 dataset.json 的方式把 JSON 文字繫結成資料集定義：用於驗證多餘欄位、舊鍵名
     */
    private static AjDataSetDefinitionBO definition(String json) {
        return JsonUtils.parseObject(json, AjDataSetDefinitionBO.class);
    }

    private static AjDataSetDefinitionBO sqlDefinition(String code) {
        return new AjDataSetDefinitionBO().setCode(code).setName("x").setType("sql");
    }

    @Test
    public void testExportDataSetDefinitions() {
        // mock 資料：exp1（帶指令碼、示例結果）、exp2
        AjDataSetSaveReqVO reqVO = scriptReq("exp1");
        reqVO.setSampleResult("[{\"a\":1}]");
        create(reqVO);
        dataSetService.createDataSet(sqlReq("exp2", "select 2"));

        // 呼叫：匯出時夾帶不存在、重複、空白的編碼
        List<AjDataSetDefinitionBO> definitions = dataSetService.exportDataSetDefinitionList(Arrays.asList("exp1", "none", "exp2", "exp1", ""));

        // 斷言：匯出內容
        assertEquals(2, definitions.size()); // 不存在的編碼、重複的編碼、空白編碼跳過
        AjDataSetDefinitionBO definition = definitions.get(0);
        assertEquals("exp1", definition.getCode());
        assertEquals("exp1 名稱", definition.getName());
        assertEquals("exp1 描述", definition.getDescription());
        assertEquals("sql", definition.getType());
        assertEquals("ds1", definition.getSourceCode());
        assertEquals("select 1", definition.getQuery());
        assertEquals("[{\"a\":1}]", definition.getSampleResult());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), definition.getStatus());
        assertEquals(2, definition.getDataSetParams().size());
        AjDataSetDefinitionBO.Param param = definition.getDataSetParams().get(0);
        assertEquals("p1", param.getName());
        assertEquals(RULE, param.getValidationScript());
        assertTrue(param.getRequired());
        assertEquals(1, param.getSort());
        assertEquals(2, definition.getDataSetParams().get(1).getSort());
        assertEquals(3, definition.getDataSetTransforms().size());
        assertEquals("js", definition.getDataSetTransforms().get(0).getType());
        assertEquals(JS_SCRIPT, definition.getDataSetTransforms().get(0).getTransformScript());
        assertEquals("after", definition.getDataSetTransforms().get(0).getStage()); // 未指定階段按後置匯出
        assertEquals(3, definition.getDataSetTransforms().get(2).getSort());
        // 寫進 dataset.json 的鍵：同新表欄位；空值不寫；不含編號、版本號、審計欄位、資料來源連線配置、AJ 的鍵名
        // cacheTime：結果快取時長（AF.07），未設定時按 0 儲存、匯出，隨定義一起遷移
        assertEquals(0, definition.getCacheTime());
        assertEquals(Set.of("code", "name", "description", "type", "sourceCode", "query", "sampleResult", "status",
                "cacheTime", "dataSetParams", "dataSetTransforms"), jsonKeys(definition));
        assertEquals(Set.of("name", "description", "type", "sampleValue", "required", "validationScript", "sort"),
                jsonKeys(param));
        assertEquals(Set.of("name", "description", "type", "sampleValue", "required", "sort"), // validationScript 為空
                jsonKeys(definition.getDataSetParams().get(1)));
        assertEquals(Set.of("type", "transformScript", "stage", "sort"), jsonKeys(definition.getDataSetTransforms().get(0)));
        String json = JsonUtils.toJsonString(definitions);
        for (String key : new String[]{"\"id\"", "\"version\"", "\"creator\"", "\"updater\"", "\"deleted\"", "\"setCode\"",
                "\"config\"", "\"password\"", "\"enableFlag\"", "\"dataSetParamDtoList\"", "\"params\"", "\"transforms\""}) {
            assertFalse(json.contains(key), key);
        }
        // 呼叫，並斷言：編碼列表為 null 或空時返回空列表
        assertTrue(dataSetService.exportDataSetDefinitionList(null).isEmpty());
        assertTrue(dataSetService.exportDataSetDefinitionList(Collections.emptyList()).isEmpty());
    }

    private static Set<String> jsonKeys(Object bean) {
        return new HashSet<>(JsonUtils.getObjectMapper().valueToTree(bean).propertyNames());
    }

    @Test
    public void testImportDataSetDefinitions_roundTrip() {
        // mock 資料：建立帶指令碼的關閉狀態資料集，匯出定義後刪除
        AjDataSetSaveReqVO reqVO = scriptReq("rt1");
        reqVO.setSampleResult("[{\"a\":1}]");
        reqVO.setStatus(CommonStatusEnum.DISABLE.getStatus());
        reqVO.getParams().get(1).setRequired(false);
        Long id = create(reqVO);
        List<AjDataSetDefinitionBO> definitions = dataSetService.exportDataSetDefinitionList(Arrays.asList("rt1"));
        dataSetService.deleteDataSet(id);

        // 呼叫
        // 經 dataset.json 的序列化、繫結往返（同大屏 ZIP），再匯入
        List<AjDataSetDefinitionBO> fromFile = JsonUtils.parseArray(JsonUtils.toJsonString(definitions), AjDataSetDefinitionBO.class);
        assertEquals(definitions, fromFile);
        grantScriptPermission(false); // 匯入本身不檢查許可權，由呼叫方負責
        dataSetService.importDataSetDefinitionList(fromFile);

        // 斷言：匯入為新行，版本號重設，狀態、示例結果、引數、轉換都保留
        AjDataSetDO imported = dataSetMapper.selectByCode("rt1");
        assertNotNull(imported);
        assertNotEquals(id, imported.getId()); // 原資料集已邏輯刪除，同編碼重新匯入為新行
        assertEquals(0, imported.getVersion());
        assertEquals(CommonStatusEnum.DISABLE.getStatus(), imported.getStatus()); // 狀態隨定義往返
        assertEquals("select 1", imported.getQuery());
        assertEquals("[{\"a\":1}]", imported.getSampleResult());
        List<AjDataSetParamDO> params = dataSetParamMapper.selectListBySetCode("rt1");
        assertEquals(2, params.size());
        assertEquals(RULE, params.get(0).getValidationScript());
        assertTrue(params.get(0).getRequired());
        assertFalse(params.get(1).getRequired());
        List<AjDataSetTransformDO> transforms = dataSetTransformMapper.selectListBySetCode("rt1");
        assertEquals(3, transforms.size());
        assertEquals(JS_SCRIPT, transforms.get(0).getTransformScript());
        assertEquals(GROOVY_SCRIPT, transforms.get(2).getTransformScript());
        assertEquals(2, transforms.get(1).getSort());
        // 再匯出一次，與第一次匯出的定義一致
        assertEquals(definitions, dataSetService.exportDataSetDefinitionList(Arrays.asList("rt1")));
    }

    @Test
    public void testImportDataSetDefinitions_skipsExistingCode() {
        // mock 資料：已有 ex1
        Long id = dataSetService.createDataSet(sqlReq("ex1", "select old"));
        // 準備引數：定義 ex1（編碼已存在）和 ex2
        AjDataSetDefinitionBO definition = sqlDefinition("ex1").setName("匯入").setSourceCode("ds1").setQuery("select new");
        AjDataSetDefinitionBO other = sqlDefinition("ex2").setName("另一個").setQuery("select 2");

        // 呼叫
        dataSetService.importDataSetDefinitionList(Arrays.asList(definition, other));

        // 斷言
        assertEquals("select old", dataSetMapper.selectById(id).getQuery()); // 同編碼跳過，不覆蓋
        assertNotNull(dataSetMapper.selectByCode("ex2"));
        assertEquals(2, dataSetMapper.selectCount());
        // 呼叫，並斷言：null 或空列表不報錯
        dataSetService.importDataSetDefinitionList(null);
        dataSetService.importDataSetDefinitionList(Collections.emptyList());
    }

    @Test
    public void testExportImportDataSetList_roundTrip() {
        // mock 資料：fx1（帶指令碼）、fx2
        Long id1 = create(scriptReq("fx1"));
        Long id2 = dataSetService.createDataSet(sqlReq("fx2", "select 2"));

        // 呼叫：按編號匯出，夾帶不存在的編號
        List<AjDataSetDefinitionBO> definitions = dataSetService.exportDataSetList(Arrays.asList(id1, id2, 99999L));
        // 斷言：與按編碼匯出（大屏 ZIP 的 dataset.json）同一格式
        assertEquals(dataSetService.exportDataSetDefinitionList(Arrays.asList("fx1", "fx2")), definitions);
        assertTrue(dataSetService.exportDataSetList(null).isEmpty());
        assertTrue(dataSetService.exportDataSetList(Collections.emptyList()).isEmpty());

        // 呼叫：刪除 fx1 後匯入匯出的檔案；fx2 編碼已存在
        byte[] content = JsonUtils.toJsonByte(definitions);
        dataSetService.deleteDataSet(id1);
        grantScriptPermission(true);
        AjDataSetImportRespVO respVO = dataSetService.importDataSetList(content);

        // 斷言：fx1 重新新建，fx2 跳過不覆蓋
        assertEquals(Collections.singletonList("fx1"), respVO.getCreateCodes());
        assertEquals(Collections.singletonList("fx2"), respVO.getExistCodes());
        assertEquals(id2, dataSetMapper.selectByCode("fx2").getId());
        assertEquals(definitions, dataSetService.exportDataSetDefinitionList(Arrays.asList("fx1", "fx2")));
    }

    @Test
    public void testImportDataSetList_codeCollision() {
        // mock 資料：已有 cc1
        Long id = dataSetService.createDataSet(sqlReq("cc1", "select old"));
        // 準備引數：cc1 已存在；cc2 在同一個檔案裡出現兩次
        byte[] content = JsonUtils.toJsonByte(Arrays.asList(
                sqlDefinition("cc1").setQuery("select new"),
                sqlDefinition("cc2").setName("第一個").setQuery("select 2"),
                sqlDefinition("cc2").setName("第二個").setQuery("select 3")));

        // 呼叫
        AjDataSetImportRespVO respVO = dataSetService.importDataSetList(content);

        // 斷言：已存在的跳過，同批重複的只匯入第一個
        assertEquals(Collections.singletonList("cc2"), respVO.getCreateCodes());
        assertEquals(Collections.singletonList("cc1"), respVO.getExistCodes());
        assertEquals("select old", dataSetMapper.selectById(id).getQuery());
        assertEquals("第一個", dataSetMapper.selectByCode("cc2").getName());
        assertEquals(2, dataSetMapper.selectCount());
    }

    @Test
    public void testImportDataSetList_failedBatchNotImported() {
        // mock 資料：目前租戶沒有 ds_missing
        when(dataSourceService.getRequiredDataSourceByCode("ds_missing")).thenThrow(exception(AJ_DATA_SOURCE_NOT_EXISTS));

        // 呼叫，並斷言異常：引用的資料來源不存在、定義不合法，整批不匯入
        assertServiceException(() -> dataSetService.importDataSetList(JsonUtils.toJsonByte(Arrays.asList(
                sqlDefinition("fb1").setSourceCode("ds1").setQuery("select 1"),
                sqlDefinition("fb2").setSourceCode("ds_missing").setQuery("select 2")))), AJ_DATA_SOURCE_NOT_EXISTS);
        assertServiceExceptionCode(() -> dataSetService.importDataSetList(JsonUtils.toJsonByte(Arrays.asList(
                sqlDefinition("fb3").setQuery("select 3"), sqlDefinition("fb4").setStatus(2)))), AJ_DATA_SET_DEFINITION_INVALID);
        assertEquals(0, dataSetMapper.selectCount());
    }

    @Test
    public void testImportDataSetList_scriptPermission() {
        // 準備引數：帶指令碼的定義
        Long id = create(scriptReq("sp1"));
        byte[] content = JsonUtils.toJsonByte(dataSetService.exportDataSetList(Collections.singletonList(id)));
        dataSetService.deleteDataSet(id);

        // 呼叫，並斷言異常：沒有指令碼許可權時拒絕，不寫入
        grantScriptPermission(false);
        assertServiceException(() -> dataSetService.importDataSetList(content), AJ_DATA_SET_SCRIPT_FORBIDDEN);
        assertNull(dataSetMapper.selectByCode("sp1"));
        // 呼叫，並斷言：不含指令碼的定義不需要指令碼許可權
        dataSetService.importDataSetList(JsonUtils.toJsonByte(Collections.singletonList(sqlDefinition("sp2"))));
        assertNotNull(dataSetMapper.selectByCode("sp2"));
        // 呼叫，並斷言：有指令碼許可權時匯入
        grantScriptPermission(true);
        dataSetService.importDataSetList(content);
        assertNotNull(dataSetMapper.selectByCode("sp1"));
    }

    @Test
    public void testImportDataSetList_invalidFile() {
        // 呼叫，並斷言異常：空檔案、空陣列、不是 JSON、不是陣列、型別不符（編碼寫成數字），都按定義不合法拒絕
        for (String text : new String[]{"", "  ", "[]", "{", "{\"code\":\"x\"}", "[{\"code\":1,\"name\":\"x\",\"type\":\"sql\"}]",
                "[{\"code\":\"x\",\"name\":\"x\",\"type\":\"sql\"}] 1"}) {
            assertServiceExceptionCode(() -> dataSetService.importDataSetList(text.getBytes(StandardCharsets.UTF_8)),
                    AJ_DATA_SET_DEFINITION_INVALID);
        }
        assertServiceExceptionCode(() -> dataSetService.importDataSetList(null), AJ_DATA_SET_DEFINITION_INVALID);
        assertEquals(0, dataSetMapper.selectCount());
    }

    @Test
    public void testImportDataSetDefinitions_validateDataSourceOfCreated() {
        // mock 資料：已有 ex1；目前租戶有資料來源 ds1，沒有 ds_missing
        dataSetService.createDataSet(sqlReq("ex1", "select old"));
        when(dataSourceService.getRequiredDataSourceByCode("ds_missing")).thenThrow(exception(AJ_DATA_SOURCE_NOT_EXISTS));
        clearInvocations(dataSourceService);

        // 呼叫：已存在同編碼的 ex1 跳過，不驗證它的資料來源；新建的 in1 引用目前租戶的同編碼資料來源 ds1，允許
        dataSetService.importDataSetDefinitionList(Arrays.asList(
                sqlDefinition("ex1").setSourceCode("ds_missing").setQuery("select new"),
                sqlDefinition("in1").setSourceCode("ds1").setQuery("select 1")));
        // 斷言
        assertNotNull(dataSetMapper.selectByCode("in1"));
        verify(dataSourceService).getRequiredDataSourceByCode("ds1");
        verify(dataSourceService, never()).getRequiredDataSourceByCode("ds_missing");

        // 呼叫，並斷言：新建的 in3 引用目前租戶不存在的資料來源，整批拒絕，同批合法的 in2 也不匯入
        assertServiceException(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(
                sqlDefinition("in2").setSourceCode("ds1").setQuery("select 2"),
                sqlDefinition("in3").setSourceCode("ds_missing").setQuery("select 3"))), AJ_DATA_SOURCE_NOT_EXISTS);
        assertNull(dataSetMapper.selectByCode("in2"));
        assertNull(dataSetMapper.selectByCode("in3"));
    }

    @Test
    public void testImportDataSetDefinitions_ignoresExtraFields() {
        // 準備引數
        // 新鍵名的定義帶上編號、版本號、審計欄位等多餘欄位：繫結時忽略，不採用
        AjDataSetDefinitionBO definition = definition("{\"id\":-88,\"code\":\"nk1\",\"name\":\"新資料集\",\"description\":\"d\","
                + "\"type\":\"sql\",\"sourceCode\":\"mysql_biz\",\"query\":\"select * from t\","
                + "\"sampleResult\":\"[{\\\"a\\\":1},{\\\"a\\\":2}]\",\"deleted\":true,\"version\":7,"
                + "\"creator\":\"admin\",\"contextData\":{\"x\":1},"
                + "\"dataSetParams\":[{\"id\":1,\"setCode\":\"other\",\"name\":\"p\",\"sampleValue\":\"1\",\"required\":false,\"sort\":1}],"
                + "\"dataSetTransforms\":[{\"id\":2,\"type\":\"dict\",\"transformScript\":\"{\\\"a\\\":{\\\"1\\\":\\\"x\\\"}}\",\"sort\":5}]}");

        // 呼叫
        dataSetService.importDataSetDefinitionList(Arrays.asList(definition));

        // 斷言
        AjDataSetDO imported = dataSetMapper.selectByCode("nk1");
        assertNotEquals(-88L, imported.getId());
        assertEquals(0, imported.getVersion()); // 版本號不沿用
        assertNotEquals("admin", imported.getCreator()); // 審計欄位不沿用
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), imported.getStatus()); // 沒有 status 預設開啟
        assertEquals(1, JSON.parseArray(imported.getSampleResult()).size());
        assertEquals("新資料集", imported.getName());
        assertEquals("d", imported.getDescription());
        assertEquals("sql", imported.getType());
        assertEquals("mysql_biz", imported.getSourceCode());
        assertEquals("select * from t", imported.getQuery());
        List<AjDataSetParamDO> params = dataSetParamMapper.selectListBySetCode("nk1"); // 引數裡的 setCode 不採用
        assertEquals(1, params.size());
        assertEquals("p", params.get(0).getName());
        assertEquals("1", params.get(0).getSampleValue());
        assertFalse(params.get(0).getRequired());
        assertEquals(1, params.get(0).getSort());
        assertEquals(1, dataSetTransformMapper.selectListBySetCode("nk1").get(0).getSort());
        assertTrue(dataSetParamMapper.selectListBySetCode("other").isEmpty());
    }

    @Test
    public void testImportDataSetDefinitions_ajKeysNotRead() {
        // 呼叫，並斷言
        // 1. AJ 原版 DataSetDto 的鍵名不再識別：沒有 code、name、type，定義不合法，整批不匯入
        AjDataSetDefinitionBO ajShape = definition("{\"setCode\":\"aj1\",\"setName\":\"源資料集\",\"setType\":\"sql\","
                + "\"sourceCode\":\"ds1\",\"dynSentence\":\"select 1\",\"caseResult\":\"[]\"}");
        assertNull(ajShape.getCode());
        assertNull(ajShape.getQuery());
        assertServiceExceptionCode(() -> dataSetService.containsDataSetDefinitionScript(Arrays.asList(ajShape)), AJ_DATA_SET_DEFINITION_INVALID);
        assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(ajShape)), AJ_DATA_SET_DEFINITION_INVALID);
        // 2. 引數裡用 AJ 的 paramName：引數名為空，不合法
        AjDataSetDefinitionBO ajParam = definition("{\"code\":\"aj2\",\"name\":\"x\",\"type\":\"sql\","
                + "\"dataSetParams\":[{\"paramName\":\"p\",\"validationRules\":\"x\"}]}");
        assertServiceExceptionCode(() -> dataSetService.containsDataSetDefinitionScript(Arrays.asList(ajParam)), AJ_DATA_SET_DEFINITION_INVALID);
        assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(ajParam)), AJ_DATA_SET_DEFINITION_INVALID);
        assertEquals(0, dataSetMapper.selectCount());

        // 3. AJ 的引數、轉換陣列鍵（含兩類指令碼）不讀：判斷含指令碼和匯入看到的是同一份物件，都當成沒有引數、轉換，
        // 指令碼既不會被匯入，也不會繞過指令碼許可權
        AjDataSetDefinitionBO ajArrays = definition("{\"code\":\"aj3\",\"name\":\"x\",\"type\":\"sql\","
                + "\"dataSetParamDtoList\":[{\"paramName\":\"p\",\"validationRules\":\"x\"}],"
                + "\"dataSetTransformDtoList\":[{\"transformType\":\"javaBean\",\"transformScript\":\"x\"}]}");
        assertNull(ajArrays.getDataSetParams());
        assertNull(ajArrays.getDataSetTransforms());
        assertFalse(dataSetService.containsDataSetDefinitionScript(Arrays.asList(ajArrays)));
        dataSetService.importDataSetDefinitionList(Arrays.asList(ajArrays));
        assertTrue(dataSetParamMapper.selectListBySetCode("aj3").isEmpty());
        assertTrue(dataSetTransformMapper.selectListBySetCode("aj3").isEmpty());
        // 4. 新鍵名裡的兩類指令碼：判斷為含指令碼
        AjDataSetDefinitionBO validation = sqlDefinition("nk2").setDataSetParams(Collections.singletonList(
                new AjDataSetDefinitionBO.Param().setName("p").setValidationScript("x")));
        AjDataSetDefinitionBO groovy = sqlDefinition("nk3").setDataSetTransforms(Collections.singletonList(
                new AjDataSetDefinitionBO.Transform().setType("javaBean").setTransformScript("x")));
        assertTrue(dataSetService.containsDataSetDefinitionScript(Arrays.asList(validation)));
        assertTrue(dataSetService.containsDataSetDefinitionScript(Arrays.asList(groovy)));
    }

    @Test
    public void testImportDataSetDefinitions_status() {
        // 呼叫
        // 只認 status（0 開啟、1 關閉）；沒有 status 時預設開啟；enableFlag 不參與
        dataSetService.importDataSetDefinitionList(Arrays.asList(
                sqlDefinition("st0").setStatus(0),
                sqlDefinition("st1").setStatus(1),
                sqlDefinition("stn"),
                definition("{\"code\":\"ef0\",\"name\":\"x\",\"type\":\"sql\",\"enableFlag\":0}"),
                definition("{\"code\":\"ef1\",\"name\":\"x\",\"type\":\"sql\",\"enableFlag\":1,\"status\":1}"),
                definition("{\"code\":\"ef2\",\"name\":\"x\",\"type\":\"sql\",\"enableFlag\":2,\"status\":0}")));

        // 斷言：只認 status，enableFlag 不參與
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), dataSetMapper.selectByCode("st0").getStatus());
        assertEquals(CommonStatusEnum.DISABLE.getStatus(), dataSetMapper.selectByCode("st1").getStatus());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), dataSetMapper.selectByCode("stn").getStatus());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), dataSetMapper.selectByCode("ef0").getStatus());
        assertEquals(CommonStatusEnum.DISABLE.getStatus(), dataSetMapper.selectByCode("ef1").getStatus());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), dataSetMapper.selectByCode("ef2").getStatus());

        // 呼叫，並斷言異常
        // status 不是 0、1：定義不合法，整批不匯入
        AjDataSetDefinitionBO badStatus = sqlDefinition("st2").setStatus(2);
        AjDataSetDefinitionBO ok = sqlDefinition("st3");
        assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(ok, badStatus)), AJ_DATA_SET_DEFINITION_INVALID);
        assertNull(dataSetMapper.selectByCode("st3"));
        assertEquals(6, dataSetMapper.selectCount());
    }

    @Test
    public void testImportDataSetDefinitions_missingParamAndTransformArrays() {
        // 呼叫
        // 定義缺 dataSetParams、dataSetTransforms（null）或為空列表：按沒有引數、轉換匯入
        dataSetService.importDataSetDefinitionList(Arrays.asList(
                sqlDefinition("na1").setSourceCode("ds1").setQuery("select 1"),
                sqlDefinition("na2").setDataSetParams(Collections.emptyList()).setDataSetTransforms(Collections.singletonList(
                        new AjDataSetDefinitionBO.Transform().setType("dict").setTransformScript("{}"))),
                sqlDefinition("na3").setDataSetTransforms(Collections.emptyList()).setDataSetParams(Collections.singletonList(
                        new AjDataSetDefinitionBO.Param().setName("p").setSort(1)))));

        // 斷言
        assertNotNull(dataSetMapper.selectByCode("na1"));
        assertTrue(dataSetParamMapper.selectListBySetCode("na1").isEmpty());
        assertTrue(dataSetTransformMapper.selectListBySetCode("na1").isEmpty());
        assertTrue(dataSetParamMapper.selectListBySetCode("na2").isEmpty());
        assertEquals(1, dataSetTransformMapper.selectListBySetCode("na2").size());
        assertEquals(1, dataSetParamMapper.selectListBySetCode("na3").size());
        assertTrue(dataSetTransformMapper.selectListBySetCode("na3").isEmpty());
        // 含指令碼判斷同樣把缺陣列當成空
        assertFalse(dataSetService.containsDataSetDefinitionScript(Arrays.asList(sqlDefinition("na4"))));
    }

    @Test
    public void testImportDataSetDefinitions_nullElements() {
        // 呼叫，並斷言異常
        // 定義、引數、轉換裡有 null 元素：格式不正確，整批不匯入（與預設、空列表不同）
        List<AjDataSetDefinitionBO.Param> nullParam = new ArrayList<>();
        nullParam.add(null);
        List<AjDataSetDefinitionBO.Transform> nullTransform = new ArrayList<>();
        nullTransform.add(null);
        AjDataSetDefinitionBO ok = sqlDefinition("ne0");
        for (AjDataSetDefinitionBO bad : Arrays.asList(null, sqlDefinition("ne1").setDataSetParams(nullParam),
                sqlDefinition("ne2").setDataSetTransforms(nullTransform))) {
            assertServiceExceptionCode(() -> dataSetService.containsDataSetDefinitionScript(Arrays.asList(ok, bad)), AJ_DATA_SET_DEFINITION_INVALID);
            assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(ok, bad)), AJ_DATA_SET_DEFINITION_INVALID);
        }
        assertEquals(0, dataSetMapper.selectCount());

        // 呼叫，並斷言
        // 不可變列表（List.of 不允許查詢 null）也能正常轉換
        AjDataSetDefinitionBO immutable = sqlDefinition("ne3")
                .setDataSetParams(immutableList(new AjDataSetDefinitionBO.Param().setName("p")))
                .setDataSetTransforms(immutableList());
        assertFalse(dataSetService.containsDataSetDefinitionScript(immutableList(immutable)));
        dataSetService.importDataSetDefinitionList(immutableList(immutable));
        assertTrue(dataSetParamMapper.selectListBySetCode("ne3").get(0).getRequired()); // required 預設按必填
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), dataSetMapper.selectByCode("ne3").getStatus()); // status 預設開啟
    }

    @Test
    public void testImportDataSetDefinitions_duplicateCodeInSameBatch() {
        // 同一批裡編碼重複：只匯入第一個；已存在的編碼按批次查詢的結果跳過
        // mock 資料：已有 dup0
        dataSetService.createDataSet(sqlReq("dup0", "select old"));
        // 呼叫：同批 dup1 出現兩次，另含已存在的 dup0
        dataSetService.importDataSetDefinitionList(Arrays.asList(
                sqlDefinition("dup1").setName("第一個").setQuery("select 1"),
                sqlDefinition("dup1").setName("第二個").setQuery("select 2"),
                sqlDefinition("dup0").setName("已存在").setQuery("select new")));

        // 斷言：只匯入第一個 dup1，已存在的 dup0 不覆蓋
        assertEquals("第一個", dataSetMapper.selectByCode("dup1").getName());
        assertEquals("select old", dataSetMapper.selectByCode("dup0").getQuery());
        assertEquals(2, dataSetMapper.selectCount());
    }

    @Test
    public void testImportDataSetDefinitions_sortsAndRequired() {
        // 準備引數
        // 引數、轉換的 sort 亂序、缺失，required 缺失
        AjDataSetDefinitionBO definition = sqlDefinition("ord1").setSourceCode("ds1").setQuery("select 1")
                .setDataSetParams(Arrays.asList(new AjDataSetDefinitionBO.Param().setName("b").setSort(2).setRequired(false),
                        new AjDataSetDefinitionBO.Param().setName("c"), new AjDataSetDefinitionBO.Param().setName("a").setSort(1)))
                .setDataSetTransforms(Arrays.asList(
                        new AjDataSetDefinitionBO.Transform().setType("dict").setTransformScript("{\"y\":{}}").setSort(3),
                        new AjDataSetDefinitionBO.Transform().setType("dict").setTransformScript("{\"x\":{}}").setSort(1)));

        // 呼叫
        dataSetService.importDataSetDefinitionList(Arrays.asList(definition));

        // 斷言
        List<AjDataSetParamDO> params = dataSetParamMapper.selectListBySetCode("ord1");
        assertEquals(Arrays.asList("a", "b", "c"), params.stream().map(AjDataSetParamDO::getName).collect(Collectors.toList())); // 空值排最後
        assertEquals(Arrays.asList(1, 2, 3), params.stream().map(AjDataSetParamDO::getSort).collect(Collectors.toList()));
        assertTrue(params.get(0).getRequired()); // required 缺失按必填
        assertFalse(params.get(1).getRequired());
        List<AjDataSetTransformDO> transforms = dataSetTransformMapper.selectListBySetCode("ord1");
        assertEquals(2, transforms.size());
        assertEquals("dict", transforms.get(0).getType());
        assertEquals("{\"x\":{}}", transforms.get(0).getTransformScript());
        assertEquals(1, transforms.get(0).getSort()); // 按 sort 排序後從 1 重新編號
        assertEquals("{\"y\":{}}", transforms.get(1).getTransformScript());
        assertEquals(2, transforms.get(1).getSort());
        // 匯出的是重新編號後的 sort
        AjDataSetDefinitionBO exported = dataSetService.exportDataSetDefinitionList(Arrays.asList("ord1")).get(0);
        assertEquals(Arrays.asList(1, 2), exported.getDataSetTransforms().stream()
                .map(AjDataSetDefinitionBO.Transform::getSort).collect(Collectors.toList()));
        // 原定義物件不被修改（排序作用在轉換後的請求上）
        assertEquals("b", definition.getDataSetParams().get(0).getName());
    }

    @Test
    public void testImportDataSetDefinitions_invalidDefinition() {
        // 呼叫，並斷言異常：各種不合法的定義都被拒絕
        AjDataSetDefinitionBO noCode = sqlDefinition(null);
        assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(noCode)), AJ_DATA_SET_DEFINITION_INVALID);
        AjDataSetDefinitionBO longCode = sqlDefinition(StrUtil.repeat('c', 51));
        assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(longCode)), AJ_DATA_SET_DEFINITION_INVALID);
        AjDataSetDefinitionBO badType = sqlDefinition("bt").setType("excel");
        assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(badType)), AJ_DATA_SET_DEFINITION_INVALID);
        AjDataSetDefinitionBO badTransform = sqlDefinition("bt2").setDataSetTransforms(Collections.singletonList(
                new AjDataSetDefinitionBO.Transform().setType("python").setTransformScript("x")));
        assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(badTransform)), AJ_DATA_SET_DEFINITION_INVALID);
        AjDataSetDefinitionBO noParamName = sqlDefinition("bt3").setDataSetParams(Collections.singletonList(
                new AjDataSetDefinitionBO.Param().setSampleValue("1")));
        assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(noParamName)), AJ_DATA_SET_DEFINITION_INVALID);
        AjDataSetDefinitionBO badStatus = sqlDefinition("bt4").setStatus(9);
        assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(badStatus)), AJ_DATA_SET_DEFINITION_INVALID);
        // 斷言：不合法的定義都沒有匯入
        assertEquals(0, dataSetMapper.selectCount());
    }

    @Test
    public void testContainsScript() {
        // 準備引數：不含指令碼和含各類指令碼的定義
        AjDataSetDefinitionBO plain = sqlDefinition("a")
                .setDataSetParams(Collections.singletonList(new AjDataSetDefinitionBO.Param().setName("p").setValidationScript(" ")))
                .setDataSetTransforms(Arrays.asList(new AjDataSetDefinitionBO.Transform().setType("dict").setTransformScript("{}"),
                        new AjDataSetDefinitionBO.Transform().setType("js").setTransformScript("")));
        AjDataSetDefinitionBO empty = sqlDefinition("b");
        AjDataSetDefinitionBO js = sqlDefinition("c").setDataSetTransforms(Collections.singletonList(
                new AjDataSetDefinitionBO.Transform().setType("js").setTransformScript("x")));
        AjDataSetDefinitionBO groovy = sqlDefinition("d").setDataSetTransforms(Collections.singletonList(
                new AjDataSetDefinitionBO.Transform().setType("javaBean").setTransformScript("x")));
        AjDataSetDefinitionBO rule = sqlDefinition("e").setDataSetParams(Collections.singletonList(
                new AjDataSetDefinitionBO.Param().setName("p").setValidationScript("x")));
        // 型別是 dict 時指令碼內容不是指令碼
        AjDataSetDefinitionBO dictWithText = sqlDefinition("f").setDataSetTransforms(Collections.singletonList(
                new AjDataSetDefinitionBO.Transform().setType("dict").setTransformScript("x")));

        // 呼叫，並斷言：是否含指令碼的判斷
        assertFalse(dataSetService.containsDataSetDefinitionScript(Arrays.asList(plain, empty, dictWithText)));
        assertTrue(dataSetService.containsDataSetDefinitionScript(Arrays.asList(plain, js)));
        assertTrue(dataSetService.containsDataSetDefinitionScript(Arrays.asList(groovy)));
        assertTrue(dataSetService.containsDataSetDefinitionScript(Arrays.asList(empty, rule)));
        assertFalse(dataSetService.containsDataSetDefinitionScript(null));
        assertFalse(dataSetService.containsDataSetDefinitionScript(Collections.emptyList()));

        // 呼叫，並斷言異常
        // 與匯入同一套驗證：定義不合法、HTTP 資料集的請求資訊不合法時丟擲，不當成「不含指令碼」放行
        assertServiceExceptionCode(() -> dataSetService.containsDataSetDefinitionScript(Arrays.asList(plain, null)), AJ_DATA_SET_DEFINITION_INVALID);
        AjDataSetDefinitionBO badHttp = sqlDefinition("i").setType("http").setQuery("{}");
        assertServiceExceptionCode(() -> dataSetService.containsDataSetDefinitionScript(Arrays.asList(plain, badHttp)), AJ_DATA_SET_HTTP_CONFIG_INVALID);
        assertServiceExceptionCode(() -> dataSetService.importDataSetDefinitionList(Arrays.asList(plain, badHttp)), AJ_DATA_SET_HTTP_CONFIG_INVALID);
        assertEquals(0, dataSetMapper.selectCount());
    }

    /**
     * 同 List.of 的列表：不可變；contains、indexOf 查詢 null 時拋 NullPointerException
     */
    @SafeVarargs
    private static <T> List<T> immutableList(T... elements) {
        List<T> list = Arrays.asList(elements);
        return new AbstractList<T>() {

            @Override
            public T get(int index) {
                return list.get(index);
            }

            @Override
            public int size() {
                return list.size();
            }

            @Override
            public int indexOf(Object o) {
                return list.indexOf(Objects.requireNonNull(o));
            }

            @Override
            public int lastIndexOf(Object o) {
                return list.lastIndexOf(Objects.requireNonNull(o));
            }

            @Override
            public boolean contains(Object o) {
                return indexOf(o) >= 0;
            }

        };
    }

    // ========== 取數：getDataSetDataPage、testDataSet ==========
    // 需要真實 SQL 的用例先呼叫 prepareBizOrderSource()：關係型資料來源 ds1 指向另一個 H2 記憶體庫（MySQL 模式），
    // AjJdbcManager#query 的 Mock 把收到的 SQL 和繫結值交給它執行，並記錄實際執行的 SQL、繫結值

    private static final String H2_URL = "jdbc:h2:mem:ajext;MODE=MySQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1";

    private final List<String> executedSql = new ArrayList<>();
    private final List<List<Object>> executedArgs = new ArrayList<>();

    private AjDataSourceDO source;

    /**
     * 準備外部 H2 的業務表 biz_order：id 1..12，id 是 3 的倍數時 status 為 B，其餘為 A；資料來源 ds1 指向它
     */
    private void prepareBizOrderSource() {
        try (Connection connection = DriverManager.getConnection(H2_URL, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS biz_order");
            statement.execute("CREATE TABLE biz_order (id int primary key, status varchar(10), name varchar(50))");
            for (int i = 1; i <= 12; i++) {
                statement.execute("INSERT INTO biz_order VALUES (" + i + ", '" + (i % 3 == 0 ? "B" : "A") + "', 'n" + i + "')");
            }
        } catch (SQLException ex) {
            throw new IllegalStateException(ex);
        }
        useSource("mysql", H2_URL);
        when(jdbcManager.query(any(), any(), any(BoundSql.class), any())).thenAnswer(invocation -> {
            BoundSql boundSql = invocation.getArgument(2);
            executedSql.add(boundSql.getSql());
            executedArgs.add(AjSqlTemplate.getArgs(boundSql));
            return queryH2(boundSql, invocation.getArgument(3));
        });
    }

    /**
     * 不需要真實執行 SQL 時：資料來源 ds1 是 MySQL，查詢直接返回給定的行
     */
    private void prepareSqlSource(List<JSONObject> rows) {
        useSource("mysql", "jdbc:mysql://h:3306/d");
        when(jdbcManager.query(any(), any(), any(BoundSql.class), any())).thenAnswer(invocation -> {
            BoundSql boundSql = invocation.getArgument(2);
            executedSql.add(boundSql.getSql());
            executedArgs.add(AjSqlTemplate.getArgs(boundSql));
            return rows;
        });
    }

    private void useSource(String type, String jdbcUrl) {
        source = new AjDataSourceDO().setCode("ds1").setName("業務庫").setType(type).setConfig(jdbcConfig(jdbcUrl));
        source.setId(1L);
        when(dataSourceService.getRequiredDataSourceByCode("ds1")).thenReturn(source);
    }

    /**
     * 關係型資料來源的連線配置 JSON
     */
    static String jdbcConfig(String jdbcUrl) {
        JSONObject config = new JSONObject();
        config.put("driverName", "x.Driver");
        config.put("jdbcUrl", jdbcUrl);
        config.put("username", "u");
        config.put("password", "p");
        return config.toJSONString();
    }

    /**
     * 在外部 H2 執行語句，同 AjJdbcManager：columns 不為 null 時寫入結果集的列名
     */
    private static List<JSONObject> queryH2(BoundSql boundSql, List<String> columns) throws SQLException {
        try (Connection connection = DriverManager.getConnection(H2_URL, "sa", "");
             PreparedStatement statement = connection.prepareStatement(boundSql.getSql())) {
            AjSqlTemplate.bind(statement, boundSql);
            return readH2Rows(statement, columns);
        }
    }

    private static List<JSONObject> readH2Rows(PreparedStatement statement, List<String> columns) throws SQLException {
        try (ResultSet rs = statement.executeQuery()) {
            ResultSetMetaData metaData = rs.getMetaData();
            for (int i = 1; columns != null && i <= metaData.getColumnCount(); i++) {
                columns.add(metaData.getColumnLabel(i));
            }
            List<JSONObject> rows = new ArrayList<>();
            while (rs.next()) {
                JSONObject row = new JSONObject();
                for (int i = 1; i <= metaData.getColumnCount(); i++) {
                    row.put(metaData.getColumnLabel(i), rs.getObject(i));
                }
                rows.add(row);
            }
            return rows;
        }
    }

    private void createDataSet(AjDataSetSaveReqVO reqVO) {
        grantScriptPermission(true);
        dataSetService.createDataSet(reqVO);
        grantScriptPermission(false);
    }

    private static Map<String, Object> ctx(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    // ========== 完整鏈路：關係型資料來源 ==========

    @Test
    public void testGetData_mysqlSource_fullChain() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立帶引數、dict 轉換的資料集 q1
        AjDataSetSaveReqVO reqVO = sqlReq("q1", "select id, status, name from biz_order where status = '${status}' and id < ${maxId} order by id");
        reqVO.setParams(params(param("status", "A", null), param("maxId", "100", null)));
        reqVO.setTransforms(transforms(transform("dict", "{\"status\":{\"A\":\"正常\",\"B\":\"異常\"}}")));
        createDataSet(reqVO);

        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("q1", ctx("status", "A", "maxId", 9));

        // 斷言：只取到 id < 9 且 status 為 A 的 6 行，status 經字典轉成中文
        assertEquals(0, result.getTotal());
        assertEquals(6, result.getList().size()); // id 1..8 中 status = A：1 2 4 5 7 8
        assertEquals("正常", result.getList().get(0).getString("status"));
        assertEquals(1, result.getList().get(0).getIntValue("id"));
        assertEquals(8, result.getList().get(5).getIntValue("id"));
        // 實際執行的是繫結引數的 SQL：引號裡的引數按字串、數字按數字繫結
        assertEquals(Collections.singletonList("select id, status, name from biz_order where status = ? and id < ? order by id"), executedSql);
        assertEquals(Collections.singletonList(Arrays.asList("A", 9)), executedArgs);
        verify(jdbcManager).query(eq(1L), any(), any(BoundSql.class), any());
    }

    @Test
    public void testGetData_paramValuesBound_structureUnchanged() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // 與源的差異：引數值作為繫結值，含引號、註解符、分號也不改變語句結構（匿名分享同樣如此）
        // mock 資料：建立資料集 q2
        createDataSet(sqlReq("q2", "select * from biz_order where status = '${status}'"));

        // 呼叫，並斷言
        assertEquals(0, dataSetService.getDataSetDataPage("q2", ctx("status", "A' or '1'='1")).getList().size());
        assertEquals(0, dataSetService.getDataSetDataPage("q2", ctx("status", "A'; drop table biz_order; -- ")).getList().size());
        assertEquals(8, dataSetService.getDataSetDataPage("q2", ctx("status", "A")).getList().size());
        assertEquals("select * from biz_order where status = ?", executedSql.get(0));
        assertEquals(Collections.singletonList("A' or '1'='1"), executedArgs.get(0));
        // 不限制引數值長度
        assertEquals(0, dataSetService.getDataSetDataPage("q2", ctx("status", cn.hutool.core.util.StrUtil.repeat('a', 600))).getList().size());
    }

    @Test
    public void testGetData_outsideQuoteParamsBound() {
        // mock 方法：資料來源查詢返回空結果
        prepareSqlSource(new ArrayList<>());
        // mock 資料：建立資料集 q3
        createDataSet(sqlReq("q3", "select * from biz_order where id = ${id}"));

        // 呼叫
        dataSetService.getDataSetDataPage("q3", ctx("id", "1 or 1=1"));
        dataSetService.getDataSetDataPage("q3", ctx("id", "5"));

        // 斷言：引號外的引數也是繫結值，數字串按數字繫結
        assertEquals(Arrays.asList("select * from biz_order where id = ?", "select * from biz_order where id = ?"), executedSql);
        assertEquals(Arrays.asList(Collections.singletonList("1 or 1=1"), Collections.singletonList(5L)), executedArgs);
    }

    @Test
    public void testGetData_outsideQuoteParams_onH2() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立資料集 q3：數字、in 列表
        createDataSet(sqlReq("q3", "select id from biz_order where id <= ${max} and id in (${ids}) order by id"));

        // 呼叫，並斷言：in (${ids}) 的逗號字串（同源文字替換的列表寫法）拆成多個繫結值
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("q3", ctx("max", 5, "ids", "1,3,7"));
        assertEquals(Arrays.asList(1, 3), CollectionUtils.convertList(result.getList(), row -> row.getIntValue("id")));
        assertEquals("select id from biz_order where id <= ? and id in (?, ?, ?) order by id", executedSql.get(0));
        // 集合（如前端多選傳陣列）同樣展開
        result = dataSetService.getDataSetDataPage("q3", ctx("max", "12", "ids", Arrays.asList(2, "6")));
        assertEquals(Arrays.asList(2, 6), CollectionUtils.convertList(result.getList(), row -> row.getIntValue("id")));
    }

    @Test
    public void testGetData_missingParamFollowsSource_null() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立資料集 q4
        createDataSet(sqlReq("q4", "select * from biz_order where id = ${id} or name = '${id}'"));

        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("q4", null);

        // 斷言：同源結果不變，缺失的引數引號外為 NULL 關鍵字，引號裡繫結文字 null
        assertEquals(0, result.getList().size());
        assertEquals("select * from biz_order where id = NULL or name = ?", executedSql.get(0));
        assertEquals(Collections.singletonList(Collections.singletonList("null")), executedArgs);
    }

    @Test
    public void testGetData_dynamicTableAndColumn_onlyBoundValues() {
        // mock 方法：資料來源查詢返回空結果
        prepareSqlSource(new ArrayList<>());
        // mock 資料：建立資料集 q5
        createDataSet(sqlReq("q5", "select id from ${tbl} order by ${col} desc limit 1"));

        // 呼叫
        dataSetService.getDataSetDataPage("q5", ctx("tbl", "biz_order where 1=1", "col", "id"));

        // 斷言：與源的差異，訪問者傳來的引數值不能決定表名、列名，只是繫結值（資料庫報語法錯誤）
        assertEquals("select id from ? order by ? desc limit 1", executedSql.get(0));
        assertEquals(Arrays.asList("biz_order where 1=1", "id"), executedArgs.get(0));
    }

    @Test
    public void testGetData_scriptFragment_likeAjDoc() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：同原版文件「不傳參則查詢全部」：驗證指令碼按引數返回 where 條件或空串；另一個引數用指令碼限定排序列。
        // 兩個引數的型別都宣告為 sql
        AjDataSetSaveReqVO reqVO = sqlReq("q13", "select id from biz_order ${cond} order by ${col} desc");
        reqVO.setParams(params(param("cond", "", RULE).setType("sql"), param("col", "id", RULE_2).setType("SQL")));
        createDataSet(reqVO);
        // mock 方法：有值時返回帶引數的條件片段，沒有值時返回空串；排序列只允許 id
        when(scriptExecutor.validateParam(eq(RULE), sampleItem("B"))).thenReturn("where status = '${cond}'");
        when(scriptExecutor.validateParam(eq(RULE), sampleItem(""))).thenReturn("");
        when(scriptExecutor.validateParam(eq(RULE_2), any())).thenReturn("id");

        // 呼叫，並斷言：片段是指令碼給出的語句結構，片段裡的引數取訪問者的原始值繫結
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("q13", ctx("cond", "B", "col", "name"));
        assertEquals(4, result.getList().size());
        assertEquals(12, result.getList().get(0).getIntValue("id"));
        assertEquals("select id from biz_order where status = ? order by id desc", executedSql.get(0));
        assertEquals(Collections.singletonList("B"), executedArgs.get(0));
        assertEquals(12, dataSetService.getDataSetDataPage("q13", ctx("col", "x")).getList().size());
        assertEquals("select id from biz_order  order by id desc", executedSql.get(1));
    }

    @Test
    public void testGetData_scriptValueWithoutSqlType_bound() {
        // mock 方法：資料來源查詢返回空結果
        prepareSqlSource(new ArrayList<>());
        // mock 資料：同樣的寫法，引數型別沒有宣告為 sql
        AjDataSetSaveReqVO reqVO = sqlReq("q15", "select id from biz_order ${cond}");
        reqVO.setParams(params(param("cond", "", RULE)));
        createDataSet(reqVO);
        // mock 方法：驗證指令碼原樣返回訪問者傳來的值（常見的「驗證後返回」寫法）
        when(scriptExecutor.validateParam(eq(RULE), any())).thenAnswer(invocation ->
                ((AjScriptExecutor.VerificationParam) invocation.getArgument(1)).getSampleItem());

        // 呼叫
        dataSetService.getDataSetDataPage("q15", ctx("cond", "where 1=1 or 1=1"));

        // 斷言：指令碼返回值只是繫結值，不會成為語句結構
        assertEquals("select id from biz_order ?", executedSql.get(0));
        assertEquals(Collections.singletonList("where 1=1 or 1=1"), executedArgs.get(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"delete from biz_order", "select * from biz_order; drop table biz_order",
            "select * from biz_order for update", "select * from"})
    public void testGetData_sqlNotValidated_passedToDataSourceLikeAj(String sql) {
        // 同源：不驗證語句型別、條數，原樣交給資料來源執行（能否寫入取決於資料來源帳號的許可權、sql.read-only 配置）
        // mock 資料：以引數 sql 為查詢語句建立資料集 q6
        createDataSet(sqlReq("q6", sql));
        // mock 方法：資料來源查詢返回空結果
        prepareSqlSource(new ArrayList<>());

        // 呼叫，並斷言：SQL 原樣交給資料來源執行
        assertTrue(dataSetService.getDataSetDataPage("q6", null).getList().isEmpty());
        assertEquals(Collections.singletonList(sql), executedSql);
    }

    @Test
    public void testGetData_placeholderTemplate_boundWithoutValidation() {
        // mock 資料：建立資料集 q7
        createDataSet(sqlReq("q7", "select ${fn}(1)"));
        // mock 方法：資料來源查詢返回空結果
        prepareSqlSource(new ArrayList<>());

        // 呼叫
        dataSetService.getDataSetDataPage("q7", ctx("fn", "sleep"));

        // 斷言：函式名的位置也只是繫結值，交給資料來源判斷
        assertEquals(Collections.singletonList("select ?(1)"), executedSql);
        assertEquals(Collections.singletonList(Collections.singletonList("sleep")), executedArgs);
    }

    @Test
    public void testGetData_genericJdbcType_executedWithoutDialectCheck() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 方法：資料來源型別改成通用 jdbc
        useSource("jdbc", "jdbc:h2:mem:x");
        // mock 資料：建立資料集 q8
        createDataSet(sqlReq("q8", "select 1"));

        // 呼叫，並斷言：通用 JDBC 型別不檢查方言，SQL 原樣執行
        assertEquals(1, dataSetService.getDataSetDataPage("q8", null).getList().size());
        assertEquals(Collections.singletonList("select 1"), executedSql);
    }

    @Test
    public void testGetData_placeholderSemantics() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立資料集 q12
        createDataSet(sqlReq("q12", "select * from biz_order where id = ${id} or name = '${name}'"));

        // 呼叫，並斷言：與源的差異，引數值裡的 ${} 不再解析，只是普通文字
        assertEquals(1, dataSetService.getDataSetDataPage("q12", ctx("id", "3", "name", "${other}", "other", "n5")).getList().size());
        assertEquals(Arrays.asList(3L, "${other}"), executedArgs.get(0));
        assertEquals(0, dataSetService.getDataSetDataPage("q12", ctx("id", null, "name", "${x")).getList().size());
        // 呼叫，並斷言異常：SQL 裡的佔位符沒有閉合時引數替換不完整
        createDataSet(sqlReq("q14", "select * from biz_order where id = ${id"));
        assertServiceException(() -> dataSetService.getDataSetDataPage("q14", ctx("id", "1")), AJ_DATA_SET_PARAM_INCOMPLETE);
        assertEquals(2, executedSql.size());
    }

    @Test
    public void testGetData_notExistsAndBlankCode() {
        // 呼叫，並斷言：編碼不存在拋異常，空白、空編碼返回空結果
        assertServiceException(() -> dataSetService.getDataSetDataPage("none", null), AJ_DATA_SET_NOT_EXISTS);
        PageResult<JSONObject> empty = dataSetService.getDataSetDataPage("  ", null);
        assertEquals(0, empty.getTotal());
        assertTrue(empty.getList().isEmpty());
        assertTrue(dataSetService.getDataSetDataPage(null, null).getList().isEmpty());
    }

    @Test
    public void testGetData_disabledDataSetAndDataSource_stillReturnData() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // 源 getData 用 selectOne 按編碼取，不檢查 enable_flag / status：禁用的資料集、關閉的資料來源仍可取數
        // mock 資料：建立關閉狀態的資料集 q9，並把資料來源也置為關閉
        AjDataSetSaveReqVO reqVO = sqlReq("q9", "select id from biz_order where id = 1");
        reqVO.setStatus(cn.iocoder.yudao.framework.common.enums.CommonStatusEnum.DISABLE.getStatus());
        createDataSet(reqVO);
        source.setStatus(cn.iocoder.yudao.framework.common.enums.CommonStatusEnum.DISABLE.getStatus());

        // 斷言：資料集確為關閉狀態，取數仍返回資料
        assertEquals(cn.iocoder.yudao.framework.common.enums.CommonStatusEnum.DISABLE.getStatus(),
                dataSetMapper.selectByCode("q9").getStatus());
        assertEquals(1, dataSetService.getDataSetDataPage("q9", null).getList().size());
    }

    @Test
    public void testGetData_dataSourceMissing() {
        // mock 資料：建立資料集 q10
        createDataSet(sqlReq("q10", "select 1"));
        // mock 方法
        // 資料集建立之後，引用的資料來源被刪除
        when(dataSourceService.getRequiredDataSourceByCode("ds1")).thenThrow(
                cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception(AJ_DATA_SOURCE_NOT_EXISTS));

        // 呼叫，並斷言異常
        assertServiceException(() -> dataSetService.getDataSetDataPage("q10", null), AJ_DATA_SOURCE_NOT_EXISTS);
    }

    @Test
    public void testGetData_doesNotMutateCallerContext() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立帶引數驗證規則的資料集 q11
        AjDataSetSaveReqVO reqVO = sqlReq("q11", "select * from biz_order where id = ${id}");
        reqVO.setParams(params(param("id", "1", RULE)));
        createDataSet(reqVO);
        // mock 方法：引數驗證指令碼把 3 轉成 4
        when(scriptExecutor.validateParam(eq(RULE), sampleItem("3"))).thenReturn("4");
        // 準備引數：呼叫方的上下文
        Map<String, Object> context = ctx("id", "3");

        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("q11", context);

        // 斷言：取數用了 JS 返回的替換值，呼叫方的上下文沒被修改
        assertEquals(4, result.getList().get(0).getIntValue("id")); // 用了 JS 返回的替換值
        assertEquals("3", context.get("id"));
    }

    // ========== 分頁 ==========

    @Test
    public void testGetData_mysqlPaging_countAndLimit() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立資料集 p1
        createDataSet(sqlReq("p1", "select id from biz_order order by id"));

        // 呼叫：第 2 頁、每頁 5 條（pageNo、pageSize 可以是數字或字串）
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("p1", ctx("pageNo", 2, "pageSize", "5"));

        // 斷言：總數、當頁資料，以及先 count 再 limit 的兩條 SQL
        assertEquals(12, result.getTotal());
        assertEquals(5, result.getList().size());
        assertEquals(6, result.getList().get(0).getIntValue("id"));
        assertEquals(10, result.getList().get(4).getIntValue("id"));
        assertEquals(2, executedSql.size());
        assertTrue(executedSql.get(0).startsWith("select count(1) as count from ("), executedSql.get(0));
        assertTrue(executedSql.get(0).endsWith(") as gaeaExecute"), executedSql.get(0));
        assertTrue(executedSql.get(1).endsWith("limit 5,5"), executedSql.get(1));
    }

    @Test
    public void testGetData_mysqlPaging_lastPage() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立資料集 p2
        createDataSet(sqlReq("p2", "select id from biz_order order by id"));

        // 呼叫：第 3 頁、每頁 5 條
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("p2", ctx("pageNo", "3", "pageSize", 5));

        // 斷言：總數 12，最後一頁只有 2 條
        assertEquals(12, result.getTotal());
        assertEquals(2, result.getList().size());
        assertTrue(executedSql.get(1).endsWith("limit 10,5"), executedSql.get(1));
    }

    @Test
    public void testGetData_noPagingWhenOnlyOneKey() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立資料集 p3
        createDataSet(sqlReq("p3", "select id from biz_order order by id"));

        // 呼叫，並斷言：pageNo、pageSize 缺一個（或 pageSize 不是數字）時不分頁，返回全部 12 行
        assertEquals(12, dataSetService.getDataSetDataPage("p3", ctx("pageNo", 1)).getList().size());
        assertEquals(12, dataSetService.getDataSetDataPage("p3", ctx("pageSize", 5)).getList().size());
        assertEquals(12, dataSetService.getDataSetDataPage("p3", ctx("pageSize", "abc")).getList().size());
        // 只認 pageNo：舊的 pageNumber 不是分頁引數
        assertEquals(12, dataSetService.getDataSetDataPage("p3", ctx("pageNumber", 2, "pageSize", 5)).getList().size());
        // 斷言：共執行 4 次查詢，SQL 都沒有分頁包裝
        assertEquals(4, executedSql.size());
        assertTrue(executedSql.stream().noneMatch(sql -> sql.contains("gaeaExecute") || sql.contains("limit")));
        assertEquals(0, dataSetService.getDataSetDataPage("p3", null).getTotal());
    }

    @Test
    public void testGetData_pagingParamsMustBePositiveIntegers() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立資料集 p4
        createDataSet(sqlReq("p4", "select id from biz_order order by id"));
        // 準備引數：sql.max-rows 設為 100
        properties.getSql().setMaxRows(100);

        // 呼叫，並斷言異常：各種非法的 pageNo、pageSize 都報分頁引數不合法
        for (Object[] bad : new Object[][]{{0, 5}, {-1, 5}, {1, 0}, {1, -5}, {"abc", 5}, {1, "x"}, {"1.5", 5}, {1, 2.5},
                {"", 5}, {1, 101}, {1, "1000000"}, {null, 5}, {"99999999999", 5}, {" ", " "}, {"1e2", 5}}) {
            assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("p4", ctx("pageNo", bad[0], "pageSize", bad[1])), AJ_DATA_SET_PAGE_INVALID);
        }
        // 斷言：沒有執行任何查詢
        assertTrue(executedSql.isEmpty(), "引數不合法時不能執行任何查詢：" + executedSql);
        // 呼叫，並斷言
        // pageSize 恰好等於 max-rows：允許；整數值的 Double、帶空格的數字也認
        assertEquals(12, dataSetService.getDataSetDataPage("p4", ctx("pageNo", 1, "pageSize", 100)).getTotal());
        assertEquals(5, dataSetService.getDataSetDataPage("p4", ctx("pageNo", " 1 ", "pageSize", 5.0)).getList().size());
        // 預設不限制 max-rows（同源）：pageSize 不設上限
        properties.getSql().setMaxRows(0);
        assertEquals(12, dataSetService.getDataSetDataPage("p4", ctx("pageNo", 1, "pageSize", 1000000)).getList().size());
    }

    @Test
    public void testGetData_pagingNotSupportedForOtherRelationalTypes() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立資料集 p5
        createDataSet(sqlReq("p5", "select id from biz_order order by id"));
        // 準備引數：MySQL、PostgreSQL、Oracle、SAP HANA、SQL Server、人大金倉、openGauss、達夢之外的關係型資料來源（其餘分頁見本類的 ProTest）
        String[] types = {"kudu_impala", "jdbc", "tdengine"};

        // 呼叫，並斷言異常：帶分頁引數拋錯，且不執行任何查詢
        for (String type : types) {
            useSource(type, "jdbc:" + type + "://h/db");
            assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("p5", ctx("pageNo", 1, "pageSize", 5)), AJ_DATA_SET_PAGE_NOT_SUPPORTED);
        }
        verify(jdbcManager, never()).query(any(), any(), any(BoundSql.class), any());
        // 呼叫，並斷言：不帶分頁引數時正常；SQL Server、人大金倉、openGauss、達夢支援分頁，不分頁時同樣按原 SQL 取數
        for (String type : ArrayUtil.append(types, "mssqlserver", "Kingbase", "openGauss", "dameng")) {
            useSource(type, "jdbc:" + type + "://h/db");
            assertEquals(12, dataSetService.getDataSetDataPage("p5", null).getList().size(), type);
        }
    }

    @Test
    public void testGetData_pagingSqlWithTrailingLineComment() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立 SQL 以行註解結尾的資料集 p6
        // 末尾的行註解不能吞掉後面的 limit 與右括號
        createDataSet(sqlReq("p6", "select id from biz_order order by id -- 末尾註解"));

        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("p6", ctx("pageNo", 1, "pageSize", 3));

        // 斷言：總數和當頁行數正確
        assertEquals(12, result.getTotal());
        assertEquals(3, result.getList().size());
    }

    // ========== 分頁且要求真實總數：getDataSetDataPageWithTotal（上游跟進 UP-F23） ==========

    @Test
    public void testGetDataPageWithTotal_pagesMatchFullData() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立按 status 動態過濾的資料集 pt1
        AjDataSetSaveReqVO reqVO = sqlReq("pt1", "select id, status from biz_order where status = '${status}' order by id");
        reqVO.setParams(params(param("status", "A", null)));
        createDataSet(reqVO);
        // 準備引數：不分頁取到的全部行
        List<Integer> fullIds = CollectionUtils.convertList(dataSetService.getDataSetDataPage("pt1", ctx("status", "A")).getList(),
                row -> row.getIntValue("id"));
        assertEquals(8, fullIds.size());

        // 呼叫：每頁 3 條，逐頁取到第 3 頁
        List<Integer> pagedIds = new ArrayList<>();
        for (int pageNo = 1; pageNo <= 3; pageNo++) {
            PageResult<JSONObject> page = dataSetService.getDataSetDataPageWithTotal("pt1",
                    ctx("status", "A", "pageNo", pageNo, "pageSize", 3));
            // 斷言：每頁的總數都等於不分頁的行數，當頁 3、3、2 條
            assertEquals(fullIds.size(), page.getTotal());
            assertEquals(pageNo < 3 ? 3 : 2, page.getList().size());
            pagedIds.addAll(CollectionUtils.convertList(page.getList(), row -> row.getIntValue("id")));
        }
        // 斷言：逐頁拼起來與不分頁的行完全一致（同順序、不重複、不遺漏）
        assertEquals(fullIds, pagedIds);
        // 斷言：資料庫分頁，先 count 再 limit
        assertTrue(executedSql.get(executedSql.size() - 2).startsWith("select count(1) as count from ("));
        assertTrue(executedSql.get(executedSql.size() - 1).endsWith("limit 6,3"), executedSql.get(executedSql.size() - 1));

        // 呼叫，並斷言：頁碼超出時空頁，總數不變
        PageResult<JSONObject> beyond = dataSetService.getDataSetDataPageWithTotal("pt1", ctx("status", "A", "pageNo", 4, "pageSize", 3));
        assertEquals(8, beyond.getTotal());
        assertTrue(beyond.getList().isEmpty());
        // 呼叫，並斷言：動態過濾換條件，總數隨條件變化；沒有匹配時空頁、總數 0
        assertEquals(4, dataSetService.getDataSetDataPageWithTotal("pt1", ctx("status", "B", "pageNo", 1, "pageSize", 3)).getTotal());
        PageResult<JSONObject> none = dataSetService.getDataSetDataPageWithTotal("pt1", ctx("status", "C", "pageNo", 1, "pageSize", 3));
        assertEquals(0, none.getTotal());
        assertTrue(none.getList().isEmpty());
        // 呼叫，並斷言：資料集編碼為空時返回空資料
        assertEquals(0, dataSetService.getDataSetDataPageWithTotal(" ", ctx("pageNo", 1, "pageSize", 3)).getTotal());
    }

    @Test
    public void testGetDataPageWithTotal_pageParamsRequired() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立資料集 pt2
        createDataSet(sqlReq("pt2", "select id from biz_order order by id"));
        // 準備引數：sql.max-rows 設為 5
        properties.getSql().setMaxRows(5);

        // 呼叫，並斷言異常：缺 pageNo、pageSize（或只帶一個）時報分頁引數不合法，不按全部資料返回
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPageWithTotal("pt2", null), AJ_DATA_SET_PAGE_INVALID);
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPageWithTotal("pt2", ctx("pageNo", 1)), AJ_DATA_SET_PAGE_INVALID);
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPageWithTotal("pt2", ctx("pageSize", 3)), AJ_DATA_SET_PAGE_INVALID);
        // 取值規則同普通分頁：非正整數、超過 max-rows
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPageWithTotal("pt2", ctx("pageNo", 0, "pageSize", 3)), AJ_DATA_SET_PAGE_INVALID);
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPageWithTotal("pt2", ctx("pageNo", 1, "pageSize", 6)), AJ_DATA_SET_PAGE_INVALID);
        // 斷言：沒有執行任何查詢
        assertTrue(executedSql.isEmpty(), "引數不合法時不能執行任何查詢：" + executedSql);
        // 呼叫，並斷言：pageSize 恰好等於 max-rows 時允許
        assertEquals(12, dataSetService.getDataSetDataPageWithTotal("pt2", ctx("pageNo", "1", "pageSize", "5")).getTotal());
    }

    @Test
    public void testGetDataPageWithTotal_pageParamsRemovedByBeforeTransform() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立帶前置處理的資料集 pt3，前置處理去掉了分頁引數
        AjDataSetSaveReqVO reqVO = sqlReq("pt3", "select id from biz_order order by id");
        reqVO.setTransforms(transforms(transform("js", "function dataTransform(p){return {};}")
                .setStage("before")));
        createDataSet(reqVO);
        when(scriptExecutor.transformParams(eq(false), anyString(), any())).thenReturn(new HashMap<>());

        // 呼叫，並斷言異常：前置處理之後沒有分頁引數，不按全部資料返回
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPageWithTotal("pt3", ctx("pageNo", 1, "pageSize", 3)),
                AJ_DATA_SET_PAGE_INVALID);
        assertTrue(executedSql.isEmpty(), executedSql.toString());
    }

    @Test
    public void testGetDataPageWithTotal_httpAndElasticsearchSqlNotSupported() {
        // mock 資料：HTTP 資料來源、Elasticsearch SQL 資料來源上的資料集，以及 HTTP 資料集
        useHttpSource("http", JSON.parseObject("{\"apiUrl\":\"https://gw.example.com/x\",\"method\":\"GET\",\"header\":\"\",\"body\":\"\"}"));
        createDataSet(sqlReq("pt4", "{\"query\":\"select 1\"}"));
        createDataSet(httpReq("pt5", "{\"apiUrl\":\"http://h/x\",\"method\":\"GET\"}"));

        // 呼叫，並斷言異常：都報不支援分頁，不對上游發請求
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPageWithTotal("pt4", ctx("pageNo", 1, "pageSize", 5)),
                AJ_DATA_SET_PAGE_NOT_SUPPORTED);
        useHttpSource("elasticsearch_sql", JSON.parseObject("{\"apiUrl\":\"http://es.example.com:9200/_sql\",\"method\":\"POST\","
                + "\"header\":\"\",\"body\":\"\"}"));
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPageWithTotal("pt4", ctx("pageNo", 1, "pageSize", 5)),
                AJ_DATA_SET_PAGE_NOT_SUPPORTED);
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPageWithTotal("pt5", ctx("pageNo", 1, "pageSize", 5)),
                AJ_DATA_SET_PAGE_NOT_SUPPORTED);
        verify(httpExecutor, never()).execute(anyString(), anyString(), any(), any());
        verify(httpExecutor, never()).execute(anyString(), anyString(), any(), any(), any());
    }

    @Test
    public void testGetDataPageWithTotal_executorPageNotTruncatedAgain() {
        // mock 資料：MongoDB 資料來源，執行器已按分頁返回當頁 2 行、總數 25
        AjDataSourceDO mongo = new AjDataSourceDO().setCode("ds2").setName("文件庫").setType("mongodb")
                .setConfig("{\"connectUrl\":\"mongodb://h:27017\",\"database\":\"report\",\"username\":\"\",\"password\":\"\"}");
        mongo.setId(2L);
        when(dataSourceService.getRequiredDataSourceByCode("ds2")).thenReturn(mongo);
        List<JSONObject> rows = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            JSONObject row = new JSONObject();
            row.put("name", "n" + i);
            rows.add(row);
        }
        when(mongoExecutor.query(any(AjMongoConnectionConfig.class), anyString(), any(), any()))
                .thenReturn(new PageResult<>(rows, 25L));
        AjDataSetSaveReqVO reqVO = sqlReq("pt6", "{\"collection\":\"orders\"}");
        reqVO.setSourceCode("ds2");
        createDataSet(reqVO);

        // 呼叫：第 13 頁、每頁 2 條
        PageResult<JSONObject> result = dataSetService.getDataSetDataPageWithTotal("pt6", ctx("pageNo", 13, "pageSize", 2));

        // 斷言：執行器收到解析後的分頁引數；當頁行、總數原樣返回，不再按頁碼擷取
        ArgumentCaptor<PageParam> page = ArgumentCaptor.forClass(PageParam.class);
        verify(mongoExecutor).query(any(AjMongoConnectionConfig.class), anyString(), any(), page.capture());
        assertEquals(13, page.getValue().getPageNo());
        assertEquals(2, page.getValue().getPageSize());
        assertEquals(25L, result.getTotal());
        assertEquals(2, result.getList().size());
        assertEquals("n0", result.getList().get(0).getString("name"));
    }

    // ========== 引數驗證（JS） ==========

    @Test
    public void testGetData_paramVerification() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立資料集 v1，status 引數帶驗證規則，other 引數不帶
        AjDataSetSaveReqVO reqVO = sqlReq("v1", "select * from biz_order where status = '${status}'");
        reqVO.setParams(params(param("status", "A", RULE), param("other", "x", null)));
        createDataSet(reqVO);

        // 呼叫，並斷言：驗證指令碼不同返回值的處理
        // 透過：只有驗證規則非空的引數才會呼叫指令碼
        when(scriptExecutor.validateParam(eq(RULE), sampleItem("A"))).thenReturn(true);
        assertEquals(8, dataSetService.getDataSetDataPage("v1", ctx("status", "A")).getList().size());
        verify(scriptExecutor, times(1)).validateParam(anyString(), any());

        // 不透過
        when(scriptExecutor.validateParam(eq(RULE), sampleItem("B"))).thenReturn(false);
        assertServiceException(() -> dataSetService.getDataSetDataPage("v1", ctx("status", "B")), AJ_DATA_SET_PARAM_VERIFY_FAILED);

        // 返回字串：替換引數值（引號裡的引數繫結替換值）
        when(scriptExecutor.validateParam(eq(RULE), sampleItem("x"))).thenReturn("B");
        assertEquals(4, dataSetService.getDataSetDataPage("v1", ctx("status", "x")).getList().size());
        assertEquals(Collections.singletonList("B"), executedArgs.get(executedArgs.size() - 1));

        // 返回 null：按不透過處理
        when(scriptExecutor.validateParam(eq(RULE), sampleItem("n"))).thenReturn(null);
        assertServiceException(() -> dataSetService.getDataSetDataPage("v1", ctx("status", "n")), AJ_DATA_SET_PARAM_VERIFY_FAILED);

        // 未提供的引數：驗證收到空串
        when(scriptExecutor.validateParam(eq(RULE), sampleItem(""))).thenReturn(true);
        assertEquals(0, dataSetService.getDataSetDataPage("v1", ctx()).getList().size()); // 替換為 'null'
        verify(scriptExecutor).validateParam(eq(RULE), sampleItem(""));
    }

    @Test
    public void testGetData_nullContext_replacedValueKept() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // 呼叫方沒傳引數（Excel 等傳 null）：按空引數處理，JS 驗證返回的替換值仍用於引數替換
        // mock 資料：建立資料集 v3
        AjDataSetSaveReqVO reqVO = sqlReq("v3", "select * from biz_order where status = '${status}'");
        reqVO.setParams(params(param("status", "A", RULE)));
        createDataSet(reqVO);
        // mock 方法：驗證指令碼對空串返回 B
        when(scriptExecutor.validateParam(eq(RULE), sampleItem(""))).thenReturn("B");

        // 呼叫，並斷言
        assertEquals(4, dataSetService.getDataSetDataPage("v3", null).getList().size());
        assertEquals("select * from biz_order where status = ?", executedSql.get(0));
        assertEquals(Collections.singletonList("B"), executedArgs.get(0));
        verify(scriptExecutor).validateParam(eq(RULE), sampleItem(""));
    }

    @Test
    public void testGetData_replacedValueInQuotesBound() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立資料集 v2
        AjDataSetSaveReqVO reqVO = sqlReq("v2", "select * from biz_order where status = '${status}'");
        reqVO.setParams(params(param("status", "A", RULE)));
        createDataSet(reqVO);
        // mock 方法：驗證指令碼返回帶引號的字串
        when(scriptExecutor.validateParam(eq(RULE), any())).thenReturn("A' or '1'='1");

        // 呼叫，並斷言：引號裡的引數即使來自指令碼，也只是繫結值
        assertEquals(0, dataSetService.getDataSetDataPage("v2", ctx("status", "A")).getList().size());
        assertEquals("select * from biz_order where status = ?", executedSql.get(0));
        assertEquals(Collections.singletonList("A' or '1'='1"), executedArgs.get(0));
    }

    // ========== 資料轉換 ==========

    @Test
    public void testTransform_dict() {
        // mock 資料：建立帶 dict 轉換的資料集 t1
        AjDataSetSaveReqVO reqVO = sqlReq("t1", "select 1");
        reqVO.setTransforms(transforms(
                transform("dict", "{\"status\":{\"A\":\"正常\",\"B\":\"\"},\"code\":{\"1\":\"一\",\"2\":\"二\"},\"gone\":{\"x\":\"y\"}}")));
        createDataSet(reqVO);
        // mock 方法：資料來源返回三行，覆蓋命中、顯示值空白、未命中、null 值
        JSONObject row1 = JSON.parseObject("{\"status\":\"A\",\"code\":1,\"name\":\"n\"}");
        JSONObject row2 = JSON.parseObject("{\"status\":\"B\",\"code\":3,\"name\":\"m\"}");
        JSONObject row3 = new JSONObject();
        row3.put("status", null);
        row3.put("code", 2);
        prepareSqlSource(new ArrayList<>(Arrays.asList(row1, row2, row3)));

        // 呼叫
        List<JSONObject> data = dataSetService.getDataSetDataPage("t1", null).getList();

        // 斷言：dict 轉換逐欄位的結果
        assertEquals("正常", data.get(0).getString("status")); // 命中
        assertEquals("一", data.get(0).getString("code")); // 數字值按 toString 匹配鍵
        assertEquals("n", data.get(0).getString("name")); // 未配置欄位不變
        assertEquals("B", data.get(1).getString("status")); // 顯示值空白：保持原值
        assertEquals(3, data.get(1).getIntValue("code")); // 未命中：保持原值
        assertNull(data.get(2).get("status")); // null 值：保持
        assertEquals("二", data.get(2).getString("code"));
        assertFalse(data.get(0).containsKey("gone"));
    }

    @Test
    public void testTransform_dictMappingResolvedLazilyLikeAj() {
        // 呼叫，並斷言
        // 同源 getJSONObject：對映是物件的 JSON 文字也可用；資料裡沒有的欄位，對映格式不對也不報錯
        JSONObject row = JSON.parseObject("{\"s\":\"A\"}");
        List<JSONObject> data = AjDataSetServiceImpl.transformDict(
                "{\"s\":\"{\\\"A\\\":\\\"正常\\\"}\",\"gone\":\"x\"}", new ArrayList<>(Collections.singletonList(row)));
        assertEquals("正常", data.get(0).getString("s"));
        // 同遷移前 fastjson 1.x API：整體、對映的 JSON 文字都可以是鍵不帶引號、單引號的寬鬆寫法
        row = JSON.parseObject("{\"s\":\"active\",\"t\":\"on\"}");
        data = AjDataSetServiceImpl.transformDict("{s:\"{active:'啟用'}\",t:{on:'開'}}",
                new ArrayList<>(Collections.singletonList(row)));
        assertEquals("啟用", data.get(0).getString("s"));
        assertEquals("開", data.get(0).getString("t"));
        // 同 fastjson 1.x API 的 getJSONObject：對映是空串、不分大小寫的 "null" 文字時視為沒有對映，值不變
        row = JSON.parseObject("{\"s\":\"A\",\"t\":\"B\",\"u\":\"C\",\"v\":\"D\"}");
        data = AjDataSetServiceImpl.transformDict("{\"s\":\"NULL\",\"t\":\"null\",\"u\":\"Null\",\"v\":\"\"}",
                new ArrayList<>(Collections.singletonList(row)));
        assertEquals("{\"s\":\"A\",\"t\":\"B\",\"u\":\"C\",\"v\":\"D\"}", JSON.toJSONString(data.get(0)));

        // 呼叫，並斷言異常
        // 資料裡出現的欄位，對映不是物件：執行時報配置錯誤
        assertServiceExceptionCode(() -> AjDataSetServiceImpl.transformDict("{\"s\":\"x\"}",
                new ArrayList<>(Collections.singletonList(JSON.parseObject("{\"s\":\"A\"}")))), AJ_DATA_SET_DICT_INVALID);
        assertServiceExceptionCode(() -> AjDataSetServiceImpl.transformDict("{\"s\":\"{active:\"}",
                new ArrayList<>(Collections.singletonList(JSON.parseObject("{\"s\":\"A\"}")))), AJ_DATA_SET_DICT_INVALID);
        // 整體不是 JSON 物件：即使沒有資料也報錯
        assertServiceExceptionCode(() -> AjDataSetServiceImpl.transformDict("not json", new ArrayList<>()), AJ_DATA_SET_DICT_INVALID);
    }

    @Test
    public void testTransform_dictBlankScriptKeepsData() {
        // 準備引數：一行資料
        JSONObject row = JSON.parseObject("{\"a\":1}");
        // 呼叫，並斷言：空白或 null 的字典配置原樣返回資料
        assertSame(row, AjDataSetServiceImpl.transformDict("  ", new ArrayList<>(Arrays.asList(row))).get(0));
        assertSame(row, AjDataSetServiceImpl.transformDict(null, new ArrayList<>(Arrays.asList(row))).get(0));
    }

    @Test
    public void testTransform_dictSkipsNullRowsAndNullData() {
        // JS、Groovy 轉換可能返回含 null 的行：跳過，不空指標
        // 準備引數：一個 null 行和一個正常行
        JSONObject row = JSON.parseObject("{\"s\":\"A\"}");
        // 呼叫
        List<JSONObject> data = AjDataSetServiceImpl.transformDict("{\"s\":{\"A\":\"正常\"}}",
                new ArrayList<>(Arrays.asList(null, row)));
        // 斷言：null 行保留、其餘行正常轉換，資料為 null 時返回 null
        assertNull(data.get(0));
        assertEquals("正常", data.get(1).getString("s"));
        assertNull(AjDataSetServiceImpl.transformDict("{\"s\":{}}", null));
    }

    @Test
    public void testTransform_chainInOrder_jsDictGroovy() {
        // mock 資料：建立 js → dict → groovy 三步轉換的資料集 t2
        AjDataSetSaveReqVO reqVO = sqlReq("t2", "select 1");
        reqVO.setTransforms(transforms(transform("js", "JS1"), transform("dict", "{\"v\":{\"js\":\"字典\"}}"),
                transform("javaBean", "GROOVY1")));
        createDataSet(reqVO);
        // mock 方法：資料來源返回一行；兩個指令碼轉換的 Mock 驗證各自拿到的輸入
        JSONObject original = JSON.parseObject("{\"v\":\"orig\"}");
        prepareSqlSource(new ArrayList<>(Arrays.asList(original)));
        when(scriptExecutor.transformJs(eq("JS1"), any())).thenAnswer(invocation -> {
            List<JSONObject> data = invocation.getArgument(1);
            assertEquals("orig", data.get(0).getString("v")); // 第一個轉換拿到的是原始資料
            return new ArrayList<>(Arrays.asList(JSON.parseObject("{\"v\":\"js\"}")));
        });
        when(scriptExecutor.transformGroovy(eq("GROOVY1"), any())).thenAnswer(invocation -> {
            List<JSONObject> data = invocation.getArgument(1);
            assertEquals("字典", data.get(0).getString("v")); // 經過了前面 js、dict 兩步
            JSONObject row = JSON.parseObject("{\"v\":\"字典\",\"g\":true}");
            return new ArrayList<>(Arrays.asList(row));
        });

        // 呼叫
        List<JSONObject> data = dataSetService.getDataSetDataPage("t2", null).getList();

        // 斷言：最終結果來自 groovy，且 js 先於 groovy 執行
        assertEquals(1, data.size());
        assertTrue(data.get(0).getBooleanValue("g"));
        InOrderCheck.verifyOrder(scriptExecutor);
    }

    /**
     * 驗證 js 先於 groovy 呼叫
     */
    private static final class InOrderCheck {

        static void verifyOrder(cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjScriptExecutor executor) {
            org.mockito.InOrder inOrder = inOrder(executor);
            inOrder.verify(executor).transformJs(eq("JS1"), any());
            inOrder.verify(executor).transformGroovy(eq("GROOVY1"), any());
        }

    }

    @Test
    public void testTransform_blankScriptsSkipped() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：建立 js、javaBean 轉換指令碼都為空的資料集 t3
        AjDataSetSaveReqVO reqVO = sqlReq("t3", "select id from biz_order where id = 1");
        reqVO.setTransforms(transforms(transform("js", ""), transform("javaBean", null)));
        createDataSet(reqVO);

        // 呼叫，並斷言：空指令碼的轉換被跳過，沒有呼叫指令碼執行器
        assertEquals(1, dataSetService.getDataSetDataPage("t3", null).getList().size());
        verifyNoInteractions(scriptExecutor);
    }

    // ========== HTTP 資料集 ==========

    private static String httpConfig(String url, String method, String header, String body) {
        JSONObject config = new JSONObject();
        config.put("apiUrl", url);
        config.put("method", method);
        config.put("header", header);
        config.put("body", body);
        return config.toJSONString();
    }

    @SuppressWarnings("unchecked")
    @Test
    public void testGetData_httpDataSet() {
        // mock 資料：建立 HTTP 資料集 h1，URL、請求頭、請求體裡帶佔位符
        createDataSet(httpReq("h1", httpConfig("http://api.example.com/data?id=${id}", "POST",
                "{\"X-Token\":\"${token}\",\"Accept\":\"application/json\"}", "{\"q\":\"${q}\"}")));
        // mock 方法：HTTP 執行器返回兩行
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("[{\"a\":1},{\"a\":2}]"));

        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("h1", ctx("id", "7", "token", "t-1", "q", "hello"));

        // 斷言：返回兩行，請求的 URL、請求頭、請求體都已替換引數
        assertEquals(2, result.getList().size());
        assertEquals(2, result.getList().get(1).getIntValue("a"));
        ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        verify(httpExecutor).execute(eq("http://api.example.com/data?id=7"), eq("POST"), headers.capture(), eq("{\"q\":\"hello\"}"));
        assertEquals("t-1", headers.getValue().get("X-Token"));
        assertEquals("application/json", headers.getValue().get("Accept"));
        // HTTP 資料集不需要資料來源：不查已儲存的資料來源，按資料集的請求資訊交給 HTTP 執行器（不驗證字典）
        verify(dataSourceService, never()).getRequiredDataSourceByCode(any());
        verify(dataSourceService, never()).query(any(AjDataSourceDO.class), any());
        verify(dataSourceService).query(eq(AjDataSourceTypeEnum.HTTP), any(JSONObject.class), any(AjDataSourceQuery.class));
        verify(jdbcManager, never()).query(any(), any(), any(BoundSql.class), any());
    }

    @Test
    public void testGetData_httpDataSet_acceptText_readsBodyAsText() {
        // mock 資料：請求頭 accept（小寫）為 text/html 的 HTTP 資料集，介面按 text/html 返回 JSON 文字
        createDataSet(httpReq("ht", httpConfig("http://api.example.com/text", "GET", "{\"accept\":\"TEXT/HTML\"}", "")));
        // mock 方法：按 String 接收時返回 JSON 陣列文字
        when(httpExecutor.execute(anyString(), anyString(), any(), any(), eq(String.class))).thenReturn(" [{\"a\":1},{\"a\":2}] ");

        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("ht", null);

        // 斷言：按文字接收，文字按 JSON 解析成兩行；不走按 Object 接收的請求
        assertEquals(2, result.getList().size());
        assertEquals(2, result.getList().get(1).getIntValue("a"));
        verify(httpExecutor).execute(eq("http://api.example.com/text"), eq("GET"), any(), eq("{}"), eq(String.class));
        verify(httpExecutor, never()).execute(anyString(), anyString(), any(), any());

        // mock 方法，呼叫，並斷言：不是完整 JSON 的響應體（登入頁、截斷的物件與陣列、多餘內容）按解析失敗，不成為空行
        for (String body : new String[]{"<html><body>login</body></html>", "{\"a\":1", "[{\"a\":1},{\"a\":2}",
                "[{\"a\":1}]<html>", "abc"}) {
            when(httpExecutor.execute(anyString(), anyString(), any(), any(), eq(String.class))).thenReturn(body);
            assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("ht", null), AJ_DATA_SET_RESULT_PARSE_FAILED);
        }
    }

    @Test
    public void testGetData_httpDataSet_acceptNotText_keepsObjectResponse() {
        // 請求頭 Accept 為非 text 型別、*/*、名稱裡含 text、q=0 的 text：都同源按 Object 接收
        String[] accepts = {"application/json", "*/*", "application/x-text", "text/html;q=0, application/json"};
        for (int i = 0; i < accepts.length; i++) {
            // mock 資料：HTTP 資料集
            String code = "hj" + i;
            createDataSet(httpReq(code, httpConfig("http://api.example.com/json", "GET",
                    "{\"Accept\":\"" + accepts[i] + "\"}", "")));
            // mock 方法：按 Object 接收時返回一個物件
            when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("{\"k\":\"v\"}"));

            // 呼叫
            PageResult<JSONObject> result = dataSetService.getDataSetDataPage(code, null);

            // 斷言：按 Object 接收，不按文字接收
            assertEquals("v", result.getList().get(0).getString("k"), accepts[i]);
        }
        verify(httpExecutor, never()).execute(anyString(), anyString(), any(), any(), eq(String.class));
    }

    @SuppressWarnings("unchecked")
    @Test
    public void testGetData_httpDataSet_emptyBodyDefaultsToBraces() {
        // mock 資料：建立請求頭、請求體為空串的 HTTP 資料集 h2
        createDataSet(httpReq("h2", httpConfig("http://api.example.com/x", "GET", "", "")));
        // mock 方法：HTTP 執行器返回一個物件
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("{\"k\":\"v\"}"));

        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("h2", null);

        // 斷言：物件響應只有一行，請求頭為空，請求體預設為 {}
        assertEquals(1, result.getList().size()); // 物件響應：單行
        assertEquals("v", result.getList().get(0).getString("k"));
        verify(httpExecutor).execute(eq("http://api.example.com/x"), eq("GET"), eq(new LinkedHashMap<String, String>()), eq("{}"));
    }

    @SuppressWarnings("unchecked")
    @Test
    public void testGetData_httpDataSet_paramsReplacedAsTextLikeAj() {
        // mock 資料：建立 HTTP 資料集 h3，URL、請求頭、請求體裡帶佔位符
        createDataSet(httpReq("h3", httpConfig("http://api.example.com/x?a=${a}", "GET", "{\"X-A\":\"${b}\"}", "${c}")));
        // mock 方法：HTTP 執行器返回空物件
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("{}"));

        // 呼叫
        dataSetService.getDataSetDataPage("h3", ctx("a", "1&b=2", "b", "x y", "c", "a\r\nb"));

        // 斷言：引數值直接文字替換進 URL、請求頭、請求體
        ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        verify(httpExecutor).execute(eq("http://api.example.com/x?a=1&b=2"), eq("GET"), headers.capture(), eq("a\r\nb"));
        assertEquals("x y", headers.getValue().get("X-A"));
    }

    @SuppressWarnings("unchecked")
    @Test
    public void testGetData_httpDataSet_headerTextReplacedBeforeParse() {
        // mock 資料：建立請求頭帶佔位符的 HTTP 資料集 h4
        createDataSet(httpReq("h4", httpConfig("http://api.example.com/x", "GET", "{\"X-Token\":\"${t}\"}", "")));
        // mock 方法：HTTP 執行器返回空物件
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("{}"));

        // 呼叫
        // 同源 analysisHttpConfig：先替換請求頭文字再解析 JSON，引數值裡的引號會改變 JSON 結構
        dataSetService.getDataSetDataPage("h4", ctx("t", "a\",\"Authorization\":\"Bearer x"));

        // 斷言：引數值裡的引號改變了請求頭的 JSON 結構，多出 Authorization
        ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        verify(httpExecutor).execute(anyString(), anyString(), headers.capture(), any());
        assertEquals(2, headers.getValue().size());
        assertEquals("a", headers.getValue().get("X-Token"));
        assertEquals("Bearer x", headers.getValue().get("Authorization"));
        // 呼叫，並斷言異常
        // 替換後不是合法 JSON
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("h4", ctx("t", "\"")), AJ_DATA_SET_HTTP_CONFIG_INVALID);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void testGetData_httpDataSet_headerAndBodyWrittenAsObject() {
        // mock 資料
        // 請求資訊裡請求頭、請求體直接寫成 JSON 物件（不是字串）：取其 JSON 文字，同源 fastjson getString
        createDataSet(httpReq("h4o", "{\"apiUrl\":\"http://api.example.com/x\",\"method\":\"POST\","
                + "\"header\":{\"X-Token\":\"${t}\"},\"body\":{\"q\":\"${t}\"}}"));
        // mock 方法：HTTP 執行器返回空物件
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("{}"));

        // 呼叫
        dataSetService.getDataSetDataPage("h4o", ctx("t", "v"));

        // 斷言：請求頭、請求體的 JSON 文字里引數已替換
        ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        verify(httpExecutor).execute(eq("http://api.example.com/x"), eq("POST"), headers.capture(), eq("{\"q\":\"v\"}"));
        assertEquals("v", headers.getValue().get("X-Token"));
    }

    @Test
    public void testGetData_httpDataSet_responseParsing() {
        // mock 資料：建立 HTTP 資料集 h5
        createDataSet(httpReq("h5", httpConfig("http://api.example.com/x", "GET", "", "")));

        // 呼叫，並斷言：逐種響應體的解析結果（每次重新 mock HTTP 執行器的返回值）
        // 同源 executeHttp：響應體（RestTemplate 按 Object 轉換的結果）先轉成 JSON 文字，物件一行，物件陣列每個元素一行
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("  [ {\"a\":1}, {\"a\":2} ]  "));
        assertEquals(2, dataSetService.getDataSetDataPage("h5", null).getList().size());
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("[]"));
        assertTrue(dataSetService.getDataSetDataPage("h5", null).getList().isEmpty());
        // 空響應體（null）、JSON 字串（即使內容像物件）、數字、布林：返回一個空物件
        for (Object body : new Object[]{null, jsonBody("\"plain text\""), jsonBody("\"{\\\"a\\\":1}\""), jsonBody("123"), jsonBody("true")}) {
            when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(body);
            List<JSONObject> data = dataSetService.getDataSetDataPage("h5", null).getList();
            assertEquals(1, data.size(), String.valueOf(body));
            assertTrue(data.get(0).isEmpty(), String.valueOf(body));
        }
        // 數字經 Jackson 轉換：小數為 Double（同源，超出 double 精度的小數會丟精度），大整數保持精確
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(
                jsonBody("{\"f\":0.1,\"big\":12345678901234567890.123,\"bi\":123456789012345678901234567890}"));
        JSONObject numbers = dataSetService.getDataSetDataPage("h5", null).getList().get(0);
        assertEquals(0, new java.math.BigDecimal("0.1").compareTo(numbers.getBigDecimal("f")));
        assertEquals(0, new java.math.BigDecimal("1.2345678901234567E19").compareTo(numbers.getBigDecimal("big")));
        assertEquals(new java.math.BigInteger("123456789012345678901234567890"), numbers.getBigInteger("bi"));
        // 陣列元素不是物件：源丟擲未處理的異常，這裡按解析失敗
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("[1,2]"));
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("h5", null), AJ_DATA_SET_RESULT_PARSE_FAILED);
    }

    @Test
    public void testGetData_httpDataSet_pagingNotSupported() {
        // mock 資料：建立 HTTP 資料集 h6
        createDataSet(httpReq("h6", httpConfig("http://api.example.com/x", "GET", "", "")));

        // 呼叫，並斷言異常
        // 同源：total 對 HTTP 型別拋錯
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("h6", ctx("pageNo", 1, "pageSize", 5)), AJ_DATA_SET_PAGE_NOT_SUPPORTED);
        verify(httpExecutor, never()).execute(any(), any(), any(), any());
        verify(httpExecutor, never()).execute(any(), any(), any(), any(), any());
    }

    @Test
    public void testGetData_httpDataSet_executorFailurePropagates() {
        // mock 資料：建立 HTTP 資料集 h7
        createDataSet(httpReq("h7", httpConfig("http://api.example.com/down", "GET", "", "")));
        // mock 方法：HTTP 執行器丟擲連線失敗異常
        ServiceException denied = cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception(
                AJ_DATA_SOURCE_CONNECTION_FAILED, "refused");
        when(httpExecutor.execute(eq("http://api.example.com/down"), anyString(), any(), any())).thenThrow(denied);

        // 呼叫，並斷言異常：執行器的異常原樣丟擲
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("h7", null), AJ_DATA_SOURCE_CONNECTION_FAILED);
    }

    // ========== HTTP、Elasticsearch SQL 資料來源 ==========

    private void useHttpSource(String type, JSONObject config) {
        source = new AjDataSourceDO().setCode("ds1").setName("介面").setType(type).setConfig(config.toJSONString());
        source.setId(2L);
        when(dataSourceService.getRequiredDataSourceByCode("ds1")).thenReturn(source);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void testGetData_httpTypeDataSource_queryIsBody() {
        // mock 資料：HTTP 型別資料來源 ds1 的配置，以及 SQL 資料集 hs1（query 作為請求體）
        JSONObject config = JSON.parseObject("{\"apiUrl\":\"https://gw.example.com/api/${path}\",\"method\":\"POST\","
                + "\"header\":\"{\\\"Content-Type\\\":\\\"application/json\\\",\\\"X-Id\\\":\\\"${id}\\\"}\",\"body\":\"ignored\"}");
        useHttpSource("http", config);
        createDataSet(sqlReq("hs1", "{\"user\":\"${user}\"}"));
        // mock 方法：HTTP 執行器返回一個物件
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("{\"data\":1}"));

        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("hs1", ctx("path", "list", "id", "9", "user", "bob"));

        // 斷言
        assertEquals(1, result.getList().size());
        ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        // 請求體是資料集的 query（已替換），不是資料來源設定裡的 body
        verify(httpExecutor).execute(eq("https://gw.example.com/api/list"), eq("POST"), headers.capture(), eq("{\"user\":\"bob\"}"));
        assertEquals("9", headers.getValue().get("X-Id"));
        verify(jdbcManager, never()).query(any(), any(), any(BoundSql.class), any());
    }

    @Test
    public void testGetData_httpTypeDataSource_urlParamReplacedAsText() {
        // mock 資料：HTTP 型別資料來源，URL 裡帶佔位符
        useHttpSource("http", JSON.parseObject("{\"apiUrl\":\"https://gw.example.com/${p}\",\"method\":\"GET\",\"header\":\"\",\"body\":\"\"}"));
        // mock 資料：建立資料集 hs2
        createDataSet(sqlReq("hs2", "{}"));
        // mock 方法：HTTP 執行器返回空物件
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("{}"));

        // 呼叫
        dataSetService.getDataSetDataPage("hs2", ctx("p", "a/../b?x=1"));

        // 斷言：URL 裡的引數值直接文字替換
        verify(httpExecutor).execute(eq("https://gw.example.com/a/../b?x=1"), eq("GET"), any(), eq("{}"));
    }

    @Test
    public void testGetData_httpTypeDataSource_pagingNotSupported() {
        // mock 資料：HTTP 型別資料來源
        useHttpSource("http", JSON.parseObject("{\"apiUrl\":\"https://gw.example.com/x\",\"method\":\"GET\",\"header\":\"\",\"body\":\"\"}"));
        // mock 資料：建立資料集 hs3
        createDataSet(sqlReq("hs3", "{}"));

        // 呼叫，並斷言異常：HTTP 型別資料來源不支援分頁
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("hs3", ctx("pageNo", 1, "pageSize", 5)), AJ_DATA_SET_PAGE_NOT_SUPPORTED);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void testGetData_elasticsearchSql() {
        // mock 資料：Elasticsearch SQL 型別資料來源，以及 SQL 資料集 es1
        useHttpSource("elasticsearch_sql", JSON.parseObject("{\"apiUrl\":\"http://es.example.com:9200/_sql?format=json\","
                + "\"method\":\"POST\",\"header\":\"{\\\"Content-Type\\\":\\\"application/json\\\"}\",\"body\":\"{}\"}"));
        createDataSet(sqlReq("es1", "{\"query\":\"select a, b from t where a > ${a}\"}"));
        // mock 方法
        // 同源 Elasticsearch SQL 按 JSONObject 接收響應體
        when(httpExecutor.execute(anyString(), anyString(), any(), any(), eq(JSONObject.class))).thenReturn(jsonBody(
                "{\"columns\":[{\"name\":\"a\",\"type\":\"long\"},{\"name\":\"b\",\"type\":\"keyword\"},{\"name\":\"c\"}],"
                        + "\"rows\":[[1,\"x\",1.5],[2,null,{\"k\":1}]]}", JSONObject.class));

        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("es1", ctx("a", "0"));

        // 斷言：不分頁時 total 為 0，欄位值按字串取，巢狀物件取 toString
        assertEquals(0, result.getTotal());
        assertEquals(2, result.getList().size());
        assertEquals("1", result.getList().get(0).get("a")); // 同源：值取字串
        assertEquals("x", result.getList().get(0).get("b"));
        assertEquals("2", result.getList().get(1).get("a"));
        assertNull(result.getList().get(1).get("b"));
        assertEquals("1.5", result.getList().get(0).get("c"));
        assertEquals("{k=1}", result.getList().get(1).get("c")); // 同源 fastjson 1 的 getString：巢狀物件取 toString
        verify(httpExecutor).execute(eq("http://es.example.com:9200/_sql?format=json"), eq("POST"), any(),
                eq("{\"query\":\"select a, b from t where a > 0\"}"), eq(JSONObject.class));
    }

    @Test
    public void testGetData_elasticsearchSql_pagingTotalIsZero_andBadResponse() {
        // mock 資料：Elasticsearch SQL 型別資料來源
        useHttpSource("elasticsearch_sql", JSON.parseObject("{\"apiUrl\":\"http://es.example.com:9200/_sql\",\"method\":\"POST\","
                + "\"header\":\"\",\"body\":\"\"}"));
        // mock 資料：建立資料集 es2
        createDataSet(sqlReq("es2", "{\"query\":\"select 1\"}"));
        // mock 方法：ES 返回空的 columns、rows
        when(httpExecutor.execute(anyString(), anyString(), any(), any(), eq(JSONObject.class)))
                .thenReturn(jsonBody("{\"columns\":[],\"rows\":[]}", JSONObject.class));

        // 呼叫，並斷言：帶分頁引數時 total 仍為 0
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("es2", ctx("pageNo", 1, "pageSize", 5));
        assertEquals(0, result.getTotal());
        assertTrue(result.getList().isEmpty());

        // 沒有 columns、rows：源空指標（ANALYSIS_DATA_ERROR），這裡按解析失敗
        // mock 方法：ES 返回沒有 columns、rows 的響應
        when(httpExecutor.execute(anyString(), anyString(), any(), any(), eq(JSONObject.class)))
                .thenReturn(jsonBody("{\"error\":\"x\"}", JSONObject.class));
        // 呼叫，並斷言異常
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("es2", null), AJ_DATA_SET_RESULT_PARSE_FAILED);
        // 空響應體：源返回 null，這裡統一為空列表
        // mock 方法：ES 返回空響應體
        when(httpExecutor.execute(anyString(), anyString(), any(), any(), eq(JSONObject.class))).thenReturn(null);
        // 呼叫，並斷言
        assertTrue(dataSetService.getDataSetDataPage("es2", null).getList().isEmpty());
        // 斷言：沒有走普通 HTTP 的執行方法
        verify(httpExecutor, never()).execute(anyString(), anyString(), any(), any());
    }

    // ========== 測試預覽 ==========

    private AjDataSetTestReqVO testReq(String sql) {
        AjDataSetTestReqVO reqVO = new AjDataSetTestReqVO();
        reqVO.setType("sql").setSourceCode("ds1").setQuery(sql);
        return reqVO;
    }

    @Test
    public void testCreateDataSet_queryLongerThan2048() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // 準備引數：超過原 2048 上限的 SQL（多表關聯、CTE 的報表 SQL 常見），in 列表只有 1..3 命中
        StringBuilder ids = new StringBuilder("1, 2, 3");
        for (int i = 0; i < 1000; i++) {
            ids.append(", ").append(100 + i);
        }
        String sql = "select id from biz_order where id in (" + ids + ") order by id";
        assertTrue(sql.length() > 2048 && sql.length() <= AjDataSetSaveReqVO.QUERY_MAX_LENGTH);
        AjDataSetSaveReqVO reqVO = sqlReq("long_sql", sql);

        // 呼叫，並斷言：儲存、測試預覽的驗證都透過
        ValidationUtils.validate(reqVO);
        ValidationUtils.validate(testReq(sql));
        Long id = create(reqVO);

        // 斷言：原樣讀回，測試預覽照常執行
        assertEquals(sql, dataSetService.getDataSetDetail(id).getQuery());
        assertEquals(3, dataSetService.testDataSet(testReq(sql)).getList().size());
        assertEquals(3, dataSetService.getDataSetDataPage("long_sql", null).getList().size());

        // 呼叫，並斷言：超過 text 列容量時仍按長度驗證攔下
        AjDataSetSaveReqVO tooLong = sqlReq("too_long", StrUtil.repeat('x', AjDataSetSaveReqVO.QUERY_MAX_LENGTH + 1));
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(tooLong));
    }

    @Test
    public void testTestDataSet_usesSampleValues() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // 準備引數：預覽請求帶引數示例值和 dict 轉換
        AjDataSetTestReqVO reqVO = testReq("select id, status from biz_order where status = '${status}' and id <= ${maxId} order by id");
        reqVO.setParams(params(param("status", "B", null), param("maxId", "6", null)));
        reqVO.setTransforms(transforms(transform("dict", "{\"status\":{\"B\":\"異常\"}}")));

        // 呼叫
        AjDataSetTestRespVO result = dataSetService.testDataSet(reqVO);

        // 斷言：按示例值取數並轉換，不落庫
        assertEquals(2, result.getList().size()); // id 3、6
        assertEquals("異常", result.getList().get(0).getString("status"));
        assertEquals(0, result.getTotal());
        assertEquals(0, dataSetMapper.selectCount()); // 預覽不落庫
    }

    @Test
    public void testTestDataSet_responseIsPageResult() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // 準備引數
        AjDataSetTestReqVO reqVO = testReq("select id, name from biz_order where id <= 2 order by id");

        // 呼叫
        AjDataSetTestRespVO result = dataSetService.testDataSet(reqVO);

        // 斷言
        // 按 Spring MVC 的 Jackson 序列化：同 PageResult 的 {total, list}（源 OriginalDataDto 的 data 改名為 list），無分頁時 total 為 0；
        // 另帶結果集的列名 columns，順序同第一行的欄位
        Map<?, ?> json = JsonUtils.parseObject(JsonUtils.toJsonString(result), Map.class);
        assertEquals(new HashSet<>(Arrays.asList("total", "list", "columns")), json.keySet());
        assertEquals(0, ((Number) json.get("total")).intValue());
        assertEquals(2, ((List<?>) json.get("list")).size());
        assertEquals(1, ((Number) ((Map<?, ?>) ((List<?>) json.get("list")).get(0)).get("id")).intValue());
        assertEquals(Arrays.asList("id", "name"), json.get("columns"));

        // 呼叫，並斷言
        // 空結果（上游跟進 UP-35）：list 是 []、total 是 0，都不為 null，不補虛擬行；列名照樣來自結果集後設資料
        Map<?, ?> empty = JsonUtils.parseObject(JsonUtils.toJsonString(
                dataSetService.testDataSet(testReq("select id, name from biz_order where id < 0"))), Map.class);
        assertEquals(0, ((Number) empty.get("total")).intValue());
        assertEquals(Collections.emptyList(), empty.get("list"));
        assertEquals(Arrays.asList("id", "name"), empty.get("columns"));
    }

    @Test
    public void testTestDataSet_samePolicyAsGetData() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // 呼叫，並斷言
        // 預覽與取數一樣繫結引數值、不驗證語句
        AjDataSetTestReqVO injection = testReq("select * from biz_order where status = '${status}'");
        injection.setParams(params(param("status", "A' or '1'='1", null)));
        assertEquals(0, dataSetService.testDataSet(injection).getList().size());
        // 引數沒有提供示例項：NULL；示例項為空串：繫結空串
        AjDataSetTestReqVO noSample = testReq("select * from biz_order where id = ${id}");
        noSample.setParams(params(param("id", null, null)));
        assertEquals(0, dataSetService.testDataSet(noSample).getList().size());
        assertEquals("select * from biz_order where id = NULL", executedSql.get(1));
        AjDataSetTestReqVO blankSample = testReq("select * from biz_order where status = '${status}'");
        blankSample.setParams(params(param("status", "", null)));
        assertEquals(0, dataSetService.testDataSet(blankSample).getList().size());
        assertEquals(Collections.singletonList(""), executedArgs.get(2));
    }

    @Test
    public void testTestDataSet_paging() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // 準備引數：示例值裡 pageNo 為 2、pageSize 為 4
        AjDataSetTestReqVO reqVO = testReq("select id from biz_order order by id");
        reqVO.setParams(params(param("pageNo", "2", null), param("pageSize", "4", null)));

        // 呼叫
        AjDataSetTestRespVO result = dataSetService.testDataSet(reqVO);

        // 斷言：總數、當頁行數、起始行
        assertEquals(12, result.getTotal());
        assertEquals(4, result.getList().size());
        assertEquals(5, result.getList().get(0).getIntValue("id"));

        // 呼叫，並斷言異常：pageNo 為 0 報分頁引數不合法
        reqVO.setParams(params(param("pageNo", "0", null), param("pageSize", "4", null)));
        assertServiceExceptionCode(() -> dataSetService.testDataSet(reqVO), AJ_DATA_SET_PAGE_INVALID);
    }

    // ========== 動態 SQL（UP-F15） ==========

    /**
     * 動態 SQL：狀態有值時按狀態過濾，否則走 --#else；編號列表有值時按編號逐個 or
     */
    private static final String DYNAMIC_SQL = "--#dynamic\n"
            + "select id, status from biz_order where 1 = 1\n"
            + "--#if status\n"
            + "  and status = '${status}'\n"
            + "--#else\n"
            + "  and status <> 'X'\n"
            + "--#end\n"
            + "--#if ids\n"
            + "  and (\n"
            + "  --#for id in ids join or\n"
            + "    id = ${id}\n"
            + "  --#end\n"
            + "  )\n"
            + "--#end\n"
            + "order by id";

    @Test
    public void testTestDataSet_dynamicSqlPreviewPaging() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它；沒有指令碼許可權
        prepareBizOrderSource();
        grantScriptPermission(false);
        // 準備引數：示例值 status 為空串（走 --#else）、ids 為逗號分隔的編號，第 1 頁每頁 2 條
        AjDataSetTestReqVO reqVO = testReq(DYNAMIC_SQL);
        reqVO.setParams(params(param("status", "", null), param("ids", "9, 3, 6, 1", null),
                param("pageNo", "1", null), param("pageSize", "2", null)));

        // 呼叫
        AjDataSetTestRespVO result = dataSetService.testDataSet(reqVO);

        // 斷言：總數、當頁按 SQL 的排序；count 與當頁是同一段 SQL、同一組繫結值，編號按示例值的順序繫結
        assertEquals(4, result.getTotal());
        assertEquals(Arrays.asList(1, 3), Arrays.asList(result.getList().get(0).getIntValue("id"),
                result.getList().get(1).getIntValue("id")));
        String body = "select id, status from biz_order where 1 = 1\n  and status <> 'X'\n"
                + "  and (\n    id = ?\n or id = ?\n or id = ?\n or id = ?\n  )\norder by id";
        assertEquals("select count(1) as count from (" + body + "\n) as gaeaExecute", executedSql.get(0));
        assertEquals(body + "\n limit 0,2", executedSql.get(1));
        assertEquals(Arrays.asList(9L, 3L, 6L, 1L), executedArgs.get(0));
        assertEquals(executedArgs.get(0), executedArgs.get(1));
    }

    @Test
    public void testGetData_dynamicSqlPaging() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：沒有指令碼許可權也能儲存動態 SQL 資料集，宣告引數 status、ids
        grantScriptPermission(false);
        AjDataSetSaveReqVO reqVO = sqlReq("dyn1", DYNAMIC_SQL);
        reqVO.setParams(params(param("status", "A", null), param("ids", "1", null)));
        dataSetService.createDataSet(reqVO);

        // 呼叫：status 為 A、編號列表 [6, 5, 4, 2, 1]（6 的 status 為 B），第 2 頁每頁 2 條
        PageResult<JSONObject> page = dataSetService.getDataSetDataPage("dyn1",
                ctx("status", "A", "ids", Arrays.asList(6, 5, 4, 2, 1), "pageNo", 2, "pageSize", 2));

        // 斷言：保留 --#if 分支，迴圈項按列表順序繫結；count、當頁同一段 SQL、同一組繫結值
        assertEquals(4, page.getTotal()); // 1、2、4、5
        assertEquals(Arrays.asList(4, 5), Arrays.asList(page.getList().get(0).getIntValue("id"),
                page.getList().get(1).getIntValue("id")));
        String body = "select id, status from biz_order where 1 = 1\n  and status = ?\n"
                + "  and (\n    id = ?\n or id = ?\n or id = ?\n or id = ?\n or id = ?\n  )\norder by id";
        assertEquals("select count(1) as count from (" + body + "\n) as gaeaExecute", executedSql.get(0));
        assertEquals(body + "\n limit 2,2", executedSql.get(1));
        assertEquals(Arrays.asList("A", 6, 5, 4, 2, 1), executedArgs.get(0));
        assertEquals(executedArgs.get(0), executedArgs.get(1));

        // 呼叫，並斷言：引數都沒傳（null）時走 --#else、去掉編號條件，返回全部 12 行，沒有繫結值
        assertEquals(12, dataSetService.getDataSetDataPage("dyn1", ctx()).getList().size());
        assertEquals("select id, status from biz_order where 1 = 1\n  and status <> 'X'\norder by id", executedSql.get(2));
        assertTrue(executedArgs.get(2).isEmpty());
        // 呼叫，並斷言：空列表同樣去掉編號條件；0 有值，保留條件（沒有 status 為 0 的行；引號裡的引數按字串繫結）
        assertEquals(12, dataSetService.getDataSetDataPage("dyn1", ctx("ids", Collections.emptyList())).getList().size());
        assertEquals(0, dataSetService.getDataSetDataPage("dyn1", ctx("status", 0)).getList().size());
        assertEquals(Collections.singletonList("0"), executedArgs.get(4));
    }

    @Test
    public void testGetData_notDynamicSqlUnchanged() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 資料：舊 SQL 沒有 --#dynamic，碰巧寫了 --# 註解
        createDataSet(sqlReq("old1", "select id from biz_order where id in (${ids})\n--#if ids\nor 1 = 1\n--#end\norder by id"));

        // 呼叫：空列表，帶分頁
        PageResult<JSONObject> page = dataSetService.getDataSetDataPage("old1",
                ctx("ids", Collections.emptyList(), "pageNo", 1, "pageSize", 5));

        // 斷言：--# 仍是註解，SQL 與原來相同；空列表照舊為 in (NULL)，or 1 = 1 不是註解，照常生效
        String body = "select id from biz_order where id in (NULL)\n--#if ids\nor 1 = 1\n--#end\norder by id";
        assertEquals("select count(1) as count from (" + body + "\n) as gaeaExecute", executedSql.get(0));
        assertEquals(body + "\n limit 0,5", executedSql.get(1));
        assertEquals(12, page.getTotal());
        assertEquals(5, page.getList().size());
    }

    @Test
    public void testTestDataSet_scriptsWithPermission() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // mock 方法：授予指令碼許可權
        grantScriptPermission(true);
        // 準備引數：帶驗證規則的引數和 JS 轉換
        AjDataSetTestReqVO reqVO = testReq("select id from biz_order where id = ${id}");
        reqVO.setParams(params(param("id", "1", RULE)));
        reqVO.setTransforms(transforms(transform("js", "JS1")));
        // mock 方法：驗證指令碼把 1 替換成 2，JS 轉換原樣返回資料
        when(scriptExecutor.validateParam(eq(RULE), sampleItem("1"))).thenReturn("2");
        when(scriptExecutor.transformJs(eq("JS1"), any())).thenAnswer(invocation -> invocation.getArgument(1));

        // 呼叫
        AjDataSetTestRespVO result = dataSetService.testDataSet(reqVO);

        // 斷言
        assertEquals(2, result.getList().get(0).getIntValue("id")); // 示例項被驗證指令碼替換為 2
        verify(scriptExecutor).transformJs(eq("JS1"), any());
        // 預覽請求裡的引數物件不應被呼叫方感知到副作用以外的改動：示例項被替換是源行為（verification 寫回 dto）
    }

    @Test
    public void testTestDataSet_controllerPermission() throws NoSuchMethodException {
        // 呼叫，並斷言：測試預覽只在新增、修改表單裡請求，有新增或修改許可權任一即可；只有查詢、指令碼許可權時拒絕
        assertTrue(hasControllerPermission("testDataSet", AjDataSetTestReqVO.class, PermissionConstants.AJ_DATA_SET_CREATE));
        assertTrue(hasControllerPermission("testDataSet", AjDataSetTestReqVO.class, PermissionConstants.AJ_DATA_SET_UPDATE));
        assertFalse(hasControllerPermission("testDataSet", AjDataSetTestReqVO.class, PermissionConstants.AJ_DATA_SET_QUERY));
        assertFalse(hasControllerPermission("testDataSet", AjDataSetTestReqVO.class, PermissionConstants.AJ_DATA_SET_SCRIPT));
        assertFalse(hasControllerPermission("testDataSet", AjDataSetTestReqVO.class));
        // 呼叫，並斷言：列表預覽讀取已儲存的結果樣例（詳情介面），仍只需要查詢許可權
        assertTrue(hasControllerPermission("getDataSet", Long.class, PermissionConstants.AJ_DATA_SET_QUERY));
        assertFalse(hasControllerPermission("getDataSet", Long.class,
                PermissionConstants.AJ_DATA_SET_CREATE, PermissionConstants.AJ_DATA_SET_UPDATE));
    }

    @Test
    public void testGetDataSetByCodePermission() throws Exception {
        // 呼叫，並斷言：資料集查詢、大屏設計、資料報表設計、列印範本設計任一即可（返回的是最少披露的欄位）
        assertTrue(hasControllerPermission("getDataSetByCode", String.class, PermissionConstants.AJ_DATA_SET_QUERY));
        assertTrue(hasControllerPermission("getDataSetByCode", String.class, PermissionConstants.AJ_DASHBOARD_DESIGN));
        assertTrue(hasControllerPermission("getDataSetByCode", String.class, PermissionConstants.AJ_DOCUMENT_DESIGN));
        assertTrue(hasControllerPermission("getDataSetByCode", String.class, "report:aj:print:design"));
        // 呼叫，並斷言：遷移前按格式拆分的設計許可權已併入資料報表設計，不再單獨認；只有檢視許可權的不行
        for (String legacy : Arrays.asList("report:aj:excel:design", "report:aj:word:design", "report:aj:pdf:design")) {
            assertFalse(hasControllerPermission("getDataSetByCode", String.class, legacy), legacy);
        }
        assertFalse(hasControllerPermission("getDataSetByCode", String.class, PermissionConstants.AJ_DOCUMENT_QUERY));
        assertFalse(hasControllerPermission("getDataSetByCode", String.class));
    }

    /**
     * 按 Spring Security 的方式求值 {@link AjDataSetController} 介面上 @PreAuthorize 的表示式：@ss 只授予指定許可權
     */
    private boolean hasControllerPermission(String methodName, Class<?> parameterType, String... permissions)
            throws NoSuchMethodException {
        Set<String> granted = new HashSet<>(Arrays.asList(permissions));
        when(securityFrameworkService.hasPermission(anyString())).thenAnswer(invocation ->
                granted.contains(invocation.<String>getArgument(0)));
        when(securityFrameworkService.hasAnyPermissions(any(String[].class))).thenAnswer(invocation ->
                Arrays.stream(invocation.getArguments()).anyMatch(granted::contains));
        String expression = AjDataSetController.class.getMethod(methodName, parameterType)
                .getAnnotation(PreAuthorize.class).value();
        StandardEvaluationContext context = new StandardEvaluationContext();
        context.setBeanResolver((evaluationContext, beanName) -> securityFrameworkService);
        return Boolean.TRUE.equals(new SpelExpressionParser().parseExpression(expression).getValue(context, Boolean.class));
    }

    @SuppressWarnings("unchecked")
    @Test
    public void testTestDataSet_httpType() {
        // 準備引數：HTTP 型別的預覽請求
        AjDataSetTestReqVO reqVO = new AjDataSetTestReqVO();
        reqVO.setType("http").setQuery(httpConfig("http://api.example.com/x?k=${k}", "GET", "", ""));
        reqVO.setParams(params(param("k", "v1", null)));
        // mock 方法：HTTP 執行器返回一個物件
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("{\"ok\":true}"));

        // 呼叫
        AjDataSetTestRespVO result = dataSetService.testDataSet(reqVO);

        // 斷言：請求地址裡引數已替換，響應正常解析
        assertTrue(result.getList().get(0).getBooleanValue("ok"));
        verify(httpExecutor).execute(eq("http://api.example.com/x?k=v1"), eq("GET"), any(), eq("{}"));

        // 呼叫，並斷言異常：請求資訊不是 JSON
        reqVO.setQuery("not json");
        assertServiceExceptionCode(() -> dataSetService.testDataSet(reqVO), AJ_DATA_SET_HTTP_CONFIG_INVALID);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testHttpDataSet_lenientJsonAcceptedLikeAj() {
        // 同源 fastjson 寬鬆解析：鍵不帶引號、單引號、請求體寫成物件。儲存、測試預覽、取數、匯入都接受
        // 準備引數：寬鬆寫法的 HTTP 請求資訊
        String lenient = "{apiUrl:'http://api.example.com/x?k=${k}', method:'POST', header:{'X-A':'1'}, body:{'a':1}}";
        // mock 方法：HTTP 執行器返回一行
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("[{\"ok\":1}]"));

        // 1. 測試預覽
        AjDataSetTestReqVO reqVO = new AjDataSetTestReqVO();
        reqVO.setType("http").setQuery(lenient);
        reqVO.setParams(params(param("k", "v1", null)));
        assertEquals(1, dataSetService.testDataSet(reqVO).getList().size());
        ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        verify(httpExecutor).execute(eq("http://api.example.com/x?k=v1"), eq("POST"), headers.capture(), eq("{\"a\":1}"));
        assertEquals("1", headers.getValue().get("X-A"));

        // 2. 儲存後按編碼取數
        AjDataSetSaveReqVO saveReqVO = httpReq("hl1", lenient);
        saveReqVO.setParams(params(param("k", "v2", null)));
        createDataSet(saveReqVO);
        dataSetService.getDataSetDataPage("hl1", ctx("k", "v3"));
        verify(httpExecutor).execute(eq("http://api.example.com/x?k=v3"), eq("POST"), any(), eq("{\"a\":1}"));

        // 3. 匯入資料集定義：HTTP 請求資訊寫成寬鬆 JSON 時原樣匯入
        dataSetService.importDataSetDefinitionList(Collections.singletonList(
                new AjDataSetDefinitionBO().setCode("hl2").setName("x").setType("http").setQuery(lenient)));
        assertEquals(lenient, dataSetMapper.selectByCode("hl2").getQuery()); // 原樣儲存，不改寫

        // 4. 不是 JSON 物件（陣列、純文字）仍然拒絕；缺 apiUrl 拒絕
        reqVO.setQuery("['http://api.example.com/x']");
        assertServiceExceptionCode(() -> dataSetService.testDataSet(reqVO), AJ_DATA_SET_HTTP_CONFIG_INVALID);
        assertServiceExceptionCode(() -> dataSetService.createDataSet(httpReq("hl3", "{method:'GET'}")), AJ_DATA_SET_HTTP_CONFIG_INVALID);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testHttpDataSet_lenientHeaderAndInvalidConfig() {
        // mock 方法：HTTP 執行器返回一行
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("[{\"ok\":1}]"));

        // 呼叫，並斷言
        // 1. 外層是標準 JSON，請求頭字串是 AJ 寬鬆寫法（單引號、鍵不帶引號）、含未加引號的引數佔位符：
        // 同源先替換引數再用 fastjson 解析，測試預覽、儲存後取數都接受
        String query = httpConfig("http://api.example.com/x", "GET", "{'X-A':'1', XB:'2', \"X-Num\":${num}}", "");
        AjDataSetTestReqVO reqVO = new AjDataSetTestReqVO();
        reqVO.setType("http").setQuery(query);
        reqVO.setParams(params(param("num", "123", null)));
        assertEquals(1, dataSetService.testDataSet(reqVO).getList().size());
        createDataSet(httpReq("hh1", query));
        dataSetService.getDataSetDataPage("hh1", ctx("num", "456"));
        ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        verify(httpExecutor, times(2)).execute(eq("http://api.example.com/x"), eq("GET"), headers.capture(), any());
        assertEquals("1", headers.getAllValues().get(0).get("X-A"));
        assertEquals("2", headers.getAllValues().get(0).get("XB"));
        assertEquals("123", headers.getAllValues().get(0).get("X-Num"));
        assertEquals("456", headers.getAllValues().get(1).get("X-Num"));

        // 2. 請求資訊帶註解、鍵不帶引號，請求頭是單引號字串：儲存時驗證透過，取數可用
        createDataSet(httpReq("hh2", "{apiUrl:'http://api.example.com/y', /* AJ 註解 */ method:'GET', header:\"{'X-C':'3'}\", body:''}"));
        dataSetService.getDataSetDataPage("hh2", null);
        verify(httpExecutor).execute(eq("http://api.example.com/y"), eq("GET"), headers.capture(), any());
        assertEquals("3", headers.getValue().get("X-C"));

        // 3. 非法配置：請求資訊截斷、帶多餘內容時儲存拒絕；請求頭不是 JSON 物件、引數為空後不是 JSON 時測試預覽拒絕
        assertServiceExceptionCode(() -> dataSetService.createDataSet(httpReq("hh3", "{apiUrl:'http://api.example.com/x'")), AJ_DATA_SET_HTTP_CONFIG_INVALID);
        assertServiceExceptionCode(() -> dataSetService.createDataSet(httpReq("hh4", "{apiUrl:'http://api.example.com/x'} trailing")), AJ_DATA_SET_HTTP_CONFIG_INVALID);
        for (String header : new String[]{"x", "['X-A']"}) {
            reqVO.setQuery(httpConfig("http://api.example.com/x", "GET", header, ""));
            assertServiceExceptionCode(() -> dataSetService.testDataSet(reqVO), AJ_DATA_SET_HTTP_CONFIG_INVALID);
        }
        reqVO.setQuery(query).setParams(params(param("num", "", null)));
        assertServiceExceptionCode(() -> dataSetService.testDataSet(reqVO), AJ_DATA_SET_HTTP_CONFIG_INVALID);
    }

    @Test
    public void testTestDataSet_dictInvalid() {
        // mock 方法：準備外部 H2 業務表，資料來源 ds1 指向它
        prepareBizOrderSource();
        // 準備引數：dict 配置不是 JSON 物件
        AjDataSetTestReqVO reqVO = testReq("select 1");
        reqVO.setTransforms(transforms(transform("dict", "[1,2]")));
        // 呼叫，並斷言異常
        assertServiceExceptionCode(() -> dataSetService.testDataSet(reqVO), AJ_DATA_SET_DICT_INVALID);
    }

    // ========== 真實指令碼執行器：JS 引數驗證、JS → 字典 → Groovy 轉換鏈 ==========
    // 本類的指令碼執行器是 Mock；這一組用例把它的三個方法委託給真實例項，真實執行 JS、Groovy（執行器本身見 AjScriptExecutorTest）

    private static final AjScriptExecutor REAL_SCRIPT_EXECUTOR = new AjScriptExecutor();

    private static final String GROOVY_HANDLER = "cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjGroovyHandler";

    /**
     * JS 驗證：示例項轉大寫後替換引數值；值為 bad 時驗證不透過
     */
    private static final String UPPER_RULE = "function verification(p){ if (p.sampleItem == 'bad') { return false; }"
            + " return p.sampleItem.toUpperCase(); }";
    private static final String JS_TOTAL = "function dataTransform(data){ for (var i = 0; i < data.size(); i++) {"
            + " var r = data.get(i); r.put('total', r.get('price') * r.get('qty')); } return data; }";
    private static final String DICT_STATUS = "{\"status\":{\"1\":\"啟用\",\"0\":\"停用\"}}";
    /**
     * Groovy：新介面、Fastjson2 的 JSONObject；
     * label 依賴 JS 算出的 total 和字典翻譯後的 status，驗證執行順序
     */
    private static final String GROOVY_LABEL = "import com.alibaba.fastjson2.JSONObject\n"
            + "import " + GROOVY_HANDLER + "\n"
            + "class LabelHandler implements AjGroovyHandler {\n"
            + "  List<JSONObject> transform(List<JSONObject> data) {\n"
            + "    for (JSONObject r : data) { r.put('label', r.getString('status') + '-' + r.getIntValue('total')) }\n"
            + "    return data\n  }\n}";

    /**
     * Groovy：新介面，顯式返回 null
     */
    private static final String GROOVY_RETURN_NULL = "import com.alibaba.fastjson2.JSONObject\n"
            + "import cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjGroovyHandler\n"
            + "class NullHandler implements AjGroovyHandler {\n"
            + "  List<JSONObject> transform(List<JSONObject> data) {\n"
            + "    return null\n  }\n}";

    /**
     * 指令碼交給真實執行器；有指令碼許可權；HTTP 響應兩行訂單
     */
    private void useRealScriptChain() {
        doAnswer(delegatesTo(REAL_SCRIPT_EXECUTOR)).when(scriptExecutor).validateParam(any(), any());
        doAnswer(delegatesTo(REAL_SCRIPT_EXECUTOR)).when(scriptExecutor).transformJs(any(), any());
        doAnswer(delegatesTo(REAL_SCRIPT_EXECUTOR)).when(scriptExecutor).transformGroovy(any(), any());
        grantScriptPermission(true);
        when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(
                jsonBody("[{\"id\":1,\"price\":5,\"qty\":4,\"status\":\"1\"},{\"id\":2,\"price\":3,\"qty\":2,\"status\":\"0\"}]"));
    }

    private static AjDataSetSaveReqVO scriptChainReq(String code) {
        AjDataSetSaveReqVO reqVO = httpReq(code,
                "{\"apiUrl\":\"http://api.example.com/q?kw=${kw}\",\"method\":\"GET\",\"header\":\"{}\",\"body\":\"\"}");
        reqVO.setParams(params(param("kw", "sample", UPPER_RULE)));
        reqVO.setTransforms(transforms(transform("js", JS_TOTAL), transform("dict", DICT_STATUS),
                transform("javaBean", GROOVY_LABEL)));
        return reqVO;
    }

    @Test
    public void testGetData_realJsParamThenJsDictGroovyChain() {
        // mock 方法：指令碼交給真實執行器，HTTP 返回兩行訂單
        useRealScriptChain();
        // mock 資料：建立帶 JS 引數驗證和 js → dict → Groovy 轉換的資料集 chain1
        create(scriptChainReq("chain1"));

        // 準備引數：呼叫方的上下文 kw=abc
        Map<String, Object> context = new HashMap<>();
        context.put("kw", "abc");
        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("chain1", context);

        // 斷言
        // JS 引數驗證返回的替換值進入請求地址
        verify(httpExecutor).execute(eq("http://api.example.com/q?kw=ABC"), eq("GET"), any(), any());
        assertEquals("abc", context.get("kw"), "不改動呼叫方傳入的引數");
        // JS → dict → Groovy 依次執行
        List<JSONObject> rows = result.getList();
        assertEquals(2, rows.size());
        assertEquals(20, rows.get(0).getIntValue("total"));
        assertEquals("啟用", rows.get(0).getString("status"));
        assertEquals("啟用-20", rows.get(0).getString("label"));
        assertEquals("停用-6", rows.get(1).getString("label"));
    }

    @Test
    public void testGetData_realJsParamRejected() {
        // mock 方法：指令碼交給真實執行器，HTTP 返回兩行訂單
        useRealScriptChain();
        // mock 資料：建立帶 JS 引數驗證和轉換鏈的資料集 chain2
        create(scriptChainReq("chain2"));
        // 準備引數：呼叫方的上下文 kw=bad
        Map<String, Object> context = new HashMap<>();
        context.put("kw", "bad");

        // 呼叫，並斷言異常：JS 驗證不透過，且沒有發出 HTTP 請求
        assertServiceException(() -> dataSetService.getDataSetDataPage("chain2", context), AJ_DATA_SET_PARAM_VERIFY_FAILED);
        verifyNoInteractions(httpExecutor);
    }

    @Test
    public void testTestDataSet_previewUsesSampleValue() {
        // mock 方法：指令碼交給真實執行器，HTTP 返回兩行訂單
        useRealScriptChain();
        // 準備引數：用儲存請求的引數、轉換構造預覽請求
        AjDataSetSaveReqVO saveReqVO = scriptChainReq("chain3");
        AjDataSetTestReqVO testReqVO = new AjDataSetTestReqVO();
        testReqVO.setType(saveReqVO.getType()).setQuery(saveReqVO.getQuery())
                .setParams(saveReqVO.getParams()).setTransforms(saveReqVO.getTransforms());

        // 呼叫
        AjDataSetTestRespVO result = dataSetService.testDataSet(testReqVO);

        // 斷言：示例值經 JS 驗證轉大寫後進入請求地址，轉換鏈正常執行
        verify(httpExecutor).execute(eq("http://api.example.com/q?kw=SAMPLE"), eq("GET"), any(), any());
        assertEquals("啟用-20", result.getList().get(0).getString("label"));
    }

    @Test
    public void testGetData_realGroovyErrorReported() {
        // mock 方法：指令碼交給真實執行器，HTTP 返回兩行訂單
        useRealScriptChain();
        // mock 資料：Groovy 指令碼有語法錯誤的資料集 chain4
        AjDataSetSaveReqVO reqVO = scriptChainReq("chain4");
        reqVO.getTransforms().set(2, transform("javaBean", "class Broken implements " + GROOVY_HANDLER + " {"));
        create(reqVO);
        // 準備引數：呼叫方的上下文 kw=x
        Map<String, Object> context = new HashMap<>();
        context.put("kw", "x");

        // 呼叫，並斷言異常：Groovy 執行出錯報指令碼執行錯誤
        assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("chain4", context), AJ_SCRIPT_EXECUTE_ERROR);
    }

    @Test
    public void testGetData_realGroovyReturnsNullThenDict() {
        // mock 方法：指令碼交給真實執行器，HTTP 返回兩行訂單
        useRealScriptChain();
        // Groovy 顯式返回 null 後再走 dict：按空資料處理，不空指標；結果是空列表而不是 null
        // mock 資料：先 Groovy（返回 null）再 dict 的資料集 chain5
        AjDataSetSaveReqVO reqVO = scriptChainReq("chain5");
        reqVO.setTransforms(new ArrayList<>(Arrays.asList(transform("javaBean", GROOVY_RETURN_NULL),
                transform("dict", DICT_STATUS))));
        create(reqVO);
        // 準備引數：呼叫方的上下文 kw=abc
        Map<String, Object> context = new HashMap<>();
        context.put("kw", "abc");

        // 呼叫
        PageResult<JSONObject> result = dataSetService.getDataSetDataPage("chain5", context);

        // 斷言：結果是空列表而不是 null
        assertNotNull(result.getList());
        assertTrue(result.getList().isEmpty());
    }

    @Test
    public void testTestDataSet_realGroovyReturnsNullThenDict() {
        // mock 方法：指令碼交給真實執行器，HTTP 返回兩行訂單
        useRealScriptChain();
        // 準備引數：Groovy 返回 null 後接 dict、js 的預覽請求
        AjDataSetTestReqVO testReqVO = new AjDataSetTestReqVO();
        testReqVO.setType("http").setQuery(scriptChainReq("chain6").getQuery())
                .setParams(scriptChainReq("chain6").getParams())
                .setTransforms(Arrays.asList(transform("javaBean", GROOVY_RETURN_NULL), transform("dict", DICT_STATUS),
                        transform("js", JS_TOTAL)));

        // 呼叫
        AjDataSetTestRespVO result = dataSetService.testDataSet(testReqVO);

        // 斷言
        // 後面的 dict、JS 都拿到空列表；預覽響應的 list 是 []，不是 null
        assertNotNull(result.getList());
        assertTrue(result.getList().isEmpty());
        assertEquals(0, result.getTotal());
    }

    @Test
    public void testVerifyParam_realJs() {
        // mock 方法：指令碼交給真實執行器
        useRealScriptChain();
        // 準備引數：示例值 abc 和大寫驗證規則
        AjDataSetParamVerifyReqVO reqVO = new AjDataSetParamVerifyReqVO();
        reqVO.setName("kw").setSampleValue("abc").setValidationScript(UPPER_RULE);
        // 呼叫，並斷言：JS 返回的替換值
        assertEquals("ABC", dataSetService.verifyDataSetParam(reqVO));

        // 呼叫，並斷言：示例值為 bad 時驗證不透過
        reqVO.setSampleValue("bad");
        assertEquals(false, dataSetService.verifyDataSetParam(reqVO));
        // 驗證指令碼收到完整引數物件
        reqVO.setSetCode("s1").setValidationScript("function verification(p){ return p.setCode + '/' + p.paramName + '/' + p.requiredFlag; }")
                .setRequired(true);
        assertEquals("s1/kw/1", dataSetService.verifyDataSetParam(reqVO));
    }

    // ========== Pro 能力：前置處理（PRO.02）、登入使用者變數（PRO.03）、PostgreSQL / Oracle 分頁（PRO.04） ==========

    // DONE @AI：融合到 AjDataSetServiceImpl Test 單測裡噢；（原 AjDataSetServiceImplProTest，併入為本類的 @Nested ProTest）
    /**
     * 參考 AJ-Report Pro 增加的能力：前置處理（PRO.02）、登入使用者變數（PRO.03）、PostgreSQL / Oracle 分頁（PRO.04）
     *
     * 指令碼用真實的 {@link AjScriptExecutor}（Nashorn、Groovy）；JDBC 執行用 Mock，記錄實際的 SQL 和繫結值，不連線資料庫。
     * 外層用例的指令碼執行器是 Mock，這一組按 OVERRIDE 獨立裝配 Spring 上下文，外層的 Mock 與驗證邊界不變。
     * 真實 MySQL 見 {@link MysqlIntegrationTest}；Oracle 分頁只驗證方言生成的 SQL 和繫結順序，未在真實 Oracle 上執行
     */
    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @Import({AjDataSetServiceImpl.class, AjDataSetResultCache.class, AjScriptExecutor.class, AjDataSetServiceImplTest.TestConfig.class,
            AjDataSetServiceImplTest.ExecutorConfig.class})
    class ProTest extends BaseDbUnitTest {

        private static final String GROOVY_APPEND_B = "import cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjGroovyHandler\n"
                + "import com.alibaba.fastjson2.JSONObject\n"
                + "class P implements AjGroovyHandler {\n"
                + "  List<JSONObject> transform(List<JSONObject> data) { data[0].put('status', data[0].getString('status') + 'B'); data }\n"
                + "}";

        @Resource
        private AjDataSetServiceImpl dataSetService;
        @Resource
        private AjDataSetTransformMapper dataSetTransformMapper;

        @MockitoBean
        private AjDataSourceService dataSourceService;
        @Resource
        private AjJdbcManager jdbcManager;
        @Resource
        private AjHttpExecutor httpExecutor;
        @Resource
        private AjMongoExecutor mongoExecutor;
        @Resource
        private AjRedisExecutor redisExecutor;
        @MockitoBean
        private SecurityFrameworkService securityFrameworkService;
        @MockitoBean
        private AdminUserApi adminUserApi;
        @MockitoBean
        private PermissionApi permissionApi;

        private final List<String> executedSql = new ArrayList<>();
        private final List<List<Object>> executedArgs = new ArrayList<>();

        @BeforeEach
        public void resetExecutors() {
            // 同外層：執行器的 Mock 手動重設，Mock 的資料來源 Service 按真實規則把取數路由到執行器
            reset(jdbcManager, httpExecutor, mongoExecutor, redisExecutor);
            for (AjDataSourceExecutor executor : Arrays.asList(jdbcManager, httpExecutor, mongoExecutor, redisExecutor)) {
                AjDataSourceQueryTestUtils.stubExecutor(executor);
            }
            AjDataSourceQueryTestUtils.routeQuery(dataSourceService, jdbcManager, httpExecutor, mongoExecutor, redisExecutor);
        }

        @AfterEach
        public void tearDown() {
            SecurityContextHolder.clearContext();
        }

        // ========== 準備 ==========

        /**
         * 資料來源 ds1：指定型別、URL；查詢記錄 SQL 和繫結值，count 查詢（SQL Server 為 count_big，CTE 時在 WITH 子句之後）返回 12，其餘返回一行
         */
        private void useSource(String type, String jdbcUrl) {
            AjDataSourceDO source = new AjDataSourceDO().setCode("ds1").setName("業務庫").setType(type).setConfig(jdbcConfig(jdbcUrl));
            source.setId(1L);
            when(dataSourceService.getRequiredDataSourceByCode("ds1")).thenReturn(source);
            when(jdbcManager.query(any(), any(), any(BoundSql.class), any())).thenAnswer(invocation -> {
                BoundSql boundSql = invocation.getArgument(2);
                executedSql.add(boundSql.getSql());
                executedArgs.add(AjSqlTemplate.getArgs(boundSql));
                JSONObject row = new JSONObject();
                if (boundSql.getSql().startsWith("select count(1)") || boundSql.getSql().contains("select count_big(1) as count from (")) {
                    row.put("count", 12);
                } else {
                    row.put("id", 1);
                }
                return new ArrayList<>(Collections.singletonList(row));
            });
        }

        /**
         * 登入管理後台使用者：使用者資訊、開啟的角色標識由宿主 API 返回（關閉的角色由 PermissionApi 過濾），按傳入順序返回
         */
        private void login(Long userId, String username, String nickname, String... roleCodes) {
            SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setUserType(UserTypeEnum.ADMIN.getValue()),
                    new MockHttpServletRequest());
            when(adminUserApi.getUser(userId)).thenReturn(new AdminUserRespDTO().setId(userId).setUsername(username).setNickname(nickname));
            when(permissionApi.getEnabledUserRoleCodeList(userId))
                    .thenReturn(new LinkedHashSet<>(Arrays.asList(roleCodes)));
        }

        private void grantPermissions(String... permissions) {
            Set<String> granted = new HashSet<>(Arrays.asList(permissions));
            when(securityFrameworkService.hasPermission(anyString())).thenAnswer(invocation -> granted.contains(invocation.<String>getArgument(0)));
        }

        private AjDataSetSaveReqVO sqlReq(String code, String sql, AjDataSetSaveReqVO.Transform... transforms) {
            AjDataSetSaveReqVO reqVO = new AjDataSetSaveReqVO();
            reqVO.setCode(code).setName(code).setType("sql").setSourceCode("ds1").setQuery(sql)
                    .setStatus(CommonStatusEnum.ENABLE.getStatus())
                    .setParams(new ArrayList<>()).setTransforms(new ArrayList<>(Arrays.asList(transforms)));
            return reqVO;
        }

        private AjDataSetSaveReqVO.Transform transform(String stage, String type, String script) {
            AjDataSetSaveReqVO.Transform transform = new AjDataSetSaveReqVO.Transform();
            transform.setStage(stage).setType(type).setTransformScript(script);
            return transform;
        }

        private Map<String, Object> context(Object... kv) {
            Map<String, Object> map = new LinkedHashMap<>();
            for (int i = 0; i < kv.length; i += 2) {
                map.put((String) kv[i], kv[i + 1]);
            }
            return map;
        }

        private Long create(AjDataSetSaveReqVO reqVO) {
            grantPermissions(PermissionConstants.AJ_DATA_SET_SCRIPT);
            return dataSetService.createDataSet(reqVO);
        }

        // ========== PRO.02 前置處理 ==========

        @Test
        public void testBeforeTransform_orderAndBinding() {
            // mock 資料：前置 JS → 後置 JS → 前置 Groovy；前置按排序依次改寫引數，後置轉換結果行
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(sqlReq("pre1", "select id from biz_order where status = '${status}' and id in (${ids})",
                    transform("before", "js", "function dataTransform(data) { data[0].status = 'A'; data[0].ids = [1, 2]; return data; }"),
                    transform("after", "js", "function dataTransform(data) { data[0].flag = 'after'; return data; }"),
                    transform("before", "javaBean", GROOVY_APPEND_B)));

            // 呼叫：請求裡的 status 被前置處理改寫
            List<JSONObject> rows = dataSetService.getDataSetDataPage("pre1", context("status", "Z")).getList();

            // 斷言：前置的結果進入繫結（引數值仍是繫結值）；後置照常執行；階段已存庫
            assertEquals("select id from biz_order where status = ? and id in (?, ?)", executedSql.get(0));
            assertEquals(Arrays.asList("AB", 1, 2), executedArgs.get(0));
            assertEquals("after", rows.get(0).getString("flag"));
            assertEquals(Arrays.asList("before", "after", "before"),
                    convertStages(dataSetTransformMapper.selectListBySetCode("pre1")));
        }

        @Test
        public void testBeforeTransform_resultIsNotSqlFragment() {
            // mock 資料：前置處理返回一段 SQL 結構；引數沒有宣告為 sql、沒有驗證指令碼
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(sqlReq("pre2", "select id from biz_order ${cond}",
                    transform("before", "js", "function dataTransform(data) { data[0].cond = 'where 1=1'; return data; }")));

            // 呼叫
            dataSetService.getDataSetDataPage("pre2", context());

            // 斷言：只是一個繫結值，不改變語句結構
            assertEquals("select id from biz_order ?", executedSql.get(0));
            assertEquals(Collections.singletonList("where 1=1"), executedArgs.get(0));
        }

        @Test
        public void testAfterTransform_jsNestedArraysInResponseJson() {
            // mock 資料：SQL 返回一行 {id: 1}；後置 JS 原樣帶上這一行，再加一行帶混合巢狀陣列、物件的資料（上游跟進 UP-23）
            useSource("mysql", "jdbc:mysql://h:3306/d");
            grantPermissions(PermissionConstants.AJ_DATA_SET_SCRIPT);
            AjDataSetTestReqVO reqVO = previewReq("select id from biz_order");
            reqVO.setTransforms(new ArrayList<>(Collections.singletonList(transform("after", "js",
                    "function dataTransform(data) { return [data[0], {id: 2, tags: ['a', 'b'],"
                            + " items: [{sku: 'p1', qty: 2}, [3, [4]]], meta: {path: [1, {z: true}]}, empty: [], note: null}]; }"))));

            // 呼叫：測試預覽，按介面返回的 CommonResult 序列化
            String json = JsonUtils.toJsonString(CommonResult.success(dataSetService.testDataSet(reqVO)));

            // 斷言：行內的陣列、物件是 JSON 陣列、物件，不是 {"0":..} 這樣的物件；原樣帶上的行、普通欄位不變，null 欄位不輸出
            assertEquals(JSON.parseObject("{\"code\":0,\"msg\":\"\",\"data\":{\"list\":[{\"id\":1},{\"id\":2,\"tags\":[\"a\",\"b\"],"
                    + "\"items\":[{\"sku\":\"p1\",\"qty\":2},[3,[4]]],\"meta\":{\"path\":[1,{\"z\":true}]},\"empty\":[]}],"
                    + "\"total\":0}}"), JSON.parseObject(json));
        }

        @Test
        public void testPreview_paramVerification_nullSampleAndBeforeTransform() {
            // mock 資料：cond 宣告為 sql，驗證指令碼區分示例值 null 與空串，返回不同的 SQL 片段
            useSource("mysql", "jdbc:mysql://h:3306/d");
            grantPermissions(PermissionConstants.AJ_DATA_SET_SCRIPT);
            String condScript = "function verification(data){ return data.sampleItem === null ? \"and status = '${status}'\""
                    + " : data.sampleItem === '' ? \"and status <> '${status}'\" : false; }";

            // 呼叫，並斷言：沒有前置處理時，示例值 null 交給驗證指令碼仍是 null，替換值作為 SQL 片段
            dataSetService.testDataSet(previewReq("select id from biz_order where 1 = 1 ${cond}",
                    previewParam("cond", "sql", null, condScript), previewParam("status", "string", "A", null)));
            assertEquals("select id from biz_order where 1 = 1 and status = ?", executedSql.get(0));
            assertEquals(Collections.singletonList("A"), executedArgs.get(0));
            // 呼叫，並斷言：示例值空串仍是空串
            dataSetService.testDataSet(previewReq("select id from biz_order where 1 = 1 ${cond}",
                    previewParam("cond", "sql", "", condScript), previewParam("status", "string", "A", null)));
            assertEquals("select id from biz_order where 1 = 1 and status <> ?", executedSql.get(1));

            // 呼叫：前置處理把 cond 改為空串、status 改為 B、ids 改為陣列
            AjDataSetTestReqVO reqVO = previewReq("select id from biz_order where id in (${ids}) ${cond}",
                    previewParam("cond", "sql", null, condScript), previewParam("status", "string", "A", null),
                    previewParam("ids", "string", "9", "function verification(data){ return data.sampleItem !== '9'; }"));
            reqVO.setTransforms(new ArrayList<>(Collections.singletonList(transform("before", "js",
                    "function dataTransform(data) { data[0].cond = ''; data[0].status = 'B'; data[0].ids = [1, 2]; return data; }"))));
            dataSetService.testDataSet(reqVO);
            // 斷言：驗證前置處理後的值；查詢引數保持前置處理的型別（陣列仍按 in 列表繫結），片段裡的佔位符取前置處理後的值
            assertEquals("select id from biz_order where id in (?, ?) and status <> ?", executedSql.get(2));
            assertEquals(Arrays.asList(1, 2, "B"), executedArgs.get(2));
        }

        private AjDataSetTestReqVO previewReq(String sql, AjDataSetSaveReqVO.Param... params) {
            AjDataSetTestReqVO reqVO = new AjDataSetTestReqVO();
            reqVO.setType("sql").setSourceCode("ds1").setQuery(sql).setParams(new ArrayList<>(Arrays.asList(params)));
            return reqVO;
        }

        private AjDataSetSaveReqVO.Param previewParam(String name, String type, String sampleValue, String validationScript) {
            return new AjDataSetSaveReqVO.Param().setName(name).setType(type).setSampleValue(sampleValue)
                    .setValidationScript(validationScript);
        }

        @Test
        public void testBeforeTransform_stageValidation() {
            // 呼叫，並斷言異常：字典只用於結果轉換，不能前置
            assertServiceExceptionCode(() -> create(sqlReq("pre3", "select 1", transform("before", "dict", "{}"))),
                    AJ_DATA_SET_TRANSFORM_STAGE_INVALID);
            // 呼叫，並斷言：未指定階段按後置儲存
            create(sqlReq("pre4", "select 1", transform(null, "dict", "{}")));
            assertEquals(Collections.singletonList("after"), convertStages(dataSetTransformMapper.selectListBySetCode("pre4")));
        }

        @Test
        public void testTransformStage_blankIsNullAndInvalidRejected() {
            // 呼叫，並斷言：空白階段在 VO 裡統一為 null（setter、JSON 反序列化都經過它），@InEnum 驗證透過
            Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
            for (String blank : new String[]{null, "", "  "}) {
                AjDataSetSaveReqVO.Transform transform = transform(blank, "dict", "{}");
                assertNull(transform.getStage());
                assertTrue(validator.validate(transform).isEmpty());
            }
            assertNull(JsonUtils.parseObject("{\"type\":\"dict\",\"stage\":\" \"}", AjDataSetSaveReqVO.Transform.class).getStage());
            // 呼叫，並斷言：非空白的非法值仍由 @InEnum 拒絕，service 同樣報錯
            assertFalse(validator.validate(transform("middle", "dict", "{}")).isEmpty());
            assertServiceExceptionCode(() -> create(sqlReq("stage1", "select 1", transform("middle", "dict", "{}"))),
                    AJ_DATA_SET_TRANSFORM_STAGE_INVALID);
            // 呼叫，並斷言：空白階段按後置儲存
            create(sqlReq("stage2", "select 1", transform("", "dict", "{}"), transform(" ", "dict", "{}")));
            assertEquals(Arrays.asList("after", "after"), convertStages(dataSetTransformMapper.selectListBySetCode("stage2")));
        }

        @Test
        public void testCopyDataSet_transformStageValidated() {
            // mock 資料：資料集 stage3 的轉換在庫裡被改成非法階段（繞過儲存時的驗證）
            Long id = create(sqlReq("stage3", "select 1", transform("after", "dict", "{}")));
            for (AjDataSetTransformDO transform : dataSetTransformMapper.selectListBySetCode("stage3")) {
                dataSetTransformMapper.updateById(new AjDataSetTransformDO().setId(transform.getId()).setStage("middle"));
            }
            AjDataSetCopyReqVO copyReq = new AjDataSetCopyReqVO();
            copyReq.setId(id).setCode("stage3_copy").setName("副本");

            // 呼叫，並斷言異常：同儲存時報執行階段不合法，不寫入副本
            assertServiceExceptionCode(() -> dataSetService.copyDataSet(copyReq), AJ_DATA_SET_TRANSFORM_STAGE_INVALID);
            assertTrue(dataSetTransformMapper.selectListBySetCode("stage3_copy").isEmpty());

            // 呼叫，並斷言：庫裡的階段為空串（舊資料）時按後置複製
            for (AjDataSetTransformDO transform : dataSetTransformMapper.selectListBySetCode("stage3")) {
                dataSetTransformMapper.updateById(new AjDataSetTransformDO().setId(transform.getId()).setStage(""));
            }
            dataSetService.copyDataSet(copyReq);
            assertEquals(Collections.singletonList("after"), convertStages(dataSetTransformMapper.selectListBySetCode("stage3_copy")));
        }

        @Test
        public void testBeforeTransform_exportImport() {
            // mock 資料：帶前置處理的資料集
            create(sqlReq("pre5", "select 1", transform("before", "js", "function dataTransform(d) { return d; }"),
                    transform("after", "dict", "{}")));

            // 呼叫：匯出後改編碼匯入；另匯入一份沒有階段鍵的原版定義
            List<AjDataSetDefinitionBO> definitions = dataSetService.exportDataSetDefinitionList(Collections.singletonList("pre5"));
            definitions.get(0).setCode("pre5_copy");
            AjDataSetDefinitionBO legacy = new AjDataSetDefinitionBO().setCode("pre5_legacy").setName("原版").setType("sql")
                    .setSourceCode("ds1").setQuery("select 1")
                    .setDataSetTransforms(Collections.singletonList(new AjDataSetDefinitionBO.Transform().setType("dict").setTransformScript("{}")));
            dataSetService.importDataSetDefinitionList(Arrays.asList(definitions.get(0), legacy));

            // 斷言：階段隨定義往返；原版定義按後置
            assertEquals("before", definitions.get(0).getDataSetTransforms().get(0).getStage());
            assertEquals(Arrays.asList("before", "after"), convertStages(dataSetTransformMapper.selectListBySetCode("pre5_copy")));
            assertEquals(Collections.singletonList("after"), convertStages(dataSetTransformMapper.selectListBySetCode("pre5_legacy")));
        }

        @Test
        public void testBeforeTransform_withoutScriptPermission() {
            // mock 資料：已有後置 JS 的資料集
            useSource("mysql", "jdbc:mysql://h:3306/d");
            String js = "function dataTransform(d) { return d; }";
            Long id = create(sqlReq("pre6", "select 1", transform("after", "js", js)));
            // mock 方法：只有修改許可權，沒有指令碼許可權
            grantPermissions(PermissionConstants.AJ_DATA_SET_UPDATE);

            // 呼叫，並斷言異常：新增帶前置指令碼的資料集
            assertServiceExceptionCode(() -> dataSetService.createDataSet(sqlReq("pre7", "select 1", transform("before", "js", js))),
                    AJ_DATA_SET_SCRIPT_FORBIDDEN);
            // 呼叫，並斷言異常：指令碼原文不變，只把它搬到前置；儲存、測試預覽都拒絕
            AjDataSetSaveReqVO moved = sqlReq("pre6", "select 1", transform("before", "js", js));
            moved.setId(id).setVersion(0);
            moved.getTransforms().get(0).setId(dataSetTransformMapper.selectListBySetCode("pre6").get(0).getId());
            assertServiceExceptionCode(() -> dataSetService.updateDataSet(moved), AJ_DATA_SET_SCRIPT_FORBIDDEN);
            AjDataSetTestReqVO preview = new AjDataSetTestReqVO();
            preview.setId(id).setType("sql").setSourceCode("ds1").setQuery("select 1").setTransforms(moved.getTransforms());
            assertServiceExceptionCode(() -> dataSetService.testDataSet(preview), AJ_DATA_SET_SCRIPT_FORBIDDEN);
            assertEquals(Collections.singletonList("after"), convertStages(dataSetTransformMapper.selectListBySetCode("pre6")));

            // 呼叫，並斷言：階段寫成空白（同為後置）、只改名稱：放行
            AjDataSetSaveReqVO unchanged = sqlReq("pre6", "select 1", transform(null, "js", js));
            unchanged.setId(id).setVersion(0).setName("改名");
            dataSetService.updateDataSet(unchanged);
        }

        private List<String> convertStages(List<AjDataSetTransformDO> list) {
            List<String> stages = new ArrayList<>();
            list.forEach(item -> stages.add(item.getStage()));
            return stages;
        }

        // ========== PRO.03 登入使用者變數 ==========

        private static final String LOGIN_SQL = "select id from biz_order where owner_id = ${loginUserId} and owner = '${loginUsername}'"
                + " and owner_name = '${loginNickname}' and role_code in (${loginRoleCodes})";

        @Test
        public void testLoginParams_twoAdminUsers() {
            // mock 資料
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(sqlReq("login1", LOGIN_SQL));
            // 請求偽造的同名引數
            Map<String, Object> forged = context("loginUserId", 1, "loginUsername", "admin", "loginRoleCodes", "super_admin");

            // 呼叫：使用者 A（一個角色，另有一個空白標識）
            login(101L, "alice", "愛麗絲", "report_viewer", " ");
            dataSetService.getDataSetDataPage("login1", forged);
            // 呼叫：使用者 B（兩個角色，返回順序與標識順序相反）
            login(102L, "bob", "鮑勃", "sales", "finance");
            dataSetService.getDataSetDataPage("login1", forged);

            // 斷言：取服務端的登入使用者，不採用請求引數；角色標識去掉空白的，按標識排序
            assertEquals("select id from biz_order where owner_id = ? and owner = ? and owner_name = ? and role_code in (?)",
                    executedSql.get(0));
            assertEquals(Arrays.asList(101L, "alice", "愛麗絲", "report_viewer"), executedArgs.get(0));
            assertEquals(Arrays.asList(102L, "bob", "鮑勃", "finance", "sales"), executedArgs.get(1));
        }

        @SuppressWarnings("unchecked")
        @Test
        public void testLoginParams_notSentToHttpDataSet() {
            // mock 資料：HTTP 資料集的地址、請求頭、請求體都引用與登入使用者變數同名的引數；目前是登入的管理後台使用者
            create(httpReq("login9", httpConfig("http://api.example.com/x?uid=${loginUserId}", "POST",
                    "{\"X-User\":\"${loginUsername}\"}", "{\"roles\":\"${loginRoleCodes}\",\"nick\":\"${loginNickname}\"}")));
            login(101L, "alice", "愛麗絲", "admin");
            when(httpExecutor.execute(anyString(), anyString(), any(), any())).thenReturn(jsonBody("[]"));

            // 呼叫：同名引數由請求傳入
            dataSetService.getDataSetDataPage("login9", context("loginUserId", "7", "loginUsername", "bob",
                    "loginRoleCodes", "r1", "loginNickname", "n"));

            // 斷言：同名引數照舊按請求引數替換，請求裡沒有登入使用者的身份，也不查詢登入使用者
            ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
            verify(httpExecutor).execute(eq("http://api.example.com/x?uid=7"), eq("POST"), headers.capture(),
                    eq("{\"roles\":\"r1\",\"nick\":\"n\"}"));
            assertEquals(Collections.singletonMap("X-User", "bob"), headers.getValue());
            // 呼叫，並斷言：沒有傳同名引數時同源替換成文字 null（同其他預設引數），不用登入身份補上
            dataSetService.getDataSetDataPage("login9", context());
            verify(httpExecutor).execute(eq("http://api.example.com/x?uid=null"), eq("POST"), headers.capture(),
                    eq("{\"roles\":\"null\",\"nick\":\"null\"}"));
            assertEquals(Collections.singletonMap("X-User", "null"), headers.getValue());
            verifyNoInteractions(adminUserApi, permissionApi);
        }

        @SuppressWarnings("unchecked")
        @Test
        public void testLoginParams_notSentToElasticsearchSql() {
            // mock 資料：Elasticsearch SQL 資料來源，請求頭、查詢都引用與登入使用者變數同名的引數；目前是登入的管理後台使用者
            JSONObject config = new JSONObject();
            config.put("apiUrl", "http://es.example.com:9200/_sql");
            config.put("method", "POST");
            config.put("header", "{\"X-User\":\"${loginUsername}\"}");
            config.put("body", "{}");
            AjDataSourceDO source = new AjDataSourceDO().setCode("ds1").setName("ES").setType("elasticsearch_sql")
                    .setConfig(config.toJSONString());
            source.setId(1L);
            when(dataSourceService.getRequiredDataSourceByCode("ds1")).thenReturn(source);
            when(httpExecutor.execute(anyString(), anyString(), any(), any(), eq(JSONObject.class)))
                    .thenReturn(jsonBody("{\"columns\":[],\"rows\":[]}", JSONObject.class));
            create(sqlReq("login10", "{\"query\":\"select a from t where owner = '${loginUsername}' and uid = ${loginUserId}\"}"));
            login(101L, "alice", "愛麗絲", "admin");

            // 呼叫
            dataSetService.getDataSetDataPage("login10", context("loginUsername", "bob", "loginUserId", "7"));

            // 斷言：查詢、請求頭按請求引數文字替換（同源），沒有登入使用者的身份
            ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
            verify(httpExecutor).execute(eq("http://es.example.com:9200/_sql"), eq("POST"), headers.capture(),
                    eq("{\"query\":\"select a from t where owner = 'bob' and uid = 7\"}"), eq(JSONObject.class));
            assertEquals(Collections.singletonMap("X-User", "bob"), headers.getValue());
            verifyNoInteractions(adminUserApi, permissionApi);
        }

        @Test
        public void testLoginParams_roleCodesBoundAsStrings() {
            // mock 資料：角色標識是數字形式的字串
            useSource("postgresql", "jdbc:postgresql://h:5432/d");
            create(sqlReq("login8", "select id from biz_order where role_code in (${loginRoleCodes})"));
            login(101L, "alice", "愛麗絲", "1", "001");

            // 呼叫
            dataSetService.getDataSetDataPage("login8", context());

            // 斷言：按字串原樣繫結，001 與 1 是兩個不同的標識
            assertEquals("select id from biz_order where role_code in (?, ?)", executedSql.get(0));
            assertEquals(Arrays.asList("001", "1"), executedArgs.get(0));
        }

        @Test
        public void testLoginParams_notOverriddenByBeforeTransform() {
            // mock 資料：前置處理想改寫登入使用者變數
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(sqlReq("login2", "select id from biz_order where owner_id = ${loginUserId} and status = '${status}'",
                    transform("before", "js", "function dataTransform(data) { data[0].loginUserId = 1; data[0].status = 'B'; return data; }")));
            login(101L, "alice", "愛麗絲");

            // 呼叫
            dataSetService.getDataSetDataPage("login2", context());

            // 斷言：前置處理改寫的普通引數生效，登入使用者變數不變
            assertEquals(Arrays.asList(101L, "B"), executedArgs.get(0));
        }

        @Test
        public void testLoginParams_anonymousShare() {
            // mock 資料：執行緒帶著宿主的登入身份，按匿名分享執行取數；請求裡偽造了登入使用者變數
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(sqlReq("login3", LOGIN_SQL));
            login(101L, "alice", "愛麗絲", "report_viewer");

            // 呼叫
            AjShareSecurityUtils.executeAsShare(() -> dataSetService.getDataSetDataPage("login3",
                    context("loginUserId", 101, "loginUsername", "alice", "loginRoleCodes", "report_viewer")));

            // 斷言：約定為匿名：編號為 NULL、角色為 in (NULL)；只由登入變陣列成的引號也是 NULL，不是文字 "null"；比較都不成立；不查宿主使用者
            assertEquals("select id from biz_order where owner_id = NULL and owner = NULL and owner_name = NULL and role_code in (NULL)",
                    executedSql.get(0));
            assertEquals(Collections.emptyList(), executedArgs.get(0));
            verify(adminUserApi, never()).getUser(anyLong());
            verify(permissionApi, never()).getEnabledUserRoleCodeList(anyLong());

            // 呼叫，並斷言：同一執行緒隨後的後台取數恢復按登入使用者取數
            assertFalse(AjShareSecurityUtils.isShareExecution());
            dataSetService.getDataSetDataPage("login3", context());
            assertEquals(Arrays.asList(101L, "alice", "愛麗絲", "report_viewer"), executedArgs.get(1));
        }

        @Test
        public void testLoginParams_anonymousShareWithoutToken() {
            // mock 資料：匿名分享取數，執行緒不帶宿主的登入身份
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(sqlReq("login5", LOGIN_SQL));

            // 呼叫
            AjShareSecurityUtils.executeAsShare(() -> dataSetService.getDataSetDataPage("login5", context()));

            // 斷言：同帶登入身份的匿名分享
            assertEquals("select id from biz_order where owner_id = NULL and owner = NULL and owner_name = NULL and role_code in (NULL)",
                    executedSql.get(0));
            assertEquals(Collections.emptyList(), executedArgs.get(0));
        }

        // ========== 登入使用者變數的 MyBatis 標籤寫法 ==========

        /**
         * MyBatis 標籤的寫法：#{} 繫結、foreach 角色列表（原 AF.36 的 Pro 別名用例，別名去掉後改用 login 字首的變數）
         */
        private static final String LOGIN_MYBATIS_SQL = "select id from biz_order where owner_id = #{loginUserId}"
                + " and owner = #{loginUsername} and owner_name = #{loginNickname}"
                + " <if test=\"loginRoleCodes != null and loginRoleCodes.size() > 0\">and role_code in"
                + " <foreach collection=\"loginRoleCodes\" item=\"r\" open=\"(\" separator=\",\" close=\")\">#{r}</foreach></if>";

        @Test
        public void testLoginParams_mybatisFromServer() {
            // mock 資料：請求偽造同名的登入使用者變數
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(sqlReq("mblogin1", LOGIN_MYBATIS_SQL));
            login(101L, "alice", "愛麗絲", "sales", "001");

            // 呼叫
            dataSetService.getDataSetDataPage("mblogin1", context("loginUserId", "1", "loginUsername", "admin",
                    "loginNickname", "管理員", "loginRoleCodes", Arrays.asList("super_admin")));

            // 斷言：取服務端的登入使用者；角色按標識排序、原樣繫結
            assertEquals("select id from biz_order where owner_id = ? and owner = ? and owner_name = ? and role_code in ( ? , ? )",
                    executedSql.get(0).replaceAll("\\s+", " "));
            assertEquals(Arrays.asList(101L, "alice", "愛麗絲", "001", "sales"), executedArgs.get(0));
        }

        @Test
        public void testLoginParams_mybatisNotOverriddenByBeforeTransform() {
            // mock 資料：MyBatis 標籤引用登入使用者變數；前置處理想改寫編號和角色
            useSource("postgresql", "jdbc:postgresql://h:5432/d");
            create(sqlReq("mblogin2", "select id from biz_order where owner_id = #{loginUserId} and role_code in"
                            + " <foreach collection=\"loginRoleCodes\" item=\"r\" open=\"(\" separator=\",\" close=\")\">#{r}</foreach>",
                    transform("before", "js", "function dataTransform(data) { data[0].loginUserId = 1; data[0].loginRoleCodes = ['x']; return data; }")));
            login(101L, "alice", "愛麗絲", "1");

            // 呼叫
            dataSetService.getDataSetDataPage("mblogin2", context());

            // 斷言：服務端引數原樣繫結（角色標識 1 是字串），前置處理改不了
            assertEquals("select id from biz_order where owner_id = ? and role_code in ( ? )",
                    executedSql.get(0).replaceAll("\\s+", " ").trim());
            assertEquals(Arrays.asList(101L, "1"), executedArgs.get(0));
        }

        @Test
        public void testLoginParams_mybatisAnonymousShare() {
            // mock 資料：執行緒帶著宿主的登入身份，按匿名分享執行；請求偽造登入使用者變數
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(sqlReq("mblogin3", LOGIN_MYBATIS_SQL));
            login(101L, "alice", "愛麗絲", "sales");

            // 呼叫
            AjShareSecurityUtils.executeAsShare(() -> dataSetService.getDataSetDataPage("mblogin3",
                    context("loginUserId", "101", "loginUsername", "alice", "loginRoleCodes", Arrays.asList("sales"))));

            // 斷言：匿名值：編號、帳號、暱稱為 NULL，角色為空列表（if 不成立，整段不出現）；不查宿主使用者
            assertEquals("select id from biz_order where owner_id = NULL and owner = NULL and owner_name = NULL",
                    executedSql.get(0).replaceAll("\\s+", " ").trim());
            assertEquals(Collections.emptyList(), executedArgs.get(0));
            verify(adminUserApi, never()).getUser(anyLong());
        }

        // ========== AF.07 資料集結果快取 ==========

        @Resource
        private AjDataSetResultCache dataSetResultCache;
        @Resource
        private AjReportProperties ajReportProperties;

        private AjDataSetSaveReqVO cachedReq(String code, int cacheTime, AjDataSetSaveReqVO.Transform... transforms) {
            AjDataSetSaveReqVO reqVO = sqlReq(code, "select id from biz_order where status = '${status}' and owner_id = ${loginUserId}",
                    transforms);
            reqVO.setCacheTime(cacheTime);
            return reqVO;
        }

        @Test
        public void testResultCache_hitAndIsolation() {
            // mock 資料
            dataSetResultCache.invalidateAll();
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(cachedReq("cache1", 60));
            login(101L, "alice", "愛麗絲", "sales");

            // 呼叫：同一使用者、同樣的引數兩次
            PageResult<JSONObject> first = dataSetService.getDataSetDataPage("cache1", context("status", "A"));
            first.getList().get(0).put("id", 999); // 呼叫方改動返回的行
            PageResult<JSONObject> second = dataSetService.getDataSetDataPage("cache1", context("status", "A"));
            // 斷言：第二次命中，不執行 SQL；返回副本，呼叫方的改動不影響快取
            assertEquals(1, executedSql.size());
            assertEquals(1, second.getList().get(0).getIntValue("id"));

            // 呼叫：引數不同、分頁不同、使用者不同、同一使用者角色變化
            dataSetService.getDataSetDataPage("cache1", context("status", "B"));
            dataSetService.getDataSetDataPage("cache1", context("status", "A", "pageNo", 1, "pageSize", 10));
            dataSetService.getDataSetDataPage("cache1", context("status", "A", "pageNo", 2, "pageSize", 10));
            login(102L, "bob", "鮑勃", "sales");
            dataSetService.getDataSetDataPage("cache1", context("status", "A"));
            login(101L, "alice", "愛麗絲", "sales", "finance");
            dataSetService.getDataSetDataPage("cache1", context("status", "A"));
            // 斷言：每次都執行（分頁各有 count 與資料兩條），各自的身份繫結進 SQL
            assertEquals(1 + 1 + 2 + 2 + 1 + 1, executedSql.size());
            assertEquals(Arrays.asList("A", 102L), executedArgs.get(6));
            // 呼叫：再取一次 bob 的、分頁第 2 頁：都命中
            login(102L, "bob", "鮑勃", "sales");
            dataSetService.getDataSetDataPage("cache1", context("status", "A"));
            login(101L, "alice", "愛麗絲", "sales");
            PageResult<JSONObject> page2 = dataSetService.getDataSetDataPage("cache1", context("status", "A", "pageNo", 2, "pageSize", 10));
            assertEquals(8, executedSql.size());
            assertEquals(12L, page2.getTotal());
        }

        @Test
        public void testResultCache_invalidatedByDataSetAndDataSourceChange() {
            // mock 資料
            dataSetResultCache.invalidateAll();
            useSource("mysql", "jdbc:mysql://h:3306/d");
            Long id = create(cachedReq("cache2", 60));
            login(101L, "alice", "愛麗絲");
            dataSetService.getDataSetDataPage("cache2", context("status", "A"));

            // 呼叫：修改資料集（只改名稱，版本號遞增）
            AjDataSetSaveReqVO update = cn.iocoder.yudao.framework.common.util.object.BeanUtils.toBean(
                    dataSetService.getDataSetDetail(id), AjDataSetSaveReqVO.class).setName("改名");
            dataSetService.updateDataSet(update);
            dataSetService.getDataSetDataPage("cache2", context("status", "A"));
            // 斷言：重新執行
            assertEquals(2, executedSql.size());

            // 呼叫：資料來源版本變化（其它節點改了資料來源，本節點沒有收到釋放）
            AjDataSourceDO source = dataSourceService.getRequiredDataSourceByCode("ds1");
            source.setVersion(5);
            dataSetService.getDataSetDataPage("cache2", context("status", "A"));
            dataSetService.getDataSetDataPage("cache2", context("status", "A"));
            // 斷言：版本變化後執行一次，之後命中
            assertEquals(3, executedSql.size());
        }

        @Test
        public void testResultCache_bypass() {
            // mock 資料：快取 0、含指令碼的、未登入、匿名分享
            dataSetResultCache.invalidateAll();
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(cachedReq("cache3", 0));
            create(cachedReq("cache4", 60, transform("after", "js", "function dataTransform(data) { return data; }")));
            create(cachedReq("cache5", 60));

            // 呼叫：每種各兩次
            login(101L, "alice", "愛麗絲");
            for (int i = 0; i < 2; i++) {
                dataSetService.getDataSetDataPage("cache3", context("status", "A"));
                dataSetService.getDataSetDataPage("cache4", context("status", "A"));
                AjShareSecurityUtils.executeAsShare(() -> dataSetService.getDataSetDataPage("cache5", context("status", "A")));
            }
            SecurityContextHolder.clearContext();
            dataSetService.getDataSetDataPage("cache5", context("status", "A"));
            dataSetService.getDataSetDataPage("cache5", context("status", "A"));

            // 斷言：都不走快取；匿名分享的結果也沒有被登入使用者的取數複用
            assertEquals(8, executedSql.size());
            assertEquals(0, dataSetResultCache.size());
            login(101L, "alice", "愛麗絲");
            dataSetService.getDataSetDataPage("cache5", context("status", "A"));
            assertEquals(Arrays.asList("A", 101L), executedArgs.get(8));
        }

        @Test
        public void testResultCache_ttlAndGlobalSwitch() throws InterruptedException {
            // mock 資料
            dataSetResultCache.invalidateAll();
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(cachedReq("cache6", 1));
            login(101L, "alice", "愛麗絲");

            // 呼叫：1 秒內命中，過期後重新執行
            dataSetService.getDataSetDataPage("cache6", context("status", "A"));
            dataSetService.getDataSetDataPage("cache6", context("status", "A"));
            assertEquals(1, executedSql.size());
            Thread.sleep(1100);
            dataSetService.getDataSetDataPage("cache6", context("status", "A"));
            assertEquals(2, executedSql.size());

            // 呼叫：全域性上限為 0 時關閉
            int old = ajReportProperties.getCache().getMaxTtlSeconds();
            ajReportProperties.getCache().setMaxTtlSeconds(0);
            try {
                dataSetService.getDataSetDataPage("cache6", context("status", "A"));
                dataSetService.getDataSetDataPage("cache6", context("status", "A"));
            } finally {
                ajReportProperties.getCache().setMaxTtlSeconds(old);
            }
            assertEquals(4, executedSql.size());
        }

        @Test
        public void testResultCache_dataSourceTypeDisabledInDict() {
            // mock 資料：同一資料集、同一使用者、同樣的引數，即同一個快取鍵
            dataSetResultCache.invalidateAll();
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(cachedReq("cache10", 60));
            login(101L, "alice", "愛麗絲");
            dataSetService.getDataSetDataPage("cache10", context("status", "A"));
            assertEquals(1, executedSql.size());

            // 呼叫：資料來源自身關閉（status）：按已有規則繼續為已繫結的資料集取數，命中快取
            dataSourceService.getRequiredDataSourceByCode("ds1").setStatus(CommonStatusEnum.DISABLE.getStatus());
            dataSetService.getDataSetDataPage("cache10", context("status", "A"));
            assertEquals(1, executedSql.size());

            // 呼叫：宿主字典停用 mysql 型別：命中前同樣驗證，已快取的結果不返回，與不快取時的錯誤碼相同
            doThrow(exception(AJ_DATA_SOURCE_TYPE_DISABLED, "mysql")).when(dataSourceService).validateDataSourceQueryable(any());
            assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("cache10", context("status", "A")),
                    AJ_DATA_SOURCE_TYPE_DISABLED);
            assertEquals(1, executedSql.size());
            verify(dataSourceService, times(3)).validateDataSourceQueryable(any());

            // 呼叫：重新啟用：TTL 內同一個鍵仍命中，不放寬也不延長快取
            doReturn(AjDataSourceTypeEnum.MYSQL).when(dataSourceService).validateDataSourceQueryable(any());
            dataSetService.getDataSetDataPage("cache10", context("status", "A"));
            assertEquals(1, executedSql.size());
        }

        @Test
        public void testResultCache_savedAndValidated() {
            // 呼叫：儲存的快取時長，空按 0；超過上限驗證不透過
            useSource("mysql", "jdbc:mysql://h:3306/d");
            Long id = create(cachedReq("cache7", 30));
            AjDataSetSaveReqVO reqVO = sqlReq("cache8", "select 1");
            Long id2 = create(reqVO);
            assertEquals(30, dataSetService.getDataSetDetail(id).getCacheTime());
            assertEquals(0, dataSetService.getDataSetDetail(id2).getCacheTime());
            AjDataSetSaveReqVO invalid = cachedReq("cache9", AjDataSetSaveReqVO.CACHE_TIME_MAX + 1);
            assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(invalid));
        }

        @Test
        public void testShareParams_onlyDeclaredAndPage() {
            // mock 資料：資料集只宣告瞭 status；SQL 裡另寫了未宣告的 ${region}
            useSource("mysql", "jdbc:mysql://h:3306/d");
            AjDataSetSaveReqVO reqVO = sqlReq("share1", "select id from biz_order where status = '${status}'"
                    + " and region = '${region}' order by id");
            AjDataSetSaveReqVO.Param status = new AjDataSetSaveReqVO.Param();
            status.setName("status").setRequired(false);
            reqVO.getParams().add(status);
            create(reqVO);

            // 呼叫：按匿名分享取數，請求帶宣告的引數、未宣告的引數和分頁引數
            AjShareSecurityUtils.executeAsShare(() -> dataSetService.getDataSetDataPage("share1",
                    context("status", "A", "region", "east", "pageNo", "2", "pageSize", "5")));

            // 斷言：只繫結宣告的引數，未宣告的按預設（文字 "null"，同引數缺失）；分頁照常生效（count + limit 5,5）
            assertEquals(2, executedSql.size());
            assertEquals(Arrays.asList("A", "null"), executedArgs.get(0));
            assertTrue(executedSql.get(1).endsWith("limit 5,5"), executedSql.get(1));
            assertEquals(Arrays.asList("A", "null"), executedArgs.get(1));

            // 呼叫，並斷言：管理後台（非分享）取數不受影響，仍接受請求裡的引數
            dataSetService.getDataSetDataPage("share1", context("status", "A", "region", "east"));
            assertEquals(Arrays.asList("A", "east"), executedArgs.get(2));
        }

        @Test
        public void testLoginParams_anonymousQuotedNullOnlyForSoleLoginPlaceholder() {
            // mock 資料：登入變數與其他文字同在一個引號裡；普通引數缺失（null）
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(sqlReq("login6", "select id from biz_order where owner = '${loginUsername}'"
                    + " and remark like '%${loginNickname}%' and status = '${status}'"));

            // 呼叫
            AjShareSecurityUtils.executeAsShare(() -> dataSetService.getDataSetDataPage("login6", context()));

            // 斷言：只有完全由登入變陣列成的引號寫成 NULL；混寫的登入變數、普通引數仍按原約定拼入文字 "null"
            assertEquals("select id from biz_order where owner = NULL and remark like ? and status = ?", executedSql.get(0));
            assertEquals(Arrays.asList("%null%", "null"), executedArgs.get(0));
        }

        @Test
        public void testLoginParams_adminUserQuotedValues() {
            // mock 資料：普通登入使用者，引號裡的登入變數、普通引數
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(sqlReq("login7", "select id from biz_order where owner = '${loginUsername}'"
                    + " and remark like '%${loginNickname}%' and status = '${status}'"));
            login(101L, "alice", "愛麗絲");

            // 呼叫
            dataSetService.getDataSetDataPage("login7", context("status", "A"));

            // 斷言：有值時按字串繫結，同普通引數
            assertEquals("select id from biz_order where owner = ? and remark like ? and status = ?", executedSql.get(0));
            assertEquals(Arrays.asList("alice", "%愛麗絲%", "A"), executedArgs.get(0));
        }

        @Test
        public void testLoginParams_previewUsesCurrentUser() {
            // mock 資料
            useSource("mysql", "jdbc:mysql://h:3306/d");
            login(101L, "alice", "愛麗絲", "report_viewer");
            grantPermissions(PermissionConstants.AJ_DATA_SET_UPDATE);
            AjDataSetTestReqVO reqVO = new AjDataSetTestReqVO();
            reqVO.setType("sql").setSourceCode("ds1").setQuery("select id from biz_order where owner_id = ${loginUserId}");

            // 呼叫
            dataSetService.testDataSet(reqVO);

            // 斷言：測試預覽與正式取數同一條路徑
            assertEquals(Collections.singletonList(101L), executedArgs.get(0));
        }

        // ========== PRO.04 分頁 ==========

        @Test
        public void testPage_postgresql() {
            // mock 資料
            useSource("postgresql", "jdbc:postgresql://h:5432/d");
            create(sqlReq("page1", "select id from biz_order where status = '${status}' -- 註解"));

            // 呼叫：第 3 頁、第 1 頁
            assertEquals(12L, dataSetService.getDataSetDataPage("page1", context("status", "A", "pageNo", "3", "pageSize", "5")).getTotal());
            dataSetService.getDataSetDataPage("page1", context("status", "A", "pageNo", "1", "pageSize", "5"));

            // 斷言：count 子查詢；LIMIT ? OFFSET ? 先條數後偏移量，追加在範本的繫結值之後；行註解不吞掉分頁
            assertEquals("select count(1) as count from (select id from biz_order where status = ? -- 註解\n) as gaeaExecute",
                    executedSql.get(0));
            assertEquals("select id from biz_order where status = ? -- 註解\n LIMIT ? OFFSET ?", executedSql.get(1));
            assertEquals(Arrays.asList("A", 5L, 10L), executedArgs.get(1));
            // 斷言：第 1 頁偏移量為 0，PostgreDialect 只追加 LIMIT ?，不帶 OFFSET 及其繫結值
            assertEquals("select id from biz_order where status = ? -- 註解\n LIMIT ?", executedSql.get(3));
            assertEquals(Arrays.asList("A", 5L), executedArgs.get(3));
        }

        @Test
        public void testPage_oracle() {
            // mock 資料：只驗證 SQL 和繫結順序，未在真實 Oracle 上執行
            useSource("oracle", "jdbc:oracle:thin:@//h:1521/orcl");
            create(sqlReq("page2", "select id from biz_order where status = '${status}' order by id"));

            // 呼叫
            dataSetService.getDataSetDataPage("page2", context("status", "A", "pageNo", "3", "pageSize", "4"));

            // 斷言：表別名前不寫 as；OFFSET ? ROWS FETCH NEXT ? ROWS ONLY 先偏移量後條數
            assertEquals("select count(1) as count from (select id from biz_order where status = ? order by id\n) gaeaExecute",
                    executedSql.get(0));
            assertEquals("select id from biz_order where status = ? order by id\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY", executedSql.get(1));
            assertEquals(Arrays.asList("A", 8L, 4L), executedArgs.get(1));
        }

        @Test
        public void testPage_kingbaseAndOpenGauss() {
            for (String[] source : new String[][]{{"Kingbase", "jdbc:kingbase8://h:54321/test"},
                    {"openGauss", "jdbc:opengauss://h:5432/postgres"}}) {
                // mock 資料：只驗證 SQL 和繫結順序，未在真實人大金倉、openGauss 上執行
                executedSql.clear();
                executedArgs.clear();
                useSource(source[0], source[1]);
                String code = "page_" + source[0];
                create(sqlReq(code, "select id from biz_order where status = '${status}' order by id"));

                // 呼叫：最後一頁（共 12 行，每頁 5 行，第 3 頁）、第 1 頁
                assertEquals(12L, dataSetService.getDataSetDataPage(code,
                        context("status", "A", "pageNo", "3", "pageSize", "5")).getTotal(), source[0]);
                dataSetService.getDataSetDataPage(code, context("status", "A", "pageNo", "1", "pageSize", "5"));

                // 斷言：同 PostgreSQL：count 子查詢帶 as；LIMIT ? OFFSET ? 先條數後偏移量，排在範本的繫結值之後
                assertEquals("select count(1) as count from (select id from biz_order where status = ? order by id\n) as gaeaExecute",
                        executedSql.get(0), source[0]);
                assertEquals(Collections.singletonList("A"), executedArgs.get(0), source[0]);
                assertEquals("select id from biz_order where status = ? order by id\n LIMIT ? OFFSET ?", executedSql.get(1), source[0]);
                assertEquals(Arrays.asList("A", 5L, 10L), executedArgs.get(1), source[0]);
                // 斷言：第 1 頁偏移量為 0，只追加 LIMIT ?
                assertEquals("select id from biz_order where status = ? order by id\n LIMIT ?", executedSql.get(3), source[0]);
                assertEquals(Arrays.asList("A", 5L), executedArgs.get(3), source[0]);
            }
        }

        @Test
        public void testPage_dameng() {
            // mock 資料：只驗證 SQL 和繫結順序，未在真實達夢上執行
            useSource("dameng", "jdbc:dm://h:5236");
            create(sqlReq("page_dm", "select id from biz_order where status = '${status}' order by id"));

            // 呼叫：最後一頁、第 1 頁
            assertEquals(12L, dataSetService.getDataSetDataPage("page_dm",
                    context("status", "A", "pageNo", "3", "pageSize", "5")).getTotal());
            dataSetService.getDataSetDataPage("page_dm", context("status", "A", "pageNo", "1", "pageSize", "5"));

            // 斷言：同 Oracle 12c：表別名前不寫 as；count 列不起別名（按第一列讀取總數）；
            // OFFSET ? ROWS FETCH NEXT ? ROWS ONLY 先偏移量後條數，不多出行號列
            assertEquals("select count(1) from (select id from biz_order where status = ? order by id\n) gaeaExecute",
                    executedSql.get(0));
            assertEquals("select id from biz_order where status = ? order by id\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                    executedSql.get(1));
            assertEquals(Arrays.asList("A", 10L, 5L), executedArgs.get(1));
            assertEquals(Arrays.asList("A", 0L, 5L), executedArgs.get(3));
        }

        @Test
        public void testPage_otherTypesStillNotSupported() {
            // mock 資料：SQL Server、人大金倉、openGauss、達夢已支援，這裡用 Impala
            useSource("kudu_impala", "jdbc:impala://h:21050/ods");
            create(sqlReq("page3", "select id from biz_order"));

            // 呼叫，並斷言異常：其餘型別同源不支援分頁
            assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("page3", context("pageNo", "1", "pageSize", "5")),
                    AJ_DATA_SET_PAGE_NOT_SUPPORTED);
        }

        @Test
        public void testPage_sapHana() {
            // mock 資料：只驗證 SQL 和繫結順序，未在真實 SAP HANA 上執行
            useSource("sap_hana", "jdbc:sap://h:30013/?databaseName=HXE");
            create(sqlReq("page4", "select id from biz_order where status = '${status}' order by id"));

            // 呼叫
            assertEquals(12L, dataSetService.getDataSetDataPage("page4", context("status", "A", "pageNo", "3", "pageSize", "4")).getTotal());

            // 斷言：count 列不起別名、表別名前不寫 as；LIMIT ? OFFSET ? 追加在 ORDER BY 之後，先條數後偏移量
            assertEquals("select count(1) from (select id from biz_order where status = ? order by id\n) gaeaExecute",
                    executedSql.get(0));
            assertEquals("select id from biz_order where status = ? order by id\n LIMIT ? OFFSET ?", executedSql.get(1));
            assertEquals(Arrays.asList("A", 4L, 8L), executedArgs.get(1));
        }

        @Test
        public void testPage_genericJdbcWithSapUrl() {
            // mock 資料：通用 jdbc 型別填 SAP HANA 的連線串
            useSource("jdbc", " JDBC:SAP://h:30015");
            create(sqlReq("page5", "select id from biz_order order by id"));

            // 呼叫
            dataSetService.getDataSetDataPage("page5", context("pageNo", "1", "pageSize", "5"));

            // 斷言：按 SAP HANA 分頁；第 1 頁只追加 LIMIT ?
            assertEquals("select count(1) from (select id from biz_order order by id\n) gaeaExecute", executedSql.get(0));
            assertEquals("select id from biz_order order by id\n LIMIT ?", executedSql.get(1));
            assertEquals(Collections.singletonList(5L), executedArgs.get(1));
        }

        @Test
        public void testPage_genericJdbcDomesticUrls() {
            // 準備引數：通用 jdbc 型別填芋道國產信創資料庫文件給出的連線串（UP-F16）；只驗證 SQL 和繫結順序，真庫由 QA 容器另驗
            String sql = "select id from biz_order where status = ? order by id";
            String aliasCount = "select count(1) as count from (" + sql + "\n) as gaeaExecute";
            String portableCount = "select count(1) from (" + sql + "\n) gaeaExecute";
            String[][] cases = {
                    // OceanBase、TiDB、PolarDB MySQL 版、PolarDB-X：MySQL 驅動，同 MySQL 的 limit 偏移量,條數
                    {"jdbc:mysql://h:2881/test", aliasCount, sql + "\n limit 10,5", "[A]"},
                    {"JDBC:MARIADB://h:3306/test", aliasCount, sql + "\n limit 10,5", "[A]"},
                    // 瀚高、openGauss、Vastbase（p 版驅動）、PolarDB PostgreSQL 版：PostgreSQL 驅動，同 PostgreSQL
                    {" jdbc:postgresql://h:5866/highgo", aliasCount, sql + "\n LIMIT ? OFFSET ?", "[A, 5, 10]"},
                    // 瀚高、GaussDB、MogDB 的原生驅動：同 PostgreSQL
                    {"jdbc:highgo://h:5866/highgo", aliasCount, sql + "\n LIMIT ? OFFSET ?", "[A, 5, 10]"},
                    {"jdbc:gaussdb://h:8000/postgres", aliasCount, sql + "\n LIMIT ? OFFSET ?", "[A, 5, 10]"},
                    {"jdbc:opengauss://h:15432/postgres", aliasCount, sql + "\n LIMIT ? OFFSET ?", "[A, 5, 10]"},
                    // 人大金倉、達夢：同各自的專用型別
                    {"jdbc:kingbase8://h:54321/test", aliasCount, sql + "\n LIMIT ? OFFSET ?", "[A, 5, 10]"},
                    {"jdbc:dm://h:5236", portableCount, sql + "\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY", "[A, 10, 5]"},
                    // 神通：limit 偏移量,條數（同 MyBatis Plus 的 DbType.OSCAR）；count 列不起別名、表別名前不寫 as
                    {"jdbc:oscar://h:2003/OSRDB", portableCount, sql + "\n limit 10,5", "[A]"},
            };
            for (int i = 0; i < cases.length; i++) {
                String[] item = cases[i];
                executedSql.clear();
                executedArgs.clear();
                useSource("jdbc", item[0]);
                String code = "page_generic_" + i;
                create(sqlReq(code, "select id from biz_order where status = '${status}' order by id"));

                // 呼叫：第 3 頁，每頁 5 條
                assertEquals(12L, dataSetService.getDataSetDataPage(code,
                        context("status", "A", "pageNo", "3", "pageSize", "5")).getTotal(), item[0]);

                // 斷言：count 與分頁 SQL；分頁的繫結值排在範本的繫結值之後
                assertEquals(item[1], executedSql.get(0), item[0]);
                assertEquals(Collections.singletonList("A"), executedArgs.get(0), item[0]);
                assertEquals(item[2], executedSql.get(1), item[0]);
                assertEquals(item[3], String.valueOf(executedArgs.get(1)), item[0]);
            }
        }

        @Test
        public void testPage_genericJdbcHive() {
            // mock 資料：通用 jdbc 型別填 Apache Hive（HiveServer2）的連線串；SQL 同 QA 容器實測（apache/hive:4.0.1）的派生表 + 頂層 ORDER BY，
            // 末尾帶行註解
            useSource("jdbc", " JDBC:HIVE2://h:10000/default");
            create(sqlReq("page_hive", "select x.qa_id as qa_id from (select 1 as qa_id union all select 2 as qa_id) x"
                    + " where x.qa_id >= ${minimum} and x.name = '${name}' order by x.qa_id -- 末尾註解"));
            String bound = "select x.qa_id as qa_id from (select 1 as qa_id union all select 2 as qa_id) x"
                    + " where x.qa_id >= ? and x.name = ? order by x.qa_id -- 末尾註解";

            // 呼叫：第 1 頁、第 3 頁，每頁 3 條
            assertEquals(12L, dataSetService.getDataSetDataPage("page_hive",
                    context("minimum", "2", "name", "a", "pageNo", "1", "pageSize", "3")).getTotal());
            dataSetService.getDataSetDataPage("page_hive", context("minimum", "2", "name", "a", "pageNo", "3", "pageSize", "3"));

            // 斷言：count 同 MySQL，包原查詢（含派生表裡的 ORDER BY），繫結值同原 SQL：數字按數字、字串按字串
            assertEquals("select count(1) as count from (" + bound + "\n) as gaeaExecute", executedSql.get(0));
            assertEquals(Arrays.asList(2L, "a"), executedArgs.get(0));
            // 斷言：LIMIT 偏移量,行數 寫成非負整數常量（Hive 2.0 起支援），換行隔開不被行註解吞掉；第 1 頁偏移量為 0；不增加繫結值
            assertEquals(bound + "\n limit 0,3", executedSql.get(1));
            assertEquals(Arrays.asList(2L, "a"), executedArgs.get(1));
            assertEquals(bound + "\n limit 6,3", executedSql.get(3));
            assertEquals(Arrays.asList(2L, "a"), executedArgs.get(3));
        }

        @Test
        public void testPage_genericJdbcOtherUrlsNotSupported() {
            // 準備引數：文件標明暫不支援的 PolarDB 相容 Oracle、未適配的 Vastbase v 版與 OceanBase 原生驅動、通用型別的 SQL Server、
            // HiveServer1 的 jdbc:hive:（只認 HiveServer2 的 jdbc:hive2:）、未知連線串
            String[] urls = {"jdbc:polardb://h:1521/polardb", "jdbc:vastbase://h:5432/vastbase", "jdbc:oceanbase://h:2881/test",
                    "jdbc:sqlserver://h:1433;databaseName=d", "jdbc:impala://h:21050/ods", "jdbc:hive://h:10000/default",
                    "jdbc:unknown://h/d"};
            for (int i = 0; i < urls.length; i++) {
                executedSql.clear();
                useSource("jdbc", urls[i]);
                String code = "page_generic_other_" + i;
                create(sqlReq(code, "select id from biz_order"));

                // 呼叫，並斷言異常：仍不支援分頁，也不執行 count
                assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage(code, context("pageNo", "1", "pageSize", "5")),
                        AJ_DATA_SET_PAGE_NOT_SUPPORTED);
                assertTrue(executedSql.isEmpty(), urls[i]);
                // 呼叫，並斷言：不分頁時照常取數，SQL 原樣執行
                dataSetService.getDataSetDataPage(code, context());
                assertEquals(Collections.singletonList("select id from biz_order"), executedSql, urls[i]);
            }
        }

        @Test
        public void testPage_sqlServer() {
            // mock 資料：只驗證 SQL 和繫結順序；派生表、開窗函式里也有 ORDER BY，頂層 ORDER BY 後面跟行註解
            useSource("mssqlserver", "jdbc:sqlserver://h:1433;databaseName=d");
            String sql = "select o.id, sum(o.amount) over (order by o.id) as total"
                    + " from (select top 50 id, amount, status from biz_order order by id desc) o"
                    + " where o.status = '${status}' and o.id in (${ids}) order by o.id -- 末尾註解";
            create(sqlReq("page6", sql));

            // 呼叫：第 3 頁，每頁 4 條；in 列表兩個元素
            assertEquals(12L, dataSetService.getDataSetDataPage("page6",
                    context("status", "A", "ids", Arrays.asList(2, "6"), "pageNo", "3", "pageSize", "4")).getTotal());

            // 斷言：count 用 COUNT_BIG，子查詢末尾加 OFFSET 0 ROWS（派生表裡只有 ORDER BY 不合法），繫結值同原 SQL
            String bound = "select o.id, sum(o.amount) over (order by o.id) as total"
                    + " from (select top 50 id, amount, status from biz_order order by id desc) o"
                    + " where o.status = ? and o.id in (?, ?) order by o.id -- 末尾註解";
            assertEquals("select count_big(1) as count from (" + bound + "\nOFFSET 0 ROWS\n) as gaeaExecute", executedSql.get(0));
            assertEquals(Arrays.asList("A", 2, 6L), executedArgs.get(0));
            // 斷言：保留頂層 ORDER BY；OFFSET ? ROWS FETCH NEXT ? ROWS ONLY 先偏移量後條數，追加在原繫結值之後
            assertEquals(bound + "\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY", executedSql.get(1));
            assertEquals(Arrays.asList("A", 2, 6L, 8L, 4L), executedArgs.get(1));

            // 呼叫：第 1 頁，空列表
            dataSetService.getDataSetDataPage("page6",
                    context("status", "A", "ids", Collections.emptyList(), "pageNo", "1", "pageSize", "5"));

            // 斷言：空列表為 in (NULL)，不佔繫結值；第 1 頁同樣帶 OFFSET ?（偏移量 0）
            String emptyBound = bound.replace("in (?, ?)", "in (NULL)");
            assertEquals("select count_big(1) as count from (" + emptyBound + "\nOFFSET 0 ROWS\n) as gaeaExecute", executedSql.get(2));
            assertEquals(Collections.singletonList("A"), executedArgs.get(2));
            assertEquals(emptyBound + "\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY", executedSql.get(3));
            assertEquals(Arrays.asList("A", 0L, 5L), executedArgs.get(3));
            assertSqlServerWallAllows();
        }

        @Test
        public void testPage_sqlServerSemicolonCteAndCrComment() {
            // mock 資料：末尾分號 + 行註解；CTE 兩處引數；單獨 CR 結尾的行註解後的 ORDER BY；Druid 解析不了的 SQL
            useSource("mssqlserver", "jdbc:sqlserver://h:1433;databaseName=d");
            create(sqlReq("page8", "select id from biz_order where status = '${status}' order by id; -- 末尾註解"));
            create(sqlReq("page9", "with t as (select id, status from biz_order where id > ${min})\n"
                    + "select id from t where status = '${status}' order by id;"));
            create(sqlReq("page10", "select id from biz_order -- 註解\rorder by id"));
            create(sqlReq("page11", "select [x]] y] from biz_order order by 1"));

            // 呼叫
            Map<String, Object> page = context("status", "A", "min", 3, "pageNo", "2", "pageSize", "5");
            for (String code : Arrays.asList("page8", "page9", "page10", "page11")) {
                dataSetService.getDataSetDataPage(code, page);
            }

            // 斷言：去掉末尾分號、保留之後的註解；繫結值不變
            String bound = "select id from biz_order where status = ? order by id -- 末尾註解";
            assertEquals("select count_big(1) as count from (" + bound + "\nOFFSET 0 ROWS\n) as gaeaExecute", executedSql.get(0));
            assertEquals(bound + "\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY", executedSql.get(1));
            assertEquals(Arrays.asList("A", 5L, 5L), executedArgs.get(1));
            // 斷言：CTE 的 WITH 子句放在 count 最前，只包主查詢；分頁 SQL 為原文去掉分號；繫結值先後不變
            String with = "with t as (select id, status from biz_order where id > ?)\n";
            String body = "select id from t where status = ? order by id";
            assertEquals(with + "select count_big(1) as count from (" + body + "\nOFFSET 0 ROWS\n) as gaeaExecute", executedSql.get(2));
            assertEquals(Arrays.asList(3, "A"), executedArgs.get(2));
            assertEquals(with + body + "\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY", executedSql.get(3));
            assertEquals(Arrays.asList(3, "A", 5L, 5L), executedArgs.get(3));
            // 斷言：CR 結尾的行註解不吞掉 ORDER BY，照常分頁
            assertEquals("select id from biz_order -- 註解\rorder by id\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY", executedSql.get(5));
            // 斷言：Druid 解析不了時按原 SQL 分頁，交給 WallFilter、資料庫報錯
            assertEquals("select count_big(1) as count from (select [x]] y] from biz_order order by 1\nOFFSET 0 ROWS\n) as gaeaExecute",
                    executedSql.get(6));
            assertSqlServerWallAllows(0, 1, 2, 3, 4, 5);
        }

        /**
         * 斷言：執行的 SQL 都能透過 SQL Server 方言預設配置的 WallFilter（同 AjJdbcManager 的 wall 過濾器）；
         * 每條新建：它按引數化後的 SQL 快取結論
         *
         * @param indexes 要檢查的 SQL 下標；不傳時檢查全部
         */
        private void assertSqlServerWallAllows(int... indexes) {
            List<String> sqls = new ArrayList<>();
            if (indexes.length == 0) {
                sqls.addAll(executedSql);
            }
            for (int index : indexes) {
                sqls.add(executedSql.get(index));
            }
            for (String sql : sqls) {
                assertEquals(Collections.emptyList(), new SQLServerWallProvider().check(sql).getViolations(), sql);
            }
        }

        @Test
        public void testPage_sqlServerRequiresTopLevelOrderBy() {
            // mock 資料：沒有頂層 ORDER BY 的寫法——ORDER BY 只在派生表、開窗函式、字串、註解、識別符號裡
            useSource("mssqlserver", "jdbc:sqlserver://h:1433;databaseName=d");
            List<String> sqls = Arrays.asList(
                    "select id from biz_order where status = '${status}'",
                    "select o.id from (select top 5 id from biz_order order by id) o",
                    "select id, sum(amount) over (partition by status order by id) as total from biz_order",
                    "select id from biz_order where remark <> 'order by id' -- order by id",
                    "select id as [order by] from biz_order /* order by id */",
                    "select id from biz_order where 'ORDER BY' = 'ORDER BY'");
            for (int i = 0; i < sqls.size(); i++) {
                create(sqlReq("page7_" + i, sqls.get(i)));
            }

            // 呼叫，並斷言異常：分頁前報錯，不執行 count、不補偽排序
            for (int i = 0; i < sqls.size(); i++) {
                String code = "page7_" + i;
                assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage(code,
                        context("status", "A", "pageNo", "1", "pageSize", "5")), AJ_DATA_SET_PAGE_ORDER_REQUIRED);
            }
            assertEquals(Collections.emptyList(), executedSql);

            // 呼叫，並斷言：不分頁時照常執行原 SQL
            dataSetService.getDataSetDataPage("page7_0", context("status", "A"));
            assertEquals(Collections.singletonList("select id from biz_order where status = ?"), executedSql);
        }

        @Test
        public void testPage_sqlServerTopAndOffset() {
            // mock 資料：頂層 TOP 帶引數、已自帶 OFFSET FETCH、CTE 主查詢 TOP 且末尾分號（SQL Server 不允許 TOP 與 OFFSET 同層，錯誤 10741）
            useSource("mssqlserver", "jdbc:sqlserver://h:1433;databaseName=d");
            create(sqlReq("page12", "select top (${n}) id, amount from biz_order where status = '${status}' order by id desc"));
            create(sqlReq("page13", "select id from biz_order order by id offset 10 rows fetch next 20 rows only"));
            create(sqlReq("page14", "with t as (select id from biz_order where id > ${min})\nselect top 10 id from t order by 1;"));

            // 呼叫：第 2 頁，每頁 5 條
            Map<String, Object> page = context("n", 20, "status", "A", "min", 3, "pageNo", "2", "pageSize", "5");
            for (String code : Arrays.asList("page12", "page13", "page14")) {
                assertEquals(12L, dataSetService.getDataSetDataPage(code, page).getTotal());
            }

            // 斷言：count 直接包原查詢，不追加 OFFSET 0 ROWS；總數即 TOP 限定後的行數
            String bound = "select top (?) id, amount from biz_order where status = ? order by id desc";
            assertEquals("select count_big(1) as count from (" + bound + "\n) as gaeaExecute", executedSql.get(0));
            assertEquals(Arrays.asList(20, "A"), executedArgs.get(0));
            // 斷言：包一層派生表，TOP、ORDER BY 原樣保留在裡面，外層按同一順序分頁；繫結值原查詢在前、分頁在後
            assertEquals("select * from (" + bound + "\n) as gaeaPage order by [id] DESC\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                    executedSql.get(1));
            assertEquals(Arrays.asList(20, "A", 5L, 5L), executedArgs.get(1));
            // 斷言：已自帶 OFFSET FETCH 時同樣包一層，在原視窗裡分頁
            String offsetSql = "select id from biz_order order by id offset 10 rows fetch next 20 rows only";
            assertEquals("select count_big(1) as count from (" + offsetSql + "\n) as gaeaExecute", executedSql.get(2));
            assertEquals("select * from (" + offsetSql + "\n) as gaeaPage order by [id]\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                    executedSql.get(3));
            // 斷言：CTE 的 WITH 子句在最前，只包主查詢；去掉末尾分號；序號排序原樣
            String with = "with t as (select id from biz_order where id > ?)\n";
            String body = "select top 10 id from t order by 1";
            assertEquals(with + "select count_big(1) as count from (" + body + "\n) as gaeaExecute", executedSql.get(4));
            assertEquals(with + "select * from (" + body + "\n) as gaeaPage order by 1\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                    executedSql.get(5));
            assertEquals(Arrays.asList(3, 5L, 5L), executedArgs.get(5));
            assertSqlServerWallAllows();
        }

        @Test
        public void testPage_sqlServerTopOrderNotColumn() {
            // mock 資料：頂層 TOP，排序項不在結果裡，外層無法按同一順序分頁
            useSource("mssqlserver", "jdbc:sqlserver://h:1433;databaseName=d");
            create(sqlReq("page15", "select top 50 id from biz_order order by amount desc"));

            // 呼叫，並斷言異常：分頁前報錯，不執行 count、不猜排序
            assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("page15",
                    context("pageNo", "1", "pageSize", "5")), AJ_DATA_SET_PAGE_ORDER_NOT_COLUMN);
            assertEquals(Collections.emptyList(), executedSql);

            // 呼叫，並斷言：不分頁時照常執行原 SQL
            dataSetService.getDataSetDataPage("page15", context());
            assertEquals(Collections.singletonList("select top 50 id from biz_order order by amount desc"), executedSql);

            // 呼叫，並斷言異常：排序與結果列的表示式寫法相同，但各自繫結引數（值可能不同），不當作同一列
            executedSql.clear();
            create(sqlReq("page16", "select top (3) id * ${displayScale} as item_id from biz_order order by id * ${sortScale} desc"));
            assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("page16",
                    context("displayScale", 1, "sortScale", -1, "pageNo", "1", "pageSize", "1")), AJ_DATA_SET_PAGE_ORDER_NOT_COLUMN);
            assertEquals(Collections.emptyList(), executedSql);
        }

        @Test
        public void testPage_sqlServerTopOrderCaseByCollation() {
            // mock 資料：頂層 TOP，投影別名 QA_ID、排序寫成 qa_id（僅大小寫不同）
            useSource("mssqlserver", "jdbc:sqlserver://h:1433;databaseName=d");
            String bound = "select top (7) id as QA_ID from biz_order where id >= ? order by qa_id";
            create(sqlReq("page17", "select top (7) id as QA_ID from biz_order where id >= ${minimum} order by qa_id"));
            Map<String, Object> page = context("minimum", 2, "pageNo", "2", "pageSize", "3");

            // 呼叫：庫不區分大小寫（如 Chinese_PRC_CI_AS，ComparisonStyle 為 196609，第 1 位為 1）
            mockCollationQuery(196609);
            assertEquals(12L, dataSetService.getDataSetDataPage("page17", page).getTotal());
            // 斷言：先查一次庫的排序規則，再按投影裡的寫法 [QA_ID] 在外層分頁；繫結值不變
            assertEquals(AjJdbcManager.SQL_SERVER_CASE_INSENSITIVE_SQL, executedSql.get(0));
            assertEquals(Collections.emptyList(), executedArgs.get(0));
            assertEquals("select count_big(1) as count from (" + bound + "\n) as gaeaExecute", executedSql.get(1));
            assertEquals("select * from (" + bound + "\n) as gaeaPage order by [QA_ID]\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                    executedSql.get(2));
            assertEquals(Arrays.asList(2, 3L, 3L), executedArgs.get(2));
            assertSqlServerWallAllows();

            // 呼叫，並斷言異常：庫區分大小寫（如 Chinese_PRC_CS_AS，196608）或查不到（null）時 qa_id 可能是另一列，
            // 照舊報錯，只查了排序規則、不執行 count
            for (Integer style : Arrays.asList(196608, null)) {
                executedSql.clear();
                executedArgs.clear();
                mockCollationQuery(style);
                assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("page17", page), AJ_DATA_SET_PAGE_ORDER_NOT_COLUMN);
                assertEquals(Collections.singletonList(AjJdbcManager.SQL_SERVER_CASE_INSENSITIVE_SQL), executedSql);
            }

            // 呼叫，並斷言：寫法完全相同時直接對應，不查排序規則
            executedSql.clear();
            create(sqlReq("page18", "select top (7) id as QA_ID from biz_order order by QA_ID"));
            dataSetService.getDataSetDataPage("page18", context("pageNo", "1", "pageSize", "3"));
            assertFalse(executedSql.contains(AjJdbcManager.SQL_SERVER_CASE_INSENSITIVE_SQL));
        }

        /**
         * 在 {@link #useSource} 的基礎上，查 SQL Server 排序規則的固定查詢返回 style（ComparisonStyle）
         */
        private void mockCollationQuery(Integer style) {
            when(jdbcManager.query(any(), any(), any(BoundSql.class), any())).thenAnswer(invocation -> {
                BoundSql boundSql = invocation.getArgument(2);
                executedSql.add(boundSql.getSql());
                executedArgs.add(AjSqlTemplate.getArgs(boundSql));
                JSONObject row = new JSONObject();
                if (AjJdbcManager.SQL_SERVER_CASE_INSENSITIVE_SQL.equals(boundSql.getSql())) {
                    row.put("style", style);
                } else if (boundSql.getSql().contains("select count_big(1) as count from (")) {
                    row.put("count", 12);
                } else {
                    row.put("id", 1);
                }
                return new ArrayList<>(Collections.singletonList(row));
            });
        }

        @Test
        public void testExecute_mongodb_dispatchWithTypedParamsAndPage() {
            // mock 資料：MongoDB 資料來源 ds2，執行器返回一行、總數 7
            AjDataSourceDO source = new AjDataSourceDO().setCode("ds2").setName("文件庫").setType("mongodb")
                    .setConfig("{\"connectUrl\":\" mongodb://h:27017 \",\"database\":\"report\",\"username\":\"\",\"password\":\"\"}");
            source.setId(2L);
            when(dataSourceService.getRequiredDataSourceByCode("ds2")).thenReturn(source);
            JSONObject row = new JSONObject();
            row.put("name", "a");
            when(mongoExecutor.query(any(AjMongoConnectionConfig.class), anyString(), any(), any()))
                    .thenReturn(new PageResult<>(new ArrayList<>(Collections.singletonList(row)), 7L));
            login(101L, "alice", "愛麗絲");
            String query = "{\"collection\":\"orders\",\"filter\":{\"status\":\"${status}\"}}";
            AjDataSetSaveReqVO reqVO = sqlReq("mongo1", query);
            reqVO.setSourceCode("ds2");
            create(reqVO);

            // 呼叫
            PageResult<JSONObject> result = dataSetService.getDataSetDataPage("mongo1", context("status", 2, "pageNo", "2", "pageSize", "5"));

            // 斷言：已儲存的連線配置（去首尾空白）、查詢配置原樣交給執行器，引數保持型別、不寫入登入使用者變數；分頁引數解析後傳入；不經過 JDBC
            @SuppressWarnings("unchecked")
            ArgumentCaptor<Map<String, Object>> params = ArgumentCaptor.forClass(Map.class);
            ArgumentCaptor<PageParam> page = ArgumentCaptor.forClass(PageParam.class);
            ArgumentCaptor<AjMongoConnectionConfig> config = ArgumentCaptor.forClass(AjMongoConnectionConfig.class);
            verify(mongoExecutor).query(config.capture(), eq(query), params.capture(), page.capture());
            assertEquals("mongodb://h:27017", config.getValue().getConnectUrl());
            assertEquals("report", config.getValue().getDatabase());
            assertEquals(2, params.getValue().get("status"));
            assertFalse(params.getValue().containsKey("loginUserId"));
            assertEquals(2, page.getValue().getPageNo());
            assertEquals(5, page.getValue().getPageSize());
            assertEquals(7L, result.getTotal());
            assertEquals("a", result.getList().get(0).getString("name"));
            verifyNoInteractions(jdbcManager, redisExecutor);
        }

        @Test
        public void testExecute_redis_dispatchWithoutPage() {
            // mock 資料：Redis 資料來源 ds3
            AjDataSourceDO source = new AjDataSourceDO().setCode("ds3").setName("快取").setType("redis")
                    .setConfig("{\"host\":\"h\",\"port\":\"6379\",\"database\":\"\",\"username\":\"\",\"password\":\"\",\"ssl\":\"\"}");
            source.setId(3L);
            when(dataSourceService.getRequiredDataSourceByCode("ds3")).thenReturn(source);
            when(redisExecutor.query(any(AjRedisConnectionConfig.class), anyString(), any(), any())).thenReturn(new PageResult<>(new ArrayList<>(), 0L));
            String query = "{\"dataType\":\"hash\",\"key\":\"report:${month}\"}";
            AjDataSetSaveReqVO reqVO = sqlReq("redis1", query);
            reqVO.setSourceCode("ds3");
            create(reqVO);

            // 呼叫
            dataSetService.getDataSetDataPage("redis1", context("month", "2026-11"));

            // 斷言：已儲存的連線配置按 Redis 的規則解析（庫編號為空時為 0）；不帶分頁引數時 page 為 null
            verify(redisExecutor).query(argThat((AjRedisConnectionConfig config) -> "h".equals(config.getHost())
                            && config.getPort() == 6379 && config.getDatabase() == 0 && !config.getSsl()),
                    eq(query), argThat(map -> "2026-11".equals(map.get("month"))), isNull());
            verifyNoInteractions(jdbcManager, mongoExecutor);
        }

        // ========== UP-F15 動態 SQL ==========

        @Test
        public void testDynamicSql_beforeTransformLoginRolesAndPostgresqlPage() {
            // mock 資料：前置處理把查詢詞拆成列表；迴圈關鍵字、登入使用者的角色標識
            useSource("postgresql", "jdbc:postgresql://h:5432/d");
            login(101L, "alice", "愛麗絲", "r2", "r1");
            create(sqlReq("dyn2", "--#dynamic\n"
                            + "select id from biz_order where 1 = 1\n"
                            + "--#if kws\n"
                            + "and (\n"
                            + "  --#for kw in kws join or\n"
                            + "  name like '%${kw}%'\n"
                            + "  --#end\n"
                            + ")\n"
                            + "--#end\n"
                            + "--#if loginRoleCodes\n"
                            + "and role in (${loginRoleCodes})\n"
                            + "--#end\n"
                            + "order by id",
                    transform("before", "js", "function dataTransform(data) { data[0].kws = String(data[0].q).split(' '); return data; }")));

            // 呼叫：第 2 頁、每頁 5 條
            PageResult<JSONObject> result = dataSetService.getDataSetDataPage("dyn2", context("q", "b a", "pageNo", "2", "pageSize", "5"));

            // 斷言：前置處理生成的列表按順序重複；角色按服務端引數繫結；count 與當頁同一段 SQL，分頁的繫結值追加在後
            assertEquals(12L, result.getTotal());
            String body = "select id from biz_order where 1 = 1\nand (\n  name like ?\n or name like ?\n)\n"
                    + "and role in (?, ?)\norder by id";
            assertEquals("select count(1) as count from (" + body + "\n) as gaeaExecute", executedSql.get(0));
            assertEquals(Arrays.asList("%b%", "%a%", "r1", "r2"), executedArgs.get(0));
            assertEquals(body + "\n LIMIT ? OFFSET ?", executedSql.get(1));
            assertEquals(Arrays.asList("%b%", "%a%", "r1", "r2", 5L, 5L), executedArgs.get(1));
        }

        @Test
        public void testDynamicSql_shareOnlyDeclaredParams() {
            // mock 資料：資料集只宣告瞭 status；SQL 裡另按未宣告的 region 判斷
            useSource("mysql", "jdbc:mysql://h:3306/d");
            AjDataSetSaveReqVO reqVO = sqlReq("dyn3", "--#dynamic\n"
                    + "select id from biz_order where 1 = 1\n"
                    + "--#if status\n"
                    + "and status = '${status}'\n"
                    + "--#end\n"
                    + "--#if region\n"
                    + "and region = '${region}'\n"
                    + "--#end");
            AjDataSetSaveReqVO.Param status = new AjDataSetSaveReqVO.Param();
            status.setName("status").setRequired(false);
            reqVO.getParams().add(status);
            create(reqVO);

            // 呼叫：匿名分享、管理後台各取一次，請求都帶 region
            AjShareSecurityUtils.executeAsShare(() -> dataSetService.getDataSetDataPage("dyn3", context("status", "A", "region", "east")));
            dataSetService.getDataSetDataPage("dyn3", context("status", "A", "region", "east"));

            // 斷言：匿名分享丟棄未宣告的引數，region 的分支不保留；管理後台照常
            assertEquals("select id from biz_order where 1 = 1\nand status = ?\n", executedSql.get(0));
            assertEquals(Collections.singletonList("A"), executedArgs.get(0));
            assertEquals("select id from biz_order where 1 = 1\nand status = ?\nand region = ?\n", executedSql.get(1));
            assertEquals(Arrays.asList("A", "east"), executedArgs.get(1));
        }

        @Test
        public void testDynamicSql_invalidDirective() {
            // mock 資料
            useSource("mysql", "jdbc:mysql://h:3306/d");
            create(sqlReq("dyn4", "--#dynamic\nselect id from biz_order\n--#if status\nwhere status = '${status}'"));

            // 呼叫，並斷言異常：沒有 --#end，不執行查詢
            assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("dyn4", context("status", "A")),
                    AJ_DATA_SET_SQL_DYNAMIC_INVALID);
            assertTrue(executedSql.isEmpty());
        }

    }

    // ========== 真實 MySQL ==========

    // DONE @AI：融合到 AjDataSetServiceImpl Test 裡。不要單獨；（原 AjDataSetServiceImplMysqlIntegrationTest，併入為本類的 @Nested MysqlIntegrationTest）
    /**
     * 真實 {@link AjJdbcManager} 連線真實 MySQL：
     * sql.read-only 拒絕寫入、連線 autoCommit/readOnly 復原、max-rows 的 MySQL 分支（SQL_SELECT_LIMIT 復原）、MySQL 分頁、
     * 資料集定義匯出匯入往返後在 MySQL 上分頁、引數繫結、SQL 片段
     *
     * 需要顯式提供一個可隨意讀寫的 MySQL 庫，否則只跳過這一組（不使用 H2 冒充）：
     * AJ_IT_MYSQL_URL（如 jdbc:mysql://127.0.0.1:13416/aj_it?useSSL=false&amp;allowPublicKeyRetrieval=true）、AJ_IT_MYSQL_USER、AJ_IT_MYSQL_PASSWORD。
     * 這裡斷言真實 AjJdbcManager 的 Druid 連線池（按資料來源編號快取、建池時讀取 read-only、物理連線的 autoCommit/readOnly
     * 與 SQL_SELECT_LIMIT 復原、建連次數），每個用例在外部庫建表、建儲存過程並在結束後移除連線池；
     * 外層用例的 JDBC 執行是轉給記憶體 H2 的 Mock，這一組按 OVERRIDE 獨立裝配 Spring 上下文，互不影響
     */
    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @EnabledIfEnvironmentVariable(named = "AJ_IT_MYSQL_URL", matches = "jdbc:mysql:.+")
    @Import({AjDataSetServiceImpl.class, AjDataSetResultCache.class, AjJdbcManager.class, AjScriptExecutor.class, AjDataSetServiceImplTest.TestConfig.class})
    class MysqlIntegrationTest extends BaseDbUnitTest {

        private final String url = System.getenv("AJ_IT_MYSQL_URL");
        private final String user = System.getenv("AJ_IT_MYSQL_USER");
        private final String password = System.getenv("AJ_IT_MYSQL_PASSWORD");
        private static final String SOURCE_CODE = "mysql_it";
        /**
         * MySQL SQL_SELECT_LIMIT 的預設值（不限制）
         */
        private static final String SELECT_LIMIT_DEFAULT = "18446744073709551615";

        @Resource
        private AjDataSetServiceImpl dataSetService;
        @Resource
        private AjJdbcManager jdbcManager;
        @Resource
        private AjReportProperties properties;

        @MockitoBean
        private AjDataSourceService dataSourceService;
        @MockitoBean
        private SecurityFrameworkService securityFrameworkService;
        @MockitoBean
        private AdminUserApi adminUserApi;
        @MockitoBean
        private PermissionApi permissionApi;

        private Long sourceId;

        @BeforeEach
        public void setUp() throws SQLException {
            AjReportProperties defaults = new AjReportProperties();
            properties.getSql().setReadOnly(defaults.getSql().isReadOnly());
            properties.getSql().setMaxRows(defaults.getSql().getMaxRows());
            properties.getSql().setQueryTimeoutSeconds(defaults.getSql().getQueryTimeoutSeconds());
            try (Connection connection = rootConnection(); Statement statement = connection.createStatement()) {
                statement.execute("DROP PROCEDURE IF EXISTS aj_it_write");
                statement.execute("DROP TABLE IF EXISTS aj_it_order");
                statement.execute("CREATE TABLE aj_it_order (id int primary key auto_increment, status varchar(10), name varchar(50))");
                for (int i = 1; i <= 12; i++) {
                    statement.execute("INSERT INTO aj_it_order (id, status, name) VALUES (" + i + ", '" + (i % 3 == 0 ? "B" : "A") + "', 'n" + i + "')");
                }
                // 儲存過程裡寫入再查詢：經 executeQuery 執行（驅動對 INSERT 直接 executeQuery 會在客戶端拒絕）
                statement.execute("CREATE PROCEDURE aj_it_write() BEGIN INSERT INTO aj_it_order (status, name) VALUES ('W', 'written');"
                        + " SELECT COUNT(*) AS cnt FROM aj_it_order; END");
            }
            sourceId = MYSQL_IT_SOURCE_ID.incrementAndGet();
            JSONObject config = new JSONObject();
            config.put("driverName", "com.mysql.cj.jdbc.Driver");
            config.put("jdbcUrl", url);
            config.put("username", user);
            config.put("password", password);
            AjDataSourceDO source = new AjDataSourceDO().setCode(SOURCE_CODE).setName("MySQL 整合測試").setType("mysql")
                    .setConfig(config.toJSONString());
            source.setId(sourceId);
            when(dataSourceService.getRequiredDataSourceByCode(SOURCE_CODE)).thenReturn(source);
            // 取數交給真實的 AjJdbcManager
            AjDataSourceQueryTestUtils.routeQuery(dataSourceService, jdbcManager);
        }

        @AfterEach
        public void tearDown() throws SQLException {
            jdbcManager.removePool(sourceId);
            try (Connection connection = rootConnection(); Statement statement = connection.createStatement()) {
                statement.execute("DROP PROCEDURE IF EXISTS aj_it_write");
                statement.execute("DROP TABLE IF EXISTS aj_it_order");
            }
        }

        // ========== 只讀 ==========

        @Test
        public void testWrite_defaultConfigCommitsLikeAj() throws SQLException {
            // 同源：預設不設只讀，寫入會提交
            // mock 資料：建立執行儲存過程的資料集（寫入後查詢）
            createDataSet("w_default", "CALL aj_it_write()");

            // 呼叫
            PageResult<JSONObject> result = dataSetService.getDataSetDataPage("w_default", new HashMap<>());

            // 斷言：寫入已提交（13 行），連線歸還後 autoCommit 復原、不是隻讀
            assertEquals(13, result.getList().get(0).getIntValue("cnt"));
            assertEquals(13, countRows());
            assertPooledConnectionState(false);
        }

        @Test
        public void testReadOnly_writeRejectedAndConnectionRestored() throws SQLException {
            // 準備引數：開啟 sql.read-only
            properties.getSql().setReadOnly(true);
            // mock 資料：儲存過程寫入、直接 INSERT、只讀查詢三個資料集
            createDataSet("w_ro", "CALL aj_it_write()");
            createDataSet("w_ro_insert", "INSERT INTO aj_it_order (status, name) VALUES ('W', 'direct')");
            createDataSet("r_ro", "select count(*) as cnt from aj_it_order");

            // 呼叫，並斷言異常
            // 只讀事務內寫入：MySQL 1792 Cannot execute statement in a READ ONLY transaction
            ServiceException ex = assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("w_ro", new HashMap<>()), AJ_DATA_SOURCE_EXECUTE_FAILED);
            assertTrue(ex.getMessage().toUpperCase(Locale.ROOT).contains("READ ONLY"), ex.getMessage());
            assertEquals(12, countRows(), "寫入被拒絕，沒有資料變化");
            // 直接的寫語句同樣不會生效
            assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("w_ro_insert", new HashMap<>()), AJ_DATA_SOURCE_EXECUTE_FAILED);
            assertEquals(12, countRows());
            // 失敗後連線歸還：autoCommit 復原為 true，只讀保持連線池預設值；同一連線池繼續可查詢
            assertPooledConnectionState(true);
            assertEquals(12, dataSetService.getDataSetDataPage("r_ro", new HashMap<>()).getList().get(0).getIntValue("cnt"));
            assertPooledConnectionState(true);
            // 連線池初始化時建立 50 個連線（同 AJ-Report 的 initial-size），之後沒有新建；Druid 後進先出，順序查詢複用同一個物理連線
            assertEquals(50, pool().getCreateCount(), "全程沒有新建物理連線");
        }

        // ========== 最大行數 ==========

        @Test
        public void testMaxRows_mysqlSelectLimitRestored() throws SQLException {
            // 準備引數：sql.max-rows 設為 3
            properties.getSql().setMaxRows(3);
            // mock 資料：查全表（12 行）和只查 3 行的兩個資料集
            createDataSet("all_rows", "select id from aj_it_order order by id");
            createDataSet("three_rows", "select id from aj_it_order where id <= 3 order by id");

            // 呼叫，並斷言：超過上限拋異常，剛好 3 行正常返回
            assertServiceExceptionCode(() -> dataSetService.getDataSetDataPage("all_rows", new HashMap<>()), AJ_DATA_SOURCE_ROWS_EXCEED);
            assertEquals(3, dataSetService.getDataSetDataPage("three_rows", new HashMap<>()).getList().size());
            // 驅動的 setMaxRows 透過 SQL_SELECT_LIMIT 實現：歸還前已復原
            assertEquals(SELECT_LIMIT_DEFAULT, pooledSelectLimit());

            // 呼叫，並斷言
            // 關閉限制後，同一個物理連線查詢返回全部資料（未復原時只會返回 4 行）
            properties.getSql().setMaxRows(0);
            assertEquals(12, dataSetService.getDataSetDataPage("all_rows", new HashMap<>()).getList().size());
            // 連線池初始化時建立 50 個連線（同 AJ-Report 的 initial-size），之後沒有新建；Druid 後進先出，順序查詢複用同一個物理連線
            assertEquals(50, pool().getCreateCount(), "全程沒有新建物理連線");
        }

        // ========== 分頁 ==========

        @Test
        public void testPaging_mysql() {
            // mock 資料：建立帶 status 佔位符的資料集
            createDataSet("paged", "select id, status from aj_it_order where status = '${status}' order by id");
            // 準備引數：status=A，第 2 頁，每頁 3 條
            Map<String, Object> context = new HashMap<>();
            context.put("status", "A");
            context.put("pageNo", 2);
            context.put("pageSize", 3);

            // 呼叫
            PageResult<JSONObject> result = dataSetService.getDataSetDataPage("paged", context);

            // 斷言：滿足條件共 8 行，當頁 3 行
            assertEquals(8L, result.getTotal());
            List<JSONObject> rows = result.getList();
            assertEquals(3, rows.size());
            assertEquals(5, rows.get(0).getIntValue("id")); // A：1、2、4、5、7、8、10、11
            assertEquals(8, rows.get(2).getIntValue("id"));
        }

        @Test
        public void testDefinitionRoundTrip_pagingOnMysql() {
            // 新鍵名的定義匯出、刪除、再匯入後，按 pageNo、pageSize 在真實 MySQL 上分頁取數
            // mock 資料：建立帶 status、pageNo、pageSize 三個引數的關閉狀態資料集
            AjDataSetSaveReqVO reqVO = new AjDataSetSaveReqVO();
            reqVO.setCode("rt_paged").setName("往返").setType("sql").setSourceCode(SOURCE_CODE)
                    .setQuery("select id from aj_it_order where status = '${status}' order by id")
                    .setStatus(CommonStatusEnum.DISABLE.getStatus())
                    .setParams(Arrays.asList(
                            new AjDataSetSaveReqVO.Param().setName("status").setSampleValue("A").setRequired(false),
                            new AjDataSetSaveReqVO.Param().setName("pageNo").setSampleValue("2"),
                            new AjDataSetSaveReqVO.Param().setName("pageSize").setSampleValue("3")));
            Long id = dataSetService.createDataSet(reqVO);
            // 呼叫：匯出資料集定義
            List<AjDataSetDefinitionBO> definitions = dataSetService.exportDataSetDefinitionList(Collections.singletonList("rt_paged"));
            AjDataSetDefinitionBO definition = definitions.get(0);
            // 斷言：匯出的定義保留引數名、順序、必填和排序
            assertEquals("rt_paged", definition.getCode());
            assertEquals(Arrays.asList("status", "pageNo", "pageSize"), definition.getDataSetParams().stream()
                    .map(AjDataSetDefinitionBO.Param::getName).collect(Collectors.toList()));
            assertFalse(definition.getDataSetParams().get(0).getRequired());
            assertEquals(3, definition.getDataSetParams().get(2).getSort());
            // 呼叫：刪除原資料集，再匯入匯出的定義
            dataSetService.deleteDataSet(id);

            dataSetService.importDataSetDefinitionList(definitions);

            // 斷言：再次匯出的定義與原定義一致
            assertEquals(definitions, dataSetService.exportDataSetDefinitionList(Collections.singletonList("rt_paged")));
            // 準備引數：status=A，第 2 頁，每頁 3 條
            Map<String, Object> context = new HashMap<>();
            context.put("status", "A");
            context.put("pageNo", 2);
            context.put("pageSize", 3);
            // 呼叫，並斷言：total 為 8，當頁 id 為 5、7、8
            PageResult<JSONObject> result = dataSetService.getDataSetDataPage("rt_paged", context);
            assertEquals(8L, result.getTotal());
            assertEquals(Arrays.asList(5, 7, 8), result.getList().stream().map(row -> row.getIntValue("id"))
                    .collect(Collectors.toList()));
        }

        // ========== 引數繫結（UP-01） ==========

        @Test
        public void testBoundParams_mysql() throws SQLException {
            // mock 資料：同原版示例 aj_report_city 的城市表，含日期時間、帶單引號的名稱
            try (Connection connection = rootConnection(); Statement statement = connection.createStatement()) {
                statement.execute("DROP TABLE IF EXISTS aj_it_city");
                statement.execute("CREATE TABLE aj_it_city (id int primary key, city_name varchar(20), nums int, create_time datetime)");
                statement.execute("INSERT INTO aj_it_city VALUES (1, '北京', 10, '2023-05-12 08:00:00'), (2, '上海', 20, '2023-05-12 23:59:59'),"
                        + " (3, '北京', 30, '2023-05-13 00:00:00'), (4, 'O''Brien', 40, '2023-05-11 10:00:00')");
            }
            try {
                // mock 資料：原版示例的日期區間、單城市；LIKE、in 列表、數字 limit
                createDataSet("city_total", "SELECT city_name,sum(nums) sum_nums FROM aj_it_city where create_time>='${startTime}'"
                        + " and create_time < '${endTime}' group by city_name");
                createDataSet("city_single", "SELECT DATE_FORMAT(create_time,'%Y-%m-%d') create_time,sum(nums) sum_nums FROM aj_it_city"
                        + " where city_name ='${city_name}' group by create_time ;");
                createDataSet("city_mix", "select id from aj_it_city where city_name like '%${k}%' or id in (${ids}) order by id limit ${n}");

                // 呼叫，並斷言：日期字串繫結後，與原版文字替換的比較結果一致（12 日 0 點到 13 日 0 點之前）
                Map<String, Integer> sums = dataSetService.getDataSetDataPage("city_total", ctx("startTime", "2023-05-12", "endTime", "2023-05-13"))
                        .getList().stream().collect(Collectors.toMap(row -> row.getString("city_name"), row -> row.getIntValue("sum_nums")));
                assertEquals(2, sums.size());
                assertEquals(10, sums.get("北京"));
                assertEquals(20, sums.get("上海"));
                // 不含引數的字串（日期格式）原樣保留；引數值含單引號、注入寫法時只是一個值
                List<JSONObject> rows = dataSetService.getDataSetDataPage("city_single", ctx("city_name", "北京")).getList();
                assertEquals(Arrays.asList("2023-05-12", "2023-05-13"), rows.stream().map(row -> row.getString("create_time")).sorted()
                        .collect(Collectors.toList()));
                assertEquals(1, dataSetService.getDataSetDataPage("city_single", ctx("city_name", "O'Brien")).getList().size());
                assertTrue(dataSetService.getDataSetDataPage("city_single", ctx("city_name", "北京' or '1'='1")).getList().isEmpty());
                // LIKE、in 列表的逗號字串、limit 的數字串
                assertEquals(Arrays.asList(1, 2), dataSetService.getDataSetDataPage("city_mix", ctx("k", "Bri", "ids", "1,2", "n", "2"))
                        .getList().stream().map(row -> row.getIntValue("id")).collect(Collectors.toList()));
                assertEquals(Arrays.asList(1, 2, 4), dataSetService.getDataSetDataPage("city_mix", ctx("k", "Bri", "ids", "1,2", "n", "9"))
                        .getList().stream().map(row -> row.getIntValue("id")).collect(Collectors.toList()));
            } finally {
                try (Connection connection = rootConnection(); Statement statement = connection.createStatement()) {
                    statement.execute("DROP TABLE IF EXISTS aj_it_city");
                }
            }
        }

        @Test
        public void testSqlFragment_mysql() {
            // mock 方法：授予指令碼許可權（儲存帶驗證指令碼的資料集需要）
            when(securityFrameworkService.hasPermission(PermissionConstants.AJ_DATA_SET_SCRIPT)).thenReturn(true);
            // mock 資料：同原版文件「不傳參則查詢全部」，引數型別宣告為 sql，真實 JS 指令碼按引數返回 where 條件或空串，條件裡的引數再繫結；
            // 另一個資料集寫法相同、型別不宣告，指令碼原樣返回訪問者的值
            String conditionScript = "function verification(data){ return data.sampleItem ? \"where status = '${status}'\" : ''; }";
            createDataSet("frag_doc", "select id from aj_it_order ${status} order by id",
                    new AjDataSetSaveReqVO.Param().setName("status").setType("sql").setSampleValue("").setValidationScript(conditionScript));
            createDataSet("frag_plain", "select id from aj_it_order where status = ${status} order by id",
                    new AjDataSetSaveReqVO.Param().setName("status").setSampleValue("")
                            .setValidationScript("function verification(data){ return data.sampleItem; }"));

            // 呼叫，並斷言：有值時按條件查詢，值含引號也只是繫結值；沒有值時查詢全部
            assertEquals(4, dataSetService.getDataSetDataPage("frag_doc", ctx("status", "B")).getList().size());
            assertTrue(dataSetService.getDataSetDataPage("frag_doc", ctx("status", "B' or '1'='1")).getList().isEmpty());
            assertEquals(12, dataSetService.getDataSetDataPage("frag_doc", ctx("status", "")).getList().size());
            // 呼叫，並斷言：未宣告 sql 型別時，指令碼返回的值只是繫結值
            assertEquals(4, dataSetService.getDataSetDataPage("frag_plain", ctx("status", "B")).getList().size());
            assertTrue(dataSetService.getDataSetDataPage("frag_plain", ctx("status", "'B' or 1=1")).getList().isEmpty());
        }

        // ========== 工具方法 ==========

        private Map<String, Object> ctx(Object... keyValues) {
            Map<String, Object> map = new HashMap<>();
            for (int i = 0; i < keyValues.length; i += 2) {
                map.put((String) keyValues[i], keyValues[i + 1]);
            }
            return map;
        }

        private void createDataSet(String code, String sql, AjDataSetSaveReqVO.Param... params) {
            AjDataSetSaveReqVO reqVO = new AjDataSetSaveReqVO();
            reqVO.setCode(code).setName(code).setType("sql").setSourceCode(SOURCE_CODE).setQuery(sql)
                    .setStatus(CommonStatusEnum.ENABLE.getStatus()).setParams(Arrays.asList(params));
            dataSetService.createDataSet(reqVO);
        }

        private Connection rootConnection() throws SQLException {
            return DriverManager.getConnection(url, user, password);
        }

        private int countRows() throws SQLException {
            try (Connection connection = rootConnection(); Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery("select count(*) from aj_it_order")) {
                rs.next();
                return rs.getInt(1);
            }
        }

        @SuppressWarnings("unchecked")
        private DruidDataSource pool() {
            Map<Long, Object> pools = (Map<Long, Object>) ReflectionTestUtils.getField(jdbcManager, "pools");
            assertNotNull(pools);
            Object holder = pools.get(sourceId);
            assertNotNull(holder, "連線池已建立");
            return (DruidDataSource) ReflectionTestUtils.getField(holder, "dataSource");
        }

        private void assertPooledConnectionState(boolean expectedReadOnly) throws SQLException {
            try (Connection connection = pool().getConnection()) {
                assertTrue(connection.getAutoCommit(), "autoCommit 已復原");
                assertEquals(expectedReadOnly, connection.isReadOnly());
                try (Statement statement = connection.createStatement();
                     ResultSet rs = statement.executeQuery("select @@session.transaction_read_only, @@autocommit")) {
                    rs.next();
                    assertEquals(expectedReadOnly ? 1 : 0, rs.getInt(1), "會話只讀狀態");
                    assertEquals(1, rs.getInt(2), "會話 autocommit");
                }
            }
        }

        private String pooledSelectLimit() throws SQLException {
            try (Connection connection = pool().getConnection(); Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery("select @@SQL_SELECT_LIMIT")) {
                rs.next();
                return rs.getString(1);
            }
        }

    }

}
