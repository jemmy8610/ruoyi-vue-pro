package cn.iocoder.yudao.module.report.framework.ajreport.core.word;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfFont;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfFontLoader;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfSystemFontFinder;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFontDescriptor;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import org.apache.pdfbox.util.Matrix;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordDocBody.*;

/**
 * 用 PDFBox 把 Univer 文件快照（IDocumentData，{@link AjWordSnapshotFiller} 填好資料的預覽快照）排版成 PDF，供列印
 *
 * 芋道新增（D09 列印載體）：與 docx 匯出用同一份快照，字型由服務端控制（{@link AjPdfFontLoader}，同 Excel 匯出 PDF），
 * 列印結果不依賴瀏覽器字型。只做列印載體，不做套打設計。支援項同計劃「DOCX 往返」對照表的「支援」行：
 * 1. 段落：對齊（左、中、右、兩端）、段前段後、行距（倍數、最小值、固定值）、左右縮排、首行縮排、懸掛、段前分頁；
 *    標題樣式（namedStyleType）的字號、粗體、顏色同 {@link AjWordDocxWriter}；列表的專案符號 ●○■、編號 1. a. i.（每個 listId 單獨計數）
 * 2. 文字：字號、粗體（描邊模擬）、斜體（傾斜模擬）、下劃線、刪除線、顏色、底色、上下標；製表符按 36 磅的預設製表位；
 *    中文按字、西文按詞換行；文字是真實文字（可選中、可搜尋）
 * 3. 分頁：按頁面可用高度自動分頁；硬分頁符另起一頁（分頁符前面沒有內容時不留空行，連續的分頁符之間留空白頁）；
 *    排版記錄的軟分頁（renderedPageBreaks）不分頁，由本類重新分頁
 * 4. 表格：列寬（tableColumns，超出可用寬度時等比縮小）、對齊、行高（最小值、固定值）、跨列、跨行、背景、垂直對齊、四邊邊框、內邊距；
 *    沒有邊框設定的表格畫 0.5 磅細線網格（同 docx 匯出）；相鄰兩格共用的邊只畫一次，單元格宣告的邊框優先於表格預設，
 *    兩邊都宣告時取寬的。按行分頁，跨行合併的幾行儘量放在同一頁，放不下一頁時按行拆開；單行放不下一頁時切成幾段續到下一頁，
 *    儘量切在單元格里的兩行文字之間；跨頁時重複表頭行（repeatHeaderRow，從第一行起連續的幾行）；單元格里的多個段落、巢狀表格
 * 5. 圖片：customBlocks 對應 drawings 的圖片，按行內圖片排版，大小取 docTransform.size，超出所在行的可用寬度、
 *    正文可用高度（扣除頁首頁尾）時等比縮小；來源為 data URI 時直接解碼，為地址時經 imageLoader 讀取，讀不到或格式不支援時不畫
 * 6. 頁面：documentStyle 的紙張、方向、頁邊距、頁首頁尾距離；預設、首頁、偶數頁的頁首頁尾；頁首頁尾過高時正文順延
 *
 * 限制（不承諾）：
 * 1. 只用一種中文字型（AjPdfFontLoader 載入的），不區分宋體、黑體等字型名；粗體、斜體為模擬；字型裡沒有的字元用 ? 代替
 * 2. 頁碼等域沒有（快照裡只有目前文字）；超連結畫成文字，不可點選；與下段同頁、段中不分頁不處理
 * 3. 表格行切開續頁時，跨在切口上的巢狀表格、圖片會被切成兩半分在兩頁；行高為固定值、最小值且超過正文可用高度時按可用高度算，
 *    跨行合併的幾行都是固定行高時放不下的內容被裁掉；表頭行超過半頁時不重複；表頭行裡的跨行合併跨出表頭時，只重複合併之前的
 *    表頭行（都跨出時不重複）；正文裡比一頁還高的單行（如很大的固定行距）超出頁面；固定行距的行裡，圖片縮小到行高之內
 * 4. 分頁位置與瀏覽器預覽、Word 不一定相同（三處字型、排版各不相同），列印以本 PDF 為準
 * 5. 多節、分欄、腳註尾註、批註修訂、文字框、形狀等不支援項同 docx 匯出
 *
 * @author 芋道原始碼
 */
@Slf4j
public final class AjWordPdfWriter {

    /**
     * 預設紙張、頁邊距，單位磅：同 {@link AjWordDocxWriter}
     */
    private static final float DEFAULT_PAGE_WIDTH = 595.28f;
    private static final float DEFAULT_PAGE_HEIGHT = 841.89f;
    private static final float DEFAULT_MARGIN_TOP = 56;
    private static final float DEFAULT_MARGIN_BOTTOM = 56;
    private static final float DEFAULT_MARGIN_LEFT = 64;
    private static final float DEFAULT_MARGIN_RIGHT = 64;
    private static final float DEFAULT_MARGIN_HEADER = 36;
    /**
     * 預設字號，單位磅：同 docx 匯出的預設樣式（22 半磅）
     */
    private static final float DEFAULT_FONT_SIZE = 11;
    /**
     * 預設製表位間距，單位磅（Word 預設 0.5 英寸）
     */
    private static final float TAB_STOP = 36;
    /**
     * 列表每級的縮排、懸掛，單位磅：同 docx 匯出的 numbering（420 緹）
     */
    private static final float LIST_INDENT = 21;
    /**
     * 單元格沒有設定內邊距時的預設值，單位磅：左右同 Word 預設（0.08 英寸），上下留 1 磅
     */
    private static final float CELL_PADDING_HORIZONTAL = 5.4f;
    private static final float CELL_PADDING_VERTICAL = 1f;
    /**
     * 沒有列寬時整表的寬度，單位磅：同 docx 匯出
     */
    private static final float DEFAULT_TABLE_WIDTH = 460;
    /**
     * 圖片沒有大小時的預設值，單位磅：同 docx 匯出
     */
    private static final float DEFAULT_IMAGE_WIDTH = 140;
    private static final float DEFAULT_IMAGE_HEIGHT = 90;
    /**
     * 沒有邊框設定的表格用的網格線：顏色 CBD5E1、0.5 磅，同 docx 匯出
     */
    private static final Border DEFAULT_BORDER = new Border(new int[]{0xCB, 0xD5, 0xE1}, 0.5f, 1);

    /**
     * 標題樣式：namedStyleType → 字號（磅）、粗體、顏色，同 {@link AjWordDocxWriter} 的 NAMED_STYLES
     */
    private static final Object[][] NAMED_STYLES = {
            {2, 26f, true, null},
            {3, 15f, false, "999999"},
            {4, 20f, true, null},
            {5, 18f, true, null},
            {6, 16f, true, null},
            {7, 14f, true, null},
            {8, 12f, true, null},
    };
    /**
     * 專案符號列表各級的符號，超過三級時迴圈使用
     */
    private static final String[] BULLETS = {"●", "○", "■"};
    /**
     * 不能放在行首的標點（避頭）
     */
    private static final String NO_LINE_START = "，。、；：？！）」』】》〉〕〗’”…％,.;:?!)]}";

    /**
     * 圖片的 data URI：group(1) 為圖片格式（如 png），group(2) 為 base64 內容
     */
    private static final Pattern DATA_URI = Pattern.compile("^data:image/([a-zA-Z0-9+.-]+);base64,(.+)$", Pattern.DOTALL);

    private final JSONObject snapshot;
    private final Function<String, byte[]> imageLoader;
    private final PDDocument document;
    private final AjPdfFont font;
    private final JSONObject tableSource;
    private final JSONObject drawings;
    private final JSONObject documentStyle;
    /**
     * 字號為 1 時的上升、下降高度
     */
    private final float ascent;
    private final float descent;
    /**
     * 紙張、頁邊距
     */
    private float pageWidth;
    private float pageHeight;
    private float marginTop;
    private float marginBottom;
    private float marginLeft;
    private float marginRight;
    private float marginHeader;
    private float marginFooter;
    /**
     * 正文可用高度：各種頁（首頁、偶數頁、其餘）里扣除頁首頁尾後最小的；圖片、表格行高不超過它
     */
    private float bodyHeight;
    /**
     * 本次匯出讀過的圖片：key 為圖片地址或 data URI；讀不到、格式不支援的 value 為 null
     */
    private final Map<String, PDImageXObject> images = new HashMap<>();
    /**
     * 列表編號：listId → 各級目前的序號
     */
    private final Map<String, int[]> listCounters = new HashMap<>();
    /**
     * 頁首頁尾的版面：key 為 headers、footers 裡的編號
     */
    private final Map<String, List<Box>> stories = new HashMap<>();

    private AjWordPdfWriter(JSONObject snapshot, Function<String, byte[]> imageLoader, PDDocument document, AjPdfFont font) {
        this.snapshot = snapshot;
        this.imageLoader = imageLoader;
        this.document = document;
        this.font = font;
        this.tableSource = snapshot.getJSONObject("tableSource") != null ? snapshot.getJSONObject("tableSource") : new JSONObject();
        this.drawings = snapshot.getJSONObject("drawings") != null ? snapshot.getJSONObject("drawings") : new JSONObject();
        this.documentStyle = snapshot.getJSONObject("documentStyle") != null ? snapshot.getJSONObject("documentStyle") : new JSONObject();
        PDFontDescriptor descriptor = font.getFont().getFontDescriptor();
        float fontAscent = descriptor != null ? descriptor.getAscent() / 1000 : 0;
        float fontDescent = descriptor != null ? -descriptor.getDescent() / 1000 : 0;
        this.ascent = fontAscent > 0.5f && fontAscent < 1.5f ? fontAscent : 0.88f;
        this.descent = fontDescent > 0 && fontDescent < 0.6f ? fontDescent : 0.12f;
    }

    /**
     * 排版成 PDF
     *
     * @param snapshot       文件快照
     * @param imageLoader    按地址讀取圖片內容，讀不到時返回 null；可為 null（地址圖片都不畫）
     * @param configuredPath 配置的中文字型檔案路徑，可為空，見 {@link AjPdfFontLoader}
     * @param fontFinder     系統字型探測
     * @return PDF 檔案內容
     */
    public static byte[] write(JSONObject snapshot, Function<String, byte[]> imageLoader, String configuredPath,
                               AjPdfSystemFontFinder fontFinder) throws IOException {
        try (PDDocument document = new PDDocument()) {
            // 1. 載入並子集嵌入中文字型；字型資源要在文件儲存之後才關閉
            AjPdfFont font = AjPdfFontLoader.load(document, configuredPath, fontFinder);
            try {
                // 2. 排版、分頁、繪製，再儲存
                new AjWordPdfWriter(snapshot, imageLoader, document, font).render();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                document.save(out);
                return out.toByteArray();
            } finally {
                font.close();
            }
        }
    }

    /**
     * 排版並繪製：先定頁面和正文可用高度，再把正文排成行、表格，最後分頁、逐頁畫
     */
    private void render() throws IOException {
        // 1. 頁面：紙張、方向、頁邊距
        readPage();
        float contentWidth = Math.max(1, pageWidth - marginLeft - marginRight);
        // 頁首頁尾先排版（其中的圖片按頁邊距之間的高度縮小），再算正文可用高度
        bodyHeight = Math.max(1, pageHeight - marginTop - marginBottom);
        float minHeight = Float.MAX_VALUE;
        for (int pageNumber = 1; pageNumber <= 3; pageNumber++) {
            minHeight = Math.min(minHeight, bodyTop(pageNumber) - bodyBottom(pageNumber));
        }
        bodyHeight = Math.max(1, minHeight);
        // 2. 正文排版成可分頁的行、表格
        AjWordDocBody body = AjWordDocBody.parse(snapshot.getJSONObject("body"));
        List<Item> items = new ArrayList<>();
        visitBlocks(body, 0, body.length(), new BlockVisitor() {

            @Override
            public void paragraph(int start, int end, JSONObject definition) {
                ParagraphLayout layout = layoutParagraph(body, start, end, definition, contentWidth, true);
                if (layout.pageBreakBefore) {
                    items.add(new BreakItem(false));
                }
                for (int k = 0; k < layout.lines.size(); k++) {
                    Line line = layout.lines.get(k);
                    for (int b = 0; b < line.breaksBefore; b++) {
                        items.add(new BreakItem(true));
                    }
                    items.add(new LineItem(line, k == 0 ? layout.spaceAbove : 0, k == layout.lines.size() - 1 ? layout.spaceBelow : 0));
                    if (line.breakAfter) {
                        items.add(new BreakItem(true));
                    }
                }
            }

            @Override
            public void table(int tableStart, int tableEnd) {
                items.add(new TableItem(layoutTable(body, tableStart, contentWidth)));
            }

        });
        // 3. 分頁，再逐頁畫頁首、頁尾、正文
        List<List<Placed>> pages = paginate(items);
        for (int p = 0; p < pages.size(); p++) {
            drawPage(p + 1, pages.get(p), contentWidth);
        }
    }

    /**
     * 讀取 documentStyle 的紙張、方向、頁邊距、頁首頁尾距離，預設值同 docx 匯出
     */
    private void readPage() {
        JSONObject pageSize = documentStyle.getJSONObject("pageSize");
        float width = pageSize != null && pageSize.getFloat("width") != null && pageSize.getFloat("width") > 0
                ? pageSize.getFloat("width") : DEFAULT_PAGE_WIDTH;
        float height = pageSize != null && pageSize.getFloat("height") != null && pageSize.getFloat("height") > 0
                ? pageSize.getFloat("height") : DEFAULT_PAGE_HEIGHT;
        // pageOrient 為 1 或寬大於高時橫向，同 docx 匯出
        boolean landscape = documentStyle.getIntValue("pageOrient") == 1 || width > height;
        pageWidth = landscape ? Math.max(width, height) : Math.min(width, height);
        pageHeight = landscape ? Math.min(width, height) : Math.max(width, height);
        marginTop = number(documentStyle, "marginTop", DEFAULT_MARGIN_TOP);
        marginBottom = number(documentStyle, "marginBottom", DEFAULT_MARGIN_BOTTOM);
        marginLeft = number(documentStyle, "marginLeft", DEFAULT_MARGIN_LEFT);
        marginRight = number(documentStyle, "marginRight", DEFAULT_MARGIN_RIGHT);
        marginHeader = number(documentStyle, "marginHeader", DEFAULT_MARGIN_HEADER);
        marginFooter = number(documentStyle, "marginFooter", DEFAULT_MARGIN_HEADER);
    }

    // ========== 分頁 ==========

    /**
     * 按頁面可用高度把行、表格放到各頁：放不下另起一頁（頁上已有內容時）；表格按行組放，跨頁時先重複表頭行
     */
    private List<List<Placed>> paginate(List<Item> items) {
        Paginator paginator = new Paginator();
        boolean pendingBreak = false;
        for (Item item : items) {
            // 1. 分頁符：段前分頁在頁首時不再另起；分頁符之後的內容另起一頁，連續的硬分頁符之間各留一頁空白頁
            if (item instanceof BreakItem) {
                boolean hard = ((BreakItem) item).hard;
                if (hard && pendingBreak) {
                    paginator.newPage();
                }
                if (hard || !paginator.empty()) {
                    pendingBreak = true;
                }
                continue;
            }
            if (pendingBreak) {
                paginator.newPage();
                pendingBreak = false;
            }
            // 2. 段落的一行
            if (item instanceof LineItem) {
                paginator.place((LineItem) item);
                continue;
            }
            // 3. 表格：按行組放，換頁時重複表頭
            placeTable(paginator, ((TableItem) item).table);
        }
        return paginator.pages;
    }

    /**
     * 放一個表格：行組（跨行合併的幾行）放不下目前頁時另起一頁並重復表頭；新頁（含重複的表頭）也放不下時按行拆開續頁
     */
    private void placeTable(Paginator paginator, TableBox table) {
        for (int[] unit : table.units()) {
            float height = table.height(unit[0], unit[1]);
            if (paginator.overflow(height) && !paginator.empty()) {
                tablePage(paginator, table, unit[0]);
            }
            if (!paginator.overflow(height)) {
                paginator.place(new RowsBox(table, unit[0], unit[1]), table.offset);
                continue;
            }
            // 新頁也放不下：能放幾行放幾行，其餘續到下一頁；新頁上單行也放不下時切開
            boolean fresh = true;
            int row = unit[0];
            while (row <= unit[1]) {
                int end = row - 1;
                while (end < unit[1] && !paginator.overflow(table.height(row, end + 1))) {
                    end++;
                }
                if (end >= row) {
                    paginator.place(new RowsBox(table, row, end), table.offset);
                    row = end + 1;
                    fresh = false;
                } else if (!fresh) {
                    tablePage(paginator, table, row);
                    fresh = true;
                } else {
                    sliceRow(paginator, table, row);
                    row++;
                    fresh = false;
                }
            }
        }
    }

    /**
     * 表格續到新頁：要放的行在表頭之後時先重複表頭；表頭超過半頁時不重複，避免續頁只剩很小的空間
     */
    private void tablePage(Paginator paginator, TableBox table, int row) {
        paginator.newPage();
        if (table.headerRows > 0 && row >= table.headerRows
                && table.height(0, table.headerRows - 1) <= (paginator.y - paginator.bottom) / 2) {
            paginator.place(new RowsBox(table, 0, table.headerRows - 1), table.offset);
        }
    }

    /**
     * 比一頁還高的一行：切成幾段，每段放滿目前頁剩餘的高度（儘量切在文字行之間），其餘續到下一頁
     */
    private void sliceRow(Paginator paginator, TableBox table, int row) {
        float total = table.rowHeights[row];
        float skip = 0;
        while (true) {
            float available = paginator.y - paginator.bottom;
            if (total - skip <= available + 0.01f) {
                paginator.place(new RowsBox(table, row, row, skip, total - skip), table.offset);
                return;
            }
            float slice = table.cut(row, skip, Math.max(1, available));
            paginator.place(new RowsBox(table, row, row, skip, slice), table.offset);
            skip += slice;
            tablePage(paginator, table, row);
        }
    }

    /**
     * 第幾頁正文區域的頂部、底部：頁首頁尾超出頁邊距時，正文順延（同 Word）
     */
    private float bodyTop(int pageNumber) {
        return pageHeight - Math.max(marginTop, marginHeader + height(story(pageNumber, true)));
    }

    private float bodyBottom(int pageNumber) {
        return Math.max(marginBottom, marginFooter + height(story(pageNumber, false)));
    }

    /**
     * 分頁狀態
     */
    private final class Paginator {

        private final List<List<Placed>> pages = new ArrayList<>();
        /**
         * 目前頁剩餘區域的頂部、正文區域的底部
         */
        private float y;
        private float bottom;

        private Paginator() {
            newPage();
        }

        private void newPage() {
            pages.add(new ArrayList<>());
            int pageNumber = pages.size();
            y = bodyTop(pageNumber);
            bottom = bodyBottom(pageNumber);
        }

        private boolean empty() {
            return pages.get(pages.size() - 1).isEmpty();
        }

        private boolean overflow(float height) {
            return y - height < bottom - 0.01f;
        }

        private void place(LineItem item) {
            if (overflow(item.height()) && !empty()) {
                newPage();
            }
            place(item, 0);
        }

        private void place(Box box, float x) {
            List<Placed> page = pages.get(pages.size() - 1);
            // 同一表格緊接著的幾行：共用的橫線只由下面的畫（按上下兩格定），上面的不畫底邊
            if (box instanceof RowsBox && !page.isEmpty() && page.get(page.size() - 1).box instanceof RowsBox) {
                RowsBox previous = (RowsBox) page.get(page.size() - 1).box;
                RowsBox current = (RowsBox) box;
                if (previous.table == current.table && current.skip == 0 && previous.reachesEnd()) {
                    previous.bottomEdge = false;
                    current.aboveRow = previous.toRow;
                }
            }
            page.add(new Placed(box, x, y));
            y -= box.height();
        }

    }

    // ========== 繪製頁面 ==========

    private void drawPage(int pageNumber, List<Placed> placements, float contentWidth) throws IOException {
        PDPage page = new PDPage(new PDRectangle(pageWidth, pageHeight));
        document.addPage(page);
        try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
            // 1. 頁首：從頁首距離往下排
            float y = pageHeight - marginHeader;
            for (Box box : story(pageNumber, true)) {
                box.draw(cs, marginLeft, y);
                y -= box.height();
            }
            // 2. 頁尾：底部在頁尾距離處
            List<Box> footer = story(pageNumber, false);
            y = marginFooter + height(footer);
            for (Box box : footer) {
                box.draw(cs, marginLeft, y);
                y -= box.height();
            }
            // 3. 正文
            for (Placed placed : placements) {
                placed.box.draw(cs, marginLeft + placed.x, placed.yTop);
            }
        }
    }

    /**
     * 第幾頁用的頁首、頁尾：首頁不同時第一頁用首頁的，奇偶頁不同時偶數頁用偶數頁的，其餘用預設的；
     * 預設的沒有編號時取第一個（同 docx 匯出）
     */
    private List<Box> story(int pageNumber, boolean header) {
        String storiesKey = header ? "headers" : "footers";
        String type = header ? "Header" : "Footer";
        String idKey;
        if (documentStyle.getIntValue("useFirstPageHeaderFooter") == 1 && pageNumber == 1) {
            idKey = "firstPage" + type + "Id";
        } else if (documentStyle.getIntValue("evenAndOddHeaders") == 1 && pageNumber % 2 == 0) {
            idKey = "evenPage" + type + "Id";
        } else {
            idKey = "default" + type + "Id";
        }
        JSONObject storyMap = snapshot.getJSONObject(storiesKey);
        if (storyMap == null || storyMap.isEmpty()) {
            return Collections.emptyList();
        }
        String id = documentStyle.getString(idKey);
        Object story = id != null ? storyMap.get(id) : idKey.startsWith("default") ? storyMap.values().iterator().next() : null;
        if (!(story instanceof JSONObject) || !(((JSONObject) story).get("body") instanceof JSONObject)) {
            return Collections.emptyList();
        }
        String cacheKey = storiesKey + ":" + (id != null ? id : "");
        List<Box> boxes = stories.get(cacheKey);
        if (boxes == null) {
            AjWordDocBody body = AjWordDocBody.parse(((JSONObject) story).getJSONObject("body"));
            boxes = layoutBlocks(body, 0, body.length(), Math.max(1, pageWidth - marginLeft - marginRight));
            stories.put(cacheKey, boxes);
        }
        return boxes;
    }

    // ========== 塊：段落、表格 ==========

    private interface BlockVisitor {

        void paragraph(int start, int end, JSONObject definition);

        void table(int tableStart, int tableEnd);

    }

    /**
     * 按段落、表格遍歷 [start, end)，同 {@link AjWordDocxWriter} 的 writeBlocks；結尾沒有段落結束符的文字也算一段
     */
    private static void visitBlocks(AjWordDocBody body, int start, int end, BlockVisitor visitor) {
        int segment = start;
        int i = start;
        while (i < end) {
            char c = body.chars.get(i).c;
            if (c == TABLE_START) {
                if (hasContent(body, segment, i)) {
                    visitor.paragraph(segment, i, null);
                }
                int tableEnd = findTableEnd(body, i, end);
                visitor.table(i, tableEnd);
                i = tableEnd + 1;
                segment = i;
            } else if (c == PARAGRAPH) {
                visitor.paragraph(segment, i, body.chars.get(i).paragraph);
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
            visitor.paragraph(segment, end, null);
        }
    }

    /**
     * 不分頁的塊（單元格、頁首頁尾裡）：每個段落一個塊，表格整體一個塊
     */
    private List<Box> layoutBlocks(AjWordDocBody body, int start, int end, float width) {
        List<Box> boxes = new ArrayList<>();
        visitBlocks(body, start, end, new BlockVisitor() {

            @Override
            public void paragraph(int start, int end, JSONObject definition) {
                ParagraphLayout layout = layoutParagraph(body, start, end, definition, width, false);
                List<LineItem> lines = new ArrayList<>();
                for (int k = 0; k < layout.lines.size(); k++) {
                    lines.add(new LineItem(layout.lines.get(k), k == 0 ? layout.spaceAbove : 0,
                            k == layout.lines.size() - 1 ? layout.spaceBelow : 0));
                }
                boxes.add(new StackBox(lines));
            }

            @Override
            public void table(int tableStart, int tableEnd) {
                TableBox table = layoutTable(body, tableStart, width);
                boxes.add(new OffsetBox(new RowsBox(table, 0, table.rowHeights.length - 1), table.offset));
            }

        });
        return boxes;
    }

    private static float height(List<? extends Box> boxes) {
        float height = 0;
        for (Box box : boxes) {
            height += box.height();
        }
        return height;
    }

    /**
     * 從 yTop 起依次畫幾個塊裡與 [visibleBottom, visibleTop] 相交的部分：段落（StackBox）逐行判斷，
     * 巢狀表格逐行判斷，其餘整塊判斷；完全不可見的不寫進頁面
     */
    private static void drawVisible(PDPageContentStream cs, List<? extends Box> boxes, float x, float yTop,
                                    float visibleTop, float visibleBottom) throws IOException {
        float y = yTop;
        for (Box box : boxes) {
            float height = box.height();
            if (y > visibleBottom && y - height < visibleTop) {
                if (box instanceof StackBox) {
                    drawVisible(cs, ((StackBox) box).boxes, x, y, visibleTop, visibleBottom);
                } else if (box instanceof OffsetBox && ((OffsetBox) box).box instanceof RowsBox) {
                    RowsBox rows = (RowsBox) ((OffsetBox) box).box;
                    rows.table.drawVisibleRows(cs, x + ((OffsetBox) box).offset, y, rows, visibleTop, visibleBottom);
                } else {
                    box.draw(cs, x, y);
                }
            }
            y -= height;
        }
    }

    // ========== 段落 ==========

    /**
     * 段落排版結果
     */
    private static final class ParagraphLayout {

        private final List<Line> lines = new ArrayList<>();
        private float spaceAbove;
        private float spaceBelow;
        private boolean pageBreakBefore;

    }

    /**
     * 排版一個段落：樣式、列表符號，按寬度斷行
     *
     * @param definition 段落定義（paragraphs 裡的一項），可為 null
     * @param topLevel   是否正文頂層：只有頂層的分頁符、段前分頁生效，單元格、頁首頁尾裡的分頁符按換行處理
     */
    private ParagraphLayout layoutParagraph(AjWordDocBody body, int start, int end, JSONObject definition, float width,
                                            boolean topLevel) {
        JSONObject style = definition != null && definition.getJSONObject("paragraphStyle") != null
                ? definition.getJSONObject("paragraphStyle") : new JSONObject();
        ParagraphLayout layout = new ParagraphLayout();
        // 1. 段落格式：段前段後、縮排、段前分頁
        layout.spaceAbove = positive(AjWordDocxWriter.points(style.getJSONObject("spaceAbove")));
        layout.spaceBelow = positive(AjWordDocxWriter.points(style.getJSONObject("spaceBelow")));
        layout.pageBreakBefore = topLevel && style.getIntValue("pageBreakBefore") == 1;
        Integer namedStyleType = style.getInteger("namedStyleType");
        Map<JSONObject, Style> styles = new IdentityHashMap<>();
        Style markStyle = style(end < body.length() ? body.chars.get(end).run : null, namedStyleType, styles);
        float left = positive(AjWordDocxWriter.points(style.getJSONObject("indentStart")));
        float right = positive(AjWordDocxWriter.points(style.getJSONObject("indentEnd")));
        float firstLine = positive(AjWordDocxWriter.points(style.getJSONObject("indentFirstLine")));
        float hanging = positive(AjWordDocxWriter.points(style.getJSONObject("hanging")));
        // 2. 列表：沒有縮排時按層級縮排，符號畫在懸掛區
        JSONObject bullet = definition != null ? definition.getJSONObject("bullet") : null;
        Piece marker = null;
        if (bullet != null && StrUtil.isNotEmpty(bullet.getString("listId"))) {
            int level = Math.max(0, Math.min(8, bullet.getIntValue("nestingLevel")));
            if (!style.containsKey("indentStart")) {
                left = LIST_INDENT * (level + 1);
            }
            if (!style.containsKey("hanging")) {
                hanging = LIST_INDENT;
            }
            Style first = start < end ? style(body.chars.get(start).run, namedStyleType, styles) : markStyle;
            marker = textPiece(sanitize(listMarker(bullet, level)), first);
        }
        float firstOffset = marker != null ? left + firstLine : Math.max(0, left + firstLine - hanging);
        // 3. 文字切成片，再按寬度斷行
        List<Piece> pieces = pieces(body, start, end, namedStyleType, styles, topLevel);
        breakLines(layout, pieces, style, width, left, right, firstOffset, markStyle);
        if (marker != null && !layout.lines.isEmpty()) {
            Line line = layout.lines.get(0);
            line.marker = marker;
            line.markerX = Math.max(0, left - hanging);
            line.ascent = Math.max(line.ascent, marker.style.size * ascent);
        }
        return layout;
    }

    /**
     * 列表符號：專案符號 ●○■ 按層級迴圈；編號按層級為 1. a. i.，同一 listId 連續計數，進入上級時下級重新計數
     */
    private String listMarker(JSONObject bullet, int level) {
        String listType = StrUtil.nullToEmpty(bullet.getString("listType"));
        if (listType.startsWith("BULLET") || listType.startsWith("CHECK")) {
            return BULLETS[level % BULLETS.length];
        }
        int[] counters = listCounters.computeIfAbsent(bullet.getString("listId"), key -> new int[9]);
        counters[level]++;
        for (int k = level + 1; k < counters.length; k++) {
            counters[k] = 0;
        }
        int number = counters[level];
        switch (level % 3) {
            case 1:
                return letters(number) + ".";
            case 2:
                return roman(number) + ".";
            default:
                return number + ".";
        }
    }

    /**
     * 把段落裡的字元切成排版用的片：中文、全形字元每字一片，西文連續的非空白字元一片，空格、製表符、圖片各一片
     */
    private List<Piece> pieces(AjWordDocBody body, int start, int end, Integer namedStyleType, Map<JSONObject, Style> styles,
                               boolean topLevel) {
        List<Piece> pieces = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        Style wordStyle = null;
        for (int i = start; i < end; i++) {
            AjWordDocBody.Ch ch = body.chars.get(i);
            char c = ch.c;
            // 1. 結構字元：圖片、製表符、分頁符；其餘控制字元不畫
            if (c < ' ') {
                if (c != CUSTOM_BLOCK && c != TAB && c != PAGE_BREAK) {
                    continue;
                }
                if (c == PAGE_BREAK && ch.softPageBreak) { // 排版記錄的軟分頁：重新分頁，不當作分頁符
                    continue;
                }
                flushWord(pieces, word, wordStyle);
                Style style = style(ch.run, namedStyleType, styles);
                if (c == TAB) {
                    pieces.add(new Piece(PieceType.TAB, "", style, 0));
                } else if (c == PAGE_BREAK) {
                    pieces.add(new Piece(topLevel ? PieceType.PAGE_BREAK : PieceType.LINE_BREAK, "", style, 0));
                } else {
                    Piece image = imagePiece(ch.customBlock, style);
                    if (image != null) {
                        pieces.add(image);
                    }
                }
                continue;
            }
            // 2. 文字：代理對合成一個字元，字型裡沒有的字元換成 ?
            int codePoint = c;
            if (Character.isHighSurrogate(c) && i + 1 < end && Character.isLowSurrogate(body.chars.get(i + 1).c)) {
                codePoint = Character.toCodePoint(c, body.chars.get(i + 1).c);
                i++;
            }
            String text = sanitize(new String(Character.toChars(codePoint)));
            if (text.isEmpty()) {
                continue;
            }
            Style style = style(ch.run, namedStyleType, styles);
            if (codePoint == ' ' || codePoint == 0x3000) {
                flushWord(pieces, word, wordStyle);
                pieces.add(textPiece(text, style).type(PieceType.SPACE));
            } else if (codePoint >= 0x2E80) {
                flushWord(pieces, word, wordStyle);
                pieces.add(textPiece(text, style));
            } else {
                if (wordStyle != style) {
                    flushWord(pieces, word, wordStyle);
                }
                wordStyle = style;
                word.append(text);
            }
        }
        flushWord(pieces, word, wordStyle);
        return pieces;
    }

    private void flushWord(List<Piece> pieces, StringBuilder word, Style style) {
        if (word.length() > 0) {
            pieces.add(textPiece(word.toString(), style));
            word.setLength(0);
        }
    }

    /**
     * 斷行：放不下時換行（行尾空格不計寬度）；一個詞比整行還寬時按字拆開；製表符跳到下一個製表位；
     * 圖片超出正文可用高度時等比縮小，在行首仍放不下時按所在行的剩餘寬度等比縮小
     */
    private void breakLines(ParagraphLayout layout, List<Piece> pieces, JSONObject style, float width, float left, float right,
                            float firstOffset, Style markStyle) {
        Line line = new Line(firstOffset, Math.max(1, width - firstOffset - right));
        float lineWidth = Math.max(1, width - left - right);
        float imageHeight = imageMaxHeight(layout, style, markStyle);
        Deque<Piece> queue = new ArrayDeque<>(pieces);
        while (!queue.isEmpty()) {
            Piece piece = queue.poll();
            // 1. 換行、分頁、拆詞的軟換行：結束目前行；分頁符前面的行是空的時不留這個空行，分頁記在下一行之前
            //    （單獨一段的分頁符、段首的分頁符不在上一頁多出一個空行，列表符號隨文字到下一頁）
            if (piece.type == PieceType.PAGE_BREAK && line.pieces.isEmpty()) {
                line.breaksBefore++;
                continue;
            }
            if (piece.type == PieceType.LINE_BREAK || piece.type == PieceType.PAGE_BREAK || piece.type == PieceType.LINE_BREAK_SOFT) {
                line.breakAfter = piece.type == PieceType.PAGE_BREAK;
                finishLine(layout, line, style, markStyle, false);
                line = new Line(left, lineWidth);
                continue;
            }
            // 2. 製表符：寬度為到下一個製表位的距離；圖片：不超過正文可用高度
            if (piece.type == PieceType.TAB) {
                float position = line.offset + line.contentWidth;
                float stop = (float) (Math.floor(position / TAB_STOP) + 1) * TAB_STOP;
                piece = new Piece(PieceType.TAB, "", piece.style, stop - position);
            } else if (piece.type == PieceType.IMAGE) {
                piece = scaleImage(piece, piece.width, imageHeight);
            }
            // 3. 放得下，或行尾的空格：放入目前行
            if (line.contentWidth + piece.width <= line.available + 0.01f || piece.type == PieceType.SPACE) {
                line.add(piece);
                continue;
            }
            // 4. 放不下：一行都放不下的詞按字拆開，圖片按本行剩餘寬度縮小，其餘換到下一行
            if (line.pieces.isEmpty() || onlySpaces(line)) {
                if (piece.type == PieceType.TEXT && piece.text.codePointCount(0, piece.text.length()) > 1) {
                    splitWord(piece, line.available - line.contentWidth, lineWidth, queue);
                    continue;
                }
                if (piece.type == PieceType.IMAGE) {
                    piece = scaleImage(piece, Math.max(1, line.available - line.contentWidth), imageHeight);
                }
                line.add(piece); // 單個字比整行寬：獨佔一行
                continue;
            }
            // 5. 避頭：閉合標點不放在行首，連同上一個字一起換到下一行
            Piece previous = line.pieces.get(line.pieces.size() - 1);
            if (isNoLineStart(piece) && previous.type == PieceType.TEXT && line.pieces.size() > 1) {
                line.pieces.remove(line.pieces.size() - 1);
                line.contentWidth -= previous.width;
                queue.push(piece);
                piece = previous;
            }
            finishLine(layout, line, style, markStyle, false);
            line = new Line(left, lineWidth);
            queue.push(piece);
        }
        finishLine(layout, line, style, markStyle, true);
    }

    /**
     * 圖片能佔的高度：正文可用高度扣除段前段後、段落標記的下降高度；行距為倍數時再按倍數折算，使整行不超過正文可用高度
     */
    private float imageMaxHeight(ParagraphLayout layout, JSONObject style, Style markStyle) {
        float height = bodyHeight - layout.spaceAbove - layout.spaceBelow - markStyle.size * descent;
        Double lineSpacing = style.getDouble("lineSpacing");
        if (lineSpacing != null && lineSpacing > 1 && style.getIntValue("spacingRule") == 0) {
            height /= lineSpacing.floatValue();
        }
        return Math.max(1, height);
    }

    /**
     * 不能放在行首的標點：中文的逗號、句號、頓號、分號、冒號、問號、歎號、右括號、右引號等
     */
    private static boolean isNoLineStart(Piece piece) {
        return piece.type == PieceType.TEXT && !piece.text.isEmpty() && NO_LINE_START.indexOf(piece.text.charAt(0)) >= 0;
    }

    private static boolean onlySpaces(Line line) {
        for (Piece piece : line.pieces) {
            if (piece.type != PieceType.SPACE) {
                return false;
            }
        }
        return true;
    }

    /**
     * 把比整行還寬的詞一次按字拆成幾段放回隊首：第一段放滿目前行剩餘的寬度，其餘每段放滿一整行，段與段之間軟換行；
     * 最後一段之後不換行，後面的片可以接著放
     *
     * @param available 目前行剩餘的寬度
     * @param lineWidth 後續行的可用寬度
     */
    private void splitWord(Piece piece, float available, float lineWidth, Deque<Piece> queue) {
        float size = renderSize(piece.style);
        List<Piece> parts = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        float width = 0;
        float limit = available;
        for (int k = 0; k < piece.text.length(); ) {
            int codePoint = piece.text.codePointAt(k);
            k += Character.charCount(codePoint);
            float w = font.width(codePoint) * size;
            if (width + w > limit + 0.01f && part.length() > 0) {
                parts.add(new Piece(PieceType.TEXT, part.toString(), piece.style, width));
                part.setLength(0);
                width = 0;
                limit = lineWidth;
            }
            part.appendCodePoint(codePoint);
            width += w;
        }
        parts.add(new Piece(PieceType.TEXT, part.toString(), piece.style, width));
        for (int k = parts.size() - 1; k >= 0; k--) {
            queue.push(parts.get(k));
            if (k > 0) {
                queue.push(new Piece(PieceType.LINE_BREAK_SOFT, "", piece.style, 0));
            }
        }
    }

    /**
     * 結束一行：去掉行尾空格，算行高、基線，按對齊方式定位每一片
     */
    private void finishLine(ParagraphLayout layout, Line line, JSONObject style, Style markStyle, boolean lastLine) {
        // 1. 去掉行尾空格
        while (!line.pieces.isEmpty() && line.pieces.get(line.pieces.size() - 1).type == PieceType.SPACE) {
            Piece removed = line.pieces.remove(line.pieces.size() - 1);
            line.contentWidth -= removed.width;
        }
        // 2. 行高：文字取上升、下降的最大值，圖片底部在基線上；空行取段落標記的字號
        float maxAscent = 0;
        float maxDescent = 0;
        for (Piece piece : line.pieces) {
            if (piece.type == PieceType.IMAGE) {
                maxAscent = Math.max(maxAscent, piece.height);
            } else {
                maxAscent = Math.max(maxAscent, piece.style.size * ascent);
                maxDescent = Math.max(maxDescent, piece.style.size * descent);
            }
        }
        if (maxAscent == 0 && maxDescent == 0) {
            maxAscent = markStyle.size * ascent;
            maxDescent = markStyle.size * descent;
        }
        float natural = maxAscent + maxDescent;
        Double lineSpacing = style.getDouble("lineSpacing");
        int rule = style.getIntValue("spacingRule");
        float height = natural;
        if (lineSpacing != null && lineSpacing > 0) {
            if (rule == 2) { // 固定值：圖片從基線往上不超過行頂，超出時等比縮小，不蓋住上一行、頁首
                height = lineSpacing.floatValue();
                float room = Math.max(1, height - maxDescent);
                for (int k = 0; k < line.pieces.size(); k++) {
                    Piece piece = line.pieces.get(k);
                    if (piece.type == PieceType.IMAGE && piece.height > room) {
                        Piece scaled = scaleImage(piece, piece.width, room);
                        line.pieces.set(k, scaled);
                        line.contentWidth -= piece.width - scaled.width;
                    }
                }
            } else if (rule == 1) { // 最小值
                height = Math.max(natural, lineSpacing.floatValue());
            } else { // 倍數
                height = natural * lineSpacing.floatValue();
            }
        }
        line.ascent = maxAscent;
        line.descent = maxDescent;
        line.height = height;
        // 3. 對齊：左、中、右；兩端對齊（最後一行左對齊）把剩餘寬度分到片之間
        int align = style.getIntValue("horizontalAlign");
        float free = Math.max(0, line.available - line.contentWidth);
        float x = line.offset;
        float gap = 0;
        if (align == 2) {
            x += free / 2;
        } else if (align == 3) {
            x += free;
        } else if ((align == 4 || align == 5 || align == 6) && !lastLine && !line.breakAfter && line.pieces.size() > 1) {
            gap = free / (line.pieces.size() - 1);
        }
        line.xs = new float[line.pieces.size()];
        for (int k = 0; k < line.pieces.size(); k++) {
            line.xs[k] = x;
            x += line.pieces.get(k).width + gap;
        }
        layout.lines.add(line);
    }

    // ========== 表格 ==========

    /**
     * 排版表格：列寬、各單元格的內容、行高
     */
    private TableBox layoutTable(AjWordDocBody body, int tableStart, float availableWidth) {
        JSONObject definition = tableSource.getJSONObject(body.chars.get(tableStart).tableId);
        definition = definition != null ? definition : new JSONObject();
        List<int[]> rows = body.rows(tableStart);
        JSONArray rowDefinitions = definition.getJSONArray("tableRows") != null ? definition.getJSONArray("tableRows") : new JSONArray();
        // 1. 列寬：取 tableColumns，沒有時按最多的單元格數平分；超出可用寬度時等比縮小
        int columnCount = 0;
        for (int[] row : rows) {
            columnCount = Math.max(columnCount, body.cells(row[0]).size());
        }
        List<JSONObject> columns = objects(definition, "tableColumns");
        columnCount = Math.max(Math.max(1, columnCount), columns.size());
        float[] widths = new float[columnCount];
        float total = 0;
        for (int c = 0; c < columnCount; c++) {
            Double width = c < columns.size() ? AjWordDocxWriter.points(columns.get(c).getJSONObject("size") != null
                    ? columns.get(c).getJSONObject("size").getJSONObject("width") : null) : null;
            widths[c] = width != null && width > 0 ? width.floatValue() : DEFAULT_TABLE_WIDTH / columnCount;
            total += widths[c];
        }
        if (total > availableWidth) {
            for (int c = 0; c < columnCount; c++) {
                widths[c] = widths[c] * availableWidth / total;
            }
            total = availableWidth;
        }
        TableBox table = new TableBox(widths, rows.size());
        int align = definition.getIntValue("align");
        table.offset = align == 1 ? (availableWidth - total) / 2 : align == 2 ? availableWidth - total : 0;
        table.borderDefaults = definition.getJSONObject("borderDefaults");
        // 2. 單元格：被合併覆蓋的不排版；內容按單元格內寬排版
        float[] minHeights = new float[rows.size()];
        boolean[] exact = new boolean[rows.size()];
        for (int r = 0; r < rows.size(); r++) {
            JSONObject rowDefinition = r < rowDefinitions.size() && rowDefinitions.get(r) instanceof JSONObject
                    ? rowDefinitions.getJSONObject(r) : new JSONObject();
            if (r == table.headerRows && rowDefinition.getIntValue("repeatHeaderRow") == 1) {
                table.headerRows++;
            }
            JSONObject trHeight = rowDefinition.getJSONObject("trHeight");
            Double rowHeight = trHeight != null ? AjWordDocxWriter.points(trHeight.getJSONObject("val")) : null;
            if (rowHeight != null && rowHeight > 0) {
                // 超過正文可用高度時按可用高度算，避免切出空白頁
                minHeights[r] = Math.min(rowHeight.floatValue(), bodyHeight);
                exact[r] = trHeight.getIntValue("hRule") == 2;
            }
            List<int[]> cells = body.cells(rows.get(r)[0]);
            List<JSONObject> cellDefinitions = objects(rowDefinition, "tableCells");
            for (int c = 0; c < cells.size() && c < columnCount; c++) {
                JSONObject cellDefinition = c < cellDefinitions.size() ? cellDefinitions.get(c) : new JSONObject();
                int columnSpan = cellDefinition.getInteger("columnSpan") != null ? cellDefinition.getIntValue("columnSpan") : 1;
                int rowSpan = cellDefinition.getInteger("rowSpan") != null ? cellDefinition.getIntValue("rowSpan") : 1;
                if (columnSpan == 0 || rowSpan == 0) {
                    continue;
                }
                Cell cell = new Cell(r, c, Math.max(1, Math.min(rowSpan, rows.size() - r)),
                        Math.max(1, Math.min(columnSpan, columnCount - c)), cellDefinition);
                JSONObject margin = cellDefinition.getJSONObject("margin");
                cell.paddingLeft = padding(margin, "start", CELL_PADDING_HORIZONTAL);
                cell.paddingRight = padding(margin, "end", CELL_PADDING_HORIZONTAL);
                cell.paddingTop = padding(margin, "top", CELL_PADDING_VERTICAL);
                cell.paddingBottom = padding(margin, "bottom", CELL_PADDING_VERTICAL);
                float innerWidth = Math.max(1, table.width(c, cell.columnSpan) - cell.paddingLeft - cell.paddingRight);
                cell.content = layoutBlocks(body, cells.get(c)[0] + 1, cells.get(c)[1], innerWidth);
                cell.contentHeight = height(cell.content);
                table.addCell(cell);
            }
        }
        // 3. 行高：固定值按設定；否則取單行單元格所需高度與最小值的較大者；
        //    跨行的單元格不夠高時加到其中最靠下的非固定行高的行，都是固定值時內容被裁掉
        for (int r = 0; r < rows.size(); r++) {
            table.rowHeights[r] = minHeights[r];
        }
        for (Cell cell : table.cells) {
            if (cell.rowSpan == 1 && !exact[cell.row]) {
                table.rowHeights[cell.row] = Math.max(table.rowHeights[cell.row], cell.needHeight());
            }
        }
        for (int r = 0; r < rows.size(); r++) {
            if (table.rowHeights[r] <= 0) {
                table.rowHeights[r] = DEFAULT_FONT_SIZE * (ascent + descent) + 2 * CELL_PADDING_VERTICAL;
            }
        }
        for (Cell cell : table.cells) {
            int last = cell.row + cell.rowSpan - 1;
            float lack = cell.needHeight() - table.height(cell.row, last);
            if (cell.rowSpan == 1 || lack <= 0) {
                continue;
            }
            for (int r = last; r >= cell.row; r--) {
                if (!exact[r]) {
                    table.rowHeights[r] += lack;
                    break;
                }
            }
        }
        // 4. 表頭行裡有跨行合併跨出表頭時，續頁只重複合併之前的表頭行（都跨出時不重複），不重複半個合併單元格
        boolean crossed = true;
        while (crossed && table.headerRows > 0) {
            crossed = false;
            for (Cell cell : table.cells) {
                if (cell.row < table.headerRows && cell.row + cell.rowSpan > table.headerRows) {
                    table.headerRows = cell.row;
                    crossed = true;
                }
            }
        }
        table.finish();
        return table;
    }

    private static float padding(JSONObject margin, String key, float defaultValue) {
        Double value = margin != null ? AjWordDocxWriter.points(margin.getJSONObject(key)) : null;
        return value != null && value >= 0 ? value.floatValue() : defaultValue;
    }

    /**
     * 表格的版面
     */
    private final class TableBox {

        private final float[] columnWidths;
        private final float[] rowHeights;
        private final List<Cell> cells = new ArrayList<>();
        /**
         * 從第一行起連續的表頭行數（跨頁重複）
         */
        private int headerRows;
        /**
         * 相對可用區域左邊的偏移：表格居中、右對齊
         */
        private float offset;
        private JSONObject borderDefaults;

        /**
         * 按起始行分組的單元格、最大跨行數：畫某幾行時只看相關的單元格
         */
        private final List<List<Cell>> cellsByRow = new ArrayList<>();
        private int maxRowSpan = 1;
        /**
         * 行高確定後（{@link #finish}）算出：每個格子所屬的單元格（沒有單元格的為 null）、各行頂邊到表格頂邊的距離
         */
        private Cell[][] grid;
        private float[] rowTops;

        private TableBox(float[] columnWidths, int rowCount) {
            this.columnWidths = columnWidths;
            this.rowHeights = new float[rowCount];
            for (int r = 0; r < rowCount; r++) {
                cellsByRow.add(new ArrayList<>());
            }
        }

        private void addCell(Cell cell) {
            cells.add(cell);
            cellsByRow.get(cell.row).add(cell);
            maxRowSpan = Math.max(maxRowSpan, cell.rowSpan);
        }

        private float width(int column, int span) {
            float width = 0;
            for (int c = column; c < Math.min(columnWidths.length, column + span); c++) {
                width += columnWidths[c];
            }
            return width;
        }

        private void finish() {
            grid = new Cell[rowHeights.length][columnWidths.length];
            for (Cell cell : cells) {
                for (int r = cell.row; r < cell.row + cell.rowSpan; r++) {
                    for (int c = cell.column; c < cell.column + cell.columnSpan; c++) {
                        if (grid[r][c] == null) {
                            grid[r][c] = cell;
                        }
                    }
                }
            }
            rowTops = new float[rowHeights.length + 1];
            for (int r = 0; r < rowHeights.length; r++) {
                rowTops[r + 1] = rowTops[r] + rowHeights[r];
            }
        }

        private float height(int fromRow, int toRow) {
            int from = Math.max(0, fromRow);
            int to = Math.min(rowHeights.length - 1, toRow);
            if (to < from) {
                return 0;
            }
            if (rowTops != null) {
                return rowTops[to + 1] - rowTops[from];
            }
            float height = 0;
            for (int r = from; r <= to; r++) {
                height += rowHeights[r];
            }
            return height;
        }

        private float x(int column) {
            return width(0, column);
        }

        /**
         * 分頁的行組：跨行合併的幾行為一組；表頭行與其後的第一組合在一起，不單獨留在頁尾
         *
         * @return 每組 {起始行, 結束行}
         */
        private List<int[]> units() {
            // 1. 每行起始的單元格最遠跨到哪一行
            int[] spanEnds = new int[rowHeights.length];
            for (int r = 0; r < rowHeights.length; r++) {
                spanEnds[r] = r;
            }
            for (Cell cell : cells) {
                spanEnds[cell.row] = Math.max(spanEnds[cell.row], cell.row + cell.rowSpan - 1);
            }
            // 2. 連續的行只要有跨過來的合併，就併成一組
            List<int[]> units = new ArrayList<>();
            int r = 0;
            while (r < rowHeights.length) {
                int end = spanEnds[r];
                for (int k = r + 1; k <= end; k++) {
                    end = Math.max(end, spanEnds[k]);
                }
                units.add(new int[]{r, end});
                r = end + 1;
            }
            if (headerRows > 0 && units.size() > 1 && units.get(0)[1] < headerRows) {
                int[] first = units.remove(0);
                int[] second = units.remove(0);
                units.add(0, new int[]{first[0], second[1]});
                // 表頭行跨多組時繼續合併
                while (units.size() > 1 && units.get(0)[1] < headerRows) {
                    int[] merged = units.remove(0);
                    int[] next = units.remove(0);
                    units.add(0, new int[]{merged[0], next[1]});
                }
            }
            return units;
        }

        /**
         * 畫一段行：rows 的 [fromRow, toRow]，從 fromRow 頂邊往下 skip 處起、高 height 的部分（切開的超高行只畫其中一段）。
         * 先畫各單元格的背景、內容（按在整個單元格里的位置畫，裁剪在本段可見的部分裡，跨頁的合併單元格、切開的行續畫），
         * 再畫邊框：每條邊只畫一次，按兩側的單元格定（{@link #edge}）
         */
        private void drawRows(PDPageContentStream cs, float x, float yTop, RowsBox box) throws IOException {
            float rowsTop = yTop + box.skip;
            float sliceBottom = yTop - box.height;
            // 只看可能落在本段裡的單元格：起始行在 [fromRow - 最大跨行數 + 1, toRow] 之間
            for (int r = Math.max(0, box.fromRow - maxRowSpan + 1); r <= Math.min(box.toRow, rowHeights.length - 1); r++) {
                for (Cell cell : cellsByRow.get(r)) {
                    drawCell(cs, cell, x, rowsTop, yTop, sliceBottom, box.fromRow, box.toRow);
                }
            }
            drawHorizontalEdges(cs, x, rowsTop, yTop, sliceBottom, box);
            drawVerticalEdges(cs, x, rowsTop, yTop, sliceBottom, box);
        }

        private void drawCell(PDPageContentStream cs, Cell cell, float x, float rowsTop, float yTop, float sliceBottom,
                              int fromRow, int toRow) throws IOException {
            // 0. 本段裡可見的部分；不在本段裡的單元格不畫
            int last = cell.row + cell.rowSpan - 1;
            if (last < fromRow || cell.row > toRow) {
                return;
            }
            float cellTop = rowsTop - height(fromRow, cell.row - 1) + height(cell.row, fromRow - 1);
            float visibleTop = Math.min(yTop, rowsTop - height(fromRow, Math.max(cell.row, fromRow) - 1));
            float visibleBottom = Math.max(sliceBottom, rowsTop - height(fromRow, Math.min(last, toRow)));
            if (visibleTop - visibleBottom <= 0.01f) {
                return;
            }
            float cellX = x + x(cell.column);
            float cellWidth = width(cell.column, cell.columnSpan);
            // 1. 背景
            int[] background = rgb(AjWordDocxWriter.hexColor(cell.definition.getJSONObject("backgroundColor")));
            if (background != null) {
                cs.setNonStrokingColor(background[0] / 255f, background[1] / 255f, background[2] / 255f);
                cs.addRect(cellX, visibleBottom, cellWidth, visibleTop - visibleBottom);
                cs.fill();
            }
            // 2. 內容：按垂直對齊定位，只畫與可見部分相交的行（段落逐行、巢狀表格逐行判斷，跨多頁的單元格每頁只寫本頁的行）
            if (cell.content.isEmpty()) {
                return;
            }
            cs.saveGraphicsState();
            cs.addRect(cellX, visibleBottom, cellWidth, visibleTop - visibleBottom);
            cs.clip();
            drawVisible(cs, cell.content, cellX + cell.paddingLeft, cellTop - contentTop(cell), visibleTop, visibleBottom);
            cs.restoreGraphicsState();
        }

        /**
         * 畫巢狀表格 rows 裡與 [visibleBottom, visibleTop] 相交的行
         */
        private void drawVisibleRows(PDPageContentStream cs, float x, float yTop, RowsBox rows, float visibleTop,
                                     float visibleBottom) throws IOException {
            int from = rows.fromRow;
            while (from < rows.toRow && yTop - height(rows.fromRow, from) >= visibleTop) {
                from++;
            }
            int to = from;
            while (to < rows.toRow && yTop - height(rows.fromRow, to) > visibleBottom) {
                to++;
            }
            if (from == rows.fromRow && to == rows.toRow) {
                rows.draw(cs, x, yTop);
                return;
            }
            RowsBox visible = new RowsBox(this, from, to);
            visible.aboveRow = from > rows.fromRow ? from - 1 : rows.aboveRow;
            visible.draw(cs, x, yTop - height(rows.fromRow, from - 1));
        }

        /**
         * 單元格內容頂邊到單元格頂邊的距離：上內邊距，加上垂直居中、靠下時的偏移
         */
        private float contentTop(Cell cell) {
            float available = height(cell.row, cell.row + cell.rowSpan - 1) - cell.paddingTop - cell.paddingBottom;
            int vAlign = cell.definition.getIntValue("vAlign");
            float shift = vAlign == 3 ? Math.max(0, (available - cell.contentHeight) / 2)
                    : vAlign == 4 ? Math.max(0, available - cell.contentHeight) : 0;
            return cell.paddingTop + shift;
        }

        /**
         * 橫線：本段的頂邊、行與行之間、底邊（下面緊接著同一表格的行時由下一段畫）；同一單元格跨過的行之間不畫。
         * 頂邊、底邊是切口（上、下面的行不在本頁）時，只按本段這一側的單元格定
         */
        private void drawHorizontalEdges(PDPageContentStream cs, float x, float rowsTop, float yTop, float sliceBottom,
                                         RowsBox box) throws IOException {
            int rows = rowHeights.length;
            boolean slicedBottom = box.skip + box.height < height(box.fromRow, box.toRow) - 0.01f;
            for (int b = box.fromRow; b <= box.toRow + 1; b++) {
                boolean top = b == box.fromRow;
                boolean bottom = b == box.toRow + 1;
                if (bottom && !box.bottomEdge) {
                    continue;
                }
                float y = top ? yTop : bottom ? sliceBottom : rowsTop - height(box.fromRow, b - 1);
                int aboveRow = top ? box.aboveRow : b - 1;
                int belowRow = bottom ? -1 : b;
                String defaultKey = b == 0 && box.skip == 0 ? "top"
                        : b == rows && !slicedBottom ? "bottom" : "insideHorizontal";
                Border run = null;
                float runStart = 0;
                for (int c = 0; c <= columnWidths.length; c++) {
                    Border border = null;
                    boolean draw = false;
                    if (c < columnWidths.length) {
                        Cell above = aboveRow >= 0 ? grid[aboveRow][c] : null;
                        Cell below = belowRow >= 0 ? grid[belowRow][c] : null;
                        if (above != below) {
                            border = edge(above, "borderBottom", below, "borderTop", defaultKey);
                            draw = border != null;
                        }
                    }
                    if (run != null && (!draw || !same(run, border))) {
                        drawBorder(cs, run, x + runStart, y, x + x(c), y);
                        run = null;
                    }
                    if (draw && run == null) {
                        run = border;
                        runStart = x(c);
                    }
                }
            }
        }

        /**
         * 豎線：各行的列與列之間、左右兩邊；同一單元格跨過的列之間不畫；上下相連、樣式相同的連成一條畫
         */
        private void drawVerticalEdges(PDPageContentStream cs, float x, float rowsTop, float yTop, float sliceBottom,
                                       RowsBox box) throws IOException {
            int columns = columnWidths.length;
            for (int c = 0; c <= columns; c++) {
                String defaultKey = c == 0 ? "left" : c == columns ? "right" : "insideVertical";
                float edgeX = x + x(c);
                Border run = null;
                float runTop = 0;
                float rowTop = rowsTop;
                float runBottom = 0;
                for (int r = box.fromRow; r <= box.toRow; r++) {
                    Cell left = c > 0 ? grid[r][c - 1] : null;
                    Cell right = c < columns ? grid[r][c] : null;
                    Border border = left != right ? edge(left, "borderRight", right, "borderLeft", defaultKey) : null;
                    float top = Math.min(yTop, rowTop);
                    float bottom = Math.max(sliceBottom, rowTop - rowHeights[r]);
                    rowTop -= rowHeights[r];
                    if (run != null && (border == null || !same(run, border))) {
                        drawBorder(cs, run, edgeX, runTop, edgeX, runBottom);
                        run = null;
                    }
                    if (border != null && top > bottom) {
                        if (run == null) {
                            run = border;
                            runTop = top;
                        }
                        runBottom = bottom;
                    }
                }
                if (run != null) {
                    drawBorder(cs, run, edgeX, runTop, edgeX, runBottom);
                }
            }
        }

        /**
         * 兩格之間的一條邊：兩格都宣告瞭這條邊時取寬的（無邊框算 0，一樣寬時取下面、右邊的），只有一格宣告時用它；
         * 都沒有宣告時用表格的 borderDefaults，沒有 borderDefaults 時為細線網格。鄰格的預設邊框不會蓋住宣告的虛線、無邊框
         *
         * @param first  上面、左邊的單元格，可為 null
         * @param second 下面、右邊的單元格，可為 null
         * @return 無邊框時為 null
         */
        private Border edge(Cell first, String firstKey, Cell second, String secondKey, String defaultKey) {
            boolean firstDeclared = first != null && first.definition.containsKey(firstKey);
            boolean secondDeclared = second != null && second.definition.containsKey(secondKey);
            if (firstDeclared && secondDeclared) {
                Border a = Border.of(first.definition.getJSONObject(firstKey));
                Border b = Border.of(second.definition.getJSONObject(secondKey));
                return (a != null ? a.width : 0) > (b != null ? b.width : 0) ? a : b;
            }
            if (secondDeclared) {
                return Border.of(second.definition.getJSONObject(secondKey));
            }
            if (firstDeclared) {
                return Border.of(first.definition.getJSONObject(firstKey));
            }
            if (borderDefaults == null) {
                return DEFAULT_BORDER;
            }
            return Border.of(borderDefaults.getJSONObject(defaultKey));
        }

        /**
         * 第 row 行從頂邊往下 skip 處起、最多 max 高的一段在哪裡切開：儘量不切開單元格里的一行文字（或一個巢狀表格），
         * 找不到這樣的位置時按 max 切
         *
         * @return 本段的高度
         */
        private float cut(int row, float skip, float max) {
            float limit = skip + max;
            // 1. 與本段相交的不可切開的塊：相對本行頂邊的 {上邊, 下邊}
            List<float[]> blocks = new ArrayList<>();
            for (int r = Math.max(0, row - maxRowSpan + 1); r <= row; r++) {
                for (Cell cell : cellsByRow.get(r)) {
                    if (cell.row + cell.rowSpan - 1 < row) {
                        continue;
                    }
                    float y = contentTop(cell) - height(cell.row, row - 1);
                    for (Box content : cell.content) {
                        List<? extends Box> parts = content instanceof StackBox ? ((StackBox) content).boxes
                                : Collections.singletonList(content);
                        for (Box part : parts) {
                            float partHeight = part.height();
                            if (y < limit && y + partHeight > skip) {
                                blocks.add(new float[]{y, y + partHeight});
                            }
                            y += partHeight;
                        }
                    }
                }
            }
            // 2. 切口落在某塊中間時上移到該塊的上邊，直到不切開任何塊
            float position = limit;
            boolean moved = true;
            while (moved) {
                moved = false;
                for (float[] block : blocks) {
                    if (block[0] < position - 0.01f && position < block[1] - 0.01f) {
                        position = block[0];
                        moved = true;
                    }
                }
            }
            return position > skip + 0.01f ? position - skip : max;
        }

    }

    /**
     * 兩條邊框樣式是否相同（相連時連成一條畫）
     */
    private static boolean same(Border a, Border b) {
        return a == b || (a != null && b != null && a.width == b.width && a.dash == b.dash && Arrays.equals(a.color, b.color));
    }

    /**
     * 表格的一個單元格（合併區域的起始格）
     */
    private static final class Cell {

        private final int row;
        private final int column;
        private final int rowSpan;
        private final int columnSpan;
        private final JSONObject definition;
        private float paddingLeft;
        private float paddingRight;
        private float paddingTop;
        private float paddingBottom;
        private List<Box> content = Collections.emptyList();
        private float contentHeight;

        private Cell(int row, int column, int rowSpan, int columnSpan, JSONObject definition) {
            this.row = row;
            this.column = column;
            this.rowSpan = rowSpan;
            this.columnSpan = columnSpan;
            this.definition = definition;
        }

        private float needHeight() {
            return contentHeight + paddingTop + paddingBottom;
        }

    }

    /**
     * 邊框：顏色、寬度（磅）、線型（1 實線、2 點線、3 虛線）
     */
    private static final class Border {

        private final int[] color;
        private final float width;
        private final int dash;

        private Border(int[] color, float width, int dash) {
            this.color = color;
            this.width = width;
            this.dash = dash;
        }

        /**
         * @return 無邊框（null、寬度不大於 0）時為 null
         */
        private static Border of(JSONObject definition) {
            if (definition == null) {
                return null;
            }
            Double width = AjWordDocxWriter.points(definition.getJSONObject("width"));
            if (width != null && width <= 0) {
                return null;
            }
            int[] color = rgb(AjWordDocxWriter.hexColor(definition.getJSONObject("color")));
            return new Border(color != null ? color : new int[]{0, 0, 0}, width != null ? width.floatValue() : 0.5f,
                    definition.getIntValue("dashStyle"));
        }

    }

    private static void drawBorder(PDPageContentStream cs, Border border, float x1, float y1, float x2, float y2) throws IOException {
        if (border == null) {
            return;
        }
        cs.setStrokingColor(border.color[0] / 255f, border.color[1] / 255f, border.color[2] / 255f);
        cs.setLineWidth(border.width);
        if (border.dash == 2) {
            cs.setLineDashPattern(new float[]{1f, 1f}, 0);
        } else if (border.dash == 3) {
            cs.setLineDashPattern(new float[]{3f, 2f}, 0);
        }
        cs.moveTo(x1, y1);
        cs.lineTo(x2, y2);
        cs.stroke();
        if (border.dash == 2 || border.dash == 3) {
            cs.setLineDashPattern(new float[]{}, 0);
        }
    }

    // ========== 圖片 ==========

    /**
     * 圖片片：大小取 docTransform.size，斷行時再按所在行的寬度、正文可用高度縮小（{@link #scaleImage}）；讀不到、格式不支援時返回 null
     */
    private Piece imagePiece(JSONObject block, Style style) {
        JSONObject drawing = block != null ? drawings.getJSONObject(block.getString("blockId")) : null;
        String source = drawing != null ? StrUtil.blankToDefault(drawing.getString("source"), drawing.getString("imageSource")) : null;
        PDImageXObject image = StrUtil.isBlank(source) ? null : image(source.trim());
        if (image == null) {
            return null;
        }
        JSONObject size = drawing.getJSONObject("docTransform") != null ? drawing.getJSONObject("docTransform").getJSONObject("size") : null;
        float width = size != null && size.getFloat("width") != null && size.getFloat("width") > 0 ? size.getFloat("width") : DEFAULT_IMAGE_WIDTH;
        float height = size != null && size.getFloat("height") != null && size.getFloat("height") > 0 ? size.getFloat("height") : DEFAULT_IMAGE_HEIGHT;
        Piece piece = new Piece(PieceType.IMAGE, "", style, width);
        piece.height = height;
        piece.image = image;
        return piece;
    }

    /**
     * 圖片超出給定的寬、高時等比縮小，否則原樣返回
     */
    private static Piece scaleImage(Piece piece, float maxWidth, float maxHeight) {
        float scale = Math.min(1, Math.min(maxWidth / piece.width, maxHeight / piece.height));
        if (scale >= 1) {
            return piece;
        }
        Piece scaled = new Piece(PieceType.IMAGE, "", piece.style, piece.width * scale);
        scaled.height = piece.height * scale;
        scaled.image = piece.image;
        return scaled;
    }

    /**
     * 讀取圖片：data URI 直接解碼，地址經 imageLoader 讀取；同一來源在本次匯出內只讀一次
     */
    private PDImageXObject image(String source) {
        if (images.containsKey(source)) {
            return images.get(source);
        }
        PDImageXObject image = null;
        try {
            Matcher matcher = DATA_URI.matcher(source);
            byte[] content = matcher.matches() ? Base64.decode(matcher.group(2).replaceAll("\\s", ""))
                    : imageLoader != null ? imageLoader.apply(source) : null;
            if (content != null && content.length > 0) {
                image = PDImageXObject.createFromByteArray(document, content, "image");
            }
        } catch (IOException | RuntimeException ex) {
            log.warn("[image][圖片無法讀取或格式不支援，不畫：{}]", ex.getMessage());
        }
        images.put(source, image);
        return image;
    }

    // ========== 文字 ==========

    /**
     * 文字樣式
     */
    private static final class Style {

        private float size = DEFAULT_FONT_SIZE;
        private boolean bold;
        private boolean italic;
        private boolean underline;
        private boolean strike;
        private int[] color;
        private int[] background;
        /**
         * 上下標：2 下標、3 上標
         */
        private int verticalAlign;

    }

    /**
     * 字元的樣式：標題樣式的字號、粗體、顏色打底，文字樣式段（ts）覆蓋
     */
    private Style style(JSONObject run, Integer namedStyleType, Map<JSONObject, Style> cache) {
        JSONObject key = run != null ? run : NO_RUN;
        Style cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        Style style = new Style();
        for (Object[] named : NAMED_STYLES) {
            if (named[0].equals(namedStyleType)) {
                style.size = (Float) named[1];
                style.bold = (Boolean) named[2];
                style.color = rgb((String) named[3]);
            }
        }
        JSONObject ts = run != null ? run.getJSONObject("ts") : null;
        if (ts != null) {
            Double size = ts.getDouble("fs");
            if (size != null && size > 0) {
                style.size = size.floatValue();
            }
            if (ts.containsKey("bl")) {
                style.bold = ts.getIntValue("bl") == 1;
            }
            style.italic = ts.getIntValue("it") == 1;
            style.underline = decorated(ts, "ul");
            style.strike = decorated(ts, "st");
            int[] color = rgb(AjWordDocxWriter.hexColor(ts.getJSONObject("cl")));
            style.color = color != null ? color : style.color;
            style.background = rgb(AjWordDocxWriter.hexColor(ts.getJSONObject("bg")));
            style.verticalAlign = ts.getIntValue("va");
        }
        cache.put(key, style);
        return style;
    }

    /**
     * 沒有文字樣式段時的快取鍵
     */
    private static final JSONObject NO_RUN = new JSONObject();

    private Piece textPiece(String text, Style style) {
        return new Piece(PieceType.TEXT, text, style, measure(text, style));
    }

    private float measure(String text, Style style) {
        float width = 0;
        for (int codePoint : text.codePoints().toArray()) {
            width += font.width(codePoint);
        }
        return width * renderSize(style);
    }

    private static float renderSize(Style style) {
        return style.verticalAlign == 2 || style.verticalAlign == 3 ? style.size * 0.6f : style.size;
    }

    /**
     * 字型裡沒有的字元換成 ?（字型也沒有 ? 時去掉），控制字元去掉
     */
    private String sanitize(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        text.codePoints().forEach(codePoint -> {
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
     * 畫一行：列表符號、各片；相鄰且樣式相同的文字合成一段畫
     */
    private void drawLine(PDPageContentStream cs, Line line, float x, float yTop) throws IOException {
        float baseline = yTop - line.height + line.descent;
        if (line.marker != null) {
            drawText(cs, line.marker.text, line.marker.style, x + line.markerX, baseline, line.marker.width);
        }
        int k = 0;
        while (k < line.pieces.size()) {
            Piece piece = line.pieces.get(k);
            if (piece.type == PieceType.IMAGE) {
                cs.drawImage(piece.image, x + line.xs[k], baseline, piece.width, piece.height);
                k++;
                continue;
            }
            if (piece.type == PieceType.TAB) {
                k++;
                continue;
            }
            // 合併相鄰、同樣式、緊挨著的文字片
            StringBuilder text = new StringBuilder(piece.text);
            float width = piece.width;
            int j = k + 1;
            while (j < line.pieces.size()) {
                Piece next = line.pieces.get(j);
                if ((next.type != PieceType.TEXT && next.type != PieceType.SPACE) || next.style != piece.style
                        || Math.abs(line.xs[j] - (line.xs[k] + width)) > 0.01f) {
                    break;
                }
                text.append(next.text);
                width += next.width;
                j++;
            }
            drawText(cs, text.toString(), piece.style, x + line.xs[k], baseline, width);
            k = j;
        }
    }

    /**
     * 畫一段文字：底色、文字（粗體用描邊模擬，斜體用傾斜矩陣）、下劃線、刪除線
     */
    private void drawText(PDPageContentStream cs, String text, Style style, float x, float baseline, float width) throws IOException {
        if (text.isEmpty()) {
            return;
        }
        float size = renderSize(style);
        float shift = style.verticalAlign == 3 ? style.size * 0.33f : style.verticalAlign == 2 ? -style.size * 0.12f : 0;
        // 1. 底色
        if (style.background != null) {
            cs.setNonStrokingColor(style.background[0] / 255f, style.background[1] / 255f, style.background[2] / 255f);
            cs.addRect(x, baseline - style.size * descent, width, style.size * (ascent + descent));
            cs.fill();
        }
        // 2. 文字
        int[] color = style.color != null ? style.color : new int[]{0, 0, 0};
        cs.setNonStrokingColor(color[0] / 255f, color[1] / 255f, color[2] / 255f);
        cs.beginText();
        cs.setFont(font.getFont(), size);
        if (style.bold) {
            cs.setRenderingMode(RenderingMode.FILL_STROKE);
            cs.setStrokingColor(color[0] / 255f, color[1] / 255f, color[2] / 255f);
            cs.setLineWidth(size * 0.03f);
        }
        cs.setTextMatrix(new Matrix(1, 0, style.italic ? 0.2f : 0, 1, x, baseline + shift));
        cs.showText(text);
        cs.endText();
        if (style.bold) {
            cs.setRenderingMode(RenderingMode.FILL);
        }
        // 3. 下劃線、刪除線
        if (style.underline || style.strike) {
            cs.setStrokingColor(color[0] / 255f, color[1] / 255f, color[2] / 255f);
            cs.setLineWidth(Math.max(0.5f, size * 0.05f));
            if (style.underline) {
                float y = baseline + shift - size * 0.12f;
                cs.moveTo(x, y);
                cs.lineTo(x + width, y);
                cs.stroke();
            }
            if (style.strike) {
                float y = baseline + shift + size * 0.3f;
                cs.moveTo(x, y);
                cs.lineTo(x + width, y);
                cs.stroke();
            }
        }
    }

    // ========== 版面物件 ==========

    /**
     * 可繪製、高度固定的塊
     */
    private interface Box {

        float height();

        /**
         * @param x    左邊
         * @param yTop 頂邊（PDF 座標，向上為正）
         */
        void draw(PDPageContentStream cs, float x, float yTop) throws IOException;

    }

    /**
     * 正文裡待分頁的項：一行、分頁符、表格
     */
    private interface Item {
    }

    /**
     * 分頁符
     */
    private static final class BreakItem implements Item {

        /**
         * 是否硬分頁符：是時總是另起一頁；否（段前分頁）時在頁首不再另起
         */
        private final boolean hard;

        private BreakItem(boolean hard) {
            this.hard = hard;
        }

    }

    /**
     * 表格：分頁時按行組放
     */
    private static final class TableItem implements Item {

        private final TableBox table;

        private TableItem(TableBox table) {
            this.table = table;
        }

    }

    /**
     * 段落的一行，連同段前（第一行）、段後（最後一行）的間距
     */
    private final class LineItem implements Item, Box {

        private final Line line;
        private final float spaceAbove;
        private final float spaceBelow;

        private LineItem(Line line, float spaceAbove, float spaceBelow) {
            this.line = line;
            this.spaceAbove = spaceAbove;
            this.spaceBelow = spaceBelow;
        }

        @Override
        public float height() {
            return spaceAbove + line.height + spaceBelow;
        }

        @Override
        public void draw(PDPageContentStream cs, float x, float yTop) throws IOException {
            drawLine(cs, line, x, yTop - spaceAbove);
        }

    }

    /**
     * 依次排列的幾行（單元格、頁首頁尾裡的一個段落）
     */
    private static final class StackBox implements Box {

        private final List<? extends Box> boxes;

        private StackBox(List<? extends Box> boxes) {
            this.boxes = boxes;
        }

        @Override
        public float height() {
            return AjWordPdfWriter.height(boxes);
        }

        @Override
        public void draw(PDPageContentStream cs, float x, float yTop) throws IOException {
            float y = yTop;
            for (Box box : boxes) {
                box.draw(cs, x, y);
                y -= box.height();
            }
        }

    }

    /**
     * 水平偏移後的塊（居中、右對齊的表格）
     */
    private static final class OffsetBox implements Box {

        private final Box box;
        private final float offset;

        private OffsetBox(Box box, float offset) {
            this.box = box;
            this.offset = offset;
        }

        @Override
        public float height() {
            return box.height();
        }

        @Override
        public void draw(PDPageContentStream cs, float x, float yTop) throws IOException {
            box.draw(cs, x + offset, yTop);
        }

    }

    /**
     * 表格的幾行；切開的超高行為其中一段
     */
    private static final class RowsBox implements Box {

        private final TableBox table;
        private final int fromRow;
        private final int toRow;
        /**
         * 本段從 fromRow 頂邊往下多少開始、本段的高度：不切開時為 0、幾行的總高
         */
        private final float skip;
        private final float height;
        /**
         * 頂邊上面緊接著的行（同一頁上前一段的最後一行），沒有時為 -1（表格頂邊或續頁的切口）
         */
        private int aboveRow = -1;
        /**
         * 是否畫底邊：下面緊接著同一表格的行時，共用的橫線由下一段畫
         */
        private boolean bottomEdge = true;

        private RowsBox(TableBox table, int fromRow, int toRow) {
            this(table, fromRow, toRow, 0, table.height(fromRow, toRow));
        }

        private RowsBox(TableBox table, int fromRow, int toRow, float skip, float height) {
            this.table = table;
            this.fromRow = fromRow;
            this.toRow = toRow;
            this.skip = skip;
            this.height = height;
        }

        /**
         * 是否畫到 toRow 的底邊（沒有在行中間切開）
         */
        private boolean reachesEnd() {
            return skip + height >= table.height(fromRow, toRow) - 0.01f;
        }

        @Override
        public float height() {
            return height;
        }

        @Override
        public void draw(PDPageContentStream cs, float x, float yTop) throws IOException {
            table.drawRows(cs, x, yTop, this);
        }

    }

    /**
     * 放在頁上的塊：x 相對正文區域左邊，yTop 為頂邊
     */
    private static final class Placed {

        private final Box box;
        private final float x;
        private final float yTop;

        private Placed(Box box, float x, float yTop) {
            this.box = box;
            this.x = x;
            this.yTop = yTop;
        }

    }

    /**
     * 一行
     */
    private static final class Line {

        /**
         * 行的起點（相對段落左邊）、可用寬度
         */
        private final float offset;
        private final float available;
        private final List<Piece> pieces = new ArrayList<>();
        private float contentWidth;
        /**
         * 各片的位置（相對段落左邊），結束一行時算出
         */
        private float[] xs = new float[0];
        private float ascent;
        private float descent;
        private float height;
        /**
         * 本行之後是否分頁（硬分頁符）
         */
        private boolean breakAfter;
        /**
         * 本行之前的硬分頁符個數：分頁符前面沒有內容時記在這裡，不另排一個空行
         */
        private int breaksBefore;
        /**
         * 列表符號及其位置
         */
        private Piece marker;
        private float markerX;

        private Line(float offset, float available) {
            this.offset = offset;
            this.available = available;
        }

        private void add(Piece piece) {
            pieces.add(piece);
            contentWidth += piece.width;
        }

    }

    private enum PieceType {
        TEXT, SPACE, TAB, IMAGE, PAGE_BREAK, LINE_BREAK,
        /**
         * 拆開過寬的詞時插入：只用來換行，結束一行時去掉
         */
        LINE_BREAK_SOFT
    }

    /**
     * 排版的最小單位：一箇中文字、一個西文詞、一個空格、製表符、圖片、分頁符
     */
    private static final class Piece {

        private PieceType type;
        private final String text;
        private final Style style;
        private final float width;
        private float height;
        private PDImageXObject image;

        private Piece(PieceType type, String text, Style style, float width) {
            this.type = type;
            this.text = text;
            this.style = style;
            this.width = width;
        }

        private Piece type(PieceType type) {
            this.type = type;
            return this;
        }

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
     * 文字樣式裡的下劃線、刪除線等裝飾（key 對應的物件 s 為 1）是否開啟
     */
    private static boolean decorated(JSONObject ts, String key) {
        JSONObject decoration = ts.getJSONObject(key);
        return decoration != null && decoration.getIntValue("s") == 1;
    }

    /**
     * RRGGBB 轉成 RGB；為 null 時返回 null
     */
    private static int[] rgb(String hex) {
        if (hex == null || hex.length() != 6) {
            return null;
        }
        int value = Integer.parseInt(hex, 16);
        return new int[]{(value >> 16) & 0xFF, (value >> 8) & 0xFF, value & 0xFF};
    }

    private static float positive(Double value) {
        return value != null && value > 0 ? value.floatValue() : 0;
    }

    private static float number(JSONObject object, String key, float defaultValue) {
        Float value = object.getFloat(key);
        return value != null && value >= 0 ? value : defaultValue;
    }

    /**
     * 編號 a、b … z、aa、ab …
     */
    private static String letters(int number) {
        StringBuilder sb = new StringBuilder();
        int n = Math.max(1, number);
        while (n > 0) {
            n--;
            sb.insert(0, (char) ('a' + n % 26));
            n /= 26;
        }
        return sb.toString();
    }

    /**
     * 小寫羅馬數字 i、ii … ；超過 3999 時用阿拉伯數字
     */
    private static String roman(int number) {
        if (number <= 0 || number >= 4000) {
            return String.valueOf(number);
        }
        int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] symbols = {"m", "cm", "d", "cd", "c", "xc", "l", "xl", "x", "ix", "v", "iv", "i"};
        StringBuilder sb = new StringBuilder();
        int n = number;
        for (int k = 0; k < values.length; k++) {
            while (n >= values[k]) {
                sb.append(symbols[k]);
                n -= values[k];
            }
        }
        return sb.toString();
    }

}
