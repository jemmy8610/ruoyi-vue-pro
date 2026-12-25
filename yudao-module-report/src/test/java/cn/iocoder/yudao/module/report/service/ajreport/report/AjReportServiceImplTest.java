package cn.iocoder.yudao.module.report.service.ajreport.report;

import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportViewScopeEnum;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportPageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.share.AjShareDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.report.AjReportMapper;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.share.AjShareMapper;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareAccessServiceImplTest;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareService;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareServiceImpl;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.permission.RoleApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import jakarta.annotation.Resource;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum.DOCUMENT_TYPES;
import static cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum.PRINT_TYPES;
import static cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum.SCREEN_TYPES;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * {@link AjReportServiceImpl} 的單元測試類
 *
 * 報表、列印範本的基本資訊與設計內容在同一行：複製、刪除只動這一行；刪除報表在同一事務裡撤銷它的分享。
 * 可見範圍的規則見 {@link AjReportAccessScopeTest}，列表與後設資料不讀設計內容、跨租戶、資料集登記的往返見 {@link TenantPageTest}
 *
 * @author 芋道原始碼
 */
@Import({AjReportServiceImpl.class, AjShareServiceImpl.class})
public class AjReportServiceImplTest extends BaseDbUnitTest {

    @Resource
    private AjReportServiceImpl reportService;
    @Resource
    private AjReportMapper reportMapper;
    @Resource
    private AjShareMapper shareMapper;
    @Resource
    private DataSource dataSource;

    // 本類只關心報表自己；系統模組的介面、許可權判斷都是 Mock（後台預設無設計許可權，需要時顯式 mock）
    @MockitoBean
    private SecurityFrameworkService securityFrameworkService;
    @MockitoBean
    private AdminUserApi adminUserApi;
    @MockitoBean
    private RoleApi roleApi;
    @MockitoBean
    private PermissionApi permissionApi;

    /**
     * Spring 代理背後的實現物件：替換 Mapper、分享 Service 來製造併發、失敗的場景，用例結束後還原
     */
    private AjReportServiceImpl target;
    private Object originalMapper;
    private Object originalShareService;

    @BeforeEach
    public void setUp() {
        target = AopTestUtils.getUltimateTargetObject(reportService);
        originalMapper = ReflectionTestUtils.getField(target, "reportMapper");
        originalShareService = ReflectionTestUtils.getField(target, "shareService");
    }

    @AfterEach
    public void tearDown() {
        ReflectionTestUtils.setField(target, "reportMapper", originalMapper);
        ReflectionTestUtils.setField(target, "shareService", originalShareService);
        SecurityContextHolder.clearContext();
    }

    private static AjReportSaveReqVO newSaveReq(String code, String type) {
        AjReportSaveReqVO reqVO = new AjReportSaveReqVO();
        reqVO.setName("銷售大屏");
        reqVO.setCode(code);
        reqVO.setType(type);
        reqVO.setGroupName("銷售");
        reqVO.setDescription("desc");
        reqVO.setAuthor("張三");
        reqVO.setPicUrl("http://file/a.png");
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        return reqVO;
    }

    private static AjReportCopyReqVO newCopyReq(Long id, String code) {
        AjReportCopyReqVO reqVO = new AjReportCopyReqVO();
        reqVO.setId(id);
        reqVO.setName("副本-" + code);
        reqVO.setCode(code);
        return reqVO;
    }

    private static AjReportSaveReqVO newUpdateReq(Long id, String code, String type, Integer version) {
        AjReportSaveReqVO reqVO = newSaveReq(code, type);
        reqVO.setId(id);
        reqVO.setVersion(version);
        return reqVO;
    }

    private void loginAs(Long userId) {
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setTenantId(1L), new MockHttpServletRequest());
    }

    /**
     * 按編碼統計報表行數，繞過邏輯刪除過濾
     */
    private int countRows(String reportCode, boolean deleted) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_report\""
                + " where \"code\" = ? and \"deleted\" = ?", Integer.class, reportCode, deleted);
    }

    /**
     * 按報表編碼統計分享行數，繞過邏輯刪除過濾
     */
    private int countShareRows(String reportCode, boolean deleted) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_share\""
                + " where \"report_code\" = ? and \"deleted\" = ?", Integer.class, reportCode, deleted);
    }

    /**
     * 帶完整內容讀一行（後設資料查詢不讀 content）
     */
    private AjReportDO selectFull(Long id) {
        return reportMapper.selectWithContentById(id, ALL_TYPES);
    }

    /**
     * 把 Service 裡的 Mapper 換成代理：handler 裡用 {@link #invokeReal} 轉調真實 Mapper
     */
    private void replaceMapper(InvocationHandler handler) {
        ReflectionTestUtils.setField(target, "reportMapper",
                Proxy.newProxyInstance(AjReportMapper.class.getClassLoader(), new Class[]{AjReportMapper.class}, handler));
    }

    private Object invokeReal(Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(reportMapper, args);
        } catch (InvocationTargetException ex) {
            throw ex.getTargetException();
        }
    }

    // ========== 新增 ==========

    @Test
    public void testCreateReport_success() {
        // 呼叫
        Long id = reportService.createReport(newSaveReq("sales", SCREEN), SCREEN_TYPES);

        // 斷言：欄位正確落庫；剛建立沒有設計內容，版本 0，下載次數 0，可見範圍預設全部
        AjReportDO report = selectFull(id);
        assertEquals("sales", report.getCode());
        assertEquals("銷售大屏", report.getName());
        assertEquals(SCREEN, report.getType());
        assertEquals("http://file/a.png", report.getPicUrl());
        assertEquals(0, report.getVersion());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), report.getStatus());
        assertFalse(report.getDeleted());
        assertEquals(0L, report.getDownloadCount());
        assertNull(report.getContent());
        assertEquals(AjReportViewScopeEnum.ALL.getScope(), report.getViewScope());
        assertNotNull(report.getCreateTime());
    }

    @Test
    public void testCreateReport_keepDisabledStatus() {
        // 準備引數：狀態為關閉
        AjReportSaveReqVO reqVO = newSaveReq("sales", SCREEN);
        reqVO.setStatus(CommonStatusEnum.DISABLE.getStatus());

        // 呼叫
        Long id = reportService.createReport(reqVO, SCREEN_TYPES);

        // 斷言：保持請求中的關閉狀態
        assertEquals(CommonStatusEnum.DISABLE.getStatus(), reportMapper.selectMetaById(id, ALL_TYPES).getStatus());
    }

    @Test
    public void testCreateReport_typeNotSupported() {
        // 呼叫，並斷言異常：型別不在本功能域的型別裡（文件域不能建大屏、列印，列印域不能建 Excel）
        assertServiceException(() -> reportService.createReport(newSaveReq("a", SCREEN), DOCUMENT_TYPES),
                AJ_REPORT_TYPE_NOT_SUPPORTED, SCREEN);
        assertServiceException(() -> reportService.createReport(newSaveReq("a", PRINT), DOCUMENT_TYPES),
                AJ_REPORT_TYPE_NOT_SUPPORTED, PRINT);
        assertServiceException(() -> reportService.createReport(newSaveReq("a", EXCEL), PRINT_TYPES),
                AJ_REPORT_TYPE_NOT_SUPPORTED, EXCEL);
        assertEquals(0, countRows("a", false));
        // 各自的功能域內可以建立
        assertNotNull(reportService.createReport(newSaveReq("a", WORD), DOCUMENT_TYPES));
        assertNotNull(reportService.createReport(newSaveReq("p", PRINT), PRINT_TYPES));
    }

    @Test
    public void testCreateReport_codeDuplicate() {
        // mock 資料：透過 Service 建立報表 sales
        reportService.createReport(newSaveReq("sales", SCREEN), ALL_TYPES);
        // 呼叫，並斷言異常：編碼重複（型別不同、列印範本與報表共用編碼空間，也算重複）
        assertServiceException(() -> reportService.createReport(newSaveReq("sales", EXCEL), ALL_TYPES), AJ_REPORT_CODE_DUPLICATE);
        assertServiceException(() -> reportService.createReport(newSaveReq("sales", PRINT), PRINT_TYPES), AJ_REPORT_CODE_DUPLICATE);
        // 關閉的報表同樣佔用編碼
        AjReportSaveReqVO disabled = newSaveReq("off", SCREEN);
        disabled.setStatus(CommonStatusEnum.DISABLE.getStatus());
        reportService.createReport(disabled, ALL_TYPES);
        assertServiceException(() -> reportService.createReport(newSaveReq("off", SCREEN), ALL_TYPES), AJ_REPORT_CODE_DUPLICATE);
        // 斷言：兩個編碼各只有一條未刪除記錄
        assertEquals(1, countRows("sales", false));
        assertEquals(1, countRows("off", false));
    }

    @Test
    public void testCreateReport_twoSessionsSequentially_secondGetsCodeDuplicate() throws Exception {
        // 兩個會話（兩個執行緒、兩條資料庫連線）先後以同一個編碼建立：第一個成功，第二個查重命中
        ExecutorService session1 = Executors.newSingleThreadExecutor();
        ExecutorService session2 = Executors.newSingleThreadExecutor();
        try {
            // 呼叫：會話 1 建立
            Long id = session1.submit(() -> reportService.createReport(newSaveReq("race", SCREEN), ALL_TYPES))
                    .get(10, TimeUnit.SECONDS);
            assertNotNull(id);
            // 呼叫，並斷言異常：會話 2 再建立同編碼
            ExecutionException ex = assertThrows(ExecutionException.class, () -> session2.submit(
                    () -> reportService.createReport(newSaveReq("race", SCREEN), ALL_TYPES)).get(10, TimeUnit.SECONDS));
            assertEquals(AJ_REPORT_CODE_DUPLICATE.getCode(), ((ServiceException) ex.getCause()).getCode());
        } finally {
            session1.shutdownNow();
            session2.shutdownNow();
        }
        // 斷言：只有一條未刪除記錄
        assertEquals(1, countRows("race", false));
    }

    @Test
    public void testCreateReport_uniqueIndexBackstop_duplicateKeyThrown() {
        // mock 資料：已有報表 sales
        reportService.createReport(newSaveReq("sales", SCREEN), ALL_TYPES);
        // mock 方法：併發時先查還沒有、插入時已被別人佔用：讓查重讀不到，由唯一索引攔下
        replaceMapper((proxy, method, args) -> {
            if ("selectMetaByCode".equals(method.getName()) && args.length == 1) {
                return null;
            }
            return invokeReal(method, args);
        });

        // 呼叫，並斷言異常：與其它模組一樣不轉換，唯一索引的異常原樣丟擲，不會插入第二行
        assertThrows(DuplicateKeyException.class, () -> reportService.createReport(newSaveReq("sales", SCREEN), ALL_TYPES));
        assertEquals(1, countRows("sales", false));
    }

    @Test
    public void testCreateReport_idAndVersionFromRequestIgnored() {
        // 準備引數：請求裡帶著編號、版本號
        AjReportSaveReqVO reqVO = newSaveReq("sales", SCREEN);
        reqVO.setId(99999L);
        reqVO.setVersion(5);

        // 呼叫
        Long id = reportService.createReport(reqVO, SCREEN_TYPES);

        // 斷言：編號由新增生成，版本號取庫列預設值 0
        assertNotEquals(99999L, id);
        assertEquals(0, selectFull(id).getVersion());
    }

    @Test
    public void testSaveReqVO_validation() {
        // 呼叫，並斷言：按請求 VO 的欄位約束驗證（編碼長度、狀態與型別取值）
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        assertTrue(validator.validate(newSaveReq(StrUtil.repeat('a', 50), SCREEN)).isEmpty());
        assertFalse(validator.validate(newSaveReq(StrUtil.repeat('a', 51), SCREEN)).isEmpty());
        assertFalse(validator.validate(newSaveReq("", SCREEN)).isEmpty());
        // 狀態只能是 CommonStatusEnum 的取值
        AjReportSaveReqVO badStatus = newSaveReq("a", SCREEN);
        badStatus.setStatus(9);
        assertFalse(validator.validate(badStatus).isEmpty());
        badStatus.setStatus(CommonStatusEnum.DISABLE.getStatus());
        assertTrue(validator.validate(badStatus).isEmpty());
        // 狀態必填：前端表單預設開啟，新增、修改都帶上
        badStatus.setStatus(null);
        assertFalse(validator.validate(badStatus).isEmpty());
        // 型別只能是 AjReportTypeEnum 的取值（含列印範本）
        assertFalse(validator.validate(newSaveReq("a", "report_unknown")).isEmpty());
        assertTrue(validator.validate(newSaveReq("a", "excel")).isEmpty());
        assertTrue(validator.validate(newSaveReq("a", WORD)).isEmpty());
        assertTrue(validator.validate(newSaveReq("a", PRINT)).isEmpty());
        // 可見範圍只能是 0 或 1
        AjReportSaveReqVO badScope = newSaveReq("a", SCREEN);
        badScope.setViewScope(2);
        assertFalse(validator.validate(badScope).isEmpty());
        AjReportCopyReqVO copyReqVO = new AjReportCopyReqVO();
        copyReqVO.setId(1L);
        copyReqVO.setName("n");
        copyReqVO.setCode(StrUtil.repeat('a', 51));
        assertFalse(validator.validate(copyReqVO).isEmpty());
    }

    // ========== 修改 ==========

    @Test
    public void testUpdateReport_success() {
        // mock 資料：插入報表和設計內容，版本為資料庫預設值 0
        AjReportDO source = fixSourceAudit(newReport("sales", SCREEN).setContent("{\"dashboard\":{}}")
                .setSetCodes(Arrays.asList("a", "b")).setDownloadCount(3L));
        reportMapper.insert(source);
        Long id = source.getId();
        // 準備引數：修改名稱、狀態，清空描述（前端清空時傳空串），作者不傳
        AjReportSaveReqVO reqVO = newUpdateReq(id, "sales", SCREEN, 0);
        reqVO.setName("新名稱");
        reqVO.setDescription("");
        reqVO.setAuthor(null);
        reqVO.setStatus(CommonStatusEnum.DISABLE.getStatus());

        // 呼叫
        reportService.updateReport(reqVO, SCREEN_TYPES);

        // 斷言：欄位已更新，版本加 1；傳空串的清空，沒傳（null）的不更新；設計內容、資料集登記不被基本資訊的修改動到
        AjReportDO report = selectFull(id);
        assertEquals("新名稱", report.getName());
        assertEquals("", report.getDescription());
        assertEquals("作者", report.getAuthor());
        assertEquals(CommonStatusEnum.DISABLE.getStatus(), report.getStatus());
        assertEquals(1, report.getVersion());
        assertEquals("sales", report.getCode());
        assertEquals("{\"dashboard\":{}}", report.getContent());
        assertEquals(Arrays.asList("a", "b"), report.getSetCodes());
        // 斷言：編碼、型別、下載次數、建立人、建立時間不被請求帶過來的值改動
        assertEquals(SCREEN, report.getType());
        assertEquals(3L, report.getDownloadCount());
        assertEquals(SOURCE_USER, report.getCreator());
        assertEquals(SOURCE_TIME, report.getCreateTime());
    }

    @Test
    public void testUpdateReport_versionConflict() {
        // mock 資料
        Long id = reportService.createReport(newSaveReq("sales", SCREEN), ALL_TYPES);
        // 準備引數
        AjReportSaveReqVO reqVO = newUpdateReq(id, "sales", SCREEN, 0);
        // 呼叫：先成功修改一次
        reportService.updateReport(reqVO, ALL_TYPES); // 版本變為 1

        // 仍帶著舊版本號再改，樂觀鎖衝突，且不會改動資料
        reqVO.setName("後提交");
        assertServiceException(() -> reportService.updateReport(reqVO, ALL_TYPES), AJ_DATA_VERSION_CONFLICT);
        AjReportDO report = reportMapper.selectMetaById(id, ALL_TYPES);
        assertEquals(1, report.getVersion());
        assertEquals("銷售大屏", report.getName());
    }

    @Test
    public void testUpdateReport_versionConflictVsDeleted_distinguished() {
        // 條件更新影響 0 行時，重讀一次區分原因：行還在是版本衝突，行沒了是報表不存在
        // 場景一：驗證之後、更新之前，別人儲存了設計（版本變成 1）：重讀讀得到，版本衝突
        Long id1 = reportService.createReport(newSaveReq("conflict", SCREEN), ALL_TYPES);
        replaceMapper((proxy, method, args) -> {
            if ("updateByIdAndVersion".equals(method.getName())) {
                reportMapper.updateByIdAndVersion(new AjReportDO().setName("別人改的"), id1, ALL_TYPES, 0);
            }
            return invokeReal(method, args);
        });
        assertServiceException(() -> reportService.updateReport(newUpdateReq(id1, "conflict", SCREEN, 0), ALL_TYPES),
                AJ_DATA_VERSION_CONFLICT);
        assertEquals("別人改的", reportMapper.selectMetaById(id1, ALL_TYPES).getName());

        // 場景二：驗證之後、更新之前，別人刪除了報表：重讀讀不到，按不存在處理，不是版本衝突
        Long id2 = reportService.createReport(newSaveReq("gone", SCREEN), ALL_TYPES);
        replaceMapper((proxy, method, args) -> {
            if ("updateByIdAndVersion".equals(method.getName())) {
                reportMapper.deleteByIdAndTypes(id2, ALL_TYPES);
            }
            return invokeReal(method, args);
        });
        assertServiceException(() -> reportService.updateReport(newUpdateReq(id2, "gone", SCREEN, 0), ALL_TYPES),
                AJ_REPORT_NOT_EXISTS);
    }

    @Test
    public void testUpdateReport_versionRequired() {
        // mock 資料
        Long id = reportService.createReport(newSaveReq("sales", SCREEN), ALL_TYPES);
        // 準備引數：版本號為空
        AjReportSaveReqVO reqVO = newUpdateReq(id, "sales", SCREEN, null);
        // 呼叫，並斷言異常
        assertServiceException(() -> reportService.updateReport(reqVO, ALL_TYPES), AJ_REPORT_VERSION_REQUIRED);
    }

    @Test
    public void testUpdateReport_codeAndTypeImmutable() {
        // mock 資料
        Long id = reportService.createReport(newSaveReq("sales", SCREEN), ALL_TYPES);
        // 呼叫，並斷言異常：修改編碼、修改型別均不允許
        assertServiceException(() -> reportService.updateReport(newUpdateReq(id, "sales2", SCREEN, 0), ALL_TYPES),
                AJ_REPORT_IMMUTABLE);
        assertServiceException(() -> reportService.updateReport(newUpdateReq(id, "sales", EXCEL, 0), ALL_TYPES),
                AJ_REPORT_IMMUTABLE);
        // 斷言：版本未變
        assertEquals(0, reportMapper.selectMetaById(id, ALL_TYPES).getVersion());
    }

    @Test
    public void testUpdateReport_notExists() {
        // 呼叫，並斷言異常：報表不存在、編號為空
        assertServiceException(() -> reportService.updateReport(newUpdateReq(9999L, "sales", SCREEN, 0), ALL_TYPES),
                AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> reportService.updateReport(newUpdateReq(null, "sales", SCREEN, 0), ALL_TYPES),
                AJ_REPORT_NOT_EXISTS);
    }

    @Test
    public void testUpdateReport_wrongTypesNotExists() {
        // mock 資料：大屏報表
        Long id = reportService.createReport(newSaveReq("sales", SCREEN), ALL_TYPES);
        // 呼叫，並斷言異常：從別的功能域（文件域、列印域）操作它，按不存在處理，不改動資料
        assertServiceException(() -> reportService.updateReport(newUpdateReq(id, "sales", SCREEN, 0), DOCUMENT_TYPES),
                AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> reportService.updateReport(newUpdateReq(id, "sales", SCREEN, 0), PRINT_TYPES),
                AJ_REPORT_NOT_EXISTS);
        assertEquals(0, reportMapper.selectMetaById(id, ALL_TYPES).getVersion());
    }

    @Test
    public void testUpdateReport_deletedNotExists() {
        // mock 資料：建立後刪除
        Long id = reportService.createReport(newSaveReq("sales", SCREEN), ALL_TYPES);
        reportService.deleteReport(id, ALL_TYPES);
        // 呼叫，並斷言異常：已刪除的報表按不存在處理，不是版本衝突
        assertServiceException(() -> reportService.updateReport(newUpdateReq(id, "sales", SCREEN, 0), ALL_TYPES),
                AJ_REPORT_NOT_EXISTS);
    }

    // ========== 儲存設計內容 ==========

    @Test
    public void testUpdateReportContent_success() {
        // mock 資料：Excel 報表，版本 0，還沒有內容
        Long id = reportService.createReport(newSaveReq("xls", EXCEL), ALL_TYPES);
        AjReportDO updateObj = new AjReportDO().setContent("{\"sheet\":1}").setSetCodes(Arrays.asList("a,b", "中文"))
                .setSetParam("{\"a,b\":{}}");

        // 呼叫
        Integer newVersion = reportService.updateReportContent(id, EXCEL, 0, updateObj);

        // 斷言：返回新版本號，內容、資料集登記落庫，版本加一，基本資訊不動
        assertEquals(1, newVersion);
        AjReportDO report = selectFull(id);
        assertEquals(1, report.getVersion());
        assertEquals("{\"sheet\":1}", report.getContent());
        assertEquals(Arrays.asList("a,b", "中文"), report.getSetCodes());
        assertEquals("{\"a,b\":{}}", report.getSetParam());
        assertEquals("銷售大屏", report.getName());
        assertEquals("xls", report.getCode());
        // 呼叫：帶返回的版本號繼續儲存
        assertEquals(2, reportService.updateReportContent(id, EXCEL, 1, new AjReportDO().setContent("{\"sheet\":2}")));
        assertEquals("{\"sheet\":2}", selectFull(id).getContent());
        assertEquals(Arrays.asList("a,b", "中文"), selectFull(id).getSetCodes()); // 沒傳的列不動
    }

    @Test
    public void testUpdateReportContent_versionRequiredAndConflict() {
        // mock 資料
        Long id = reportService.createReport(newSaveReq("xls", EXCEL), ALL_TYPES);

        // 呼叫，並斷言異常：版本號為空
        assertServiceException(() -> reportService.updateReportContent(id, EXCEL, null, new AjReportDO().setContent("x")),
                AJ_REPORT_VERSION_REQUIRED);
        // 呼叫，並斷言異常：版本號不一致（過舊、過新）
        assertServiceException(() -> reportService.updateReportContent(id, EXCEL, 5, new AjReportDO().setContent("x")),
                AJ_DATA_VERSION_CONFLICT);
        assertServiceException(() -> reportService.updateReportContent(id, EXCEL, -1, new AjReportDO().setContent("x")),
                AJ_DATA_VERSION_CONFLICT);
        // 斷言：內容和版本都沒動
        AjReportDO report = selectFull(id);
        assertNull(report.getContent());
        assertEquals(0, report.getVersion());

        // 基本資訊的修改與設計內容共用一個版本號：先改了基本資訊，舊版本號再儲存設計就衝突
        reportService.updateReport(newUpdateReq(id, "xls", EXCEL, 0), ALL_TYPES);
        assertServiceException(() -> reportService.updateReportContent(id, EXCEL, 0, new AjReportDO().setContent("x")),
                AJ_DATA_VERSION_CONFLICT);
        assertEquals(2, reportService.updateReportContent(id, EXCEL, 1, new AjReportDO().setContent("x")));
    }

    @Test
    public void testUpdateReportContent_notExistsVsConflict_distinguished() {
        // mock 資料：大屏報表
        Long id = reportService.createReport(newSaveReq("scr", SCREEN), ALL_TYPES);
        // 呼叫，並斷言異常：型別不符、不存在的編號：按不存在處理，不是版本衝突
        assertServiceException(() -> reportService.updateReportContent(id, EXCEL, 0, new AjReportDO().setContent("x")),
                AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> reportService.updateReportContent(9999L, SCREEN, 0, new AjReportDO().setContent("x")),
                AJ_REPORT_NOT_EXISTS);
        // 已刪除：同樣不存在
        reportService.deleteReport(id, ALL_TYPES);
        assertServiceException(() -> reportService.updateReportContent(id, SCREEN, 0, new AjReportDO().setContent("x")),
                AJ_REPORT_NOT_EXISTS);
    }

    @Test
    public void testUpdateReportContent_setCodesTooLong_dbErrorNotSwallowed() {
        // mock 資料
        Long id = reportService.createReport(newSaveReq("xls", EXCEL), ALL_TYPES);
        // 準備引數：序列化成 JSON 後超過 set_codes 列長度（2048）的資料集登記
        List<String> tooLong = new ArrayList<>();
        for (int i = 0; i < 70; i++) {
            tooLong.add(StrUtil.repeat('s', 28) + i); // 每項 30 字元，加引號、逗號約 33，合計超過 2048
        }
        assertTrue(JsonUtils.toJsonString(tooLong).length() > 2048);
        // 呼叫，並斷言異常：應用層不驗證長度，資料庫報錯原樣丟擲，不截斷、不吞掉
        assertThrows(DataIntegrityViolationException.class, () -> reportService.updateReportContent(id, EXCEL, 0,
                new AjReportDO().setContent("{\"sheet\":1}").setSetCodes(tooLong)));
        // 斷言：整次儲存不生效，內容、版本都沒動
        AjReportDO report = selectFull(id);
        assertNull(report.getContent());
        assertEquals(0, report.getVersion());

        // 不超過列長度的可以儲存
        List<String> fit = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            fit.add(StrUtil.repeat('s', 28) + (i < 10 ? "0" + i : String.valueOf(i)));
        }
        assertEquals(1, reportService.updateReportContent(id, EXCEL, 0, new AjReportDO().setSetCodes(fit)));
        assertEquals(fit, selectFull(id).getSetCodes());
    }

    // ========== 刪除 ==========

    @Test
    public void testDeleteReport_singleRow_withShares() {
        // mock 資料：大屏報表 screen1（設計內容在同一行，兩條分享），以及另一個報表 screen2 的資料
        AjReportDO report = insertReport(reportMapper, "screen1", SCREEN, "{\"dashboard\":{},\"widgets\":[]}");
        insertShare(shareMapper, "s1", "screen1", null, LocalDateTime.now().plusDays(1), "seed1");
        insertShare(shareMapper, "s2", "screen1", "abcd", LocalDateTime.now().plusDays(1), "seed2");
        AjReportDO other = insertReport(reportMapper, "screen2", SCREEN, "{\"dashboard\":{}}");
        insertShare(shareMapper, "s3", "screen2", null, LocalDateTime.now().plusDays(1), "seed3");

        // 呼叫
        reportService.deleteReport(report.getId(), SCREEN_TYPES);

        // 斷言：報表（連同設計內容）邏輯刪除：各讀方法都查不到，行仍在
        assertNull(reportMapper.selectById(report.getId()));
        assertNull(reportService.getReport(report.getId(), ALL_TYPES));
        assertNull(reportService.getReportByCode("screen1"));
        assertNull(reportService.getReportWithContent(report.getId(), SCREEN));
        assertEquals(1, countRows("screen1", true));
        assertEquals(0, countRows("screen1", false));
        // 斷言：它的分享同一事務裡撤銷（邏輯刪除），其它報表的分享、內容不受影響
        assertNull(shareMapper.selectByCode("s1"));
        assertNull(shareMapper.selectByCode("s2"));
        assertEquals(2, countShareRows("screen1", true));
        assertEquals(0, countShareRows("screen1", false));
        assertEquals("seed3", shareMapper.selectByCode("s3").getTokenSeed());
        assertEquals("{\"dashboard\":{}}", selectFull(other.getId()).getContent());
        assertEquals(1, countRows("screen2", false));
    }

    @Test
    public void testDeleteReport_documentAndPrint() {
        // mock 資料：Excel、Word 報表和列印範本各一個，帶分享
        AjReportDO excel = insertReport(reportMapper, "excel1", EXCEL, "[1]");
        AjReportDO word = insertReport(reportMapper, "word1", WORD, "{\"id\":\"doc\"}");
        AjReportDO print = insertReport(reportMapper, "print1", PRINT, "{\"paper\":{}}");
        insertShare(shareMapper, "e1", "excel1", null, LocalDateTime.now().plusDays(1), "seed");
        insertShare(shareMapper, "p1", "print1", null, LocalDateTime.now().plusDays(1), "seed");

        // 呼叫：文件域不能刪列印範本，列印域不能刪 Excel（按不存在處理）
        assertServiceException(() -> reportService.deleteReport(print.getId(), DOCUMENT_TYPES), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> reportService.deleteReport(excel.getId(), PRINT_TYPES), AJ_REPORT_NOT_EXISTS);
        assertNotNull(shareMapper.selectByCode("e1")); // 失敗的刪除不撤銷分享
        assertNotNull(shareMapper.selectByCode("p1"));
        // 呼叫：各自的功能域內刪除；列印範本同樣撤銷分享
        reportService.deleteReport(excel.getId(), DOCUMENT_TYPES);
        reportService.deleteReport(word.getId(), DOCUMENT_TYPES);
        reportService.deleteReport(print.getId(), PRINT_TYPES);

        // 斷言
        assertEquals(0, reportMapper.selectCount());
        assertNull(shareMapper.selectByCode("e1"));
        assertNull(shareMapper.selectByCode("p1"));
    }

    @Test
    public void testDeleteReport_recreateWithSameCode_oldShareRevoked() {
        // mock 資料：大屏報表（帶設計內容）和一條分享
        AjReportDO report = insertReport(reportMapper, "same", SCREEN, "{\"dashboard\":{\"title\":\"舊\"}}");
        AjShareDO share = insertShare(shareMapper, "old", "same", null, LocalDateTime.now().plusDays(1), "seed");

        // 呼叫：刪除報表後用同編碼、同型別重建
        reportService.deleteReport(report.getId(), ALL_TYPES);
        Long newId = reportService.createReport(newSaveReq("same", SCREEN), ALL_TYPES);

        // 斷言：新舊報表並存；舊設計內容不會帶到新報表上
        assertNotEquals(report.getId(), newId);
        assertEquals(1, countRows("same", true));
        assertEquals(1, countRows("same", false));
        assertEquals(newId, reportService.getReportByCode("same").getId()); // 按編碼只取到未刪除的新報表
        assertNull(selectFull(newId).getContent());
        // 斷言：刪除報表即撤銷分享，同編碼同型別重建後舊分享仍是刪除狀態，不會“復活”指向新報表
        assertNull(shareMapper.selectById(share.getId()));
        assertNull(shareMapper.selectByCode("old"));
        assertEquals(1, countShareRows("same", true));
        assertEquals(0, countShareRows("same", false));
    }

    @Test
    public void testDeleteReport_recreateTwoRounds_allSucceed() {
        // 刪除後同編碼重建，連續兩輪都成功：已刪除的行不佔編碼，多條已刪除行並存不衝突
        Long id1 = reportService.createReport(newSaveReq("loop", SCREEN), ALL_TYPES);
        insertShare(shareMapper, "l1", "loop", null, LocalDateTime.now().plusDays(1), "seed1");
        reportService.deleteReport(id1, ALL_TYPES);

        Long id2 = reportService.createReport(newSaveReq("loop", SCREEN), ALL_TYPES); // 第一輪重建
        insertShare(shareMapper, "l2", "loop", null, LocalDateTime.now().plusDays(1), "seed2");
        reportService.deleteReport(id2, ALL_TYPES);

        Long id3 = reportService.createReport(newSaveReq("loop", EXCEL), ALL_TYPES); // 第二輪重建（換型別也可以）

        assertEquals(2, countRows("loop", true));
        assertEquals(1, countRows("loop", false));
        assertEquals(id3, reportService.getReportByCode("loop").getId());
        assertEquals(2, countShareRows("loop", true));
        assertEquals(0, countShareRows("loop", false)); // 新報表沒有任何分享
    }

    @Test
    public void testDeleteReport_shareRevokeFails_reportNotDeleted() {
        // mock 資料：報表和一條分享
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN, "{\"dashboard\":{}}");
        insertShare(shareMapper, "s1", "scr", null, LocalDateTime.now().plusDays(1), "seed");
        // mock 方法：撤銷分享時拋異常
        AjShareService failingShareService = mock(AjShareService.class);
        doThrow(new IllegalStateException("撤銷分享失敗")).when(failingShareService).deleteShareListByReportCode(anyString());
        ReflectionTestUtils.setField(target, "shareService", failingShareService);

        // 呼叫，並斷言異常：整體失敗
        assertThrows(IllegalStateException.class, () -> reportService.deleteReport(report.getId(), ALL_TYPES));

        // 斷言：報表沒有被刪除（事務回滾），仍可讀，分享也還在
        assertEquals(0, countRows("scr", true));
        assertEquals(1, countRows("scr", false));
        assertNotNull(reportService.getReport(report.getId(), ALL_TYPES));
        assertNotNull(shareMapper.selectByCode("s1"));
    }

    @Test
    public void testDeleteReport_reportDeleteFails_shareRevokeRolledBack() {
        // mock 資料：報表和一條分享
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN, "{\"dashboard\":{}}");
        insertShare(shareMapper, "s1", "scr", null, LocalDateTime.now().plusDays(1), "seed");
        // mock 方法：分享已撤銷、輪到邏輯刪除報表時失敗
        replaceMapper((proxy, method, args) -> {
            if ("deleteByIdAndTypes".equals(method.getName())) {
                throw new IllegalStateException("刪除報表失敗");
            }
            return invokeReal(method, args);
        });

        // 呼叫，並斷言異常
        assertThrows(IllegalStateException.class, () -> reportService.deleteReport(report.getId(), ALL_TYPES));

        // 斷言：撤銷分享隨事務一起回滾，沒有出現“報表還在、分享已撤銷”的半截狀態
        assertEquals(1, countRows("scr", false));
        assertEquals(0, countShareRows("scr", true));
        assertNotNull(shareMapper.selectByCode("s1"));
    }

    @Test
    public void testDeleteReport_notExists() {
        // 呼叫，並斷言異常：報表不存在、編號為空
        assertServiceException(() -> reportService.deleteReport(9999L, ALL_TYPES), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> reportService.deleteReport(null, ALL_TYPES), AJ_REPORT_NOT_EXISTS);
    }

    @Test
    public void testDeleteReport_twice() {
        // mock 資料
        AjReportDO report = insertReport(reportMapper, "twice", SCREEN);
        // 呼叫
        reportService.deleteReport(report.getId(), ALL_TYPES);
        // 呼叫，並斷言異常：重複刪除按不存在處理
        assertServiceException(() -> reportService.deleteReport(report.getId(), ALL_TYPES), AJ_REPORT_NOT_EXISTS);
    }

    @Test
    public void testDeleteReportList() {
        // mock 資料：大屏、Excel 兩個報表各帶內容和分享，另有一個保留的報表
        AjReportDO r1 = insertReport(reportMapper, "r1", SCREEN, "{\"dashboard\":{}}");
        AjReportDO r2 = insertReport(reportMapper, "r2", EXCEL, "[1]");
        insertShare(shareMapper, "x1", "r1", null, LocalDateTime.now().plusDays(1), "seed");
        insertShare(shareMapper, "x2", "r2", null, LocalDateTime.now().plusDays(1), "seed");
        AjReportDO keep = insertReport(reportMapper, "keep", SCREEN);
        insertShare(shareMapper, "x3", "keep", null, LocalDateTime.now().plusDays(1), "seed");

        // 呼叫：批次刪除前兩個；空列表直接忽略
        try (MockedStatic<SpringUtil> springUtil = mockStatic(SpringUtil.class)) {
            mockSelf(springUtil);
            reportService.deleteReportList(Arrays.asList(r1.getId(), r2.getId()), ALL_TYPES);
            reportService.deleteReportList(Collections.<Long>emptyList(), ALL_TYPES);
            reportService.deleteReportList(null, ALL_TYPES);
        }

        // 斷言：兩個報表邏輯刪除、分享撤銷，保留的報表及其分享不受影響
        assertNull(reportMapper.selectById(r1.getId()));
        assertNull(reportMapper.selectById(r2.getId()));
        assertEquals(1, countRows("r1", true));
        assertEquals(1, countRows("r2", true));
        assertNull(shareMapper.selectByCode("x1"));
        assertNull(shareMapper.selectByCode("x2"));
        assertNotNull(reportMapper.selectById(keep.getId()));
        assertNotNull(shareMapper.selectByCode("x3"));
    }

    @Test
    public void testDeleteReportList_oneFails_allRolledBack() {
        // mock 資料：兩個報表各帶分享
        AjReportDO r1 = insertReport(reportMapper, "r1", SCREEN);
        AjReportDO r2 = insertReport(reportMapper, "r2", SCREEN);
        insertShare(shareMapper, "x1", "r1", null, LocalDateTime.now().plusDays(1), "seed");
        insertShare(shareMapper, "x2", "r2", null, LocalDateTime.now().plusDays(1), "seed");

        // 呼叫，並斷言異常：列表裡有一個不存在，整個批次刪除在同一事務裡回滾
        try (MockedStatic<SpringUtil> springUtil = mockStatic(SpringUtil.class)) {
            mockSelf(springUtil);
            assertServiceException(() -> reportService.deleteReportList(Arrays.asList(r1.getId(), r2.getId(), 9999L), ALL_TYPES),
                    AJ_REPORT_NOT_EXISTS);
        }

        // 斷言：前面已經處理過的報表、分享也恢復原樣
        assertEquals(0, countRows("r1", true));
        assertEquals(0, countRows("r2", true));
        assertNotNull(shareMapper.selectByCode("x1"));
        assertNotNull(shareMapper.selectByCode("x2"));
    }

    /**
     * SpringUtil 是程序內共享的靜態入口，會取到別的測試上下文的 Bean：按型別取自身代理時固定返回本上下文的（帶事務的代理）
     */
    private void mockSelf(MockedStatic<SpringUtil> springUtil) {
        springUtil.when(() -> SpringUtil.getBean(AjReportService.class)).thenReturn(reportService);
    }

    // ========== 複製 ==========
    @Test
    public void testCopyReport_contentCopiedWithRow() {
        // mock 資料：源報表改過兩次（版本 2）、關閉、下載過 3 次，設計內容、資料集登記（編碼含逗號、引號、中文）、可見範圍都在同一行
        AjReportDO source = newReport("src", SCREEN).setName("再改").setGroupName("銷售").setAuthor("張三")
                .setDownloadCount(3L).setVersion(2).setContent("{\"dashboard\":{\"title\":\"源\"},\"widgets\":[{\"type\":\"a\"}]}")
                .setSetCodes(Arrays.asList("a,b", "say \"hi\"", "中文"))
                .setSetParam("{\"a,b\":{\"k\":\"v\"}}").setPicUrl("http://file/src.png").setDescription("源描述")
                .setViewScope(AjReportViewScopeEnum.ASSIGN.getScope()).setViewUserIds(Arrays.asList(2L, 7L)).setViewRoleIds(Arrays.asList(5L));
        source.setStatus(CommonStatusEnum.DISABLE.getStatus());
        // 源報表的審計欄位固定為其他使用者和過去的時間，用於判斷複製時是否沿用
        reportMapper.insert(fixSourceAudit(source));
        insertShare(shareMapper, "src_share", "src", null, LocalDateTime.now().plusDays(1), "seed");
        // 準備引數：使用者 2（在名單裡）登入後複製
        loginAs(2L);

        // 呼叫
        Long newId = reportService.copyReport(newCopyReq(source.getId(), "copy1"), SCREEN_TYPES);

        // 斷言：code、name 取請求；其它列隨源行帶過去；版本號重設為 0
        AjReportDO copy = selectFull(newId);
        assertNotEquals(source.getId(), newId);
        assertEquals("copy1", copy.getCode());
        assertEquals("副本-copy1", copy.getName());
        assertEquals(SCREEN, copy.getType());
        assertEquals("銷售", copy.getGroupName());
        assertEquals("張三", copy.getAuthor());
        assertEquals("http://file/src.png", copy.getPicUrl());
        assertEquals("源描述", copy.getDescription());
        assertEquals(CommonStatusEnum.DISABLE.getStatus(), copy.getStatus()); // 狀態沿用源報表
        assertEquals(3L, copy.getDownloadCount()); // 與一期一致：下載次數沿用
        assertEquals(source.getContent(), copy.getContent());
        assertEquals(Arrays.asList("a,b", "say \"hi\"", "中文"), copy.getSetCodes());
        assertEquals("{\"a,b\":{\"k\":\"v\"}}", copy.getSetParam());
        assertEquals(0, copy.getVersion());
        assertFalse(copy.getDeleted());
        // 斷言：可見範圍繼承源報表
        assertEquals(AjReportViewScopeEnum.ASSIGN.getScope(), copy.getViewScope());
        assertEquals(Arrays.asList(2L, 7L), copy.getViewUserIds());
        assertEquals(Arrays.asList(5L), copy.getViewRoleIds());
        // 斷言：審計欄位為複製人，不沿用源報表；分享不復制
        assertCopiedAudit(copy, "2");
        assertEquals(0, countShareRows("copy1", false));
        assertEquals(0, countShareRows("copy1", true));
        // 斷言：源報表不受影響
        AjReportDO sourceAfter = selectFull(source.getId());
        assertEquals(2, sourceAfter.getVersion());
        assertEquals(source.getContent(), sourceAfter.getContent());
        assertEquals(SOURCE_USER, sourceAfter.getCreator());
        assertEquals(SOURCE_USER, sourceAfter.getUpdater());
        assertEquals(SOURCE_TIME, sourceAfter.getUpdateTime());
        assertEquals("src", shareMapper.selectByCode("src_share").getReportCode());
    }

    @Test
    public void testCopyReport_documentAndPrint() {
        // mock 資料：Excel 源報表和列印範本
        AjReportDO excel = fixSourceAudit(newReport("esrc", EXCEL).setContent("[{\"name\":\"s\"}]")
                .setSetCodes(Arrays.asList("a", "b")).setSetParam("{}").setVersion(1));
        reportMapper.insert(excel);
        AjReportDO print = fixSourceAudit(newReport("psrc", PRINT).setContent("{\"paper\":{},\"template\":{}}")
                .setSetCodes(Collections.singletonList("order_list")));
        reportMapper.insert(print);

        // 呼叫
        Long excelCopyId = reportService.copyReport(newCopyReq(excel.getId(), "ecopy"), DOCUMENT_TYPES);
        Long printCopyId = reportService.copyReport(newCopyReq(print.getId(), "pcopy"), PRINT_TYPES);

        // 斷言：內容隨行復制，版本重設，審計欄位不沿用
        AjReportDO excelCopy = selectFull(excelCopyId);
        assertEquals(EXCEL, excelCopy.getType());
        assertEquals("[{\"name\":\"s\"}]", excelCopy.getContent());
        assertEquals(Arrays.asList("a", "b"), excelCopy.getSetCodes());
        assertEquals("{}", excelCopy.getSetParam());
        assertEquals(0, excelCopy.getVersion());
        assertNotEquals(SOURCE_USER, excelCopy.getCreator());
        assertNotEquals(SOURCE_TIME, excelCopy.getCreateTime());
        AjReportDO printCopy = selectFull(printCopyId);
        assertEquals(PRINT, printCopy.getType());
        assertEquals("{\"paper\":{},\"template\":{}}", printCopy.getContent());
        assertEquals(Collections.singletonList("order_list"), printCopy.getSetCodes());
        assertEquals(0, printCopy.getVersion());
        // 斷言：源報表不受影響（版本仍是 1）
        assertEquals(1, selectFull(excel.getId()).getVersion());
        assertEquals(SOURCE_TIME, selectFull(excel.getId()).getUpdateTime());
    }

    @Test
    public void testCopyReport_undesignedAndShareNotCopied() {
        // mock 資料：未設計的大屏、Excel、Word，其中兩個各有一條分享
        AjReportDO screen = insertReport(reportMapper, "u_screen", SCREEN);
        AjReportDO excel = insertReport(reportMapper, "u_excel", EXCEL);
        AjReportDO word = insertReport(reportMapper, "u_word", WORD);
        insertShare(shareMapper, "us1", "u_screen", null, LocalDateTime.now().plusDays(1), "seed1");
        insertShare(shareMapper, "ue1", "u_excel", "abcd", LocalDateTime.now().plusDays(1), "seed2");

        // 呼叫：複製三個未設計內容的報表
        Long screenCopyId = reportService.copyReport(newCopyReq(screen.getId(), "u_screen_copy"), ALL_TYPES);
        Long excelCopyId = reportService.copyReport(newCopyReq(excel.getId(), "u_excel_copy"), ALL_TYPES);
        Long wordCopyId = reportService.copyReport(newCopyReq(word.getId(), "u_word_copy"), ALL_TYPES);

        // 斷言：只複製目錄行，內容仍為空，版本 0，預設可見範圍全部
        for (Long copyId : Arrays.asList(screenCopyId, excelCopyId, wordCopyId)) {
            AjReportDO copy = selectFull(copyId);
            assertNull(copy.getContent());
            assertEquals(0, copy.getVersion());
            assertEquals(AjReportViewScopeEnum.ALL.getScope(), copy.getViewScope());
        }
        assertEquals(SCREEN, reportMapper.selectMetaById(screenCopyId, ALL_TYPES).getType());
        assertEquals(EXCEL, reportMapper.selectMetaById(excelCopyId, ALL_TYPES).getType());
        assertEquals(WORD, reportMapper.selectMetaById(wordCopyId, ALL_TYPES).getType());
        // 斷言：分享不復制；源報表的分享保持原樣
        assertEquals(0L, shareMapper.selectCount(AjShareDO::getReportCode, "u_screen_copy"));
        assertEquals(0L, shareMapper.selectCount(AjShareDO::getReportCode, "u_excel_copy"));
        assertEquals("u_screen", shareMapper.selectByCode("us1").getReportCode());
        assertEquals("u_excel", shareMapper.selectByCode("ue1").getReportCode());
    }

    @Test
    public void testCopyReport_independentModification() {
        // mock 資料：已設計的大屏報表和 Excel 報表
        AjReportDO source = insertReport(reportMapper, "i_src", SCREEN, "{\"dashboard\":{\"title\":\"源\"}}");
        AjReportDO excelSource = insertReport(reportMapper, "i_esrc", EXCEL, "[]");
        insertShare(shareMapper, "is1", "i_src", null, LocalDateTime.now().plusDays(1), "seed");
        // 呼叫：各複製一份副本
        Long copyId = reportService.copyReport(newCopyReq(source.getId(), "i_copy"), ALL_TYPES);
        Long excelCopyId = reportService.copyReport(newCopyReq(excelSource.getId(), "i_ecopy"), ALL_TYPES);

        // 修改副本目錄（改名、關閉）：源報表不變
        AjReportSaveReqVO updateReqVO = newUpdateReq(copyId, "i_copy", SCREEN, 0);
        updateReqVO.setName("副本改名");
        updateReqVO.setStatus(CommonStatusEnum.DISABLE.getStatus());
        reportService.updateReport(updateReqVO, ALL_TYPES);
        AjReportDO sourceAfter = reportMapper.selectMetaById(source.getId(), ALL_TYPES);
        assertEquals("名稱-i_src", sourceAfter.getName());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), sourceAfter.getStatus());
        assertEquals(0, sourceAfter.getVersion());
        assertEquals(1, reportMapper.selectMetaById(copyId, ALL_TYPES).getVersion());
        // 修改源的設計內容：副本不變；修改副本 Excel 的設計內容：源 Excel 不變
        assertEquals(1, reportService.updateReportContent(source.getId(), SCREEN, 0,
                new AjReportDO().setContent("{\"dashboard\":{\"title\":\"源改標題\"}}")));
        assertEquals("{\"dashboard\":{\"title\":\"源\"}}", selectFull(copyId).getContent());
        assertEquals(1, reportService.updateReportContent(excelCopyId, EXCEL, 0,
                new AjReportDO().setContent("[{\"name\":\"副本\"}]")));
        assertEquals("[]", selectFull(excelSource.getId()).getContent());
        // 刪除副本：源報表、源的內容和分享不受影響
        reportService.deleteReport(copyId, ALL_TYPES);
        reportService.deleteReport(excelCopyId, ALL_TYPES);
        assertNotNull(reportMapper.selectById(source.getId()));
        assertEquals("{\"dashboard\":{\"title\":\"源改標題\"}}", selectFull(source.getId()).getContent());
        assertNotNull(shareMapper.selectByCode("is1"));
        assertNotNull(reportMapper.selectById(excelSource.getId()));
    }

    @Test
    public void testCopyReport_codeDuplicateAndSourceNotExists() {
        // mock 資料
        AjReportDO source = insertReport(reportMapper, "src", SCREEN);
        // 呼叫，並斷言異常：副本編碼與源報表重複
        assertServiceException(() -> reportService.copyReport(newCopyReq(source.getId(), "src"), ALL_TYPES),
                AJ_REPORT_CODE_DUPLICATE);
        // 呼叫，並斷言異常：源報表不存在、編號為空
        assertServiceException(() -> reportService.copyReport(newCopyReq(9999L, "other"), ALL_TYPES), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> reportService.copyReport(newCopyReq(null, "other"), ALL_TYPES), AJ_REPORT_NOT_EXISTS);
        // 呼叫，並斷言異常：源報表不在本功能域的型別裡，按不存在處理
        assertServiceException(() -> reportService.copyReport(newCopyReq(source.getId(), "other"), DOCUMENT_TYPES),
                AJ_REPORT_NOT_EXISTS);
        assertEquals(0, countRows("other", false));
    }

    @Test
    public void testCopyReport_toDeletedCode() {
        // mock 資料：先建立並刪除報表 gone，再建立源報表
        AjReportDO deleted = insertReport(reportMapper, "gone", SCREEN);
        reportService.deleteReport(deleted.getId(), ALL_TYPES);
        AjReportDO source = insertReport(reportMapper, "src", SCREEN);

        // 呼叫：副本編碼複用已刪除報表的編碼
        Long newId = reportService.copyReport(newCopyReq(source.getId(), "gone"), ALL_TYPES);

        // 斷言
        assertEquals(newId, reportService.getReportByCode("gone").getId());
        assertEquals(1, countRows("gone", true));
    }

    @Test
    public void testCopyReport_deletedSourceNotExists() {
        // mock 資料：建立後刪除源報表
        AjReportDO source = insertReport(reportMapper, "src", SCREEN);
        reportService.deleteReport(source.getId(), ALL_TYPES);
        // 呼叫，並斷言異常：已刪除的源報表按不存在處理
        assertServiceException(() -> reportService.copyReport(newCopyReq(source.getId(), "copy1"), ALL_TYPES),
                AJ_REPORT_NOT_EXISTS);
    }

    @Test
    public void testCopyReport_sourceNotReadable() {
        // mock 資料：只指定使用者 100 可見的報表；使用者 2 登入
        AjReportDO source = newReport("src", SCREEN).setViewScope(AjReportViewScopeEnum.ASSIGN.getScope())
                .setViewUserIds(Collections.singletonList(100L)).setViewRoleIds(Collections.<Long>emptyList());
        source.setCreator("100");
        reportMapper.insert(source);
        loginAs(2L);

        // 呼叫，並斷言異常：看不到源報表就不能複製，也不會插入副本
        assertServiceException(() -> reportService.copyReport(newCopyReq(source.getId(), "copy1"), ALL_TYPES),
                AJ_REPORT_NO_ACCESS);
        assertEquals(0, countRows("copy1", false));
    }

    // ========== 查詢 ==========

    // 分頁用例在 TenantPageTest 裡：MyBatis Plus 的 count 語句會跨測試上下文快取，放在帶租戶外掛的上下文、設定真實的租戶後才穩定

    @Test
    public void testGetReport_byTypesAndCode() {
        // mock 資料：大屏報表（帶設計內容、資料集登記）
        AjReportDO report = newReport("code1", SCREEN).setContent("{\"dashboard\":{}}").setSetCodes(Arrays.asList("a", "b"));
        reportMapper.insert(report);

        // 呼叫，並斷言：後設資料查詢不帶設計內容，但型別處理器列正常
        AjReportDO meta = reportService.getReport(report.getId(), SCREEN_TYPES);
        assertEquals("code1", meta.getCode());
        assertNull(meta.getContent());
        assertEquals(Arrays.asList("a", "b"), meta.getSetCodes());
        assertNull(reportService.getReport(report.getId(), DOCUMENT_TYPES)); // 型別不符
        assertNull(reportService.getReport(null, ALL_TYPES));
        // 呼叫，並斷言：按編碼取（不限型別）；空串、null 返回 null
        assertEquals(report.getId(), reportService.getReportByCode("code1").getId());
        assertNull(reportService.getReportByCode("code1").getContent());
        assertNull(reportService.getReportByCode(""));
        assertNull(reportService.getReportByCode(null));
        // 呼叫，並斷言：帶設計內容的讀取受型別限制
        assertEquals("{\"dashboard\":{}}", reportService.getReportWithContent(report.getId(), SCREEN).getContent());
        assertNull(reportService.getReportWithContent(report.getId(), EXCEL)); // 型別不符
        assertNull(reportService.getReportWithContent(null, SCREEN));
        // 刪除後全部取不到
        reportService.deleteReport(report.getId(), ALL_TYPES);
        assertNull(reportService.getReport(report.getId(), ALL_TYPES));
        assertNull(reportService.getReportByCode("code1"));
        assertNull(reportService.getReportWithContent(report.getId(), SCREEN));
    }

    @Test
    public void testIncreaseDownloadCount() {
        // mock 資料：大屏報表和 Excel 報表
        AjReportDO report = insertReport(reportMapper, "dl", SCREEN);
        AjReportDO excel = insertReport(reportMapper, "dl_excel", EXCEL);
        // 呼叫：下載兩次
        reportService.increaseDownloadCount("dl");
        reportService.increaseDownloadCount("dl");
        // 斷言：下載次數累加；只對大屏計數
        assertEquals(2L, reportMapper.selectById(report.getId()).getDownloadCount());
        reportService.increaseDownloadCount("dl_excel");
        assertEquals(0L, reportMapper.selectById(excel.getId()).getDownloadCount());
        // 報表不存在時忽略
        reportService.increaseDownloadCount("none");
    }

    @Test
    public void testIncreaseDownloadCount_notTouchVersionAndUpdateTime() {
        // mock 資料：更新人、更新時間固定為其他使用者和過去的時間，下載時如果被重新整理就能看出來
        AjReportDO fixed = fixSourceAudit(newReport("dl", SCREEN));
        reportMapper.insert(fixed);
        Long id = fixed.getId();
        AjReportDO before = reportMapper.selectById(id);
        assertEquals(SOURCE_TIME, before.getUpdateTime());
        // 準備引數：下載人 2 已登入，宿主自動填充會嘗試寫入更新人
        loginAs(2L);

        // 呼叫
        reportService.increaseDownloadCount("dl");

        // 斷言：只增加下載次數，不改版本號和更新時間，更新人不變
        AjReportDO after = reportMapper.selectById(id);
        assertEquals(1L, after.getDownloadCount());
        assertEquals(before.getVersion(), after.getVersion()); // 不是編輯：不改版本號
        assertEquals(before.getUpdateTime(), after.getUpdateTime()); // 列表不因下載而重排
        assertEquals(SOURCE_USER, after.getUpdater());
    }

    @Test
    public void testIncreaseDownloadCount_noConflictWithEditor() {
        // mock 資料
        Long id = reportService.createReport(newSaveReq("dl", SCREEN), ALL_TYPES);
        // 編輯人開啟詳情拿到版本 0，期間別人下載了兩次
        Integer editingVersion = reportService.getReport(id, ALL_TYPES).getVersion();
        reportService.increaseDownloadCount("dl");
        reportService.increaseDownloadCount("dl");

        // 呼叫：編輯人帶著開啟詳情時的版本號提交修改
        AjReportSaveReqVO reqVO = newUpdateReq(id, "dl", SCREEN, editingVersion);
        reqVO.setName("編輯後");
        reportService.updateReport(reqVO, ALL_TYPES); // 不衝突

        // 斷言：修改成功，下載次數不被覆蓋，版本只加 1
        AjReportDO report = reportMapper.selectById(id);
        assertEquals("編輯後", report.getName());
        assertEquals(2L, report.getDownloadCount()); // 修改不覆蓋下載次數
        assertEquals(editingVersion + 1, report.getVersion());
    }

    @Test
    public void testIncreaseDownloadCount_deletedIgnored() {
        // mock 資料：建立後刪除報表
        AjReportDO report = insertReport(reportMapper, "dl", SCREEN);
        reportService.deleteReport(report.getId(), ALL_TYPES);

        // 呼叫
        reportService.increaseDownloadCount("dl");

        // 斷言：已刪除報表的下載次數不變
        Long count = new JdbcTemplate(dataSource).queryForObject(
                "select \"download_count\" from \"report_aj_report\" where \"id\" = ?", Long.class, report.getId());
        assertEquals(0L, count);
    }

    /**
     * 掛上宿主的租戶外掛，在真實的測試租戶下分頁：分頁的 count 語句按 Mapper 方法快取，與帶租戶外掛的其它上下文共用，
     * 不帶租戶外掛的上下文裡分頁會讀到帶租戶條件的 count 語句
     *
     * 跨租戶、同編碼、列表與後設資料的投影、資料集登記往返也在這裡測：原來單獨的 AjReportMapperTest 已刪除，
     * 其中 Service 用例沒覆蓋到的部分改從 Service 入口驗證（編碼唯一、刪除後重建、版本號、型別條件、下載計數在外層已有用例）
     */
    // TODO DONE @AI：mapper 不寫單測；AjReportMapperTest 已刪除，有意義的覆蓋遷到這裡，經 AjReportService 驗證
    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @Import({AjReportServiceImpl.class, AjShareServiceImpl.class, AjShareAccessServiceImplTest.TenantPluginConfig.class})
    class TenantPageTest extends BaseDbUnitTest {

        private final Long TENANT_ID = 2L;
        private final Long OTHER_TENANT_ID = 3L;

        @Resource
        private AjReportServiceImpl reportService;
        @Resource
        private AjReportMapper reportMapper;

        @MockitoBean
        private SecurityFrameworkService securityFrameworkService;
        @MockitoBean
        private AdminUserApi adminUserApi;
        @MockitoBean
        private RoleApi roleApi;
        @MockitoBean
        private PermissionApi permissionApi;

        @Test
        public void testGetReportPage() {
            TenantUtils.execute(TENANT_ID, () -> {
                // mock 資料：三個未刪除報表、一個列印範本和一個已刪除報表；列表不讀設計內容
                insertReport(reportMapper, "sales_a", SCREEN, "{\"big\":1}");
                insertReport(reportMapper, "sales_b", EXCEL, "[1]");
                insertReport(reportMapper, "other", SCREEN);
                insertReport(reportMapper, "sales_print", PRINT, "{\"paper\":{}}");
                AjReportDO deleted = insertReport(reportMapper, "sales_c", SCREEN);
                reportService.deleteReport(deleted.getId(), ALL_TYPES);

                // 呼叫，並斷言：按編碼模糊匹配，已刪除的不出現；文件域看不到大屏、列印
                AjReportPageReqVO reqVO = new AjReportPageReqVO();
                reqVO.setCode("sales");
                PageResult<AjReportDO> page = reportService.getReportPage(reqVO, DOCUMENT_TYPES);
                assertEquals(1, page.getTotal());
                assertEquals("sales_b", page.getList().get(0).getCode());
                // 呼叫，並斷言：大屏域、全部型別
                assertEquals(1, reportService.getReportPage(reqVO, SCREEN_TYPES).getTotal());
                page = reportService.getReportPage(reqVO, ALL_TYPES);
                assertEquals(3, page.getTotal());
                page.getList().forEach(item -> assertNull(item.getContent())); // 列表不帶設計內容

                // 呼叫，並斷言：再疊加型別過濾；型別過濾不能越出功能域
                reqVO.setType(SCREEN);
                page = reportService.getReportPage(reqVO, ALL_TYPES);
                assertEquals(1, page.getTotal());
                assertEquals("sales_a", page.getList().get(0).getCode());
                assertEquals(0, reportService.getReportPage(reqVO, DOCUMENT_TYPES).getTotal());

                // 呼叫，並斷言：按名稱模糊匹配
                reqVO = new AjReportPageReqVO();
                reqVO.setName("名稱-oth");
                assertEquals(1, reportService.getReportPage(reqVO, ALL_TYPES).getTotal());
                // 呼叫，並斷言：按作者模糊匹配
                reqVO = new AjReportPageReqVO();
                reqVO.setAuthor("作");
                assertEquals(4, reportService.getReportPage(reqVO, ALL_TYPES).getTotal());
            });
            // 其它租戶看不到
            TenantUtils.execute(OTHER_TENANT_ID,
                    () -> assertEquals(0, reportService.getReportPage(new AjReportPageReqVO(), ALL_TYPES).getTotal()));
        }

        @Test
        public void testListAndMeta_withoutContent_setCodesLossless() {
            TenantUtils.execute(TENANT_ID, () -> {
                // mock 資料：帶設計內容、資料集登記（編碼含逗號、引號、中文）、預設引數、可見範圍的大屏報表
                List<String> setCodes = Arrays.asList("a,b", "say \"hi\"", "中文");
                AjReportDO report = newReport("scr", SCREEN).setContent("BIG-CONTENT").setSetCodes(setCodes)
                        .setSetParam("{\"a\":{}}").setViewScope(AjReportViewScopeEnum.ASSIGN.getScope())
                        .setViewUserIds(Arrays.asList(1L, 2L)).setViewRoleIds(Collections.singletonList(3L));
                reportMapper.insert(report);
                Long id = report.getId();

                // 呼叫，並斷言：列表讀資料集登記（原樣讀回），不讀設計內容、預設引數、可見範圍及名單
                AjReportDO item = reportService.getReportPage(new AjReportPageReqVO(), SCREEN_TYPES).getList().get(0);
                assertEquals(id, item.getId());
                assertEquals("scr", item.getCode());
                assertEquals(0, item.getVersion());
                assertNull(item.getContent());
                assertEquals(setCodes, item.getSetCodes());
                assertNull(item.getSetParam());
                assertNull(item.getViewScope());
                assertNull(item.getViewUserIds());
                assertNull(item.getViewRoleIds());

                // 呼叫，並斷言：後設資料（按編號、按編碼）不讀設計內容，其它列正常，資料集登記原樣讀回、不被逗號拆開
                for (AjReportDO meta : Arrays.asList(reportService.getReport(id, SCREEN_TYPES), reportService.getReportByCode("scr"))) {
                    assertNull(meta.getContent());
                    assertEquals(setCodes, meta.getSetCodes());
                    assertEquals("{\"a\":{}}", meta.getSetParam());
                    assertEquals(AjReportViewScopeEnum.ASSIGN.getScope(), meta.getViewScope());
                    assertEquals(Arrays.asList(1L, 2L), meta.getViewUserIds());
                    assertEquals(Collections.singletonList(3L), meta.getViewRoleIds());
                }
                // 呼叫，並斷言：帶內容的讀取才有設計內容；型別不符讀不到
                assertEquals("BIG-CONTENT", reportService.getReportWithContent(id, SCREEN).getContent());
                assertNull(reportService.getReportWithContent(id, EXCEL));

                // 呼叫，並斷言：儲存設計時改資料集登記，含逗號、引號的編碼原樣寫入；改成空列表讀回空列表
                List<String> tricky = Arrays.asList("c,d", "e\"f");
                assertEquals(1, reportService.updateReportContent(id, SCREEN, 0, new AjReportDO().setContent("{}").setSetCodes(tricky)));
                assertEquals(tricky, reportService.getReport(id, SCREEN_TYPES).getSetCodes());
                assertEquals(2, reportService.updateReportContent(id, SCREEN, 1,
                        new AjReportDO().setContent("{}").setSetCodes(Collections.<String>emptyList())));
                assertTrue(reportService.getReport(id, SCREEN_TYPES).getSetCodes().isEmpty());
            });
        }

        @Test
        public void testCrossTenant_invisibleAndUntouched() {
            // mock 資料：租戶的大屏報表，帶內容
            AjReportDO report = TenantUtils.execute(TENANT_ID, () -> insertReport(reportMapper, "scr", SCREEN, "secret"));
            Long id = report.getId();

            // 呼叫，並斷言：其它租戶按編號、按編碼都讀不到；儲存設計、刪除按不存在；下載計數不生效
            TenantUtils.execute(OTHER_TENANT_ID, () -> {
                assertNull(reportService.getReport(id, ALL_TYPES));
                assertNull(reportService.getReportByCode("scr"));
                assertNull(reportService.getReportWithContent(id, SCREEN));
                assertServiceException(() -> reportService.updateReportContent(id, SCREEN, 0,
                        new AjReportDO().setContent("被覆蓋")), AJ_REPORT_NOT_EXISTS);
                assertServiceException(() -> reportService.deleteReport(id, ALL_TYPES), AJ_REPORT_NOT_EXISTS);
                reportService.increaseDownloadCount("scr");
            });

            // 斷言：原租戶的行原封不動
            TenantUtils.execute(TENANT_ID, () -> {
                AjReportDO after = reportService.getReportWithContent(id, SCREEN);
                assertEquals("名稱-scr", after.getName());
                assertEquals("secret", after.getContent());
                assertEquals(0, after.getVersion());
                assertEquals(0L, after.getDownloadCount());
            });
        }

        @Test
        public void testCode_uniqueWithinTenant_sharedAcrossTenants() {
            // 呼叫，並斷言：兩個租戶可以各有一個同編碼的報表，互不可見
            Long id1 = TenantUtils.execute(TENANT_ID, () -> insertReport(reportMapper, "same", SCREEN).getId());
            Long id2 = TenantUtils.execute(OTHER_TENANT_ID, () -> insertReport(reportMapper, "same", EXCEL).getId());
            assertNotEquals(id1, id2);
            assertEquals(SCREEN, TenantUtils.execute(TENANT_ID, () -> reportService.getReportByCode("same")).getType());
            assertEquals(EXCEL, TenantUtils.execute(OTHER_TENANT_ID, () -> reportService.getReportByCode("same")).getType());

            // 呼叫，並斷言：同一租戶裡未刪除的編碼唯一，由唯一索引保證
            TenantUtils.execute(TENANT_ID, () -> {
                assertThrows(DuplicateKeyException.class, () -> insertReport(reportMapper, "same", WORD));
                // 刪除後同編碼可以重建，重建後舊行仍是已刪除
                reportService.deleteReport(id1, ALL_TYPES);
                Long recreated = insertReport(reportMapper, "same", WORD).getId();
                assertNotEquals(id1, recreated);
                assertEquals(recreated, reportService.getReportByCode("same").getId());
            });
            // 斷言：另一個租戶的同編碼報表不受影響
            assertEquals(id2, TenantUtils.execute(OTHER_TENANT_ID, () -> reportService.getReportByCode("same")).getId());
        }

    }

    private static final String SCREEN = "screen";
    private static final String EXCEL = "excel";
    private static final String WORD = "word";
    private static final String PRINT = "print";
    private static final List<String> ALL_TYPES = Arrays.asList(SCREEN, EXCEL, WORD, "pdf", PRINT);

    // 複製、下載用例中源記錄的審計欄位：其他使用者、過去的時間
    private static final String SOURCE_USER = "100";
    private static final LocalDateTime SOURCE_TIME = LocalDateTime.of(2026, 1, 1, 8, 0);

    private static <T extends BaseDO> T fixSourceAudit(T record) {
        record.setCreator(SOURCE_USER).setUpdater(SOURCE_USER).setCreateTime(SOURCE_TIME).setUpdateTime(SOURCE_TIME);
        return record;
    }

    private static void assertCopiedAudit(BaseDO copy, String operator) {
        assertEquals(operator, copy.getCreator());
        assertEquals(operator, copy.getUpdater());
        assertNotEquals(SOURCE_TIME, copy.getCreateTime());
        assertNotEquals(SOURCE_TIME, copy.getUpdateTime());
    }

    private static AjReportDO newReport(String code, String type) {
        AjReportDO report = new AjReportDO().setName("名稱-" + code).setCode(code).setType(type)
                .setGroupName("分組").setDescription("描述").setAuthor("作者").setDownloadCount(0L);
        report.setStatus(CommonStatusEnum.ENABLE.getStatus());
        return report;
    }

    private static AjReportDO insertReport(AjReportMapper mapper, String code, String type) {
        return insertReport(mapper, code, type, null);
    }

    private static AjReportDO insertReport(AjReportMapper mapper, String code, String type, String content) {
        AjReportDO report = newReport(code, type).setContent(content);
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
