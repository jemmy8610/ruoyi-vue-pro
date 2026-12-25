package cn.iocoder.yudao.module.report.service.ajreport.share;

import cn.hutool.core.util.ReflectUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.jwt.JWT;
import cn.hutool.jwt.signers.JWTSignerUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.util.MyBatisUtils;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.tenant.config.TenantProperties;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.db.TenantDatabaseInterceptor;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardGetDataReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareCreateReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareCreateRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareDelayReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjSharePageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareInfoRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset.AjDataSetParamDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.share.AjShareDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.dataset.AjDataSetParamMapper;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.report.AjReportMapper;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.share.AjShareMapper;
import cn.iocoder.yudao.module.report.dal.redis.ajreport.AjShareVerifyRedisDAO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.service.ajreport.dashboard.AjDashboardService;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportServiceImpl;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.permission.RoleApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtensionConfig;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DASHBOARD_SHARE;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DOCUMENT_SHARE;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_PRINT_SHARE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * {@link AjShareAccessServiceImpl} 的單元測試類：權杖、逐次重新查庫驗證、口令計數與鎖定、資料集範圍
 *
 * 預設簽名金鑰（未配置 token-secret）的用例在本類裡臨時清空金鑰；按真實租戶外掛定位分享歸屬的用例見 @Nested 分組
 * {@link TenantTest}（要給 MyBatis Plus 加宿主的租戶外掛，按 OVERRIDE 獨立裝配 Spring 上下文）
 *
 * @author 芋道原始碼
 */
@SpringExtensionConfig(useTestClassScopedExtensionContext = true)
@Import({AjShareAccessServiceImpl.class, AjShareServiceImpl.class, AjReportServiceImpl.class,
        AjShareVerifyRedisDAO.class, AjShareAccessServiceImplTest.PropertiesConfig.class})
@TestPropertySource(properties = {
        "yudao.report.ajreport.share.token-secret=unit-test-secret-unit-test-secret-0123456789",
        "yudao.report.ajreport.share.access-token-ttl-seconds=900",
        "yudao.report.ajreport.share.verify-max-failures=3",
        "yudao.report.ajreport.share.verify-lock-seconds=600"})
public class AjShareAccessServiceImplTest extends BaseDbUnitTest {

    @TestConfiguration
    @EnableConfigurationProperties(AjReportProperties.class)
    static class PropertiesConfig {
    }

    /**
     * {@link TenantTest} 的配置：繫結 AjReportProperties，併為 MyBatis Plus 增加宿主的租戶外掛；文件域 Word 測試（AjDocumentWordTest）的租戶用例複用
     */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AjReportProperties.class)
    public static class TenantPluginConfig {

        @Bean
        static BeanPostProcessor tenantMybatisPlusInterceptorPostProcessor() {
            return new BeanPostProcessor() {

                @Override
                public Object postProcessBeforeInitialization(Object bean, String beanName) {
                    if (bean instanceof MybatisPlusInterceptor) {
                        TenantLineInnerInterceptor inner = new TenantLineInnerInterceptor(
                                new TenantDatabaseInterceptor(new TenantProperties()));
                        MyBatisUtils.addInterceptor((MybatisPlusInterceptor) bean, inner, 0);
                    }
                    return bean;
                }

            };
        }

    }

    private static final String TOKEN_SECRET = "unit-test-secret-unit-test-secret-0123456789";
    /**
     * 未配置全域性金鑰時，派生簽名金鑰的固定字首：測試按已知輸入獨立計算，不依賴生產程式碼的輔助方法
     */
    private static final String SIGNING_KEY_DOMAIN = "yudao:ajreport:share-access-token:hs256:";
    private static final Long TENANT_ID = 2L;
    private static final Long OTHER_TENANT_ID = 3L;

    @Resource
    private AjShareAccessServiceImpl accessService;
    @Resource
    private AjShareServiceImpl shareService;
    @Resource
    private AjReportServiceImpl reportService;
    @Resource
    private AjShareMapper shareMapper;
    @Resource
    private AjReportMapper reportMapper;
    @Resource
    private AjReportProperties properties;
    @Resource
    private DataSource dataSource;
    @Resource
    private ApplicationContext applicationContext;

    @MockitoBean
    private StringRedisTemplate stringRedisTemplate;
    @MockitoBean
    private AjDashboardService dashboardService;
    @MockitoBean
    private SecurityFrameworkService securityFrameworkService;
    // 報表 Service 依賴的系統模組介面；沒有登入使用者時用不到，Mock 即可
    @MockitoBean
    private AdminUserApi adminUserApi;
    @MockitoBean
    private RoleApi roleApi;
    @MockitoBean
    private PermissionApi permissionApi;

    private final Map<String, Duration> expires = new HashMap<>();
    private Map<String, String> redis;

    @BeforeEach
    public void setUp() {
        redis = fakeRedis(stringRedisTemplate, expires);
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);
    }

    @AfterEach
    public void tearDown() {
        properties.getShare().setTokenSecret(TOKEN_SECRET); // 預設簽名金鑰的用例會清空金鑰
    }

    /**
     * 按分享編碼統計行數，繞過邏輯刪除過濾
     */
    private int countShareRows(String shareCode, boolean deleted) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_share\""
                + " where \"code\" = ? and \"deleted\" = ?", Integer.class, shareCode, deleted);
    }

    private AjShareDO newShare(String shareCode, String reportCode, String password) {
        return insertShare(shareMapper, shareCode, reportCode, reportTypeOf(reportCode), password,
                LocalDateTime.now().plusDays(1), "seed-" + shareCode);
    }

    /**
     * 分享建立時的報表型別：同 createShare，取自目前同編碼的報表；報表不存在時按大屏
     */
    private String reportTypeOf(String reportCode) {
        AjReportDO report = reportMapper.selectMetaByCode(reportCode);
        return report != null ? report.getType() : SCREEN;
    }

    private static AjShareVerifyReqVO verifyReq(String shareCode, String password) {
        AjShareVerifyReqVO reqVO = new AjShareVerifyReqVO();
        reqVO.setCode(shareCode);
        reqVO.setPassword(password);
        return reqVO;
    }

    private String tokenOf(String shareCode, String password) {
        return accessService.verify(verifyReq(shareCode, password)).getAccessToken();
    }

    private void assertLinkInvalid(Runnable runnable) {
        assertServiceException(runnable::run, AJ_SHARE_LINK_INVALID);
    }

    // ========== get ==========

    @Test
    public void testGetShareInfo() {
        // mock 資料：大屏、Excel 報表各一個，分別帶口令、不帶口令的分享
        insertReport(reportMapper, "scr", SCREEN);
        insertReport(reportMapper, "xls", EXCEL);
        newShare("withpwd", "scr", "abcd");
        newShare("nopwd", "xls", null);

        // 呼叫，並斷言：大屏分享需要口令
        AjShareInfoRespVO withPwd = accessService.getShareInfo("withpwd");
        assertEquals(SCREEN, withPwd.getReportType());
        assertEquals("名稱-scr", withPwd.getReportName());
        assertTrue(withPwd.isPasswordRequired());
        // 呼叫，並斷言：Excel 分享不需要口令
        AjShareInfoRespVO noPwd = accessService.getShareInfo("nopwd");
        assertEquals(EXCEL, noPwd.getReportType());
        assertFalse(noPwd.isPasswordRequired());
    }

    @Test
    public void testGetShareInfo_unavailable_sameError() {
        // mock 資料：已撤銷、已過期、報表不存在、沒有過期時間的分享
        insertReport(reportMapper, "scr", SCREEN);
        AjShareDO deleted = newShare("deleted", "scr", null);
        AjShareDO expired = insertShare(shareMapper, "expired", "scr", SCREEN, null, LocalDateTime.now().minusSeconds(1), "s");
        newShare("noreport", "ghost", null);
        AjShareDO noTime = insertShare(shareMapper, "notime", "scr", SCREEN, null, null, "s");
        shareMapper.deleteById(deleted.getId()); // 邏輯刪除（撤銷）

        // 呼叫，並斷言：各種不可用情形（含不存在、空、null）返回同一錯誤碼和提示，不暴露具體原因
        Set<Integer> codes = new HashSet<>();
        Set<String> messages = new HashSet<>();
        for (String shareCode : new String[]{"deleted", "expired", "noreport", "notime", "missing", "", null}) {
            ServiceException ex = assertThrows(ServiceException.class, () -> accessService.getShareInfo(shareCode));
            codes.add(ex.getCode());
            messages.add(ex.getMessage());
        }
        assertEquals(Collections.singleton(AJ_SHARE_LINK_INVALID.getCode()), codes);
        assertEquals(Collections.singleton("分享連結已失效"), messages);
        assertNotNull(expired);
        assertNotNull(noTime);
    }

    @Test
    public void testGetShareInfo_reportDisabled() {
        // mock 資料：報表及其分享，隨後把報表置為關閉
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);
        AjReportDO update = new AjReportDO();
        update.setId(report.getId());
        update.setStatus(CommonStatusEnum.DISABLE.getStatus());
        reportMapper.updateById(update);

        // 呼叫，並斷言異常：報表關閉後分享連結失效
        assertLinkInvalid(() -> accessService.getShareInfo("code1"));
    }

    // ========== verify ==========

    @Test
    public void testVerify_withoutPassword() {
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        newShare("nopwd", "scr", null);

        // 呼叫
        AjShareVerifyRespVO resp = accessService.verify(verifyReq("nopwd", null));

        // 斷言：返回權杖和有效秒數
        assertNotNull(resp.getAccessToken());
        assertTrue(resp.getExpiresIn() > 0 && resp.getExpiresIn() <= 900);
        assertTrue(redis.isEmpty()); // 沒有設分享碼：不計數
    }

    @Test
    public void testVerify_correctPassword() {
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", "abcd");

        // 呼叫，並斷言：分享碼正確則簽發權杖
        assertNotNull(accessService.verify(verifyReq("code1", "abcd")).getAccessToken());
    }

    @Test
    public void testVerify_wrongPassword_countsAndLocks() {
        // mock 資料：帶分享碼 abcd 的分享（最多輸錯 3 次，鎖定 600 秒）
        insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", "abcd");
        String key = "report:aj:share_verify_fail:code1";

        // 前兩次輸錯：分享碼錯誤，計數；第一次開始計時
        assertServiceException(() -> accessService.verify(verifyReq("code1", "wrong")), AJ_SHARE_VERIFY_FAILED);
        assertEquals("1", redis.get(key));
        assertEquals(Duration.ofSeconds(600), expires.get(key));
        expires.clear();
        assertServiceException(() -> accessService.verify(verifyReq("code1", null)), AJ_SHARE_VERIFY_FAILED); // 不填也算錯
        assertTrue(expires.isEmpty()); // 未達上限：不重新整理計時
        assertServiceException(() -> accessService.verify(verifyReq("code1", "abc")), AJ_SHARE_VERIFY_LOCKED); // 第 3 次達到上限
        assertEquals("3", redis.get(key));
        assertEquals(Duration.ofSeconds(600), expires.get(key)); // 達到上限：鎖定從此刻起算

        // 鎖定期間，即使分享碼正確也拒絕，且不再計數
        assertServiceException(() -> accessService.verify(verifyReq("code1", "abcd")), AJ_SHARE_VERIFY_LOCKED);
        assertServiceException(() -> accessService.verify(verifyReq("code1", "wrong")), AJ_SHARE_VERIFY_LOCKED);
        assertEquals("3", redis.get(key));

        // 鎖定按分享編碼隔離：其他分享不受影響
        newShare("code2", "scr", "wxyz");
        assertNotNull(accessService.verify(verifyReq("code2", "wxyz")));

        // 鎖定過期（Redis 鍵消失）後可以再試
        redis.remove(key);
        assertNotNull(accessService.verify(verifyReq("code1", "abcd")).getAccessToken());
    }

    @Test
    public void testVerify_successResetsCounter() {
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", "abcd");
        String key = "report:aj:share_verify_fail:code1";

        // 呼叫，並斷言：先輸錯兩次，計數為 2
        assertServiceException(() -> accessService.verify(verifyReq("code1", "x")), AJ_SHARE_VERIFY_FAILED);
        assertServiceException(() -> accessService.verify(verifyReq("code1", "y")), AJ_SHARE_VERIFY_FAILED);
        assertEquals("2", redis.get(key));
        accessService.verify(verifyReq("code1", "abcd")); // 成功後清零
        assertNull(redis.get(key));
        // 清零後又有 3 次機會
        assertServiceException(() -> accessService.verify(verifyReq("code1", "x")), AJ_SHARE_VERIFY_FAILED);
        assertServiceException(() -> accessService.verify(verifyReq("code1", "y")), AJ_SHARE_VERIFY_FAILED);
    }

    @Test
    public void testVerify_unavailableShare_sameError() {
        // mock 資料：報表和一條已過期的分享
        insertReport(reportMapper, "scr", SCREEN);
        insertShare(shareMapper, "expired", "scr", SCREEN, "abcd", LocalDateTime.now().minusSeconds(1), "s");
        // 呼叫，並斷言異常：已過期、不存在的分享都返回同一個連結失效錯誤
        assertLinkInvalid(() -> accessService.verify(verifyReq("expired", "abcd")));
        assertLinkInvalid(() -> accessService.verify(verifyReq("missing", "abcd")));
        assertTrue(redis.isEmpty()); // 不存在的分享不產生 Redis 計數
    }

    @Test
    public void testVerify_tokenNotLaterThanShareExpiry() {
        // mock 資料：一分鐘後過期的分享
        insertReport(reportMapper, "scr", SCREEN);
        insertShare(shareMapper, "soon", "scr", SCREEN, null, LocalDateTime.now().plusSeconds(60), "seed");

        // 呼叫
        AjShareVerifyRespVO resp = accessService.verify(verifyReq("soon", null));

        // 斷言：權杖有效期不晚於分享過期時間，載荷裡是分享、報表資訊和種子摘要
        assertTrue(resp.getExpiresIn() <= 60, "有效秒數 " + resp.getExpiresIn());
        JWT jwt = JWT.of(resp.getAccessToken());
        long exp = ((Number) jwt.getPayload("exp")).longValue();
        assertTrue(exp <= System.currentTimeMillis() / 1000 + 61);
        assertEquals("soon", jwt.getPayload("shareCode"));
        assertEquals(shareMapper.selectByCode("soon").getId(), ((Number) jwt.getPayload("shareId")).longValue());
        assertEquals("scr", jwt.getPayload("reportCode"));
        assertEquals(reportMapper.selectMetaByCode("scr").getId(), ((Number) jwt.getPayload("reportId")).longValue());
        assertEquals(AjShareAccessServiceImpl.digestSeed("seed"), jwt.getPayload("seed"));
        assertEquals(AjShareAccessServiceImpl.SEED_DIGEST_LENGTH, ((String) jwt.getPayload("seed")).length());
        assertNotEquals("seed", jwt.getPayload("seed")); // 載荷裡是摘要，不是種子本身
        assertNotEquals(AjShareAccessServiceImpl.digestSeed("seed"), AjShareAccessServiceImpl.digestSeed("seed2"));
    }

    @Test
    public void testVerify_tokenTtlFromConfig() {
        // 分享還有 1 天：權杖有效期取配置的 900 秒
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);

        // 呼叫，並斷言
        assertEquals(900, accessService.verify(verifyReq("code1", null)).getExpiresIn());
    }

    @Test
    public void testValidateAccess_secretChanged() {
        // 換了金鑰：已簽發的權杖全部失效
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);
        // 呼叫：以原金鑰簽發權杖
        String token = tokenOf("code1", null);
        String secret = properties.getShare().getTokenSecret();
        // 準備引數：換成另一把金鑰
        properties.getShare().setTokenSecret("another-secret-another-secret-0123456789");
        try {
            // 呼叫，並斷言異常：舊權杖失效
            assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN));
        } finally {
            properties.getShare().setTokenSecret(secret);
        }
        // 呼叫，並斷言：恢復金鑰後權杖重新有效
        assertEquals("scr", accessService.validateAccess(token, SCREEN).getCode());
    }

    // ========== validateAccess ==========

    @Test
    public void testValidateAccess_success() {
        // mock 資料
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);

        // 呼叫：用剛簽發的權杖驗證，返回驗證透過的報表（後設資料，不含內容）
        AjReportDO result = accessService.validateAccess(tokenOf("code1", null), SCREEN);

        // 斷言
        assertEquals(report.getId(), result.getId());
        assertEquals("scr", result.getCode());
        assertEquals(SCREEN, result.getType());
        assertNull(result.getContent());
    }

    @Test
    public void testValidateAccess_reportTypeMismatch() {
        // mock 資料：大屏報表的分享，並簽發權杖
        insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);
        String token = tokenOf("code1", null);

        // 呼叫，並斷言異常：權杖對應大屏，要求 Excel 或型別為空均拒絕
        assertLinkInvalid(() -> accessService.validateAccess(token, EXCEL));
        assertLinkInvalid(() -> accessService.validateAccess(token, null));
    }

    @Test
    public void testValidateAccess_wordShare_typeExpiredDeleted() {
        // mock 資料：Word、Excel 報表各一個分享，並簽發權杖
        insertReport(reportMapper, "doc", WORD);
        insertReport(reportMapper, "xls", EXCEL);
        AjShareDO wordShare = newShare("code_doc", "doc", null);
        newShare("code_xls", "xls", null);
        String wordToken = tokenOf("code_doc", null);
        String excelToken = tokenOf("code_xls", null);

        // 呼叫，並斷言：Word 權杖只能按 Word 訪問；Excel 權杖不能訪問 Word
        assertEquals(WORD, accessService.getShareInfo("code_doc").getReportType());
        assertEquals("doc", accessService.validateAccess(wordToken, WORD).getCode());
        assertLinkInvalid(() -> accessService.validateAccess(wordToken, EXCEL));
        assertLinkInvalid(() -> accessService.validateAccess(wordToken, SCREEN));
        assertLinkInvalid(() -> accessService.validateAccess(excelToken, WORD));

        // 呼叫，並斷言異常：分享過期後權杖失效
        shareMapper.updateById(new AjShareDO().setId(wordShare.getId()).setExpireTime(LocalDateTime.now().minusSeconds(1)));
        assertLinkInvalid(() -> accessService.validateAccess(wordToken, WORD));
        // 呼叫，並斷言異常：恢復有效期後可用；撤銷（關閉）分享後權杖失效
        shareMapper.updateById(new AjShareDO().setId(wordShare.getId()).setExpireTime(LocalDateTime.now().plusDays(1)));
        assertEquals("doc", accessService.validateAccess(wordToken, WORD).getCode());
        shareService.deleteShare(wordShare.getId());
        assertLinkInvalid(() -> accessService.validateAccess(wordToken, WORD));
        assertLinkInvalid(() -> accessService.getShareInfo("code_doc"));
    }

    @Test
    public void testValidateDocumentAccess_documentTypesOnly() {
        // mock 資料：五種型別的報表各一個分享，並簽發權杖
        Map<String, AjReportDO> reports = new HashMap<>();
        Map<String, String> tokens = new HashMap<>();
        for (String type : ALL_TYPES) {
            reports.put(type, insertReport(reportMapper, "r_" + type, type));
            newShare("code_" + type, "r_" + type, null);
            tokens.put(type, tokenOf("code_" + type, null));
        }

        // 呼叫，並斷言：Excel、Word、PDF 的權杖透過，返回的就是各自那一行（後設資料，不含內容），下游按它的編號和型別取內容
        for (String type : Arrays.asList(EXCEL, WORD, "pdf")) {
            AjReportDO result = accessService.validateDocumentAccess(tokens.get(type));
            assertEquals(reports.get(type).getId(), result.getId());
            assertEquals("r_" + type, result.getCode());
            assertEquals(type, result.getType());
            assertNull(result.getContent());
            // 與按單一型別驗證的結果是同一行
            assertEquals(result.getId(), accessService.validateAccess(tokens.get(type), type).getId());
        }
        // 呼叫，並斷言異常：大屏、列印範本的權杖不能訪問資料報表介面（它們各自的介面仍可用）；空權杖、亂寫的權杖同樣拒絕
        assertLinkInvalid(() -> accessService.validateDocumentAccess(tokens.get(SCREEN)));
        assertLinkInvalid(() -> accessService.validateDocumentAccess(tokens.get(PRINT)));
        assertEquals("r_" + SCREEN, accessService.validateAccess(tokens.get(SCREEN), SCREEN).getCode());
        assertEquals("r_" + PRINT, accessService.validateAccess(tokens.get(PRINT), PRINT).getCode());
        assertLinkInvalid(() -> accessService.validateDocumentAccess(null));
        assertLinkInvalid(() -> accessService.validateDocumentAccess("not-a-token"));
    }

    @Test
    public void testValidateDocumentAccess_shareOrReportGone() {
        // mock 資料：Word 報表的分享，並簽發權杖
        AjReportDO report = insertReport(reportMapper, "doc", WORD);
        AjShareDO share = newShare("code_doc", "doc", null);
        String token = tokenOf("code_doc", null);
        assertEquals(report.getId(), accessService.validateDocumentAccess(token).getId());

        // 報表停用：拒絕；恢復後可用
        reportMapper.updateById(new AjReportDO().setId(report.getId()).setStatus(CommonStatusEnum.DISABLE.getStatus()));
        assertLinkInvalid(() -> accessService.validateDocumentAccess(token));
        reportMapper.updateById(new AjReportDO().setId(report.getId()).setStatus(CommonStatusEnum.ENABLE.getStatus()));
        assertEquals(report.getId(), accessService.validateDocumentAccess(token).getId());

        // 不經報表 Service、直接邏輯刪除報表再同編碼同型別重建（分享記錄原樣留著）：權杖繫結的是舊報表編號，必須失效
        reportMapper.deleteById(report.getId());
        assertLinkInvalid(() -> accessService.validateDocumentAccess(token));
        AjReportDO recreated = insertReport(reportMapper, "doc", WORD);
        assertNotEquals(report.getId(), recreated.getId());
        assertLinkInvalid(() -> accessService.validateDocumentAccess(token));
        // 被拒的原因只有報表編號：換成新編號簽發的權杖能透過，返回的是新的那一行
        assertEquals(recreated.getId(), accessService.validateDocumentAccess(
                accessService.createAccessToken(share, recreated.getId(), 600)).getId());

        // 同編碼重建成別的資料報表型別（Excel）：分享記錄的型別還是 Word，型別不符，拒絕（不會因為都是資料報表就放行）
        reportMapper.deleteById(recreated.getId());
        AjReportDO excel = insertReport(reportMapper, "doc", EXCEL);
        assertLinkInvalid(() -> accessService.validateDocumentAccess(accessService.createAccessToken(share, excel.getId(), 600)));

        // 走報表 Service 刪除：分享一併撤銷，舊權杖失效；同編碼同型別重建後仍然失效
        reportService.deleteReport(excel.getId(), ALL_TYPES);
        AjReportDO word = insertReport(reportMapper, "doc", WORD);
        assertNull(shareMapper.selectByCode("code_doc"));
        assertLinkInvalid(() -> accessService.validateDocumentAccess(accessService.createAccessToken(share, word.getId(), 600)));
    }

    @Test
    public void testValidateAccess_badTokens() {
        // mock 資料：報表、分享和一個有效權杖
        insertReport(reportMapper, "scr", SCREEN);
        AjShareDO share = newShare("code1", "scr", null);
        String good = tokenOf("code1", null);
        Long reportId = reportMapper.selectMetaByCode("scr").getId();

        // 準備引數：構造各類非法權杖（空、亂碼、簽名或載荷被改、別的金鑰、alg=none、已過期、缺載荷）
        List<String> bad = new ArrayList<>();
        bad.add(null);
        bad.add("");
        bad.add("garbage");
        bad.add("a.b.c");
        bad.add(good.substring(0, good.length() - 3) + "xyz"); // 簽名被改
        // 載荷被改（換了 shareId），簽名不再匹配
        String[] parts = good.split("\\.");
        bad.add(parts[0] + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"shareId\":99,\"shareCode\":\"code1\",\"reportCode\":\"scr\",\"reportId\":1,\"seed\":\"x\",\"exp\":9999999999}"
                        .getBytes(StandardCharsets.UTF_8)) + "." + parts[2]);
        // 別的金鑰籤的
        bad.add(JWT.create().setPayload("shareId", share.getId()).setPayload("shareCode", "code1").setPayload("reportCode", "scr")
                .setPayload("reportId", reportId).setPayload("seed", AjShareAccessServiceImpl.digestSeed("seed-code1"))
                .setExpiresAt(new Date(System.currentTimeMillis() + 60000))
                .setSigner(JWTSignerUtil.hs256("another-secret-another-secret-0123456789".getBytes(StandardCharsets.UTF_8))).sign());
        // alg=none
        bad.add(JWT.create().setPayload("shareId", share.getId()).setPayload("shareCode", "code1").setPayload("reportCode", "scr")
                .setPayload("reportId", reportId).setPayload("seed", AjShareAccessServiceImpl.digestSeed("seed-code1"))
                .setExpiresAt(new Date(System.currentTimeMillis() + 60000))
                .setSigner(JWTSignerUtil.none()).sign());
        // 已過期的權杖
        bad.add(accessService.createAccessToken(share, reportId, -10));
        // 缺載荷
        bad.add(JWT.create().setPayload("shareId", share.getId()).setExpiresAt(new Date(System.currentTimeMillis() + 60000))
                .setSigner(JWTSignerUtil.hs256(properties.getShare().getTokenSecret().getBytes(StandardCharsets.UTF_8))).sign());

        // 呼叫，並斷言異常：逐個驗證，均返回同一個連結失效錯誤碼
        Set<Integer> codes = new HashSet<>();
        for (String token : bad) {
            ServiceException ex = assertThrows(ServiceException.class, () -> accessService.validateAccess(token, SCREEN));
            codes.add(ex.getCode());
        }
        assertEquals(Collections.singleton(AJ_SHARE_LINK_INVALID.getCode()), codes);
        // 好權杖仍可用
        assertNotNull(accessService.validateAccess(good, SCREEN));
    }

    @Test
    public void testValidateAccess_afterDelay_oldTokenStillValid() {
        // mock 資料：分享並簽發舊權杖
        insertReport(reportMapper, "scr", SCREEN);
        AjShareDO share = newShare("code1", "scr", null);
        String oldToken = tokenOf("code1", null);
        assertNotNull(accessService.validateAccess(oldToken, SCREEN));

        // 準備引數：延期 7 天
        AjShareDelayReqVO delayReqVO = new AjShareDelayReqVO();
        delayReqVO.setId(share.getId());
        delayReqVO.setValidDays(7);
        // 呼叫
        shareService.delayShare(delayReqVO); // 延期不改權杖種子

        // 已開啟頁面持有的舊權杖繼續可用，重新驗證拿到的新權杖也可用
        assertNotNull(accessService.validateAccess(oldToken, SCREEN));
        assertNotNull(accessService.validateAccess(tokenOf("code1", null), SCREEN));
    }

    @Test
    public void testValidateAccess_afterShareDeleted() {
        // mock 資料：分享並簽發權杖
        insertReport(reportMapper, "scr", SCREEN);
        AjShareDO share = newShare("code1", "scr", null);
        String token = tokenOf("code1", null);

        // 呼叫：撤銷分享
        shareService.deleteShare(share.getId());

        // 斷言：權杖和分享詳情都失效
        assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN));
        assertLinkInvalid(() -> accessService.getShareInfo("code1"));
    }

    @Test
    public void testValidateAccess_afterShareExpired() {
        // mock 資料：分享並簽發權杖
        insertReport(reportMapper, "scr", SCREEN);
        AjShareDO share = newShare("code1", "scr", null);
        String token = tokenOf("code1", null);

        // mock 資料：把分享過期時間改為已過去
        shareMapper.updateById(new AjShareDO().setId(share.getId()).setExpireTime(LocalDateTime.now().minusSeconds(1)));

        // 呼叫，並斷言異常：權杖失效，也不能再換新權杖
        assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN));
        assertLinkInvalid(() -> accessService.verify(verifyReq("code1", null))); // 也不能再換新權杖
    }

    @Test
    public void testValidateAccess_afterShareLogicalDeleted_rowKeptButInvalid() {
        // mock 資料：帶口令的分享並簽發權杖
        insertReport(reportMapper, "scr", SCREEN);
        AjShareDO share = newShare("code1", "scr", "abcd");
        String token = tokenOf("code1", "abcd");

        // 呼叫：撤銷分享
        shareService.deleteShare(share.getId());

        // 行仍在（deleted = 1），但已開啟頁面的權杖、連結、正確的分享碼都失效
        assertEquals(1, countShareRows("code1", true));
        assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN));
        assertLinkInvalid(() -> accessService.getShareInfo("code1"));
        assertLinkInvalid(() -> accessService.verify(verifyReq("code1", "abcd")));
        // 錯誤分享碼也只返回“連結已失效”，不進入計數
        assertLinkInvalid(() -> accessService.verify(verifyReq("code1", "zzzz")));
        assertTrue(redis.isEmpty());
    }

    @Test
    public void testValidateAccess_afterReportDisabled() {
        // mock 資料：報表及分享，並簽發權杖
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);
        String token = tokenOf("code1", null);

        // mock 資料：把報表置為關閉
        AjReportDO update = new AjReportDO();
        update.setId(report.getId());
        update.setStatus(CommonStatusEnum.DISABLE.getStatus());
        reportMapper.updateById(update);

        // 呼叫，並斷言異常：權杖失效
        assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN));
    }

    @Test
    public void testValidateAccess_afterReportDeletedAndRecreated_oldTokenInvalid() {
        // 底層身份邊界：不經報表 Service、直接邏輯刪除報表再重建（分享記錄原樣留著，沒有撤銷）。
        // 此時同編碼同型別的舊連結在庫裡仍然成立，但訪問權杖繫結的是舊報表編號，必須失效——這是權杖自身的防線
        // mock 資料：報表、分享並簽發權杖
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        AjShareDO share = newShare("code1", "scr", null);
        String token = tokenOf("code1", null);
        // mock 資料：直接邏輯刪除報表
        reportMapper.deleteById(report.getId());
        assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN)); // 報表不存在

        // mock 資料：同編碼重建報表
        AjReportDO recreated = insertReport(reportMapper, "scr", SCREEN);
        assertNotEquals(report.getId(), recreated.getId());
        assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN)); // 同編碼不同 id：因 reportId 不符被拒
        // 斷言：被拒的原因只有 reportId——同一分享、同一種子、同一報表編碼，換成新編號簽發的權杖就能透過，舊編號的不行
        assertEquals("scr", accessService.validateAccess(accessService.createAccessToken(share, recreated.getId(), 600), SCREEN)
                .getCode());
        assertLinkInvalid(() -> accessService.validateAccess(accessService.createAccessToken(share, report.getId(), 600), SCREEN));
    }

    @Test
    public void testValidateAccess_afterReportServiceDeleteAndRecreate() {
        // 走報表 Service 刪除：同一事務裡撤銷分享。同編碼同型別重建後，舊連結、舊權杖都失效；重新建立分享得到的新連結、新權杖才可用
        // mock 資料：報表、分享並簽發權杖
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);
        String token = tokenOf("code1", null);

        // 呼叫：透過報表 Service 刪除報表
        reportService.deleteReport(report.getId(), ALL_TYPES);
        assertNull(shareMapper.selectByCode("code1")); // 分享被撤銷（邏輯刪除，行仍在）
        assertEquals(1, countShareRows("code1", true));
        // 報表刪除期間：權杖、連結都失效
        assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN));
        assertLinkInvalid(() -> accessService.getShareInfo("code1"));
        assertLinkInvalid(() -> accessService.verify(verifyReq("code1", null)));

        // 同編碼、同型別重建：舊連結、舊權杖仍然失效，舊分享不會“復活”指向新報表
        reportService.createReport(newSaveReq("scr", SCREEN), ALL_TYPES);
        assertLinkInvalid(() -> accessService.getShareInfo("code1"));
        assertLinkInvalid(() -> accessService.verify(verifyReq("code1", null)));
        assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN));
        assertEquals(0, shareService.getSharePage(new AjSharePageReqVO()).getTotal());

        // 重新建立分享：新連結（分享編碼不復用）、新權杖可以正常訪問
        AjShareCreateReqVO createReqVO = new AjShareCreateReqVO();
        createReqVO.setReportCode("scr");
        createReqVO.setValidDays(1);
        AjShareCreateRespVO created = shareService.createShare(createReqVO);
        assertNotEquals("code1", created.getCode());
        assertEquals(SCREEN, accessService.getShareInfo(created.getCode()).getReportType());
        String newToken = tokenOf(created.getCode(), null);
        assertEquals("scr", accessService.validateAccess(newToken, SCREEN).getCode());
        // 舊連結、舊權杖依然無效；分享列表裡只有新分享
        assertLinkInvalid(() -> accessService.getShareInfo("code1"));
        assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN));
        assertEquals(1, shareService.getSharePage(new AjSharePageReqVO()).getTotal());
        assertEquals(SCREEN, shareMapper.selectByCode(created.getCode()).getReportType());
    }

    @Test
    public void testAccess_legacyShareWithoutReportType_inaccessibleAndKept() {
        // 升級前的舊分享沒有建立時的型別：不可存取，也不按目前報表的型別補繫結，記錄保留
        // mock 資料：報表，以及兩條沒有報表型別的舊分享（型別為 null、空串）
        insertReport(reportMapper, "scr", SCREEN);
        insertShare(shareMapper, "legacy", "scr", null, null, LocalDateTime.now().plusDays(1), "seed-legacy");
        insertShare(shareMapper, "blank", "scr", "", null, LocalDateTime.now().plusDays(1), "seed-blank");

        // 呼叫，並斷言異常：詳情、驗碼都按連結失效處理
        for (String shareCode : new String[]{"legacy", "blank"}) {
            assertLinkInvalid(() -> accessService.getShareInfo(shareCode));
            assertLinkInvalid(() -> accessService.verify(verifyReq(shareCode, null)));
        }
        // 斷言：記錄仍保留，型別未被補繫結
        AjShareDO legacy = shareMapper.selectByCode("legacy");
        assertNull(legacy.getReportType());
        assertEquals("seed-legacy", legacy.getTokenSeed());
        assertEquals(1, countShareRows("legacy", false));
    }

    @Test
    public void testAccess_reportRecreatedWithOtherTypeThenBack() {
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_SHARE)).thenReturn(true);
        // 1. 大屏的分享
        AjReportDO screen = insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);
        String screenToken = tokenOf("code1", null);

        // 2. 經報表 Service 刪除後同編碼重建為 Excel：原連結打不開新內容，詳情、驗碼、已持權杖取數都拒絕
        reportService.deleteReport(screen.getId(), ALL_TYPES);
        AjReportDO excel = insertReport(reportMapper, "scr", EXCEL);
        assertLinkInvalid(() -> accessService.getShareInfo("code1"));
        assertLinkInvalid(() -> accessService.verify(verifyReq("code1", null)));
        assertLinkInvalid(() -> accessService.validateAccess(screenToken, SCREEN));
        assertLinkInvalid(() -> accessService.validateAccess(screenToken, EXCEL));
        // 需要重新建立分享：新分享按目前型別記錄，正常訪問
        AjShareCreateReqVO createReqVO = new AjShareCreateReqVO();
        createReqVO.setReportCode("scr");
        createReqVO.setValidDays(1);
        String excelShareCode = shareService.createShare(createReqVO).getCode();
        assertEquals(EXCEL, shareMapper.selectByCode(excelShareCode).getReportType());
        assertEquals(EXCEL, accessService.getShareInfo(excelShareCode).getReportType());
        String excelToken = tokenOf(excelShareCode, null);
        assertEquals("scr", accessService.validateAccess(excelToken, EXCEL).getCode());

        // 3. 再經報表 Service 刪除後改回大屏：撤銷的分享都不會復活（Excel 的、最初大屏的），舊權杖同樣失效
        reportService.deleteReport(excel.getId(), ALL_TYPES);
        insertReport(reportMapper, "scr", SCREEN);
        assertLinkInvalid(() -> accessService.getShareInfo("code1"));
        assertLinkInvalid(() -> accessService.getShareInfo(excelShareCode));
        assertLinkInvalid(() -> accessService.validateAccess(screenToken, SCREEN));
        assertLinkInvalid(() -> accessService.validateAccess(excelToken, EXCEL));
        assertEquals(1, countShareRows("code1", true)); // 分享記錄邏輯刪除，行仍在
        assertEquals(1, countShareRows(excelShareCode, true));
    }

    @Test
    public void testAccess_reportRecreatedWithOtherType_rawDelete_typeGuard() {
        // 底層型別邊界：不經報表 Service、直接邏輯刪除報表（分享沒有撤銷）。分享記錄自帶建立時的型別，
        // 同編碼重建成別的型別，原連結打不開新內容；改回原型別後在有效期內可重新驗證，但舊權杖仍按舊報表編號失效
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_SHARE)).thenReturn(true);
        // 1. 大屏的分享
        AjReportDO screen = insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);
        String screenToken = tokenOf("code1", null);

        // 2. 直接刪除後同編碼重建為 Excel：原連結打不開新內容，詳情、驗碼、已持權杖取數都拒絕
        reportMapper.deleteById(screen.getId());
        AjReportDO excel = insertReport(reportMapper, "scr", EXCEL);
        assertLinkInvalid(() -> accessService.getShareInfo("code1"));
        assertLinkInvalid(() -> accessService.verify(verifyReq("code1", null)));
        assertLinkInvalid(() -> accessService.validateAccess(screenToken, SCREEN));
        assertLinkInvalid(() -> accessService.validateAccess(screenToken, EXCEL));
        // 需要重新建立分享：新分享按目前型別記錄，正常訪問
        AjShareCreateReqVO createReqVO = new AjShareCreateReqVO();
        createReqVO.setReportCode("scr");
        createReqVO.setValidDays(1);
        String excelShareCode = shareService.createShare(createReqVO).getCode();
        assertEquals(EXCEL, shareMapper.selectByCode(excelShareCode).getReportType());
        assertEquals(EXCEL, accessService.getShareInfo(excelShareCode).getReportType());
        String excelToken = tokenOf(excelShareCode, null);
        assertEquals("scr", accessService.validateAccess(excelToken, EXCEL).getCode());

        // 3. 再刪除後改回大屏：原大屏分享在有效期內可重新驗證，舊權杖仍按舊報表編號失效；Excel 的分享打不開
        reportMapper.deleteById(excel.getId());
        insertReport(reportMapper, "scr", SCREEN);
        assertEquals(SCREEN, accessService.getShareInfo("code1").getReportType());
        assertEquals("scr", accessService.validateAccess(tokenOf("code1", null), SCREEN).getCode());
        assertLinkInvalid(() -> accessService.validateAccess(screenToken, SCREEN));
        assertLinkInvalid(() -> accessService.getShareInfo(excelShareCode));
        assertLinkInvalid(() -> accessService.validateAccess(excelToken, EXCEL));
        // 分享記錄都不清除、不修改
        assertEquals(SCREEN, shareMapper.selectByCode("code1").getReportType());
        assertEquals("seed-code1", shareMapper.selectByCode("code1").getTokenSeed());
        assertEquals(EXCEL, shareMapper.selectByCode(excelShareCode).getReportType());
    }

    @Test
    public void testValidateAccess_shareCreatedByService_endToEnd() {
        // mock 資料：報表
        insertReport(reportMapper, "scr", SCREEN);
        // 準備引數：建立帶口令的分享的請求
        AjShareCreateReqVO createReqVO = new AjShareCreateReqVO();
        createReqVO.setReportCode("scr");
        createReqVO.setValidDays(1);
        createReqVO.setPasswordEnabled(true);
        // 呼叫：透過 Service 建立分享
        AjShareCreateRespVO created = shareService.createShare(createReqVO);

        // 呼叫，並斷言：錯誤口令被拒絕，建立時返回的口令換取的權杖可透過驗證
        assertServiceException(() -> accessService.verify(verifyReq(created.getCode(), "zzzz-wrong")), AJ_SHARE_VERIFY_FAILED);
        String token = tokenOf(created.getCode(), created.getPassword());
        assertEquals("scr", accessService.validateAccess(token, SCREEN).getCode());
    }

    @Test
    public void testVerify_customPasswordCreatedByService() {
        // mock 資料：報表
        insertReport(reportMapper, "scr", SCREEN);
        // 準備引數：建立自定義口令的分享
        AjShareCreateReqVO createReqVO = new AjShareCreateReqVO();
        createReqVO.setReportCode("scr");
        createReqVO.setValidDays(1);
        createReqVO.setPasswordEnabled(true);
        createReqVO.setPassword("Ab12xY9");
        AjShareCreateRespVO created = shareService.createShare(createReqVO);

        // 呼叫，並斷言：口令區分大小寫；分享編碼不能當口令用；自定義口令換取的權杖可透過驗證
        assertServiceException(() -> accessService.verify(verifyReq(created.getCode(), "ab12xy9")), AJ_SHARE_VERIFY_FAILED);
        assertServiceException(() -> accessService.verify(verifyReq(created.getCode(), created.getCode())), AJ_SHARE_VERIFY_FAILED);
        String token = tokenOf(created.getCode(), "Ab12xY9");
        assertEquals("scr", accessService.validateAccess(token, SCREEN).getCode());
    }

    @Test
    public void testPrintShare_createdByService_endToEnd() {
        // mock 資料：列印範本；mock 方法：授予列印分享許可權
        insertReport(reportMapper, "tpl", PRINT);
        when(securityFrameworkService.hasPermission(AJ_PRINT_SHARE)).thenReturn(true);
        // 準備引數：建立帶口令的分享的請求
        AjShareCreateReqVO createReqVO = new AjShareCreateReqVO();
        createReqVO.setReportCode("tpl");
        createReqVO.setValidDays(1);
        createReqVO.setPasswordEnabled(true);
        // 呼叫：列印範本可以分享
        AjShareCreateRespVO created = shareService.createShare(createReqVO);

        // 斷言：詳情返回型別 print、名稱、需要口令
        AjShareInfoRespVO info = accessService.getShareInfo(created.getCode());
        assertEquals(PRINT, info.getReportType());
        assertEquals("名稱-tpl", info.getReportName());
        assertTrue(info.isPasswordRequired());
        // 斷言：錯誤口令被拒絕，正確口令換取的權杖只能按 print 透過驗證，不能當大屏、Excel 用
        assertServiceException(() -> accessService.verify(verifyReq(created.getCode(), "zzzz-wrong")), AJ_SHARE_VERIFY_FAILED);
        String token = tokenOf(created.getCode(), created.getPassword());
        assertEquals("tpl", accessService.validateAccess(token, PRINT).getCode());
        assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN));
        assertLinkInvalid(() -> accessService.validateAccess(token, EXCEL));
        assertLinkInvalid(() -> accessService.getDashboard(token));
        verify(dashboardService, never()).getDashboardForShare(any());

        // 斷言：列印範本被關閉後連結失效
        reportMapper.updateById(new AjReportDO().setId(reportMapper.selectMetaByCode("tpl").getId())
                .setStatus(CommonStatusEnum.DISABLE.getStatus()));
        assertLinkInvalid(() -> accessService.validateAccess(token, PRINT));
        assertLinkInvalid(() -> accessService.getShareInfo(created.getCode()));
    }

    // ========== dashboard、dashboard-data ==========

    @Test
    public void testGetDashboard() {
        // mock 資料：報表和分享
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);
        // mock 方法：大屏 Service 按報表編號返回預置的大屏物件
        AjDashboardDesignRespVO object = new AjDashboardDesignRespVO();
        object.setReportCode("scr");
        when(dashboardService.getDashboardForShare(report.getId())).thenReturn(object);

        // 呼叫，並斷言：有效權杖返回大屏物件（按驗證透過的報表編號走匿名分享的讀取，不做登入驗證），無效權杖報連結失效
        assertSame(object, accessService.getDashboard(tokenOf("code1", null)));
        verify(dashboardService, never()).getDashboardDesign(any());
        assertLinkInvalid(() -> accessService.getDashboard("bad-token"));
    }

    @Test
    public void testGetDashboard_excelShareRejected() {
        // mock 資料：Excel 報表的分享
        insertReport(reportMapper, "xls", EXCEL);
        newShare("code1", "xls", null);
        String token = tokenOf("code1", null);

        // 呼叫，並斷言異常：Excel 分享不能取大屏
        assertLinkInvalid(() -> accessService.getDashboard(token));
        // 斷言：沒有讀取大屏（登入版、分享版都沒有）
        verify(dashboardService, never()).getDashboardForShare(any());
        verify(dashboardService, never()).getDashboardDesign(any());
    }

    @Test
    public void testGetDashboardData_setCodeScope() {
        // mock 資料：報表和分享，並簽發權杖
        insertScreenWithSetCodes("scr", "s1", "s2");
        newShare("code1", "scr", null);
        String token = tokenOf("code1", null);
        // mock 方法：取數返回預置結果；報表登記的資料集為 s1、s2
        List<Map<String, Object>> rows = Collections.singletonList(new HashMap<>());
        AjDashboardGetDataReqVO reqVO = new AjDashboardGetDataReqVO();
        reqVO.setSetCode("s1");
        when(dashboardService.getChartDataListForShare(reqVO)).thenReturn(rows);

        // 資料集在該報表已儲存元件的引用裡：放行
        assertSame(rows, accessService.getDashboardData(token, reqVO));

        // 不在引用裡、為空、大小寫不同、帶空格：一律拒絕，且不會取數
        for (String setCode : new String[]{"secret_set", null, "", "S1", " s1", "s1 "}) {
            AjDashboardGetDataReqVO other = new AjDashboardGetDataReqVO();
            other.setSetCode(setCode);
            assertServiceException(() -> accessService.getDashboardData(token, other), AJ_SHARE_DATA_SET_NOT_ALLOWED);
        }
        // 斷言：只取數一次，匿名分享也不走管理後台的取數
        verify(dashboardService, times(1)).getChartDataListForShare(any());
        verify(dashboardService, never()).getChartDataList(any()); // 匿名分享不走管理後台不限點數的取數
    }

    @Test
    public void testGetDashboardData_invalidTokenDoesNotQuery() {
        // 準備引數：不帶權杖的取數請求
        AjDashboardGetDataReqVO reqVO = new AjDashboardGetDataReqVO();
        reqVO.setSetCode("s1");
        // 呼叫，並斷言異常：權杖無效
        assertLinkInvalid(() -> accessService.getDashboardData(null, reqVO));
        // 斷言：沒有取數
        verify(dashboardService, never()).getChartDataListForShare(any());
    }

    @Test
    public void testGetDashboardDataPage_setCodeScope() {
        // mock 資料：報表和分享，並簽發權杖
        insertScreenWithSetCodes("scr", "s1");
        newShare("code1", "scr", null);
        String token = tokenOf("code1", null);
        // mock 方法：報表登記的資料集為 s1，分頁取數返回預置結果
        PageResult<Map<String, Object>> page = new PageResult<>(Collections.singletonList(new HashMap<>()), 9L);
        AjDashboardGetDataReqVO reqVO = new AjDashboardGetDataReqVO();
        reqVO.setChartType("widget-table");
        reqVO.setSetCode("s1");
        when(dashboardService.getChartDataPageForShare(reqVO)).thenReturn(page);

        // 資料集在該報表已儲存元件的引用裡：放行
        assertSame(page, accessService.getDashboardDataPage(token, reqVO));

        // 不在引用裡、為空：拒絕，且不會取數
        for (String setCode : new String[]{"secret_set", null, "S1"}) {
            AjDashboardGetDataReqVO other = new AjDashboardGetDataReqVO();
            other.setChartType("widget-table");
            other.setSetCode(setCode);
            assertServiceException(() -> accessService.getDashboardDataPage(token, other), AJ_SHARE_DATA_SET_NOT_ALLOWED);
        }
        // 權杖無效、Excel 分享的權杖：連結已失效，不取數
        assertLinkInvalid(() -> accessService.getDashboardDataPage(null, reqVO));
        insertReport(reportMapper, "xls", EXCEL);
        newShare("code2", "xls", null);
        assertLinkInvalid(() -> accessService.getDashboardDataPage(tokenOf("code2", null), reqVO));
        // 斷言：只分頁取數一次，且走匿名分享的取數
        verify(dashboardService, times(1)).getChartDataPageForShare(any());
        verify(dashboardService, never()).getChartDataPage(any());
    }

    @Test
    public void testGetDashboardData_setCodesFromRowOfValidatedToken() {
        // mock 資料：登記資料集 s1 的大屏和分享，簽發權杖；mock 方法：取數返回預置結果
        AjReportDO report = insertScreenWithSetCodes("scr", "s1");
        newShare("code1", "scr", null);
        String token = tokenOf("code1", null);
        List<Map<String, Object>> rows = Collections.singletonList(new HashMap<>());
        AjDashboardGetDataReqVO reqVO = new AjDashboardGetDataReqVO();
        reqVO.setSetCode("s1");
        when(dashboardService.getChartDataListForShare(reqVO)).thenReturn(rows);
        assertSame(rows, accessService.getDashboardData(token, reqVO));

        // 呼叫：報表重新儲存設計後，登記改成了 s2；資料集驗證用驗證權杖時讀到的這一行的登記
        reportMapper.updateById(new AjReportDO().setId(report.getId()).setSetCodes(Collections.singletonList("s2")));

        // 斷言：s1 不在其中，得到資料集不允許；s2 可以取數
        assertServiceException(() -> accessService.getDashboardData(token, reqVO), AJ_SHARE_DATA_SET_NOT_ALLOWED);
        assertServiceException(() -> accessService.getDashboardDataPage(token, reqVO), AJ_SHARE_DATA_SET_NOT_ALLOWED);
        AjDashboardGetDataReqVO second = new AjDashboardGetDataReqVO();
        second.setSetCode("s2");
        when(dashboardService.getChartDataListForShare(second)).thenReturn(rows);
        assertSame(rows, accessService.getDashboardData(token, second));
    }

    // ========== 預設簽名金鑰（未配置 token-secret） ==========

    @Test
    public void testTokenSecret_optional() {
        ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(PropertiesConfig.class);

        // 不配置：正常啟動，金鑰為空
        runner.run(context -> {
            assertNull(context.getStartupFailure());
            assertNull(context.getBean(AjReportProperties.class).getShare().getTokenSecret());
        });
        // 顯式配置：仍要求不少於 32 個字元
        runner.withPropertyValues("yudao.report.ajreport.share.token-secret=too-short")
                .run(context -> assertNotNull(context.getStartupFailure()));
        runner.withPropertyValues("yudao.report.ajreport.share.token-secret=" + TOKEN_SECRET)
                .run(context -> assertEquals(TOKEN_SECRET, context.getBean(AjReportProperties.class).getShare().getTokenSecret()));
    }

    @Test
    public void testDefaultKey_signAndValidate() {
        // mock 資料：未配置全域性金鑰
        properties.getShare().setTokenSecret(null);
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);

        // 呼叫
        String token = tokenOf("code1", null);

        // 斷言：按已知輸入 SHA-256(固定字首 + 原始種子) 派生的金鑰簽名，不是直接拿原始種子當金鑰；載荷裡沒有原始種子
        JWT jwt = JWT.of(token);
        assertTrue(jwt.verify(JWTSignerUtil.hs256(DigestUtil.sha256(SIGNING_KEY_DOMAIN + "seed-code1"))));
        assertFalse(jwt.verify(JWTSignerUtil.hs256("seed-code1".getBytes(StandardCharsets.UTF_8))));
        assertFalse(jwt.getPayloads().toString().contains("seed-code1"));
        // 斷言：本例項、另一個服務例項（模擬其它節點、重啟後：同一個庫，各自未配置金鑰）都認可
        assertEquals(report.getId(), accessService.validateAccess(token, SCREEN).getId());
        AjShareAccessServiceImpl otherService = applicationContext.getAutowireCapableBeanFactory()
                .createBean(AjShareAccessServiceImpl.class);
        ReflectUtil.setFieldValue(otherService, "properties", new AjReportProperties());
        assertEquals(report.getId(), otherService.validateAccess(token, SCREEN).getId());
        // 斷言：改為顯式配置全域性金鑰後，預設金鑰籤的權杖失效（需重新驗證分享碼），新權杖用全域性金鑰簽名
        properties.getShare().setTokenSecret(TOKEN_SECRET);
        assertLinkInvalid(() -> accessService.validateAccess(token, SCREEN));
        assertTrue(JWT.of(tokenOf("code1", null)).verify(JWTSignerUtil.hs256(TOKEN_SECRET.getBytes(StandardCharsets.UTF_8))));
    }

    @Test
    public void testDefaultKey_notInterchangeable() {
        // mock 資料：未配置全域性金鑰，同一個報表的兩個分享，code1 的權杖
        properties.getShare().setTokenSecret(null);
        insertReport(reportMapper, "scr", SCREEN);
        newShare("code1", "scr", null);
        AjShareDO share2 = newShare("code2", "scr", null);
        String token = tokenOf("code1", null);

        // 準備引數：載荷換成 code2，仍用 code1 的派生金鑰簽名；未配置時用某個全域性金鑰簽名
        String forged = JWT.of(token).setPayload("shareId", share2.getId()).setPayload("shareCode", "code2")
                .setPayload("seed", AjShareAccessServiceImpl.digestSeed("seed-code2"))
                .setSigner(JWTSignerUtil.hs256(DigestUtil.sha256(SIGNING_KEY_DOMAIN + "seed-code1"))).sign();
        String globalSigned = JWT.of(token).setSigner(JWTSignerUtil.hs256(TOKEN_SECRET.getBytes(StandardCharsets.UTF_8))).sign();

        // 呼叫，並斷言異常：定位租戶、完整驗證都「連結已失效」
        for (String bad : new String[]{forged, globalSigned}) {
            assertLinkInvalid(() -> accessService.getTenantIdByAccessToken(bad));
            assertLinkInvalid(() -> accessService.validateAccess(bad, SCREEN));
        }
        // 斷言：code2 自己簽發的權杖可用
        assertEquals("scr", accessService.validateAccess(tokenOf("code2", null), SCREEN).getCode());
    }

    @Test
    public void testDefaultKey_blankSeed() {
        // 準備引數：未配置全域性金鑰，歷史或異常記錄的種子為空
        properties.getShare().setTokenSecret(null);
        AjShareDO share = new AjShareDO().setId(1L).setCode("code1").setReportCode("scr");

        // 呼叫，並斷言異常：無法簽名，按「連結已失效」處理
        assertLinkInvalid(() -> accessService.createAccessToken(share, 1L, 60));
        assertLinkInvalid(() -> accessService.createAccessToken(share.setTokenSeed(""), 1L, 60));
    }

    private static final String SCREEN = "screen";
    private static final String EXCEL = "excel";
    private static final String WORD = "word";
    private static final String PRINT = "print";
    private static final List<String> ALL_TYPES = Arrays.asList(SCREEN, EXCEL, WORD, "pdf", PRINT);

    /**
     * 插入登記了資料集的大屏報表（儲存設計時由元件推導的登記）
     */
    private AjReportDO insertScreenWithSetCodes(String code, String... setCodes) {
        AjReportDO report = insertReport(reportMapper, code, SCREEN);
        reportMapper.updateById(new AjReportDO().setId(report.getId()).setSetCodes(Arrays.asList(setCodes)));
        return report;
    }

    private static AjReportSaveReqVO newSaveReq(String code, String type) {
        AjReportSaveReqVO reqVO = new AjReportSaveReqVO();
        reqVO.setName("名稱-" + code);
        reqVO.setCode(code);
        reqVO.setType(type);
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        return reqVO;
    }

    private static AjReportDO insertReport(AjReportMapper mapper, String code, String type) {
        AjReportDO report = new AjReportDO().setName("名稱-" + code).setCode(code).setType(type)
                .setGroupName("分組").setDescription("描述").setAuthor("作者").setDownloadCount(0L);
        report.setStatus(CommonStatusEnum.ENABLE.getStatus());
        mapper.insert(report);
        return report;
    }

    private static AjShareDO insertShare(AjShareMapper mapper, String shareCode, String reportCode, String reportType,
                                         String password, LocalDateTime validTime, String seed) {
        AjShareDO share = new AjShareDO().setCode(shareCode).setValidDays(7).setExpireTime(validTime)
                .setTokenSeed(seed).setUrl("/report/aj/share-link/" + shareCode).setPassword(password)
                .setReportCode(reportCode).setReportType(reportType).setReportName("名稱-" + reportCode);
        mapper.insert(share);
        return share;
    }

    /**
     * 讓 Mock 的 StringRedisTemplate 具備 get、increment、expire、delete 的記憶體實現，供分享碼輸錯計數的測試使用
     *
     * @param template mock 的 StringRedisTemplate
     * @param expires  記錄 expire 呼叫：key -> 最近一次設定的過期時長
     * @return 記憶體裡的鍵值
     */
    @SuppressWarnings("unchecked")
    private static Map<String, String> fakeRedis(StringRedisTemplate template, Map<String, Duration> expires) {
        Map<String, String> store = new HashMap<>();
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        lenient().when(template.opsForValue()).thenReturn(ops);
        lenient().when(ops.get(any())).thenAnswer(invocation -> store.get((String) invocation.getArgument(0)));
        lenient().when(ops.increment(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            long value = Long.parseLong(store.getOrDefault(key, "0")) + 1;
            store.put(key, String.valueOf(value));
            return value;
        });
        lenient().when(template.expire(anyString(), any(Duration.class))).thenAnswer(invocation -> {
            expires.put(invocation.getArgument(0), invocation.getArgument(1));
            return true;
        });
        lenient().when(template.delete(anyString())).thenAnswer(invocation -> store.remove((String) invocation.getArgument(0)) != null);
        return store;
    }


    // ========== 多租戶：按分享記錄定位租戶 ==========

    // DONE @AI：這個不用單測吧。。。。（原 AjShareAccessTenantTest、AjShareAccessDefaultKeyTest 不再單獨成類：預設簽名金鑰的用例併入本類，
    // 真實租戶外掛的用例併入 @Nested TenantTest；與本類已有用例重複的刪除）
    /**
     * 掛上宿主的租戶外掛（同宿主開啟多租戶），驗證匿名分享按分享記錄的租戶定位、執行；預設簽名金鑰下，
     * 按權杖定位時取種子驗證簽名的查詢同樣忽略租戶。外層用例沒有租戶外掛，這一組按 OVERRIDE 獨立裝配 Spring 上下文
     */
    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @Import({AjShareAccessServiceImpl.class, AjReportServiceImpl.class, AjShareVerifyRedisDAO.class,
            AjShareAccessServiceImplTest.TenantPluginConfig.class})
    class TenantTest extends BaseDbUnitTest {

        @Resource
        private AjShareAccessServiceImpl accessService;
        @Resource
        private AjReportMapper reportMapper;
        @Resource
        private AjShareMapper shareMapper;
        @Resource
        private AjDataSetParamMapper dataSetParamMapper;
        @Resource
        private AjReportProperties properties;

        @MockitoBean
        private TenantFrameworkService tenantFrameworkService;
        @MockitoBean
        private StringRedisTemplate stringRedisTemplate;
        @MockitoBean
        private AjDashboardService dashboardService;
        // 報表 Service 依賴的許可權判斷、系統模組介面
        @MockitoBean
        private SecurityFrameworkService securityFrameworkService;
        @MockitoBean
        private AdminUserApi adminUserApi;
        @MockitoBean
        private RoleApi roleApi;
        @MockitoBean
        private PermissionApi permissionApi;

        @BeforeEach
        public void setUp() {
            properties.getShare().setTokenSecret(null); // 預設簽名金鑰：單測 YAML 配置了全域性金鑰，這裡清空
        }

        @AfterEach
        public void tearDown() {
            TenantContextHolder.clear();
        }

        private AjShareDO insertTenantShare(String shareCode) {
            return insertShare(shareMapper, shareCode, "scr", SCREEN, null, LocalDateTime.now().plusDays(1), "seed-" + shareCode);
        }

        @Test
        public void testGetTenantId_usesShareTenant() {
            // mock 資料：兩個租戶各有同編碼的報表（型別不同），分享屬於 TENANT_ID；呼叫方處於其它租戶
            AjReportDO report = TenantUtils.execute(TENANT_ID, () -> insertReport(reportMapper, "scr", SCREEN));
            TenantUtils.execute(OTHER_TENANT_ID, () -> insertReport(reportMapper, "scr", EXCEL));
            TenantUtils.execute(TENANT_ID, () -> insertTenantShare("share1"));
            TenantContextHolder.setTenantId(OTHER_TENANT_ID);

            // 呼叫：按分享編碼定位到分享所屬的租戶，切換後取到該租戶的報表
            Long tenantId = accessService.getTenantIdByShareCode("share1");
            assertEquals(TENANT_ID, tenantId);
            assertEquals(SCREEN, TenantUtils.execute(tenantId, () -> accessService.getShareInfo("share1")).getReportType());
            // 呼叫：訪問權杖同樣定位到分享所屬的租戶，並在該租戶下透過完整驗證
            String token = TenantUtils.execute(tenantId, () -> accessService.verify(verifyReq("share1", null)).getAccessToken());
            assertEquals(TENANT_ID, accessService.getTenantIdByAccessToken(token));
            assertEquals(report.getId(), TenantUtils.execute(tenantId, () -> accessService.validateAccess(token, SCREEN)).getId());
            // 斷言：結束後恢復呼叫方的租戶
            assertEquals(OTHER_TENANT_ID, TenantContextHolder.getTenantId());

            // 斷言：不切換租戶時，其它租戶看不到這個分享，統一「連結已失效」
            assertServiceException(() -> accessService.getShareInfo("share1"), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> accessService.validateAccess(token, SCREEN), AJ_SHARE_LINK_INVALID);
        }

        @Test
        public void testValidateAccess_wordShare_otherTenantRejected() {
            // mock 資料：Word 分享屬於 TENANT_ID，另一租戶有同編碼的 Word 報表
            TenantUtils.execute(TENANT_ID, () -> insertReport(reportMapper, "doc", WORD));
            TenantUtils.execute(OTHER_TENANT_ID, () -> insertReport(reportMapper, "doc", WORD));
            TenantUtils.execute(TENANT_ID, () -> insertShare(shareMapper, "share_doc", "doc", WORD, null,
                    LocalDateTime.now().plusDays(1), "seed-share_doc"));
            String token = TenantUtils.execute(TENANT_ID, () -> accessService.verify(verifyReq("share_doc", null)).getAccessToken());

            // 呼叫，並斷言：權杖定位到分享所屬的租戶，在該租戶下按 Word 透過
            assertEquals(TENANT_ID, accessService.getTenantIdByAccessToken(token));
            assertEquals("doc", TenantUtils.execute(TENANT_ID, () -> accessService.validateAccess(token, WORD)).getCode());
            // 呼叫，並斷言異常：在其它租戶下驗證（即使有同編碼的 Word 報表）統一「連結已失效」
            assertServiceException(() -> TenantUtils.execute(OTHER_TENANT_ID, () -> accessService.validateAccess(token, WORD)),
                    AJ_SHARE_LINK_INVALID);
        }

        @Test
        public void testGetTenantId_invalid() {
            // mock 資料：分享屬於 TENANT_ID；另一個分享簽發權杖後邏輯刪除
            TenantUtils.execute(TENANT_ID, () -> insertReport(reportMapper, "scr", SCREEN));
            TenantUtils.execute(TENANT_ID, () -> insertTenantShare("share1"));
            AjShareDO deleted = TenantUtils.execute(TENANT_ID, () -> insertTenantShare("share2"));
            String deletedToken = TenantUtils.execute(TENANT_ID,
                    () -> accessService.verify(verifyReq("share2", null)).getAccessToken());
            TenantUtils.execute(TENANT_ID, () -> shareMapper.deleteById(deleted.getId()));

            // 斷言：分享不存在、編碼為空、已邏輯刪除，權杖無效或其分享已刪除，統一「連結已失效」
            assertServiceException(() -> accessService.getTenantIdByShareCode("not_exists"), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> accessService.getTenantIdByShareCode(""), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> accessService.getTenantIdByShareCode("share2"), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> accessService.getTenantIdByAccessToken("bad-token"), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> accessService.getTenantIdByAccessToken(deletedToken), AJ_SHARE_LINK_INVALID);
            // 斷言：租戶禁用、過期，同樣返回「連結已失效」，不透露租戶的原因
            doThrow(new ServiceException(1_002_015_001, "租戶已禁用")).when(tenantFrameworkService).validTenant(TENANT_ID);
            assertServiceException(() -> accessService.getTenantIdByShareCode("share1"), AJ_SHARE_LINK_INVALID);
        }

        @Test
        public void testShareCode_uniqueAcrossTenants() {
            // mock 資料：TENANT_ID 下一個已刪除的分享
            AjShareDO share = TenantUtils.execute(TENANT_ID, () -> insertTenantShare("share1"));
            TenantUtils.execute(TENANT_ID, () -> shareMapper.deleteById(share.getId()));

            // 斷言：其它租戶建立分享查重時，同樣計入（分享編碼全域性唯一、不復用）
            assertEquals(1L, TenantUtils.execute(OTHER_TENANT_ID, () -> shareMapper.selectCountByCodeIncludeDeleted("share1")));
        }

        @Test
        public void testBaseDO_batchAndRawUpdate_byTenant() {
            // mock 資料：繼承 BaseDO（不加 @TenantIgnore）的表，在 TENANT_ID 下批次插入；兩個租戶各有一個同編碼的報表
            AjDataSetParamDO param1 = new AjDataSetParamDO().setSetCode("set1").setName("p1").setRequired(true).setSort(1);
            AjDataSetParamDO param2 = new AjDataSetParamDO().setSetCode("set1").setName("p2").setRequired(true).setSort(2);
            TenantUtils.execute(TENANT_ID, () -> dataSetParamMapper.insertBatch(Arrays.asList(param1, param2)));
            TenantUtils.execute(TENANT_ID, () -> insertReport(reportMapper, "scr", SCREEN));
            TenantUtils.execute(OTHER_TENANT_ID, () -> insertReport(reportMapper, "scr", SCREEN));

            // 斷言：批次插入由租戶外掛寫入 tenant_id，只有 TENANT_ID 看得到
            assertEquals(2L, TenantUtils.execute(TENANT_ID, () -> dataSetParamMapper.selectCount()));
            assertEquals(0L, TenantUtils.execute(OTHER_TENANT_ID, () -> dataSetParamMapper.selectCount()));
            // 斷言：其它租戶批次更新，不影響 TENANT_ID 的資料
            TenantUtils.execute(OTHER_TENANT_ID, () -> dataSetParamMapper.updateBatch(
                    Collections.singletonList(new AjDataSetParamDO().setId(param1.getId()).setName("被改"))));
            assertEquals("p1", TenantUtils.execute(TENANT_ID, () -> dataSetParamMapper.selectById(param1.getId())).getName());
            // 斷言：帶 setSql 的原生自增 UPDATE，同樣只更新目前租戶的報表
            assertEquals(1, TenantUtils.execute(TENANT_ID, () -> reportMapper.updateDownloadCountIncr("scr", AjReportTypeEnum.SCREEN_TYPES)));
            assertEquals(1L, TenantUtils.execute(TENANT_ID, () -> reportMapper.selectMetaByCode("scr")).getDownloadCount());
            assertEquals(0L, TenantUtils.execute(OTHER_TENANT_ID, () -> reportMapper.selectMetaByCode("scr")).getDownloadCount());
        }

    }

}
