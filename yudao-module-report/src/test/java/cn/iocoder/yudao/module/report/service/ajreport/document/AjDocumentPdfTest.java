package cn.iocoder.yudao.module.report.service.ajreport.document;

import cn.hutool.core.codec.Base64;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.mybatis.core.util.MyBatisUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.config.TenantProperties;
import cn.iocoder.yudao.framework.tenant.core.db.TenantDatabaseInterceptor;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportViewScopeEnum;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.AjDocumentController;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentImportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentPreviewReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.AjShareAccessController;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareCreateReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareDocumentReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareDocumentRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.share.AjShareDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.report.AjReportMapper;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.share.AjShareMapper;
import cn.iocoder.yudao.module.report.dal.redis.ajreport.AjShareVerifyRedisDAO;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.pdf.AjPdfImporterTest;
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordTestFixtures;
import cn.iocoder.yudao.module.report.service.ajreport.dashboard.AjDashboardService;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import cn.iocoder.yudao.module.report.service.ajreport.document.handler.AjDocumentExcelHandler;
import cn.iocoder.yudao.module.report.service.ajreport.document.handler.AjDocumentPdfHandler;
import cn.iocoder.yudao.module.report.service.ajreport.document.handler.AjDocumentWordHandler;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportServiceImpl;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareAccessServiceImpl;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareService;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareServiceImpl;
import cn.iocoder.yudao.module.report.service.ajreport.print.AjPrintService;
import cn.iocoder.yudao.module.system.api.dict.DictDataApi;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.permission.RoleApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import jakarta.annotation.Resource;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtensionConfig;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DASHBOARD_SHARE;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DOCUMENT_DESIGN;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DOCUMENT_SHARE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link AjDocumentServiceImpl} 的單元測試：H2
 *
 * 跨租戶的用例見 @Nested 分組 {@link TenantTest}；匿名分享的跨層鏈路見 @Nested 分組 {@link ShareTest}。
 * 底圖 PDF 由 {@link AjPdfImporterTest#basePdf(boolean)} 現場生成；畫文字的用例要系統裡有中文字型，找不到時跳過
 *
 * @author 芋道原始碼
 */
@Import({AjDocumentServiceImpl.class, AjDocumentExcelHandler.class, AjDocumentWordHandler.class, AjDocumentPdfHandler.class, AjReportServiceImpl.class, AjDocumentController.class, AjDocumentPdfTest.PropertiesConfig.class})
@SpringExtensionConfig(useTestClassScopedExtensionContext = true)
public class AjDocumentPdfTest extends BaseDbUnitTest {

    private static final Long TENANT_ID = 2L;
    private static final Long OTHER_TENANT_ID = 3L;

    private static final String REPORT_CODE = "pdf_invoice";
    private static final String PDF = "pdf";
    private static final String SET_PARAM = "{\"order\":{\"orderNo\":\"A001\"}}";
    /**
     * PDF 快照：欄位順序、空白、未知鍵按原樣儲存，讀取時逐位元組相同
     */
    private static final String PDF_JSON = "{\"schema\":\"univer-pdf-unit\", \"id\":\"pdf-1\",\"x-unknown\":{\"k\":[1,2.50,null]}}";

    @Resource
    private AjDocumentServiceImpl documentService;
    @Resource
    private AjDocumentController documentController;
    @Resource
    private AjDocumentPdfHandler pdfHandler;
    @MockitoSpyBean
    private AjReportServiceImpl reportService;
    @Resource
    private AjReportMapper reportMapper;

    @Resource
    private DataSource dataSource;

    @MockitoBean
    private AjDataSetService dataSetService;
    @MockitoBean
    private DictDataApi dictDataApi;
    @MockitoBean
    private SecurityFrameworkService securityFrameworkService;
    @MockitoBean
    private AdminUserApi adminUserApi;
    @MockitoBean
    private RoleApi roleApi;
    @MockitoBean
    private PermissionApi permissionApi;
    @MockitoBean
    private AjShareService shareService;

    @BeforeEach
    public void setUp() {
        // 原來的後台用例隱含「有設計許可權」：這裡顯式授予，沒有設計許可權的用例再改成 false
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true);
    }

    @AfterEach
    public void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    // ========== 工具 ==========

    private AjReportDO insertReport(String code, String type) {
        AjReportDO report = AjReportDO.builder().name("發票套打").code(code).groupName("演示").type(type).build();
        reportMapper.insert(report);
        return report;
    }

    private AjDocumentDesignReqVO saveReq(String code, List<String> setCodes, String setParam, String content, Integer version) {
        AjReportDO report = reportMapper.selectMetaByCode(code);
        AjDocumentDesignReqVO reqVO = new AjDocumentDesignReqVO();
        reqVO.setReportId(report != null ? report.getId() : null);
        reqVO.setReportCode(code);
        reqVO.setSetCodes(setCodes);
        reqVO.setSetParam(setParam);
        reqVO.setContent(content);
        reqVO.setVersion(version);
        return reqVO;
    }

    private static AjDocumentPreviewReqVO previewReq(String reportCode, String setParam) {
        AjDocumentPreviewReqVO reqVO = new AjDocumentPreviewReqVO();
        reqVO.setReportCode(reportCode);
        reqVO.setSetParam(setParam);
        return reqVO;
    }

    private static Map<String, Object> params(String... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put(keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    /**
     * 報表目前的版本號：設計器開啟時從詳情裡拿到，儲存時帶回；從未儲存過內容的報表通常是 0
     */
    private Integer version(String code) {
        return reportMapper.selectMetaByCode(code).getVersion();
    }

    /**
     * 報表編號：匿名分享按驗證權杖時確認的編號取內容
     */
    private Long id(String code) {
        return reportMapper.selectMetaByCode(code).getId();
    }

    /**
     * 帶內容讀出 PDF 報表行
     */
    private AjReportDO selectReport(String code) {
        return reportMapper.selectWithContentByCode(code, Collections.singletonList(PDF));
    }

    /**
     * 繞過儲存驗證，直接把內容寫在報表行上（模擬庫裡已有的、瀏覽器端匯入的快照）
     */
    private void writeContent(String code, String content) {
        reportMapper.update(new AjReportDO().setContent(content), new LambdaUpdateWrapper<AjReportDO>().eq(AjReportDO::getCode, code));
    }

    /**
     * 按報表編碼統計已儲存過內容的未刪除報表行數：內容與報表在同一行，沒儲存過內容的行不算
     */
    private int countContentRows(String reportCode) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_report\""
                + " where \"code\" = ? and \"deleted\" = false and \"content\" is not null", Integer.class, reportCode);
    }

    private int countRows(String reportCode, boolean deleted) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_report\""
                + " where \"code\" = ? and \"deleted\" = ?", Integer.class, reportCode, deleted);
    }

    private static void mockLogin(Long userId) {
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setUserType(UserTypeEnum.ADMIN.getValue()),
                new MockHttpServletRequest());
    }

    /**
     * 套打範本：底圖兩頁，第 1 頁疊加客戶、單號、明細表；另引用未登記的資料集 other
     */
    static String templateJson() throws Exception {
        JSONObject snapshot = JSON.parseObject(new String(JSON.toJSONBytes(
                cn.iocoder.yudao.module.report.framework.ajreport.core.pdf.AjPdfImporter.read(AjPdfImporterTest.basePdf(false), "invoice.pdf")
                        .getSnapshot()), StandardCharsets.UTF_8));
        String pageId = snapshot.getJSONObject("document").getJSONArray("pageOrder").getString(0);
        JSONObject elements = snapshot.getJSONObject("editState").getJSONObject("elementsByPage").getJSONObject(pageId);
        JSONArray order = snapshot.getJSONObject("editState").getJSONObject("elementOrderByPage").getJSONArray(pageId);
        JSONObject customer = new JSONObject().fluentPut("id", "customer").fluentPut("type", "text").fluentPut("content", "客戶：${order.customer}")
                .fluentPut("transform", new JSONObject().fluentPut("left", 50).fluentPut("top", 120).fluentPut("width", 300).fluentPut("height", 24));
        JSONObject orderNo = new JSONObject().fluentPut("id", "orderNo").fluentPut("type", "text").fluentPut("content", "")
                .fluentPut("bindingField", "order.orderNo").fluentPut("style", new JSONObject().fluentPut("fontSize", 14))
                .fluentPut("transform", new JSONObject().fluentPut("left", 50).fluentPut("top", 150).fluentPut("width", 300).fluentPut("height", 24));
        JSONObject other = new JSONObject().fluentPut("id", "other").fluentPut("type", "text").fluentPut("content", "${other.x}")
                .fluentPut("transform", new JSONObject().fluentPut("left", 50).fluentPut("top", 180).fluentPut("width", 300).fluentPut("height", 24));
        JSONObject table = new JSONObject().fluentPut("id", "items").fluentPut("type", "table").fluentPut("bindingField", "items")
                .fluentPut("columns", JSONArray.of(new JSONObject().fluentPut("header", "品名").fluentPut("field", "name").fluentPut("widthRatio", 2),
                        new JSONObject().fluentPut("header", "金額").fluentPut("field", "amount").fluentPut("format", "currency")))
                .fluentPut("transform", new JSONObject().fluentPut("left", 50).fluentPut("top", 220).fluentPut("width", 400).fluentPut("height", 200));
        for (JSONObject element : Arrays.asList(customer, orderNo, other, table)) {
            elements.put(element.getString("id"), element);
            order.add(element.getString("id"));
        }
        snapshot.getJSONObject("metadata").fluentPut("sampleData", new JSONObject().fluentPut("order.customer", "示例客戶"));
        return snapshot.toJSONString();
    }

    private void mockData() {
        when(dataSetService.getDataSetDataPage(eq("order"), any())).thenReturn(new PageResult<>(Collections.singletonList(
                new JSONObject().fluentPut("customer", "張三").fluentPut("orderNo", "INV-2026-001")), 0L));
        when(dataSetService.getDataSetDataPage(eq("items"), any())).thenReturn(new PageResult<>(Arrays.asList(
                new JSONObject().fluentPut("name", "鋼筆").fluentPut("amount", 1234.5),
                new JSONObject().fluentPut("name", "筆記本").fluentPut("amount", 20)), 0L));
    }

    private String saveTemplate(String setParam) throws Exception {
        insertReport(REPORT_CODE, PDF);
        String template = templateJson();
        documentService.designDocument(saveReq(REPORT_CODE, Arrays.asList("order", "items"), setParam, template, 0));
        return template;
    }

    // ========== get / save ==========

    @Test
    public void testGetPdfController_notSavedYet_basicInfoThenSavedContent() {
        // mock 資料：新建的 PDF 報表還沒有內容；另有 Word 報表、大屏
        AjReportDO report = insertReport(REPORT_CODE, PDF);
        insertReport("word_demo", "word");
        insertReport("screen_demo", "screen");

        // 呼叫：讀未儲存內容的 PDF 報表；斷言：報表編號、編碼、名稱、型別和報表目前的版本號照常返回，內容、資料集、引數為空
        AjDocumentDesignRespVO unsaved = documentController.getDocumentDesign(REPORT_CODE).getData();
        assertEquals(report.getId(), unsaved.getReportId());
        assertEquals(REPORT_CODE, unsaved.getReportCode());
        assertEquals("發票套打", unsaved.getReportName());
        assertEquals(PDF, unsaved.getReportType());
        assertEquals(0, unsaved.getVersion());
        assertNull(unsaved.getContent());
        assertNull(unsaved.getSetCodes());
        assertNull(unsaved.getSetParam());
        // 斷言：報表不存在、不是資料報表（大屏）時返回 null
        assertNull(documentController.getDocumentDesign("no_such_code").getData());
        assertNull(documentController.getDocumentDesign("screen_demo").getData());
        // 斷言：介面不分型別，Word 報表的編碼按庫裡的型別返回；頁面按 reportType 判斷是不是本設計器的報表
        assertEquals("word", documentController.getDocumentDesign("word_demo").getData().getReportType());

        // 呼叫：帶報表目前的版本號首次儲存，再讀取；斷言：原樣返回內容、版本號、報表資訊
        assertEquals(1, documentController.designDocument(saveReq(REPORT_CODE, Collections.singletonList("order"), SET_PARAM, PDF_JSON,
                unsaved.getVersion())).getData());
        AjDocumentDesignRespVO saved = documentController.getDocumentDesign(REPORT_CODE).getData();
        assertEquals(PDF_JSON, saved.getContent());
        assertEquals(Collections.singletonList("order"), saved.getSetCodes());
        assertEquals(SET_PARAM, saved.getSetParam());
        assertEquals(1, saved.getVersion());
        assertEquals(report.getId(), saved.getReportId());
        assertEquals(PDF, saved.getReportType());
    }

    @Test
    public void testSavePdf_versionConflictAndValidation() {
        // mock 資料：登記 PDF 報表、Word 報表、大屏
        insertReport(REPORT_CODE, PDF);
        insertReport("word_demo", "word");
        insertReport("screen_demo", "screen");

        // 呼叫：首次儲存（帶目前的版本號 0）、帶版本號更新；斷言：版本號遞增
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, null, null, PDF_JSON, 0)));
        assertEquals(2, documentService.designDocument(saveReq(REPORT_CODE, null, null, "{\"id\":\"B\"}", 1)));
        assertEquals("{\"id\":\"B\"}", documentService.getDocumentDesign(REPORT_CODE).getContent());
        // 呼叫，並斷言異常：版本號過期；不帶版本號（從未儲存過的報表也一樣）
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, PDF_JSON, 1)), AJ_DATA_VERSION_CONFLICT);
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, PDF_JSON, null)), AJ_REPORT_VERSION_REQUIRED);
        // 呼叫，並斷言異常：報表編號不一致（刪除後同編碼重建）、沒帶報表編號，報表不存在、不是資料報表（大屏）；
        // Word 報表按庫裡的型別由 Word 的處理類驗證內容（錯誤碼是 Word 的），請求不指定型別
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, PDF_JSON, 2).setReportId(-1L)),
                AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, PDF_JSON, 2).setReportId(null)),
                AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.designDocument(saveReq("no_such_code", null, null, PDF_JSON, 0)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.designDocument(saveReq("screen_demo", null, null, PDF_JSON, 0)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.designDocument(saveReq("word_demo", null, null, "{'a':1}", 0)), AJ_WORD_JSON_INVALID);
        // 呼叫，並斷言異常：內容不是嚴格 JSON 物件、查詢引數不是物件
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, "[1]", 2)), AJ_PDF_JSON_INVALID);
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, "{'a':1}", 2)), AJ_PDF_JSON_INVALID);
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, "{} x", 2)), AJ_PDF_JSON_INVALID);
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, "{\"a\":1}", PDF_JSON, 2)),
                AJ_PDF_SET_PARAM_INVALID, "資料集 a 的引數不是 JSON 物件");
        // 斷言：失敗的儲存沒有改動內容
        assertEquals(2, documentService.getDocumentDesign(REPORT_CODE).getVersion());
        assertEquals("{\"id\":\"B\"}", documentService.getDocumentDesign(REPORT_CODE).getContent());
    }

    @Test
    public void testSavePdf_firstSaveRace_secondWithOldVersionConflicts() {
        // mock 資料：登記報表，還沒有內容；兩個設計器開啟時都是版本 0，A 先首次儲存
        insertReport(REPORT_CODE, PDF);
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, null, null, PDF_JSON, 0)));

        // B 也帶著版本 0 儲存：衝突，不覆蓋 A
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, "{\"id\":\"B\"}", 0)),
                AJ_DATA_VERSION_CONFLICT);
        assertEquals(PDF_JSON, selectReport(REPORT_CODE).getContent());
        assertEquals(1, countContentRows(REPORT_CODE));
    }

    @Test
    public void testSavePdf_updateReportBasicInfo_staleDesignerConflicts() {
        // mock 資料：報表已儲存內容（版本 1）；設計器 A 開啟了版本 1
        AjReportDO report = insertReport(REPORT_CODE, PDF);
        documentService.designDocument(saveReq(REPORT_CODE, null, null, PDF_JSON, 0));
        AjDocumentDesignRespVO opened = documentController.getDocumentDesign(REPORT_CODE).getData();
        assertEquals(1, opened.getVersion());

        // 呼叫：另一個人修改了報表的基本資訊，版本號加一
        AjReportSaveReqVO updateReqVO = new AjReportSaveReqVO();
        updateReqVO.setId(report.getId());
        updateReqVO.setCode(REPORT_CODE);
        updateReqVO.setType(PDF);
        updateReqVO.setName("發票套打（改名）");
        updateReqVO.setVersion(1);
        reportService.updateReport(updateReqVO, Collections.singletonList(PDF));
        assertEquals(2, version(REPORT_CODE));

        // 斷言：舊設計頁面 A 帶著版本 1 儲存，衝突，內容沒被覆蓋
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, "{\"id\":\"A\"}", opened.getVersion())),
                AJ_DATA_VERSION_CONFLICT);
        assertEquals(PDF_JSON, selectReport(REPORT_CODE).getContent());
        // 斷言：重新開啟拿到新版本後可以儲存
        assertEquals(3, documentService.designDocument(saveReq(REPORT_CODE, null, null, "{\"id\":\"A\"}", version(REPORT_CODE))));
    }

    @Test
    public void testSavePdf_reportRecreated_staleDesignerRejected() {
        // mock 資料：舊報表已儲存（版本 1）；舊設計器 A 開啟了已儲存的內容
        AjReportDO oldReport = insertReport(REPORT_CODE, PDF);
        documentService.designDocument(saveReq(REPORT_CODE, null, null, PDF_JSON, 0));
        AjDocumentDesignRespVO stale = documentController.getDocumentDesign(REPORT_CODE).getData();
        // 刪除報表後同編碼重建
        reportService.deleteReport(oldReport.getId(), Collections.singletonList(PDF));
        assertNull(documentService.getDocumentDesign(REPORT_CODE));
        assertEquals(1, countRows(REPORT_CODE, true));
        AjReportDO newReport = insertReport(REPORT_CODE, PDF);

        // 呼叫，並斷言：舊設計器帶舊報表編號儲存，拒絕，不在新報表上建內容
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, "{}", 0).setReportId(oldReport.getId())),
                AJ_REPORT_NOT_EXISTS);
        assertEquals(0, countContentRows(REPORT_CODE));
        // 呼叫：新設計器首次儲存，版本號 0 到 1，與舊設計器手上的版本號相同
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, null, null, "{\"id\":\"new\"}", 0)));
        assertEquals(1, stale.getVersion());
        // 呼叫，並斷言：舊設計器帶舊報表編號、同樣的版本號儲存，拒絕，新內容不被覆蓋
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, stale.getContent(), stale.getVersion())
                .setReportId(stale.getReportId())), AJ_REPORT_NOT_EXISTS);
        assertEquals("{\"id\":\"new\"}", documentService.getDocumentDesign(REPORT_CODE).getContent());
        // 斷言：新設計器帶新報表編號繼續儲存
        assertEquals(2, documentService.designDocument(saveReq(REPORT_CODE, null, null, "{\"id\":\"new2\"}", 1).setReportId(newReport.getId())));
    }

    @Test
    public void testSavePdf_outOfViewScope_rejected() {
        // mock 資料：只指定使用者 999 可見的 PDF 報表；目前登入使用者 101 不在範圍內，也不是建立人、管理員
        reportMapper.insert(AjReportDO.builder().name("發票套打").code(REPORT_CODE).type(PDF)
                .viewScope(AjReportViewScopeEnum.ASSIGN.getScope()).viewUserIds(Collections.singletonList(999L)).build());
        mockLogin(101L);

        // 呼叫，並斷言異常：範圍外拒絕，不落庫
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, null, PDF_JSON, 0)), AJ_REPORT_NO_ACCESS);
        assertEquals(0, countContentRows(REPORT_CODE));
        // 呼叫：指定的使用者可以儲存
        mockLogin(999L);
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, null, null, PDF_JSON, 0)));
    }

    // TODO DONE @AI:congtrooer 暫時不寫單測；AjDocumentControllerTest、AjDashboardControllerTest、AjPrintControllerTest 已刪除，
    // 不再單測介面繫結。它們涉及的業務合同已由各服務測試覆蓋；只有按編號讀資料報表基本資訊（getDocument）原來沒有服務測試，補在這裡
    @Test
    public void testGetDocument_basicInfoAndViewScope() {
        // mock 資料：只指定使用者 999、角色 3 可見的 PDF 報表；另有一張大屏
        AjReportDO report = AjReportDO.builder().name("發票套打").code(REPORT_CODE).type(PDF)
                .viewScope(AjReportViewScopeEnum.ASSIGN.getScope()).viewUserIds(Collections.singletonList(999L))
                .viewRoleIds(Collections.singletonList(3L)).build();
        reportMapper.insert(report);
        AjReportDO screen = insertReport("screen_demo", "screen");

        // 呼叫：指定的使用者按編號讀；斷言：基本資訊、可見範圍、版本號
        mockLogin(999L);
        AjReportRespVO respVO = documentService.getDocument(report.getId());
        assertEquals(report.getId(), respVO.getId());
        assertEquals(REPORT_CODE, respVO.getCode());
        assertEquals(PDF, respVO.getType());
        assertEquals(0, respVO.getVersion());
        assertEquals(AjReportViewScopeEnum.ASSIGN.getScope(), respVO.getViewScope());
        assertEquals(Collections.singletonList(999L), respVO.getViewUserIds());
        assertEquals(Collections.singletonList(3L), respVO.getViewRoleIds());
        // 斷言：不是資料報表（大屏）、不存在時返回 null
        assertNull(documentService.getDocument(screen.getId()));
        assertNull(documentService.getDocument(-1L));

        // 呼叫，並斷言異常：範圍外的使用者拒絕
        mockLogin(101L);
        assertServiceException(() -> documentService.getDocument(report.getId()), AJ_REPORT_NO_ACCESS);
    }

    // ========== preview / export / import ==========

    @Test
    public void testPreviewPdf_bindingFilledSetParamMerged() throws Exception {
        // mock 資料：範本第 1 頁另有隱藏的元素、不在繪製順序裡的元素，引用登記過的資料集 secret、secret2；不在頁面順序裡的頁面；
        // 儲存的查詢引數；系統中文字型
        insertReport(REPORT_CODE, PDF);
        JSONObject template = JSON.parseObject(templateJson());
        String pageId = template.getJSONObject("document").getJSONArray("pageOrder").getString(0);
        JSONObject editState = template.getJSONObject("editState");
        JSONObject pageElements = editState.getJSONObject("elementsByPage").getJSONObject(pageId);
        pageElements.put("hiddenText", new JSONObject().fluentPut("id", "hiddenText").fluentPut("type", "text").fluentPut("hidden", true)
                .fluentPut("content", "${secret.v}").fluentPut("transform", new JSONObject().fluentPut("left", 0).fluentPut("top", 0)
                        .fluentPut("width", 10).fluentPut("height", 10)));
        editState.getJSONObject("elementOrderByPage").getJSONArray(pageId).add("hiddenText");
        pageElements.put("unordered", new JSONObject().fluentPut("id", "unordered").fluentPut("type", "qrcode")
                .fluentPut("bindingField", "secret2.v"));
        template.getJSONObject("document").getJSONObject("pages").put("page-orphan", new JSONObject().fluentPut("id", "page-orphan"));
        editState.getJSONObject("elementsByPage").put("page-orphan", new JSONObject().fluentPut("t", new JSONObject()
                .fluentPut("id", "t").fluentPut("type", "text").fluentPut("content", "${secret.v}")));
        documentService.designDocument(saveReq(REPORT_CODE, Arrays.asList("order", "items", "secret", "secret2"),
                "{\"order\":{\"orderNo\":\"A001\",\"type\":\"VAT\"}}", template.toJSONString(), 0));
        mockData();
        pdfHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());

        // 呼叫：請求只改 order 的 orderNo
        AjDocumentDesignRespVO preview = documentController.previewDocument(previewReq(REPORT_CODE, "{\"order\":{\"orderNo\":\"A002\"}}")).getData();

        // 斷言：填好資料的快照，只有實際輸出的頁面、元素
        JSONObject snapshot = JSON.parseObject(preview.getContent());
        JSONObject elements = snapshot.getJSONObject("editState").getJSONObject("elementsByPage").getJSONObject(pageId);
        assertEquals("客戶：張三", elements.getJSONObject("customer").getString("content"));
        assertEquals("INV-2026-001", elements.getJSONObject("orderNo").getString("content"));
        assertEquals("${other.x}", elements.getJSONObject("other").getString("content"));
        assertEquals(JSON.parseArray("[[\"鋼筆\",\"1234.5\"],[\"筆記本\",\"20\"]]"), elements.getJSONObject("items").getJSONArray("rows"));
        assertEquals(new LinkedHashSet<>(Arrays.asList("customer", "orderNo", "other", "items")), elements.keySet());
        assertFalse(snapshot.getJSONObject("document").getJSONObject("pages").containsKey("page-orphan"));
        assertFalse(snapshot.getJSONObject("editState").getJSONObject("elementsByPage").containsKey("page-orphan"));
        assertFalse(snapshot.getJSONObject("metadata").containsKey("sampleData"));
        assertEquals(template.getJSONObject("sourceDocumentRef"), snapshot.getJSONObject("sourceDocumentRef"));
        // 斷言：查詢引數按資料集、引數覆蓋儲存的，用於取數並返回；每個資料集只取一次；未登記的、只被隱藏或不輸出的元素引用的不取數；
        // 庫裡的範本不變
        assertEquals("{\"order\":{\"orderNo\":\"A002\",\"type\":\"VAT\"}}", preview.getSetParam());
        verify(dataSetService).getDataSetDataPage("order", params("orderNo", "A002", "type", "VAT"));
        verify(dataSetService).getDataSetDataPage("items", new HashMap<>());
        verify(dataSetService, times(2)).getDataSetDataPage(any(), any());
        assertEquals(template.toJSONString(), documentService.getDocumentDesign(REPORT_CODE).getContent());
        assertEquals("發票套打", preview.getReportName());

        // 呼叫：同一查詢引數服務端匯出；斷言：底圖兩頁，疊加了同一份資料
        byte[] pdf = documentService.exportDocument(previewReq(REPORT_CODE, "{\"order\":{\"orderNo\":\"A002\"}}")).getContent();
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(2, document.getNumberOfPages());
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("BASE-1") && text.contains("客戶：張三") && text.contains("INV-2026-001"), text);
        }
    }

    @Test
    public void testPreviewPdf_unsupportedOrExternalBase_rejectedWithoutFetch() {
        // mock 資料：引用外部地址的底圖（庫裡的快照可能來自瀏覽器端匯入）
        insertReport(REPORT_CODE, PDF);
        writeContent(REPORT_CODE, "{\"schema\":\"univer-pdf-unit\",\"sourceDocumentRef\":"
                + "{\"dataUri\":\"http://127.0.0.1:1/secret.pdf\"},\"document\":{\"pageOrder\":[\"p\"],\"pages\":{\"p\":{\"id\":\"p\","
                + "\"sourcePageNumber\":1}}}}");

        // 呼叫，並斷言異常：服務端不按地址下載底圖，匯出、匿名預覽（要把底圖轉成圖片）都報錯
        assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null)), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "底圖只支援內嵌的 PDF（data:application/pdf;base64），不讀取外部地址");
        assertServiceException(() -> documentService.previewDocumentForShare(id(REPORT_CODE), PDF, null), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "底圖只支援內嵌的 PDF（data:application/pdf;base64），不讀取外部地址");
        // 呼叫：登入預覽只返回快照，服務端不生成 PDF，也不讀取底圖
        assertTrue(documentService.previewDocument(previewReq(REPORT_CODE, null)).getContent().contains("http://127.0.0.1:1/secret.pdf"));
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testExportPdf_overlayOnBase() throws Exception {
        // mock 資料：系統中文字型
        saveTemplate(null);
        mockData();
        pdfHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());
        MockHttpServletResponse response = new MockHttpServletResponse();

        // 呼叫：透過介面匯出
        documentController.exportDocument(previewReq(REPORT_CODE, null), response);

        // 斷言：PDF 附件，檔名為報表編碼
        assertEquals("application/pdf", response.getContentType());
        assertTrue(response.getHeader("Content-Disposition").startsWith("attachment;"));
        assertTrue(response.getHeader("Content-Disposition").contains("pdf_invoice.pdf"));
        // 斷言：底圖兩頁保留，第 1 頁疊加了資料
        try (PDDocument document = Loader.loadPDF(response.getContentAsByteArray())) {
            assertEquals(2, document.getNumberOfPages());
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("BASE-1") && text.contains("BASE-2"), text);
            assertTrue(text.contains("客戶：張三") && text.contains("INV-2026-001"), text);
            assertTrue(text.contains("鋼筆") && text.contains("¥1,234.50") && text.contains("¥20.00"), text);
            assertTrue(text.contains("${other.x}"), text);
        }
    }

    @Test
    public void testExportPdf_errors() throws Exception {
        // 呼叫，並斷言異常：報表不存在、不是資料報表（大屏）、尚未儲存內容
        assertServiceException(() -> documentService.exportDocument(previewReq("no_such_code", null)), AJ_REPORT_NOT_EXISTS);
        insertReport("screen_demo", "screen");
        assertServiceException(() -> documentService.previewDocument(previewReq("screen_demo", null)), AJ_REPORT_NOT_EXISTS);
        insertReport(REPORT_CODE, PDF);
        assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null)), AJ_PDF_CONTENT_NOT_EXISTS);
        // 呼叫，並斷言異常：庫裡的內容不是 JSON 物件（繞過儲存驗證寫入）
        writeContent(REPORT_CODE, "not json");
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_PDF_JSON_INVALID);
        // 呼叫，並斷言異常：有不支援的元素
        writeContent(REPORT_CODE, "{\"schema\":\"univer-pdf-unit\",\"document\":{\"pageOrder\":[\"p\"],"
                + "\"pages\":{\"p\":{\"id\":\"p\"}}},\"editState\":{\"elementsByPage\":{\"p\":{\"q\":{\"id\":\"q\",\"type\":\"qrcode\","
                + "\"transform\":{\"left\":0,\"top\":0,\"width\":10,\"height\":10}}}}}}");
        assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null)), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "第 1 頁的「QR Code」元素 q（qrcode）");
        // 斷言：預覽只返回快照，由瀏覽器生成 PDF，不按服務端匯出的能力拒絕
        assertTrue(documentService.previewDocument(previewReq(REPORT_CODE, null)).getContent().contains("\"qrcode\""));
        verifyNoInteractions(dataSetService);
    }

    // ========== 登入入口的檢視許可權（validateReportViewable） ==========

    /**
     * 直接改報表行的狀態、可見範圍，不動版本號、內容（模擬別處已有的資料）
     */
    private void updateReportRow(AjReportDO updateObj) {
        reportMapper.update(updateObj, new LambdaUpdateWrapper<AjReportDO>().eq(AjReportDO::getCode, REPORT_CODE));
    }

    @Test
    public void testPreviewExportPdf_noDesignPermission_onlyRegisteredAndDeclaredParams() throws Exception {
        // mock 資料：範本引用 order、items（登記）、other（未登記）；記錄每次取數是否處於「只接受宣告的引數」
        saveTemplate(null);
        List<Boolean> declaredOnly = new ArrayList<>();
        when(dataSetService.getDataSetDataPage(any(), any())).thenAnswer(invocation -> {
            declaredOnly.add(AjShareSecurityUtils.isDeclaredParamsOnly());
            return new PageResult<>("order".equals(invocation.getArgument(0))
                    ? Collections.singletonList(new JSONObject().fluentPut("customer", "張三").fluentPut("orderNo", "INV-1"))
                    : Collections.singletonList(new JSONObject().fluentPut("name", "鋼筆").fluentPut("amount", 8)), 0L);
        });
        pdfHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());

        // 呼叫：有設計許可權時，預覽、匯出取數不限制引數
        documentService.previewDocument(previewReq(REPORT_CODE, null));
        documentService.exportDocument(previewReq(REPORT_CODE, null));
        assertEquals(Arrays.asList(false, false, false, false), declaredOnly);

        // 呼叫：沒有設計許可權時，預覽、匯出取數都只接受資料集宣告的引數；未登記的 other 仍不取數
        declaredOnly.clear();
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(false);
        AjDocumentDesignRespVO preview = documentService.previewDocument(previewReq(REPORT_CODE, "{\"order\":{\"orderNo\":\"A002\"}}"));
        documentService.exportDocument(previewReq(REPORT_CODE, null));
        assertEquals(Arrays.asList(true, true, true, true), declaredOnly);
        verify(dataSetService, never()).getDataSetDataPage(eq("other"), any());
        assertTrue(preview.getContent().contains("客戶：張三"));
    }

    @Test
    public void testPreviewExportPdf_noDesignPermissionAndReportClosed_rejected() throws Exception {
        // mock 資料：已儲存的 PDF 報表被關閉
        saveTemplate(null);
        updateReportRow(new AjReportDO().setStatus(CommonStatusEnum.DISABLE.getStatus()));
        mockData();
        pdfHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());

        // 呼叫，並斷言異常：沒有設計許可權的登入使用者看不到關閉的報表，按報表不存在拒絕，不取數
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(false);
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        verifyNoInteractions(dataSetService);

        // 呼叫：有設計許可權的人仍能預覽
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true);
        assertNotNull(documentService.previewDocument(previewReq(REPORT_CODE, null)));
    }

    @Test
    public void testPreviewExportPdf_outOfViewScope_loginRejected_shareNotAffected() throws Exception {
        // mock 資料：已儲存的 PDF 報表，可見範圍指定為只有使用者 999
        saveTemplate(null);
        updateReportRow(new AjReportDO().setViewScope(AjReportViewScopeEnum.ASSIGN.getScope()).setViewUserIds(Collections.singletonList(999L)));
        pdfHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());

        // 呼叫，並斷言異常：範圍外的登入使用者預覽、匯出都被拒絕，不取數；沒有登入使用者同樣不透過
        mockLogin(101L);
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NO_ACCESS);
        assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NO_ACCESS);
        SecurityContextHolder.clearContext();
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NO_ACCESS);
        verifyNoInteractions(dataSetService);

        // 呼叫：匿名分享（ForShare）不看可見範圍，不受影響
        mockData();
        mockLogin(101L);
        assertNotNull(documentService.previewDocumentForShare(id(REPORT_CODE), PDF, null));
        assertEquals("pdf_invoice.pdf", documentService.exportDocumentForShare(id(REPORT_CODE), PDF, null, null).getFileName());

        // 呼叫：指定的使用者可以預覽；管理員（租戶管理員角色）也可以
        mockLogin(999L);
        assertNotNull(documentService.previewDocument(previewReq(REPORT_CODE, null)));
        mockLogin(101L);
        when(permissionApi.getEnabledUserRoleCodeList(101L)).thenReturn(Collections.singleton("tenant_admin"));
        assertNotNull(documentService.previewDocument(previewReq(REPORT_CODE, null)));
    }

    @Test
    public void testImportPdf_convertedNotSaved() throws Exception {
        // mock 資料：登記報表，還沒有內容
        insertReport(REPORT_CODE, PDF);

        // 呼叫：透過介面匯入帶活動內容的 PDF
        AjDocumentImportRespVO result = documentController.importDocument(PDF, new MockMultipartFile("file", "增值稅發票.pdf", "application/pdf",
                AjPdfImporterTest.basePdf(true))).getData();

        // 斷言：快照、檔名、頁數、提示
        JSONObject snapshot = JSON.parseObject(result.getContent());
        assertEquals("增值稅發票", snapshot.getString("name"));
        assertEquals("增值稅發票.pdf", result.getFileName());
        assertEquals(2, result.getPageCount());
        Set<String> codes = new HashSet<>();
        result.getWarnings().forEach(warning -> codes.add(warning.getCode()));
        assertTrue(codes.containsAll(Arrays.asList("REMOVED_JAVASCRIPT", "REMOVED_OPEN_ACTION", "FLATTENED_FORM", "REMOVED_ANNOTATIONS")), codes.toString());
        // 斷言：只轉換，不儲存
        assertNull(documentService.getDocumentDesign(REPORT_CODE).getContent());
        assertEquals(0, countContentRows(REPORT_CODE));

        // 呼叫，並斷言異常：空檔案、不是 PDF、內容損壞
        assertServiceException(() -> documentService.importDocument(PDF, new byte[0], null), AJ_PARAM_REQUIRED, "PDF 檔案");
        assertServiceException(() -> documentService.importDocument(PDF, "abc".getBytes(StandardCharsets.UTF_8), "a.pdf"), AJ_PDF_IMPORT_FAILED, "不是 PDF 檔案");
        assertServiceException(() -> documentService.importDocument(PDF, "%PDF-1.7\nbroken".getBytes(StandardCharsets.UTF_8), "a.pdf"),
                AJ_PDF_IMPORT_FAILED, "不是有效的 PDF 檔案，或內容無法解析");
    }

    // ========== 詳情的狀態與可見範圍、按編號取內容、檔案轉換 ==========

    @Test
    public void testGetPdf_noDesignPermissionAndReportClosed_notExists() {
        // mock 資料：已關閉的 PDF 報表；目前使用者沒有設計許可權
        reportMapper.insert(AjReportDO.builder().name("發票套打").code(REPORT_CODE).type(PDF)
                .status(CommonStatusEnum.DISABLE.getStatus()).build());
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(false);

        // 呼叫，並斷言：沒有設計許可權且報表已關閉，按報表不存在處理；有設計許可權的人仍能讀
        assertServiceException(() -> documentService.getDocumentDesign(REPORT_CODE), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentController.getDocumentDesign(REPORT_CODE), AJ_REPORT_NOT_EXISTS);
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true);
        assertNotNull(documentService.getDocumentDesign(REPORT_CODE));
    }

    @Test
    public void testGetPdf_outOfViewScope_noAccess() {
        // mock 資料：只指定使用者 999 可見的 PDF 報表；目前登入使用者 101 不在範圍內
        reportMapper.insert(AjReportDO.builder().name("發票套打").code(REPORT_CODE).type(PDF)
                .viewScope(AjReportViewScopeEnum.ASSIGN.getScope()).viewUserIds(Collections.singletonList(999L)).build());
        mockLogin(101L);

        // 呼叫，並斷言：指定範圍外的登入使用者得到無許可權；指定的使用者可以讀
        assertServiceException(() -> documentService.getDocumentDesign(REPORT_CODE), AJ_REPORT_NO_ACCESS);
        mockLogin(999L);
        assertNotNull(documentService.getDocumentDesign(REPORT_CODE));
    }

    @Test
    public void testSharePdf_byReportId_recreatedReportContentNeverRead() {
        // mock 資料：舊報表儲存了範本；驗證權杖時拿到的是舊報表的編號
        insertReport(REPORT_CODE, PDF);
        documentService.designDocument(saveReq(REPORT_CODE, null, null, PDF_JSON, 0));
        Long oldId = id(REPORT_CODE);
        assertNotNull(documentService.getDocumentForShare(oldId, PDF));

        // 呼叫：舊報表被刪除，同編碼、同型別重建並儲存了另一份內容
        reportService.deleteReport(oldId, Collections.singletonList(PDF));
        Long newId = insertReport(REPORT_CODE, PDF).getId();
        assertNotEquals(oldId, newId);
        documentService.designDocument(saveReq(REPORT_CODE, null, null, "{\"id\":\"new\"}", 0));

        // 斷言：舊編號取不到內容，按連結失效處理，不會讀到同編碼新報表的內容，也不取數
        assertServiceException(() -> documentService.previewDocumentForShare(oldId, PDF, null), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> documentService.exportDocumentForShare(oldId, PDF, null, null), AJ_SHARE_LINK_INVALID);
        assertNull(documentService.getDocumentForShare(oldId, PDF));
        verifyNoInteractions(dataSetService);
        // 新編號才讀得到新報表；PDF 的匿名詳情只有報表名稱、型別，不給快照；型別不符的取法同樣取不到
        assertEquals("{\"reportName\":\"發票套打\",\"reportType\":\"pdf\"}",
                JsonUtils.toJsonString(documentService.getDocumentForShare(newId, PDF)));
        assertNull(documentService.getDocumentForShare(newId, "word"));
    }

    @Test
    public void testPreviewPdf_loginTypeMismatch_contentNotLoaded() {
        // mock 資料：編碼對應的報表是大屏，已有內容；另有一張還沒儲存內容的 Word 報表
        reportMapper.insert(AjReportDO.builder().name("銷售大屏").code(REPORT_CODE).type("screen").content("{}").build());
        Long screenId = id(REPORT_CODE);
        Long wordId = insertReport("word_demo", "word").getId();

        // 呼叫，並斷言：大屏不是資料報表，後設資料驗證就按不存在拒絕，沒有按該編號去讀內容，也沒有取數
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.printDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        verify(reportService, never()).getReportWithContent(eq(screenId), anyString());
        // 呼叫，並斷言：請求不帶型別，Word 報表按庫裡的型別交給 Word 的處理類，內容按該行的編號和型別讀取
        assertServiceException(() -> documentService.previewDocument(previewReq("word_demo", null)), AJ_WORD_CONTENT_NOT_EXISTS);
        verify(reportService).getReportWithContent(wordId, "word");
        verify(reportService, never()).getReportWithContent(eq(wordId), eq(PDF));
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testExportPdf_exportTypeIndependentOfReportType() throws Exception {
        // mock 資料：儲存範本；系統中文字型
        saveTemplate(null);
        mockData();
        pdfHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());
        Long id = id(REPORT_CODE);

        // 呼叫，並斷言：PDF 報表只匯出 PDF，匯出型別不傳或傳 pdf 都可以；登入、匿名分享相同
        assertEquals("pdf_invoice.pdf", documentService.exportDocument(previewReq(REPORT_CODE, null)).getFileName());
        assertEquals("pdf_invoice.pdf", documentService.exportDocument(previewReq(REPORT_CODE, null).setExportType("pdf")).getFileName());
        assertEquals("pdf_invoice.pdf", documentService.exportDocumentForShare(id, PDF, null, "pdf").getFileName());
        // 呼叫，並斷言異常：匯出成 xlsx、docx 不支援，在取數之前拒絕
        clearInvocations(dataSetService);
        for (String exportType : Arrays.asList("excel", "word")) {
            assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null).setExportType(exportType)),
                    AJ_DOCUMENT_EXPORT_TYPE_UNSUPPORTED, exportType);
            assertServiceException(() -> documentService.exportDocumentForShare(id, PDF, null, exportType),
                    AJ_DOCUMENT_EXPORT_TYPE_UNSUPPORTED, exportType);
        }
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testPrintPdf_unsupported() throws Exception {
        // mock 資料：儲存範本
        saveTemplate(null);
        mockData();

        // 呼叫，並斷言異常：列印目前只有 Word 報表支援，PDF 報表的登入、匿名分享都拒絕，不取數
        assertServiceException(() -> documentService.printDocument(previewReq(REPORT_CODE, null)), AJ_DOCUMENT_PRINT_UNSUPPORTED);
        assertServiceException(() -> documentService.printDocumentForShare(id(REPORT_CODE), PDF, null), AJ_DOCUMENT_PRINT_UNSUPPORTED);
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testPreviewPdfForShare_onlyPublicFields() throws Exception {
        // mock 資料：儲存範本，帶預設查詢引數
        String template = saveTemplate(SET_PARAM);
        mockData();

        // 呼叫：匿名預覽；斷言：只有報表名稱、型別和公開快照，不給原快照、編號、編碼、版本號、查詢引數、資料集編碼
        AjDocumentDesignRespVO shared = documentService.previewDocumentForShare(id(REPORT_CODE), PDF, null);
        assertEquals(new HashSet<>(Arrays.asList("reportName", "reportType", "content")),
                JSON.parseObject(JsonUtils.toJsonString(shared)).keySet());
        assertNotEquals(JSON.parseObject(template).getJSONObject("sourceDocumentRef"),
                JSON.parseObject(shared.getContent()).getJSONObject("sourceDocumentRef"));
        assertFalse(shared.getContent().contains("bindingField"));
        // 呼叫：登入預覽；斷言：填好資料的快照，另有報表編號、編碼、版本號、查詢引數、資料集編碼
        AjDocumentDesignRespVO admin = documentService.previewDocument(previewReq(REPORT_CODE, null));
        assertEquals(AjDocumentDesignRespVO.class, admin.getClass());
        assertTrue(JSON.parseObject(JsonUtils.toJsonString(admin)).keySet().containsAll(
                Arrays.asList("id", "reportId", "reportCode", "version", "setParam", "setCodes", "content")));
    }

    @Test
    public void testPreviewPdf_tableOverflow_snapshotForBrowser() throws Exception {
        // mock 資料：儲存範本；明細 30 行，超過表格元素高度可容納的 7 行；系統中文字型
        String template = saveTemplate(SET_PARAM);
        when(dataSetService.getDataSetDataPage(eq("order"), any())).thenReturn(new PageResult<>(Collections.singletonList(
                new JSONObject().fluentPut("customer", "張三").fluentPut("orderNo", "INV-2026-001")), 0L));
        List<JSONObject> items = new ArrayList<>();
        for (int i = 1; i <= 30; i++) {
            items.add(new JSONObject().fluentPut("name", "品名" + i).fluentPut("amount", i));
        }
        when(dataSetService.getDataSetDataPage(eq("items"), any())).thenReturn(new PageResult<>(items, 0L));
        pdfHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());

        // 呼叫：預覽只返回已填快照，不生成服務端 PDF，超出表格高度也能取到
        AjDocumentDesignRespVO preview = documentService.previewDocument(previewReq(REPORT_CODE, null));
        // 斷言：快照填好全部 30 行（由瀏覽器分頁），含底圖、繫結欄位、查詢引數
        JSONObject snapshot = JSON.parseObject(preview.getContent());
        String pageId = snapshot.getJSONObject("document").getJSONArray("pageOrder").getString(0);
        JSONObject elements = snapshot.getJSONObject("editState").getJSONObject("elementsByPage").getJSONObject(pageId);
        assertEquals(30, elements.getJSONObject("items").getJSONArray("rows").size());
        assertEquals("INV-2026-001", elements.getJSONObject("orderNo").getString("content"));
        assertEquals("order.orderNo", elements.getJSONObject("orderNo").getString("bindingField"));
        assertEquals(JSON.parseObject(template).getJSONObject("sourceDocumentRef"), snapshot.getJSONObject("sourceDocumentRef"));
        assertEquals(SET_PARAM, preview.getSetParam());
        // 呼叫：服務端匯出；斷言：表格同瀏覽器分頁為 7 / 7 / 7 / 7 / 2 行，每頁都是底圖第 1 頁，客戶、單號只在首頁，之後是底圖第 2 頁
        byte[] pdf = documentService.exportDocument(previewReq(REPORT_CODE, null)).getContent();
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(6, document.getNumberOfPages());
            for (int p = 1; p <= 6; p++) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setStartPage(p);
                stripper.setEndPage(p);
                String text = stripper.getText(document);
                assertEquals(p <= 5, text.contains("BASE-1") && text.contains("金額"), text);
                assertEquals(p == 1, text.contains("INV-2026-001"), text);
                assertEquals(p == 1, text.contains("品名7") && !text.contains("品名8"), text);
                assertEquals(p == 5, text.contains("品名29") && text.contains("品名30"), text);
                assertEquals(p == 6, text.contains("BASE-2"), text);
            }
        }
    }

    @Test
    public void testPreviewPdf_login_contentReadByIdAfterMetaChecked() {
        // mock 資料：範本帶一個可識別的底圖地址；用它確認內容確實被讀到了
        insertReport(REPORT_CODE, PDF);
        writeContent(REPORT_CODE, "{\"schema\":\"univer-pdf-unit\",\"sourceDocumentRef\":"
                + "{\"dataUri\":\"http://127.0.0.1:1/secret.pdf\"},\"document\":{\"pageOrder\":[\"p\"],\"pages\":{\"p\":{\"id\":\"p\","
                + "\"sourcePageNumber\":1}}}}");
        Long id = id(REPORT_CODE);

        // 呼叫，並斷言：後設資料驗證之後，內容按已驗證那一行的編號和型別讀取，再交給處理類
        assertTrue(documentService.previewDocument(previewReq(REPORT_CODE, null)).getContent().contains("http://127.0.0.1:1/secret.pdf"));
        verify(reportService).getReportWithContent(id, PDF);
    }

    @Test
    public void testImportPdf_doesNotNeedAnyReport() throws Exception {
        // mock 資料：庫裡沒有任何報表，也沒有登入使用者
        assertEquals(0L, reportMapper.selectCount());

        // 呼叫，並斷言：只把檔案轉成快照返回，不讀、不驗證、不寫任何報表
        byte[] pdf = AjPdfImporterTest.basePdf(true);
        AjDocumentImportRespVO result = documentService.importDocument(PDF, pdf, "增值稅發票.pdf");
        assertEquals("增值稅發票.pdf", result.getFileName());
        assertEquals(0L, reportMapper.selectCount());
        // 呼叫，並斷言異常：匯入沒有目標報表，要傳轉成哪種型別，只能是 Excel、Word、PDF
        assertServiceException(() -> documentService.importDocument("print", pdf, "增值稅發票.pdf"),
                AJ_REPORT_TYPE_NOT_SUPPORTED, "print");
        verifyNoInteractions(roleApi, permissionApi, adminUserApi);
        verify(securityFrameworkService, never()).hasPermission(anyString());
    }

    // ========== 多租戶 ==========

    /**
     * 掛上宿主的租戶外掛，驗證同編碼的 PDF 報表按租戶隔離，同 Word
     */
    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @Import({AjDocumentServiceImpl.class, AjDocumentExcelHandler.class, AjDocumentWordHandler.class, AjDocumentPdfHandler.class, AjReportServiceImpl.class, AjDocumentController.class,
            AjDocumentPdfTest.TenantPluginConfig.class})
    class TenantTest extends BaseDbUnitTest {

        @Resource
        private AjDocumentServiceImpl documentService;
        @Resource
        private AjDocumentController documentController;
        @Resource
        private AjReportServiceImpl reportService;
        @Resource
        private AjReportMapper reportMapper;

        @MockitoBean
        private AjDataSetService dataSetService;
        @MockitoBean
        private DictDataApi dictDataApi;
        @MockitoBean
        private SecurityFrameworkService securityFrameworkService;
        @MockitoBean
        private AdminUserApi adminUserApi;
        @MockitoBean
        private RoleApi roleApi;
        @MockitoBean
        private PermissionApi permissionApi;
        @MockitoBean
        private AjShareService shareService;

        @BeforeEach
        public void setUp() {
            when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true);
        }

        @AfterEach
        public void tearDown() {
            TenantContextHolder.clear();
        }

        private AjReportDO insertTenantReport(Long tenantId, String code, String type) {
            return TenantUtils.execute(tenantId, () -> {
                AjReportDO report = AjReportDO.builder().name("發票套打").code(code).type(type).build();
                reportMapper.insert(report);
                return report;
            });
        }

        private AjDocumentDesignReqVO saveReq(AjReportDO report, String content, Integer version) {
            AjDocumentDesignReqVO reqVO = new AjDocumentDesignReqVO();
            reqVO.setReportId(report.getId());
            reqVO.setReportCode(report.getCode());
            reqVO.setContent(content);
            reqVO.setVersion(version);
            return reqVO;
        }

        @Test
        public void testSaveAndGet_sameCodeIsolatedByTenant() {
            // mock 資料：兩個租戶各有一個同編碼的 PDF 報表，各自儲存不同內容
            AjReportDO report = insertTenantReport(TENANT_ID, REPORT_CODE, PDF);
            AjReportDO otherReport = insertTenantReport(OTHER_TENANT_ID, REPORT_CODE, PDF);
            TenantUtils.execute(TENANT_ID, () -> documentService.designDocument(saveReq(report, PDF_JSON, 0)));
            TenantUtils.execute(OTHER_TENANT_ID, () -> documentService.designDocument(saveReq(otherReport, "{\"id\":\"other\"}", 0)));

            // 呼叫：本租戶更新；斷言：只改本租戶的行
            TenantContextHolder.setTenantId(TENANT_ID);
            assertEquals(2, documentService.designDocument(saveReq(report, "{\"id\":\"A\"}", 1)));
            assertEquals("{\"id\":\"A\"}", documentController.getDocumentDesign(REPORT_CODE).getData().getContent());
            AjDocumentDesignRespVO other = TenantUtils.execute(OTHER_TENANT_ID, () -> documentController.getDocumentDesign(REPORT_CODE).getData());
            assertEquals("{\"id\":\"other\"}", other.getContent());
            assertEquals(1, other.getVersion());
            // 呼叫，並斷言異常：本租戶用另一租戶的報表編號儲存，同編碼的報表編號對不上，拒絕
            assertServiceException(() -> documentService.designDocument(saveReq(otherReport, PDF_JSON, 1)), AJ_REPORT_NOT_EXISTS);
            // 呼叫：另一租戶刪除自己的報表（內容同行）；斷言：本租戶的內容仍在
            TenantUtils.execute(OTHER_TENANT_ID, () -> reportService.deleteReport(otherReport.getId(), Collections.singletonList(PDF)));
            assertNull(TenantUtils.execute(OTHER_TENANT_ID, () -> documentController.getDocumentDesign(REPORT_CODE).getData()));
            assertEquals("{\"id\":\"A\"}", documentService.getDocumentDesign(REPORT_CODE).getContent());
        }

    }

    // ========== 匿名分享 ==========

    /**
     * {@link TenantTest} 的配置：繫結 AjReportProperties，併為 MyBatis Plus 增加宿主的租戶外掛
     */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AjReportProperties.class)
    static class TenantPluginConfig {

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

    /**
     * 繫結 AjReportProperties：{@link ShareTest} 按 @TestPropertySource 設定分享權杖金鑰；其餘分組用預設值（字型路徑為空，探測系統字型）
     */
    @TestConfiguration
    @EnableConfigurationProperties(AjReportProperties.class)
    static class PropertiesConfig {
    }

    /**
     * 匿名 PDF 分享的跨層用例：{@link AjShareAccessController} → {@link AjShareAccessServiceImpl}（權杖）→ {@link AjDocumentServiceImpl}（填數、匯出），同 Word
     */
    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @Import({AjShareAccessController.class, AjShareAccessServiceImpl.class, AjShareServiceImpl.class, AjReportServiceImpl.class,
            AjShareVerifyRedisDAO.class, AjDocumentServiceImpl.class, AjDocumentExcelHandler.class, AjDocumentWordHandler.class, AjDocumentPdfHandler.class, AjDocumentPdfTest.PropertiesConfig.class})
    @TestPropertySource(properties = {
            "yudao.report.ajreport.share.token-secret=unit-test-secret-unit-test-secret-0123456789"})
    class ShareTest extends BaseDbUnitTest {

        @Resource
        private AjShareAccessController controller;
        @Resource
        private AjShareServiceImpl shareService;
        @Resource
        private AjDocumentPdfHandler pdfHandler;
        @Resource
        private AjDocumentServiceImpl documentService;
        @Resource
        private AjReportMapper reportMapper;
        @Resource
        private AjShareMapper shareMapper;

        @MockitoBean
        private AjDataSetService dataSetService;
        @MockitoBean
        private DictDataApi dictDataApi;
        @MockitoBean
        private AjDashboardService dashboardService;
        @MockitoBean
        private AjPrintService printService;
        @MockitoBean
        private StringRedisTemplate stringRedisTemplate;
        @MockitoBean
        private SecurityFrameworkService securityFrameworkService;
        @MockitoBean
        private AdminUserApi adminUserApi;
        @MockitoBean
        private RoleApi roleApi;
        @MockitoBean
        private PermissionApi permissionApi;

        /**
         * 每次取數是否處於匿名分享
         */
        private final List<Boolean> shareExecutions = new ArrayList<>();

        @BeforeEach
        @SuppressWarnings("unchecked")
        public void setUp() throws Exception {
            lenient().when(stringRedisTemplate.opsForValue()).thenReturn(mock(ValueOperations.class));
            when(securityFrameworkService.hasPermission(AJ_DOCUMENT_SHARE)).thenReturn(true);
            when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true); // 後台預覽有設計許可權，與匿名分享對比
            when(dataSetService.getDataSetDataPage(any(), any())).thenAnswer(invocation -> {
                shareExecutions.add(AjShareSecurityUtils.isShareExecution());
                String setCode = invocation.getArgument(0);
                return new PageResult<>("order".equals(setCode)
                        ? Collections.singletonList(new JSONObject().fluentPut("customer", "張三").fluentPut("orderNo", "INV-9"))
                        : Collections.singletonList(new JSONObject().fluentPut("name", "鋼筆").fluentPut("amount", 8)), 0L);
            });
            AjReportDO report = AjReportDO.builder().name("發票套打").code(REPORT_CODE).groupName("演示").type(PDF).build();
            report.setStatus(0);
            reportMapper.insert(report);
            AjDocumentDesignReqVO saveReqVO = new AjDocumentDesignReqVO();
            saveReqVO.setReportId(report.getId());
            saveReqVO.setReportCode(REPORT_CODE);
            saveReqVO.setSetCodes(Arrays.asList("order", "items"));
            saveReqVO.setSetParam(SET_PARAM);
            saveReqVO.setContent(templateJson());
            saveReqVO.setVersion(0);
            documentService.designDocument(saveReqVO);
        }

        private String createShareAndVerify() {
            AjShareCreateReqVO createReqVO = new AjShareCreateReqVO();
            createReqVO.setReportCode(REPORT_CODE);
            createReqVO.setValidDays(1);
            String code = shareService.createShare(createReqVO).getCode();
            AjShareVerifyReqVO verifyReqVO = new AjShareVerifyReqVO();
            verifyReqVO.setCode(code);
            return controller.verify(verifyReqVO).getData().getAccessToken();
        }

        private AjShareDocumentReqVO shareReq(String setParam) {
            AjShareDocumentReqVO reqVO = new AjShareDocumentReqVO();
            reqVO.setSetParam(setParam);
            return reqVO;
        }

        @Test
        public void testShare_sameDataAsAdmin() throws Exception {
            // 準備引數：正常建立分享（要求 PDF 的分享許可權）、換取訪問權杖
            String token = createShareAndVerify();
            verify(securityFrameworkService).hasPermission(AJ_DOCUMENT_SHARE);

            // 呼叫：匿名詳情；斷言：只有報表名稱、型別
            AjShareDocumentRespVO detail = controller.getDocument(token).getData();
            assertEquals("{\"reportName\":\"發票套打\",\"reportType\":\"pdf\"}", JsonUtils.toJsonString(detail));

            // 呼叫：匿名預覽與後台預覽，同一查詢引數（系統中文字型）
            pdfHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());
            String setParam = "{\"order\":{\"orderNo\":\"INV-9\"}}";
            AjShareDocumentRespVO shared = controller.previewDocument(token, shareReq(setParam)).getData();
            AjDocumentDesignRespVO admin = documentService.previewDocument(previewReq(REPORT_CODE, setParam));
            // 斷言：匿名只返回名稱、型別、公開快照，不返回原快照（底圖原檔案、設計資料）、查詢引數；資料與後台預覽相同
            assertEquals(new HashSet<>(Arrays.asList("reportName", "reportType", "content")),
                    JSON.parseObject(JsonUtils.toJsonString(shared)).keySet());
            JSONObject sharedSnapshot = JSON.parseObject(shared.getContent());
            String sharedPageId = sharedSnapshot.getJSONObject("document").getJSONArray("pageOrder").getString(0);
            JSONObject sharedElements = sharedSnapshot.getJSONObject("editState").getJSONObject("elementsByPage").getJSONObject(sharedPageId);
            assertEquals("客戶：張三", sharedElements.getJSONObject("e1").getString("content"));
            assertEquals("INV-9", sharedElements.getJSONObject("e2").getString("content"));
            // 匿名為公開輸出：底圖頁是圖片（底圖文字不可檢索）；後台快照保留原底圖
            String sharedDataUri = sharedSnapshot.getJSONObject("sourceDocumentRef").getString("dataUri");
            try (PDDocument document = Loader.loadPDF(Base64.decode(sharedDataUri.substring("data:application/pdf;base64,".length())))) {
                assertEquals(2, document.getNumberOfPages());
                assertFalse(new PDFTextStripper().getText(document).contains("BASE-1"));
                int xObjects = 0;
                for (COSName ignored : document.getPage(0).getResources().getXObjectNames()) {
                    xObjects++;
                }
                assertEquals(1, xObjects); // 底圖第 1 頁渲染成的一張圖片
            }
            JSONObject adminSnapshot = JSON.parseObject(admin.getContent());
            String adminDataUri = adminSnapshot.getJSONObject("sourceDocumentRef").getString("dataUri");
            try (PDDocument document = Loader.loadPDF(Base64.decode(adminDataUri.substring("data:application/pdf;base64,".length())))) {
                assertTrue(new PDFTextStripper().getText(document).contains("BASE-1"));
            }
            String adminPageId = adminSnapshot.getJSONObject("document").getJSONArray("pageOrder").getString(0);
            JSONObject adminElements = adminSnapshot.getJSONObject("editState").getJSONObject("elementsByPage").getJSONObject(adminPageId);
            assertEquals("客戶：張三", adminElements.getJSONObject("customer").getString("content"));
            assertEquals("INV-9", adminElements.getJSONObject("orderNo").getString("content"));
            // 斷言：每次預覽每個資料集只取一次，匿名預覽的取數處於匿名分享
            assertEquals(Arrays.asList(true, true, false, false), shareExecutions);
            verify(dataSetService, times(2)).getDataSetDataPage(eq("order"), eq(params("orderNo", "INV-9")));

            // 呼叫：匿名匯出；斷言：PDF 附件，內容同匿名預覽
            MockHttpServletResponse response = new MockHttpServletResponse();
            controller.exportDocument(token, null, response);
            assertEquals("application/pdf", response.getContentType());
            assertTrue(response.getHeader("Content-Disposition").contains("pdf_invoice.pdf"));
            try (PDDocument document = Loader.loadPDF(response.getContentAsByteArray())) {
                String text = new PDFTextStripper().getText(document);
                assertTrue(text.contains("客戶：張三") && !text.contains("BASE-1"), text); // 同匿名預覽：底圖為圖片
            }
        }

        /**
         * 繞過儲存驗證，直接改寫報表行上的內容（模擬庫裡已有、帶額外資料的快照）
         */
        private void writeContent(String content) {
            reportMapper.update(new AjReportDO().setContent(content),
                    new LambdaUpdateWrapper<AjReportDO>().eq(AjReportDO::getCode, REPORT_CODE));
        }

        /**
         * 範本另帶不參與繪製的資料：附件、後設資料、隱藏元素、元素名稱與備註、連結、未被圖片引用的資源
         */
        private JSONObject templateWithExtras() throws Exception {
            JSONObject template = JSON.parseObject(templateJson());
            template.getJSONObject("metadata").fluentPut("author", "內部作者SECRET")
                    .fluentPut("attachments", JSONArray.of(new JSONObject().fluentPut("name", "secret-attach.txt")
                            .fluentPut("dataUri", "data:text/plain;base64,U0VDUkVU")));
            template.put("resourceBindings", new JSONObject().fluentPut("res-secret", new JSONObject().fluentPut("id", "res-secret")
                    .fluentPut("type", "attachment").fluentPut("dataUri", "data:text/plain;base64,U0VDUkVU")));
            String pageId = template.getJSONObject("document").getJSONArray("pageOrder").getString(0);
            JSONObject elements = template.getJSONObject("editState").getJSONObject("elementsByPage").getJSONObject(pageId);
            elements.getJSONObject("customer").fluentPut("name", "客戶名稱元素SECRET")
                    .fluentPut("metadata", new JSONObject().fluentPut("note", "內部備註SECRET"))
                    .fluentPut("link", "http://internal.example/SECRET");
            elements.put("hiddenNote", new JSONObject().fluentPut("id", "hiddenNote").fluentPut("type", "text")
                    .fluentPut("content", "隱藏備註SECRET").fluentPut("hidden", true)
                    .fluentPut("transform", new JSONObject().fluentPut("left", 50).fluentPut("top", 500).fluentPut("width", 100).fluentPut("height", 20)));
            template.getJSONObject("editState").getJSONObject("elementOrderByPage").getJSONArray(pageId).add("hiddenNote");
            // 型別不符的欄位值：簡單欄位給物件、陣列，物件欄位帶未定義的鍵
            JSONObject objectMarker = new JSONObject().fluentPut("marker", "XX-OBJ-MARK");
            elements.getJSONObject("customer").fluentPut("style", new JSONObject().fluentPut("fontWeight", "bold")
                            .fluentPut("fontSize", objectMarker).fluentPut("color", JSONArray.of("XX-LIST-MARK")))
                    .getJSONObject("transform").fluentPut("angle", objectMarker).fluentPut("marker", "XX-OBJ-MARK");
            // 靜態表格（不繫結資料）：行尾超出列數、物件單元格、不是陣列的行；單元格樣式超出列數、鍵不是「行:列」
            JSONObject staticTable = new JSONObject().fluentPut("id", "staticTable").fluentPut("type", "table")
                    .fluentPut("columns", JSONArray.of(new JSONObject().fluentPut("header", "甲").fluentPut("field", "a")
                            .fluentPut("widthRatio", objectMarker)))
                    .fluentPut("rows", JSONArray.of(JSONArray.of("A1", "XX-ROW-TAIL", objectMarker),
                            JSONArray.of(objectMarker, "XX-ROW-TAIL"), "XX-NOT-A-ROW", JSONArray.of(12.5, true)))
                    .fluentPut("cellStyles", new JSONObject().fluentPut("0:0", new JSONObject().fluentPut("color", "#ff0000")
                                    .fluentPut("marker", "XX-OBJ-MARK"))
                            .fluentPut("0:1", new JSONObject().fluentPut("color", "XX-STYLE-TAIL"))
                            .fluentPut("XX-KEY", new JSONObject().fluentPut("color", "#00ff00"))
                            .fluentPut("99999999999999999999:0", new JSONObject().fluentPut("color", "#0000ff"))
                            .fluentPut("0:99999999999999999999", new JSONObject().fluentPut("color", "#0000ff")))
                    .fluentPut("merges", JSONArray.of(new JSONObject().fluentPut("row", 0).fluentPut("col", 0)
                            .fluentPut("rowSpan", 1).fluentPut("colSpan", 1).fluentPut("marker", "XX-OBJ-MARK"), "XX-NOT-A-MERGE"))
                    .fluentPut("transform", new JSONObject().fluentPut("left", 300).fluentPut("top", 500).fluentPut("width", 100).fluentPut("height", 80));
            // 圖片：SVG 的 data URI（內容為 XX-SVG）不下發；PNG 下發
            JSONObject svgImage = new JSONObject().fluentPut("id", "svgImage").fluentPut("type", "image")
                    .fluentPut("src", "data:image/svg+xml;base64,WFgtU1ZH")
                    .fluentPut("transform", new JSONObject().fluentPut("left", 50).fluentPut("top", 600).fluentPut("width", 20).fluentPut("height", 20));
            JSONObject pngImage = new JSONObject().fluentPut("id", "pngImage").fluentPut("type", "image")
                    .fluentPut("src", "data:image/png;base64,iVBORw0KGgo=")
                    .fluentPut("transform", new JSONObject().fluentPut("left", 80).fluentPut("top", 600).fluentPut("width", 20).fluentPut("height", 20));
            // 文字：inline-markdown 寫法（含連結）在公開快照裡按字面輸出
            JSONObject markdownText = new JSONObject().fluentPut("id", "markdownText").fluentPut("type", "text")
                    .fluentPut("textFormat", "inline-markdown").fluentPut("content", "**甲** [乙](https://example.invalid/p)")
                    .fluentPut("transform", new JSONObject().fluentPut("left", 110).fluentPut("top", 600).fluentPut("width", 200).fluentPut("height", 20));
            for (JSONObject element : Arrays.asList(staticTable, svgImage, pngImage, markdownText)) {
                elements.put(element.getString("id"), element);
                template.getJSONObject("editState").getJSONObject("elementOrderByPage").getJSONArray(pageId).add(element.getString("id"));
            }
            return template;
        }

        @Test
        public void testShare_previewPublicSnapshot() throws Exception {
            // 準備引數：正常建立分享、換取訪問權杖；範本另帶不參與繪製的資料
            String token = createShareAndVerify();
            writeContent(templateWithExtras().toJSONString());

            // 呼叫：匿名預覽
            AjShareDocumentRespVO shared = controller.previewDocument(token, shareReq("{\"order\":{\"orderNo\":\"INV-9\"}}")).getData();

            // 斷言：只有報表名稱、型別和快照，不給查詢引數、資料集編碼
            assertEquals(new HashSet<>(Arrays.asList("reportName", "reportType", "content")),
                    JSON.parseObject(JsonUtils.toJsonString(shared)).keySet());
            JSONObject snapshot = JSON.parseObject(shared.getContent());
            // 斷言：快照按白名單重新組裝：沒有附件、後設資料、資源
            assertEquals(new HashSet<>(Arrays.asList("schema", "schemaVersion", "id", "rev", "name", "sourceDocumentRef",
                    "document", "editState", "resourceBindings", "metadata")), snapshot.keySet());
            assertEquals(new JSONObject(), snapshot.getJSONObject("metadata"));
            assertEquals(new JSONObject(), snapshot.getJSONObject("resourceBindings"));
            // 斷言：底圖換成公開輸出的 PDF：與頁面順序逐頁對應，底圖頁是圖片（底圖文字不可檢索），不帶原檔名、編號
            JSONObject ref = snapshot.getJSONObject("sourceDocumentRef");
            assertEquals(new HashSet<>(Arrays.asList("id", "mimeType", "dataUri", "pageCount")), ref.keySet());
            assertEquals("src-share", ref.getString("id"));
            assertEquals(2, ref.getIntValue("pageCount"));
            try (PDDocument document = Loader.loadPDF(Base64.decode(ref.getString("dataUri").substring("data:application/pdf;base64,".length())))) {
                assertEquals(2, document.getNumberOfPages());
                assertFalse(new PDFTextStripper().getText(document).contains("BASE-1"));
                int xObjects = 0;
                for (COSName ignored : document.getPage(0).getResources().getXObjectNames()) {
                    xObjects++;
                }
                assertEquals(1, xObjects);
                // 底圖 PDF 也不帶附件、文件資訊裡的額外資料
                assertNull(document.getDocumentCatalog().getNames());
                assertFalse(String.valueOf(document.getDocumentInformation().getCOSObject()).contains("SECRET"));
            }
            JSONArray pageOrder = snapshot.getJSONObject("document").getJSONArray("pageOrder");
            for (int i = 0; i < pageOrder.size(); i++) {
                JSONObject page = snapshot.getJSONObject("document").getJSONObject("pages").getJSONObject(pageOrder.getString(i));
                assertEquals(i + 1, page.getIntValue("sourcePageNumber"));
            }
            // 斷言：資料已填好；元素按繪製順序換成中性編號，隱藏元素不下發；不帶繫結欄位、名稱、備註、連結；表格列不帶欄位名
            String pageId = pageOrder.getString(0);
            assertEquals(JSONArray.of("e1", "e2", "e3", "e4", "e5", "e6", "e7", "e8"),
                    snapshot.getJSONObject("editState").getJSONObject("elementOrderByPage").getJSONArray(pageId));
            JSONObject elements = snapshot.getJSONObject("editState").getJSONObject("elementsByPage").getJSONObject(pageId);
            assertEquals("客戶：張三", elements.getJSONObject("e1").getString("content"));
            assertEquals(new HashSet<>(Arrays.asList("id", "type", "transform", "content", "textFormat", "style")),
                    elements.getJSONObject("e1").keySet());
            // 斷言：欄位值按型別複製：型別不符的值、未定義的鍵不帶
            assertEquals(new JSONObject().fluentPut("fontWeight", "bold"), elements.getJSONObject("e1").getJSONObject("style"));
            assertEquals(new HashSet<>(Arrays.asList("left", "top", "width", "height")),
                    elements.getJSONObject("e1").getJSONObject("transform").keySet());
            // 斷言：靜態表格的行截到可見列數，單元格只留標量（物件為空串，不是陣列的行為空行）；單元格樣式、合併只留可見列內、已定義的鍵
            JSONObject staticTable = elements.getJSONObject("e5");
            assertEquals(JSON.parseArray("[[\"A1\"],[\"\"],[],[12.5]]"), staticTable.getJSONArray("rows"));
            assertEquals(JSON.parseArray("[{\"header\":\"甲\",\"id\":\"c0\",\"field\":\"c0\"}]"), staticTable.getJSONArray("columns"));
            assertEquals(JSON.parseObject("{\"0:0\":{\"color\":\"#ff0000\"}}"), staticTable.getJSONObject("cellStyles"));
            assertEquals(JSON.parseArray("[{\"row\":0,\"col\":0,\"rowSpan\":1,\"colSpan\":1}]"), staticTable.getJSONArray("merges"));
            // 斷言：圖片只下發 PNG、JPEG 的 data URI
            assertFalse(elements.getJSONObject("e6").containsKey("src"));
            assertEquals("data:image/png;base64,iVBORw0KGgo=", elements.getJSONObject("e7").getString("src"));
            // 斷言：文字固定按字面輸出（同服務端），inline-markdown 的連結不生成連結標註；內容原樣
            assertEquals("plain", elements.getJSONObject("e1").getString("textFormat"));
            assertEquals("plain", elements.getJSONObject("e8").getString("textFormat"));
            assertEquals("**甲** [乙](https://example.invalid/p)", elements.getJSONObject("e8").getString("content"));
            assertEquals("INV-9", elements.getJSONObject("e2").getString("content"));
            assertEquals(14, elements.getJSONObject("e2").getJSONObject("style").getIntValue("fontSize"));
            JSONObject table = elements.getJSONObject("e4");
            assertEquals(JSON.parseArray("[[\"鋼筆\",\"8\"]]"), table.getJSONArray("rows"));
            assertEquals(JSON.parseArray("[{\"header\":\"品名\",\"widthRatio\":2,\"id\":\"c0\",\"field\":\"c0\"},"
                    + "{\"header\":\"金額\",\"format\":\"currency\",\"id\":\"c1\",\"field\":\"c1\"}]"), table.getJSONArray("columns"));
            // 斷言：除底圖外，快照裡沒有任何額外資料、繫結欄位、資料集編碼、示例資料
            ref.remove("dataUri");
            String text = snapshot.toJSONString();
            for (String leaked : Arrays.asList("SECRET", "U0VDUkVU", "bindingField", "fieldKey", "order.", "\"items\"",
                    "customer", "amount", "示例客戶", "invoice.pdf", "XX-", "WFgtU1ZH", "marker")) {
                assertFalse(text.contains(leaked), leaked + " in " + text);
            }
            // 斷言：取數處於匿名分享，每個資料集只取一次
            assertEquals(Arrays.asList(true, true), shareExecutions);
        }

        @Test
        public void testShare_previewUnsupportedTemplate_rejected() throws Exception {
            // 準備引數：正常建立分享、換取訪問權杖；字型探測計數（生成帶文字的服務端 PDF 要載入字型）
            String token = createShareAndVerify();
            AtomicInteger fontLookups = new AtomicInteger();
            pdfHandler.setFontFinder(() -> {
                fontLookups.incrementAndGet();
                return Collections.emptyList();
            });

            // 呼叫，並斷言異常：範本有公開快照表達不了的起始頁碼；報錯，不返回原快照，也不生成服務端 PDF
            JSONObject template = JSON.parseObject(templateJson());
            template.getJSONObject("metadata").put("startPageNumber", 3);
            writeContent(template.toJSONString());
            assertServiceException(() -> controller.previewDocument(token, shareReq(null)), AJ_PDF_TEMPLATE_UNSUPPORTED,
                    "匿名預覽不支援水印、書籤、起始頁碼、底圖原生文字編輯等寫法");
            assertEquals(0, fontLookups.get());
        }

        @Test
        public void testShare_crossTypeAndClosedRejected() {
            // 準備引數：PDF 分享的權杖；另有 Word 報表（還沒儲存內容）、列印範本的分享與權杖
            String token = createShareAndVerify();
            AjReportDO print = AjReportDO.builder().name("列印").code("print_demo").groupName("演示").type("print").build();
            print.setStatus(0);
            reportMapper.insert(print);
            shareMapper.insert(new AjShareDO().setCode("share_print").setValidDays(7).setExpireTime(LocalDateTime.now().plusDays(1))
                    .setTokenSeed("seed-print").setUrl("/report/aj/share-link/share_print").setReportCode("print_demo")
                    .setReportType("print").setReportName("列印"));
            AjShareVerifyReqVO printVerifyReqVO = new AjShareVerifyReqVO();
            printVerifyReqVO.setCode("share_print");
            String printToken = controller.verify(printVerifyReqVO).getData().getAccessToken();
            AjReportDO word = AjReportDO.builder().name("Word").code("word_demo").groupName("演示").type("word").build();
            word.setStatus(0);
            reportMapper.insert(word);
            shareMapper.insert(new AjShareDO().setCode("share_word").setValidDays(7).setExpireTime(LocalDateTime.now().plusDays(1))
                    .setTokenSeed("seed-word").setUrl("/report/aj/share-link/share_word").setReportCode("word_demo")
                    .setReportType("word").setReportName("Word"));
            AjShareVerifyReqVO verifyReqVO = new AjShareVerifyReqVO();
            verifyReqVO.setCode("share_word");
            String wordToken = controller.verify(verifyReqVO).getData().getAccessToken();
            MockHttpServletResponse response = new MockHttpServletResponse();

            // 呼叫，並斷言異常：跨功能域，列印範本權杖訪問資料報表介面、PDF 權杖訪問大屏和列印範本介面
            assertServiceException(() -> controller.getDocument(printToken), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.previewDocument(printToken, null), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.exportDocument(printToken, null, response), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.printDocument(printToken, null, response), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.getDashboard(token), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.getPrint(token), AJ_SHARE_LINK_INVALID);
            // 呼叫，並斷言：資料報表的匿名介面不分型別，Word 權杖按權杖自己那張報表的型別處理（還沒儲存內容），讀不到 PDF 報表
            assertNull(controller.getDocument(wordToken).getData());
            assertServiceException(() -> controller.previewDocument(wordToken, null), AJ_WORD_CONTENT_NOT_EXISTS);
            // 呼叫，並斷言異常：PDF 報表的匿名列印不支援；匿名匯出成 xlsx、docx 不支援
            assertServiceException(() -> controller.printDocument(token, null, response), AJ_DOCUMENT_PRINT_UNSUPPORTED);
            assertServiceException(() -> controller.exportDocument(token, shareReq(null).setExportType("word"), response),
                    AJ_DOCUMENT_EXPORT_TYPE_UNSUPPORTED, "word");
            verifyNoInteractions(dataSetService);
            // 呼叫，並斷言異常：關閉（刪除）分享後拒絕
            AjShareDO share = shareMapper.selectList().stream().filter(o -> REPORT_CODE.equals(o.getReportCode())).findFirst().get();
            shareService.deleteShare(share.getId());
            assertServiceException(() -> controller.previewDocument(token, null), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.exportDocument(token, null, response), AJ_SHARE_LINK_INVALID);
            // 斷言：被拒絕的請求都沒有取數、沒有寫檔案
            verifyNoInteractions(dataSetService);
            assertEquals(0, response.getContentAsByteArray().length);
        }

        @Test
        public void testShare_noPdfSharePermission_rejected() {
            // 準備引數：只有大屏的分享許可權，沒有文件類（Excel、Word、PDF）的分享許可權
            reset(securityFrameworkService);
            when(securityFrameworkService.hasPermission(AJ_DASHBOARD_SHARE)).thenReturn(true);
            AjShareCreateReqVO createReqVO = new AjShareCreateReqVO();
            createReqVO.setReportCode(REPORT_CODE);
            createReqVO.setValidDays(1);

            // 呼叫，並斷言異常：PDF 報表認文件類的分享許可權（同 Excel、Word），別的功能域的不算
            assertServiceException(() -> shareService.createShare(createReqVO), AJ_SHARE_NO_PERMISSION);
        }

    }

}
