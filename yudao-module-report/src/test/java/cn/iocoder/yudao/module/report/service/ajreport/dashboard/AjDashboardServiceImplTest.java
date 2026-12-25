package cn.iocoder.yudao.module.report.service.ajreport.dashboard;

import cn.hutool.core.io.IoUtil;
import cn.hutool.core.io.NullOutputStream;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.validation.ValidationUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.framework.xss.config.XssProperties;
import cn.iocoder.yudao.framework.xss.core.clean.JsoupXssCleaner;
import cn.iocoder.yudao.framework.xss.core.json.XssStringJsonDeserializer;
import cn.iocoder.yudao.module.infra.api.file.FileApi;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportViewScopeEnum;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardGetDataReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.permission.RoleApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.report.AjReportMapper;
import cn.iocoder.yudao.module.report.enums.ajreport.dashboard.AjDashboardFitModeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.framework.ajreport.core.util.AjDashboardImageUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.bo.AjDataSetDefinitionBO;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportService;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportServiceImpl;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareService;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.module.SimpleModule;
import jakarta.annotation.Resource;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.AdditionalAnswers;
import org.mockito.MockedStatic;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.AntPathMatcher;

import javax.sql.DataSource;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DASHBOARD_DESIGN;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DATA_SET_CREATE;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DATA_SET_QUERY;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DATA_SET_SCRIPT;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.*;

/**
 * {@link AjDashboardServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import({AjDashboardServiceImpl.class, AjReportServiceImpl.class, ValidationAutoConfiguration.class})
public class AjDashboardServiceImplTest extends BaseDbUnitTest {

    private static final String BG_URL = "http://files.test/bg.png";
    private static final String WIDGET_URL = "http://files.test/w.png";
    private static final String EVIL_URL = "http://evil.example/x.png";

    @Resource
    private AjDashboardServiceImpl dashboardService;
    @Resource
    private AjReportMapper reportMapper;
    @Resource
    private AjReportServiceImpl reportService;
    @Resource
    private DataSource dataSource;

    @MockitoBean
    private AjDataSetService dataSetService;
    @MockitoBean
    private FileApi fileApi;
    @MockitoBean
    private SecurityFrameworkService securityFrameworkService;
    @MockitoBean // 刪除報表時撤銷分享，用例裡驗證被呼叫
    private AjShareService shareService;
    // 報表可見範圍驗證、修改基本資訊時用到
    @MockitoBean
    private AdminUserApi adminUserApi;
    @MockitoBean
    private RoleApi roleApi;
    @MockitoBean
    private PermissionApi permissionApi;

    /**
     * 圖片下載：靜態方法，按測試用例打樁
     */
    private MockedStatic<AjDashboardImageUtils> imageUtilsMock;

    @BeforeEach
    public void setUp() {
        imageUtilsMock = mockStatic(AjDashboardImageUtils.class);
        // 原來隱含「後台不受限」的取數用例，需要顯式有大屏設計許可權；沒有設計許可權的用例自己改成 false
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_DESIGN)).thenReturn(true);
        // 登入取數必須帶報表編碼：取數用例預設用這張大屏報表（還沒有儲存過設計）
        insertReport(reportMapper, CHART_REPORT_CODE, SCREEN);
    }

    @AfterEach
    public void tearDown() {
        imageUtilsMock.close();
        SecurityContextHolder.clearContext();
    }

    /**
     * 按報表編碼統計報表行數，繞過邏輯刪除過濾
     */
    private int countRows(String reportCode, boolean deleted) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_report\""
                + " where \"code\" = ? and \"deleted\" = ?", Integer.class, reportCode, deleted);
    }

    /**
     * 模擬設計器：帶上詳情裡的版本號儲存
     */
    private JSONObject sampleObject(String reportCode, Integer version) {
        return sampleObject(reportCode).fluentPut("version", version);
    }

    // ========== 儲存、讀取 ==========

    private static JSONObject sampleObject(String reportCode) {
        return JSON.parseObject("{\"reportCode\":\"" + reportCode + "\","
                + "\"dashboard\":{\"title\":\"T\",\"width\":1920,\"height\":1080,\"backgroundColor\":\"#000\","
                + "\"backgroundImageUrl\":\"\",\"presetLine\":\"[]\",\"refreshSeconds\":0,\"fitMode\":1},"
                + "\"widgets\":["
                + "{\"type\":\"widget-text\",\"value\":{\"setup\":{\"a\":1},\"data\":{\"setCode\":\"s1\",\"chartType\":\"widget-barchart\"},"
                + "\"position\":{\"x\":1},\"collapse\":{\"c\":true}},\"options\":{\"k\":\"v\"}},"
                + "{\"type\":\"widget-empty\",\"value\":{}}]}");
    }

    @Test
    public void testSaveDashboard_create() {
        // mock 資料：登記大屏報表，還沒有儲存過設計
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        assertEquals(0, meta("scr").getVersion());
        assertNull(contentOf("scr"));

        // 呼叫，並斷言返回值：從未儲存過的大屏也用報表目前版本 0 儲存，返回新版本 1
        assertEquals(1, save(sampleObject("scr")));

        // 斷言：版本號加一，資料集登記由元件推導
        AjReportDO saved = meta("scr");
        assertEquals(1, saved.getVersion());
        assertEquals(Collections.singletonList("s1"), saved.getSetCodes());
        // 斷言：請求裡的設計內容原樣存在 content 裡，元件按順序，JSON 屬性原樣儲存
        assertEquals(designContent(sampleObject("scr")), contentOf("scr"));
        JSONObject content = contentJson("scr");
        assertEquals(new HashSet<>(Arrays.asList("dashboard", "widgets")), content.keySet());
        JSONObject dashboard = content.getJSONObject("dashboard");
        assertEquals("T", dashboard.getString("title"));
        assertEquals(1920, dashboard.getIntValue("width"));
        assertEquals(1080, dashboard.getIntValue("height"));
        assertEquals("#000", dashboard.getString("backgroundColor"));
        assertEquals(AjDashboardFitModeEnum.CONTAIN.getMode(), dashboard.getInteger("fitMode")); // 請求帶的適配方式原樣儲存
        JSONArray widgets = content.getJSONArray("widgets");
        assertEquals(2, widgets.size());
        assertEquals("widget-text", widgets.getJSONObject(0).getString("type"));
        assertEquals("widget-empty", widgets.getJSONObject(1).getString("type"));
        JSONObject value = widgets.getJSONObject(0).getJSONObject("value");
        assertEquals(new JSONObject().fluentPut("a", 1), value.getJSONObject("setup"));
        assertEquals(new JSONObject().fluentPut("x", 1), value.getJSONObject("position"));
        assertEquals(new JSONObject().fluentPut("c", true), value.getJSONObject("collapse"));
        assertEquals(new JSONObject().fluentPut("k", "v"), widgets.getJSONObject(0).getJSONObject("options"));

        // 斷言：經詳情讀回，編號、編碼、版本號在頂層，取報表行的；content 原樣是庫裡的內容
        AjDashboardDesignRespVO result = dashboardService.getDashboardDesign("scr");
        assertEquals(report.getId(), result.getReportId());
        assertEquals("scr", result.getReportCode());
        assertEquals(1, result.getVersion());
        assertEquals(contentOf("scr"), result.getContent());
    }

    @Test
    public void testSaveDashboard_emptyValueReadBackAsIs() {
        // mock 資料：登記大屏報表
        insertReport(reportMapper, "scr", SCREEN);

        // 呼叫
        save(sampleObject("scr"));

        // 斷言：第二個元件的 value 為空物件、options 為空：後端原樣讀回，不補空物件（預設值由前端 dashboardContent.ts 統一補）
        JSONObject widget = widgetsOf(readContent("scr")).getJSONObject(1);
        assertEquals("widget-empty", widget.getString("type"));
        assertEquals(new JSONObject(), widget.getJSONObject("value"));
        assertFalse(widget.containsKey("options"));
    }

    @Test
    public void testSaveDashboard_replacesWholeContent() {
        // mock 資料：儲存一次；另一個大屏也有內容
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        assertEquals(1, save(sampleObject("scr")));
        insertReport(reportMapper, "other", SCREEN);
        assertEquals(1, save(sampleObject("other")));
        String otherContent = contentOf("other");

        // 第二次儲存：只剩一個元件，標題改了
        JSONObject second = sampleObject("scr", 1);
        dashboardOf(second).put("title", "T2");
        second.put("widgets", new JSONArray(widgetsOf(second).subList(0, 1)));
        assertEquals(2, save(second));

        // 斷言：報表行被更新而不是新建，內容整體替換，其他大屏不受影響
        AjReportDO row = meta("scr");
        assertEquals(report.getId(), row.getId());
        assertEquals(2, row.getVersion());
        JSONObject content = readContent("scr");
        assertEquals("T2", dashboardOf(content).getString("title"));
        assertEquals(1, widgetsOf(content).size());
        assertEquals(1, countRows("scr", false));
        assertEquals(otherContent, contentOf("other"));
        assertEquals(1, meta("other").getVersion());
    }

    @Test
    public void testSaveDashboard_widgetOrderKept() {
        // mock 資料：登記大屏報表
        insertReport(reportMapper, "scr", SCREEN);
        // 準備引數：元件順序反過來儲存
        JSONObject object = sampleObject("scr");
        Collections.reverse(widgetsOf(object));

        // 呼叫
        save(object);

        // 斷言：讀回的元件順序與儲存時一致
        JSONArray widgets = widgetsOf(readContent("scr"));
        assertEquals("widget-empty", widgets.getJSONObject(0).getString("type"));
        assertEquals("widget-text", widgets.getJSONObject(1).getString("type"));
    }

    @Test
    public void testSaveDashboard_versionRequired() {
        // mock 資料：登記大屏報表，請求帶著報表編號
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        JSONObject noVersion = sampleObject("scr").fluentPut("reportId", report.getId());

        // 呼叫，並斷言異常：頂層沒有版本號；dashboard 裡的版本號不作數
        assertServiceException(() -> dashboardService.designDashboard(designReq(noVersion)), AJ_REPORT_VERSION_REQUIRED);
        dashboardOf(noVersion).put("version", 0);
        assertServiceException(() -> dashboardService.designDashboard(designReq(noVersion)), AJ_REPORT_VERSION_REQUIRED);
        assertNull(contentOf("scr"));
        assertEquals(0, meta("scr").getVersion());

        // 頂層 version
        noVersion.put("version", 0);
        assertEquals(1, dashboardService.designDashboard(designReq(noVersion)));
    }

    @Test
    public void testSaveDashboard_reportIdMismatch() {
        // mock 資料：登記大屏報表
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        JSONObject object = sampleObject("scr", 0);

        // 呼叫，並斷言異常：沒帶 reportId
        assertServiceException(() -> dashboardService.designDashboard(designReq(object)), AJ_REPORT_NOT_EXISTS);
        // 與庫裡不一致
        object.put("reportId", report.getId() + 1000);
        assertServiceException(() -> dashboardService.designDashboard(designReq(object)), AJ_REPORT_NOT_EXISTS);
        // 斷言：沒有落庫
        assertNull(contentOf("scr"));
        assertEquals(0, meta("scr").getVersion());
        // 帶對了可以儲存
        object.put("reportId", report.getId());
        assertEquals(1, dashboardService.designDashboard(designReq(object)));
    }

    @Test
    public void testSaveDashboard_versionConflict_staleVersion() {
        // mock 資料：登記報表，已儲存過一次（版本 1）
        insertReport(reportMapper, "scr", SCREEN);
        save(sampleObject("scr"));
        // 兩個人都開啟了版本 1：先儲存的成功，後儲存的衝突，且不改動已儲存的內容
        JSONObject first = sampleObject("scr", 1);
        dashboardOf(first).put("title", "先儲存");
        assertEquals(2, save(first));
        JSONObject stale = sampleObject("scr", 1);
        dashboardOf(stale).put("title", "後儲存");
        stale.put("widgets", new JSONArray(widgetsOf(stale).subList(0, 1)));

        // 呼叫，並斷言異常：帶舊版本號儲存，衝突
        assertServiceException(() -> save(stale), AJ_DATA_VERSION_CONFLICT);

        // 斷言：第一個人儲存的內容沒有被覆蓋
        JSONObject content = readContent("scr");
        assertEquals("先儲存", dashboardOf(content).getString("title"));
        assertEquals(2, dashboardService.getDashboardDesign("scr").getVersion());
        assertEquals(2, widgetsOf(content).size());
        // 帶著儲存返回的新版本號可以繼續儲存
        assertEquals(3, save(sampleObject("scr", 2)));
    }

    @Test
    public void testSaveDashboard_versionConflict_firstSaveRace() {
        // mock 資料：登記報表，還沒有儲存過設計
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        // 兩個人開啟時都還沒有設計（版本 0）：先儲存的成功，後儲存的衝突
        JSONObject first = sampleObject("scr", 0).fluentPut("reportId", report.getId());
        JSONObject late = sampleObject("scr", 0).fluentPut("reportId", report.getId());
        dashboardOf(late).put("title", "後儲存");
        assertEquals(1, dashboardService.designDashboard(designReq(first)));

        // 呼叫，並斷言異常：後到的儲存衝突
        assertServiceException(() -> dashboardService.designDashboard(designReq(late)), AJ_DATA_VERSION_CONFLICT);

        // 斷言：仍然只有一行，內容是先儲存的，版本號只加了一次
        assertEquals(1, countRows("scr", false));
        assertEquals("T", dashboardOf(readContent("scr")).getString("title"));
        assertEquals(1, meta("scr").getVersion());
    }

    @Test
    public void testSaveDashboard_oldPageRejectedAfterDeleteAndRecreate() {
        // mock 資料：儲存大屏（版本 1）；設計器開啟時帶著舊報表的編號和版本號
        AjReportDO old = insertReport(reportMapper, "scr", SCREEN);
        assertEquals(1, save(sampleObject("scr")));
        JSONObject stale = sampleObject("scr", 1).fluentPut("reportId", old.getId());
        JSONObject sameVersion = sampleObject("scr", 0).fluentPut("reportId", old.getId());
        // 頁面開啟後，報表被刪除，同編碼重建
        reportService.deleteReport(old.getId(), AjReportTypeEnum.SCREEN_TYPES);
        verify(shareService).deleteShareListByReportCode("scr");
        AjReportDO recreated = insertReport(reportMapper, "scr", SCREEN);
        assertNotEquals(old.getId(), recreated.getId());

        // 呼叫，並斷言異常：舊頁面（舊 reportId）儲存被拒，即使版本號碰巧與新報表一致也一樣
        assertServiceException(() -> dashboardService.designDashboard(designReq(stale)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> dashboardService.designDashboard(designReq(sameVersion)), AJ_REPORT_NOT_EXISTS);

        // 斷言：新報表沒有被寫入；帶新報表編號的頁面可以儲存
        assertNull(contentOf("scr"));
        assertEquals(0, meta("scr").getVersion());
        JSONObject fresh = sampleObject("scr", 0).fluentPut("reportId", recreated.getId());
        assertEquals(1, dashboardService.designDashboard(designReq(fresh)));
    }

    @Test
    public void testSaveDashboard_copiedDashboardCanBeSaved() {
        // mock 資料：儲存帶適配方式的大屏，再複製報表
        AjReportDO source = insertReport(reportMapper, "scr", SCREEN);
        JSONObject object = sampleObject("scr");
        dashboardOf(object).put("fitMode", AjDashboardFitModeEnum.HEIGHT.getMode());
        assertEquals(1, save(object));
        AjReportCopyReqVO copyReq = new AjReportCopyReqVO();
        copyReq.setId(source.getId());
        copyReq.setCode("scr_copy");
        copyReq.setName("副本");
        Long copyId = reportService.copyReport(copyReq, AjReportTypeEnum.SCREEN_TYPES);

        // 斷言：副本有內容和資料集登記，版本 0
        AjReportDO copy = meta("scr_copy");
        assertEquals(0, copy.getVersion());
        assertEquals(Collections.singletonList("s1"), copy.getSetCodes());
        assertEquals(contentOf("scr"), contentOf("scr_copy"));
        AjDashboardDesignRespVO detail = dashboardService.getDashboardDesign("scr_copy");
        assertEquals(copyId, detail.getReportId());
        assertEquals(0, detail.getVersion());
        assertEquals(2, widgetsOf(readContent("scr_copy")).size());

        // 呼叫：複製出的大屏（有內容、版本 0）可以儲存；適配方式取儲存請求裡的（等比居中），不取原內容
        JSONObject copySave = sampleObject("scr_copy", 0).fluentPut("reportId", copyId);
        dashboardOf(copySave).put("title", "副本標題");
        assertEquals(1, dashboardService.designDashboard(designReq(copySave)));

        // 斷言：副本已更新，源大屏不受影響
        JSONObject copyDashboard = dashboardOf(readContent("scr_copy"));
        assertEquals("副本標題", copyDashboard.getString("title"));
        assertEquals(AjDashboardFitModeEnum.CONTAIN.getMode(), copyDashboard.getInteger("fitMode"));
        assertEquals("T", dashboardOf(readContent("scr")).getString("title"));
        assertEquals(1, meta("scr").getVersion());
    }

    @Test
    public void testSaveDashboard_staleAfterUpdateReportInfo() {
        // mock 資料：已儲存設計的報表（版本 1）和從未儲存設計的報表（版本 0）；設計器各自開啟
        AjReportDO designed = insertReport(reportMapper, "scr", SCREEN);
        save(sampleObject("scr"));
        AjReportDO empty = insertReport(reportMapper, "scr2", SCREEN);
        JSONObject designedPage = sampleObject("scr", 1).fluentPut("reportId", designed.getId());
        JSONObject emptyPage = sampleObject("scr2", 0).fluentPut("reportId", empty.getId());

        // 呼叫：另一個人修改兩張報表的基本資訊，版本號各加一
        reportService.updateReport(updateInfoReq(designed.getId(), "scr", 1), AjReportTypeEnum.SCREEN_TYPES);
        reportService.updateReport(updateInfoReq(empty.getId(), "scr2", 0), AjReportTypeEnum.SCREEN_TYPES);
        assertEquals(2, meta("scr").getVersion());
        assertEquals(1, meta("scr2").getVersion());

        // 斷言：兩個舊頁面儲存都衝突，內容沒有被改動
        assertServiceException(() -> dashboardService.designDashboard(designReq(designedPage)), AJ_DATA_VERSION_CONFLICT);
        assertServiceException(() -> dashboardService.designDashboard(designReq(emptyPage)), AJ_DATA_VERSION_CONFLICT);
        assertEquals("T", dashboardOf(readContent("scr")).getString("title"));
        assertNull(contentOf("scr2"));
        // 重新開啟（取詳情裡新的版本號）後可以儲存；從未儲存過設計的報表用它目前的版本號 1
        assertEquals(3, save(sampleObject("scr", dashboardService.getDashboardDesign("scr").getVersion())));
        assertEquals(2, save(sampleObject("scr2", dashboardService.getDashboardDesign("scr2").getVersion())));
    }

    private static AjReportSaveReqVO updateInfoReq(Long id, String code, Integer version) {
        AjReportSaveReqVO reqVO = new AjReportSaveReqVO();
        reqVO.setId(id);
        reqVO.setCode(code);
        reqVO.setName("新名稱-" + code);
        reqVO.setType(SCREEN);
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        reqVO.setVersion(version);
        return reqVO;
    }

    @Test
    public void testSaveDashboard_contentStoredAsIs() {
        // 設計內容由設計器決定：自定義欄位（含元件、元件值上的）原樣儲存，後端不過濾、不補預設、不合並請求頂層的編號、版本號
        // mock 資料：登記大屏報表
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        String content = "{\"dashboard\":{\"title\":\"T\",\"custom\":{\"theme\":\"dark\"},\"id\":12345},"
                + "\"widgets\":[{\"type\":\"widget-text\",\"ext\":[1,2],\"value\":{\"setup\":{\"a\":1},\"widgetId\":\"w1\","
                + "\"data\":{\"dynamicData\":{\"setCode\":\"s1\"}}}}],\"designerVersion\":2}";

        // 呼叫
        assertEquals(1, dashboardService.designDashboard(designReq(report.getId(), "scr", 0, content)));

        // 斷言：庫裡、登入詳情、匿名分享都是請求裡的原文；編號、版本號只在詳情頂層，取報表行
        assertEquals(content, contentOf("scr"));
        AjDashboardDesignRespVO result = dashboardService.getDashboardDesign("scr");
        assertEquals(content, result.getContent());
        assertEquals(report.getId(), result.getReportId());
        assertEquals(1, result.getVersion());
        assertEquals(content, dashboardService.getDashboardForShare(report.getId()).getContent());
        // 資料集登記照常從元件讀出
        assertEquals(Collections.singletonList("s1"), meta("scr").getSetCodes());
    }

    @Test
    public void testSaveDashboard_contentNotJsonObject() {
        // 設計內容不是 JSON 物件時拒絕：資料集登記要能讀出元件；不寫入，版本號不變
        // mock 資料：登記大屏報表
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);

        // 呼叫，並斷言異常
        for (String content : new String[]{"not json", "[1,2]", "123", "null", "{\"dashboard\":", "{}x"}) {
            assertServiceException(() -> dashboardService.designDashboard(designReq(report.getId(), "scr", 0, content)),
                    AJ_DASHBOARD_CONTENT_INVALID);
        }
        assertNull(contentOf("scr"));
        assertEquals(0, meta("scr").getVersion());

        // 呼叫：是 JSON 物件但元件結構不認識（沒有 widgets、widgets 不是陣列、元件或元件值不是物件）時照常儲存，不登記資料集
        assertEquals(1, dashboardService.designDashboard(designReq(report.getId(), "scr", 0, "{\"dashboard\":{}}")));
        assertEquals(2, dashboardService.designDashboard(designReq(report.getId(), "scr", 1, "{\"widgets\":{}}")));
        assertEquals(3, dashboardService.designDashboard(designReq(report.getId(), "scr", 2,
                "{\"widgets\":[1,\"x\",null,{\"value\":[]},{\"value\":{\"data\":\"s1\"}}]}")));
        assertTrue(meta("scr").getSetCodes().isEmpty());
    }

    @Test
    public void testSaveDashboard_linkageByWidgetId() {
        // mock 資料
        // 聯動配置在 setup.componentLinkage 裡，按元件的 setup.widgetId 關聯：整體儲存兩次後仍然有效
        insertReport(reportMapper, "scr", SCREEN);
        JSONObject object = JSON.parseObject("{\"reportCode\":\"scr\",\"dashboard\":{\"title\":\"T\"},\"widgets\":["
                + "{\"type\":\"widget-select\",\"value\":{\"setup\":{\"widgetId\":\"w-src\",\"componentLinkage\":"
                + "[{\"widgetId\":\"w-dst\",\"paramsConfig\":[{\"originKey\":\"value\",\"targetKey\":\"area\"}]}]}}},"
                + "{\"type\":\"widget-barchart\",\"value\":{\"setup\":{\"widgetId\":\"w-dst\"},"
                + "\"data\":{\"dataType\":\"dynamicData\",\"dynamicData\":{\"setCode\":\"s1\"}}}}]}");
        // 呼叫：儲存兩次
        assertEquals(1, save(object));
        object.put("version", 1);
        assertEquals(2, save(object));

        // 斷言：聯動配置按 widgetId 關聯，重新儲存後仍然有效
        JSONArray widgets = widgetsOf(readContent("scr"));
        JSONObject linkage = setupOf(widgets, 0).getJSONArray("componentLinkage").getJSONObject(0);
        assertEquals("w-dst", linkage.getString("widgetId"));
        assertEquals("area", linkage.getJSONArray("paramsConfig").getJSONObject(0).getString("targetKey"));
        assertEquals("w-dst", setupOf(widgets, 1).getString("widgetId"));
        // 資料集引用來自 dynamicData
        assertEquals(Collections.singletonList("s1"), meta("scr").getSetCodes());
    }

    @Test
    public void testSaveDashboard_setCodesDerivedFromWidgets() {
        // mock 資料：登記大屏報表
        insertReport(reportMapper, "scr", SCREEN);
        // 準備引數：各種形態的元件資料
        JSONObject object = JSON.parseObject("{\"reportCode\":\"scr\",\"dashboard\":{\"title\":\"T\"},\"widgets\":["
                // 先取 dynamicData.setCode，頂層 setCode 被忽略
                + "{\"type\":\"w1\",\"value\":{\"data\":{\"setCode\":\"ignored\",\"dynamicData\":{\"setCode\":\"d1\"}}}},"
                // 只有頂層 setCode：含逗號的編碼原樣
                + "{\"type\":\"w2\",\"value\":{\"data\":{\"setCode\":\"a,b\"}}},"
                // dynamicData.setCode 為空白時回退頂層
                + "{\"type\":\"w3\",\"value\":{\"data\":{\"setCode\":\"top\",\"dynamicData\":{\"setCode\":\" \"}}}},"
                // 重複
                + "{\"type\":\"w4\",\"value\":{\"data\":{\"dynamicData\":{\"setCode\":\"d1\"}}}},"
                // 空串、不是字串、沒有 value、更深一層的不計
                + "{\"type\":\"w5\",\"value\":{\"data\":{\"setCode\":\"\"}}},"
                + "{\"type\":\"w6\",\"value\":{\"data\":{\"setCode\":123}}},"
                + "{\"type\":\"w7\"},"
                + "{\"type\":\"w8\",\"value\":{\"data\":{\"nested\":{\"setCode\":\"s9\"}}}}]}");

        // 呼叫
        assertEquals(1, save(object));

        // 斷言：登記按元件順序去重，含逗號的編碼原樣往返
        List<String> expected = Arrays.asList("d1", "a,b", "top");
        assertEquals(expected, meta("scr").getSetCodes());

        // 呼叫：再儲存，只剩一個元件、一個沒有引用資料集的元件
        JSONObject second = sampleObject("scr", 1);
        second.put("widgets", JSONArray.of(widgetsOf(object).get(1), widgetsOf(object).get(6)));
        assertEquals(2, save(second));
        // 斷言：登記隨之更新
        assertEquals(Collections.singletonList("a,b"), meta("scr").getSetCodes());
        // 呼叫：所有元件都沒有引用資料集
        second = sampleObject("scr", 2);
        second.put("widgets", JSONArray.of(widgetsOf(object).get(6)));
        assertEquals(3, save(second));
        // 斷言：登記清空
        assertTrue(meta("scr").getSetCodes().isEmpty());
    }

    @Test
    public void testSaveDashboard_largeContentOver16MiB() {
        // 大屏沒有新增的容量限額：序列化後超過 16 MiB 也能儲存並完整讀回（content 列不帶長度）
        // mock 資料：登記大屏報表
        insertReport(reportMapper, "big_scr", SCREEN);
        // 準備引數：一個元件的屬性裡有 17 MiB 的字串
        String big = StrUtil.repeat('x', 17 * 1024 * 1024);
        JSONObject object = sampleObject("big_scr");
        setupOf(widgetsOf(object), 0).put("big", big);

        // 呼叫
        assertEquals(1, save(object));

        // 斷言：庫裡的內容超過 16 MiB，完整讀回
        assertTrue(contentOf("big_scr").length() > 16 * 1024 * 1024);
        JSONArray widgets = widgetsOf(readContent("big_scr"));
        assertEquals(2, widgets.size());
        assertTrue(big.equals(setupOf(widgets, 0).getString("big")));
        assertEquals(1, setupOf(widgets, 0).getIntValue("a"));

        // 呼叫：很多元件拼出 17 MiB 以上（1800 個，每個約 10 KiB 的屬性），覆蓋儲存
        JSONObject many = sampleObject("big_scr", 1);
        String chunk = StrUtil.repeat('y', 10 * 1024);
        JSONArray manyWidgets = new JSONArray();
        for (int i = 0; i < 1800; i++) {
            manyWidgets.add(new JSONObject().fluentPut("type", "widget-text").fluentPut("value",
                    new JSONObject().fluentPut("setup", new JSONObject().fluentPut("i", i).fluentPut("text", chunk))));
        }
        many.put("widgets", manyWidgets);
        assertEquals(2, save(many));
        assertTrue(contentOf("big_scr").length() > 16 * 1024 * 1024);
        JSONArray readBack = widgetsOf(readContent("big_scr"));
        assertEquals(1800, readBack.size());
        assertEquals(1799, setupOf(readBack, 1799).getIntValue("i"));
        assertTrue(chunk.equals(setupOf(readBack, 1799).getString("text")));
    }

    @Test
    public void testDeleteReport_thenRecreate_noOldDashboard() {
        // mock 資料
        // 報表刪除後同編碼重建：讀不到舊大屏，可以重新首次儲存
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        save(sampleObject("scr"));
        reportService.deleteReport(report.getId(), AjReportTypeEnum.SCREEN_TYPES);
        assertEquals(1, countRows("scr", true));

        // mock 資料：同編碼重建報表
        AjReportDO recreated = insertReport(reportMapper, "scr", SCREEN);

        // 呼叫，並斷言：讀不到舊設計（content 為空，版本號是新報表的 0），可以重新首次儲存
        AjDashboardDesignRespVO empty = dashboardService.getDashboardDesign("scr");
        assertNull(empty.getContent());
        assertEquals(recreated.getId(), empty.getReportId());
        assertEquals(0, empty.getVersion());
        assertNull(meta("scr").getSetCodes()); // 新報表沒有登記
        assertServiceException(() -> dashboardService.exportDashboard("scr", 1), AJ_DASHBOARD_NOT_DESIGNED);
        JSONObject object = sampleObject("scr");
        object.put("widgets", new JSONArray(widgetsOf(object).subList(0, 1)));
        assertEquals(1, save(object));
        assertEquals(1, widgetsOf(readContent("scr")).size());
        assertEquals(1, countRows("scr", false));
    }

    @Test
    public void testSaveDashboard_deletedReportNotExists() {
        // mock 資料：報表已被邏輯刪除
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        reportService.deleteReport(report.getId(), AjReportTypeEnum.SCREEN_TYPES);
        // 呼叫，並斷言異常
        assertServiceException(() -> save(sampleObject("scr")), AJ_REPORT_NOT_EXISTS);
    }

    @Test
    public void testSaveDashboard_validation() {
        // 呼叫，並斷言異常：依次驗證報表不存在、報表型別不是大屏，失敗時不落庫
        // 報表不存在
        assertServiceException(() -> save(sampleObject("none")), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> save(sampleObject("")), AJ_REPORT_NOT_EXISTS);
        // 型別不是大屏
        insertReport(reportMapper, "xls", EXCEL);
        assertServiceException(() -> save(sampleObject("xls")),
                AJ_DASHBOARD_REPORT_TYPE_INVALID, "xls");
        // 驗證失敗不留下任何資料
        assertNull(contentOf("xls"));
        assertEquals(0, meta("xls").getVersion());
        assertNull(meta("none"));
    }

    @Test
    public void testDesignReqVO_validation() {
        // 呼叫，並斷言
        // 儲存介面的必填由 VO 的驗證註解負責（Controller 上 @Valid）：報表編號、編碼、設計內容；設計內容裡的欄位不做驗證
        ValidationUtils.validate(designReq(sampleObject("scr", 0).fluentPut("reportId", 1L)));
        ValidationUtils.validate(designReq(1L, StrUtil.repeat('a', 50), 0, "{}"));
        assertViolation(designReq(null, "scr", 0, "{}"), "報表編號不能為空");
        assertViolation(designReq(1L, "", 0, "{}"), "報表編碼不能為空");
        assertViolation(designReq(1L, StrUtil.repeat('a', 51), 0, "{}"), "報表編碼長度不能超過 50");
        assertViolation(designReq(1L, "scr", 0, null), "設計內容不能為空");
        assertViolation(designReq(1L, "scr", 0, " "), "設計內容不能為空");
        // 設計內容裡的超長標題、預設或不認識的適配方式都不攔
        JSONObject free = sampleObject("scr", 0).fluentPut("reportId", 1L);
        dashboardOf(free).put("title", StrUtil.repeat('t', 255));
        dashboardOf(free).remove("fitMode");
        ValidationUtils.validate(designReq(free));
        dashboardOf(free).put("fitMode", 9);
        ValidationUtils.validate(designReq(free));
    }

    private static void assertViolation(AjDashboardDesignReqVO object, String message) {
        ConstraintViolationException ex = assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(object));
        assertEquals(1, ex.getConstraintViolations().size());
        assertEquals(message, ex.getConstraintViolations().iterator().next().getMessage());
    }

    @Test
    public void testGetDashboard_notExists_returnsEmptyObject() {
        // 呼叫，並斷言：報表不存在返回空物件（沒有報表編號，設計器據此不允許儲存）
        AjDashboardDesignRespVO none = dashboardService.getDashboardDesign("none");
        assertNull(none.getReportId());
        assertNull(none.getReportCode());
        assertNull(none.getVersion());
        assertNull(none.getContent());
        assertNull(dashboardService.getDashboardForShare(9999L).getReportId());

        // mock 資料：型別不是大屏的報表
        insertReport(reportMapper, "xls", EXCEL);
        // 呼叫，並斷言：同樣返回空物件
        assertNull(dashboardService.getDashboardDesign("xls").getReportId());
        assertNull(dashboardService.getDashboardDesign("xls").getReportCode());
        assertNull(dashboardService.getDashboardForShare(meta("xls").getId()).getReportId());
    }

    @Test
    public void testGetDashboard_neverDesigned_hasReportInfoAndNullContent() {
        // mock 資料：登記報表，但還沒有儲存設計
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);

        // 呼叫，並斷言：頂層始終有 reportId、reportCode、version（新建為 0），content 為 null
        for (AjDashboardDesignRespVO result : Arrays.asList(dashboardService.getDashboardDesign("scr"),
                dashboardService.getDashboardForShare(meta("scr").getId()))) {
            assertEquals(report.getId(), result.getReportId());
            assertEquals("scr", result.getReportCode());
            assertEquals(0, result.getVersion());
            assertNull(result.getContent());
        }
    }

    @Test
    public void testGetDashboard_success() {
        // mock 資料：儲存大屏
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        save(sampleObject("scr"));

        // 呼叫
        AjDashboardDesignRespVO result = dashboardService.getDashboardDesign("scr");

        // 斷言：元資訊在頂層，content 原樣是庫裡的 {dashboard, widgets}
        assertEquals(report.getId(), result.getReportId());
        assertEquals("scr", result.getReportCode());
        assertEquals(1, result.getVersion());
        assertEquals(contentOf("scr"), result.getContent());
        JSONObject content = readContent("scr");
        assertEquals("T", dashboardOf(content).getString("title"));
        JSONArray widgets = widgetsOf(content);
        assertEquals(2, widgets.size());
        assertEquals("widget-text", widgets.getJSONObject(0).getString("type"));
        assertEquals(1, setupOf(widgets, 0).getIntValue("a"));
        assertEquals("s1", widgets.getJSONObject(0).getJSONObject("value").getJSONObject("data").getString("setCode"));
        assertEquals("v", widgets.getJSONObject(0).getJSONObject("options").getString("k"));
        // 匿名分享讀到同樣的內容
        AjDashboardDesignRespVO shared = dashboardService.getDashboardForShare(meta("scr").getId());
        assertEquals(JsonUtils.toJsonString(result), JsonUtils.toJsonString(shared));
    }

    @Test
    public void testGetDashboard_closedReport_needsDesignPermission() {
        // mock 資料：儲存大屏後關閉
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        save(sampleObject("scr"));
        reportMapper.updateById(new AjReportDO().setId(report.getId()).setStatus(CommonStatusEnum.DISABLE.getStatus()));

        // 呼叫，並斷言異常：沒有設計許可權的人看關閉的大屏按不存在
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_DESIGN)).thenReturn(false);
        assertServiceException(() -> dashboardService.getDashboardDesign("scr"), AJ_REPORT_NOT_EXISTS);
        // 有設計許可權的人還能看
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_DESIGN)).thenReturn(true);
        assertEquals("T", dashboardOf(readContent("scr")).getString("title"));
        // 匿名分享入口不做登入驗證（關閉時的分享不可存取由分享訪問服務負責）
        assertEquals("T", dashboardOf(readShareContent(meta("scr").getId())).getString("title"));
    }

    @Test
    public void testGetDashboard_viewScopeAssign_noAccess() {
        // mock 資料：儲存大屏，可見範圍指定使用者 100
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        save(sampleObject("scr"));
        reportMapper.updateById(new AjReportDO().setId(report.getId()).setViewScope(AjReportViewScopeEnum.ASSIGN.getScope())
                .setViewUserIds(Arrays.asList(100L)));

        // 呼叫，並斷言異常：範圍外的登入使用者、沒有登入使用者都被拒
        login(200L);
        assertServiceException(() -> dashboardService.getDashboardDesign("scr"), AJ_REPORT_NO_ACCESS);
        SecurityContextHolder.clearContext();
        assertServiceException(() -> dashboardService.getDashboardDesign("scr"), AJ_REPORT_NO_ACCESS);
        // 範圍內的使用者可以
        login(100L);
        assertEquals("T", dashboardOf(readContent("scr")).getString("title"));
        // 匿名分享入口不看可見範圍
        SecurityContextHolder.clearContext();
        assertEquals("T", dashboardOf(readShareContent(meta("scr").getId())).getString("title"));
    }

    @Test
    public void testGetDashboard_jacksonJsonShape() {
        // 介面走 Jackson：請求的 content 是 JSON 串，繫結後原樣不變；響應頂層元資訊照常輸出，content 是 JSON 串
        // mock 資料：登記報表，儲存按 Jackson 解析出來的請求
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        String designContent = "{\"dashboard\":{\"title\":\"T\",\"backgroundImageUrl\":\"/bg.png\"},"
                + "\"widgets\":[{\"type\":\"widget-text\",\"value\":{\"setup\":{\"a\":1,\"n\":{\"b\":[1,2]}}},"
                + "\"options\":{\"k\":\"v\"}}]}";
        AjDashboardDesignReqVO request = JsonUtils.parseObject(JsonUtils.toJsonString(
                designReq(report.getId(), "scr", 0, designContent)), AjDashboardDesignReqVO.class);
        assertEquals(designContent, request.getContent());
        assertEquals(1, dashboardService.designDashboard(request));

        // 呼叫：按介面方式用 Jackson 序列化讀取結果
        JSONObject json = JSON.parseObject(JsonUtils.toJsonString(dashboardService.getDashboardDesign("scr")));
        // 斷言：頂層只有報表編號、編碼、版本號和 content，content 裡是動態 JSON
        assertEquals(new HashSet<>(Arrays.asList("reportId", "reportCode", "version", "content")), json.keySet());
        assertNotNull(json.get("reportId"));
        assertEquals("scr", json.getString("reportCode"));
        assertEquals(1, json.getIntValue("version"));
        JSONObject content = JSON.parseObject(json.getString("content"));
        JSONObject dashboard = content.getJSONObject("dashboard");
        assertEquals("/bg.png", dashboard.getString("backgroundImageUrl"));
        JSONObject widget = content.getJSONArray("widgets").getJSONObject(0);
        assertEquals("widget-text", widget.getString("type"));
        assertEquals(2, widget.getJSONObject("value").getJSONObject("setup").getJSONObject("n").getJSONArray("b").getIntValue(1));
        assertEquals("v", widget.getJSONObject("options").getString("k"));
    }

    // ========== 適配方式 ==========

    @Test
    public void testSaveDashboard_fitModeSavedReadAndCopied() {
        // mock 資料：登記大屏報表
        AjReportDO source = insertReport(reportMapper, "scr", SCREEN);
        JSONObject object = sampleObject("scr");
        dashboardOf(object).put("fitMode", AjDashboardFitModeEnum.HEIGHT.getMode());

        // 呼叫：儲存帶適配方式的大屏
        save(object);

        // 斷言：作為普通欄位按整數存進內容、回讀；複製報表時隨內容一起復制
        assertEquals(3, contentJson("scr").getJSONObject("dashboard").getIntValue("fitMode"));
        assertEquals(3, dashboardOf(readContent("scr")).getIntValue("fitMode"));
        AjReportCopyReqVO copyReq = new AjReportCopyReqVO();
        copyReq.setId(source.getId());
        copyReq.setCode("scr_copy");
        copyReq.setName("副本");
        reportService.copyReport(copyReq, AjReportTypeEnum.SCREEN_TYPES);
        assertEquals(3, dashboardOf(readContent("scr_copy")).getIntValue("fitMode"));

        // 呼叫：再儲存，改成拉伸鋪滿
        JSONObject update = sampleObject("scr", 1);
        dashboardOf(update).put("fitMode", AjDashboardFitModeEnum.FILL.getMode());
        save(update);
        // 斷言：按請求裡的值覆蓋，不沿用原值
        assertEquals(AjDashboardFitModeEnum.FILL.getMode(), contentJson("scr").getJSONObject("dashboard").getInteger("fitMode"));
        assertEquals(AjDashboardFitModeEnum.FILL.getMode(), dashboardOf(readContent("scr")).getInteger("fitMode"));
    }

    @Test
    public void testSaveDashboard_fitModeAsIs() {
        // 適配方式由設計器顯式帶上：儲存不驗證、不兜底，原樣存取
        // mock 資料：登記大屏報表
        insertReport(reportMapper, "scr", SCREEN);

        // 呼叫：不帶適配方式儲存
        JSONObject noFitMode = sampleObject("scr");
        dashboardOf(noFitMode).remove("fitMode");
        assertEquals(1, save(noFitMode));
        // 斷言：不補預設值
        assertFalse(contentJson("scr").getJSONObject("dashboard").containsKey("fitMode"));
        assertFalse(dashboardOf(readContent("scr")).containsKey("fitMode"));

        // 呼叫：帶不認識的取值儲存
        JSONObject unknown = sampleObject("scr", 1);
        dashboardOf(unknown).put("fitMode", 9);
        assertEquals(2, save(unknown));
        // 斷言：原樣儲存
        assertEquals(9, dashboardOf(readContent("scr")).getIntValue("fitMode"));
    }

    @Test
    public void testExportThenImport_fitMode() throws IOException {
        // mock 資料：儲存寬度自適應的大屏；目標報表已有拉伸鋪滿的大屏
        insertReport(reportMapper, "scr", SCREEN);
        JSONObject object = sampleObject("scr");
        dashboardOf(object).put("fitMode", AjDashboardFitModeEnum.FLUID.getMode());
        save(object);
        insertReport(reportMapper, "target", SCREEN);
        JSONObject target = sampleObject("target");
        dashboardOf(target).put("fitMode", AjDashboardFitModeEnum.FILL.getMode());
        save(target);

        // 呼叫：匯出（包含資料集）
        Map<String, byte[]> exported = readZip(dashboardService.exportDashboard("scr", 1));
        // 斷言：dashboard.json 的 dashboard 裡帶整數的 fitMode
        String top = exported.keySet().iterator().next().split("/")[0];
        byte[] dashboardJson = exported.get(top + "/dashboard.json");
        assertEquals(5, JSON.parseObject(new String(dashboardJson, StandardCharsets.UTF_8))
                .getJSONObject("dashboard").get("fitMode"));

        // 呼叫：匯入到目標報表
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", dashboardJson);
        dashboardService.importDashboard("target", zipFile(entries));
        // 斷言：覆蓋為檔案裡的適配方式
        assertEquals(5, dashboardOf(readContent("target")).getIntValue("fitMode"));

        // 呼叫：匯入不帶適配方式的檔案
        entries.put("top/dashboard.json", utf8("{\"dashboard\":{\"title\":\"匯入的\"},\"widgets\":[]}"));
        dashboardService.importDashboard("target", zipFile(entries));
        // 斷言：同儲存，原樣寫入，不補預設值
        assertEquals("匯入的", contentJson("target").getJSONObject("dashboard").getString("title"));
        assertFalse(contentJson("target").getJSONObject("dashboard").containsKey("fitMode"));

        // 呼叫：匯入適配方式不認識的檔案
        entries.put("top/dashboard.json", utf8("{\"dashboard\":{\"title\":\"匯入的\",\"fitMode\":9},\"widgets\":[]}"));
        dashboardService.importDashboard("target", zipFile(entries));
        // 斷言：同儲存，不驗證，原樣寫入
        assertEquals(9, contentJson("target").getJSONObject("dashboard").getIntValue("fitMode"));
    }

    // ========== 取數 ==========

    private void mockData(String setCode, JSONObject... rows) {
        when(dataSetService.getDataSetDataPage(eq(setCode), any())).thenReturn(new PageResult<>(Arrays.asList(rows), (long) rows.length));
    }

    private static JSONObject row(Object... kv) {
        JSONObject row = new JSONObject();
        for (int i = 0; i < kv.length; i += 2) {
            row.put((String) kv[i], kv[i + 1]);
        }
        return row;
    }

    private static AjDashboardGetDataReqVO chartReq(String chartType, String setCode) {
        AjDashboardGetDataReqVO reqVO = new AjDashboardGetDataReqVO();
        reqVO.setReportCode(CHART_REPORT_CODE);
        reqVO.setChartType(chartType);
        reqVO.setSetCode(setCode);
        return reqVO;
    }

    @Test
    public void testGetChartDataList() {
        // mock 方法：資料集返回兩行
        mockData("s1", row("xAxis", "a", "value", 1), row("xAxis", "b", "value", 2));
        // 準備引數
        AjDashboardGetDataReqVO reqVO = chartReq("widget-barchart", "s1");
        reqVO.setContextData(Collections.singletonMap("p", "v"));

        // 呼叫
        List<Map<String, Object>> data = dashboardService.getChartDataList(reqVO);

        // 斷言
        // 同源：取數結果原樣返回，不按圖表型別轉換
        assertEquals(2, data.size());
        assertEquals("b", data.get(1).get("xAxis"));
        assertEquals(2, data.get(1).get("value"));
        verify(dataSetService).getDataSetDataPage("s1", reqVO.getContextData());
        // 圖表型別不認識也照常取數（不再有圖表策略）
        mockData("s2", row("value", 50));
        assertEquals(50, dashboardService.getChartDataList(chartReq("widget-unknown", "s2")).get(0).get("value"));
        assertEquals(50, dashboardService.getChartDataList(chartReq(null, "s2")).get(0).get("value"));
    }

    @Test
    public void testGetChartDataList_jacksonJsonShape() {
        // 介面走 Jackson：資料行輸出為普通 JSON 物件陣列，同改造前
        // mock 方法：資料集返回一行
        mockData("s1", row("xAxis", "a", "value", 1));
        // 呼叫，並斷言：資料行序列化為普通 JSON 物件陣列
        assertEquals("[{\"xAxis\":\"a\",\"value\":1}]",
                JsonUtils.toJsonString(dashboardService.getChartDataList(chartReq("widget-barchart", "s1"))));
    }

    private AjDashboardGetDataReqVO timeLineReq(String particles, String start, String end) {
        AjDashboardGetDataReqVO reqVO = chartReq("widget-barchart", "t1");
        Map<String, String> properties = new LinkedHashMap<>();
        properties.put("day", particles);
        properties.put("cnt", "yAxis");
        reqVO.setChartProperties(properties);
        Map<String, Object> context = new HashMap<>();
        context.put("startTime", start);
        context.put("endTime", end);
        reqVO.setContextData(context);
        return reqVO;
    }

    private static List<Object> column(List<Map<String, Object>> data, String key) {
        List<Object> values = new ArrayList<>();
        data.forEach(row -> values.add(row.get(key)));
        return values;
    }

    @Test
    public void testGetChartDataList_timeLineFilledByDay() {
        // mock 方法：資料集只有 01-01、01-03 兩天的資料
        mockData("t1", row("day", "2024-01-01", "cnt", 5), row("day", "2024-01-03", "cnt", 7));
        // 準備引數：按天補全 01-01 到 01-04
        AjDashboardGetDataReqVO reqVO = timeLineReq("xAxis-day", "2024-01-01 00:00:00", "2024-01-04 00:00:00");

        // 呼叫
        List<Map<String, Object>> data = dashboardService.getChartDataList(reqVO);

        // 斷言：缺失的日期補行，其餘欄位為 0
        assertEquals(Arrays.asList("2024-01-01", "2024-01-02", "2024-01-03", "2024-01-04"), column(data, "day"));
        assertEquals(Arrays.asList(5, 0, 7, 0), column(data, "cnt")); // 補資料：其餘欄位為 0
        assertEquals(data.get(0).keySet(), data.get(1).keySet()); // 補的行欄位同第一行
        // 請求物件不被改寫
        assertNull(reqVO.getTimes());
    }

    @Test
    public void testGetChartDataList_timeLineByMonthYearAndHour() {
        // mock 方法：只有 2024-02 有資料
        mockData("t1", row("day", "2024-02", "cnt", 1));
        // 呼叫：按月補全
        List<Map<String, Object>> months = dashboardService.getChartDataList(
                timeLineReq("xAxis-month", "2024-01-15 10:00:00", "2024-03-20 10:00:00"));
        // 斷言
        assertEquals(Arrays.asList("2024-01", "2024-02", "2024-03"), column(months, "day"));
        assertEquals(Arrays.asList(0, 1, 0), column(months, "cnt"));

        // mock 方法：只有 2023 年有資料
        mockData("t1", row("day", "2023", "cnt", 2));
        // 呼叫：按年補全
        List<Map<String, Object>> years = dashboardService.getChartDataList(
                timeLineReq("xAxis-year", "2022-06-01 00:00:00", "2024-01-01 00:00:00"));
        // 斷言
        assertEquals(Arrays.asList("2022", "2023", "2024"), column(years, "day"));
        assertEquals(Arrays.asList(0, 2, 0), column(years, "cnt"));

        // mock 方法：只有 2024-01-01 01 點有資料
        mockData("t1", row("day", "2024-01-01 01", "cnt", 9));
        // 呼叫：按小時補全
        List<Map<String, Object>> hours = dashboardService.getChartDataList(
                timeLineReq("xAxis-hour", "2024-01-01 00:10:00", "2024-01-01 02:50:00"));
        // 斷言
        assertEquals(Arrays.asList("2024-01-01 00", "2024-01-01 01", "2024-01-01 02"), column(hours, "day"));
        assertEquals(Arrays.asList(0, 9, 0), column(hours, "cnt"));
    }

    @Test
    public void testGetChartDataList_timeLineByMinute() {
        // mock 方法：只有 23:59 有資料
        mockData("t1", row("day", "2024-01-01 23:59", "cnt", 4));
        // 呼叫：按分鐘補全，跨天
        List<Map<String, Object>> minutes = dashboardService.getChartDataList(
                timeLineReq("xAxis-minute", "2024-01-01 23:58:30", "2024-01-02 00:01:10"));
        // 斷言：秒數不參與，跨天連續
        assertEquals(Arrays.asList("2024-01-01 23:58", "2024-01-01 23:59", "2024-01-02 00:00", "2024-01-02 00:01"),
                column(minutes, "day"));
        assertEquals(Arrays.asList(0, 4, 0, 0), column(minutes, "cnt"));

        // 呼叫：匿名分享時按分鐘補全超過點數上限，原樣返回
        List<Map<String, Object>> share = dashboardService.getChartDataListForShare(
                timeLineReq("xAxis-minute", "2024-01-01 00:00:00", "2024-01-08 00:00:00"));
        // 斷言
        assertEquals(1, share.size());
    }

    @Test
    public void testGetChartDataList_timeLineMinuteBudget() {
        // mock 方法
        mockData("t1", row("day", "2024-01-01 00:00", "cnt", 1));
        // 呼叫：管理後台按分鐘補全，恰好 10000 個點（00:00 起 9999 分鐘後為 01-07 22:39），照常補全
        List<Map<String, Object>> full = dashboardService.getChartDataList(
                timeLineReq("xAxis-minute", "2024-01-01 00:00:00", "2024-01-07 22:39:59"));
        // 斷言
        assertEquals(AjDashboardServiceImpl.SHARE_MAX_TIMELINE_POINTS, full.size());
        assertEquals("2024-01-07 22:39", full.get(full.size() - 1).get("day"));

        // 呼叫：多一個點（10001），超過點數上限，原樣返回實際取數
        List<Map<String, Object>> over = dashboardService.getChartDataList(
                timeLineReq("xAxis-minute", "2024-01-01 00:00:00", "2024-01-07 22:40:00"));
        // 斷言
        assertEquals(1, over.size());
        assertEquals("2024-01-01 00:00", over.get(0).get("day"));

        // 呼叫：按天補全超過 10000 個點（1990-01-01 到 2024-01-01），管理後台仍同源不限制
        mockData("t1", row("day", "2000-01-01", "cnt", 1));
        List<Map<String, Object>> days = dashboardService.getChartDataList(
                timeLineReq("xAxis-day", "1990-01-01 00:00:00", "2024-01-01 00:00:00"));
        // 斷言：34 年 12418 天，加終點
        assertEquals(12419, days.size());
    }

    @Test
    public void testGetChartDataList_timeLineMinuteWithSeconds() {
        // mock 方法：資料庫 datetime 取出的 Timestamp、帶秒文字、ISO 文字、已是分鐘的文字；同一分鐘兩行；一行時間認不出
        mockData("t1",
                row("day", Timestamp.valueOf("2024-01-01 10:00:59"), "cnt", 1, "region", "華東"),
                row("day", "2024-01-01 10:00:05", "cnt", 2, "region", "華南"),
                row("day", "2024-01-01 10:02:30.0", "cnt", 3, "region", "華北"),
                row("day", "2024-01-01T10:03:00+08:00", "cnt", 4, "region", "西南"),
                row("day", "2024-01-01 10:04", "cnt", 5, "region", "東北"),
                row("day", "無效時間", "cnt", 9, "region", "壞資料"));
        // 呼叫：按分鐘補全 10:00 到 10:05
        List<Map<String, Object>> data = dashboardService.getChartDataList(
                timeLineReq("xAxis-minute", "2024-01-01 10:00:00", "2024-01-01 10:05:00"));

        // 斷言：按分鐘歸桶，時間欄位輸出為分鐘（同補的點），同一分鐘兩行都保留、其餘欄位不變；認不出的行不參與
        assertEquals(Arrays.asList("2024-01-01 10:00", "2024-01-01 10:00", "2024-01-01 10:01", "2024-01-01 10:02",
                "2024-01-01 10:03", "2024-01-01 10:04", "2024-01-01 10:05"), column(data, "day"));
        assertEquals(Arrays.asList(1, 2, 0, 3, 4, 5, 0), column(data, "cnt"));
        assertEquals(Arrays.asList("華東", "華南", 0, "華北", "西南", "東北", 0), column(data, "region"));

        // 呼叫：超過點數上限時原樣返回實際取數（時間欄位不改）
        List<Map<String, Object>> over = dashboardService.getChartDataList(
                timeLineReq("xAxis-minute", "2024-01-01 00:00:00", "2024-01-08 00:00:00"));
        // 斷言
        assertEquals(6, over.size());
        assertEquals("2024-01-01 10:00:05", over.get(1).get("day"));

        // 呼叫：其他顆粒度不變，仍按時間欄位原值精確匹配（帶秒的行匹配不上按天的點）
        List<Map<String, Object>> days = dashboardService.getChartDataList(
                timeLineReq("xAxis-day", "2024-01-01 00:00:00", "2024-01-01 00:00:00"));
        // 斷言
        assertEquals(Collections.singletonList(0), column(days, "cnt"));
    }

    @Test
    public void testGetChartDataList_timeLineSameUnitAndDuplicateRows() {
        // 起止在同一天：只有一個點（源先加一步再比較，這種情況死迴圈）
        // mock 方法：同一天有兩行資料
        mockData("t1", row("day", "2024-01-01", "cnt", 1), row("day", "2024-01-01", "cnt", 2));
        // 呼叫：起止在同一天
        List<Map<String, Object>> data = dashboardService.getChartDataList(
                timeLineReq("xAxis-day", "2024-01-01 08:00:00", "2024-01-01 20:00:00"));
        // 同一時間點的多行都保留（同源）
        assertEquals(Arrays.asList(1, 2), column(data, "cnt"));
    }

    @Test
    public void testGetChartDataList_timeLineLeapDay() {
        // 有效的閏日照常補全
        // mock 方法
        mockData("t1", row("day", "2024-02-29", "cnt", 3));
        // 呼叫
        List<Map<String, Object>> data = dashboardService.getChartDataList(
                timeLineReq("xAxis-day", "2024-02-28 00:00:00", "2024-03-01 00:00:00"));
        // 斷言
        assertEquals(Arrays.asList("2024-02-28", "2024-02-29", "2024-03-01"), column(data, "day"));
        assertEquals(Arrays.asList(0, 3, 0), column(data, "cnt"));
    }

    @Test
    public void testGetChartDataList_timeLineRangeFromRequest() {
        // contextData 不帶起止時間時，取請求裡的 startTime、endTime；contextData 同時帶時以 contextData 為準
        // mock 方法
        mockData("t1", row("day", "2024-01-01", "cnt", 5));
        // 準備引數：contextData 不帶起止時間，起止取請求裡的
        AjDashboardGetDataReqVO reqVO = timeLineReq("xAxis-day", null, null);
        reqVO.setContextData(Collections.singletonMap("p", "v"));
        reqVO.setTimes(new LocalDateTime[]{LocalDateTime.of(2024, 1, 1, 0, 0), LocalDateTime.of(2024, 1, 2, 0, 0)});
        // 呼叫，並斷言：用請求裡的起止時間補全
        assertEquals(Arrays.asList("2024-01-01", "2024-01-02"), column(dashboardService.getChartDataList(reqVO), "day"));

        // 準備引數：contextData 與請求都帶起止時間
        AjDashboardGetDataReqVO both = timeLineReq("xAxis-day", "2024-01-01 00:00:00", "2024-01-03 00:00:00");
        both.setTimes(new LocalDateTime[]{LocalDateTime.of(2024, 1, 1, 0, 0), LocalDateTime.of(2024, 1, 2, 0, 0)});
        // 呼叫，並斷言：以 contextData 的 01-01 到 01-03 為準，共 3 個點
        assertEquals(3, dashboardService.getChartDataList(both).size());
    }

    @Test
    public void testGetChartDataListForShare_executesAsShare() {
        // mock 方法：資料集取數時記下是否在執行匿名分享的取數
        List<Boolean> shareFlags = new ArrayList<>();
        when(dataSetService.getDataSetDataPage(eq("t1"), any())).thenAnswer(invocation -> {
            shareFlags.add(AjShareSecurityUtils.isShareExecution());
            return new PageResult<>(new ArrayList<JSONObject>(), 0L);
        });

        // 呼叫：匿名分享取數，再後台取數
        dashboardService.getChartDataListForShare(timeLineReq("xAxis-day", null, null));
        dashboardService.getChartDataList(timeLineReq("xAxis-day", null, null));

        // 斷言：匿名分享的取數按匿名執行，結束後恢復，隨後的後台取數不受影響
        assertEquals(Arrays.asList(true, false), shareFlags);
        assertFalse(AjShareSecurityUtils.isShareExecution());
    }

    // ========== 表格元件分頁取數（上游跟進 UP-F23） ==========

    @Test
    public void testGetChartDataPage_tableOnly() {
        // mock 方法：資料集分頁返回當頁 2 行、總數 25
        when(dataSetService.getDataSetDataPageWithTotal(eq("t1"), any())).thenReturn(
                new PageResult<>(Arrays.asList(row("day", "2024-01-01", "cnt", 1), row("day", "2024-01-05", "cnt", 2)), 25L));
        // 準備引數：表格元件，帶分頁引數和時間軸屬性、起止時間
        AjDashboardGetDataReqVO reqVO = timeLineReq("xAxis-day", "2024-01-01 00:00:00", "2024-01-31 00:00:00");
        reqVO.setChartType("widget-table");
        reqVO.getContextData().put("pageNo", 2);
        reqVO.getContextData().put("pageSize", 2);

        // 呼叫
        PageResult<Map<String, Object>> page = dashboardService.getChartDataPage(reqVO);

        // 斷言：當頁行、總數原樣返回，不補全時間軸；分頁引數隨查詢引數交給資料集
        assertEquals(25L, page.getTotal());
        assertEquals(2, page.getList().size());
        assertEquals("2024-01-05", page.getList().get(1).get("day"));
        verify(dataSetService).getDataSetDataPageWithTotal("t1", reqVO.getContextData());
        // JSON 形狀為 {list, total}
        JSONObject json = JSON.parseObject(JsonUtils.toJsonString(page));
        assertEquals(new HashSet<>(Arrays.asList("list", "total")), json.keySet());
        assertEquals(25, json.getIntValue("total"));
        assertEquals(1, json.getJSONArray("list").getJSONObject(0).getIntValue("cnt"));

        // 呼叫，並斷言異常：非表格元件（含空）不能分頁取數，也不取數
        for (String chartType : new String[]{"widget-barchart", null, "", "WIDGET-TABLE"}) {
            AjDashboardGetDataReqVO other = chartReq(chartType, "t1");
            assertServiceException(() -> dashboardService.getChartDataPage(other), AJ_DASHBOARD_DATA_PAGE_TABLE_ONLY);
            assertServiceException(() -> dashboardService.getChartDataPageForShare(other), AJ_DASHBOARD_DATA_PAGE_TABLE_ONLY);
        }
        verify(dataSetService, times(1)).getDataSetDataPageWithTotal(any(), any());
        verify(dataSetService, never()).getDataSetDataPage(any(), any());
    }

    @Test
    public void testGetChartDataPageForShare_executesAsShare() {
        // mock 方法：資料集分頁取數時記下是否在執行匿名分享的取數
        List<Boolean> shareFlags = new ArrayList<>();
        when(dataSetService.getDataSetDataPageWithTotal(eq("t1"), any())).thenAnswer(invocation -> {
            shareFlags.add(AjShareSecurityUtils.isShareExecution());
            return new PageResult<>(new ArrayList<JSONObject>(), 0L);
        });

        // 呼叫：匿名分享分頁取數，再後台分頁取數
        dashboardService.getChartDataPageForShare(chartReq("widget-table", "t1"));
        dashboardService.getChartDataPage(chartReq("widget-table", "t1"));

        // 斷言：匿名分享的取數按匿名執行，結束後恢復
        assertEquals(Arrays.asList(true, false), shareFlags);
        assertFalse(AjShareSecurityUtils.isShareExecution());
    }

    @Test
    public void testGetChartDataList_timeLineNotApplied() {
        // mock 方法：資料集返回一行
        List<JSONObject> rows = Arrays.asList(row("day", "2024-01-01", "cnt", 5));
        when(dataSetService.getDataSetDataPage(eq("t1"), any())).thenReturn(new PageResult<>(rows, 1L));
        // 呼叫，並斷言
        // 沒有起止時間、粒度不認識、起點晚於終點、時間格式不對：原樣返回
        assertEquals(rows, dashboardService.getChartDataList(timeLineReq("xAxis-day", null, null)));
        assertEquals(rows, dashboardService.getChartDataList(timeLineReq("xAxis-week", "2024-01-01 00:00:00", "2024-01-04 00:00:00")));
        assertEquals(rows, dashboardService.getChartDataList(timeLineReq("xAxis-day", "2024-01-04 00:00:00", "2024-01-01 00:00:00")));
        assertEquals(rows, dashboardService.getChartDataList(timeLineReq("xAxis-day", "bad", "2024-01-01 00:00:00")));
        assertEquals(rows, dashboardService.getChartDataList(timeLineReq("xAxis-day", "2024-01-01", "2024-01-04 00:00:00")));
        // 形狀正確但日期不存在：嚴格解析，不修正成 2024-02-29
        assertEquals(rows, dashboardService.getChartDataList(timeLineReq("xAxis-day", "2024-01-01 00:00:00", "2024-02-30 00:00:00")));
        assertEquals(rows, dashboardService.getChartDataList(timeLineReq("xAxis-day", "2023-02-29 00:00:00", "2023-03-01 00:00:00")));
        assertEquals(rows, dashboardService.getChartDataList(timeLineReq("xAxis-day", "2024-01-01 24:00:00", "2024-01-02 00:00:00")));
        // 資料為空（源會下標越界）、沒有 chartProperties、沒有 contextData：原樣返回
        when(dataSetService.getDataSetDataPage(eq("t1"), any())).thenReturn(new PageResult<>(new ArrayList<>(), 0L));
        assertTrue(dashboardService.getChartDataList(timeLineReq("xAxis-day", "2024-01-01 00:00:00", "2024-01-04 00:00:00")).isEmpty());
        when(dataSetService.getDataSetDataPage(eq("t1"), any())).thenReturn(new PageResult<>(rows, 1L));
        AjDashboardGetDataReqVO noProperties = timeLineReq("xAxis-day", "2024-01-01 00:00:00", "2024-01-04 00:00:00");
        noProperties.setChartProperties(null);
        assertEquals(rows, dashboardService.getChartDataList(noProperties));
        AjDashboardGetDataReqVO noContext = timeLineReq("xAxis-day", null, null);
        noContext.setContextData(null);
        noContext.setTimes(new LocalDateTime[]{LocalDateTime.of(2024, 1, 1, 0, 0), LocalDateTime.of(2024, 1, 4, 0, 0)});
        assertEquals(rows, dashboardService.getChartDataList(noContext));
    }

    @Test
    public void testGetChartDataList_longRange_adminFilledAndShareLimited() {
        // 2000-01-01 ~ 2030-01-01 按天 10959 個點，超過匿名分享的上限 10000
        // mock 方法：只有 2010-06-15 一行資料
        List<JSONObject> rows = Arrays.asList(row("day", "2010-06-15", "cnt", 5));
        when(dataSetService.getDataSetDataPage(eq("t1"), any())).thenReturn(new PageResult<>(rows, 1L));

        // 呼叫，並斷言
        // 管理後台：同源，不限制點數，按天補全整個區間
        List<Map<String, Object>> data = dashboardService.getChartDataList(
                timeLineReq("xAxis-day", "2000-01-01 00:00:00", "2030-01-01 00:00:00"));
        assertEquals(10959, data.size());
        assertEquals("2000-01-01", data.get(0).get("day"));
        assertEquals("2030-01-01", data.get(data.size() - 1).get("day"));
        assertEquals(1, data.stream().filter(row -> Objects.equals(5, row.get("cnt"))).count());

        // 匿名分享：超過上限時原樣返回資料；上限內照常補全
        assertEquals(rows, dashboardService.getChartDataListForShare(
                timeLineReq("xAxis-day", "2000-01-01 00:00:00", "2030-01-01 00:00:00")));
        assertEquals(Arrays.asList("2010-06-14", "2010-06-15", "2010-06-16"), column(dashboardService.getChartDataListForShare(
                timeLineReq("xAxis-day", "2010-06-14 00:00:00", "2010-06-16 00:00:00")), "day"));
        // 起點晚於終點：兩條路徑都原樣返回（不再依賴點數上限終止）
        assertEquals(rows, dashboardService.getChartDataList(timeLineReq("xAxis-year", "2030-01-01 00:00:00", "2000-01-01 00:00:00")));
        assertEquals(rows, dashboardService.getChartDataListForShare(timeLineReq("xAxis-month", "2030-01-01 00:00:00", "2000-01-01 00:00:00")));
    }

    // ========== 按報表編號繫結：驗證之後報表被刪除 ==========

    @Test
    public void testGetDashboardForShare_oldIdAfterDeleteAndRecreate_readsNothing() {
        // mock 資料：已設計的大屏，刪除後同編碼、同型別重建
        AjReportDO old = insertReport(reportMapper, "scr", SCREEN);
        save(sampleObject("scr"));
        reportService.deleteReport(old.getId(), AjReportTypeEnum.SCREEN_TYPES);
        AjReportDO recreated = insertReport(reportMapper, "scr", SCREEN);

        // 呼叫，並斷言：驗證權杖時確認的舊編號讀不到新報表（空物件）；新編號才讀得到
        AjDashboardDesignRespVO oldRead = dashboardService.getDashboardForShare(old.getId());
        assertNull(oldRead.getReportId());
        assertNull(oldRead.getReportCode());
        assertNull(oldRead.getContent());
        assertEquals(recreated.getId(), dashboardService.getDashboardForShare(recreated.getId()).getReportId());
    }

    @Test
    public void testExportDashboard_closedReportWithoutDesignPermission_notExists() {
        // mock 資料：已設計的大屏，隨後關閉；使用者沒有大屏設計許可權
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        save(sampleObject("scr"));
        reportMapper.updateById(new AjReportDO().setId(report.getId()).setStatus(CommonStatusEnum.DISABLE.getStatus()));
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_DESIGN)).thenReturn(false);

        // 呼叫，並斷言異常：登入匯出同詳情，關閉的大屏按不存在；不計下載次數
        assertServiceException(() -> dashboardService.exportDashboard("scr", 1), AJ_REPORT_NOT_EXISTS);
        assertEquals(0L, meta("scr").getDownloadCount());
    }

    @Test
    public void testReportQueries_contentOnlyWhenNeeded() {
        // 儲存、匯入只查後設資料，不讀內容；設計詳情、匯出按編碼和大屏型別一次取含內容的報表，不先查後設資料
        // mock 資料：已設計的大屏；報表 Service 換成委託真實實現的 mock，記錄呼叫
        insertReport(reportMapper, "scr", SCREEN);
        save(sampleObject("scr"));
        JSONObject request = sampleObject("scr", 1).fluentPut("reportId", meta("scr").getId());
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8(dashboardJson("", "")));
        AjDashboardServiceImpl target = AopTestUtils.getUltimateTargetObject(dashboardService);
        Object original = ReflectionTestUtils.getField(target, "reportService");
        AjReportService recorded = mock(AjReportService.class, AdditionalAnswers.delegatesTo(reportService));
        ReflectionTestUtils.setField(target, "reportService", recorded);
        try {
            // 呼叫：儲存、匯入
            assertEquals(2, dashboardService.designDashboard(designReq(request)));
            dashboardService.importDashboard("scr", zipFile(entries));
            // 斷言：只按編碼查了後設資料
            verify(recorded, times(2)).getReportByCode("scr");
            verify(recorded, never()).getReportWithContent(anyLong(), anyString());
            verify(recorded, never()).getReportWithContentByCode(anyString(), anyString());

            // 呼叫：設計詳情、匯出
            assertEquals(3, dashboardService.getDashboardDesign("scr").getVersion());
            assertNotNull(dashboardService.exportDashboard("scr", 1));
            // 斷言：各一次按編碼和大屏型別的含內容查詢，沒有再查後設資料或按編號取內容
            verify(recorded, times(2)).getReportWithContentByCode("scr", SCREEN);
            verify(recorded, times(2)).getReportByCode(anyString());
            verify(recorded, never()).getReportWithContent(anyLong(), anyString());
        } finally {
            ReflectionTestUtils.setField(target, "reportService", original);
        }
    }

    // ========== 登入取數的驗證 ==========

    private void login(Long userId) {
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setTenantId(1L), new MockHttpServletRequest());
    }

    /**
     * 帶報表編碼的取數請求：登入取數必須帶 reportCode
     */
    private static AjDashboardGetDataReqVO chartReqOf(String reportCode, String chartType, String setCode) {
        AjDashboardGetDataReqVO reqVO = chartReq(chartType, setCode);
        reqVO.setReportCode(reportCode);
        return reqVO;
    }

    @Test
    public void testGetChartData_reportCodeRequired() {
        // 準備引數：不帶報表編碼（null、空白）；setUp 裡已有設計許可權，也不能跳過
        AjDashboardGetDataReqVO list = chartReqOf(null, "widget-barchart", "s1");
        AjDashboardGetDataReqVO page = chartReqOf(" ", "widget-table", "s1");

        // 呼叫，並斷言異常
        assertServiceException(() -> dashboardService.getChartDataList(list), AJ_PARAM_REQUIRED, "報表編碼");
        assertServiceException(() -> dashboardService.getChartDataPage(page), AJ_PARAM_REQUIRED, "報表編碼");
        // 沒有設計許可權時同樣
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_DESIGN)).thenReturn(false);
        assertServiceException(() -> dashboardService.getChartDataList(list), AJ_PARAM_REQUIRED, "報表編碼");
        assertServiceException(() -> dashboardService.getChartDataPage(page), AJ_PARAM_REQUIRED, "報表編碼");
        verify(dataSetService, never()).getDataSetDataPage(any(), any());
        verify(dataSetService, never()).getDataSetDataPageWithTotal(any(), any());

        // ForShare 版本不看 reportCode：由分享記錄確定報表
        mockData("s1", row("v", 1));
        when(dataSetService.getDataSetDataPageWithTotal(eq("s1"), any())).thenReturn(new PageResult<>(Arrays.asList(row("v", 1)), 1L));
        assertEquals(1, dashboardService.getChartDataListForShare(list).size());
        assertEquals(1L, dashboardService.getChartDataPageForShare(page).getTotal());
    }

    @Test
    public void testGetChartData_withDesignPermission_anyDataSet() {
        // mock 資料：從未儲存設計的大屏（沒有資料集登記），有設計許可權（setUp）
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        List<Boolean> declaredOnly = new ArrayList<>();
        when(dataSetService.getDataSetDataPage(eq("any_set"), any())).thenAnswer(invocation -> {
            declaredOnly.add(AjShareSecurityUtils.isDeclaredParamsOnly());
            return new PageResult<>(Arrays.asList(row("v", 1)), 1L);
        });
        when(dataSetService.getDataSetDataPageWithTotal(eq("any_set"), any())).thenAnswer(invocation -> {
            declaredOnly.add(AjShareSecurityUtils.isDeclaredParamsOnly());
            return new PageResult<>(Arrays.asList(row("v", 1)), 1L);
        });
        AjDashboardGetDataReqVO list = chartReqOf("scr", "widget-barchart", "any_set");
        list.setContextData(Collections.<String, Object>singletonMap("undeclared", 1));
        AjDashboardGetDataReqVO page = chartReqOf("scr", "widget-table", "any_set");

        // 呼叫，並斷言：可以取任意資料集，不限制引數（設計器要預覽未儲存的元件）
        assertEquals(1, dashboardService.getChartDataList(list).size());
        assertEquals(1L, dashboardService.getChartDataPage(page).getTotal());
        assertEquals(Arrays.asList(false, false), declaredOnly);
        verify(dataSetService).getDataSetDataPage("any_set", list.getContextData());

        // 關閉的報表，有設計許可權的人還能取
        reportMapper.updateById(new AjReportDO().setId(report.getId()).setStatus(CommonStatusEnum.DISABLE.getStatus()));
        assertEquals(1, dashboardService.getChartDataList(list).size());
    }

    @Test
    public void testGetChartData_withoutDesignPermission() {
        // mock 資料：儲存大屏（登記 s1），沒有設計許可權
        when(securityFrameworkService.hasPermission(AJ_DASHBOARD_DESIGN)).thenReturn(false);
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        save(sampleObject("scr"));
        List<String> flags = new ArrayList<>(); // 取數時：僅限宣告的引數，是否匿名分享
        when(dataSetService.getDataSetDataPage(eq("s1"), any())).thenAnswer(invocation -> {
            flags.add(AjShareSecurityUtils.isDeclaredParamsOnly() + "," + AjShareSecurityUtils.isShareExecution());
            return new PageResult<>(Arrays.asList(row("v", 1)), 1L);
        });
        when(dataSetService.getDataSetDataPageWithTotal(eq("s1"), any())).thenAnswer(invocation -> {
            flags.add(AjShareSecurityUtils.isDeclaredParamsOnly() + "," + AjShareSecurityUtils.isShareExecution());
            return new PageResult<>(Arrays.asList(row("v", 1)), 1L);
        });

        // 呼叫，並斷言：報表登記過的資料集可以取，且只接受宣告的引數（登入使用者仍是後台身份，不是匿名分享）
        assertEquals(1, dashboardService.getChartDataList(chartReqOf("scr", "widget-barchart", "s1")).size());
        assertEquals(1L, dashboardService.getChartDataPage(chartReqOf("scr", "widget-table", "s1")).getTotal());
        assertEquals(Arrays.asList("true,false", "true,false"), flags);
        assertFalse(AjShareSecurityUtils.isDeclaredParamsOnly()); // 結束後恢復

        // 呼叫，並斷言異常：資料集不在報表登記裡（含不傳），不取數
        for (String setCode : new String[]{"s2", null, ""}) {
            assertServiceException(() -> dashboardService.getChartDataList(chartReqOf("scr", "widget-barchart", setCode)),
                    AJ_DASHBOARD_DATA_SET_NOT_ALLOWED);
            assertServiceException(() -> dashboardService.getChartDataPage(chartReqOf("scr", "widget-table", setCode)),
                    AJ_DASHBOARD_DATA_SET_NOT_ALLOWED);
        }
        verify(dataSetService, never()).getDataSetDataPage(eq("s2"), any());
        verify(dataSetService, times(1)).getDataSetDataPage(any(), any());
        verify(dataSetService, times(1)).getDataSetDataPageWithTotal(any(), any());

        // 呼叫，並斷言異常：報表不存在、不是大屏
        assertServiceException(() -> dashboardService.getChartDataList(chartReqOf("none", "widget-barchart", "s1")),
                AJ_REPORT_NOT_EXISTS);
        insertReport(reportMapper, "xls", EXCEL);
        assertServiceException(() -> dashboardService.getChartDataList(chartReqOf("xls", "widget-barchart", "s1")),
                AJ_DASHBOARD_REPORT_TYPE_INVALID, "xls");

        // 呼叫，並斷言異常：報表關閉，沒有設計許可權的人按不存在
        reportMapper.updateById(new AjReportDO().setId(report.getId()).setStatus(CommonStatusEnum.DISABLE.getStatus()));
        assertServiceException(() -> dashboardService.getChartDataList(chartReqOf("scr", "widget-barchart", "s1")),
                AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> dashboardService.getChartDataPage(chartReqOf("scr", "widget-table", "s1")),
                AJ_REPORT_NOT_EXISTS);
        verify(dataSetService, times(1)).getDataSetDataPage(any(), any());
    }

    @Test
    public void testGetChartData_viewScopeAssign_noAccess() {
        // mock 資料：儲存大屏，可見範圍指定使用者 100；有設計許可權（setUp）也要在範圍內
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        save(sampleObject("scr"));
        reportMapper.updateById(new AjReportDO().setId(report.getId()).setViewScope(AjReportViewScopeEnum.ASSIGN.getScope())
                .setViewUserIds(Arrays.asList(100L)));
        mockData("s1", row("v", 1));
        when(dataSetService.getDataSetDataPageWithTotal(eq("s1"), any())).thenReturn(new PageResult<>(Arrays.asList(row("v", 1)), 1L));
        AjDashboardGetDataReqVO list = chartReqOf("scr", "widget-barchart", "s1");
        AjDashboardGetDataReqVO page = chartReqOf("scr", "widget-table", "s1");

        // 呼叫，並斷言異常：指定範圍外的登入使用者
        login(200L);
        assertServiceException(() -> dashboardService.getChartDataList(list), AJ_REPORT_NO_ACCESS);
        assertServiceException(() -> dashboardService.getChartDataPage(page), AJ_REPORT_NO_ACCESS);
        // 儲存也被拒，內容不變
        JSONObject object = sampleObject("scr", 1).fluentPut("reportId", report.getId());
        assertServiceException(() -> dashboardService.designDashboard(designReq(object)), AJ_REPORT_NO_ACCESS);
        assertEquals(1, meta("scr").getVersion());
        verify(dataSetService, never()).getDataSetDataPage(any(), any());
        verify(dataSetService, never()).getDataSetDataPageWithTotal(any(), any());

        // 範圍內的使用者可以取數
        login(100L);
        assertEquals(1, dashboardService.getChartDataList(list).size());
        assertEquals(1L, dashboardService.getChartDataPage(page).getTotal());
        // ForShare 版本不看可見範圍
        SecurityContextHolder.clearContext();
        assertEquals(1, dashboardService.getChartDataListForShare(list).size());
    }

    // ========== 匯出 ==========

    private void prepareDesignedDashboard(String reportCode) {
        insertReport(reportMapper, reportCode, SCREEN);
        JSONObject object = JSON.parseObject("{\"reportCode\":\"" + reportCode + "\","
                + "\"dashboard\":{\"title\":\"T\",\"backgroundColor\":\"#000\",\"backgroundImageUrl\":\"" + BG_URL + "?sign=1\"},"
                + "\"widgets\":["
                + "{\"type\":\"widget-image\",\"value\":{\"setup\":{\"imageAdress\":\"" + WIDGET_URL + "\"},\"data\":{\"dataType\":\"staticData\"}},"
                + "\"options\":{\"setup\":[{},{},{},{},{\"value\":\"" + WIDGET_URL + "\"}]}},"
                + "{\"type\":\"widget-image\",\"value\":{\"setup\":{\"imageAdress\":\"" + EVIL_URL + "\"}},\"options\":{}},"
                + "{\"type\":\"widget-barchart\",\"value\":{\"setup\":{},\"data\":{\"dataType\":\"dynamicData\",\"setCode\":\"s1\"}},\"options\":{}}]}");
        save(object);
        imageUtilsMock.when(() -> AjDashboardImageUtils.read(eq(BG_URL + "?sign=1"), anyLong())).thenReturn(PNG);
        imageUtilsMock.when(() -> AjDashboardImageUtils.read(eq(WIDGET_URL), anyLong())).thenReturn(PNG);
        // 其他地址（EVIL_URL）讀取器不認，返回 null
    }

    private static Map<String, byte[]> readZip(byte[] zip) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                entries.put(entry.getName(), IoUtil.readBytes(in, false));
            }
        }
        return entries;
    }

    @Test
    public void testExportDashboard_structure() throws IOException {
        // 完整包（2）：在「包含資料集」的基礎上附帶 dataset.json，需要資料集查詢許可權
        // mock 資料：儲存大屏，準備圖片讀取
        prepareDesignedDashboard("scr");
        // mock 方法：有資料集查詢許可權，資料集定義返回一份
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_QUERY)).thenReturn(true);
        when(dataSetService.exportDataSetDefinitionList(any())).thenReturn(Collections.singletonList(sampleDefinition()));

        // 呼叫：匯出完整包
        byte[] zip = dashboardService.exportDashboard("scr", 2);

        // 斷言：zip 的目錄結構、圖片、dashboard.json、dataset.json 和下載次數
        Map<String, byte[]> entries = readZip(zip);
        // 結構：<頂層目錄>/dashboard.json、<頂層目錄>/image/<36 位編號>.png、<頂層目錄>/dataset.json
        String top = entries.keySet().iterator().next().split("/")[0];
        assertEquals(8, top.length());
        List<String> images = new ArrayList<>();
        for (String name : entries.keySet()) {
            assertTrue(name.startsWith(top + "/"), name);
            if (name.startsWith(top + "/image/")) {
                images.add(name);
            }
        }
        assertEquals(2, images.size()); // 背景圖、元件圖片各一張；外部地址的圖片沒有匯出
        for (String image : images) {
            assertTrue(image.matches(top + "/image/[0-9a-f\\-]{36}\\.png"), image);
            assertArrayEquals(PNG, entries.get(image));
        }
        assertTrue(entries.containsKey(top + "/dashboard.json"));
        assertTrue(entries.containsKey(top + "/dataset.json"));
        assertEquals(4, entries.size());

        // dashboard.json 就是設計內容 {dashboard, widgets}，不補報表編碼等元資訊；背景圖地址改寫為 image/<編號>
        JSONObject json = JSON.parseObject(new String(entries.get(top + "/dashboard.json"), "UTF-8"));
        assertEquals(new HashSet<>(Arrays.asList("dashboard", "widgets")), json.keySet());
        assertEquals(3, json.getJSONArray("widgets").size());
        String bg = json.getJSONObject("dashboard").getString("backgroundImageUrl");
        assertTrue(bg.matches("image/[0-9a-f\\-]{36}"), bg);
        assertTrue(entries.containsKey(top + "/" + bg + ".png"));
        JSONObject widget0 = json.getJSONArray("widgets").getJSONObject(0);
        assertEquals("widget-image", widget0.getString("type"));
        String address0 = widget0.getJSONObject("value").getJSONObject("setup").getString("imageAdress");
        assertTrue(address0.matches("image/[0-9a-f\\-]{36}"), address0);
        // 下載不到的外部地址保留原地址
        JSONObject widget1 = json.getJSONArray("widgets").getJSONObject(1);
        assertEquals(EVIL_URL, widget1.getJSONObject("value").getJSONObject("setup").getString("imageAdress"));
        // 資料集定義
        // 鍵名同新表欄位；空值不寫；狀態只有 status，沒有 enableFlag
        assertEquals(JSON.parseArray("[{\"code\":\"s1\",\"name\":\"x\",\"type\":\"sql\",\"status\":1,"
                + "\"dataSetParams\":[{\"name\":\"p\",\"required\":false,\"validationScript\":\"x\",\"sort\":1}],"
                + "\"dataSetTransforms\":[]}]"), JSON.parseArray(new String(entries.get(top + "/dataset.json"), "UTF-8")));
        verify(dataSetService).exportDataSetDefinitionList(new LinkedHashSet<>(Collections.singletonList("s1")));
        // 匯出的地址都經讀取器判斷；外部地址交給讀取器判斷後被跳過（讀取器是唯一的讀取入口，沒有別的下載路徑）
        imageUtilsMock.verify(() -> AjDashboardImageUtils.read(eq(EVIL_URL), anyLong()));
        // 下載次數加一
        assertEquals(1L, reportMapper.selectMetaByCode("scr").getDownloadCount());
    }

    @Test
    public void testExportDashboard_withoutDataSet() throws IOException {
        // mock 資料：儲存大屏，準備圖片讀取
        prepareDesignedDashboard("scr");

        // 呼叫：匯出不含資料集
        byte[] zip = dashboardService.exportDashboard("scr", 0);

        // 斷言：沒有 dataset.json，也不讀資料集定義；動態資料元件改為靜態資料；下載次數加一
        Map<String, byte[]> entries = readZip(zip);
        String top = entries.keySet().iterator().next().split("/")[0];
        assertFalse(entries.containsKey(top + "/dataset.json"));
        verify(dataSetService, never()).exportDataSetDefinitionList(any());
        // 源的「不含資料集」：帶 dataType 的元件改為靜態資料
        JSONObject json = JSON.parseObject(new String(entries.get(top + "/dashboard.json"), "UTF-8"));
        assertEquals("staticData", json.getJSONArray("widgets").getJSONObject(2).getJSONObject("value")
                .getJSONObject("data").getString("dataType"));
        assertEquals(1L, reportMapper.selectMetaByCode("scr").getDownloadCount());
    }

    @Test
    public void testExportDashboard_withDataSetReference() throws IOException {
        // 包含資料集（1，不傳時預設）：同源，保留元件的動態資料集引用和配置，不帶 dataset.json，也不讀資料集定義
        // mock 資料：儲存大屏，準備圖片讀取
        prepareDesignedDashboard("scr");

        // 呼叫，並斷言：showDataSet 傳 1 或不傳，都保留資料集引用且不帶 dataset.json
        for (Integer showDataSet : new Integer[]{1, null}) {
            Map<String, byte[]> entries = readZip(dashboardService.exportDashboard("scr", showDataSet));

            String top = entries.keySet().iterator().next().split("/")[0];
            assertFalse(entries.containsKey(top + "/dataset.json"));
            assertEquals(3, entries.size()); // dashboard.json + 背景圖 + 元件圖片
            JSONObject data = JSON.parseObject(new String(entries.get(top + "/dashboard.json"), "UTF-8"))
                    .getJSONArray("widgets").getJSONObject(2).getJSONObject("value").getJSONObject("data");
            assertEquals("dynamicData", data.getString("dataType"));
            assertEquals("s1", data.getString("setCode"));
        }
        // 斷言：沒有讀資料集定義，也沒有檢查資料集查詢許可權，下載次數累計 2
        verify(dataSetService, never()).exportDataSetDefinitionList(any());
        verify(securityFrameworkService, never()).hasPermission(AJ_DATA_SET_QUERY); // 不需要資料集查詢許可權
        assertEquals(2L, reportMapper.selectMetaByCode("scr").getDownloadCount());
    }

    @Test
    public void testExportDashboard_typeInvalid() {
        // 不認識的匯出方式拒絕，不按完整包處理；先於讀取任何資源（報表不存在時也是這個錯誤）
        // mock 資料：儲存大屏，準備圖片讀取
        prepareDesignedDashboard("scr");
        // mock 方法：有資料集查詢許可權
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_QUERY)).thenReturn(true);

        // 呼叫，並斷言異常：不認識的匯出方式，含報表不存在的情況
        assertServiceException(() -> dashboardService.exportDashboard("scr", 3), AJ_DASHBOARD_EXPORT_TYPE_INVALID, 3);
        assertServiceException(() -> dashboardService.exportDashboard("scr", -1), AJ_DASHBOARD_EXPORT_TYPE_INVALID, -1);
        assertServiceException(() -> dashboardService.exportDashboard("none", 3), AJ_DASHBOARD_EXPORT_TYPE_INVALID, 3);

        // 斷言：沒有讀資料集和圖片，下載次數沒有增加
        verify(dataSetService, never()).exportDataSetDefinitionList(any());
        imageUtilsMock.verify(() -> AjDashboardImageUtils.read(anyString(), anyLong()), never());
        assertEquals(0L, reportMapper.selectMetaByCode("scr").getDownloadCount());
    }

    @Test
    public void testExportDashboard_withDataSetPermissionDenied() {
        // 完整包沒有資料集查詢許可權：拒絕，不降級為其他方式；先於讀取任何資源（報表不存在時也是這個錯誤）
        // mock 資料：儲存大屏，準備圖片讀取
        prepareDesignedDashboard("scr");
        // mock 方法：沒有資料集查詢許可權
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_QUERY)).thenReturn(false);

        // 呼叫，並斷言異常：完整包不降級，含報表不存在的情況
        assertServiceException(() -> dashboardService.exportDashboard("scr", 2),
                AJ_DASHBOARD_EXPORT_PERMISSION_DENIED, AJ_DATA_SET_QUERY);
        assertServiceException(() -> dashboardService.exportDashboard("none", 2),
                AJ_DASHBOARD_EXPORT_PERMISSION_DENIED, AJ_DATA_SET_QUERY);

        // 斷言：沒有讀資料集和圖片，下載次數沒有增加
        verify(dataSetService, never()).exportDataSetDefinitionList(any());
        imageUtilsMock.verify(() -> AjDashboardImageUtils.read(anyString(), anyLong()), never());
        assertEquals(0L, reportMapper.selectMetaByCode("scr").getDownloadCount());
    }

    @Test
    public void testExportDashboard_imageTooLargeOrNotAnImageKeepsAddress() throws IOException {
        // mock 資料：儲存大屏，準備圖片讀取
        prepareDesignedDashboard("scr");
        // mock 方法
        // 讀到的內容不是圖片：跳過，保留原地址
        imageUtilsMock.when(() -> AjDashboardImageUtils.read(eq(WIDGET_URL), anyLong())).thenReturn(utf8("<svg onload=alert(1)></svg>"));

        // 呼叫
        Map<String, byte[]> entries = readZip(dashboardService.exportDashboard("scr", 0));

        // 斷言：不是圖片的元件圖保留原地址，zip 裡只有 dashboard.json 和背景圖
        String top = entries.keySet().iterator().next().split("/")[0];
        JSONObject json = JSON.parseObject(new String(entries.get(top + "/dashboard.json"), "UTF-8"));
        assertEquals(WIDGET_URL, json.getJSONArray("widgets").getJSONObject(0).getJSONObject("value")
                .getJSONObject("setup").getString("imageAdress"));
        assertEquals(2, entries.size()); // dashboard.json + 背景圖
    }

    @Test
    public void testExportDashboard_largeImages() throws IOException {
        // 6 張 20 MiB 的圖片（單圖上限）：前 5 張共 100 MiB 剛好達到總大小上限，打包；第 6 張超過總上限，保留原地址；臨時目錄匯出後刪除
        // mock 資料：儲存 6 個圖片元件的大屏
        insertReport(reportMapper, "big", SCREEN);
        StringBuilder widgets = new StringBuilder();
        for (int i = 1; i <= 6; i++) {
            widgets.append(i > 1 ? "," : "").append("{\"type\":\"widget-image\",\"value\":{\"setup\":{\"imageAdress\":\"")
                    .append("http://files.test/big").append(i).append(".png\"}}}");
        }
        save(JSON.parseObject("{\"reportCode\":\"big\",\"dashboard\":{\"title\":\"T\"},"
                + "\"widgets\":[" + widgets + "]}"));
        // mock 方法：每張圖片都讀到 20 MiB
        byte[] big = Arrays.copyOf(PNG, 20 * 1024 * 1024);
        imageUtilsMock.when(() -> AjDashboardImageUtils.read(startsWith("http://files.test/big"), anyLong())).thenReturn(big);
        // 準備：記錄匯出前的臨時目錄
        Set<String> tmpDirsBefore = exportTmpDirs();

        // 呼叫：匯出
        byte[] zip = dashboardService.exportDashboard("big", 0);

        // 斷言：dashboard.json 在最前，只打包前 5 張圖片且大小完整，第 6 張保留原地址，臨時目錄已清理
        // 逐條讀取，只統計大小，不把圖片讀進記憶體
        Map<String, Long> sizes = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                byte[] head = IoUtil.readBytes(in, PNG.length); // 最多讀 PNG.length 個位元組，不足時到條目結尾
                if (entry.getName().contains("/image/")) {
                    assertArrayEquals(PNG, head);
                }
                long size = head.length + IoUtil.copy(in, NullOutputStream.NULL_OUTPUT_STREAM);
                sizes.put(entry.getName(), size);
            }
        }
        String top = sizes.keySet().iterator().next().split("/")[0];
        assertEquals(top + "/dashboard.json", sizes.keySet().iterator().next());
        assertEquals(6, sizes.size()); // dashboard.json + 5 張圖片
        sizes.forEach((name, size) -> {
            if (name.startsWith(top + "/image/")) {
                assertEquals((long) big.length, size, name);
            }
        });
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                if (entry.getName().endsWith(".json")) {
                    entries.put(entry.getName(), IoUtil.readBytes(in, false));
                }
            }
        }
        JSONArray exportedWidgets = JSON.parseObject(new String(entries.get(top + "/dashboard.json"), StandardCharsets.UTF_8))
                .getJSONArray("widgets");
        for (int i = 0; i < 5; i++) {
            String address = exportedWidgets.getJSONObject(i).getJSONObject("value").getJSONObject("setup").getString("imageAdress");
            assertTrue(sizes.containsKey(top + "/" + address + ".png"), address);
        }
        assertEquals("http://files.test/big6.png", exportedWidgets.getJSONObject(5).getJSONObject("value")
                .getJSONObject("setup").getString("imageAdress"));
        assertEquals(tmpDirsBefore, exportTmpDirs());
    }

    private static Set<String> exportTmpDirs() {
        String[] names = new File(System.getProperty("java.io.tmpdir")).list((dir, name) -> name.startsWith("aj-dashboard-export-"));
        return names == null ? Collections.emptySet() : new HashSet<>(Arrays.asList(names));
    }

    @Test
    public void testExportDashboard_validation() {
        // 呼叫，並斷言異常：報表不存在
        assertServiceException(() -> dashboardService.exportDashboard("none", 1), AJ_REPORT_NOT_EXISTS);
        // mock 資料：型別不是大屏的報表
        insertReport(reportMapper, "xls", EXCEL);
        // 呼叫，並斷言異常：按編碼和大屏型別取不到，同報表不存在（不讀其他型別報表的內容）
        assertServiceException(() -> dashboardService.exportDashboard("xls", 1), AJ_REPORT_NOT_EXISTS);
        // mock 資料：大屏報表，但還沒有設計
        insertReport(reportMapper, "scr", SCREEN);
        // 呼叫，並斷言異常，下載次數不變
        assertServiceException(() -> dashboardService.exportDashboard("scr", 1), AJ_DASHBOARD_NOT_DESIGNED);
        assertEquals(0L, reportMapper.selectMetaByCode("scr").getDownloadCount());
    }

    @Test
    public void testExportDashboard_unreadableContent() throws IOException {
        // 設計內容原樣儲存、不驗證欄位：讀不出 {dashboard, widgets} 時匯出同未設計，不空指標、不計下載次數
        // mock 資料：登記大屏報表
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        String[] unreadable = {"{}", "{\"widgets\":[]}", "{\"dashboard\":{}}", "{\"dashboard\":\"x\",\"widgets\":[]}",
                "{\"dashboard\":{},\"widgets\":{}}", "{\"dashboard\":{},\"widgets\":[null]}", "{\"dashboard\":{},\"widgets\":[1]}"};
        int version = 0;
        for (String content : unreadable) {
            // 呼叫：儲存照常成功
            assertEquals(version + 1, dashboardService.designDashboard(designReq(report.getId(), "scr", version++, content)));
            // 斷言：匯出按未設計拒絕
            assertServiceException(() -> dashboardService.exportDashboard("scr", 1), AJ_DASHBOARD_NOT_DESIGNED);
        }
        assertEquals(0L, meta("scr").getDownloadCount());

        // 呼叫：元件為空陣列是正常的設計內容，可以匯出
        dashboardService.designDashboard(designReq(report.getId(), "scr", version, "{\"dashboard\":{\"title\":\"空\"},\"widgets\":[]}"));
        Map<String, byte[]> entries = readZip(dashboardService.exportDashboard("scr", 1));
        // 斷言：dashboard.json 的元件為空陣列，下載次數加一
        String top = entries.keySet().iterator().next().split("/")[0];
        JSONObject json = JSON.parseObject(new String(entries.get(top + "/dashboard.json"), StandardCharsets.UTF_8));
        assertEquals("空", json.getJSONObject("dashboard").getString("title"));
        assertEquals(new JSONArray(), json.getJSONArray("widgets"));
        assertEquals(1L, meta("scr").getDownloadCount());
    }

    // ========== 匯入 ==========

    /**
     * 目前格式的 dashboard.json：即設計內容 {dashboard, widgets}，圖片地址為 image/&lt;編號&gt; 時匯入替換
     */
    private static String dashboardJson(String bgAddress, String widgetAddress) {
        return "{\"dashboard\":{\"title\":\"匯入的\",\"backgroundColor\":\"#fff\",\"backgroundImageUrl\":\"" + bgAddress + "\"},"
                + "\"widgets\":[{\"type\":\"widget-image\",\"value\":{\"setup\":{\"imageAdress\":\"" + widgetAddress + "\"},"
                + "\"data\":{\"setCode\":\"s1\"}},\"options\":{\"setup\":[{},{},{},{},{\"value\":\"" + widgetAddress + "\"}]}}]}";
    }

    private static MockMultipartFile zipFile(Map<String, byte[]> entries) {
        return new MockMultipartFile("file", "dashboard.zip", "application/zip", zip(entries));
    }

    @Test
    public void testImportDashboard_imageDirAddressesReplaced() {
        // mock 資料：目標報表，ZIP 裡有背景圖和元件圖
        insertReport(reportMapper, "target", SCREEN);
        String bgId = "11111111-1111-4111-8111-111111111111";
        String wId = "22222222-2222-4222-8222-222222222222";
        Map<String, byte[]> entries = new LinkedHashMap<>();
        // 背景圖、元件圖都是匯出的 image/<編號>：ZIP 裡都有，都重新上傳
        entries.put("f3a9c2d1/dashboard.json", utf8(dashboardJson("image/" + bgId, "image/" + wId)));
        entries.put("f3a9c2d1/image/" + bgId + ".png", PNG);
        entries.put("f3a9c2d1/image/" + wId + ".png", PNG);
        // mock 方法：檔案服務上傳後返回新地址
        when(fileApi.createFile(any(byte[].class), eq(bgId + ".png"))).thenReturn("http://new.test/bg.png");
        when(fileApi.createFile(any(byte[].class), eq(wId + ".png"))).thenReturn("http://new.test/w.png");

        // 呼叫
        dashboardService.importDashboard("target", zipFile(entries));

        // 斷言：圖片地址換成新上傳的地址，options 原樣儲存，每張圖片只上傳一次
        JSONObject result = readContent("target");
        assertEquals("匯入的", dashboardOf(result).getString("title"));
        assertEquals("http://new.test/bg.png", dashboardOf(result).getString("backgroundImageUrl"));
        assertEquals("http://new.test/w.png", setupOf(widgetsOf(result), 0).getString("imageAdress"));
        // options 原樣儲存：圖片元件 options.setup[4] 是圓角，前端也不讀儲存的 options
        assertEquals("image/" + wId, widgetsOf(result).getJSONObject(0).getJSONObject("options")
                .getJSONArray("setup").getJSONObject(4).getString("value"));
        verify(fileApi, times(1)).createFile(any(byte[].class), eq(bgId + ".png"));
        verify(fileApi, times(1)).createFile(any(byte[].class), eq(wId + ".png"));
        verify(fileApi, times(2)).createFile(any(byte[].class), anyString());
        verify(dataSetService, never()).importDataSetDefinitionList(anyList());
    }

    @Test
    public void testImportDashboard_imageReferences() {
        // mock 資料：目標報表
        insertReport(reportMapper, "target", SCREEN);
        // <短編號>/dashboard.json、<短編號>/image/<檔案編號>.png，沒有目錄條目；同一張圖片多處引用時 ZIP 裡只有一份
        String imageA = "51aab235-2235-46b5-8e72-9c15154c85fe";
        String imageB = "476e72d5-598f-498e-91e2-c57017dc6942";
        String missing = "7f0cc7b3-af41-4231-aa36-07e26d387146"; // image/<編號> 形式，但 ZIP 裡沒有這張圖片
        String external = "https://cdn.example.com/static/logo.png";
        String json = "{\"dashboard\":{\"title\":\"T\",\"backgroundImageUrl\":\"image/" + imageB + "\"},\"widgets\":["
                + imageWidget("image/" + imageA) + "," + imageWidget(" image/" + imageA + " ") + ","
                + imageWidget(external) + "," + imageWidget("image/" + missing) + "]}";
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("2BSJyfh2/image/" + imageB + ".png", PNG);
        entries.put("2BSJyfh2/image/" + imageA + ".png", PNG);
        entries.put("2BSJyfh2/dashboard.json", utf8(json));
        // mock 方法：檔案服務上傳後返回新地址
        when(fileApi.createFile(any(byte[].class), eq(imageA + ".png"))).thenReturn("http://new.test/a.png");
        when(fileApi.createFile(any(byte[].class), eq(imageB + ".png"))).thenReturn("http://new.test/b.png");

        // 呼叫
        dashboardService.importDashboard("target", zipFile(entries));

        // 斷言：背景圖、同一圖片的多處引用換成新地址，外鏈和 ZIP 裡沒有的圖片保留原地址，每張圖只上傳一次
        JSONObject result = readContent("target");
        assertEquals("http://new.test/b.png", dashboardOf(result).getString("backgroundImageUrl"));
        JSONArray widgets = widgetsOf(result);
        assertEquals(4, widgets.size());
        // 同一張圖片的兩處引用（含首尾空白）都換成同一個新地址，只上傳一次
        assertEquals("http://new.test/a.png", setupOf(widgets, 0).getString("imageAdress"));
        assertEquals("http://new.test/a.png", setupOf(widgets, 1).getString("imageAdress"));
        // 外鏈、ZIP 裡沒有的圖片：保留原地址，不上傳
        assertEquals(external, setupOf(widgets, 2).getString("imageAdress"));
        assertEquals("image/" + missing, setupOf(widgets, 3).getString("imageAdress"));
        verify(fileApi, times(1)).createFile(any(byte[].class), eq(imageA + ".png"));
        verify(fileApi, times(1)).createFile(any(byte[].class), eq(imageB + ".png"));
        verify(fileApi, times(2)).createFile(any(byte[].class), anyString());
    }

    @Test
    public void testImportDashboard_imageAddressNotMatched() {
        // mock 資料：目標報表
        insertReport(reportMapper, "target", SCREEN);
        String id = "33333333-3333-4333-8333-333333333333";
        Map<String, byte[]> entries = new LinkedHashMap<>();
        // 只認 image/<編號>：AJ-Report 的原下載地址、image 前還有路徑的地址都不匹配
        entries.put("top/dashboard.json", utf8(dashboardJson(
                "http://10.0.0.1:9095/file/download/" + id, "/image/" + id)));
        entries.put("top/image/" + id + ".png", PNG);

        // 呼叫
        dashboardService.importDashboard("target", zipFile(entries));

        // 斷言：地址格式不匹配，保留原地址，不上傳
        JSONObject result = readContent("target");
        assertEquals("http://10.0.0.1:9095/file/download/" + id, dashboardOf(result).getString("backgroundImageUrl"));
        assertEquals("/image/" + id, setupOf(widgetsOf(result), 0).getString("imageAdress"));
        verify(fileApi, never()).createFile(any(byte[].class), anyString());
    }

    private static String imageWidget(String imageAddress) {
        return "{\"type\":\"widget-image\",\"value\":{\"setup\":{\"imageAdress\":\"" + imageAddress + "\"}}}";
    }

    @Test
    public void testImportDashboard_exportThenImportRoundTrip() {
        // mock 資料：儲存帶圖片的大屏，登記目標報表
        prepareDesignedDashboard("scr");
        insertReport(reportMapper, "copy", SCREEN);
        AjDataSetDefinitionBO definition = sampleDefinition();
        // mock 方法：資料集定義、許可權和檔案服務上傳
        when(dataSetService.exportDataSetDefinitionList(any())).thenReturn(Collections.singletonList(definition));
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_CREATE)).thenReturn(true);
        when(dataSetService.containsDataSetDefinitionScript(anyList())).thenReturn(false);
        when(fileApi.createFile(any(byte[].class), anyString())).thenReturn("http://new.test/1.png", "http://new.test/2.png");
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_QUERY)).thenReturn(true);
        // 呼叫：匯出
        byte[] zip = dashboardService.exportDashboard("scr", 2); // 完整包，帶資料集定義

        // 呼叫：匯入到 copy
        dashboardService.importDashboard("copy", new MockMultipartFile("file", "x.zip", "application/zip", zip));

        // 斷言
        JSONObject result = readContent("copy");
        assertEquals("http://new.test/1.png", dashboardOf(result).getString("backgroundImageUrl"));
        assertEquals("http://new.test/2.png", setupOf(widgetsOf(result), 0).getString("imageAdress"));
        assertEquals(EVIL_URL, setupOf(widgetsOf(result), 1).getString("imageAdress"));
        assertEquals(3, widgetsOf(result).size());
        // 資料集定義經 ZIP 往返：判斷含指令碼、匯入拿到的是同一份定義，與匯出的一致（含 status、引數的 required、sort、驗證指令碼）
        verify(dataSetService).containsDataSetDefinitionScript(Collections.singletonList(definition));
        verify(dataSetService).importDataSetDefinitionList(Collections.singletonList(definition));
    }

    @Test
    public void testImportDashboard_dataSetImportFailed_noImageUploaded() {
        // mock 資料：帶圖片和資料集定義的完整包，登記目標報表
        prepareDesignedDashboard("scr");
        insertReport(reportMapper, "copy", SCREEN);
        when(dataSetService.exportDataSetDefinitionList(any())).thenReturn(Collections.singletonList(sampleDefinition()));
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_QUERY)).thenReturn(true);
        byte[] zip = dashboardService.exportDashboard("scr", 2);
        // mock 方法：許可權透過；匯入資料集定義時，引用的資料來源在目前租戶不存在
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_CREATE)).thenReturn(true);
        when(dataSetService.containsDataSetDefinitionScript(anyList())).thenReturn(false);
        doThrow(exception(AJ_DATA_SOURCE_NOT_EXISTS)).when(dataSetService).importDataSetDefinitionList(anyList());

        // 呼叫，並斷言異常
        assertServiceException(() -> dashboardService.importDashboard("copy",
                new MockMultipartFile("file", "x.zip", "application/zip", zip)), AJ_DATA_SOURCE_NOT_EXISTS);
        // 斷言：資料集匯入在上傳圖片之前，失敗時外部儲存沒有寫入；大屏也沒有儲存
        verify(fileApi, never()).createFile(any(byte[].class), anyString());
        assertNull(contentOf("copy"));
    }

    private static AjDataSetDefinitionBO sampleDefinition() {
        return new AjDataSetDefinitionBO().setCode("s1").setName("x").setType("sql")
                .setStatus(CommonStatusEnum.DISABLE.getStatus())
                .setDataSetParams(Collections.singletonList(new AjDataSetDefinitionBO.Param().setName("p")
                        .setRequired(false).setValidationScript("x").setSort(1)))
                .setDataSetTransforms(Collections.emptyList());
    }

    @Test
    public void testExportThenImport_contentAsIs() throws IOException {
        // dashboard.json 就是設計內容：擴充套件欄位、null 值原樣匯出，不補報表編號、編碼、版本號、時間，也不補空物件；匯入原樣寫回
        // mock 資料：儲存帶擴充套件欄位的大屏，登記目標報表
        AjReportDO report = insertReport(reportMapper, "scr", SCREEN);
        String content = "{\"dashboard\":{\"title\":\"T\",\"fitMode\":2,\"custom\":{\"theme\":\"dark\"},\"backgroundImageUrl\":null},"
                + "\"widgets\":[{\"type\":\"widget-text\",\"ext\":[1,2],\"value\":{\"setup\":{\"a\":1},\"widgetId\":\"w1\","
                + "\"remark\":null,\"data\":{\"dataType\":\"dynamicData\",\"dynamicData\":{\"setCode\":\"s1\"}}}}],"
                + "\"designerVersion\":2}";
        dashboardService.designDashboard(designReq(report.getId(), "scr", 0, content));
        insertReport(reportMapper, "copy", SCREEN);

        // 呼叫：匯出（包含資料集引用）
        byte[] zip = dashboardService.exportDashboard("scr", 1);

        // 斷言：dashboard.json 與設計內容一致
        Map<String, byte[]> entries = readZip(zip);
        String top = entries.keySet().iterator().next().split("/")[0];
        JSONObject json = JSON.parseObject(new String(entries.get(top + "/dashboard.json"), StandardCharsets.UTF_8));
        assertEquals(JSON.parseObject(content), json);
        assertTrue(json.getJSONObject("dashboard").containsKey("backgroundImageUrl"));
        assertTrue(json.getJSONArray("widgets").getJSONObject(0).getJSONObject("value").containsKey("remark"));
        for (String key : new String[]{"id", "reportId", "reportCode", "version", "createTime", "updateTime"}) {
            assertFalse(json.containsKey(key), key);
            assertFalse(json.getJSONObject("dashboard").containsKey(key), key);
        }

        // 呼叫：匯入到 copy
        dashboardService.importDashboard("copy", new MockMultipartFile("file", "x.zip", "application/zip", zip));
        // 斷言：設計內容原樣寫入，資料集登記由元件推導
        assertEquals(JSON.parseObject(content), contentJson("copy"));
        assertEquals(Collections.singletonList("s1"), meta("copy").getSetCodes());
        assertEquals(1, meta("copy").getVersion());
    }

    @Test
    public void testImportDashboard_overwriteByCurrentVersion() {
        // mock 資料：已儲存兩次，目前版本 2
        insertReport(reportMapper, "target", SCREEN);
        save(sampleObject("target"));
        save(sampleObject("target", 1));
        String json = "{\"dashboard\":{\"title\":\"匯入的\"},\"widgets\":[{\"type\":\"widget-text\",\"value\":{\"setup\":{\"text\":\"x\"}}}]}";
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8(json));

        // 呼叫：覆蓋匯入
        dashboardService.importDashboard("target", zipFile(entries));

        // 斷言：按庫裡版本更新，版本號加一，內容整體被檔案覆蓋
        assertEquals(3, meta("target").getVersion());
        assertEquals(JSON.parseObject(json), contentJson("target"));
        assertEquals(1, countRows("target", false));
        assertEquals(3, dashboardService.getDashboardDesign("target").getVersion());
        // 匯入前開啟設計器的人（版本 2）再儲存：衝突，不會覆蓋匯入的內容
        assertServiceException(() -> save(sampleObject("target", 2)), AJ_DATA_VERSION_CONFLICT);
        assertEquals("匯入的", dashboardOf(readContent("target")).getString("title"));
    }

    @Test
    public void testImportDashboard_firstTimeCreates() {
        // 目標報表還沒有設計：匯入即首次儲存，版本號 0 加一；設計器重新載入後帶新版本號繼續儲存
        // mock 資料：目標報表還沒有設計
        insertReport(reportMapper, "target", SCREEN);
        // 準備引數
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8(dashboardJson("", "")));

        // 呼叫
        dashboardService.importDashboard("target", zipFile(entries));

        // 斷言：版本號為 1，資料集登記由元件推導，帶 1 可以繼續儲存
        AjDashboardDesignRespVO result = dashboardService.getDashboardDesign("target");
        assertEquals(1, result.getVersion());
        assertEquals(Collections.singletonList("s1"), meta("target").getSetCodes());
        assertEquals(2, save(sampleObject("target", 1)));
    }

    @Test
    public void testExportThenImport_setCodeWithComma() throws IOException {
        // 含逗號的資料集編碼經匯出、匯入原樣往返，匯入後報表行的資料集登記由元件推導（先 dynamicData.setCode，再 data.setCode）
        // mock 資料：儲存兩個元件的大屏，目標報表
        insertReport(reportMapper, "scr", SCREEN);
        save(JSON.parseObject("{\"reportCode\":\"scr\",\"dashboard\":{\"title\":\"T\"},\"widgets\":["
                + "{\"type\":\"widget-barchart\",\"value\":{\"data\":{\"setCode\":\"ignored\",\"dynamicData\":{\"setCode\":\"a,b\"}}}},"
                + "{\"type\":\"widget-table\",\"value\":{\"data\":{\"setCode\":\"c,d\"}}}]}"));
        assertEquals(Arrays.asList("a,b", "c,d"), meta("scr").getSetCodes());
        insertReport(reportMapper, "target", SCREEN);

        // 呼叫：匯出再匯入
        byte[] zip = dashboardService.exportDashboard("scr", 1);
        dashboardService.importDashboard("target", new MockMultipartFile("file", "x.zip", "application/zip", zip));

        // 斷言
        assertEquals(Arrays.asList("a,b", "c,d"), meta("target").getSetCodes());
        assertEquals(1, meta("target").getVersion());
    }

    @Test
    public void testExportThenImport_sliderImages() throws IOException {
        // 輪播圖片元件：image1 是檔案服務的圖片（打包並在匯入時重新上傳），image2 是前端自帶的本地預設圖（原樣保留）；
        // options 原樣儲存，不隨圖片地址改寫
        // mock 資料：儲存帶輪播圖的大屏
        insertReport(reportMapper, "sld", SCREEN);
        JSONObject object = JSON.parseObject("{\"reportCode\":\"sld\",\"dashboard\":{\"title\":\"T\"},"
                + "\"widgets\":[{\"type\":\"widget-slider\",\"value\":{\"setup\":{\"image1\":\"" + WIDGET_URL + "\","
                + "\"image2\":\"/ajreport/slider/default-2.svg\",\"image3\":\"\",\"tabTime\":2500}},"
                + "\"options\":{\"setup\":[{\"name\":\"layerName\"},{\"name\":\"image1\",\"value\":\"" + WIDGET_URL + "\"},"
                + "{\"name\":\"image2\",\"value\":\"/ajreport/slider/default-2.svg\"}]}}]}");
        save(object);
        // mock 方法：圖片讀取
        imageUtilsMock.when(() -> AjDashboardImageUtils.read(eq(WIDGET_URL), anyLong())).thenReturn(PNG);

        // 呼叫：匯出
        byte[] zip = dashboardService.exportDashboard("sld", 0);

        // 斷言：image1 打包並改寫為 image/<編號>，image2 本地預設圖原樣保留
        Map<String, byte[]> entries = readZip(zip);
        String top = entries.keySet().iterator().next().split("/")[0];
        JSONObject setup = JSON.parseObject(new String(entries.get(top + "/dashboard.json"), "UTF-8"))
                .getJSONArray("widgets").getJSONObject(0).getJSONObject("value").getJSONObject("setup");
        assertTrue(setup.getString("image1").matches("image/[0-9a-f\\-]{36}"), setup.getString("image1"));
        assertTrue(entries.containsKey(top + "/" + setup.getString("image1") + ".png"));
        assertEquals("/ajreport/slider/default-2.svg", setup.getString("image2"));
        assertEquals("", setup.getString("image3"));

        // mock 資料：另一個目標報表
        insertReport(reportMapper, "sld2", SCREEN);
        // mock 方法：檔案服務上傳後返回新地址
        when(fileApi.createFile(any(byte[].class), anyString())).thenReturn("http://new.test/s1.png");
        // 呼叫：匯入
        dashboardService.importDashboard("sld2", new MockMultipartFile("file", "x.zip", "application/zip", zip));

        // 斷言：image1 換成新地址，image2 原樣，options 原樣儲存，只上傳一次
        JSONArray widgets = widgetsOf(readContent("sld2"));
        assertEquals("http://new.test/s1.png", setupOf(widgets, 0).getString("image1"));
        assertEquals("/ajreport/slider/default-2.svg", setupOf(widgets, 0).getString("image2"));
        JSONArray options = widgets.getJSONObject(0).getJSONObject("options").getJSONArray("setup");
        assertEquals(WIDGET_URL, options.getJSONObject(1).getString("value"));
        assertEquals("/ajreport/slider/default-2.svg", options.getJSONObject(2).getString("value"));
        verify(fileApi, times(1)).createFile(any(byte[].class), anyString());
    }

    @Test
    public void testImportDashboard_dataSetPermissionBranches() {
        // mock 資料：目標報表，ZIP 帶 dashboard.json 和 dataset.json
        insertReport(reportMapper, "target", SCREEN);
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8(dashboardJson("", "")));
        entries.put("top/dataset.json", utf8("[{\"code\":\"s1\",\"status\":0}]"));

        // 1. 沒有資料集新增許可權：拒絕整個匯入，什麼都不寫
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_CREATE)).thenReturn(false);
        assertServiceException(() -> dashboardService.importDashboard("target", zipFile(entries)),
                AJ_DASHBOARD_IMPORT_PERMISSION_DENIED, AJ_DATA_SET_CREATE);
        assertNull(contentOf("target"));
        verify(dataSetService, never()).importDataSetDefinitionList(anyList());

        // 2. 有新增許可權，但定義含指令碼、沒有指令碼許可權：拒絕
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_CREATE)).thenReturn(true);
        when(dataSetService.containsDataSetDefinitionScript(anyList())).thenReturn(true);
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_SCRIPT)).thenReturn(false);
        assertServiceException(() -> dashboardService.importDashboard("target", zipFile(entries)),
                AJ_DASHBOARD_IMPORT_PERMISSION_DENIED, AJ_DATA_SET_SCRIPT);
        assertNull(contentOf("target"));
        verify(dataSetService, never()).importDataSetDefinitionList(anyList());

        // 3. 兩個許可權都有：匯入資料集定義，並儲存大屏
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_SCRIPT)).thenReturn(true);
        dashboardService.importDashboard("target", zipFile(entries));
        verify(dataSetService).importDataSetDefinitionList(anyList());
        assertNotNull(contentOf("target"));

        // 4. 不含指令碼時只需要新增許可權，不檢查指令碼許可權
        reset(securityFrameworkService, dataSetService);
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_CREATE)).thenReturn(true);
        when(dataSetService.containsDataSetDefinitionScript(anyList())).thenReturn(false);
        dashboardService.importDashboard("target", zipFile(entries));
        verify(securityFrameworkService, never()).hasPermission(AJ_DATA_SET_SCRIPT);
    }

    @Test
    public void testImportDashboard_invalidDataSetDefinitionBeforeAnyWrite() {
        // 資料集定義不合法（如仍是 AJ 的鍵名）：在判斷含指令碼時就丟擲，圖片還沒上傳，資料集、大屏都沒有寫入
        // mock 資料：目標報表，ZIP 帶圖片和舊鍵名的 dataset.json
        insertReport(reportMapper, "target", SCREEN);
        String wId = "22222222-2222-4222-8222-222222222222";
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8(dashboardJson("", "image/" + wId)));
        entries.put("top/image/" + wId + ".png", PNG);
        entries.put("top/dataset.json", utf8("[{\"setCode\":\"s1\",\"setName\":\"x\",\"setType\":\"sql\"}]"));
        // mock 方法：許可權透過，判斷含指令碼時丟擲資料集定義不合法
        when(securityFrameworkService.hasPermission(AJ_DATA_SET_CREATE)).thenReturn(true);
        when(dataSetService.containsDataSetDefinitionScript(anyList()))
                .thenThrow(exception(AJ_DATA_SET_DEFINITION_INVALID, "資料集編碼不能為空"));

        // 呼叫，並斷言異常
        assertServiceException(() -> dashboardService.importDashboard("target", zipFile(entries)),
                AJ_DATA_SET_DEFINITION_INVALID, "資料集編碼不能為空");
        // 斷言：沒有上傳圖片，沒有匯入資料集，大屏沒有寫入
        verify(dataSetService).containsDataSetDefinitionScript(Collections.singletonList(new AjDataSetDefinitionBO())); // 舊鍵名不讀
        verify(fileApi, never()).createFile(any(byte[].class), anyString());
        verify(dataSetService, never()).importDataSetDefinitionList(anyList());
        assertNull(contentOf("target"));
    }

    @Test
    public void testImportDashboard_dataSetJsonInvalidShape() {
        // dataset.json 的形狀不對：解析時整體拒絕，許可權還沒判斷，圖片還沒上傳，資料集、大屏都沒有寫入
        // mock 資料：目標報表
        insertReport(reportMapper, "target", SCREEN);
        String wId = "22222222-2222-4222-8222-222222222222";
        // 準備引數：各種形狀不對的 dataset.json
        String[] invalids = {
                "{\"code\":\"s1\"}", // 頂層不是陣列
                "\"x\"", "[1]", "[\"x\"]", "[[1]]", // 陣列元素不是物件
                "[{\"code\":\"s1\",\"dataSetParams\":\"oops\"}]", // 引數、轉換不是陣列
                "[{\"code\":\"s1\",\"dataSetParams\":{\"name\":\"p\"}}]",
                "[{\"code\":\"s1\",\"dataSetTransforms\":[\"x\"]}]", // 引數、轉換的元素不是物件
                "[{\"code\":\"s1\",\"dataSetParams\":[1]}]",
                "[{\"code\":\"s1\",\"query\":{\"apiUrl\":\"http://a\"}}]", // 欄位型別不對
                "[{\"code\":\"s1\",\"status\":\"x\"}]",
                "[{\"code\":\"s1\",\"dataSetParams\":[{\"name\":\"p\",\"sort\":\"x\"}]}]",
                // 不做標量轉換：字串數字、小數、數字布林、數字寫成字串欄位都拒絕
                "[{\"code\":\"s1\",\"status\":\"1\"}]",
                "[{\"code\":\"s1\",\"status\":1.5}]",
                "[{\"code\":\"s1\",\"dataSetParams\":[{\"name\":\"p\",\"required\":0}]}]",
                "[{\"code\":\"s1\",\"dataSetParams\":[{\"name\":\"p\",\"required\":\"true\"}]}]",
                "[{\"code\":123}]",
                "[{\"code\":\"s1\"}] x", // 末尾有多餘內容
                "[{'code':'s1'}]", // 非標準語法
                "[{\"code\":\"s1\"}",
        };
        // mock 方法：許可權全部透過（但不應被檢查）
        when(securityFrameworkService.hasPermission(anyString())).thenReturn(true);
        for (String invalid : invalids) {
            // 準備引數：每個不合法的 dataset.json 配一個 dashboard.json 和圖片
            Map<String, byte[]> entries = new LinkedHashMap<>();
            entries.put("top/dashboard.json", utf8(dashboardJson("", "image/" + wId)));
            entries.put("top/image/" + wId + ".png", PNG);
            entries.put("top/dataset.json", utf8(invalid));

            // 呼叫，並斷言異常
            assertServiceException(() -> dashboardService.importDashboard("target", zipFile(entries)),
                    AJ_DASHBOARD_IMPORT_FILE_INVALID, "dataset.json 不是合法的資料集定義");
        }
        // 斷言：沒有檢查許可權，沒有碰資料集和檔案服務，大屏沒有寫入
        verify(securityFrameworkService, never()).hasPermission(anyString());
        verifyNoInteractions(dataSetService);
        verify(fileApi, never()).createFile(any(byte[].class), anyString());
        assertNull(contentOf("target"));
    }

    @Test
    public void testImportDashboard_dataSetJsonBinding() {
        // 合法 JSON 繫結成資料集定義：鍵名區分大小寫，舊鍵名、多餘欄位不讀；null 元素原樣交給資料集驗證（拒絕），
        // 空陣列、空檔案當成沒有資料集定義
        // mock 資料：目標報表
        insertReport(reportMapper, "target", SCREEN);
        // mock 方法
        when(securityFrameworkService.hasPermission(anyString())).thenReturn(true);
        when(dataSetService.containsDataSetDefinitionScript(anyList())).thenReturn(false);
        // 準備引數：dataset.json 裡有 null 元素、舊鍵名和多餘欄位
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8(dashboardJson("", "")));
        entries.put("top/dataset.json", utf8("[null,{\"CODE\":\"c1\",\"setCode\":\"c2\",\"code\":\"s1\",\"name\":\"x\","
                + "\"type\":\"sql\",\"id\":9,\"version\":3,\"enableFlag\":0,\"status\":1,"
                + "\"dataSetParamDtoList\":[{\"paramName\":\"q\"}],\"dataSetParams\":[null,{\"name\":\"p\",\"paramName\":\"q\",\"sort\":2}],"
                + "\"dataSetTransforms\":[]}]"));

        // 呼叫
        dashboardService.importDashboard("target", zipFile(entries));

        // 斷言：只繫結新鍵名，其餘忽略，null 元素原樣交給資料集 Service
        AjDataSetDefinitionBO expected = new AjDataSetDefinitionBO().setCode("s1").setName("x").setType("sql").setStatus(1)
                .setDataSetParams(Arrays.asList(null, new AjDataSetDefinitionBO.Param().setName("p").setSort(2)))
                .setDataSetTransforms(Collections.emptyList());
        verify(dataSetService).containsDataSetDefinitionScript(Arrays.asList(null, expected));
        verify(dataSetService).importDataSetDefinitionList(Arrays.asList(null, expected));

        // 空陣列、空白：沒有資料集定義，不需要許可權
        for (String empty : new String[]{"[]", " ", "null"}) {
            reset(securityFrameworkService, dataSetService);
            entries.put("top/dataset.json", utf8(empty));
            dashboardService.importDashboard("target", zipFile(entries));
            verifyNoInteractions(securityFrameworkService, dataSetService);
        }
    }

    @Test
    public void testImportDashboard_dataSetJsonTextKeptWithXss() {
        // 宿主開啟 XSS（yudao.xss.enable）時，JsonUtils 的 ObjectMapper 會清理字串；dataset.json 用專用讀取器，查詢、指令碼逐字保留
        // mock 資料：目標報表
        insertReport(reportMapper, "target", SCREEN);
        // mock 方法
        when(securityFrameworkService.hasPermission(anyString())).thenReturn(true);
        when(dataSetService.containsDataSetDefinitionScript(anyList())).thenReturn(false);
        // 準備引數：查詢和指令碼里帶會被 XSS 清理的字元
        String query = "select amount from sales where amount < 10 and label = 'A&B'";
        String script = "function dataTransform(data){return data.filter(d => d.a < 1 && d.b > 0)}";
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8(dashboardJson("", "")));
        entries.put("top/dataset.json", JsonUtils.toJsonByte(Collections.singletonList(new AjDataSetDefinitionBO()
                .setCode("s1").setName("x").setType("sql").setQuery(query)
                .setDataSetTransforms(Collections.singletonList(new AjDataSetDefinitionBO.Transform().setType("js").setTransformScript(script))))));
        // 準備：臨時把 JsonUtils 換成帶 XSS 清理的 ObjectMapper，結束後還原
        ObjectMapper original = JsonUtils.getObjectMapper();
        JsonUtils.init(tools.jackson.databind.json.JsonMapper.builder().addModule(new SimpleModule().addDeserializer(String.class,
                new XssStringJsonDeserializer(new XssProperties(), new AntPathMatcher(), new JsoupXssCleaner()))).build());
        try {
            assertNotEquals(query, JsonUtils.parseObject(JsonUtils.toJsonString(query), String.class)); // 前提：XSS 生效

            // 呼叫：匯入
            dashboardService.importDashboard("target", zipFile(entries));
        } finally {
            JsonUtils.init(original);
        }

        // 斷言：查詢、指令碼逐字保留，沒有被 XSS 清理
        verify(dataSetService).importDataSetDefinitionList(argThat(list -> query.equals(list.get(0).getQuery())
                && script.equals(list.get(0).getDataSetTransforms().get(0).getTransformScript())));
    }

    @Test
    public void testImportDashboard_withoutDataSet_noPermissionNeeded() {
        // mock 資料：目標報表
        insertReport(reportMapper, "target", SCREEN);
        // 準備引數：ZIP 裡沒有 dataset.json
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("dashboard.json", utf8(dashboardJson("", "")));

        // 呼叫
        dashboardService.importDashboard("target", zipFile(entries));

        // 斷言：大屏已儲存，沒有檢查任何許可權
        assertNotNull(contentOf("target"));
        verify(securityFrameworkService, never()).hasPermission(anyString());
    }

    @Test
    public void testImportDashboard_limitsAndInvalidFiles() {
        // mock 資料：目標報表
        insertReport(reportMapper, "target", SCREEN);
        // 呼叫，並斷言異常：逐個構造非法 ZIP（條目數、路徑穿越、檔案型別、缺檔案、dashboard.json、圖片內容），都被拒絕且不寫入
        // 條目數
        Map<String, byte[]> many = new LinkedHashMap<>();
        many.put("top/dashboard.json", utf8(dashboardJson("", "")));
        for (int i = 0; i < 500; i++) {
            many.put("top/image/i" + i + ".png", PNG);
        }
        assertServiceException(() -> dashboardService.importDashboard("target", zipFile(many)),
                AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED, "條目數超過 500");
        // 路徑穿越
        Map<String, byte[]> traversal = new LinkedHashMap<>();
        traversal.put("top/dashboard.json", utf8(dashboardJson("", "")));
        traversal.put("../../evil.png", PNG);
        assertServiceException(() -> dashboardService.importDashboard("target", zipFile(traversal)),
                AJ_DASHBOARD_IMPORT_FILE_INVALID, "條目名不合法：../../evil.png");
        // 不是預期的檔案型別
        Map<String, byte[]> badType = new LinkedHashMap<>();
        badType.put("top/dashboard.json", utf8(dashboardJson("", "")));
        badType.put("top/evil.jsp", utf8("<% %>"));
        assertServiceException(() -> dashboardService.importDashboard("target", zipFile(badType)),
                AJ_DASHBOARD_IMPORT_FILE_INVALID, "不支援的檔案：top/evil.jsp");
        // 缺 dashboard.json、不是 ZIP、空檔案
        Map<String, byte[]> noJson = new LinkedHashMap<>();
        noJson.put("top/image/a.png", PNG);
        assertServiceException(() -> dashboardService.importDashboard("target", zipFile(noJson)),
                AJ_DASHBOARD_IMPORT_FILE_INVALID, "缺少 dashboard.json");
        assertServiceException(() -> dashboardService.importDashboard("target",
                new MockMultipartFile("file", "a.zip", "application/zip", utf8("plain text"))),
                AJ_DASHBOARD_IMPORT_FILE_INVALID, "缺少 dashboard.json");
        assertServiceException(() -> dashboardService.importDashboard("target",
                new MockMultipartFile("file", "a.zip", "application/zip", new byte[0])),
                AJ_DASHBOARD_IMPORT_FILE_INVALID, "檔案為空");
        // dashboard.json 不是 JSON 物件
        Map<String, byte[]> notJson = new LinkedHashMap<>();
        notJson.put("top/dashboard.json", utf8("not json"));
        assertServiceException(() -> dashboardService.importDashboard("target", zipFile(notJson)),
                AJ_DASHBOARD_IMPORT_FILE_INVALID, "dashboard.json 不是合法的 JSON 物件");
        // dashboard.json 不是 {dashboard, widgets}：缺 dashboard、缺 widgets、元件放在 dashboard 裡、widgets 不是陣列、元件不是物件
        for (String json : new String[]{"null", "{}", "{\"widgets\":[]}", "{\"dashboard\":{\"title\":\"t\"}}",
                "{\"dashboard\":{\"widgets\":[]}}", "{\"dashboard\":\"x\",\"widgets\":[]}",
                "{\"dashboard\":{},\"widgets\":{}}", "{\"dashboard\":{},\"widgets\":[1]}"}) {
            Map<String, byte[]> entries = new LinkedHashMap<>();
            entries.put("top/dashboard.json", utf8(json));
            assertServiceException(() -> dashboardService.importDashboard("target", zipFile(entries)),
                    AJ_DASHBOARD_IMPORT_FILE_INVALID, "dashboard.json 需要 dashboard 物件和 widgets 元件陣列");
        }
        // 引用的圖片不是圖片：拒絕，且沒有上傳
        String id = "33333333-3333-4333-8333-333333333333";
        Map<String, byte[]> fakeImage = new LinkedHashMap<>();
        fakeImage.put("top/dashboard.json", utf8(dashboardJson("image/" + id, "")));
        fakeImage.put("top/image/" + id + ".png", utf8("<script>alert(1)</script>"));
        assertServiceException(() -> dashboardService.importDashboard("target", zipFile(fakeImage)),
                AJ_DASHBOARD_IMPORT_FILE_INVALID, "圖片 " + id + " 不是支援的圖片格式");
        verify(fileApi, never()).createFile(any(byte[].class), anyString());
        // 以上都沒有寫入
        assertNull(contentOf("target"));
    }

    @Test
    public void testImportDashboard_unreferencedImageNotUploaded() {
        // mock 資料：目標報表
        insertReport(reportMapper, "target", SCREEN);
        // 準備引數：ZIP 裡有一張沒被引用的圖片
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8(dashboardJson("", "")));
        entries.put("top/image/44444444-4444-4444-8444-444444444444.png", PNG);

        // 呼叫
        dashboardService.importDashboard("target", zipFile(entries));

        // 斷言：沒被引用的圖片不上傳
        verify(fileApi, never()).createFile(any(byte[].class), anyString());
    }

    @Test
    public void testImportDashboard_targetValidation() {
        // 準備引數
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8(dashboardJson("", "")));
        // 呼叫，並斷言異常：目標報表不存在
        assertServiceException(() -> dashboardService.importDashboard("none", zipFile(entries)), AJ_REPORT_NOT_EXISTS);
        // mock 資料：型別不是大屏的報表
        insertReport(reportMapper, "xls", EXCEL);
        // 呼叫，並斷言異常
        assertServiceException(() -> dashboardService.importDashboard("xls", zipFile(entries)),
                AJ_DASHBOARD_REPORT_TYPE_INVALID, "xls");
    }

    /**
     * 取數用例預設使用的大屏報表編碼，見 setUp
     */
    private static final String CHART_REPORT_CODE = "chart_scr";
    private static final String SCREEN = "screen";
    private static final String EXCEL = "excel";
    private static final List<String> ALL_TYPES = Arrays.asList(SCREEN, EXCEL, "word", "pdf", "print");
    /**
     * 最小的合法 PNG 檔案頭（識別格式只看檔案頭）
     */
    private static final byte[] PNG = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0, 1, 2, 3};

    private static AjReportDO insertReport(AjReportMapper mapper, String code, String type) {
        AjReportDO report = new AjReportDO().setName("名稱-" + code).setCode(code).setType(type)
                .setGroupName("分組").setDescription("描述").setAuthor("作者").setDownloadCount(0L);
        report.setStatus(CommonStatusEnum.ENABLE.getStatus());
        mapper.insert(report);
        return report;
    }

    /**
     * 讀報表行的設計內容（content 列）；報表不存在時為 null。繞過 Service，直接看庫裡存了什麼
     */
    private String contentOf(String reportCode) {
        AjReportDO report = reportMapper.selectWithContentByCode(reportCode, ALL_TYPES);
        return report == null ? null : report.getContent();
    }

    private JSONObject contentJson(String reportCode) {
        return JSON.parseObject(contentOf(reportCode));
    }

    /**
     * 經登入詳情讀設計內容：解析詳情裡原樣返回的 content，便於取欄位；還沒儲存過設計時為 null
     */
    private JSONObject readContent(String reportCode) {
        return parseDesignContent(dashboardService.getDashboardDesign(reportCode));
    }

    /**
     * 經匿名分享讀設計內容，同 {@link #readContent(String)}
     */
    private JSONObject readShareContent(Long reportId) {
        return parseDesignContent(dashboardService.getDashboardForShare(reportId));
    }

    private static JSONObject parseDesignContent(AjDashboardDesignRespVO design) {
        return design.getContent() == null ? null : JSON.parseObject(design.getContent());
    }

    private static JSONObject dashboardOf(JSONObject content) {
        return content.getJSONObject("dashboard");
    }

    private static JSONArray widgetsOf(JSONObject content) {
        return content.getJSONArray("widgets");
    }

    /**
     * 第 index 個元件的 value.setup
     */
    private static JSONObject setupOf(JSONArray widgets, int index) {
        return widgets.getJSONObject(index).getJSONObject("value").getJSONObject("setup");
    }

    /**
     * 讀報表後設資料（不含 content）
     */
    private AjReportDO meta(String reportCode) {
        return reportMapper.selectMetaByCode(reportCode);
    }

    /**
     * 模擬設計器儲存：請求裡沒帶的報表編號、版本號，取庫裡目前的（相當於剛開啟頁面時詳情返回的）；不改動傳入的物件
     */
    private Integer save(JSONObject object) {
        AjDashboardDesignReqVO request = designReq(object);
        AjReportDO report = meta(request.getReportCode());
        if (report != null) {
            if (request.getReportId() == null) {
                request.setReportId(report.getId());
            }
            if (request.getVersion() == null) {
                request.setVersion(report.getVersion());
            }
        }
        return dashboardService.designDashboard(request);
    }

    /**
     * 按設計器的方式拼儲存請求：用例裡的報表編號、編碼、版本號放頂層，{dashboard, widgets} 序列化成設計內容
     */
    private static AjDashboardDesignReqVO designReq(JSONObject object) {
        return designReq(object.getLong("reportId"), object.getString("reportCode"), object.getInteger("version"),
                designContent(object));
    }

    private static AjDashboardDesignReqVO designReq(Long reportId, String reportCode, Integer version, String content) {
        return new AjDashboardDesignReqVO().setReportId(reportId).setReportCode(reportCode).setVersion(version).setContent(content);
    }

    /**
     * 設計器生成的設計內容：{dashboard, widgets} 的 JSON 串
     */
    private static String designContent(JSONObject object) {
        return JSON.toJSONString(new JSONObject().fluentPut("dashboard", object.get("dashboard"))
                .fluentPut("widgets", object.get("widgets")));
    }

    /**
     * @param entries 條目名 -> 內容，按迭代順序寫入；條目名以 / 結尾為目錄條目
     */
    private static byte[] zip(Map<String, byte[]> entries) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                if (!entry.getKey().endsWith("/")) {
                    zip.write(entry.getValue());
                }
                zip.closeEntry();
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return out.toByteArray();
    }

    private static byte[] utf8(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

}
