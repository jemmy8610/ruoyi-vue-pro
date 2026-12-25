package cn.iocoder.yudao.module.report.service.ajreport.document.handler;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.ContentTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentImportRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.enums.ajreport.excel.AjExcelExportTypeEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjExcelChartUtil;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjExcelPreviewUtil;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjExcelSheetExpander;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfSystemFontFinder;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjUniverSnapshotReader;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjUniverSnapshotUtil;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjUniverSnapshotWriter;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjXlsxSnapshotImporter;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjXlsDocxWriter;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjXlsExportUtil;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjXlsPdfWriter;
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.framework.ajreport.core.util.AjDashboardImageUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import cn.iocoder.yudao.module.report.service.ajreport.document.bo.AjDocumentExportBO;
import cn.iocoder.yudao.module.system.api.dict.DictDataApi;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONReader;
import jakarta.annotation.Resource;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Predicate;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;

/**
 * AJ Excel 報表的處理類，移植自 AJ-Report 的 ReportExcelServiceImpl：只做 Excel 格式自己的內容驗證、取數展開、匯入匯出。
 * 報表的載入、型別與訪問許可權驗證、儲存時的編號與版本號核對在 AjDocumentService，對外的入口也只有它
 *
 * 與 AJ 原版的差異：
 * 1. 儲存：POST 新增、PUT 更新合併為按 reportCode 新增或更新；儲存前驗證報表目錄裡存在該編碼且型別是 Excel；超長拒絕，不截斷；
 *    content 必須是帶格式版本標記的 Univer 工作簿快照，見差異 11
 *    為什麼不對齊？源新增時先刪掉同編碼的舊記錄再插入，不查報表目錄，任意編碼都能寫入；設計器只有一個儲存入口，長度上限見 VO 與下面的常量
 * 2. 預覽、匯出：資料集編碼與工作簿以庫裡儲存的為準（源的預覽也是用庫裡的覆蓋請求體，匯出也只取庫裡的工作簿）；
 *    請求體只取 setParam，預設規則同源：預覽在 setParam 為空（null、空白）時用庫裡儲存的，非空（含 {}）時用請求的；
 *    匯出只用請求的 setParam，為空時不帶引數（資料集按沒有請求引數的語義取數），不回退庫裡儲存的；匿名分享的預覽、匯出同管理後台
 *    匯出不再使用前端上傳的 rowDatas，PDF 的樣式取自服務端展開後的工作簿
 *    為什麼不對齊？源只在匯出 PDF 時用 rowDatas 取樣式，xlsx 不用；這裡 PDF 的樣式改從儲存的範本取，與預覽看到的一致，也不再信任請求裡的表格資料
 * 3. 匯出 PDF 用 PDFBox，只轉第一個工作表，見 {@link AjXlsPdfWriter}；檔名 {reportCode}.xlsx、xlsx 匯出同源；
 *    匯出型別 exportType 取 excel、pdf、word，見 {@link AjExcelExportTypeEnum}
 *    為什麼不對齊？源用 iText 也只轉第一個工作表（getSheetAt(0)），差異只在 PDF 庫；匯出型別源取 gaea_template_excel、gaea_template_pdf，
 *    前後端隨 Univer 切換一起改為更直白的取值
 * 4. 分享用的三個內部方法：資料集只取庫裡儲存的 set_codes 裡登記過的，範本裡引用其他資料集的佔位符不展開（隻影響匿名分享）
 *    為什麼不對齊？源的分享預覽會展開範本裡引用的任意資料集；限定為設計時登記過的，是匿名訪問的資料範圍邊界
 * 5. 儲存帶版本號做樂觀鎖（源不驗證）；內容與報表在同一行，按報表編號和版本號條件更新，與修改基本資訊共用一個版本號；
 *    另驗證報表編號與設計器開啟時詳情返回的一致，報表刪除後同編碼重建時，舊設計器（或晚到的儲存請求）不會寫進新報表
 *    為什麼不對齊？源不驗證版本號，併發儲存會互相覆蓋
 * 6. 預覽（含匿名分享）的公式結果按展開後的資料重算，與匯出的 xlsx、PDF 走同一條 POI 計算路徑，見 {@link AjXlsExportUtil#recalculateFormulas}；圖表的 chartData 取重算後的單元格
 *    為什麼不對齊？源預覽顯示設計器儲存的舊結果（對著未展開的佔位符算出的 0、#VALUE!），與匯出檔案不一致
 * 7. 芋道新增檢視設定（存在工作簿 JSON 裡，見 AjExcelSheetConstants#KEY_VIEW_CONFIG）：預覽按宿主字典填入查詢引數的下拉選項；
 *    匯出 xlsx 寫入插入的圖片、按選定的紙張方向寫頁面設定，PDF 按同一方向畫（上游跟進 UP-F01、UP-06、UP-F03）
 * 8. 匯出 xlsx 時，純表格範本（沒有公式、圖片、圖表、富文字，見 AjXlsExportUtil#isStreamable）不論資料多少都流式寫出：
 *    動態單元格延遲生成，寫到哪一行才生成（見 AjXlsExportUtil#writeXlsxStreaming），值、樣式、合併、邊框、隱藏行同記憶體寫出；
 *    有公式、圖片、圖表、富文字的範本仍在記憶體裡建整本工作簿寫出（原因見 AjXlsExportUtil#isStreamable）；它們與 PDF 的動態單元格同樣延遲生成，
 *    建工作簿時寫到哪一行才生成，不與工作簿同時留著整份展開後的 JSON；預覽不變
 *    為什麼不對齊？源逐格深複製展開結果並在記憶體裡建整個工作簿，十萬行層級的匯出記憶體溢位，拖垮整個服務（上游 I9AKF7）
 * 9. 預覽（含匿名分享）把單元格里的換行（\r\n、\n、\r）轉成富文字並撐高所在行，見 {@link AjExcelPreviewUtil#applyLineBreaks}
 *    為什麼不對齊？源預覽裡普通文字的換行不換行、行高不變，多行內容只顯示第一行（上游 ICC9BM），與匯出的 xlsx、PDF 不一致
 * 10. 芋道新增匯出 Word（exportType 為 word，檔名 {reportCode}.docx）：後台與匿名分享同 xlsx、PDF 的取數、展開與引數驗證，
 *    工作簿同 PDF 再寫入插入的圖片，第一個工作表寫成可編輯的表格，見 {@link AjXlsDocxWriter}
 *    為什麼不對齊？源沒有 Word 匯出；產品行為參考積木報表的「匯出 Word」，圖表等能力邊界見 AjXlsDocxWriter
 * 11. 表格引擎由 Luckysheet 換成 Univer（上游跟進 AF.24）：content 落庫與介面都是 Univer 工作簿快照（IWorkbookData），
 *    儲存、詳情是範本快照，預覽（含匿名分享）返回展開後的快照，其中公式格只帶服務端重算後的值。
 *    展開、公式重算、圖表、xlsx、PDF、Word 的演算法不變，仍在內部模型（工作表陣列）上執行：讀範本經 {@link AjUniverSnapshotReader}，
 *    出預覽經 {@link AjUniverSnapshotWriter}。儲存與讀取都只認帶格式版本標記的快照，其他內容按格式不正確處理；
 *    另有匯入：上傳的 xlsx 由服務端用 POI 直接轉成快照返回，不落庫，見 {@link #importFile}
 *    為什麼不對齊？源的設計器、檢視器是 Luckysheet（已停止維護並歸檔），content 是它的工作表陣列
 *
 * @author 芋道原始碼
 */
@Component
@Slf4j
public class AjDocumentExcelHandler implements AjDocumentHandler {

    /**
     * 報表內容的上限：16777215 位元組（上游跟進 UP-08）；這是 Excel 報表自己的上限，與 content 列的容量無關
     *
     * 原為 text 的 65535 位元組：樣式較多、帶嵌入圖片的範本儲存被拒絕
     */
    static final int CONTENT_MAX_BYTES = 16_777_215;

    @Resource
    private AjDataSetService dataSetService;

    @Resource
    private AjReportProperties properties;

    @Resource
    private DictDataApi dictDataApi;

    /**
     * 系統中文字型探測，可替換（測試用）
     */
    @Setter
    private AjPdfSystemFontFinder fontFinder = AjPdfSystemFontFinder.defaultFinder();

    @Override
    public String getType() {
        return AjReportTypeEnum.EXCEL.getType();
    }

    @Override
    public void validateDesign(AjDocumentDesignReqVO reqVO) {
        // 1. 驗證儲存的內容非空，且 UTF-8 位元組數不超過上限
        validateSaveLength(reqVO);

        // 2. 驗證內容是合法的 Univer 工作簿快照
        parseSnapshot(reqVO.getContent());

        // 3. 驗證非空的查詢引數是 JSON 物件
        parseSetParam(reqVO.getSetParam());
    }

    @Override
    public AjDocumentDesignRespVO preview(AjReportDO report, String setParam, boolean restricted, boolean share) {
        return buildPreviewRespVO(expand(report, setParam, true, restricted, share, null), share);
    }

    @Override
    public AjDocumentExportBO export(AjReportDO report, String setParam, String exportType, boolean restricted, boolean share) {
        AjExcelExportTypeEnum type = validateExportType(exportType);
        return export(expand(report, setParam, false, restricted, share, type), type);
    }

    @Override
    public AjDocumentImportRespVO importFile(byte[] content, String fileName) {
        // 匯入 xlsx：用 POI 直接轉成 Univer 工作簿快照返回；只做轉換，不寫庫
        // 1. 驗證檔案非空；檔案本身就超過內容列的容量時，轉出的快照也存不下，不必解析
        if (content == null || content.length == 0) {
            throw exception(AJ_PARAM_REQUIRED, "Excel 檔案");
        }
        if (content.length > CONTENT_MAX_BYTES) {
            throw exception(AJ_EXCEL_JSON_TOO_LARGE, content.length, CONTENT_MAX_BYTES);
        }
        // 2. 用 POI 把 xlsx 轉成 Univer 工作簿快照；不是 xlsx 或結構損壞時統一提示，原因只記日誌
        String snapshot;
        try {
            snapshot = AjXlsxSnapshotImporter.importXlsx(content).toJSONString();
        } catch (IOException | RuntimeException ex) {
            log.warn("[importFile][xlsx 解析失敗]", ex);
            throw exception(AJ_EXCEL_IMPORT_FAILED, "不是有效的 xlsx 檔案，或內容無法解析");
        }
        // 3. 轉出的快照超過內容列的容量時儲存不了（圖片轉成文字後會比檔案大）：匯入時就提示，不等到編輯完儲存才報
        int bytes = snapshot.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > CONTENT_MAX_BYTES) {
            throw exception(AJ_EXCEL_JSON_TOO_LARGE, bytes, CONTENT_MAX_BYTES);
        }
        return new AjDocumentImportRespVO().setContent(snapshot).setWarnings(Collections.emptyList());
    }

    @Override
    public AjDocumentDesignRespVO getShareDetail(AjReportDO report) {
        return new AjDocumentDesignRespVO().setReportCode(report.getCode()).setReportName(report.getName())
                .setReportType(report.getType()).setSetCodes(report.getSetCodes()).setSetParam(report.getSetParam())
                .setContent(report.getContent());
    }

    /**
     * 展開後的報表
     */
    @Getter
    @AllArgsConstructor
    private static final class Expanded {

        /**
         * 報表，含庫裡儲存的 Excel 內容
         */
        private final AjReportDO report;
        /**
         * 展開資料集之後的工作表
         */
        private final List<JSONObject> sheets;
        /**
         * 本次實際使用的查詢引數 JSON
         */
        private final String setParam;
        /**
         * 是否流式寫出 xlsx：匯出 xlsx 且範本可流式寫出時為是，動態單元格已延遲生成，見類註解的差異 8
         */
        private final boolean streaming;

    }

    /**
     * 讀取庫裡儲存的工作簿，把資料集資料展開進去
     *
     * @param useSavedSetParam 請求的查詢引數為空時是否用庫裡儲存的：預覽是，匯出否（同源）
     * @param registeredOnly   是否只展開 set_codes 裡登記過的資料集
     * @param share            是否匿名分享
     * @param exportType       匯出型別，呼叫前已驗證；為 null 時是預覽。匯出時動態單元格延遲生成，xlsx 且範本可流式寫出時流式寫出，見類註解的差異 8
     */
    private Expanded expand(AjReportDO report, String requestSetParam, boolean useSavedSetParam, boolean registeredOnly,
                            boolean share, AjExcelExportTypeEnum exportType) {
        // 1. 驗證內容存在；報表的存在、型別、訪問許可權已由 AjDocumentService 驗證
        if (StrUtil.isBlank(report.getContent())) {
            throw exception(AJ_EXCEL_CONTENT_NOT_EXISTS);
        }

        // 2.1 解析查詢引數、工作簿：請求帶了查詢引數（含 {}）就用請求的；為空時預覽用庫裡儲存的，匯出不帶引數（同源）
        String setParamText = StrUtil.isNotBlank(requestSetParam) || !useSavedSetParam ? requestSetParam : report.getSetParam();
        JSONObject setParam = parseSetParam(setParamText);
        List<JSONObject> sheets = readSheets(report.getContent());

        // 2.2 展開資料集資料：匿名分享、沒有設計許可權的登入使用者只允許 set_codes 裡登記過的資料集；單元格數不限制，同源
        //    匯出（xlsx、PDF）時動態單元格延遲生成（建工作簿時才逐個生成），xlsx 且範本可流式寫出時流式寫出，見類註解的差異 8
        Predicate<String> filter = registeredOnly ? new HashSet<>(CollUtil.emptyIfNull(report.getSetCodes()))::contains : null;
        boolean streaming = exportType == AjExcelExportTypeEnum.EXCEL && AjXlsExportUtil.isStreamable(sheets);
        AjExcelSheetExpander expander = new AjExcelSheetExpander(dataSetService, setParam, filter)
                .setDeferDynamicCells(exportType != null);
        // 匿名分享按匿名取數（不採用執行緒裡的登入身份）；沒有設計許可權的登入使用者只接受資料集宣告的引數，登入使用者變數照常
        if (share) {
            AjShareSecurityUtils.executeAsShare(() -> {
                expander.expand(sheets);
                return null;
            });
        } else if (registeredOnly) {
            AjShareSecurityUtils.executeWithDeclaredParams(() -> {
                expander.expand(sheets);
                return null;
            });
        } else {
            expander.expand(sheets);
        }

        // 3. 組裝展開結果
        return new Expanded(report, sheets, setParam == null ? "{}" : setParamText, streaming);
    }

    /**
     * 組裝 Excel 預覽結果
     *
     * @param expanded 工作簿展開結果
     * @param share 是否匿名分享：是則不帶編號、版本號、審計欄位
     */
    // TODO DONE @AI：已按預覽步驟補充方法內註解
    private AjDocumentDesignRespVO buildPreviewRespVO(Expanded expanded, boolean share) {
        // 1. 按展開後的資料重算公式，並把多行單元格轉成富文字、撐高行
        AjXlsExportUtil.recalculateFormulas(expanded.getSheets());
        AjExcelPreviewUtil.applyLineBreaks(expanded.getSheets());

        // 2. 從處理後的單元格重新整理圖表資料，使圖表與表格顯示一致
        AjExcelChartUtil.refreshCharts(expanded.getSheets());

        // 3. 按宿主字典填充查詢引數的可選項
        fillDictOptions(expanded.getSheets());

        // 4. 組裝預覽響應，將工作簿寫為 Univer 快照，公式格只帶重算值（見類註解的差異 11）
        AjReportDO report = expanded.getReport();
        AjDocumentDesignRespVO respVO = share ? new AjDocumentDesignRespVO().setSetCodes(report.getSetCodes())
                : BeanUtils.toBean(report, AjDocumentDesignRespVO.class).setReportId(report.getId());
        return respVO.setReportCode(report.getCode()).setReportName(report.getName()).setReportType(report.getType())
                .setSetParam(expanded.getSetParam())
                .setContent(AjUniverSnapshotWriter.writePreview(expanded.getSheets()).toJSONString());
    }

    /**
     * 檢視設定裡配了字典型別的查詢引數（見 AjExcelSheetConstants#KEY_VIEW_CONFIG），按宿主字典填入下拉選項 options，
     * 只取開啟的字典資料（上游跟進 UP-F01）。檢視器（含匿名分享，它取不到字典介面）據此渲染下拉框；只改返回給檢視器的內容，不改儲存的範本。
     * 字典讀取失敗時不填，檢視器按文字框顯示
     */
    private void fillDictOptions(List<JSONObject> sheets) {
        // 1. 檢視設定裡的查詢引數：{ 資料集編碼: { 引數名: 設定 } }
        JSONObject viewConfig = AjXlsExportUtil.getViewConfig(sheets);
        JSONObject params = viewConfig != null && viewConfig.get("params") instanceof JSONObject
                ? viewConfig.getJSONObject("params") : null;
        if (params == null) {
            return;
        }
        for (Object group : params.values()) {
            if (!(group instanceof JSONObject)) {
                continue;
            }
            for (Object item : ((JSONObject) group).values()) {
                // 2. 只處理配了字典型別的引數
                JSONObject paramConfig = item instanceof JSONObject ? (JSONObject) item : null;
                String dictType = paramConfig != null && paramConfig.get("dictType") instanceof String
                        ? paramConfig.getString("dictType") : null;
                if (StrUtil.isBlank(dictType)) {
                    continue;
                }
                // 3. 填入開啟的字典資料；讀取失敗時不填，檢視器按文字框顯示
                try {
                    paramConfig.put("options", convertList(dictDataApi.getDictDataList(dictType),
                            dictData -> new JSONObject().fluentPut("label", dictData.getLabel()).fluentPut("value", dictData.getValue()),
                            dictData -> CommonStatusEnum.isEnable(dictData.getStatus())));
                } catch (RuntimeException ex) {
                    log.warn("[fillDictOptions][字典({}) 讀取失敗，查詢引數按文字框顯示]", dictType, ex);
                }
            }
        }
    }

    /**
     * 把展開後的工作簿寫成 xlsx、PDF 或 Word（docx）檔案，檔名為報表編碼
     *
     * @param expanded   展開後的報表
     * @param exportType 匯出型別，呼叫前已驗證
     * @return 檔案
     */
    private AjDocumentExportBO export(Expanded expanded, AjExcelExportTypeEnum exportType) {
        String fileName = expanded.getReport().getCode();
        try {
            // 1. Excel：直接把工作簿寫成 xlsx；插入的圖片除嵌入的外，只讀宿主檔案服務登記過的檔案（同大屏匯出），
            //    單張上限同內容列容量（嵌入圖片能達到的大小），見 AjXlsExportUtil#writeImages
            if (exportType == AjExcelExportTypeEnum.EXCEL) {
                return new AjDocumentExportBO(fileName + ".xlsx", toXlsx(expanded), ContentTypeEnum.OCTET_STREAM.getType());
            }
            // 2. Word：工作簿同 PDF，另寫入插入的圖片（讀取同 xlsx），再把第一個工作表寫成表格，見類註解的差異 10
            if (exportType == AjExcelExportTypeEnum.WORD) {
                try (XSSFWorkbook workbook = AjXlsExportUtil.buildDocxWorkbook(expanded.getSheets(),
                        url -> AjDashboardImageUtils.read(url, CONTENT_MAX_BYTES))) {
                    return new AjDocumentExportBO(fileName + ".docx", AjXlsDocxWriter.write(workbook), ContentTypeEnum.DOCX.getType());
                }
            }
            // 3. PDF：先生成 POI 工作簿，再按第一個工作表渲染
            try (XSSFWorkbook workbook = AjXlsExportUtil.buildPdfWorkbook(expanded.getSheets())) {
                byte[] pdf = AjXlsPdfWriter.write(workbook, properties.getExcel().getPdfFontPath(), fontFinder);
                return new AjDocumentExportBO(fileName + ".pdf", pdf, ContentTypeEnum.OCTET_STREAM.getType());
            }
        } catch (ServiceException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw exception(AJ_EXCEL_EXPORT_FAILED, ex.getMessage());
        }
    }

    /**
     * 寫 xlsx：純表格範本一律流式寫出，不設單元格數閾值；其他範本在記憶體裡建整本工作簿寫出，見類註解的差異 8
     */
    private byte[] toXlsx(Expanded expanded) throws IOException {
        // 1. 純表格範本：流式寫出，延遲生成的單元格寫到哪一行才生成
        if (expanded.isStreaming()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            AjXlsExportUtil.writeXlsxStreaming(expanded.getSheets(), out);
            return out.toByteArray();
        }
        // 2. 有公式、圖片、圖表、富文字的範本：在記憶體裡建整本工作簿寫出，延遲生成的單元格建到哪一行才生成
        return AjXlsExportUtil.toXlsxBytes(expanded.getSheets(), url -> AjDashboardImageUtils.read(url, CONTENT_MAX_BYTES));
    }

    /**
     * 驗證匯出型別，見 {@link AjExcelExportTypeEnum}
     *
     * @return 匯出型別
     */
    private static AjExcelExportTypeEnum validateExportType(String exportType) {
        AjExcelExportTypeEnum type = AjExcelExportTypeEnum.of(exportType);
        if (type == null) {
            throw exception(AJ_EXCEL_EXPORT_TYPE_UNSUPPORTED, exportType);
        }
        return type;
    }

    /**
     * 驗證儲存的內容非空、不超過內容上限；查詢引數的長度由 AjDocumentDesignReqVO 驗證
     */
    private static void validateSaveLength(AjDocumentDesignReqVO reqVO) {
        if (StrUtil.isBlank(reqVO.getContent())) {
            throw exception(AJ_PARAM_REQUIRED, "報表內容");
        }
        int bytes = reqVO.getContent().getBytes(StandardCharsets.UTF_8).length;
        if (bytes > CONTENT_MAX_BYTES) {
            throw exception(AJ_EXCEL_JSON_TOO_LARGE, bytes, CONTENT_MAX_BYTES);
        }
    }

    /**
     * 內容必須是帶格式版本標記的 Univer 工作簿快照，見類註解的差異 11
     */
    private static JSONObject parseSnapshot(String content) {
        try {
            return AjUniverSnapshotUtil.parse(content);
        } catch (IllegalArgumentException ex) {
            throw exception(AJ_EXCEL_JSON_INVALID);
        }
    }

    /**
     * 庫裡儲存的快照讀成內部模型的工作表陣列，供展開、重算、匯出使用
     */
    private static List<JSONObject> readSheets(String content) {
        return AjUniverSnapshotReader.read(parseSnapshot(content));
    }

    /**
     * 解析查詢引數：形如 {資料集編碼: {引數名: 值}} 的 JSON 物件
     *
     * @return 為空、JSON 的 null 時返回 null
     */
    @SuppressWarnings("unchecked")
    private static JSONObject parseSetParam(String setParam) {
        if (StrUtil.isBlank(setParam)) {
            return null;
        }
        try {
            // 1. 頂層必須是物件，JSON 的 null 按沒有引數處理。查詢引數允許無引號的鍵和單引號
            Object parsed = JSON.parse(setParam, JSONReader.Feature.AllowUnQuotedFieldNames);
            if (parsed == null) {
                return null;
            }
            if (!(parsed instanceof Map)) {
                throw exception(AJ_EXCEL_SET_PARAM_INVALID, "不是 JSON 物件");
            }
            // 2. 每個資料集的引數也必須是物件
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) parsed).entrySet()) {
                if (entry.getValue() != null && !(entry.getValue() instanceof Map)) {
                    throw exception(AJ_EXCEL_SET_PARAM_INVALID, "資料集 " + entry.getKey() + " 的引數不是 JSON 物件");
                }
            }
            return parsed instanceof JSONObject ? (JSONObject) parsed : new JSONObject((Map<String, Object>) parsed);
        } catch (JSONException ex) {
            throw exception(AJ_EXCEL_SET_PARAM_INVALID, "不是合法的 JSON");
        }
    }

}
