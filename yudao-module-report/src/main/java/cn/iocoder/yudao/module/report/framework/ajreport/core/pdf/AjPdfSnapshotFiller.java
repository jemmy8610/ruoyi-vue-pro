package cn.iocoder.yudao.module.report.framework.ajreport.core.pdf;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 把資料集資料填進 PDF 套打快照（yudao-univer 的 IPdfUnitData），得到預覽快照；匯出 PDF 畫的也是同一份結果
 *
 * 繫結合同同 yudao-univer pdfs 的 resolveTemplateString、resolveDynamicTableRawRows（pdf-exporter.ts，提交 4b140af）：
 * 1. 路徑：「資料集編碼」為該資料集的全部行（表格用），「資料集編碼.欄位」為第一行的欄位值；欄位名先按完整的名字（列名可以帶點號），
 *    再按 a.b 逐層取物件屬性。資料集編碼不能帶點號
 * 2. 文字、QR Code、條碼：繫結鍵為 fieldKey 或 bindingField（有 fieldKey 時用它，同 yudao-univer）。繫結到有值的標量時，
 *    content 為空或含佔位符則替換其中的佔位符，否則 content 換成繫結的值；沒有繫結值時替換 content 裡的佔位符
 * 3. 佔位符：${路徑}、#{路徑}、{路徑}（單花括號只認字母、_ 開頭的路徑，且前後不是花括號）；{{page}}、{{totalPages}} 不在這裡替換，
 *    匯出時按物理頁替換（見 {@link AjPdfWriter}）
 * 4. 列表的每一項、富文字片段只替換佔位符；表格的 bindingField 繫結到資料集時，按 columns 的 field 取每行的值寫進 rows；
 *    圖片的 bindingField 繫結到非空文字時寫進 src，並去掉 resourceId（繫結的圖片優先於設計時的圖片資源）；勾選框的繫結值為 true、"true"、"1" 時勾選；單選組、下拉寫進 value
 *
 * 與 yudao-univer 的差異（同 {@link cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordSnapshotFiller}）：
 * 1. 佔位符引用的資料集沒有取數（不在報表登記的資料集裡）時原樣保留；取了數但沒有值時，${}、#{} 寫空文字，{} 原樣保留（同 yudao-univer）
 * 2. 值的文字：數值按原精度（BigDecimal 不用科學計數法），物件、陣列寫成 JSON（yudao-univer 為 JavaScript 的 String()）
 * 3. 生成結果去掉 metadata 的 sampleData、datasets（設計期的示例資料、欄位結構）：檢視器沒有資料時會用示例資料回填，預覽須與匯出一致
 * 4. 取數、填數前先 {@link #project(JSONObject)}：只處理實際輸出的頁面、元素
 *
 * @author 芋道原始碼
 */
public final class AjPdfSnapshotFiller {

    /**
     * ${路徑}、#{路徑}，同 yudao-univer：花括號裡不含右花括號的任意文字
     */
    private static final Pattern DOLLAR_TOKEN = Pattern.compile("[$#]\\{([^}]+)}");
    /**
     * {路徑}，同 yudao-univer：前面不是 { $ #，後面不是 }，路徑由字母、_ 開頭
     */
    private static final Pattern BRACE_TOKEN = Pattern.compile("(?<![{$#])\\{\\s*([a-zA-Z_][\\w.]*)\\s*}(?!})");

    /**
     * 路徑引用的資料集沒有取數
     */
    private static final Object MISSING = new Object();

    private final Map<String, List<JSONObject>> data;

    private AjPdfSnapshotFiller(Map<String, List<JSONObject>> data) {
        this.data = data;
    }

    /**
     * 只保留實際輸出的頁面、元素（原地修改），取數、填數、生成 PDF 都只看投影后的快照：隱藏、不在繪製順序裡的元素不取數、不隨預覽返回
     *
     * 1. 頁面：document.pageOrder 裡的頁面；pages、各頁元素、原生文字（nativeTextSpansByPage）去掉不在順序裡的頁面
     * 2. 元素：各頁按 elementOrderByPage（沒有時按 elementsByPage 的順序），去掉隱藏的、不在順序裡的；順序改寫為保留的元素
     * 3. 資源（resourceBindings）：去掉保留的元素沒有引用（resourceId）的圖片、PDF 資源；字型資源由樣式引用，保留
     *
     * @param snapshot PDF 快照
     */
    public static void project(JSONObject snapshot) {
        // 1. 頁面順序
        JSONObject doc = snapshot.getJSONObject("document");
        JSONArray pageOrder = doc != null ? doc.getJSONArray("pageOrder") : null;
        Set<String> pageIds = new LinkedHashSet<>();
        for (int i = 0; pageOrder != null && i < pageOrder.size(); i++) {
            if (pageOrder.get(i) instanceof String) {
                pageIds.add(pageOrder.getString(i));
            }
        }
        if (doc != null && doc.get("pages") instanceof Map) {
            doc.getJSONObject("pages").keySet().retainAll(pageIds);
        }
        // 2. 各頁的元素：按繪製順序，去掉隱藏的
        JSONObject editState = snapshot.getJSONObject("editState");
        Set<String> resourceIds = new HashSet<>();
        if (editState != null) {
            JSONObject elementsByPage = editState.getJSONObject("elementsByPage");
            JSONObject orderByPage = editState.getJSONObject("elementOrderByPage");
            JSONObject projectedElements = new JSONObject();
            JSONObject projectedOrder = new JSONObject();
            for (String pageId : pageIds) {
                JSONObject elements = elementsByPage != null ? elementsByPage.getJSONObject(pageId) : null;
                if (elements == null) {
                    continue;
                }
                JSONArray order = orderByPage != null ? orderByPage.getJSONArray(pageId) : null;
                Collection<?> ids = order != null ? order : new ArrayList<>(elements.keySet());
                JSONObject kept = new JSONObject();
                for (Object id : ids) {
                    if (!(id instanceof String) || kept.containsKey(id) || !(elements.get(id) instanceof Map)) {
                        continue;
                    }
                    JSONObject element = elements.getJSONObject((String) id);
                    if (element.getBooleanValue("hidden")) {
                        continue;
                    }
                    kept.put((String) id, element);
                    if (StrUtil.isNotEmpty(element.getString("resourceId"))) {
                        resourceIds.add(element.getString("resourceId"));
                    }
                }
                projectedElements.put(pageId, kept);
                projectedOrder.put(pageId, new JSONArray(new ArrayList<>(kept.keySet())));
            }
            editState.put("elementsByPage", projectedElements);
            editState.put("elementOrderByPage", projectedOrder);
            retainPages(editState.getJSONObject("nativeTextSpansByPage"), pageIds);
        }
        JSONObject metadata = snapshot.getJSONObject("metadata");
        if (metadata != null) {
            retainPages(metadata.getJSONObject("nativeTextSpansByPage"), pageIds);
        }
        // 3. 資源：只留保留的元素引用的，字型除外
        JSONObject bindings = snapshot.getJSONObject("resourceBindings");
        if (bindings != null) {
            bindings.entrySet().removeIf(entry -> !resourceIds.contains(entry.getKey())
                    && !(entry.getValue() instanceof Map && "font".equals(((Map<?, ?>) entry.getValue()).get("type"))));
        }
    }

    private static void retainPages(JSONObject byPage, Set<String> pageIds) {
        if (byPage != null) {
            byPage.keySet().retainAll(pageIds);
        }
    }

    /**
     * 收集快照裡引用的資料集編碼：各元素的 fieldKey、bindingField，文字、列表、富文字片段、QR Code、條碼裡佔位符路徑的第一段
     *
     * 呼叫方先 {@link #project(JSONObject)}，只收集實際輸出的元素
     *
     * @param snapshot PDF 快照
     * @return 資料集編碼，按出現順序
     */
    public static Set<String> collectSetCodes(JSONObject snapshot) {
        Set<String> setCodes = new LinkedHashSet<>();
        for (JSONObject element : elements(snapshot)) {
            addSetCode(setCodes, element.getString("fieldKey"));
            addSetCode(setCodes, element.getString("bindingField"));
            for (String text : templateTexts(element)) {
                Matcher matcher = DOLLAR_TOKEN.matcher(text);
                while (matcher.find()) {
                    addSetCode(setCodes, matcher.group(1));
                }
                matcher = BRACE_TOKEN.matcher(text);
                while (matcher.find()) {
                    addSetCode(setCodes, matcher.group(1));
                }
            }
        }
        return setCodes;
    }

    private static void addSetCode(Set<String> setCodes, String path) {
        if (StrUtil.isBlank(path)) {
            return;
        }
        String setCode = StrUtil.subBefore(path.trim(), '.', false);
        if (StrUtil.isNotEmpty(setCode)) {
            setCodes.add(setCode);
        }
    }

    /**
     * 元素裡可寫佔位符的文字：文字的 content、富文字片段，列表的每一項，QR Code、條碼的 content
     */
    private static List<String> templateTexts(JSONObject element) {
        List<String> texts = new ArrayList<>();
        String type = element.getString("type");
        if ("text".equals(type) || "qrcode".equals(type) || "barcode".equals(type)) {
            addText(texts, element.getString("content"));
        }
        JSONArray spans = element.getJSONArray("richSpans");
        if ("text".equals(type) && spans != null) {
            for (int i = 0; i < spans.size(); i++) {
                JSONObject span = spans.getJSONObject(i);
                addText(texts, span != null ? span.getString("text") : null);
            }
        }
        JSONArray items = element.getJSONArray("items");
        if ("list".equals(type) && items != null) {
            for (int i = 0; i < items.size(); i++) {
                addText(texts, items.getString(i));
            }
        }
        return texts;
    }

    private static void addText(List<String> texts, String text) {
        if (text != null) {
            texts.add(text);
        }
    }

    /**
     * 把資料填進快照（原地修改）
     *
     * @param snapshot PDF 快照
     * @param data     資料：資料集編碼 -> 資料行；只放取過數的資料集
     */
    public static void fill(JSONObject snapshot, Map<String, List<JSONObject>> data) {
        AjPdfSnapshotFiller filler = new AjPdfSnapshotFiller(data);
        for (JSONObject element : elements(snapshot)) {
            filler.fillElement(element);
        }
        // 去掉設計期的示例資料、欄位結構，見類註解的差異 3
        JSONObject metadata = snapshot.getJSONObject("metadata");
        if (metadata != null) {
            metadata.remove("sampleData");
            metadata.remove("datasets");
        }
    }

    private void fillElement(JSONObject element) {
        String type = element.getString("type");
        String bindingField = element.getString("bindingField");
        String key = StrUtil.isNotEmpty(element.getString("fieldKey")) ? element.getString("fieldKey") : bindingField;
        if ("text".equals(type) || "qrcode".equals(type) || "barcode".equals(type)) {
            // QR Code、條碼同 yudao-univer 只認 bindingField
            String bindKey = "text".equals(type) ? key : bindingField;
            if (element.get("content") != null || bindKey != null) {
                element.put("content", resolveTemplate(StrUtil.nullToEmpty(element.getString("content")), bindKey));
            }
            JSONArray spans = element.getJSONArray("richSpans");
            if ("text".equals(type) && spans != null) {
                for (int i = 0; i < spans.size(); i++) {
                    JSONObject span = spans.getJSONObject(i);
                    if (span != null && span.getString("text") != null) {
                        span.put("text", replacePlaceholders(span.getString("text"), false));
                    }
                }
            }
        } else if ("list".equals(type)) {
            JSONArray items = element.getJSONArray("items");
            if (items != null) {
                for (int i = 0; i < items.size(); i++) {
                    if (items.get(i) != null) {
                        items.set(i, replacePlaceholders(items.getString(i), false));
                    }
                }
            }
        } else if ("table".equals(type)) {
            fillTable(element, bindingField);
        } else if ("image".equals(type)) {
            // 繫結到圖片地址時去掉設計時的圖片資源：匯出、瀏覽器都優先用 resourceId，不去掉會畫成設計時的舊圖
            Object bound = resolve(bindingField);
            if (bound instanceof String && !((String) bound).isEmpty()) {
                element.put("src", bound);
                element.remove("resourceId");
            }
        } else if ("checkbox".equals(type)) {
            Object bound = resolve(key);
            if (bound != MISSING && bound != null) {
                element.put("checked", Boolean.TRUE.equals(bound) || "true".equals(bound) || "1".equals(bound));
            }
        } else if ("radioGroup".equals(type) || "select".equals(type)) {
            Object bound = resolve(key);
            if (bound != MISSING && bound != null) {
                element.put("value", format(bound));
            }
        }
    }

    /**
     * 表格：bindingField 繫結到資料行時，按列的 field 取值寫進 rows（沒有繫結資料時保留範本裡的靜態行）
     */
    private void fillTable(JSONObject element, String bindingField) {
        Object bound = resolve(bindingField);
        if (!(bound instanceof List)) {
            return;
        }
        JSONArray columns = element.getJSONArray("columns");
        JSONArray rows = new JSONArray();
        for (Object row : (List<?>) bound) {
            JSONArray cells = new JSONArray();
            if (row instanceof List) {
                ((List<?>) row).forEach(cell -> cells.add(format(cell)));
            } else if (row instanceof Map) {
                for (int c = 0; columns != null && c < columns.size(); c++) {
                    JSONObject column = columns.getJSONObject(c);
                    String field = column != null ? column.getString("field") : null;
                    cells.add(field == null ? "" : format(((Map<?, ?>) row).get(field)));
                }
            } else {
                cells.add(format(row));
            }
            rows.add(cells);
        }
        element.put("rows", rows);
    }

    /**
     * 同 yudao-univer 的 resolveTemplateString（不含頁碼），見類註解的 2、3
     */
    String resolveTemplate(String raw, String bindKey) {
        if (bindKey != null) {
            Object bound = resolve(bindKey);
            if (bound != MISSING && bound != null && !(bound instanceof Map) && !(bound instanceof Collection)) {
                if (raw.isEmpty()) {
                    return format(bound);
                }
                return hasPlaceholder(raw) ? replacePlaceholders(raw, true) : format(bound);
            }
        }
        return replacePlaceholders(raw, false);
    }

    private static boolean hasPlaceholder(String text) {
        return text.contains("${") || text.contains("#{") || text.contains("{");
    }

    /**
     * 替換佔位符
     *
     * @param preserveMissingDollar 有繫結值時為 true：${}、#{} 取不到值也原樣保留（同 yudao-univer）
     */
    private String replacePlaceholders(String input, boolean preserveMissingDollar) {
        // 1. ${路徑}、#{路徑}：資料集沒有取數時原樣保留，取了數但沒有值時寫空文字
        StringBuffer sb = new StringBuffer();
        Matcher matcher = DOLLAR_TOKEN.matcher(input);
        while (matcher.find()) {
            Object value = resolve(matcher.group(1).trim());
            String replacement = value == MISSING || (value == null && preserveMissingDollar) ? matcher.group()
                    : format(value);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        // 2. {路徑}：有值時才替換
        String result = sb.toString();
        sb = new StringBuffer();
        matcher = BRACE_TOKEN.matcher(result);
        while (matcher.find()) {
            Object value = resolve(matcher.group(1).trim());
            String replacement = value == MISSING || value == null ? matcher.group() : format(value);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * 按路徑取值，見類註解的 1
     *
     * @return 值；資料集沒有取數時返回 {@link #MISSING}，取了數但沒有值時返回 null
     */
    Object resolve(String path) {
        if (StrUtil.isBlank(path)) {
            return MISSING;
        }
        path = path.trim();
        // 1. 資料集本身：全部行
        if (data.containsKey(path)) {
            return data.get(path);
        }
        // 2. 資料集編碼.欄位：第一行的欄位值
        int dot = path.indexOf('.');
        if (dot <= 0 || !data.containsKey(path.substring(0, dot))) {
            return MISSING;
        }
        List<JSONObject> rows = data.get(path.substring(0, dot));
        JSONObject row = rows == null ? null : rows.stream().filter(Objects::nonNull).findFirst().orElse(null);
        if (row == null) {
            return null;
        }
        String field = path.substring(dot + 1);
        if (row.containsKey(field)) {
            return row.get(field);
        }
        Object current = row;
        for (String part : field.split("\\.")) {
            if (!(current instanceof Map)) {
                return null;
            }
            current = ((Map<?, ?>) current).get(part);
        }
        return current;
    }

    /**
     * 值的文字，同 AjWordSnapshotFiller#format：數值按原精度（BigDecimal 不用科學計數法），物件、陣列寫成 JSON
     */
    static String format(Object value) {
        if (value == null || value == MISSING) {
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
     * 快照裡的全部元素：editState.elementsByPage 各頁的元素（不論是否隱藏、是否在繪製順序裡）
     */
    static List<JSONObject> elements(JSONObject snapshot) {
        List<JSONObject> elements = new ArrayList<>();
        JSONObject editState = snapshot.getJSONObject("editState");
        JSONObject elementsByPage = editState != null ? editState.getJSONObject("elementsByPage") : null;
        if (elementsByPage == null) {
            return elements;
        }
        for (String pageId : elementsByPage.keySet()) {
            JSONObject pageElements = elementsByPage.getJSONObject(pageId);
            if (pageElements == null) {
                continue;
            }
            for (String elementId : pageElements.keySet()) {
                if (pageElements.get(elementId) instanceof Map) {
                    elements.add(pageElements.getJSONObject(elementId));
                }
            }
        }
        return elements;
    }

}
