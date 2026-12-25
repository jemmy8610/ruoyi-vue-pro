package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Excel 報表的 Univer 工作簿快照（IWorkbookData）：欄位名、格式版本標記和結構驗證
 *
 * 落庫與介面只有快照一種格式；展開、公式重算、圖表、xlsx、PDF、Word 的既有演算法仍在內部模型（工作表陣列）上執行，
 * 由 {@link AjUniverSnapshotReader} 讀入、{@link AjUniverSnapshotWriter} 寫出，演算法本身不改。
 * Univer 快照和報表內部物件統一使用 Fastjson2。
 *
 * @author 芋道原始碼
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AjUniverSnapshotUtil {

    /**
     * 快照的 appVersion：前端外接執行時鎖定的 Univer 版本
     */
    public static final String APP_VERSION = "1.6.2";
    /**
     * 格式版本號，寫在快照的 custom.ajFormat.version；結構不相容時遞增
     */
    public static final int FORMAT_VERSION = 1;
    /**
     * 格式型別，寫在快照的 custom.ajFormat.type
     */
    public static final String FORMAT_TYPE = "univer";

    /**
     * 快照 custom 裡的格式版本標記：{type: univer, version: 1}
     */
    public static final String KEY_FORMAT = "ajFormat";
    /**
     * 快照 custom 裡的檢視設定，內容同 {@link AjExcelSheetConstants#KEY_VIEW_CONFIG}
     */
    public static final String KEY_CUSTOM_VIEW_CONFIG = AjExcelSheetConstants.KEY_VIEW_CONFIG;

    /**
     * 快照工作簿：樣式表，{樣式編號: 樣式}。
     * 快照的結構鍵只收錄讀取器、寫出器、驗證共用的；單元格、樣式、繪圖項裡的短鍵只在一處讀寫，就近寫字面量
     */
    static final String KEY_STYLES = "styles";
    /**
     * 工作簿：工作表，{工作表編號: 工作表}
     */
    static final String KEY_SHEETS = "sheets";
    /**
     * 工作簿：工作表編號的順序
     */
    static final String KEY_SHEET_ORDER = "sheetOrder";
    /**
     * 工作簿：外掛資源陣列，每項 {name, data}，data 是 JSON 文字
     */
    static final String KEY_RESOURCES = "resources";
    /**
     * 工作簿、單元格：自定義資料，Univer 原樣儲存
     */
    static final String KEY_CUSTOM = "custom";
    /**
     * 工作簿、工作表：預設樣式，樣式編號或樣式物件
     */
    static final String KEY_DEFAULT_STYLE = "defaultStyle";
    /**
     * 工作表：單元格矩陣，{行號: {列號: 單元格}}；不同於內部模型的 celldata 陣列
     */
    static final String KEY_SHEET_CELL_DATA = "cellData";
    /**
     * 工作表：合併區域陣列，每項 {startRow, endRow, startColumn, endColumn}
     */
    static final String KEY_MERGE_DATA = "mergeData";
    /**
     * 工作表：行資訊，{行號: {h 行高, ia 是否自動行高, ah 自動行高, hd 隱藏, s 行樣式}}
     */
    static final String KEY_ROW_DATA = "rowData";
    /**
     * 工作表：列資訊，{列號: {w 列寬, hd 隱藏, s 列樣式}}
     */
    static final String KEY_COLUMN_DATA = "columnData";

    /**
     * 單元格的值型別 t：文字
     */
    static final int VALUE_TYPE_STRING = 1;
    /**
     * 單元格的值型別 t：數值
     */
    static final int VALUE_TYPE_NUMBER = 2;
    /**
     * 單元格的值型別 t：邏輯值，v 為 1 或 0
     */
    static final int VALUE_TYPE_BOOLEAN = 3;
    /**
     * 單元格的值型別 t：強制文字，像數字的文字不按數值處理
     */
    static final int VALUE_TYPE_FORCE_STRING = 4;

    /**
     * 內部模型的工作表：讀取器暫存的、內部模型用不到的 Univer 工作表鍵（凍結、縮放、預設樣式等），寫出器原樣寫回
     */
    static final String KEY_SHEET_STASH = "ajUniverSheet";
    /**
     * 內部模型的第一個工作表：讀取器暫存的 Univer 工作簿鍵（編號、名稱、其他外掛的資源等），寫出器原樣寫回
     */
    static final String KEY_WORKBOOK_STASH = "ajUniverWorkbook";
    /**
     * 內部模型的圖片：讀取器暫存的 Univer 繪圖項原文，寫出器在它之上改寫位置
     */
    static final String KEY_DRAWING_STASH = "ajUniverDrawing";
    /**
     * 單元格 custom：內部模型的值型別 ct.t（n 數值、s 字串、d 日期、e 錯誤、b 邏輯、g 常規）。
     * 值型別決定展開、匯出時怎麼處理值（如數值型別的範本格，展開出的數字文字才寫成數值），而 Univer 的值型別只有數值、文字、邏輯，
     * 所以只在按值與格式推不出原型別（見 {@link #naturalType}）時記下，讀取器據此還原
     */
    static final String KEY_CELL_TYPE_MARK = "ajCt";

    /**
     * 工作表暫存裡的標記：預設樣式 defaultStyle 在快照裡寫的是樣式編號。讀取器把編號換成樣式物件（寫出器會重建樣式表，舊編號不能原樣寫回），
     * 寫出器見到這個標記時把樣式登記進新的樣式表、仍寫編號，不重複存一份樣式
     */
    static final String KEY_STYLE_REF = "ajStyleRef";

    /**
     * 內部模型裡的鍵：單元格文件裡的自定義區間（超連結等，Univer 的 body.customRanges），連同當時的文字 {dataStream, customRanges}。
     * 內部模型沒有超連結，區間原樣帶著，寫出器在文字沒變時寫回，預覽裡超連結仍可點；匯出不帶（同舊匯出）。放在兩處：
     * 1. 只有超連結、沒有分段字型的單行文字：按普通文字單元格讀（匯出時就是普通文字，不變成富文字），鍵在值物件上
     * 2. 帶分段字型或多行的富文字：鍵在 ct 上
     */
    static final String KEY_CUSTOM_RANGES = "ajRanges";

    /**
     * 預覽快照的單元格 custom：公式格的公式文字。預覽只下發重算後的值，公式文字放在這裡僅供檢視，不參與計算
     */
    public static final String KEY_PREVIEW_FORMULA = "ajFormula";

    /**
     * Univer 繪圖外掛在快照 resources 裡的名稱：浮動圖片、浮動 DOM（圖表）都在這裡
     */
    static final String RESOURCE_DRAWING = "SHEET_DRAWING_PLUGIN";
    /**
     * 繪圖型別：圖片
     */
    static final int DRAWING_TYPE_IMAGE = 0;
    /**
     * 繪圖型別：浮動 DOM
     */
    static final int DRAWING_TYPE_DOM = 8;
    /**
     * 圖表浮動 DOM 的元件鍵，同前端外接執行時註冊的元件
     */
    static final String CHART_COMPONENT_KEY = "AjExcelChart";

    /**
     * 內部模型的預設行高、列寬（畫素，不含 1 畫素網格線），同 AjXlsExportUtil 的 PREVIEW_DEFAULT_*
     */
    static final int INTERNAL_DEFAULT_ROW_HEIGHT = 19;
    /**
     * 內部模型的預設列寬
     */
    static final int INTERNAL_DEFAULT_COLUMN_WIDTH = 73;
    /**
     * 內部模型沒有 row、column 時的預設行數、列數，同 AjExcelSheetExpander
     */
    static final int INTERNAL_DEFAULT_ROW_COUNT = 84;
    /**
     * 內部模型沒有 column 時的預設列數
     */
    static final int INTERNAL_DEFAULT_COLUMN_COUNT = 60;
    /**
     * xlsx 的最大行下標、列下標（從 0 開始）
     */
    static final int MAX_ROW_INDEX = 1_048_575;
    /**
     * xlsx 的最大列下標
     */
    static final int MAX_COLUMN_INDEX = 16_383;

    // ========== 驗證 ==========

    /**
     * 解析並驗證落庫內容是本格式的快照：頂層是物件，帶格式版本標記，sheetOrder 裡的工作表都存在
     *
     * @param content 落庫內容
     * @return 快照
     * @throws IllegalArgumentException 不是本格式的快照，資訊裡是原因
     */
    public static JSONObject parse(String content) {
        Object parsed;
        try {
            parsed = JSON.parse(content);
        } catch (JSONException ex) {
            throw new IllegalArgumentException("不是合法的 JSON");
        }
        if (!(parsed instanceof JSONObject)) {
            throw new IllegalArgumentException("頂層不是 JSON 物件");
        }
        JSONObject snapshot = (JSONObject) parsed;
        validate(snapshot);
        return snapshot;
    }

    /**
     * 驗證快照結構，規則見 {@link #parse}
     */
    public static void validate(JSONObject snapshot) {
        // 1. 格式版本標記
        JSONObject custom = object(snapshot.get(KEY_CUSTOM));
        JSONObject format = custom == null ? null : object(custom.get(KEY_FORMAT));
        if (format == null || !FORMAT_TYPE.equals(format.get("type"))) {
            throw new IllegalArgumentException("缺少格式版本標記 custom." + KEY_FORMAT);
        }
        Integer version = toInt(format.get("version"));
        if (version == null || version != FORMAT_VERSION) {
            throw new IllegalArgumentException("不支援的格式版本 " + format.get("version"));
        }
        // 2. 工作表：sheetOrder 是非空的字串陣列，每個編號在 sheets 裡是物件
        JSONObject sheets = object(snapshot.get(KEY_SHEETS));
        Object order = snapshot.get(KEY_SHEET_ORDER);
        if (sheets == null || !(order instanceof List) || ((List<?>) order).isEmpty()) {
            throw new IllegalArgumentException("缺少工作表（sheets、sheetOrder）");
        }
        for (Object id : (List<?>) order) {
            if (!(id instanceof String) || object(sheets.get(id)) == null) {
                throw new IllegalArgumentException("工作表 " + id + " 不存在");
            }
        }
    }

    /**
     * 寫入格式版本標記
     */
    static void markFormat(JSONObject custom) {
        custom.put(KEY_FORMAT, new JSONObject().fluentPut("type", FORMAT_TYPE).fluentPut("version", FORMAT_VERSION));
    }

    /**
     * 快照裡的檢視設定；沒有時返回 null
     */
    public static JSONObject getViewConfig(JSONObject snapshot) {
        JSONObject custom = snapshot == null ? null : object(snapshot.get(KEY_CUSTOM));
        return custom == null ? null : object(custom.get(KEY_CUSTOM_VIEW_CONFIG));
    }

    // ========== 值型別 ==========

    /**
     * 按 Univer 單元格的值、值型別與數字格式得出內部模型的值型別 ct.t，同舊設計器的規則：
     * 邏輯值是 b；數值是 n；文字在文字格式（@）或強制文字下是 s，設了日期時間格式是 d，設了其他數字格式是 n（如帶格式的佔位符），否則是常規 g
     *
     * @param value 單元格的值 v
     * @param type  單元格的值型別 t：1 文字、2 數值、3 邏輯、4 強制文字
     * @param fa    數字格式，沒有時為 General
     */
    static String naturalType(Object value, Integer type, String fa) {
        if ((type != null && type == VALUE_TYPE_BOOLEAN) || value instanceof Boolean) {
            return "b";
        }
        if (value instanceof Number && (type == null || type == VALUE_TYPE_NUMBER)) {
            return "n";
        }
        if ("@".equals(fa) || (type != null && type == VALUE_TYPE_FORCE_STRING)) {
            return "s";
        }
        if (fa == null || fa.isEmpty() || "General".equalsIgnoreCase(fa)) {
            return "g";
        }
        return isDatePattern(fa) ? "d" : "n";
    }

    /**
     * 數字格式是否日期時間格式：去掉引號裡的文字、方括號裡的顏色與條件後，含年月日時分秒的佔位符
     */
    static boolean isDatePattern(String pattern) {
        String stripped = pattern.replaceAll("\"[^\"]*\"", "").replaceAll("\\[[^\\]]*\\]", "").replaceAll("\\\\.", "");
        if (stripped.toUpperCase().contains("AM/PM")) {
            return true;
        }
        for (int i = 0; i < stripped.length(); i++) {
            char ch = Character.toLowerCase(stripped.charAt(i));
            if (ch == 'y' || ch == 'm' || ch == 'd' || ch == 'h' || ch == 's') {
                return true;
            }
        }
        return false;
    }

    // ========== 取值 ==========

    /**
     * @return 是物件時返回 fastjson2 的 JSONObject（其他 Map 淺複製一層）；否則返回 null
     */
    @SuppressWarnings("unchecked")
    static JSONObject object(Object value) {
        if (value instanceof JSONObject) {
            return (JSONObject) value;
        }
        return value instanceof Map ? new JSONObject((Map<String, Object>) value) : null;
    }

    /**
     * 深複製成 fastjson2 的型別
     */
    static Object copy(Object value) {
        if (value instanceof Map) {
            JSONObject object = new JSONObject();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                object.put(String.valueOf(entry.getKey()), copy(entry.getValue()));
            }
            return object;
        }
        if (value instanceof List) {
            JSONArray array = new JSONArray();
            for (Object item : (List<?>) value) {
                array.add(copy(item));
            }
            return array;
        }
        return value;
    }

    /**
     * @return 整數；小數截斷，數字文字按數字解析（相容 "12"、"12.0"、"12px"），其他返回 null
     */
    static Integer toInt(Object value) {
        Double number = toDouble(value);
        return number == null ? null : (int) Math.floor(number);
    }

    /**
     * @return 有限的數字；數字文字取開頭的數字部分，其他返回 null
     */
    static Double toDouble(Object value) {
        if (value instanceof Number) {
            double number = ((Number) value).doubleValue();
            return Double.isNaN(number) || Double.isInfinite(number) ? null : number;
        }
        if (!(value instanceof String)) {
            return null;
        }
        String text = ((String) value).trim();
        int end = 0;
        while (end < text.length() && (Character.isDigit(text.charAt(end)) || text.charAt(end) == '.'
                || (end == 0 && (text.charAt(end) == '-' || text.charAt(end) == '+')))) {
            end++;
        }
        try {
            return end == 0 ? null : Double.valueOf(text.substring(0, end));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /**
     * 開關類欄位的「是」：數字 1、true，或它們的文字
     */
    static boolean isTrue(Object value) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue() == 1;
        }
        return value != null && ("1".equals(value.toString().trim()) || "true".equalsIgnoreCase(value.toString().trim()));
    }

    /**
     * 畫素值保留兩位小數，整數寫成整數：繪圖項的位置、錨點偏移、裁剪框都用它，快照裡不出現 12.000000001 這類浮點尾數
     */
    static Object round(double value) {
        double rounded = Math.round(value * 100) / 100d;
        return rounded == Math.rint(rounded) ? (Object) (long) rounded : (Object) rounded;
    }

    /**
     * 單元格位置的鍵：行號在高位、列號在低 16 位（列下標最大 16383），按鍵排序即按行、再按列
     */
    static long cellKey(int row, int column) {
        return ((long) row << 16) | column;
    }

    /**
     * @return {@link #cellKey} 裡的行號
     */
    static int keyRow(long key) {
        return (int) (key >> 16);
    }

    /**
     * @return {@link #cellKey} 裡的列號
     */
    static int keyColumn(long key) {
        return (int) (key & 0xFFFF);
    }

}
