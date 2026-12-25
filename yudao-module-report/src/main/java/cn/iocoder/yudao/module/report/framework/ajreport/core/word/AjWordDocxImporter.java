package cn.iocoder.yudao.module.report.framework.ajreport.core.word;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.ContentTypeEnum;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.poifs.filesystem.FileMagic;
import org.apache.poi.xwpf.usermodel.*;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.util.*;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_WORD_IMPORT_FAILED;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordDocBody.*;

/**
 * 用 POI XWPF 把 docx 解析成 Univer 文件快照（IDocumentData），同時給出不保留、降級的元素清單
 *
 * 芋道新增（D07 服務端匯入）：瀏覽器的 yudao-univer parseDocxBytesWithReport 只取文字、少量樣式和表格文字；
 * 服務端按樣式繼承（文件預設 → 表格樣式 → 段落樣式鏈 → 字元樣式鏈 → 直接格式）算出實際格式，儘量保留常見元素。
 * 清單的 code 沿用 yudao-univer 的 IDocImportWarning，另加 NESTED_TABLE_FLATTENED、UNSUPPORTED_IMAGE、UNSUPPORTED_HYPERLINK、
 * UNSUPPORTED_COLUMNS、BLOCK_SDT_FLATTENED。
 *
 * 只做轉換：結果（快照 + 清單）原樣返回，不儲存、不填數；匯入得到的快照儲存後，預覽、匯出才走 {@link AjWordSnapshotFiller}。
 * 與 PDF 匯入（AjPdfImporter）一樣，不能原樣還原的內容會以清單提示。
 *
 * 保留：
 * 1. 段落：對齊、段前段後、行距、縮排（磅或字元）、段前分頁、與下段同頁、段中不分頁；標題 1～5、標題、副標題樣式；
 *    專案符號、編號列表（按 Univer 預設的 BULLET_LIST、ORDER_LIST 匯入，層級保留）；軟換行拆成新段落（首行縮排、段前距只在第一段，段後距只在最後一段）
 * 2. 文字：字型（西文、中文）、字號、粗斜體、下劃線、刪除線、顏色、突出顯示和底紋、上下標；製表符、分頁符；
 *    超連結（http、https、ftp、mailto 與文件內書籤）；行內內容控制元件（轉成 yudao 內容控制元件區間，保留別名、標籤、鎖定、資料繫結路徑、
 *    日期格式、下拉選項；沒有內容時寫佔位提示）；隱藏文字不匯入
 * 3. 表格：列寬、對齊、行高、跨頁重複表頭、行不跨頁、跨列、跨行、單元格背景、垂直對齊、邊框（表格樣式、表格、單元格三級）、內邊距
 * 4. 圖片：PNG、JPEG、GIF、BMP 的嵌入圖片，大小同原文；浮動圖片轉成嵌入
 * 5. 頁面：紙張、方向、頁邊距、頁首頁尾距離；預設、首頁、奇偶頁的頁首頁尾（含其中的表格、圖片）
 *
 * 不保留（進入清單）：形狀、文字框、SmartArt、OLE 嵌入物件和圖表、腳註尾註、批註與修訂（修訂按插入後的文字匯入）、
 * 多節（取第一節的頁面設定、頁首頁尾）、巢狀表格（內容展開到外層單元格）、塊級內容控制元件（按內容匯入）、域（按目前顯示的文字匯入）、
 * 超出預設的編號格式、分欄（多欄版式、分欄符）、其他協議的超連結、EMF、WMF、SVG、TIFF 等格式和外部連結的圖片。
 * 首字下沉、文字方向、主題字型和主題色不匯入，也不進清單；排版記錄的軟分頁（w:lastRenderedPageBreak）不匯入
 *
 * @author 芋道原始碼
 */
public final class AjWordDocxImporter {

    // OOXML 的 XML 名稱空間：W 為 WordprocessingML 主體，R 為關係（圖片、超連結引用），WP、A 為 DrawingML（圖片），
    // W14 為 Word 2010 擴充套件（核取方塊內容控制元件），VML、OFFICE、WPS、DGM、CHART 只用來識別不保留的形狀、文字框、SmartArt、圖表（進清單）
    private static final String W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    private static final String R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String WP = "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing";
    private static final String A = "http://schemas.openxmlformats.org/drawingml/2006/main";
    private static final String W14 = "http://schemas.microsoft.com/office/word/2010/wordml";
    private static final String VML = "urn:schemas-microsoft-com:vml";
    private static final String OFFICE = "urn:schemas-microsoft-com:office:office";
    private static final String WPS = "http://schemas.microsoft.com/office/word/2010/wordprocessingShape";
    private static final String DGM = "http://schemas.openxmlformats.org/drawingml/2006/diagram";
    private static final String CHART = "http://schemas.openxmlformats.org/drawingml/2006/chart";

    /**
     * Word 單元格預設左右內邊距 0.08 英寸（5.4 磅），上下 0
     */
    private static final double DEFAULT_CELL_MARGIN_X = 5.4;
    /**
     * 突出顯示顏色名 → RRGGBB
     */
    private static final Map<String, String> HIGHLIGHT_COLORS = new HashMap<>();

    static {
        String[] pairs = {"yellow", "FFFF00", "green", "00FF00", "cyan", "00FFFF", "magenta", "FF00FF", "blue", "0000FF",
                "red", "FF0000", "darkBlue", "000080", "darkCyan", "008080", "darkGreen", "008000", "darkMagenta", "800080",
                "darkRed", "800000", "darkYellow", "808000", "darkGray", "808080", "lightGray", "C0C0C0", "black", "000000",
                "white", "FFFFFF"};
        for (int i = 0; i < pairs.length; i += 2) {
            HIGHLIGHT_COLORS.put(pairs[i], pairs[i + 1]);
        }
    }

    /**
     * 不保留、降級的元素
     */
    @Data
    @AllArgsConstructor
    public static final class Warning {

        /**
         * 型別，同 yudao-univer 的 IDocImportWarning.code
         */
        private String code;
        /**
         * 說明
         */
        private String message;
        /**
         * 個數
         */
        private Integer count;

    }

    /**
     * 解析結果
     */
    @Data
    @AllArgsConstructor
    public static final class Result {

        /**
         * 文件快照
         */
        private JSONObject snapshot;
        /**
         * 不保留、降級的元素；全部保留時為空
         */
        private List<Warning> warnings;

    }

    private final XWPFDocument document;
    private final String unitId = AjWordDocBody.newId("doc-");
    private final JSONObject tableSource = new JSONObject();
    private final JSONObject drawings = new JSONObject();
    /**
     * 樣式編號 → w:style
     */
    private final Map<String, Element> styles = new HashMap<>();
    private String defaultParagraphStyleId;
    private Element defaultRPr;
    private Element defaultPPr;
    /**
     * 文字樣式（ts 的 JSON）→ 共用的樣式段，相同樣式合成一個 textRun
     */
    private final Map<String, JSONObject> runs = new HashMap<>();
    /**
     * 已提示過簡化的列表（numId）
     */
    private final Set<String> simplifiedLists = new HashSet<>();
    /**
     * 各類清單的個數
     */
    private final Map<String, Integer> counts = new LinkedHashMap<>();

    /**
     * 目前所在表格的樣式（巢狀時取最內層）
     */
    private final Deque<String> tableStyles = new ArrayDeque<>();
    /**
     * 域：巢狀深度，以及是否在域程式碼（begin 到 separate 之間，不顯示）裡
     */
    private int fieldDepth;
    private final Deque<Boolean> fieldCode = new ArrayDeque<>();

    private AjWordDocxImporter(XWPFDocument document) {
        this.document = document;
    }

    /**
     * 解析 docx
     *
     * @param content docx 檔案內容
     * @param title   文件標題，可為 null
     * @throws cn.iocoder.yudao.framework.common.exception.ServiceException 不是 docx 檔案（如 .doc、加密檔案、其他格式）
     */
    public static Result read(byte[] content, String title) throws IOException {
        // 1. 格式：只認 OOXML 壓縮包；.doc 與加密的 docx 都是 OLE2
        FileMagic magic = FileMagic.valueOf(content);
        if (magic == FileMagic.OLE2) {
            throw exception(AJ_WORD_IMPORT_FAILED, "不支援 .doc 或加密的 Word 檔案，請在 Word 中另存為未加密的 .docx 後匯入");
        }
        if (magic != FileMagic.OOXML) {
            throw exception(AJ_WORD_IMPORT_FAILED, "檔案不是 .docx 格式");
        }
        // 2. 解析：POI 自帶壓縮包大小、壓縮比的防護
        try (InputStream in = new ByteArrayInputStream(content); XWPFDocument document = new XWPFDocument(in)) {
            AjWordDocxImporter importer = new AjWordDocxImporter(document);
            JSONObject snapshot = importer.readDocument();
            if (StrUtil.isNotBlank(title)) {
                snapshot.put("title", title);
            }
            return new Result(snapshot, importer.buildWarnings());
        }
    }

    /**
     * 按「樣式 → 正文 → 頁面、頁首頁尾 → 不保留的元素」的順序組裝文件快照
     */
    private JSONObject readDocument() {
        readStyles();
        // 1. 正文
        Element bodyElement = (Element) document.getDocument().getBody().getDomNode();
        AjWordDocBody body = AjWordDocBody.create();
        readBlocks(body, bodyElement, document, 0);
        finishStory(body);
        resetField();
        JSONObject snapshot = new JSONObject();
        snapshot.put("id", unitId);
        snapshot.put("body", body.toJSON());
        // 2. 頁面、頁首頁尾：Univer 只有一節，取第一節（多節時進清單）
        Element sectPr = firstSectPr(bodyElement);
        JSONObject documentStyle = readDocumentStyle(sectPr);
        readHeadersFooters(snapshot, documentStyle, sectPr);
        snapshot.put("documentStyle", documentStyle);
        if (!tableSource.isEmpty()) {
            snapshot.put("tableSource", tableSource);
        }
        if (!drawings.isEmpty()) {
            snapshot.put("drawings", drawings);
            snapshot.put("drawingsOrder", new JSONArray(new ArrayList<>(drawings.keySet())));
        }
        // 3. 不保留的元素：按元素統計正文和頁首頁尾
        scanUnsupported(bodyElement);
        return snapshot;
    }

    // ========== 塊：段落、表格、內容控制元件 ==========

    /**
     * 讀取容器（w:body、w:hdr、w:ftr、w:tc、w:sdtContent）裡的段落、表格
     *
     * @param tableDepth 所在表格的層數：大於 1 時表格展開成段落
     */
    private void readBlocks(AjWordDocBody body, Element container, POIXMLDocumentPart part, int tableDepth) {
        for (Element element : children(container)) {
            if (!W.equals(element.getNamespaceURI())) {
                continue;
            }
            switch (element.getLocalName()) {
                case "p":
                    readParagraph(body, element, part);
                    break;
                case "tbl":
                    if (tableDepth > 0) { // 巢狀表格：內容展開到外層單元格
                        count("NESTED_TABLE_FLATTENED", 1);
                        flattenTable(body, element, part, tableDepth);
                    } else {
                        readTable(body, element, part);
                    }
                    break;
                case "sdt": // 塊級內容控制元件：Univer 只有行內控制元件，只取內容，進清單
                case "customXml":
                case "ins":
                    if ("sdt".equals(element.getLocalName())) {
                        count("BLOCK_SDT_FLATTENED", 1);
                    }
                    Element content = "sdt".equals(element.getLocalName()) ? child(element, W, "sdtContent") : element;
                    if (content != null) {
                        readBlocks(body, content, part, tableDepth);
                    }
                    break;
                case "altChunk":
                    count("UNSUPPORTED_EMBED", 1);
                    break;
                default:
                    break;
            }
        }
    }

    /**
     * 巢狀表格展開：按行、列順序把每個單元格的內容依次讀成外層單元格里的段落
     */
    private void flattenTable(AjWordDocBody body, Element table, POIXMLDocumentPart part, int tableDepth) {
        for (Element row : unwrap(table, "tr")) {
            for (Element cell : cells(row)) {
                readBlocks(body, cell, part, tableDepth + 1);
            }
        }
    }

    /**
     * 正文、頁首頁尾結尾：最後不是段落（如表格）時補一個空段落，再加分節符
     */
    private static void finishStory(AjWordDocBody body) {
        if (body.length() == 0 || body.chars.get(body.length() - 1).c != PARAGRAPH) {
            body.appendChar(PARAGRAPH, null).paragraph = newParagraph(null, null);
        }
        body.appendChar(SECTION_BREAK, null).sectionBreak = new JSONObject().fluentPut("sectionId", AjWordDocBody.newId("s_"));
    }

    // ========== 段落 ==========

    private void readParagraph(AjWordDocBody body, Element p, POIXMLDocumentPart part) {
        Element pPr = child(p, W, "pPr");
        String styleId = pPr != null ? attr(child(pPr, W, "pStyle"), "val") : null;
        styleId = styleId != null ? styleId : defaultParagraphStyleId;
        // 1. 段落格式、列表
        JSONObject paragraphStyle = readParagraphStyle(styleId, pPr);
        JSONObject bullet = readBullet(styleId, pPr);
        ParagraphContext context = new ParagraphContext(body, part, styleId, paragraphStyle, bullet);
        // 2. 內容
        readInline(context, p);
        // 3. 段落結束符：樣式取段落標記的格式，空段落也保留字號
        Element markRPr = pPr != null ? child(pPr, W, "rPr") : null;
        JSONObject markRun = run(resolveRunStyle(styleId, null, markRPr));
        body.appendChar(PARAGRAPH, markRun).paragraph = newParagraph(fragmentStyle(paragraphStyle, context.splitCount > 0, true),
                context.splitCount == 0 ? bullet : null);
    }

    /**
     * 讀取段落裡的內容時的狀態
     */
    private static final class ParagraphContext {

        final AjWordDocBody body;
        final POIXMLDocumentPart part;
        final String styleId;
        final JSONObject paragraphStyle;
        /**
         * 列表：只掛在拆出的第一段上
         */
        final JSONObject bullet;
        /**
         * 軟換行拆出的段落數
         */
        int splitCount;

        ParagraphContext(AjWordDocBody body, POIXMLDocumentPart part, String styleId, JSONObject paragraphStyle,
                         JSONObject bullet) {
            this.body = body;
            this.part = part;
            this.styleId = styleId;
            this.paragraphStyle = paragraphStyle;
            this.bullet = bullet;
        }

    }

    /**
     * 讀取段落、超連結、內容控制元件等裡面的 run，按出現順序
     */
    private void readInline(ParagraphContext context, Element parent) {
        for (Element element : children(parent)) {
            if (!W.equals(element.getNamespaceURI())) {
                continue;
            }
            switch (element.getLocalName()) {
                case "r":
                    readRun(context, element);
                    break;
                case "hyperlink":
                    readHyperlink(context, element);
                    break;
                case "sdt":
                    readInlineSdt(context, element);
                    break;
                case "fldSimple": // 簡單域：保留顯示的文字
                    count("UNSUPPORTED_FIELD", 1);
                    readInline(context, element);
                    break;
                case "ins": // 修訂的插入：按插入後的文字
                case "smartTag":
                case "customXml":
                case "dir":
                case "bdo":
                    readInline(context, element);
                    break;
                default: // pPr、del、書籤、批註範圍等
                    break;
            }
        }
    }

    private void readHyperlink(ParagraphContext context, Element hyperlink) {
        int start = context.body.length();
        readInline(context, hyperlink);
        int end = context.body.length() - 1;
        String url = null;
        String relationId = hyperlink.getAttributeNS(R, "id");
        if (StrUtil.isNotEmpty(relationId)) {
            PackageRelationship relationship = context.part.getPackagePart().getRelationship(relationId);
            url = relationship != null && relationship.getTargetURI() != null ? relationship.getTargetURI().toString() : null;
        }
        if (url == null && StrUtil.isNotEmpty(attr(hyperlink, "anchor"))) {
            url = "#" + attr(hyperlink, "anchor");
        }
        if (url != null && !AjWordDocBody.isSafeLink(url.trim())) { // javascript:、file: 等：按普通文字匯入
            count("UNSUPPORTED_HYPERLINK", 1);
            url = null;
        }
        if (url != null && end >= start) {
            context.body.markRange(start, end, new JSONObject().fluentPut("rangeId", AjWordDocBody.newId("link_"))
                    .fluentPut("rangeType", 0).fluentPut("startIndex", start).fluentPut("endIndex", end)
                    .fluentPut("properties", new JSONObject().fluentPut("url", url.trim())));
        }
    }

    /**
     * 行內內容控制元件：轉成 yudao 內容控制元件區間（customRanges 的 rangeType 2），屬性同 yudao-univer 的 buildSdtPropertiesFromSpec
     */
    private void readInlineSdt(ParagraphContext context, Element sdt) {
        Element content = child(sdt, W, "sdtContent");
        Element sdtPr = child(sdt, W, "sdtPr");
        int start = context.body.length();
        readInline(context, content);
        int end = context.body.length() - 1;
        boolean empty = end < start;
        if (empty) { // 沒有內容（Univer 的區間至少一個字）：寫佔位提示，同 yudao-univer 的 formatSdtDisplayText
            context.body.appendText(emptySdtPlaceholder(sdtPr), run(resolveRunStyle(context.styleId, null, null)));
            end = context.body.length() - 1;
        }
        StringBuilder text = new StringBuilder();
        for (int i = start; i <= end; i++) {
            char c = context.body.chars.get(i).c;
            if (c >= ' ') {
                text.append(c);
            }
        }
        String alias = attr(child(sdtPr, W, "alias"), "val");
        String tag = attr(child(sdtPr, W, "tag"), "val");
        String lock = attr(child(sdtPr, W, "lock"), "val");
        Element dataBinding = child(sdtPr, W, "dataBinding");
        String bindingPath = StrUtil.trimToNull(attr(dataBinding, "xpath"));
        Element checkbox = child(sdtPr, W14, "checkbox");
        Element date = child(sdtPr, W, "date");
        Element dropDown = child(sdtPr, W, "dropDownList") != null ? child(sdtPr, W, "dropDownList") : child(sdtPr, W, "comboBox");
        String kind = checkbox != null || text.toString().startsWith("☑") || text.toString().startsWith("☐") ? "checkbox"
                : dropDown != null ? (child(sdtPr, W, "comboBox") != null ? "comboBox" : "dropDownList")
                : date != null ? "date" : "text";
        boolean showingPlaceholder = empty || child(sdtPr, W, "showingPlcHdr") != null && onOff(child(sdtPr, W, "showingPlcHdr"));
        alias = StrUtil.blankToDefault(alias, StrUtil.blankToDefault(tag, "控制元件"));
        JSONObject properties = new JSONObject();
        properties.put("kind", kind);
        properties.put("yudaoKind", kind);
        properties.put("placement", "inline");
        properties.put("alias", alias);
        properties.put("tag", StrUtil.blankToDefault(tag, "sdt_field"));
        properties.put("lock", StrUtil.blankToDefault(lock, "sdtLocked"));
        properties.put("showingPlaceholder", showingPlaceholder);
        properties.put("placeholder", "【請輸入" + alias + "】");
        properties.put("required", false);
        if (bindingPath != null) {
            properties.put("bindingPath", bindingPath);
            properties.put("dataBinding", new JSONObject().fluentPut("storeItemID", attr(dataBinding, "storeItemID"))
                    .fluentPut("xpath", bindingPath));
        }
        if ("checkbox".equals(kind)) {
            Element checked = child(checkbox, W14, "checked");
            boolean on = checked != null ? !"0".equals(checked.getAttributeNS(W14, "val")) : text.toString().startsWith("☑");
            properties.put("checkbox", new JSONObject().fluentPut("checked", on));
            properties.put("sdtValue", on);
        } else {
            properties.put("sdtValue", showingPlaceholder ? "" : text.toString());
        }
        if (date != null) {
            String fullDate = StrUtil.trimToNull(attr(date, "fullDate")); // Word 寫成 2024-05-01T00:00:00Z，Univer 取年-月-日
            properties.put("date", new JSONObject().fluentPut("fullDate", fullDate != null && fullDate.length() > 10 ? fullDate.substring(0, 10) : fullDate)
                    .fluentPut("format", StrUtil.blankToDefault(attr(child(date, W, "dateFormat"), "val"), "YYYY-MM-DD")));
        }
        if (dropDown != null) {
            JSONArray items = new JSONArray();
            for (Element item : children(dropDown, W, "listItem")) {
                String value = StrUtil.nullToEmpty(attr(item, "value"));
                items.add(new JSONObject().fluentPut("displayText", StrUtil.blankToDefault(attr(item, "displayText"), value))
                        .fluentPut("value", value));
            }
            properties.put("listItems", items);
        }
        context.body.markRange(start, end, new JSONObject().fluentPut("rangeId", AjWordDocBody.newId("sdt_"))
                .fluentPut("rangeType", AjWordSnapshotFiller.RANGE_TYPE_SDT).fluentPut("startIndex", start)
                .fluentPut("endIndex", end).fluentPut("wholeEntity", "checkbox".equals(kind)).fluentPut("properties", properties));
    }

    /**
     * 空內容控制元件的佔位提示，同 yudao-univer 的 formatSdtDisplayText：下拉「▾ 請選擇」、日期「📅 請選擇」、其餘「【請輸入】」加別名
     */
    private static String emptySdtPlaceholder(Element sdtPr) {
        String alias = StrUtil.blankToDefault(attr(child(sdtPr, W, "alias"), "val"),
                StrUtil.blankToDefault(attr(child(sdtPr, W, "tag"), "val"), "控制元件"));
        if (child(sdtPr, W, "dropDownList") != null || child(sdtPr, W, "comboBox") != null) {
            return "▾ 請選擇" + alias;
        }
        if (child(sdtPr, W, "date") != null) {
            return "\uD83D\uDCC5 請選擇" + alias;
        }
        return "【請輸入" + alias + "】";
    }

    private void readRun(ParagraphContext context, Element r) {
        Element rPr = child(r, W, "rPr");
        String runStyleId = rPr != null ? attr(child(rPr, W, "rStyle"), "val") : null;
        JSONObject ts = resolveRunStyle(context.styleId, runStyleId, rPr);
        boolean hidden = ts.remove("_vanish") != null;
        JSONObject run = run(ts);
        AjWordDocBody body = context.body;
        for (Element element : children(r)) {
            String name = element.getLocalName();
            // 1. 域：begin 到 separate 之間是域程式碼，不顯示
            if ("fldChar".equals(name) && W.equals(element.getNamespaceURI())) {
                String type = attr(element, "fldCharType");
                if ("begin".equals(type)) {
                    fieldDepth++;
                    fieldCode.push(true);
                    count("UNSUPPORTED_FIELD", 1);
                } else if ("separate".equals(type) && !fieldCode.isEmpty()) {
                    fieldCode.pop();
                    fieldCode.push(false);
                } else if ("end".equals(type) && fieldDepth > 0) {
                    fieldDepth--;
                    fieldCode.poll();
                }
                continue;
            }
            if (hidden || (!fieldCode.isEmpty() && fieldCode.peek()) || !W.equals(element.getNamespaceURI()) && !"AlternateContent".equals(name)) {
                continue;
            }
            // 2. 文字、製表符、換行、圖片
            switch (name) {
                case "t":
                    body.appendText(text(element).replaceAll("[\\x00-\\x08\\x0B-\\x1F]", ""), run);
                    break;
                case "tab":
                case "ptab":
                    body.appendChar(TAB, run);
                    break;
                case "noBreakHyphen":
                    body.appendText("-", run);
                    break;
                case "br":
                    String type = attr(element, "type");
                    if ("page".equals(type)) {
                        body.appendChar(PAGE_BREAK, run);
                    } else if ("column".equals(type)) { // Univer 沒有分欄：不匯入，進清單
                        count("UNSUPPORTED_COLUMNS", 1);
                    } else {
                        splitParagraph(context, run);
                    }
                    break;
                case "cr":
                    splitParagraph(context, run);
                    break;
                case "drawing":
                    readDrawing(context, element, run);
                    break;
                case "AlternateContent": // mc:AlternateContent：取 Choice 裡的 w:drawing
                    for (Element drawing : descendants(element, W, "drawing")) {
                        readDrawing(context, drawing, run);
                        break;
                    }
                    break;
                default: // pPr、instrText、delText、sym、footnoteReference、pict 等
                    break;
            }
        }
    }

    /**
     * 軟換行：Univer 正文沒有行內換行，拆成同格式的新段落（列表只留在第一段）
     */
    private void splitParagraph(ParagraphContext context, JSONObject run) {
        context.body.appendChar(PARAGRAPH, run).paragraph = newParagraph(fragmentStyle(context.paragraphStyle,
                context.splitCount > 0, false), context.splitCount == 0 ? context.bullet : null);
        context.splitCount++;
    }

    /**
     * 軟換行拆出的段落的格式，按 Word 裡同一段的各行：首行縮排、段前距、段前分頁只在第一行，段後距只在最後一行
     *
     * @param continued 是否為換行後的行（不是第一行）
     * @param last      是否為最後一行
     */
    private static JSONObject fragmentStyle(JSONObject paragraphStyle, boolean continued, boolean last) {
        if (paragraphStyle == null || (!continued && last)) {
            return paragraphStyle;
        }
        JSONObject style = new JSONObject(paragraphStyle);
        if (continued) {
            style.remove("indentFirstLine");
            style.remove("spaceAbove");
            style.remove("pageBreakBefore");
        }
        if (!last) {
            style.remove("spaceBelow");
        }
        return style;
    }

    private static JSONObject newParagraph(JSONObject paragraphStyle, JSONObject bullet) {
        JSONObject paragraph = new JSONObject();
        paragraph.put("paragraphId", AjWordDocBody.newId("p_"));
        if (paragraphStyle != null && !paragraphStyle.isEmpty()) {
            paragraph.put("paragraphStyle", new JSONObject(paragraphStyle));
        }
        if (bullet != null) {
            paragraph.put("bullet", bullet);
        }
        return paragraph;
    }

    // ========== 圖片 ==========

    private void readDrawing(ParagraphContext context, Element drawing, JSONObject run) {
        Element frame = child(drawing, WP, "inline");
        boolean floating = frame == null;
        frame = frame != null ? frame : child(drawing, WP, "anchor");
        if (frame == null) {
            return;
        }
        // 1. 圖片：a:blip 的 r:embed；沒有時是形狀、文字框、圖表等，由清單統計
        List<Element> blips = descendants(frame, A, "blip");
        if (blips.isEmpty()) {
            return;
        }
        String embedId = blips.get(0).getAttributeNS(R, "embed");
        POIXMLDocumentPart related = StrUtil.isNotEmpty(embedId) ? context.part.getRelationById(embedId) : null;
        if (!(related instanceof XWPFPictureData)) { // 外部連結的圖片
            count("UNSUPPORTED_IMAGE", 1);
            return;
        }
        XWPFPictureData picture = (XWPFPictureData) related;
        String mime = mimeType(picture.suggestFileExtension());
        if (mime == null) {
            count("UNSUPPORTED_IMAGE", 1);
            return;
        }
        if (floating) {
            count("FLOATING_IMAGE_INLINE", 1);
        }
        // 2. 大小：wp:extent，單位 EMU
        Element extent = child(frame, WP, "extent");
        double width = round(parseDouble(attr(extent, "cx", null), 140 * 12700) / 12700);
        double height = round(parseDouble(attr(extent, "cy", null), 90 * 12700) / 12700);
        Element docPr = child(frame, WP, "docPr");
        // 3. 圖片物件，同 Univer 插入的嵌入圖片
        String drawingId = AjWordDocBody.newId("img_");
        JSONObject size = new JSONObject().fluentPut("width", width).fluentPut("height", height);
        JSONObject item = new JSONObject();
        item.put("unitId", unitId);
        item.put("subUnitId", unitId);
        item.put("drawingId", drawingId);
        item.put("drawingType", 0);
        item.put("imageSourceType", "BASE64");
        item.put("source", "data:" + mime + ";base64," + Base64.encode(picture.getData()));
        item.put("title", docPr != null ? StrUtil.nullToEmpty(docPr.getAttribute("title")) : "");
        item.put("description", docPr != null ? StrUtil.nullToEmpty(docPr.getAttribute("descr")) : "");
        item.put("transform", new JSONObject().fluentPut("left", 0).fluentPut("top", 0).fluentPut("width", width)
                .fluentPut("height", height).fluentPut("angle", 0));
        item.put("docTransform", new JSONObject().fluentPut("size", size)
                .fluentPut("positionH", new JSONObject().fluentPut("relativeFrom", 1).fluentPut("posOffset", 0))
                .fluentPut("positionV", new JSONObject().fluentPut("relativeFrom", 1).fluentPut("posOffset", 0))
                .fluentPut("angle", 0));
        item.put("layoutType", 0);
        item.put("behindDoc", 0);
        item.put("wrapText", 0);
        item.put("distT", 0);
        item.put("distB", 0);
        item.put("distL", 0);
        item.put("distR", 0);
        drawings.put(drawingId, item);
        context.body.appendChar(CUSTOM_BLOCK, run).customBlock = new JSONObject()
                .fluentPut("blockType", 0).fluentPut("blockId", drawingId);
    }

    private static String mimeType(String extension) {
        switch (StrUtil.nullToEmpty(extension).toLowerCase(Locale.ROOT)) {
            case "png":
                return ContentTypeEnum.PNG.getType();
            case "jpg":
            case "jpeg":
                return ContentTypeEnum.JPEG.getType();
            case "gif":
                return ContentTypeEnum.GIF.getType();
            case "bmp":
                return ContentTypeEnum.BMP.getType();
            default:
                return null;
        }
    }

    // ========== 表格 ==========

    /**
     * 單元格在網格里的位置
     */
    private static final class GridCell {

        Element tc;
        int column;
        int span = 1;
        /**
         * vMerge：restart 起始、continue 續格、null 不合並
         */
        String vMerge;
        int rowSpan = 1;

    }

    private void readTable(AjWordDocBody body, Element tbl, POIXMLDocumentPart part) {
        Element tblPr = child(tbl, W, "tblPr");
        String tableStyleId = tblPr != null ? attr(child(tblPr, W, "tblStyle"), "val") : null;
        // 1. 網格：列寬取 w:gridCol；每行的單元格按 gridBefore、gridSpan 落到列上
        List<Double> columns = new ArrayList<>();
        for (Element gridCol : children(child(tbl, W, "tblGrid"), W, "gridCol")) {
            columns.add(round(twipsToPoints(attr(gridCol, "w")) != null ? twipsToPoints(attr(gridCol, "w")) : 0));
        }
        List<Element> rows = unwrap(tbl, "tr");
        List<List<GridCell>> grid = new ArrayList<>();
        int columnCount = columns.size();
        for (Element tr : rows) {
            Element trPr = child(tr, W, "trPr");
            int column = trPr != null ? (int) parseDouble(attr(child(trPr, W, "gridBefore"), "val"), 0) : 0;
            List<GridCell> cells = new ArrayList<>();
            for (Element tc : cells(tr)) {
                Element tcPr = child(tc, W, "tcPr");
                GridCell cell = new GridCell();
                cell.tc = tc;
                cell.column = column;
                cell.span = Math.max(1, tcPr != null ? (int) parseDouble(attr(child(tcPr, W, "gridSpan"), "val"), 1) : 1);
                Element vMerge = tcPr != null ? child(tcPr, W, "vMerge") : null;
                cell.vMerge = vMerge == null ? null : "restart".equals(attr(vMerge, "val")) ? "restart" : "continue";
                cells.add(cell);
                column += cell.span;
            }
            columnCount = Math.max(columnCount, column);
            grid.add(cells);
        }
        columnCount = Math.max(1, columnCount);
        while (columns.size() < columnCount) {
            columns.add(round(460.0 / columnCount));
        }
        // 2. 跨行：起始格往下數同一列的續格
        for (int r = 0; r < grid.size(); r++) {
            for (GridCell cell : grid.get(r)) {
                if (!"restart".equals(cell.vMerge)) {
                    continue;
                }
                int k = r + 1;
                while (k < grid.size() && "continue".equals(vMergeAt(grid.get(k), cell.column))) {
                    k++;
                }
                cell.rowSpan = k - r;
            }
        }
        // 3. 寫入：每個網格位置都有單元格，被跨列覆蓋的 columnSpan 為 0，跨行續格 rowSpan 為 0
        String tableId = AjWordDocBody.newId("tbl_");
        body.appendChar(TABLE_START, null).tableId = tableId;
        tableStyles.push(StrUtil.nullToEmpty(tableStyleId));
        JSONObject tableBorders = readTableBorders(tableStyleId, tblPr);
        JSONObject cellMargin = readCellMargin(tableStyleId, tblPr);
        JSONArray tableRows = new JSONArray();
        for (int r = 0; r < rows.size(); r++) {
            body.appendChar(TABLE_ROW_START, null);
            JSONArray tableCells = new JSONArray();
            GridCell[] byColumn = new GridCell[columnCount];
            for (GridCell cell : grid.get(r)) {
                if (cell.column < columnCount) {
                    byColumn[cell.column] = cell;
                }
            }
            for (int c = 0; c < columnCount; c++) {
                GridCell cell = byColumn[c];
                if (cell == null) { // gridBefore、gridAfter、行尾缺的格：補空單元格
                    tableCells.add(appendCell(body, null, null, 1, 1, cellMargin, columns.get(c)));
                    continue;
                }
                int span = Math.min(cell.span, columnCount - c);
                boolean covered = "continue".equals(cell.vMerge) && r > 0;
                double width = 0;
                for (int k = c; k < c + span; k++) {
                    width += columns.get(k);
                }
                JSONObject tableCell = appendCell(body, covered ? null : cell.tc, part, span, covered ? 0 : cell.rowSpan,
                        cellMargin, width);
                tableCell.putAll(readCellStyle(cell.tc));
                tableCells.add(tableCell);
                for (int k = 1; k < span; k++) {
                    tableCells.add(appendCell(body, null, null, 0, covered ? 0 : 1, cellMargin, columns.get(c + k)));
                }
                c += span - 1;
            }
            body.appendChar(TABLE_ROW_END, null);
            tableRows.add(readRow(rows.get(r), r, tableCells));
        }
        body.appendChar(TABLE_END, null);
        tableStyles.pop();
        // 4. 表格屬性，同 yudao-univer 的 buildStructuredDocData
        JSONArray tableColumns = new JSONArray();
        double totalWidth = 0;
        for (Double width : columns) {
            tableColumns.add(new JSONObject().fluentPut("size", new JSONObject().fluentPut("type", 1)
                    .fluentPut("width", new JSONObject().fluentPut("v", width).fluentPut("u", 0))));
            totalWidth += width;
        }
        String jc = tblPr != null ? attr(child(tblPr, W, "jc"), "val") : null;
        JSONObject table = new JSONObject();
        table.put("tableId", tableId);
        table.put("tableRows", tableRows);
        table.put("tableColumns", tableColumns);
        table.put("align", "center".equals(jc) ? 1 : "right".equals(jc) || "end".equals(jc) ? 2 : 0);
        table.put("indent", new JSONObject().fluentPut("v", 0).fluentPut("u", 0));
        table.put("textWrap", 0);
        table.put("position", new JSONObject().fluentPut("positionH", new JSONObject().fluentPut("relativeFrom", 0).fluentPut("posOffset", 0))
                .fluentPut("positionV", new JSONObject().fluentPut("relativeFrom", 0).fluentPut("posOffset", 0)));
        table.put("dist", new JSONObject().fluentPut("distT", 0).fluentPut("distB", 0).fluentPut("distL", 0).fluentPut("distR", 0));
        table.put("size", new JSONObject().fluentPut("type", 1).fluentPut("width", new JSONObject().fluentPut("v", round(totalWidth)).fluentPut("u", 0)));
        table.put("layout", 1);
        if (tableBorders != null) {
            table.put("borderDefaults", tableBorders);
        }
        tableSource.put(tableId, table);
    }

    /**
     * 寫一個單元格：開始符、內容段落（至少一個）、分節符、結束符
     *
     * @param tc 為 null 時寫空單元格（被合併覆蓋、補齊的格）
     */
    private JSONObject appendCell(AjWordDocBody body, Element tc, POIXMLDocumentPart part, int columnSpan, int rowSpan,
                                  JSONObject cellMargin, double width) {
        body.appendChar(TABLE_CELL_START, null);
        int contentStart = body.length();
        if (tc != null) {
            readBlocks(body, tc, part, 1);
        }
        if (body.length() == contentStart || body.chars.get(body.length() - 1).c != PARAGRAPH) {
            body.appendChar(PARAGRAPH, null).paragraph = newParagraph(null, null);
        }
        body.appendChar(SECTION_BREAK, null).sectionBreak = new JSONObject().fluentPut("sectionId", AjWordDocBody.newId("s_tc_"));
        body.appendChar(TABLE_CELL_END, null);
        JSONObject cell = new JSONObject();
        cell.put("rowSpan", rowSpan);
        cell.put("columnSpan", columnSpan);
        cell.put("margin", new JSONObject(cellMargin));
        cell.put("size", new JSONObject().fluentPut("type", 1).fluentPut("width", new JSONObject().fluentPut("v", round(width)).fluentPut("u", 0)));
        return cell;
    }

    private JSONObject readRow(Element tr, int rowIndex, JSONArray tableCells) {
        Element trPr = child(tr, W, "trPr");
        JSONObject row = new JSONObject();
        row.put("tableCells", tableCells);
        Element height = trPr != null ? child(trPr, W, "trHeight") : null;
        Double heightPoints = height != null ? twipsToPoints(attr(height, "val")) : null;
        String rule = height != null ? attr(height, "hRule") : null;
        row.put("trHeight", new JSONObject().fluentPut("val", new JSONObject().fluentPut("v", heightPoints != null ? round(heightPoints) : 0).fluentPut("u", 0))
                .fluentPut("hRule", heightPoints == null ? 0 : "exact".equals(rule) ? 2 : 1));
        boolean header = trPr != null && child(trPr, W, "tblHeader") != null && onOff(child(trPr, W, "tblHeader"));
        row.put("isFirstRow", rowIndex == 0 ? 1 : 0);
        row.put("repeatHeaderRow", header ? 1 : 0);
        if (trPr != null && child(trPr, W, "cantSplit") != null && onOff(child(trPr, W, "cantSplit"))) {
            row.put("cantSplit", 1);
        }
        return row;
    }

    private static JSONObject readCellStyle(Element tc) {
        JSONObject style = new JSONObject();
        Element tcPr = child(tc, W, "tcPr");
        if (tcPr == null) {
            return style;
        }
        String fill = attr(child(tcPr, W, "shd"), "fill");
        if (isHexColor(fill)) {
            style.put("backgroundColor", new JSONObject().fluentPut("rgb", "#" + fill.toUpperCase(Locale.ROOT)));
        }
        String vAlign = attr(child(tcPr, W, "vAlign"), "val");
        if (vAlign != null) {
            style.put("vAlign", "center".equals(vAlign) ? 3 : "bottom".equals(vAlign) ? 4 : 2);
        }
        Element borders = child(tcPr, W, "tcBorders");
        if (borders != null) {
            putBorder(style, "borderTop", child(borders, W, "top"));
            putBorder(style, "borderBottom", child(borders, W, "bottom"));
            putBorder(style, "borderLeft", firstNonNull(child(borders, W, "left"), child(borders, W, "start")));
            putBorder(style, "borderRight", firstNonNull(child(borders, W, "right"), child(borders, W, "end")));
        }
        Element margin = child(tcPr, W, "tcMar");
        if (margin != null) {
            style.put("margin", readMargin(margin, null));
        }
        return style;
    }

    /**
     * 表格預設邊框：表格直接設定優先，沒有時取表格樣式鏈
     */
    private JSONObject readTableBorders(String tableStyleId, Element tblPr) {
        Element borders = tblPr != null ? child(tblPr, W, "tblBorders") : null;
        for (Element style : styleChain(tableStyleId)) {
            if (borders == null) {
                borders = child(child(style, W, "tblPr"), W, "tblBorders");
            }
        }
        if (borders == null) {
            return null;
        }
        JSONObject defaults = new JSONObject();
        putBorder(defaults, "top", child(borders, W, "top"));
        putBorder(defaults, "left", firstNonNull(child(borders, W, "left"), child(borders, W, "start")));
        putBorder(defaults, "bottom", child(borders, W, "bottom"));
        putBorder(defaults, "right", firstNonNull(child(borders, W, "right"), child(borders, W, "end")));
        putBorder(defaults, "insideHorizontal", child(borders, W, "insideH"));
        putBorder(defaults, "insideVertical", child(borders, W, "insideV"));
        return defaults;
    }

    private JSONObject readCellMargin(String tableStyleId, Element tblPr) {
        JSONObject fallback = new JSONObject().fluentPut("start", unit(DEFAULT_CELL_MARGIN_X)).fluentPut("end", unit(DEFAULT_CELL_MARGIN_X))
                .fluentPut("top", unit(0)).fluentPut("bottom", unit(0));
        for (Element style : styleChain(tableStyleId)) {
            Element margin = child(child(style, W, "tblPr"), W, "tblCellMar");
            if (margin != null) {
                fallback = readMargin(margin, fallback);
            }
        }
        Element margin = tblPr != null ? child(tblPr, W, "tblCellMar") : null;
        return margin != null ? readMargin(margin, fallback) : fallback;
    }

    private static JSONObject readMargin(Element margin, JSONObject fallback) {
        JSONObject result = fallback != null ? new JSONObject(fallback) : new JSONObject();
        putMargin(result, "top", child(margin, W, "top"));
        putMargin(result, "bottom", child(margin, W, "bottom"));
        putMargin(result, "start", firstNonNull(child(margin, W, "left"), child(margin, W, "start")));
        putMargin(result, "end", firstNonNull(child(margin, W, "right"), child(margin, W, "end")));
        return result;
    }

    private static void putMargin(JSONObject margin, String key, Element element) {
        Double points = element != null && !"pct".equals(attr(element, "type")) ? twipsToPoints(attr(element, "w")) : null;
        if (points != null) {
            margin.put(key, unit(round(points)));
        }
    }

    /**
     * 邊框：w:sz 為八分之一磅；none、nil 寫成寬度 0
     */
    private static void putBorder(JSONObject target, String key, Element border) {
        if (border == null) {
            return;
        }
        String val = StrUtil.nullToEmpty(attr(border, "val"));
        String color = attr(border, "color");
        JSONObject result = new JSONObject();
        result.put("color", new JSONObject().fluentPut("rgb", isHexColor(color) ? "#" + color.toUpperCase(Locale.ROOT) : "#000000"));
        if ("none".equals(val) || "nil".equals(val)) {
            result.put("width", unit(0));
        } else {
            result.put("width", unit(round(parseDouble(attr(border, "sz"), 4) / 8)));
            result.put("dashStyle", val.startsWith("dot") ? 2 : val.startsWith("dash") ? 3 : 1);
        }
        target.put(key, result);
    }

    private static String vMergeAt(List<GridCell> row, int column) {
        for (GridCell cell : row) {
            if (cell.column == column) {
                return cell.vMerge;
            }
        }
        return null;
    }

    /**
     * 行裡的單元格：可能包在 w:sdt、w:customXml 裡
     */
    private List<Element> cells(Element tr) {
        return unwrap(tr, "tc");
    }

    /**
     * 表格的行、行的單元格：可能包在 w:sdt（w:sdtContent）、w:customXml 裡，逐層展開；
     * 不取更深的後代，單元格里巢狀表格的行、格不會提升到外層表格；展開的 w:sdt 丟掉控制元件屬性，記入 BLOCK_SDT_FLATTENED
     */
    private List<Element> unwrap(Element parent, String localName) {
        List<Element> result = new ArrayList<>();
        for (Element element : children(parent)) {
            if (!W.equals(element.getNamespaceURI())) {
                continue;
            }
            if (localName.equals(element.getLocalName())) {
                result.add(element);
            } else if ("sdt".equals(element.getLocalName())) {
                count("BLOCK_SDT_FLATTENED", 1);
                result.addAll(unwrap(child(element, W, "sdtContent"), localName));
            } else if ("customXml".equals(element.getLocalName())) {
                result.addAll(unwrap(element, localName));
            }
        }
        return result;
    }

    // ========== 頁面、頁首頁尾 ==========

    private static JSONObject readDocumentStyle(Element sectPr) {
        JSONObject style = new JSONObject();
        Element pgSz = child(sectPr, W, "pgSz");
        Double width = pgSz != null ? twipsToPoints(attr(pgSz, "w")) : null;
        Double height = pgSz != null ? twipsToPoints(attr(pgSz, "h")) : null;
        style.put("pageSize", new JSONObject().fluentPut("width", width != null ? round(width) : 595.28)
                .fluentPut("height", height != null ? round(height) : 841.89));
        if (pgSz != null && "landscape".equals(attr(pgSz, "orient"))) {
            style.put("pageOrient", 1);
        }
        Element pgMar = child(sectPr, W, "pgMar");
        style.put("marginTop", marginPoints(pgMar, "top", 72));
        style.put("marginBottom", marginPoints(pgMar, "bottom", 72));
        style.put("marginLeft", marginPoints(pgMar, "left", 90));
        style.put("marginRight", marginPoints(pgMar, "right", 90));
        style.put("marginHeader", marginPoints(pgMar, "header", 36));
        style.put("marginFooter", marginPoints(pgMar, "footer", 36));
        return style;
    }

    private static double marginPoints(Element pgMar, String key, double defaultValue) {
        Double points = pgMar != null ? twipsToPoints(attr(pgMar, key)) : null;
        return points != null ? round(Math.abs(points)) : defaultValue;
    }

    /**
     * 第一節的 w:sectPr：第一個帶 w:sectPr 的正文段落（節在該段結束），沒有時為 w:body 下的（只有一節）
     */
    private static Element firstSectPr(Element bodyElement) {
        for (Element p : children(bodyElement, W, "p")) {
            Element sectPr = child(child(p, W, "pPr"), W, "sectPr");
            if (sectPr != null) {
                return sectPr;
            }
        }
        return child(bodyElement, W, "sectPr");
    }

    /**
     * 頁首頁尾：按該節 w:headerReference、w:footerReference 的關係編號取（POI 的 XWPFHeaderFooterPolicy 只認最後一節）
     */
    private void readHeadersFooters(JSONObject snapshot, JSONObject documentStyle, Element sectPr) {
        if (sectPr == null) {
            return;
        }
        JSONObject headers = new JSONObject();
        JSONObject footers = new JSONObject();
        putStory(headers, "headerId", documentStyle, "defaultHeaderId", headerFooter(sectPr, "headerReference", "default"));
        putStory(footers, "footerId", documentStyle, "defaultFooterId", headerFooter(sectPr, "footerReference", "default"));
        if (child(sectPr, W, "titlePg") != null && onOff(child(sectPr, W, "titlePg"))) {
            documentStyle.put("useFirstPageHeaderFooter", 1);
            putStory(headers, "headerId", documentStyle, "firstPageHeaderId", headerFooter(sectPr, "headerReference", "first"));
            putStory(footers, "footerId", documentStyle, "firstPageFooterId", headerFooter(sectPr, "footerReference", "first"));
        }
        // 奇偶頁不同在 settings.xml：可以沒有這個部件（yudao-univer 匯出的 docx 就沒有）
        if (document.getSettings() != null && document.getEvenAndOddHeadings()) {
            documentStyle.put("evenAndOddHeaders", 1);
            putStory(headers, "headerId", documentStyle, "evenPageHeaderId", headerFooter(sectPr, "headerReference", "even"));
            putStory(footers, "footerId", documentStyle, "evenPageFooterId", headerFooter(sectPr, "footerReference", "even"));
        }
        if (!headers.isEmpty()) {
            snapshot.put("headers", headers);
        }
        if (!footers.isEmpty()) {
            snapshot.put("footers", footers);
        }
    }

    /**
     * 節引用的頁首或頁尾；w:type 預設為 default
     */
    private XWPFHeaderFooter headerFooter(Element sectPr, String referenceName, String type) {
        for (Element reference : children(sectPr, W, referenceName)) {
            if (!type.equals(StrUtil.blankToDefault(attr(reference, "type"), "default"))) {
                continue;
            }
            POIXMLDocumentPart part = document.getRelationById(reference.getAttributeNS(R, "id"));
            return part instanceof XWPFHeaderFooter ? (XWPFHeaderFooter) part : null;
        }
        return null;
    }

    private void putStory(JSONObject stories, String idKey, JSONObject documentStyle, String styleKey, XWPFHeaderFooter story) {
        if (story == null) {
            return;
        }
        Element root = (Element) story._getHdrFtr().getDomNode();
        AjWordDocBody body = AjWordDocBody.create();
        resetField(); // 域不跨正文、頁首、頁尾：沒結束的域不影響下一處
        readBlocks(body, root, story, 0);
        finishStory(body);
        String id = AjWordDocBody.newId(idKey.startsWith("header") ? "header_" : "footer_");
        stories.put(id, new JSONObject().fluentPut(idKey, id).fluentPut("body", body.toJSON()));
        documentStyle.put(styleKey, id);
        scanUnsupported(root);
    }

    // ========== 樣式繼承 ==========

    private void readStyles() {
        XWPFStyles xwpfStyles = document.getStyles();
        if (xwpfStyles == null || xwpfStyles.getCtStyles() == null) {
            return;
        }
        Element root = (Element) xwpfStyles.getCtStyles().getDomNode();
        Element docDefaults = child(root, W, "docDefaults");
        defaultRPr = child(child(docDefaults, W, "rPrDefault"), W, "rPr");
        defaultPPr = child(child(docDefaults, W, "pPrDefault"), W, "pPr");
        for (Element style : children(root, W, "style")) {
            String id = attr(style, "styleId");
            if (id == null) {
                continue;
            }
            styles.put(id, style);
            if ("paragraph".equals(attr(style, "type")) && onOff(style, "default") && defaultParagraphStyleId == null) {
                defaultParagraphStyleId = id;
            }
        }
    }

    /**
     * 樣式鏈：從最底層的 basedOn 到目前樣式
     */
    private List<Element> styleChain(String styleId) {
        LinkedList<Element> chain = new LinkedList<>();
        Set<String> visited = new HashSet<>();
        String id = styleId;
        while (id != null && visited.add(id) && styles.containsKey(id)) {
            Element style = styles.get(id);
            chain.addFirst(style);
            id = attr(child(style, W, "basedOn"), "val");
        }
        return chain;
    }

    /**
     * 文字的實際樣式：文件預設 → 表格樣式 → 段落樣式鏈 → 字元樣式鏈 → 直接格式
     */
    private JSONObject resolveRunStyle(String paragraphStyleId, String runStyleId, Element rPr) {
        JSONObject ts = new JSONObject();
        applyRunProperties(ts, defaultRPr);
        if (!tableStyles.isEmpty()) {
            for (Element style : styleChain(tableStyles.peek())) {
                applyRunProperties(ts, child(style, W, "rPr"));
            }
        }
        for (Element style : styleChain(paragraphStyleId)) {
            applyRunProperties(ts, child(style, W, "rPr"));
        }
        for (Element style : styleChain(runStyleId)) {
            applyRunProperties(ts, child(style, W, "rPr"));
        }
        applyRunProperties(ts, rPr);
        return ts;
    }

    /**
     * 把一層 w:rPr 疊加到文字樣式上：宣告瞭的屬性覆蓋前一層，顯式關閉的屬性移除
     *
     * @param ts  文字樣式，按 文件預設 → 樣式鏈 → 直接格式 的順序逐層疊加
     * @param rPr 該層的 w:rPr；為 null 時不變
     */
    private static void applyRunProperties(JSONObject ts, Element rPr) {
        if (rPr == null) {
            return;
        }
        // 1. 字型、字號
        Element fonts = child(rPr, W, "rFonts");
        if (fonts != null) {
            String ascii = StrUtil.blankToDefault(attr(fonts, "ascii"), attr(fonts, "hAnsi"));
            if (StrUtil.isNotBlank(ascii)) {
                ts.put("ff", ascii);
            }
            if (StrUtil.isNotBlank(attr(fonts, "eastAsia"))) {
                ts.put("eastAsiaFontFamily", attr(fonts, "eastAsia"));
            }
        }
        Double size = parseNumber(attr(child(rPr, W, "sz"), "val"));
        if (size != null && size > 0) {
            ts.put("fs", size / 2);
        }
        // 2. 粗斜體、下劃線、刪除線、上下標
        putFlag(ts, "bl", child(rPr, W, "b"));
        putFlag(ts, "it", child(rPr, W, "i"));
        Element underline = child(rPr, W, "u");
        if (underline != null) {
            putDecoration(ts, "ul", !"none".equals(attr(underline, "val")));
        }
        Element strike = firstNonNull(child(rPr, W, "strike"), child(rPr, W, "dstrike"));
        if (strike != null) {
            putDecoration(ts, "st", onOff(strike));
        }
        String vertAlign = attr(child(rPr, W, "vertAlign"), "val");
        if (vertAlign != null) {
            if ("superscript".equals(vertAlign) || "subscript".equals(vertAlign)) {
                ts.put("va", "superscript".equals(vertAlign) ? 3 : 2);
            } else {
                ts.remove("va");
            }
        }
        // 3. 顏色、底色（突出顯示優先於底紋）
        Element color = child(rPr, W, "color");
        if (color != null) {
            String val = attr(color, "val");
            if (isHexColor(val)) {
                ts.put("cl", new JSONObject().fluentPut("rgb", "#" + val.toUpperCase(Locale.ROOT)));
            } else {
                ts.remove("cl");
            }
        }
        String fill = attr(child(rPr, W, "shd"), "fill");
        if (isHexColor(fill)) {
            ts.put("bg", new JSONObject().fluentPut("rgb", "#" + fill.toUpperCase(Locale.ROOT)));
        }
        Element highlight = child(rPr, W, "highlight");
        if (highlight != null) {
            String rgb = HIGHLIGHT_COLORS.get(attr(highlight, "val"));
            if (rgb != null) {
                ts.put("bg", new JSONObject().fluentPut("rgb", "#" + rgb));
            } else if (!isHexColor(fill)) {
                ts.remove("bg");
            }
        }
        // 4. 隱藏文字：先打標記，生成樣式段時（run 方法）去掉標記，標記的文字不匯入
        Element vanish = child(rPr, W, "vanish");
        if (vanish != null) {
            if (onOff(vanish)) {
                ts.put("_vanish", 1);
            } else {
                ts.remove("_vanish");
            }
        }
    }

    /**
     * 段落格式：文件預設 → 表格樣式 → 段落樣式鏈 → 直接格式
     *
     * @param styleId 段落的 w:pStyle
     * @param pPr     段落的 w:pPr（直接格式）
     * @return Univer 的 paragraphStyle；沒有格式時為空物件
     */
    private JSONObject readParagraphStyle(String styleId, Element pPr) {
        // 0.1 逐層疊加成 w:pPr 的原始屬性；在表格裡時疊加表格樣式
        Map<String, String> raw = new HashMap<>();
        applyParagraphProperties(raw, defaultPPr);
        if (!tableStyles.isEmpty()) {
            for (Element style : styleChain(tableStyles.peek())) {
                applyParagraphProperties(raw, child(style, W, "pPr"));
            }
        }
        // 0.2 段落樣式鏈：同時按樣式名識別標題，鏈上靠後（越具體）的優先
        Integer namedStyleType = null;
        for (Element style : styleChain(styleId)) {
            applyParagraphProperties(raw, child(style, W, "pPr"));
            Integer named = namedStyleType(style);
            namedStyleType = named != null ? named : namedStyleType;
        }
        applyParagraphProperties(raw, pPr);
        // 0.3 按原始屬性換算成 Univer 的段落格式
        JSONObject style = new JSONObject();
        // 1. 標題：樣式名 heading 1～5、Title、Subtitle；或大綱層級 0～4
        if (namedStyleType == null && raw.containsKey("outlineLvl")) {
            double level = parseDouble(raw.get("outlineLvl"), 9);
            namedStyleType = level >= 0 && level <= 4 ? (int) level + 4 : null;
        }
        if (namedStyleType != null) {
            style.put("namedStyleType", namedStyleType);
        }
        // 2. 對齊
        String jc = raw.get("jc");
        if (jc != null) {
            Integer align = "center".equals(jc) ? Integer.valueOf(2) : "right".equals(jc) || "end".equals(jc) ? Integer.valueOf(3)
                    : "both".equals(jc) ? Integer.valueOf(4) : "distribute".equals(jc) ? Integer.valueOf(6)
                    : "left".equals(jc) || "start".equals(jc) ? Integer.valueOf(1) : null;
            if (align != null) {
                style.put("horizontalAlign", align);
            }
        }
        // 3. 段前段後、行距
        putPoints(style, "spaceAbove", raw.get("before"));
        putPoints(style, "spaceBelow", raw.get("after"));
        Double line = parseNumber(raw.get("line"));
        if (line != null && line > 0) {
            String rule = raw.get("lineRule");
            if ("exact".equals(rule) || "atLeast".equals(rule)) {
                style.put("lineSpacing", round(line / 20));
                style.put("spacingRule", "exact".equals(rule) ? 2 : 1);
            } else {
                style.put("lineSpacing", round(line / 240));
                style.put("spacingRule", 0);
            }
        }
        // 4. 縮排：字元單位優先
        putIndent(style, "indentStart", raw.get("startChars"), raw.get("start"));
        putIndent(style, "indentEnd", raw.get("endChars"), raw.get("end"));
        if (raw.containsKey("hanging") || raw.containsKey("hangingChars")) {
            putIndent(style, "hanging", raw.get("hangingChars"), raw.get("hanging"));
        } else {
            putIndent(style, "indentFirstLine", raw.get("firstLineChars"), raw.get("firstLine"));
        }
        // 5. 分頁
        for (String key : new String[]{"pageBreakBefore", "keepNext", "keepLines"}) {
            if ("1".equals(raw.get(key))) {
                style.put(key, 1);
            }
        }
        return style;
    }

    /**
     * 把一層 w:pPr 疊加到原始屬性上，鍵為 w:pPr 的屬性名，值為原文；後疊加的覆蓋前面
     *
     * @param raw 原始屬性
     * @param pPr 該層的 w:pPr；為 null 時不變
     */
    private static void applyParagraphProperties(Map<String, String> raw, Element pPr) {
        if (pPr == null) {
            return;
        }
        // 1. 對齊、段前段後、行距
        putAttr(raw, "jc", child(pPr, W, "jc"), "val");
        Element spacing = child(pPr, W, "spacing");
        if (spacing != null) {
            for (String key : new String[]{"before", "after", "line", "lineRule"}) {
                putAttr(raw, key, spacing, key);
            }
        }
        // 2. 縮排：start/end 相容舊寫法 left/right；懸掛與首行縮排互斥，後宣告的一層生效
        Element ind = child(pPr, W, "ind");
        if (ind != null) {
            putAttr(raw, "start", ind, ind.hasAttributeNS(W, "start") ? "start" : "left");
            putAttr(raw, "end", ind, ind.hasAttributeNS(W, "end") ? "end" : "right");
            putAttr(raw, "startChars", ind, ind.hasAttributeNS(W, "startChars") ? "startChars" : "leftChars");
            putAttr(raw, "endChars", ind, ind.hasAttributeNS(W, "endChars") ? "endChars" : "rightChars");
            if (ind.hasAttributeNS(W, "hanging") || ind.hasAttributeNS(W, "hangingChars")) {
                raw.remove("firstLine");
                raw.remove("firstLineChars");
                putAttr(raw, "hanging", ind, "hanging");
                putAttr(raw, "hangingChars", ind, "hangingChars");
            } else if (ind.hasAttributeNS(W, "firstLine") || ind.hasAttributeNS(W, "firstLineChars")) {
                raw.remove("hanging");
                raw.remove("hangingChars");
                putAttr(raw, "firstLine", ind, "firstLine");
                putAttr(raw, "firstLineChars", ind, "firstLineChars");
            }
        }
        // 3. 分頁控制、大綱層級
        for (String key : new String[]{"pageBreakBefore", "keepNext", "keepLines"}) {
            Element flag = child(pPr, W, key);
            if (flag != null) {
                raw.put(key, onOff(flag) ? "1" : "0");
            }
        }
        putAttr(raw, "outlineLvl", child(pPr, W, "outlineLvl"), "val");
    }

    /**
     * 按樣式名識別 Univer 的 namedStyleType：Title 為 2，Subtitle 為 3，heading 1～5 為 4～8
     *
     * @param style w:style 元素
     * @return namedStyleType；不是標題樣式時為 null
     */
    private static Integer namedStyleType(Element style) {
        // 樣式名不區分大小寫、忽略空格（Word 內建名為 heading 1，部分軟體寫 Heading1）
        String name = StrUtil.nullToEmpty(attr(child(style, W, "name"), "val")).toLowerCase(Locale.ROOT).replace(" ", "");
        if ("title".equals(name)) {
            return 2;
        }
        if ("subtitle".equals(name)) {
            return 3;
        }
        if (name.matches("heading[1-5]")) {
            return name.charAt(7) - '1' + 4;
        }
        return null;
    }

    // ========== 列表 ==========

    /**
     * 列表：專案符號為 BULLET_LIST，其餘為 ORDER_LIST；每個 numId 一個 listId。超出預設的格式進清單
     *
     * @param styleId 段落的 w:pStyle
     * @param pPr     段落的 w:pPr
     * @return Univer 的 bullet；不是列表段落時為 null
     */
    private JSONObject readBullet(String styleId, Element pPr) {
        // 1. 編號：直接格式優先，沒有時取段落樣式鏈
        String numId = null;
        String level = null;
        for (Element style : styleChain(styleId)) {
            Element numPr = child(child(style, W, "pPr"), W, "numPr");
            numId = numPr != null && attr(child(numPr, W, "numId"), "val") != null ? attr(child(numPr, W, "numId"), "val") : numId;
            level = numPr != null && attr(child(numPr, W, "ilvl"), "val") != null ? attr(child(numPr, W, "ilvl"), "val") : level;
        }
        Element numPr = pPr != null ? child(pPr, W, "numPr") : null;
        if (numPr != null) {
            numId = attr(child(numPr, W, "numId"), "val") != null ? attr(child(numPr, W, "numId"), "val") : numId;
            level = attr(child(numPr, W, "ilvl"), "val") != null ? attr(child(numPr, W, "ilvl"), "val") : level;
        }
        if (numId == null || "0".equals(numId) || document.getNumbering() == null) {
            return null;
        }
        int nestingLevel = (int) Math.max(0, Math.min(8, parseDouble(level, 0)));
        // 2. 層級定義：lvlOverride 優先，其次 abstractNum
        Element lvl = findLevel(numId, nestingLevel);
        if (lvl == null) {
            return null;
        }
        String numFmt = StrUtil.nullToEmpty(attr(child(lvl, W, "numFmt"), "val"));
        if ("none".equals(numFmt)) {
            return null;
        }
        boolean bullet = "bullet".equals(numFmt);
        // 3. 與預設不同的格式：提示一次
        String[] presets = {"decimal", "lowerLetter", "lowerRoman"};
        String lvlText = StrUtil.nullToEmpty(attr(child(lvl, W, "lvlText"), "val"));
        String start = attr(child(lvl, W, "start"), "val");
        boolean simplified = !bullet && (!presets[nestingLevel % 3].equals(numFmt) || !lvlText.equals("%" + (nestingLevel + 1) + ".")
                || (start != null && !"1".equals(start)));
        if (simplified && simplifiedLists.add(numId)) {
            count("COMPLEX_NUMBERING_SIMPLIFIED", 1);
        }
        return new JSONObject().fluentPut("listType", bullet ? "BULLET_LIST" : "ORDER_LIST")
                .fluentPut("listId", "list_" + numId).fluentPut("nestingLevel", nestingLevel);
    }

    /**
     * 查編號層級的定義 w:lvl：w:num 的 lvlOverride 優先，其次它引用的 abstractNum
     *
     * @param numId 編號 w:numId
     * @param level 層級 w:ilvl
     * @return w:lvl；編號或層級不存在時為 null
     */
    private Element findLevel(String numId, int level) {
        // 1. 例項 w:num 裡覆蓋的層級
        XWPFNum num = document.getNumbering().getNum(new BigInteger(numId));
        if (num == null || num.getCTNum() == null) {
            return null;
        }
        Element numElement = (Element) num.getCTNum().getDomNode();
        for (Element override : children(numElement, W, "lvlOverride")) {
            Element lvl = child(override, W, "lvl");
            if (lvl != null && String.valueOf(level).equals(attr(override, "ilvl"))) {
                return lvl;
            }
        }
        // 2. 抽象編號 w:abstractNum 裡的層級
        String abstractNumId = attr(child(numElement, W, "abstractNumId"), "val");
        XWPFAbstractNum abstractNum = abstractNumId != null ? document.getNumbering().getAbstractNum(new BigInteger(abstractNumId)) : null;
        if (abstractNum == null || abstractNum.getCTAbstractNum() == null) {
            return null;
        }
        for (Element lvl : children((Element) abstractNum.getCTAbstractNum().getDomNode(), W, "lvl")) {
            if (String.valueOf(level).equals(attr(lvl, "ilvl"))) {
                return lvl;
            }
        }
        return null;
    }

    // ========== 清單 ==========

    /**
     * 統計不保留的元素，標籤同 yudao-univer 的 scanUnsupportedDocxFeatures
     *
     * @param root 正文 w:body，或頁首頁尾的根元素
     */
    private void scanUnsupported(Element root) {
        // 1. 形狀、文字框、SmartArt、腳註尾註、批註修訂、嵌入物件
        count("UNSUPPORTED_SHAPE", descendants(root, VML, "shape").size() + descendants(root, WPS, "wsp").size());
        count("UNSUPPORTED_TEXTBOX", descendants(root, W, "txbxContent").size());
        count("UNSUPPORTED_SMARTART", descendants(root, DGM, "relIds").size());
        count("UNSUPPORTED_NOTE", descendants(root, W, "footnoteReference").size() + descendants(root, W, "endnoteReference").size());
        count("UNSUPPORTED_COMMENT_TRACK", descendants(root, W, "commentRangeStart").size()
                + descendants(root, W, "ins").size() + descendants(root, W, "del").size());
        count("UNSUPPORTED_EMBED", descendants(root, OFFICE, "OLEObject").size() + descendants(root, CHART, "chart").size());
        // 2. 分節、分欄：只在正文裡有
        if ("body".equals(root.getLocalName())) {
            List<Element> sections = descendants(root, W, "sectPr");
            if (sections.size() > 1) {
                count("MULTI_SECTION_FLATTENED", sections.size());
            }
            // 分欄版式（w:cols 的欄數大於 1）：按單欄匯入；不等寬分欄可以不寫 num，欄數為直屬 w:col 的個數
            for (Element sectPr : sections) {
                Element cols = child(sectPr, W, "cols");
                if (Math.max(parseDouble(attr(cols, "num"), 1), children(cols, W, "col").size()) > 1) {
                    count("UNSUPPORTED_COLUMNS", 1);
                }
            }
        }
    }

    /**
     * 清空域的狀態：每個正文、頁首頁尾分開計算，前一個裡沒閉合的域不影響後一個
     */
    private void resetField() {
        // 域的巢狀層數、域程式碼都清零
        fieldDepth = 0;
        fieldCode.clear();
    }

    /**
     * 累加清單項的數量
     *
     * @param code  清單編碼，如 UNSUPPORTED_SHAPE
     * @param count 本次的數量；不大於 0 時不記
     */
    private void count(String code, int count) {
        // 沒有出現的不進清單，避免數量為 0 的提示
        if (count > 0) {
            counts.merge(code, count, Integer::sum);
        }
    }

    /**
     * 按累加的數量生成匯入提示清單
     *
     * @return 提示清單，順序同第一次出現的順序
     */
    private List<Warning> buildWarnings() {
        // 每個編碼一條，附帶中文提示和數量
        List<Warning> warnings = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            warnings.add(new Warning(entry.getKey(), message(entry.getKey(), entry.getValue()), entry.getValue()));
        }
        return warnings;
    }

    /**
     * 清單項的中文提示，文案對齊 yudao-univer 的匯入提示
     *
     * @param code  清單編碼
     * @param count 數量
     * @return 提示文字
     */
    private static String message(String code, int count) {
        // 未知編碼：給通用提示
        switch (code) {
            case "UNSUPPORTED_SHAPE":
                return "檢測到 " + count + " 處向量形狀 (Shape)，匯入不保留該元素";
            case "UNSUPPORTED_TEXTBOX":
                return "檢測到 " + count + " 處浮動文字框 (TextBox)，匯入不保留該元素";
            case "UNSUPPORTED_SMARTART":
                return "檢測到 " + count + " 處SmartArt 圖形，匯入不保留該元素";
            case "UNSUPPORTED_NOTE":
                return "檢測到 " + count + " 處腳註/尾註，匯入不保留該元素";
            case "UNSUPPORTED_COMMENT_TRACK":
                return "檢測到 " + count + " 處批註或修訂痕跡，匯入不保留批註與修訂標記，修訂按接受插入、刪除後的文字匯入";
            case "UNSUPPORTED_EMBED":
                return "檢測到 " + count + " 處 OLE 嵌入物件或圖表，匯入不保留該元素";
            case "UNSUPPORTED_FIELD":
                return "檢測到 " + count + " 處域（頁碼、目錄、引用等），已按目前顯示的文字匯入，不再自動更新";
            case "MULTI_SECTION_FLATTENED":
                return "文件包含 " + count + " 節，已按第一節的紙張、頁邊距、頁首頁尾匯入，其餘節的設定不保留";
            case "FLOATING_IMAGE_INLINE":
                return count + " 張浮動錨定圖片已自動降級為行內嵌入圖片";
            case "COMPLEX_NUMBERING_SIMPLIFIED":
                return count + " 個列表的編號格式超出預設（專案符號；1. a. i. 多級編號），已按預設樣式匯入";
            case "NESTED_TABLE_FLATTENED":
                return "檢測到 " + count + " 個巢狀表格，已把內容展開到外層單元格";
            case "UNSUPPORTED_HYPERLINK":
                return count + " 個超連結的地址型別不支援（只保留 http、https、ftp、mailto 和文件內書籤），已按普通文字匯入";
            case "UNSUPPORTED_COLUMNS":
                return "檢測到 " + count + " 處分欄（多欄版式或分欄符），Univer 文件不支援分欄，已按單欄匯入";
            case "BLOCK_SDT_FLATTENED":
                return count + " 個塊級內容控制元件（整段、整表的控制元件）已按其中的內容匯入，控制元件屬性不保留";
            case "UNSUPPORTED_IMAGE":
                return count + " 張圖片為外部連結或暫不支援的格式（如 EMF、WMF、SVG、TIFF），未匯入";
            default:
                return "檢測到 " + count + " 處不支援的元素";
        }
    }

    // ========== 工具 ==========

    /**
     * 文字樣式對應的共用樣式段：相同樣式的相鄰文字合成一個 textRun
     */
    private JSONObject run(JSONObject ts) {
        ts.remove("_vanish");
        if (ts.isEmpty()) {
            return null;
        }
        return runs.computeIfAbsent(ts.toJSONString(), key -> new JSONObject().fluentPut("ts", ts));
    }

    /**
     * 開關屬性（如 w:b、w:i）疊加到文字樣式：開啟時為 1，顯式關閉時移除前一層的值
     *
     * @param ts   文字樣式
     * @param key  Univer 的樣式鍵，如 bl、it
     * @param flag 開關元素；為 null 時沿用前一層
     */
    private static void putFlag(JSONObject ts, String key, Element flag) {
        // 1. 未宣告：沿用前一層
        if (flag == null) {
            return;
        }
        // 2. 開啟或關閉
        if (onOff(flag)) {
            ts.put(key, 1);
        } else {
            ts.remove(key);
        }
    }

    /**
     * 線條裝飾（下劃線、刪除線）疊加到文字樣式：開啟時為 {s: 1}，關閉時移除前一層的值
     *
     * @param ts  文字樣式
     * @param key Univer 的樣式鍵，如 ul、st
     * @param on  是否開啟
     */
    private static void putDecoration(JSONObject ts, String key, boolean on) {
        // 裝飾為物件，s 為 1 表示顯示
        if (on) {
            ts.put(key, new JSONObject().fluentPut("s", 1));
        } else {
            ts.remove(key);
        }
    }

    /**
     * 緹換算成磅，按 {v: 磅} 寫入段落格式
     *
     * @param style 段落格式
     * @param key   Univer 的鍵，如 spaceAbove
     * @param twips 緹（或帶單位的長度）；為空、不是數字時不寫
     */
    private static void putPoints(JSONObject style, String key, String twips) {
        // 保留兩位小數
        Double points = twipsToPoints(twips);
        if (points != null) {
            style.put(key, new JSONObject().fluentPut("v", round(points)));
        }
    }

    /**
     * 縮排：字元單位（百分之一字元）優先，u 為 2（字元）；否則緹換算成磅
     */
    private static void putIndent(JSONObject style, String key, String chars, String twips) {
        Double charCount = parseNumber(chars);
        if (charCount != null && charCount != 0) {
            style.put(key, new JSONObject().fluentPut("v", round(charCount / 100)).fluentPut("u", 2));
            return;
        }
        putPoints(style, key, twips);
    }

    private static void putAttr(Map<String, String> raw, String key, Element element, String attribute) {
        String value = attr(element, attribute);
        if (value != null) {
            raw.put(key, value);
        }
    }

    private static JSONObject unit(double points) {
        return new JSONObject().fluentPut("v", points).fluentPut("u", 0);
    }

    /**
     * 緹（或帶單位的長度，如 12pt）換算成磅
     *
     * @param value 長度：純數字按緹（1/20 磅），也可帶 pt、in、cm、mm、pc、pi 單位
     * @return 磅；為空、不是數字時為 null
     */
    static Double twipsToPoints(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        // 1. 按單位確定換算係數，預設按緹
        String text = value.trim();
        double factor = 1.0 / 20;
        if (text.endsWith("pt")) {
            factor = 1;
        } else if (text.endsWith("in")) {
            factor = 72;
        } else if (text.endsWith("cm")) {
            factor = 72 / 2.54;
        } else if (text.endsWith("mm")) {
            factor = 72 / 25.4;
        } else if (text.endsWith("pc") || text.endsWith("pi")) {
            factor = 12;
        }
        // 2. 去掉單位後換算
        Double number = parseNumber(text.replaceAll("[a-z]+$", ""));
        return number != null ? number * factor : null;
    }

    /**
     * 解析數字
     *
     * @param value 文字，前後空白忽略
     * @return 數字；為空、不是數字時為 null
     */
    private static Double parseNumber(String value) {
        // 空或格式不對都返回 null，由呼叫方忽略該屬性
        if (StrUtil.isBlank(value)) {
            return null;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static double parseDouble(String value, double defaultValue) {
        Double number = parseNumber(value);
        return number != null ? number : defaultValue;
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    private static boolean isHexColor(String value) {
        return value != null && value.matches("[0-9a-fA-F]{6}");
    }

    /**
     * 開關屬性：沒有 w:val，或 w:val 不是 0、false、off 時為開
     */
    private static boolean onOff(Element element) {
        return onOff(element, "val");
    }

    private static boolean onOff(Element element, String attribute) {
        if (element == null || !element.hasAttributeNS(W, attribute)) {
            return element != null && "val".equals(attribute);
        }
        String value = element.getAttributeNS(W, attribute);
        return !"0".equals(value) && !"false".equals(value) && !"off".equals(value);
    }

    private static String attr(Element element, String name) {
        return attr(element, name, W);
    }

    private static String attr(Element element, String name, String namespace) {
        if (element == null) {
            return null;
        }
        if (namespace != null) {
            return element.hasAttributeNS(namespace, name) ? element.getAttributeNS(namespace, name) : null;
        }
        return element.hasAttribute(name) ? element.getAttribute(name) : null;
    }

    /**
     * 元素裡的文字：XmlBeans 的 DOM 沒有實現 Level 3 的 getTextContent
     */
    private static String text(Element element) {
        StringBuilder sb = new StringBuilder();
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node.getNodeType() == Node.TEXT_NODE || node.getNodeType() == Node.CDATA_SECTION_NODE) {
                sb.append(node.getNodeValue());
            }
        }
        return sb.toString();
    }

    private static Element firstNonNull(Element first, Element second) {
        return first != null ? first : second;
    }

    private static Element child(Element parent, String namespace, String localName) {
        if (parent == null) {
            return null;
        }
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element && localName.equals(node.getLocalName()) && namespace.equals(node.getNamespaceURI())) {
                return (Element) node;
            }
        }
        return null;
    }

    private static List<Element> children(Element parent) {
        List<Element> result = new ArrayList<>();
        if (parent == null) {
            return result;
        }
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element) {
                result.add((Element) node);
            }
        }
        return result;
    }

    private static List<Element> children(Element parent, String namespace, String localName) {
        List<Element> result = new ArrayList<>();
        for (Element element : children(parent)) {
            if (localName.equals(element.getLocalName()) && namespace.equals(element.getNamespaceURI())) {
                result.add(element);
            }
        }
        return result;
    }

    private static List<Element> descendants(Element root, String namespace, String localName) {
        List<Element> result = new ArrayList<>();
        if (root == null) {
            return result;
        }
        NodeList nodes = root.getElementsByTagNameNS(namespace, localName);
        for (int i = 0; i < nodes.getLength(); i++) {
            result.add((Element) nodes.item(i));
        }
        return result;
    }

}
