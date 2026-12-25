package cn.iocoder.yudao.module.report.framework.ajreport.core.pdf;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.io.file.FileNameUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSFloat;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSNumber;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageTree;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_PDF_IMPORT_FAILED;

/**
 * 用 PDFBox 把 PDF 檔案轉成 PDF 套打快照（yudao-univer 的 IPdfUnitData）：原 PDF 作為底圖，每頁一張，元素為空
 *
 * 結果同 yudao-univer 瀏覽器匯入（pdf-io.service.ts 的 fallbackReadFileAsOverlay + ImportPdfSourceCommand，提交 4b140af）：
 * 1. sourceDocumentRef：id 為 src- 加 6 位隨機串，fileName、mimeType（application/pdf）、dataUri（base64 的 data URI）、pageCount
 * 2. 每頁：id 為 page- 加 6 位隨機串，title 為「Page 序號」，sourcePageNumber 為從 1 開始的頁序號，
 *    pageSize 為該頁 MediaBox 的寬高（preset 為 CUSTOM），backgroundColor 為白色；document.pageSize 為第一頁的尺寸
 * 3. 頁面自身的旋轉（/Rotate）隨底圖保留，不寫進 rotation（同 yudao-univer）；帶旋轉、頁面框（MediaBox）原點不是 (0, 0)、
 *    或裁剪框（CropBox）與頁面框不一致的頁面拒絕，同前端瀏覽器匯入（AJ_PDF_DECODE_OPTIONS 的 rejectRotatedOrCroppedPages）
 *
 * 與 yudao-univer 的差異：
 * 1. 底圖是經 {@link AjPdfSanitizer} 去掉活動內容後重新儲存的 PDF，不是原檔案位元組；去掉的內容作為提示返回
 * 2. 有開啟密碼的 PDF 拒絕（yudao-univer 忽略加密，解析失敗時按 A4 一頁處理）；不是 PDF、沒有頁面時拒絕
 * 3. 帶旋轉、或裁剪框與頁面框不一致的頁面拒絕（yudao-univer 預設接受）：後台匯出可以原樣保留這類底圖，
 *    但匿名分享把底圖渲染成圖片時方向、顯示範圍與疊加座標對不上（見 AjPdfWriter#rasterBasePage），
 *    在入口拒絕，同一份範本不會出現後台可用、分享不可用。已儲存的範本不受影響：後台照常匯出，匿名分享仍按頁報錯。
 *    頁面框原點不是 (0, 0) 的頁面只為與瀏覽器匯入一致而拒絕：輸出按頁面框定位，已儲存的這類別範本後台、匿名分享都照常匯出
 *
 * 鏈路位置：只做轉換，不儲存。匯入介面把結果快照與 warnings 返回給前端；庫裡儲存的是快照 JSON（含底圖的 data URI），
 * 沒有單獨的 PDF 檔案。
 * 與 Word、Excel 匯入器的差異：Word、Excel 把檔案內容轉成文件、單元格，PDF 不解析內容，原頁面整體作為底圖保留，元素為空，由使用者在其上套打
 *
 * @author 芋道原始碼
 */
public final class AjPdfImporter {

    /**
     * PDF 檔案頭在檔案開頭多少位元組內：同 PDF 閱讀器的寬鬆做法，允許前面有少量垃圾位元組
     */
    private static final int HEADER_SEARCH_BYTES = 1024;

    private AjPdfImporter() {
    }

    /**
     * 轉換結果
     */
    @Getter
    @AllArgsConstructor
    public static class Result {

        /**
         * PDF 快照
         */
        private final JSONObject snapshot;
        /**
         * 頁數
         */
        private final int pageCount;
        /**
         * 去掉、改動的內容
         */
        private final List<AjPdfSanitizer.Warning> warnings;

    }

    /**
     * 讀取 PDF
     *
     * @param content  PDF 檔案內容
     * @param fileName 檔名（含副檔名），可為 null
     * @return 快照與提示
     */
    public static Result read(byte[] content, String fileName) throws IOException {
        // 1. 驗證是 PDF：檔案頭 %PDF-
        if (!hasPdfHeader(content)) {
            throw exception(AJ_PDF_IMPORT_FAILED, "不是 PDF 檔案");
        }
        // 2. 載入：有開啟密碼的拒絕；只有許可權密碼的可以載入，去掉加密
        try (PDDocument document = load(content)) {
            int pageCount = document.getNumberOfPages();
            if (pageCount == 0) {
                throw exception(AJ_PDF_IMPORT_FAILED, "PDF 沒有頁面");
            }
            validatePages(document);
            // 3. 去掉活動內容，重新儲存作為底圖
            List<AjPdfSanitizer.Warning> warnings = AjPdfSanitizer.sanitize(document);
            JSONArray pageSizes = new JSONArray();
            for (int i = 0; i < pageCount; i++) {
                PDRectangle mediaBox = document.getPage(i).getMediaBox();
                pageSizes.add(new JSONObject().fluentPut("width", round(mediaBox.getWidth()))
                        .fluentPut("height", round(mediaBox.getHeight())).fluentPut("preset", "CUSTOM"));
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            // 4. 組裝快照
            return new Result(buildSnapshot(out.toByteArray(), fileName, pageSizes), pageCount, warnings);
        }
    }

    /**
     * 驗證每頁不帶旋轉、頁面框原點為 (0, 0)、裁剪框與頁面框一致，規則同前端瀏覽器匯入（yudao-univer 1.6.207 pdf-strict-viewer 的 rejectRotatedOrCroppedPages，pdf-lib）：
     * 1. 讀頁面及其上級頁面樹繼承的原始 /Rotate、/CropBox、/MediaBox。不用 PDPage#getRotation、#getCropBox：
     *    前者把不是 90 倍數的角度當 0，後者先裁到 MediaBox，比頁面大的裁剪框會被放過
     * 2. 旋轉預設為 0，按 360 取餘後不為 0 的拒絕（360°、-360° 有效）
     * 3. 頁面框按 [x1 y1 x2 y2] 原樣取 x1、y1，任一絕對值大於 0.01pt 的拒絕（同 pdf-lib 的 getMediaBox）；
     *    頁面框缺失或格式不對時按 PDFBox 的預設頁面框，原點為 (0, 0)
     * 4. 裁剪框預設為頁面框；兩者都按 [x1 y1 x2 y2] 原樣取 x、y、寬（x2 - x1）、高（y2 - y1）逐項比較，誤差 0.01pt。
     *    頁面框缺失或格式不對時，按 PDFBox 的預設頁面框（同頁面尺寸的取法）比較
     * 5. 旋轉不是數字、裁剪框不是 4 個數字的，按格式不正確拒絕（瀏覽器同樣解析失敗）
     * 6. 數字按檔案裡的原始文字取雙精度值（同 pdf-lib），見 {@link #numberValue(COSNumber)}
     *
     * 不支援的頁一次列出
     */
    private static void validatePages(PDDocument document) {
        List<String> problems = new ArrayList<>();
        int pageNumber = 0;
        for (PDPage page : document.getPages()) {
            pageNumber++;
            // 1. 旋轉
            Double rotation = pageRotation(page);
            if (rotation == null) {
                problems.add("第 " + pageNumber + " 頁的旋轉（/Rotate）格式不正確");
            } else if (rotation != 0) {
                problems.add("第 " + pageNumber + " 頁帶旋轉（" + NumberUtil.toStr(rotation) + "°）");
            }
            // 2. 頁面框原點
            double[] mediaBox = readBox(PDPageTree.getInheritableAttribute(page.getCOSObject(), COSName.MEDIA_BOX));
            if (mediaBox != null && (Math.abs(mediaBox[0]) > 0.01 || Math.abs(mediaBox[1]) > 0.01)) {
                problems.add("第 " + pageNumber + " 頁的頁面框（MediaBox）原點不是 (0, 0)");
            }
            // 3. 裁剪框
            Boolean cropMatches = pageCropMatches(page);
            if (cropMatches == null) {
                problems.add("第 " + pageNumber + " 頁的裁剪框（CropBox）格式不正確");
            } else if (!cropMatches) {
                problems.add("第 " + pageNumber + " 頁的裁剪框（CropBox）與頁面框不一致");
            }
        }
        if (!problems.isEmpty()) {
            throw exception(AJ_PDF_IMPORT_FAILED, String.join("、", problems)
                    + "，暫不支援這類底圖，請先把 PDF 轉正、去掉裁剪（或重新列印為 PDF）後再匯入");
        }
    }

    /**
     * 頁面的原始旋轉角度（含繼承），按 360 取餘到 [0, 360)，預設為 0；不是數字時為 null。
     * 匯入與匿名分享輸出（{@link AjPdfWriter} 的 rasterBasePage）共用，規則見 {@link #validatePages(PDDocument)}
     */
    static Double pageRotation(PDPage page) {
        COSBase rotate = PDPageTree.getInheritableAttribute(page.getCOSObject(), COSName.ROTATE);
        if (rotate == null) {
            return 0d;
        }
        if (!(rotate instanceof COSNumber number)) {
            return null;
        }
        return (numberValue(number) % 360 + 360) % 360;
    }

    /**
     * 頁面的原始裁剪框（含繼承）是否與頁面框一致（x、y、寬、高逐項誤差小於 0.01pt），沒有裁剪框時一致；裁剪框不是 4 個數字時為 null。
     * 頁面框缺失或格式不對時，按 PDFBox 的預設頁面框（同頁面尺寸的取法）比較。
     * 匯入與匿名分享輸出（{@link AjPdfWriter} 的 rasterBasePage）共用，規則見 {@link #validatePages(PDDocument)}
     */
    static Boolean pageCropMatches(PDPage page) {
        COSDictionary node = page.getCOSObject();
        COSBase crop = PDPageTree.getInheritableAttribute(node, COSName.CROP_BOX);
        if (crop == null) {
            return true;
        }
        double[] cropBox = readBox(crop);
        if (cropBox == null) {
            return null;
        }
        double[] mediaBox = readBox(PDPageTree.getInheritableAttribute(node, COSName.MEDIA_BOX));
        if (mediaBox == null) {
            PDRectangle box = page.getMediaBox();
            mediaBox = new double[]{box.getLowerLeftX(), box.getLowerLeftY(), box.getWidth(), box.getHeight()};
        }
        for (int i = 0; i < 4; i++) {
            if (Math.abs(mediaBox[i] - cropBox[i]) >= 0.01) {
                return false;
            }
        }
        return true;
    }

    /**
     * 按 pdf-lib 的 asRectangle 讀取頁面框、裁剪框：[x1 y1 x2 y2] 原樣取 x1、y1、x2 - x1、y2 - y1，不調整順序
     *
     * @return x、y、寬、高；不是 4 個數字的陣列時為 null
     */
    private static double[] readBox(COSBase base) {
        if (!(base instanceof COSArray array) || array.size() != 4) {
            return null;
        }
        double[] values = new double[4];
        for (int i = 0; i < 4; i++) {
            if (!(array.getObject(i) instanceof COSNumber number)) {
                return null;
            }
            values[i] = numberValue(number);
        }
        return new double[]{values[0], values[1], values[2] - values[0], values[3] - values[1]};
    }

    /**
     * 數字的雙精度值，同 pdf-lib：整數（COSInteger）取原值；小數（COSFloat）只存單精度（floatValue 會把 599.99001 讀成 599.98999…，
     * 與 600 的差超過 0.01），但會保留解析時的原始文字，writePDF 原樣寫出，按它解析為雙精度，解析不了時退回單精度值
     */
    private static double numberValue(COSNumber number) {
        if (!(number instanceof COSFloat decimal)) {
            return number.longValue();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            decimal.writePDF(out);
            return Double.parseDouble(out.toString(StandardCharsets.ISO_8859_1));
        } catch (IOException | NumberFormatException ex) {
            return decimal.floatValue();
        }
    }

    /**
     * 載入 PDF；有開啟密碼時拋業務異常
     */
    static PDDocument load(byte[] content) throws IOException {
        try {
            return Loader.loadPDF(content);
        } catch (InvalidPasswordException ex) {
            throw exception(AJ_PDF_IMPORT_FAILED, "PDF 設定了開啟密碼，請先去掉密碼");
        }
    }

    /**
     * 檔案開頭 {@link #HEADER_SEARCH_BYTES} 位元組內是否有 %PDF- 檔案頭
     */
    static boolean hasPdfHeader(byte[] content) {
        if (content == null) {
            return false;
        }
        String head = new String(content, 0, Math.min(content.length, HEADER_SEARCH_BYTES), StandardCharsets.ISO_8859_1);
        return head.contains("%PDF-");
    }

    /**
     * 組裝快照
     *
     * @param pdf       去掉活動內容後重新儲存的 PDF，作為底圖嵌進 sourceDocumentRef
     * @param fileName  檔名，為空時用 imported.pdf；去掉副檔名作為快照名稱
     * @param pageSizes 每頁的尺寸
     */
    private static JSONObject buildSnapshot(byte[] pdf, String fileName, JSONArray pageSizes) {
        String name = StrUtil.blankToDefault(fileName, "imported.pdf");
        // 1. 頁面：每頁對應底圖的一頁
        JSONObject pages = new JSONObject();
        JSONArray pageOrder = new JSONArray();
        JSONObject elementsByPage = new JSONObject();
        JSONObject elementOrderByPage = new JSONObject();
        for (int i = 0; i < pageSizes.size(); i++) {
            String pageId = "page-" + RandomUtil.randomString(6);
            pages.put(pageId, new JSONObject().fluentPut("id", pageId).fluentPut("title", "Page " + (i + 1))
                    .fluentPut("sourcePageNumber", i + 1).fluentPut("pageSize", pageSizes.getJSONObject(i))
                    .fluentPut("backgroundColor", "#ffffff"));
            pageOrder.add(pageId);
            elementsByPage.put(pageId, new JSONObject());
            elementOrderByPage.put(pageId, new JSONArray());
        }
        // 2. 快照：欄位順序同 yudao-univer 的 createDefaultPdfUnitData
        JSONObject sourceDocumentRef = new JSONObject().fluentPut("id", "src-" + RandomUtil.randomString(6))
                .fluentPut("fileName", name).fluentPut("mimeType", "application/pdf")
                .fluentPut("dataUri", "data:application/pdf;base64," + Base64.encode(pdf))
                .fluentPut("pageCount", pageSizes.size());
        JSONObject document = new JSONObject().fluentPut("pageSize", pageSizes.getJSONObject(0).clone())
                .fluentPut("pages", pages).fluentPut("pageOrder", pageOrder);
        JSONObject editState = new JSONObject().fluentPut("elementsByPage", elementsByPage)
                .fluentPut("elementOrderByPage", elementOrderByPage);
        return new JSONObject().fluentPut("schema", AjPdfWriter.SCHEMA).fluentPut("schemaVersion", AjPdfWriter.SCHEMA_VERSION)
                .fluentPut("id", "pdf-" + RandomUtil.randomString(6)).fluentPut("rev", 1)
                .fluentPut("name", StrUtil.blankToDefault(FileNameUtil.mainName(name), name))
                .fluentPut("sourceDocumentRef", sourceDocumentRef).fluentPut("document", document)
                .fluentPut("editState", editState).fluentPut("resourceBindings", new JSONObject())
                .fluentPut("metadata", new JSONObject());
    }

    /**
     * 保留兩位小數，同 yudao-univer 的 mmToPt
     */
    private static double round(float value) {
        return Math.round(value * 100) / 100d;
    }

}
