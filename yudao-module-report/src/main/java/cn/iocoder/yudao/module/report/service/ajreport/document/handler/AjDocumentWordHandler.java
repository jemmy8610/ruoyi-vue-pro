package cn.iocoder.yudao.module.report.service.ajreport.document.handler;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.file.FileNameUtil;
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
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.framework.ajreport.core.util.AjDashboardImageUtils;
import cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordDocxImporter;
import cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordDocxWriter;
import cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordPdfWriter;
import cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordSnapshotFiller;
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
 * AJ Word 報表的處理類：只做 Word 格式自己的內容驗證、取數展開、匯入匯出。
 * 報表的載入、型別與訪問許可權驗證、儲存時的編號與版本號核對在 AjDocumentService，對外的入口也只有它
 *
 * 芋道新增（AJ-Report 沒有 Word 報表），儲存同 {@link AjDocumentExcelHandler}（內容與報表在同一行，刪除、複製由 AjReportService 一行完成），差異：
 * 1. 儲存另驗證報表編號（Excel 現已同樣驗證）：報表刪除後同編碼重建時，拒絕舊設計器的儲存（新內容的版本號也從 0 開始，只靠版本號區分不了）
 * 2. 儲存按報表編號和版本號條件更新：報表被刪除後，晚到的儲存更新不到任何行，按報表不存在處理
 * 3. content 是 Univer 文件快照（IDocumentData），只按嚴格 JSON（瀏覽器 JSON.parse 能解析）驗證是一個物件，不解讀內部結構，原樣存取；
 *    setParam 同 Excel 寬鬆解析
 * 4. 預覽、匯出（含匿名分享）用同一份填好資料的快照：預覽返回它，匯出把它寫成 docx，見 {@link AjWordSnapshotFiller}、{@link AjWordDocxWriter}。
 *    資料集只取文件引用、且 set_codes 登記過的（Excel 只在匿名分享時限定）；查詢引數為庫裡儲存的，請求帶了的按資料集、引數覆蓋，
 *    預覽、匯出相同（Excel 匯出不用庫裡儲存的）
 *    為什麼不對齊？Word 的匯出要與預覽一致；後台與匿名分享按同一範圍取數
 * 5. 匯入 docx 用 POI 轉成快照，另返回不保留、降級的元素清單，見 {@link AjWordDocxImporter}；只做轉換，不儲存
 * 6. 列印（含匿名分享）用同一份填好資料的快照排版成 PDF，見 {@link AjWordPdfWriter}；取數同匯出。
 *    中文字型同 Excel 匯出 PDF（yudao.report.ajreport.excel.pdf-font-path，沒有時探測系統字型）
 *
 * @author 芋道原始碼
 */
@Slf4j
@Component
public class AjDocumentWordHandler implements AjDocumentHandler {

    /**
     * 文件內容的上限：16777215 位元組；這是本類報表自己的上限，與 content 列的容量無關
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
    @Setter
    private AjPdfSystemFontFinder fontFinder = AjPdfSystemFontFinder.defaultFinder();

    @Override
    public String getType() {
        return AjReportTypeEnum.WORD.getType();
    }

    @Override
    public void validateDesign(AjDocumentDesignReqVO reqVO) {
        // 1. 驗證儲存的內容非空，且 UTF-8 位元組數不超過上限
        validateSaveLength(reqVO);

        // 2. 驗證內容是合法的 Univer 文件快照
        validateContent(reqVO.getContent());

        // 3. 驗證非空的查詢引數是 JSON 物件
        parseSetParam(reqVO.getSetParam());
    }

    @Override
    public AjDocumentDesignRespVO preview(AjReportDO report, String setParam, boolean restricted, boolean share) {
        Expanded expanded = expand(report, setParam, restricted, share);
        if (share) {
            return new AjDocumentDesignRespVO().setReportName(report.getName()).setReportType(report.getType())
                    .setContent(expanded.getSnapshot().toJSONString());
        }
        return buildPreviewRespVO(expanded);
    }

    @Override
    public AjDocumentExportBO export(AjReportDO report, String setParam, String exportType, boolean restricted, boolean share) {
        // 匯出 docx：內容同預覽；Word 報表只匯出 docx，匯出型別不傳或傳 word
        if (exportType != null && ObjUtil.notEqual(exportType, AjExcelExportTypeEnum.WORD.getType())) {
            throw exception(AJ_DOCUMENT_EXPORT_TYPE_UNSUPPORTED, exportType);
        }
        return export(expand(report, setParam, restricted, share));
    }

    @Override
    public AjDocumentExportBO print(AjReportDO report, String setParam, boolean restricted, boolean share) {
        return print(expand(report, setParam, restricted, share));
    }

    @Override
    public AjDocumentImportRespVO importFile(byte[] content, String fileName) {
        // 匯入 docx：轉成文件快照返回；只做轉換，不寫庫
        // 1. 驗證檔案非空；檔案大小由宿主的上傳配置限制，docx 裡可能有不匯入的部件，不按快照容量攔檔案本身
        if (content == null || content.length == 0) {
            throw exception(AJ_PARAM_REQUIRED, "Word 檔案");
        }
        // 2. 用 POI 把 docx 轉成 Univer 文件快照；格式不對時提示原因，結構損壞時統一提示，原因只記日誌
        AjWordDocxImporter.Result result;
        try {
            result = AjWordDocxImporter.read(content, StrUtil.isBlank(fileName) ? null : FileNameUtil.mainName(fileName));
        } catch (ServiceException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            log.warn("[importFile][docx 解析失敗]", ex);
            throw exception(AJ_WORD_IMPORT_FAILED, "不是有效的 docx 檔案，或內容無法解析");
        }
        // 3. 轉出的快照超過內容列的容量時儲存不了（圖片轉成文字後會比檔案大）：匯入時就提示，不等到編輯完儲存才報
        String snapshot = result.getSnapshot().toJSONString();
        int bytes = snapshot.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > CONTENT_MAX_BYTES) {
            throw exception(AJ_WORD_JSON_TOO_LARGE, bytes, CONTENT_MAX_BYTES);
        }
        return new AjDocumentImportRespVO().setContent(snapshot)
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
         * 填好資料的文件快照
         */
        private final JSONObject snapshot;
        /**
         * 本次實際使用的查詢引數 JSON
         */
        private final String setParam;

    }

    /**
     * 讀取庫裡儲存的文件，把資料集資料填進去，見類註解的差異 4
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
            throw exception(AJ_WORD_CONTENT_NOT_EXISTS);
        }
        // 2. 查詢引數：庫裡儲存的，請求帶了的按資料集、引數覆蓋
        JSONObject setParam = AjDocumentSetParamUtils.mergeSetParam(parseSetParam(report.getSetParam()),
                parseSetParam(requestSetParam));
        JSONObject snapshot = parseSnapshot(report.getContent());
        // 3. 取數：文件引用、且 set_codes 登記過的資料集，每個只取一次；沒登記的佔位符保持原樣
        Set<String> allowSetCodes = new HashSet<>(CollUtil.emptyIfNull(report.getSetCodes()));
        Map<String, List<JSONObject>> data = new HashMap<>();
        for (String setCode : AjWordSnapshotFiller.collectSetCodes(snapshot)) {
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
        // 4. 填數：明細行迴圈、內容控制元件、文字佔位符、頁首頁尾
        try {
            AjWordSnapshotFiller.fill(snapshot, data);
        } catch (ServiceException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.warn("[expand][報表({}) 填數失敗]", report.getCode(), ex);
            throw exception(AJ_WORD_TEMPLATE_UNSUPPORTED, "文件結構無法識別");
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
     * 把填好資料的快照寫成 docx，檔名為報表編碼；插入的圖片除嵌入的外，只讀宿主檔案服務登記過的檔案（同 Excel 匯出）
     */
    private static AjDocumentExportBO export(Expanded expanded) {
        try {
            byte[] docx = AjWordDocxWriter.write(expanded.getSnapshot(), url -> AjDashboardImageUtils.read(url, CONTENT_MAX_BYTES));
            return new AjDocumentExportBO(expanded.getReport().getCode() + ".docx", docx, ContentTypeEnum.DOCX.getType());
        } catch (ServiceException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw exception(AJ_WORD_EXPORT_FAILED, ex.getMessage());
        }
    }

    /**
     * 把填好資料的快照排版成 PDF，檔名為報表編碼；圖片讀取同 docx 匯出；找不到中文字型時報錯（同 Excel 匯出 PDF）
     */
    private AjDocumentExportBO print(Expanded expanded) {
        try {
            String fontPath = properties.getExcel() != null ? properties.getExcel().getPdfFontPath() : null;
            byte[] pdf = AjWordPdfWriter.write(expanded.getSnapshot(), url -> AjDashboardImageUtils.read(url, CONTENT_MAX_BYTES),
                    fontPath, fontFinder);
            return new AjDocumentExportBO(expanded.getReport().getCode() + ".pdf", pdf, ContentTypeEnum.PDF.getType());
        } catch (ServiceException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            log.warn("[print][報表({}) 排版 PDF 失敗]", expanded.getReport().getCode(), ex);
            throw exception(AJ_WORD_EXPORT_FAILED, ex.getMessage());
        }
    }

    /**
     * 庫裡儲存的文件快照
     */
    private static JSONObject parseSnapshot(String content) {
        try {
            JSONObject snapshot = JSON.parseObject(content);
            if (snapshot == null) {
                throw exception(AJ_WORD_JSON_INVALID);
            }
            return snapshot;
        } catch (JSONException ex) {
            throw exception(AJ_WORD_JSON_INVALID);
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
            throw exception(AJ_WORD_JSON_TOO_LARGE, bytes, CONTENT_MAX_BYTES);
        }
    }

    /**
     * 內容必須是嚴格 JSON 的一個物件，其後只能有空白，見類註解的差異 3
     */
    private static void validateContent(String content) {
        try (JsonParser parser = STRICT_JSON_FACTORY.createParser(content)) {
            // 1. 頂層必須是物件，逐個讀完其中的值（不建物件樹）；未閉合時 Jackson 報錯
            if (parser.nextToken() != JsonToken.START_OBJECT) {
                throw exception(AJ_WORD_JSON_INVALID);
            }
            parser.skipChildren();
            // 2. 物件之後不能再有內容
            if (parser.nextToken() != null) {
                throw exception(AJ_WORD_JSON_INVALID);
            }
        } catch (JacksonException ex) {
            throw exception(AJ_WORD_JSON_INVALID);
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
                throw exception(AJ_WORD_SET_PARAM_INVALID, "不是 JSON 物件");
            }
            // 2. 每個資料集的引數也必須是物件
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) parsed).entrySet()) {
                if (entry.getValue() != null && !(entry.getValue() instanceof Map)) {
                    throw exception(AJ_WORD_SET_PARAM_INVALID, "資料集 " + entry.getKey() + " 的引數不是 JSON 物件");
                }
            }
            return parsed instanceof JSONObject ? (JSONObject) parsed : new JSONObject((Map<String, Object>) parsed);
        } catch (JSONException ex) {
            throw exception(AJ_WORD_SET_PARAM_INVALID, "不是合法的 JSON");
        }
    }

}
