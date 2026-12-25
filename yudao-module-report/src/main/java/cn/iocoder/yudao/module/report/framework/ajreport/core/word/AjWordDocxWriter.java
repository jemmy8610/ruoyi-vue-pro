package cn.iocoder.yudao.module.report.framework.ajreport.core.word;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.apache.poi.common.usermodel.PictureType;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.util.Units;
import org.apache.poi.wp.usermodel.HeaderFooterType;
import org.apache.poi.xwpf.usermodel.*;
import org.apache.xmlbeans.impl.xb.xmlschema.SpaceAttribute;
import org.openxmlformats.schemas.drawingml.x2006.wordprocessingDrawing.CTInline;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordDocBody.*;

/**
 * 用 POI XWPF 把 Univer 文件快照（IDocumentData，一般是 {@link AjWordSnapshotFiller} 填好資料的預覽快照）寫成 docx
 *
 * 芋道新增（D08 服務端生成）：瀏覽器的 yudao-univer exportDocxBytes 也是把同一份快照編碼成 docx，這裡按同樣的對映寫，
 * 兩邊能對照（W11）。寫出的部件：document、styles、numbering（有列表時）、header、footer、media（有圖片時）。
 *
 * 對映（見計劃「DOCX 往返」對照表）：
 * 1. 段落：對齊、段前段後、行距（倍數、最小值、固定值）、左右縮排、首行縮排、懸掛、段前分頁、與下段同頁；
 *    namedStyleType 寫成 Heading1～5、Title、Subtitle 樣式，字號、粗體同 Univer 的 NAMED_STYLE_MAP；列表寫成 numbering
 *    （BULLET_LIST 係為專案符號，ORDER_LIST 係為 1. a. i. 的多級編號，每個 listId 單獨編號）
 * 2. 文字：字型（w:rFonts 的 ascii、hAnsi 取 ff，eastAsia 取 eastAsiaFontFamily，沒有時同 ff）、字號、粗斜體、下劃線、刪除線、
 *    顏色、底色（w:shd）、上下標；製表符、分頁符（w:br w:type="page"）；超連結（customRanges 的 rangeType 0）；
 *    頁碼域（customRanges 的 rangeType 5、properties.yudaoBlockKind 為 docField，指令為 PAGE、NUMPAGES）寫成 Word 域，
 *    區間裡的文字為域的快取結果（同瀏覽器匯出：複合域寫 w:fldChar + w:instrText，簡單域寫 w:fldSimple）
 * 3. 表格：列寬（tblGrid，固定佈局）、對齊、行高（最小值、固定值）、跨頁重複表頭（w:tblHeader）、行不跨頁、
 *    跨列（gridSpan，被覆蓋的格 columnSpan 為 0 不寫）、跨行（vMerge，被覆蓋的格 rowSpan 為 0 寫 continue）、
 *    背景、垂直對齊、四邊邊框、內邊距；單元格里的多個段落、巢狀表格。整篇都沒有邊框設定的表格寫 0.5 磅細線網格（同瀏覽器匯出）
 * 4. 圖片：customBlocks 對應 drawings 的圖片，寫成嵌入（wp:inline）圖片，大小取 docTransform.size；
 *    浮動（非 inline）的圖片同樣寫成嵌入。來源為 data URI 時直接解碼，為地址時經 imageLoader 讀取（讀不到時不寫）
 * 5. 頁面：documentStyle 的紙張、方向、頁邊距、頁首頁尾距離；預設、首頁、偶數頁的頁首頁尾
 *
 * 不支援（不承諾）：多節（sectionBreaks 裡的分節設定只取文件級的）、分欄、腳註尾註、批註修訂、文字框、形狀、
 * PNG、JPEG、GIF、BMP 以外的圖片格式；PAGE、NUMPAGES 以外的域（含帶其他開關的頁碼域）寫成目前文字
 *
 * @author 芋道原始碼
 */
public final class AjWordDocxWriter {

    /**
     * 預設紙張：A4，單位磅（同 yudao-univer）
     */
    private static final double DEFAULT_PAGE_WIDTH = 595.28;
    private static final double DEFAULT_PAGE_HEIGHT = 841.89;
    /**
     * 預設頁邊距，單位磅（同 yudao-univer 的 exportDocxBytes）
     */
    private static final double DEFAULT_MARGIN_TOP = 56;
    private static final double DEFAULT_MARGIN_BOTTOM = 56;
    private static final double DEFAULT_MARGIN_LEFT = 64;
    private static final double DEFAULT_MARGIN_RIGHT = 64;
    private static final double DEFAULT_MARGIN_HEADER = 36;
    /**
     * 預設字型、字號（半磅），同 yudao-univer 的 exportDocxBytes
     */
    private static final String DEFAULT_ASCII_FONT = "Calibri";
    private static final String DEFAULT_EAST_ASIA_FONT = "Microsoft YaHei";
    private static final int DEFAULT_FONT_HALF_POINTS = 22;
    /**
     * 圖片沒有大小時的預設值，單位磅（同 yudao-univer）
     */
    private static final double DEFAULT_IMAGE_WIDTH = 140;
    private static final double DEFAULT_IMAGE_HEIGHT = 90;
    /**
     * 沒有邊框設定的表格用的網格線顏色，同 yudao-univer
     */
    private static final String DEFAULT_BORDER_COLOR = "CBD5E1";

    /**
     * 標題樣式：namedStyleType → 樣式編號、名稱、字號（磅）、粗體、顏色，同 Univer 的 NAMED_STYLE_MAP
     */
    private static final Object[][] NAMED_STYLES = {
            {2, "Title", "Title", 26, true, null},
            {3, "Subtitle", "Subtitle", 15, false, "999999"},
            {4, "Heading1", "heading 1", 20, true, null},
            {5, "Heading2", "heading 2", 18, true, null},
            {6, "Heading3", "heading 3", 16, true, null},
            {7, "Heading4", "heading 4", 14, true, null},
            {8, "Heading5", "heading 5", 12, true, null},
    };

    /**
     * 圖片的 data URI：group(1) 為圖片格式（如 png），group(2) 為 base64 內容
     */
    private static final Pattern DATA_URI = Pattern.compile("^data:image/([a-zA-Z0-9+.-]+);base64,(.+)$", Pattern.DOTALL);
    /**
     * 日期控制元件的 date.fullDate：年-月-日開頭（可帶時間）
     */
    private static final Pattern ISO_DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}.*");
    /**
     * 顏色 rgb(r, g, b) 或 rgba(r, g, b, a)：group(1～3) 為紅綠藍分量
     */
    private static final Pattern RGB = Pattern.compile("^rgba?\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*,\\s*(\\d+).*\\)$");
    /**
     * 寫成 Word 域的頁碼指令：group(1) 為 PAGE 或 NUMPAGES，group(2) 為可選的 \* MERGEFORMAT；
     * 寫出時按匹配結果用固定的寫法，不透傳快照裡的指令
     */
    private static final Pattern PAGE_FIELD_INSTRUCTION = Pattern.compile("^(PAGE|NUMPAGES)(\\s+\\\\\\*\\s*MERGEFORMAT)?$",
            Pattern.CASE_INSENSITIVE);

    private final JSONObject snapshot;
    private final Function<String, byte[]> imageLoader;
    /**
     * 本次匯出讀過、解碼過的圖片：key 為圖片地址或 data URI；讀不到的地址 value 為 null
     */
    private final Map<String, byte[]> loadedImages = new HashMap<>();
    private final Map<String, byte[]> decodedImages = new HashMap<>();
    private final XWPFDocument document = new XWPFDocument();
    private final JSONObject tableSource;
    private final JSONObject drawings;
    /**
     * listId → 編號（w:num）
     */
    private final Map<String, BigInteger> numIds = new HashMap<>();
    /**
     * 專案符號、多級編號的抽象編號（w:abstractNum）
     */
    private BigInteger bulletAbstractNumId;
    private BigInteger orderAbstractNumId;
    /**
     * 圖片的 docPr 編號，文件內唯一
     */
    private long pictureSequence;

    private AjWordDocxWriter(JSONObject snapshot, Function<String, byte[]> imageLoader) {
        this.snapshot = snapshot;
        this.imageLoader = imageLoader;
        this.tableSource = snapshot.getJSONObject("tableSource") != null ? snapshot.getJSONObject("tableSource") : new JSONObject();
        this.drawings = snapshot.getJSONObject("drawings") != null ? snapshot.getJSONObject("drawings") : new JSONObject();
    }

    /**
     * 寫 docx
     *
     * @param snapshot    文件快照
     * @param imageLoader 按地址讀取圖片內容，讀不到時返回 null；可為 null（地址圖片都不寫）
     * @return docx 檔案內容
     */
    public static byte[] write(JSONObject snapshot, Function<String, byte[]> imageLoader) throws IOException {
        AjWordDocxWriter writer = new AjWordDocxWriter(snapshot, imageLoader);
        try (XWPFDocument document = writer.document) {
            writer.writeDocument();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.write(out);
            return out.toByteArray();
        }
    }

    /**
     * 按「樣式 → 正文 → 頁首頁尾 → 頁面設定」的順序寫出各部件
     */
    private void writeDocument() {
        JSONObject documentStyle = snapshot.getJSONObject("documentStyle") != null ? snapshot.getJSONObject("documentStyle") : new JSONObject();
        // 1. 樣式：預設字型、字號，標題樣式
        writeStyles();
        // 2. 正文
        AjWordDocBody body = AjWordDocBody.parse(snapshot.getJSONObject("body"));
        writeBlocks(container(document::createParagraph, () -> {
            XWPFTable table = document.createTable();
            table.removeRow(0);
            return table;
        }, Collections.emptyList()), body, 0, body.length());
        // 3. 頁首頁尾：預設、首頁、偶數頁
        writeHeaderFooter(documentStyle, "defaultHeaderId", "headers", HeaderFooterType.DEFAULT, true);
        writeHeaderFooter(documentStyle, "defaultFooterId", "footers", HeaderFooterType.DEFAULT, false);
        if (documentStyle.getIntValue("useFirstPageHeaderFooter") == 1) {
            writeHeaderFooter(documentStyle, "firstPageHeaderId", "headers", HeaderFooterType.FIRST, true);
            writeHeaderFooter(documentStyle, "firstPageFooterId", "footers", HeaderFooterType.FIRST, false);
        }
        if (documentStyle.getIntValue("evenAndOddHeaders") == 1) {
            writeHeaderFooter(documentStyle, "evenPageHeaderId", "headers", HeaderFooterType.EVEN, true);
            writeHeaderFooter(documentStyle, "evenPageFooterId", "footers", HeaderFooterType.EVEN, false);
            document.setEvenAndOddHeadings(true);
        }
        // 4. 頁面設定
        writeSection(documentStyle);
    }

    // ========== 樣式 ==========

    private void writeStyles() {
        XWPFStyles styles = document.createStyles();
        CTFonts fonts = CTFonts.Factory.newInstance();
        fonts.setAscii(DEFAULT_ASCII_FONT);
        fonts.setHAnsi(DEFAULT_ASCII_FONT);
        fonts.setEastAsia(DEFAULT_EAST_ASIA_FONT);
        fonts.setCs(DEFAULT_ASCII_FONT);
        styles.setDefaultFonts(fonts);
        CTRPr defaultRPr = styles.getCtStyles().getDocDefaults().getRPrDefault().getRPr();
        defaultRPr.addNewSz().setVal(BigInteger.valueOf(DEFAULT_FONT_HALF_POINTS));
        defaultRPr.addNewSzCs().setVal(BigInteger.valueOf(DEFAULT_FONT_HALF_POINTS));
        // 正文樣式，標題樣式基於它
        CTStyle normal = CTStyle.Factory.newInstance();
        normal.setType(STStyleType.PARAGRAPH);
        normal.setStyleId("Normal");
        normal.setDefault(true);
        normal.addNewName().setVal("Normal");
        normal.addNewQFormat();
        styles.addStyle(new XWPFStyle(normal, styles));
        for (Object[] named : NAMED_STYLES) {
            CTStyle style = CTStyle.Factory.newInstance();
            style.setType(STStyleType.PARAGRAPH);
            style.setStyleId((String) named[1]);
            style.addNewName().setVal((String) named[2]);
            style.addNewBasedOn().setVal("Normal");
            style.addNewQFormat();
            int namedType = (Integer) named[0];
            if (namedType >= 4) {
                style.addNewPPr().addNewOutlineLvl().setVal(BigInteger.valueOf(namedType - 4));
            }
            CTRPr rPr = style.addNewRPr();
            rPr.addNewSz().setVal(BigInteger.valueOf((Integer) named[3] * 2L));
            rPr.addNewSzCs().setVal(BigInteger.valueOf((Integer) named[3] * 2L));
            if ((Boolean) named[4]) {
                rPr.addNewB();
            }
            if (named[5] != null) {
                rPr.addNewColor().setVal(named[5]);
            }
            styles.addStyle(new XWPFStyle(style, styles));
        }
    }

    private static String namedStyleId(Integer namedStyleType) {
        for (Object[] named : NAMED_STYLES) {
            if (named[0].equals(namedStyleType)) {
                return (String) named[1];
            }
        }
        return null;
    }

    // ========== 段落、表格 ==========

    /**
     * 寫入段落、表格的容器：文件、頁首頁尾、單元格
     */
    private interface Container {

        XWPFParagraph newParagraph();

        XWPFTable newTable();

    }

    /**
     * @param reusable 容器裡已有的空段落（新建的單元格、頁首自帶一個），先用它們
     */
    private static Container container(Supplier<XWPFParagraph> paragraphs, Supplier<XWPFTable> tables, List<XWPFParagraph> reusable) {
        Deque<XWPFParagraph> pending = new ArrayDeque<>(reusable);
        return new Container() {

            @Override
            public XWPFParagraph newParagraph() {
                return !pending.isEmpty() ? pending.poll() : paragraphs.get();
            }

            @Override
            public XWPFTable newTable() {
                return tables.get();
            }

        };
    }

    /**
     * 寫 [start, end) 裡的段落、表格；結尾沒有段落結束符的文字也寫成一段
     */
    private void writeBlocks(Container container, AjWordDocBody body, int start, int end) {
        int segment = start;
        int i = start;
        while (i < end) {
            char c = body.chars.get(i).c;
            if (c == TABLE_START) {
                // 表格前沒有段落結束符的文字先寫成一段
                if (hasContent(body, segment, i)) {
                    writeParagraph(container.newParagraph(), body, segment, i, null);
                }
                int tableEnd = findTableEnd(body, i, end);
                writeTable(container.newTable(), body, i, tableEnd);
                i = tableEnd + 1;
                segment = i;
            } else if (c == PARAGRAPH) {
                writeParagraph(container.newParagraph(), body, segment, i, body.chars.get(i).paragraph);
                i++;
                segment = i;
            } else if (c == SECTION_BREAK) {
                i++;
                segment = i;
            } else {
                i++;
            }
        }
        if (hasContent(body, segment, end)) {
            writeParagraph(container.newParagraph(), body, segment, end, null);
        }
    }

    private void writeParagraph(XWPFParagraph paragraph, AjWordDocBody body, int start, int end, JSONObject definition) {
        // 1. 段落格式
        if (definition != null) {
            writeParagraphStyle(paragraph, definition);
        }
        // 2. 文字：樣式段、超連結相同的連續字元寫成一個 run；內容控制元件寫成 w:sdt，頁碼域寫成 Word 域
        String[] urls = hyperlinks(body, start, end);
        int i = start;
        while (i < end) {
            JSONObject sdt = sdtStartingAt(body, i);
            int sdtEnd = sdt != null ? rangeEnd(body, sdt, i, end) : -1;
            if (sdtEnd >= i) {
                writeSdt(paragraph, body, sdt, i, sdtEnd + 1);
                i = sdtEnd + 1;
                continue;
            }
            int fieldEnd = pageFieldEnd(body, urls, start, i, end);
            if (fieldEnd >= i) {
                writePageField(paragraph, body, pageFieldStartingAt(body, i), i, fieldEnd + 1);
                i = fieldEnd + 1;
                continue;
            }
            AjWordDocBody.Ch ch = body.chars.get(i);
            String url = urls[i - start];
            int j = i + 1;
            while (j < end && body.chars.get(j).run == ch.run && Objects.equals(urls[j - start], url)
                    && !isInlineSpecial(body.chars.get(j).c) && !isInlineSpecial(ch.c) && sdtStartingAt(body, j) == null
                    && pageFieldEnd(body, urls, start, j, end) < 0) {
                j++;
            }
            XWPFRun run = url == null ? paragraph.createRun() : url.startsWith("#") ? createAnchorRun(paragraph, url.substring(1))
                    : paragraph.createHyperlinkRun(url);
            writeRunStyle(run, ch.run != null ? ch.run.getJSONObject("ts") : null);
            writeRunContent(run, body, i, j);
            i = j;
        }
    }

    /**
     * 文件內書籤的超連結（w:hyperlink 的 w:anchor），不建外部關係
     */
    private static XWPFRun createAnchorRun(XWPFParagraph paragraph, String anchor) {
        CTHyperlink hyperlink = paragraph.getCTP().addNewHyperlink();
        hyperlink.setAnchor(anchor);
        XWPFHyperlinkRun run = new XWPFHyperlinkRun(hyperlink, hyperlink.addNewR(), paragraph);
        paragraph.addRun(run);
        return run;
    }

    /**
     * 內容控制元件（customRanges 的 rangeType 2）寫成行內 w:sdt：別名、標籤、鎖定、資料繫結路徑、日期格式、下拉選項，
     * 同 yudao-univer 的 exportDocxBytes，導回時能還原控制元件
     */
    private void writeSdt(XWPFParagraph paragraph, AjWordDocBody body, JSONObject range, int start, int end) {
        JSONObject properties = range.getJSONObject("properties") != null ? range.getJSONObject("properties") : new JSONObject();
        String kind = StrUtil.blankToDefault(properties.getString("yudaoKind"), properties.getString("kind"));
        CTSdtRun sdt = paragraph.getCTP().addNewSdt();
        // 1. 控制元件屬性
        CTSdtPr sdtPr = sdt.addNewSdtPr();
        sdtPr.addNewAlias().setVal(StrUtil.blankToDefault(properties.getString("alias"),
                StrUtil.blankToDefault(properties.getString("tag"), "控制元件")));
        sdtPr.addNewTag().setVal(StrUtil.blankToDefault(properties.getString("tag"), range.getString("rangeId")));
        STLock.Enum lock = STLock.Enum.forString(StrUtil.nullToEmpty(properties.getString("lock")));
        if (lock != null && lock != STLock.UNLOCKED) {
            sdtPr.addNewLock().setVal(lock);
        }
        String bindingPath = AjWordSnapshotFiller.sdtBindingPath(range);
        if (StrUtil.isNotBlank(bindingPath)) {
            CTDataBinding dataBinding = sdtPr.addNewDataBinding();
            dataBinding.setXpath(bindingPath);
            dataBinding.setStoreItemID("yudao-dataset-store");
        }
        if ("date".equals(kind)) {
            CTSdtDate date = sdtPr.addNewDate();
            JSONObject dateProperties = properties.getJSONObject("date");
            date.addNewDateFormat().setVal(StrUtil.blankToDefault(dateProperties != null ? dateProperties.getString("format") : null, "YYYY-MM-DD"));
            // 目前日期（w:fullDate）：Word 與 yudao-univer 讀回時以它為準
            String fullDate = dateProperties != null ? StrUtil.trim(dateProperties.getString("fullDate")) : null;
            if (fullDate != null && ISO_DATE.matcher(fullDate).matches()) {
                try {
                    date.setFullDate(GregorianCalendar.from(LocalDate.parse(fullDate.substring(0, 10)).atStartOfDay(ZoneOffset.UTC)));
                } catch (DateTimeParseException ex) {
                    // 不是有效日期（如 2024-02-30）：省略 w:fullDate，只保留可見文字
                }
            }
        } else if ("dropDownList".equals(kind) || "comboBox".equals(kind)) {
            CTSdtDropDownList dropDown = sdtPr.addNewDropDownList();
            JSONArray items = properties.getJSONArray("listItems");
            for (int k = 0; items != null && k < items.size(); k++) {
                JSONObject item = items.getJSONObject(k);
                String value = StrUtil.nullToEmpty(item.getString("value"));
                CTSdtListItem listItem = dropDown.addNewListItem();
                listItem.setDisplayText(StrUtil.blankToDefault(item.getString("displayText"), value));
                listItem.setValue(value);
            }
        }
        // 2. 內容：按樣式段分 run
        CTSdtContentRun content = sdt.addNewSdtContent();
        int i = start;
        while (i < end) {
            AjWordDocBody.Ch ch = body.chars.get(i);
            int j = i + 1;
            while (j < end && body.chars.get(j).run == ch.run && !isInlineSpecial(body.chars.get(j).c) && !isInlineSpecial(ch.c)) {
                j++;
            }
            XWPFRun run = new XWPFRun(content.addNewR(), paragraph);
            writeRunStyle(run, ch.run != null ? ch.run.getJSONObject("ts") : null);
            writeRunContent(run, body, i, j);
            i = j;
        }
    }

    private static JSONObject sdtStartingAt(AjWordDocBody body, int index) {
        List<JSONObject> starts = body.chars.get(index).rangeStarts;
        if (starts != null) {
            for (JSONObject range : starts) {
                if (range.getIntValue("rangeType", -1) == AjWordSnapshotFiller.RANGE_TYPE_SDT) {
                    return range;
                }
            }
        }
        return null;
    }

    /**
     * 區間在 [start, end) 裡的結束位置（含）；不在本段內結束時返回 -1
     */
    private static int rangeEnd(AjWordDocBody body, JSONObject range, int start, int end) {
        for (int i = start; i < end; i++) {
            List<JSONObject> ends = body.chars.get(i).rangeEnds;
            if (ends != null) {
                for (JSONObject candidate : ends) {
                    if (candidate == range) {
                        return i;
                    }
                }
            }
        }
        return -1;
    }

    /**
     * 頁碼域（PAGE、NUMPAGES）寫成 Word 域，區間裡的文字為域的快取結果，按樣式段分 run（同普通文字），
     * 域標記（w:fldChar、w:instrText）的樣式取區間第一個字元的：
     * 複合域（properties.field.sourceKind 為 complex，或 properties.fieldSimple 為 false）寫成
     * w:fldChar begin + w:instrText + separate + 快取結果 + end；其餘寫成 w:fldSimple。同 yudao-univer 的 exportDocxBytes
     */
    private void writePageField(XWPFParagraph paragraph, AjWordDocBody body, JSONObject range, int start, int end) {
        JSONObject properties = range.getJSONObject("properties");
        JSONObject field = properties.get("field") instanceof JSONObject ? properties.getJSONObject("field") : null;
        String instruction = " " + pageFieldInstruction(range) + " ";
        AjWordDocBody.Ch first = body.chars.get(start);
        JSONObject ts = first.run != null ? first.run.getJSONObject("ts") : null;
        boolean complex = (field != null && "complex".equals(field.getString("sourceKind")))
                || Boolean.FALSE.equals(properties.get("fieldSimple"));
        if (!complex) {
            CTSimpleField simpleField = paragraph.getCTP().addNewFldSimple();
            simpleField.setInstr(instruction);
            writeFieldResult(() -> new XWPFRun(simpleField.addNewR(), paragraph), body, start, end);
            return;
        }
        writeFieldChar(paragraph, ts, STFldCharType.BEGIN);
        XWPFRun instructionRun = paragraph.createRun();
        writeRunStyle(instructionRun, ts);
        CTText instructionText = instructionRun.getCTR().addNewInstrText();
        instructionText.setStringValue(instruction);
        instructionText.setSpace(SpaceAttribute.Space.PRESERVE);
        writeFieldChar(paragraph, ts, STFldCharType.SEPARATE);
        writeFieldResult(paragraph::createRun, body, start, end);
        writeFieldChar(paragraph, ts, STFldCharType.END);
    }

    /**
     * 域的快取結果：樣式段相同的連續字元寫成一個 run，保留各段原樣式
     */
    private void writeFieldResult(Supplier<XWPFRun> runCreator, AjWordDocBody body, int start, int end) {
        int i = start;
        while (i < end) {
            AjWordDocBody.Ch ch = body.chars.get(i);
            int j = i + 1;
            while (j < end && body.chars.get(j).run == ch.run) {
                j++;
            }
            XWPFRun run = runCreator.get();
            writeRunStyle(run, ch.run != null ? ch.run.getJSONObject("ts") : null);
            writeRunContent(run, body, i, j);
            i = j;
        }
    }

    private void writeFieldChar(XWPFParagraph paragraph, JSONObject ts, STFldCharType.Enum type) {
        XWPFRun run = paragraph.createRun();
        writeRunStyle(run, ts);
        run.getCTR().addNewFldChar().setFldCharType(type);
    }

    /**
     * 從 index 開始的頁碼域在 [index, end) 裡的結束位置（含）；不能寫成 Word 域時返回 -1，按普通文字寫出快取的頁碼。
     * 能寫成域的條件：在本段內結束，區間裡沒有超連結、內容控制元件的起點和製表符、分頁符、圖片，快取結果有可見文字
     */
    private static int pageFieldEnd(AjWordDocBody body, String[] urls, int start, int index, int end) {
        JSONObject range = pageFieldStartingAt(body, index);
        int fieldEnd = range != null ? rangeEnd(body, range, index, end) : -1;
        if (fieldEnd < index) {
            return -1;
        }
        boolean visible = false;
        for (int i = index; i <= fieldEnd; i++) {
            char c = body.chars.get(i).c;
            if (urls[i - start] != null || sdtStartingAt(body, i) != null || c == TAB || c == PAGE_BREAK || c == CUSTOM_BLOCK) {
                return -1;
            }
            visible |= c >= ' ';
        }
        return visible ? fieldEnd : -1;
    }

    /**
     * 從 index 開始的頁碼域區間：customRanges 裡 rangeType 為 5、properties.yudaoBlockKind 為 docField、指令為 PAGE 或 NUMPAGES；
     * 位置以區間自身的 startIndex、endIndex 為準（填數後會重定位），不取 properties.field 裡的位置
     */
    private static JSONObject pageFieldStartingAt(AjWordDocBody body, int index) {
        List<JSONObject> starts = body.chars.get(index).rangeStarts;
        if (starts != null) {
            for (JSONObject range : starts) {
                if (pageFieldInstruction(range) != null) {
                    return range;
                }
            }
        }
        return null;
    }

    /**
     * 頁碼域寫出的指令：PAGE 或 NUMPAGES，原指令帶 \* MERGEFORMAT 時後接固定的 \* MERGEFORMAT（Word 重算後保留目前結果的格式）；
     * 不是頁碼域時返回 null。指令按 properties.fieldInstr、properties.field.instrText、properties.field.fieldType 的順序
     * 取第一個非空的（同瀏覽器匯出）
     */
    private static String pageFieldInstruction(JSONObject range) {
        if (!isDocField(range)) {
            return null;
        }
        JSONObject properties = range.getJSONObject("properties");
        JSONObject field = properties.get("field") instanceof JSONObject ? properties.getJSONObject("field") : null;
        String instruction = StrUtil.trim(properties.getString("fieldInstr"));
        if (StrUtil.isEmpty(instruction) && field != null) {
            instruction = StrUtil.blankToDefault(StrUtil.trim(field.getString("instrText")), StrUtil.trim(field.getString("fieldType")));
        }
        if (StrUtil.isEmpty(instruction)) {
            return null;
        }
        Matcher matcher = PAGE_FIELD_INSTRUCTION.matcher(instruction);
        if (!matcher.matches()) {
            return null;
        }
        String name = matcher.group(1).toUpperCase(Locale.ROOT);
        return matcher.group(2) != null ? name + " \\* MERGEFORMAT" : name;
    }

    private void writeParagraphStyle(XWPFParagraph paragraph, JSONObject definition) {
        JSONObject style = definition.getJSONObject("paragraphStyle") != null ? definition.getJSONObject("paragraphStyle") : new JSONObject();
        // 1. 標題樣式、對齊
        String styleId = namedStyleId(style.getInteger("namedStyleType"));
        if (styleId != null) {
            paragraph.setStyle(styleId);
        }
        ParagraphAlignment alignment = alignment(style.getInteger("horizontalAlign"));
        if (alignment != null) {
            paragraph.setAlignment(alignment);
        }
        // 2. 段前段後、行距
        Double spaceAbove = points(style.getJSONObject("spaceAbove"));
        if (spaceAbove != null) {
            paragraph.setSpacingBefore(twips(spaceAbove));
        }
        Double spaceBelow = points(style.getJSONObject("spaceBelow"));
        if (spaceBelow != null) {
            paragraph.setSpacingAfter(twips(spaceBelow));
        }
        Double lineSpacing = style.getDouble("lineSpacing");
        if (lineSpacing != null && lineSpacing > 0) {
            int rule = style.getIntValue("spacingRule");
            paragraph.setSpacingBetween(lineSpacing, rule == 2 ? LineSpacingRule.EXACT : rule == 1 ? LineSpacingRule.AT_LEAST : LineSpacingRule.AUTO);
        }
        // 3. 縮排
        Double indentStart = points(style.getJSONObject("indentStart"));
        if (indentStart != null) {
            paragraph.setIndentationLeft(twips(indentStart));
        }
        Double indentEnd = points(style.getJSONObject("indentEnd"));
        if (indentEnd != null) {
            paragraph.setIndentationRight(twips(indentEnd));
        }
        Double firstLine = points(style.getJSONObject("indentFirstLine"));
        if (firstLine != null && firstLine > 0) {
            paragraph.setIndentationFirstLine(twips(firstLine));
        }
        Double hanging = points(style.getJSONObject("hanging"));
        if (hanging != null && hanging > 0) {
            paragraph.setIndentationHanging(twips(hanging));
        }
        // 4. 分頁
        if (style.getIntValue("pageBreakBefore") == 1) {
            paragraph.setPageBreak(true);
        }
        if (style.getIntValue("keepNext") == 1) {
            paragraph.setKeepNext(true);
        }
        // 5. 列表
        JSONObject bullet = definition.getJSONObject("bullet");
        if (bullet != null && StrUtil.isNotEmpty(bullet.getString("listId"))) {
            paragraph.setNumID(numId(bullet.getString("listId"), StrUtil.nullToEmpty(bullet.getString("listType"))));
            paragraph.setNumILvl(BigInteger.valueOf(Math.max(0, Math.min(8, bullet.getIntValue("nestingLevel")))));
        }
    }

    private void writeRunStyle(XWPFRun run, JSONObject ts) {
        if (ts == null) {
            return;
        }
        // 1. 字型：西文、中文分開寫
        String fontFamily = ts.getString("ff");
        String eastAsiaFont = StrUtil.blankToDefault(ts.getString("eastAsiaFontFamily"), fontFamily);
        if (StrUtil.isNotBlank(fontFamily)) {
            run.setFontFamily(fontFamily, XWPFRun.FontCharRange.ascii);
            run.setFontFamily(fontFamily, XWPFRun.FontCharRange.hAnsi);
            run.setFontFamily(fontFamily, XWPFRun.FontCharRange.cs);
        }
        if (StrUtil.isNotBlank(eastAsiaFont)) {
            run.setFontFamily(eastAsiaFont, XWPFRun.FontCharRange.eastAsia);
        }
        // 2. 字號、粗斜體、下劃線、刪除線、上下標
        Double fontSize = ts.getDouble("fs");
        if (fontSize != null && fontSize > 0) {
            run.setFontSize(fontSize);
        }
        if (ts.getIntValue("bl") == 1) {
            run.setBold(true);
        }
        if (ts.getIntValue("it") == 1) {
            run.setItalic(true);
        }
        if (decorated(ts, "ul")) {
            run.setUnderline(UnderlinePatterns.SINGLE);
        }
        if (decorated(ts, "st")) {
            run.setStrikeThrough(true);
        }
        int va = ts.getIntValue("va");
        if (va == 2 || va == 3) {
            run.setVerticalAlignment(va == 2 ? "subscript" : "superscript");
        }
        // 3. 顏色、底色
        String color = hexColor(ts.getJSONObject("cl"));
        if (color != null) {
            run.setColor(color);
        }
        String background = hexColor(ts.getJSONObject("bg"));
        if (background != null) {
            CTRPr rPr = run.getCTR().isSetRPr() ? run.getCTR().getRPr() : run.getCTR().addNewRPr();
            CTShd shd = rPr.addNewShd();
            shd.setVal(STShd.CLEAR);
            shd.setColor("auto");
            shd.setFill(background);
        }
    }

    /**
     * 寫 run 的內容：文字、製表符、分頁符、圖片，按出現順序；其他結構字元不寫
     */
    private void writeRunContent(XWPFRun run, AjWordDocBody body, int start, int end) {
        StringBuilder text = new StringBuilder();
        for (int i = start; i < end; i++) {
            AjWordDocBody.Ch ch = body.chars.get(i);
            if (ch.c >= ' ') {
                text.append(ch.c);
                continue;
            }
            if (ch.c != TAB && ch.c != PAGE_BREAK && ch.c != CUSTOM_BLOCK) {
                continue;
            }
            // 先寫之前的文字（w:t），再寫製表符、分頁符、圖片，保持順序
            flushText(run, text);
            if (ch.c == TAB) {
                run.addTab();
            } else if (ch.c == PAGE_BREAK && ch.softPageBreak) {
                // 排版記錄的軟分頁（renderedPageBreaks）：寫成 w:lastRenderedPageBreak，不是使用者插入的分頁符
                run.getCTR().addNewLastRenderedPageBreak();
            } else if (ch.c == PAGE_BREAK) {
                run.addBreak(BreakType.PAGE);
            } else {
                writePicture(run, ch.customBlock);
            }
        }
        flushText(run, text);
    }

    private static void flushText(XWPFRun run, StringBuilder text) {
        if (text.length() == 0) {
            return;
        }
        run.setText(text.toString(), run.getCTR().sizeOfTArray());
        text.setLength(0);
    }

    private void writeTable(XWPFTable table, AjWordDocBody body, int tableStart, int tableEnd) {
        JSONObject definition = tableSource.getJSONObject(body.chars.get(tableStart).tableId);
        definition = definition != null ? definition : new JSONObject();
        List<int[]> rows = body.rows(tableStart);
        JSONArray rowDefinitions = definition.getJSONArray("tableRows") != null ? definition.getJSONArray("tableRows") : new JSONArray();
        // 1. 列寬：取 tableColumns，沒有時按行裡最多的單元格數平分 460 磅（同 yudao-univer）
        int columnCount = 0;
        for (int[] row : rows) {
            columnCount = Math.max(columnCount, body.cells(row[0]).size());
        }
        List<JSONObject> columns = objects(definition, "tableColumns");
        columnCount = Math.max(Math.max(1, columnCount), columns.size());
        int[] columnTwips = new int[columnCount];
        for (int c = 0; c < columnCount; c++) {
            Double width = c < columns.size() ? points(columns.get(c).getJSONObject("size") != null
                    ? columns.get(c).getJSONObject("size").getJSONObject("width") : null) : null;
            columnTwips[c] = Math.max(1, twips(width != null ? width : 460.0 / columnCount));
        }
        // 2. 表格屬性：總寬、固定佈局、對齊、預設邊框
        CTTblPr tblPr = table.getCTTbl().getTblPr() != null ? table.getCTTbl().getTblPr() : table.getCTTbl().addNewTblPr();
        CTTblWidth tblWidth = tblPr.isSetTblW() ? tblPr.getTblW() : tblPr.addNewTblW();
        tblWidth.setType(STTblWidth.DXA);
        tblWidth.setW(BigInteger.valueOf(Arrays.stream(columnTwips).asLongStream().sum()));
        (tblPr.isSetTblLayout() ? tblPr.getTblLayout() : tblPr.addNewTblLayout()).setType(STTblLayoutType.FIXED);
        Integer align = definition.getInteger("align");
        if (align != null && align > 0) {
            (tblPr.isSetJc() ? tblPr.getJc() : tblPr.addNewJc()).setVal(align == 1 ? STJcTable.CENTER : STJcTable.END);
        }
        writeTableBorders(tblPr, definition);
        CTTblGrid grid = table.getCTTbl().getTblGrid() != null ? table.getCTTbl().getTblGrid() : table.getCTTbl().addNewTblGrid();
        while (grid.sizeOfGridColArray() > 0) {
            grid.removeGridCol(0);
        }
        for (int width : columnTwips) {
            grid.addNewGridCol().setW(BigInteger.valueOf(width));
        }
        // 3. 逐行寫
        for (int r = 0; r < rows.size(); r++) {
            JSONObject rowDefinition = r < rowDefinitions.size() ? rowDefinitions.getJSONObject(r) : new JSONObject();
            writeRow(table.insertNewTableRow(r), body, rows.get(r)[0], rowDefinitions, r, rowDefinition, columnTwips);
        }
        if (rows.isEmpty()) { // 空表格 Word 打不開：補一個空單元格
            table.insertNewTableRow(0).createCell();
        }
    }

    private void writeRow(XWPFTableRow row, AjWordDocBody body, int rowStart, JSONArray rowDefinitions, int rowIndex,
                          JSONObject rowDefinition, int[] columnTwips) {
        // 1. 行屬性：行高、跨頁重複表頭、不跨頁
        JSONObject height = rowDefinition.getJSONObject("trHeight");
        Double heightPoints = height != null ? points(height.getJSONObject("val")) : null;
        if (heightPoints != null && heightPoints > 0) {
            row.setHeight(twips(heightPoints));
            row.setHeightRule(height.getIntValue("hRule") == 2 ? TableRowHeightRule.EXACT : TableRowHeightRule.AT_LEAST);
        }
        if (rowDefinition.getIntValue("repeatHeaderRow") == 1) {
            row.setRepeatHeader(true);
        }
        if (rowDefinition.getIntValue("cantSplit") == 1) {
            row.setCantSplitRow(true);
        }
        // 2. 單元格：被左邊合併覆蓋的不寫；被上面合併覆蓋的寫成 vMerge 續格
        List<int[]> cells = body.cells(rowStart);
        List<JSONObject> cellDefinitions = objects(rowDefinition, "tableCells");
        for (int c = 0; c < cells.size(); c++) {
            JSONObject cellDefinition = c < cellDefinitions.size() ? cellDefinitions.get(c) : new JSONObject();
            int columnSpan = cellDefinition.getInteger("columnSpan") != null ? cellDefinition.getIntValue("columnSpan") : 1;
            int rowSpan = cellDefinition.getInteger("rowSpan") != null ? cellDefinition.getIntValue("rowSpan") : 1;
            if (columnSpan == 0) {
                continue;
            }
            if (rowSpan == 0) { // 續格的跨列數同合併區域
                columnSpan = Math.max(1, masterColumnSpan(rowDefinitions, rowIndex, c));
            }
            XWPFTableCell cell = row.createCell();
            writeCellProperties(cell, cellDefinition, c, columnSpan, rowSpan, columnTwips);
            if (rowSpan != 0) {
                List<XWPFParagraph> reusable = new ArrayList<>(cell.getParagraphs());
                writeBlocks(container(cell::addParagraph, () -> {
                    XWPFTable nested = new XWPFTable(cell.getCTTc().addNewTbl(), cell, false);
                    cell.insertTable(cell.getTables().size(), nested);
                    return nested;
                }, reusable), body, cells.get(c)[0] + 1, cells.get(c)[1]);
            }
            // 單元格的最後必須是段落
            List<IBodyElement> elements = cell.getBodyElements();
            if (elements.isEmpty() || elements.get(elements.size() - 1).getElementType() != BodyElementType.PARAGRAPH) {
                cell.addParagraph();
            }
        }
    }

    private void writeCellProperties(XWPFTableCell cell, JSONObject definition, int column, int columnSpan, int rowSpan,
                                     int[] columnTwips) {
        CTTcPr tcPr = cell.getCTTc().isSetTcPr() ? cell.getCTTc().getTcPr() : cell.getCTTc().addNewTcPr();
        // 1. 寬度、合併
        long width = 0;
        for (int k = column; k < Math.min(columnTwips.length, column + columnSpan); k++) {
            width += columnTwips[k];
        }
        CTTblWidth tcWidth = tcPr.addNewTcW();
        tcWidth.setType(STTblWidth.DXA);
        tcWidth.setW(BigInteger.valueOf(Math.max(1, width)));
        if (columnSpan > 1) {
            tcPr.addNewGridSpan().setVal(BigInteger.valueOf(columnSpan));
        }
        if (rowSpan > 1 || rowSpan == 0) {
            tcPr.addNewVMerge().setVal(rowSpan > 1 ? STMerge.RESTART : STMerge.CONTINUE);
        }
        // 2. 背景、垂直對齊
        String background = hexColor(definition.getJSONObject("backgroundColor"));
        if (background != null) {
            cell.setColor(background);
        }
        int vAlign = definition.getIntValue("vAlign");
        if (vAlign >= 2 && vAlign <= 4) {
            cell.setVerticalAlignment(vAlign == 2 ? XWPFTableCell.XWPFVertAlign.TOP
                    : vAlign == 3 ? XWPFTableCell.XWPFVertAlign.CENTER : XWPFTableCell.XWPFVertAlign.BOTTOM);
        }
        // 3. 邊框
        if (definition.containsKey("borderTop") || definition.containsKey("borderBottom")
                || definition.containsKey("borderLeft") || definition.containsKey("borderRight")) {
            // 只寫宣告瞭的方向，其餘沿用表格預設邊框
            CTTcBorders borders = tcPr.addNewTcBorders();
            if (definition.containsKey("borderTop")) {
                writeBorder(borders.addNewTop(), definition.getJSONObject("borderTop"));
            }
            if (definition.containsKey("borderLeft")) {
                writeBorder(borders.addNewLeft(), definition.getJSONObject("borderLeft"));
            }
            if (definition.containsKey("borderBottom")) {
                writeBorder(borders.addNewBottom(), definition.getJSONObject("borderBottom"));
            }
            if (definition.containsKey("borderRight")) {
                writeBorder(borders.addNewRight(), definition.getJSONObject("borderRight"));
            }
        }
        // 4. 內邊距
        JSONObject margin = definition.getJSONObject("margin");
        if (margin != null) {
            CTTcMar tcMar = tcPr.addNewTcMar();
            writeMargin(tcMar.addNewTop(), margin.getJSONObject("top"));
            writeMargin(tcMar.addNewBottom(), margin.getJSONObject("bottom"));
            writeMargin(tcMar.addNewLeft(), margin.getJSONObject("start"));
            writeMargin(tcMar.addNewRight(), margin.getJSONObject("end"));
        }
    }

    /**
     * 表格預設邊框：有 borderDefaults 時按它寫，沒有時寫細線網格（同 yudao-univer 的 exportDocxBytes）；單元格宣告的邊框覆蓋它。
     * 每邊只寫一項：先去掉 POI 建表時自帶的黑色網格
     */
    private static void writeTableBorders(CTTblPr tblPr, JSONObject definition) {
        JSONObject defaults = definition.getJSONObject("borderDefaults");
        if (tblPr.isSetTblBorders()) {
            tblPr.unsetTblBorders();
        }
        CTTblBorders borders = tblPr.addNewTblBorders();
        JSONObject fallback = defaults != null ? null : new JSONObject().fluentPut("color", new JSONObject().fluentPut("rgb", "#" + DEFAULT_BORDER_COLOR))
                .fluentPut("width", new JSONObject().fluentPut("v", 0.5));
        writeBorder(borders.addNewTop(), defaults != null ? defaults.getJSONObject("top") : fallback);
        writeBorder(borders.addNewLeft(), defaults != null ? defaults.getJSONObject("left") : fallback);
        writeBorder(borders.addNewBottom(), defaults != null ? defaults.getJSONObject("bottom") : fallback);
        writeBorder(borders.addNewRight(), defaults != null ? defaults.getJSONObject("right") : fallback);
        writeBorder(borders.addNewInsideH(), defaults != null ? defaults.getJSONObject("insideHorizontal") : fallback);
        writeBorder(borders.addNewInsideV(), defaults != null ? defaults.getJSONObject("insideVertical") : fallback);
    }

    /**
     * 邊框：ITableCellBorder 的顏色、寬度（磅，w:sz 為八分之一磅）、線型（1 實線、2 點線、3 虛線）；為 null 時無邊框
     */
    private static void writeBorder(CTBorder border, JSONObject definition) {
        if (definition == null) {
            border.setVal(STBorder.NIL);
            return;
        }
        Double width = points(definition.getJSONObject("width"));
        if (width != null && width <= 0) {
            border.setVal(STBorder.NIL);
            return;
        }
        int dash = definition.getIntValue("dashStyle");
        border.setVal(dash == 2 ? STBorder.DOTTED : dash == 3 ? STBorder.DASHED : STBorder.SINGLE);
        border.setSz(BigInteger.valueOf(Math.max(2, Math.round((width != null ? width : 0.5) * 8))));
        border.setSpace(BigInteger.ZERO);
        String color = hexColor(definition.getJSONObject("color"));
        border.setColor(color != null ? color : "auto");
    }

    private static void writeMargin(CTTblWidth width, JSONObject value) {
        Double points = points(value);
        width.setType(STTblWidth.DXA);
        width.setW(BigInteger.valueOf(points != null ? Math.max(0, twips(points)) : 0));
    }

    /**
     * 續格所在合併區域的跨列數：往上找同一列 rowSpan 大於 1 的起始格
     */
    private static int masterColumnSpan(JSONArray rowDefinitions, int rowIndex, int column) {
        for (int r = rowIndex - 1; r >= 0; r--) {
            List<JSONObject> cells = objects(rowDefinitions.getJSONObject(r), "tableCells");
            if (column < cells.size() && cells.get(column).getIntValue("rowSpan") > 1) {
                Integer span = cells.get(column).getInteger("columnSpan");
                return span != null ? span : 1;
            }
        }
        return 1;
    }

    // ========== 圖片 ==========

    private void writePicture(XWPFRun run, JSONObject block) {
        // 1. 圖片內容：data URI 直接解碼，地址經 imageLoader 讀取
        JSONObject drawing = block != null ? drawings.getJSONObject(block.getString("blockId")) : null;
        String source = drawing != null ? StrUtil.blankToDefault(drawing.getString("source"), drawing.getString("imageSource")) : null;
        if (StrUtil.isBlank(source)) {
            return;
        }
        byte[] content;
        PictureType type;
        Matcher matcher = DATA_URI.matcher(source.trim());
        if (matcher.matches()) {
            type = pictureType(matcher.group(1));
            content = type != null ? decodedImages.computeIfAbsent(source, key -> Base64.decode(matcher.group(2).replaceAll("\\s", ""))) : null;
        } else {
            // 同一地址（如明細行裡重複的圖片）在本次匯出內只讀一次
            if (!loadedImages.containsKey(source)) {
                loadedImages.put(source, imageLoader != null ? imageLoader.apply(source) : null);
            }
            content = loadedImages.get(source);
            type = content != null ? detectPictureType(content) : null;
        }
        if (content == null || type == null) {
            return;
        }
        // 2. 大小：docTransform.size，單位磅
        JSONObject size = drawing.getJSONObject("docTransform") != null ? drawing.getJSONObject("docTransform").getJSONObject("size") : null;
        double width = size != null && size.getDouble("width") != null ? size.getDouble("width") : DEFAULT_IMAGE_WIDTH;
        double height = size != null && size.getDouble("height") != null ? size.getDouble("height") : DEFAULT_IMAGE_HEIGHT;
        try {
            XWPFPicture picture = run.addPicture(new ByteArrayInputStream(content), type, "image" + (pictureSequence + 1),
                    Units.toEMU(Math.max(1, width)), Units.toEMU(Math.max(1, height)));
            CTInline inline = run.getCTR().getDrawingArray(run.getCTR().sizeOfDrawingArray() - 1).getInlineArray(0);
            inline.getDocPr().setId(++pictureSequence); // 文件內唯一
            if (picture.getCTPicture().getNvPicPr() != null) {
                picture.getCTPicture().getNvPicPr().getCNvPr().setId(pictureSequence);
            }
        } catch (InvalidFormatException | IOException ex) {
            throw new IllegalStateException("寫入圖片失敗：" + ex.getMessage(), ex);
        }
    }

    private static PictureType pictureType(String subtype) {
        switch (subtype.toLowerCase(Locale.ROOT)) {
            case "png":
                return PictureType.PNG;
            case "jpg":
            case "jpeg":
                return PictureType.JPEG;
            case "gif":
                return PictureType.GIF;
            case "bmp":
                return PictureType.BMP;
            default:
                return null;
        }
    }

    /**
     * 按檔案頭識別地址圖片的格式
     */
    private static PictureType detectPictureType(byte[] content) {
        if (content.length >= 8 && (content[0] & 0xFF) == 0x89 && content[1] == 'P' && content[2] == 'N' && content[3] == 'G') {
            return PictureType.PNG;
        }
        if (content.length >= 3 && (content[0] & 0xFF) == 0xFF && (content[1] & 0xFF) == 0xD8) {
            return PictureType.JPEG;
        }
        if (content.length >= 4 && content[0] == 'G' && content[1] == 'I' && content[2] == 'F') {
            return PictureType.GIF;
        }
        if (content.length >= 2 && content[0] == 'B' && content[1] == 'M') {
            return PictureType.BMP;
        }
        return null;
    }

    // ========== 頁首頁尾、頁面 ==========

    /**
     * @param idKey documentStyle 裡的頁首、頁尾編號；預設頁首頁尾沒有編號時取第一個（同瀏覽器匯出）
     */
    private void writeHeaderFooter(JSONObject documentStyle, String idKey, String storiesKey, HeaderFooterType type, boolean header) {
        JSONObject stories = snapshot.getJSONObject(storiesKey);
        if (stories == null || stories.isEmpty()) {
            return;
        }
        String id = documentStyle.getString(idKey);
        Object story = id != null ? stories.get(id) : type == HeaderFooterType.DEFAULT ? stories.values().iterator().next() : null;
        if (!(story instanceof JSONObject) || !(((JSONObject) story).get("body") instanceof JSONObject)) {
            return;
        }
        XWPFHeaderFooter target = header ? document.createHeader(type) : document.createFooter(type);
        AjWordDocBody body = AjWordDocBody.parse(((JSONObject) story).getJSONObject("body"));
        writeBlocks(container(target::createParagraph, () -> {
            XWPFTable table = target.createTable(1, 1);
            table.removeRow(0);
            return table;
        }, new ArrayList<>(target.getParagraphs())), body, 0, body.length());
        if (target.getParagraphs().isEmpty()) {
            target.createParagraph();
        }
    }

    private void writeSection(JSONObject documentStyle) {
        CTBody ctBody = document.getDocument().getBody();
        CTSectPr sectPr = ctBody.isSetSectPr() ? ctBody.getSectPr() : ctBody.addNewSectPr();
        // 1. 紙張、方向：pageOrient 為 1 或寬大於高時橫向
        JSONObject pageSize = documentStyle.getJSONObject("pageSize");
        double width = pageSize != null && pageSize.getDouble("width") != null ? pageSize.getDouble("width") : DEFAULT_PAGE_WIDTH;
        double height = pageSize != null && pageSize.getDouble("height") != null ? pageSize.getDouble("height") : DEFAULT_PAGE_HEIGHT;
        boolean landscape = documentStyle.getIntValue("pageOrient") == 1 || width > height;
        CTPageSz pgSz = sectPr.isSetPgSz() ? sectPr.getPgSz() : sectPr.addNewPgSz();
        pgSz.setW(BigInteger.valueOf(twips(landscape ? Math.max(width, height) : Math.min(width, height))));
        pgSz.setH(BigInteger.valueOf(twips(landscape ? Math.min(width, height) : Math.max(width, height))));
        if (landscape) {
            pgSz.setOrient(STPageOrientation.LANDSCAPE);
        }
        // 2. 頁邊距、頁首頁尾距離
        CTPageMar pgMar = sectPr.isSetPgMar() ? sectPr.getPgMar() : sectPr.addNewPgMar();
        pgMar.setTop(BigInteger.valueOf(twips(number(documentStyle, "marginTop", DEFAULT_MARGIN_TOP))));
        pgMar.setBottom(BigInteger.valueOf(twips(number(documentStyle, "marginBottom", DEFAULT_MARGIN_BOTTOM))));
        pgMar.setLeft(BigInteger.valueOf(twips(number(documentStyle, "marginLeft", DEFAULT_MARGIN_LEFT))));
        pgMar.setRight(BigInteger.valueOf(twips(number(documentStyle, "marginRight", DEFAULT_MARGIN_RIGHT))));
        pgMar.setHeader(BigInteger.valueOf(twips(number(documentStyle, "marginHeader", DEFAULT_MARGIN_HEADER))));
        pgMar.setFooter(BigInteger.valueOf(twips(number(documentStyle, "marginFooter", DEFAULT_MARGIN_HEADER))));
        // 3. 首頁不同
        if (documentStyle.getIntValue("useFirstPageHeaderFooter") == 1 && !sectPr.isSetTitlePg()) {
            sectPr.addNewTitlePg();
        }
    }

    // ========== 列表 ==========

    /**
     * listId 對應的編號：每個 listId 單獨編號（各自從 1 開始）；BULLET_LIST 係為專案符號，其餘為多級編號
     */
    private BigInteger numId(String listId, String listType) {
        BigInteger numId = numIds.get(listId);
        if (numId != null) {
            return numId;
        }
        XWPFNumbering numbering = document.getNumbering() != null ? document.getNumbering() : document.createNumbering();
        boolean bullet = listType.startsWith("BULLET") || listType.startsWith("CHECK");
        if (bullet && bulletAbstractNumId == null) {
            bulletAbstractNumId = numbering.addAbstractNum(new XWPFAbstractNum(buildAbstractNum(true), numbering));
        } else if (!bullet && orderAbstractNumId == null) {
            orderAbstractNumId = numbering.addAbstractNum(new XWPFAbstractNum(buildAbstractNum(false), numbering));
        }
        numId = numbering.addNum(bullet ? bulletAbstractNumId : orderAbstractNumId);
        numIds.put(listId, numId);
        return numId;
    }

    /**
     * 九級列表：專案符號 ●○■ 迴圈，編號 1. a. i. 迴圈，同 Univer 的 BULLET_LIST、ORDER_LIST 預設
     */
    private static CTAbstractNum buildAbstractNum(boolean bullet) {
        String[] bullets = {"●", "○", "■"};
        STNumberFormat.Enum[] formats = {STNumberFormat.DECIMAL, STNumberFormat.LOWER_LETTER, STNumberFormat.LOWER_ROMAN};
        CTAbstractNum abstractNum = CTAbstractNum.Factory.newInstance();
        abstractNum.setAbstractNumId(BigInteger.ZERO); // addAbstractNum 重新分配
        for (int level = 0; level < 9; level++) {
            CTLvl lvl = abstractNum.addNewLvl();
            lvl.setIlvl(BigInteger.valueOf(level));
            lvl.addNewStart().setVal(BigInteger.ONE);
            lvl.addNewNumFmt().setVal(bullet ? STNumberFormat.BULLET : formats[level % 3]);
            lvl.addNewLvlText().setVal(bullet ? bullets[level % 3] : "%" + (level + 1) + ".");
            lvl.addNewLvlJc().setVal(STJc.LEFT);
            CTInd ind = lvl.addNewPPr().addNewInd();
            ind.setLeft(BigInteger.valueOf(420L * (level + 1)));
            ind.setHanging(BigInteger.valueOf(420));
        }
        return abstractNum;
    }

    // ========== 工具 ==========

    /**
     * [start, end) 裡有沒有可見內容：文字、製表符、分頁符、圖片塊（只有段落結束符等結構字元時為 false）
     */
    private static boolean hasContent(AjWordDocBody body, int start, int end) {
        for (int i = start; i < end; i++) {
            char c = body.chars.get(i).c;
            if (c >= ' ' || c == TAB || c == PAGE_BREAK || c == CUSTOM_BLOCK) {
                return true;
            }
        }
        return false;
    }

    private static boolean isInlineSpecial(char c) {
        return c == CUSTOM_BLOCK;
    }

    /**
     * 從表格開始符起找配對的表格結束符（巢狀表格按層數配對），找不到時取 end - 1
     */
    private static int findTableEnd(AjWordDocBody body, int tableStart, int end) {
        int depth = 0;
        for (int i = tableStart; i < end; i++) {
            char c = body.chars.get(i).c;
            if (c == TABLE_START) {
                depth++;
            } else if (c == TABLE_END && --depth == 0) {
                return i;
            }
        }
        return end - 1;
    }

    /**
     * 段落裡每個字元所在超連結的地址：customRanges 裡 rangeType 為 0（HYPERLINK）、properties.url 為安全地址（見 AjWordDocBody#isSafeLink），
     * 巢狀時取最內層；一次掃描
     */
    private static String[] hyperlinks(AjWordDocBody body, int start, int end) {
        String[] urls = new String[Math.max(0, end - start)];
        Deque<JSONObject> open = new ArrayDeque<>();
        for (int i = start; i < end; i++) {
            AjWordDocBody.Ch ch = body.chars.get(i);
            if (ch.rangeStarts != null) {
                for (JSONObject range : ch.rangeStarts) {
                    if (range.getIntValue("rangeType", -1) == 0) {
                        open.push(range);
                    }
                }
            }
            for (JSONObject range : open) {
                JSONObject properties = range.getJSONObject("properties");
                String url = properties != null ? StrUtil.trim(properties.getString("url")) : null;
                if (AjWordDocBody.isSafeLink(url)) {
                    urls[i - start] = url;
                    break;
                }
            }
            if (ch.rangeEnds != null && !open.isEmpty()) {
                for (JSONObject range : ch.rangeEnds) {
                    open.removeIf(item -> item == range);
                }
            }
        }
        return urls;
    }

    /**
     * 文字樣式裡的下劃線、刪除線等裝飾（key 對應的物件 s 為 1）是否開啟
     */
    private static boolean decorated(JSONObject ts, String key) {
        JSONObject decoration = ts.getJSONObject(key);
        return decoration != null && decoration.getIntValue("s") == 1;
    }

    private static ParagraphAlignment alignment(Integer horizontalAlign) {
        if (horizontalAlign == null) {
            return null;
        }
        switch (horizontalAlign) {
            case 1:
                return ParagraphAlignment.LEFT;
            case 2:
                return ParagraphAlignment.CENTER;
            case 3:
                return ParagraphAlignment.RIGHT;
            case 4:
            case 5:
                return ParagraphAlignment.BOTH;
            case 6:
                return ParagraphAlignment.DISTRIBUTE;
            default:
                return null;
        }
    }

    /**
     * IColorStyle 的 rgb 轉成 docx 的 RRGGBB：支援 #RRGGBB、#RGB、rgb(r, g, b)
     */
    static String hexColor(JSONObject color) {
        String rgb = color != null ? StrUtil.trim(color.getString("rgb")) : null;
        if (StrUtil.isEmpty(rgb)) {
            return null;
        }
        Matcher matcher = RGB.matcher(rgb);
        if (matcher.matches()) {
            return String.format("%02X%02X%02X", Math.min(255, Integer.parseInt(matcher.group(1))),
                    Math.min(255, Integer.parseInt(matcher.group(2))), Math.min(255, Integer.parseInt(matcher.group(3))));
        }
        String hex = rgb.startsWith("#") ? rgb.substring(1) : rgb;
        if (hex.matches("[0-9a-fA-F]{6}")) {
            return hex.toUpperCase(Locale.ROOT);
        }
        if (hex.matches("[0-9a-fA-F]{3}")) {
            StringBuilder sb = new StringBuilder();
            for (char c : hex.toCharArray()) {
                sb.append(c).append(c);
            }
            return sb.toString().toUpperCase(Locale.ROOT);
        }
        return null;
    }

    /**
     * INumberUnit 換算成磅：u 為 3（畫素）時乘 0.75，為 2（字元）時按 11 磅一個字，其餘按磅
     */
    static Double points(JSONObject unit) {
        if (unit == null || unit.getDouble("v") == null) {
            return null;
        }
        double v = unit.getDouble("v");
        int u = unit.getIntValue("u");
        return u == 3 ? v * 0.75 : u == 2 ? v * 11 : v;
    }

    static int twips(double points) {
        return (int) Math.round(points * 20);
    }

    private static double number(JSONObject object, String key, double defaultValue) {
        Double value = object.getDouble(key);
        return value != null ? value : defaultValue;
    }

}
