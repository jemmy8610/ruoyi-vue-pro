package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONWriter;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjExcelSheetConstants.*;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjUniverSnapshotUtil.*;

/**
 * 內部模型（工作表陣列）寫成 Univer 工作簿快照（上游跟進 AF.24），與 {@link AjUniverSnapshotReader} 成對：
 * 1. 預覽（含匿名分享）：展開、重算之後的工作表寫成快照返回給檢視器，見 {@link #writePreview}。
 *    公式格只下發重算後的值，不下發公式：檢視器不在瀏覽器裡重算，顯示的值與 xlsx、PDF、Word 同出自服務端的 POI；
 *    公式文字另放在單元格 custom.ajFormula，僅供檢視
 *    設計器儲存的範本不經過這裡（前端提交的快照原樣落庫），所以只有預覽這一種寫法
 *
 * 對應關係（內部模型 → 快照）：
 * 1. 行高、列寬：內部模型的 rowlen、columnlen 不含 1 畫素網格線，舊預覽裡一格實際佔「值 + 1」畫素；快照的 h、w 是整格間距，
 *    所以寫出時加 1、讀入時減 1。這樣螢幕上的格子大小、圖片與圖表的畫素位置都和舊預覽相同，匯出用的數值也不變
 * 2. 樣式：集中到快照的 styles 表按編號引用；垂直、水平對齊、換行、旋轉的列舉值兩邊不同，逐項換算，見 {@link #toStyle}
 * 3. 邊框：config.borderInfo（單格、選區兩種）按 AjXlsExportUtil 的規則攤到每個單元格的四條邊；線型編號兩邊相同，原樣傳遞
 * 4. 合併：config.merge → mergeData
 * 5. 富文字（ct.s 文欄位）→ 單元格的 p 文件；段內換行成為段落
 * 6. 圖片 images、圖表 chart → 繪圖資源裡的浮動圖片、浮動 DOM。位置以單元格錨點（所在的格與格內偏移）為準，按行高列寬由畫素位置換算：
 *    Univer 載入時按錨點擺放，繪圖項裡的畫素位置只是快取，而且含行號列標占的寬高（隨是否隱藏行號列標變化）
 * 7. 單元格的擴充套件屬性 auto、expand、group、hideIf → 單元格 custom 的同名鍵；按值與格式推不出來的值型別另記在 custom，
 *    見 AjUniverSnapshotUtil#KEY_CELL_TYPE_MARK
 * 8. 檢視設定 ajViewConfig → 工作簿 custom.ajViewConfig
 * 9. 讀取器暫存的 Univer 自有內容（預設樣式、凍結、縮放、其他外掛的資源等）原樣寫回
 *
 * @author 芋道原始碼
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AjUniverSnapshotWriter {

    /**
     * 預覽用：公式格只寫重算後的值
     *
     * @param sheets 展開、重算後的工作表（內部模型）
     * @return 快照
     */
    public static JSONObject writePreview(List<? extends Map<String, Object>> sheets) {
        // 1. 工作簿：讀取器暫存的鍵原樣寫回，沒有時用預設值
        JSONObject stash = sheets.isEmpty() || sheets.get(0) == null ? null : object(sheets.get(0).get(KEY_WORKBOOK_STASH));
        JSONObject snapshot = new JSONObject();
        String unitId = stash != null && stash.get("id") instanceof String ? stash.getString("id") : "aj-excel";
        snapshot.put("id", unitId);
        snapshot.put("name", stash != null && stash.get("name") instanceof String ? stash.getString("name") : "");
        snapshot.put("appVersion", stash != null && stash.get("appVersion") instanceof String ? stash.getString("appVersion") : APP_VERSION);
        snapshot.put("locale", stash != null && stash.get("locale") instanceof String ? stash.getString("locale") : "zhCN");
        if (stash != null) {
            for (String key : new String[]{KEY_DEFAULT_STYLE, "calculationSettings", "dateSystem"}) {
                if (stash.get(key) != null) {
                    snapshot.put(key, copy(stash.get(key)));
                }
            }
        }

        // 2. 工作表
        StyleTable styles = new StyleTable();
        JSONArray sheetOrder = new JSONArray();
        JSONObject sheetMap = new JSONObject();
        JSONObject drawings = new JSONObject();
        Set<String> usedIds = new HashSet<>();
        for (int i = 0; i < sheets.size(); i++) {
            Map<String, Object> sheet = sheets.get(i);
            if (sheet == null) {
                continue;
            }
            String sheetId = sheetId(sheet, i, usedIds);
            sheetOrder.add(sheetId);
            sheetMap.put(sheetId, writeSheet(sheet, sheetId, unitId, styles, drawings));
        }
        if (sheetOrder.isEmpty()) { // 至少一個工作表
            sheetOrder.add("sheet-1");
            sheetMap.put("sheet-1", new JSONObject().fluentPut("id", "sheet-1").fluentPut("name", "Sheet1")
                    .fluentPut("rowCount", INTERNAL_DEFAULT_ROW_COUNT).fluentPut("columnCount", INTERNAL_DEFAULT_COLUMN_COUNT)
                    .fluentPut(KEY_SHEET_CELL_DATA, new JSONObject()));
        }
        snapshot.put(KEY_STYLES, styles.toJson());
        snapshot.put(KEY_SHEET_ORDER, sheetOrder);
        snapshot.put(KEY_SHEETS, sheetMap);

        // 3. 資源：其他外掛的原樣寫回；繪圖資源按圖片、圖表重建
        JSONArray resources = new JSONArray();
        if (stash != null && stash.get(KEY_RESOURCES) instanceof List) {
            for (Object item : (List<?>) stash.get(KEY_RESOURCES)) {
                JSONObject resource = object(item);
                if (resource != null && !RESOURCE_DRAWING.equals(resource.get("name"))) {
                    resources.add(copy(resource));
                }
            }
        }
        if (!drawings.isEmpty()) {
            resources.add(new JSONObject().fluentPut("name", RESOURCE_DRAWING).fluentPut("data", JSON.toJSONString(drawings)));
        }
        snapshot.put(KEY_RESOURCES, resources);

        // 4. custom：格式版本標記、檢視設定
        JSONObject custom = stash != null && object(stash.get(KEY_CUSTOM)) != null ? (JSONObject) copy(stash.get(KEY_CUSTOM)) : new JSONObject();
        markFormat(custom);
        Object viewConfig = viewConfig(sheets);
        if (viewConfig != null) {
            custom.put(KEY_CUSTOM_VIEW_CONFIG, copy(viewConfig));
        } else {
            custom.remove(KEY_CUSTOM_VIEW_CONFIG);
        }
        snapshot.put(KEY_CUSTOM, custom);
        return snapshot;
    }

    /**
     * 第一個帶檢視設定的工作表上的設定，同 AjXlsExportUtil#getViewConfig
     */
    private static Object viewConfig(List<? extends Map<String, Object>> sheets) {
        for (Map<String, Object> sheet : sheets) {
            if (sheet != null && sheet.get(KEY_VIEW_CONFIG) instanceof Map) {
                return sheet.get(KEY_VIEW_CONFIG);
            }
        }
        return null;
    }

    /**
     * 工作表編號：讀取器暫存的編號優先，其次工作表的 index，都沒有或重複時按序號生成
     */
    private static String sheetId(Map<String, Object> sheet, int position, Set<String> usedIds) {
        JSONObject stash = object(sheet.get(KEY_SHEET_STASH));
        Object id = stash != null && stash.get("id") != null ? stash.get("id") : sheet.get("index");
        String text = id == null ? "" : id.toString().trim();
        if (text.isEmpty() || usedIds.contains(text)) {
            text = "sheet-" + (position + 1);
            while (usedIds.contains(text)) {
                text = text + "-1";
            }
        }
        usedIds.add(text);
        return text;
    }

    // ========== 工作表 ==========

    /**
     * 一個工作表（內部模型）寫成快照的工作表，對應關係見類註解
     *
     * @param sheetId  工作表編號，見 {@link #sheetId}
     * @param unitId   工作簿編號，寫進繪圖項
     * @param styles   工作簿的樣式表，本表用到的樣式登記進去
     * @param drawings 工作簿的繪圖資源，本表有圖片、圖表時放入 {工作表編號: {data, order}}
     * @return 快照的工作表
     */
    private static JSONObject writeSheet(Map<String, Object> sheet, String sheetId, String unitId, StyleTable styles,
                                         JSONObject drawings) {
        // 1. 基本資訊：讀取器暫存的 Univer 自有鍵先寫回，再寫內部模型管的鍵
        JSONObject stash = object(sheet.get(KEY_SHEET_STASH));
        JSONObject out = stash == null ? new JSONObject() : (JSONObject) copy(stash);
        // 預設樣式在快照裡原是樣式編號的：登記進新的樣式表，仍寫編號
        if (out.remove(KEY_STYLE_REF) != null && object(out.get(KEY_DEFAULT_STYLE)) != null) {
            out.put(KEY_DEFAULT_STYLE, styles.intern(object(out.get(KEY_DEFAULT_STYLE))));
        }
        out.put("id", sheetId);
        Object name = sheet.get(KEY_NAME);
        out.put("name", name == null || name.toString().isEmpty() ? "Sheet" + sheetId : name.toString());
        out.put("hidden", isTrue(sheet.get("hide")) ? 1 : 0);
        JSONObject config = object(sheet.get(KEY_CONFIG));
        if (config == null) {
            config = new JSONObject();
        }
        Axis rows = new Axis(object(config.get("rowlen")), object(config.get(KEY_ROW_HIDDEN)),
                positive(sheet.get("defaultRowHeight"), INTERNAL_DEFAULT_ROW_HEIGHT), MAX_ROW_INDEX);
        Axis columns = new Axis(object(config.get("columnlen")), object(config.get("colhidden")),
                positive(sheet.get("defaultColWidth"), INTERNAL_DEFAULT_COLUMN_WIDTH), MAX_COLUMN_INDEX);
        out.put("defaultRowHeight", rows.defaultLength + 1);
        out.put("defaultColumnWidth", columns.defaultLength + 1);

        // 2. 單元格、邊框、合併
        Map<Long, CellDraft> cells = new LinkedHashMap<>();
        int[] used = {-1, -1}; // 用到的最大行號、列號
        readCells(sheet, cells, used);
        applyBorders(config.get("borderInfo"), cells, used);
        JSONArray mergeData = mergeData(sheet, config, cells, used);
        out.put(KEY_MERGE_DATA, mergeData);

        // 3. 行列數：不小於用到的範圍
        int rowCount = Math.max(positive(sheet.get("row"), INTERNAL_DEFAULT_ROW_COUNT), used[0] + 1);
        int columnCount = Math.max(positive(sheet.get("column"), INTERNAL_DEFAULT_COLUMN_COUNT), used[1] + 1);
        out.put("rowCount", Math.min(rowCount, MAX_ROW_INDEX + 1));
        out.put("columnCount", Math.min(columnCount, MAX_COLUMN_INDEX + 1));

        // 4. 單元格矩陣：樣式落到 styles 表
        TreeMap<Integer, TreeMap<Integer, JSONObject>> matrix = new TreeMap<>();
        for (Map.Entry<Long, CellDraft> entry : cells.entrySet()) {
            CellDraft draft = entry.getValue();
            if (draft.style != null && !draft.style.isEmpty()) {
                draft.cell.put("s", styles.intern(draft.style));
            }
            if (draft.cell.isEmpty()) {
                continue;
            }
            matrix.computeIfAbsent(keyRow(entry.getKey()), k -> new TreeMap<>()).put(keyColumn(entry.getKey()), draft.cell);
        }
        JSONObject cellData = new JSONObject();
        for (Map.Entry<Integer, TreeMap<Integer, JSONObject>> row : matrix.entrySet()) {
            JSONObject rowObject = new JSONObject();
            for (Map.Entry<Integer, JSONObject> cell : row.getValue().entrySet()) {
                rowObject.put(String.valueOf(cell.getKey()), cell.getValue());
            }
            cellData.put(String.valueOf(row.getKey()), rowObject);
        }
        out.put(KEY_SHEET_CELL_DATA, cellData);

        // 5. 行高、列寬、隱藏：顯式的行高不讓 Univer 自動撐高（ia 為 0），同舊預覽
        out.put(KEY_ROW_DATA, rows.toData("h", true, stash == null ? null : object(stash.get(KEY_ROW_DATA)), styles));
        out.put(KEY_COLUMN_DATA, columns.toData("w", false, stash == null ? null : object(stash.get(KEY_COLUMN_DATA)), styles));

        // 6. 圖片、圖表
        JSONObject data = new JSONObject();
        JSONArray order = new JSONArray();
        double[] header = headerSize(stash);
        writeImages(sheet.get(KEY_IMAGES), unitId, sheetId, rows, columns, header, data, order);
        writeCharts(sheet.get(AjExcelChartUtil.KEY_CHART), unitId, sheetId, rows, columns, header, data, order);
        if (!data.isEmpty()) {
            drawings.put(sheetId, new JSONObject().fluentPut("data", data).fluentPut("order", order));
        }
        return out;
    }

    /**
     * 行號欄的寬、列標欄的高（畫素），隱藏時為 0：Univer 繪圖項裡快取的畫素位置從畫布左上角算起，含這兩段
     *
     * @return {行號欄的寬, 列標欄的高}
     */
    static double[] headerSize(JSONObject sheet) {
        JSONObject rowHeader = sheet == null ? null : object(sheet.get("rowHeader"));
        JSONObject columnHeader = sheet == null ? null : object(sheet.get("columnHeader"));
        Double width = rowHeader == null ? null : toDouble(rowHeader.get("width"));
        Double height = columnHeader == null ? null : toDouble(columnHeader.get("height"));
        return new double[]{rowHeader != null && isTrue(rowHeader.get("hidden")) ? 0 : width == null ? 46 : width,
                columnHeader != null && isTrue(columnHeader.get("hidden")) ? 0 : height == null ? 20 : height};
    }

    // ========== 單元格 ==========

    /**
     * 組裝中的單元格：樣式先單獨放著，邊框疊加完再落到 styles 表
     */
    private static final class CellDraft {

        private final JSONObject cell = new JSONObject();
        private JSONObject style;

        private JSONObject style() {
            if (style == null) {
                style = new JSONObject();
            }
            return style;
        }

    }

    /**
     * 讀入工作表的單元格 celldata（同一位置後寫的覆蓋先寫的）
     */
    private static void readCells(Map<String, Object> sheet, Map<Long, CellDraft> cells, int[] used) {
        Object cellData = sheet.get(KEY_CELL_DATA);
        if (!(cellData instanceof List)) {
            return;
        }
        // 逐個 {r, c, v} 轉成單元格草稿；缺行號或列號的項跳過
        for (Object item : (List<?>) cellData) {
            JSONObject cell = object(item);
            Integer r = cell == null ? null : toInt(cell.get(KEY_ROW));
            Integer c = cell == null ? null : toInt(cell.get(KEY_COLUMN));
            if (r != null && c != null) {
                putCell(cells, used, r, c, cell.get(KEY_VALUE));
            }
        }
    }

    /**
     * 一個值物件轉成單元格草稿：值、樣式、擴充套件屬性，並更新用到的最大行號、列號。超出 xlsx 範圍、沒有值物件的跳過
     *
     * @param rawValue 內部模型單元格的 v（值物件）
     */
    private static void putCell(Map<Long, CellDraft> cells, int[] used, int r, int c, Object rawValue) {
        if (r < 0 || c < 0 || r > MAX_ROW_INDEX || c > MAX_COLUMN_INDEX || rawValue == null) {
            return;
        }
        // 1. 值物件；不是物件時當作只有值
        CellDraft draft = new CellDraft();
        JSONObject v = rawValue instanceof Map ? object(rawValue) : new JSONObject().fluentPut(KEY_VALUE, rawValue);
        // 2. 值、樣式（邊框之後才疊加，先放在草稿上）、擴充套件屬性
        writeValue(v, draft);
        JSONObject style = toStyle(v);
        if (!style.isEmpty()) {
            draft.style = style;
        }
        writeCustom(v, draft);
        // 3. 同一位置後寫的覆蓋先寫的
        cells.put(cellKey(r, c), draft);
        used[0] = Math.max(used[0], r);
        used[1] = Math.max(used[1], c);
    }

    /**
     * 值、型別、公式、富文字。值型別 ct.t：n 數值、s 字串、b 邏輯、d 日期、g/u 常規、e 錯誤、inlineStr 富文字
     */
    private static void writeValue(JSONObject v, CellDraft draft) {
        JSONObject ct = object(v.get(KEY_CELL_TYPE));
        // 1. 富文字：有文欄位時寫成文件。沒有值的（同匯出，AjXlsExportUtil#getInlineRuns），
        //    以及值型別是富文字的（AjExcelPreviewUtil#applyLineBreaks 把帶換行的文字轉成富文字時保留了值）
        Object raw = v.get(KEY_VALUE);
        if (ct != null && ct.get(KEY_INLINE_STRINGS) instanceof List && (raw == null || raw.toString().trim().isEmpty()
                || "inlineStr".equals(ct.get("t")))) {
            JSONObject document = richText((List<?>) ct.get(KEY_INLINE_STRINGS));
            if (document != null) {
                // 超連結等自定義區間：文字與讀入時相同才寫回（展開、換行處理改過文字的，區間的位置已對不上）
                JSONObject ranges = object(ct.get(KEY_CUSTOM_RANGES));
                JSONObject body = object(document.get("body"));
                if (ranges != null && body.get("dataStream").equals(ranges.get("dataStream"))) {
                    body.put("customRanges", copy(ranges.get("customRanges")));
                }
                draft.cell.put("p", document);
                return;
            }
        }
        // 1.1 帶超連結的普通文字：文字與讀入時相同才寫成帶連結區間的文件，否則按普通文字寫
        JSONObject linked = object(v.get(KEY_CUSTOM_RANGES));
        if (linked != null && raw instanceof String && v.get(KEY_FORMULA) == null && (raw + "\r\n").equals(linked.get("dataStream"))) {
            JSONObject document = richText(Collections.singletonList(new JSONObject().fluentPut(KEY_VALUE, raw)));
            if (document != null) {
                object(document.get("body")).put("customRanges", copy(linked.get("customRanges")));
                draft.cell.put("p", document);
                return;
            }
        }
        // 2. 公式：預覽只下發重算後的值，公式文字放在 custom 裡供檢視
        Object formula = v.get(KEY_FORMULA);
        if (formula instanceof String && !((String) formula).trim().isEmpty()) {
            String text = ((String) formula).trim();
            text = text.startsWith("=") ? text : "=" + text;
            custom(draft).put(KEY_PREVIEW_FORMULA, text);
        }
        // 3. 值：只認 v，同匯出（AjXlsExportUtil#setValueAndFormat）；只有顯示文字 m、沒有 v 的單元格按沒有值處理
        if (raw == null) {
            return;
        }
        String type = ct == null || ct.get("t") == null ? "" : ct.get("t").toString();
        if (raw instanceof Boolean || "b".equals(type)) {
            draft.cell.put("v", isTrue(raw) || "TRUE".equalsIgnoreCase(raw.toString()) ? 1 : 0);
            draft.cell.put("t", VALUE_TYPE_BOOLEAN);
        } else if ("s".equals(type)) { // 字串：數字也是文字，像數字的記成強制文字
            String text = raw instanceof Number ? plain((Number) raw) : raw.toString();
            draft.cell.put("v", text);
            draft.cell.put("t", toNumber(text) != null ? VALUE_TYPE_FORCE_STRING : VALUE_TYPE_STRING);
        } else if (raw instanceof Number) {
            draft.cell.put("v", raw);
            draft.cell.put("t", VALUE_TYPE_NUMBER);
        } else {
            // 數值型別的數字文字（資料集展開出來的）寫成數值，同 AjXlsExportUtil 的 n；其他保持文字
            BigDecimal number = "n".equals(type) ? toNumber(raw.toString()) : null;
            draft.cell.put("v", number != null ? number : raw.toString());
            draft.cell.put("t", number != null ? VALUE_TYPE_NUMBER : VALUE_TYPE_STRING);
        }
        // 4. 值型別：按寫出的值與格式推不出原型別時記在 custom
        if (!type.isEmpty() && "nsdebg".contains(type) && type.length() == 1) {
            Object fa = ct.get("fa");
            String natural = naturalType(draft.cell.get("v"), (Integer) draft.cell.get("t"),
                    fa instanceof String && !((String) fa).isEmpty() ? (String) fa : "General");
            if (!type.equals(natural)) {
                custom(draft).put(KEY_CELL_TYPE_MARK, type);
            }
        }
    }

    /**
     * @return 純十進位制數字文字（最多 15 位有效數字，不會丟精度）對應的數值；其他返回 null
     */
    private static BigDecimal toNumber(String text) {
        String value = text.trim();
        if (value.isEmpty() || value.length() > 17 || !value.matches("-?\\d+(\\.\\d+)?")) {
            return null;
        }
        return value.replace("-", "").replace(".", "").length() > 15 ? null : new BigDecimal(value);
    }

    /**
     * 字串型別單元格里的數字轉成文字：BigDecimal 用 toPlainString，不出現科學計數法；其他數字同 toString。
     * 不去小數末尾的 0（文字要與原值一致，如 1.50），所以不用 hutool 的 NumberUtil.toStr；只有這裡用，不放到全域性工具
     */
    private static String plain(Number number) {
        return number instanceof BigDecimal ? ((BigDecimal) number).toPlainString() : number.toString();
    }

    /**
     * 富文字的文欄位 → 文件：各段文字連成資料流，段內換行成為段落（\r），結尾是 \r\n；有字型樣式的段記成文字區間
     */
    private static JSONObject richText(List<?> runs) {
        // 1. 文欄位連成資料流：換行統一成段落符 \r，空段跳過；有字型樣式的段按 [起點, 終點) 記成文字區間
        StringBuilder stream = new StringBuilder();
        JSONArray textRuns = new JSONArray();
        for (Object item : runs) {
            JSONObject run = object(item);
            Object value = run == null ? null : run.get(KEY_VALUE);
            if (value == null) {
                continue;
            }
            String text = value.toString().replace("\r\n", "\r").replace('\n', '\r');
            if (text.isEmpty()) {
                continue;
            }
            int start = stream.length();
            stream.append(text);
            JSONObject style = toFontStyle(run);
            if (!style.isEmpty()) {
                textRuns.add(new JSONObject().fluentPut("st", start).fluentPut("ed", stream.length()).fluentPut("ts", style));
            }
        }
        if (stream.length() == 0) {
            return null;
        }
        // 2. Univer 文件的結構：資料流以 \r\n 結尾，每個 \r 是一個段落的結尾，最後的 \n 是節的結尾
        stream.append("\r\n");
        JSONArray paragraphs = new JSONArray();
        for (int i = 0; i < stream.length(); i++) {
            if (stream.charAt(i) == '\r') {
                paragraphs.add(new JSONObject().fluentPut("startIndex", i));
            }
        }
        JSONObject body = new JSONObject().fluentPut("dataStream", stream.toString()).fluentPut("textRuns", textRuns)
                .fluentPut("paragraphs", paragraphs)
                .fluentPut("sectionBreaks", new JSONArray().fluentAdd(new JSONObject().fluentPut("startIndex", stream.length() - 1)));
        return new JSONObject().fluentPut("id", "d").fluentPut("documentStyle", new JSONObject()).fluentPut("body", body);
    }

    /**
     * 單元格樣式。列舉換算（內部模型 → 快照）：
     * 垂直 vt：0 居中 → 2，1 上 → 1，2 下 → 3；水平 ht：0 居中 → 2，1 左 → 1，2 右 → 3；
     * 換行 tb：0 截斷 → 2，1 溢位 → 1，2 換行 → 3；旋轉 tr：1 向上 45° → -45，2 向下 45° → 45，3 豎排，4 向上 90° → -90，5 向下 90° → 90
     */
    private static JSONObject toStyle(JSONObject v) {
        // 1. 字型、背景色
        JSONObject style = toFontStyle(v);
        Object bg = v.get("bg");
        if (bg instanceof String && !((String) bg).trim().isEmpty()) {
            style.put("bg", new JSONObject().fluentPut("rgb", ((String) bg).trim()));
        }
        // 2. 對齊、換行、旋轉：列舉值逐項換算，取值不在範圍內的不寫（Univer 按自己的預設顯示）
        Integer ht = toInt(v.get("ht"));
        if (ht != null && ht >= 0 && ht <= 2) {
            style.put("ht", ht == 0 ? 2 : ht == 1 ? 1 : 3);
        }
        Integer vt = toInt(v.get("vt"));
        if (vt != null && vt >= 0 && vt <= 2) {
            style.put("vt", vt == 0 ? 2 : vt == 1 ? 1 : 3);
        }
        Integer tb = toInt(v.get("tb"));
        if (tb != null && tb >= 0 && tb <= 2) {
            style.put("tb", tb == 0 ? 2 : tb == 1 ? 1 : 3);
        }
        Integer tr = toInt(v.get("tr"));
        if (tr != null && tr >= 1 && tr <= 5) {
            JSONObject rotation = new JSONObject();
            rotation.put("a", tr == 1 ? -45 : tr == 2 ? 45 : tr == 4 ? -90 : tr == 5 ? 90 : 0);
            if (tr == 3) {
                rotation.put("v", 1);
            }
            style.put("tr", rotation);
        }
        // 3. 數字格式：常規不寫
        JSONObject ct = object(v.get(KEY_CELL_TYPE));
        Object fa = ct == null ? null : ct.get("fa");
        if (fa instanceof String && !((String) fa).isEmpty() && !"General".equalsIgnoreCase((String) fa)) {
            style.put("n", new JSONObject().fluentPut("pattern", fa));
        }
        return style;
    }

    /**
     * 字型樣式：單元格與富文字的文欄位共用。字型 ff 是字型名，原樣讀寫
     */
    private static JSONObject toFontStyle(JSONObject v) {
        // 字型名、字號（整數寫整數）、粗體、斜體、顏色；開關類只在為真時寫
        JSONObject style = new JSONObject();
        Object ff = v.get("ff");
        if (ff instanceof String && !((String) ff).trim().isEmpty()) {
            style.put("ff", ((String) ff).trim());
        }
        Double fs = toDouble(v.get("fs"));
        if (fs != null && fs > 0) {
            style.put("fs", fs == Math.rint(fs) ? (Object) fs.intValue() : fs);
        }
        if (isTrue(v.get("bl"))) {
            style.put("bl", 1);
        }
        if (isTrue(v.get("it"))) {
            style.put("it", 1);
        }
        Object fc = v.get("fc");
        if (fc instanceof String && !((String) fc).trim().isEmpty()) {
            style.put("cl", new JSONObject().fluentPut("rgb", ((String) fc).trim()));
        }
        if (isTrue(v.get("cl"))) { // 刪除線
            style.put("st", new JSONObject().fluentPut("s", 1));
        }
        if (isTrue(v.get("ul")) || isTrue(v.get("un"))) { // 下劃線：匯出讀 ul，AjExcelPreviewUtil 拆出的富文欄位只帶 un，兩個都認
            style.put("ul", new JSONObject().fluentPut("s", 1));
        }
        return style;
    }

    /**
     * 擴充套件屬性 auto、expand、group、hideIf 寫入單元格 custom
     */
    private static void writeCustom(JSONObject v, CellDraft draft) {
        for (String key : new String[]{KEY_AUTO, KEY_EXPAND, KEY_GROUP, KEY_HIDE_IF}) {
            Object value = v.get(key);
            // 空值不寫：沒有擴充套件屬性的單元格不帶 custom
            if (value == null || value.toString().isEmpty()) {
                continue;
            }
            custom(draft).put(key, value);
        }
    }

    /**
     * 單元格的 custom，沒有時新建並掛到單元格上：只在真有內容要寫時才呼叫，避免空的 custom
     */
    private static JSONObject custom(CellDraft draft) {
        JSONObject custom = (JSONObject) draft.cell.get(KEY_CUSTOM);
        if (custom == null) {
            custom = new JSONObject();
            draft.cell.put(KEY_CUSTOM, custom);
        }
        return custom;
    }

    // ========== 合併 ==========

    /**
     * 合併區域：config.merge（舊預覽據此顯示）與單元格 mc 裡帶 rs、cs 的（匯出據此合併，見 AjXlsExportUtil#createCell）取並集，
     * 兩處通常一致；單格的、左上角重複的跳過
     */
    private static JSONArray mergeData(Map<String, Object> sheet, JSONObject config, Map<Long, CellDraft> cells, int[] used) {
        // 1. 收集：先 config.merge，再單元格 mc；同一左上角以先收到的為準
        List<JSONObject> merges = new ArrayList<>();
        JSONObject merge = object(config.get(KEY_MERGE));
        if (merge != null) {
            for (Object item : merge.values()) {
                if (object(item) != null) {
                    merges.add(object(item));
                }
            }
        }
        if (sheet.get(KEY_CELL_DATA) instanceof List) {
            for (Object item : (List<?>) sheet.get(KEY_CELL_DATA)) {
                JSONObject cell = object(item);
                JSONObject v = cell == null ? null : object(cell.get(KEY_VALUE));
                JSONObject mc = v == null ? null : object(v.get(KEY_MERGE_CELL));
                if (mc != null && mc.get(KEY_ROW_SPAN) != null && mc.get(KEY_COLUMN_SPAN) != null) {
                    merges.add(mc);
                }
            }
        }
        // 2. 轉成 {startRow, endRow, startColumn, endColumn}：無效、單格、超出 xlsx 範圍、左上角重複的跳過；合併區域計入用到的範圍
        JSONArray result = new JSONArray();
        Set<Long> seen = new HashSet<>();
        for (JSONObject mc : merges) {
            Integer r = toInt(mc.get(KEY_ROW));
            Integer c = toInt(mc.get(KEY_COLUMN));
            Integer rs = toInt(mc.get(KEY_ROW_SPAN));
            Integer cs = toInt(mc.get(KEY_COLUMN_SPAN));
            if (r == null || c == null || rs == null || cs == null || r < 0 || c < 0 || rs < 1 || cs < 1 || (rs == 1 && cs == 1)
                    || r + rs - 1 > MAX_ROW_INDEX || c + cs - 1 > MAX_COLUMN_INDEX || !seen.add(cellKey(r, c))) {
                continue;
            }
            result.add(new JSONObject().fluentPut("startRow", r).fluentPut("endRow", r + rs - 1)
                    .fluentPut("startColumn", c).fluentPut("endColumn", c + cs - 1));
            used[0] = Math.max(used[0], r + rs - 1);
            used[1] = Math.max(used[1], c + cs - 1);
        }
        return result;
    }

    // ========== 邊框 ==========

    /**
     * config.borderInfo 攤到單元格的四條邊，規則同 AjXlsExportUtil#applyBorders：按陣列順序疊加，後面的覆蓋前面的。
     * 選區邊框對每個範圍都處理（舊預覽如此）；整行、整列這類大選區只處理到已用到的行列之外各留一格的範圍，避免生成海量空單元格
     */
    private static void applyBorders(Object borderInfo, Map<Long, CellDraft> cells, int[] used) {
        if (!(borderInfo instanceof List)) {
            return;
        }
        // 1. 按陣列順序疊加到每格的四條邊；選區只處理到已用範圍（不小於預設行列數）外一格
        Map<Long, JSONObject[]> borders = new LinkedHashMap<>(); // 左、右、上、下
        int rowLimit = Math.max(used[0], INTERNAL_DEFAULT_ROW_COUNT - 1) + 1;
        int columnLimit = Math.max(used[1], INTERNAL_DEFAULT_COLUMN_COUNT - 1) + 1;
        for (Object item : (List<?>) borderInfo) {
            JSONObject info = object(item);
            if (info == null) {
                continue;
            }
            if ("cell".equals(info.get("rangeType"))) {
                applyCellBorder(object(info.get("value")), borders);
            } else if (info.get("range") instanceof List) {
                for (Object range : (List<?>) info.get("range")) {
                    applyRangeBorder(info, object(range), borders, rowLimit, columnLimit);
                }
            }
        }
        // 2. 疊加結果寫進單元格樣式的 bd：只有邊框的格也要建單元格；被 border-none 清空的格跳過
        for (Map.Entry<Long, JSONObject[]> entry : borders.entrySet()) {
            JSONObject bd = new JSONObject();
            String[] sides = {"l", "r", "t", "b"};
            for (int side = 0; side < sides.length; side++) {
                if (entry.getValue()[side] != null) {
                    bd.put(sides[side], entry.getValue()[side]);
                }
            }
            if (bd.isEmpty()) {
                continue;
            }
            CellDraft draft = cells.get(entry.getKey());
            if (draft == null) {
                draft = new CellDraft();
                cells.put(entry.getKey(), draft);
            }
            draft.style().put("bd", bd);
            used[0] = Math.max(used[0], keyRow(entry.getKey()));
            used[1] = Math.max(used[1], keyColumn(entry.getKey()));
        }
    }

    /**
     * 單格邊框 {row_index, col_index, l, r, t, b}：有效的邊覆蓋該格對應的邊，沒寫或線型無效的邊保持原樣
     */
    private static void applyCellBorder(JSONObject value, Map<Long, JSONObject[]> borders) {
        Integer r = value == null ? null : toInt(value.get("row_index"));
        Integer c = value == null ? null : toInt(value.get("col_index"));
        if (r == null || c == null || r < 0 || c < 0 || r > MAX_ROW_INDEX || c > MAX_COLUMN_INDEX) {
            return;
        }
        // 下標順序同 borders 的值：左、右、上、下
        String[] sides = {"l", "r", "t", "b"};
        for (int side = 0; side < sides.length; side++) {
            JSONObject border = object(value.get(sides[side]));
            JSONObject line = border == null ? null : line(toInt(border.get("style")), border.get("color"));
            if (line != null) {
                sides(borders, r, c)[side] = line;
            }
        }
    }

    /**
     * 選區邊框：按 borderType 給選區裡的格設邊。border-all 全部、border-outside 外框、border-inside 內部、
     * border-left/right/top/bottom 選區裡每格的該邊、border-horizontal/vertical 內部橫線、豎線、border-none 清除；
     * 內部線記成左邊格的右邊、上邊格的下邊，同 AjXlsExportUtil#applyBorders
     *
     * @param info        邊框項：borderType、style 線型、color 顏色
     * @param range       選區 {row: [起, 止], column: [起, 止]}
     * @param rowLimit    最多處理到的行號，避免整列選區生成海量單元格
     * @param columnLimit 最多處理到的列號
     */
    private static void applyRangeBorder(JSONObject info, JSONObject range, Map<Long, JSONObject[]> borders, int rowLimit, int columnLimit) {
        // 1. 選區與線條：選區不完整、線型無效（border-none 除外）時不處理
        String type = info.get("borderType") == null ? null : info.get("borderType").toString();
        List<?> rowList = range != null && range.get("row") instanceof List ? (List<?>) range.get("row") : null;
        List<?> columnList = range != null && range.get("column") instanceof List ? (List<?>) range.get("column") : null;
        if (type == null || rowList == null || columnList == null || rowList.isEmpty() || columnList.isEmpty()) {
            return;
        }
        Integer firstRow = toInt(rowList.get(0));
        Integer lastRow = toInt(rowList.get(rowList.size() - 1));
        Integer firstColumn = toInt(columnList.get(0));
        Integer lastColumn = toInt(columnList.get(columnList.size() - 1));
        if (firstRow == null || lastRow == null || firstColumn == null || lastColumn == null) {
            return;
        }
        boolean none = "border-none".equals(type);
        JSONObject line = none ? null : line(toInt(info.get("style")), info.get("color"));
        if (!none && line == null) {
            return;
        }
        // 2. 逐格按型別設邊，後設的覆蓋先設的
        boolean all = "border-all".equals(type);
        boolean inside = "border-inside".equals(type);
        for (int r = Math.max(firstRow, 0); r <= Math.min(lastRow, rowLimit); r++) {
            for (int c = Math.max(firstColumn, 0); c <= Math.min(lastColumn, columnLimit); c++) {
                JSONObject[] cell = sides(borders, r, c);
                if (none) {
                    cell[0] = cell[1] = cell[2] = cell[3] = null;
                    continue;
                }
                boolean outside = "border-outside".equals(type);
                if (all || "border-left".equals(type) || (outside && c == firstColumn)) {
                    cell[0] = line;
                }
                if (all || "border-right".equals(type) || (outside && c == lastColumn)
                        || ((inside || "border-vertical".equals(type)) && c < lastColumn)) {
                    cell[1] = line;
                }
                if (all || "border-top".equals(type) || (outside && r == firstRow)) {
                    cell[2] = line;
                }
                if (all || "border-bottom".equals(type) || (outside && r == lastRow)
                        || ((inside || "border-horizontal".equals(type)) && r < lastRow)) {
                    cell[3] = line;
                }
            }
        }
    }

    /**
     * @return 該格的四條邊 {左, 右, 上, 下}，沒有時新建（都是 null）
     */
    private static JSONObject[] sides(Map<Long, JSONObject[]> borders, int r, int c) {
        return borders.computeIfAbsent(cellKey(r, c), k -> new JSONObject[4]);
    }

    /**
     * 一條邊：線型編號兩邊相同（1 細線 … 13 粗線），原樣傳遞；編號不在範圍內時沒有這條邊
     */
    private static JSONObject line(Integer style, Object color) {
        if (style == null || style < 1 || style > 13) {
            return null;
        }
        String rgb = color instanceof String && !((String) color).trim().isEmpty() ? ((String) color).trim() : "#000000";
        return new JSONObject().fluentPut("s", style).fluentPut("cl", new JSONObject().fluentPut("rgb", rgb));
    }

    // ========== 行列 ==========

    /**
     * 一個方向（行或列）的長度：內部模型的顯式長度、隱藏、預設值；一格在螢幕上佔「長度 + 1」畫素（網格線），隱藏的佔 0
     */
    static final class Axis {

        /**
         * 顯式長度：下標 → 長度（畫素，不含網格線），按下標排序，供 {@link #position} 累加前面的差值
         */
        private final TreeMap<Integer, Integer> lengths = new TreeMap<>();
        /**
         * 隱藏的下標
         */
        private final Set<Integer> hidden = new HashSet<>();
        /**
         * 預設長度（畫素，不含網格線）
         */
        private final int defaultLength;
        /**
         * 最大下標：行同 xlsx 的最大行下標，列同最大列下標
         */
        private final int maxIndex;

        /**
         * @param lengths 內部模型 config 的 rowlen 或 columnlen，{下標: 長度}
         * @param hidden  內部模型 config 的 rowhidden 或 colhidden，{下標: 0}
         */
        Axis(JSONObject lengths, JSONObject hidden, int defaultLength, int maxIndex) {
            this.defaultLength = defaultLength;
            this.maxIndex = maxIndex;
            // 下標、長度無效或超出範圍的條目丟棄
            if (lengths != null) {
                for (Map.Entry<String, Object> entry : lengths.entrySet()) {
                    Integer index = toInt(entry.getKey());
                    Integer length = toInt(entry.getValue());
                    if (index != null && length != null && index >= 0 && index <= maxIndex && length >= 0) {
                        this.lengths.put(index, length);
                    }
                }
            }
            if (hidden != null) {
                for (Map.Entry<String, Object> entry : hidden.entrySet()) {
                    Integer index = toInt(entry.getKey());
                    if (index != null && index >= 0 && index <= maxIndex && entry.getValue() != null) {
                        this.hidden.add(index);
                    }
                }
            }
        }

        /**
         * 第 index 格在螢幕上佔的畫素
         */
        int pitch(int index) {
            if (hidden.contains(index)) {
                return 0;
            }
            Integer length = lengths.get(index);
            return (length == null ? defaultLength : length) + 1;
        }

        /**
         * 第 index 格起點的畫素位置，加上格內偏移
         */
        double position(int index, double offset) {
            // 前面的格都按預設長度算，再補上顯式長度與預設的差值、扣掉隱藏格原本佔的畫素；不逐格累加，大下標也快
            double position = (double) index * (defaultLength + 1) + offset;
            for (Map.Entry<Integer, Integer> entry : lengths.headMap(index, false).entrySet()) {
                position += entry.getValue() - defaultLength;
            }
            for (Integer hiddenIndex : hidden) {
                if (hiddenIndex < index) {
                    Integer length = lengths.get(hiddenIndex);
                    position -= (length == null ? defaultLength : length) + 1;
                }
            }
            return position;
        }

        /**
         * 畫素位置所在的格及格內偏移：{格下標, 偏移}
         */
        double[] locate(double px) {
            // 從第 0 格逐格累加，落在哪一格的範圍裡就是哪一格；超出最大下標時停在最後一格
            double start = 0;
            for (int index = 0; index < maxIndex; index++) {
                int pitch = pitch(index);
                if (px < start + pitch) {
                    return new double[]{index, Math.max(0, px - start)};
                }
                start += pitch;
            }
            return new double[]{maxIndex, 0};
        }

        /**
         * 快照的 rowData、columnData：讀取器暫存的條目（行、列樣式等）先寫回，再寫長度、隱藏
         *
         * @param lengthKey  長度的鍵：行是 h，列是 w
         * @param fixedHeight 是否寫 ia 為 0（顯式行高不自動撐高），只有行需要
         * @param styles      樣式表：行、列樣式（讀取器已換成樣式物件）登記進去，寫編號
         */
        JSONObject toData(String lengthKey, boolean fixedHeight, JSONObject stash, StyleTable styles) {
            // 1. 暫存的條目：去掉長度、隱藏，樣式物件登記成編號
            TreeMap<Integer, JSONObject> items = new TreeMap<>();
            if (stash != null) {
                for (Map.Entry<String, Object> entry : stash.entrySet()) {
                    Integer index = toInt(entry.getKey());
                    JSONObject item = object(entry.getValue());
                    if (index == null || item == null) {
                        continue;
                    }
                    // 長度、隱藏以內部模型為準（展開會改行號），暫存的只留樣式等其他鍵
                    JSONObject kept = (JSONObject) copy(item);
                    for (String key : new String[]{"h", "w", "hd", "ia", "ah"}) {
                        kept.remove(key);
                    }
                    if (object(kept.get("s")) != null) {
                        kept.put("s", styles.intern(object(kept.get("s"))));
                    }
                    if (!kept.isEmpty()) {
                        items.put(index, kept);
                    }
                }
            }
            // 2. 內部模型的長度（加回網格線的 1 畫素）、隱藏
            for (Map.Entry<Integer, Integer> entry : lengths.entrySet()) {
                JSONObject item = items.computeIfAbsent(entry.getKey(), k -> new JSONObject());
                item.put(lengthKey, entry.getValue() + 1);
                if (fixedHeight) {
                    item.put("ia", 0);
                }
            }
            for (Integer index : hidden) {
                items.computeIfAbsent(index, k -> new JSONObject()).put("hd", 1);
            }
            // 3. 按下標順序寫成 {下標: 條目}
            JSONObject data = new JSONObject();
            for (Map.Entry<Integer, JSONObject> entry : items.entrySet()) {
                data.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            return data;
        }

    }

    // ========== 圖片、圖表 ==========

    /**
     * 圖片 images：{編號: {src, default: {left, top, width, height}, crop: {width, height, offsetLeft, offsetTop}}} → 浮動圖片。
     * 裁剪過的圖片位置取可見區域，同 AjXlsExportUtil#writeImage；裁掉的部分按原影象素寫入 srcRect
     */
    private static void writeImages(Object images, String unitId, String sheetId, Axis rows, Axis columns, double[] header,
                                    JSONObject data, JSONArray order) {
        JSONObject map = object(images);
        if (map == null) {
            return;
        }
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            JSONObject image = object(entry.getValue());
            JSONObject box = image == null ? null : object(image.get("default"));
            Double left = box == null ? null : toDouble(box.get("left"));
            Double top = box == null ? null : toDouble(box.get("top"));
            Double width = box == null ? null : toDouble(box.get("width"));
            Double height = box == null ? null : toDouble(box.get("height"));
            Object src = image == null ? null : image.get("src");
            if (left == null || top == null || width == null || height == null || width <= 0 || height <= 0
                    || !(src instanceof String) || ((String) src).isEmpty()) {
                continue;
            }
            // 1. 可見區域
            JSONObject crop = object(image.get("crop"));
            Double cropWidth = crop == null ? null : toDouble(crop.get("width"));
            Double cropHeight = crop == null ? null : toDouble(crop.get("height"));
            boolean cropped = cropWidth != null && cropHeight != null && cropWidth > 0 && cropHeight > 0
                    && (!cropWidth.equals(width) || !cropHeight.equals(height));
            double cropLeft = cropped && toDouble(crop.get("offsetLeft")) != null ? toDouble(crop.get("offsetLeft")) : 0;
            double cropTop = cropped && toDouble(crop.get("offsetTop")) != null ? toDouble(crop.get("offsetTop")) : 0;
            double visibleWidth = cropped ? cropWidth : width;
            double visibleHeight = cropped ? cropHeight : height;
            // 2. 繪圖項：讀取器暫存的原文之上改寫位置
            JSONObject drawing = object(image.get(KEY_DRAWING_STASH)) == null ? new JSONObject() : (JSONObject) copy(image.get(KEY_DRAWING_STASH));
            String id = entry.getKey();
            drawing.put("unitId", unitId);
            drawing.put("subUnitId", sheetId);
            drawing.put("drawingId", id);
            drawing.put("drawingType", DRAWING_TYPE_IMAGE);
            drawing.put("imageSourceType", ((String) src).startsWith("data:") ? "BASE64" : "URL");
            drawing.put("source", src);
            JSONObject transform = object(drawing.get("transform")) == null ? new JSONObject()
                    .fluentPut("angle", 0).fluentPut("flipX", false).fluentPut("flipY", false).fluentPut("skewX", 0).fluentPut("skewY", 0)
                    : object(drawing.get("transform"));
            drawing.put("transform", transform);
            place(drawing, transform, rows, columns, header, Math.max(0, left + cropLeft), Math.max(0, top + cropTop), visibleWidth, visibleHeight);
            if (cropped) {
                // 裁剪框：整張圖在四邊各超出可見區域的畫素，與位置同一比例，讀取器按它還原 default 與 crop
                drawing.put("srcRect", new JSONObject().fluentPut("left", round(cropLeft)).fluentPut("top", round(cropTop))
                        .fluentPut("right", round(Math.max(0, width - cropLeft - visibleWidth)))
                        .fluentPut("bottom", round(Math.max(0, height - cropTop - visibleHeight))));
            } else {
                drawing.remove("srcRect");
            }
            data.put(id, drawing);
            order.add(id);
        }
    }

    /**
     * 圖表 chart：[{chart_id, left, top, width, height, chartOptions, ...}] → 浮動 DOM，位置之外的鍵整體放進 data
     */
    private static void writeCharts(Object charts, String unitId, String sheetId, Axis rows, Axis columns, double[] header,
                                    JSONObject data, JSONArray order) {
        if (!(charts instanceof List)) {
            return;
        }
        int sequence = 0;
        for (Object item : (List<?>) charts) {
            JSONObject chart = object(item);
            sequence++;
            if (chart == null) {
                continue;
            }
            Double left = toDouble(chart.get("left"));
            Double top = toDouble(chart.get("top"));
            Double width = toDouble(chart.get("width"));
            Double height = toDouble(chart.get("height"));
            String id = chart.get("chart_id") == null ? "chart_" + sequence : chart.get("chart_id").toString();
            if (data.containsKey(id)) { // 編號與已寫的圖片、圖表重複時跳過，繪圖項編號在工作表內唯一
                continue;
            }
            // 位置、大小由繪圖項的 transform 表達，其餘（圖表型別、資料、配置）整體放進 data，讀取器原樣取回
            JSONObject payload = (JSONObject) copy(chart);
            for (String key : new String[]{"left", "top", "width", "height", KEY_DRAWING_STASH}) {
                payload.remove(key);
            }
            JSONObject drawing = new JSONObject();
            drawing.put("unitId", unitId);
            drawing.put("subUnitId", sheetId);
            drawing.put("drawingId", id);
            drawing.put("drawingType", DRAWING_TYPE_DOM);
            drawing.put("componentKey", CHART_COMPONENT_KEY);
            drawing.put("allowTransform", true);
            JSONObject transform = new JSONObject();
            drawing.put("transform", transform);
            // 沒有位置時放在 A1，沒有大小時按 400 × 250
            place(drawing, transform, rows, columns, header, left == null ? 0 : Math.max(0, left), top == null ? 0 : Math.max(0, top),
                    width == null || width <= 0 ? 400 : width, height == null || height <= 0 ? 250 : height);
            drawing.put("data", payload);
            data.put(id, drawing);
            order.add(id);
        }
    }

    /**
     * 寫入位置：按行高列寬換算出的單元格錨點（起點、終點各自所在的格與格內偏移），以及快取的畫素位置（含行號列標）、大小
     *
     * @param left 內部模型的畫素位置：從 A1 的左上角算起，不含行號列標
     */
    private static void place(JSONObject drawing, JSONObject transform, Axis rows, Axis columns, double[] header,
                              double left, double top, double width, double height) {
        // 1. 快取的畫素位置：加上行號欄、列標欄
        transform.put("left", round(left + header[0]));
        transform.put("top", round(top + header[1]));
        transform.put("width", round(width));
        transform.put("height", round(height));
        // 2. 錨點：左上角、右下角各自所在的格與格內偏移；兩份相同，Univer 載入時按它擺放
        double[] fromColumn = columns.locate(left);
        double[] fromRow = rows.locate(top);
        double[] toColumn = columns.locate(left + width);
        double[] toRow = rows.locate(top + height);
        JSONObject anchor = new JSONObject()
                .fluentPut("from", new JSONObject().fluentPut("column", (int) fromColumn[0]).fluentPut("columnOffset", round(fromColumn[1]))
                        .fluentPut("row", (int) fromRow[0]).fluentPut("rowOffset", round(fromRow[1])))
                .fluentPut("to", new JSONObject().fluentPut("column", (int) toColumn[0]).fluentPut("columnOffset", round(toColumn[1]))
                        .fluentPut("row", (int) toRow[0]).fluentPut("rowOffset", round(toRow[1])));
        drawing.put("sheetTransform", anchor);
        drawing.put("axisAlignSheetTransform", copy(anchor));
    }

    // ========== 樣式表 ==========

    /**
     * 快照的 styles 表：內容相同的樣式共用一個編號
     */
    private static final class StyleTable {

        private final Map<String, String> ids = new HashMap<>();
        private final JSONObject styles = new JSONObject();

        private String intern(JSONObject style) {
            // 鍵按名稱排序後比較：內容相同、鍵的先後不同的樣式（如行列樣式與單元格樣式）也共用一個編號
            String key = JSON.toJSONString(style, JSONWriter.Feature.MapSortField);
            String id = ids.get(key);
            if (id == null) {
                id = "aj" + Integer.toString(ids.size() + 1, 36);
                ids.put(key, id);
                styles.put(id, style);
            }
            return id;
        }

        private JSONObject toJson() {
            return styles;
        }

    }

    /**
     * 內部模型裡的正整數設定（行列數、預設行高列寬）：沒有、不是數字或不大於 0 時取預設值。
     * 取數規則同 {@link AjUniverSnapshotUtil#toInt}（數字文字、小數截斷都認）；只有本類用，不放到全域性工具
     */
    private static int positive(Object value, int defaultValue) {
        Integer number = toInt(value);
        return number == null || number <= 0 ? defaultValue : number;
    }

}
