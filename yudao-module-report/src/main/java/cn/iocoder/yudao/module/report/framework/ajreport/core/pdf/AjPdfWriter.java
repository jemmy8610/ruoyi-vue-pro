package cn.iocoder.yudao.module.report.framework.ajreport.core.pdf;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfFont;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfFontLoader;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfSystemFontFinder;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdfparser.PDFStreamParser;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.util.Matrix;

import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_PDF_EXPORT_FAILED;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_PDF_TEMPLATE_UNSUPPORTED;

/**
 * 用 PDFBox 把 PDF 套打快照（yudao-univer 的 IPdfUnitData，{@link AjPdfSnapshotFiller} 填好資料的預覽快照）生成 PDF：
 * 底圖頁原樣保留，其上疊加業務元素
 *
 * 繪製合同同 yudao-univer pdfs 的 exportPdfBytes（pdf-exporter.ts，提交 4b140af），座標單位 pt、原點在頁面左上角：
 * 1. 頁面：按 document.pageOrder；頁尺寸為 page.pageSize，沒有時用 document.pageSize；有 sourcePageNumber 且有底圖時取底圖的那一頁
 *    （底圖頁尺寸以底圖為準）；metadata.excludeBasePdfOnExport 時不畫底圖，頁尺寸沒有時取底圖對應頁的尺寸；
 *    非底圖頁畫 backgroundColor（白色不畫）；rotation、cropBox 寫進頁面
 * 2. 元素：按 editState.elementOrderByPage（沒有時按 elementsByPage 的順序），隱藏的不畫；opacity 為透明度
 * 3. 文字：樣式同 drawTextBox：字號（預設 12）、粗體、斜體、下劃線、顏色、底色、邊框、左中右、上中下、行高（預設 1.35）、
 *    內邊距（預設 4）；autoFitFontSize 時按 computeAutoFitFontSize 縮小字號；{{page}}、{{totalPages}} 為物理頁碼（加 startPageNumber）
 * 4. 列表：每項前加 • 、1. 、☑ ，預設字號 10.5、頂端對齊
 * 5. 形狀（矩形、直線、橢圓、高亮）、直線、橢圓、多邊形：填充、描邊、線寬、虛線、箭頭，預設值同 yudao-univer
 * 6. 圖片：resourceId 對應 resourceBindings 的 dataUri，否則 src（繫結了圖片地址時，填數已去掉 resourceId）；data URI 直接解碼，地址經 imageLoader 讀取；fit 為 contain、cover、fill
 * 7. 表格：表頭、資料行（rows）、列寬比例、對齊、數值格式（formatPdfTableCell）、邊框、斑馬紋、表頭表體樣式
 * 8. 表格分頁：資料行超出元素高度時，同 paginatePdfTableRows 與表格流轉（tableFlowPlan）展開成多頁，見 {@link TableFlow}
 *
 * 與 yudao-univer 的差異：
 * 1. 文字用服務端的中文字型（{@link AjPdfFontLoader}，同 Excel、Word 匯出 PDF）：中文按字、西文按詞換行，粗體、斜體為模擬；
 *    字型裡沒有的字元用 ? 代替；fontFamily 不區分。換行、字寬與瀏覽器不逐畫素一致，套打以本 PDF 為準
 * 2. 底圖只接受 data URI（data:application/pdf;base64,...），不按地址下載；底圖先經 {@link AjPdfSanitizer} 去掉活動內容。
 *    引用的底圖頁不存在時報錯（yudao-univer 畫空白頁）。底圖頁複製成獨立的新頁：只帶用到的資源，註解的外觀畫進頁面內容，
 *    輸出檔案裡不含沒引用的底圖頁（yudao-univer 用 pdf-lib 複製整頁，註解保留為註解）；底圖頁不接受裁掉內容的 cropBox（報錯）。
 *    公開輸出（匿名分享）時底圖頁渲染成圖片，不帶底圖的任何原始物件，見 {@link #write(JSONObject, Function, String, AjPdfSystemFontFinder, boolean)}
 * 3. 圖片地址只讀宿主檔案服務登記過的檔案（由 imageLoader 決定，不發出站請求）；有來源但讀不到、格式不支援時報錯（yudao-univer 不畫）
 * 4. 支援元素的 transform.angle（繞元素中心順時針旋轉）、底圖頁 MediaBox 不從 0 開始；圖片按 fit 縮放（yudao-univer 拉伸鋪滿）
 * 5. 不支援的元素、寫法統一報錯（AJ_PDF_TEMPLATE_UNSUPPORTED，列出頁碼、元素），不悄悄不畫：QR Code、條碼、SVG、圖章、手寫、
 *    勾選框、單選組、下拉、批註、塗黑；文字的富文字片段、多欄；連結（linkUrl、linkPageIndex）；水印、書籤、貝茨編號、
 *    隱藏底圖原生文字；表格的小計、總計；表格分頁只支援一頁上一個表格的常規寫法，其餘分頁寫法報錯（見 {@link TableFlow}）
 * 6. 設計輔助不列印：document.margins（頁邊距參考線，只參與表格分頁的排版）、locked、required、requiredVariables（不驗證）、borderRadius（按直角畫）
 *
 * @author 芋道原始碼
 */
@Slf4j
public final class AjPdfWriter {

    /**
     * 快照的 schema、schemaVersion，同 yudao-univer 的 UNIVER_PDF_SCHEMA、UNIVER_PDF_SCHEMA_VERSION
     */
    public static final String SCHEMA = "univer-pdf-unit";
    public static final int SCHEMA_VERSION = 1;

    /**
     * 支援的元素型別
     */
    private static final Set<String> SUPPORTED_TYPES = new HashSet<>(Arrays.asList(
            "text", "list", "image", "table", "shape", "line", "ellipse", "polygon"));
    /**
     * 不支援的元素型別的名稱，報錯時用
     */
    private static final Map<String, String> TYPE_NAMES = new HashMap<>();

    static {
        TYPE_NAMES.put("qrcode", "QR Code");
        TYPE_NAMES.put("barcode", "條碼");
        TYPE_NAMES.put("svg", "SVG");
        TYPE_NAMES.put("stamp", "圖章");
        TYPE_NAMES.put("ink", "手寫");
        TYPE_NAMES.put("checkbox", "勾選框");
        TYPE_NAMES.put("radioGroup", "單選組");
        TYPE_NAMES.put("select", "下拉");
        TYPE_NAMES.put("annotation", "批註");
        TYPE_NAMES.put("redaction", "塗黑");
    }

    /**
     * 報錯時最多列出的問題數
     */
    private static final int MAX_ISSUES = 10;
    /**
     * 頁面邊長上限，PDF 規範的 14400 磅
     */
    private static final float MAX_PAGE_SIDE = 14400;
    /**
     * A4，同 yudao-univer 的 PDF_PAGE_PRESETS.A4
     */
    private static final float DEFAULT_PAGE_WIDTH = 595.28f;
    private static final float DEFAULT_PAGE_HEIGHT = 841.89f;
    /**
     * 文字預設顏色，同 yudao-univer 的 { r: 0.12, g: 0.14, b: 0.16 }
     */
    private static final float[] DEFAULT_TEXT_COLOR = {0.12f, 0.14f, 0.16f};
    /**
     * 直線預設顏色，同 yudao-univer 的 { r: 0.15, g: 0.39, b: 0.92 }
     */
    private static final float[] DEFAULT_LINE_COLOR = {0.15f, 0.39f, 0.92f};
    /**
     * 高亮預設填充，同 yudao-univer 的 rgb(0.99, 0.88, 0.28)
     */
    private static final float[] DEFAULT_HIGHLIGHT_COLOR = {0.99f, 0.88f, 0.28f};
    /**
     * 橢圓的貝塞爾近似係數
     */
    private static final float KAPPA = 0.5522848f;
    /**
     * 公開輸出時底圖頁渲染的解析度、JPEG 質量
     */
    private static final float PUBLIC_BASE_DPI = 144;
    private static final float PUBLIC_BASE_JPEG_QUALITY = 0.9f;
    /**
     * 公開輸出時底圖頁點陣圖的畫素上限（總數、單邊）：超大頁面降低解析度，A4 ~ A1 仍是 {@link #PUBLIC_BASE_DPI}
     */
    static final long PUBLIC_BASE_MAX_PIXELS = 4096L * 4096;
    static final int PUBLIC_BASE_MAX_SIDE = 16384;

    private static final Pattern PDF_DATA_URI = Pattern.compile("^data:application/pdf(;[^,]*)?;base64,(.+)$", Pattern.DOTALL);
    private static final Pattern IMAGE_DATA_URI = Pattern.compile("^data:image/([a-zA-Z0-9+.-]+);base64,(.+)$", Pattern.DOTALL);
    private static final Pattern PAGE_TOKEN = Pattern.compile("\\{\\{\\s*page\\s*}}", Pattern.CASE_INSENSITIVE);
    private static final Pattern TOTAL_PAGES_TOKEN = Pattern.compile("\\{\\{\\s*totalPages\\s*}}", Pattern.CASE_INSENSITIVE);
    /**
     * 表格分頁時每頁都畫的頁碼文字，同 yudao-univer tableFlowPlan 的 isPageTokenBanner（區分大小寫）
     */
    private static final Pattern PAGE_TOKEN_BANNER = Pattern.compile("\\{\\{\\s*(?:page|totalPages)\\s*}}");
    private static final Pattern HEX_COLOR = Pattern.compile("^#?([0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$");
    /**
     * 不能放在行首的標點，同 AjWordPdfWriter
     */
    private static final String NO_LINE_START = "，。、；：？！）」』】》〉〕〗’”…％,.;:?!)]}";

    private final JSONObject snapshot;
    private final Function<String, byte[]> imageLoader;
    private final PDDocument document;
    private final String fontPath;
    private final AjPdfSystemFontFinder fontFinder;
    /**
     * 公開輸出（匿名分享）：底圖頁畫成圖片，見 {@link #write(JSONObject, Function, String, AjPdfSystemFontFinder, boolean)}
     */
    private final boolean publicOutput;
    /**
     * 表格分頁的頁面：key 為頁面編號，沒有分頁的頁面不在裡面，見 {@link #validate(JSONObject)}
     */
    private final Map<String, TableFlow> tableFlows;
    /**
     * 中文字型：第一次畫文字時載入，沒有文字時不載入
     */
    private AjPdfFont font;
    /**
     * 底圖：已去掉活動內容；沒有底圖或不畫底圖時為 null
     */
    private PDDocument base;
    /**
     * 本次匯出讀過的圖片：key 為來源
     */
    private final Map<String, PDImageXObject> images = new HashMap<>();
    /**
     * 公開輸出時底圖頁渲染成的圖片：key 為底圖頁碼，同一底圖頁只渲染一次
     */
    private final Map<Integer, PDImageXObject> baseImages = new HashMap<>();

    private AjPdfWriter(JSONObject snapshot, Function<String, byte[]> imageLoader, PDDocument document,
                        String fontPath, AjPdfSystemFontFinder fontFinder, boolean publicOutput,
                        Map<String, TableFlow> tableFlows) {
        this.snapshot = snapshot;
        this.imageLoader = imageLoader;
        this.document = document;
        this.fontPath = fontPath;
        this.fontFinder = fontFinder;
        this.publicOutput = publicOutput;
        this.tableFlows = tableFlows;
    }

    /**
     * 生成 PDF：後台用，底圖頁複製成獨立的新頁，底圖裡的文字保留為文字（可檢索），見 {@link #copyBasePage(PDPage, int)}
     *
     * @param snapshot    填好資料的 PDF 快照
     * @param imageLoader 按地址讀取圖片內容，讀不到時返回 null；可為 null（地址圖片都讀不到）
     * @param fontPath    配置的中文字型檔案路徑，可為空，見 {@link AjPdfFontLoader}
     * @param fontFinder  系統字型探測
     * @return PDF 檔案內容
     */
    public static byte[] write(JSONObject snapshot, Function<String, byte[]> imageLoader, String fontPath,
                               AjPdfSystemFontFinder fontFinder) throws IOException {
        return write(snapshot, imageLoader, fontPath, fontFinder, false);
    }

    /**
     * 生成 PDF
     *
     * 公開輸出（publicOutput，匿名分享的預覽、匯出）：底圖頁用 PDFBox 渲染成 {@value #PUBLIC_BASE_DPI} DPI（超大頁面按畫素上限降低）的圖片，畫在新頁上，
     * 不帶底圖的任何原始物件（內容流、字型、表單物件、外觀、關聯檔案等），底圖裡的文字不再可檢索；業務元素照常畫成可檢索的文字、向量。
     * 顯示範圍與頁面內容不一致、無法確認疊加內容可見的寫法報錯：底圖頁自帶的裁剪框（CropBox）與 MediaBox 不同、底圖頁帶旋轉（/Rotate）、
     * 任何頁面的快照裁剪框（cropBox）裁掉了內容
     *
     * @param snapshot     填好資料的 PDF 快照
     * @param imageLoader  按地址讀取圖片內容，讀不到時返回 null；可為 null（地址圖片都讀不到）
     * @param fontPath     配置的中文字型檔案路徑，可為空，見 {@link AjPdfFontLoader}
     * @param fontFinder   系統字型探測
     * @param publicOutput 是否公開輸出
     * @return PDF 檔案內容
     */
    public static byte[] write(JSONObject snapshot, Function<String, byte[]> imageLoader, String fontPath,
                               AjPdfSystemFontFinder fontFinder, boolean publicOutput) throws IOException {
        // 1. 先整體驗證，不支援的寫法一次列出，不生成半份檔案；同時算出表格分頁
        Map<String, TableFlow> tableFlows = validate(snapshot);
        // 2. 繪製、儲存；底圖、字型在儲存之後關閉
        try (PDDocument document = new PDDocument()) {
            AjPdfWriter writer = new AjPdfWriter(snapshot, imageLoader, document, fontPath, fontFinder, publicOutput, tableFlows);
            try {
                writer.render();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                document.save(out);
                return out.toByteArray();
            } finally {
                writer.close();
            }
        }
    }

    /**
     * 釋放字型與底圖文件：在輸出文件儲存之後呼叫，關閉底圖失敗只記日誌
     */
    private void close() {
        if (font != null) {
            font.close();
        }
        if (base != null) {
            try {
                base.close();
            } catch (IOException ex) {
                log.warn("[close][關閉底圖失敗]", ex);
            }
        }
    }

    // ========== 驗證 ==========

    /**
     * 驗證快照能匯出：結構完整，沒有不支援的元素、寫法；問題按頁、元素列出，最多 {@value #MAX_ISSUES} 條
     *
     * @return 表格分頁的頁面，key 為頁面編號；沒有分頁時為空
     */
    static Map<String, TableFlow> validate(JSONObject snapshot) {
        List<String> issues = new ArrayList<>();
        Map<String, TableFlow> tableFlows = new HashMap<>();
        // 1. 快照型別、頁面
        String schema = snapshot.getString("schema");
        if (schema != null && !SCHEMA.equals(schema)) {
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "不是 PDF 快照（schema 為 " + schema + "）");
        }
        if (snapshot.getIntValue("schemaVersion", SCHEMA_VERSION) > SCHEMA_VERSION) {
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "快照版本 " + snapshot.get("schemaVersion") + " 高於服務端支援的 " + SCHEMA_VERSION);
        }
        JSONObject doc = snapshot.getJSONObject("document");
        JSONArray pageOrder = doc != null ? doc.getJSONArray("pageOrder") : null;
        if (pageOrder == null || pageOrder.isEmpty()) {
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "快照沒有頁面");
        }
        // 2. 文件級的功能
        JSONObject metadata = snapshot.getJSONObject("metadata");
        if (metadata != null) {
            if (StrUtil.isNotBlank(metadata.getString("watermarkText"))) {
                issues.add("水印（watermarkText）");
            }
            JSONArray bookmarks = metadata.getJSONArray("bookmarks");
            if (bookmarks != null && !bookmarks.isEmpty()) {
                issues.add("書籤（bookmarks）");
            }
            JSONObject bates = metadata.getJSONObject("batesConfig");
            if (bates != null && bates.getBooleanValue("enabled")) {
                issues.add("貝茨編號（batesConfig）");
            }
        }
        JSONObject editState = snapshot.getJSONObject("editState");
        if (editState != null) {
            JSONArray suppressed = editState.getJSONArray("suppressedSourceIds");
            if ((suppressed != null && !suppressed.isEmpty()) || hasSuppressedNativeSpan(editState)
                    || hasSuppressedNativeSpan(metadata)) {
                issues.add("隱藏底圖原生文字（suppressedSourceIds）");
            }
        }
        // 3. 各頁的元素
        JSONObject pages = doc.getJSONObject("pages");
        for (int p = 0; p < pageOrder.size(); p++) {
            String pageId = pageOrder.getString(p);
            JSONObject page = pages != null && pageId != null ? pages.getJSONObject(pageId) : null;
            if (page == null) {
                issues.add("第 " + (p + 1) + " 頁（" + pageId + "）沒有頁面記錄");
                continue;
            }
            JSONObject pageSize = page.getJSONObject("pageSize") != null ? page.getJSONObject("pageSize") : doc.getJSONObject("pageSize");
            if (pageSize != null && !validSize(pageSize)) {
                issues.add("第 " + (p + 1) + " 頁的尺寸不合法");
            }
            List<JSONObject> visible = new ArrayList<>();
            for (JSONObject element : pageElements(snapshot, pageId)) {
                if (!element.getBooleanValue("hidden")) {
                    validateElement(element, p + 1, page, doc, issues);
                    visible.add(element);
                }
            }
            // 3.1 超出元素高度的表格：能分頁的算出分頁，不能的報錯
            TableFlow flow = planTableFlow(snapshot, doc, page, p + 1, visible, issues);
            if (flow != null) {
                tableFlows.put(pageId, flow);
            }
        }
        if (!issues.isEmpty()) {
            String message = String.join("；", issues.subList(0, Math.min(MAX_ISSUES, issues.size())))
                    + (issues.size() > MAX_ISSUES ? "等 " + issues.size() + " 處" : "");
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, message);
        }
        return tableFlows;
    }

    /**
     * 是否有被隱藏（suppressed）的底圖原生文字：editState、metadata 裡都可能帶 nativeTextSpansByPage
     */
    private static boolean hasSuppressedNativeSpan(JSONObject holder) {
        JSONObject spansByPage = holder != null ? holder.getJSONObject("nativeTextSpansByPage") : null;
        if (spansByPage == null) {
            return false;
        }
        for (String pageId : spansByPage.keySet()) {
            JSONArray spans = spansByPage.getJSONArray(pageId);
            for (int i = 0; spans != null && i < spans.size(); i++) {
                JSONObject span = spans.getJSONObject(i);
                if (span != null && span.getBooleanValue("suppressed")) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 頁面尺寸合法：寬高都有值、大於 0，且不超過 {@link #MAX_PAGE_SIDE}
     */
    private static boolean validSize(JSONObject size) {
        Float width = size.getFloat("width");
        Float height = size.getFloat("height");
        return width != null && height != null && width > 0 && height > 0 && width <= MAX_PAGE_SIDE && height <= MAX_PAGE_SIDE;
    }

    /**
     * 驗證一個未隱藏的元素：不支援的型別、缺位置尺寸、連結、文字的富文字與多欄、表格；問題追加到 issues，不拋異常
     */
    private static void validateElement(JSONObject element, int pageNumber, JSONObject page, JSONObject doc, List<String> issues) {
        String type = element.getString("type");
        String where = "第 " + pageNumber + " 頁的" + (TYPE_NAMES.containsKey(type) ? "「" + TYPE_NAMES.get(type) + "」" : "")
                + "元素 " + element.getString("id") + "（" + type + "）";
        // 1. 型別
        if (!SUPPORTED_TYPES.contains(type)) {
            issues.add(where);
            return;
        }
        // 2. 位置尺寸
        JSONObject transform = element.getJSONObject("transform");
        if (transform == null || transform.getFloat("left") == null || transform.getFloat("top") == null
                || transform.getFloat("width") == null || transform.getFloat("height") == null) {
            issues.add(where + " 缺少位置尺寸");
            return;
        }
        // 3. 連結：PDF 裡的連結屬於活動內容
        if (StrUtil.isNotBlank(element.getString("linkUrl")) || element.get("linkPageIndex") instanceof Number) {
            issues.add(where + " 的連結");
        }
        // 4. 型別相關的寫法
        if ("text".equals(type)) {
            JSONArray spans = element.getJSONArray("richSpans");
            if (spans != null && !spans.isEmpty()) {
                issues.add(where + " 的富文字片段（richSpans）");
            }
            if (element.getIntValue("columns", 1) > 1) {
                issues.add(where + " 的多欄（columns）");
            }
        } else if ("table".equals(type)) {
            validateTable(element, transform, pageNumber, page, doc, where, issues);
        }
    }

    /**
     * 驗證表格：不支援小計、總計行；要有列；元素高度要放得下表頭和一行資料。超出元素高度的行數由 {@link #planTableFlow} 分頁
     */
    private static void validateTable(JSONObject element, JSONObject transform, int pageNumber, JSONObject page,
                                      JSONObject doc, String where, List<String> issues) {
        if (element.getBooleanValue("showPageSubtotal") || element.getBooleanValue("showGrandTotal")) {
            issues.add(where + " 的小計、總計行");
        }
        JSONArray columns = element.getJSONArray("columns");
        if (columns == null || columns.isEmpty()) {
            issues.add(where + " 沒有列");
            return;
        }
        int capacity = tableCapacity(element, transform, (float) pageHeight(page, doc));
        if (rowCount(element) > 0 && capacity == 0) {
            issues.add(where + " 的高度（或到頁面底部的空間）放不下表頭和一行資料，請加大表格高度或上移表格");
        }
    }

    /**
     * 頁面高度：page.pageSize，沒有時用 document.pageSize，都沒有時為 A4（同 yudao-univer 分頁用的 estSize）
     */
    private static double pageHeight(JSONObject page, JSONObject doc) {
        JSONObject pageSize = page.getJSONObject("pageSize") != null ? page.getJSONObject("pageSize") : doc.getJSONObject("pageSize");
        return pageSize != null && pageSize.getDouble("height") != null ? pageSize.getDoubleValue("height") : DEFAULT_PAGE_HEIGHT;
    }

    private static int rowCount(JSONObject table) {
        JSONArray rows = table.getJSONArray("rows");
        return rows != null ? rows.size() : 0;
    }

    /**
     * 表格可容納的資料行數：元素高度與到頁面底部（留 8 磅）的空間取小，扣掉表頭後按行高算；放不下表頭和一行時為 0（會與下方元素重疊，不畫）
     */
    private static int tableCapacity(JSONObject element, JSONObject transform, float pageHeight) {
        float headerHeight = number(element, "headerHeight", 26);
        float rowHeight = number(element, "rowHeight", 24);
        float pageSpan = pageHeight - transform.getFloatValue("top") - 8;
        float height = transform.getFloatValue("height");
        float available = height > 0 ? Math.min(height, pageSpan) : pageSpan;
        return Math.max(0, (int) Math.floor((available - headerHeight) / Math.max(1, rowHeight)));
    }

    // ========== 表格分頁 ==========

    /**
     * 一頁上資料行超出元素高度的表格：只支援常規寫法時分頁（見 {@link TableFlow}），其餘寫法報錯，不截斷、不改未知範本的排版。
     * 是否超出沿用 {@link #tableCapacity}，沒有超出的表格照舊畫在一頁裡
     *
     * @param visible 該頁未隱藏的元素，按繪製順序
     * @return 分頁的版面；沒有表格超出、分頁後仍是一頁，或有問題時為 null（問題追加到 issues）
     */
    private static TableFlow planTableFlow(JSONObject snapshot, JSONObject doc, JSONObject page, int pageNumber,
                                           List<JSONObject> visible, List<String> issues) {
        double pageHeight = pageHeight(page, doc);
        // 1. 超出元素高度的表格；同頁的表格、列表個數，有沒有自動撐高的文字；元素缺位置尺寸時驗證已報錯，不再分頁
        List<JSONObject> overflowing = new ArrayList<>();
        int tableOrListCount = 0;
        boolean expandText = false;
        for (JSONObject element : visible) {
            String type = element.getString("type");
            JSONObject transform = element.getJSONObject("transform");
            if (!hasLayout(transform)) {
                return null;
            }
            if ("table".equals(type) || "list".equals(type)) {
                tableOrListCount++;
            }
            if ("text".equals(type) && "expand".equals(element.getString("overflow"))) {
                expandText = true;
            }
            // 只有表格讀 columns：文字的 columns 是欄數
            if (!"table".equals(type)) {
                continue;
            }
            JSONArray columns = element.getJSONArray("columns");
            if (columns != null && !columns.isEmpty()) {
                int capacity = tableCapacity(element, transform, (float) pageHeight);
                if (capacity > 0 && rowCount(element) > capacity) {
                    overflowing.add(element);
                }
            }
        }
        if (overflowing.isEmpty()) {
            return null;
        }
        // 2. 不支援的分頁寫法：列出行數和原因
        double[] margins = verticalMargins(doc);
        boolean unsupported = false;
        for (JSONObject table : overflowing) {
            String reason = paginationUnsupportedReason(snapshot, table, overflowing.size(), tableOrListCount, expandText,
                    visible, pageHeight, margins);
            if (reason != null) {
                issues.add(overflowIssue(table, pageNumber, pageHeight, reason));
                unsupported = true;
            }
        }
        if (unsupported) {
            return null;
        }
        // 3. 分頁：排出來超出頁面的版式同樣報錯
        JSONObject table = overflowing.get(0);
        List<String> reasons = new ArrayList<>();
        TableFlow flow = TableFlow.plan(table, visible, pageHeight, margins[0], margins[1], reasons);
        if (!reasons.isEmpty()) {
            issues.add(overflowIssue(table, pageNumber, pageHeight, reasons.get(0)));
            return null;
        }
        return flow;
    }

    private static String overflowIssue(JSONObject table, int pageNumber, double pageHeight, String reason) {
        return "第 " + pageNumber + " 頁的元素 " + table.getString("id") + "（table） 有 " + rowCount(table)
                + " 行資料，超過元素高度可容納的 " + tableCapacity(table, table.getJSONObject("transform"), (float) pageHeight)
                + " 行（" + reason + "，請加大表格高度或減少資料）";
    }

    private static boolean hasLayout(JSONObject transform) {
        return transform != null && transform.getFloat("left") != null && transform.getFloat("top") != null
                && transform.getFloat("width") != null && transform.getFloat("height") != null;
    }

    /**
     * 表格不能分頁的原因，能分頁時為 null。只移植 yudao-univer 常規的分頁：一頁一個表格、顯示並重復表頭、沒有小計總計；
     * 它另有處理（或與服務端繪製不一致）的寫法都報錯
     */
    private static String paginationUnsupportedReason(JSONObject snapshot, JSONObject table, int overflowingCount,
                                                      int tableOrListCount, boolean expandText, List<JSONObject> visible,
                                                      double pageHeight, double[] margins) {
        if ("none".equals(table.getString("pagination"))) {
            // yudao-univer 截斷超出的行（只給警告），這裡不截斷
            return "表格設定了不分頁";
        }
        if (overflowingCount > 1 || tableOrListCount > 1) {
            return "同一頁還有其他表格或列表，暫不支援表格分頁";
        }
        if (Boolean.FALSE.equals(table.getBoolean("showHead")) || Boolean.FALSE.equals(table.getBoolean("repeatHeader"))) {
            return "不顯示或不重複表頭的表格暫不支援分頁";
        }
        if (table.getBooleanValue("showPageSubtotal") || table.getBooleanValue("showGrandTotal")) {
            return "帶小計、總計行的表格暫不支援分頁";
        }
        if (isNonEmpty(table.get("merges")) || isNonEmpty(table.get("cellStyles"))) {
            // 服務端逐格畫、不畫合併與單元格樣式，跨頁後行號對應關係也會變，不能悄悄丟掉
            return "帶合併單元格（merges）或單元格樣式（cellStyles）的表格暫不支援分頁";
        }
        if (number(table, "rowHeight", 24) <= 0 || number(table, "headerHeight", 26) < 0) {
            return "表格的行高、表頭高度不合法，無法分頁";
        }
        if (table.getJSONObject("transform").getFloatValue("angle") != 0) {
            return "旋轉的表格暫不支援分頁";
        }
        if (expandText) {
            return "同一頁有自動撐高（overflow 為 expand）的文字，暫不支援表格分頁";
        }
        if (hasStaticSchemaElements(snapshot)) {
            return "範本帶每頁固定元素（staticSchemaElements），暫不支援表格分頁";
        }
        Set<String> ids = new HashSet<>();
        for (JSONObject element : visible) {
            if (StrUtil.isBlank(element.getString("id")) || !ids.add(element.getString("id"))) {
                return "同一頁的元素編號缺失或重複，無法分頁";
            }
        }
        if (TableFlow.deferOrphanHeader(table, pageHeight, margins[0], margins[1])) {
            return "表格到頁面底部放不下表頭和一行資料，需要整體移到下一頁，暫不支援";
        }
        return null;
    }

    private static boolean isNonEmpty(Object value) {
        return (value instanceof Collection && !((Collection<?>) value).isEmpty())
                || (value instanceof Map && !((Map<?, ?>) value).isEmpty());
    }

    /**
     * 是否有每頁都畫的固定元素：document.metadata 或 metadata 的 staticSchemaElements（服務端不畫）
     */
    private static boolean hasStaticSchemaElements(JSONObject snapshot) {
        JSONObject doc = snapshot.getJSONObject("document");
        for (JSONObject holder : Arrays.asList(doc != null ? doc.getJSONObject("metadata") : null, snapshot.getJSONObject("metadata"))) {
            JSONArray elements = holder != null ? holder.getJSONArray("staticSchemaElements") : null;
            if (elements != null && !elements.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * 頁邊距的上、下（pt），同 yudao-univer 的 marginTopPt、marginBottomPt：document.margins 為 [上, 右, 下, 左]，預設、負數為 0
     */
    private static double[] verticalMargins(JSONObject doc) {
        JSONArray margins = doc.getJSONArray("margins");
        double top = 0;
        double bottom = 0;
        if (margins != null) {
            top = margins.size() > 0 && margins.get(0) instanceof Number ? Math.max(0, margins.getDoubleValue(0)) : 0;
            bottom = margins.size() > 2 && margins.get(2) instanceof Number ? Math.max(0, margins.getDoubleValue(2)) : 0;
        }
        return new double[]{top, bottom};
    }

    /**
     * 一頁上表格分頁的版面，移植 yudao-univer exportPdfBytes（pdf-exporter.ts，1.6.216）的 paginatePdfTableRows 與 tableFlowPlan，
     * 只取一頁一個表格、顯示並重復表頭、沒有小計總計的情況：
     * 1. 每頁的資料行數：元素高度與到頁面底部（留出下邊距，至少 8 磅）的空間取小，扣掉表頭後按行高算，首頁與續頁相同
     * 2. 一個邏輯頁展開成多個物理頁，每頁都是同一底圖頁（或空白頁）；續頁的表格從 continuationTop 開始，重複表頭，斑馬紋按全域性行號
     * 3. 表格上方（top 小於表格）的元素只畫在第一頁；含 {{page}}、{{totalPages}} 的文字每頁原位置都畫，
     *    在表格上方時續頁表格從原位置開始，否則從上邊距（預設 36，至少 24）開始
     * 4. 其餘元素（top 不小於表格）只畫一次：末頁放得下時接在表格後（與表格保持原間距，表格側邊的至少 12 磅），
     *    否則另起一頁，從上邊距開始並保持相互位置
     * 5. 與 yudao-univer 的差異：排出來超出頁面下邊距、實際頁面（底圖頁）高度與快照的頁面尺寸不一致時報錯，不畫出頁面
     */
    static final class TableFlow {

        /**
         * 分頁的表格編號
         */
        private final String tableId;
        /**
         * 各頁的資料行：[起始下標, 行數]
         */
        private final List<int[]> chunks;
        /**
         * 只畫在第一頁的元素編號
         */
        private final Set<String> aboveOnceIds;
        /**
         * 表後元素的新位置（top）：key 為元素編號，只畫在 {@link #trailingPage}
         */
        private final Map<String, Float> trailingTops;
        /**
         * 表後元素所在的頁（從 0 開始）
         */
        private final int trailingPage;
        /**
         * 續頁表格的 top
         */
        private final float continuationTop;
        /**
         * 展開後的物理頁數
         */
        private final int pageCount;
        /**
         * 排版用的頁面高度：生成時實際頁面（底圖頁以底圖為準）的高度要與它一致
         */
        private final double pageHeight;

        private TableFlow(String tableId, List<int[]> chunks, Set<String> aboveOnceIds, Map<String, Float> trailingTops,
                          int trailingPage, float continuationTop, int pageCount, double pageHeight) {
            this.tableId = tableId;
            this.chunks = chunks;
            this.aboveOnceIds = aboveOnceIds;
            this.trailingTops = trailingTops;
            this.trailingPage = trailingPage;
            this.continuationTop = continuationTop;
            this.pageCount = pageCount;
            this.pageHeight = pageHeight;
        }

        /**
         * 是否要把整個表格移到下一頁（yudao-univer 的 shouldDeferOrphanHeader），這種寫法不支援
         */
        static boolean deferOrphanHeader(JSONObject table, double pageHeight, double marginTop, double marginBottom) {
            if (table.getBoolean("avoidOrphanHeader") != null && !table.getBooleanValue("avoidOrphanHeader")) {
                return false;
            }
            double headerHeight = number(table, "headerHeight", 26);
            double rowHeight = number(table, "rowHeight", 24);
            double top = table.getJSONObject("transform").getDoubleValue("top");
            double remaining = pageHeight - top - Math.max(4, marginBottom);
            return top > Math.max(36, marginTop) && remaining < headerHeight + rowHeight;
        }

        /**
         * 算出分頁的版面；分頁後只有一頁時為 null（照舊畫在一頁裡，同 yudao-univer 只在多於一頁時流轉）。
         * 排出來會超出頁面下邊距（至少 8 磅）的版式不支援（yudao-univer 照畫，會畫出頁面）：首頁至少一行、續頁從上邊距開始、
         * 表後元素另起一頁後仍放不下；原因追加到 reasons，返回 null
         */
        static TableFlow plan(JSONObject table, List<JSONObject> visible, double pageHeight, double marginTop, double marginBottom,
                              List<String> reasons) {
            JSONObject transform = table.getJSONObject("transform");
            double headerHeight = number(table, "headerHeight", 26);
            double rowHeight = number(table, "rowHeight", 24);
            double tableTop = transform.getDoubleValue("top");
            double tableHeight = transform.getDoubleValue("height");
            double bottomLimit = pageHeight - Math.max(8, marginBottom);
            // 1. 每頁的資料行
            double maxPageSpan = Math.max(headerHeight + rowHeight, pageHeight - tableTop - Math.max(8, marginBottom));
            double available = tableHeight > 0 ? Math.min(tableHeight, maxPageSpan) : maxPageSpan;
            int perPage = (int) Math.max(1, Math.floor((available - headerHeight) / rowHeight));
            int rowCount = rowCount(table);
            List<int[]> chunks = new ArrayList<>();
            for (int start = 0; start < rowCount; start += perPage) {
                chunks.add(new int[]{start, Math.min(perPage, rowCount - start)});
            }
            if (chunks.size() <= 1) {
                return null;
            }
            if (tableTop + headerHeight + chunks.get(0)[1] * rowHeight > bottomLimit) {
                reasons.add("首頁表格到頁面下邊距放不下表頭和一行資料，暫不支援");
                return null;
            }
            // 2. 其餘元素：表格上方的只畫一次；頁碼文字每頁都畫；其餘為表後元素
            Set<String> aboveOnceIds = new HashSet<>();
            List<JSONObject> trailing = new ArrayList<>();
            boolean repeatingAbove = false;
            for (JSONObject other : visible) {
                if (other == table) {
                    continue;
                }
                double top = other.getJSONObject("transform").getDoubleValue("top");
                if ("text".equals(other.getString("type"))
                        && PAGE_TOKEN_BANNER.matcher(StrUtil.nullToEmpty(other.getString("content"))).find()) {
                    repeatingAbove = repeatingAbove || top < tableTop;
                    continue;
                }
                if (top < tableTop) {
                    aboveOnceIds.add(other.getString("id"));
                } else {
                    trailing.add(other);
                }
            }
            double baseStart = Math.max(24, marginTop > 0 ? marginTop : 36);
            double continuationTop = repeatingAbove ? tableTop : baseStart;
            // 續頁的表格從 continuationTop 開始（可能低於首頁），每頁行數同首頁，要放得下
            if (continuationTop + headerHeight + chunks.get(1)[1] * rowHeight > bottomLimit) {
                reasons.add("續頁表格從頂部 " + NumberUtil.toStr(continuationTop) + " 磅開始放不下每頁 " + perPage + " 行，暫不支援");
                return null;
            }
            int lastIndex = chunks.size() - 1;
            double lastTableBottom = continuationTop + headerHeight + chunks.get(lastIndex)[1] * rowHeight;
            // 3. 表後元素：末頁放得下時接在表格後，否則另起一頁
            Map<String, Float> trailingTops = new HashMap<>();
            int trailingPage = lastIndex;
            int pageCount = chunks.size();
            if (!trailing.isEmpty()) {
                double tableBottom = tableTop + tableHeight;
                boolean fits = true;
                for (JSONObject other : trailing) {
                    JSONObject otherTransform = other.getJSONObject("transform");
                    double gap = trailingGap(otherTransform.getDoubleValue("top"), tableTop, tableBottom);
                    fits = fits && lastTableBottom + gap + otherTransform.getDoubleValue("height") <= bottomLimit;
                }
                if (fits) {
                    for (JSONObject other : trailing) {
                        double top = other.getJSONObject("transform").getDoubleValue("top");
                        trailingTops.put(other.getString("id"), (float) (lastTableBottom + trailingGap(top, tableTop, tableBottom)));
                    }
                } else {
                    trailingPage = chunks.size();
                    pageCount++;
                    double minTop = Double.MAX_VALUE;
                    for (JSONObject other : trailing) {
                        minTop = Math.min(minTop, other.getJSONObject("transform").getDoubleValue("top"));
                    }
                    for (JSONObject other : trailing) {
                        JSONObject otherTransform = other.getJSONObject("transform");
                        double top = baseStart + (otherTransform.getDoubleValue("top") - minTop);
                        if (top + otherTransform.getDoubleValue("height") > bottomLimit) {
                            reasons.add("表後元素 " + other.getString("id") + " 另起一頁後仍超出頁面，暫不支援");
                            return null;
                        }
                        trailingTops.put(other.getString("id"), (float) top);
                    }
                }
            }
            return new TableFlow(table.getString("id"), chunks, aboveOnceIds, trailingTops, trailingPage,
                    (float) continuationTop, pageCount, pageHeight);
        }

        /**
         * 表後元素與表格的間距：在表格下方時為到表格底邊的距離，在表格側邊時為到表格頂邊的距離（至少 12 磅）
         */
        private static double trailingGap(double top, double tableTop, double tableBottom) {
            return top >= tableBottom ? top - tableBottom : Math.max(12, top - tableTop);
        }

    }

    /**
     * 某頁按繪製順序的元素：elementOrderByPage，沒有時按 elementsByPage 的順序；順序裡找不到的編號跳過（同 yudao-univer）
     */
    private static List<JSONObject> pageElements(JSONObject snapshot, String pageId) {
        List<JSONObject> result = new ArrayList<>();
        JSONObject editState = snapshot.getJSONObject("editState");
        JSONObject elementsByPage = editState != null ? editState.getJSONObject("elementsByPage") : null;
        JSONObject elements = elementsByPage != null ? elementsByPage.getJSONObject(pageId) : null;
        if (elements == null) {
            return result;
        }
        JSONObject orderByPage = editState.getJSONObject("elementOrderByPage");
        JSONArray order = orderByPage != null ? orderByPage.getJSONArray(pageId) : null;
        Collection<String> ids = order != null ? order.toJavaList(String.class) : elements.keySet();
        for (String id : ids) {
            if (id != null && elements.get(id) instanceof Map) {
                result.add(elements.getJSONObject(id));
            }
        }
        return result;
    }

    // ========== 頁面 ==========

    /**
     * 逐頁生成：底圖頁（或空白頁）加上頁面設定，再按繪製順序疊加元素
     */
    private void render() throws IOException {
        JSONObject doc = snapshot.getJSONObject("document");
        JSONObject metadata = snapshot.getJSONObject("metadata") != null ? snapshot.getJSONObject("metadata") : new JSONObject();
        boolean excludeBase = metadata.getBooleanValue("excludeBasePdfOnExport");
        // 1. 底圖：只接受 data URI，去掉活動內容
        loadBase(snapshot.getJSONObject("sourceDocumentRef"));
        // 2. 逐頁：頁碼從 startPageNumber 開始，按物理頁計（表格分頁的頁面展開成多頁，見 TableFlow）
        JSONArray pageOrder = doc.getJSONArray("pageOrder");
        int start = Math.max(1, metadata.getIntValue("startPageNumber", 1));
        int physicalCount = 0;
        for (int p = 0; p < pageOrder.size(); p++) {
            TableFlow flow = tableFlows.get(pageOrder.getString(p));
            physicalCount += flow != null ? flow.pageCount : 1;
        }
        int totalPages = start + physicalCount - 1;
        int physical = 0;
        for (int p = 0; p < pageOrder.size(); p++) {
            String pageId = pageOrder.getString(p);
            JSONObject pageMeta = doc.getJSONObject("pages").getJSONObject(pageId);
            boolean basePage = pageMeta.get("sourcePageNumber") != null && !excludeBase;
            TableFlow flow = tableFlows.get(pageId);
            int chunkCount = flow != null ? flow.pageCount : 1;
            for (int chunk = 0; chunk < chunkCount; chunk++, physical++) {
                renderPage(pageId, pageMeta, doc, excludeBase, basePage, p + 1, flow, chunk,
                        new int[]{start + physical, totalPages});
            }
        }
    }

    /**
     * 生成一個物理頁：底圖頁（或空白頁）、頁面設定、元素；表格分頁時按 flow 只畫該頁的資料行與元素
     *
     * @param pageNumber 邏輯頁號（從 1 開始），報錯時用
     * @param flow       表格分頁的版面，沒有分頁時為 null
     * @param chunk      分頁的第幾頁（從 0 開始），沒有分頁時為 0
     * @param numbers    [物理頁碼, 總頁數]，替換 {{page}}、{{totalPages}}
     */
    private void renderPage(String pageId, JSONObject pageMeta, JSONObject doc, boolean excludeBase, boolean basePage,
                            int pageNumber, TableFlow flow, int chunk, int[] numbers) throws IOException {
        PDPage page = createPage(pageMeta, doc, excludeBase, pageNumber);
        JSONObject cropBox = pageMeta.getJSONObject("cropBox");
        if (basePage && cropBox != null && !coversPage(cropBox, page.getMediaBox())) {
            // 裁剪只改變顯示範圍，裁掉的底圖內容仍在檔案裡，不能當作已去掉
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "第 " + pageNumber + " 頁裁剪了底圖頁（cropBox）：裁剪只改變顯示範圍，"
                    + "裁掉的底圖內容仍會留在匯出檔案裡，請去掉裁剪，或把底圖裁好後重新匯入");
        }
        if (publicOutput && cropBox != null && !coversPage(cropBox, page.getMediaBox())) {
            // 公開輸出：空白頁的裁剪同樣只改變顯示範圍，裁掉的業務資料仍在檔案裡
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "第 " + pageNumber + " 頁設定了裁剪（cropBox）：匿名分享不支援頁面裁剪，"
                    + "裁掉的內容仍會留在檔案裡，請去掉裁剪");
        }
        if (flow != null && cropBox != null && !coversPage(cropBox, page.getMediaBox())) {
            // 分頁新增的各頁沿用同一裁剪框，會把各頁已有的明細裁掉
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "第 " + pageNumber + " 頁的表格需要分頁，但頁面設定了裁剪（cropBox）："
                    + "新增的各頁會裁掉已有明細，請去掉裁剪");
        }
        if (flow != null && Math.abs(page.getMediaBox().getHeight() - flow.pageHeight) > 0.5) {
            // 分頁按快照的頁面尺寸排版，實際頁面（底圖頁）高度不同時，續頁、表後元素的位置無法確認
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "第 " + pageNumber + " 頁的表格需要分頁，但實際頁面高度（"
                    + NumberUtil.toStr(page.getMediaBox().getHeight()) + " 磅）與頁面尺寸（" + NumberUtil.toStr(flow.pageHeight)
                    + " 磅）不一致，請重新匯入底圖或調整頁面尺寸");
        }
        try (PDPageContentStream cs = new PDPageContentStream(document, page,
                PDPageContentStream.AppendMode.APPEND, true, true)) {
            PDRectangle mediaBox = page.getMediaBox();
            Frame frame = new Frame(mediaBox.getLowerLeftX(), mediaBox.getLowerLeftY() + mediaBox.getHeight(),
                    numbers[0], numbers[1]);
            // 1. 底圖頁上可見註解的外觀（公開輸出時已隨底圖渲染進圖片）
            if (basePage && !publicOutput) {
                drawAnnotationAppearances(cs, base.getPage(pageMeta.getIntValue("sourcePageNumber") - 1));
            }
            // 2. 非底圖頁的背景色
            if (!excludeBase && !basePage) {
                float[] background = color(pageMeta.getString("backgroundColor"));
                if (background != null && !"#ffffff".equalsIgnoreCase(pageMeta.getString("backgroundColor"))) {
                    cs.setNonStrokingColor(background[0], background[1], background[2]);
                    cs.addRect(mediaBox.getLowerLeftX(), mediaBox.getLowerLeftY(), mediaBox.getWidth(), mediaBox.getHeight());
                    cs.fill();
                }
            }
            // 3. 元素：表格分頁時，分頁的表格只畫本頁的資料行，其餘元素按 flow 決定畫不畫、畫在哪
            for (JSONObject element : pageElements(snapshot, pageId)) {
                if (element.getBooleanValue("hidden")) {
                    continue;
                }
                float top = element.getJSONObject("transform").getFloatValue("top");
                int[] rows = null;
                if (flow != null) {
                    String id = element.getString("id");
                    if (flow.tableId.equals(id)) {
                        if (chunk >= flow.chunks.size()) {
                            continue;
                        }
                        rows = flow.chunks.get(chunk);
                        top = chunk > 0 ? flow.continuationTop : top;
                    } else if (flow.aboveOnceIds.contains(id)) {
                        if (chunk != 0) {
                            continue;
                        }
                    } else if (flow.trailingTops.containsKey(id)) {
                        if (chunk != flow.trailingPage) {
                            continue;
                        }
                        top = flow.trailingTops.get(id);
                    }
                }
                drawElement(cs, element, frame, top, rows);
            }
        }
        // 4. 旋轉、裁剪框（底圖頁只接受不裁內容的裁剪框，見上）
        if (pageMeta.get("rotation") instanceof Number) {
            page.setRotation(pageMeta.getIntValue("rotation"));
        }
        if (cropBox != null && !basePage) {
            PDRectangle mediaBox = page.getMediaBox();
            float top = cropBox.getFloatValue("top");
            float height = cropBox.getFloatValue("height");
            page.setCropBox(new PDRectangle(mediaBox.getLowerLeftX() + cropBox.getFloatValue("left"),
                    mediaBox.getLowerLeftY() + Math.max(0, mediaBox.getHeight() - top - height),
                    cropBox.getFloatValue("width"), height));
        }
    }

    /**
     * 讀取底圖：data URI 解碼後載入，去掉活動內容；沒有底圖時為 null
     */
    private void loadBase(JSONObject sourceDocumentRef) throws IOException {
        String dataUri = sourceDocumentRef != null ? sourceDocumentRef.getString("dataUri") : null;
        if (StrUtil.isBlank(dataUri)) {
            return;
        }
        Matcher matcher = PDF_DATA_URI.matcher(dataUri.trim());
        if (!matcher.matches()) {
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "底圖只支援內嵌的 PDF（data:application/pdf;base64），不讀取外部地址");
        }
        byte[] content;
        try {
            content = Base64.decode(matcher.group(2).replaceAll("\\s", ""));
        } catch (RuntimeException ex) {
            throw exception(AJ_PDF_EXPORT_FAILED, "底圖不是合法的 base64");
        }
        if (!AjPdfImporter.hasPdfHeader(content)) {
            throw exception(AJ_PDF_EXPORT_FAILED, "底圖不是 PDF 檔案");
        }
        base = AjPdfImporter.load(content);
        AjPdfSanitizer.sanitize(base);
    }

    /**
     * 新建一頁：引用底圖的頁複製底圖那一頁（資源字典複製一層，疊加內容不影響底圖的其他引用），否則按頁尺寸新建空白頁
     */
    private PDPage createPage(JSONObject pageMeta, JSONObject doc, boolean excludeBase, int pageNumber) throws IOException {
        Integer sourcePageNumber = pageMeta.getInteger("sourcePageNumber");
        // 1. 底圖頁
        if (sourcePageNumber != null && !excludeBase) {
            if (base == null) {
                throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "第 " + pageNumber + " 頁引用了底圖第 " + sourcePageNumber + " 頁，但快照裡沒有底圖");
            }
            if (sourcePageNumber < 1 || sourcePageNumber > base.getNumberOfPages()) {
                throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "第 " + pageNumber + " 頁引用的底圖第 " + sourcePageNumber
                        + " 頁不存在（底圖共 " + base.getNumberOfPages() + " 頁）");
            }
            return publicOutput ? rasterBasePage(base.getPage(sourcePageNumber - 1), sourcePageNumber)
                    : copyBasePage(base.getPage(sourcePageNumber - 1), sourcePageNumber);
        }
        // 2. 空白頁：頁尺寸；不畫底圖時，沒有頁尺寸的取底圖對應頁的尺寸（同 yudao-univer）
        JSONObject size = pageMeta.getJSONObject("pageSize");
        float width;
        float height;
        if (size == null && excludeBase && sourcePageNumber != null && base != null
                && sourcePageNumber >= 1 && sourcePageNumber <= base.getNumberOfPages()) {
            PDRectangle mediaBox = base.getPage(sourcePageNumber - 1).getMediaBox();
            width = mediaBox.getWidth();
            height = mediaBox.getHeight();
        } else {
            JSONObject effective = size != null ? size : doc.getJSONObject("pageSize");
            width = effective != null ? number(effective, "width", DEFAULT_PAGE_WIDTH) : DEFAULT_PAGE_WIDTH;
            height = effective != null ? number(effective, "height", DEFAULT_PAGE_HEIGHT) : DEFAULT_PAGE_HEIGHT;
        }
        PDPage page = new PDPage(new PDRectangle(width, height));
        document.addPage(page);
        return page;
    }

    /**
     * 複製底圖的一頁，成為獨立的新頁：輸出檔案裡不帶底圖的其他頁
     *
     * 不用 PDDocument#importPage：它淺複製頁面字典，註解的 /P、/Parent 等引用會把底圖的頁樹、其他頁一起寫進輸出檔案。這裡只複製：
     * 1. 頁面框（MediaBox、CropBox）、旋轉、透明組（Group）、UserUnit，及內容流本身
     * 2. 資源：只留內容流裡用到名字的（底圖常把整份檔案的資源放在一個字典裡給各頁共用），新加的資源寫進複製出來的字典
     * 3. 註解不復制：可見註解的外觀在繪製時畫進頁面內容，見 {@link #drawAnnotationAppearances(PDPageContentStream, PDPage)}
     */
    private PDPage copyBasePage(PDPage source, int sourcePageNumber) throws IOException {
        PDRectangle mediaBox = source.getMediaBox();
        PDPage page = new PDPage(copyBox(mediaBox));
        PDRectangle cropBox = source.getCropBox();
        if (cropBox != null && !sameBox(cropBox, mediaBox)) {
            page.setCropBox(copyBox(cropBox));
        }
        page.setRotation(source.getRotation());
        COSDictionary dict = page.getCOSObject();
        for (COSName key : Arrays.asList(COSName.GROUP, COSName.getPDFName("UserUnit"))) {
            if (source.getCOSObject().containsKey(key)) {
                dict.setItem(key, source.getCOSObject().getItem(key));
            }
        }
        // 內容流為陣列時複製陣列：追加疊加內容會改陣列本身，同一底圖頁用在多頁時互不影響
        COSBase contents = source.getCOSObject().getDictionaryObject(COSName.CONTENTS);
        if (contents instanceof COSArray) {
            COSArray copy = new COSArray();
            for (int i = 0; i < ((COSArray) contents).size(); i++) {
                copy.add(((COSArray) contents).get(i));
            }
            dict.setItem(COSName.CONTENTS, copy);
        } else if (contents != null) {
            dict.setItem(COSName.CONTENTS, source.getCOSObject().getItem(COSName.CONTENTS));
        }
        PDResources resources = source.getResources();
        page.setResources(resources != null ? new PDResources(copyResources(resources.getCOSObject(),
                usedResourceNames(source, sourcePageNumber))) : new PDResources());
        document.addPage(page);
        return page;
    }

    /**
     * 公開輸出的底圖頁：底圖那一頁（含註解外觀）渲染成圖片，畫在新頁上，新頁不引用底圖的任何物件
     *
     * 圖片覆蓋整個 MediaBox，疊加座標同後台；底圖頁自帶的裁剪框與 MediaBox 不同、帶旋轉時，渲染範圍、方向與疊加座標對不上，報錯。
     * 旋轉、裁剪框的判定同匯入（{@link AjPdfImporter#pageRotation(PDPage)}、{@link AjPdfImporter#pageCropMatches(PDPage)}：
     * 原始數字、繼承值、0.01pt 誤差），匯入成功的底圖在這裡不會因為單精度誤差被拒
     */
    private PDPage rasterBasePage(PDPage source, int sourcePageNumber) throws IOException {
        // 1. 驗證：渲染範圍是 CropBox、方向含 /Rotate，只接受與 MediaBox 一致、不旋轉的底圖頁
        Double rotation = AjPdfImporter.pageRotation(source);
        if (rotation == null || rotation != 0) {
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "底圖第 " + sourcePageNumber + " 頁帶旋轉（/Rotate "
                    + (rotation == null ? "格式不正確" : NumberUtil.toStr(rotation)) + "）：匿名分享暫不支援，請把底圖轉正後重新匯入");
        }
        PDRectangle mediaBox = source.getMediaBox();
        if (!Boolean.TRUE.equals(AjPdfImporter.pageCropMatches(source))) {
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "底圖第 " + sourcePageNumber + " 頁自帶裁剪框（CropBox）：裁掉的內容仍在底圖裡，"
                    + "匿名分享暫不支援，請把底圖裁好（或去掉裁剪）後重新匯入");
        }
        float dpi = publicBaseDpi(sourcePageNumber, mediaBox.getWidth(), mediaBox.getHeight());
        // 2. 渲染成圖片（同一底圖頁只渲染一次），鋪滿新頁
        PDImageXObject image = baseImages.get(sourcePageNumber);
        if (image == null) {
            BufferedImage rendered;
            try {
                rendered = new PDFRenderer(base).renderImageWithDPI(sourcePageNumber - 1, dpi, ImageType.RGB);
            } catch (IOException | RuntimeException ex) {
                log.warn("[rasterBasePage][底圖第 {} 頁渲染失敗]", sourcePageNumber, ex);
                throw exception(AJ_PDF_EXPORT_FAILED, "底圖第 " + sourcePageNumber + " 頁無法渲染");
            }
            image = JPEGFactory.createFromImage(document, rendered, PUBLIC_BASE_JPEG_QUALITY);
            baseImages.put(sourcePageNumber, image);
        }
        PDPage page = new PDPage(new PDRectangle(mediaBox.getWidth(), mediaBox.getHeight()));
        document.addPage(page);
        try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
            cs.drawImage(image, 0, 0, mediaBox.getWidth(), mediaBox.getHeight());
        }
        return page;
    }

    /**
     * 公開輸出時底圖頁的渲染解析度：預設 {@link #PUBLIC_BASE_DPI}，超大頁面按畫素上限降低（頁面尺寸來自底圖檔案，不受快照控制）
     *
     * PDFBox 點陣圖邊長為 floor(頁面 pt × dpi / 72)，至少 1 畫素；按總畫素、單邊畫素取最小的縮放
     */
    static float publicBaseDpi(int sourcePageNumber, float width, float height) {
        if (!Float.isFinite(width) || !Float.isFinite(height) || width <= 0 || height <= 0) {
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "底圖第 " + sourcePageNumber + " 頁的頁面尺寸（MediaBox）無效");
        }
        double scale = PUBLIC_BASE_DPI / 72d;
        double cap = Math.min(Math.sqrt(PUBLIC_BASE_MAX_PIXELS / ((double) width * height)),
                Math.min(PUBLIC_BASE_MAX_SIDE / (double) width, PUBLIC_BASE_MAX_SIDE / (double) height));
        if (cap < scale) {
            scale = cap * 0.999; // 留出 float 舍入的餘量，保證不超上限
        }
        return (float) (scale * 72d);
    }

    /**
     * 裁剪框（快照座標，左上角原點）是否覆蓋整頁：覆蓋時等於不裁剪
     */
    private static boolean coversPage(JSONObject cropBox, PDRectangle mediaBox) {
        float left = cropBox.getFloatValue("left");
        float top = cropBox.getFloatValue("top");
        return left <= 0.5f && top <= 0.5f && left + cropBox.getFloatValue("width") >= mediaBox.getWidth() - 0.5f
                && top + cropBox.getFloatValue("height") >= mediaBox.getHeight() - 0.5f;
    }

    private static PDRectangle copyBox(PDRectangle box) {
        return new PDRectangle(box.getLowerLeftX(), box.getLowerLeftY(), box.getWidth(), box.getHeight());
    }

    /**
     * 兩個頁面框是否一致：允許 0.01 pt 的誤差
     */
    private static boolean sameBox(PDRectangle a, PDRectangle b) {
        return Math.abs(a.getLowerLeftX() - b.getLowerLeftX()) < 0.01f && Math.abs(a.getLowerLeftY() - b.getLowerLeftY()) < 0.01f
                && Math.abs(a.getWidth() - b.getWidth()) < 0.01f && Math.abs(a.getHeight() - b.getHeight()) < 0.01f;
    }

    /**
     * 內容流裡出現的全部名字（Do、Tf、gs、cs、scn、sh、BDC 等運算元）：資源只留這些名字，寧多勿少
     */
    private static Set<COSName> usedResourceNames(PDPage source, int sourcePageNumber) {
        Set<COSName> names = new HashSet<>();
        try {
            PDFStreamParser parser = new PDFStreamParser(source);
            for (Object token = parser.parseNextToken(); token != null; token = parser.parseNextToken()) {
                if (token instanceof COSName) {
                    names.add((COSName) token);
                }
            }
        } catch (IOException | RuntimeException ex) {
            log.warn("[usedResourceNames][底圖第 {} 頁內容解析失敗]", sourcePageNumber, ex);
            throw exception(AJ_PDF_EXPORT_FAILED, "底圖第 " + sourcePageNumber + " 頁的內容無法解析");
        }
        return names;
    }

    /**
     * 複製資源字典的第一、二層，第二層只留用到的名字（字型、圖片等資源物件本身共用）；新加的資源只寫進複製出來的字典。
     * 顏色空間的 DefaultGray、DefaultRGB、DefaultCMYK 不按名字引用，保留
     */
    private static COSDictionary copyResources(COSDictionary source, Set<COSName> usedNames) {
        COSDictionary copy = new COSDictionary();
        for (COSName key : source.keySet()) {
            COSBase value = source.getDictionaryObject(key);
            if (!(value instanceof COSDictionary)) {
                copy.setItem(key, source.getItem(key));
                continue;
            }
            COSDictionary category = new COSDictionary();
            for (COSName name : ((COSDictionary) value).keySet()) {
                if (usedNames.contains(name) || (COSName.COLORSPACE.equals(key) && name.getName().startsWith("Default"))) {
                    category.setItem(name, ((COSDictionary) value).getItem(name));
                }
            }
            copy.setItem(key, category);
        }
        return copy;
    }

    /**
     * 註解是否顯示：彈出視窗（Popup）預設關閉不顯示；隱藏（Hidden）、不顯示（NoView）的不顯示
     */
    static boolean isVisibleAnnotation(PDAnnotation annotation) {
        return !"Popup".equals(annotation.getSubtype()) && !annotation.isHidden() && !annotation.isNoView();
    }

    /**
     * 把底圖頁上可見註解的外觀（Normal appearance）按 PDF 規範 12.5.5 畫進頁面內容：外觀的 BBox 經其 Matrix 變換後對映到註解的 Rect。
     * 註解已去掉活動內容（見 {@link AjPdfSanitizer}）；沒有外觀的註解不畫（匯入時提示）
     */
    private static void drawAnnotationAppearances(PDPageContentStream cs, PDPage source) throws IOException {
        for (PDAnnotation annotation : source.getAnnotations()) {
            PDAppearanceStream appearance = isVisibleAnnotation(annotation) ? annotation.getNormalAppearanceStream() : null;
            PDRectangle rect = annotation.getRectangle();
            PDRectangle bbox = appearance != null ? appearance.getBBox() : null;
            if (bbox == null || rect == null || rect.getWidth() <= 0 || rect.getHeight() <= 0) {
                continue;
            }
            Rectangle2D box = bbox.transform(appearance.getMatrix()).getBounds2D();
            if (box.getWidth() <= 0 || box.getHeight() <= 0) {
                continue;
            }
            Matrix matrix = Matrix.getTranslateInstance(rect.getLowerLeftX(), rect.getLowerLeftY());
            matrix.scale((float) (rect.getWidth() / box.getWidth()), (float) (rect.getHeight() / box.getHeight()));
            matrix.translate((float) -box.getX(), (float) -box.getY());
            cs.saveGraphicsState();
            cs.transform(matrix);
            cs.drawForm(appearance);
            cs.restoreGraphicsState();
        }
    }

    /**
     * 頁面座標：快照的左上角原點換算成 PDF 座標；目前頁的頁碼
     */
    private static final class Frame {

        private final float originX;
        private final float originTop;
        private final int pageNumber;
        private final int totalPages;

        private Frame(float originX, float originTop, int pageNumber, int totalPages) {
            this.originX = originX;
            this.originTop = originTop;
            this.pageNumber = pageNumber;
            this.totalPages = totalPages;
        }

        private float x(float left) {
            return originX + left;
        }

        /**
         * @return 快照裡 top 對應的 PDF 縱座標（向上為正）
         */
        private float y(float top) {
            return originTop - top;
        }

    }

    // ========== 元素 ==========

    /**
     * 畫一個元素
     *
     * @param snapshotTop 元素的 top（快照座標）：通常為 transform.top，表格分頁時為續頁、表後的位置
     * @param tableRows   表格分頁時本頁的資料行 [起始下標, 行數]，否則為 null（畫全部資料行）
     */
    private void drawElement(PDPageContentStream cs, JSONObject element, Frame frame, float snapshotTop, int[] tableRows)
            throws IOException {
        JSONObject transform = element.getJSONObject("transform");
        float left = frame.x(transform.getFloatValue("left"));
        float top = frame.y(snapshotTop);
        float width = transform.getFloatValue("width");
        float height = transform.getFloatValue("height");
        String type = element.getString("type");
        cs.saveGraphicsState();
        try {
            // 1. 旋轉：繞元素中心順時針
            float angle = transform.getFloatValue("angle");
            if (angle != 0) {
                float cx = left + width / 2;
                float cy = top - height / 2;
                cs.transform(Matrix.getTranslateInstance(cx, cy));
                cs.transform(Matrix.getRotateInstance(Math.toRadians(-angle), 0, 0));
                cs.transform(Matrix.getTranslateInstance(-cx, -cy));
            }
            // 2. 透明度：高亮預設 0.38，其餘預設 1
            Float opacity = element.getFloat("opacity");
            if (opacity == null && "shape".equals(type) && "highlight".equals(element.getString("shapeType"))) {
                opacity = 0.38f;
            }
            if (opacity != null && opacity < 1) {
                PDExtendedGraphicsState state = new PDExtendedGraphicsState();
                state.setNonStrokingAlphaConstant(Math.max(0, opacity));
                state.setStrokingAlphaConstant(Math.max(0, opacity));
                cs.setGraphicsStateParameters(state);
            }
            // 3. 按型別繪製
            switch (type) {
                case "text":
                    drawTextElement(cs, element, left, top, width, height, frame);
                    break;
                case "list":
                    drawListElement(cs, element, left, top, width, height, frame);
                    break;
                case "image":
                    drawImageElement(cs, element, left, top, width, height);
                    break;
                case "table":
                    drawTableElement(cs, element, left, top, width, tableRows);
                    break;
                case "shape":
                    drawShapeElement(cs, element, left, top, width, height);
                    break;
                case "line":
                    drawLine(cs, left, top, width, height, element.getString("strokeColor"),
                            number(element, "strokeWidth", 1.5f), dash(element),
                            element.getBooleanValue("startArrow"), element.getBooleanValue("endArrow"));
                    break;
                case "ellipse":
                    drawEllipseElement(cs, element, left, top, width, height);
                    break;
                case "polygon":
                    drawPolygonElement(cs, element, left, top, width, height);
                    break;
                default:
                    // 驗證時已拒絕
                    break;
            }
        } finally {
            cs.restoreGraphicsState();
        }
    }

    private void drawShapeElement(PDPageContentStream cs, JSONObject element, float left, float top, float width, float height)
            throws IOException {
        String shapeType = element.getString("shapeType");
        float[] fill = color(element.getString("fillColor"));
        float[] stroke = color(element.getString("strokeColor"));
        float strokeWidth = number(element, "strokeWidth", 1);
        if ("line".equals(shapeType)) {
            drawLine(cs, left, top, width, height, element.getString("strokeColor"), strokeWidth, dash(element),
                    element.getBooleanValue("startArrow"), element.getBooleanValue("endArrow"));
        } else if ("ellipse".equals(shapeType)) {
            if (hasPaint(fill, stroke, strokeWidth)) {
                addEllipse(cs, left + width / 2, top - height / 2, width / 2, height / 2);
                paint(cs, fill, stroke, strokeWidth, dash(element));
            }
        } else {
            // 矩形、高亮：高亮預設黃色填充、不描邊
            boolean highlight = "highlight".equals(shapeType);
            float[] rectFill = fill != null ? fill : highlight ? DEFAULT_HIGHLIGHT_COLOR : null;
            float[] rectStroke = highlight ? null : stroke;
            if (hasPaint(rectFill, rectStroke, strokeWidth)) {
                cs.addRect(left, top - height, width, height);
                paint(cs, rectFill, rectStroke, strokeWidth, dash(element));
            }
        }
    }

    private void drawEllipseElement(PDPageContentStream cs, JSONObject element, float left, float top, float width, float height)
            throws IOException {
        float strokeWidth = number(element, "strokeWidth", 1.5f);
        float[] fill = color(element.getString("fillColor"));
        float[] stroke = color(element.getString("strokeColor"));
        if (hasPaint(fill, stroke, strokeWidth)) {
            addEllipse(cs, left + width / 2, top - height / 2, width / 2, height / 2);
            paint(cs, fill, stroke, strokeWidth, dash(element));
        }
    }

    private void drawPolygonElement(PDPageContentStream cs, JSONObject element, float left, float top, float width, float height)
            throws IOException {
        List<float[]> points = polygonPoints(element.getJSONArray("points"), element.getInteger("sides"),
                element.getFloat("innerRadiusRatio"));
        float strokeWidth = number(element, "strokeWidth", 1.5f);
        float[] fill = color(element.getString("fillColor"));
        float[] stroke = color(element.getString("strokeColor"));
        if (points.size() < 3 || !hasPaint(fill, stroke, strokeWidth)) {
            return;
        }
        for (int i = 0; i < points.size(); i++) {
            float x = left + points.get(i)[0] * width;
            float y = top - points.get(i)[1] * height;
            if (i == 0) {
                cs.moveTo(x, y);
            } else {
                cs.lineTo(x, y);
            }
        }
        cs.closePath();
        paint(cs, fill, stroke, strokeWidth, dash(element));
    }

    /**
     * 多邊形的頂點（0..1），同 yudao-univer 的 resolvePolygonNormalizedPoints：有 3 個以上 points 時用它，否則按 sides、innerRadiusRatio 生成正多邊形、星形
     */
    static List<float[]> polygonPoints(JSONArray points, Integer sides, Float innerRadiusRatio) {
        List<float[]> result = new ArrayList<>();
        if (points != null && points.size() >= 3) {
            for (int i = 0; i < points.size(); i++) {
                JSONObject point = points.getJSONObject(i);
                result.add(new float[]{clamp01(point.getFloatValue("x")), clamp01(point.getFloatValue("y"))});
            }
            return result;
        }
        int n = Math.max(3, Math.min(24, sides != null ? sides : 6));
        boolean star = innerRadiusRatio != null && innerRadiusRatio > 0 && innerRadiusRatio < 1;
        int total = star ? n * 2 : n;
        for (int i = 0; i < total; i++) {
            double angle = -Math.PI / 2 + (i * 2 * Math.PI) / total;
            double radius = star && i % 2 == 1 ? 0.5 * innerRadiusRatio : 0.5;
            result.add(new float[]{(float) (0.5 + radius * Math.cos(angle)), (float) (0.5 + radius * Math.sin(angle))});
        }
        return result;
    }

    private static float clamp01(float value) {
        return Math.max(0, Math.min(1, value));
    }

    /**
     * 水平直線，畫在元素高度的中間，可帶箭頭，同 yudao-univer 的 drawVectorLineWithArrows
     */
    private void drawLine(PDPageContentStream cs, float left, float top, float width, float height, String strokeColor,
                          float strokeWidth, float[] dash, boolean startArrow, boolean endArrow) throws IOException {
        float[] stroke = color(strokeColor) != null ? color(strokeColor) : DEFAULT_LINE_COLOR;
        float thickness = Math.max(0.5f, strokeWidth);
        float midY = top - height / 2;
        float arrowLength = Math.min(width * 0.35f, Math.max(6, thickness * 3.8f));
        float arrowHalfWidth = arrowLength * 0.56f;
        float startX = startArrow ? left + arrowLength * 0.68f : left;
        float endX = endArrow ? left + width - arrowLength * 0.68f : left + width;
        cs.setStrokingColor(stroke[0], stroke[1], stroke[2]);
        cs.setNonStrokingColor(stroke[0], stroke[1], stroke[2]);
        if (endX > startX) {
            cs.setLineWidth(thickness);
            if (dash != null) {
                cs.setLineDashPattern(dash, 0);
            }
            cs.moveTo(startX, midY);
            cs.lineTo(endX, midY);
            cs.stroke();
            cs.setLineDashPattern(new float[0], 0);
        }
        if (startArrow) {
            cs.moveTo(left, midY);
            cs.lineTo(left + arrowLength, midY + arrowHalfWidth);
            cs.lineTo(left + arrowLength, midY - arrowHalfWidth);
            cs.closePath();
            cs.fill();
        }
        if (endArrow) {
            cs.moveTo(left + width, midY);
            cs.lineTo(left + width - arrowLength, midY + arrowHalfWidth);
            cs.lineTo(left + width - arrowLength, midY - arrowHalfWidth);
            cs.closePath();
            cs.fill();
        }
    }

    private static void addEllipse(PDPageContentStream cs, float cx, float cy, float rx, float ry) throws IOException {
        float ox = rx * KAPPA;
        float oy = ry * KAPPA;
        cs.moveTo(cx - rx, cy);
        cs.curveTo(cx - rx, cy + oy, cx - ox, cy + ry, cx, cy + ry);
        cs.curveTo(cx + ox, cy + ry, cx + rx, cy + oy, cx + rx, cy);
        cs.curveTo(cx + rx, cy - oy, cx + ox, cy - ry, cx, cy - ry);
        cs.curveTo(cx - ox, cy - ry, cx - rx, cy - oy, cx - rx, cy);
        cs.closePath();
    }

    /**
     * 填充、描邊目前路徑；呼叫方先用 {@link #hasPaint} 判斷有要畫的
     */
    private static void paint(PDPageContentStream cs, float[] fill, float[] stroke, float strokeWidth, float[] dash) throws IOException {
        if (fill != null) {
            cs.setNonStrokingColor(fill[0], fill[1], fill[2]);
        }
        if (stroke != null) {
            cs.setStrokingColor(stroke[0], stroke[1], stroke[2]);
            cs.setLineWidth(strokeWidth);
            if (dash != null) {
                cs.setLineDashPattern(dash, 0);
            }
        }
        if (fill != null && stroke != null && strokeWidth > 0) {
            cs.fillAndStroke();
        } else if (fill != null) {
            cs.fill();
        } else {
            cs.stroke();
        }
    }

    /**
     * 有沒有要畫的填充、描邊：都沒有時不建路徑
     */
    private static boolean hasPaint(float[] fill, float[] stroke, float strokeWidth) {
        return fill != null || (stroke != null && strokeWidth > 0);
    }

    private static float[] dash(JSONObject element) {
        JSONArray dashArray = element.getJSONArray("dashArray");
        if (dashArray == null || dashArray.isEmpty()) {
            return null;
        }
        float[] result = new float[dashArray.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = Math.max(0, dashArray.getFloatValue(i));
        }
        return result;
    }

    // ========== 圖片 ==========

    private void drawImageElement(PDPageContentStream cs, JSONObject element, float left, float top, float width, float height)
            throws IOException {
        // 1. 來源：resourceId 對應的資源，否則 src；沒有來源時不畫（同 yudao-univer，如繫結欄位沒有值）
        String source = element.getString("src");
        String resourceId = element.getString("resourceId");
        JSONObject bindings = snapshot.getJSONObject("resourceBindings");
        if (StrUtil.isNotEmpty(resourceId) && bindings != null && bindings.getJSONObject(resourceId) != null) {
            source = bindings.getJSONObject(resourceId).getString("dataUri");
        }
        if (StrUtil.isBlank(source)) {
            return;
        }
        PDImageXObject image = image(source.trim(), element.getString("id"));
        // 2. 按 fit 縮放：contain 等比放進、cover 等比鋪滿後裁掉、fill 拉伸（預設，同 yudao-univer）
        String fit = element.getString("fit");
        float drawWidth = width;
        float drawHeight = height;
        if ("contain".equals(fit) || "cover".equals(fit)) {
            float scaleX = width / image.getWidth();
            float scaleY = height / image.getHeight();
            float scale = "contain".equals(fit) ? Math.min(scaleX, scaleY) : Math.max(scaleX, scaleY);
            drawWidth = image.getWidth() * scale;
            drawHeight = image.getHeight() * scale;
        }
        cs.saveGraphicsState();
        if ("cover".equals(fit)) {
            cs.addRect(left, top - height, width, height);
            cs.clip();
        }
        cs.drawImage(image, left + (width - drawWidth) / 2, top - height + (height - drawHeight) / 2, drawWidth, drawHeight);
        cs.restoreGraphicsState();
        // 3. 邊框
        float[] border = color(element.getString("borderColor"));
        float borderWidth = element.getFloatValue("borderWidth");
        if (border != null && borderWidth > 0) {
            cs.addRect(left, top - height, width, height);
            paint(cs, null, border, borderWidth, null);
        }
    }

    /**
     * 讀取圖片：data URI 直接解碼，地址經 imageLoader 讀取；同一來源只讀一次；讀不到、格式不支援時報錯
     */
    private PDImageXObject image(String source, String elementId) {
        if (images.containsKey(source)) {
            return images.get(source);
        }
        byte[] content;
        Matcher matcher = IMAGE_DATA_URI.matcher(source);
        if (matcher.matches()) {
            try {
                content = Base64.decode(matcher.group(2).replaceAll("\\s", ""));
            } catch (RuntimeException ex) {
                content = null;
            }
        } else if (StrUtil.startWithIgnoreCase(source, "data:")) {
            throw exception(AJ_PDF_TEMPLATE_UNSUPPORTED, "圖片元素 " + elementId + " 的 data URI 不是 base64 圖片");
        } else {
            content = imageLoader != null ? imageLoader.apply(source) : null;
        }
        if (content == null || content.length == 0) {
            throw exception(AJ_PDF_EXPORT_FAILED, "圖片元素 " + elementId + " 的圖片讀取失敗（地址只能是檔案服務裡的檔案）");
        }
        try {
            PDImageXObject image = PDImageXObject.createFromByteArray(document, content, "image");
            images.put(source, image);
            return image;
        } catch (IOException | RuntimeException ex) {
            throw exception(AJ_PDF_EXPORT_FAILED, "圖片元素 " + elementId + " 的格式不支援（支援 PNG、JPEG、GIF、BMP）");
        }
    }

    // ========== 表格 ==========

    /**
     * 畫表格：表頭加資料行，每格按文字框畫；行數已在 {@link #validate(JSONObject)} 驗證過，超出元素高度的按 {@link TableFlow} 分頁
     *
     * @param tableRows 表格分頁時本頁的資料行 [起始下標, 行數]，斑馬紋按全域性行號（zebraParity 為 chunk 時按本頁行號）；為 null 時畫全部資料行
     */
    private void drawTableElement(PDPageContentStream cs, JSONObject element, float left, float top, float width,
                                  int[] tableRows) throws IOException {
        JSONArray columns = element.getJSONArray("columns");
        float headerHeight = number(element, "headerHeight", 26);
        float rowHeight = number(element, "rowHeight", 24);
        String borderColor = StrUtil.blankToDefault(element.getString("borderColor"), "#cbd5e1");
        float borderWidth = number(element, "borderWidth", 0.75f);
        String stripe = element.getString("zebraStripeColor") != null ? element.getString("zebraStripeColor")
                : element.getString("stripedColor");
        // 1. 列寬：按 widthRatio 分配，預設為 1
        float[] widths = new float[columns.size()];
        float totalRatio = 0;
        for (int c = 0; c < columns.size(); c++) {
            float ratio = columns.getJSONObject(c).getFloatValue("widthRatio");
            totalRatio += ratio > 0 ? ratio : 1;
        }
        for (int c = 0; c < columns.size(); c++) {
            float ratio = columns.getJSONObject(c).getFloatValue("widthRatio");
            widths[c] = (ratio > 0 ? ratio : 1) / (totalRatio > 0 ? totalRatio : 1) * width;
        }
        // 2. 表頭
        float x = left;
        for (int c = 0; c < columns.size(); c++) {
            JSONObject column = columns.getJSONObject(c);
            JSONObject style = new JSONObject().fluentPut("fontSize", 10).fluentPut("fontWeight", "bold")
                    .fluentPut("backgroundColor", "#f1f5f9").fluentPut("borderColor", borderColor).fluentPut("borderWidth", borderWidth)
                    .fluentPut("textAlign", StrUtil.blankToDefault(column.getString("align"), "left"))
                    .fluentPut("verticalAlign", "middle").fluentPut("padding", 5);
            mergeStyle(style, element.getJSONObject("headerStyle"));
            drawTextBox(cs, StrUtil.nullToEmpty(column.getString("header")), x, top, widths[c], headerHeight, style, false);
            x += widths[c];
        }
        // 3. 資料行：已按元素高度驗證過行數，超出的已分頁
        JSONArray rows = element.getJSONArray("rows");
        int from = tableRows != null ? tableRows[0] : 0;
        int to = tableRows != null ? tableRows[0] + tableRows[1] : (rows != null ? rows.size() : 0);
        boolean chunkParity = "chunk".equals(element.getString("zebraParity"));
        for (int r = from; rows != null && r < to && r < rows.size(); r++) {
            JSONArray cells = rows.get(r) instanceof List ? rows.getJSONArray(r) : new JSONArray();
            int index = r - from;
            float rowTop = top - headerHeight - index * rowHeight;
            boolean striped = (chunkParity ? index : r) % 2 == 1;
            x = left;
            for (int c = 0; c < columns.size(); c++) {
                JSONObject column = columns.getJSONObject(c);
                JSONObject style = new JSONObject().fluentPut("fontSize", 9.5)
                        .fluentPut("backgroundColor", striped && stripe != null ? stripe : "#ffffff")
                        .fluentPut("borderColor", borderColor).fluentPut("borderWidth", borderWidth)
                        .fluentPut("textAlign", StrUtil.blankToDefault(column.getString("align"), "left"))
                        .fluentPut("verticalAlign", "middle").fluentPut("padding", 5);
                mergeStyle(style, element.getJSONObject("bodyStyle"));
                Object raw = c < cells.size() ? cells.get(c) : null;
                drawTextBox(cs, formatCell(raw, column), x, rowTop, widths[c], rowHeight, style, false);
                x += widths[c];
            }
        }
    }

    /**
     * 用 source 裡非 null 的樣式項覆蓋 target（預設樣式 + 元素樣式）
     */
    private static void mergeStyle(JSONObject target, JSONObject source) {
        if (source != null) {
            source.forEach((key, value) -> {
                if (value != null) {
                    target.put(key, value);
                }
            });
        }
    }

    /**
     * 單元格的文字，同 yudao-univer 的 formatPdfTableCell：text 原樣；number 千分位；currency 帶貨幣符號（預設 ¥、2 位小數）；
     * percent 乘 100 加 %（已是百分數文字的不乘），預設 2 位小數；不是數值時原樣
     */
    static String formatCell(Object raw, JSONObject column) {
        if (raw == null) {
            return "";
        }
        String format = StrUtil.blankToDefault(column.getString("format"), "text");
        String text = raw instanceof BigDecimal ? ((BigDecimal) raw).toPlainString() : String.valueOf(raw);
        if ("text".equals(format) || text.trim().isEmpty()) {
            return "text".equals(format) ? text : "";
        }
        Double parsed = parseNumber(raw);
        if (parsed == null) {
            return text;
        }
        Integer decimals = column.getInteger("decimals");
        switch (format) {
            case "number":
                return formatNumber(parsed, decimals);
            case "currency":
                return (parsed < 0 ? "-" : "") + StrUtil.nullToDefault(column.getString("currencySymbol"), "¥")
                        + formatNumber(Math.abs(parsed), decimals != null ? decimals : 2);
            case "percent":
                double value = raw instanceof String && text.trim().endsWith("%") ? parsed : parsed * 100;
                return BigDecimal.valueOf(value).setScale(clampDecimals(decimals != null ? decimals : 2), RoundingMode.HALF_UP)
                        .toPlainString() + "%";
            default:
                return text;
        }
    }

    /**
     * 單元格值轉數字：去掉貨幣符號、千分位、空白、末尾 %；不是數值時返回 null
     */
    private static Double parseNumber(Object raw) {
        if (raw instanceof Number) {
            double value = ((Number) raw).doubleValue();
            return Double.isFinite(value) ? value : null;
        }
        if (!(raw instanceof String)) {
            return null;
        }
        String trimmed = ((String) raw).trim();
        if (trimmed.endsWith("%")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }
        String cleaned = trimmed.replaceAll("[¥$€£,\\s]", "");
        if (!cleaned.matches("^[+-]?(\\d+\\.?\\d*|\\.\\d+)$")) {
            return null;
        }
        double value = Double.parseDouble(cleaned);
        return Double.isFinite(value) ? value : null;
    }

    /**
     * 千分位數字，同 yudao-univer 的 formatNumberWithCommas：有小數位數時四捨五入到該位數，否則整數原樣、小數最多 4 位
     */
    private static String formatNumber(double value, Integer decimals) {
        BigDecimal abs = BigDecimal.valueOf(Math.abs(value));
        String fixed = decimals != null ? abs.setScale(clampDecimals(decimals), RoundingMode.HALF_UP).toPlainString()
                : abs.setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        String integerPart = StrUtil.subBefore(fixed, '.', false);
        String decimalPart = fixed.contains(".") ? fixed.substring(fixed.indexOf('.')) : "";
        StringBuilder withCommas = new StringBuilder();
        for (int i = 0; i < integerPart.length(); i++) {
            if (i > 0 && (integerPart.length() - i) % 3 == 0) {
                withCommas.append(',');
            }
            withCommas.append(integerPart.charAt(i));
        }
        return (value < 0 ? "-" : "") + withCommas + decimalPart;
    }

    private static int clampDecimals(int decimals) {
        return Math.max(0, Math.min(8, decimals));
    }

    // ========== 文字 ==========

    private void drawTextElement(PDPageContentStream cs, JSONObject element, float left, float top, float width, float height,
                                 Frame frame) throws IOException {
        String text = pageTokens(StrUtil.nullToEmpty(element.getString("content")), frame);
        JSONObject style = element.getJSONObject("style") != null ? element.getJSONObject("style").clone() : new JSONObject();
        // 自動縮小字號，同 yudao-univer 的 computeAutoFitFontSize
        if (element.getBooleanValue("autoFitFontSize")) {
            style.put("fontSize", autoFitFontSize(text, width, height, number(style, "fontSize", 12),
                    number(element, "minFontSize", 6), number(style, "padding", 4), number(style, "lineHeight", 1.4f)));
        }
        // 底圖原生文字轉成的文字框只有一行時不換行，同 yudao-univer 的 noWrapSingleLine
        JSONObject metadata = element.getJSONObject("metadata");
        boolean noWrap = metadata != null && metadata.get("promotedFromNativeSpanId") != null && !text.contains("\n");
        drawTextBox(cs, text, left, top, width, height, style, noWrap);
    }

    private void drawListElement(PDPageContentStream cs, JSONObject element, float left, float top, float width, float height,
                                 Frame frame) throws IOException {
        JSONArray items = element.getJSONArray("items");
        String listType = element.getString("listType");
        StringBuilder text = new StringBuilder();
        for (int i = 0; items != null && i < items.size(); i++) {
            if (i > 0) {
                text.append('\n');
            }
            String prefix = "ordered".equals(listType) ? (i + 1) + ". " : "check".equals(listType) ? "☑ " : "• ";
            text.append(prefix).append(pageTokens(StrUtil.nullToEmpty(items.getString(i)), frame));
        }
        JSONObject style = new JSONObject().fluentPut("fontSize", 10.5).fluentPut("verticalAlign", "top");
        mergeStyle(style, element.getJSONObject("style"));
        drawTextBox(cs, text.toString(), left, top, width, height, style, false);
    }

    /**
     * 替換 {{page}}、{{totalPages}}：填數不處理它們，按物理頁在這裡替換（頁碼加 startPageNumber）
     */
    private static String pageTokens(String text, Frame frame) {
        if (!text.contains("{{")) {
            return text;
        }
        String result = PAGE_TOKEN.matcher(text).replaceAll(String.valueOf(frame.pageNumber));
        return TOTAL_PAGES_TOKEN.matcher(result).replaceAll(String.valueOf(frame.totalPages));
    }

    static float autoFitFontSize(String text, float width, float height, float baseFontSize, float minFontSize,
                                 float padding, float lineHeight) {
        if (text.isEmpty()) {
            return baseFontSize;
        }
        float innerWidth = Math.max(8, width - padding * 2);
        float innerHeight = Math.max(8, height - padding * 2);
        for (float size = baseFontSize; size >= minFontSize; size -= 0.5f) {
            int lines = 0;
            for (String paragraph : text.split("\n", -1)) {
                if (paragraph.isEmpty()) {
                    lines++;
                    continue;
                }
                float estimated = 0;
                for (int i = 0; i < paragraph.length(); i++) {
                    estimated += paragraph.charAt(i) > 127 ? size : size * 0.58f;
                }
                lines += Math.max(1, (int) Math.ceil(estimated / innerWidth));
            }
            if (lines * size * lineHeight <= innerHeight + 1) {
                return Math.round(size * 10) / 10f;
            }
        }
        return minFontSize;
    }

    /**
     * 畫一個文字框，同 yudao-univer 的 drawTextBox：底色、邊框，再按對齊方式逐行畫文字
     *
     * @param top    頂邊（PDF 座標）
     * @param noWrap 不換行
     */
    private void drawTextBox(PDPageContentStream cs, String text, float left, float top, float width, float height,
                             JSONObject style, boolean noWrap) throws IOException {
        // 1. 底色、邊框：有底色，或有邊框色且邊框寬度大於 0 時畫
        float[] background = color(style.getString("backgroundColor"));
        float[] border = color(style.getString("borderColor"));
        Float borderWidth = style.getFloat("borderWidth");
        if (background != null || (border != null && borderWidth != null && borderWidth > 0)) {
            cs.addRect(left, top - height, width, height);
            paint(cs, background, border, borderWidth != null ? borderWidth : 1, null);
        }
        if (text.isEmpty()) {
            return;
        }
        // 2. 分行
        AjPdfFont pdfFont = font();
        text = sanitize(text, pdfFont);
        float fontSize = number(style, "fontSize", 12);
        float padding = number(style, "padding", 4);
        float lineAdvance = fontSize * number(style, "lineHeight", 1.35f);
        List<String> lines = noWrap ? Arrays.asList(text.split("\n", -1))
                : wrap(text, Math.max(10, width - padding * 2), fontSize, pdfFont);
        // 3. 首行基線：頂端為內邊距下一個字的高度；居中按整段居中（單行同 yudao-univer）；底端為末行基線在內邊距之上
        String verticalAlign = style.getString("verticalAlign");
        float blockHeight = fontSize * 0.75f + (lines.size() - 1) * lineAdvance;
        float firstBaseline;
        if ("middle".equals(verticalAlign)) {
            firstBaseline = top - (height - blockHeight) / 2 - fontSize * 0.75f;
        } else if ("bottom".equals(verticalAlign)) {
            firstBaseline = top - height + padding + (lines.size() - 1) * lineAdvance;
        } else {
            firstBaseline = top - padding - fontSize * 0.85f;
        }
        // 4. 逐行畫
        float[] color = color(style.getString("color")) != null ? color(style.getString("color")) : DEFAULT_TEXT_COLOR;
        boolean bold = "bold".equals(style.getString("fontWeight"));
        boolean italic = style.getBooleanValue("italic");
        boolean underline = style.getBooleanValue("underline");
        String align = style.getString("textAlign");
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isEmpty()) {
                continue;
            }
            float lineWidth = measure(line, fontSize, pdfFont);
            float x = left + padding;
            if ("center".equals(align)) {
                x = left + Math.max(padding, (width - lineWidth) / 2);
            } else if ("right".equals(align)) {
                x = left + Math.max(padding, width - padding - lineWidth);
            }
            float baseline = firstBaseline - i * lineAdvance;
            cs.setNonStrokingColor(color[0], color[1], color[2]);
            cs.beginText();
            cs.setFont(pdfFont.getFont(), fontSize);
            if (bold) {
                cs.setRenderingMode(RenderingMode.FILL_STROKE);
                cs.setStrokingColor(color[0], color[1], color[2]);
                cs.setLineWidth(fontSize * 0.03f);
            }
            cs.setTextMatrix(new Matrix(1, 0, italic ? 0.2f : 0, 1, x, baseline));
            cs.showText(line);
            cs.endText();
            if (bold) {
                cs.setRenderingMode(RenderingMode.FILL);
            }
            if (underline) {
                cs.setStrokingColor(color[0], color[1], color[2]);
                cs.setLineWidth(Math.max(0.5f, fontSize * 0.05f));
                cs.moveTo(x, baseline - fontSize * 0.12f);
                cs.lineTo(x + lineWidth, baseline - fontSize * 0.12f);
                cs.stroke();
            }
        }
    }

    /**
     * 按寬度分行：先按換行符分段，中文按字、西文按詞（空格）斷開，單詞比整行還寬時按字斷開；行首避開標點，同 AjWordPdfWriter
     */
    static List<String> wrap(String text, float maxWidth, float fontSize, AjPdfFont font) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            // 1. 切成不可再分的片：連續的西文字母數字為一片，其餘每個字元為一片
            List<String> pieces = new ArrayList<>();
            int i = 0;
            while (i < paragraph.length()) {
                int codePoint = paragraph.codePointAt(i);
                int end = i + Character.charCount(codePoint);
                if (isWordChar(codePoint)) {
                    while (end < paragraph.length() && isWordChar(paragraph.codePointAt(end))) {
                        end += Character.charCount(paragraph.codePointAt(end));
                    }
                }
                pieces.add(paragraph.substring(i, end));
                i = end;
            }
            // 2. 依次放進行，放不下時換行
            StringBuilder line = new StringBuilder();
            float lineWidth = 0;
            for (String piece : pieces) {
                float pieceWidth = measure(piece, fontSize, font);
                boolean noLineStart = piece.length() == 1 && NO_LINE_START.indexOf(piece.charAt(0)) >= 0;
                if (lineWidth + pieceWidth > maxWidth && line.length() > 0 && !noLineStart) {
                    lines.add(StrUtil.trimEnd(line.toString()));
                    line.setLength(0);
                    lineWidth = 0;
                    if (piece.trim().isEmpty()) {
                        continue;
                    }
                }
                // 單詞比整行還寬：按字斷開
                if (pieceWidth > maxWidth && piece.length() > 1) {
                    for (int k = 0; k < piece.length(); ) {
                        String ch = new String(Character.toChars(piece.codePointAt(k)));
                        float w = measure(ch, fontSize, font);
                        if (lineWidth + w > maxWidth && line.length() > 0) {
                            lines.add(line.toString());
                            line.setLength(0);
                            lineWidth = 0;
                        }
                        line.append(ch);
                        lineWidth += w;
                        k += ch.length();
                    }
                    continue;
                }
                line.append(piece);
                lineWidth += pieceWidth;
            }
            lines.add(StrUtil.trimEnd(line.toString()));
        }
        return lines;
    }

    private static boolean isWordChar(int codePoint) {
        return codePoint < 0x2E80 && Character.isLetterOrDigit(codePoint);
    }

    private static float measure(String text, float fontSize, AjPdfFont font) {
        float width = 0;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            width += font.width(codePoint) * fontSize;
            i += Character.charCount(codePoint);
        }
        return width;
    }

    /**
     * 字型裡沒有的字元換成 ?（字型也沒有 ? 時去掉），換行以外的控制字元去掉，同 AjWordPdfWriter
     */
    private static String sanitize(String text, AjPdfFont font) {
        StringBuilder sb = new StringBuilder(text.length());
        text.codePoints().forEach(codePoint -> {
            if (codePoint == '\n') {
                sb.append('\n');
                return;
            }
            if (codePoint == '\t') {
                sb.append(' ');
                return;
            }
            if (Character.isISOControl(codePoint) || Character.getType(codePoint) == Character.FORMAT) {
                return;
            }
            if (font.hasGlyph(codePoint)) {
                sb.appendCodePoint(codePoint);
            } else if (font.hasGlyph('?')) {
                sb.append('?');
            }
        });
        return sb.toString();
    }

    /**
     * 中文字型：第一次用到時載入並子集嵌入，同 Excel、Word 匯出 PDF
     */
    private AjPdfFont font() {
        if (font == null) {
            font = AjPdfFontLoader.load(document, fontPath, fontFinder);
        }
        return font;
    }

    /**
     * 數值屬性，沒有或不是數值時用預設值，同 AjWordPdfWriter#number
     */
    private static float number(JSONObject object, String key, float defaultValue) {
        Object value = object != null ? object.get(key) : null;
        return value instanceof Number ? ((Number) value).floatValue() : defaultValue;
    }

    // ========== 顏色 ==========

    /**
     * 解析顏色，同 yudao-univer 的 parseHexColor：#rgb、#rrggbb（#rrggbbaa 忽略透明度）；不是十六進位制顏色（如 transparent）時返回 null
     */
    static float[] color(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        Matcher matcher = HEX_COLOR.matcher(value.trim());
        if (!matcher.matches()) {
            return null;
        }
        String hex = matcher.group(1);
        if (hex.length() == 3) {
            hex = "" + hex.charAt(0) + hex.charAt(0) + hex.charAt(1) + hex.charAt(1) + hex.charAt(2) + hex.charAt(2);
        }
        return new float[]{Integer.parseInt(hex.substring(0, 2), 16) / 255f, Integer.parseInt(hex.substring(2, 4), 16) / 255f,
                Integer.parseInt(hex.substring(4, 6), 16) / 255f};
    }

}
