package cn.iocoder.yudao.module.report.service.ajreport.document.handler;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.ContentTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentImportRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.enums.ajreport.excel.AjExcelExportTypeEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfSystemFontFinder;
import cn.iocoder.yudao.module.report.framework.ajreport.core.pdf.AjPdfImporter;
import cn.iocoder.yudao.module.report.framework.ajreport.core.pdf.AjPdfPublicSnapshot;
import cn.iocoder.yudao.module.report.framework.ajreport.core.pdf.AjPdfSnapshotFiller;
import cn.iocoder.yudao.module.report.framework.ajreport.core.pdf.AjPdfWriter;
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.framework.ajreport.core.util.AjDashboardImageUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import cn.iocoder.yudao.module.report.service.ajreport.document.bo.AjDocumentExportBO;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONReader;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.json.JsonFactory;
import jakarta.annotation.Resource;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;

/**
 * AJ PDF 報表（套打）的處理類：只做 PDF 格式自己的內容驗證、取數填數、匯入匯出。
 * 報表的載入、型別與訪問許可權驗證、儲存時的編號與版本號核對在 AjDocumentService，對外的入口也只有它
 *
 * 芋道新增（AJ-Report 沒有 PDF 報表），儲存、預覽取數同 {@link AjDocumentWordHandler}，差異：
 * 1. content 是 yudao-univer 的 PDF 快照（IPdfUnitData），儲存時只按嚴格 JSON 驗證是一個物件，原樣存取；底圖（sourceDocumentRef.dataUri）隨快照儲存
 * 2. 預覽、匯出（含匿名分享）先只保留實際輸出的頁面、元素，再取數、填數，見 {@link AjPdfSnapshotFiller}：
 *    預覽只返回填好資料的快照，由瀏覽器生成 PDF；匿名分享返回按渲染白名單組裝的公開快照，見 {@link AjPdfPublicSnapshot}；
 *    匯出用 PDFBox 在底圖上疊加業務元素生成 PDF，見 {@link AjPdfWriter}，沒有 Word 的列印介面。不支援的元素、寫法匯出時報錯，不悄悄不畫
 * 3. 匯入 PDF 用 PDFBox 轉成快照，原 PDF 去掉活動內容後作為底圖，另返回去掉、改動的內容，見 {@link AjPdfImporter}；只做轉換，不儲存
 * 4. 中文字型同 Excel、Word 匯出 PDF（yudao.report.ajreport.excel.pdf-font-path，沒有時探測系統字型）；沒有文字時不載入字型
 *
 * @author 芋道原始碼
 */
@Slf4j
@Component
public class AjDocumentPdfHandler implements AjDocumentHandler {

    /**
     * PDF 快照的上限：16777215 位元組；這是本類報表自己的上限，與 content 列的容量無關
     */
    static final int CONTENT_MAX_BYTES = 16_777_215;
    /**
     * 嚴格 JSON 的解析器工廠：Jackson 預設不接受單引號、不帶引號的鍵、註解、尾逗號、NaN 等非標準寫法
     */
    private static final JsonFactory STRICT_JSON_FACTORY = new JsonFactory();

    @Resource
    private AjDataSetService dataSetService;

    @Resource
    private AjReportProperties properties;

    /**
     * 系統中文字型探測，可替換（測試用）
     */
    // TODO DONE @AI：使用 Lombok 生成 setter，供單測替換字型探測
    @Setter
    private AjPdfSystemFontFinder fontFinder = AjPdfSystemFontFinder.defaultFinder();

    @Override
    public String getType() {
        return AjReportTypeEnum.PDF.getType();
    }

    @Override
    public void validateDesign(AjDocumentDesignReqVO reqVO) {
        // 1. 驗證儲存的內容非空，且 UTF-8 位元組數不超過上限
        validateSaveLength(reqVO);

        // 2. 驗證內容是合法的 PDF 套打快照
        validateContent(reqVO.getContent());

        // 3. 驗證非空的查詢引數是 JSON 物件
        parseSetParam(reqVO.getSetParam());
    }

    @Override
    public AjDocumentDesignRespVO preview(AjReportDO report, String setParam, boolean restricted, boolean share) {
        // 預覽：取數、填數一次，只返回填好資料的快照，由瀏覽器生成 PDF（表格超出元素高度時由瀏覽器分頁），服務端不生成 PDF
        // report：報表，含內容；呼叫方已驗證存在、型別、訪問許可權
        // restricted：取數是否只接受資料集宣告的引數：沒有設計許可權的登入使用者為是；匿名分享另按匿名取數，見 expand
        // share：是否匿名分享：是則按匿名取數
        Expanded expanded = expand(report, setParam, restricted, share);
        // 1. 登入預覽：填好資料的快照與本次實際使用的查詢引數
        if (!share) {
            return buildPreviewRespVO(expanded);
        }
        // 2. 匿名分享：只返回報表名稱、型別和按渲染白名單組裝的公開快照（底圖頁為圖片），見 AjPdfPublicSnapshot；
        //    快照、查詢引數、繫結欄位、底圖原檔案不給匿名訪問。公開快照表達不了的寫法報錯，不改為返回原快照
        JSONObject snapshot = expanded.getSnapshot();
        if (!AjPdfPublicSnapshot.isSupported(snapshot)) {
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "匿名預覽不支援水印、書籤、起始頁碼、底圖原生文字編輯等寫法");
        }
        JSONObject baseOnly = AjPdfPublicSnapshot.baseOnly(snapshot);
        byte[] basePdf = baseOnly != null ? writePdf(report, baseOnly, true) : null;
        return new AjDocumentDesignRespVO().setReportName(report.getName()).setReportType(report.getType())
                .setContent(AjPdfPublicSnapshot.build(snapshot, basePdf).toJSONString());
    }

    @Override
    public AjDocumentExportBO export(AjReportDO report, String setParam, String exportType, boolean restricted, boolean share) {
        // 匯出 PDF：在底圖上疊加業務元素；匿名分享為公開輸出。PDF 報表只匯出 PDF，匯出型別不傳或傳 pdf
        if (exportType != null && ObjUtil.notEqual(exportType, AjExcelExportTypeEnum.PDF.getType())) {
            throw exception(AJ_DOCUMENT_EXPORT_TYPE_UNSUPPORTED, exportType);
        }
        return export(expand(report, setParam, restricted, share), share);
    }

    @Override
    public AjDocumentImportRespVO importFile(byte[] content, String fileName) {
        // 匯入 PDF：轉成快照返回；只做轉換，不寫庫
        // 1. 驗證檔案非空；檔案大小由宿主的上傳配置限制
        if (content == null || content.length == 0) {
            throw exception(AJ_PARAM_REQUIRED, "PDF 檔案");
        }
        // 2. 用 PDFBox 把 PDF 轉成快照；格式不對時提示原因，結構損壞時統一提示，原因只記日誌
        String name = StrUtil.isBlank(fileName) ? null : fileName.trim();
        AjPdfImporter.Result result;
        try {
            result = AjPdfImporter.read(content, name);
        } catch (ServiceException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            log.warn("[importFile][PDF 解析失敗]", ex);
            throw exception(AJ_PDF_IMPORT_FAILED, "不是有效的 PDF 檔案，或內容無法解析");
        }
        // 3. 轉出的快照超過內容列的容量時儲存不了（底圖按 base64 存，比檔案大約三分之一）：匯入時就提示
        String snapshot = result.getSnapshot().toJSONString();
        int bytes = snapshot.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > CONTENT_MAX_BYTES) {
            throw exception(AJ_PDF_JSON_TOO_LARGE, bytes, CONTENT_MAX_BYTES);
        }
        return new AjDocumentImportRespVO().setContent(snapshot)
                .setFileName(StrUtil.blankToDefault(name, "imported.pdf")).setPageCount(result.getPageCount())
                .setWarnings(BeanUtils.toBean(result.getWarnings(), AjDocumentImportRespVO.Warning.class));
    }

    /**
     * 填好資料的報表
     */
    @Getter
    @AllArgsConstructor
    private static final class Expanded {

        /**
         * 報表目錄
         */
        private final AjReportDO report;
        /**
         * 填好資料的 PDF 快照
         */
        private final JSONObject snapshot;
        /**
         * 本次實際使用的查詢引數 JSON
         */
        private final String setParam;

    }

    /**
     * 讀取庫裡儲存的快照，把資料集資料填進去，見類註解的差異 2
     *
     * @param reportCode      報表編碼；匿名分享取自分享記錄
     * @param requestSetParam 請求的查詢引數，可為空
     */
    private Expanded expand(AjReportDO report, String requestSetParam, boolean declaredParamsOnly, boolean share) {
        if (share) { // 按匿名分享取數：不採用呼叫方執行緒裡的後台登入身份，見 AjShareSecurityUtils#executeAsShare
            return AjShareSecurityUtils.executeAsShare(() -> expand(report, requestSetParam, false, false));
        }
        // 1. 驗證內容存在；報表的存在、型別、訪問許可權已由 AjDocumentService 驗證
        if (StrUtil.isBlank(report.getContent())) {
            throw exception(AJ_PDF_CONTENT_NOT_EXISTS);
        }
        // 2. 查詢引數：庫裡儲存的，請求帶了的按資料集、引數覆蓋（同 Word）
        JSONObject setParam = AjDocumentSetParamUtils.mergeSetParam(parseSetParam(report.getSetParam()),
                parseSetParam(requestSetParam));
        JSONObject snapshot = parseSnapshot(report.getContent());
        // 3. 取數：只看實際輸出的頁面、元素（隱藏、不在繪製順序裡的不取數、不返回）；快照引用、且 set_codes 登記過的資料集，
        //   每個只取一次；沒登記的佔位符保持原樣
        try {
            AjPdfSnapshotFiller.project(snapshot);
        } catch (RuntimeException ex) {
            log.warn("[expand][報表({}) 快照結構無法識別]", report.getCode(), ex);
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "快照結構無法識別");
        }
        Set<String> allowSetCodes = new HashSet<>(CollUtil.emptyIfNull(report.getSetCodes()));
        Map<String, List<JSONObject>> data = new HashMap<>();
        for (String setCode : AjPdfSnapshotFiller.collectSetCodes(snapshot)) {
            if (!allowSetCodes.contains(setCode)) {
                continue;
            }
            Map<String, Object> contextData = setParam == null ? null : new HashMap<>();
            if (setParam != null && setParam.get(setCode) instanceof Map) {
                contextData.putAll(setParam.getJSONObject(setCode));
            }
            PageResult<JSONObject> page = declaredParamsOnly
                    ? AjShareSecurityUtils.executeWithDeclaredParams(() -> dataSetService.getDataSetDataPage(setCode, contextData))
                    : dataSetService.getDataSetDataPage(setCode, contextData);
            data.put(setCode, page == null || page.getList() == null ? Collections.emptyList() : page.getList());
        }
        // 4. 填數：文字、列表、表格、圖片等元素的繫結與佔位符
        try {
            AjPdfSnapshotFiller.fill(snapshot, data);
        } catch (ServiceException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.warn("[expand][報表({}) 填數失敗]", report.getCode(), ex);
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "快照結構無法識別");
        }
        return new Expanded(report, snapshot, setParam == null ? "{}" : setParam.toJSONString());
    }

    /**
     * 組裝預覽結果：content 為填好資料的快照，setParam 為本次實際使用的查詢引數
     */
    private static AjDocumentDesignRespVO buildPreviewRespVO(Expanded expanded) {
        AjReportDO report = expanded.getReport();
        return BeanUtils.toBean(report, AjDocumentDesignRespVO.class, respVO -> respVO
                .setReportCode(report.getCode())
                .setReportId(report.getId()).setReportName(expanded.getReport().getName())
                .setReportType(expanded.getReport().getType()).setSetParam(expanded.getSetParam())
                .setContent(expanded.getSnapshot().toJSONString()));
    }

    /**
     * 把填好資料的快照生成 PDF，檔名為報表編碼；圖片除內嵌的外，只讀宿主檔案服務登記過的檔案（同 Word、Excel 匯出）
     *
     * @param publicOutput 是否公開輸出（匿名分享）：底圖頁渲染成圖片，不帶底圖的原始物件，見 AjPdfWriter
     */
    private AjDocumentExportBO export(Expanded expanded, boolean publicOutput) {
        byte[] pdf = writePdf(expanded.getReport(), expanded.getSnapshot(), publicOutput);
        return new AjDocumentExportBO(expanded.getReport().getCode() + ".pdf", pdf, ContentTypeEnum.PDF.getType());
    }

    /**
     * 把快照生成 PDF，規則見 {@link #export(Expanded, boolean)}
     */
    private byte[] writePdf(AjReportDO report, JSONObject snapshot, boolean publicOutput) {
        try {
            String fontPath = properties.getExcel() != null ? properties.getExcel().getPdfFontPath() : null;
            return AjPdfWriter.write(snapshot, url -> AjDashboardImageUtils.read(url, CONTENT_MAX_BYTES),
                    fontPath, fontFinder, publicOutput);
        } catch (ServiceException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            log.warn("[export][報表({}) 生成 PDF 失敗]", report.getCode(), ex);
            throw exception(AJ_PDF_EXPORT_FAILED, ex.getMessage());
        }
    }

    /**
     * 庫裡儲存的 PDF 快照
     */
    private static JSONObject parseSnapshot(String content) {
        try {
            JSONObject snapshot = JSON.parseObject(content);
            if (snapshot == null) {
                throw exception(AJ_PDF_JSON_INVALID);
            }
            return snapshot;
        } catch (JSONException ex) {
            throw exception(AJ_PDF_JSON_INVALID);
        }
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
            throw exception(AJ_PDF_JSON_TOO_LARGE, bytes, CONTENT_MAX_BYTES);
        }
    }

    /**
     * 內容必須是嚴格 JSON 的一個物件，其後只能有空白，同 AjDocumentWordHandler
     */
    private static void validateContent(String content) {
        try (JsonParser parser = STRICT_JSON_FACTORY.createParser(content)) {
            // 1. 頂層必須是物件，逐個讀完其中的值（不建物件樹）；未閉合時 Jackson 報錯
            if (parser.nextToken() != JsonToken.START_OBJECT) {
                throw exception(AJ_PDF_JSON_INVALID);
            }
            parser.skipChildren();
            // 2. 物件之後不能再有內容
            if (parser.nextToken() != null) {
                throw exception(AJ_PDF_JSON_INVALID);
            }
        } catch (JacksonException ex) {
            throw exception(AJ_PDF_JSON_INVALID);
        }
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
                throw exception(AJ_PDF_SET_PARAM_INVALID, "不是 JSON 物件");
            }
            // 2. 每個資料集的引數也必須是物件
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) parsed).entrySet()) {
                if (entry.getValue() != null && !(entry.getValue() instanceof Map)) {
                    throw exception(AJ_PDF_SET_PARAM_INVALID, "資料集 " + entry.getKey() + " 的引數不是 JSON 物件");
                }
            }
            return parsed instanceof JSONObject ? (JSONObject) parsed : new JSONObject((Map<String, Object>) parsed);
        } catch (JSONException ex) {
            throw exception(AJ_PDF_SET_PARAM_INVALID, "不是合法的 JSON");
        }
    }

}
