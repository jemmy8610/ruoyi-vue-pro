package cn.iocoder.yudao.module.report.service.ajreport.report;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportViewScopeEnum;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.report.AjReportMapper;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareServiceImpl;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.permission.RoleApi;
import cn.iocoder.yudao.module.system.api.permission.dto.RoleRespDTO;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DASHBOARD_DESIGN;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DOCUMENT_DESIGN;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link AjReportServiceImpl} 可見範圍規則的單元測試類：讀許可權驗證、修改可見範圍的規則、按設計許可權檢視
 *
 * @author HUIHUI
 */
@Import({AjReportServiceImpl.class, AjShareServiceImpl.class})
public class AjReportAccessScopeTest extends BaseDbUnitTest {

    private static final String SCREEN = "screen";
    private static final String EXCEL = "excel";
    private static final String WORD = "word";
    private static final String PDF = "pdf";
    private static final String PRINT = "print";
    private static final List<String> ALL_TYPES = Arrays.asList(SCREEN, EXCEL, WORD, PDF, PRINT);

    @Resource
    private AjReportServiceImpl reportService;
    @Resource
    private AjReportMapper reportMapper;

    // 系統模組的介面、許可權判斷都是 Mock；預設不是管理員、沒有設計許可權
    @MockitoBean
    private SecurityFrameworkService securityFrameworkService;
    @MockitoBean
    private AdminUserApi adminUserApi;
    @MockitoBean
    private RoleApi roleApi;
    @MockitoBean
    private PermissionApi permissionApi;

    @AfterEach
    public void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(Long userId) {
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setTenantId(1L), new MockHttpServletRequest());
    }

    private void mockAdminRole(Long userId, String roleCode) {
        when(permissionApi.getEnabledUserRoleCodeList(userId)).thenReturn(Collections.singleton(roleCode));
    }

    /**
     * 記憶體裡的報表（不落庫）：可見範圍為「指定」
     */
    private static AjReportDO assignReport(String type, String creator, List<Long> userIds, List<Long> roleIds) {
        AjReportDO report = new AjReportDO().setCode("r").setName("n").setType(type)
                .setViewScope(AjReportViewScopeEnum.ASSIGN.getScope()).setViewUserIds(userIds).setViewRoleIds(roleIds);
        report.setCreator(creator);
        report.setStatus(CommonStatusEnum.ENABLE.getStatus());
        return report;
    }

    private static RoleRespDTO role(Long id, CommonStatusEnum status) {
        RoleRespDTO role = new RoleRespDTO();
        role.setId(id);
        role.setStatus(status.getStatus());
        return role;
    }

    /**
     * 落庫的報表：可見範圍為「指定」，建立人是 creator
     */
    private AjReportDO insertAssignReport(String code, String type, String creator, List<Long> userIds, List<Long> roleIds) {
        AjReportDO report = assignReport(type, creator, userIds, roleIds).setCode(code).setName("名稱-" + code)
                .setDownloadCount(0L);
        reportMapper.insert(report);
        return report;
    }

    private AjReportDO selectMeta(Long id) {
        return reportMapper.selectMetaById(id, ALL_TYPES);
    }

    private static AjReportSaveReqVO newUpdateReq(AjReportDO report, String newName) {
        AjReportSaveReqVO reqVO = new AjReportSaveReqVO();
        reqVO.setId(report.getId());
        reqVO.setCode(report.getCode());
        reqVO.setType(report.getType());
        reqVO.setVersion(report.getVersion() == null ? 0 : report.getVersion());
        reqVO.setName(newName);
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        return reqVO;
    }

    private static AjReportSaveReqVO newSaveReq(String code, String type) {
        AjReportSaveReqVO reqVO = new AjReportSaveReqVO();
        reqVO.setName("名稱-" + code);
        reqVO.setCode(code);
        reqVO.setType(type);
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        return reqVO;
    }

    // ========== validateReportReadable ==========

    @Test
    public void testReadable_scopeAll_passes() {
        // 範圍是全部（含沒有範圍值）：不限制，沒有登入使用者也透過
        AjReportDO all = new AjReportDO().setType(SCREEN).setViewScope(AjReportViewScopeEnum.ALL.getScope())
                .setViewUserIds(Collections.singletonList(100L));
        reportService.validateReportReadable(all);
        reportService.validateReportReadable(new AjReportDO().setType(EXCEL));
        loginAs(2L);
        reportService.validateReportReadable(all);
        verifyNoInteractions(permissionApi, roleApi);
    }

    @Test
    public void testReadable_assign_noLoginUser_denied() {
        // 範圍是指定、沒有登入使用者：不透過，不查角色
        assertServiceException(() -> reportService.validateReportReadable(
                assignReport(SCREEN, "2", Collections.singletonList(2L), Collections.singletonList(5L))), AJ_REPORT_NO_ACCESS);
        verifyNoInteractions(permissionApi, roleApi);
    }

    @Test
    public void testReadable_assign_creatorPasses() {
        // 建立人（creator 存的是使用者編號字串）：即使不在名單裡也透過
        loginAs(5L);
        reportService.validateReportReadable(assignReport(SCREEN, "5", Collections.<Long>emptyList(), Collections.<Long>emptyList()));
        // 別人建立的、名單裡沒有 5：不透過
        assertServiceException(() -> reportService.validateReportReadable(
                assignReport(SCREEN, "50", Collections.singletonList(7L), Collections.<Long>emptyList())), AJ_REPORT_NO_ACCESS);
    }

    @Test
    public void testReadable_assign_creatorBlank_notMatched() {
        // creator 為空（初始化、搬遷的資料）：不命中建立人，也不會因 "null" 之類的字串誤命中
        loginAs(5L);
        for (String creator : new String[]{null, "", "null", " 5", "5 "}) {
            assertServiceException(() -> reportService.validateReportReadable(
                    assignReport(SCREEN, creator, Collections.singletonList(7L), null)), AJ_REPORT_NO_ACCESS);
        }
    }

    @Test
    public void testReadable_assign_listedUserPasses() {
        // 名單裡的使用者透過，名單為 null 時沒人透過
        loginAs(7L);
        reportService.validateReportReadable(assignReport(SCREEN, "100", Arrays.asList(1L, 7L), null));
        assertServiceException(() -> reportService.validateReportReadable(
                assignReport(SCREEN, "100", null, null)), AJ_REPORT_NO_ACCESS);
        assertServiceException(() -> reportService.validateReportReadable(
                assignReport(SCREEN, "100", Arrays.asList(1L, 8L), Collections.<Long>emptyList())), AJ_REPORT_NO_ACCESS);
    }

    @Test
    public void testReadable_assign_enabledRolePasses() {
        // mock 資料：角色 5 啟用，擁有角色 5 的使用者是 7、8（介面返回的是擁有這些角色的使用者編號）
        loginAs(7L);
        when(roleApi.getRoleList(Collections.singletonList(5L))).thenReturn(Collections.singletonList(role(5L, CommonStatusEnum.ENABLE)));
        when(permissionApi.getUserRoleIdListByRoleIds(Collections.singleton(5L))).thenReturn(new HashSet<>(Arrays.asList(7L, 8L)));
        AjReportDO report = assignReport(SCREEN, "100", Collections.singletonList(1L), Collections.singletonList(5L));

        // 呼叫，並斷言：命中啟用的角色
        reportService.validateReportReadable(report);
        verify(permissionApi).getUserRoleIdListByRoleIds(Collections.singleton(5L));
    }

    @Test
    public void testReadable_assign_roleNotContainingUser_denied() {
        // mock 資料：角色 5 啟用，但使用者 7 不屬於它（擁有該角色的使用者是別人）
        loginAs(7L);
        when(roleApi.getRoleList(Collections.singletonList(5L))).thenReturn(Collections.singletonList(role(5L, CommonStatusEnum.ENABLE)));
        when(permissionApi.getUserRoleIdListByRoleIds(Collections.singleton(5L))).thenReturn(Collections.singleton(99L));
        // 呼叫，並斷言異常
        assertServiceException(() -> reportService.validateReportReadable(
                assignReport(SCREEN, "100", null, Collections.singletonList(5L))), AJ_REPORT_NO_ACCESS);
    }

    @Test
    public void testReadable_assign_disabledRoleIgnored() {
        // mock 資料：角色 5 被禁用；就算使用者 7 還掛在這個角色上，也不命中
        loginAs(7L);
        when(roleApi.getRoleList(Collections.singletonList(5L))).thenReturn(Collections.singletonList(role(5L, CommonStatusEnum.DISABLE)));
        // 呼叫，並斷言異常：禁用的角色被過濾掉，不再去查使用者所屬的角色
        assertServiceException(() -> reportService.validateReportReadable(
                assignReport(SCREEN, "100", null, Collections.singletonList(5L))), AJ_REPORT_NO_ACCESS);
        verify(permissionApi, never()).getUserRoleIdListByRoleIds(any());

        // 一個啟用、一個禁用：只用啟用的那個去匹配；使用者只屬於被禁用的角色，不透過
        when(roleApi.getRoleList(Arrays.asList(5L, 6L))).thenReturn(Arrays.asList(
                role(5L, CommonStatusEnum.DISABLE), role(6L, CommonStatusEnum.ENABLE)));
        when(permissionApi.getUserRoleIdListByRoleIds(Collections.singleton(6L))).thenReturn(Collections.<Long>emptySet());
        assertServiceException(() -> reportService.validateReportReadable(
                assignReport(SCREEN, "100", null, Arrays.asList(5L, 6L))), AJ_REPORT_NO_ACCESS);
        verify(permissionApi).getUserRoleIdListByRoleIds(Collections.singleton(6L));
        // 使用者屬於啟用的那個（擁有角色 6 的使用者裡有 7）：透過
        when(permissionApi.getUserRoleIdListByRoleIds(Collections.singleton(6L))).thenReturn(Collections.singleton(7L));
        reportService.validateReportReadable(assignReport(SCREEN, "100", null, Arrays.asList(5L, 6L)));
    }

    @Test
    public void testReadable_assign_adminPasses() {
        // 超級管理員、租戶管理員：不在名單裡、不是建立人也透過
        loginAs(9L);
        AjReportDO report = assignReport(SCREEN, "100", Collections.singletonList(1L), null);
        mockAdminRole(9L, "super_admin");
        reportService.validateReportReadable(report);
        mockAdminRole(9L, "tenant_admin");
        reportService.validateReportReadable(report);
        // 別的角色不算管理員
        mockAdminRole(9L, "common");
        assertServiceException(() -> reportService.validateReportReadable(report), AJ_REPORT_NO_ACCESS);
    }

    @Test
    public void testReadable_print_alwaysPasses() {
        // 列印範本不啟用可見範圍：行上即使存了指定範圍，沒有登入使用者、不在名單裡都直接透過
        AjReportDO print = assignReport(PRINT, "100", Collections.singletonList(1L), Collections.singletonList(5L));
        reportService.validateReportReadable(print);
        loginAs(2L);
        reportService.validateReportReadable(print);
        verifyNoInteractions(permissionApi, roleApi);
    }

    // ========== updateReport：修改可見範圍 ==========

    @Test
    public void testUpdate_scopeNotPassed_notChanged() {
        // mock 資料：指定範圍的報表（建立人 100，名單使用者 2、7，角色 3）；使用者 2 在名單裡
        AjReportDO report = insertAssignReport("r1", EXCEL, "100", Arrays.asList(2L, 7L), Collections.singletonList(3L));
        loginAs(2L);

        // 呼叫：三個可見範圍欄位都不傳，只改名稱
        reportService.updateReport(newUpdateReq(report, "新名稱"), ALL_TYPES);

        // 斷言：可見範圍不變，不去驗證名單；名稱、版本更新
        AjReportDO after = selectMeta(report.getId());
        assertEquals("新名稱", after.getName());
        assertEquals(1, after.getVersion());
        assertEquals(AjReportViewScopeEnum.ASSIGN.getScope(), after.getViewScope());
        assertEquals(Arrays.asList(2L, 7L), after.getViewUserIds());
        assertEquals(Collections.singletonList(3L), after.getViewRoleIds());
        verifyNoInteractions(adminUserApi);
        verify(roleApi, never()).validRoleList(any());
    }

    @Test
    public void testUpdate_sameSetDifferentOrder_treatedAsUnchanged() {
        // mock 資料：指定範圍的報表（建立人 100，名單使用者 2、7、9，角色 3、4）；使用者 2 在名單裡、不是建立人也不是管理員
        AjReportDO report = insertAssignReport("r1", EXCEL, "100", Arrays.asList(2L, 7L, 9L), Arrays.asList(3L, 4L));
        loginAs(2L);
        // 準備引數：同一個集合，換了順序、帶重複
        AjReportSaveReqVO reqVO = newUpdateReq(report, "新名稱");
        reqVO.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope());
        reqVO.setViewUserIds(Arrays.asList(9L, 2L, 7L, 7L));
        reqVO.setViewRoleIds(Arrays.asList(4L, 3L));

        // 呼叫：不算修改可見範圍，非建立人也可以改名稱
        reportService.updateReport(reqVO, ALL_TYPES);

        // 斷言：名稱更新；名單不重新驗證
        AjReportDO after = selectMeta(report.getId());
        assertEquals("新名稱", after.getName());
        assertEquals(1, after.getVersion());
        assertEquals(new HashSet<>(Arrays.asList(2L, 7L, 9L)), new HashSet<>(after.getViewUserIds()));
        verifyNoInteractions(adminUserApi);
        verify(roleApi, never()).validRoleList(any());
    }

    @Test
    public void testUpdate_readableNonCreatorChangesScope_allowed() {
        // mock 資料：指定範圍的報表；使用者 2 在名單裡，但不是建立人、不是管理員
        AjReportDO report = insertAssignReport("r1", EXCEL, "100", Arrays.asList(2L, 7L), Collections.<Long>emptyList());
        loginAs(2L);
        // 準備引數：同時改名稱、給名單加上使用者 9、角色 3
        AjReportSaveReqVO reqVO = newUpdateReq(report, "新名稱");
        reqVO.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope());
        reqVO.setViewUserIds(Arrays.asList(2L, 7L, 9L));
        reqVO.setViewRoleIds(Collections.singletonList(3L));

        // 呼叫：有更新許可權（由介面驗證）、在可見範圍內的人都可以改可見範圍
        reportService.updateReport(reqVO, ALL_TYPES);

        // 斷言：名稱、名單一起寫入；名單按目前租戶驗證
        AjReportDO after = selectMeta(report.getId());
        assertEquals("新名稱", after.getName());
        assertEquals(1, after.getVersion());
        assertEquals(Arrays.asList(2L, 7L, 9L), after.getViewUserIds());
        assertEquals(Collections.singletonList(3L), after.getViewRoleIds());
        verify(adminUserApi).validateUserList(Arrays.asList(2L, 7L, 9L));
        verify(roleApi).validRoleList(Collections.singletonList(3L));
    }

    @Test
    public void testUpdate_readableNonCreatorChangesScope_invalidUser_notWritten() {
        // mock 資料：指定範圍的報表；使用者 2 在名單裡，不是建立人；名單驗證不透過（例如其它租戶的使用者）
        AjReportDO report = insertAssignReport("r1", EXCEL, "100", Arrays.asList(2L, 7L), Collections.<Long>emptyList());
        loginAs(2L);
        doThrow(new IllegalStateException("使用者無效")).when(adminUserApi).validateUserList(any());
        // 準備引數：名單裡換上無效的使用者 99
        AjReportSaveReqVO reqVO = newUpdateReq(report, "新名稱");
        reqVO.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope());
        reqVO.setViewUserIds(Arrays.asList(2L, 99L));

        // 呼叫，並斷言異常：名單不合法時整體拒絕
        assertThrows(IllegalStateException.class, () -> reportService.updateReport(reqVO, ALL_TYPES));

        // 斷言：基本資訊、名單都沒有寫入
        AjReportDO after = selectMeta(report.getId());
        assertEquals("名稱-r1", after.getName());
        assertEquals(0, after.getVersion());
        assertEquals(Arrays.asList(2L, 7L), after.getViewUserIds());
    }

    @Test
    public void testUpdate_creatorChangesScope_validatedAndKeptAsIs() {
        // mock 資料：全部可見的報表，建立人 100
        AjReportDO report = new AjReportDO().setCode("r1").setName("名稱-r1").setType(EXCEL).setDownloadCount(0L);
        report.setCreator("100");
        report.setStatus(CommonStatusEnum.ENABLE.getStatus());
        reportMapper.insert(report);
        loginAs(100L);
        // 準備引數：改為指定，名單亂序、帶重複
        AjReportSaveReqVO reqVO = newUpdateReq(report, "新名稱");
        reqVO.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope());
        reqVO.setViewUserIds(Arrays.asList(9L, 3L, 3L));
        reqVO.setViewRoleIds(Collections.singletonList(8L));

        // 呼叫
        reportService.updateReport(reqVO, ALL_TYPES);

        // 斷言：名單按請求原樣落庫（不去重、不排序）；用名單驗證使用者、角色存在
        AjReportDO after = selectMeta(report.getId());
        assertEquals(AjReportViewScopeEnum.ASSIGN.getScope(), after.getViewScope());
        assertEquals(Arrays.asList(9L, 3L, 3L), after.getViewUserIds());
        assertEquals(Collections.singletonList(8L), after.getViewRoleIds());
        assertEquals("新名稱", after.getName());
        assertEquals(1, after.getVersion());
        verify(adminUserApi).validateUserList(Arrays.asList(9L, 3L, 3L));
        verify(roleApi).validRoleList(Collections.singletonList(8L));
    }

    @Test
    public void testUpdate_adminChangesScopeEvenIfNotCreator() {
        // mock 資料：指定範圍的報表，建立人 100；租戶管理員 9 既不是建立人也不在名單裡
        AjReportDO report = insertAssignReport("r1", EXCEL, "100", Collections.singletonList(2L), Collections.<Long>emptyList());
        loginAs(9L);
        mockAdminRole(9L, "tenant_admin");
        AjReportSaveReqVO reqVO = newUpdateReq(report, "管理員改");
        reqVO.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope());
        reqVO.setViewUserIds(Arrays.asList(2L, 5L));
        reqVO.setViewRoleIds(Collections.<Long>emptyList());

        // 呼叫
        reportService.updateReport(reqVO, ALL_TYPES);

        // 斷言
        AjReportDO after = selectMeta(report.getId());
        assertEquals(Arrays.asList(2L, 5L), after.getViewUserIds());
        assertEquals("管理員改", after.getName());
        verify(adminUserApi).validateUserList(Arrays.asList(2L, 5L));
        // 超級管理員同樣可以
        loginAs(10L);
        mockAdminRole(10L, "super_admin");
        AjReportSaveReqVO second = newUpdateReq(selectMeta(report.getId()), "超管改");
        second.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope());
        second.setViewUserIds(Collections.singletonList(5L));
        second.setViewRoleIds(Collections.<Long>emptyList());
        reportService.updateReport(second, ALL_TYPES);
        assertEquals(Collections.singletonList(5L), selectMeta(report.getId()).getViewUserIds());
    }

    @Test
    public void testUpdate_scopeBackToAll_listsCleared() {
        // mock 資料：指定範圍的報表，建立人 100，名單使用者 1、2，角色 3
        AjReportDO report = insertAssignReport("r1", EXCEL, "100", Arrays.asList(1L, 2L), Collections.singletonList(3L));
        loginAs(100L);
        // 準備引數：範圍改回全部，請求裡仍帶著舊名單
        AjReportSaveReqVO reqVO = newUpdateReq(report, "新名稱");
        reqVO.setViewScope(AjReportViewScopeEnum.ALL.getScope());
        reqVO.setViewUserIds(Arrays.asList(1L, 2L));
        reqVO.setViewRoleIds(Collections.singletonList(3L));

        // 呼叫
        reportService.updateReport(reqVO, ALL_TYPES);

        // 斷言：範圍為全部，名單清空；名單為空不需要驗證
        AjReportDO after = selectMeta(report.getId());
        assertEquals(AjReportViewScopeEnum.ALL.getScope(), after.getViewScope());
        assertTrue(CollUtil.isEmpty(after.getViewUserIds()));
        assertTrue(CollUtil.isEmpty(after.getViewRoleIds()));
        verifyNoInteractions(adminUserApi);
        verify(roleApi, never()).validRoleList(any());
        // 改回全部以後，誰都可以看（沒有登入使用者也透過）
        SecurityContextHolder.clearContext();
        reportService.validateReportReadable(after);
    }

    @Test
    public void testUpdate_scopeAll_withStrayLists_notAChange() {
        // mock 資料：全部可見的報表，建立人 100；使用者 2 不是建立人也不是管理員
        AjReportDO report = new AjReportDO().setCode("r1").setName("名稱-r1").setType(EXCEL).setDownloadCount(0L);
        report.setCreator("100");
        report.setStatus(CommonStatusEnum.ENABLE.getStatus());
        reportMapper.insert(report);
        loginAs(2L);
        // 準備引數：範圍仍是全部，請求裡帶著無意義的名單：範圍為全部時名單一律清空，所以不算修改
        AjReportSaveReqVO reqVO = newUpdateReq(report, "新名稱");
        reqVO.setViewScope(AjReportViewScopeEnum.ALL.getScope());
        reqVO.setViewUserIds(Arrays.asList(5L, 6L));
        reqVO.setViewRoleIds(Collections.singletonList(7L));

        // 呼叫：非建立人也可以改名稱
        reportService.updateReport(reqVO, ALL_TYPES);

        // 斷言
        AjReportDO after = selectMeta(report.getId());
        assertEquals("新名稱", after.getName());
        assertEquals(AjReportViewScopeEnum.ALL.getScope(), after.getViewScope());
        assertTrue(CollUtil.isEmpty(after.getViewUserIds()));
        verifyNoInteractions(adminUserApi);
    }

    @Test
    public void testUpdate_notInScope_noAccess() {
        // mock 資料：只指定使用者 100 可見的報表；使用者 2 登入，不在範圍內
        AjReportDO report = insertAssignReport("r1", EXCEL, "100", Collections.singletonList(100L), Collections.<Long>emptyList());
        loginAs(2L);

        // 呼叫，並斷言異常：先驗證可見範圍，看不到的報表不能改，也不會寫入
        assertServiceException(() -> reportService.updateReport(newUpdateReq(report, "新名稱"), ALL_TYPES), AJ_REPORT_NO_ACCESS);
        assertEquals("名稱-r1", selectMeta(report.getId()).getName());
        assertEquals(0, selectMeta(report.getId()).getVersion());
    }

    @Test
    public void testUpdate_viewIdsTooLong_dbErrorNotSwallowed() {
        // mock 資料：全部可見的報表，建立人 100
        AjReportDO report = new AjReportDO().setCode("r1").setName("名稱-r1").setType(EXCEL).setDownloadCount(0L);
        report.setCreator("100");
        report.setStatus(CommonStatusEnum.ENABLE.getStatus());
        reportMapper.insert(report);
        loginAs(100L);
        // 準備引數：使用者編號拼接後超過 1024 個字元
        List<Long> manyUsers = new ArrayList<>();
        for (long i = 0; i < 200; i++) {
            manyUsers.add(1_000_000L + i);
        }
        AjReportSaveReqVO reqVO = newUpdateReq(report, "新名稱");
        reqVO.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope());
        reqVO.setViewUserIds(manyUsers);

        // 呼叫，並斷言異常：應用層不驗證長度，超過 view_user_ids 列長度時資料庫報錯原樣丟擲，不截斷，資料沒有寫入
        assertThrows(DataIntegrityViolationException.class, () -> reportService.updateReport(reqVO, ALL_TYPES));
        assertEquals("名稱-r1", selectMeta(report.getId()).getName());
        assertEquals(AjReportViewScopeEnum.ALL.getScope(), selectMeta(report.getId()).getViewScope());
    }

    @Test
    public void testCreate_withViewScope_keptAsIs() {
        // 準備引數：建立時指定範圍，名單亂序、帶重複；使用者 5 登入
        loginAs(5L);
        AjReportSaveReqVO assign = newSaveReq("c1", EXCEL);
        assign.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope());
        assign.setViewUserIds(Arrays.asList(9L, 3L, 3L));
        assign.setViewRoleIds(Collections.singletonList(2L));
        AjReportSaveReqVO all = newSaveReq("c2", EXCEL);
        all.setViewScope(AjReportViewScopeEnum.ALL.getScope());
        all.setViewUserIds(Arrays.asList(1L, 2L));

        // 呼叫
        Long assignId = reportService.createReport(assign, ALL_TYPES);
        Long allId = reportService.createReport(all, ALL_TYPES);

        // 斷言：指定範圍的名單按請求原樣落庫；全部範圍的名單清空；建立人是登入使用者
        AjReportDO assigned = selectMeta(assignId);
        assertEquals(AjReportViewScopeEnum.ASSIGN.getScope(), assigned.getViewScope());
        assertEquals(Arrays.asList(9L, 3L, 3L), assigned.getViewUserIds());
        assertEquals(Collections.singletonList(2L), assigned.getViewRoleIds());
        assertEquals("5", assigned.getCreator());
        AjReportDO allScope = selectMeta(allId);
        assertEquals(AjReportViewScopeEnum.ALL.getScope(), allScope.getViewScope());
        assertTrue(CollUtil.isEmpty(allScope.getViewUserIds()));
    }

    @Test
    public void testCreate_invalidViewUser_rejectedNoRowInserted() {
        // mock 方法：名單裡的使用者無效
        doThrow(new IllegalStateException("使用者無效")).when(adminUserApi).validateUserList(any());
        AjReportSaveReqVO reqVO = newSaveReq("bad_user", EXCEL);
        reqVO.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope());
        reqVO.setViewUserIds(Arrays.asList(3L, 9L));

        // 呼叫，並斷言異常：建立失敗，沒有插入行
        assertThrows(IllegalStateException.class, () -> reportService.createReport(reqVO, ALL_TYPES));
        assertNull(reportMapper.selectMetaByCode("bad_user"));
    }

    @Test
    public void testCreate_invalidViewRole_rejectedNoRowInserted() {
        // mock 方法：名單裡的角色無效
        doThrow(new IllegalStateException("角色無效")).when(roleApi).validRoleList(any());
        AjReportSaveReqVO reqVO = newSaveReq("bad_role", EXCEL);
        reqVO.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope());
        reqVO.setViewRoleIds(Collections.singletonList(8L));

        // 呼叫，並斷言異常：建立失敗，沒有插入行
        assertThrows(IllegalStateException.class, () -> reportService.createReport(reqVO, ALL_TYPES));
        assertNull(reportMapper.selectMetaByCode("bad_role"));
    }

    @Test
    public void testCreate_listsWithoutViewScope_paramRequired() {
        // 只傳名單不傳 viewScope：既不預設為全部，也不預設為指定
        AjReportSaveReqVO reqVO = newSaveReq("no_scope", EXCEL);
        reqVO.setViewUserIds(Collections.singletonList(3L));

        assertServiceException(() -> reportService.createReport(reqVO, ALL_TYPES), AJ_PARAM_REQUIRED, "可見範圍");
        assertNull(reportMapper.selectMetaByCode("no_scope"));
        verifyNoInteractions(adminUserApi);
    }

    @Test
    public void testUpdate_listsWithoutViewScope_paramRequired_notWritten() {
        // mock 資料：指定範圍的報表，建立人 100 登入；只傳名單、不傳 viewScope，不沿用庫裡的值
        AjReportDO report = insertAssignReport("r1", EXCEL, "100", Arrays.asList(2L, 7L), Collections.<Long>emptyList());
        loginAs(100L);
        AjReportSaveReqVO reqVO = newUpdateReq(report, "想改的名稱");
        reqVO.setViewRoleIds(Collections.singletonList(3L));

        // 呼叫，並斷言異常：基本資訊、可見範圍都沒有寫入
        assertServiceException(() -> reportService.updateReport(reqVO, ALL_TYPES), AJ_PARAM_REQUIRED, "可見範圍");
        AjReportDO after = selectMeta(report.getId());
        assertEquals("名稱-r1", after.getName());
        assertEquals(0, after.getVersion());
        assertEquals(AjReportViewScopeEnum.ASSIGN.getScope(), after.getViewScope());
        assertEquals(Arrays.asList(2L, 7L), after.getViewUserIds());
        assertTrue(CollUtil.isEmpty(after.getViewRoleIds()));
    }

    @Test
    public void testUpdate_allThreeFieldsAbsent_scopeKept() {
        // mock 資料：指定範圍的報表，建立人 100 登入；三個欄位都不傳表示不修改
        AjReportDO report = insertAssignReport("r1", EXCEL, "100", Arrays.asList(2L, 7L), Collections.singletonList(3L));
        loginAs(100L);

        reportService.updateReport(newUpdateReq(report, "只改名稱"), ALL_TYPES);

        AjReportDO after = selectMeta(report.getId());
        assertEquals("只改名稱", after.getName());
        assertEquals(AjReportViewScopeEnum.ASSIGN.getScope(), after.getViewScope());
        assertEquals(Arrays.asList(2L, 7L), after.getViewUserIds());
        assertEquals(Collections.singletonList(3L), after.getViewRoleIds());
    }

    @Test
    public void testUpdate_explicitEmptyList_cleared() {
        // mock 資料：指定範圍的報表，建立人 100 登入；名單使用者 2、7，角色 3
        AjReportDO report = insertAssignReport("r1", EXCEL, "100", Arrays.asList(2L, 7L), Collections.singletonList(3L));
        loginAs(100L);
        // 準備引數：仍是指定，使用者名稱單隻留 2，角色名單顯式傳空
        AjReportSaveReqVO reqVO = newUpdateReq(report, "新名稱");
        reqVO.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope());
        reqVO.setViewUserIds(Collections.singletonList(2L));
        reqVO.setViewRoleIds(Collections.<Long>emptyList());

        // 呼叫
        reportService.updateReport(reqVO, ALL_TYPES);

        // 斷言：顯式的空名單落庫為空，清掉舊的角色
        AjReportDO after = selectMeta(report.getId());
        assertEquals(Collections.singletonList(2L), after.getViewUserIds());
        assertTrue(CollUtil.isEmpty(after.getViewRoleIds()));
        assertEquals(1, after.getVersion());
    }

    // ========== validateReportViewable：設計許可權與關閉狀態 ==========

    private AjReportDO viewableReport(String type, CommonStatusEnum status) {
        AjReportDO report = new AjReportDO().setCode("r").setName("n").setType(type).setViewScope(AjReportViewScopeEnum.ALL.getScope());
        report.setStatus(status.getStatus());
        return report;
    }

    @Test
    public void testViewable_designPermissionAndStatus() {
        // 大屏看 report:aj:dashboard:design，其它（Excel、Word、PDF）看 report:aj:document:design
        for (String type : new String[]{SCREEN, EXCEL, WORD, PDF}) {
            String design = SCREEN.equals(type) ? AJ_DASHBOARD_DESIGN : AJ_DOCUMENT_DESIGN;

            // 有設計許可權、開啟：可看，返回 true
            when(securityFrameworkService.hasPermission(design)).thenReturn(true);
            assertTrue(reportService.validateReportViewable(viewableReport(type, CommonStatusEnum.ENABLE)), type);
            // 有設計許可權、已關閉：仍可看（能設計的人看得到關閉的報表），返回 true
            assertTrue(reportService.validateReportViewable(viewableReport(type, CommonStatusEnum.DISABLE)), type);

            // 沒有設計許可權、開啟：可看，返回 false
            when(securityFrameworkService.hasPermission(design)).thenReturn(false);
            assertFalse(reportService.validateReportViewable(viewableReport(type, CommonStatusEnum.ENABLE)), type);
            // 沒有設計許可權、已關閉：按不存在處理
            AjReportDO closed = viewableReport(type, CommonStatusEnum.DISABLE);
            assertServiceException(() -> reportService.validateReportViewable(closed), AJ_REPORT_NOT_EXISTS);
        }
    }

    @Test
    public void testViewable_designPermissionIsPerDomain() {
        // 只有文件的設計許可權：不能當大屏的設計許可權（關閉的大屏仍然看不到）
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true);
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_DESIGN)).thenReturn(false);
        assertFalse(reportService.validateReportViewable(viewableReport(SCREEN, CommonStatusEnum.ENABLE)));
        assertServiceException(() -> reportService.validateReportViewable(viewableReport(SCREEN, CommonStatusEnum.DISABLE)),
                AJ_REPORT_NOT_EXISTS);
        assertTrue(reportService.validateReportViewable(viewableReport(EXCEL, CommonStatusEnum.DISABLE)));

        // 只有大屏的設計許可權：不能當文件的設計許可權
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(false);
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_DESIGN)).thenReturn(true);
        assertFalse(reportService.validateReportViewable(viewableReport(EXCEL, CommonStatusEnum.ENABLE)));
        assertServiceException(() -> reportService.validateReportViewable(viewableReport(WORD, CommonStatusEnum.DISABLE)),
                AJ_REPORT_NOT_EXISTS);
        assertTrue(reportService.validateReportViewable(viewableReport(SCREEN, CommonStatusEnum.DISABLE)));
    }

    @Test
    public void testViewable_stillChecksReadable() {
        // mock 資料：只指定使用者 100 可見的大屏；使用者 2 登入
        loginAs(2L);
        AjReportDO enabled = assignReport(SCREEN, "100", Collections.singletonList(100L), null);
        AjReportDO disabled = assignReport(SCREEN, "100", Collections.singletonList(100L), null);
        disabled.setStatus(CommonStatusEnum.DISABLE.getStatus());

        // 有設計許可權也要在可見範圍內
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_DESIGN)).thenReturn(true);
        assertServiceException(() -> reportService.validateReportViewable(enabled), AJ_REPORT_NO_ACCESS);
        assertServiceException(() -> reportService.validateReportViewable(disabled), AJ_REPORT_NO_ACCESS);
        // 沒有設計許可權：開啟的不在範圍內 -> 無訪問許可權；關閉的先按不存在處理（不暴露它的範圍）
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_DESIGN)).thenReturn(false);
        assertServiceException(() -> reportService.validateReportViewable(enabled), AJ_REPORT_NO_ACCESS);
        assertServiceException(() -> reportService.validateReportViewable(disabled), AJ_REPORT_NOT_EXISTS);

        // 在範圍內（名單使用者）：按設計許可權返回
        loginAs(100L);
        assertFalse(reportService.validateReportViewable(enabled));
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_DESIGN)).thenReturn(true);
        assertTrue(reportService.validateReportViewable(disabled));
    }

}
