package cn.iocoder.yudao.module.report.framework.ajreport.core.word;

import cn.hutool.core.util.RandomUtil;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;

import java.math.BigDecimal;
import java.util.*;

/**
 * Univer 文件快照（IDocumentData）裡一個正文（body，或頁首、頁尾的 body）的字元模型
 *
 * dataStream 的每個字元帶上落在它身上的段落、分節、自定義塊（圖片）、文字樣式、自定義區間（SDT、超連結等）的起止，
 * 填數（複製明細行、替換佔位符）和寫 docx 都在字元上操作，改完再按位置重建各個陣列，位置不會錯開。
 *
 * 結構對應 @univerjs/core 1.6.2 的 IDocumentBody：
 * 1. dataStream 裡的結構字元見 DataStreamTreeTokenType：\r 段落結束、\n 分節、\b 自定義塊、\f 分頁、\t 製表、
 *    \u001A、\u000F 表格起止，\u001B、\u000E 行起止，\u001C、\u001D 單元格起止
 * 2. paragraphs、sectionBreaks、customBlocks 的 startIndex 指向對應的結構字元；textRuns 的 [st, ed) 左閉右開；
 *    customRanges、customDecorations 的 [startIndex, endIndex] 兩端都含；tables 的 [startIndex, endIndex) 左閉右開
 * 3. renderedPageBreaks 是排版記錄的軟分頁（\f 的位置），標在字元上隨字元移動，寫 docx 時不當作使用者插入的分頁符；
 *    其他按位置引用正文的陣列（如 docx 原樣塊）按字元的原位置換算
 *
 * @author 芋道原始碼
 */
public final class AjWordDocBody {

    /**
     * 段落結束，對應 DataStreamTreeTokenType.PARAGRAPH
     */
    public static final char PARAGRAPH = '\r';
    /**
     * 分節，對應 SECTION_BREAK：正文、單元格的結尾
     */
    public static final char SECTION_BREAK = '\n';
    /**
     * 自定義塊，對應 CUSTOM_BLOCK：圖片等
     */
    public static final char CUSTOM_BLOCK = '\b';
    /**
     * 分頁，對應 PAGE_BREAK；位置在 renderedPageBreaks 裡的是軟分頁
     */
    public static final char PAGE_BREAK = '\f';
    /**
     * 製表符，對應 TAB
     */
    public static final char TAB = '\t';
    /**
     * 表格開始，對應 TABLE_START
     */
    public static final char TABLE_START = '\u001A';
    /**
     * 表格行開始，對應 TABLE_ROW_START
     */
    public static final char TABLE_ROW_START = '\u001B';
    /**
     * 單元格開始，對應 TABLE_CELL_START
     */
    public static final char TABLE_CELL_START = '\u001C';
    /**
     * 單元格結束，對應 TABLE_CELL_END
     */
    public static final char TABLE_CELL_END = '\u001D';
    /**
     * 表格行結束，對應 TABLE_ROW_END
     */
    public static final char TABLE_ROW_END = '\u000E';
    /**
     * 表格結束，對應 TABLE_END
     */
    public static final char TABLE_END = '\u000F';

    /**
     * 按字元重建的陣列；其餘陣列按原位置換算，見 {@link #toJSON()}
     */
    private static final Set<String> REBUILT_KEYS = new HashSet<>(Arrays.asList("dataStream", "textRuns", "paragraphs",
            "sectionBreaks", "customBlocks", "tables", "customRanges", "customDecorations", "renderedPageBreaks"));
    /**
     * 其餘陣列裡表示位置的欄位
     */
    private static final List<String> INDEX_KEYS = Arrays.asList("startIndex", "endIndex", "start", "end", "st", "ed");
    /**
     * 頁碼等文件域的區間：customRanges 的 rangeType（CustomRangeType.CUSTOM）、properties.yudaoBlockKind
     */
    static final int RANGE_TYPE_CUSTOM = 5;
    static final String DOC_FIELD_KIND = "docField";

    /**
     * 一個字元及落在它身上的結構
     */
    static final class Ch {

        char c;
        /**
         * 所在的文字樣式段（原 textRun 去掉 st、ed），連續的同一段重建為一個 textRun；null 表示沒有樣式
         */
        JSONObject run;
        /**
         * 段落（c 為 \r）、分節（\n）、自定義塊（\b）
         */
        JSONObject paragraph;
        JSONObject sectionBreak;
        JSONObject customBlock;
        /**
         * 表格編號（c 為表格開始）
         */
        String tableId;
        /**
         * 從這個字元開始、到這個字元結束的自定義區間與裝飾
         */
        List<JSONObject> rangeStarts;
        List<JSONObject> rangeEnds;
        List<JSONObject> decorationStarts;
        List<JSONObject> decorationEnds;
        /**
         * 在原 dataStream 裡的位置；新生成的字元為 -1
         */
        int origin = -1;
        /**
         * 是否填數生成的字元：已替換成資料的文字不再當作佔位符解析
         */
        boolean generated;
        /**
         * 是否排版記錄的軟分頁（c 為 \f，位置在 body.renderedPageBreaks 裡）：匯出時不當作使用者插入的分頁符
         */
        boolean softPageBreak;

        Ch(char c) {
            this.c = c;
        }

    }

    /**
     * 原 body：重建時保留未識別的欄位
     */
    private final JSONObject source;
    /**
     * 原 dataStream 的長度
     */
    private final int originLength;
    /**
     * 目前的字元，按 dataStream 的順序；填數、匯入時直接增刪
     */
    final List<Ch> chars;

    private AjWordDocBody(JSONObject source, int originLength, List<Ch> chars) {
        this.source = source;
        this.originLength = originLength;
        this.chars = chars;
    }

    /**
     * 新建空正文，供匯入 docx 時逐個追加字元
     */
    public static AjWordDocBody create() {
        return new AjWordDocBody(new JSONObject(), 0, new ArrayList<>());
    }

    /**
     * 解析正文
     *
     * @param body IDocumentBody；為 null 時按空正文處理
     */
    public static AjWordDocBody parse(JSONObject body) {
        JSONObject source = body != null ? body : new JSONObject();
        String stream = source.getString("dataStream") != null ? source.getString("dataStream") : "";
        List<Ch> chars = new ArrayList<>(stream.length());
        for (int i = 0; i < stream.length(); i++) {
            Ch ch = new Ch(stream.charAt(i));
            ch.origin = i;
            chars.add(ch);
        }
        AjWordDocBody result = new AjWordDocBody(source, stream.length(), chars);
        // 1. 文字樣式：同一段的字元共用一個樣式物件
        for (JSONObject run : objects(source, "textRuns")) {
            JSONObject style = new JSONObject(run);
            style.remove("st");
            style.remove("ed");
            int st = Math.max(0, run.getIntValue("st"));
            int ed = Math.min(chars.size(), run.getIntValue("ed"));
            for (int i = st; i < ed; i++) {
                chars.get(i).run = style;
            }
        }
        // 1.1 軟分頁：IDocumentBody.renderedPageBreaks 記錄的 \f 位置，隨字元移動
        JSONArray renderedPageBreaks = source.getJSONArray("renderedPageBreaks");
        if (renderedPageBreaks != null) {
            for (Object offset : renderedPageBreaks) {
                Ch ch = offset instanceof Number ? result.at(((Number) offset).intValue()) : null;
                if (ch != null && ch.c == PAGE_BREAK) {
                    ch.softPageBreak = true;
                }
            }
        }
        // 2. 段落、分節、自定義塊、表格：掛在 startIndex 指向的字元上
        for (JSONObject paragraph : objects(source, "paragraphs")) {
            Ch ch = result.at(paragraph.getIntValue("startIndex"));
            if (ch != null) {
                ch.paragraph = paragraph;
            }
        }
        for (JSONObject sectionBreak : objects(source, "sectionBreaks")) {
            Ch ch = result.at(sectionBreak.getIntValue("startIndex"));
            if (ch != null) {
                ch.sectionBreak = sectionBreak;
            }
        }
        for (JSONObject block : objects(source, "customBlocks")) {
            Ch ch = result.at(block.getIntValue("startIndex"));
            if (ch != null) {
                ch.customBlock = block;
            }
        }
        for (JSONObject table : objects(source, "tables")) {
            Ch ch = result.at(table.getIntValue("startIndex"));
            if (ch != null && ch.c == TABLE_START) {
                ch.tableId = table.getString("tableId");
            }
        }
        // 3. 自定義區間、裝飾：兩端都含，起止掛在對應的字元上
        for (JSONObject range : objects(source, "customRanges")) {
            // 文件域（頁碼等）的起止缺失、不是整數時不掛，區間裡的文字按普通文書處理；避免缺失時預設為 0、小數被截斷後誤認成域
            if (isDocField(range) && !(isIndex(range.get("startIndex")) && isIndex(range.get("endIndex")))) {
                continue;
            }
            Ch start = result.at(range.getIntValue("startIndex"));
            Ch end = result.at(range.getIntValue("endIndex"));
            if (start != null && end != null) {
                start.rangeStarts = add(start.rangeStarts, range);
                end.rangeEnds = add(end.rangeEnds, range);
            }
        }
        for (JSONObject decoration : objects(source, "customDecorations")) {
            Ch start = result.at(decoration.getIntValue("startIndex"));
            Ch end = result.at(decoration.getIntValue("endIndex"));
            if (start != null && end != null) {
                start.decorationStarts = add(start.decorationStarts, decoration);
                end.decorationEnds = add(end.decorationEnds, decoration);
            }
        }
        return result;
    }

    /**
     * 按字元重建 IDocumentBody
     */
    public JSONObject toJSON() {
        // 1. 逐個字元寫出 dataStream，同時記下各結構的新位置
        StringBuilder stream = new StringBuilder(chars.size());
        JSONArray textRuns = new JSONArray();
        JSONArray paragraphs = new JSONArray();
        JSONArray sectionBreaks = new JSONArray();
        JSONArray customBlocks = new JSONArray();
        JSONArray tables = new JSONArray();
        Map<JSONObject, Integer> rangeStartIndexes = new IdentityHashMap<>();
        Map<JSONObject, Integer> rangeEndIndexes = new IdentityHashMap<>();
        List<JSONObject> rangeOrder = new ArrayList<>();
        Map<JSONObject, Integer> decorationStartIndexes = new IdentityHashMap<>();
        Map<JSONObject, Integer> decorationEndIndexes = new IdentityHashMap<>();
        List<JSONObject> decorationOrder = new ArrayList<>();
        Deque<Object[]> tableStack = new ArrayDeque<>();
        JSONObject currentRun = null;
        int runStart = 0;
        for (int i = 0; i < chars.size(); i++) {
            Ch ch = chars.get(i);
            stream.append(ch.c);
            // 1.1 文字樣式：連續的同一段合成一個 textRun
            if (ch.run != currentRun) {
                addRun(textRuns, currentRun, runStart, i);
                currentRun = ch.run;
                runStart = i;
            }
            // 1.2 段落、分節、自定義塊
            if (ch.paragraph != null) {
                ch.paragraph.put("startIndex", i);
                paragraphs.add(ch.paragraph);
            }
            if (ch.sectionBreak != null) {
                ch.sectionBreak.put("startIndex", i);
                sectionBreaks.add(ch.sectionBreak);
            }
            if (ch.customBlock != null) {
                ch.customBlock.put("startIndex", i);
                customBlocks.add(ch.customBlock);
            }
            // 1.3 表格：開始入棧、結束出棧，endIndex 不含
            if (ch.c == TABLE_START) {
                tableStack.push(new Object[]{ch.tableId, i});
            } else if (ch.c == TABLE_END && !tableStack.isEmpty()) {
                Object[] start = tableStack.pop();
                if (start[0] != null) {
                    tables.add(new JSONObject().fluentPut("startIndex", start[1]).fluentPut("endIndex", i + 1)
                            .fluentPut("tableId", start[0]));
                }
            }
            // 1.4 自定義區間、裝飾
            collect(ch.rangeStarts, rangeStartIndexes, rangeOrder, i);
            collect(ch.rangeEnds, rangeEndIndexes, null, i);
            collect(ch.decorationStarts, decorationStartIndexes, decorationOrder, i);
            collect(ch.decorationEnds, decorationEndIndexes, null, i);
        }
        addRun(textRuns, currentRun, runStart, chars.size());
        JSONArray renderedPageBreaks = new JSONArray();
        for (int i = 0; i < chars.size(); i++) {
            if (chars.get(i).softPageBreak && chars.get(i).c == PAGE_BREAK) {
                renderedPageBreaks.add(i);
            }
        }
        tables.sort(Comparator.comparingInt(table -> ((JSONObject) table).getIntValue("startIndex")));

        // 2. 組裝：保留未識別的欄位，按位置引用正文的其他陣列換算到新位置
        JSONObject body = new JSONObject();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            if (!REBUILT_KEYS.contains(entry.getKey())) {
                body.put(entry.getKey(), remapIndexes(entry.getValue()));
            }
        }
        body.put("dataStream", stream.toString());
        body.put("textRuns", textRuns);
        body.put("paragraphs", paragraphs);
        body.put("sectionBreaks", sectionBreaks);
        putIfNotEmpty(body, "customBlocks", customBlocks);
        putIfNotEmpty(body, "tables", tables);
        putIfNotEmpty(body, "customRanges", spans(rangeOrder, rangeStartIndexes, rangeEndIndexes));
        putIfNotEmpty(body, "customDecorations", spans(decorationOrder, decorationStartIndexes, decorationEndIndexes));
        putIfNotEmpty(body, "renderedPageBreaks", renderedPageBreaks);
        return body;
    }

    // ========== 編輯 ==========

    /**
     * 目前正文的文字（含結構字元），位置與 {@link #chars} 一致
     */
    public String text() {
        StringBuilder sb = new StringBuilder(chars.size());
        for (Ch ch : chars) {
            sb.append(ch.c);
        }
        return sb.toString();
    }

    /**
     * 把 [start, end) 的字元換成文字：新字元沿用第一個字元的樣式，標記為填數生成；
     * 落在被換掉的字元上的區間起止移到新文字的首尾（換成空文字時移到相鄰字元，區間變空時在重建時丟棄）
     *
     * @return 長度變化
     */
    int replace(int start, int end, String text) {
        // 1. 新字元：沿用被換掉的第一個字元的樣式，標記為填數生成
        List<Ch> removed = new ArrayList<>(chars.subList(start, end));
        JSONObject run = removed.isEmpty() ? null : removed.get(0).run;
        List<Ch> inserted = new ArrayList<>(text.length());
        for (int i = 0; i < text.length(); i++) {
            Ch ch = new Ch(text.charAt(i));
            ch.run = run;
            ch.generated = true;
            inserted.add(ch);
        }
        // 2. 區間起止：開始移到第一個新字元（沒有時為後一個字元），結束移到最後一個新字元（沒有時為前一個字元）
        Ch first = !inserted.isEmpty() ? inserted.get(0) : at(end);
        Ch last = !inserted.isEmpty() ? inserted.get(inserted.size() - 1) : at(start - 1);
        for (Ch ch : removed) {
            if (first != null) {
                first.rangeStarts = addAll(first.rangeStarts, ch.rangeStarts);
                first.decorationStarts = addAll(first.decorationStarts, ch.decorationStarts);
            }
            if (last != null) {
                last.rangeEnds = addAll(last.rangeEnds, ch.rangeEnds);
                last.decorationEnds = addAll(last.decorationEnds, ch.decorationEnds);
            }
        }
        // 3. 替換
        chars.subList(start, end).clear();
        chars.addAll(start, inserted);
        return inserted.size() - removed.size();
    }

    /**
     * 刪除 [start, end) 的字元及其上的結構（區間整體落在其中的隨之刪除）
     */
    void remove(int start, int end) {
        // 1. 記下起點在刪除範圍裡的區間
        Set<JSONObject> removedStarts = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Ch ch : chars.subList(start, end)) {
            if (ch.rangeStarts != null) {
                removedStarts.addAll(ch.rangeStarts);
            }
        }
        // 2. 刪除字元
        chars.subList(start, end).clear();
        // 3. 起點被刪、終點在外面的區間：終點一併去掉，重建時不再輸出
        for (Ch ch : chars) {
            if (ch.rangeEnds != null) {
                ch.rangeEnds.removeIf(removedStarts::contains);
            }
        }
    }

    /**
     * 複製 [start, end) 的字元：段落、分節換新編號，自定義區間換新編號（起止仍成對），圖片塊換新編號並複製圖片
     *
     * @param drawings 文件的 drawings：複製圖片塊時同時複製對應的圖片；可為 null
     */
    List<Ch> copy(int start, int end, JSONObject drawings) {
        // 同一個區間的起止共用一個副本，起止仍成對
        Map<JSONObject, JSONObject> rangeCopies = new IdentityHashMap<>();
        List<Ch> result = new ArrayList<>(end - start);
        for (Ch source : chars.subList(start, end)) {
            // 1. 字元本身：樣式段共用，原位置、填數標記、軟分頁照搬
            Ch ch = new Ch(source.c);
            ch.run = source.run;
            ch.origin = source.origin;
            ch.generated = source.generated;
            ch.softPageBreak = source.softPageBreak;
            ch.tableId = source.tableId;
            // 2. 段落、分節：換新編號
            if (source.paragraph != null) {
                ch.paragraph = source.paragraph.clone();
                ch.paragraph.put("paragraphId", newId("p_"));
            }
            if (source.sectionBreak != null) {
                ch.sectionBreak = source.sectionBreak.clone();
                ch.sectionBreak.put("sectionId", newId("s_"));
            }
            // 3. 圖片塊：換新編號，並複製對應的圖片
            if (source.customBlock != null) {
                ch.customBlock = source.customBlock.clone();
                String blockId = newId("img_");
                JSONObject drawing = drawings != null ? drawings.getJSONObject(source.customBlock.getString("blockId")) : null;
                if (drawing != null) {
                    drawings.put(blockId, drawing.clone().fluentPut("drawingId", blockId));
                }
                ch.customBlock.put("blockId", blockId);
            }
            // 4. 自定義區間、裝飾：換新編號
            ch.rangeStarts = copyRanges(source.rangeStarts, rangeCopies);
            ch.rangeEnds = copyRanges(source.rangeEnds, rangeCopies);
            ch.decorationStarts = copyRanges(source.decorationStarts, rangeCopies);
            ch.decorationEnds = copyRanges(source.decorationEnds, rangeCopies);
            result.add(ch);
        }
        return result;
    }

    // ========== 追加（匯入 docx 用） ==========

    /**
     * 追加文字
     *
     * @param run 文字樣式段（IDocumentBody 的 textRun 去掉 st、ed，含 ts）；連續追加同一個物件會合成一個 textRun
     */
    public void appendText(String text, JSONObject run) {
        for (int i = 0; i < text.length(); i++) {
            Ch ch = new Ch(text.charAt(i));
            ch.run = run;
            chars.add(ch);
        }
    }

    /**
     * 追加一個結構字元，返回它，呼叫方可再掛段落、分節、自定義塊等
     */
    public Ch appendChar(char c, JSONObject run) {
        Ch ch = new Ch(c);
        ch.run = run;
        chars.add(ch);
        return ch;
    }

    /**
     * 給 [start, end]（兩端都含）掛上自定義區間，如匯入的超連結、內容控制元件
     */
    void markRange(int start, int end, JSONObject range) {
        if (start < 0 || end < start || end >= chars.size()) {
            return;
        }
        chars.get(start).rangeStarts = add(chars.get(start).rangeStarts, range);
        chars.get(end).rangeEnds = add(chars.get(end).rangeEnds, range);
    }

    /**
     * 字元個數，即 dataStream 的長度
     */
    public int length() {
        return chars.size();
    }

    // ========== 表格結構 ==========

    /**
     * 表格開始字元的位置
     *
     * @return 找不到時為 -1
     */
    int findTable(String tableId) {
        for (int i = 0; i < chars.size(); i++) {
            Ch ch = chars.get(i);
            if (ch.c == TABLE_START && Objects.equals(ch.tableId, tableId)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 表格的各行（不含巢狀表格的行），同 yudao-univer 的 parseTableRowsInStream
     *
     * @param tableStart 表格開始字元的位置
     * @return 每行 [行開始字元的位置, 行結束字元的位置]
     */
    List<int[]> rows(int tableStart) {
        return children(tableStart, TABLE_START, TABLE_END, TABLE_ROW_START, TABLE_ROW_END);
    }

    /**
     * 行裡的各單元格
     *
     * @param rowStart 行開始字元的位置
     * @return 每個單元格 [單元格開始字元的位置, 單元格結束字元的位置]
     */
    List<int[]> cells(int rowStart) {
        return children(rowStart, TABLE_ROW_START, TABLE_ROW_END, TABLE_CELL_START, TABLE_CELL_END);
    }

    /**
     * 在 open 處開始的容器（表格、行）裡，找出直接一層的子項（行、單元格）；更深的巢狀表格跳過
     */
    private List<int[]> children(int open, char openChar, char closeChar, char childStart, char childEnd) {
        List<int[]> result = new ArrayList<>();
        int tableDepth = 0; // 巢狀表格的層數：大於 0 時在巢狀表格裡，其中的行、單元格不算
        int start = -1;
        for (int i = open + 1; i < chars.size(); i++) {
            char c = chars.get(i).c;
            // 1. 巢狀表格：進出時計層數；本層表格結束時停止
            if (c == TABLE_START) {
                tableDepth++;
            } else if (c == TABLE_END) {
                if (tableDepth == 0) {
                    break;
                }
                tableDepth--;
            // 2. 找單元格時，本行結束即停止
            } else if (tableDepth == 0 && openChar == TABLE_ROW_START && c == closeChar) {
                break;
            // 3. 本層的子項：記下開始，遇到結束時成對寫入
            } else if (tableDepth == 0 && c == childStart && start < 0) {
                start = i;
            } else if (tableDepth == 0 && c == childEnd && start >= 0) {
                result.add(new int[]{start, i});
                start = -1;
            }
        }
        return result;
    }

    // ========== 工具 ==========

    Ch at(int index) {
        return index >= 0 && index < chars.size() ? chars.get(index) : null;
    }

    /**
     * 新的編號：字首加 8 位隨機串（如段落 p_、分節 s_、區間 r_）
     */
    static String newId(String prefix) {
        return prefix + RandomUtil.randomString(8);
    }

    /**
     * 取 JSON 物件裡的物件陣列，跳過不是物件的元素；不是陣列、為 null 時返回空列表
     */
    static List<JSONObject> objects(JSONObject object, String key) {
        // 1. 不是陣列：空列表
        Object value = object != null ? object.get(key) : null;
        if (!(value instanceof List)) {
            return Collections.emptyList();
        }
        // 2. 只取物件元素
        List<JSONObject> result = new ArrayList<>();
        for (Object item : (List<?>) value) {
            if (item instanceof JSONObject) {
                result.add((JSONObject) item);
            }
        }
        return result;
    }

    /**
     * 是否頁碼等文件域的區間：rangeType 為 5，properties.yudaoBlockKind 為 docField
     */
    static boolean isDocField(JSONObject range) {
        if (range.getIntValue("rangeType", -1) != RANGE_TYPE_CUSTOM) {
            return false;
        }
        JSONObject properties = range.get("properties") instanceof JSONObject ? range.getJSONObject("properties") : null;
        return properties != null && DOC_FIELD_KIND.equals(properties.getString("yudaoBlockKind"));
    }

    /**
     * 位置是否為 int 範圍內的整數數值；缺失、不是數值、帶小數時不是
     */
    private static boolean isIndex(Object value) {
        if (!(value instanceof Number)) {
            return false;
        }
        try {
            new BigDecimal(value.toString()).intValueExact();
            return true;
        } catch (ArithmeticException | NumberFormatException ex) {
            return false;
        }
    }

    private static List<JSONObject> add(List<JSONObject> list, JSONObject item) {
        List<JSONObject> result = list != null ? list : new ArrayList<>(1);
        result.add(item);
        return result;
    }

    private static List<JSONObject> addAll(List<JSONObject> list, List<JSONObject> items) {
        if (items == null || items.isEmpty()) {
            return list;
        }
        List<JSONObject> result = list != null ? list : new ArrayList<>(items.size());
        result.addAll(items);
        return result;
    }

    /**
     * 複製一個字元上的區間（起點或終點），複製一段字元時用；copies 保證同一區間的起點、終點指向同一份副本
     */
    private static List<JSONObject> copyRanges(List<JSONObject> ranges, Map<JSONObject, JSONObject> copies) {
        if (ranges == null) {
            return null;
        }
        List<JSONObject> result = new ArrayList<>(ranges.size());
        for (JSONObject range : ranges) {
            // 同一個區間只複製一次（起點、終點各遇到一次）；區間換 rangeId，裝飾換 id
            result.add(copies.computeIfAbsent(range, key -> {
                JSONObject copy = key.clone();
                if (copy.containsKey("rangeId")) {
                    copy.put("rangeId", newId("r_"));
                }
                if (copy.containsKey("id")) {
                    copy.put("id", newId("d_"));
                }
                return copy;
            }));
        }
        return result;
    }

    /**
     * 重建 textRuns 時追加一段 [st, ed)：樣式為 null 或區間為空時不寫
     */
    private static void addRun(JSONArray textRuns, JSONObject run, int st, int ed) {
        if (run != null && ed > st) {
            textRuns.add(new JSONObject(run).fluentPut("st", st).fluentPut("ed", ed));
        }
    }

    /**
     * 重建時記下區間、裝飾的起點或終點位置
     *
     * @param items   落在該字元上的區間（起點或終點）
     * @param indexes 區間 → 位置；同一區間只記第一次
     * @param order   記起點時傳入，按第一次出現的順序收集區間；記終點時為 null
     * @param index   字元的新位置
     */
    private static void collect(List<JSONObject> items, Map<JSONObject, Integer> indexes, List<JSONObject> order, int index) {
        if (items == null) {
            return;
        }
        for (JSONObject item : items) {
            // 起點：第一次出現時按順序收集；位置只取第一次
            if (!indexes.containsKey(item) && order != null) {
                order.add(item);
            }
            indexes.putIfAbsent(item, index);
        }
    }

    /**
     * 起止都還在、且起點不在終點之後的區間，寫入新位置
     */
    private static JSONArray spans(List<JSONObject> order, Map<JSONObject, Integer> starts, Map<JSONObject, Integer> ends) {
        JSONArray result = new JSONArray();
        for (JSONObject item : order) {
            Integer start = starts.get(item);
            Integer end = ends.get(item);
            if (start != null && end != null && start <= end) {
                item.put("startIndex", start);
                item.put("endIndex", end);
                result.add(item);
            }
        }
        return result;
    }

    /**
     * 重建出的陣列不為空時才寫回 body（空陣列不寫）
     */
    private static void putIfNotEmpty(JSONObject body, String key, JSONArray array) {
        if (!array.isEmpty()) {
            body.put(key, array);
        }
    }

    /**
     * 超連結地址是否可以保留：協議同宿主 JsoupXssCleaner 的 relaxed 白名單裡 a 標籤的 href（http、https、ftp、mailto），
     * 以及文件內書籤（#名稱）；其餘（javascript:、file:、相對地址等）按普通文書處理
     */
    static boolean isSafeLink(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        // 1. 文件內書籤：# 後要有名稱
        if (url.startsWith("#")) {
            return url.length() > 1;
        }
        // 2. 外部地址：協議不區分大小寫
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("ftp://") || lower.startsWith("mailto:");
    }

    /**
     * 其他按位置引用正文的陣列：原位置換算到新位置；原字元被刪除時取其後第一個保留的字元
     */
    private Object remapIndexes(Object value) {
        // 1. 不是陣列、或正文字來就空：原樣
        if (!(value instanceof List) || chars.isEmpty() && originLength == 0) {
            return value;
        }
        // 2. 逐個元素換算位置欄位；不是物件的元素原樣；位置對映用到時才建
        int[] mapping = null;
        JSONArray result = new JSONArray();
        for (Object item : (List<?>) value) {
            if (!(item instanceof JSONObject)) {
                result.add(item);
                continue;
            }
            JSONObject copy = new JSONObject((JSONObject) item);
            for (String key : INDEX_KEYS) {
                if (copy.get(key) instanceof Number) {
                    mapping = mapping != null ? mapping : buildOriginMapping();
                    int old = Math.max(0, Math.min(originLength, copy.getIntValue(key)));
                    copy.put(key, mapping[old]);
                }
            }
            result.add(copy);
        }
        return result;
    }

    /**
     * 原位置 → 新位置的對映，下標 0 ~ originLength（originLength 對映到正文末尾）
     */
    private int[] buildOriginMapping() {
        // 1. 還保留的原字元：取它的新位置（複製出的多份取第一份）
        int[] mapping = new int[originLength + 1];
        Arrays.fill(mapping, -1);
        for (int i = 0; i < chars.size(); i++) {
            int origin = chars.get(i).origin;
            if (origin >= 0 && origin < originLength && mapping[origin] < 0) {
                mapping[origin] = i;
            }
        }
        // 2. 被刪除的原字元：取其後第一個保留的字元
        mapping[originLength] = chars.size();
        for (int i = originLength - 1; i >= 0; i--) {
            if (mapping[i] < 0) {
                mapping[i] = mapping[i + 1];
            }
        }
        return mapping;
    }

}
