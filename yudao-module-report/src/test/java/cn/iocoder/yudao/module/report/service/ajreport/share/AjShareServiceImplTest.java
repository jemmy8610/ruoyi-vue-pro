package cn.iocoder.yudao.module.report.service.ajreport.share;

import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportViewScopeEnum;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareCreateReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareCreateRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareDelayReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjSharePageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.share.AjShareDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.report.AjReportMapper;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.share.AjShareMapper;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportServiceImpl;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.permission.RoleApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import jakarta.annotation.Resource;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DASHBOARD_SHARE;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DOCUMENT_SHARE;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_PRINT_SHARE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * {@link AjShareServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import({AjShareServiceImpl.class, AjReportServiceImpl.class})
public class AjShareServiceImplTest extends BaseDbUnitTest {

    private static final String PREFIX = "/report/aj/share-link/";

    @Resource
    private AjShareServiceImpl shareService;
    @Resource
    private AjShareMapper shareMapper;
    @Resource
    private AjReportMapper reportMapper;

    @Resource
    private AjReportServiceImpl reportService;
    @Resource
    private DataSource dataSource;

    // 報表 Service 依賴的系統模組介面、許可權判斷都是 Mock（後台預設沒有任何分享許可權，用例按需顯式授予）
    @MockitoBean
    private SecurityFrameworkService securityFrameworkService;
    @MockitoBean
    private AdminUserApi adminUserApi;
    @MockitoBean
    private RoleApi roleApi;
    @MockitoBean
    private PermissionApi permissionApi;

    /**
     * Spring 代理背後的實現物件：替換分享編碼生成器、Mapper 用
     */
    private AjShareServiceImpl target;
    private Object originalGenerator;

    @BeforeEach
    public void setUp() {
        target = AopTestUtils.getUltimateTargetObject(shareService);
        originalGenerator = ReflectionTestUtils.getField(target, "shareCodeGenerator");
    }

    @AfterEach
    public void tearDown() {
        ReflectionTestUtils.setField(target, "shareCodeGenerator", originalGenerator);
        ReflectionTestUtils.setField(target, "shareMapper", shareMapper);
        SecurityContextHolder.clearContext();
    }

    private void loginAs(Long userId) {
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setTenantId(1L), new MockHttpServletRequest());
    }

    /**
     * 按分享編碼統計行數，繞過邏輯刪除過濾
     */
    private int countShareRows(String shareCode, boolean deleted) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_share\""
                + " where \"code\" = ? and \"deleted\" = ?", Integer.class, shareCode, deleted);
    }

    /**
     * 按順序返回給定分享編碼的生成器
     */
    private static Supplier<String> codes(String... codes) {
        Iterator<String> iterator = Arrays.asList(codes).iterator();
        return iterator::next;
    }

    private static AjShareCreateReqVO createReq(String reportCode, int validType, boolean passwordFlag) {
        AjShareCreateReqVO reqVO = new AjShareCreateReqVO();
        reqVO.setReportCode(reportCode);
        reqVO.setValidDays(validType);
        reqVO.setPasswordEnabled(passwordFlag);
        return reqVO;
    }

    @Test
    public void testCreateShare_screen_withPassword() {
        // mock 資料：大屏報表
        insertReport(reportMapper, "scr", SCREEN);
        // mock 方法：授予大屏分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);

        // 呼叫
        AjShareCreateRespVO resp = shareService.createShare(createReq("scr", 7, true));

        // 斷言：分享編碼、連結和 4 位口令
        assertEquals(8, resp.getCode().length());
        assertEquals(PREFIX + resp.getCode(), resp.getUrl());
        assertEquals(4, resp.getPassword().length());
        assertTrue(resp.getPassword().matches("[0-9a-z]{4}"));
        // 有效期：現在 + 7 天
        long seconds = Duration.between(LocalDateTime.now().plusDays(7), resp.getExpireTime()).abs().getSeconds();
        assertTrue(seconds < 5, "有效期偏差 " + seconds);
        // 入庫：分享碼原樣存 4 位口令；權杖種子是隨機 64 位十六進位制；報表名稱取自目錄
        AjShareDO share = shareMapper.selectByCode(resp.getCode());
        assertEquals(resp.getPassword(), share.getPassword());
        assertTrue(share.getTokenSeed().matches("[0-9a-f]{64}"));
        assertEquals("名稱-scr", share.getReportName());
        assertEquals("scr", share.getReportCode());
        assertEquals(SCREEN, share.getReportType()); // 報表型別取自目錄，之後不變
        assertEquals(7, share.getValidDays());
        assertFalse(share.getDeleted());
        assertNotNull(share.getCreateTime());
        assertEquals(resp.getUrl(), share.getUrl());
    }

    // ========== 分享編碼唯一：查重（含已刪除）+ 唯一索引兜底，衝突時重新生成 ==========

    @Test
    public void testCreateShare_codeCollision_regenerates() {
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        // mock 方法：授予大屏分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);
        // mock 資料：已佔用編碼 taken001 的分享
        insertShare(shareMapper, "taken001", "scr", null, LocalDateTime.now().plusDays(1), "seed");
        // mock 方法：生成器先兩次返回已佔用的編碼，再返回新編碼
        target.setShareCodeGenerator(codes("taken001", "taken001", "fresh001"));

        // 呼叫
        AjShareCreateRespVO resp = shareService.createShare(createReq("scr", 1, false));

        // 斷言：衝突後重新生成，使用新編碼，已有分享不受影響
        assertEquals("fresh001", resp.getCode());
        assertEquals(PREFIX + "fresh001", resp.getUrl());
        assertEquals(1, countShareRows("taken001", false)); // 已有分享不受影響
        assertEquals(1, countShareRows("fresh001", false));
    }

    @Test
    public void testCreateShare_deletedCodeNotReused() {
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        // mock 方法：授予大屏分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);
        // mock 資料：建立後撤銷（邏輯刪除）的分享 revoked1
        AjShareDO old = insertShare(shareMapper, "revoked1", "scr", null, LocalDateTime.now().plusDays(1), "seed");
        shareService.deleteShare(old.getId());
        // mock 方法：生成器先返回已撤銷的編碼，再返回新編碼
        target.setShareCodeGenerator(codes("revoked1", "fresh002"));

        // 呼叫，並斷言
        // 撤銷的分享編碼不會分配給新分享：舊連結不會被“復活”
        assertEquals("fresh002", shareService.createShare(createReq("scr", 1, false)).getCode());
        assertEquals(1, countShareRows("revoked1", true));
        assertEquals(0, countShareRows("revoked1", false));
        assertNull(shareMapper.selectByCode("revoked1"));
    }

    @Test
    public void testCreateShare_concurrentInsertCollision_uniqueIndexThenRetry() {
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        // mock 方法：授予大屏分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);
        // mock 資料：已佔用編碼 race0001 的分享
        insertShare(shareMapper, "race0001", "scr", null, LocalDateTime.now().plusDays(1), "seed");
        // 模擬併發：查重時還沒有，插入時已被另一個請求佔用，由 code 唯一索引攔下
        AjShareMapper real = shareMapper;
        AjShareMapper racing = (AjShareMapper) Proxy.newProxyInstance(AjShareMapper.class.getClassLoader(),
                new Class[]{AjShareMapper.class}, (proxy, method, args) -> {
                    if ("selectCountByCodeIncludeDeleted".equals(method.getName())) {
                        return 0L;
                    }
                    try {
                        return method.invoke(real, args);
                    } catch (InvocationTargetException ex) {
                        throw ex.getTargetException();
                    }
                });
        ReflectionTestUtils.setField(target, "shareMapper", racing);
        // mock 方法：生成器先返回已被佔用的編碼，再返回新編碼
        target.setShareCodeGenerator(codes("race0001", "race0002"));

        // 呼叫
        AjShareCreateRespVO resp = shareService.createShare(createReq("scr", 1, false));

        // 斷言：唯一索引攔下衝突後重試，使用新編碼
        assertEquals("race0002", resp.getCode());
        assertEquals(1, countShareRows("race0001", false));
        assertEquals(1, countShareRows("race0002", false));
        assertEquals(2L, real.selectCount());
    }

    @Test
    public void testCreateShare_codeAlwaysCollides_failsAfterRetries() {
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        // mock 方法：授予大屏分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);
        // mock 資料：建立並撤銷分享 stuck001
        AjShareDO old = insertShare(shareMapper, "stuck001", "scr", null, LocalDateTime.now().plusDays(1), "seed");
        shareService.deleteShare(old.getId()); // 已刪除的也算佔用
        // mock 方法：生成器永遠返回已佔用的編碼
        List<String> generated = new ArrayList<>();
        target.setShareCodeGenerator(() -> {
            generated.add("stuck001");
            return "stuck001";
        });

        // 呼叫，並斷言異常：重試耗盡後生成失敗
        assertServiceException(() -> shareService.createShare(createReq("scr", 1, false)), AJ_SHARE_CODE_GENERATE_FAILED);
        assertEquals(5, generated.size()); // 最多生成 5 次
        assertEquals(0L, shareMapper.selectCount());
    }

    @Test
    public void testCreateShare_withoutPassword() {
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        // mock 方法：授予大屏分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);

        // 呼叫
        AjShareCreateRespVO resp = shareService.createShare(createReq("scr", 1, false));

        // 斷言：不要口令時響應與庫中的口令都為空
        assertNull(resp.getPassword());
        assertNull(shareMapper.selectByCode(resp.getCode()).getPassword());
    }

    @Test
    public void testCreateShare_customPassword() {
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        // mock 方法：授予大屏分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);

        // 呼叫：開啟分享碼並自定義
        AjShareCreateReqVO reqVO = createReq("scr", 1, true);
        reqVO.setPassword("Ab12xY9");
        AjShareCreateRespVO resp = shareService.createShare(reqVO);
        // 斷言：口令按自定義原樣儲存、返回；分享編碼（連結）仍隨機生成，與口令無關
        assertEquals("Ab12xY9", resp.getPassword());
        assertEquals("Ab12xY9", shareMapper.selectByCode(resp.getCode()).getPassword());
        assertEquals(8, resp.getCode().length());
        assertNotEquals("Ab12xY9", resp.getCode());
        assertEquals(PREFIX + resp.getCode(), resp.getUrl());

        // 呼叫，並斷言：自定義口令相同的兩次分享，分享編碼各不相同
        AjShareCreateRespVO other = shareService.createShare(reqVO);
        assertNotEquals(resp.getCode(), other.getCode());
        assertEquals("Ab12xY9", other.getPassword());

        // 呼叫，並斷言：自定義口令為空白時隨機生成 4 位
        reqVO.setPassword("");
        assertTrue(shareService.createShare(reqVO).getPassword().matches("[0-9a-z]{4}"));

        // 呼叫，並斷言：沒開啟分享碼時忽略自定義口令
        AjShareCreateReqVO disabled = createReq("scr", 1, false);
        disabled.setPassword("abcd1234");
        AjShareCreateRespVO noPassword = shareService.createShare(disabled);
        assertNull(noPassword.getPassword());
        assertNull(shareMapper.selectByCode(noPassword.getCode()).getPassword());
    }

    @Test
    public void testCreateShare_permissionByReportType() {
        // mock 資料：大屏、Excel 兩個報表
        insertReport(reportMapper, "scr", SCREEN);
        insertReport(reportMapper, "xls", EXCEL);

        // 只有大屏分享許可權：能分享大屏，不能分享 Excel
        // mock 方法：只授予大屏分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_SHARE)).thenReturn(false);
        // 呼叫，並斷言：能分享大屏，分享 Excel 無許可權
        assertNotNull(shareService.createShare(createReq("scr", 1, false)));
        assertServiceException(() -> shareService.createShare(createReq("xls", 1, false)), AJ_SHARE_NO_PERMISSION);

        // 只有文件分享許可權：能分享 Excel，不能分享大屏
        // mock 方法：改為只授予文件分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(false);
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_SHARE)).thenReturn(true);
        // 呼叫，並斷言：能分享 Excel，分享大屏無許可權
        assertNotNull(shareService.createShare(createReq("xls", 1, false)));
        assertServiceException(() -> shareService.createShare(createReq("scr", 1, false)), AJ_SHARE_NO_PERMISSION);
        // 斷言：共建立 2 條分享
        assertEquals(2, shareMapper.selectCount());
    }

    @Test
    public void testCreateShare_documentPermission_sharedByExcelWordPdf() {
        // mock 資料：Excel、Word、PDF 報表；mock 方法：只授予大屏、列印的分享許可權
        insertReport(reportMapper, "xls", EXCEL);
        insertReport(reportMapper, "doc", WORD);
        insertReport(reportMapper, "pdf", PDF);
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);
        when(securityFrameworkService.hasPermission(AJ_PRINT_SHARE)).thenReturn(true);

        // 呼叫，並斷言異常：文件域只認文件的分享許可權，不按大屏、列印的許可權放行，也不落庫
        for (String code : new String[]{"xls", "doc", "pdf"}) {
            assertServiceException(() -> shareService.createShare(createReq(code, 1, false)), AJ_SHARE_NO_PERMISSION);
        }
        assertEquals(0, shareMapper.selectCount());

        // mock 方法：改為只授予文件分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(false);
        when(securityFrameworkService.hasPermission(AJ_PRINT_SHARE)).thenReturn(false);
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_SHARE)).thenReturn(true);
        // 呼叫，並斷言：三種文件都能分享，分享記錄的型別取自報表目錄
        assertEquals(EXCEL, shareMapper.selectByCode(shareService.createShare(createReq("xls", 1, false)).getCode()).getReportType());
        assertEquals(WORD, shareMapper.selectByCode(shareService.createShare(createReq("doc", 1, false)).getCode()).getReportType());
        assertEquals(PDF, shareMapper.selectByCode(shareService.createShare(createReq("pdf", 1, false)).getCode()).getReportType());
    }

    @Test
    public void testCreateShare_print_canBeSharedWithPrintPermission() {
        // mock 資料：列印範本
        insertReport(reportMapper, "tpl", PRINT);

        // mock 方法：只授予大屏、文件的分享許可權（列印範本不認它們）
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_SHARE)).thenReturn(true);
        // 呼叫，並斷言異常：沒有列印分享許可權
        assertServiceException(() -> shareService.createShare(createReq("tpl", 1, false)), AJ_SHARE_NO_PERMISSION);
        assertEquals(0, shareMapper.selectCount());

        // mock 方法：授予列印分享許可權
        when(securityFrameworkService.hasPermission(AJ_PRINT_SHARE)).thenReturn(true);
        // 呼叫：列印範本現在可以分享
        AjShareCreateRespVO resp = shareService.createShare(createReq("tpl", 7, true));

        // 斷言：分享記錄的型別取自目錄，是 print
        AjShareDO share = shareMapper.selectByCode(resp.getCode());
        assertEquals(PRINT, share.getReportType());
        assertEquals("tpl", share.getReportCode());
        assertEquals("名稱-tpl", share.getReportName());
        assertEquals(resp.getPassword(), share.getPassword());

        // 反過來：只有列印分享許可權不能分享大屏、Excel
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(false);
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_SHARE)).thenReturn(false);
        insertReport(reportMapper, "scr", SCREEN);
        insertReport(reportMapper, "xls", EXCEL);
        assertServiceException(() -> shareService.createShare(createReq("scr", 1, false)), AJ_SHARE_NO_PERMISSION);
        assertServiceException(() -> shareService.createShare(createReq("xls", 1, false)), AJ_SHARE_NO_PERMISSION);
        assertEquals(1, shareMapper.selectCount());
    }

    @Test
    public void testCreateShare_fiveTypes_ownPermission() {
        String[] permissions = {AJ_DASHBOARD_SHARE, AJ_DOCUMENT_SHARE, AJ_PRINT_SHARE};
        String[][] cases = {{SCREEN, AJ_DASHBOARD_SHARE}, {EXCEL, AJ_DOCUMENT_SHARE}, {WORD, AJ_DOCUMENT_SHARE},
                {PDF, AJ_DOCUMENT_SHARE}, {PRINT, AJ_PRINT_SHARE}};
        for (String[] each : cases) {
            String type = each[0];
            insertReport(reportMapper, "r_" + type, type);

            // 只授予本功能域的分享許可權：能建立，分享記錄的型別取自報表
            for (String permission : permissions) {
                when(securityFrameworkService.hasPermission(permission)).thenReturn(permission.equals(each[1]));
            }
            AjShareCreateRespVO resp = shareService.createShare(createReq("r_" + type, 1, false));
            assertEquals(type, shareMapper.selectByCode(resp.getCode()).getReportType());

            // 只授予別的功能域的分享許可權：無許可權
            for (String permission : permissions) {
                when(securityFrameworkService.hasPermission(permission)).thenReturn(!permission.equals(each[1]));
            }
            assertServiceException(() -> shareService.createShare(createReq("r_" + type, 1, false)), AJ_SHARE_NO_PERMISSION);
        }
        assertEquals(5L, shareMapper.selectCount());
    }

    @Test
    public void testCreateShare_reportNotExists() {
        // 呼叫，並斷言異常：報表不存在
        assertServiceException(() -> shareService.createShare(createReq("none", 1, false)), AJ_REPORT_NOT_EXISTS);
    }

    @Test
    public void testCreateShare_reportDeleted_notExists() {
        // mock 資料：報表已經透過 Service 刪除（或被直接邏輯刪除）；mock 方法：授予全部分享許可權
        grantAllSharePermissions();
        AjReportDO deleted = insertReport(reportMapper, "gone", SCREEN);
        reportService.deleteReport(deleted.getId(), ALL_TYPES);
        AjReportDO rawDeleted = insertReport(reportMapper, "gone2", EXCEL);
        reportMapper.deleteById(rawDeleted.getId());

        // 呼叫，並斷言異常：已刪除的報表按不存在處理，不會落下分享
        assertServiceException(() -> shareService.createShare(createReq("gone", 1, false)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> shareService.createShare(createReq("gone2", 1, false)), AJ_REPORT_NOT_EXISTS);
        assertEquals(0, shareMapper.selectCount());
    }

    @Test
    public void testCreateShare_notInViewScope_denied() {
        // mock 資料：只指定使用者 100 可見的報表（建立人 100）；mock 方法：授予全部分享許可權；使用者 2 登入
        grantAllSharePermissions();
        insertScopedReport("scoped", SCREEN, "100", Collections.singletonList(100L));
        loginAs(2L);

        // 呼叫，並斷言異常：有分享許可權，但不在報表的可見範圍內
        assertServiceException(() -> shareService.createShare(createReq("scoped", 1, false)), AJ_REPORT_NO_ACCESS);
        assertEquals(0, shareMapper.selectCount());

        // 可見範圍內的人（指定使用者、建立人）可以分享
        loginAs(100L);
        assertNotNull(shareService.createShare(createReq("scoped", 1, false)));
        insertScopedReport("scoped2", SCREEN, "100", Arrays.asList(100L, 2L));
        loginAs(2L);
        assertNotNull(shareService.createShare(createReq("scoped2", 1, false)));
        assertEquals(2, shareMapper.selectCount());
    }

    @Test
    public void testCreateShare_printIgnoresViewScope() {
        // mock 資料：列印範本不啟用可見範圍，即使行上存了指定範圍；mock 方法：授予全部分享許可權；使用者 2 登入
        grantAllSharePermissions();
        insertScopedReport("tpl", PRINT, "100", Collections.singletonList(100L));
        loginAs(2L);

        // 呼叫，並斷言：可以分享
        assertNotNull(shareService.createShare(createReq("tpl", 1, false)));
    }

    @Test
    public void testCreateShare_validTime() {
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        // mock 方法：授予大屏分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);

        // 型別 0：永久有效，2099-01-01
        AjShareCreateRespVO forever = shareService.createShare(createReq("scr", 0, false));
        assertEquals(LocalDateTime.of(2099, 1, 1, 0, 0, 0), forever.getExpireTime());
        // 1、30 天
        for (int days : new int[]{1, 30}) {
            LocalDateTime time = shareService.createShare(createReq("scr", days, false)).getExpireTime();
            assertTrue(Duration.between(LocalDateTime.now().plusDays(days), time).abs().getSeconds() < 5);
        }
        // 不合法的天數：由 VO 驗證，範圍 0 ~ 3650
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        assertTrue(validator.validate(createReq("scr", 3650, false)).isEmpty());
        assertFalse(validator.validate(createReq("scr", -1, false)).isEmpty());
        assertFalse(validator.validate(createReq("scr", 3651, false)).isEmpty());
    }

    @Test
    public void testCreateShare_urlIsAppPath() {
        // 連結只存應用內路徑 /report/aj/share-link/{分享編碼}：不含域名、前端部署路徑，請求裡也沒有連結字首
        // mock 資料
        insertReport(reportMapper, "scr", SCREEN);
        // mock 方法：授予大屏分享許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);
        // 呼叫，並斷言：建立請求裡沒有連結字首欄位
        assertThrows(NoSuchFieldException.class, () -> AjShareCreateReqVO.class.getDeclaredField("urlPrefix"));

        // 呼叫
        AjShareCreateRespVO resp = shareService.createShare(createReq("scr", 1, false));

        // 斷言：建立響應、入庫、列表三處的連結均為應用內路徑
        String url = "/report/aj/share-link/" + resp.getCode();
        assertEquals(url, resp.getUrl()); // 建立響應
        assertEquals(url, shareMapper.selectByCode(resp.getCode()).getUrl()); // 入庫
        AjSharePageReqVO pageReqVO = new AjSharePageReqVO();
        pageReqVO.setCode(resp.getCode());
        AjShareDO listed = shareService.getSharePage(pageReqVO).getList().get(0);
        assertEquals(url, BeanUtils.toBean(listed, AjShareRespVO.class).getUrl()); // 列表（同 Controller 的轉換）
    }

    @Test
    public void testCreateReqVO_validation() {
        // 呼叫，並斷言：編碼非空且不超過 50 位，有效天數必填
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        assertTrue(validator.validate(createReq("scr", 1, false)).isEmpty());
        assertFalse(validator.validate(createReq(StrUtil.repeat('a', 51), 1, false)).isEmpty());
        assertFalse(validator.validate(createReq("", 1, false)).isEmpty());
        AjShareCreateReqVO noType = createReq("scr", 1, false);
        noType.setValidDays(null);
        assertFalse(validator.validate(noType).isEmpty());
        // 呼叫，並斷言：自定義分享碼可不填；填寫時為 4 ~ 10 位字母或數字（password 列 varchar(10)）
        for (String password : new String[]{null, "", "abcd", "AB12cd34Ef"}) {
            AjShareCreateReqVO reqVO = createReq("scr", 1, true);
            reqVO.setPassword(password);
            assertTrue(validator.validate(reqVO).isEmpty(), password);
        }
        for (String password : new String[]{" ", "abc", "abcdefghijk", "ab cd", "ab-cd", "分享碼12"}) {
            AjShareCreateReqVO reqVO = createReq("scr", 1, true);
            reqVO.setPassword(password);
            assertFalse(validator.validate(reqVO).isEmpty(), password);
        }
        // 口令不進日誌
        AjShareCreateReqVO secret = createReq("scr", 1, true);
        secret.setPassword("s3cret");
        assertFalse(secret.toString().contains("s3cret"));
    }

    @Test
    public void testGetSharePage() {
        // mock 資料：四條分享，其中一條有效期改為 30 天，一條已刪除
        insertShare(shareMapper, "code1", "sales_a", "abcd", LocalDateTime.now().plusDays(1), "seed1");
        insertShare(shareMapper, "code2", "sales_b", null, LocalDateTime.now().plusDays(1), "seed2");
        AjShareDO other = insertShare(shareMapper, "code3", "other", null, LocalDateTime.now().plusDays(1), "seed3");
        shareMapper.updateById(new AjShareDO().setId(other.getId()).setValidDays(30));
        // 已刪除的分享不出現在列表裡
        AjShareDO deleted = insertShare(shareMapper, "code4", "sales_c", null, LocalDateTime.now().plusDays(1), "seed4");
        shareMapper.deleteById(deleted.getId());

        // 呼叫，並斷言：按各條件查詢（分享編碼等值，報表編碼、名稱模糊，有效期型別等值）
        AjSharePageReqVO reqVO = new AjSharePageReqVO();
        reqVO.setCode("code1");
        PageResult<AjShareDO> page = shareService.getSharePage(reqVO); // 分享編碼等值
        assertEquals(1, page.getTotal());
        reqVO.setCode("code"); // 不是模糊
        assertEquals(0, shareService.getSharePage(reqVO).getTotal());

        reqVO = new AjSharePageReqVO();
        reqVO.setReportCode("sales"); // 報表編碼模糊
        assertEquals(2, shareService.getSharePage(reqVO).getTotal());
        reqVO = new AjSharePageReqVO();
        reqVO.setReportName("名稱-oth"); // 報表名稱模糊
        assertEquals(1, shareService.getSharePage(reqVO).getTotal());
        reqVO = new AjSharePageReqVO();
        reqVO.setValidDays(30); // 有效期型別等值
        assertEquals(1, shareService.getSharePage(reqVO).getTotal());
        assertEquals("code3", shareService.getSharePage(reqVO).getList().get(0).getCode());
    }

    @Test
    public void testGetSharePage_orderByCreateTime() {
        // mock 資料：報表，以及四條分享並設定不同的建立時間（後兩條相同）
        insertReport(reportMapper, "scr", SCREEN);
        LocalDateTime now = LocalDateTime.now().withNano(0);
        AjShareDO oldest = insertShare(shareMapper, "code1", "scr", null, now.plusDays(1), "seed");
        AjShareDO middle = insertShare(shareMapper, "code2", "scr", null, now.plusDays(1), "seed");
        AjShareDO sameA = insertShare(shareMapper, "code3", "scr", null, now.plusDays(1), "seed");
        AjShareDO sameB = insertShare(shareMapper, "code4", "scr", null, now.plusDays(1), "seed");
        setCreateTime(oldest.getId(), now.minusDays(3));
        setCreateTime(middle.getId(), now.minusDays(2));
        setCreateTime(sameA.getId(), now.minusDays(1));
        setCreateTime(sameB.getId(), now.minusDays(1));
        // 呼叫，並斷言：列表按建立時間倒序，相同時按編號倒序
        List<String> expected = Arrays.asList("code4", "code3", "code2", "code1"); // 建立時間倒序，相同時編號倒序
        assertEquals(expected, getSharePageCodes());

        // 延期（更新時間變化）不會把分享頂到前面
        AjShareDelayReqVO reqVO = new AjShareDelayReqVO();
        reqVO.setId(oldest.getId());
        reqVO.setValidDays(1);
        shareService.delayShare(reqVO);
        assertEquals(expected, getSharePageCodes());
    }

    @Test
    public void testDelayShare_extendsAndKeepsSeed() {
        // mock 資料：報表和一條分享，原過期時間為 2 天后，有效天數 7
        insertReport(reportMapper, "scr", SCREEN);
        LocalDateTime oldTime = LocalDateTime.now().plusDays(2).withNano(0);
        AjShareDO share = insertShare(shareMapper, "code1", "scr", "abcd", oldTime, "old-seed");
        // 準備引數：延期 1 天
        AjShareDelayReqVO reqVO = new AjShareDelayReqVO();
        reqVO.setId(share.getId());
        reqVO.setValidDays(1);

        // 呼叫
        shareService.delayShare(reqVO);

        // 斷言：在原過期時間上順延，權杖種子、分享碼等不變
        AjShareDO updated = shareMapper.selectById(share.getId());
        assertEquals(oldTime.plusDays(1), updated.getExpireTime()); // 在原過期時間上順延
        assertEquals(7, updated.getValidDays()); // 同源只改過期時間，建立時選的有效天數不變
        assertEquals("old-seed", updated.getTokenSeed()); // 權杖種子不變，已簽發的訪問權杖繼續可用
        assertEquals("abcd", updated.getPassword()); // 分享碼不變
        assertEquals(SCREEN, updated.getReportType()); // 報表型別不變
        assertEquals("code1", updated.getCode());

        // 延期為 0：永久，有效天數同步為 0，列表不會顯示成 N 天
        reqVO.setValidDays(0);
        shareService.delayShare(reqVO);
        updated = shareMapper.selectById(share.getId());
        assertEquals(LocalDateTime.of(2099, 1, 1, 0, 0, 0), updated.getExpireTime());
        assertEquals(0, updated.getValidDays());
        assertEquals("old-seed", updated.getTokenSeed());
    }

    @Test
    public void testDelayShare_permanentStaysPermanent() {
        // 已經永久的分享再延期 N 天仍是 2099-01-01，不順延成 2099 年之後（源會順延）
        // mock 資料：報表和永久有效（2099-01-01）的分享
        insertReport(reportMapper, "scr", SCREEN);
        LocalDateTime permanent = LocalDateTime.of(2099, 1, 1, 0, 0, 0);
        AjShareDO share = insertShare(shareMapper, "code1", "scr", null, permanent, "seed");
        shareMapper.updateById(new AjShareDO().setId(share.getId()).setValidDays(0));
        // 準備引數：延期 30 天
        AjShareDelayReqVO reqVO = new AjShareDelayReqVO();
        reqVO.setId(share.getId());
        reqVO.setValidDays(30);

        // 呼叫
        shareService.delayShare(reqVO);

        // 斷言：過期時間仍為 2099-01-01，有效天數仍為 0，權杖種子不變
        AjShareDO updated = shareMapper.selectById(share.getId());
        assertEquals(permanent, updated.getExpireTime());
        assertEquals(0, updated.getValidDays());
        assertEquals("seed", updated.getTokenSeed());
    }

    @Test
    public void testDelayShare_expiredShareExtendsFromOldTime() {
        // 照源：在原過期時間上順延，已過期的分享順延後也可能仍然過期
        // mock 資料：報表和已過期 10 天的分享
        insertReport(reportMapper, "scr", SCREEN);
        LocalDateTime oldTime = LocalDateTime.now().minusDays(10).withNano(0);
        AjShareDO share = insertShare(shareMapper, "code1", "scr", null, oldTime, "seed");
        // 準備引數：延期 1 天
        AjShareDelayReqVO reqVO = new AjShareDelayReqVO();
        reqVO.setId(share.getId());
        reqVO.setValidDays(1);

        // 呼叫
        shareService.delayShare(reqVO);

        // 斷言：在原過期時間上順延，有效天數不變
        AjShareDO updated = shareMapper.selectById(share.getId());
        assertEquals(oldTime.plusDays(1), updated.getExpireTime());
        assertEquals(7, updated.getValidDays());
    }

    @Test
    public void testDelayShare_invalid() {
        // 準備引數：不存在的分享編號
        AjShareDelayReqVO reqVO = new AjShareDelayReqVO();
        reqVO.setId(9999L);
        reqVO.setValidDays(7);
        // 呼叫，並斷言異常：分享不存在
        assertServiceException(() -> shareService.delayShare(reqVO), AJ_SHARE_NOT_EXISTS);
        // mock 資料：報表和一條分享
        insertReport(reportMapper, "scr", SCREEN);
        AjShareDO share = insertShare(shareMapper, "code1", "scr", null, LocalDateTime.now().plusDays(1), "seed");
        // 準備引數：有效天數為負數、超出上限，由請求 VO 驗證
        reqVO.setId(share.getId());
        reqVO.setValidDays(-5);
        assertFalse(Validation.buildDefaultValidatorFactory().getValidator().validate(reqVO).isEmpty()); // 有效天數由 VO 驗證
        reqVO.setValidDays(3651);
        assertFalse(Validation.buildDefaultValidatorFactory().getValidator().validate(reqVO).isEmpty());
        // 已刪除（撤銷）的分享不能延期，不會被“復活”
        shareService.deleteShare(share.getId());
        reqVO.setValidDays(7);
        assertServiceException(() -> shareService.delayShare(reqVO), AJ_SHARE_NOT_EXISTS);
        // 呼叫，並斷言異常：編號為空同樣視為不存在
        reqVO.setId(null);
        assertServiceException(() -> shareService.delayShare(reqVO), AJ_SHARE_NOT_EXISTS);
    }

    @Test
    public void testDelayShare_concurrent_allApplied() throws Exception {
        // 併發延期：鎖定分享行後依次在上一次的結果上順延，不會丟失，也不會因版本號衝突報錯
        // mock 資料：報表和一條分享
        insertReport(reportMapper, "scr", SCREEN);
        LocalDateTime oldTime = LocalDateTime.now().plusDays(1).withNano(0);
        AjShareDO share = insertShare(shareMapper, "code1", "scr", null, oldTime, "seed");
        // 呼叫：4 個執行緒同時各延期 1 天
        int threads = 4;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    AjShareDelayReqVO reqVO = new AjShareDelayReqVO();
                    reqVO.setId(share.getId());
                    reqVO.setValidDays(1);
                    shareService.delayShare(reqVO);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        // 斷言：四次延期全部生效
        assertEquals(oldTime.plusDays(threads), shareMapper.selectById(share.getId()).getExpireTime());
    }

    @Test
    public void testDelayShare_reportNotExists_shareNotExists() {
        // mock 資料：分享對應的報表不存在（從沒有過）
        AjShareDO orphan = insertShare(shareMapper, "orphan", "ghost", null, LocalDateTime.now().plusDays(1).withNano(0), "seed");
        // mock 資料：報表被直接邏輯刪除，分享記錄還在（沒有走報表 Service 的連帶撤銷）
        AjReportDO raw = insertReport(reportMapper, "raw", SCREEN);
        AjShareDO rawShare = insertShare(shareMapper, "rawshare", "raw", null, LocalDateTime.now().plusDays(1).withNano(0), "seed");
        reportMapper.deleteById(raw.getId());
        // mock 資料：透過報表 Service 刪除：分享一併撤銷
        AjReportDO viaService = insertReport(reportMapper, "svc", SCREEN);
        AjShareDO svcShare = insertShare(shareMapper, "svcshare", "svc", null, LocalDateTime.now().plusDays(1).withNano(0), "seed");
        reportService.deleteReport(viaService.getId(), ALL_TYPES);

        // 呼叫，並斷言異常：報表不存在、已刪除，統一按「分享不存在」處理；不改分享的過期時間
        for (AjShareDO share : Arrays.asList(orphan, rawShare, svcShare)) {
            AjShareDelayReqVO reqVO = new AjShareDelayReqVO();
            reqVO.setId(share.getId());
            reqVO.setValidDays(7);
            assertServiceException(() -> shareService.delayShare(reqVO), AJ_SHARE_NOT_EXISTS);
        }
        assertEquals(orphan.getExpireTime().withNano(0), shareMapper.selectById(orphan.getId()).getExpireTime().withNano(0));
        assertEquals(rawShare.getExpireTime().withNano(0), shareMapper.selectById(rawShare.getId()).getExpireTime().withNano(0));
    }

    @Test
    public void testDelayShare_notInViewScope_denied() {
        // mock 資料：只指定使用者 100 可見的報表（建立人 100）及其分享；使用者 2 登入
        insertScopedReport("scoped", SCREEN, "100", Collections.singletonList(100L));
        LocalDateTime oldTime = LocalDateTime.now().plusDays(2).withNano(0);
        AjShareDO share = insertShare(shareMapper, "code1", "scoped", null, oldTime, "seed");
        AjShareDelayReqVO reqVO = new AjShareDelayReqVO();
        reqVO.setId(share.getId());
        reqVO.setValidDays(1);
        loginAs(2L);

        // 呼叫，並斷言異常：不在可見範圍內，不能延期；過期時間沒變
        assertServiceException(() -> shareService.delayShare(reqVO), AJ_REPORT_NO_ACCESS);
        assertEquals(oldTime, shareMapper.selectById(share.getId()).getExpireTime());

        // 建立人可以延期
        loginAs(100L);
        shareService.delayShare(reqVO);
        assertEquals(oldTime.plusDays(1), shareMapper.selectById(share.getId()).getExpireTime());
        // 指定的使用者可以延期
        insertScopedReport("scoped2", SCREEN, "100", Arrays.asList(100L, 2L));
        AjShareDO share2 = insertShare(shareMapper, "code2", "scoped2", null, oldTime, "seed");
        reqVO.setId(share2.getId());
        loginAs(2L);
        shareService.delayShare(reqVO);
        assertEquals(oldTime.plusDays(1), shareMapper.selectById(share2.getId()).getExpireTime());
    }

    @Test
    public void testDeleteShareListByReportCode() {
        // mock 資料：報表 a 有兩條分享，報表 b 有一條；a 下另有一條已撤銷的分享
        insertShare(shareMapper, "a1", "a", null, LocalDateTime.now().plusDays(1), "seed1");
        insertShare(shareMapper, "a2", "a", "abcd", LocalDateTime.now().plusDays(1), "seed2");
        AjShareDO revoked = insertShare(shareMapper, "a3", "a", null, LocalDateTime.now().plusDays(1), "seed3");
        shareMapper.deleteById(revoked.getId());
        insertShare(shareMapper, "b1", "b", null, LocalDateTime.now().plusDays(1), "seed4");

        // 呼叫
        shareService.deleteShareListByReportCode("a");

        // 斷言：a 的分享全部邏輯刪除（行仍在，權杖種子不變），b 的不受影響
        assertNull(shareMapper.selectByCode("a1"));
        assertNull(shareMapper.selectByCode("a2"));
        assertEquals(3, countShareRowsByReport("a", true));
        assertEquals(0, countShareRowsByReport("a", false));
        assertNotNull(shareMapper.selectByCode("b1"));
        assertEquals(1, countShareRowsByReport("b", false));
        // 呼叫：沒有分享的編碼、不存在的編碼、重複撤銷都不報錯
        shareService.deleteShareListByReportCode("none");
        shareService.deleteShareListByReportCode("a");
        assertEquals(3, countShareRowsByReport("a", true));
    }

    @Test
    public void testDeleteShare() {
        // mock 資料
        AjShareDO share = insertShare(shareMapper, "code1", "scr", null, LocalDateTime.now().plusDays(1), "seed");

        // 呼叫
        shareService.deleteShare(share.getId());

        // 斷言
        // 邏輯刪除：查不到，但行仍在
        assertNull(shareMapper.selectById(share.getId()));
        assertNull(shareMapper.selectByCode("code1"));
        assertEquals(1, countShareRows("code1", true));
        // 呼叫，並斷言異常：重複刪除、空編號均報分享不存在
        assertServiceException(() -> shareService.deleteShare(share.getId()), AJ_SHARE_NOT_EXISTS);
        assertServiceException(() -> shareService.deleteShare(null), AJ_SHARE_NOT_EXISTS);
    }

    @Test
    public void testDeleteShareList() {
        // mock 資料：三條分享，code3 保留
        AjShareDO s1 = insertShare(shareMapper, "code1", "scr", null, LocalDateTime.now().plusDays(1), "seed");
        AjShareDO s2 = insertShare(shareMapper, "code2", "scr", null, LocalDateTime.now().plusDays(1), "seed");
        AjShareDO keep = insertShare(shareMapper, "code3", "scr", null, LocalDateTime.now().plusDays(1), "seed");

        // 呼叫：批次刪除前兩條；SpringUtil 是程序內共享的靜態入口，會取到別的測試上下文的 Bean，所以按型別取自身代理時固定返回本上下文的
        try (MockedStatic<SpringUtil> springUtil = mockStatic(SpringUtil.class)) {
            springUtil.when(() -> SpringUtil.getBean(AjShareService.class)).thenReturn(shareService);
            shareService.deleteShareList(Arrays.asList(s1.getId(), s2.getId()));
        }

        // 斷言：前兩條被刪除，保留的不受影響
        assertNull(shareMapper.selectById(s1.getId()));
        assertNull(shareMapper.selectById(s2.getId()));
        assertNotNull(shareMapper.selectById(keep.getId()));
    }

    private void setCreateTime(Long id, LocalDateTime createTime) {
        new JdbcTemplate(dataSource).update("update \"report_aj_share\" set \"create_time\" = ? where \"id\" = ?",
                createTime, id);
    }

    private List<String> getSharePageCodes() {
        List<String> codes = new ArrayList<>();
        for (AjShareDO share : shareService.getSharePage(new AjSharePageReqVO()).getList()) {
            codes.add(share.getCode());
        }
        return codes;
    }

    /**
     * 授予大屏、文件、列印三個功能域的分享許可權
     */
    private void grantAllSharePermissions() {
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_SHARE)).thenReturn(true);
        when(securityFrameworkService.hasPermission(AJ_PRINT_SHARE)).thenReturn(true);
    }

    /**
     * 按報表編碼統計分享行數，繞過邏輯刪除過濾
     */
    private int countShareRowsByReport(String reportCode, boolean deleted) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_share\""
                + " where \"report_code\" = ? and \"deleted\" = ?", Integer.class, reportCode, deleted);
    }

    /**
     * 插入可見範圍為「指定使用者」的報表：creator 是建立人的使用者編號字串
     */
    private AjReportDO insertScopedReport(String code, String type, String creator, List<Long> viewUserIds) {
        AjReportDO report = new AjReportDO().setName("名稱-" + code).setCode(code).setType(type)
                .setGroupName("分組").setDescription("描述").setAuthor("作者").setDownloadCount(0L)
                .setViewScope(AjReportViewScopeEnum.ASSIGN.getScope()).setViewUserIds(viewUserIds)
                .setViewRoleIds(Collections.<Long>emptyList());
        report.setStatus(CommonStatusEnum.ENABLE.getStatus());
        report.setCreator(creator);
        reportMapper.insert(report);
        return report;
    }

    private static final String SCREEN = "screen";
    private static final String EXCEL = "excel";
    private static final String WORD = "word";
    private static final String PDF = "pdf";
    private static final String PRINT = "print";
    private static final List<String> ALL_TYPES = Arrays.asList(SCREEN, EXCEL, WORD, PDF, PRINT);

    private static AjReportDO insertReport(AjReportMapper mapper, String code, String type) {
        AjReportDO report = new AjReportDO().setName("名稱-" + code).setCode(code).setType(type)
                .setGroupName("分組").setDescription("描述").setAuthor("作者").setDownloadCount(0L);
        report.setStatus(CommonStatusEnum.ENABLE.getStatus());
        mapper.insert(report);
        return report;
    }

    private static AjShareDO insertShare(AjShareMapper mapper, String shareCode, String reportCode, String password,
                                         LocalDateTime validTime, String seed) {
        AjShareDO share = new AjShareDO().setCode(shareCode).setValidDays(7).setExpireTime(validTime)
                .setTokenSeed(seed).setUrl("/report/aj/share-link/" + shareCode).setPassword(password)
                .setReportCode(reportCode).setReportType(SCREEN).setReportName("名稱-" + reportCode);
        mapper.insert(share);
        return share;
    }

}
