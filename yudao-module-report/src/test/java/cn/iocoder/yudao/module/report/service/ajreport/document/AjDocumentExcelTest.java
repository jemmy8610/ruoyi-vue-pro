package cn.iocoder.yudao.module.report.service.ajreport.document;

import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.biz.system.dict.dto.DictDataRespDTO;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportViewScopeEnum;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetSaveReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.AjDocumentController;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentImportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentPreviewReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.AjShareAccessController;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareDocumentReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareDocumentRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.share.AjShareDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.report.AjReportMapper;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.share.AjShareMapper;
import cn.iocoder.yudao.module.report.dal.redis.ajreport.AjShareVerifyRedisDAO;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.cache.AjDataSetResultCache;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc.AjJdbcManager;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfFont;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfFontLoader;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfSystemFontFinder;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjUniverSnapshotReader;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjUniverSnapshotUtil;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjUniverSnapshotWriter;
import cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjScriptExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dashboard.AjDashboardService;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetServiceImpl;
import cn.iocoder.yudao.module.report.service.ajreport.datasource.AjDataSourceQueryTestUtils;
import cn.iocoder.yudao.module.report.service.ajreport.datasource.AjDataSourceService;
import cn.iocoder.yudao.module.report.service.ajreport.document.handler.AjDocumentExcelHandler;
import cn.iocoder.yudao.module.report.service.ajreport.document.handler.AjDocumentPdfHandler;
import cn.iocoder.yudao.module.report.service.ajreport.document.handler.AjDocumentWordHandler;
import cn.iocoder.yudao.module.report.service.ajreport.document.bo.AjDocumentExportBO;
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
import jakarta.annotation.Resource;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.STCellType;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtensionConfig;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DOCUMENT_DESIGN;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link AjDocumentServiceImpl} 的單元測試：H2 + Mock 資料集 Service
 *
 * 工作簿 JSON 是手寫的；展開後的斷言值按 AJ-Report 源的展開演算法推出，演算法本身的細節見 AjExcelSheetExpanderTest。
 * 匿名 Excel 分享的跨層鏈路見 @Nested 分組 {@link ShareChainIntegrationTest}（真實分享、Excel、資料集服務與 JDBC，按 OVERRIDE 獨立裝配）
 *
 * @author 芋道原始碼
 */
@Slf4j
@Import({AjDocumentServiceImpl.class, AjDocumentExcelHandler.class, AjDocumentWordHandler.class, AjDocumentPdfHandler.class, AjReportServiceImpl.class, AjDocumentController.class, AjDocumentExcelTest.TestConfig.class})
@SpringExtensionConfig(useTestClassScopedExtensionContext = true)
public class AjDocumentExcelTest extends BaseDbUnitTest {

    @Configuration(proxyBeanMethods = false)
    static class TestConfig {

        @Bean
        public AjReportProperties ajReportProperties() {
            return new AjReportProperties();
        }

    }

    /**
     * {@link ShareChainIntegrationTest} 的配置：按 @TestPropertySource 繫結 AjReportProperties（租戶、分享權杖金鑰）
     */
    @TestConfiguration
    @EnableConfigurationProperties(AjReportProperties.class)
    static class ShareChainPropertiesConfig {
    }

    private static final String REPORT_CODE = "excel_sales";
    private static final String SET_PARAM = "{\"sales\":{\"year\":\"2024\"}}";

    /**
     * 銷售報表：標題合併 4 列；表頭；一行佔位符（部門、姓名、金額、備註）；合計行（合併 2 列、金額公式）；全表邊框
     */
    private static final String SALES_JSON = "[{\"name\":\"銷售報表\",\"index\":\"1\",\"status\":1,\"data\":[[null]],\"config\":{"
            + "\"merge\":{\"0_0\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":4}},"
            + "\"columnlen\":{\"0\":90,\"1\":100,\"2\":110,\"3\":160},"
            + "\"borderInfo\":[{\"rangeType\":\"range\",\"borderType\":\"border-all\",\"style\":\"1\",\"color\":\"#000000\","
            + "\"range\":[{\"row\":[1,5],\"column\":[0,3]}]}]},\"celldata\":["
            + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"銷售報表\",\"m\":\"銷售報表\",\"bl\":1,\"fs\":16,\"ht\":0,\"bg\":\"#d9e1f2\",\"mc\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":4}}},"
            + "{\"r\":0,\"c\":1,\"v\":{\"mc\":{\"r\":0,\"c\":0}}},{\"r\":0,\"c\":2,\"v\":{\"mc\":{\"r\":0,\"c\":0}}},{\"r\":0,\"c\":3,\"v\":{\"mc\":{\"r\":0,\"c\":0}}},"
            + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"部門\",\"m\":\"部門\",\"bl\":1,\"ht\":0,\"bg\":\"#f2f2f2\"}},"
            + "{\"r\":1,\"c\":1,\"v\":{\"v\":\"姓名\",\"m\":\"姓名\",\"bl\":1,\"ht\":0,\"bg\":\"#f2f2f2\"}},"
            + "{\"r\":1,\"c\":2,\"v\":{\"v\":\"銷售額\",\"m\":\"銷售額\",\"bl\":1,\"ht\":0,\"bg\":\"#f2f2f2\"}},"
            + "{\"r\":1,\"c\":3,\"v\":{\"v\":\"備註\",\"m\":\"備註\",\"bl\":1,\"ht\":0,\"bg\":\"#f2f2f2\"}},"
            + "{\"r\":2,\"c\":0,\"v\":{\"v\":\"#{sales.dept}\",\"m\":\"#{sales.dept}\"}},"
            + "{\"r\":2,\"c\":1,\"v\":{\"v\":\"#{sales.name}\",\"m\":\"#{sales.name}\"}},"
            + "{\"r\":2,\"c\":2,\"v\":{\"v\":\"#{sales.amount}\",\"m\":\"#{sales.amount}\",\"ht\":2,\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"}}},"
            + "{\"r\":2,\"c\":3,\"v\":{\"v\":\"#{sales.note}\",\"m\":\"#{sales.note}\"}},"
            + "{\"r\":3,\"c\":0,\"v\":{\"v\":\"合計\",\"m\":\"合計\",\"bl\":1,\"ht\":0,\"mc\":{\"r\":3,\"c\":0,\"rs\":1,\"cs\":2}}},"
            + "{\"r\":3,\"c\":2,\"v\":{\"v\":0,\"f\":\"=SUM(C3:C5)\",\"bl\":1,\"ht\":2,\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"}}},"
            + "{\"r\":3,\"c\":3,\"v\":{\"v\":\"以上為統計資料\",\"m\":\"以上為統計資料\"}}"
            + "]}]";

    @Resource
    private AjDocumentServiceImpl documentService;
    @Resource
    private AjDocumentExcelHandler excelHandler;
    @Resource
    private AjDocumentController documentController;
    @Resource
    private AjReportMapper reportMapper;
    @MockitoSpyBean
    private AjReportServiceImpl reportService;
    @Resource
    private AjReportProperties properties;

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
    public void tearDown() {
        excelHandler.setFontFinder(AjPdfSystemFontFinder.defaultFinder());
        properties.getExcel().setPdfFontPath(null);
        SecurityContextHolder.clearContext();
    }

    // ========== 工具 ==========

    private AjReportDO insertReport(String code, String type) {
        AjReportDO report = AjReportDO.builder().name("銷售報表").code(code).groupName("演示").type(type).build();
        reportMapper.insert(report);
        return report;
    }

    /**
     * 儲存請求：報表編號、版本號取目前同編碼的報表（同設計器剛開啟時詳情返回的；從未儲存過內容的報表版本號是 0），報表不存在時為空
     */
    private AjDocumentDesignReqVO saveReq(String code, List<String> setCodes, String setParam, String content) {
        AjReportDO report = reportMapper.selectMetaByCode(code);
        AjDocumentDesignReqVO reqVO = new AjDocumentDesignReqVO();
        reqVO.setReportId(report != null ? report.getId() : null);
        reqVO.setVersion(report != null ? report.getVersion() : null);
        reqVO.setReportCode(code);
        reqVO.setSetCodes(setCodes);
        reqVO.setSetParam(setParam);
        reqVO.setContent(snapshot(content));
        return reqVO;
    }

    /**
     * 測試裡的範本按內部模型的工作表陣列書寫（便於對照既有斷言），儲存、落庫前寫成 Univer 工作簿快照（上游跟進 AF.24）：
     * 經寫出器寫出，公式放回 f，工作表帶設計器新建工作簿的預設樣式；不是工作表陣列的內容（各種非法內容的用例）原樣返回
     */
    static String snapshot(String content) {
        List<JSONObject> sheets;
        try {
            Object parsed = content == null ? null : JSON.parse(content);
            if (!(parsed instanceof JSONArray) || ((JSONArray) parsed).isEmpty()) {
                return content;
            }
            sheets = new ArrayList<>();
            for (Object item : (JSONArray) parsed) {
                if (!(item instanceof JSONObject)) {
                    return content;
                }
                sheets.add((JSONObject) item);
            }
        } catch (RuntimeException ex) {
            return content;
        }
        // 寫出器只有預覽這一種寫法（公式格只帶值，公式文字在 custom.ajFormula）：把公式放回 f，就是設計器儲存的範本的形狀
        JSONObject snapshot = withDesignerDefaults(AjUniverSnapshotWriter.writePreview(sheets));
        for (Object sheet : snapshot.getJSONObject("sheets").values()) {
            JSONObject cellData = ((JSONObject) sheet).getJSONObject("cellData");
            if (cellData == null) {
                continue;
            }
            for (Object row : cellData.values()) {
                for (Object item : ((JSONObject) row).values()) {
                    JSONObject cell = (JSONObject) item;
                    JSONObject custom = cell.getJSONObject("custom");
                    if (custom != null && custom.get(AjUniverSnapshotUtil.KEY_PREVIEW_FORMULA) != null) {
                        cell.put("f", custom.remove(AjUniverSnapshotUtil.KEY_PREVIEW_FORMULA));
                        if (custom.isEmpty()) {
                            cell.remove("custom");
                        }
                    }
                }
            }
        }
        return com.alibaba.fastjson2.JSON.toJSONString(snapshot);
    }

    /**
     * 工作表帶上設計器新建工作簿的預設樣式（垂直居中、水平靠左，同前端執行時的 createEmptySnapshot）：
     * 沒有預設樣式的工作表，讀取器會把數值、邏輯值的常規對齊寫成顯式對齊，按工作表陣列寫的期望值裡沒有這些
     */
    private static JSONObject withDesignerDefaults(JSONObject snapshot) {
        for (Object sheet : snapshot.getJSONObject("sheets").values()) {
            ((JSONObject) sheet).put("defaultStyle",
                    new JSONObject().fluentPut("vt", 2).fluentPut("ht", 1));
        }
        return snapshot;
    }

    /**
     * 預覽、詳情返回的快照讀回內部模型的工作表陣列，沿用按工作表陣列寫的斷言。
     * 預覽快照的公式格只帶重算後的值，公式文字在 custom.ajFormula，這裡放回 f，便於斷言公式隨展開的改寫
     */
    static JSONArray sheets(String content) {
        JSONObject snapshot = AjUniverSnapshotUtil.parse(content);
        for (Object sheet : snapshot.getJSONObject("sheets").values()) {
            JSONObject cellData = ((JSONObject) sheet).getJSONObject("cellData");
            if (cellData == null) {
                continue;
            }
            for (Object row : cellData.values()) {
                for (Object item : ((JSONObject) row).values()) {
                    JSONObject cell = (JSONObject) item;
                    JSONObject custom = cell.getJSONObject("custom");
                    if (custom != null && custom.get(AjUniverSnapshotUtil.KEY_PREVIEW_FORMULA) != null) {
                        assertFalse(cell.containsKey("f"), "預覽快照不帶公式");
                        cell.put("f", custom.get(AjUniverSnapshotUtil.KEY_PREVIEW_FORMULA));
                    }
                }
            }
        }
        return new JSONArray(new ArrayList<Object>(AjUniverSnapshotReader.read(snapshot)));
    }

    /**
     * 期望的展開結果（工作表陣列）寫成預覽快照的 JSON 文字，與預覽返回的內容整體比較
     */
    static String previewSnapshot(JSONArray expected) {
        List<JSONObject> sheets = new ArrayList<>();
        for (Object item : expected) {
            sheets.add((JSONObject) item);
        }
        return com.alibaba.fastjson2.JSON.toJSONString(withDesignerDefaults(AjUniverSnapshotWriter.writePreview(sheets)));
    }

    private static List<String> codes(String... codes) {
        return Arrays.asList(codes);
    }

    /**
     * 模擬設計器：帶上詳情或上次儲存返回的版本號
     */
    private AjDocumentDesignReqVO saveReq(String code, List<String> setCodes, String setParam, String content, Integer version) {
        AjDocumentDesignReqVO reqVO = saveReq(code, setCodes, setParam, content);
        reqVO.setVersion(version);
        return reqVO;
    }

    /**
     * 按報表編碼統計報表行數，繞過邏輯刪除過濾
     */
    private int countRows(String reportCode, boolean deleted) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_report\""
                + " where \"code\" = ? and \"deleted\" = ?", Integer.class, reportCode, deleted);
    }

    /**
     * 按報表編碼統計已儲存過內容的未刪除報表行數：內容與報表在同一行，沒儲存過內容的行不算
     */
    private int countContentRows(String reportCode) {
        return new JdbcTemplate(dataSource).queryForObject("select count(*) from \"report_aj_report\""
                + " where \"code\" = ? and \"deleted\" = false and \"content\" is not null", Integer.class, reportCode);
    }

    /**
     * 報表目前的版本號
     */
    private Integer version(String code) {
        return reportMapper.selectMetaByCode(code).getVersion();
    }

    /**
     * 帶內容讀出 Excel 報表行
     */
    private AjReportDO selectReport(String code) {
        return reportMapper.selectWithContentByCode(code, Collections.singletonList("excel"));
    }

    private static void mockLogin(Long userId) {
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setUserType(UserTypeEnum.ADMIN.getValue()),
                new MockHttpServletRequest());
    }

    private void saveSales() {
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON));
    }

    private void mockSales() {
        when(dataSetService.getDataSetDataPage(eq("sales"), any())).thenReturn(new PageResult<>(Arrays.asList(
                row("dept", "研發部", "name", "張三", "amount", "1234.5", "note", "良好"),
                row("dept", "研發部", "name", "李四", "amount", "2000", "note", null),
                row("dept", "市場部", "name", "王五", "amount", "876.25", "note", "超額完成目標")), 0L));
    }

    private static JSONObject row(Object... keyValues) {
        JSONObject row = new JSONObject();
        for (int i = 0; i < keyValues.length; i += 2) {
            row.put((String) keyValues[i], keyValues[i + 1]);
        }
        return row;
    }

    private static Map<String, JSONObject> cells(AjDocumentDesignRespVO preview) {
        JSONArray sheets = sheets(preview.getContent());
        Map<String, JSONObject> cells = new LinkedHashMap<>();
        for (Object o : sheets.getJSONObject(0).getJSONArray("celldata")) {
            JSONObject cell = (JSONObject) o;
            cells.put(cell.getInteger("r") + "," + cell.getInteger("c"), cell);
        }
        return cells;
    }

    private static String value(Map<String, JSONObject> cells, int r, int c) {
        JSONObject cell = cells.get(r + "," + c);
        assertNotNull(cell, "(" + r + "," + c + ") 應該有單元格：" + cells.keySet());
        return cell.getJSONObject("v").getString("v");
    }

    /**
     * 報表編號：匿名分享按驗證權杖時確認的編號取內容
     */
    private Long id(String code) {
        return reportMapper.selectMetaByCode(code).getId();
    }

    private static AjDocumentPreviewReqVO previewReq(String code, String setParam) {
        AjDocumentPreviewReqVO reqVO = new AjDocumentPreviewReqVO();
        reqVO.setReportCode(code);
        reqVO.setSetParam(setParam);
        return reqVO;
    }

    private static XSSFWorkbook readXlsx(AjDocumentExportBO file) throws IOException {
        return new XSSFWorkbook(new ByteArrayInputStream(file.getContent()));
    }

    // ========== get / save ==========

    @Test
    public void testGetExcel_notSavedYet_returnsBasicInfoOnly() {
        // mock 資料：只登記報表，沒有儲存 Excel 內容；另有一個大屏報表
        AjReportDO report = insertReport(REPORT_CODE, "excel");
        insertReport("screen_demo", "screen");

        // 呼叫，並斷言：未儲存內容時只有報表編號、編碼、名稱、型別和版本號（版本號現在有值）
        AjDocumentDesignRespVO unsaved = documentService.getDocumentDesign(REPORT_CODE);
        assertNotNull(unsaved);
        assertEquals(report.getId(), unsaved.getReportId());
        assertEquals(REPORT_CODE, unsaved.getReportCode());
        assertEquals("銷售報表", unsaved.getReportName());
        assertEquals("excel", unsaved.getReportType());
        assertEquals(0, unsaved.getVersion());
        assertNull(unsaved.getContent());
        // 編碼為空、編碼不存在、不是資料報表（大屏）都返回 null
        assertNull(documentService.getDocumentDesign(null));
        assertNull(documentService.getDocumentDesign("no_such_code"));
        assertNull(documentService.getDocumentDesign("screen_demo"));
    }

    @Test
    public void testGetExcel_noDesignPermissionAndReportClosed_notExists() {
        // mock 資料：已關閉的 Excel 報表；目前使用者沒有設計許可權
        reportMapper.insert(AjReportDO.builder().name("銷售報表").code(REPORT_CODE).type("excel")
                .status(CommonStatusEnum.DISABLE.getStatus()).build());
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(false);

        // 呼叫，並斷言：沒有設計許可權且報表已關閉，按報表不存在處理；有設計許可權的人仍能讀
        assertServiceException(() -> documentService.getDocumentDesign(REPORT_CODE), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentController.getDocumentDesign(REPORT_CODE), AJ_REPORT_NOT_EXISTS);
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true);
        assertNotNull(documentService.getDocumentDesign(REPORT_CODE));
    }

    @Test
    public void testGetExcel_outOfViewScope_noAccess() {
        // mock 資料：只指定使用者 999 可見的 Excel 報表；目前登入使用者 101 不在範圍內
        reportMapper.insert(AjReportDO.builder().name("銷售報表").code(REPORT_CODE).type("excel")
                .viewScope(AjReportViewScopeEnum.ASSIGN.getScope()).viewUserIds(Collections.singletonList(999L)).build());
        mockLogin(101L);

        // 呼叫，並斷言：指定範圍外的登入使用者得到無許可權；指定的使用者可以讀
        assertServiceException(() -> documentService.getDocumentDesign(REPORT_CODE), AJ_REPORT_NO_ACCESS);
        mockLogin(999L);
        assertNotNull(documentService.getDocumentDesign(REPORT_CODE));
    }

    @Test
    public void testImportExcel_doesNotNeedAnyReport() throws IOException {
        // mock 資料：庫裡沒有任何報表；login 也沒有
        assertEquals(0L, reportMapper.selectCount());
        java.io.ByteArrayOutputStream xlsx = new java.io.ByteArrayOutputStream();
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            workbook.createSheet("匯入").createRow(0).createCell(0).setCellValue("你好");
            workbook.write(xlsx);
        }

        // 呼叫，並斷言：只把檔案轉成快照返回，不讀、不驗證、不寫任何報表
        AjDocumentImportRespVO imported = documentService.importDocument("excel", xlsx.toByteArray(), "匯入.xlsx");
        assertTrue(imported.getContent().contains("你好"));
        assertTrue(imported.getWarnings().isEmpty()); // xlsx 匯入沒有降級提示，固定為空陣列
        assertNull(imported.getFileName());
        assertNull(imported.getPageCount());
        assertEquals(0L, reportMapper.selectCount());
        verifyNoInteractions(roleApi, permissionApi, adminUserApi);
        verify(securityFrameworkService, never()).hasPermission(anyString());
    }

    @Test
    public void testGetExcelController_notSavedYet_basicInfoThenSavedContent() {
        // mock 資料：新建的 Excel 報表還沒有內容；另有一個大屏報表
        insertReport(REPORT_CODE, "excel");
        insertReport("screen_demo", "screen");

        // 呼叫：/report/aj/document/get-design 讀未儲存內容的 Excel 報表
        AjDocumentDesignRespVO unsaved = documentController.getDocumentDesign(REPORT_CODE).getData();
        // 斷言：報表編號、編碼、名稱、型別和報表目前的版本號照常返回；內容、資料集、查詢引數為空
        Long reportId = reportMapper.selectMetaByCode(REPORT_CODE).getId();
        assertEquals(reportId, unsaved.getReportId());
        assertEquals(REPORT_CODE, unsaved.getReportCode());
        assertEquals("銷售報表", unsaved.getReportName());
        assertEquals("excel", unsaved.getReportType());
        assertEquals(0, unsaved.getVersion());
        assertNull(unsaved.getContent());
        assertNull(unsaved.getSetCodes());
        assertNull(unsaved.getSetParam());
        assertEquals(0, unsaved.getVersion());
        // 斷言：報表不存在、不是資料報表、編碼為空時仍返回 null
        assertNull(documentController.getDocumentDesign("no_such_code").getData());
        assertNull(documentController.getDocumentDesign("screen_demo").getData());
        assertNull(documentController.getDocumentDesign("").getData());

        // 呼叫：設計器按返回的報表編號、版本號首次儲存，再讀取
        AjDocumentDesignReqVO firstSave = saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON, unsaved.getVersion());
        firstSave.setReportId(unsaved.getReportId());
        assertEquals(1, documentService.designDocument(firstSave));
        AjDocumentDesignRespVO saved = documentController.getDocumentDesign(REPORT_CODE).getData();
        // 斷言：已有內容時返回儲存的內容與版本號，另帶報表編號
        assertEquals(reportId, saved.getReportId());
        assertEquals(reportId, saved.getId());
        assertEquals(snapshot(SALES_JSON), saved.getContent());
        assertEquals(codes("sales"), saved.getSetCodes());
        assertEquals(1, saved.getVersion());
        assertEquals("銷售報表", saved.getReportName());

        // 呼叫：報表刪除後（Excel 內容在同一行，一起刪除）；斷言：返回 null
        reportMapper.delete(AjReportDO::getCode, REPORT_CODE);
        assertNull(documentController.getDocumentDesign(REPORT_CODE).getData());
    }

    @Test
    public void testGetExcelController_outOfViewScope_rejected() {
        // mock 資料：只指定使用者 999 可見的 Excel 報表；目前登入使用者 101 不在範圍內
        reportMapper.insert(AjReportDO.builder().name("銷售報表").code(REPORT_CODE).type("excel")
                .viewScope(AjReportViewScopeEnum.ASSIGN.getScope()).viewUserIds(Collections.singletonList(999L)).build());
        mockLogin(101L);

        // 呼叫，並斷言異常：詳情先驗證可見範圍；指定的使用者可以讀
        assertServiceException(() -> documentController.getDocumentDesign(REPORT_CODE), AJ_REPORT_NO_ACCESS);
        mockLogin(999L);
        assertNotNull(documentController.getDocumentDesign(REPORT_CODE).getData());
    }

    @Test
    public void testSaveExcel_firstSaveThenUpdate_sameRow() {
        // mock 資料：登記報表，還沒儲存過內容，版本號為 0
        AjReportDO report = insertReport(REPORT_CODE, "excel");
        assertNull(selectReport(REPORT_CODE).getContent());

        // 首次儲存：帶報表目前的版本號，返回新版本號，內容寫在報表行上
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON, 0)));
        AjReportDO inserted = selectReport(REPORT_CODE);
        Long id = inserted.getId();
        assertEquals(report.getId(), id);
        assertEquals(REPORT_CODE, inserted.getCode());
        assertEquals(codes("sales"), inserted.getSetCodes());
        assertEquals(SET_PARAM, inserted.getSetParam());
        assertEquals(snapshot(SALES_JSON), inserted.getContent());
        assertEquals(1, inserted.getVersion());
        assertFalse(inserted.getDeleted());

        // 更新：同一介面、同一編碼，帶上版本號更新同一行，版本號遞增，建立時間不變
        String newJson = "[{\"name\":\"新\",\"celldata\":[{\"r\":0,\"c\":0,\"v\":{\"v\":\"新內容\"}}]}]";
        assertEquals(2, documentService.designDocument(saveReq(REPORT_CODE, codes("sales", "other"), "{}", newJson, 1)));
        assertEquals(1L, reportMapper.selectCount());
        AjReportDO updated = reportMapper.selectWithContentByCode(REPORT_CODE, Collections.singletonList("excel"));
        assertEquals(id, updated.getId());
        assertEquals(codes("sales", "other"), updated.getSetCodes());
        assertEquals("{}", updated.getSetParam());
        assertEquals(snapshot(newJson), updated.getContent());
        assertEquals(2, updated.getVersion());
        assertEquals(inserted.getCreateTime(), updated.getCreateTime());

        // get 返回儲存的內容和版本號，另帶報表編號、編碼、名稱、型別
        AjDocumentDesignRespVO resp = documentService.getDocumentDesign(REPORT_CODE);
        assertEquals(id, resp.getId());
        assertEquals(2, resp.getVersion());
        assertEquals(snapshot(newJson), resp.getContent());
        assertEquals(codes("sales", "other"), resp.getSetCodes());
    }

    @Test
    public void testSaveExcel_staleVersion_conflictAndNotOverwritten() {
        // mock 資料：已儲存一份 Excel（版本 1）
        saveSales();
        // 兩個設計器都開啟了版本 1；A 先儲存成功
        assertEquals(2, documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON.replace("銷售報表", "A"), 1)));

        // B 帶著舊版本儲存：衝突，內容保持 A 的
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM,
                SALES_JSON.replace("銷售報表", "B"), 1)), AJ_DATA_VERSION_CONFLICT);
        AjReportDO excel = selectReport(REPORT_CODE);
        assertTrue(excel.getContent().contains("\"A\""));
        assertEquals(2, excel.getVersion());
        // 不存在的版本號同樣衝突；帶上最新版本可以繼續儲存
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON, 9)),
                AJ_DATA_VERSION_CONFLICT);
        assertEquals(3, documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON, 2)));
    }

    @Test
    public void testSaveExcel_versionRequired_rejected() {
        // mock 資料：登記報表，還沒有 Excel 內容
        insertReport(REPORT_CODE, "excel");

        // 呼叫，並斷言異常：從未儲存過內容的報表也必須帶版本號（用它目前的 0），不帶版本號拒絕，不落庫
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON, null)),
                AJ_REPORT_VERSION_REQUIRED);
        assertNull(selectReport(REPORT_CODE).getContent());
        assertEquals(0, version(REPORT_CODE));

        // 呼叫：帶上目前版本號儲存成功；之後不帶版本號同樣拒絕，內容不變
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON, 0)));
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM,
                SALES_JSON.replace("銷售報表", "B"), null)), AJ_REPORT_VERSION_REQUIRED);
        assertEquals(snapshot(SALES_JSON), selectReport(REPORT_CODE).getContent());
        assertEquals(1, version(REPORT_CODE));
    }

    @Test
    public void testSaveExcel_firstSaveRace_secondWithOldVersionConflicts() {
        // mock 資料：登記報表，還沒有 Excel 內容
        insertReport(REPORT_CODE, "excel");
        // 兩個設計器開啟時都沒有內容（版本號都是 0）；A 先首次儲存
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON, 0)));

        // B 也帶著版本 0 儲存：衝突，不覆蓋 A
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("other"), "{}", SALES_JSON, 0)),
                AJ_DATA_VERSION_CONFLICT);
        assertEquals(1, countContentRows(REPORT_CODE));
        assertEquals(codes("sales"), selectReport(REPORT_CODE).getSetCodes());
    }

    @Test
    public void testSaveExcel_updateReportBasicInfo_staleDesignerConflicts() {
        // mock 資料：報表已儲存內容（版本 1）；設計器 A 開啟了版本 1
        saveSales();
        AjReportDO report = reportMapper.selectMetaByCode(REPORT_CODE);
        AjDocumentDesignRespVO opened = documentController.getDocumentDesign(REPORT_CODE).getData();
        assertEquals(1, opened.getVersion());

        // 呼叫：另一個人修改了報表的基本資訊，版本號加一
        AjReportSaveReqVO updateReqVO = new AjReportSaveReqVO();
        updateReqVO.setId(report.getId());
        updateReqVO.setCode(REPORT_CODE);
        updateReqVO.setType("excel");
        updateReqVO.setName("銷售報表（改名）");
        updateReqVO.setVersion(1);
        reportService.updateReport(updateReqVO, Collections.singletonList("excel"));
        assertEquals(2, version(REPORT_CODE));

        // 斷言：舊設計頁面 A 帶著版本 1 儲存，衝突，內容沒被覆蓋，名稱保持新的
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM,
                SALES_JSON.replace("銷售報表", "A"), opened.getVersion())), AJ_DATA_VERSION_CONFLICT);
        assertEquals(snapshot(SALES_JSON), selectReport(REPORT_CODE).getContent());
        assertEquals("銷售報表（改名）", selectReport(REPORT_CODE).getName());
        // 斷言：重新開啟拿到新版本後可以儲存
        assertEquals(3, documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM,
                SALES_JSON.replace("銷售報表", "A"), version(REPORT_CODE))));
    }

    @Test
    public void testSaveExcel_logicalDeletedThenRecreated() {
        // mock 資料：儲存兩次，版本號到 2
        saveSales();
        assertEquals(2, documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON, 1)));
        AjReportDO oldReport = reportMapper.selectMetaByCode(REPORT_CODE);
        AjDocumentDesignReqVO stale = saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON, 2);

        // 邏輯刪除報表（內容在同一行，一起刪）：讀不到舊內容，行仍在
        reportService.deleteReport(oldReport.getId(), Collections.singletonList("excel"));
        assertNull(documentService.getDocumentDesign(REPORT_CODE));
        assertEquals(1, countRows(REPORT_CODE, true));
        assertEquals(0, countRows(REPORT_CODE, false));

        // 刪除前開啟的設計器帶著舊版本儲存：報表不存在，不會“復活”舊內容
        assertServiceException(() -> documentService.designDocument(stale), AJ_REPORT_NOT_EXISTS);
        assertEquals(0, countRows(REPORT_CODE, false));

        // 同編碼重建後首次儲存：新的一行、版本號從 0 開始，沒有唯一索引的衝突
        insertReport(REPORT_CODE, "excel");
        String newJson = "[{\"name\":\"重建\",\"celldata\":[]}]";
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, codes("other"), "{}", newJson)));
        AjDocumentDesignRespVO resp = documentService.getDocumentDesign(REPORT_CODE);
        assertEquals(snapshot(newJson), resp.getContent());
        assertEquals(codes("other"), resp.getSetCodes());
        assertEquals(1, resp.getVersion());
        assertEquals(1, countRows(REPORT_CODE, true));
        assertEquals(1, countRows(REPORT_CODE, false));
    }

    @Test
    public void testSaveExcel_reportRecreated_staleDesignerRejected() {
        // mock 資料：舊報表已儲存（版本 1）；舊設計器 A 開啟了已儲存的內容
        AjReportDO oldReport = insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON));
        AjDocumentDesignRespVO stale = documentController.getDocumentDesign(REPORT_CODE).getData();
        assertEquals(oldReport.getId(), stale.getReportId());
        // 刪除報表後同編碼重建
        reportService.deleteReport(oldReport.getId(), Collections.singletonList("excel"));
        AjReportDO newReport = insertReport(REPORT_CODE, "excel");

        // 呼叫，並斷言：舊設計器 B（開啟時還沒有內容）帶舊報表編號儲存，拒絕，不在新報表上建內容
        AjDocumentDesignReqVO staleFirst = saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON);
        staleFirst.setReportId(oldReport.getId());
        assertServiceException(() -> documentService.designDocument(staleFirst), AJ_REPORT_NOT_EXISTS);
        assertEquals(0, countContentRows(REPORT_CODE));
        // 呼叫：新設計器首次儲存，版本號從 0 到 1，與舊設計器 A 手上的版本號相同
        String newJson = "[{\"name\":\"重建\",\"celldata\":[]}]";
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, codes("other"), "{}", newJson)));
        // 呼叫，並斷言：舊設計器 A 帶舊報表編號、同樣的版本號儲存（含晚到的請求），拒絕（只靠版本號區分不了），新內容不被覆蓋
        assertEquals(1, stale.getVersion());
        AjDocumentDesignReqVO staleUpdate = saveReq(REPORT_CODE, stale.getSetCodes(), stale.getSetParam(), SALES_JSON, stale.getVersion());
        staleUpdate.setReportId(stale.getReportId());
        assertServiceException(() -> documentService.designDocument(staleUpdate), AJ_REPORT_NOT_EXISTS);
        assertEquals(snapshot(newJson), documentService.getDocumentDesign(REPORT_CODE).getContent());
        // 呼叫，並斷言：其它報表的編號、沒帶編號（升級前開啟的頁面）同樣拒絕
        AjReportDO other = insertReport("excel_other", "excel");
        AjDocumentDesignReqVO otherId = saveReq(REPORT_CODE, codes("other"), "{}", newJson, 1);
        otherId.setReportId(other.getId());
        assertServiceException(() -> documentService.designDocument(otherId), AJ_REPORT_NOT_EXISTS);
        AjDocumentDesignReqVO noId = saveReq(REPORT_CODE, codes("other"), "{}", newJson, 1);
        noId.setReportId(null);
        assertServiceException(() -> documentService.designDocument(noId), AJ_REPORT_NOT_EXISTS);
        assertEquals(1, documentService.getDocumentDesign(REPORT_CODE).getVersion());
        // 呼叫，並斷言：新設計器帶新報表編號繼續儲存，版本號照常遞增
        AjDocumentDesignReqVO fresh = saveReq(REPORT_CODE, codes("other"), "{}", newJson, 1);
        assertEquals(newReport.getId(), fresh.getReportId());
        assertEquals(2, documentService.designDocument(fresh));
    }

    @Test
    public void testSaveExcel_reportLogicalDeleted_rejected() {
        // mock 資料：報表已被邏輯刪除
        insertReport(REPORT_CODE, "excel");
        reportMapper.delete(AjReportDO::getCode, REPORT_CODE);

        // 呼叫，並斷言異常：報表已刪除，不落庫
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), "{}", SALES_JSON, 0)),
                AJ_REPORT_NOT_EXISTS);
        assertEquals(0, countContentRows(REPORT_CODE));
    }

    @Test
    public void testSaveExcel_nullFieldsOnUpdate_keepStoredValues() {
        // mock 資料：已儲存 sales 資料集和 setParam
        saveSales();
        // 呼叫：更新時 setCodes、setParam 傳 null，只改內容
        documentService.designDocument(saveReq(REPORT_CODE, null, null, SALES_JSON.replace("銷售報表", "改名"), 1));

        // 斷言：保留庫裡原有的 setCodes、setParam，內容已更新
        AjReportDO excel = selectReport(REPORT_CODE);
        assertEquals(codes("sales"), excel.getSetCodes());
        assertEquals(SET_PARAM, excel.getSetParam());
        assertTrue(excel.getContent().contains("改名"));
    }

    @Test
    public void testSaveExcel_reportNotExists_rejected() {
        // 呼叫，並斷言異常：報表不存在，不落庫
        assertServiceException(() -> documentService.designDocument(saveReq("missing", codes("a"), "{}", SALES_JSON, 0)),
                AJ_REPORT_NOT_EXISTS);
        assertEquals(0L, reportMapper.selectCount());
    }

    @Test
    public void testSaveExcel_reportTypeNotExcel_rejected() {
        // mock 資料：型別為 screen 的報表
        insertReport("screen_1", "screen");

        // 呼叫，並斷言異常：大屏不是資料報表，按報表不存在拒絕，不落庫
        assertServiceException(() -> documentService.designDocument(saveReq("screen_1", codes("a"), "{}", SALES_JSON)),
                AJ_REPORT_NOT_EXISTS);
        assertEquals(0, countContentRows("screen_1"));
    }

    @Test
    public void testSaveExcel_outOfViewScope_rejected() {
        // mock 資料：只指定使用者 999 可見的 Excel 報表；目前登入使用者 101 不在範圍內，也不是建立人、管理員
        reportMapper.insert(AjReportDO.builder().name("銷售報表").code(REPORT_CODE).type("excel")
                .viewScope(AjReportViewScopeEnum.ASSIGN.getScope()).viewUserIds(Collections.singletonList(999L)).build());
        mockLogin(101L);

        // 呼叫，並斷言異常：範圍外拒絕，不落庫
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON)),
                AJ_REPORT_NO_ACCESS);
        assertEquals(0, countContentRows(REPORT_CODE));
        // 呼叫：指定的使用者可以儲存
        mockLogin(999L);
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON)));
    }

    @Test
    public void testSaveExcel_tooLong_rejectedNotTruncated() {
        // mock 資料：登記報表
        insertReport(REPORT_CODE, "excel");

        // set_codes ≤ 255、報表編碼 ≤ 50：由 VO 驗證
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        String setCodes255 = String.join("", Collections.nCopies(255, "a"));
        assertTrue(validator.validate(saveReq(REPORT_CODE, codes(setCodes255), "{}", SALES_JSON)).isEmpty());
        assertFalse(validator.validate(saveReq(REPORT_CODE, codes(setCodes255 + "a"), "{}", SALES_JSON)).isEmpty());
        // 這兩個編碼庫裡沒有報表：報表編號必填，補一個編號，只看編碼長度
        AjDocumentDesignReqVO code50 = saveReq(String.join("", Collections.nCopies(50, "c")), codes("a"), "{}", SALES_JSON);
        code50.setReportId(1L);
        assertTrue(validator.validate(code50).isEmpty());
        AjDocumentDesignReqVO code51 = saveReq(String.join("", Collections.nCopies(51, "c")), codes("a"), "{}", SALES_JSON);
        code51.setReportId(1L);
        assertEquals(1, validator.validate(code51).size());
        // 報表編號、內容必填：由 VO 驗證
        AjDocumentDesignReqVO noId = saveReq(REPORT_CODE, codes("a"), "{}", SALES_JSON);
        noId.setReportId(null);
        assertEquals(1, validator.validate(noId).size());
        assertEquals(1, validator.validate(saveReq(REPORT_CODE, codes("a"), "{}", " ")).size());
        assertDoesNotThrow(() -> documentService.designDocument(saveReq(REPORT_CODE, codes(setCodes255), "{}", SALES_JSON)));
        // 按逗號拼接後總長度 ≤ 255
        String code127 = String.join("", Collections.nCopies(127, "b"));
        assertTrue(validator.validate(saveReq(REPORT_CODE, codes(code127, code127), "{}", SALES_JSON)).isEmpty());
        assertFalse(validator.validate(saveReq(REPORT_CODE, codes(code127, code127 + "b"), "{}", SALES_JSON)).isEmpty());
        // set_param ≤ 1024：只由儲存設計的 VO 按列長度驗證（預覽、匯出的 VO 是 8192），處理類不重複驗證
        String setParam1024 = "{\"a\":{\"k\":\"" + String.join("", Collections.nCopies(1024 - 14, "v")) + "\"}}";
        assertEquals(1024, setParam1024.length());
        assertTrue(validator.validate(saveReq(REPORT_CODE, codes("a"), setParam1024, SALES_JSON)).isEmpty());
        assertEquals(1, validator.validate(saveReq(REPORT_CODE, codes("a"), setParam1024 + " ", SALES_JSON)).size());
        assertDoesNotThrow(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), setParam1024, SALES_JSON, 1)));
        // 等於上限的儲存成功，內容原樣入庫
        assertEquals(setParam1024, selectReport(REPORT_CODE).getSetParam());
    }

    @Test
    public void testSaveExcel_contentOverColumnLimit_rejectedWithClearErrorCode() throws IOException {
        // mock 資料：登記報表
        insertReport(REPORT_CODE, "excel");
        int limit = (Integer) ReflectionTestUtils.getField(AjDocumentExcelHandler.class, "CONTENT_MAX_BYTES");
        assertEquals(16_777_215, limit, "content 列為 mediumtext（上游跟進 UP-08）");

        // 恰好到上限（ASCII）可以儲存：內容是最小的快照，工作表名稱補到上限
        String prefix = "{\"custom\":{\"ajFormat\":{\"type\":\"univer\",\"version\":1}},\"sheetOrder\":[\"a\"],\"sheets\":{\"a\":{\"name\":\"";
        String suffix = "\"}}}";
        String atLimit = prefix + StrUtil.repeat('x', limit - prefix.length() - suffix.length()) + suffix;
        assertEquals(limit, atLimit.getBytes(StandardCharsets.UTF_8).length);
        assertDoesNotThrow(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), "{}", atLimit)));
        assertEquals(snapshot(atLimit), selectReport(REPORT_CODE).getContent());

        // 超過 1 位元組：明確的錯誤碼
        String over = prefix + StrUtil.repeat('x', limit - prefix.length() - suffix.length() + 1) + suffix;
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), "{}", over, 1)),
                AJ_EXCEL_JSON_TOO_LARGE, limit + 1, limit);
        // 字元數不到上限，但 UTF-8 位元組數超限（中文 3 位元組）：按位元組判斷
        String chinese = prefix + StrUtil.repeat('中', limit / 3 + 1) + suffix;
        assertTrue(chinese.length() < limit);
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), "{}", chinese, 1)),
                AJ_EXCEL_JSON_TOO_LARGE, chinese.getBytes(StandardCharsets.UTF_8).length, limit);

        // 匯入：檔案不大（相同的文字在 xlsx 裡只存一份），轉出的快照超過上限時，匯入就報同一個錯誤，不等到儲存
        java.io.ByteArrayOutputStream xlsx = new java.io.ByteArrayOutputStream();
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            org.apache.poi.xssf.usermodel.XSSFSheet sheet = workbook.createSheet("大");
            String text = StrUtil.repeat('x', 30_000);
            for (int r = 0; r < 600; r++) {
                sheet.createRow(r).createCell(0).setCellValue(text);
            }
            workbook.write(xlsx);
        }
        assertTrue(xlsx.size() < limit / 10);
        ServiceException imported = assertThrows(ServiceException.class, () -> documentService.importDocument("excel", xlsx.toByteArray(), null));
        assertEquals(AJ_EXCEL_JSON_TOO_LARGE.getCode(), imported.getCode());
        // 已儲存的內容沒有被截斷或覆蓋
        assertEquals(snapshot(atLimit), selectReport(REPORT_CODE).getContent());
    }

    @Test
    public void testSaveExcel_largeStyledTemplate_overOldTextLimit_savedAndPreviewed() {
        // mock 資料：登記報表；600 行 × 5 列帶樣式的單元格，內容超過原 text 列的 65535 位元組（上游跟進 UP-08）
        insertReport(REPORT_CODE, "excel");
        StringBuilder cells = new StringBuilder();
        for (int r = 0; r < 600; r++) {
            for (int c = 0; c < 5; c++) {
                if (cells.length() > 0) {
                    cells.append(',');
                }
                cells.append("{\"r\":").append(r).append(",\"c\":").append(c).append(",\"v\":{\"v\":\"單元格").append(r).append('-').append(c)
                        .append("\",\"m\":\"單元格").append(r).append('-').append(c)
                        .append("\",\"bg\":\"#d9e1f2\",\"fc\":\"#1f4e79\",\"bl\":1,\"fs\":11,\"ht\":0,\"vt\":0,\"ct\":{\"fa\":\"@\",\"t\":\"s\"}}}");
            }
        }
        String content = "[{\"name\":\"大樣式\",\"config\":{\"columnlen\":{\"0\":120}},\"celldata\":[" + cells + "]}]";
        assertTrue(content.getBytes(StandardCharsets.UTF_8).length > 65535);

        // 呼叫：儲存、讀回、預覽
        assertEquals(1, documentService.designDocument(saveReq(REPORT_CODE, codes(), "{}", content)));
        assertEquals(snapshot(content), selectReport(REPORT_CODE).getContent(), "完整回顯，不截斷");
        Map<String, JSONObject> preview = cells(documentService.previewDocument(previewReq(REPORT_CODE, null)));

        // 斷言：全部單元格及樣式都在
        assertEquals(3000, preview.size());
        assertEquals("單元格599-4", value(preview, 599, 4));
        assertEquals("#d9e1f2", preview.get("599,4").getJSONObject("v").getString("bg"));
    }

    @Test
    public void testSaveExcel_setCodesValidatedAndRoundTripExact() {
        // mock 資料：登記報表
        insertReport(REPORT_CODE, "excel");
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        // 請求 VO 仍拒絕這些不規範的編碼（與設計器、資料集編碼的約束一致；庫裡已改存 JSON 陣列，不再因逗號切分丟資料）。
        // 空白（含只有全形空格）、首尾半形空白、首尾全形空格 / NBSP / BOM 等 Hutool 空白字元、含逗號、null
        for (String bad : new String[]{"", " ", "\u3000", " a", "a ", "\u3000a", "a\u3000", "a\u00a0", "\ufeffa", "a,b", null}) {
            assertFalse(validator.validate(saveReq(REPORT_CODE, codes("ok", bad), "{}", SALES_JSON)).isEmpty(), bad);
        }
        assertTrue(validator.validate(saveReq(REPORT_CODE, codes(), "{}", SALES_JSON)).isEmpty());

        // 編碼中間的全形空格、NBSP 原樣儲存、原樣讀出；庫裡是 JSON 字串陣列
        List<String> setCodes = codes("sa\u3000les", "de\u00a0pt", "a");
        assertTrue(validator.validate(saveReq(REPORT_CODE, setCodes, "{}", SALES_JSON)).isEmpty());
        Integer version = documentService.designDocument(saveReq(REPORT_CODE, setCodes, "{}", SALES_JSON));
        assertEquals(setCodes, selectReport(REPORT_CODE).getSetCodes());
        assertEquals(setCodes, JSON.parseArray(selectRawSetCodes(), String.class));

        // 不傳（null）：更新時不改動已儲存的編碼
        version = documentService.designDocument(saveReq(REPORT_CODE, null, "{}", SALES_JSON, version));
        assertEquals(setCodes, selectReport(REPORT_CODE).getSetCodes());
        // 空陣列：清空，庫裡存空陣列，讀出空列表
        documentService.designDocument(saveReq(REPORT_CODE, codes(), "{}", SALES_JSON, version));
        assertEquals(Collections.emptyList(), JSON.parseArray(selectRawSetCodes(), String.class));
        assertEquals(Collections.emptyList(), selectReport(REPORT_CODE).getSetCodes());
    }

    private String selectRawSetCodes() {
        return new JdbcTemplate(dataSource).queryForObject(
                "select \"set_codes\" from \"report_aj_report\" where \"code\" = ? and \"deleted\" = false", String.class, REPORT_CODE);
    }

    @Test
    public void testSaveExcel_resaveKeepsDisabledDataSetBinding() {
        // mock 資料：登記報表，儲存時已經帶著停用的資料集
        // 設計器重儲存時帶回已登記但停用（不可選）的資料集編碼和它的查詢引數：儲存不查資料集、不按狀態驗證，原樣登記
        insertReport(REPORT_CODE, "excel");
        String setParam = "{\"stopped\":{\"yr\":\"2024\"}}";
        Integer version = documentService.designDocument(saveReq(REPORT_CODE, codes("sales", "stopped"), setParam, SALES_JSON));

        // 呼叫：重儲存，帶回原版本號
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales", "stopped"), setParam, SALES_JSON, version));

        // 斷言：資料集編碼和引數原樣登記，儲存過程沒有查詢資料集
        AjDocumentDesignRespVO excel = documentService.getDocumentDesign(REPORT_CODE);
        assertEquals(codes("sales", "stopped"), excel.getSetCodes());
        assertEquals(setParam, excel.getSetParam());
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testSaveExcel_invalidContent_rejected() {
        // mock 資料：登記報表
        insertReport(REPORT_CODE, "excel");

        // 呼叫，並斷言異常：內容缺失、不是帶格式版本標記的 Univer 工作簿快照、setParam 不是物件都被拒絕，不落庫
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), "{}", null)), AJ_PARAM_REQUIRED, "報表內容");
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), "{}", "  ")), AJ_PARAM_REQUIRED, "報表內容");
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), "{}", "{\"not\":\"snapshot\"}")), AJ_EXCEL_JSON_INVALID);
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), "{}", "{broken")), AJ_EXCEL_JSON_INVALID);
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), "{}", "\"text\"")), AJ_EXCEL_JSON_INVALID);
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), "{}",
                "{\"custom\":{\"ajFormat\":{\"type\":\"univer\",\"version\":99}},\"sheetOrder\":[\"a\"],\"sheets\":{\"a\":{}}}")), AJ_EXCEL_JSON_INVALID);
        // 改造前的工作表陣列不是快照，同其他不是快照的內容一樣拒絕，沒有單獨的分支（上游跟進 AF.24）
        AjDocumentDesignReqVO legacy = saveReq(REPORT_CODE, codes("a"), "{}", "{}");
        legacy.setContent(SALES_JSON);
        assertServiceException(() -> documentService.designDocument(legacy), AJ_EXCEL_JSON_INVALID);
        legacy.setContent("[1,2]");
        assertServiceException(() -> documentService.designDocument(legacy), AJ_EXCEL_JSON_INVALID);
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("a"), "[1]", SALES_JSON)),
                AJ_EXCEL_SET_PARAM_INVALID, "不是 JSON 物件");
        assertFalse(Validation.buildDefaultValidatorFactory().getValidator() // 報表編碼必填由 VO 驗證
                .validate(saveReq(null, codes("a"), "{}", SALES_JSON)).isEmpty());
        assertEquals(0, countContentRows(REPORT_CODE));
    }

    // ========== preview ==========

    @Test
    public void testPreviewExcel_expandsDataSetIntoTheSavedWorkbook() {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();

        // 呼叫：請求不帶 setParam
        AjDocumentDesignRespVO preview = documentService.previewDocument(previewReq(REPORT_CODE, null));

        // 斷言：報表資訊、引數來源，以及傳給資料集 Service 的查詢引數
        assertEquals("銷售報表", preview.getReportName());
        assertEquals(REPORT_CODE, preview.getReportCode());
        assertEquals(codes("sales"), preview.getSetCodes());
        assertEquals(SET_PARAM, preview.getSetParam(), "請求沒帶引數時用庫裡儲存的 setParam");
        // 查詢引數按資料集編碼取出傳給資料集 Service
        verify(dataSetService, times(1)).getDataSetDataPage("sales", Collections.singletonMap("year", "2024"));

        // 斷言：佔位符行按資料展開，其餘單元格、合併資訊按位置下移
        Map<String, JSONObject> cells = cells(preview);
        // 第 0 行標題（合併）、第 1 行表頭保持原位
        assertEquals("銷售報表", value(cells, 0, 0));
        assertEquals("部門", value(cells, 1, 0));
        assertEquals("備註", value(cells, 1, 3));
        // 佔位符那一行按資料展開 3 行：2、3、4
        assertEquals("研發部", value(cells, 2, 0));
        assertEquals("研發部", value(cells, 3, 0));
        assertEquals("市場部", value(cells, 4, 0));
        assertEquals("張三", value(cells, 2, 1));
        assertEquals("李四", value(cells, 3, 1));
        assertEquals("王五", value(cells, 4, 1));
        assertEquals("1234.5", value(cells, 2, 2));
        assertEquals("2000", value(cells, 3, 2));
        assertEquals("876.25", value(cells, 4, 2));
        assertEquals("良好", value(cells, 2, 3));
        assertEquals("", value(cells, 3, 3)); // null 欄位展開為空串
        assertEquals("超額完成目標", value(cells, 4, 3));
        // 合計行每列各自下移 2 行：3 -> 5
        assertEquals("合計", value(cells, 5, 0));
        assertEquals("以上為統計資料", value(cells, 5, 3));
        assertEquals("=SUM(C3:C5)", cells.get("5,2").getJSONObject("v").getString("f"));
        // 合計公式按展開後的資料重算，替換設計器儲存的舊結果 0：1234.5 + 2000 + 876.25
        assertEquals("4,110.75", cells.get("5,2").getJSONObject("v").getString("m"));
        assertEquals(4110.75, cells.get("5,2").getJSONObject("v").getDoubleValue("v"), 0.0001);
        // 單元格總數：標題 1 + 表頭 4 + 資料 3 × 4 + 合計行 3 = 20（被合併覆蓋的單元格不輸出）
        assertEquals(20, cells.size());
        // 合併資訊：標題 0_0（跨 4 列），合計行下移後是 5_0（跨 2 列）
        JSONObject merge = sheets(preview.getContent()).getJSONObject(0).getJSONObject("config").getJSONObject("merge");
        assertEquals(new HashSet<>(Arrays.asList("0_0", "5_0")), merge.keySet());
        assertEquals(4, merge.getJSONObject("0_0").getIntValue("cs"));
        assertEquals(5, merge.getJSONObject("5_0").getIntValue("r"));
        assertEquals(2, merge.getJSONObject("5_0").getIntValue("cs"));
        assertEquals(5, cells.get("5,0").getJSONObject("v").getJSONObject("mc").getIntValue("r"));
        // 可直接渲染：沒有 $ref、二維 data 已去掉
        assertFalse(preview.getContent().contains("$ref"));
        assertFalse(sheets(preview.getContent()).getJSONObject(0).containsKey("data"));
        // 預覽不改庫裡儲存的內容
        assertEquals(snapshot(SALES_JSON), selectReport(REPORT_CODE).getContent());
    }

    @Test
    public void testPreviewExcel_requestSetParamOverridesSavedOne() {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();

        // 呼叫：請求帶 setParam
        AjDocumentDesignRespVO preview = documentService.previewDocument(previewReq(REPORT_CODE, "{\"sales\":{\"year\":\"2025\",\"dept\":\"R&D\"}}"));

        // 斷言：資料集收到的是請求裡的引數，返回的 setParam 也是請求的
        Map<String, Object> expected = new HashMap<>();
        expected.put("year", "2025");
        expected.put("dept", "R&D");
        verify(dataSetService).getDataSetDataPage("sales", expected);
        assertEquals("{\"sales\":{\"year\":\"2025\",\"dept\":\"R&D\"}}", preview.getSetParam());
    }

    @Test
    public void testPreviewExcel_lenientSetParam() {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();

        // 呼叫：同遷移前 fastjson 1.x API 的寬鬆解析，查詢引數的鍵不帶引號、單引號也可以
        documentService.previewDocument(previewReq(REPORT_CODE, "{sales:{month:'11'}}"));

        // 斷言：資料集收到解析後的引數
        verify(dataSetService).getDataSetDataPage("sales", Collections.singletonMap("month", "11"));
        // 呼叫，並斷言異常：寬鬆寫法不放寬結構驗證
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, "{sales:'x'}")),
                AJ_EXCEL_SET_PARAM_INVALID, "資料集 sales 的引數不是 JSON 物件");
    }

    @Test
    public void testPreviewExcel_requestBodyCannotChangeWorkbookOrDataSets() {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();
        // 準備引數
        // 請求體裡帶上別的資料集編碼、別的工作簿、報表型別：請求 VO 只有 reportCode、setParam、exportType，其他按未知欄位忽略
        AjDocumentPreviewReqVO reqVO = JsonUtils.parseObject("{\"reportCode\":\"" + REPORT_CODE + "\",\"setCodes\":[\"evil\"],"
                + "\"content\":\"[{\\\"celldata\\\":[{\\\"r\\\":0,\\\"c\\\":0,\\\"v\\\":{\\\"v\\\":\\\"#{evil.secret}\\\"}}]}]\","
                + "\"reportName\":\"偽造\",\"reportType\":\"word\",\"type\":\"word\"}", AjDocumentPreviewReqVO.class);

        // 呼叫
        AjDocumentDesignRespVO preview = documentService.previewDocument(reqVO);

        // 斷言：偽造的資料集沒有被查詢，資料集編碼、報表名稱、型別、內容都以庫裡為準
        verify(dataSetService, never()).getDataSetDataPage(eq("evil"), any());
        assertEquals(codes("sales"), preview.getSetCodes());
        assertEquals("銷售報表", preview.getReportName());
        assertEquals("excel", preview.getReportType());
        assertEquals("銷售報表", value(cells(preview), 0, 0));
    }

    @Test
    public void testPreviewExcel_invalidQueryParam_rejected() {
        // mock 資料：儲存銷售報表工作簿
        saveSales();

        // 呼叫，並斷言異常：查詢引數不是合法 JSON 或資料集引數不是物件
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, "not json")),
                AJ_EXCEL_SET_PARAM_INVALID, "不是合法的 JSON");
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, "{\"sales\":\"x\"}")),
                AJ_EXCEL_SET_PARAM_INVALID, "資料集 sales 的引數不是 JSON 物件");
        // 查詢引數 ≤ 8192：由 VO 驗證
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        assertTrue(validator.validate(previewReq(REPORT_CODE, String.join("", Collections.nCopies(8192, "a")))).isEmpty());
        assertFalse(validator.validate(previewReq(REPORT_CODE, String.join("", Collections.nCopies(8193, "a")))).isEmpty());
        // 斷言：引數非法時沒有取數
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testPreviewExcel_noContentOrNoReport_rejected() {
        // mock 資料：登記報表，還沒有 Excel 內容
        insertReport(REPORT_CODE, "excel");

        // 呼叫，並斷言異常：沒有內容、報表不存在、報表不是資料報表（大屏、列印範本按不存在處理）
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_EXCEL_CONTENT_NOT_EXISTS);
        assertServiceException(() -> documentService.previewDocument(previewReq("missing", null)), AJ_REPORT_NOT_EXISTS);
        insertReport("screen_1", "screen");
        assertServiceException(() -> documentService.previewDocument(previewReq("screen_1", null)), AJ_REPORT_NOT_EXISTS);
        insertReport("print_1", "print");
        assertServiceException(() -> documentService.previewDocument(previewReq("print_1", null)), AJ_REPORT_NOT_EXISTS);
    }

    // ========== export ==========

    @Test
    public void testExportExcel_xlsxReadBackWithPoi() throws IOException {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();
        // 準備引數：匯出 xlsx
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("excel");

        // 呼叫
        AjDocumentExportBO file = documentService.exportDocument(reqVO);

        // 斷言：檔名、型別，以及用 POI 讀回的 xlsx 內容、數值格式、公式、合併區域和列寬
        assertEquals(REPORT_CODE + ".xlsx", file.getFileName());
        assertEquals("application/octet-stream", file.getContentType());
        writeSample(file);
        try (XSSFWorkbook wb = readXlsx(file)) {
            assertEquals(1, wb.getNumberOfSheets());
            Sheet sheet = wb.getSheetAt(0);
            assertEquals("銷售報表", sheet.getSheetName());
            // 行列數：0..5 共 6 行，4 列
            assertEquals(5, sheet.getLastRowNum());
            assertEquals(4, sheet.getRow(1).getLastCellNum());
            // 中文
            assertEquals("銷售報表", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("張三", sheet.getRow(2).getCell(1).getStringCellValue());
            assertEquals("超額完成目標", sheet.getRow(4).getCell(3).getStringCellValue());
            assertEquals("合計", sheet.getRow(5).getCell(0).getStringCellValue());
            // 數字：資料集展開出來的數字文字，在“數值”格式的列裡寫成數值
            Cell amount = sheet.getRow(2).getCell(2);
            assertEquals(CellType.NUMERIC, amount.getCellType());
            assertEquals(1234.5, amount.getNumericCellValue(), 0.0001);
            assertEquals("#,##0.00", amount.getCellStyle().getDataFormatString());
            assertEquals(876.25, sheet.getRow(4).getCell(2).getNumericCellValue(), 0.0001);
            // 公式：POI 能計算 = 1234.5 + 2000 + 876.25
            Cell formula = sheet.getRow(5).getCell(2);
            assertEquals(CellType.FORMULA, formula.getCellType());
            assertEquals("SUM(C3:C5)", formula.getCellFormula());
            assertEquals(4110.75, wb.getCreationHelper().createFormulaEvaluator().evaluate(formula).getNumberValue(), 0.0001);
            // 合併區域：標題 A1:D1、合計 A6:B6
            List<String> merged = sheet.getMergedRegions().stream().map(CellRangeAddress::formatAsString).sorted().collect(Collectors.toList());
            assertEquals(Arrays.asList("A1:D1", "A6:B6"), merged);
            // 列寬
            assertEquals(160 * 32, sheet.getColumnWidth(3));
        }
    }

    /**
     * 純表格大表：表頭、兩列佔位符、頁尾；隱藏表頭（有內容）、資料與頁尾之間的空白行、頁尾之後的空白行（行號按 10001 行資料展開後的位置）
     */
    private static final String BIG_JSON = "[{\"name\":\"大表\",\"config\":{\"rowhidden\":{\"0\":0,\"10003\":0,\"20000\":0}},\"celldata\":["
            + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"姓名\",\"m\":\"姓名\"}},"
            + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"#{big.name}\",\"m\":\"#{big.name}\"}},"
            + "{\"r\":1,\"c\":1,\"v\":{\"v\":\"#{big.amount}\",\"m\":\"#{big.amount}\"}},"
            + "{\"r\":5,\"c\":0,\"v\":{\"v\":\"頁尾\",\"m\":\"頁尾\"}}"
            + "]}]";

    @Test
    public void testExportExcel_bigTable_streamingKeepsHiddenRows() throws IOException {
        // mock 資料：純表格大表；同一範本另存一份帶公式的（不能流式寫出）
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("big"), "{}", BIG_JSON));
        insertReport("excel_big_formula", "excel");
        documentService.designDocument(saveReq("excel_big_formula", codes("big"), "{}",
                BIG_JSON.replace("{\"r\":5,\"c\":0,", "{\"r\":5,\"c\":1,\"v\":{\"v\":0,\"f\":\"=SUM(B2:B2)\"}},{\"r\":5,\"c\":0,")));
        // mock 方法：10001 行，兩列共 20002 個單元格（大表迴歸：跨過多次刷盤）
        List<JSONObject> rows = new ArrayList<>();
        for (int i = 0; i < 10001; i++) {
            rows.add(row("name", "名稱" + i, "amount", i));
        }
        when(dataSetService.getDataSetDataPage(eq("big"), any())).thenReturn(new PageResult<>(rows, 0L));
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("excel");
        AjDocumentPreviewReqVO formulaReqVO = previewReq("excel_big_formula", null);
        formulaReqVO.setExportType("excel");

        // 呼叫
        try (XSSFWorkbook streamed = readXlsx(documentService.exportDocument(reqVO));
             XSSFWorkbook inMemory = readXlsx(documentService.exportDocument(formulaReqVO))) {
            for (XSSFWorkbook wb : Arrays.asList(streamed, inMemory)) {
                // 斷言：資料在第 2..10002 行，頁尾下移到 10005；隱藏行（有內容的表頭、空白夾行、頁尾之後的空白行）都在，不隱藏的空白行不建
                Sheet sheet = wb.getSheetAt(0);
                assertEquals("名稱10000", sheet.getRow(10001).getCell(0).getStringCellValue());
                assertEquals("頁尾", sheet.getRow(10005).getCell(0).getStringCellValue());
                assertTrue(sheet.getRow(0).getZeroHeight());
                assertTrue(sheet.getRow(10003).getZeroHeight());
                assertEquals(0, sheet.getRow(10003).getPhysicalNumberOfCells());
                assertTrue(sheet.getRow(20000).getZeroHeight());
                assertEquals(20000, sheet.getLastRowNum());
                assertNull(sheet.getRow(10004));
                assertNull(sheet.getRow(10006));
            }
            // 斷言：純表格走流式寫出（字串內聯）；帶公式的仍在記憶體裡寫出（共享字串），公式與快取值保留
            assertEquals(STCellType.INLINE_STR, ((XSSFCell) streamed.getSheetAt(0).getRow(1).getCell(0)).getCTCell().getT());
            assertEquals(STCellType.S, ((XSSFCell) inMemory.getSheetAt(0).getRow(1).getCell(0)).getCTCell().getT());
            Cell formula = inMemory.getSheetAt(0).getRow(10005).getCell(1);
            assertEquals("SUM(B2:B10002)", formula.getCellFormula());
            assertEquals(10000 * 10001 / 2.0, formula.getNumericCellValue(), 0.0001);
        }
    }

    @Test
    public void testExportExcel_smallPureTable_streamingByDefault() throws IOException {
        // mock 資料：純表格小表（表頭合併、邊框、數值格式）；同一範本另存一份帶公式的（不能流式寫出）
        String json = "[{\"name\":\"小表\",\"config\":{\"borderInfo\":[{\"rangeType\":\"range\",\"borderType\":\"border-all\","
                + "\"style\":1,\"range\":[{\"row\":[0,4],\"column\":[0,1]}]}]},\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"標題\",\"m\":\"標題\",\"mc\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":2}}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"mc\":{\"r\":0,\"c\":0}}},"
                + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"#{big.name}\",\"m\":\"#{big.name}\"}},"
                + "{\"r\":1,\"c\":1,\"v\":{\"v\":\"#{big.amount}\",\"m\":\"#{big.amount}\",\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"}}}"
                + "]}]";
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("big"), "{}", json));
        insertReport("excel_small_formula", "excel");
        documentService.designDocument(saveReq("excel_small_formula", codes("big"), "{}",
                json.substring(0, json.length() - "]}]".length()) + ",{\"r\":2,\"c\":1,\"v\":{\"v\":0,\"f\":\"=SUM(B2:B2)\"}}]}]"));
        // mock 方法：只有 3 行，遠少於原來 20000 個單元格的閾值
        when(dataSetService.getDataSetDataPage(eq("big"), any())).thenReturn(new PageResult<>(Arrays.asList(
                row("name", "甲", "amount", 1), row("name", "乙", "amount", 2), row("name", "丙", "amount", 3)), 0L));
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("excel");
        AjDocumentPreviewReqVO formulaReqVO = previewReq("excel_small_formula", null);
        formulaReqVO.setExportType("excel");

        // 呼叫
        try (XSSFWorkbook streamed = readXlsx(documentService.exportDocument(reqVO));
             XSSFWorkbook inMemory = readXlsx(documentService.exportDocument(formulaReqVO))) {
            // 斷言：小表同樣流式寫出（字串內聯）；帶公式的仍在記憶體裡寫出（共享字串），公式隨展開延伸
            assertEquals(STCellType.INLINE_STR, ((XSSFCell) streamed.getSheetAt(0).getRow(1).getCell(0)).getCTCell().getT());
            assertEquals(STCellType.S, ((XSSFCell) inMemory.getSheetAt(0).getRow(1).getCell(0)).getCTCell().getT());
            assertEquals("SUM(B2:B4)", inMemory.getSheetAt(0).getRow(4).getCell(1).getCellFormula());
            // 斷言：兩種寫出的值、數值格式、合併、邊框一致
            for (XSSFWorkbook wb : Arrays.asList(streamed, inMemory)) {
                Sheet sheet = wb.getSheetAt(0);
                assertEquals("丙", sheet.getRow(3).getCell(0).getStringCellValue());
                assertEquals(CellType.NUMERIC, sheet.getRow(2).getCell(1).getCellType());
                assertEquals("#,##0.00", sheet.getRow(2).getCell(1).getCellStyle().getDataFormatString());
                assertEquals(Collections.singletonList("A1:B1"), sheet.getMergedRegions().stream()
                        .map(CellRangeAddress::formatAsString).collect(Collectors.toList()));
                assertEquals(BorderStyle.THIN, sheet.getRow(3).getCell(1).getCellStyle().getBorderBottom());
            }
        }
    }

    @Test
    public void testExportExcel_pdf_chineseTextAndNumbers() throws IOException {
        // mock 資料：使用本機可用的中文字型，儲存銷售報表工作簿
        AjPdfSystemFontFinder finder = requireSystemFont();
        excelHandler.setFontFinder(finder);
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();
        // 準備引數：匯出 PDF
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("pdf");

        // 呼叫
        AjDocumentExportBO file = documentService.exportDocument(reqVO);

        // 斷言：檔名，PDF 文字含中文、千分位數字和算出的合計
        assertEquals(REPORT_CODE + ".pdf", file.getFileName());
        writeSample(file);
        try (PDDocument document = Loader.loadPDF(file.getContent())) {
            assertTrue(document.getNumberOfPages() >= 1);
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("銷售報表"), text);
            assertTrue(text.contains("張三") && text.contains("李四") && text.contains("王五"), text);
            assertTrue(text.contains("超額完成目標"), text);
            assertTrue(text.contains("1,234.50"), text);
            assertTrue(text.contains("4,110.75"), text); // 合計公式在 PDF 裡是算出來的
            assertTrue(text.contains("以上為統計資料"), text);
        }
    }

    @Test
    public void testExportExcel_pdfWithoutAnyChineseFont_throwsFontNotFound() {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();
        // 配置的字型路徑不存在，系統探測也返回空
        properties.getExcel().setPdfFontPath("/no/such/font.ttf");
        excelHandler.setFontFinder(Collections::emptyList);
        // 準備引數：匯出 PDF
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("pdf");

        // 呼叫，並斷言異常：PDF 找不到中文字型
        assertServiceException(() -> documentService.exportDocument(reqVO), AJ_EXCEL_PDF_FONT_NOT_FOUND);
        // xlsx 不受影響
        reqVO.setExportType("excel");
        assertEquals(REPORT_CODE + ".xlsx", documentService.exportDocument(reqVO).getFileName());
    }

    @Test
    public void testExportExcel_unsupportedExportType_rejected() {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);

        // 呼叫，並斷言異常：匯出型別為空或不支援
        reqVO.setExportType(null);
        assertServiceException(() -> documentService.exportDocument(reqVO), AJ_EXCEL_EXPORT_TYPE_UNSUPPORTED, (Object) null);
        reqVO.setExportType("gaea_template_pdf"); // 源 AJ-Report 的取值不再接受
        assertServiceException(() -> documentService.exportDocument(reqVO), AJ_EXCEL_EXPORT_TYPE_UNSUPPORTED, "gaea_template_pdf");
        verifyNoInteractions(dataSetService); // 型別不對時不取數
    }

    @Test
    public void testExportExcel_readOnly_noVersionOrCountChange() {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();
        // 準備：記錄匯出前的 Excel 和報表
        AjReportDO before = selectReport(REPORT_CODE);
        AjReportDO reportBefore = reportMapper.selectMetaByCode(REPORT_CODE);
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("excel");

        // 呼叫：後台匯出、匿名匯出、預覽各一次
        documentService.exportDocument(reqVO);
        documentService.exportDocumentForShare(id(REPORT_CODE), "excel", null, "excel");
        documentService.previewDocument(previewReq(REPORT_CODE, null));

        // 斷言
        // 匯出、預覽只讀：報表版本號和更新時間不變，設計器拿著原版本號仍能儲存；目前實現不累加報表下載次數
        AjReportDO after = selectReport(REPORT_CODE);
        assertEquals(before.getVersion(), after.getVersion());
        assertEquals(before.getUpdateTime(), after.getUpdateTime());
        AjReportDO reportAfter = reportMapper.selectMetaByCode(REPORT_CODE);
        assertEquals(reportBefore.getDownloadCount(), reportAfter.getDownloadCount());
        assertEquals(reportBefore.getVersion(), reportAfter.getVersion());
        assertEquals(before.getVersion() + 1, documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, SALES_JSON, before.getVersion())));
    }

    @Test
    public void testExportExcel_ignoresRowDatasFromRequest() throws IOException {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();
        // 準備引數
        // 舊前端（同源）匯出時還提交 rowDatas、content：請求 VO 沒有這兩個欄位，按未知欄位忽略；工作簿只取庫裡儲存的
        AjDocumentPreviewReqVO reqVO = JsonUtils.parseObject("{\"reportCode\":\"" + REPORT_CODE + "\",\"exportType\":\"excel\","
                + "\"rowDatas\":\"{\\\"0\\\":[{\\\"v\\\":\\\"偽造\\\"}]}\",\"content\":\"[{\\\"name\\\":\\\"偽造\\\"}]\"}", AjDocumentPreviewReqVO.class);

        // 呼叫，並斷言：匯出的工作簿取庫裡儲存的，忽略請求裡的偽造內容
        try (XSSFWorkbook wb = readXlsx(documentService.exportDocument(reqVO))) {
            assertEquals("銷售報表", wb.getSheetName(0));
            assertEquals("張三", wb.getSheetAt(0).getRow(2).getCell(1).getStringCellValue());
        }
    }

    @Test
    public void testExportExcel_adminAndShareSameFiles() throws IOException {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();
        // 準備引數：後台、匿名使用同一個查詢引數
        String setParam = "{\"sales\":{\"year\":\"2030\"}}";
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, setParam);

        // xlsx：後台與匿名都按儲存的範本和請求的查詢引數在服務端生成，單元格內容、樣式格式、合併區域一致
        reqVO.setExportType("excel");
        try (XSSFWorkbook admin = readXlsx(documentService.exportDocument(reqVO));
             XSSFWorkbook share = readXlsx(documentService.exportDocumentForShare(id(REPORT_CODE), "excel", setParam, "excel"))) {
            List<String> adminCells = cellTexts(admin);
            assertTrue(adminCells.contains("C3=1234.5|#,##0.00"), adminCells.toString());
            assertEquals(adminCells, cellTexts(share));
            assertEquals(admin.getSheetAt(0).getMergedRegions(), share.getSheetAt(0).getMergedRegions());
        }

        // PDF：兩邊的文字一致
        excelHandler.setFontFinder(requireSystemFont());
        reqVO.setExportType("pdf");
        try (PDDocument admin = Loader.loadPDF(documentService.exportDocument(reqVO).getContent());
             PDDocument share = Loader.loadPDF(documentService.exportDocumentForShare(id(REPORT_CODE), "excel", setParam, "pdf").getContent())) {
            String adminText = new PDFTextStripper().getText(admin);
            assertTrue(adminText.contains("銷售報表"), adminText);
            assertEquals(adminText, new PDFTextStripper().getText(share));
        }
        // 斷言：後台、匿名各匯出 xlsx、PDF，共取數 4 次，引數相同
        verify(dataSetService, times(4)).getDataSetDataPage("sales", Collections.singletonMap("year", "2030"));
    }

    @Test
    public void testExportExcel_word_adminAndShareSameDocx() throws IOException {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();
        // 準備引數：後台、匿名使用同一個查詢引數，匯出 Word
        String setParam = "{\"sales\":{\"year\":\"2030\"}}";
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, setParam);
        reqVO.setExportType("word");

        // 呼叫
        AjDocumentExportBO admin = documentService.exportDocument(reqVO);
        AjDocumentExportBO share = documentService.exportDocumentForShare(id(REPORT_CODE), "excel", setParam, "word");

        // 斷言：檔名、Content-Type
        assertEquals(REPORT_CODE + ".docx", admin.getFileName());
        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document", admin.getContentType());
        writeSample(admin);
        try (XWPFDocument adminDoc = new XWPFDocument(new ByteArrayInputStream(admin.getContent()));
             XWPFDocument shareDoc = new XWPFDocument(new ByteArrayInputStream(share.getContent()))) {
            // 第一個工作表寫成一張可編輯的表格：標題跨 4 列，展開後的資料、千分位數字、算出的合計
            assertEquals(1, adminDoc.getTables().size());
            XWPFTable table = adminDoc.getTables().get(0);
            assertEquals(BigInteger.valueOf(4), table.getRow(0).getCell(0).getCTTc().getTcPr().getGridSpan().getVal());
            assertEquals("銷售報表", table.getRow(0).getCell(0).getText());
            String text = table.getText();
            assertTrue(text.contains("張三") && text.contains("李四") && text.contains("王五"), text);
            assertTrue(text.contains("1,234.50"), text);
            assertTrue(text.contains("4,110.75"), text); // 合計公式在 Word 裡是算出來的
            assertTrue(text.contains("以上為統計資料"), text);
            // 後台與匿名的內容一致
            assertEquals(text, shareDoc.getTables().get(0).getText());
        }
        // 斷言：後台、匿名各取數一次，引數相同
        verify(dataSetService, times(2)).getDataSetDataPage("sales", Collections.singletonMap("year", "2030"));
    }

    /**
     * 公式範本：A2 是金額佔位符（向下展開），C1 合計、C2 計數是帶設計器舊結果的公式，不在展開的列上，範圍是範本裡的 A2:A20，
     * 展開後隨 A 列擴充套件的行數延伸（上游跟進 UP-30）
     */
    private static final String FORMULA_JSON = "[{\"name\":\"公式\",\"celldata\":["
            + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"金額\",\"m\":\"金額\"}},"
            + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"#{sales.amount}\",\"m\":\"#{sales.amount}\",\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"}}},"
            + "{\"r\":0,\"c\":2,\"v\":{\"v\":0,\"m\":\"0.00\",\"f\":\"=SUM(A2:A20)\",\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"}}},"
            + "{\"r\":1,\"c\":2,\"v\":{\"v\":\"#VALUE!\",\"m\":\"#VALUE!\",\"f\":\"=COUNT(A2:A20)\",\"ct\":{\"fa\":\"General\",\"t\":\"e\"}}}"
            + "]}]";

    @Test
    public void testPreviewAndExport_formulaSameResult_rowCountChanges() throws IOException {
        // mock 資料：儲存公式範本，登記資料集 sales（匿名分享可用）
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, FORMULA_JSON));
        // mock 方法：2024 年 3 行，2025 年 1 行
        when(dataSetService.getDataSetDataPage(eq("sales"), eq(Collections.singletonMap("year", "2024"))))
                .thenReturn(new PageResult<>(Arrays.asList(row("amount", "1234.5"), row("amount", "2000"),
                        row("amount", "876.25")), 0L));
        when(dataSetService.getDataSetDataPage(eq("sales"), eq(Collections.singletonMap("year", "2025"))))
                .thenReturn(new PageResult<>(Collections.singletonList(row("amount", "100")), 0L));
        AjPdfSystemFontFinder finder = requireSystemFont();
        excelHandler.setFontFinder(finder);

        // 同一個顯式查詢引數下，後台、匿名預覽與 xlsx、PDF 顯示同一個結果；行數變化後結果跟著變，區間隨展開延伸
        String[][] cases = {{"2024", "4,110.75", "3", "=SUM(A2:A22)"}, {"2025", "100.00", "1", "=SUM(A2:A20)"}};
        for (String[] item : cases) {
            String setParam = "{\"sales\":{\"year\":\"" + item[0] + "\"}}";
            // 呼叫：後台、匿名預覽
            Map<String, JSONObject> admin = cells(documentService.previewDocument(previewReq(REPORT_CODE, setParam)));
            Map<String, JSONObject> share = cells(documentService.previewDocumentForShare(id(REPORT_CODE), "excel", setParam));
            // 斷言：預覽按展開後的資料重算，替換舊結果；公式保留；後台與匿名一致
            assertEquals(item[1], admin.get("0,2").getJSONObject("v").getString("m"), item[0]);
            assertEquals(item[2], admin.get("1,2").getJSONObject("v").getString("m"), item[0]);
            assertEquals("n", admin.get("1,2").getJSONObject("v").getJSONObject("ct").getString("t"));
            assertEquals(item[3], admin.get("0,2").getJSONObject("v").getString("f"));
            assertEquals(admin.toString(), share.toString());

            // 呼叫：同一個查詢引數匯出 xlsx；斷言：快取值顯示與預覽一致
            AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, setParam);
            reqVO.setExportType("excel");
            try (XSSFWorkbook wb = readXlsx(documentService.exportDocument(reqVO))) {
                DataFormatter formatter = new DataFormatter(Locale.CHINA);
                formatter.setUseCachedValuesForFormulaCells(true);
                assertEquals(item[1], formatter.formatCellValue(wb.getSheetAt(0).getRow(0).getCell(2)));
                assertEquals(item[2], formatter.formatCellValue(wb.getSheetAt(0).getRow(1).getCell(2)));
            }
            // 呼叫：同一個查詢引數匯出 PDF（後台、匿名）；斷言：文字含預覽的結果
            reqVO.setExportType("pdf");
            try (PDDocument pdf = Loader.loadPDF(documentService.exportDocument(reqVO).getContent());
                 PDDocument sharePdf = Loader.loadPDF(documentService.exportDocumentForShare(id(REPORT_CODE), "excel", setParam,
                         "pdf").getContent())) {
                String text = new PDFTextStripper().getText(pdf);
                assertTrue(text.contains(item[1]), text);
                assertEquals(text, new PDFTextStripper().getText(sharePdf));
            }
        }
    }

    /**
     * 沒有 v.v 的兩段富文字合併在 A1:B1（被覆蓋的 B1 帶隱藏值、背景色和格式），C1 用 LEN 引用 A1
     */
    private static final String RICH_TEXT_FORMULA_JSON = "[{\"name\":\"富文字\",\"config\":{\"merge\":{\"0_0\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":2}}},"
            + "\"celldata\":["
            + "{\"r\":0,\"c\":0,\"v\":{\"ct\":{\"fa\":\"General\",\"t\":\"inlineStr\",\"s\":[{\"v\":\"富文字\",\"bl\":1},"
            + "{\"v\":\"第二段\",\"fc\":\"#ff0000\"}]},\"mc\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":2}}},"
            + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"隱藏\",\"m\":\"隱藏\",\"bg\":\"#00ff00\",\"ct\":{\"fa\":\"General\",\"t\":\"g\"},"
            + "\"mc\":{\"r\":0,\"c\":0}}},"
            + "{\"r\":0,\"c\":2,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=LEN(A1)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}}"
            + "]}]";

    @Test
    public void testPreviewAndExport_richTextWithoutValue_formulaUsesFullText() throws IOException {
        // mock 資料：儲存富文字、LEN 公式的工作簿
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), "{}", RICH_TEXT_FORMULA_JSON));
        AjPdfSystemFontFinder finder = requireSystemFont();
        excelHandler.setFontFinder(finder);

        // 呼叫：後台、匿名預覽
        AjDocumentDesignRespVO adminResp = documentService.previewDocument(previewReq(REPORT_CODE, null));
        Map<String, JSONObject> admin = cells(adminResp);
        Map<String, JSONObject> share = cells(documentService.previewDocumentForShare(id(REPORT_CODE), "excel", null));
        // 斷言：LEN 按兩段拼成的 6 個字計算；富文字單元格不補 v.v，兩段原樣；後台與匿名一致
        assertEquals("6", admin.get("0,2").getJSONObject("v").getString("m"));
        JSONObject a1 = admin.get("0,0").getJSONObject("v");
        assertFalse(a1.containsKey("v"), a1.toJSONString());
        assertEquals(JSON.parseArray("[{\"v\":\"富文字\",\"bl\":1},{\"v\":\"第二段\",\"fc\":\"#ff0000\"}]"),
                a1.getJSONObject("ct").getJSONArray("s"));
        // 斷言：被覆蓋的 B1 原樣輸出，合併定義完整
        assertEquals("隱藏", admin.get("0,1").getJSONObject("v").getString("v"));
        assertEquals(JSON.parseObject("{\"0_0\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":2}}"),
                sheets(adminResp.getContent()).getJSONObject(0).getJSONObject("config").getJSONObject("merge"));
        assertEquals(admin.toString(), share.toString());

        // 呼叫：匯出 xlsx；斷言：完整文字、公式快取值、合併
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("excel");
        try (XSSFWorkbook wb = readXlsx(documentService.exportDocument(reqVO))) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals("富文字第二段", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals(6, sheet.getRow(0).getCell(2).getNumericCellValue());
            assertEquals("A1:B1", sheet.getMergedRegion(0).formatAsString());
        }
        // 呼叫：匯出 PDF（後台、匿名）；斷言：完整文字，不含被覆蓋格子的隱藏值
        reqVO.setExportType("pdf");
        try (PDDocument pdf = Loader.loadPDF(documentService.exportDocument(reqVO).getContent());
             PDDocument sharePdf = Loader.loadPDF(documentService.exportDocumentForShare(id(REPORT_CODE), "excel", null,
                     "pdf").getContent())) {
            String text = new PDFTextStripper().getText(pdf);
            assertTrue(text.contains("富文字第二段"), text);
            assertTrue(text.contains("6"), text);
            assertFalse(text.contains("隱藏"), text);
            assertEquals(text, new PDFTextStripper().getText(sharePdf));
        }
    }

    /**
     * 單元格換行（上游 ICC9BM、ICCAAJ）：A 列未設 tb、B 列 tb 為 1（溢位，作者有意不換行），按資料集展開
     */
    private static final String LINE_BREAK_JSON = "[{\"name\":\"換行\",\"celldata\":["
            + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"說明\",\"m\":\"說明\"}},"
            + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"#{sales.note}\",\"m\":\"#{sales.note}\"}},"
            + "{\"r\":1,\"c\":1,\"v\":{\"v\":\"#{sales.note}\",\"m\":\"#{sales.note}\",\"tb\":\"1\"}}"
            + "]}]";

    @Test
    public void testPreviewAndExport_lineBreaks_crlfLoneCrAndNoWrap() throws IOException {
        // mock 資料：儲存範本；sales 返回 CRLF、單獨 CR、單行三種備註
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), "{}", LINE_BREAK_JSON));
        when(dataSetService.getDataSetDataPage(eq("sales"), any())).thenReturn(new PageResult<>(Arrays.asList(
                row("note", "上行\r\n下行"), row("note", "左段\r右段"), row("note", "單行")), 0L));
        AjPdfSystemFontFinder finder = requireSystemFont();
        excelHandler.setFontFinder(finder);

        // 呼叫：後台、匿名預覽
        AjDocumentDesignRespVO adminResp = documentService.previewDocument(previewReq(REPORT_CODE, null));
        Map<String, JSONObject> admin = cells(adminResp);
        // 斷言：A 列帶換行的轉成一段富文字（換行統一為 \r\n）；單行的、B 列（tb 為 1）不轉。
        // 快照裡富文字是單元格的 p 文件，文字就在各段裡，單元格不再另帶值（上游跟進 AF.24）
        JSONObject a2 = admin.get("1,0").getJSONObject("v");
        assertEquals("上行\r\n下行", a2.getJSONObject("ct").getJSONArray("s").getJSONObject(0).getString("v"));
        assertEquals("inlineStr", a2.getJSONObject("ct").getString("t"));
        assertEquals("@", a2.getJSONObject("ct").getString("fa"));
        JSONObject a3 = admin.get("2,0").getJSONObject("v");
        assertEquals("左段\r\n右段", a3.getJSONObject("ct").getJSONArray("s").getJSONObject(0).getString("v"));
        assertEquals("g", admin.get("3,0").getJSONObject("v").getJSONObject("ct").getString("t"));
        assertEquals("單行", admin.get("3,0").getJSONObject("v").getString("v"));
        assertEquals("g", admin.get("1,1").getJSONObject("v").getJSONObject("ct").getString("t"));
        assertEquals("上行\r\n下行", admin.get("1,1").getJSONObject("v").getString("v"));
        // 斷言：帶換行的兩行撐高到兩行文字的高度，單行的不變；後台與匿名一致；預覽不改庫裡儲存的範本
        JSONObject rowLen = sheets(adminResp.getContent()).getJSONObject(0).getJSONObject("config").getJSONObject("rowlen");
        assertEquals(new HashSet<>(Arrays.asList("1", "2")), rowLen.keySet());
        assertTrue(rowLen.getIntValue("1") > 19 && rowLen.getIntValue("1") == rowLen.getIntValue("2"), rowLen.toJSONString());
        assertEquals(adminResp.getContent(), documentService.previewDocumentForShare(id(REPORT_CODE), "excel", null).getContent());
        assertEquals(snapshot(LINE_BREAK_JSON), selectReport(REPORT_CODE).getContent());

        // 呼叫：匯出 xlsx；斷言：值原樣，A 列自動換行，B 列（tb 為 1）不換行
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("excel");
        try (XSSFWorkbook wb = readXlsx(documentService.exportDocument(reqVO))) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals("上行\r\n下行", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("左段\r右段", sheet.getRow(2).getCell(0).getStringCellValue());
            assertTrue(sheet.getRow(1).getCell(0).getCellStyle().getWrapText());
            assertTrue(sheet.getRow(2).getCell(0).getCellStyle().getWrapText());
            assertFalse(sheet.getRow(3).getCell(0).getCellStyle().getWrapText());
            assertFalse(sheet.getRow(1).getCell(1).getCellStyle().getWrapText());
        }
        // 呼叫：匯出 PDF；斷言：CRLF、單獨 CR 都分成兩行
        reqVO.setExportType("pdf");
        try (PDDocument pdf = Loader.loadPDF(documentService.exportDocument(reqVO).getContent())) {
            List<org.apache.pdfbox.text.TextPosition> glyphs = glyphs(pdf);
            assertTrue(find(glyphs, "下行").get(0).getYDirAdj() > find(glyphs, "上行").get(0).getYDirAdj());
            assertTrue(find(glyphs, "右段").get(0).getYDirAdj() > find(glyphs, "左段").get(0).getYDirAdj());
        }
    }

    /**
     * 200 行的範本（上游跟進 UP-27）：A1:C1 標題合併；A2 姓名佔位符每行合併 2 行（A2:A3）、B2 金額佔位符；
     * D 列是不擴充套件的固定區（D2、D151）；B198 是公式，對金額求和、對姓名計數；
     * 最後兩行 A199:B200 是「合計」合併（被覆蓋格沒有值），範本的末行就是它的末行
     */
    private static final String TALL_TEMPLATE_JSON = "[{\"name\":\"擴行\",\"row\":200,\"column\":10,\"config\":{\"merge\":{"
            + "\"0_0\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":3},\"1_0\":{\"r\":1,\"c\":0,\"rs\":2,\"cs\":1},"
            + "\"198_0\":{\"r\":198,\"c\":0,\"rs\":2,\"cs\":2}}},\"celldata\":["
            + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"標題\",\"m\":\"標題\",\"mc\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":3}}},"
            + "{\"r\":0,\"c\":1,\"v\":{\"mc\":{\"r\":0,\"c\":0}}},{\"r\":0,\"c\":2,\"v\":{\"mc\":{\"r\":0,\"c\":0}}},"
            + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"#{sales.name}\",\"m\":\"#{sales.name}\",\"mc\":{\"r\":1,\"c\":0,\"rs\":2,\"cs\":1}}},"
            + "{\"r\":1,\"c\":1,\"v\":{\"v\":\"#{sales.amount}\",\"m\":\"#{sales.amount}\"}},"
            + "{\"r\":1,\"c\":3,\"v\":{\"v\":\"固定區\",\"m\":\"固定區\"}},"
            + "{\"r\":2,\"c\":0,\"v\":{\"mc\":{\"r\":1,\"c\":0}}},"
            + "{\"r\":150,\"c\":3,\"v\":{\"v\":\"固定151\",\"m\":\"固定151\"}},"
            + "{\"r\":197,\"c\":1,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=SUM(B2:B2)+COUNTA(A2:A3)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
            + "{\"r\":198,\"c\":0,\"v\":{\"v\":\"合計\",\"m\":\"合計\",\"mc\":{\"r\":198,\"c\":0,\"rs\":2,\"cs\":2}}},"
            + "{\"r\":198,\"c\":1,\"v\":{\"mc\":{\"r\":198,\"c\":0}}},{\"r\":199,\"c\":0,\"v\":{\"mc\":{\"r\":198,\"c\":0}}},"
            + "{\"r\":199,\"c\":1,\"v\":{\"mc\":{\"r\":198,\"c\":0}}}"
            + "]}]";

    @Test
    public void testPreviewAndExport_expandBeyondTemplateRows_rowCountCoversMerges() throws IOException {
        // mock 資料：儲存 200 行的範本；sales 返回 150 行，A 列每行佔 2 行，展開後超過範本的行數
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), "{}", TALL_TEMPLATE_JSON));
        List<JSONObject> rows = new ArrayList<>();
        for (int i = 1; i <= 150; i++) {
            rows.add(row("name", "姓名" + i, "amount", i));
        }
        when(dataSetService.getDataSetDataPage(eq("sales"), any())).thenReturn(new PageResult<>(rows, 0L));

        // 呼叫：後台、匿名預覽
        AjDocumentDesignRespVO adminResp = documentService.previewDocument(previewReq(REPORT_CODE, null));
        AjDocumentDesignRespVO shareResp = documentService.previewDocumentForShare(id(REPORT_CODE), "excel", null);
        JSONObject sheet = sheets(adminResp.getContent()).getJSONObject(0);
        Map<String, JSONObject> cells = cells(adminResp);
        // 斷言：A 列按源的規則擴充套件 2 * 150 - 1 = 299 行，末行資料合併在 A300:A301，合計下移到 A498:B499
        assertEquals("姓名150", value(cells, 299, 0));
        assertEquals("150", value(cells, 150, 1));
        assertEquals("合計", value(cells, 497, 0));
        JSONObject merge = sheet.getJSONObject("config").getJSONObject("merge");
        assertEquals(JSON.parseObject("{\"r\":299,\"c\":0,\"rs\":2,\"cs\":1}"), merge.getJSONObject("299_0"));
        assertEquals(JSON.parseObject("{\"r\":497,\"c\":0,\"rs\":2,\"cs\":2}"), merge.getJSONObject("497_0"));
        assertEquals(JSON.parseObject("{\"r\":0,\"c\":0,\"rs\":1,\"cs\":3}"), merge.getJSONObject("0_0"));
        // 斷言：不擴充套件的固定區原位不動
        assertEquals("固定區", value(cells, 1, 3));
        assertEquals("固定151", value(cells, 150, 3));
        // 斷言：B198 的公式隨 B 列下移 149 行到 B347（超過範本的 200 行），區間延伸到展開後的末行（A 列跨過第 200 行到 A301），
        // 按展開後的資料重算：1 + … + 150 = 11325，姓名 150 個
        JSONObject formula = cells.get("346,1").getJSONObject("v");
        assertEquals("=SUM(B2:B151)+COUNTA(A2:A301)", formula.getString("f"));
        assertEquals("11475", formula.getString("m"));
        // 斷言：工作表行數擴到合計合併的末行（第 499 行），所有單元格、合併都落在行數之內；列數不變
        assertEquals(499, sheet.getIntValue("row"));
        assertEquals(10, sheet.getIntValue("column"));
        for (JSONObject cell : cells.values()) {
            assertTrue(cell.getIntValue("r") < 499, cell.toJSONString());
        }
        for (Object item : merge.values()) {
            JSONObject mc = (JSONObject) item;
            assertTrue(mc.getIntValue("r") + mc.getIntValue("rs") <= 499, mc.toJSONString());
        }
        // 斷言：後台、匿名一致
        assertEquals(adminResp.getContent(), shareResp.getContent());

        // 呼叫：匯出 xlsx；斷言：單元格、合併區域與預覽的位置一致，公式與預覽的公式、顯示結果一致
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("excel");
        try (XSSFWorkbook wb = readXlsx(documentService.exportDocument(reqVO))) {
            Sheet xlsx = wb.getSheetAt(0);
            DataFormatter formatter = new DataFormatter(Locale.CHINA);
            formatter.setUseCachedValuesForFormulaCells(true);
            for (JSONObject cell : cells.values()) {
                String text = cell.getJSONObject("v").getString("v");
                if (text != null && !cell.getJSONObject("v").containsKey("f")) {
                    assertEquals(text, formatter.formatCellValue(
                            xlsx.getRow(cell.getIntValue("r")).getCell(cell.getIntValue("c"))), cell.toJSONString());
                }
            }
            Cell formulaCell = xlsx.getRow(346).getCell(1);
            assertEquals("SUM(B2:B151)+COUNTA(A2:A301)", formulaCell.getCellFormula());
            assertEquals(11475, formulaCell.getNumericCellValue());
            assertEquals(formula.getString("m"), formatter.formatCellValue(formulaCell));
            Set<String> regions = new HashSet<>();
            xlsx.getMergedRegions().forEach(region -> regions.add(region.formatAsString()));
            assertTrue(regions.contains("A1:C1"), regions.toString());
            assertTrue(regions.contains("A300:A301"), regions.toString());
            assertTrue(regions.contains("A498:B499"), regions.toString());
            assertEquals(merge.size(), regions.size());
            assertEquals("合計", xlsx.getRow(497).getCell(0).getStringCellValue());
        }
    }

    /**
     * 各工作表的單元格：座標=值|數字格式
     */
    private static List<String> cellTexts(XSSFWorkbook wb) {
        List<String> cells = new ArrayList<>();
        for (Sheet sheet : wb) {
            for (org.apache.poi.ss.usermodel.Row row : sheet) {
                for (Cell cell : row) {
                    String value = cell.getCellType() == CellType.NUMERIC ? String.valueOf(cell.getNumericCellValue())
                            : cell.getCellType() == CellType.FORMULA ? "=" + cell.getCellFormula() : cell.toString();
                    cells.add(cell.getAddress().formatAsString() + "=" + value + "|" + cell.getCellStyle().getDataFormatString());
                }
            }
        }
        return cells;
    }

    @Test
    public void testPreviewExcel_manyCells_adminAndShareNotLimited() {
        // mock 資料：儲存只有一個佔位符的工作簿
        // 一個資料集返回 500001 行（原匿名分享單元格數上限 + 1）：管理後台、匿名分享都同源，不限制單元格數
        insertReport(REPORT_CODE, "excel");
        String json = "[{\"name\":\"s\",\"celldata\":[{\"r\":0,\"c\":0,\"v\":{\"v\":\"#{sales.name}\"}}]}]";
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), "{}", json));
        int rows = 500_001;
        // mock 方法：資料集返回 500001 行
        when(dataSetService.getDataSetDataPage(eq("sales"), any())).thenReturn(
                new PageResult<>(Collections.nCopies(rows, row("name", "張三")), 0L));

        // 呼叫：管理端預覽
        AjDocumentDesignRespVO admin = documentService.previewDocument(previewReq(REPORT_CODE, null));

        // 斷言：不限制單元格數
        assertEquals(rows, sheets(admin.getContent()).getJSONObject(0).getJSONArray("celldata").size());
        // 呼叫，並斷言：匿名分享預覽同樣不限制
        AjDocumentDesignRespVO share = documentService.previewDocumentForShare(id(REPORT_CODE), "excel", null);
        assertEquals(rows, sheets(share.getContent()).getJSONObject(0).getJSONArray("celldata").size());
    }

    /**
     * 同源 preview：空白單元格、合併單元格按源的實際輸出，管理後台、匿名分享相同（源固定為 0 的 total 欄位已去掉）。
     * 夾具與期望值見 AjExcelSheetExpanderTest#testExpand_blankAndMergeCells_sameAsSourceJar（期望值由源 jar 展開得到）；
     * 唯一差異：無值但有樣式的單元格、無值的合併起始格按靜態輸出（AjExcelSheetExpander 類註解的差異 3），期望值在源 jar 輸出上補這幾個單元格
     */
    @Test
    public void testPreviewExcel_totalZeroAndBlankCells_sameAsSource() {
        // 1. 有資料：帶空白、合併邊界的夾具
        // mock 資料：儲存帶空白、合併邊界的工作簿
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), "{\"sales\":{\"region\":\"華南\"}}",
                resource("preview-blank-cells.json")));
        // mock 方法：資料集返回 3 行
        when(dataSetService.getDataSetDataPage(eq("sales"), any())).thenReturn(new PageResult<>(Arrays.asList(
                row("name", "張三", "note", "  "), row("name", "\u00a0", "note", null), row("name", "王五", "note", "超額")), 0L));
        // 呼叫，並斷言：管理預覽、匿名預覽都與源 jar 展開的期望一致
        JSONArray expected = JSON.parseArray(resource("preview-blank-cells-source-expanded.json"));
        // 源 jar 輸出之外的單元格：(1,0)、(1,1) 只有樣式，(2,0) 是無值的合併起始格（同時登記 2_0），
        // (6,1) 只有樣式，所在列被第 5 行的動態單元格擴充套件 2 行後下移到 (8,1)；按 celldata 的處理順序插入
        JSONObject sheet0 = expected.getJSONObject(0);
        JSONArray cells0 = sheet0.getJSONArray("celldata");
        cells0.add(1, JSON.parseObject("{\"r\":1,\"c\":0,\"v\":{\"bg\":\"#ffe599\",\"bl\":1}}"));
        cells0.add(2, JSON.parseObject("{\"r\":1,\"c\":1,\"v\":{\"v\":\"\",\"m\":\"\",\"bg\":\"#ff0000\"}}"));
        cells0.add(4, JSON.parseObject("{\"r\":2,\"c\":0,\"v\":{\"bg\":\"#cccccc\",\"mc\":{\"r\":2,\"c\":0,\"rs\":2,\"cs\":2}}}"));
        cells0.add(JSON.parseObject("{\"r\":8,\"c\":1,\"v\":{\"bg\":\"#eeeeee\"}}"));
        sheet0.getJSONObject("config").getJSONObject("merge").put("2_0", JSON.parseObject("{\"r\":2,\"c\":0,\"rs\":2,\"cs\":2}"));
        for (boolean share : new boolean[]{false, true}) {
            AjDocumentDesignRespVO preview = share ? documentService.previewDocumentForShare(id(REPORT_CODE), "excel", null)
                    : documentService.previewDocument(previewReq(REPORT_CODE, null));
            String message = share ? "匿名預覽" : "管理預覽";
            // 按 JSON 物件比較，不受鍵順序影響
            assertEquals(com.alibaba.fastjson2.JSON.parseObject(previewSnapshot(expected)),
                    com.alibaba.fastjson2.JSON.parseObject(preview.getContent()), message);
        }

        // 2. 靜態：沒有佔位符，不取數
        // mock 資料：儲存沒有佔位符的靜態工作簿
        insertReport("excel_static", "excel");
        documentService.designDocument(saveReq("excel_static", codes(), "{}", "[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"靜態\"}},{\"r\":0,\"c\":1,\"v\":{\"bg\":\"#ff0000\"}}]}]"));
        clearInvocations(dataSetService);
        // 呼叫，並斷言：管理預覽、匿名預覽的單元格原樣輸出（只有背景色的 (0,1) 也輸出），沒有取數
        for (boolean share : new boolean[]{false, true}) {
            AjDocumentDesignRespVO preview = share ? documentService.previewDocumentForShare(id("excel_static"), "excel", null)
                    : documentService.previewDocument(previewReq("excel_static", null));
            assertEquals(2, sheets(preview.getContent()).getJSONObject(0).getJSONArray("celldata").size());
        }
        verifyNoInteractions(dataSetService);
    }

    private static String resource(String name) throws IllegalStateException {
        try (java.io.InputStream in = AjDocumentExcelTest.class.getResourceAsStream("/ajreport/excel/" + name)) {
            assertNotNull(in, name);
            return new String(IoUtil.readBytes(in), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    // ========== 登入入口的檢視許可權（validateReportViewable） ==========

    /**
     * 直接改報表行的狀態、可見範圍，不動版本號、內容（模擬別處已有的資料）
     */
    private void updateReportRow(AjReportDO updateObj) {
        reportMapper.update(updateObj, new LambdaUpdateWrapper<AjReportDO>().eq(AjReportDO::getCode, REPORT_CODE));
    }

    @Test
    public void testPreviewAndExport_noDesignPermission_onlyRegisteredDataSetsAndDeclaredParams() throws IOException {
        // mock 資料：庫裡只登記了 sales，工作簿還引用 hidden；目前登入使用者沒有設計許可權
        insertReport(REPORT_CODE, "excel");
        String json = "[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"#{sales.name}\"}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"#{hidden.secret}\"}}]}]";
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, json));
        // mock 方法：記錄每次取數是否處於「只接受宣告的引數」
        List<Boolean> declaredOnly = new ArrayList<>();
        when(dataSetService.getDataSetDataPage(eq("sales"), any())).thenAnswer(invocation -> {
            declaredOnly.add(AjShareSecurityUtils.isDeclaredParamsOnly());
            return new PageResult<>(Collections.singletonList(row("name", "張三")), 0L);
        });
        when(dataSetService.getDataSetDataPage(eq("hidden"), any())).thenReturn(
                new PageResult<>(Collections.singletonList(row("secret", "機密")), 0L));

        // 呼叫：有設計許可權時，後台預覽展開登記與未登記的資料集，取數不限制引數
        AjDocumentDesignRespVO design = documentService.previewDocument(previewReq(REPORT_CODE, null));
        assertEquals("張三", value(cells(design), 0, 0));
        assertEquals("機密", value(cells(design), 0, 1));
        assertEquals(Collections.singletonList(false), declaredOnly);
        verify(dataSetService).getDataSetDataPage(eq("hidden"), any());
        clearInvocations(dataSetService);
        declaredOnly.clear();

        // 呼叫：沒有設計許可權時，預覽、匯出都只展開登記的 sales，取數只接受宣告的引數，hidden 不取數、佔位符保持原樣
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(false);
        AjDocumentDesignRespVO viewer = documentService.previewDocument(previewReq(REPORT_CODE, "{\"sales\":{\"year\":\"2026\"},\"hidden\":{\"x\":\"1\"}}"));
        assertEquals("張三", value(cells(viewer), 0, 0));
        assertEquals("#{hidden.secret}", value(cells(viewer), 0, 1), "未登記的資料集不展開");
        AjDocumentPreviewReqVO exportReq = previewReq(REPORT_CODE, null);
        exportReq.setExportType("excel");
        try (XSSFWorkbook wb = readXlsx(documentService.exportDocument(exportReq))) {
            assertEquals("張三", wb.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
            assertEquals("#{hidden.secret}", wb.getSheetAt(0).getRow(0).getCell(1).getStringCellValue());
        }
        verify(dataSetService, never()).getDataSetDataPage(eq("hidden"), any());
        assertEquals(Arrays.asList(true, true), declaredOnly);
        // 匿名分享取數同樣不展開 hidden
        assertEquals("#{hidden.secret}", value(cells(documentService.previewDocumentForShare(id(REPORT_CODE), "excel", null)), 0, 1));
    }

    @Test
    public void testPreviewAndExport_noDesignPermissionAndReportClosed_rejected() {
        // mock 資料：已儲存的 Excel 報表被關閉（狀態為停用）
        saveSales();
        updateReportRow(new AjReportDO().setStatus(CommonStatusEnum.DISABLE.getStatus()));
        mockSales();
        AjDocumentPreviewReqVO exportReq = previewReq(REPORT_CODE, null);
        exportReq.setExportType("excel");

        // 呼叫，並斷言異常：沒有設計許可權的登入使用者看不到關閉的報表，按報表不存在拒絕，不取數
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(false);
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.exportDocument(exportReq), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentController.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        verifyNoInteractions(dataSetService);

        // 呼叫：有設計許可權的人仍能預覽、匯出關閉的報表
        when(securityFrameworkService.hasPermission(AJ_DOCUMENT_DESIGN)).thenReturn(true);
        assertEquals("張三", value(cells(documentService.previewDocument(previewReq(REPORT_CODE, null))), 2, 1));
        assertEquals(REPORT_CODE + ".xlsx", documentService.exportDocument(exportReq).getFileName());
    }

    @Test
    public void testPreviewAndExport_outOfViewScope_loginRejected_shareNotAffected() {
        // mock 資料：已儲存的 Excel 報表，可見範圍指定為只有使用者 999
        saveSales();
        updateReportRow(new AjReportDO().setViewScope(AjReportViewScopeEnum.ASSIGN.getScope()).setViewUserIds(Collections.singletonList(999L)));
        AjDocumentPreviewReqVO exportReq = previewReq(REPORT_CODE, null);
        exportReq.setExportType("excel");

        // 呼叫，並斷言異常：範圍外的登入使用者（有設計許可權也一樣）預覽、匯出都被拒絕，不取數
        mockLogin(101L);
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NO_ACCESS);
        assertServiceException(() -> documentService.exportDocument(exportReq), AJ_REPORT_NO_ACCESS);
        // 沒有登入使用者同樣不透過
        SecurityContextHolder.clearContext();
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NO_ACCESS);
        verifyNoInteractions(dataSetService);

        // 呼叫：匿名分享（ForShare）不看可見範圍，不受影響
        mockSales();
        mockLogin(101L);
        assertEquals("張三", value(cells(documentService.previewDocumentForShare(id(REPORT_CODE), "excel", null)), 2, 1));
        assertEquals(REPORT_CODE + ".xlsx", documentService.exportDocumentForShare(id(REPORT_CODE), "excel", null, "excel").getFileName());

        // 呼叫：指定的使用者、管理員可以預覽、匯出
        mockLogin(999L);
        assertEquals("張三", value(cells(documentService.previewDocument(previewReq(REPORT_CODE, null))), 2, 1));
        mockLogin(101L);
        when(permissionApi.getEnabledUserRoleCodeList(101L)).thenReturn(Collections.singleton("tenant_admin"));
        assertEquals(REPORT_CODE + ".xlsx", documentService.exportDocument(exportReq).getFileName());
    }

    // ========== 匿名分享的三個內部方法 ==========

    @Test
    public void testPreviewExcelForShare_onlyUsesSavedDataSets() {
        // mock 資料：庫裡只登記了 sales
        // 庫裡 set_codes 只登記了 sales，但工作簿裡還引用了 hidden：匿名預覽不能取 hidden
        insertReport(REPORT_CODE, "excel");
        String json = "[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"#{sales.name}\"}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"#{hidden.secret}\"}}]}]";
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, json));
        // mock 方法：sales、hidden 資料集各返回資料
        mockSales();
        when(dataSetService.getDataSetDataPage(eq("hidden"), any())).thenReturn(new PageResult<>(Collections.singletonList(row("secret", "機密")), 0L));

        // 呼叫：匿名預覽
        AjDocumentDesignRespVO share = documentService.previewDocumentForShare(id(REPORT_CODE), "excel", "{\"sales\":{\"year\":\"2026\"},\"hidden\":{\"x\":\"1\"}}");

        // 斷言：只展開登記的 sales，hidden 不取數、佔位符保持原樣
        Map<String, JSONObject> cells = cells(share);
        assertEquals("張三", value(cells, 0, 0));
        assertEquals("王五", value(cells, 2, 0));
        assertEquals("#{hidden.secret}", value(cells, 0, 1), "未登記的資料集不展開");
        verify(dataSetService, never()).getDataSetDataPage(eq("hidden"), any());
        verify(dataSetService).getDataSetDataPage("sales", Collections.singletonMap("year", "2026"));

        // 同一份內容，有設計許可權的後台預覽會展開 hidden（不做 set_codes 限制，同源；沒有設計許可權的見下面的 viewable 用例）
        AjDocumentDesignRespVO admin = documentService.previewDocument(previewReq(REPORT_CODE, null));
        assertEquals("機密", value(cells(admin), 0, 1));
    }

    @Test
    public void testPreviewExcelForShare_setCodesKeepFullWidthSpaceNbspAndComma() {
        // mock 資料：登記報表並儲存工作簿
        // set_codes 現在是 JSON 字串陣列：編碼裡的全形空格（U+3000）、NBSP（U+00A0）、逗號、首尾空白都原樣保留，
        // 與佔位符裡的編碼精確匹配；去掉這些字元的同名編碼沒有登記，不展開
        insertReport(REPORT_CODE, "excel");
        String json = "[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"#{sa\u3000les.name}\"}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"#{de\u00a0pt.name}\"}},"
                + "{\"r\":0,\"c\":2,\"v\":{\"v\":\"#{sales.name}\"}}]}]";
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, json));
        // 直接寫庫：帶逗號、首尾空白的編碼（VO 不接受，但庫裡的 JSON 陣列能無損存取）
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        String updateSql = "update \"report_aj_report\" set \"set_codes\" = ? where \"code\" = ?";
        List<String> stored = codes("sa\u3000les", "de\u00a0pt", " a,b ", "\u3000");
        jdbcTemplate.update(updateSql, JSON.toJSONString(stored), REPORT_CODE);
        assertEquals(stored, selectReport(REPORT_CODE).getSetCodes());
        // mock 方法：兩個資料集各返回 1 行
        when(dataSetService.getDataSetDataPage(eq("sa\u3000les"), any())).thenReturn(new PageResult<>(Collections.singletonList(row("name", "全形")), 0L));
        when(dataSetService.getDataSetDataPage(eq("de\u00a0pt"), any())).thenReturn(new PageResult<>(Collections.singletonList(row("name", "NBSP")), 0L));

        // 呼叫，並斷言：編碼精確匹配，兩個登記的編碼展開，去掉空白字元的 sales 不展開
        Map<String, JSONObject> cells = cells(documentService.previewDocumentForShare(id(REPORT_CODE), "excel", null));
        assertEquals("全形", value(cells, 0, 0));
        assertEquals("NBSP", value(cells, 0, 1));
        assertEquals("#{sales.name}", value(cells, 0, 2));
        verify(dataSetService, never()).getDataSetDataPage(eq("sales"), any());
        verify(dataSetService, never()).getDataSetDataPage(eq("dept"), any());
    }

    @Test
    public void testPreviewExcelForShare_blankParamUsesSavedParam_andNoContentRejected() {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();

        // 呼叫：匿名預覽，不帶 setParam
        AjDocumentDesignRespVO share = documentService.previewDocumentForShare(id(REPORT_CODE), "excel", null);

        // 斷言：沿用儲存的 setParam，並按它取數
        assertEquals(SET_PARAM, share.getSetParam());
        verify(dataSetService).getDataSetDataPage("sales", Collections.singletonMap("year", "2024"));
        // 呼叫，並斷言異常
        // 沒有儲存內容；報表型別不對（按編號加精確型別取不到）、編號不存在按連結失效
        Long emptyId = insertReport("empty_one", "excel").getId();
        assertServiceException(() -> documentService.previewDocumentForShare(emptyId, "excel", null), AJ_EXCEL_CONTENT_NOT_EXISTS);
        Long screenId = insertReport("screen_1", "screen").getId();
        assertServiceException(() -> documentService.previewDocumentForShare(screenId, "excel", null), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> documentService.previewDocumentForShare(-1L, "excel", null), AJ_SHARE_LINK_INVALID);
    }

    @Test
    public void testShareExcel_byReportId_recreatedReportContentNeverRead() {
        // mock 資料：舊報表儲存了銷售報表；驗證權杖時拿到的是舊報表的編號
        saveSales();
        mockSales();
        Long oldId = id(REPORT_CODE);
        assertNotNull(documentService.getDocumentForShare(oldId, "excel"));

        // 呼叫：舊報表被刪除，同編碼、同型別重建並儲存了另一份內容
        reportService.deleteReport(oldId, Collections.singletonList("excel"));
        Long newId = insertReport(REPORT_CODE, "excel").getId();
        assertNotEquals(oldId, newId);
        documentService.designDocument(saveReq(REPORT_CODE, codes(), "{}",
                "[{\"name\":\"新\",\"celldata\":[{\"r\":0,\"c\":0,\"v\":{\"v\":\"新報表內容\"}}]}]"));
        clearInvocations(dataSetService);

        // 斷言：舊編號取不到內容，按連結失效處理，不會讀到同編碼新報表的內容，也不取數
        assertServiceException(() -> documentService.previewDocumentForShare(oldId, "excel", null), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> documentService.exportDocumentForShare(oldId, "excel", null, "excel"), AJ_SHARE_LINK_INVALID);
        assertNull(documentService.getDocumentForShare(oldId, "excel"));
        verifyNoInteractions(dataSetService);
        // 新編號才讀得到新內容；型別不符的取法同樣取不到
        assertEquals("新報表內容", value(cells(documentService.previewDocumentForShare(newId, "excel", null)), 0, 0));
        assertNotNull(documentService.getDocumentForShare(newId, "excel"));
        assertNull(documentService.getDocumentForShare(newId, "word"));
    }

    @Test
    public void testPreviewExcel_loginTypeMismatch_contentNotLoaded() {
        // mock 資料：同編碼的報表是大屏，已有內容；登入預覽、匯出、列印按資料報表的介面開啟
        reportMapper.insert(AjReportDO.builder().name("大屏").code(REPORT_CODE).type("screen").content("{}").build());
        Long screenId = id(REPORT_CODE);

        // 呼叫，並斷言：後設資料驗證就按報表不存在拒絕（大屏不是資料報表），沒有按該編號去讀內容，也沒有取數
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.exportDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        assertServiceException(() -> documentService.printDocument(previewReq(REPORT_CODE, null)), AJ_REPORT_NOT_EXISTS);
        assertNull(documentService.getDocumentDesign(REPORT_CODE));
        verify(reportService, never()).getReportWithContent(eq(screenId), anyString());
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testPreviewExcel_login_contentReadByIdAfterMetaChecked() {
        // mock 資料：儲存銷售報表
        saveSales();
        mockSales();
        Long id = id(REPORT_CODE);

        // 呼叫：登入預覽；斷言：後設資料驗證之後，內容按已驗證那一行的編號和型別讀取
        AjDocumentDesignRespVO preview = documentService.previewDocument(previewReq(REPORT_CODE, null));
        assertEquals(id, preview.getId());
        verify(reportService).getReportWithContent(id, "excel");
    }

    // ========== 統一入口：按庫裡報表的型別分派 ==========

    @Test
    public void testDesignDocument_contentValidatedByStoredType() {
        // mock 資料：已儲存內容的 Excel 報表
        saveSales();
        AjReportDO before = selectReport(REPORT_CODE);

        // 呼叫，並斷言異常：請求不帶型別，內容按庫裡報表的型別（Excel）驗證，Word 文件快照存不進來
        String wordSnapshot = "{\"id\":\"doc\",\"body\":{\"dataStream\":\"你好\\r\\n\"},\"documentStyle\":{}}";
        assertServiceException(() -> documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, wordSnapshot)),
                AJ_EXCEL_JSON_INVALID);
        // 斷言：庫裡的內容、版本號不變
        AjReportDO after = selectReport(REPORT_CODE);
        assertEquals(before.getContent(), after.getContent());
        assertEquals(before.getVersion(), after.getVersion());
    }

    @Test
    public void testPreviewDocument_dispatchByStoredType() {
        // mock 資料：Excel、Word、PDF 報表各一張，都還沒有儲存內容
        insertReport(REPORT_CODE, "excel");
        insertReport("word_1", "word");
        insertReport("pdf_1", "pdf");

        // 呼叫，並斷言異常：同一個入口，按庫裡報表的型別交給各自的處理類（錯誤碼是各型別自己的）
        assertServiceException(() -> documentService.previewDocument(previewReq(REPORT_CODE, null)), AJ_EXCEL_CONTENT_NOT_EXISTS);
        assertServiceException(() -> documentService.previewDocument(previewReq("word_1", null)), AJ_WORD_CONTENT_NOT_EXISTS);
        assertServiceException(() -> documentService.previewDocument(previewReq("pdf_1", null)), AJ_PDF_CONTENT_NOT_EXISTS);
        // 斷言：設計詳情帶真實的報表型別，頁面據此判斷是不是本設計器的報表
        assertEquals("excel", documentService.getDocumentDesign(REPORT_CODE).getReportType());
        assertEquals("word", documentService.getDocumentDesign("word_1").getReportType());
        assertEquals("pdf", documentService.getDocumentDesign("pdf_1").getReportType());
    }

    @Test
    public void testPrintDocument_excelNotSupported() {
        // mock 資料：儲存銷售報表工作簿
        saveSales();

        // 呼叫，並斷言異常：Excel 報表不支援列印，登入入口、匿名分享都拒絕，不取數
        assertServiceException(() -> documentService.printDocument(previewReq(REPORT_CODE, null)), AJ_DOCUMENT_PRINT_UNSUPPORTED);
        assertServiceException(() -> documentService.printDocumentForShare(id(REPORT_CODE), "excel", null),
                AJ_DOCUMENT_PRINT_UNSUPPORTED);
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testImportDocument_typeNotDocument_rejected() {
        // 呼叫，並斷言異常：匯入沒有目標報表，型別由請求指定，只能是 Excel、Word、PDF
        byte[] file = new byte[]{1};
        assertServiceException(() -> documentService.importDocument("screen", file, "a.xlsx"), AJ_REPORT_TYPE_NOT_SUPPORTED, "screen");
        assertServiceException(() -> documentService.importDocument("print", file, "a.xlsx"), AJ_REPORT_TYPE_NOT_SUPPORTED, "print");
        assertServiceException(() -> documentService.importDocument(null, file, "a.xlsx"), AJ_REPORT_TYPE_NOT_SUPPORTED, (Object) null);
        // 呼叫，並斷言異常：型別是 Excel 時交給 Excel 的處理類，檔案為空按引數必填拒絕
        assertServiceException(() -> documentService.importDocument("excel", new byte[0], "a.xlsx"), AJ_PARAM_REQUIRED, "Excel 檔案");
    }

    @Test
    public void testShareDocument_onlyPublicFields() {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        mockSales();
        Long id = id(REPORT_CODE);

        // 呼叫：匿名分享的詳情、預覽
        AjDocumentDesignRespVO detail = documentService.getDocumentForShare(id, "excel");
        AjDocumentDesignRespVO preview = documentService.previewDocumentForShare(id, "excel", null);

        // 斷言：Excel 的詳情帶工作簿範本、查詢引數、資料集編碼；預覽是展開後的工作簿；都不含編號、版本號、審計欄位
        assertEquals(REPORT_CODE, detail.getReportCode());
        assertEquals("銷售報表", detail.getReportName());
        assertEquals("excel", detail.getReportType());
        assertEquals(codes("sales"), detail.getSetCodes());
        assertEquals(SET_PARAM, detail.getSetParam());
        assertEquals(snapshot(SALES_JSON), detail.getContent());
        assertEquals(REPORT_CODE, preview.getReportCode());
        assertEquals(codes("sales"), preview.getSetCodes());
        assertEquals(SET_PARAM, preview.getSetParam());
        assertEquals("張三", value(cells(preview), 2, 1));
        for (AjDocumentDesignRespVO respVO : Arrays.asList(detail, preview)) {
            assertNull(respVO.getId());
            assertNull(respVO.getReportId());
            assertNull(respVO.getVersion());
            assertNull(respVO.getCreateTime());
            assertNull(respVO.getUpdateTime());
        }
        // 對照：登入預覽帶報表編號、版本號
        AjDocumentDesignRespVO admin = documentService.previewDocument(previewReq(REPORT_CODE, null));
        assertEquals(id, admin.getReportId());
        assertEquals(1, admin.getVersion());
    }

    @Test
    public void testExportExcelForShare_xlsxAndPdf() throws IOException {
        // mock 資料：儲存銷售報表工作簿
        saveSales();
        // mock 方法：資料集返回 3 行
        mockSales();

        // 呼叫：匿名匯出 xlsx
        AjDocumentExportBO xlsx = documentService.exportDocumentForShare(id(REPORT_CODE), "excel", "{\"sales\":{\"year\":\"2030\"}}", "excel");

        // 斷言：檔名、取數引數、xlsx 內容
        assertEquals(REPORT_CODE + ".xlsx", xlsx.getFileName());
        verify(dataSetService).getDataSetDataPage("sales", Collections.singletonMap("year", "2030"));
        try (XSSFWorkbook wb = readXlsx(xlsx)) {
            assertEquals("王五", wb.getSheetAt(0).getRow(4).getCell(1).getStringCellValue());
        }
        // 呼叫，並斷言異常：不支援的匯出型別
        assertServiceException(() -> documentService.exportDocumentForShare(id(REPORT_CODE), "excel", null, "other"),
                AJ_EXCEL_EXPORT_TYPE_UNSUPPORTED, "other");

        // mock 方法：使用本機可用的中文字型
        AjPdfSystemFontFinder finder = requireSystemFont();
        excelHandler.setFontFinder(finder);
        // 呼叫，並斷言：匿名匯出 PDF
        AjDocumentExportBO pdf = documentService.exportDocumentForShare(id(REPORT_CODE), "excel", null, "pdf");
        assertEquals(REPORT_CODE + ".pdf", pdf.getFileName());
        try (PDDocument document = Loader.loadPDF(pdf.getContent())) {
            assertTrue(new PDFTextStripper().getText(document).contains("銷售報表"));
        }
    }

    @Test
    public void testExportExcelForShare_onlyUsesSavedDataSets() throws IOException {
        // mock 資料：庫裡只登記了 sales，工作簿還引用 hidden
        insertReport(REPORT_CODE, "excel");
        String json = "[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"#{sales.name}\"}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"#{hidden.secret}\"}}]}]";
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), "{}", json));
        // mock 方法：資料集返回 3 行
        mockSales();

        // 呼叫：匿名匯出 xlsx
        AjDocumentExportBO xlsx = documentService.exportDocumentForShare(id(REPORT_CODE), "excel", null, "excel");

        // 斷言：hidden 不取數，佔位符原樣寫入單元格
        verify(dataSetService, never()).getDataSetDataPage(eq("hidden"), any());
        try (XSSFWorkbook wb = readXlsx(xlsx)) {
            assertEquals("#{hidden.secret}", wb.getSheetAt(0).getRow(0).getCell(1).getStringCellValue());
        }
    }

    // ========== PDF 版面（同源 ReportExcelServiceImpl.convertExcelToPdf） ==========

    /**
     * 存檔的 AJ-Report 同源範本 vx_excel（Sheet1）：表頭 A1:G1 粗體黃底、I1:J1 合併的“銷售明細表”標題，
     * 第二行佔位符；全表沒有 ht、fs、vt
     */
    private static final String SALES_DETAIL_TEMPLATE = "/ajreport/excel/vx_excel-sales-detail.json";

    private void saveSalesDetail() throws IOException {
        insertReport("vx_excel", "excel");
        String json;
        try (java.io.InputStream in = getClass().getResourceAsStream(SALES_DETAIL_TEMPLATE)) {
            assertNotNull(in, SALES_DETAIL_TEMPLATE);
            json = new String(IoUtil.readBytes(in), StandardCharsets.UTF_8).trim();
        }
        documentService.designDocument(saveReq("vx_excel", codes("sales_detail"), "{\"sales_detail\":{\"region\":\"華東\"}}", json));
        when(dataSetService.getDataSetDataPage(eq("sales_detail"), any())).thenReturn(new PageResult<>(Arrays.asList(
                row("order_no", "SO202611020003", "region", "華南", "province", "廣東", "product", "顯示器",
                        "quantity", "5", "amount", "7495.00", "order_date", "2026-11-02"),
                row("order_no", "SO202611040008", "region", "華南", "province", "廣東", "product", "膝上型電腦",
                        "quantity", "6", "amount", "41994.00", "order_date", "2026-11-04"),
                row("order_no", "SO202611070014", "region", "華南", "province", "福建", "product", "膝上型電腦",
                        "quantity", "1", "amount", "6999.00", "order_date", "2026-11-07")), 0L));
    }

    /**
     * 同源：A4 縱向、36pt 頁邊距；列數取第一行的物理列數（9 列，J1 只是合併的覆蓋格），各列等寬；
     * 不還原合併，“銷售明細表”只佔 I 列一格；沒有 ht 時居中，沒有 fs 時 10pt；
     * 訂單號在等寬列裡折成兩行，下單日期一行。xlsx 仍保留 I1:J1 合併
     */
    @Test
    public void testExportExcel_pdfLayout_sameAsSource() throws IOException {
        // mock 資料：使用本機中文字型，儲存銷售明細範本和 3 行資料
        AjPdfSystemFontFinder finder = requireSystemFont();
        excelHandler.setFontFinder(finder);
        saveSalesDetail();
        // 準備引數
        AjDocumentPreviewReqVO reqVO = previewReq("vx_excel", "{\"sales_detail\":{\"region\":\"華南\"}}");

        // xlsx：真實合併、列數不變
        reqVO.setExportType("excel");
        AjDocumentExportBO xlsx = documentService.exportDocument(reqVO);
        writeSample(xlsx);
        try (XSSFWorkbook wb = readXlsx(xlsx)) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals(Collections.singletonList("I1:J1"), sheet.getMergedRegions().stream()
                    .map(CellRangeAddress::formatAsString).collect(Collectors.toList()));
            assertEquals(9, sheet.getRow(0).getLastCellNum());
            assertEquals(3, sheet.getLastRowNum());
        }

        // PDF
        reqVO.setExportType("pdf");
        AjDocumentExportBO pdf = documentService.exportDocument(reqVO);
        writeSample(pdf);
        try (PDDocument document = Loader.loadPDF(pdf.getContent())) {
            assertEquals(1, document.getNumberOfPages());
            org.apache.pdfbox.pdmodel.common.PDRectangle box = document.getPage(0).getMediaBox();
            assertEquals(org.apache.pdfbox.pdmodel.common.PDRectangle.A4.getWidth(), box.getWidth(), 0.01);
            assertEquals(org.apache.pdfbox.pdmodel.common.PDRectangle.A4.getHeight(), box.getHeight(), 0.01);
            List<org.apache.pdfbox.text.TextPosition> glyphs = glyphs(document);
            float columnWidth = (box.getWidth() - 72) / 9;
            // 1. 標題只在 I 列（第 9 列）一格內居中
            assertCentered(glyphs, "銷售明細表", columnWidth, 8);
            // 2. 表頭、明細居中
            assertCentered(glyphs, "訂單號", columnWidth, 0);
            assertCentered(glyphs, "下單日期", columnWidth, 6);
            assertCentered(glyphs, "華南", columnWidth, 1);
            assertCentered(glyphs, "膝上型電腦", columnWidth, 3);
            assertCentered(glyphs, "41994.00", columnWidth, 5);
            assertCentered(glyphs, "2026-11-02", columnWidth, 6);
            // 3. 字號 10pt；訂單號兩行、日期一行
            assertEquals(10f, find(glyphs, "訂單號").get(0).getFontSizeInPt(), 0.01);
            assertEquals(10f, find(glyphs, "2026-11-02").get(0).getFontSizeInPt(), 0.01);
            assertEquals(2, baselines(find(glyphs, "SO202611020003")).size());
            assertEquals(1, baselines(find(glyphs, "2026-11-02")).size());
            // 4. 行高同源 iText：表頭一行 14pt，明細兩行 24pt；垂直居中，首行基線 = 行頂 + (行高 - 文字高) / 2 + 字號
            assertEquals(36 + 12, baselines(find(glyphs, "訂單號")).first(), 0.5);
            assertEquals(Arrays.asList(36 + 14 + 12f, 36 + 14 + 22f), new ArrayList<>(baselines(find(glyphs, "SO202611020003"))));
            assertEquals(36 + 14 + 17, baselines(find(glyphs, "2026-11-02")).first(), 0.5);
            assertEquals(36 + 14 + 24 * 2 + 17, baselines(find(glyphs, "2026-11-07")).first(), 0.5);
        }
    }

    /**
     * @return 按內容流順序的全部字形
     */
    private static List<org.apache.pdfbox.text.TextPosition> glyphs(PDDocument document) throws IOException {
        List<org.apache.pdfbox.text.TextPosition> glyphs = new ArrayList<>();
        PDFTextStripper stripper = new PDFTextStripper() {

            @Override
            protected void processTextPosition(org.apache.pdfbox.text.TextPosition text) {
                glyphs.add(text);
            }

        };
        stripper.getText(document);
        return glyphs;
    }

    /**
     * @return 連續組成 text 的字形（換行後的多行也按順序相連）
     */
    private static List<org.apache.pdfbox.text.TextPosition> find(List<org.apache.pdfbox.text.TextPosition> glyphs, String text) {
        for (int i = 0; i < glyphs.size(); i++) {
            StringBuilder sb = new StringBuilder();
            int j = i;
            while (j < glyphs.size() && sb.length() < text.length() && text.startsWith(sb + glyphs.get(j).getUnicode())) {
                sb.append(glyphs.get(j).getUnicode());
                j++;
            }
            if (sb.toString().equals(text)) {
                return glyphs.subList(i, j);
            }
        }
        throw new AssertionError("PDF 裡找不到文字：" + text);
    }

    /**
     * @return 各行基線（自頁面頂部，四捨五入到 0.5pt），從上到下
     */
    private static TreeSet<Float> baselines(List<org.apache.pdfbox.text.TextPosition> glyphs) {
        TreeSet<Float> baselines = new TreeSet<>();
        glyphs.forEach(g -> baselines.add(Math.round(g.getYDirAdj() * 2) / 2f));
        return baselines;
    }

    /**
     * 斷言文字在第 column 列（0 開始，等寬列）內，且水平居中
     */
    private static void assertCentered(List<org.apache.pdfbox.text.TextPosition> glyphs, String text, float columnWidth,
                                       int column) {
        List<org.apache.pdfbox.text.TextPosition> found = find(glyphs, text);
        float left = 36 + columnWidth * column;
        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        for (org.apache.pdfbox.text.TextPosition g : found) {
            minX = Math.min(minX, g.getXDirAdj());
            maxX = Math.max(maxX, g.getXDirAdj() + g.getWidthDirAdj());
        }
        String message = text + " 應在第 " + (column + 1) + " 列 [" + left + ", " + (left + columnWidth) + "] 內居中，實際 ["
                + minX + ", " + maxX + "]";
        assertTrue(minX >= left && maxX <= left + columnWidth, message);
        assertEquals(left + columnWidth / 2, (minX + maxX) / 2, 1f, message);
    }

    // ========== 查詢引數預設（同源 ReportExcelServiceImpl） ==========

    /**
     * 源的 preview：請求 setParam 為 null、空白時用庫裡儲存的，非空（含 {}）時用請求的；
     * 源的 getContextData：setParam 為空時 contextData 為 null，非空時為該資料集的引數（沒有則為空 Map）
     */
    @Test
    public void testPreviewExcel_setParamDefaults_sameAsSource() {
        // mock 資料
        saveSales(); // 庫裡儲存的 SET_PARAM：{"sales":{"year":"2024"}}
        // mock 方法
        mockSales();
        Map<String, Object> saved = Collections.singletonMap("year", "2024");

        // 呼叫，並斷言
        // 管理後台、匿名分享的預覽規則相同
        for (boolean share : new boolean[]{false, true}) {
            assertPreviewSetParam(share, null, SET_PARAM, saved);
            assertPreviewSetParam(share, "", SET_PARAM, saved);
            assertPreviewSetParam(share, "  ", SET_PARAM, saved);
            assertPreviewSetParam(share, "{}", "{}", Collections.emptyMap());
            assertPreviewSetParam(share, "{\"sales\":{\"year\":\"2030\"}}", "{\"sales\":{\"year\":\"2030\"}}",
                    Collections.singletonMap("year", "2030"));
        }
    }

    private void assertPreviewSetParam(boolean share, String requestSetParam, String expectedSetParam,
                                       Map<String, Object> expectedContext) {
        clearInvocations(dataSetService);
        AjDocumentDesignRespVO preview = share ? documentService.previewDocumentForShare(id(REPORT_CODE), "excel", requestSetParam)
                : documentService.previewDocument(previewReq(REPORT_CODE, requestSetParam));
        String message = (share ? "匿名" : "管理") + "預覽，請求 setParam=" + requestSetParam;
        assertEquals(expectedSetParam, preview.getSetParam(), message);
        verify(dataSetService, description(message)).getDataSetDataPage("sales", expectedContext);
    }

    /**
     * 源的 exportExcel：只用請求的 setParam，不回退庫裡儲存的；為空時資料集不帶請求引數（contextData 為 null）
     */
    @Test
    public void testExportExcel_setParamDefaults_sameAsSource() throws IOException {
        // mock 資料
        saveSales(); // 庫裡儲存的 SET_PARAM：{"sales":{"year":"2024"}}，匯出不使用
        // mock 方法
        mockSales();

        // 呼叫，並斷言
        // 管理後台、匿名分享的匯出規則相同
        for (boolean share : new boolean[]{false, true}) {
            assertExportSetParam(share, null, null);
            assertExportSetParam(share, "", null);
            assertExportSetParam(share, "  ", null);
            assertExportSetParam(share, "{}", Collections.emptyMap());
            assertExportSetParam(share, "{\"sales\":{\"year\":\"2030\"}}", Collections.singletonMap("year", "2030"));
        }
    }

    private void assertExportSetParam(boolean share, String requestSetParam, Map<String, Object> expectedContext)
            throws IOException {
        clearInvocations(dataSetService);
        AjDocumentExportBO file;
        if (share) {
            file = documentService.exportDocumentForShare(id(REPORT_CODE), "excel", requestSetParam, "excel");
        } else {
            AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, requestSetParam);
            reqVO.setExportType("excel");
            file = documentService.exportDocument(reqVO);
        }
        String message = (share ? "匿名" : "管理") + "匯出，請求 setParam=" + requestSetParam;
        if (expectedContext == null) {
            verify(dataSetService, description(message)).getDataSetDataPage(eq("sales"), isNull());
        } else {
            verify(dataSetService, description(message)).getDataSetDataPage("sales", expectedContext);
        }
        verify(dataSetService, never()).getDataSetDataPage("sales", Collections.singletonMap("year", "2024"));
        try (XSSFWorkbook wb = readXlsx(file)) {
            assertEquals("王五", wb.getSheetAt(0).getRow(4).getCell(1).getStringCellValue(), message);
        }
    }

    // ========== 上游跟進：數值與公式擴行、檢視設定、圖片 ==========

    /**
     * 合計範本：A2 是金額佔位符（沒有設定格式），A3 按範本位置寫 SUM(A2:A2)；B3 引用 A3 的兩倍
     */
    private static final String SUM_JSON = "[{\"name\":\"合計\",\"celldata\":["
            + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"金額\",\"m\":\"金額\"}},"
            + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"#{sales.amount}\",\"m\":\"#{sales.amount}\",\"ct\":{\"fa\":\"General\",\"t\":\"g\"}}},"
            + "{\"r\":2,\"c\":0,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=SUM(A2:A2)\",\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"}}},"
            + "{\"r\":2,\"c\":1,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=A3*2\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}}"
            + "]}]";

    @Test
    public void testPreviewAndExport_numericFieldsAndSumFollowExpandedRows() throws IOException {
        // mock 資料：儲存合計範本；資料集按 JDBC 的數值型別返回 3 行（上游跟進 UP-30）
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), "{}", SUM_JSON));
        when(dataSetService.getDataSetDataPage(eq("sales"), any())).thenReturn(new PageResult<>(Arrays.asList(
                row("amount", new java.math.BigDecimal("1234.5")), row("amount", 2000), row("amount", new java.math.BigDecimal("876.25"))), 0L));
        AjPdfSystemFontFinder finder = requireSystemFont();
        excelHandler.setFontFinder(finder);

        // 呼叫：預覽
        Map<String, JSONObject> preview = cells(documentService.previewDocument(previewReq(REPORT_CODE, null)));
        // 斷言：展開的金額是數值；合計下移到 A5，區間延伸為 A2:A4，結果按數值求和；
        // B 列沒有擴充套件，B3 留在原位（同 AJ 按列擴充套件），它引用的 A3 改寫為合計的新位置 A5
        assertEquals(1234.5, ((Number) preview.get("1,0").getJSONObject("v").get("v")).doubleValue());
        assertEquals("n", preview.get("1,0").getJSONObject("v").getJSONObject("ct").getString("t"));
        assertEquals("=SUM(A2:A4)", preview.get("4,0").getJSONObject("v").getString("f"));
        assertEquals("4,110.75", preview.get("4,0").getJSONObject("v").getString("m"));
        assertEquals("=A5*2", preview.get("2,1").getJSONObject("v").getString("f"));
        assertEquals("8221.5", preview.get("2,1").getJSONObject("v").getString("m"));
        assertFalse(preview.containsKey("4,1"));

        // 呼叫：匯出 xlsx；斷言：金額是數值單元格，合計的公式與快取值同預覽
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("excel");
        try (XSSFWorkbook wb = readXlsx(documentService.exportDocument(reqVO))) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals(CellType.NUMERIC, sheet.getRow(2).getCell(0).getCellType());
            assertEquals(2000, sheet.getRow(2).getCell(0).getNumericCellValue(), 0.0001);
            assertEquals("SUM(A2:A4)", sheet.getRow(4).getCell(0).getCellFormula());
            assertEquals(4110.75, sheet.getRow(4).getCell(0).getNumericCellValue(), 0.0001);
        }
        // 呼叫：匯出 PDF；斷言：文字含同一個合計
        reqVO.setExportType("pdf");
        try (PDDocument pdf = Loader.loadPDF(documentService.exportDocument(reqVO).getContent())) {
            String text = new PDFTextStripper().getText(pdf);
            assertTrue(text.contains("4,110.75"), text);
            assertTrue(text.contains("8221.5"), text);
        }
    }

    @Test
    public void testPreviewAndExport_largeIntegersAreNumbersInSum_highPrecisionStaysText() throws IOException {
        // mock 資料：儲存合計範本；資料集返回 DECIMAL(20) 的 ±10^19（超出 long、Excel 能準確表示）與 20 位有效數字的數（上游跟進 UP-30）
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), "{}", SUM_JSON));
        when(dataSetService.getDataSetDataPage(eq("sales"), any())).thenReturn(new PageResult<>(Arrays.asList(
                row("amount", new java.math.BigDecimal("10000000000000000000")),
                row("amount", new java.math.BigInteger("-10000000000000000000")),
                row("amount", new java.math.BigDecimal("10000000000000000000")),
                row("amount", new java.math.BigDecimal("10000000000000000001"))), 0L));

        // 呼叫：預覽
        Map<String, JSONObject> preview = cells(documentService.previewDocument(previewReq(REPORT_CODE, null)));
        // 斷言：±10^19 是數值，沒有溢位成負數；20 位有效數字的保持原值文字；合計區間 A2:A5，只合計數值
        assertEquals(1e19, ((Number) preview.get("1,0").getJSONObject("v").get("v")).doubleValue());
        assertEquals(-1e19, ((Number) preview.get("2,0").getJSONObject("v").get("v")).doubleValue());
        assertEquals("10000000000000000001", preview.get("4,0").getJSONObject("v").get("v"));
        assertEquals("=SUM(A2:A5)", preview.get("5,0").getJSONObject("v").getString("f"));
        assertEquals("10,000,000,000,000,000,000.00", preview.get("5,0").getJSONObject("v").getString("m"));

        // 呼叫：匯出 xlsx；斷言：±10^19 是數值單元格，SUM 計入它們；20 位有效數字是文字單元格，SUM 不計入
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("excel");
        try (XSSFWorkbook wb = readXlsx(documentService.exportDocument(reqVO))) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals(CellType.NUMERIC, sheet.getRow(1).getCell(0).getCellType());
            assertEquals(1e19, sheet.getRow(1).getCell(0).getNumericCellValue());
            assertEquals(-1e19, sheet.getRow(2).getCell(0).getNumericCellValue());
            assertEquals(CellType.STRING, sheet.getRow(4).getCell(0).getCellType());
            assertEquals("10000000000000000001", sheet.getRow(4).getCell(0).getStringCellValue());
            assertEquals("SUM(A2:A5)", sheet.getRow(5).getCell(0).getCellFormula());
            assertEquals(1e19, sheet.getRow(5).getCell(0).getNumericCellValue());
            wb.getCreationHelper().createFormulaEvaluator().evaluateAll();
            assertEquals(1e19, sheet.getRow(5).getCell(0).getNumericCellValue());
        }
    }

    /**
     * 帶檢視設定的範本：年份引數用字典下拉，型別引數用固定選項
     */
    private static final String VIEW_CONFIG_JSON = "[{\"name\":\"設定\",\"ajViewConfig\":{\"hideHeaders\":true,\"params\":{\"sales\":{"
            + "\"year\":{\"label\":\"年份\",\"type\":\"select\",\"dictType\":\"report_year\"},"
            + "\"kind\":{\"label\":\"型別\",\"type\":\"select\",\"multiple\":true,\"options\":[{\"label\":\"甲\",\"value\":\"a\"}]}}}},"
            + "\"celldata\":[{\"r\":0,\"c\":0,\"v\":{\"v\":\"#{sales.amount}\"}}]}]";

    private static JSONObject viewParams(String content) {
        return sheets(content).getJSONObject(0).getJSONObject("ajViewConfig").getJSONObject("params").getJSONObject("sales");
    }

    @Test
    public void testPreviewExcel_viewConfigDictOptions_fromHostDict_adminAndShare() {
        // mock 資料：儲存帶檢視設定的範本（上游跟進 UP-F01）
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), "{\"sales\":{\"year\":\"2024\",\"kind\":\"a\"}}", VIEW_CONFIG_JSON));
        mockSales();
        // mock 方法：字典有開啟、停用各一條
        DictDataRespDTO enabled = new DictDataRespDTO().setLabel("2024 年").setValue("2024").setStatus(CommonStatusEnum.ENABLE.getStatus());
        DictDataRespDTO disabled = new DictDataRespDTO().setLabel("2023 年").setValue("2023").setStatus(CommonStatusEnum.DISABLE.getStatus());
        when(dictDataApi.getDictDataList(eq("report_year"))).thenReturn(Arrays.asList(enabled, disabled));

        // 呼叫：後台、匿名預覽
        AjDocumentDesignRespVO admin = documentService.previewDocument(previewReq(REPORT_CODE, null));
        AjDocumentDesignRespVO share = documentService.previewDocumentForShare(id(REPORT_CODE), "excel", null);

        // 斷言：字典引數填入開啟的字典資料，固定選項不變，其他設定原樣返回；後台、匿名一致
        JSONObject params = viewParams(admin.getContent());
        assertEquals("[{\"label\":\"2024 年\",\"value\":\"2024\"}]", params.getJSONObject("year").getJSONArray("options").toJSONString());
        assertEquals("[{\"label\":\"甲\",\"value\":\"a\"}]", params.getJSONObject("kind").getJSONArray("options").toJSONString());
        assertTrue(sheets(admin.getContent()).getJSONObject(0).getJSONObject("ajViewConfig").getBooleanValue("hideHeaders"));
        assertEquals(params, viewParams(share.getContent()));
        assertEquals("{\"sales\":{\"year\":\"2024\",\"kind\":\"a\"}}", admin.getSetParam());
        // 斷言：儲存的範本不變（字典選項只在返回給檢視器的內容裡）
        assertEquals(snapshot(VIEW_CONFIG_JSON), selectReport(REPORT_CODE).getContent());
    }

    @Test
    public void testPreviewExcel_viewConfigDictReadFailed_previewStillWorks() {
        // mock 資料：儲存帶檢視設定的範本；字典讀取失敗
        insertReport(REPORT_CODE, "excel");
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), "{}", VIEW_CONFIG_JSON));
        mockSales();
        when(dictDataApi.getDictDataList(eq("report_year"))).thenThrow(new IllegalStateException("字典服務不可用"));

        // 呼叫
        AjDocumentDesignRespVO preview = documentService.previewDocument(previewReq(REPORT_CODE, null));

        // 斷言：預覽照常展開，字典引數不填選項（檢視器按文字框顯示）
        assertEquals("1234.5", value(cells(preview), 0, 0));
        assertFalse(viewParams(preview.getContent()).getJSONObject("year").containsKey("options"));
    }

    @Test
    public void testExportExcel_insertedImageInXlsx_pdfUnchanged() throws IOException {
        // mock 資料：儲存銷售報表並插入一張嵌入的圖片（上游跟進 UP-06），另一張是外部地址（不讀取）
        insertReport(REPORT_CODE, "excel");
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", png);
        String images = ",\"images\":{\"img1\":{\"type\":\"3\",\"src\":\"data:image/png;base64,"
                + Base64.getEncoder().encodeToString(png.toByteArray()) + "\",\"default\":{\"left\":0,\"top\":120,\"width\":8,\"height\":8}},"
                + "\"img2\":{\"type\":\"3\",\"src\":\"http://127.0.0.1:1/x.png\",\"default\":{\"left\":0,\"top\":0,\"width\":8,\"height\":8}}}";
        String content = SALES_JSON.substring(0, SALES_JSON.length() - 2) + images + "}]";
        documentService.designDocument(saveReq(REPORT_CODE, codes("sales"), SET_PARAM, content));
        mockSales();
        AjDocumentPreviewReqVO reqVO = previewReq(REPORT_CODE, null);
        reqVO.setExportType("excel");

        // 呼叫：匯出 xlsx
        try (XSSFWorkbook wb = readXlsx(documentService.exportDocument(reqVO))) {
            // 斷言：嵌入的圖片寫在第 7 行（top 120 = 6 × 20），外部地址不是宿主檔案，跳過；單元格內容照常
            List<org.apache.poi.xssf.usermodel.XSSFShape> shapes = wb.getSheetAt(0).getDrawingPatriarch().getShapes();
            assertEquals(1, shapes.size());
            assertEquals(6, ((org.apache.poi.xssf.usermodel.XSSFPicture) shapes.get(0)).getClientAnchor().getRow1());
            assertEquals("張三", wb.getSheetAt(0).getRow(2).getCell(1).getStringCellValue());
        }
        // 呼叫、斷言：PDF 照常匯出（不畫圖片，版面同已驗收的 PDF）
        AjPdfSystemFontFinder finder = requireSystemFont();
        excelHandler.setFontFinder(finder);
        reqVO.setExportType("pdf");
        try (PDDocument pdf = Loader.loadPDF(documentService.exportDocument(reqVO).getContent())) {
            assertTrue(new PDFTextStripper().getText(pdf).contains("張三"));
        }
    }

    // ========== PDF 字型、樣例 ==========

    private static AjPdfSystemFontFinder requireSystemFont() {
        List<File> candidates = AjPdfSystemFontFinder.defaultFinder().find();
        for (File candidate : candidates) {
            try (PDDocument document = new PDDocument();
                 AjPdfFont font = AjPdfFontLoader.load(document, candidate.getPath(), Collections::emptyList)) {
                log.info("[requireSystemFont][測試使用系統字型：{}]", font.getDescription());
                return () -> Collections.singletonList(candidate);
            } catch (ServiceException | IOException ex) {
                log.info("[requireSystemFont][候選字型({}) 不可用：{}]", candidate, ex.getMessage());
            }
        }
        log.warn("[requireSystemFont][本機找不到可用的中文字型（候選 {} 個），跳過 PDF 內容測試]", candidates.size());
        Assumptions.assumeTrue(false, "本機找不到可用的中文字型，跳過 PDF 內容測試");
        return null;
    }

    /**
     * 指定了系統屬性 ajexcel.sample.dir 時，把匯出的樣例檔案存到該目錄，便於人工檢視
     */
    private static void writeSample(AjDocumentExportBO file) throws IOException {
        String dir = System.getProperty("ajexcel.sample.dir");
        if (dir == null || dir.isEmpty()) {
            return;
        }
        Path path = Paths.get(dir);
        Files.createDirectories(path);
        Files.write(path.resolve("sample-" + file.getFileName()), file.getContent());
    }

    // ========== 匿名 Excel 分享的跨層鏈路 ==========

    // DONE @AI：融合到 AjDocumentServiceImpl Test 裡。不要單獨；（原 AjShareExcelChainIntegrationTest，併入為本類的 @Nested ShareChainIntegrationTest）
    /**
     * 匿名 Excel 分享的跨層整合測試：{@link AjShareAccessController} → {@link AjShareAccessServiceImpl}（權杖）→
     * {@link AjDocumentServiceImpl}（展開）→ {@link AjDataSetServiceImpl}（JS 引數驗證、引數替換）→ 真實 {@link AjJdbcManager}
     *
     * 外部資料來源是獨立的 H2 記憶體庫（只驗證引數鏈路，MySQL 行為見 AjDataSetServiceImplTest.MysqlIntegrationTest）；
     * 只有資料來源設定解析、Redis、大屏服務、許可權用 Mock。不經過 Spring MVC 與安全過濾器（匿名入口的註解見 AjShareAccessControllerTest）。
     * 外層用例的資料集 Service 是 Mock，這一組要裝配真實的分享、Excel、資料集服務和指令碼、JDBC 執行器，
     * 按 OVERRIDE 獨立裝配 Spring 上下文，外層的 Mock 不變
     */
    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @Import({AjShareAccessController.class, AjShareAccessServiceImpl.class, AjShareServiceImpl.class, AjReportServiceImpl.class,
            AjShareVerifyRedisDAO.class, AjDocumentServiceImpl.class, AjDocumentExcelHandler.class, AjDocumentWordHandler.class, AjDocumentPdfHandler.class, AjDataSetServiceImpl.class, AjDataSetResultCache.class,
            AjJdbcManager.class, AjScriptExecutor.class,
            AjDocumentExcelTest.ShareChainPropertiesConfig.class})
    @TestPropertySource(properties = {
            "yudao.report.ajreport.share.token-secret=unit-test-secret-unit-test-secret-0123456789"})
    class ShareChainIntegrationTest extends BaseDbUnitTest {

        private static final String EXT_URL = "jdbc:h2:mem:aj_share_chain;MODE=MySQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1";
        private static final String SOURCE_CODE = "ext_h2";
        /**
         * 工作簿：兩列，分別展開 #{setCode.name}、#{setCode.amount}
         */
        private static final String SHEET_TEMPLATE = "[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"#{%1$s.name}\"}},{\"r\":0,\"c\":1,\"v\":{\"v\":\"#{%1$s.amount}\"}}]}]";
        private static final String YEAR_RULE = "function verification(p){ return /^\\d{4}$/.test(p.sampleItem); }";

        @Resource
        private AjShareAccessController controller;
        @Resource
        private AjDataSetServiceImpl dataSetService;
        @Resource
        private AjJdbcManager jdbcManager;
        @Resource
        private AjReportMapper reportMapper;
        @Resource
        private AjShareMapper shareMapper;

        @MockitoBean
        private StringRedisTemplate stringRedisTemplate;
        @MockitoBean
        private AjDashboardService dashboardService;
        @MockitoBean
        private SecurityFrameworkService securityFrameworkService;
        @MockitoBean
        private AdminUserApi adminUserApi;
        @MockitoBean
        private RoleApi roleApi;
        @MockitoBean
        private PermissionApi permissionApi;
        @MockitoBean
        private AjPrintService printService;
        @MockitoBean
        private AjDataSourceService dataSourceService;
        @MockitoBean
        private DictDataApi dictDataApi;

        @BeforeEach
        public void setUp() throws SQLException {
            try (Connection connection = DriverManager.getConnection(EXT_URL, "sa", "");
                 Statement statement = connection.createStatement()) {
                statement.execute("DROP TABLE IF EXISTS biz_sales");
                statement.execute("CREATE TABLE biz_sales (yr varchar(4), name varchar(20), amount int)");
                statement.execute("INSERT INTO biz_sales VALUES ('2024', '張三', 300), ('2024', '李四', 200), ('2024', '王五', 100),"
                        + " ('2025', '趙六', 999)");
            }
            AjDataSourceDO source = new AjDataSourceDO().setCode(SOURCE_CODE).setName("外部庫").setType("mysql")
                    .setConfig("{\"driverName\":\"org.h2.Driver\",\"jdbcUrl\":\"" + EXT_URL + "\",\"username\":\"sa\",\"password\":\"\"}");
            source.setId(7001L);
            when(dataSourceService.getRequiredDataSourceByCode(SOURCE_CODE)).thenReturn(source);
            // 取數交給真實的 AjJdbcManager
            AjDataSourceQueryTestUtils.routeQuery(dataSourceService, jdbcManager);
            // 設計階段建立資料集（含 JS 驗證需要指令碼許可權），由許可權 mock 放行；全程不登入，與匿名訪問一致
            when(securityFrameworkService.hasPermission(anyString())).thenReturn(true);
            lenient().when(stringRedisTemplate.opsForValue()).thenReturn(mock(org.springframework.data.redis.core.ValueOperations.class));

            // sales：引數 yr 帶 JS 驗證（4 位數字）；sales_raw：同一語句不帶驗證，引數作為繫結值
            createDataSet("sales", YEAR_RULE);
            createDataSet("sales_raw", null);
            createExcelShare("xls_chain", "sales", "share_chain", "abcd");
            createExcelShare("xls_raw", "sales_raw", "share_raw", null);
        }

        @AfterEach
        public void tearDown() throws SQLException {
            jdbcManager.removePool(7001L);
            try (Connection connection = DriverManager.getConnection(EXT_URL, "sa", "");
                 Statement statement = connection.createStatement()) {
                statement.execute("DROP TABLE IF EXISTS biz_sales");
            }
        }

        @Test
        public void testPreview_requestParamReachesSql() {
            // 準備引數：驗證口令，取得訪問權杖
            String token = verify("share_chain", "abcd");

            // 呼叫：請求引數覆蓋儲存的 setParam
            AjShareDocumentRespVO preview = controller.previewDocument(token, excelReq("{\"sales\":{\"yr\":\"2025\"}}", null)).getData();

            // 斷言：請求引數 yr=2025 進入了 SQL，只查到 2025 年的行
            List<String> names = column(preview, 0);
            assertEquals(Collections.singletonList("趙六"), names);
            assertEquals(Collections.singletonList("999"), column(preview, 1));
            assertEquals("{\"sales\":{\"yr\":\"2025\"}}", preview.getSetParam());
        }

        @Test
        public void testPreview_loginUserOnThread_isAnonymous() {
            // mock 資料：資料集按登入使用者編號取數，匿名時為 NULL（coalesce 得 0），帶著後台身份時為使用者編號
            AjDataSetSaveReqVO.Param param = new AjDataSetSaveReqVO.Param();
            param.setName("yr").setDescription("年份").setType("string").setSampleValue("2024").setRequired(true);
            AjDataSetSaveReqVO reqVO = new AjDataSetSaveReqVO();
            reqVO.setCode("sales_login").setName("sales_login").setType("sql").setSourceCode(SOURCE_CODE)
                    .setStatus(CommonStatusEnum.ENABLE.getStatus())
                    .setQuery("select coalesce(${loginUserId}, 0) as name, amount from biz_sales where yr = '${yr}'")
                    .setParams(new ArrayList<>(Collections.singletonList(param)));
            dataSetService.createDataSet(reqVO);
            createExcelShare("xls_login", "sales_login", "share_login", null);
            String token = verify("share_login", null);
            // mock 資料：目前執行緒帶著管理後台登入使用者（分享介面 PermitAll，帶著後台權杖訪問時宿主仍會解析出登入使用者）
            SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(101L).setUserType(UserTypeEnum.ADMIN.getValue()),
                    new MockHttpServletRequest());
            try {
                // 呼叫：匿名分享預覽
                AjShareDocumentRespVO preview = controller.previewDocument(token, excelReq("{\"sales_login\":{\"yr\":\"2025\"}}", null)).getData();

                // 斷言：按匿名取數，登入使用者變數為 NULL，不查詢後台使用者、角色；匿名分享的執行範圍隨呼叫結束
                assertEquals(Collections.singletonList("0"), column(preview, 0));
                verifyNoInteractions(adminUserApi, permissionApi);
                assertFalse(AjShareSecurityUtils.isShareExecution());
                // 斷言：對照，同一執行緒的後台取數仍帶著登入身份，說明上面不是因為執行緒裡沒有登入使用者
                Map<String, Object> contextData = new HashMap<>();
                contextData.put("yr", "2025");
                assertEquals(101L, dataSetService.getDataSetDataPage("sales_login", contextData).getList().get(0).getLongValue("name"));
            } finally {
                SecurityContextHolder.clearContext();
            }
        }

        @Test
        public void testPreview_blankParamUsesSavedParam() {
            // 準備引數：驗證口令，取得訪問權杖
            String token = verify("share_chain", "abcd");

            // 呼叫：不傳 setParam
            AjShareDocumentRespVO preview = controller.previewDocument(token, null).getData();

            // 斷言
            assertEquals(java.util.Arrays.asList("張三", "李四", "王五"), column(preview, 0)); // 儲存的 setParam：yr=2024
        }

        @Test
        public void testPreview_injectionRejectedByJsVerification() {
            // 準備引數：驗證口令，取得訪問權杖
            String token = verify("share_chain", "abcd");

            // 呼叫，並斷言異常：含注入的引數被 JS 驗證拒絕
            assertServiceException(() -> controller.previewDocument(token,
                    excelReq("{\"sales\":{\"yr\":\"2024' or '1'='1\"}}", null)), AJ_DATA_SET_PARAM_VERIFY_FAILED);
        }

        @Test
        public void testPreview_withoutVerification_paramIsBound() {
            // 準備引數：資料集沒有 JS 驗證
            // 與源的差異：引數作為繫結值，不能改變語句結構（源是文字替換，匿名分享的資料集只能靠 JS 驗證約束引數）
            String token = verify("share_raw", null);

            // 呼叫，並斷言：正常引數照常查到 2025 年的 1 行
            assertEquals(Collections.singletonList("趙六"), column(controller.previewDocument(token,
                    excelReq("{\"sales_raw\":{\"yr\":\"2025\"}}", null)).getData(), 0));
            // 呼叫，並斷言：含引號、恆真條件的引數只是一個年份值，查不到行，也不會觸發 wall 過濾器
            assertTrue(column(controller.previewDocument(token,
                    excelReq("{\"sales_raw\":{\"yr\":\"2024' or yr='2025\"}}", null)).getData(), 0).isEmpty());
            assertTrue(column(controller.previewDocument(token,
                    excelReq("{\"sales_raw\":{\"yr\":\"2024' or '1'='1\"}}", null)).getData(), 0).isEmpty());
        }

        @Test
        public void testExport_xlsxContainsQueriedRows() throws Exception {
            // 準備引數：驗證口令，取得訪問權杖，構造響應物件
            String token = verify("share_chain", "abcd");
            MockHttpServletResponse response = new MockHttpServletResponse();

            // 呼叫：匯出 xlsx
            controller.exportDocument(token, excelReq("{\"sales\":{\"yr\":\"2024\"}}", "excel"), response);

            // 斷言：響應頭是附件，xlsx 裡是查到的行
            assertTrue(response.getHeader("Content-Disposition").startsWith("attachment;filename="));
            byte[] content = response.getContentAsByteArray();
            assertEquals(content.length, response.getContentLength());
            try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(content))) {
                Sheet sheet = workbook.getSheetAt(0);
                assertEquals("張三", sheet.getRow(0).getCell(0).getStringCellValue());
                assertEquals("王五", sheet.getRow(2).getCell(0).getStringCellValue());
                // JDBC 的整數列寫成數值單元格（上游跟進 UP-30）
                assertEquals(CellType.NUMERIC, sheet.getRow(0).getCell(1).getCellType());
                assertEquals(300, sheet.getRow(0).getCell(1).getNumericCellValue(), 0.0001);
            }
            // 呼叫，並斷言異常
            // 注入引數在匯出鏈路同樣被 JS 驗證攔截
            assertServiceException(() -> controller.exportDocument(token,
                    excelReq("{\"sales\":{\"yr\":\"x\"}}", "excel"), new MockHttpServletResponse()), AJ_DATA_SET_PARAM_VERIFY_FAILED);
        }

        @Test
        public void testPreview_dottedColumnLabelFromJdbc() {
            // mock 資料：SQL 的列標籤本身帶點號（上游跟進 UP-05），另一列是普通別名；範本按 #{資料集.帶點號的列名} 引用
            AjDataSetSaveReqVO.Param param = new AjDataSetSaveReqVO.Param();
            param.setName("yr").setDescription("年份").setType("string").setSampleValue("2024").setRequired(true);
            AjDataSetSaveReqVO reqVO = new AjDataSetSaveReqVO();
            reqVO.setCode("sales_dot").setName("sales_dot").setType("sql").setSourceCode(SOURCE_CODE)
                    .setStatus(CommonStatusEnum.ENABLE.getStatus())
                    .setQuery("select name as `t.name`, amount as amt from biz_sales where yr = '${yr}' order by amount desc")
                    .setParams(new ArrayList<>(Collections.singletonList(param)));
            dataSetService.createDataSet(reqVO);
            createExcelShare("xls_dot", "sales_dot", "share_dot", null);
            reportMapper.update(new AjReportDO().setContent(snapshot("[{\"name\":\"s\",\"celldata\":[{\"r\":0,\"c\":0,\"v\":{\"v\":\"#{sales_dot.t.name}\"}},"
                    + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"#{sales_dot.amt}\"}}]}]")),
                    new LambdaUpdateWrapper<AjReportDO>().eq(AjReportDO::getCode, "xls_dot"));
            String token = verify("share_dot", null);

            // 呼叫
            AjShareDocumentRespVO preview = controller.previewDocument(token, excelReq("{\"sales_dot\":{\"yr\":\"2024\"}}", null)).getData();

            // 斷言：帶點號的列標籤取到值，普通別名照常；整數列是數值（預覽 JSON 解析後的 Java 型別不固定，按值斷言；
            // 匯出 xlsx 的單元格型別見 testExport_xlsxContainsQueriedRows）
            assertEquals(java.util.Arrays.asList("張三", "李四", "王五"), column(preview, 0));
            assertEquals(java.util.Arrays.asList("300", "200", "100"), column(preview, 1));
            JSONObject amount = sheets(preview.getContent()).getJSONObject(0).getJSONArray("celldata").stream()
                    .map(o -> (JSONObject) o).filter(cell -> cell.getIntValue("r") == 0 && cell.getIntValue("c") == 1)
                    .findFirst().orElseThrow(IllegalStateException::new);
            assertTrue(amount.getJSONObject("v").get("v") instanceof Number);
            assertEquals(300, amount.getJSONObject("v").getIntValue("v"));
        }

        @Test
        public void testAccess_tokenRequired() {
            // 呼叫，並斷言異常：缺少權杖或權杖非法，預覽與匯出都被拒絕
            assertServiceException(() -> controller.previewDocument(null, excelReq("{}", null)), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.previewDocument("bad-token", excelReq("{}", null)), AJ_SHARE_LINK_INVALID);
            assertServiceException(() -> controller.exportDocument("bad-token", excelReq("{}", "excel"),
                    new MockHttpServletResponse()), AJ_SHARE_LINK_INVALID);
            // 呼叫，並斷言
            // 權杖對應的報表以分享記錄為準；取得的詳情是匿名公開欄位（AjShareDocumentRespVO 沒有編號、版本號、審計欄位），Excel 帶工作簿範本
            AjShareDocumentRespVO excel = controller.getDocument(verify("share_chain", "abcd")).getData();
            assertEquals("xls_chain", excel.getReportCode());
        }

        // ========== 工具方法 ==========

        private String verify(String shareCode, String password) {
            AjShareVerifyReqVO reqVO = new AjShareVerifyReqVO();
            reqVO.setCode(shareCode);
            reqVO.setPassword(password);
            return controller.verify(reqVO).getData().getAccessToken();
        }

        private AjShareDocumentReqVO excelReq(String setParam, String exportType) {
            AjShareDocumentReqVO reqVO = new AjShareDocumentReqVO();
            reqVO.setSetParam(setParam);
            reqVO.setExportType(exportType);
            return reqVO;
        }

        private void createDataSet(String code, String validationScript) {
            AjDataSetSaveReqVO.Param param = new AjDataSetSaveReqVO.Param();
            param.setName("yr").setDescription("年份").setType("string").setSampleValue("2024").setRequired(true)
                    .setValidationScript(validationScript);
            AjDataSetSaveReqVO reqVO = new AjDataSetSaveReqVO();
            reqVO.setCode(code).setName(code).setType("sql").setSourceCode(SOURCE_CODE).setStatus(CommonStatusEnum.ENABLE.getStatus())
                    .setQuery("select name, amount from biz_sales where yr = '${yr}' order by amount desc")
                    .setParams(new ArrayList<>(Collections.singletonList(param)));
            dataSetService.createDataSet(reqVO);
        }

        private void createExcelShare(String reportCode, String setCode, String shareCode, String password) {
            // 內容、資料集登記、預設查詢引數都在報表這一行上
            AjReportDO report = new AjReportDO().setName("名稱-" + reportCode).setCode(reportCode).setType("excel")
                    .setGroupName("分組").setDescription("描述").setAuthor("作者").setDownloadCount(0L)
                    .setSetCodes(Collections.singletonList(setCode))
                    .setSetParam("{\"" + setCode + "\":{\"yr\":\"2024\"}}")
                    .setContent(snapshot(String.format(SHEET_TEMPLATE, setCode)));
            report.setStatus(CommonStatusEnum.ENABLE.getStatus());
            reportMapper.insert(report);
            AjShareDO share = new AjShareDO().setCode(shareCode).setValidDays(7).setExpireTime(LocalDateTime.now().plusDays(1))
                    .setTokenSeed("seed-" + shareCode).setUrl("/report/aj/share-link/" + shareCode).setPassword(password)
                    .setReportCode(reportCode).setReportType("excel").setReportName("名稱-" + reportCode);
            shareMapper.insert(share);
        }

        /**
         * 預覽結果第 c 列從第 0 行起的值
         */
        private List<String> column(AjShareDocumentRespVO preview, int c) {
            JSONArray sheets = sheets(preview.getContent());
            List<JSONObject> cells = new ArrayList<>();
            for (Object o : sheets.getJSONObject(0).getJSONArray("celldata")) {
                JSONObject cell = (JSONObject) o;
                if (cell.getIntValue("c") == c) {
                    cells.add(cell);
                }
            }
            cells.sort((a, b) -> Integer.compare(a.getIntValue("r"), b.getIntValue("r")));
            List<String> values = new ArrayList<>();
            cells.forEach(cell -> values.add(cell.getJSONObject("v").getString("v")));
            return values;
        }

    }

}
