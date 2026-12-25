package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.hutool.core.util.ArrayUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.apache.poi.ss.usermodel.DataFormatter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjExcelSheetConstants.*;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjUniverSnapshotUtil.*;

/**
 * Univer 工作簿快照讀成內部模型（工作表陣列），供展開、公式重算、圖表、xlsx、PDF、Word 的既有演算法使用（上游跟進 AF.24），
 * 對應關係見 {@link AjUniverSnapshotWriter} 的類註解，這裡是反方向，另有：
 * 1. 樣式：單元格樣式疊加在所在列、行的樣式之上（Univer 的顯示規則）；工作表預設樣式隻影響 Univer 的顯示，不帶進內部模型，
 *    例外是對齊，兩邊沒有設定時的含義不同，要換算才能讓匯出與設計器裡看到的一致：
 *    垂直：內部模型沒有設定是居中，Univer 沒有設定是靠下，所以沒有設定的單元格按工作表預設（沒有則靠下）換算；
 *    水平：內部模型沒有設定時匯出 xlsx 靠左，Univer 沒有設定是「常規」（數值靠右、邏輯值居中、文字靠左）。工作表有預設水平對齊
 *    （遷移來的、設計器新建的工作表都是靠左）時不必換算；沒有預設的工作表（設計器裡新加的、匯入的 xlsx）按值的型別寫出
 * 2. 行高：顯式行高取 h；沒有顯式行高、Univer 按內容自動撐高過的行取自動行高 ah，匯出與設計器裡看到的一致
 * 3. 公式：自動填充出來的共享公式（只有第一格帶公式文字，其餘只帶共享編號 si）按相對位置還原成各自的公式文字；
 *    內部模型需要的計算鏈 calcChain 按公式格重建
 * 4. 合併區域裡被蓋住、快照裡又有內容的格帶上指向左上角的 mc，同內部模型的約定（匯出據此跳過被蓋住的格）；沒有內容的不補單元格
 * 5. 內部模型用不到的 Univer 自有內容（凍結、縮放、行列樣式、其他外掛的資源等）暫存在工作表上，寫出器原樣寫回
 *
 * 結果供報表展開、預覽和匯出使用。
 *
 * @author 芋道原始碼
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AjUniverSnapshotReader {

    /**
     * 工作表裡由讀取器解釋、不進暫存的鍵
     */
    private static final String[] SHEET_KEYS = {"id", "name", "hidden", "rowCount", "columnCount", KEY_SHEET_CELL_DATA, KEY_MERGE_DATA,
            "defaultRowHeight", "defaultColumnWidth"};
    /**
     * 工作簿裡由讀取器解釋、不進暫存的鍵
     */
    private static final String[] WORKBOOK_KEYS = {KEY_STYLES, KEY_SHEET_ORDER, KEY_SHEETS};
    /**
     * 公式裡的單元格引用：可帶 $ 的列字母加行號；前面不是字母、數字、下劃線、點、感嘆號之外的引用起點由呼叫處判斷
     */
    private static final Pattern CELL_REFERENCE = Pattern.compile("(\\$?)([A-Za-z]{1,3})(\\$?)(\\d{1,7})");

    /**
     * 快照讀成內部模型的工作表陣列，順序同 sheetOrder
     *
     * @param snapshot 已驗證的快照，見 AjUniverSnapshotUtil#parse
     */
    public static List<JSONObject> read(JSONObject snapshot) {
        // 1. 工作簿共用的樣式表、各工作表的繪圖（圖片、圖表）
        JSONObject styles = object(snapshot.get(KEY_STYLES));
        JSONObject sheetMap = object(snapshot.get(KEY_SHEETS));
        JSONObject drawings = drawings(snapshot);
        // 2. 按 sheetOrder 逐個讀工作表；parse 已驗證過編號都存在
        List<JSONObject> result = new ArrayList<>();
        List<?> order = (List<?>) snapshot.get(KEY_SHEET_ORDER);
        for (int i = 0; i < order.size(); i++) {
            String sheetId = (String) order.get(i);
            JSONObject sheet = readSheet(object(sheetMap.get(sheetId)), sheetId, i, styles,
                    drawings == null ? null : object(drawings.get(sheetId)));
            result.add(sheet);
        }
        // 3. 工作簿級：檢視設定、暫存放在第一個工作表上
        JSONObject first = result.get(0);
        JSONObject viewConfig = getViewConfig(snapshot);
        if (viewConfig != null) {
            first.put(KEY_VIEW_CONFIG, copy(viewConfig));
        }
        first.put(KEY_WORKBOOK_STASH, workbookStash(snapshot, styles));
        return result;
    }

    /**
     * 工作簿的暫存：讀取器不解釋的鍵原樣留下；custom 去掉格式版本標記與檢視設定（寫出器重新生成），繪圖資源由圖片、圖表重建
     */
    private static JSONObject workbookStash(JSONObject snapshot, JSONObject styles) {
        // 1. 讀取器不解釋的鍵深複製一份，與原快照脫鉤
        JSONObject stash = new JSONObject();
        for (Map.Entry<String, Object> entry : snapshot.entrySet()) {
            if (!ArrayUtil.contains(WORKBOOK_KEYS, entry.getKey()) && entry.getValue() != null) {
                stash.put(entry.getKey(), copy(entry.getValue()));
            }
        }
        // 2. custom：格式版本標記、檢視設定由寫出器重新生成
        JSONObject custom = object(stash.get(KEY_CUSTOM));
        if (custom != null) {
            custom.remove(KEY_FORMAT);
            custom.remove(KEY_CUSTOM_VIEW_CONFIG);
        }
        // 3. 預設樣式：樣式編號換成樣式物件，原因見 resolveStyles
        if (stash.get(KEY_DEFAULT_STYLE) instanceof String) {
            JSONObject resolved = style(stash.get(KEY_DEFAULT_STYLE), styles);
            if (resolved == null) {
                stash.remove(KEY_DEFAULT_STYLE);
            } else {
                stash.put(KEY_DEFAULT_STYLE, copy(resolved));
            }
        }
        // 4. 資源：去掉繪圖資源（寫出器按圖片、圖表重建），其他外掛的原樣保留
        if (stash.get(KEY_RESOURCES) instanceof List) {
            JSONArray resources = new JSONArray();
            for (Object item : (List<?>) stash.get(KEY_RESOURCES)) {
                JSONObject resource = object(item);
                if (resource != null && !RESOURCE_DRAWING.equals(resource.get("name"))) {
                    resources.add(resource);
                }
            }
            stash.put(KEY_RESOURCES, resources);
        }
        return stash;
    }

    /**
     * 繪圖資源：{工作表編號: {data: {繪圖編號: 繪圖項}, order: [...]}}；沒有或解析失敗時返回 null
     */
    private static JSONObject drawings(JSONObject snapshot) {
        if (!(snapshot.get(KEY_RESOURCES) instanceof List)) {
            return null;
        }
        // 找到繪圖外掛的資源：它的 data 是 JSON 文字，解析一次；解析失敗按沒有圖片、圖表處理，不影響單元格
        for (Object item : (List<?>) snapshot.get(KEY_RESOURCES)) {
            JSONObject resource = object(item);
            if (resource == null || !RESOURCE_DRAWING.equals(resource.get("name")) || !(resource.get("data") instanceof String)
                    || ((String) resource.get("data")).isEmpty()) {
                continue;
            }
            try {
                return object(JSON.parse((String) resource.get("data")));
            } catch (RuntimeException ex) {
                return null;
            }
        }
        return null;
    }

    // ========== 工作表 ==========

    /**
     * 一個快照工作表讀成內部模型的工作表：基本資訊、行列、單元格（含邊框、公式、合併）、圖片圖表，其餘鍵暫存，規則見類註解
     *
     * @param source   快照的工作表
     * @param sheetId  工作表編號，同時作為內部模型的 index
     * @param position 在 sheetOrder 裡的位置：第一個是目前工作表（status 為 1），沒有名稱時按它起名
     * @param styles   工作簿的樣式表
     * @param drawing  本表的繪圖資源 {data, order}，沒有時為 null
     * @return 內部模型的工作表
     */
    private static JSONObject readSheet(JSONObject source, String sheetId, int position, JSONObject styles, JSONObject drawing) {
        JSONObject sheet = new JSONObject();
        sheet.put(KEY_NAME, source.get("name") == null ? "Sheet" + (position + 1) : source.get("name").toString());
        sheet.put("index", sheetId);
        sheet.put("order", position);
        sheet.put("status", position == 0 ? 1 : 0);
        sheet.put("hide", toInt(source.get("hidden")) != null && toInt(source.get("hidden")) != 0 ? 1 : 0);
        Integer rowCount = toInt(source.get("rowCount"));
        Integer columnCount = toInt(source.get("columnCount"));
        if (rowCount != null && rowCount > 0) {
            sheet.put("row", rowCount);
        }
        if (columnCount != null && columnCount > 0) {
            sheet.put("column", columnCount);
        }
        // 預設行高、列寬：快照是整格間距，內部模型不含 1 畫素網格線
        Integer defaultRowHeight = toInt(source.get("defaultRowHeight"));
        Integer defaultColumnWidth = toInt(source.get("defaultColumnWidth"));
        sheet.put("defaultRowHeight", defaultRowHeight == null || defaultRowHeight <= 1 ? INTERNAL_DEFAULT_ROW_HEIGHT : defaultRowHeight - 1);
        sheet.put("defaultColWidth", defaultColumnWidth == null || defaultColumnWidth <= 1 ? INTERNAL_DEFAULT_COLUMN_WIDTH : defaultColumnWidth - 1);

        // 1. 行列：長度、隱藏；行、列樣式留給單元格疊加
        JSONObject config = new JSONObject();
        JSONObject rowData = object(source.get(KEY_ROW_DATA));
        JSONObject columnData = object(source.get(KEY_COLUMN_DATA));
        readAxis(rowData, "h", true, config, "rowlen", KEY_ROW_HIDDEN);
        readAxis(columnData, "w", false, config, "columnlen", "colhidden");

        // 2. 單元格、邊框、公式
        JSONObject defaultStyle = style(source.get(KEY_DEFAULT_STYLE), styles);
        Integer defaultVertical = defaultStyle == null ? null : toInt(defaultStyle.get("vt"));
        Integer defaultHorizontal = defaultStyle == null ? null : toInt(defaultStyle.get("ht"));
        boolean generalAlign = defaultHorizontal == null || defaultHorizontal < 1 || defaultHorizontal > 3;
        JSONArray cellData = new JSONArray();
        JSONArray borderInfo = new JSONArray();
        JSONArray calcChain = new JSONArray();
        TreeMap<Long, JSONObject> values = new TreeMap<>(); // 位置 → 值物件
        JSONObject matrix = object(source.get(KEY_SHEET_CELL_DATA));
        Map<String, Object[]> sharedFormulas = sharedFormulas(matrix);
        if (matrix != null) {
            for (Map.Entry<String, Object> rowEntry : matrix.entrySet()) {
                Integer r = toInt(rowEntry.getKey());
                JSONObject row = object(rowEntry.getValue());
                if (r == null || row == null || r < 0 || r > MAX_ROW_INDEX) {
                    continue;
                }
                JSONObject rowStyle = rowData == null || object(rowData.get(rowEntry.getKey())) == null ? null
                        : style(object(rowData.get(rowEntry.getKey())).get("s"), styles);
                for (Map.Entry<String, Object> cellEntry : row.entrySet()) {
                    Integer c = toInt(cellEntry.getKey());
                    JSONObject cell = object(cellEntry.getValue());
                    if (c == null || cell == null || c < 0 || c > MAX_COLUMN_INDEX) {
                        continue;
                    }
                    JSONObject columnStyle = columnData == null || object(columnData.get(cellEntry.getKey())) == null ? null
                            : style(object(columnData.get(cellEntry.getKey())).get("s"), styles);
                    JSONObject composed = compose(columnStyle, rowStyle, style(cell.get("s"), styles));
                    JSONObject v = readCell(cell, composed, defaultVertical, r, c, sharedFormulas);
                    if (generalAlign && !v.containsKey("ht") && v.get(KEY_VALUE) != null && !v.containsKey(KEY_MERGE_CELL)) {
                        // 沒有預設水平對齊的工作表：數值靠右、邏輯值居中，同 Univer 的顯示；文字靠左是內部模型的預設，不寫
                        if (v.get(KEY_VALUE) instanceof Number) {
                            v.put("ht", 2);
                        } else if (v.get(KEY_VALUE) instanceof Boolean) {
                            v.put("ht", 0);
                        }
                    }
                    JSONObject border = composed == null ? null : borderValue(object(composed.get("bd")), r, c);
                    if (border != null) {
                        borderInfo.add(new JSONObject().fluentPut("rangeType", "cell").fluentPut("value", border));
                    }
                    if (v.isEmpty()) {
                        continue; // 空單元格（含只有邊框的）：內部模型裡邊框在 borderInfo，不需要單元格
                    }
                    values.put(cellKey(r, c), v);
                }
            }
        }

        // 3. 合併：左上角帶 rs、cs；被蓋住的格有內容時帶上指向左上角的 mc
        JSONObject merge = new JSONObject();
        if (source.get(KEY_MERGE_DATA) instanceof List) {
            for (Object item : (List<?>) source.get(KEY_MERGE_DATA)) {
                JSONObject range = object(item);
                Integer startRow = range == null ? null : toInt(range.get("startRow"));
                Integer endRow = range == null ? null : toInt(range.get("endRow"));
                Integer startColumn = range == null ? null : toInt(range.get("startColumn"));
                Integer endColumn = range == null ? null : toInt(range.get("endColumn"));
                if (startRow == null || endRow == null || startColumn == null || endColumn == null || startRow < 0 || startColumn < 0
                        || endRow < startRow || endColumn < startColumn || endRow > MAX_ROW_INDEX || endColumn > MAX_COLUMN_INDEX
                        || (endRow == startRow && endColumn == startColumn)) {
                    continue;
                }
                JSONObject mc = new JSONObject().fluentPut(KEY_ROW, startRow).fluentPut(KEY_COLUMN, startColumn)
                        .fluentPut(KEY_ROW_SPAN, endRow - startRow + 1).fluentPut(KEY_COLUMN_SPAN, endColumn - startColumn + 1);
                merge.put(startRow + "_" + startColumn, mc);
                for (int r = startRow; r <= endRow; r++) {
                    for (int c = startColumn; c <= endColumn; c++) {
                        boolean main = r == startRow && c == startColumn;
                        JSONObject v = values.get(cellKey(r, c));
                        if (v == null) {
                            if (!main) {
                                continue;
                            }
                            v = new JSONObject();
                            values.put(cellKey(r, c), v);
                        }
                        v.put(KEY_MERGE_CELL, main ? copy(mc)
                                : new JSONObject().fluentPut(KEY_ROW, startRow).fluentPut(KEY_COLUMN, startColumn));
                    }
                }
            }
        }
        for (Map.Entry<Long, JSONObject> entry : values.entrySet()) {
            int r = keyRow(entry.getKey());
            int c = keyColumn(entry.getKey());
            cellData.add(new JSONObject().fluentPut(KEY_ROW, r).fluentPut(KEY_COLUMN, c).fluentPut(KEY_VALUE, entry.getValue()));
            if (entry.getValue().get(KEY_FORMULA) != null) {
                calcChain.add(new JSONObject().fluentPut(KEY_ROW, r).fluentPut(KEY_COLUMN, c).fluentPut("index", sheetId));
            }
        }
        if (!merge.isEmpty()) {
            config.put(KEY_MERGE, merge);
        }
        if (!borderInfo.isEmpty()) {
            config.put("borderInfo", borderInfo);
        }
        sheet.put(KEY_CELL_DATA, cellData);
        sheet.put(KEY_CONFIG, config);
        if (!calcChain.isEmpty()) {
            sheet.put(KEY_CALC_CHAIN, calcChain);
        }

        // 4. 圖片、圖表
        readDrawings(drawing, sheet, source,
                new AjUniverSnapshotWriter.Axis(object(config.get("rowlen")), object(config.get(KEY_ROW_HIDDEN)),
                        sheet.getIntValue("defaultRowHeight"), MAX_ROW_INDEX),
                new AjUniverSnapshotWriter.Axis(object(config.get("columnlen")), object(config.get("colhidden")),
                        sheet.getIntValue("defaultColWidth"), MAX_COLUMN_INDEX));

        // 5. 暫存：讀取器不解釋的鍵
        JSONObject stash = new JSONObject();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            if (!ArrayUtil.contains(SHEET_KEYS, entry.getKey()) && entry.getValue() != null) {
                stash.put(entry.getKey(), copy(entry.getValue()));
            }
        }
        stash.put("id", sheetId);
        resolveStyles(stash, styles);
        sheet.put(KEY_SHEET_STASH, stash);
        return sheet;
    }

    /**
     * 暫存裡的樣式編號（工作表預設樣式、行樣式、列樣式）換成樣式物件：寫出器重建樣式表，舊編號原樣寫回去就查不到了。
     * 寫出器再把這些樣式登記進新的樣式表、寫新編號；查不到的編號去掉
     */
    private static void resolveStyles(JSONObject stash, JSONObject styles) {
        // 1. 工作表預設樣式：另記標記，寫出器據此仍寫成編號（見 KEY_STYLE_REF）
        if (stash.get(KEY_DEFAULT_STYLE) instanceof String) {
            JSONObject resolved = style(stash.get(KEY_DEFAULT_STYLE), styles);
            if (resolved == null) {
                stash.remove(KEY_DEFAULT_STYLE);
            } else {
                stash.put(KEY_DEFAULT_STYLE, copy(resolved));
                stash.put(KEY_STYLE_REF, 1);
            }
        }
        // 2. 行、列樣式：rowData、columnData 每項的 s；寫出器見到樣式物件就登記成編號
        for (String key : new String[]{KEY_ROW_DATA, KEY_COLUMN_DATA}) {
            JSONObject data = object(stash.get(key));
            if (data == null) {
                continue;
            }
            for (Object value : data.values()) {
                JSONObject item = object(value);
                if (item == null || !(item.get("s") instanceof String)) {
                    continue;
                }
                JSONObject resolved = style(item.get("s"), styles);
                if (resolved == null) {
                    item.remove("s");
                } else {
                    item.put("s", copy(resolved));
                }
            }
        }
    }

    /**
     * 行高、列寬、隱藏：快照的長度是整格間距，減 1 得內部模型的長度；行另認自動行高，見類註解
     */
    private static void readAxis(JSONObject data, String lengthKey, boolean row, JSONObject config, String lengthsKey, String hiddenKey) {
        if (data == null) {
            return;
        }
        // 1. 按下標排序，下標無效的條目丟棄
        JSONObject lengths = new JSONObject();
        JSONObject hidden = new JSONObject();
        TreeMap<Integer, JSONObject> sorted = new TreeMap<>();
        for (Map.Entry<String, Object> entry : data.entrySet()) {
            Integer index = toInt(entry.getKey());
            if (index != null && index >= 0 && object(entry.getValue()) != null) {
                sorted.put(index, object(entry.getValue()));
            }
        }
        // 2. 長度（減去網格線的 1 畫素）、隱藏（內部模型記成 {下標: 0}）
        for (Map.Entry<Integer, JSONObject> entry : sorted.entrySet()) {
            JSONObject item = entry.getValue();
            Double length = toDouble(item.get(lengthKey));
            if (row && (length == null || isTrue(item.get("ia")) || item.get("ia") == null)) {
                // 沒有顯式行高，或行高交給 Univer 自動撐高：有自動行高時以它為準
                Double auto = toDouble(item.get("ah"));
                if (auto != null && (length == null || auto > length)) {
                    length = auto;
                }
            }
            if (length != null && length >= 1) {
                lengths.put(String.valueOf(entry.getKey()), (int) Math.round(length) - 1);
            }
            if (isTrue(item.get("hd"))) {
                hidden.put(String.valueOf(entry.getKey()), 0);
            }
        }
        // 3. 沒有內容時不寫，同內部模型的預設
        if (!lengths.isEmpty()) {
            config.put(lengthsKey, lengths);
        }
        if (!hidden.isEmpty()) {
            config.put(hiddenKey, hidden);
        }
    }

    // ========== 單元格 ==========

    /**
     * @return 樣式物件：編號時查 styles 表；沒有時返回 null
     */
    private static JSONObject style(Object value, JSONObject styles) {
        if (value instanceof String) {
            return styles == null ? null : object(styles.get(value));
        }
        return object(value);
    }

    /**
     * 列、行、單元格樣式依次疊加，後面的覆蓋前面的；都沒有時返回 null
     */
    private static JSONObject compose(JSONObject columnStyle, JSONObject rowStyle, JSONObject cellStyle) {
        if (columnStyle == null && rowStyle == null) {
            return cellStyle;
        }
        JSONObject composed = new JSONObject();
        for (JSONObject style : new JSONObject[]{columnStyle, rowStyle, cellStyle}) {
            if (style != null) {
                composed.putAll(style);
            }
        }
        return composed;
    }

    /**
     * 單元格讀成值物件：值與型別、公式、富文字、樣式、擴充套件屬性
     */
    private static JSONObject readCell(JSONObject cell, JSONObject style, Integer defaultVertical, int r, int c,
                                       Map<String, Object[]> sharedFormulas) {
        JSONObject v = new JSONObject();
        JSONObject pattern = style == null ? null : object(style.get("n"));
        String fa = pattern != null && pattern.get("pattern") instanceof String && !((String) pattern.get("pattern")).isEmpty()
                ? (String) pattern.get("pattern") : "General";
        // 1. 值與型別
        JSONObject custom = object(cell.get(KEY_CUSTOM));
        JSONArray runs = richRuns(object(cell.get("p")));
        Object value = cell.get("v");
        Integer type = toInt(cell.get("t"));
        JSONObject body = object(cell.get("p")) == null ? null : object(object(cell.get("p")).get("body"));
        JSONObject customRanges = body != null && body.get("customRanges") instanceof List && !((List<?>) body.get("customRanges")).isEmpty()
                ? new JSONObject().fluentPut("dataStream", body.get("dataStream")).fluentPut("customRanges", copy(body.get("customRanges"))) : null;
        if (runs != null && customRanges != null && runs.size() == 1 && ((JSONObject) runs.get(0)).size() == 1
                && ((JSONObject) runs.get(0)).get(KEY_VALUE) instanceof String && ((String) ((JSONObject) runs.get(0)).get(KEY_VALUE)).indexOf('\n') < 0) {
            // 只有超連結、沒有分段字型的單行文字：按普通文字讀，見 KEY_CUSTOM_RANGES
            value = ((JSONObject) runs.get(0)).get(KEY_VALUE);
            type = VALUE_TYPE_STRING;
            runs = null;
            v.put(KEY_CUSTOM_RANGES, customRanges);
        }
        if (runs != null) {
            JSONObject ct = new JSONObject().fluentPut("fa", fa).fluentPut("t", "inlineStr").fluentPut(KEY_INLINE_STRINGS, runs);
            if (customRanges != null) {
                ct.put(KEY_CUSTOM_RANGES, customRanges);
            }
            v.put(KEY_CELL_TYPE, ct);
        } else if (value != null) {
            // 值型別：custom 裡記了的以它為準，否則按值與格式得出，見 AjUniverSnapshotUtil#naturalType
            Object mark = custom == null ? null : custom.get(KEY_CELL_TYPE_MARK);
            String cellType = mark instanceof String && ((String) mark).length() == 1 && "nsdebg".contains((String) mark)
                    ? (String) mark : naturalType(value, type, fa);
            if ((type != null && type == VALUE_TYPE_BOOLEAN) || value instanceof Boolean) {
                boolean flag = isTrue(value) || "TRUE".equalsIgnoreCase(value.toString());
                v.put(KEY_VALUE, flag);
                v.put(KEY_DISPLAY, flag ? "TRUE" : "FALSE");
            } else if (value instanceof Number && (type == null || type == VALUE_TYPE_NUMBER)) {
                v.put(KEY_VALUE, value);
                // 顯示文字按數字格式，同 AjExcelSheetExpander 展開數值時的寫法
                v.put(KEY_DISPLAY, "General".equals(fa) ? plain((Number) value) : format((Number) value, fa));
            } else {
                String text = value instanceof Number ? plain((Number) value) : value.toString();
                v.put(KEY_VALUE, text);
                v.put(KEY_DISPLAY, text);
            }
            v.put(KEY_CELL_TYPE, new JSONObject().fluentPut("fa", fa).fluentPut("t", cellType));
        } else if (!"General".equals(fa)) {
            v.put(KEY_CELL_TYPE, new JSONObject().fluentPut("fa", fa).fluentPut("t", naturalType("", VALUE_TYPE_STRING, fa)));
        }
        // 2. 公式：共享公式按相對位置還原
        Object formula = cell.get("f");
        if (!(formula instanceof String) || ((String) formula).isEmpty()) {
            Object[] origin = cell.get("si") instanceof String ? sharedFormulas.get(cell.get("si")) : null;
            formula = origin == null ? null : shiftFormula((String) origin[2], r - (Integer) origin[0], c - (Integer) origin[1]);
        }
        if (formula instanceof String && !((String) formula).isEmpty()) {
            v.put(KEY_FORMULA, ((String) formula).startsWith("=") ? formula : "=" + formula);
        }
        // 3. 樣式、擴充套件屬性
        readStyle(style, v, defaultVertical);
        if (custom != null) {
            for (String key : new String[]{KEY_AUTO, KEY_EXPAND, KEY_GROUP, KEY_HIDE_IF}) {
                if (custom.get(key) != null) {
                    v.put(key, custom.get(key));
                }
            }
        }
        return v;
    }

    /**
     * 樣式讀成值物件上的鍵，列舉換算是寫出器的反方向，見 AjUniverSnapshotWriter#toStyle
     *
     * @param defaultVertical 工作表預設的垂直對齊，沒有時為 null
     */
    private static void readStyle(JSONObject style, JSONObject v, Integer defaultVertical) {
        if (style != null) {
            // 1. 字型、背景色
            readFont(style, v);
            String bg = rgb(style.get("bg"));
            if (bg != null) {
                v.put("bg", bg);
            }
            // 2. 水平對齊、換行、旋轉：列舉值換算，取值不在範圍內的不寫（按內部模型的預設）
            Integer ht = toInt(style.get("ht"));
            if (ht != null && ht >= 1 && ht <= 3) {
                v.put("ht", ht == 2 ? 0 : ht == 1 ? 1 : 2);
            }
            Integer tb = toInt(style.get("tb"));
            if (tb != null && tb >= 1 && tb <= 3) {
                v.put("tb", tb == 2 ? 0 : tb == 1 ? 1 : 2);
            }
            JSONObject rotation = object(style.get("tr"));
            if (rotation != null) {
                Integer angle = toInt(rotation.get("a"));
                int tr = isTrue(rotation.get("v")) ? 3 : angle == null ? 0 : angle == -45 ? 1 : angle == 45 ? 2
                        : angle == -90 ? 4 : angle == 90 ? 5 : 0;
                if (tr > 0) {
                    v.put("tr", tr);
                }
            }
        }
        // 3. 垂直對齊：單元格沒有設定時按工作表預設，再沒有是 Univer 的靠下；居中是內部模型的預設值，不寫
        Integer vt = style == null ? null : toInt(style.get("vt"));
        if (vt == null || vt < 1 || vt > 3) {
            vt = defaultVertical == null || defaultVertical < 1 || defaultVertical > 3 ? 3 : defaultVertical;
            if (vt == 2) {
                return;
            }
        }
        v.put("vt", vt == 2 ? 0 : vt == 1 ? 1 : 2);
    }

    /**
     * 字型樣式：單元格與富文字的文字區間共用
     */
    private static void readFont(JSONObject style, JSONObject v) {
        // 字型名、字號（整數讀成整數）、粗體、斜體、顏色、刪除線、下劃線；開關類只在為真時寫，鍵名換成內部模型的
        Object ff = style.get("ff");
        if (ff instanceof String && !((String) ff).isEmpty()) {
            v.put("ff", ff);
        }
        Double fs = toDouble(style.get("fs"));
        if (fs != null && fs > 0) {
            v.put("fs", fs == Math.rint(fs) ? (Object) fs.intValue() : fs);
        }
        if (isTrue(style.get("bl"))) {
            v.put("bl", 1);
        }
        if (isTrue(style.get("it"))) {
            v.put("it", 1);
        }
        String fc = rgb(style.get("cl"));
        if (fc != null) {
            v.put("fc", fc);
        }
        JSONObject strike = object(style.get("st"));
        if (strike != null && isTrue(strike.get("s"))) {
            v.put("cl", 1);
        }
        JSONObject underline = object(style.get("ul"));
        if (underline != null && isTrue(underline.get("s"))) {
            v.put("ul", 1); // 匯出讀 ul
            v.put("un", 1); // AjExcelPreviewUtil 把換行文字拆成富文欄位時複製的是 un
        }
    }

    /**
     * @return 顏色物件 {rgb} 裡的顏色文字，如 #FF0000；沒有時返回 null；只認 rgb，其他寫法（如主題色 th）按沒有顏色處理
     */
    private static String rgb(Object color) {
        JSONObject object = object(color);
        Object rgb = object == null ? null : object.get("rgb");
        return rgb instanceof String && !((String) rgb).isEmpty() ? (String) rgb : null;
    }

    /**
     * 數值按數字格式得出顯示文字；格式無法應用時退回數值本身的文字
     */
    private static String format(Number number, String fa) {
        try {
            return new DataFormatter().formatRawCellContents(number.doubleValue(), -1, fa);
        } catch (RuntimeException ex) {
            return plain(number);
        }
    }

    /**
     * 數值的常規顯示文字：整數（絕對值小於 1e15，double 能精確表示）不帶小數點，BigDecimal 去掉小數末尾的 0 且不用科學計數法，
     * 其他同 toString。hutool 的 NumberUtil.toStr 對 1.23456789012E11 這類 double 仍是科學計數法，所以不替換
     */
    private static String plain(Number number) {
        if (number instanceof BigDecimal) {
            return ((BigDecimal) number).stripTrailingZeros().toPlainString();
        }
        double value = number.doubleValue();
        return value == Math.rint(value) && Math.abs(value) < 1e15 ? String.valueOf((long) value) : number.toString();
    }

    /**
     * 富文字文件 → 文欄位：按文字區間切開，段落（\r）還原成段內換行；沒有內容時返回 null
     */
    private static JSONArray richRuns(JSONObject document) {
        // 1. 資料流去掉文件結尾的 \r\n
        JSONObject body = document == null ? null : object(document.get("body"));
        Object stream = body == null ? null : body.get("dataStream");
        if (!(stream instanceof String)) {
            return null;
        }
        String text = (String) stream;
        if (text.endsWith("\r\n")) {
            text = text.substring(0, text.length() - 2);
        }
        if (text.isEmpty()) {
            return null;
        }
        // 2. 文字區間按起點排序，區間之外的文字是沒有樣式的段
        TreeMap<Integer, JSONObject> runs = new TreeMap<>();
        if (body.get("textRuns") instanceof List) {
            for (Object item : (List<?>) body.get("textRuns")) {
                JSONObject run = object(item);
                Integer start = run == null ? null : toInt(run.get("st"));
                Integer end = run == null ? null : toInt(run.get("ed"));
                if (start != null && end != null && start >= 0 && end > start) {
                    runs.put(start, run);
                }
            }
        }
        // 3. 依次切段：區間前的空隙是無樣式段，區間本身帶字型樣式；重疊的區間從上一段的終點接著切
        JSONArray result = new JSONArray();
        int position = 0;
        for (Map.Entry<Integer, JSONObject> entry : runs.entrySet()) {
            int start = Math.min(Math.max(entry.getKey(), position), text.length());
            int end = Math.min(toInt(entry.getValue().get("ed")), text.length());
            if (start > position) {
                result.add(new JSONObject().fluentPut(KEY_VALUE, lines(text.substring(position, start))));
            }
            if (end > start) {
                JSONObject run = new JSONObject().fluentPut(KEY_VALUE, lines(text.substring(start, end)));
                JSONObject style = object(entry.getValue().get("ts"));
                if (style != null) {
                    readFont(style, run);
                }
                result.add(run);
                position = end;
            }
        }
        if (position < text.length()) {
            result.add(new JSONObject().fluentPut(KEY_VALUE, lines(text.substring(position))));
        }
        return result.isEmpty() ? null : result;
    }

    /**
     * 段落符 \r 還原成內部模型富文欄位裡的換行 \r\n
     */
    private static String lines(String text) {
        return text.replace("\r", "\r\n");
    }

    /**
     * 單元格四條邊 → borderInfo 的單格條目 {row_index, col_index, l, r, t, b}；沒有邊時返回 null
     */
    private static JSONObject borderValue(JSONObject bd, int r, int c) {
        if (bd == null) {
            return null;
        }
        // 逐條邊：線型編號兩邊相同（1 ~ 13），無效的邊跳過；沒有顏色時按黑色
        JSONObject value = new JSONObject().fluentPut("row_index", r).fluentPut("col_index", c);
        boolean any = false;
        for (String side : new String[]{"l", "r", "t", "b"}) {
            JSONObject line = object(bd.get(side));
            Integer style = line == null ? null : toInt(line.get("s"));
            if (style == null || style < 1 || style > 13) {
                continue;
            }
            String color = rgb(line.get("cl"));
            value.put(side, new JSONObject().fluentPut("style", style).fluentPut("color", color == null ? "#000000" : color));
            any = true;
        }
        return any ? value : null;
    }

    // ========== 公式 ==========

    /**
     * 共享公式的起點：共享編號 → {行, 列, 公式文字}，取第一個帶公式文字的格
     */
    private static Map<String, Object[]> sharedFormulas(JSONObject matrix) {
        Map<String, Object[]> origins = new HashMap<>();
        if (matrix == null) {
            return origins;
        }
        // 遍歷所有帶共享編號與公式文字的格；同一編號有多個時取最靠上、再靠左的（矩陣遍歷順序不保證按行列排序）
        for (Map.Entry<String, Object> rowEntry : matrix.entrySet()) {
            Integer r = toInt(rowEntry.getKey());
            JSONObject row = object(rowEntry.getValue());
            if (r == null || row == null) {
                continue;
            }
            for (Map.Entry<String, Object> cellEntry : row.entrySet()) {
                Integer c = toInt(cellEntry.getKey());
                JSONObject cell = object(cellEntry.getValue());
                if (c == null || cell == null || !(cell.get("si") instanceof String) || !(cell.get("f") instanceof String)
                        || ((String) cell.get("f")).isEmpty()) {
                    continue;
                }
                Object[] exists = origins.get(cell.get("si"));
                if (exists == null || r < (Integer) exists[0] || (r.equals(exists[0]) && c < (Integer) exists[1])) {
                    origins.put((String) cell.get("si"), new Object[]{r, c, cell.get("f")});
                }
            }
        }
        return origins;
    }

    /**
     * 公式裡的相對引用按行、列偏移平移，絕對引用（帶 $ 的部分）不動；字串、帶引號的工作表名裡的內容不動。
     * 平移後越界的引用寫成 #REF!
     */
    static String shiftFormula(String formula, int rowOffset, int columnOffset) {
        if (rowOffset == 0 && columnOffset == 0) {
            return formula;
        }
        // 從左到右掃描，每次消費一段：引號內容、單元格引用、識別符號或單個字元
        StringBuilder result = new StringBuilder();
        int i = 0;
        while (i < formula.length()) {
            char ch = formula.charAt(i);
            if (ch == '"' || ch == '\'') { // 字串、帶引號的工作表名：原樣到配對的引號（連寫兩個是轉義）
                int end = i + 1;
                while (end < formula.length()) {
                    if (formula.charAt(end) == ch) {
                        if (end + 1 < formula.length() && formula.charAt(end + 1) == ch) {
                            end += 2;
                            continue;
                        }
                        break;
                    }
                    end++;
                }
                end = Math.min(end + 1, formula.length());
                result.append(formula, i, end);
                i = end;
                continue;
            }
            Matcher matcher = CELL_REFERENCE.matcher(formula);
            matcher.region(i, formula.length());
            // 前面是 [ 的是結構化引用裡的列名（如 Table1[Q1]），不是單元格引用
            boolean boundary = i == 0 || !(Character.isLetterOrDigit(formula.charAt(i - 1)) || formula.charAt(i - 1) == '_'
                    || formula.charAt(i - 1) == '.' || formula.charAt(i - 1) == '[');
            if (boundary && matcher.lookingAt()) {
                // 後面緊跟字母數字、下劃線、( 或 ! 的不是引用：函式名（如 LOG10(）、工作表名（如 Q1!A1 的 Q1）
                int end = matcher.end();
                boolean followed = end < formula.length() && (Character.isLetterOrDigit(formula.charAt(end))
                        || formula.charAt(end) == '_' || formula.charAt(end) == '(' || formula.charAt(end) == '!');
                if (!followed) {
                    result.append(shiftReference(matcher, rowOffset, columnOffset));
                    i = end;
                    continue;
                }
            }
            // 不是引用：整段識別符號（函式名、名稱）原樣跳過，避免從中間再匹配
            if (Character.isLetter(ch) || ch == '_') {
                int end = i + 1;
                while (end < formula.length() && (Character.isLetterOrDigit(formula.charAt(end)) || formula.charAt(end) == '_'
                        || formula.charAt(end) == '.')) {
                    end++;
                }
                result.append(formula, i, end);
                i = end;
                continue;
            }
            result.append(ch);
            i++;
        }
        return result.toString();
    }

    /**
     * 平移一個單元格引用，如 A1 平移 (1, 1) 得 B2，$A1 只平移行
     *
     * @param matcher 匹配到 {@link #CELL_REFERENCE} 的結果：1 列的 $、2 列字母、3 行的 $、4 行號
     * @return 平移後的引用；越界時為 #REF!
     */
    private static String shiftReference(Matcher matcher, int rowOffset, int columnOffset) {
        // 1. 列字母 → 從 0 開始的列下標（A 為 0，Z 為 25，AA 為 26），相對的部分加上偏移
        boolean absoluteColumn = !matcher.group(1).isEmpty();
        boolean absoluteRow = !matcher.group(3).isEmpty();
        int column = 0;
        for (char letter : matcher.group(2).toUpperCase().toCharArray()) {
            column = column * 26 + (letter - 'A' + 1);
        }
        column = column - 1 + (absoluteColumn ? 0 : columnOffset);
        long row = Long.parseLong(matcher.group(4)) - 1 + (absoluteRow ? 0 : rowOffset);
        if (column < 0 || column > MAX_COLUMN_INDEX || row < 0 || row > MAX_ROW_INDEX) {
            return "#REF!";
        }
        // 2. 列下標轉回字母，保留原來的 $
        StringBuilder letters = new StringBuilder();
        for (int index = column; index >= 0; index = index / 26 - 1) {
            letters.insert(0, (char) ('A' + index % 26));
        }
        return matcher.group(1) + letters + matcher.group(3) + (row + 1);
    }

    // ========== 圖片、圖表 ==========

    /**
     * 繪圖項讀成圖片 images、圖表 chart。位置以單元格錨點為準，按行高列寬換算成畫素（兩邊一格佔的畫素相同，見寫出器的類註解）；
     * 沒有錨點時取快取的畫素位置，減去行號列標占的寬高
     */
    private static void readDrawings(JSONObject drawing, JSONObject sheet, JSONObject source,
                                     AjUniverSnapshotWriter.Axis rows, AjUniverSnapshotWriter.Axis columns) {
        JSONObject data = drawing == null ? null : object(drawing.get("data"));
        if (data == null) {
            return;
        }
        // 1. 順序：按 order，order 之外的排在後面
        List<String> ids = new ArrayList<>();
        if (drawing.get("order") instanceof List) {
            for (Object id : (List<?>) drawing.get("order")) {
                if (id instanceof String && data.containsKey(id)) {
                    ids.add((String) id);
                }
            }
        }
        for (String id : data.keySet()) {
            if (!ids.contains(id)) {
                ids.add(id);
            }
        }
        // 2. 逐個繪圖項：沒有型別或位置大小的跳過
        JSONObject images = new JSONObject();
        JSONArray charts = new JSONArray();
        for (String id : ids) {
            JSONObject item = object(data.get(id));
            JSONObject transform = item == null ? null : object(item.get("transform"));
            Integer type = item == null ? null : toInt(item.get("drawingType"));
            Double left = transform == null ? null : toDouble(transform.get("left"));
            Double top = transform == null ? null : toDouble(transform.get("top"));
            Double width = transform == null ? null : toDouble(transform.get("width"));
            Double height = transform == null ? null : toDouble(transform.get("height"));
            if (type == null || left == null || top == null || width == null || height == null) {
                continue;
            }
            // 2.1 左上角：有錨點按錨點換算；沒有時用快取的畫素位置，去掉行號欄、列標欄
            JSONObject anchor = object(item.get("sheetTransform")) != null ? object(item.get("sheetTransform"))
                    : object(item.get("axisAlignSheetTransform"));
            JSONObject from = anchor == null ? null : object(anchor.get("from"));
            Integer fromRow = from == null ? null : toInt(from.get("row"));
            Integer fromColumn = from == null ? null : toInt(from.get("column"));
            if (fromRow != null && fromColumn != null && fromRow >= 0 && fromColumn >= 0) {
                Double rowOffset = toDouble(from.get("rowOffset"));
                Double columnOffset = toDouble(from.get("columnOffset"));
                left = columns.position(fromColumn, columnOffset == null ? 0 : columnOffset);
                top = rows.position(fromRow, rowOffset == null ? 0 : rowOffset);
            } else {
                double[] header = AjUniverSnapshotWriter.headerSize(source);
                left = Math.max(0, left - header[0]);
                top = Math.max(0, top - header[1]);
            }
            // 2.2 圖片帶上繪圖項原文（寫出器在它之上改位置）；圖表只認本系統註冊的元件，其他浮動 DOM 不讀
            if (type == DRAWING_TYPE_IMAGE && item.get("source") instanceof String) {
                // 裁剪：繪圖項的位置是可見區域，srcRect 是整張圖在四邊各超出可見區域的畫素（與位置同一比例，
                // 見 Univer 圖片的 calculateTransformWithSrcRect）；內部模型的 default 是整張圖、crop 是其中的可見區域
                JSONObject srcRect = object(item.get("srcRect"));
                double cropLeft = cropEdge(srcRect, "left");
                double cropTop = cropEdge(srcRect, "top");
                JSONObject box = new JSONObject().fluentPut("left", left - cropLeft).fluentPut("top", top - cropTop)
                        .fluentPut("width", width + cropLeft + cropEdge(srcRect, "right"))
                        .fluentPut("height", height + cropTop + cropEdge(srcRect, "bottom"));
                images.put(id, new JSONObject().fluentPut("type", "3").fluentPut("src", item.get("source"))
                        .fluentPut("default", box)
                        .fluentPut("crop", new JSONObject().fluentPut("width", width).fluentPut("height", height)
                                .fluentPut("offsetLeft", cropLeft).fluentPut("offsetTop", cropTop))
                        .fluentPut(KEY_DRAWING_STASH, copy(item)));
            } else if (type == DRAWING_TYPE_DOM && CHART_COMPONENT_KEY.equals(item.get("componentKey"))) {
                JSONObject chart = object(item.get("data")) == null ? new JSONObject() : object(copy(item.get("data")));
                chart.put("chart_id", id);
                chart.put("left", left);
                chart.put("top", top);
                chart.put("width", width);
                chart.put("height", height);
                charts.add(chart);
            }
        }
        if (!images.isEmpty()) {
            sheet.put(KEY_IMAGES, images);
        }
        if (!charts.isEmpty()) {
            sheet.put(AjExcelChartUtil.KEY_CHART, charts);
        }
    }

    /**
     * @return 裁剪框一邊的畫素數；沒有或為負時按 0（負值表示可見區域超出原圖，內部模型的 crop 只能取原圖之內，按這一邊沒裁剪處理）
     */
    private static double cropEdge(JSONObject srcRect, String key) {
        Double value = srcRect == null ? null : toDouble(srcRect.get(key));
        return value == null || value < 0 ? 0 : value;
    }

}
