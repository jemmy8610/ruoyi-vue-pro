package cn.iocoder.yudao.module.report.service.ajreport.document;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.mybatis.core.util.MyBatisUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.config.TenantProperties;
import cn.iocoder.yudao.framework.tenant.core.db.TenantDatabaseInterceptor;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportViewScopeEnum;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.AjShareAccessController;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareCreateReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareDocumentReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareDocumentRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.AjDocumentController;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentImportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentPreviewReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.share.AjShareDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.report.AjReportMapper;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.share.AjShareMapper;
import cn.iocoder.yudao.module.report.dal.redis.ajreport.AjShareVerifyRedisDAO;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfSystemFontFinder;
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordTestFixtures;
import cn.iocoder.yudao.module.report.service.ajreport.dashboard.AjDashboardService;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import cn.iocoder.yudao.module.report.service.ajreport.document.handler.AjDocumentExcelHandler;
import cn.iocoder.yudao.module.report.service.ajreport.document.handler.AjDocumentPdfHandler;
import cn.iocoder.yudao.module.report.service.ajreport.document.handler.AjDocumentWordHandler;
import cn.iocoder.yudao.module.report.service.ajreport.print.AjPrintService;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportServiceImpl;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareAccessServiceImpl;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareService;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareServiceImpl;
import cn.iocoder.yudao.module.system.api.dict.DictDataApi;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.permission.RoleApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import jakarta.annotation.Resource;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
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
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DOCUMENT_DESIGN;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DOCUMENT_SHARE;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordTestFixtures.filledStream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link AjDocumentServiceImpl} 的單元測試：H2
 *
 * 跨租戶的用例見 @Nested 分組 {@link TenantTest}（要給 MyBatis Plus 加宿主的租戶外掛，按 OVERRIDE 獨立裝配）；
 * 匿名分享的跨層鏈路見 @Nested 分組 {@link ShareTest}。預覽、匯出、匯入的範本與 docx 夾具見 {@link AjWordTestFixtures}
 *
 * @author 芋道原始碼
 */
@Import({AjDocumentServiceImpl.class, AjDocumentExcelHandler.class, AjDocumentWordHandler.class, AjDocumentPdfHandler.class, AjReportServiceImpl.class, AjDocumentController.class, AjDocumentWordTest.SharePropertiesConfig.class})
@SpringExtensionConfig(useTestClassScopedExtensionContext = true)
public class AjDocumentWordTest extends BaseDbUnitTest {

    private static final Long TENANT_ID = 2L;
    /**
     * 另一個租戶，跨租戶用例用
     */
    private static final Long OTHER_TENANT_ID = 3L;

    /**
     * 內容最大位元組數：處理類上是包級可見的常量，跨包用反射讀，隨主程式碼變化
     */
    private static final int CONTENT_MAX_BYTES = (Integer) ReflectionTestUtils.getField(AjDocumentWordHandler.class, "CONTENT_MAX_BYTES");

    private static final String REPORT_CODE = "word_sales";
    /**
     * 報表型別：Word
     */
    private static final String WORD = "word";
    /**
     * 儲存的資料集查詢引數：key 為資料集編碼
     */
    private static final String SET_PARAM = "{\"sales\":{\"year\":\"2024\"}}";
    /**
     * 文件快照：欄位順序、空白、未知鍵與轉義按原樣儲存，讀取時逐位元組相同
     */
    private static final String DOC_JSON = "{\"id\":\"doc-1\", \"body\":{\"dataStream\":\"銷售 #{sales.name}\\r\\n\","
            + "\"customBlocks\":[],\"x-unknown\":{\"k\":[1,2.50,null]}},\"documentStyle\":{\"pageSize\":{\"width\":595}}}";

    @Resource
    private AjDocumentServiceImpl documentService;
    @Resource
    private AjDocumentController documentController;
    @Resource
    private AjDocumentWordHandler wordHandler;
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

    /**
     * 登記一條報表（Word 內容儲存、預覽都要先有報表）
     */
    private AjReportDO insertReport(String code, String type) {
        AjReportDO report = AjReportDO.builder().name("銷售報告").code(code).groupName("演示").type(type).build();
        reportMapper.insert(report);
        return report;
    }

    /**
     * 儲存請求：報表編號取該編碼目前未刪除的報表，同設計器從詳情裡拿到的；報表不存在時為空
     */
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

    private AjDocumentDesignReqVO saveReq(String content, Integer version) {
        return saveReq(REPORT_CODE, codes("sales"), SET_PARAM, content, version);
    }

    private static List<String> codes(String... codes) {
        return Arrays.asList(codes);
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
     * 帶內容讀出 Word 報表行
     */
    private AjReportDO selectReport(String code) {
        return reportMapper.selectWithContentByCode(code, Collections.singletonList(WORD));
    }

    /**
     * 按報表編碼統計已儲存過內容的未刪除報表行數：內容與報表在同一行，沒儲存過內容的行不算
     */
    private int countContentRows(String reportCode) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_report\""
                + " where \"code\" = ? and \"deleted\" = false and \"content\" is not null", Integer.class, reportCode);
    }

    /**
     * 按報表編碼統計報表行數，繞過邏輯刪除過濾
     */
    private int countRows(String reportCode, boolean deleted) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_report\""
                + " where \"code\" = ? and \"deleted\" = ?", Integer.class, reportCode, deleted);
    }

    /**
     * 模擬登入使用者
     */
    private static void mockLogin(Long userId) {
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setUserType(UserTypeEnum.ADMIN.getValue()),
                new MockHttpServletRequest());
    }

    // ========== get / save ==========

    @Test
    public void testGetWordController_notSavedYet_basicInfoThenSavedContent() {
        // mock 資料：新建的 Word 報表還沒有內容；另有 Excel、大屏報表
        AjReportDO report = insertReport(REPORT_CODE, WORD);
        insertReport("excel_demo", "excel");
        insertReport("screen_demo", "screen");

        // 呼叫：讀未儲存內容的 Word 報表
        AjDocumentDesignRespVO unsaved = documentController.getDocumentDesign(REPORT_CODE).getData();
        // 斷言：報表編號、編碼、名稱、型別和報表目前的版本號照常返回；內容、資料集、引數為空
        assertEquals(report.getId(), unsaved.getReportId());
        assertEquals(REPORT_CODE, unsaved.getReportCode());
        assertEquals("銷售報告", unsaved.getReportName());
        assertEquals(WORD, unsaved.getReportType());
        assertEquals(0, unsaved.getVersion());
        assertNull(unsaved.getContent());
        assertNull(unsaved.getSetCodes());
        assertNull(unsaved.getSetParam());
        // 斷言：報表不存在、不是資料報表（大屏）、編碼為空時返回 null
        assertNull(documentController.getDocumentDesign("no_such_code").getData());
        assertNull(documentController.getDocumentDesign("screen_demo").getData());
        assertNull(documentController.getDocumentDesign("").getData());
        // 斷言：介面不分型別，Excel 報表的編碼按庫裡的型別返回；頁面按 reportType 判斷是不是本設計器的報表
        assertEquals("excel", documentController.getDocumentDesign("excel_demo").getData().getReportType());

        // 呼叫：設計器按返回的報表編號、版本號首次儲存，再讀取
        assertEquals(1, documentService.designDocument(saveReq(DOC_JSON, unsaved.getVersion()).setReportId(unsaved.getReportId())));
        AjDocumentDesignRespVO saved = documentController.getDocumentDesign(REPORT_CODE).getData();
        // 斷言：返回儲存的內容（原樣）、版本號與報表資訊
        assertEquals(DOC_JSON, saved.getContent());
        assertEquals(codes("sales"), saved.getSetCodes());
        assertEquals(SET_PARAM, saved.getSetParam());
        assertEquals(1, saved.getVersion());
        assertEquals(report.getId(), saved.getReportId());
        assertEquals(report.getId(), saved.getId());
        assertEquals("銷售報告", saved.getReportName());
        assertEquals(WORD, saved.getReportType());
    }

    @Test
    public void testSaveWord_firstSaveThenUpdate_sameRow() {
        // mock 資料：登記報表，還沒儲存過內容，版本號為 0
        insertReport(REPORT_CODE, WORD);
        assertNull(selectReport(REPORT_CODE).getContent());

        // 首次儲存：帶報表目前的版本號，返回新版本號，內容寫在報表行上
        assertEquals(1, documentService.designDocument(saveReq(DOC_JSON, version(REPORT_CODE))));
        AjReportDO inserted = selectReport(REPORT_CODE);
        assertEquals(codes("sales"), inserted.getSetCodes());
        assertEquals(SET_PARAM, inserted.getSetParam());
        assertEquals(DOC_JSON, inserted.getContent());
        assertEquals(1, inserted.getVersion());
        assertFalse(inserted.getDeleted());

        // 更新：同一介面、同一編碼，帶上版本號更新同一行，版本號遞增，建立時間不變
        String newJson = "{\"id\":\"doc-1\",\"body\":{\"dataStream\":\"新內容\\r\\n\"}}";
        assertEquals(2, documentService.designDocument(saveReq(REPORT_CODE, codes("sales", "other"), "{}", newJson, 1)));
        assertEquals(1L, reportMapper.selectCount());
        AjReportDO updated = selectReport(REPORT_CODE);
        assertEquals(inserted.getId(), updated.getId());
        assertEquals(codes("sales", "other"), updated.getSetCodes());
        assertEquals("{}", updated.getSetParam());
        assertEquals(newJson, updated.getContent());
        assertEquals(2, updated.getVersion());
        assertEquals(inserted.getCreateTime(), updated.getCreateTime());
    }

    @Test
    public void testSaveWord_staleVersion_conflictAndNotOverwritten() {
        // mock 資料：已儲存一份 Word（版本 1）；兩個設計器都開啟了版本 1，A 先儲存成功
        insertReport(REPORT_CODE, WORD);
        documentService.designDocument(saveReq(DOC_JSON, 0));
        assertEquals(2, documentService.designDocument(saveReq(DOC_JSON.replace("銷售", "A"), 1)));

        // B 帶著舊版本儲存：衝突，內容保持 A 的
        assertServiceException(() -> documentService.designDocument(saveReq(DOC_JSON.replace("銷售", "B"), 1)),
                AJ_DATA_VERSION_CONFLICT);
        AjReportDO word = selectReport(REPORT_CODE);
        assertTrue(word.getContent().contains("A #{sales.name}"));
        assertEquals(2, word.getVersion());
        // 不存在的版本號同樣衝突；帶上最新版本可以繼續儲存
        assertServiceException(() -> documentService.designDocument(saveReq(DOC_JSON, 9)), AJ_DATA_VERSION_CONFLICT);
        assertEquals(3, documentService.designDocument(saveReq(DOC_JSON, 2)));
    }

    @Test
    public void testSaveWord_versionRequired_rejected() {
        // mock 資料：登記報表，還沒有 Word 內容
        insertReport(REPORT_CODE, WORD);

        // 呼叫，並斷言異常：從未儲存過內容的報表也必須帶版本號（用它目前的 0），不帶版本號拒絕，不落庫
        assertServiceException(() -> documentService.designDocument(saveReq(DOC_JSON, null)), AJ_REPORT_VERSION_REQUIRED);
        assertNull(selectReport(REPORT_CODE).getContent());
        assertEquals(0, version(REPORT_CODE));

        // 呼叫：帶上目前版本號儲存成功；之後不帶版本號同樣拒絕，內容不變
        assertEquals(1, documentService.designDocument(saveReq(DOC_JSON, 0)));
        assertServiceException(() -> documentService.designDocument(saveReq(DOC_JSON.replace("銷售", "B"), null)),
                AJ_REPORT_VERSION_REQUIRED);
        assertEquals(DOC_JSON, selectReport(REPORT_CODE).getContent());
        assertEquals(1, version(REPORT_CODE));
    }

    @Test
    public void testSaveWord_firstSaveRace_secondWithOldVersionConflicts() {
        // mock 資料：登記報表，還沒有 Word 內容；兩個設計器開啟時都沒有內容（版本 0），A 先首次儲存
        insertReport(REPORT_CODE, WORD);
        assertEquals(1, documentService.designDocument(saveReq(DOC_JSON, 0)));

        // B 也帶著版本 0 儲存：衝突，不覆蓋 A
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("other"), "{}", "{}", 0)),
                AJ_DATA_VERSION_CONFLICT);
        assertEquals(1, countContentRows(REPORT_CODE));
        assertEquals(codes("sales"), selectReport(REPORT_CODE).getSetCodes());
        assertEquals(DOC_JSON, selectReport(REPORT_CODE).getContent());
    }

    @Test
    public void testSaveWord_updateReportBasicInfo_staleDesignerConflicts() {
        // mock 資料：報表已儲存內容（版本 1）；設計器 A 開啟了版本 1
        AjReportDO report = insertReport(REPORT_CODE, WORD);
        documentService.designDocument(saveReq(DOC_JSON, 0));
        AjDocumentDesignRespVO opened = documentController.getDocumentDesign(REPORT_CODE).getData();
        assertEquals(1, opened.getVersion());

        // 呼叫：另一個人修改了報表的基本資訊，版本號加一
        AjReportSaveReqVO updateReqVO = new AjReportSaveReqVO();
        updateReqVO.setId(report.getId());
        updateReqVO.setCode(REPORT_CODE);
        updateReqVO.setType(WORD);
        updateReqVO.setName("銷售報告（改名）");
        updateReqVO.setVersion(1);
        reportService.updateReport(updateReqVO, Collections.singletonList(WORD));
        assertEquals(2, version(REPORT_CODE));

        // 斷言：舊設計頁面 A 帶著版本 1 儲存，衝突，內容沒被覆蓋，名稱保持新的
        assertServiceException(() -> documentService.designDocument(saveReq(DOC_JSON.replace("銷售", "A"), opened.getVersion())),
                AJ_DATA_VERSION_CONFLICT);
        assertEquals(DOC_JSON, selectReport(REPORT_CODE).getContent());
        assertEquals("銷售報告（改名）", selectReport(REPORT_CODE).getName());
        // 斷言：重新開啟拿到新版本後可以儲存
        assertEquals(3, documentService.designDocument(saveReq(DOC_JSON.replace("銷售", "A"), version(REPORT_CODE))));
    }

    @Test
    public void testSaveWord_logicalDeletedThenRecreated() {
        // mock 資料：儲存兩次，版本號到 2
        AjReportDO oldReport = insertReport(REPORT_CODE, WORD);
        documentService.designDocument(saveReq(DOC_JSON, 0));
        documentService.designDocument(saveReq(DOC_JSON, 1));
        AjDocumentDesignReqVO stale = saveReq(DOC_JSON, 2);

        // 邏輯刪除報表（內容在同一行，一起刪）：讀不到舊內容，行仍在
        reportService.deleteReport(oldReport.getId(), Collections.singletonList(WORD));
        assertNull(documentService.getDocumentDesign(REPORT_CODE));
        assertEquals(1, countRows(REPORT_CODE, true));

        // 刪除前開啟的設計器帶著舊版本儲存：報表不存在，不會“復活”舊內容
        assertServiceException(() -> documentService.designDocument(stale), AJ_REPORT_NOT_EXISTS);
        assertEquals(0, countRows(REPORT_CODE, false));

        // 同編碼重建後首次儲存：新的一行、版本號從 0 開始，沒有唯一索引的衝突
        insertReport(REPORT_CODE, WORD);
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, codes("other"), null, "{}", 0)));
        assertEquals("{}", documentService.getDocumentDesign(REPORT_CODE).getContent());
        assertEquals(1, countRows(REPORT_CODE, true));
        assertEquals(1, countRows(REPORT_CODE, false));
    }

    @Test
    public void testSaveWord_reportRecreated_staleDesignerRejected() {
        // mock 資料：舊報表已儲存（版本 1）；舊設計器 A 開啟了已儲存的內容
        AjReportDO oldReport = insertReport(REPORT_CODE, WORD);
        documentService.designDocument(saveReq(DOC_JSON, 0));
        AjDocumentDesignRespVO stale = documentController.getDocumentDesign(REPORT_CODE).getData();
        // 刪除報表後同編碼重建
        reportService.deleteReport(oldReport.getId(), Collections.singletonList(WORD));
        AjReportDO newReport = insertReport(REPORT_CODE, WORD);

        // 呼叫，並斷言：舊設計器 B（開啟時還沒有內容）帶舊報表編號儲存，拒絕，不在新報表上建內容
        assertServiceException(() -> documentService.designDocument(saveReq("{}", 0).setReportId(oldReport.getId())),
                AJ_REPORT_NOT_EXISTS);
        assertEquals(0, countContentRows(REPORT_CODE));
        // 呼叫：新設計器首次儲存，版本號從 0 到 1，與舊設計器 A 手上的版本號相同
        String newJson = "{\"id\":\"new\"}";
        assertEquals(1, documentService.designDocument(saveReq(newJson, 0)));
        // 呼叫，並斷言：舊設計器 A 帶舊報表編號、同樣的版本號儲存，拒絕（只靠版本號區分不了），新內容不被覆蓋
        assertEquals(1, stale.getVersion());
        assertServiceException(() -> documentService.designDocument(saveReq(stale.getContent(), stale.getVersion())
                .setReportId(stale.getReportId())), AJ_REPORT_NOT_EXISTS);
        assertEquals(newJson, documentService.getDocumentDesign(REPORT_CODE).getContent());
        // 呼叫，並斷言：其它報表的編號、沒帶報表編號同樣拒絕；新設計器帶新報表編號繼續儲存，版本號照常遞增
        AjReportDO other = insertReport("word_other", WORD);
        assertServiceException(() -> documentService.designDocument(saveReq(newJson, 1).setReportId(other.getId())),
                AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.designDocument(saveReq(newJson, 1).setReportId(null)),
                AJ_REPORT_NOT_EXISTS);
        assertEquals(newJson, documentService.getDocumentDesign(REPORT_CODE).getContent());
        assertEquals(2, documentService.designDocument(saveReq(newJson, 1).setReportId(newReport.getId())));
    }

    @Test
    public void testSaveWord_nullFieldsOnUpdate_keepStoredValues() {
        // mock 資料：已儲存 sales 資料集和 setParam
        insertReport(REPORT_CODE, WORD);
        documentService.designDocument(saveReq(DOC_JSON, 0));
        // 呼叫：更新時 setCodes、setParam 傳 null，只改內容
        documentService.designDocument(saveReq(REPORT_CODE, null, null, DOC_JSON.replace("銷售", "改名"), 1));

        // 斷言：保留庫裡原有的 setCodes、setParam，內容已更新
        AjReportDO word = selectReport(REPORT_CODE);
        assertEquals(codes("sales"), word.getSetCodes());
        assertEquals(SET_PARAM, word.getSetParam());
        assertTrue(word.getContent().contains("改名"));
    }

    @Test
    public void testSaveWord_reportNotExists_rejected() {
        // 呼叫，並斷言異常：報表不存在，不落庫
        assertServiceException(() -> documentService.designDocument(saveReq(DOC_JSON, 0)), AJ_REPORT_NOT_EXISTS);
        assertEquals(0L, reportMapper.selectCount());
    }

    @Test
    public void testSaveWord_reportLogicalDeleted_rejected() {
        // mock 資料：報表已被邏輯刪除
        insertReport(REPORT_CODE, WORD);
        AjDocumentDesignReqVO reqVO = saveReq(DOC_JSON, 0);
        reportMapper.delete(AjReportDO::getCode, REPORT_CODE);

        // 呼叫，並斷言異常：報表已刪除，不落庫
        assertServiceException(() -> documentService.designDocument(reqVO), AJ_REPORT_NOT_EXISTS);
        assertEquals(0, countContentRows(REPORT_CODE));
    }

    @Test
    public void testSaveWord_reportTypeNotWord_rejected() {
        // mock 資料：型別為 excel、大屏的報表
        insertReport("excel_1", "excel");
        insertReport("screen_1", "screen");

        // 呼叫，並斷言異常：儲存按庫裡報表的型別驗證內容，Word 文件存不進 Excel 報表；大屏不是資料報表，按不存在處理；都不落庫
        assertServiceException(() -> documentService.designDocument(saveReq("excel_1", null, null, DOC_JSON, 0)),
                AJ_EXCEL_JSON_INVALID);
        assertServiceException(() -> documentService.designDocument(saveReq("screen_1", null, null, DOC_JSON, 0)),
                AJ_REPORT_NOT_EXISTS);
        assertEquals(0, countContentRows("excel_1"));
        assertEquals(0, countContentRows("screen_1"));
    }

    @Test
    public void testSaveWord_outOfViewScope_rejected() {
        // mock 資料：只指定使用者 999 可見的 Word 報表；目前登入使用者 101 不在範圍內，也不是建立人、管理員
        AjReportDO report = AjReportDO.builder().name("銷售報告").code(REPORT_CODE).type(WORD)
                .viewScope(AjReportViewScopeEnum.ASSIGN.getScope()).viewUserIds(Collections.singletonList(999L)).build();
        reportMapper.insert(report);
        mockLogin(101L);

        // 呼叫，並斷言異常：範圍外拒絕，不落庫
        assertServiceException(() -> documentService.designDocument(saveReq(DOC_JSON, 0)), AJ_REPORT_NO_ACCESS);
        assertEquals(0, countContentRows(REPORT_CODE));
        // 呼叫：指定的使用者可以儲存
        mockLogin(999L);
        assertEquals(1, documentService.designDocument(saveReq(DOC_JSON, 0)));
    }

    @Test
    public void testSaveWord_tooLong_rejectedNotTruncated() {
        // mock 資料：登記報表
        insertReport(REPORT_CODE, WORD);

        // 呼叫，並斷言異常：內容為空
        assertServiceException(() -> documentService.designDocument(saveReq(" ", null)), AJ_PARAM_REQUIRED, "報表內容");
        // 斷言：查詢引數的長度只由儲存設計的 VO 驗證，等於 1024 透過、超過被攔截；處理類不重複驗證
        String setParam1024 = "{\"a\":{\"k\":\"" + StrUtil.repeat('x', 1024 - 14) + "\"}}";
        assertEquals(1024, setParam1024.length());
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        assertTrue(validator.validate(saveReq(REPORT_CODE, null, setParam1024, DOC_JSON, 0)).isEmpty());
        assertFalse(validator.validate(saveReq(REPORT_CODE, null, setParam1024 + " ", DOC_JSON, 0)).isEmpty());
        // 呼叫，並斷言異常：內容超過 mediumtext 容量（按 UTF-8 位元組計）
        String hugeContent = "{\"t\":\"" + StrUtil.repeat('x', CONTENT_MAX_BYTES) + "\"}";
        assertServiceException(() -> documentService.designDocument(saveReq(hugeContent, null)), AJ_WORD_JSON_TOO_LARGE,
                CONTENT_MAX_BYTES + 8, CONTENT_MAX_BYTES);
        assertEquals(0, countContentRows(REPORT_CODE));
    }

    @Test
    public void testSaveWord_invalidContent_rejected() {
        // mock 資料：登記報表
        insertReport(REPORT_CODE, WORD);

        // 呼叫，並斷言異常：不是 JSON 物件（陣列、字串、null、殘缺、尾部多餘內容），
        // 以及瀏覽器 JSON.parse 不接受的寫法（單引號、無引號鍵、尾逗號、註解、NaN、前導零、正號、未轉義換行、非法轉義、多個頂層值、BOM）
        for (String content : Arrays.asList("[]", "\"doc\"", "null", "{\"body\":", "{} x", "not json",
                "{'a':1}", "{\"a\":'x'}", "{a:1}", "{\"a\":1,}", "{\"a\":[1,]}", "{\"a\":1}/*c*/", "{/*c*/\"a\":1}",
                "{\"a\":NaN}", "{\"a\":01}", "{\"a\":+1}", "{\"a\":\"x\ny\"}", "{\"a\":\"\\x\"}", "{} {}", "{}[]", "\uFEFF{}")) {
            assertServiceException(() -> documentService.designDocument(saveReq(content, null)), AJ_WORD_JSON_INVALID);
        }
        assertEquals(0, countContentRows(REPORT_CODE));
    }

    @Test
    public void testSaveWord_strictJson_savedAsIs() {
        // mock 資料：登記報表
        insertReport(REPORT_CODE, WORD);
        // 準備引數：合法 JSON，帶首尾空白、換行縮排、轉義、Unicode 轉義、各種數值、重複鍵（JSON.parse 同樣接受）
        String content = " \n{\n  \"id\" : \"d\\\"1\\u4e2d\",\n  \"body\":{\"dataStream\":\"a\\r\\nb\\t\\/\",\"n\":[-0.5,1e10,0,true,false,null]},"
                + "\"k\":1,\"k\":2,\"empty\":{},\"list\":[[]]\n}\n ";

        // 呼叫
        assertEquals(1, documentService.designDocument(saveReq(content, 0)));
        // 斷言：原串逐位元組儲存、讀回，不做格式化
        assertEquals(content, documentService.getDocumentDesign(REPORT_CODE).getContent());
    }

    @Test
    public void testSaveWord_setParam_lenientParseAndInvalidRejected() {
        // mock 資料：登記報表
        insertReport(REPORT_CODE, WORD);

        // 呼叫，並斷言異常：查詢引數不是 {資料集編碼: {引數名: 值}}
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, "[1]", DOC_JSON, null)),
                AJ_WORD_SET_PARAM_INVALID, "不是 JSON 物件");
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, "{\"a\":1}", DOC_JSON, null)),
                AJ_WORD_SET_PARAM_INVALID, "資料集 a 的引數不是 JSON 物件");
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, null, "{a:", DOC_JSON, null)),
                AJ_WORD_SET_PARAM_INVALID, "不是合法的 JSON");
        assertEquals(0, countContentRows(REPORT_CODE));

        // 呼叫：寬鬆寫法同 Excel，鍵可以不帶引號、可以用單引號；斷言：儲存成功，原樣儲存
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, null, "{a:{k:'v'}}", DOC_JSON, 0)));
        assertEquals("{a:{k:'v'}}", documentService.getDocumentDesign(REPORT_CODE).getSetParam());
    }

    @Test
    public void testSaveReqVO_validation() {
        // mock 資料：登記報表
        insertReport(REPORT_CODE, WORD);
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        // 斷言：合法請求透過；報表編號必填；報表編碼必填、≤ 50
        assertTrue(validator.validate(saveReq(DOC_JSON, null)).isEmpty());
        assertFalse(validator.validate(saveReq(DOC_JSON, null).setReportId(null)).isEmpty());
        assertFalse(validator.validate(saveReq(DOC_JSON, null).setReportCode("")).isEmpty());
        assertFalse(validator.validate(saveReq(DOC_JSON, null).setReportCode(StrUtil.repeat('a', 51))).isEmpty());
        // 斷言：內容必填；查詢引數 ≤ 1024
        assertFalse(validator.validate(saveReq(null, null)).isEmpty());
        assertFalse(validator.validate(saveReq(DOC_JSON, null).setSetParam(StrUtil.repeat('a', 1025))).isEmpty());
        // 斷言：資料集編碼不能為空白、帶首尾空白或逗號，拼接後 ≤ 255
        assertFalse(validator.validate(saveReq(DOC_JSON, null).setSetCodes(codes(" a"))).isEmpty());
        assertFalse(validator.validate(saveReq(DOC_JSON, null).setSetCodes(codes("a,b"))).isEmpty());
        assertFalse(validator.validate(saveReq(DOC_JSON, null).setSetCodes(codes(StrUtil.repeat('a', 256)))).isEmpty());
    }

    // ========== preview / export / import ==========

    /**
     * 登記 Word 報表並儲存驗收範本，資料集為 summary、sales（範本另引用了未登記的 other）
     */
    private void saveTemplate(String setParam) {
        insertReport(REPORT_CODE, WORD);
        documentService.designDocument(saveReq(REPORT_CODE, codes("summary", "sales"), setParam, AjWordTestFixtures.templateJson(), 0));
    }

    /**
     * mock 資料集取數：summary 用夾具的彙總行，sales 用傳入的明細行
     */
    private void mockData(List<JSONObject> salesRows) {
        when(dataSetService.getDataSetDataPage(eq("summary"), any())).thenReturn(new PageResult<>(AjWordTestFixtures.summaryRows(), 0L));
        when(dataSetService.getDataSetDataPage(eq("sales"), any())).thenReturn(new PageResult<>(salesRows, 0L));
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

    @Test
    public void testPreviewWord_manyRows_setParamMerged() {
        // mock 資料：儲存的查詢引數；明細 3 行
        saveTemplate("{\"sales\":{\"year\":\"2024\",\"region\":\"華東\"},\"summary\":{\"year\":\"2024\"}}");
        mockData(AjWordTestFixtures.salesRows());

        // 呼叫：請求只改 sales 的 year
        AjDocumentDesignRespVO preview = documentController.previewDocument(previewReq(REPORT_CODE, "{\"sales\":{\"year\":\"2025\"}}")).getData();

        // 斷言：填好資料的快照，正文同 yudao-univer 對同一範本、同一資料的結果
        assertEquals(filledStream(new String[]{"1", "張三", "300"}, new String[]{"2", "李四", "200"},
                new String[]{"3", "王五", "100"}), JSON.parseObject(preview.getContent()).getJSONObject("body").getString("dataStream"));
        assertEquals("銷售報告", preview.getReportName());
        assertEquals(WORD, preview.getReportType());
        // 斷言：查詢引數按資料集、引數覆蓋儲存的，用於取數並返回
        assertEquals("{\"sales\":{\"year\":\"2025\",\"region\":\"華東\"},\"summary\":{\"year\":\"2024\"}}", preview.getSetParam());
        verify(dataSetService).getDataSetDataPage("sales", params("year", "2025", "region", "華東"));
        verify(dataSetService).getDataSetDataPage("summary", params("year", "2024"));
        // 斷言：未登記的資料集不取數；庫裡的範本不變
        verify(dataSetService, never()).getDataSetDataPage(eq("other"), any());
        assertEquals(AjWordTestFixtures.templateJson(), documentService.getDocumentDesign(REPORT_CODE).getContent());
    }

    @Test
    public void testPreviewWord_emptyRows_noSetParam() {
        // mock 資料：沒有儲存查詢引數；明細沒有資料
        saveTemplate(null);
        mockData(Collections.emptyList());

        // 呼叫
        AjDocumentDesignRespVO preview = documentService.previewDocument(previewReq(REPORT_CODE, null));

        // 斷言：明細行按範本顯示「暫無明細資料」；沒有查詢引數時按沒有引數取數，同 Excel
        assertEquals(filledStream(new String[]{"暫無明細資料", "", ""}),
                JSON.parseObject(preview.getContent()).getJSONObject("body").getString("dataStream"));
        assertEquals("{}", preview.getSetParam());
        verify(dataSetService).getDataSetDataPage("sales", null);
    }

    @Test
    public void testExportWord_docxContainsData() throws Exception {
        // mock 資料：明細 3 行
        saveTemplate(null);
        mockData(AjWordTestFixtures.salesRows());
        MockHttpServletResponse response = new MockHttpServletResponse();

        // 呼叫：透過介面匯出
        documentController.exportDocument(previewReq(REPORT_CODE, null), response);

        // 斷言：檔名、型別
        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document", response.getContentType());
        assertTrue(response.getHeader("Content-Disposition").contains("word_sales.docx"));
        byte[] docx = response.getContentAsByteArray();
        AjWordTestFixtures.writeSample("export-word_sales.docx", docx);
        // 斷言：用 POI 開啟，內容同預覽
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            assertEquals("銷售報告 2024", document.getParagraphs().get(0).getText());
            XWPFTable table = document.getTables().get(0);
            assertEquals(5, table.getRows().size());
            assertTrue(table.getRow(0).isRepeatHeader());
            assertEquals("張三", table.getRow(1).getCell(1).getText());
            assertEquals("100", table.getRow(3).getCell(2).getText());
            assertEquals("600", table.getRow(4).getCell(2).getText());
        }
    }

    @Test
    public void testPrintWord_pdfInlineSameDataAsExport() throws Exception {
        // mock 資料：明細 3 行；系統中文字型
        saveTemplate(null);
        mockData(AjWordTestFixtures.salesRows());
        wordHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());
        MockHttpServletResponse response = new MockHttpServletResponse();

        // 呼叫：透過介面列印
        documentController.printDocument(previewReq(REPORT_CODE, null), response);

        // 斷言：PDF，瀏覽器直接開啟（inline），檔名為報表編碼
        assertEquals("application/pdf", response.getContentType());
        assertTrue(response.getHeader("Content-Disposition").startsWith("inline;"), response.getHeader("Content-Disposition"));
        assertTrue(response.getHeader("Content-Disposition").contains("word_sales.pdf"));
        byte[] pdf = response.getContentAsByteArray();
        AjWordTestFixtures.writeSample("print-word_sales.pdf", pdf);
        // 斷言：內容是同一份填好資料的快照（文字可提取）
        try (PDDocument document = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("銷售報告 2024"), text);
            assertTrue(text.contains("頁首 華東 銷售報告"), text);
            assertTrue(text.contains("張三") && text.contains("李四") && text.contains("王五") && text.contains("600"), text);
        }
    }

    @Test
    public void testPrintWord_errors() {
        // 呼叫，並斷言異常：報表不存在、尚未儲存內容，同預覽
        assertServiceException(() -> documentService.printDocument(previewReq("no_such_code", null)), AJ_REPORT_NOT_EXISTS);
        insertReport(REPORT_CODE, WORD);
        assertServiceException(() -> documentService.printDocument(previewReq(REPORT_CODE, null)), AJ_WORD_CONTENT_NOT_EXISTS);
        // 呼叫，並斷言異常：找不到中文字型，同 Excel 匯出 PDF
        documentService.designDocument(saveReq(REPORT_CODE, codes("summary", "sales"), null, AjWordTestFixtures.templateJson(), 0));
        mockData(AjWordTestFixtures.salesRows());
        wordHandler.setFontFinder(Collections::emptyList);
        try {
            assertServiceException(() -> documentService.printDocument(previewReq(REPORT_CODE, null)), AJ_EXCEL_PDF_FONT_NOT_FOUND);
        } finally {
            wordHandler.setFontFinder(AjPdfSystemFontFinder.defaultFinder());
        }
    }

    @Test
    public void testPreviewWord_errors() {
        // 呼叫，並斷言異常：報表不存在、不是資料報表（大屏）
        assertServiceException(() -> documentService.previewDocument(previewReq("no_such_code", null)), AJ_REPORT_NOT_EXISTS);
        insertReport("screen_demo", "screen");
        assertServiceException(() -> documentService.exportDocument(previewReq("screen_demo", null)), AJ_REPORT_NOT_EXISTS);
        // 呼叫，並斷言異常：還沒儲存內容
        insertReport(REPORT_CODE, WORD);
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_WORD_CONTENT_NOT_EXISTS);
        // 呼叫，並斷言異常：請求的查詢引數不是物件
        documentService.designDocument(saveReq(REPORT_CODE, codes("summary", "sales"), null, AjWordTestFixtures.templateJson(), 0));
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, "[1]")), AJ_WORD_SET_PARAM_INVALID, "不是 JSON 物件");
        // 斷言：都沒有取數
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
    public void testPreviewExportPrint_noDesignPermission_declaredParamsOnly() {
        // mock 資料：儲存驗收範本；記錄每次取數是否處於「只接受宣告的引數」
        saveTemplate(null);
        List<Boolean> declaredOnly = new ArrayList<>();
        when(dataSetService.getDataSetDataPage(any(), any())).thenAnswer(invocation -> {
            declaredOnly.add(AjShareSecurityUtils.isDeclaredParamsOnly());
            return new PageResult<>("sales".equals(invocation.getArgument(0)) ? AjWordTestFixtures.salesRows()
                    : AjWordTestFixtures.summaryRows(), 0L);
        });
        wordHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());

        // 呼叫：有設計許可權時，預覽、匯出、列印取數都不限制引數（summary、sales 各取一次）
        documentService.previewDocument(previewReq(REPORT_CODE, null));
        documentService.exportDocument(previewReq(REPORT_CODE, null));
        documentService.printDocument(previewReq(REPORT_CODE, null));
        assertEquals(Arrays.asList(false, false, false, false, false, false), declaredOnly);

        // 呼叫：沒有設計許可權時，預覽、匯出、列印取數都只接受資料集宣告的引數；未登記的 other 仍不取數
        declaredOnly.clear();
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(false);
        AjDocumentDesignRespVO preview = documentService.previewDocument(previewReq(REPORT_CODE, "{\"sales\":{\"year\":\"2025\"}}"));
        documentService.exportDocument(previewReq(REPORT_CODE, null));
        documentService.printDocument(previewReq(REPORT_CODE, null));
        assertEquals(Arrays.asList(true, true, true, true, true, true), declaredOnly);
        verify(dataSetService, never()).getDataSetDataPage(eq("other"), any());
        // 斷言：預覽內容照常展開
        assertTrue(JSON.parseObject(preview.getContent()).getJSONObject("body").getString("dataStream").contains("張三"));
    }

    @Test
    public void testPreviewExportPrint_noDesignPermissionAndReportClosed_rejected() {
        // mock 資料：已儲存的 Word 報表被關閉
        saveTemplate(null);
        updateReportRow(new AjReportDO().setStatus(CommonStatusEnum.DISABLE.getStatus()));
        mockData(AjWordTestFixtures.salesRows());

        // 呼叫，並斷言異常：沒有設計許可權的登入使用者看不到關閉的報表，按報表不存在拒絕，不取數
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(false);
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.printDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        verifyNoInteractions(dataSetService);

        // 呼叫：有設計許可權的人仍能預覽
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true);
        assertNotNull(documentService.previewDocument(previewReq(REPORT_CODE, null)));
    }

    @Test
    public void testPreviewExportPrint_outOfViewScope_loginRejected_shareNotAffected() {
        // mock 資料：已儲存的 Word 報表，可見範圍指定為只有使用者 999
        saveTemplate(null);
        updateReportRow(new AjReportDO().setViewScope(AjReportViewScopeEnum.ASSIGN.getScope()).setViewUserIds(Collections.singletonList(999L)));
        wordHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());

        // 呼叫，並斷言異常：範圍外的登入使用者預覽、匯出、列印都被拒絕，不取數；沒有登入使用者同樣不透過
        mockLogin(101L);
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NO_ACCESS);
        assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NO_ACCESS);
        assertServiceException(() -> documentService.printDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NO_ACCESS);
        SecurityContextHolder.clearContext();
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NO_ACCESS);
        verifyNoInteractions(dataSetService);

        // 呼叫：匿名分享（ForShare）不看可見範圍，不受影響
        mockData(AjWordTestFixtures.salesRows());
        mockLogin(101L);
        assertTrue(JSON.parseObject(documentService.previewDocumentForShare(id(REPORT_CODE), WORD, null).getContent())
                .getJSONObject("body").getString("dataStream").contains("張三"));
        assertEquals("word_sales.docx", documentService.exportDocumentForShare(id(REPORT_CODE), WORD, null, null).getFileName());
        assertEquals("word_sales.pdf", documentService.printDocumentForShare(id(REPORT_CODE), WORD, null).getFileName());

        // 呼叫：指定的使用者可以預覽；管理員（租戶管理員角色）也可以
        mockLogin(999L);
        assertNotNull(documentService.previewDocument(previewReq(REPORT_CODE, null)));
        mockLogin(101L);
        when(permissionApi.getEnabledUserRoleCodeList(101L)).thenReturn(Collections.singleton("tenant_admin"));
        assertNotNull(documentService.previewDocument(previewReq(REPORT_CODE, null)));
    }

    @Test
    public void testImportWord_convertedNotSaved() throws Exception {
        // mock 資料：登記報表，還沒有內容
        insertReport(REPORT_CODE, WORD);

        // 呼叫：透過介面匯入 POI 生成的 docx
        AjDocumentImportRespVO result = documentController.importDocument(WORD, new MockMultipartFile("file", "年度報告.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", AjWordTestFixtures.buildDocx())).getData();

        // 斷言：返回快照（標題取檔名）與清單
        JSONObject snapshot = JSON.parseObject(result.getContent());
        assertEquals("年度報告", snapshot.getString("title"));
        assertTrue(snapshot.getJSONObject("body").getString("dataStream").startsWith("年度銷售報告\r"));
        assertEquals(new HashSet<>(Arrays.asList("NESTED_TABLE_FLATTENED", "UNSUPPORTED_FIELD")),
                new HashSet<>(Arrays.asList(result.getWarnings().get(0).getCode(), result.getWarnings().get(1).getCode())));
        assertEquals(2, result.getWarnings().size());
        assertEquals(1, result.getWarnings().get(0).getCount());
        assertTrue(StrUtil.isNotBlank(result.getWarnings().get(0).getMessage()));
        // 斷言：只轉換，不儲存
        assertNull(documentService.getDocumentDesign(REPORT_CODE).getContent());
        assertEquals(0, countContentRows(REPORT_CODE));

        // 呼叫，並斷言異常：空檔案、不是 docx、壓縮包裡沒有 Word 文件
        assertServiceException(() -> documentService.importDocument(WORD, new byte[0], null), AJ_PARAM_REQUIRED, "Word 檔案");
        assertServiceException(() -> documentService.importDocument(WORD, "abc".getBytes(StandardCharsets.UTF_8), "a.docx"),
                AJ_WORD_IMPORT_FAILED, "檔案不是 .docx 格式");
        ByteArrayOutputStream zip = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(zip)) {
            out.putNextEntry(new ZipEntry("a.txt"));
            out.write("a".getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
        }
        assertServiceException(() -> documentService.importDocument(WORD, zip.toByteArray(), "a.docx"),
                AJ_WORD_IMPORT_FAILED, "不是有效的 docx 檔案，或內容無法解析");
    }

    // ========== 詳情的狀態與可見範圍、按編號取內容、檔案轉換 ==========

    @Test
    public void testGetWord_noDesignPermissionAndReportClosed_notExists() {
        // mock 資料：已關閉的 Word 報表；目前使用者沒有設計許可權
        reportMapper.insert(AjReportDO.builder().name("銷售報告").code(REPORT_CODE).type(WORD)
                .status(CommonStatusEnum.DISABLE.getStatus()).build());
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(false);

        // 呼叫，並斷言：沒有設計許可權且報表已關閉，按報表不存在處理；有設計許可權的人仍能讀
        assertServiceException(() -> documentService.getDocumentDesign(REPORT_CODE), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentController.getDocumentDesign(REPORT_CODE), AJ_REPORT_NOT_EXISTS);
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true);
        assertNotNull(documentService.getDocumentDesign(REPORT_CODE));
    }

    @Test
    public void testGetWord_outOfViewScope_noAccess() {
        // mock 資料：只指定使用者 999 可見的 Word 報表；目前登入使用者 101 不在範圍內
        reportMapper.insert(AjReportDO.builder().name("銷售報告").code(REPORT_CODE).type(WORD)
                .viewScope(AjReportViewScopeEnum.ASSIGN.getScope()).viewUserIds(Collections.singletonList(999L)).build());
        mockLogin(101L);

        // 呼叫，並斷言：指定範圍外的登入使用者得到無許可權；指定的使用者可以讀
        assertServiceException(() -> documentService.getDocumentDesign(REPORT_CODE), AJ_REPORT_NO_ACCESS);
        mockLogin(999L);
        assertNotNull(documentService.getDocumentDesign(REPORT_CODE));
    }

    @Test
    public void testShareWord_byReportId_recreatedReportContentNeverRead() throws Exception {
        // mock 資料：舊報表儲存了範本；驗證權杖時拿到的是舊報表的編號
        insertReport(REPORT_CODE, WORD);
        documentService.designDocument(saveReq(DOC_JSON, 0));
        Long oldId = id(REPORT_CODE);
        assertNotNull(documentService.getDocumentForShare(oldId, WORD));

        // 呼叫：舊報表被刪除，同編碼、同型別重建並儲存了另一份內容
        reportService.deleteReport(oldId, Collections.singletonList(WORD));
        Long newId = insertReport(REPORT_CODE, WORD).getId();
        assertNotEquals(oldId, newId);
        String newJson = "{\"id\":\"doc-new\",\"body\":{\"dataStream\":\"新報表內容\\r\\n\"}}";
        documentService.designDocument(saveReq(REPORT_CODE, codes(), "{}", newJson, 0));

        // 斷言：舊編號取不到內容，按連結失效處理，不會讀到同編碼新報表的內容，也不取數
        assertServiceException(() -> documentService.previewDocumentForShare(oldId, WORD, null), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> documentService.exportDocumentForShare(oldId, WORD, null, null), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> documentService.printDocumentForShare(oldId, WORD, null), AJ_SHARE_LINK_INVALID);
        assertNull(documentService.getDocumentForShare(oldId, WORD));
        verifyNoInteractions(dataSetService);
        // 新編號才讀得到新報表；Word 的匿名詳情只有報表名稱、型別，不給範本原文；型別不符的取法同樣取不到
        assertEquals("{\"reportName\":\"銷售報告\",\"reportType\":\"word\"}",
                JsonUtils.toJsonString(documentService.getDocumentForShare(newId, WORD)));
        assertTrue(documentService.previewDocumentForShare(newId, WORD, null).getContent().contains("新報表內容"));
        assertNull(documentService.getDocumentForShare(newId, "excel"));
    }

    @Test
    public void testPreviewWord_loginTypeMismatch_contentNotLoaded() {
        // mock 資料：編碼對應的報表是大屏，已有內容；另有一張還沒儲存內容的 Excel 報表
        reportMapper.insert(AjReportDO.builder().name("銷售大屏").code(REPORT_CODE).type("screen").content("{}").build());
        Long screenId = id(REPORT_CODE);
        Long excelId = insertReport("excel_demo", "excel").getId();

        // 呼叫，並斷言：大屏不是資料報表，後設資料驗證就按不存在拒絕，沒有按該編號去讀內容，也沒有取數
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.printDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        verify(reportService, never()).getReportWithContent(eq(screenId), anyString());
        // 呼叫，並斷言：請求不帶型別，Excel 報表按庫裡的型別交給 Excel 的處理類，內容按該行的編號和型別讀取；Excel 報表不支援列印
        assertServiceException(() -> documentService.previewDocument(previewReq("excel_demo", null)), AJ_EXCEL_CONTENT_NOT_EXISTS);
        assertServiceException(() -> documentService.printDocument(previewReq("excel_demo", null)), AJ_DOCUMENT_PRINT_UNSUPPORTED);
        verify(reportService, times(2)).getReportWithContent(excelId, "excel");
        verify(reportService, never()).getReportWithContent(eq(excelId), eq(WORD));
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testExportWord_exportTypeIndependentOfReportType() {
        // mock 資料：儲存範本
        saveTemplate(null);
        mockData(AjWordTestFixtures.salesRows());
        Long id = id(REPORT_CODE);

        // 呼叫，並斷言：Word 報表只匯出 docx，匯出型別不傳或傳 word 都可以；登入、匿名分享相同
        assertEquals("word_sales.docx", documentService.exportDocument(previewReq(REPORT_CODE, null)).getFileName());
        assertEquals("word_sales.docx", documentService.exportDocument(previewReq(REPORT_CODE, null).setExportType("word")).getFileName());
        assertEquals("word_sales.docx", documentService.exportDocumentForShare(id, WORD, null, "word").getFileName());
        // 呼叫，並斷言異常：匯出成 xlsx、PDF 不支援，在取數之前拒絕
        clearInvocations(dataSetService);
        for (String exportType : Arrays.asList("excel", "pdf")) {
            assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null).setExportType(exportType)),
                    AJ_DOCUMENT_EXPORT_TYPE_UNSUPPORTED, exportType);
            assertServiceException(() -> documentService.exportDocumentForShare(id, WORD, null, exportType),
                    AJ_DOCUMENT_EXPORT_TYPE_UNSUPPORTED, exportType);
        }
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testPreviewWordForShare_onlyPublicFields() {
        // mock 資料：儲存範本，帶預設查詢引數
        saveTemplate(SET_PARAM);
        mockData(AjWordTestFixtures.salesRows());

        // 呼叫：匿名預覽；斷言：只有報表名稱、型別和填好資料的文件，不給編號、編碼、版本號、查詢引數、資料集編碼
        AjDocumentDesignRespVO shared = documentService.previewDocumentForShare(id(REPORT_CODE), WORD, null);
        assertEquals(new HashSet<>(Arrays.asList("reportName", "reportType", "content")),
                JSON.parseObject(JsonUtils.toJsonString(shared)).keySet());
        // 呼叫：登入預覽；斷言：照常帶報表編號、編碼、版本號、查詢引數、資料集編碼，填好的正文與匿名預覽相同
        AjDocumentDesignRespVO admin = documentService.previewDocument(previewReq(REPORT_CODE, null));
        assertTrue(JSON.parseObject(JsonUtils.toJsonString(admin)).keySet().containsAll(
                Arrays.asList("id", "reportId", "reportCode", "version", "setParam", "setCodes")));
        assertEquals(JSON.parseObject(admin.getContent()).getJSONObject("body").getString("dataStream"),
                JSON.parseObject(shared.getContent()).getJSONObject("body").getString("dataStream"));
    }

    @Test
    public void testPreviewWord_login_contentReadByIdAfterMetaChecked() {
        // mock 資料：儲存範本
        insertReport(REPORT_CODE, WORD);
        documentService.designDocument(saveReq(AjWordTestFixtures.templateJson(), 0));
        mockData(AjWordTestFixtures.salesRows());
        Long id = id(REPORT_CODE);

        // 呼叫：登入預覽；斷言：後設資料驗證之後，內容按已驗證那一行的編號和型別讀取
        AjDocumentDesignRespVO preview = documentService.previewDocument(previewReq(REPORT_CODE, null));
        assertEquals(id, preview.getReportId());
        verify(reportService).getReportWithContent(id, WORD);
    }

    @Test
    public void testImportWord_doesNotNeedAnyReport() throws IOException {
        // mock 資料：庫裡沒有任何報表，也沒有登入使用者
        assertEquals(0L, reportMapper.selectCount());

        // 呼叫，並斷言：只把檔案轉成快照返回，不讀、不驗證、不寫任何報表
        byte[] docx = AjWordTestFixtures.buildDocx();
        AjDocumentImportRespVO result = documentService.importDocument(WORD, docx, "年度報告.docx");
        assertEquals("年度報告", JSON.parseObject(result.getContent()).getString("title"));
        assertEquals(0L, reportMapper.selectCount());
        // 呼叫，並斷言異常：匯入沒有目標報表，要傳轉成哪種型別，只能是 Excel、Word、PDF
        assertServiceException(() -> documentService.importDocument("screen", docx, "年度報告.docx"),
                AJ_REPORT_TYPE_NOT_SUPPORTED, "screen");
        verifyNoInteractions(roleApi, permissionApi, adminUserApi);
        verify(securityFrameworkService, never()).hasPermission(anyString());
    }

    // ========== 多租戶 ==========

    /**
     * 掛上宿主的租戶外掛（同宿主開啟多租戶），驗證同編碼的 Word 報表按租戶隔離。外層用例沒有租戶外掛，這一組按 OVERRIDE 獨立裝配
     */
    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @Import({AjDocumentServiceImpl.class, AjDocumentExcelHandler.class, AjDocumentWordHandler.class, AjDocumentPdfHandler.class, AjReportServiceImpl.class, AjDocumentController.class,
            AjDocumentWordTest.TenantPluginConfig.class})
    class TenantTest extends BaseDbUnitTest {

        @Resource
        private AjDocumentServiceImpl documentService;
        @Resource
        private AjDocumentController documentController;
        @Resource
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
            when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true);
        }

        @AfterEach
        public void tearDown() {
            TenantContextHolder.clear();
        }

        private AjDocumentDesignReqVO saveReq(AjReportDO report, String content, Integer version) {
            AjDocumentDesignReqVO reqVO = new AjDocumentDesignReqVO();
            reqVO.setReportId(report.getId());
            reqVO.setReportCode(report.getCode());
            reqVO.setContent(content);
            reqVO.setVersion(version);
            return reqVO;
        }

        private AjReportDO insertTenantReport(Long tenantId, String code, String type) {
            return TenantUtils.execute(tenantId, () -> {
                AjReportDO report = AjReportDO.builder().name("銷售報告").code(code).type(type).build();
                reportMapper.insert(report);
                return report;
            });
        }

        @Test
        public void testSaveAndGet_sameCodeIsolatedByTenant() {
            // mock 資料：兩個租戶各有一個同編碼的 Word 報表，各自儲存不同內容；本租戶另有一個編碼只在另一租戶是 Word
            AjReportDO report = insertTenantReport(TENANT_ID, REPORT_CODE, WORD);
            AjReportDO otherReport = insertTenantReport(OTHER_TENANT_ID, REPORT_CODE, WORD);
            AjReportDO shared = insertTenantReport(TENANT_ID, "shared_code", "excel");
            AjReportDO otherShared = insertTenantReport(OTHER_TENANT_ID, "shared_code", WORD);
            String otherJson = "{\"id\":\"doc-other\"}";
            TenantUtils.execute(TENANT_ID, () -> documentService.designDocument(saveReq(report, DOC_JSON, 0)));
            TenantUtils.execute(OTHER_TENANT_ID, () -> documentService.designDocument(saveReq(otherReport, otherJson, 0)));
            assertEquals(2, new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_report\""
                    + " where \"code\" = ? and \"deleted\" = ? and \"content\" is not null", Integer.class, REPORT_CODE, false));

            // 呼叫：本租戶更新；斷言：只改本租戶的行，另一租戶的內容、版本號不變
            TenantContextHolder.setTenantId(TENANT_ID);
            assertEquals(2, documentService.designDocument(saveReq(report, "{\"id\":\"A\"}", 1)));
            assertEquals("{\"id\":\"A\"}", documentController.getDocumentDesign(REPORT_CODE).getData().getContent());
            AjDocumentDesignRespVO other = TenantUtils.execute(OTHER_TENANT_ID, () -> documentController.getDocumentDesign(REPORT_CODE).getData());
            assertEquals(otherJson, other.getContent());
            assertEquals(1, other.getVersion());
            // 呼叫，並斷言：本租戶用另一租戶的報表儲存，報表編號與本租戶裡同編碼的 Excel 報表對不上，拒絕；
            // 讀取到的是本租戶的 Excel 報表（按庫裡的型別返回），不是另一租戶的 Word 報表
            assertServiceException(() -> documentService.designDocument(saveReq(otherShared, DOC_JSON, null)),
                    AJ_REPORT_NOT_EXISTS);
            AjDocumentDesignRespVO sharedDesign = documentController.getDocumentDesign("shared_code").getData();
            assertEquals(shared.getId(), sharedDesign.getReportId());
            assertEquals("excel", sharedDesign.getReportType());

            // 呼叫：另一租戶刪除自己的報表（內容同行）；斷言：本租戶的內容仍在
            TenantUtils.execute(OTHER_TENANT_ID, () -> reportService.deleteReport(otherReport.getId(), Collections.singletonList(WORD)));
            assertNull(TenantUtils.execute(OTHER_TENANT_ID, () -> documentService.getDocumentDesign(REPORT_CODE)));
            assertEquals(2, documentService.getDocumentDesign(REPORT_CODE).getVersion());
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
     * 繫結 AjReportProperties：{@link ShareTest} 按 @TestPropertySource 設定分享權杖金鑰；其餘分組用預設值（列印的字型路徑為空，探測系統字型）
     */
    @TestConfiguration
    @EnableConfigurationProperties(AjReportProperties.class)
    static class SharePropertiesConfig {
    }

    /**
     * 匿名 Word 分享的跨層用例：{@link AjShareAccessController} → {@link AjShareAccessServiceImpl}（權杖）→ {@link AjDocumentServiceImpl}（填數、匯出）。
     * 分享按 {@link AjShareServiceImpl} 正常建立（要求 Word 的分享許可權），訪問者按分享碼換權杖；資料集服務用 Mock，記錄取數時是否處於匿名分享
     * （匿名分享只接受資料集宣告的引數，見 AjDataSetServiceImpl#filterShareContext，由 AjDocumentExcelTest.ShareChainIntegrationTest 覆蓋真實取數）。
     * 跨租戶的拒絕見 AjShareAccessServiceImplTest.TenantTest#testValidateAccess_wordShare_otherTenantRejected
     */
    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @Import({AjShareAccessController.class, AjShareAccessServiceImpl.class, AjShareServiceImpl.class, AjReportServiceImpl.class,
            AjShareVerifyRedisDAO.class, AjDocumentServiceImpl.class, AjDocumentExcelHandler.class, AjDocumentWordHandler.class, AjDocumentPdfHandler.class, AjDocumentWordTest.SharePropertiesConfig.class})
    @TestPropertySource(properties = {
            "yudao.report.ajreport.share.token-secret=unit-test-secret-unit-test-secret-0123456789"})
    class ShareTest extends BaseDbUnitTest {

        @Resource
        private AjShareAccessController controller;
        @Resource
        private AjShareServiceImpl shareService;
        @Resource
        private AjDocumentWordHandler wordHandler;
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
        public void setUp() {
            lenient().when(stringRedisTemplate.opsForValue()).thenReturn(mock(ValueOperations.class));
            when(securityFrameworkService.hasPermission(AJ_DOCUMENT_SHARE)).thenReturn(true);
            when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true); // 後台預覽有設計許可權，與匿名分享對比
            when(dataSetService.getDataSetDataPage(any(), any())).thenAnswer(invocation -> {
                shareExecutions.add(AjShareSecurityUtils.isShareExecution());
                String setCode = invocation.getArgument(0);
                return new PageResult<>("sales".equals(setCode) ? AjWordTestFixtures.salesRows() : AjWordTestFixtures.summaryRows(), 0L);
            });
            // 報表與範本：同外層用例
            AjReportDO report = AjReportDO.builder().name("銷售報告").code(REPORT_CODE).groupName("演示").type(WORD).build();
            report.setStatus(0);
            reportMapper.insert(report);
            AjDocumentDesignReqVO saveReqVO = new AjDocumentDesignReqVO();
            saveReqVO.setReportId(report.getId());
            saveReqVO.setReportCode(REPORT_CODE);
            saveReqVO.setSetCodes(codes("summary", "sales"));
            saveReqVO.setSetParam(SET_PARAM);
            saveReqVO.setContent(AjWordTestFixtures.templateJson());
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
            // 準備引數：正常建立分享、換取訪問權杖
            String token = createShareAndVerify();

            // 呼叫：匿名詳情；斷言：只有報表名稱、型別，不返回範本原文、查詢引數
            AjShareDocumentRespVO detail = controller.getDocument(token).getData();
            assertEquals("{\"reportName\":\"銷售報告\",\"reportType\":\"word\"}", JsonUtils.toJsonString(detail));

            // 呼叫：匿名預覽與後台預覽，同一查詢引數
            String setParam = "{\"sales\":{\"year\":\"2025\"}}";
            AjShareDocumentRespVO shared = controller.previewDocument(token, shareReq(setParam)).getData();
            AjDocumentDesignRespVO admin = documentService.previewDocument(previewReq(REPORT_CODE, setParam));
            // 斷言：資料相同；匿名只返回名稱、型別、填好資料的文件，取數處於匿名分享
            String stream = JSON.parseObject(shared.getContent()).getJSONObject("body").getString("dataStream");
            assertEquals(JSON.parseObject(admin.getContent()).getJSONObject("body").getString("dataStream"), stream);
            assertEquals(filledStream(new String[]{"1", "張三", "300"}, new String[]{"2", "李四", "200"},
                    new String[]{"3", "王五", "100"}), stream);
            assertEquals(new HashSet<>(Arrays.asList("reportName", "reportType", "content")),
                    JSON.parseObject(JsonUtils.toJsonString(shared)).keySet());
            assertFalse(shared.getContent().contains(AjWordTestFixtures.template().getJSONArray("resources")
                    .getJSONObject(0).getString("name")));
            assertEquals(Arrays.asList(true, true, false, false), shareExecutions);
            verify(dataSetService, times(2)).getDataSetDataPage(eq("sales"), eq(params("year", "2025")));

            // 呼叫：匿名匯出；斷言：docx 裡是同樣的資料
            MockHttpServletResponse response = new MockHttpServletResponse();
            controller.exportDocument(token, null, response);
            assertTrue(response.getHeader("Content-Disposition").contains("word_sales.docx"));
            try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(response.getContentAsByteArray()))) {
                assertEquals("李四", document.getTables().get(0).getRow(2).getCell(1).getText());
            }
        }

        @Test
        public void testShare_print_pdfInlineSameDataAsExport() throws Exception {
            // 準備引數：正常建立分享、換取訪問權杖；系統中文字型
            String token = createShareAndVerify();
            wordHandler.setFontFinder(AjWordTestFixtures.requireSystemFont());
            MockHttpServletResponse response = new MockHttpServletResponse();

            // 呼叫：匿名列印
            controller.printDocument(token, shareReq("{\"sales\":{\"year\":\"2025\"}}"), response);

            // 斷言：PDF inline；取數處於匿名分享，引數同匿名匯出
            assertEquals("application/pdf", response.getContentType());
            assertTrue(response.getHeader("Content-Disposition").startsWith("inline;"));
            assertTrue(response.getHeader("Content-Disposition").contains("word_sales.pdf"));
            assertEquals(Arrays.asList(true, true), shareExecutions);
            verify(dataSetService).getDataSetDataPage(eq("sales"), eq(params("year", "2025")));
            try (PDDocument document = Loader.loadPDF(response.getContentAsByteArray())) {
                String text = new PDFTextStripper().getText(document);
                assertTrue(text.contains("李四") && text.contains("銷售報告 2024"), text);
            }
        }

        @Test
        public void testShare_exportTypeIndependentOfReportType() throws Exception {
            // 準備引數：正常建立分享、換取訪問權杖
            String token = createShareAndVerify();

            // 呼叫：匿名匯出帶匯出型別 word；斷言：照常匯出 docx
            MockHttpServletResponse response = new MockHttpServletResponse();
            controller.exportDocument(token, shareReq(null).setExportType("word"), response);
            assertTrue(response.getHeader("Content-Disposition").contains("word_sales.docx"));
            // 呼叫，並斷言異常：Word 報表不能匯出成 xlsx、PDF，不取數、不寫檔案
            clearInvocations(dataSetService);
            MockHttpServletResponse rejected = new MockHttpServletResponse();
            assertServiceException(() -> controller.exportDocument(token, shareReq(null).setExportType("excel"), rejected),
                    AJ_DOCUMENT_EXPORT_TYPE_UNSUPPORTED, "excel");
            assertServiceException(() -> controller.exportDocument(token, shareReq(null).setExportType("pdf"), rejected),
                    AJ_DOCUMENT_EXPORT_TYPE_UNSUPPORTED, "pdf");
            verifyNoInteractions(dataSetService);
            assertEquals(0, rejected.getContentAsByteArray().length);
        }

        @Test
        public void testShare_closedExpiredCrossTypeRejected() {
            // 準備引數：Word 分享的權杖；另有 Excel 報表（還沒儲存內容）、大屏的分享與權杖
            String token = createShareAndVerify();
            AjReportDO screen = AjReportDO.builder().name("大屏").code("screen").groupName("演示").type("screen").build();
            screen.setStatus(0);
            reportMapper.insert(screen);
            shareMapper.insert(new AjShareDO().setCode("share_screen").setValidDays(7).setExpireTime(LocalDateTime.now().plusDays(1))
                    .setTokenSeed("seed-screen").setUrl("/report/aj/share-link/share_screen").setReportCode("screen")
                    .setReportType("screen").setReportName("大屏"));
            AjShareVerifyReqVO screenVerifyReqVO = new AjShareVerifyReqVO();
            screenVerifyReqVO.setCode("share_screen");
            String screenToken = controller.verify(screenVerifyReqVO).getData().getAccessToken();
            AjReportDO excel = AjReportDO.builder().name("Excel").code("xls").groupName("演示").type("excel").build();
            excel.setStatus(0);
            reportMapper.insert(excel);
            AjShareDO excelShare = new AjShareDO().setCode("share_xls").setValidDays(7).setExpireTime(LocalDateTime.now().plusDays(1))
                    .setTokenSeed("seed-xls").setUrl("/report/aj/share-link/share_xls").setReportCode("xls")
                    .setReportType("excel").setReportName("Excel");
            shareMapper.insert(excelShare);
            AjShareVerifyReqVO verifyReqVO = new AjShareVerifyReqVO();
            verifyReqVO.setCode("share_xls");
            String excelToken = controller.verify(verifyReqVO).getData().getAccessToken();
            MockHttpServletResponse response = new MockHttpServletResponse();

            // 呼叫，並斷言異常：跨功能域，大屏權杖訪問資料報表介面、Word 權杖訪問大屏和列印範本介面
            assertServiceException(() -> controller.getDocument(screenToken), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.previewDocument(screenToken, null), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.exportDocument(screenToken, null, response), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.printDocument(screenToken, null, response), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.getDashboard(token), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.getPrint(token), AJ_SHARE_LINK_INVALID);
            // 呼叫，並斷言：資料報表的匿名介面不分型別，Excel 權杖按權杖自己那張報表的型別處理（還沒儲存內容），讀不到 Word 報表；Excel 不支援列印
            assertNull(controller.getDocument(excelToken).getData());
            assertServiceException(() -> controller.previewDocument(excelToken, null), AJ_EXCEL_CONTENT_NOT_EXISTS);
            assertServiceException(() -> controller.printDocument(excelToken, null, response), AJ_DOCUMENT_PRINT_UNSUPPORTED);
            verifyNoInteractions(dataSetService);
            // 呼叫，並斷言異常：分享過期
            AjShareDO share = shareMapper.selectList().stream().filter(o -> REPORT_CODE.equals(o.getReportCode())).findFirst().get();
            shareMapper.updateById(new AjShareDO().setId(share.getId()).setExpireTime(LocalDateTime.now().minusSeconds(1)));
            assertServiceException(() -> controller.previewDocument(token, null), AJ_SHARE_LINK_INVALID);
            // 呼叫，並斷言異常：恢復有效期後可以訪問；關閉（刪除）分享後拒絕
            shareMapper.updateById(new AjShareDO().setId(share.getId()).setExpireTime(LocalDateTime.now().plusDays(1)));
            assertNotNull(controller.getDocument(token).getData());
            shareService.deleteShare(share.getId());
            assertServiceException(() -> controller.previewDocument(token, null), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.exportDocument(token, null, response), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.printDocument(token, null, response), AJ_SHARE_LINK_INVALID);
            // 斷言：被拒絕的請求都沒有取數、沒有寫檔案
            verifyNoInteractions(dataSetService);
            assertEquals(0, response.getContentAsByteArray().length);
        }

    }

}
