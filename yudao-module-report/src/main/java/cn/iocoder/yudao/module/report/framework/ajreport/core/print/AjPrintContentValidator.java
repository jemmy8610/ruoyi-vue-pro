package cn.iocoder.yudao.module.report.framework.ajreport.core.print;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_PRINT_CONTENT_INVALID;

/**
 * AJ 列印範本（HiPrint）內容的最低安全驗證：儲存時由後端執行，渲染端另做；純函式，不訪問庫
 *
 * 只攔會讓範本“執行程式碼、載入危險資源、撐爆渲染”的寫法，允許無害的額外屬性（不因未知鍵拒絕）。
 * 不合法時丟擲 {@link cn.iocoder.yudao.framework.common.exception.ServiceException}，錯誤資訊帶 JSON 位置，
 * 如 template.panels[0].printElements[3].options.formatter
 *
 * @author 芋道原始碼
 */
public final class AjPrintContentValidator {

    /**
     * 遞迴掃描指令碼鍵的深度上限，防止惡意深層巢狀導致棧溢位
     */
    private static final int MAX_DEPTH = 64;

    /**
     * 元素型別白名單：明確不含 html
     */
    private static final Set<String> ELEMENT_TYPES = new HashSet<>(Arrays.asList(
            "text", "longText", "table", "image", "barcode", "qrcode", "hline", "vline", "rect", "oval"));
    private static final Set<String> TEXT_TYPES = new HashSet<>(Arrays.asList("text", "barcode", "qrcode"));
    private static final Set<String> TABLE_TEXT_TYPES = new HashSet<>(Arrays.asList(
            "text", "barcode", "qrcode", "image", "sequence"));

    /**
     * 以 formatter、styler 結尾、可帶數字字尾的鍵（已轉小寫）
     */
    private static final Pattern SCRIPT_KEY = Pattern.compile("^.*(formatter|styler)\\d*$");
    private static final Set<String> SCRIPT_KEYS = new HashSet<>(Arrays.asList("stylerheader", "rowscolumnsmerge"));
    private static final Pattern FIELD_PATTERN = Pattern.compile("^[A-Za-z0-9_\\u4e00-\\u9fa5.-]+$");
    private static final Pattern DATA_IMAGE_PATTERN = Pattern.compile("^data:image/(png|jpeg|gif|webp);base64,.*",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern HTTP_PATTERN = Pattern.compile("^https?://.+", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final String PAPER_NUMBER_FORBIDDEN = "`$\\{}";
    private static final String PAPER_NUMBER_NO = "${paperNo}";
    private static final String PAPER_NUMBER_COUNT = "${paperCount}";

    private AjPrintContentValidator() {
    }

    /**
     * 驗證範本內容，並規範化為只含 paper、template 的 JSON；不合法時丟擲業務異常
     *
     * @param content 範本 JSON 字串
     * @return 規範化後的範本 JSON 字串，外層其它鍵丟棄
     */
    public static String validateAndNormalize(String content) {
        // 1. 非空、必須是 JSON 物件
        if (StrUtil.isBlank(content)) {
            throw invalid("content", "不能為空");
        }
        Object root;
        try {
            root = JSON.parse(content);
        } catch (JSONException | IllegalArgumentException ex) {
            throw invalid("content", "不是合法的 JSON");
        }
        if (!(root instanceof Map)) {
            throw invalid("content", "必須是 JSON 物件");
        }
        Map<?, ?> envelope = (Map<?, ?>) root;

        // 2. 外層只認 paper、template，其它鍵丟棄
        if (envelope.containsKey("paper")) {
            validatePaper(envelope.get("paper"));
        }
        Object template = envelope.get("template");
        if (!(template instanceof Map)) {
            throw invalid("template", "必須是物件");
        }
        Object panels = ((Map<?, ?>) template).get("panels");
        if (!(panels instanceof List) || ((List<?>) panels).isEmpty()) {
            throw invalid("template.panels", "必須是非空陣列");
        }
        List<?> panelList = (List<?>) panels;

        // 3. 逐個面板
        int elementCount = 0;
        for (int i = 0; i < panelList.size(); i++) {
            elementCount += validatePanel(panelList.get(i), "template.panels[" + i + "]", elementCount);
        }

        // 4. 規範化：只保留 paper、template
        Map<String, Object> normalized = new LinkedHashMap<>();
        if (envelope.containsKey("paper")) {
            normalized.put("paper", envelope.get("paper"));
        }
        normalized.put("template", template);
        return JSON.toJSONString(normalized);
    }

    /**
     * 驗證紙張：寬、高填寫時必須是正數（毫米）
     *
     * @param paper 紙張
     */
    private static void validatePaper(Object paper) {
        if (!(paper instanceof Map)) {
            throw invalid("paper", "必須是物件");
        }
        for (String key : new String[]{"width", "height"}) {
            Map<?, ?> map = (Map<?, ?>) paper;
            if (map.containsKey(key) && !isPositiveNumber(map.get(key))) {
                throw invalid("paper." + key, "必須是正數（毫米）");
            }
        }
    }

    /**
     * 驗證面板：指令碼鍵、頁碼格式、元素
     *
     * @param panel  面板
     * @param path   JSON 位置，用於錯誤資訊
     * @param before 之前面板已累計的元素數
     * @return 本面板的元素數
     */
    private static int validatePanel(Object panel, String path, int before) {
        if (!(panel instanceof Map)) {
            throw invalid(path, "必須是物件");
        }
        Map<?, ?> panelMap = (Map<?, ?>) panel;
        // 1. 指令碼鍵：整個面板遞迴掃描（含元素、options、表格列）
        scanScriptKeys(panelMap, path, 0);
        // 2. paperNumberFormat
        if (panelMap.containsKey("paperNumberFormat")) {
            validatePaperNumberFormat(panelMap.get("paperNumberFormat"), path + ".paperNumberFormat");
        }
        // 3. 元素
        if (!panelMap.containsKey("printElements") || panelMap.get("printElements") == null) {
            return 0;
        }
        Object elements = panelMap.get("printElements");
        if (!(elements instanceof List)) {
            throw invalid(path + ".printElements", "必須是陣列");
        }
        List<?> list = (List<?>) elements;
        for (int i = 0; i < list.size(); i++) {
            validateElement(list.get(i), path + ".printElements[" + i + "]");
        }
        return list.size();
    }

    /**
     * 驗證頁碼格式：只允許文字與 ${paperNo}、${paperCount} 佔位符
     *
     * @param value 頁碼格式
     * @param path  JSON 位置
     */
    private static void validatePaperNumberFormat(Object value, String path) {
        if (!(value instanceof String)) {
            throw invalid(path, "必須是字串");
        }
        String format = (String) value;
        // 引擎把格式串當範本字串 eval（預設格式就是 ${paperNo}-${paperCount}），只放行這兩個佔位符
        String rest = format.replace(PAPER_NUMBER_NO, "").replace(PAPER_NUMBER_COUNT, "");
        for (int i = 0; i < rest.length(); i++) {
            if (PAPER_NUMBER_FORBIDDEN.indexOf(rest.charAt(i)) >= 0) {
                throw invalid(path, "只允許文字與 ${paperNo}、${paperCount} 佔位符，不能包含其他 ` $ \\ { } 字元");
            }
        }
    }

    /**
     * 驗證元素：型別白名單，以及 options 中的文字型別、欄位、圖片地址、表格列
     *
     * @param element 元素
     * @param path    JSON 位置
     */
    private static void validateElement(Object element, String path) {
        if (!(element instanceof Map)) {
            throw invalid(path, "必須是物件");
        }
        Map<?, ?> elementMap = (Map<?, ?>) element;
        // 1. 型別白名單
        Object typeInfo = elementMap.get("printElementType");
        if (!(typeInfo instanceof Map)) {
            throw invalid(path + ".printElementType", "必須是物件");
        }
        Object type = ((Map<?, ?>) typeInfo).get("type");
        if (!(type instanceof String) || !ELEMENT_TYPES.contains(type)) {
            throw invalid(path + ".printElementType.type", "不支援的元素型別：" + type);
        }
        // 2. options：未填寫時不驗證
        if (!elementMap.containsKey("options") || elementMap.get("options") == null) {
            return;
        }
        Object options = elementMap.get("options");
        if (!(options instanceof Map)) {
            throw invalid(path + ".options", "必須是物件");
        }
        Map<?, ?> optionsMap = (Map<?, ?>) options;
        String optionsPath = path + ".options";
        // 3. 文字型別、欄位
        if (optionsMap.containsKey("textType") && !isIn(optionsMap.get("textType"), TEXT_TYPES)) {
            throw invalid(optionsPath + ".textType", "必須是 text、barcode、qrcode 之一");
        }
        if (optionsMap.containsKey("field")) {
            validateField(optionsMap.get("field"), optionsPath + ".field");
        }
        // 4. 圖片地址：與前端一致，任何元素的 src 都按圖片地址驗證
        if (optionsMap.containsKey("src")) {
            validateImageSrc(optionsMap.get("src"), optionsPath + ".src");
        }
        // 5. 表格列
        if (optionsMap.containsKey("columns") && optionsMap.get("columns") != null) {
            validateColumns(optionsMap.get("columns"), optionsPath + ".columns");
        }
    }

    /**
     * 驗證表格列：二維陣列（多行表頭），每列驗證單元格型別與欄位
     *
     * @param columns 表格列
     * @param path    JSON 位置
     */
    private static void validateColumns(Object columns, String path) {
        if (!(columns instanceof List)) {
            throw invalid(path, "必須是二維陣列");
        }
        // 逐行表頭、逐列驗證
        List<?> rows = (List<?>) columns;
        for (int r = 0; r < rows.size(); r++) {
            String rowPath = path + "[" + r + "]";
            if (!(rows.get(r) instanceof List)) {
                throw invalid(rowPath, "必須是陣列");
            }
            List<?> row = (List<?>) rows.get(r);
            for (int c = 0; c < row.size(); c++) {
                String columnPath = rowPath + "[" + c + "]";
                if (!(row.get(c) instanceof Map)) {
                    throw invalid(columnPath, "必須是物件");
                }
                Map<?, ?> column = (Map<?, ?>) row.get(c);
                if (column.containsKey("tableTextType") && !isIn(column.get("tableTextType"), TABLE_TEXT_TYPES)) {
                    throw invalid(columnPath + ".tableTextType", "必須是 text、barcode、qrcode、image、sequence 之一");
                }
                if (column.containsKey("field")) {
                    validateField(column.get("field"), columnPath + ".field");
                }
            }
        }
    }

    /**
     * 驗證欄位路徑：只允許字母、數字、下劃線、中文、點、短橫線
     *
     * @param field 欄位路徑
     * @param path  JSON 位置
     */
    private static void validateField(Object field, String path) {
        if (!(field instanceof String)) {
            throw invalid(path, "必須是字串");
        }
        if (!FIELD_PATTERN.matcher((String) field).matches()) {
            throw invalid(path, "欄位路徑只能包含字母、數字、下劃線、中文、點、短橫線，不能為空");
        }
    }

    /**
     * 驗證圖片地址：只允許相對路徑、http(s) 地址、柵格圖片的 base64 data URL
     *
     * @param src  圖片地址，空值不驗證
     * @param path JSON 位置
     */
    private static void validateImageSrc(Object src, String path) {
        // 1. 空值不驗證
        if (src == null) {
            return;
        }
        if (!(src instanceof String)) {
            throw invalid(path, "必須是字串");
        }
        String value = (String) src;
        if (value.isEmpty()) {
            return;
        }
        // 2. 相對路徑
        if (value.startsWith("/")) { // 相對路徑；// 與 /\ 會被瀏覽器當成協議相對地址
            if (value.startsWith("//") || value.startsWith("/\\")) {
                throw invalid(path, "不允許協議相對地址");
            }
            return;
        }
        // 3. http(s) 地址、柵格圖片 data URL
        if (HTTP_PATTERN.matcher(value).matches() || DATA_IMAGE_PATTERN.matcher(value).matches()) {
            return;
        }
        throw invalid(path, "圖片地址只允許相對路徑、http(s) 地址或 png/jpeg/gif/webp 的 base64 data URL");
    }

    /**
     * 遞迴掃描物件鍵，發現指令碼鍵且值不為空時拒絕
     *
     * @param node  目前節點
     * @param path  JSON 位置
     * @param depth 目前深度，超過 {@link #MAX_DEPTH} 時拒絕
     */
    private static void scanScriptKeys(Object node, String path, int depth) {
        if (depth > MAX_DEPTH) {
            throw invalid(path, "巢狀層級過深");
        }
        // 情況一：物件，逐個鍵檢查後繼續掃描值
        if (node instanceof Map) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) node).entrySet()) {
                String key = String.valueOf(entry.getKey());
                String childPath = path + "." + key;
                Object value = entry.getValue();
                if (isScriptKey(key) && value != null && !"".equals(value)) {
                    throw invalid(childPath, "不允許包含指令碼");
                }
                scanScriptKeys(value, childPath, depth + 1);
            }
        } else if (node instanceof List) {
            // 情況二：陣列，逐項掃描
            List<?> list = (List<?>) node;
            for (int i = 0; i < list.size(); i++) {
                scanScriptKeys(list.get(i), path + "[" + i + "]", depth + 1);
            }
        }
    }

    private static boolean isScriptKey(String key) {
        String lower = key.toLowerCase();
        return SCRIPT_KEYS.contains(lower) || SCRIPT_KEY.matcher(lower).matches();
    }

    private static boolean isIn(Object value, Set<String> allow) {
        return value instanceof String && allow.contains(value);
    }

    /**
     * 是否為正數：排除無窮大與 NaN
     *
     * @param value 值
     * @return 是否為正數
     */
    private static boolean isPositiveNumber(Object value) {
        // JSON 小數解析為 BigDecimal，直接比較符號
        if (value instanceof BigDecimal) {
            return ((BigDecimal) value).signum() > 0;
        }
        if (value instanceof Number) {
            double d = ((Number) value).doubleValue();
            return d > 0 && !Double.isInfinite(d) && !Double.isNaN(d);
        }
        return false;
    }

    private static ServiceException invalid(String position, String reason) {
        return exception(AJ_PRINT_CONTENT_INVALID, position, reason);
    }

}
