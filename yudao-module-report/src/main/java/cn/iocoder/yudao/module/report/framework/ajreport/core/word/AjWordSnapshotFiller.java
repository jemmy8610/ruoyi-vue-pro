package cn.iocoder.yudao.module.report.framework.ajreport.core.word;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_WORD_TEMPLATE_UNSUPPORTED;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordDocBody.*;

/**
 * 把資料集資料填進 Word 範本快照（Univer IDocumentData），得到預覽快照；匯出 docx 寫的也是同一份結果（D07、D08）
 *
 * 範本合同同 yudao-univer docs 的 fillDatasetIntoDocSnapshot（doc-sdt-utils.ts），按同樣的順序處理：
 * 1. 明細行：範本後設資料（resources 里名為 {@value #TEMPLATE_RESOURCE} 的資源，見 types/doc-sdt.ts 的 IDocTemplateMetadata）
 *    的 tableRowLoops，鍵為「表格編號:行號」，按 listKey 資料集的每行資料複製該行；
 *    repeatHeaderRow（預設是）把明細行上面的行設為跨頁重複的表頭（w:tblHeader），為 false 時這些行都不是表頭；沒有資料時按 emptyStrategy 處理：
 *    keep-blank（預設）留一行、佔位符填空，placeholder 留一行、第一格寫 emptyPlaceholderText（預設「暫無明細資料」）、其餘格清空，
 *    remove 刪掉該行（表格只有這一行時按 keep-blank）。同一表格的多個明細行從下往上展開，行號都按範本裡的行
 * 2. SDT 控制元件（customRanges 裡 rangeType 為 2）：按 properties.bindingPath、dataBinding.xpath、tag 依次取繫結路徑，寫入值
 * 3. 行內佔位符 #{資料集編碼.欄位} 或 ${資料集編碼.欄位}：正文、表格、頁首、頁尾
 * 佔位符的值：明細行裡 listKey 資料集、不帶資料集的欄位（${name}、#{_index}）取目前行（_index 為從 1 開始的行號），沒有資料時整行為空文字；
 * 其他資料集取第一行；資料集沒有資料或欄位為空時為空文字。
 * 欄位路徑同 yudao-univer 的 resolvePathValue：先按完整的欄位名（列名可以帶點號），再按 a.b、a[0].b 逐層取物件屬性、陣列元素
 *
 * 與 yudao-univer 的差異（服務端按顯式配置生成，不做推斷）：
 * 1. 只認顯式配置的明細行，不按資料是否為陣列推斷（D07「服務端應只認顯式的 listKey」）；明細行裡 #{#資料集.欄位} 同 #{資料集.欄位}，
 *    明細行外不支援段落迴圈（#{#資料集.欄位}）、visibleIf 條件顯示、表格公式，這些寫法原樣保留
 * 2. 明細行整行復制：單元格里的多個段落、各段文字樣式、SDT、圖片都保留（yudao-univer 只保留每格第一段的樣式，丟掉行內的 SDT）
 * 3. 佔位符引用的資料集沒有取數（不在報表登記的資料集裡）時原樣保留（明細行沒有資料的空行除外）；取了數但沒有值時寫空文字（yudao-univer 保留佔位符）；
 *    明細行外不帶資料集的 ${欄位} 原樣保留（資料都是資料集的資料行，沒有 yudao-univer 的根級標量）
 * 4. SDT 只寫文字類（text、richText、number、date、dropDownList、comboBox），核取方塊、單選等原樣保留；值同 formatSdtDisplayText：
 *    去掉首尾空白，下拉顯示選項文字、sdtValue 為選項值，日期按 date.format 顯示、date.fullDate 為值的前 10 位；
 *    值為空時連同控制元件一起去掉，不顯示佔位提示
 * 5. 資料裡的換行拆成段落（沿用所在段落的格式），其他控制字元去掉
 * 6. 明細行含跨行合併的單元格、或巢狀表格時拒絕（AJ_WORD_TEMPLATE_UNSUPPORTED），不猜測合併怎麼延伸
 * 7. 生成結果去掉範本後設資料（明細已展開，再填一次會重複展開；示例資料不隨結果輸出）
 * 8. 資料按資料集取數的結果傳入：每個資料集是資料行的列表（為 null 的行跳過），明細行外的佔位符取第一行；
 *    yudao-univer 按物件路徑取值（資料集為陣列時，#{資料集.欄位} 取不到值、原樣保留）
 *
 * @author 芋道原始碼
 */
public final class AjWordSnapshotFiller {

    /**
     * 範本後設資料的資源名，同 yudao-univer 的 YUDAO_DOCS_TEMPLATE_RESOURCE
     */
    public static final String TEMPLATE_RESOURCE = "YUDAO_DOCS_TEMPLATE_RESOURCE";

    /**
     * 行內佔位符，同 yudao-univer 的 INLINE_VALUE_TOKEN_RE：#{路徑} 或 ${路徑}，路徑由字母、數字、_ . [ ] - 組成；
     * 路徑前可帶 #（#{#資料集.欄位}，同 ANY_DATASET_DOT_TOKEN_RE），只在明細行裡按同樣的路徑取值，明細行外原樣保留（不支援段落迴圈）。
     * group(1) 為可選的 #，group(2) 為路徑
     */
    static final Pattern TOKEN = Pattern.compile("[$#]\\{(#?)([\\p{L}\\p{N}_.\\[\\]-]+)}");

    /**
     * 日期值的開頭，同 yudao-univer 的 formatIsoDateByPattern
     */
    private static final Pattern DATE = Pattern.compile("^(\\d{4})[-/年](\\d{1,2})[-/月](\\d{1,2})");

    /**
     * SDT 的 rangeType，見 CustomRangeType
     */
    static final int RANGE_TYPE_SDT = 2;

    /**
     * 寫入值的 SDT 型別；其他型別（核取方塊、單選、多選、圖片等）原樣保留
     */
    private static final Set<String> TEXT_SDT_KINDS = new HashSet<>(Arrays.asList("text", "richText", "number", "date",
            "dropDownList", "comboBox"));

    /**
     * 明細行沒有資料時的處理（範本後設資料 tableRowLoops 的 emptyStrategy）：留一行、佔位符填空（預設）
     */
    private static final String EMPTY_KEEP_BLANK = "keep-blank";
    /**
     * 明細行沒有資料時刪掉該行（表格只有這一行時按 {@link #EMPTY_KEEP_BLANK}）
     */
    private static final String EMPTY_REMOVE = "remove";
    /**
     * 明細行沒有資料時留一行，第一格寫 emptyPlaceholderText，其餘格清空
     */
    private static final String EMPTY_PLACEHOLDER = "placeholder";
    /**
     * emptyPlaceholderText 沒配置時的提示文字
     */
    private static final String DEFAULT_PLACEHOLDER = "暫無明細資料";

    /**
     * 資料：key 為資料集編碼，value 為資料行；沒有取數的資料集不在其中
     */
    private final Map<String, List<JSONObject>> data;
    /**
     * 文件的 drawings：複製明細行裡的圖片時一併複製
     */
    private JSONObject drawings;
    /**
     * 已寫入值的 SDT，避免整篇處理時重複寫
     */
    private final Set<JSONObject> filledRanges = Collections.newSetFromMap(new IdentityHashMap<>());
    /**
     * 明細行展開時被替換掉的圖片塊編號：展開完如果正文裡不再引用，刪掉對應的圖片
     */
    private final Set<String> droppedBlockIds = new HashSet<>();

    private AjWordSnapshotFiller(Map<String, List<JSONObject>> data) {
        this.data = data;
    }

    /**
     * 範本引用的資料集編碼：佔位符、SDT 繫結路徑、明細行的 listKey，按出現順序
     */
    public static Set<String> collectSetCodes(JSONObject snapshot) {
        Set<String> result = new LinkedHashSet<>();
        Map<String, JSONObject> loops = readLoops(snapshot);
        for (JSONObject body : bodies(snapshot)) {
            // #{#資料集.欄位} 只在已配置的明細行裡解析；其他位置原樣顯示，不為它取數
            List<int[]> loopRows = body == snapshot.get("body") ? loopRows(body, loops) : Collections.<int[]>emptyList();
            Matcher matcher = TOKEN.matcher(StrUtil.nullToEmpty(body.getString("dataStream")));
            while (matcher.find()) {
                if (matcher.group(1).isEmpty() || inRows(loopRows, matcher.start())) {
                    addSetCode(result, matcher.group(2));
                }
            }
            for (JSONObject range : objects(body, "customRanges")) {
                if (range.getIntValue("rangeType", -1) == RANGE_TYPE_SDT) {
                    addSetCode(result, sdtBindingPath(range));
                }
            }
        }
        for (JSONObject loop : readLoops(snapshot).values()) {
            if (StrUtil.isNotEmpty(loop.getString("listKey"))) {
                result.add(loop.getString("listKey"));
            }
        }
        return result;
    }

    /**
     * 填數：直接修改並返回傳入的快照
     *
     * @param snapshot 範本快照，呼叫方每次傳入新解析的物件
     * @param data     資料，key 為資料集編碼；只填其中有的資料集
     * @return 填好資料的快照
     */
    public static JSONObject fill(JSONObject snapshot, Map<String, List<JSONObject>> data) {
        // 為 null 的資料行跳過：不當作「沒有資料」，也不讓明細行外取第一行時出錯
        Map<String, List<JSONObject>> rows = new HashMap<>();
        for (Map.Entry<String, List<JSONObject>> entry : data.entrySet()) {
            List<JSONObject> items = new ArrayList<>();
            if (entry.getValue() != null) {
                for (JSONObject item : entry.getValue()) {
                    if (item != null) {
                        items.add(item);
                    }
                }
            }
            rows.put(entry.getKey(), items);
        }
        return new AjWordSnapshotFiller(rows).doFill(snapshot);
    }

    /**
     * 填數的主流程：正文先展開明細行再寫 SDT、佔位符，頁首頁尾只寫 SDT、佔位符，最後去掉不再引用的圖片和範本後設資料
     */
    private JSONObject doFill(JSONObject snapshot) {
        drawings = snapshot.getJSONObject("drawings");
        Map<String, JSONObject> loops = readLoops(snapshot);
        // 1. 正文：先展開明細行，再寫 SDT、行內佔位符
        AjWordDocBody body = AjWordDocBody.parse(snapshot.getJSONObject("body"));
        expandLoops(body, snapshot.getJSONObject("tableSource"), loops);
        fillRegion(body, 0, body.length(), null);
        if (snapshot.get("body") != null) {
            snapshot.put("body", body.toJSON());
        }
        // 2. 頁首、頁尾：寫 SDT、行內佔位符
        for (String key : Arrays.asList("headers", "footers")) {
            JSONObject stories = snapshot.getJSONObject(key);
            if (stories == null) {
                continue;
            }
            for (Object story : stories.values()) {
                if (story instanceof JSONObject && ((JSONObject) story).get("body") instanceof JSONObject) {
                    AjWordDocBody storyBody = AjWordDocBody.parse(((JSONObject) story).getJSONObject("body"));
                    fillRegion(storyBody, 0, storyBody.length(), null);
                    ((JSONObject) story).put("body", storyBody.toJSON());
                }
            }
        }
        // 3. 收尾：去掉不再引用的圖片、範本後設資料
        removeDroppedDrawings(snapshot);
        removeTemplateResource(snapshot);
        return snapshot;
    }

    // ========== 明細行 ==========

    /**
     * 按表格分組，同一表格從下往上展開，範本裡的行號不受前面展開的影響
     */
    private void expandLoops(AjWordDocBody body, JSONObject tableSource, Map<String, JSONObject> loops) {
        Map<String, TreeMap<Integer, JSONObject>> byTable = new LinkedHashMap<>();
        for (JSONObject loop : loops.values()) {
            String tableId = loop.getString("tableId");
            Integer rowIndex = loop.getInteger("rowIndex");
            if (StrUtil.isNotEmpty(tableId) && rowIndex != null && rowIndex >= 0 && StrUtil.isNotEmpty(loop.getString("listKey"))) {
                byTable.computeIfAbsent(tableId, key -> new TreeMap<>(Comparator.reverseOrder())).put(rowIndex, loop);
            }
        }
        for (Map.Entry<String, TreeMap<Integer, JSONObject>> entry : byTable.entrySet()) {
            JSONObject table = tableSource != null ? tableSource.getJSONObject(entry.getKey()) : null;
            for (JSONObject loop : entry.getValue().values()) {
                expandLoop(body, entry.getKey(), table, loop);
            }
        }
    }

    /**
     * 展開一個明細行
     *
     * @param table tableSource 裡的表格定義，可為 null（只改正文）
     */
    private void expandLoop(AjWordDocBody body, String tableId, JSONObject table, JSONObject loop) {
        // 1. 找到範本行；資料集沒有取數時原樣保留
        int tableStart = body.findTable(tableId);
        List<int[]> rows = tableStart >= 0 ? body.rows(tableStart) : Collections.emptyList();
        int rowIndex = loop.getIntValue("rowIndex");
        String listKey = loop.getString("listKey");
        if (rowIndex >= rows.size() || !data.containsKey(listKey)) {
            return;
        }
        int[] row = rows.get(rowIndex);
        JSONArray tableRows = table != null ? table.getJSONArray("tableRows") : null;
        JSONObject rowDefinition = tableRows != null && rowIndex < tableRows.size() ? tableRows.getJSONObject(rowIndex) : null;
        validateLoopRow(body, row, rowDefinition, rowIndex);

        // 2. 跨頁重複表頭，同 yudao-univer：明細行上面的行都設為表頭（第一行同時為 isFirstRow）；
        //    顯式關閉（repeatHeaderRow 為 false）時，上面的行（明細行是第一行時為第一行）都不是表頭，匯出的 docx 不寫 w:tblHeader
        List<JSONObject> items = data.get(listKey) != null ? data.get(listKey) : Collections.emptyList();
        String emptyStrategy = StrUtil.blankToDefault(loop.getString("emptyStrategy"), EMPTY_KEEP_BLANK);
        if (tableRows != null) {
            if (Boolean.FALSE.equals(loop.getBoolean("repeatHeaderRow"))) {
                for (int h = 0; h < Math.max(1, rowIndex) && h < tableRows.size(); h++) {
                    tableRows.getJSONObject(h).put("repeatHeaderRow", 0);
                }
            } else {
                for (int h = 0; h < rowIndex && h < tableRows.size(); h++) {
                    if (h == 0) {
                        tableRows.getJSONObject(h).put("isFirstRow", 1);
                    }
                    tableRows.getJSONObject(h).put("repeatHeaderRow", 1);
                }
            }
        }

        // 3. 沒有資料且刪除：去掉這一行（表格只剩這一行時按 keep-blank，表格不能沒有行）
        collectBlockIds(body, row[0], row[1] + 1);
        if (items.isEmpty() && EMPTY_REMOVE.equals(emptyStrategy) && rows.size() > 1) {
            body.remove(row[0], row[1] + 1);
            if (rowDefinition != null) {
                tableRows.remove(rowIndex);
                if (rowIndex == 0 && !tableRows.isEmpty()) {
                    tableRows.getJSONObject(0).put("isFirstRow", 1);
                }
            }
            return;
        }

        // 4. 按資料行復制範本行：先複製出所有副本，再替換掉範本行，逐個副本寫入目前資料行
        List<JSONObject> effective = items.isEmpty() ? Collections.singletonList(null) : items;
        List<List<AjWordDocBody.Ch>> copies = new ArrayList<>(effective.size());
        for (int i = 0; i < effective.size(); i++) {
            copies.add(body.copy(row[0], row[1] + 1, drawings));
        }
        body.remove(row[0], row[1] + 1);
        int position = row[0];
        for (int i = 0; i < effective.size(); i++) {
            List<AjWordDocBody.Ch> copy = copies.get(i);
            body.chars.addAll(position, copy);
            int length = copy.size();
            Scope scope = new Scope(listKey, effective.get(i), i);
            if (effective.get(i) == null && EMPTY_PLACEHOLDER.equals(emptyStrategy)) {
                length += fillPlaceholder(body, position, StrUtil.blankToDefault(loop.getString("emptyPlaceholderText"), DEFAULT_PLACEHOLDER));
            } else {
                length += fillRegion(body, position, position + length, scope);
            }
            position += length;
        }

        // 5. 行定義同樣複製：副本都不是表頭；明細行是第一行時，第一個副本為 isFirstRow
        if (rowDefinition != null) {
            tableRows.remove(rowIndex);
            for (int i = 0; i < effective.size(); i++) {
                JSONObject copy = JSON.parseObject(rowDefinition.toJSONString());
                copy.put("isFirstRow", rowIndex == 0 && i == 0 ? 1 : 0);
                copy.put("repeatHeaderRow", 0);
                tableRows.add(rowIndex + i, copy);
            }
        }
    }

    /**
     * 明細行不能含跨行合併的單元格（rowSpan 大於 1，或是被上面合併覆蓋的 0），也不能含巢狀表格
     */
    private static void validateLoopRow(AjWordDocBody body, int[] row, JSONObject rowDefinition, int rowIndex) {
        for (int i = row[0] + 1; i < row[1]; i++) {
            if (body.chars.get(i).c == TABLE_START) {
                throw exception(AJ_WORD_TEMPLATE_UNSUPPORTED, "明細行（第 " + (rowIndex + 1) + " 行）裡不能有巢狀表格");
            }
        }
        for (JSONObject cell : objects(rowDefinition, "tableCells")) {
            Integer rowSpan = cell.getInteger("rowSpan");
            if (rowSpan != null && rowSpan != 1) {
                throw exception(AJ_WORD_TEMPLATE_UNSUPPORTED, "明細行（第 " + (rowIndex + 1) + " 行）裡不能有跨行合併的單元格");
            }
        }
    }

    /**
     * 沒有資料、按 placeholder 處理：第一格只留佔位文字（可多行），其餘格清空；每格保留第一段的段落格式。
     * 行裡的 SDT 一併去掉：否則區間會落到佔位文字上，整篇寫 SDT 時又被資料覆蓋
     *
     * @param rowStart 行開始字元的位置
     * @return 長度變化
     */
    private static int fillPlaceholder(AjWordDocBody body, int rowStart, String placeholder) {
        int delta = 0;
        List<int[]> cells = body.cells(rowStart);
        if (!cells.isEmpty()) {
            for (int i = rowStart; i <= cells.get(cells.size() - 1)[1]; i++) {
                AjWordDocBody.Ch ch = body.chars.get(i);
                if (ch.rangeStarts != null) {
                    ch.rangeStarts.removeIf(range -> range.getIntValue("rangeType", -1) == RANGE_TYPE_SDT);
                }
                if (ch.rangeEnds != null) {
                    ch.rangeEnds.removeIf(range -> range.getIntValue("rangeType", -1) == RANGE_TYPE_SDT);
                }
            }
        }
        for (int c = cells.size() - 1; c >= 0; c--) {
            int[] cell = cells.get(c);
            // 1. 第一段之後、單元格結尾分節之前的內容（其餘段落）刪掉
            int firstParagraph = indexOf(body, PARAGRAPH, cell[0] + 1, cell[1]);
            int sectionBreak = cell[1] - 1;
            if (firstParagraph < 0 || body.chars.get(sectionBreak).c != SECTION_BREAK) {
                continue;
            }
            if (sectionBreak > firstParagraph + 1) {
                delta -= sectionBreak - firstParagraph - 1;
                body.remove(firstParagraph + 1, sectionBreak);
            }
            // 2. 第一段的文字換成佔位文字（第一格，換行拆成段落）或清空
            delta += replaceWithParagraphs(body, cell[0] + 1, firstParagraph, c == 0 ? placeholder : "");
        }
        return delta;
    }

    // ========== SDT、行內佔位符 ==========

    /**
     * 明細行內的資料範圍：listKey 資料集取 item（沒有資料時為 null），行號 index 從 0 開始
     */
    private static final class Scope {

        private final String listKey;
        private final JSONObject item;
        private final int index;

        private Scope(String listKey, JSONObject item, int index) {
            this.listKey = listKey;
            this.item = item;
            this.index = index;
        }

    }

    /**
     * 在 [start, end) 裡先寫 SDT，再替換行內佔位符
     *
     * @param scope 明細行的資料範圍；整篇處理時為 null
     * @return 長度變化
     */
    private int fillRegion(AjWordDocBody body, int start, int end, Scope scope) {
        int delta = fillSdts(body, start, end, scope);
        return delta + replaceTokens(body, start, end + delta, scope);
    }

    /**
     * 寫 SDT：從後往前，前面的位置不受影響
     */
    private int fillSdts(AjWordDocBody body, int start, int end, Scope scope) {
        // 1. 找出範圍內的 SDT 起止
        Map<JSONObject, Integer> starts = new IdentityHashMap<>();
        List<int[]> spans = new ArrayList<>();
        List<JSONObject> ranges = new ArrayList<>();
        for (int i = start; i < end; i++) {
            AjWordDocBody.Ch ch = body.chars.get(i);
            if (ch.rangeStarts != null) {
                for (JSONObject range : ch.rangeStarts) {
                    if (range.getIntValue("rangeType", -1) == RANGE_TYPE_SDT && !filledRanges.contains(range)) {
                        starts.put(range, i);
                    }
                }
            }
            if (ch.rangeEnds != null) {
                for (JSONObject range : ch.rangeEnds) {
                    Integer rangeStart = starts.remove(range);
                    if (rangeStart != null) {
                        spans.add(new int[]{rangeStart, i});
                        ranges.add(range);
                    }
                }
            }
        }
        // 2. 從後往前寫入值
        int delta = 0;
        for (int k = spans.size() - 1; k >= 0; k--) {
            JSONObject range = ranges.get(k);
            JSONObject properties = range.getJSONObject("properties") != null ? range.getJSONObject("properties") : new JSONObject();
            String kind = StrUtil.blankToDefault(properties.getString("yudaoKind"), StrUtil.blankToDefault(properties.getString("kind"), "text"));
            String value = TEXT_SDT_KINDS.contains(kind) ? resolve(sdtBindingPath(range), scope) : null;
            if (value == null) {
                continue;
            }
            value = value.trim(); // 同 formatSdtDisplayText 的 strVal
            filledRanges.add(range);
            int[] span = spans.get(k);
            String text = displayText(properties, kind, value);
            if (text.isEmpty()) { // 值為空：連同控制元件去掉
                body.chars.get(span[0]).rangeStarts.remove(range);
                body.chars.get(span[1]).rangeEnds.remove(range);
            } else {
                JSONObject copy = new JSONObject(properties);
                copy.put("showingPlaceholder", false);
                copy.put("sdtValue", normalizedValue(properties, kind, value));
                if ("date".equals(kind)) { // 日期控制元件讀回時取 date.fullDate，需同步更新
                    JSONObject date = properties.getJSONObject("date") != null ? new JSONObject(properties.getJSONObject("date")) : new JSONObject();
                    date.put("fullDate", copy.getString("sdtValue"));
                    date.put("format", dateFormat(properties));
                    copy.put("date", date);
                }
                range.put("properties", copy);
            }
            int replaced = replaceWithParagraphs(body, span[0], span[1] + 1, text);
            delta += replaced;
            // 有值時換成「已填寫」的樣式，同 yudao-univer 的 computeSdtVisualStyle（不再是佔位提示的灰字）
            if (!text.isEmpty()) {
                JSONObject run = new JSONObject();
                run.put("ts", sdtFilledStyle(properties, text, value));
                for (int i = span[0], n = span[0] + replaced + (span[1] + 1 - span[0]); i < n; i++) {
                    body.chars.get(i).run = run;
                }
            }
        }
        return delta;
    }

    /**
     * 已填寫的 SDT 的文字樣式，同 yudao-univer 的 matchSdtHighlightRule、computeSdtVisualStyle（只寫文字類，不是核取方塊、單選）：
     * 命中 highlightRules 關鍵字時按規則高亮；否則只讀控制元件為琥珀色，繫結資料的為淺綠底，其餘為淺藍底
     */
    private static JSONObject sdtFilledStyle(JSONObject properties, String text, String value) {
        JSONObject style = new JSONObject();
        // 1. 高亮規則：關鍵字不區分大小寫，按順序取第一個命中的
        String target = (text + " " + value).trim().toLowerCase();
        for (JSONObject rule : objects(properties, "highlightRules")) {
            String keyword = StrUtil.trimToEmpty(rule.getString("keyword")).toLowerCase();
            if (keyword.isEmpty() || !target.contains(keyword)) {
                continue;
            }
            boolean warning = "warning".equals(rule.getString("level"));
            style.put("bg", rgb(StrUtil.blankToDefault(rule.getString("backgroundColor"), warning ? "#fef3c7" : "#fee2e2")));
            style.put("cl", rgb(StrUtil.blankToDefault(rule.getString("textColor"), warning ? "#b45309" : "#b91c1c")));
            style.put("bl", 1);
            return style;
        }
        // 2. 按鎖定、繫結（繫結只看 bindingPath、dataBinding.xpath，不看 tag）
        JSONObject dataBinding = properties.getJSONObject("dataBinding");
        String bindingPath = StrUtil.blankToDefault(properties.getString("bindingPath"),
                dataBinding != null ? dataBinding.getString("xpath") : null);
        String lock = properties.getString("lock");
        boolean readOnly = "contentLocked".equals(lock) || "sdtContentLocked".equals(lock);
        style.put("bg", rgb(readOnly ? "#fef3c7" : StrUtil.isNotEmpty(bindingPath) ? "#ecfdf5" : "#eff6ff"));
        style.put("cl", rgb(readOnly ? "#92400e" : "#0f172a"));
        style.put("bl", 0);
        return style;
    }

    private static JSONObject rgb(String color) {
        JSONObject result = new JSONObject();
        result.put("rgb", color);
        return result;
    }

    /**
     * 替換行內佔位符：已是填數生成的文字不再解析；從後往前替換
     */
    private int replaceTokens(AjWordDocBody body, int start, int end, Scope scope) {
        // 1. 找出範圍內的佔位符
        StringBuilder text = new StringBuilder(end - start);
        for (int i = start; i < end; i++) {
            text.append(body.chars.get(i).c);
        }
        List<int[]> spans = new ArrayList<>();
        List<String> values = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(text);
        while (matcher.find()) {
            String value = matcher.group(1).isEmpty() || scope != null ? resolve(matcher.group(2), scope) : null;
            if (value != null && !containsGenerated(body, start + matcher.start(), start + matcher.end())) {
                spans.add(new int[]{start + matcher.start(), start + matcher.end()});
                values.add(value);
            }
        }
        // 2. 從後往前替換
        int delta = 0;
        for (int k = spans.size() - 1; k >= 0; k--) {
            delta += replaceWithParagraphs(body, spans.get(k)[0], spans.get(k)[1], values.get(k));
        }
        return delta;
    }

    /**
     * 替換文字：換行拆成段落，新段落沿用其後第一個段落的格式；其他控制字元去掉（製表符保留）
     *
     * @return 長度變化
     */
    private static int replaceWithParagraphs(AjWordDocBody body, int start, int end, String value) {
        String text = value.replace("\r\n", "\n").replace('\r', '\n');
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                sb.append(PARAGRAPH);
            } else if (c >= ' ' || c == TAB) {
                sb.append(c);
            }
        }
        int delta = body.replace(start, end, sb.toString());
        if (sb.indexOf(String.valueOf(PARAGRAPH)) < 0) {
            return delta;
        }
        // 新生成的段落結束符：掛上其後第一個段落的格式（新編號）
        int nextParagraph = indexOf(body, PARAGRAPH, start + sb.length(), body.length());
        JSONObject template = nextParagraph >= 0 ? body.chars.get(nextParagraph).paragraph : null;
        for (int i = start; i < start + sb.length(); i++) {
            AjWordDocBody.Ch ch = body.chars.get(i);
            if (ch.c == PARAGRAPH) {
                ch.paragraph = template != null ? JSON.parseObject(template.toJSONString()) : new JSONObject();
                ch.paragraph.put("paragraphId", newId("p_"));
            }
        }
        return delta;
    }

    /**
     * 取佔位符、SDT 繫結路徑的值
     *
     * 明細行裡同 yudao-univer 顯式 listKey 的 replaceRowCellTokens：沒有資料時都為空文字；listKey 資料集的欄位、
     * 不帶資料集的 _index 與欄位（${name}、#{_index}）取目前行；其他路徑目前行有值時取目前行，否則按下面明細行外的規則。
     * 不帶資料集的欄位目前行沒有時為空文字（yudao-univer 回退到根資料的標量，這裡的資料都是資料集的資料行，沒有根級標量）
     *
     * @param path  資料集編碼.欄位；明細行裡也可以是目前行的欄位
     * @param scope 明細行的資料範圍，可為 null
     * @return 值的文字；明細行外不是「資料集編碼.欄位」、或資料集沒有取數時為 null（原樣保留）
     */
    private String resolve(String path, Scope scope) {
        if (StrUtil.isEmpty(path)) {
            return null;
        }
        int dot = path.indexOf('.');
        boolean setPath = dot > 0 && dot < path.length() - 1;
        // 1. 明細行：目前行
        if (scope != null) {
            String prefix = scope.listKey + ".";
            boolean listPath = path.startsWith(prefix);
            String field = listPath ? path.substring(prefix.length()) : path;
            if (scope.item == null) {
                return "";
            }
            if ("_index".equals(field)) {
                return String.valueOf(scope.index + 1);
            }
            if (listPath || !setPath || scope.item.containsKey(field) || resolvePath(scope.item, field) != null) {
                return format(resolvePath(scope.item, field));
            }
        }
        if (!setPath) {
            return null;
        }
        String setCode = path.substring(0, dot);
        String field = path.substring(dot + 1);
        // 2. 其他資料集：第一行；沒有取數時原樣保留
        if (!data.containsKey(setCode)) {
            return null;
        }
        List<JSONObject> rows = data.get(setCode);
        return rows == null || rows.isEmpty() ? "" : format(resolvePath(rows.get(0), field));
    }

    /**
     * 按欄位路徑取值，同 yudao-univer 的 resolvePathValue：完整的欄位名優先（列名可以帶點號），
     * 否則把 a[0] 換成 a.0，逐層取物件屬性、陣列元素；中途不是物件、陣列時為 null
     */
    static Object resolvePath(Map<String, Object> source, String path) {
        if (source == null || StrUtil.isEmpty(path)) {
            return null;
        }
        if (source.containsKey(path)) {
            return source.get(path);
        }
        Object current = source;
        for (String key : path.replaceAll("\\[(\\d+)]", ".$1").split("\\.")) {
            if (key.isEmpty()) {
                continue;
            }
            if (current instanceof Map) {
                current = ((Map<?, ?>) current).get(key);
            } else if (current instanceof List && key.chars().allMatch(Character::isDigit) && key.length() < 10) {
                List<?> list = (List<?>) current;
                int index = Integer.parseInt(key);
                current = index < list.size() ? list.get(index) : null;
            } else {
                return null;
            }
        }
        return current;
    }

    /**
     * 值的文字：數值按原精度（BigDecimal 不用科學計數法），物件、陣列寫成 JSON
     */
    static String format(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal) {
            return ((BigDecimal) value).toPlainString();
        }
        if (value instanceof Map || value instanceof Collection) {
            return JSON.toJSONString(value);
        }
        return String.valueOf(value);
    }

    /**
     * SDT 顯示的文字，同 yudao-univer 的 formatSdtDisplayText：下拉按選項的顯示文字，日期按格式，其餘為值本身
     */
    private static String displayText(JSONObject properties, String kind, String value) {
        if (value.isEmpty()) {
            return value;
        }
        if ("dropDownList".equals(kind) || "comboBox".equals(kind)) {
            JSONObject item = matchListItem(properties, value);
            return item != null ? StrUtil.blankToDefault(item.getString("displayText"), value) : value;
        }
        if ("date".equals(kind)) {
            return formatDate(value, dateFormat(properties));
        }
        return value;
    }

    /**
     * SDT 的 sdtValue，同 formatSdtDisplayText 的 normalizedValue：下拉為選項值，日期為前 10 位，其餘為值本身
     */
    private static String normalizedValue(JSONObject properties, String kind, String value) {
        if ("dropDownList".equals(kind) || "comboBox".equals(kind)) {
            JSONObject item = matchListItem(properties, value);
            return item != null && item.getString("value") != null ? item.getString("value") : value;
        }
        if ("date".equals(kind)) {
            return value.substring(0, Math.min(10, value.length()));
        }
        return value;
    }

    /**
     * 下拉、組合框的選項：value 或 displayText 與傳入的值相等的第一項，沒有時為 null
     */
    private static JSONObject matchListItem(JSONObject properties, String value) {
        for (JSONObject item : objects(properties, "listItems")) {
            if (value.equals(item.getString("value")) || value.equals(item.getString("displayText"))) {
                return item;
            }
        }
        return null;
    }

    /**
     * 日期控制元件的顯示格式（date.format），沒配置時為 YYYY-MM-DD
     */
    private static String dateFormat(JSONObject properties) {
        JSONObject date = properties.getJSONObject("date");
        return StrUtil.blankToDefault(date != null ? date.getString("format") : null, "YYYY-MM-DD");
    }

    /**
     * 日期的顯示，同 yudao-univer 的 formatIsoDateByPattern：開頭是「年-月-日」（- / 年月日分隔）時按格式補零輸出，否則原樣
     */
    private static String formatDate(String value, String format) {
        Matcher matcher = DATE.matcher(value);
        if (!matcher.find()) {
            return value;
        }
        String yyyy = matcher.group(1);
        String mm = StrUtil.padPre(matcher.group(2), 2, '0');
        String dd = StrUtil.padPre(matcher.group(3), 2, '0');
        if ("YYYY年MM月DD日".equals(format)) {
            return yyyy + "年" + mm + "月" + dd + "日";
        }
        if ("YYYY/MM/DD".equals(format)) {
            return yyyy + "/" + mm + "/" + dd;
        }
        return yyyy + "-" + mm + "-" + dd;
    }

    /**
     * SDT 的繫結路徑：同 yudao-univer 的 parseSdtRangeToResolved，bindingPath、dataBinding.xpath、tag 依次取
     */
    static String sdtBindingPath(JSONObject range) {
        JSONObject properties = range.getJSONObject("properties");
        if (properties == null) {
            return null;
        }
        if (StrUtil.isNotEmpty(properties.getString("bindingPath"))) {
            return properties.getString("bindingPath");
        }
        JSONObject dataBinding = properties.getJSONObject("dataBinding");
        if (dataBinding != null && StrUtil.isNotEmpty(dataBinding.getString("xpath"))) {
            return dataBinding.getString("xpath");
        }
        return properties.getString("tag");
    }

    // ========== 範本後設資料 ==========

    /**
     * 範本後設資料裡的明細行配置，key 為「表格編號:行號」
     */
    static Map<String, JSONObject> readLoops(JSONObject snapshot) {
        JSONObject metadata = readTemplateMetadata(snapshot);
        JSONObject loops = metadata != null ? metadata.getJSONObject("tableRowLoops") : null;
        Map<String, JSONObject> result = new LinkedHashMap<>();
        if (loops != null) {
            for (Map.Entry<String, Object> entry : loops.entrySet()) {
                if (entry.getValue() instanceof JSONObject) {
                    result.put(entry.getKey(), (JSONObject) entry.getValue());
                }
            }
        }
        return result;
    }

    /**
     * 範本後設資料：resources 裡 name 為 {@value #TEMPLATE_RESOURCE} 的 data（JSON 字串）；解析失敗時同 yudao-univer 視為沒有
     */
    static JSONObject readTemplateMetadata(JSONObject snapshot) {
        for (JSONObject resource : objects(snapshot, "resources")) {
            if (TEMPLATE_RESOURCE.equals(resource.getString("name")) && resource.get("data") instanceof String) {
                try {
                    return JSON.parseObject(resource.getString("data"));
                } catch (RuntimeException ex) {
                    return null;
                }
            }
        }
        return null;
    }

    /**
     * 去掉結果裡的範本後設資料：明細行已展開，留著會被再次填數時重複展開
     */
    private static void removeTemplateResource(JSONObject snapshot) {
        JSONArray resources = snapshot.getJSONArray("resources");
        if (resources != null) {
            resources.removeIf(resource -> resource instanceof JSONObject
                    && TEMPLATE_RESOURCE.equals(((JSONObject) resource).getString("name")));
        }
    }

    // ========== 工具 ==========

    /**
     * 正文、頁首、頁尾的 body
     */
    static List<JSONObject> bodies(JSONObject snapshot) {
        List<JSONObject> result = new ArrayList<>();
        if (snapshot.get("body") instanceof JSONObject) {
            result.add(snapshot.getJSONObject("body"));
        }
        for (String key : Arrays.asList("headers", "footers")) {
            JSONObject stories = snapshot.getJSONObject(key);
            if (stories == null) {
                continue;
            }
            for (Object story : stories.values()) {
                if (story instanceof JSONObject && ((JSONObject) story).get("body") instanceof JSONObject) {
                    result.add(((JSONObject) story).getJSONObject("body"));
                }
            }
        }
        return result;
    }

    /**
     * 正文裡已配置的明細行位置：每項為 [行開始, 行結束]，同 expandLoop 的取行方式
     */
    private static List<int[]> loopRows(JSONObject body, Map<String, JSONObject> loops) {
        if (loops.isEmpty()) {
            return Collections.emptyList();
        }
        AjWordDocBody doc = AjWordDocBody.parse(body);
        List<int[]> result = new ArrayList<>();
        for (JSONObject loop : loops.values()) {
            String tableId = loop.getString("tableId");
            Integer rowIndex = loop.getInteger("rowIndex");
            if (StrUtil.isEmpty(tableId) || rowIndex == null || rowIndex < 0 || StrUtil.isEmpty(loop.getString("listKey"))) {
                continue;
            }
            int tableStart = doc.findTable(tableId);
            List<int[]> rows = tableStart >= 0 ? doc.rows(tableStart) : Collections.<int[]>emptyList();
            if (rowIndex < rows.size()) {
                result.add(rows.get(rowIndex));
            }
        }
        return result;
    }

    private static boolean inRows(List<int[]> rows, int index) {
        for (int[] row : rows) {
            if (index >= row[0] && index <= row[1]) {
                return true;
            }
        }
        return false;
    }

    private static void addSetCode(Set<String> setCodes, String path) {
        int dot = path != null ? path.indexOf('.') : -1;
        if (dot > 0 && dot < path.length() - 1) {
            setCodes.add(path.substring(0, dot));
        }
    }

    private static int indexOf(AjWordDocBody body, char c, int from, int to) {
        for (int i = Math.max(0, from); i < Math.min(to, body.length()); i++) {
            if (body.chars.get(i).c == c) {
                return i;
            }
        }
        return -1;
    }

    private static boolean containsGenerated(AjWordDocBody body, int start, int end) {
        for (int i = start; i < end; i++) {
            if (body.chars.get(i).generated) {
                return true;
            }
        }
        return false;
    }

    private void collectBlockIds(AjWordDocBody body, int start, int end) {
        for (int i = start; i < end; i++) {
            JSONObject block = body.chars.get(i).customBlock;
            if (block != null && block.getString("blockId") != null) {
                droppedBlockIds.add(block.getString("blockId"));
            }
        }
    }

    /**
     * 明細行展開時替換掉的圖片塊，正文、頁首、頁尾都不再引用時刪掉對應的圖片
     */
    private void removeDroppedDrawings(JSONObject snapshot) {
        if (droppedBlockIds.isEmpty() || drawings == null) {
            return;
        }
        Set<String> referenced = new HashSet<>();
        for (JSONObject body : bodies(snapshot)) {
            for (JSONObject block : objects(body, "customBlocks")) {
                referenced.add(block.getString("blockId"));
            }
        }
        for (String blockId : droppedBlockIds) {
            if (!referenced.contains(blockId)) {
                drawings.remove(blockId);
            }
        }
        // 繪製順序：去掉已刪的，補上複製出的
        JSONArray order = snapshot.getJSONArray("drawingsOrder");
        if (order != null) {
            order.removeIf(id -> !drawings.containsKey(String.valueOf(id)));
            for (String id : drawings.keySet()) {
                if (!order.contains(id)) {
                    order.add(id);
                }
            }
        }
    }

}
