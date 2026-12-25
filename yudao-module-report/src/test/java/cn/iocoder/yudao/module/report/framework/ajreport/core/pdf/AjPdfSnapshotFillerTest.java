package cn.iocoder.yudao.module.report.framework.ajreport.core.pdf;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjPdfSnapshotFiller} 的單元測試：繫結、佔位符規則同 yudao-univer 的 resolveTemplateString（提交 4b140af）
 *
 * @author 芋道原始碼
 */
public class AjPdfSnapshotFillerTest {

    /**
     * 一頁的快照：元素按傳入順序放進 page-1
     */
    static JSONObject snapshot(JSONObject... elements) {
        JSONObject byId = new JSONObject();
        JSONArray order = new JSONArray();
        for (JSONObject element : elements) {
            byId.put(element.getString("id"), element);
            order.add(element.getString("id"));
        }
        return new JSONObject().fluentPut("schema", "univer-pdf-unit").fluentPut("schemaVersion", 1).fluentPut("id", "pdf-1")
                .fluentPut("document", new JSONObject().fluentPut("pageSize", new JSONObject().fluentPut("width", 595.28).fluentPut("height", 841.89))
                        .fluentPut("pages", new JSONObject().fluentPut("page-1", new JSONObject().fluentPut("id", "page-1")))
                        .fluentPut("pageOrder", JSONArray.of("page-1")))
                .fluentPut("editState", new JSONObject().fluentPut("elementsByPage", new JSONObject().fluentPut("page-1", byId))
                        .fluentPut("elementOrderByPage", new JSONObject().fluentPut("page-1", order)))
                .fluentPut("metadata", new JSONObject().fluentPut("sampleData", new JSONObject().fluentPut("order.no", "SAMPLE"))
                        .fluentPut("datasets", JSONArray.of(new JSONObject().fluentPut("code", "order"))));
    }

    static JSONObject element(String id, String type) {
        return new JSONObject().fluentPut("id", id).fluentPut("type", type).fluentPut("transform",
                new JSONObject().fluentPut("left", 10).fluentPut("top", 10).fluentPut("width", 200).fluentPut("height", 40));
    }

    static JSONObject text(String id, String content, String bindingField) {
        return element(id, "text").fluentPut("content", content).fluentPut("bindingField", bindingField);
    }

    private static Map<String, List<JSONObject>> data() {
        Map<String, List<JSONObject>> data = new HashMap<>();
        data.put("order", Collections.singletonList(new JSONObject().fluentPut("no", "A001").fluentPut("customer", "張三")
                .fluentPut("amount", new BigDecimal("1234.50")).fluentPut("logo", "https://files.example.com/logo.png")
                .fluentPut("paid", "1").fluentPut("level", "VIP").fluentPut("remark", null)
                .fluentPut("addr", new JSONObject().fluentPut("city", "上海"))));
        data.put("items", Arrays.asList(new JSONObject().fluentPut("name", "筆").fluentPut("qty", 2),
                new JSONObject().fluentPut("name", "本").fluentPut("qty", 3)));
        data.put("empty", Collections.emptyList());
        return data;
    }

    private static JSONObject elementOf(JSONObject snapshot, String id) {
        return snapshot.getJSONObject("editState").getJSONObject("elementsByPage").getJSONObject("page-1").getJSONObject(id);
    }

    @Test
    public void testCollectSetCodes() {
        // 準備引數：繫結欄位、各種佔位符、列表、富文字、QR Code；{{page}} 與普通花括號文字不算
        JSONObject snapshot = snapshot(text("t1", "單號 ${order.no}", null), text("t2", "", "customer.name"),
                text("t3", "第 {{page}} 頁 {plain} #{items.name}", null).fluentPut("richSpans", JSONArray.of(new JSONObject().fluentPut("text", "${rich.a}"))),
                element("l1", "list").fluentPut("items", JSONArray.of("{listset.x}")),
                element("q1", "qrcode").fluentPut("content", "${qr.code}"),
                element("tb", "table").fluentPut("bindingField", "rows"),
                element("i1", "image").fluentPut("fieldKey", "img.src"));

        // 呼叫，並斷言：資料集編碼按出現順序；單花括號的 {plain} 也按路徑收集（取數時不在登記範圍就不取）
        assertEquals(Arrays.asList("order", "customer", "items", "plain", "rich", "listset", "qr", "rows", "img"),
                new ArrayList<>(AjPdfSnapshotFiller.collectSetCodes(snapshot)));
    }

    @Test
    public void testFill_textBindingAndPlaceholders() {
        // 準備引數
        JSONObject snapshot = snapshot(
                text("bound", "示例客戶", "order.customer"), // 繫結標量、content 沒有佔位符：換成繫結值
                text("boundEmpty", "", "order.amount"), // content 為空：繫結值（BigDecimal 不用科學計數法）
                text("mixed", "客戶 ${order.customer}，單號 {order.no}，備註 ${order.remark}", "order.no"), // 有佔位符：替換
                text("placeholders", "${order.no}|#{order.addr.city}|{order.level}|${order.remark}|{order.remark}|${other.x}|{{page}}/{{totalPages}}", null),
                text("emptyRows", "${empty.x}|{empty.x}", null),
                text("fieldKey", "原文", "order.no").fluentPut("fieldKey", "form_key"), // fieldKey 優先，取不到時按 content
                element("list", "list").fluentPut("items", JSONArray.of("${order.no}", "第 {{page}} 頁")),
                element("table", "table").fluentPut("bindingField", "items").fluentPut("columns", JSONArray.of(
                        new JSONObject().fluentPut("field", "name"), new JSONObject().fluentPut("field", "qty"),
                        new JSONObject().fluentPut("field", "missing"))).fluentPut("rows", JSONArray.of(JSONArray.of("樣例"))),
                element("staticTable", "table").fluentPut("rows", JSONArray.of(JSONArray.of("靜態"))),
                element("image", "image").fluentPut("src", "data:image/png;base64,AA==").fluentPut("bindingField", "order.logo"),
                element("checkbox", "checkbox").fluentPut("checked", false).fluentPut("bindingField", "order.paid"),
                element("select", "select").fluentPut("value", "").fluentPut("bindingField", "order.level"));

        // 呼叫
        AjPdfSnapshotFiller.fill(snapshot, data());

        // 斷言：文字
        assertEquals("張三", elementOf(snapshot, "bound").getString("content"));
        assertEquals("1234.50", elementOf(snapshot, "boundEmpty").getString("content"));
        assertEquals("客戶 張三，單號 A001，備註 ${order.remark}", elementOf(snapshot, "mixed").getString("content"));
        assertEquals("A001|上海|VIP||{order.remark}|${other.x}|{{page}}/{{totalPages}}",
                elementOf(snapshot, "placeholders").getString("content"));
        assertEquals("|{empty.x}", elementOf(snapshot, "emptyRows").getString("content"));
        assertEquals("原文", elementOf(snapshot, "fieldKey").getString("content"));
        assertEquals(JSONArray.of("A001", "第 {{page}} 頁"), elementOf(snapshot, "list").getJSONArray("items"));
        // 斷言：表格按列取每行的值；沒有繫結的表格保留靜態行
        assertEquals(JSON.parseArray("[[\"筆\",\"2\",\"\"],[\"本\",\"3\",\"\"]]"), elementOf(snapshot, "table").getJSONArray("rows"));
        assertEquals(JSON.parseArray("[[\"靜態\"]]"), elementOf(snapshot, "staticTable").getJSONArray("rows"));
        // 斷言：圖片、勾選框、下拉
        assertEquals("https://files.example.com/logo.png", elementOf(snapshot, "image").getString("src"));
        assertTrue(elementOf(snapshot, "checkbox").getBooleanValue("checked"));
        assertEquals("VIP", elementOf(snapshot, "select").getString("value"));
        // 斷言：去掉設計期的示例資料、欄位結構
        assertFalse(snapshot.getJSONObject("metadata").containsKey("sampleData"));
        assertFalse(snapshot.getJSONObject("metadata").containsKey("datasets"));
    }

    @Test
    public void testFill_noData_keptAsIs() {
        // 準備引數：資料集都不在登記範圍（沒有取數）
        JSONObject snapshot = snapshot(text("t", "${order.no} {order.no}", "order.customer"),
                element("table", "table").fluentPut("bindingField", "items").fluentPut("rows", JSONArray.of(JSONArray.of("樣例"))));

        // 呼叫
        AjPdfSnapshotFiller.fill(snapshot, new HashMap<>());

        // 斷言：佔位符、靜態行原樣保留
        assertEquals("${order.no} {order.no}", elementOf(snapshot, "t").getString("content"));
        assertEquals(JSON.parseArray("[[\"樣例\"]]"), elementOf(snapshot, "table").getJSONArray("rows"));
    }

    @Test
    public void testProject_onlyVisibleOrderedPagesAndElements() {
        // 準備引數：第 1 頁有隱藏的元素、不在繪製順序裡的元素、順序裡重複與不存在的編號；不在頁面順序裡的頁面、原生文字；
        // 圖片資源三個：被保留的元素引用、只被隱藏的元素引用、字型
        JSONObject snapshot = snapshot(text("visible", "${order.no}", null),
                text("hidden", "${secret.v}", null).fluentPut("hidden", true),
                element("img", "image").fluentPut("resourceId", "res-used"),
                element("hiddenImg", "image").fluentPut("resourceId", "res-hidden").fluentPut("hidden", true));
        JSONObject editState = snapshot.getJSONObject("editState");
        editState.getJSONObject("elementsByPage").getJSONObject("page-1").put("unordered", text("unordered", "${secret2.v}", "secret3.v"));
        editState.getJSONObject("elementOrderByPage").getJSONArray("page-1").addAll(Arrays.asList("visible", "missing"));
        snapshot.getJSONObject("document").getJSONObject("pages").put("page-orphan", new JSONObject().fluentPut("id", "page-orphan"));
        editState.getJSONObject("elementsByPage").put("page-orphan", new JSONObject().fluentPut("o", text("o", "${secret.v}", null)));
        editState.put("nativeTextSpansByPage", new JSONObject().fluentPut("page-1", new JSONArray()).fluentPut("page-orphan", new JSONArray()));
        snapshot.put("resourceBindings", new JSONObject()
                .fluentPut("res-used", new JSONObject().fluentPut("type", "image").fluentPut("dataUri", "data:image/png;base64,AA=="))
                .fluentPut("res-hidden", new JSONObject().fluentPut("type", "image").fluentPut("dataUri", "data:image/png;base64,BB=="))
                .fluentPut("res-font", new JSONObject().fluentPut("type", "font").fluentPut("dataUri", "data:font/ttf;base64,CC==")));

        // 呼叫
        AjPdfSnapshotFiller.project(snapshot);

        // 斷言：只剩順序裡、不隱藏的元素，順序改寫；不在頁面順序裡的頁面去掉；資源只留被引用的與字型
        assertEquals(new LinkedHashSet<>(Arrays.asList("visible", "img")),
                editState.getJSONObject("elementsByPage").getJSONObject("page-1").keySet());
        assertEquals(JSONArray.of("visible", "img"), editState.getJSONObject("elementOrderByPage").getJSONArray("page-1"));
        assertEquals(Collections.singleton("page-1"), editState.getJSONObject("elementsByPage").keySet());
        assertEquals(Collections.singleton("page-1"), snapshot.getJSONObject("document").getJSONObject("pages").keySet());
        assertEquals(Collections.singleton("page-1"), editState.getJSONObject("nativeTextSpansByPage").keySet());
        assertEquals(new HashSet<>(Arrays.asList("res-used", "res-font")), snapshot.getJSONObject("resourceBindings").keySet());
        // 斷言：只收集輸出的元素引用的資料集
        assertEquals(Collections.singleton("order"), AjPdfSnapshotFiller.collectSetCodes(snapshot));
    }

    @Test
    public void testFill_boundImageOverridesDesignResource() {
        // 準備引數：圖片繫結到圖片地址，同時帶設計時的圖片資源；另一張沒有繫結值，保留資源
        JSONObject snapshot = snapshot(element("bound", "image").fluentPut("bindingField", "order.logo").fluentPut("resourceId", "res-old"),
                element("unbound", "image").fluentPut("bindingField", "order.remark").fluentPut("resourceId", "res-keep"));

        // 呼叫
        AjPdfSnapshotFiller.fill(snapshot, data());

        // 斷言：繫結的圖片地址寫進 src，去掉 resourceId（匯出、瀏覽器都按 resourceId 優先）；沒有值的不變
        assertEquals("https://files.example.com/logo.png", elementOf(snapshot, "bound").getString("src"));
        assertFalse(elementOf(snapshot, "bound").containsKey("resourceId"));
        assertEquals("res-keep", elementOf(snapshot, "unbound").getString("resourceId"));
        assertNull(elementOf(snapshot, "unbound").get("src"));
    }

}
