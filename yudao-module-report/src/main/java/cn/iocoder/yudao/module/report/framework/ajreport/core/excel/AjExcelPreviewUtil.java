package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjExcelSheetConstants.*;

/**
 * Excel 報表預覽（含匿名分享）返回給 Luckysheet 之前的換行顯示修正，只改返回給檢視器的工作簿，不改儲存的範本與匯出（上游 ICC9BM、ICCAAJ）
 *
 * Luckysheet 只在富文字（ct.t 為 inlineStr）裡把 \r\n、\n、\r 當作換行，普通文字里的換行不分行；載入時也不按內容重算行高（rowlen），
 * 多行內容只顯示第一行左右。這裡：
 * 1. 文字帶換行、沒有公式、換行方式 tb 未設定或為 2（自動換行）的普通單元格，轉成只有一段的富文字：段文字為原文（換行統一為 \r\n），
 *    段字型取單元格的 ff、fc、fs、bl、it、cl、un，字號預設時取普通單元格的預設字號 10，與轉換前顯示的字型一致；
 *    v、m 原樣保留，格式 ct.fa 改為文字（@），否則 Luckysheet 載入時按值重識別格式、丟掉富文字
 * 2. 帶換行的單元格（含原來就是富文字的）按行數撐高所在行：config.rowlen 取原行高與所需行高的較大值；縱向合併的單元格（只轉富文字）、隱藏的行不撐高
 * 3. 插入的圖片、圖表的位置是畫素：在撐高的行下方的，按該行增加的高度下移，不遮住撐高的行；固定位置（isFixedPos）的圖片不動
 * tb 明確為 0（截斷）、1（溢位）的普通單元格保持單行，同 xlsx 裡不開自動換行；
 * 合併區裡被覆蓋的單元格（mc 只有起始格的 r、c，且不是本格）不處理：其 v、m 可能是合併前留下的文字，不顯示，不轉富文字、不撐高行、不移動圖片
 *
 * @author 芋道原始碼
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AjExcelPreviewUtil {

    /**
     * Luckysheet 普通單元格的預設字號（磅）
     */
    static final int DEFAULT_FONT_SIZE = 10;
    /**
     * Luckysheet 富文欄位沒有字號時的字號（磅），見 luckysheet getCellTextInfo
     */
    static final int INLINE_DEFAULT_FONT_SIZE = 11;
    /**
     * 工作表沒有 defaultRowHeight 時 Luckysheet 的預設行高（畫素）
     */
    static final int DEFAULT_ROW_HEIGHT = 19;
    /**
     * 富文欄位裡複製的字型鍵：字型、顏色、字號、粗體、斜體、刪除線、下劃線
     */
    private static final String[] FONT_KEYS = {"ff", "fc", "fs", "bl", "it", "cl", "un"};

    /**
     * 把單元格里的換行改成 Luckysheet 能顯示的富文字，並撐高所在行，規則見類註解
     *
     * @param sheets 展開、重算之後的工作表陣列，就地修改
     */
    public static void applyLineBreaks(List<JSONObject> sheets) {
        if (sheets == null) {
            return;
        }
        for (JSONObject sheet : sheets) {
            if (sheet != null && sheet.get(KEY_CELL_DATA) instanceof List) {
                applyLineBreaks(sheet);
            }
        }
    }

    /**
     * 處理單個工作表：換行單元格轉富文字，按行數撐高所在行，再讓圖片、圖表隨之下移
     *
     * @param sheet 工作表，就地修改
     */
    private static void applyLineBreaks(JSONObject sheet) {
        // 1. 逐個單元格：轉成富文字，記下所在行需要的行高
        TreeMap<Integer, Integer> neededHeights = new TreeMap<>();
        for (Object item : (List<?>) sheet.get(KEY_CELL_DATA)) {
            JSONObject cell = item instanceof JSONObject ? (JSONObject) item : null;
            JSONObject v = cell != null && cell.get(KEY_VALUE) instanceof JSONObject ? cell.getJSONObject(KEY_VALUE) : null;
            Integer r = cell == null ? null : cell.getInteger(KEY_ROW);
            if (v == null || r == null) {
                continue;
            }
            // 合併區裡被覆蓋的單元格：先於 countLines 跳過，不把隱藏的舊文字轉成富文字
            if (isMergeCovered(v, r, cell.getInteger(KEY_COLUMN))) {
                continue;
            }
            int[] lines = countLines(v);
            if (lines == null || isVerticalMerge(v)) {
                continue;
            }
            neededHeights.merge(r, lineHeight(lines[1]) * lines[0] + 4, Math::max);
        }
        if (neededHeights.isEmpty()) {
            return;
        }
        // 2. 撐高行：取原行高與所需行高的較大值，隱藏的行不處理；記下各行增加的高度、撐高前的下邊緣
        JSONObject config = sheet.get(KEY_CONFIG) instanceof JSONObject ? sheet.getJSONObject(KEY_CONFIG) : null;
        if (config == null) {
            config = new JSONObject();
            sheet.put(KEY_CONFIG, config);
        }
        JSONObject rowHidden = config.get(KEY_ROW_HIDDEN) instanceof JSONObject ? config.getJSONObject(KEY_ROW_HIDDEN) : null;
        JSONObject rowLen = config.get("rowlen") instanceof JSONObject ? config.getJSONObject("rowlen") : null;
        if (rowLen == null) {
            rowLen = new JSONObject();
            config.put("rowlen", rowLen);
        }
        int defaultRowHeight = sheet.getInteger("defaultRowHeight") != null ? sheet.getInteger("defaultRowHeight") : DEFAULT_ROW_HEIGHT;
        TreeMap<Double, Integer> grows = new TreeMap<>(); // 撐高前該行的下邊緣（畫素）-> 增加的高度
        double bottom = 0;
        int row = 0;
        for (Map.Entry<Integer, Integer> entry : neededHeights.entrySet()) {
            String key = String.valueOf(entry.getKey());
            if (rowHidden != null && rowHidden.containsKey(key)) {
                continue;
            }
            // Luckysheet 每行另佔 1 畫素網格線，隱藏的行不佔位
            for (; row <= entry.getKey(); row++) {
                bottom += rowHidden != null && rowHidden.containsKey(String.valueOf(row)) ? 0 : rowHeight(rowLen, row, defaultRowHeight) + 1;
            }
            int height = rowHeight(rowLen, entry.getKey(), defaultRowHeight);
            if (entry.getValue() > height) {
                rowLen.put(key, entry.getValue());
                grows.put(bottom, entry.getValue() - height);
            }
        }
        // 3. 圖片、圖表隨行下移
        if (!grows.isEmpty()) {
            shiftFloating(sheet, grows);
        }
    }

    /**
     * 取某一行的行高：config.rowlen 裡沒有（或為負數）時用工作表的預設行高
     */
    private static int rowHeight(JSONObject rowLen, int row, int defaultRowHeight) {
        Object value = rowLen.get(String.valueOf(row));
        return value instanceof Number && ((Number) value).intValue() >= 0 ? ((Number) value).intValue() : defaultRowHeight;
    }

    /**
     * 圖表（chart[].top）、圖片（images.*.default.top）的上邊緣在撐高的行下方（不小於撐高前該行的下邊緣）時，下移該行增加的高度
     */
    private static void shiftFloating(JSONObject sheet, TreeMap<Double, Integer> grows) {
        if (sheet.get("chart") instanceof List) {
            for (Object chart : (List<?>) sheet.get("chart")) {
                if (chart instanceof JSONObject) {
                    shiftTop((JSONObject) chart, grows);
                }
            }
        }
        if (sheet.get(KEY_IMAGES) instanceof JSONObject) {
            for (Object image : sheet.getJSONObject(KEY_IMAGES).values()) {
                JSONObject imageObj = image instanceof JSONObject ? (JSONObject) image : null;
                if (imageObj != null && !imageObj.getBooleanValue("isFixedPos") && imageObj.get("default") instanceof JSONObject) {
                    shiftTop(imageObj.getJSONObject("default"), grows);
                }
            }
        }
    }

    /**
     * 累加上邊緣以上（含）所有撐高行增加的高度，整體下移 box.top
     *
     * @param box   圖表或圖片的位置物件
     * @param grows 撐高前該行的下邊緣（畫素）-> 增加的高度
     */
    private static void shiftTop(JSONObject box, TreeMap<Double, Integer> grows) {
        if (!(box.get("top") instanceof Number)) {
            return;
        }
        double top = ((Number) box.get("top")).doubleValue();
        int delta = 0;
        for (int grow : grows.headMap(top, true).values()) {
            delta += grow;
        }
        if (delta > 0) {
            box.put("top", top + delta);
        }
    }

    /**
     * 統計單元格的行數；普通文字帶換行時就地轉成富文字
     *
     * @return {行數, 最大字號}；不需要處理（單行、有公式、tb 為 0 或 1 的普通文字等）時返回 null
     */
    private static int[] countLines(JSONObject v) {
        // 1. 原來就是富文字：按各段的換行數統計
        JSONObject ct = v.get(KEY_CELL_TYPE) instanceof JSONObject ? v.getJSONObject(KEY_CELL_TYPE) : null;
        JSONArray runs = ct != null && "inlineStr".equals(ct.getString("t")) && ct.get(KEY_INLINE_STRINGS) instanceof JSONArray
                ? ct.getJSONArray(KEY_INLINE_STRINGS) : null;
        if (runs != null && !runs.isEmpty()) {
            int lines = 1;
            int fontSize = 0;
            for (Object run : runs) {
                JSONObject runObj = run instanceof JSONObject ? (JSONObject) run : null;
                if (runObj == null) {
                    continue;
                }
                lines += lineBreaks(runObj.getString(KEY_VALUE));
                Integer fs = runObj.getInteger("fs");
                fontSize = Math.max(fontSize, fs != null ? fs : INLINE_DEFAULT_FONT_SIZE);
            }
            return lines > 1 ? new int[]{lines, fontSize} : null;
        }
        // 2. 普通文字：有公式、tb 為 0 或 1 時不處理
        if (StrUtil.isNotEmpty(v.getString(KEY_FORMULA))) {
            return null;
        }
        String tb = v.getString("tb");
        if (tb != null && !"2".equals(tb)) {
            return null;
        }
        Object display = v.get(KEY_DISPLAY) instanceof String ? v.get(KEY_DISPLAY) : v.get(KEY_VALUE);
        String text = display instanceof String ? (String) display : null;
        int breaks = lineBreaks(text);
        if (breaks == 0) {
            return null;
        }
        // 3. 轉成一段富文字，段字型同單元格
        JSONObject run = new JSONObject();
        for (String key : FONT_KEYS) {
            if (v.get(key) != null) {
                run.put(key, v.get(key));
            }
        }
        if (run.get("fs") == null) {
            run.put("fs", DEFAULT_FONT_SIZE);
        }
        run.put(KEY_VALUE, text.replace("\r\n", "\n").replace('\r', '\n').replace("\n", "\r\n"));
        if (ct == null) {
            ct = new JSONObject();
            v.put(KEY_CELL_TYPE, ct);
        }
        // 格式取文字（@）：Luckysheet 載入時，帶 v、格式不是文字的單元格按值重新識別格式，富文欄位被丟掉
        ct.put("fa", "@");
        ct.put("t", "inlineStr");
        JSONArray inline = new JSONArray();
        inline.add(run);
        ct.put(KEY_INLINE_STRINGS, inline);
        Integer fs = run.getInteger("fs");
        return new int[]{breaks + 1, fs != null ? fs : DEFAULT_FONT_SIZE};
    }

    /**
     * 文字里的換行數：\r\n、\n、\r 各算一個
     */
    static int lineBreaks(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\n' || (ch == '\r' && (i + 1 >= text.length() || text.charAt(i + 1) != '\n'))) {
                count++;
            }
        }
        return count;
    }

    /**
     * 一行文字佔的畫素：字號（磅）換算成畫素，加上 Luckysheet 每行的上下間距
     */
    static int lineHeight(int fontSize) {
        return Math.round(fontSize * 4f / 3f) + 4;
    }

    /**
     * 是否縱向合併的起始格（rs 大於 1）：行高分攤到多行，不按單行撐高
     */
    private static boolean isVerticalMerge(JSONObject v) {
        JSONObject mc = v.get(KEY_MERGE_CELL) instanceof JSONObject ? v.getJSONObject(KEY_MERGE_CELL) : null;
        Integer rs = mc == null ? null : mc.getInteger(KEY_ROW_SPAN);
        return rs != null && rs > 1;
    }

    /**
     * 是否合併區裡被覆蓋的單元格：mc 指向的起始格（r、c）不是本格
     */
    private static boolean isMergeCovered(JSONObject v, int row, Integer column) {
        JSONObject mc = v.get(KEY_MERGE_CELL) instanceof JSONObject ? v.getJSONObject(KEY_MERGE_CELL) : null;
        if (mc == null) {
            return false;
        }
        Integer mergeRow = mc.getInteger(KEY_ROW);
        Integer mergeColumn = mc.getInteger(KEY_COLUMN);
        return (mergeRow != null && mergeRow != row) || (mergeColumn != null && column != null && !mergeColumn.equals(column));
    }

}
