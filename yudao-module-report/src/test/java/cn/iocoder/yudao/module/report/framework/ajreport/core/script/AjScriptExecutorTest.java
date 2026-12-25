package cn.iocoder.yudao.module.report.framework.ajreport.core.script;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONWriter;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_SCRIPT_EXECUTE_ERROR;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjScriptExecutor} 的單元測試：真實執行 Nashorn、Groovy，語義對齊 AJ-Report
 *
 * @author 芋道原始碼
 */
public class AjScriptExecutorTest {

    private final AjScriptExecutor executor = new AjScriptExecutor();

    private static List<JSONObject> rows(String json) {
        return new ArrayList<>(JSON.parseArray(json, JSONObject.class));
    }

    private static AjScriptExecutor.VerificationParam verificationParam(String sampleItem) {
        AjScriptExecutor.VerificationParam param = new AjScriptExecutor.VerificationParam();
        param.setSetCode("set1");
        param.setParamName("orderNo");
        param.setParamDesc("訂單號");
        param.setParamType("String");
        param.setSampleItem(sampleItem);
        param.setRequiredFlag(1);
        param.setValidationRules("rule");
        param.setOrderNum(3);
        return param;
    }

    private static void assertScriptError(Runnable runnable) {
        ServiceException ex = assertThrows(ServiceException.class, runnable::run);
        assertEquals(AJ_SCRIPT_EXECUTE_ERROR.getCode(), ex.getCode());
    }

    // ========== JS 資料轉換 ==========

    @Test
    public void testTransformJs_returnInputList() {
        // 準備引數
        List<JSONObject> data = rows("[{\"a\":1},{\"a\":2}]");

        // 呼叫
        // 同源預設範本：直接返回入參（Java List），原樣使用
        List<JSONObject> result = executor.transformJs("function dataTransform(data){\n\treturn data;\n}", data);

        // 斷言：返回的就是入參物件本身
        assertSame(data, result);
    }

    @Test
    public void testTransformJs_javaObjectInput() {
        // 準備引數
        // 同源：入參是 Java 的 List<JSONObject>，可以呼叫 Java 方法、按 Map 讀寫欄位
        String script = "function dataTransform(data){"
                + " for (var i = 0; i < data.size(); i++) { var row = data.get(i); row.put('b', row.get('a') * 10); row.c = 'x' + i; }"
                + " return data; }";

        // 呼叫
        List<JSONObject> result = executor.transformJs(script, rows("[{\"a\":1},{\"a\":2}]"));

        // 斷言：每一行都被指令碼改寫
        assertEquals(2, result.size());
        assertEquals(20, result.get(1).getIntValue("b"));
        assertEquals("x1", result.get(1).getString("c"));
    }

    @Test
    public void testTransformJs_javaTypeAllowed() {
        // 準備引數
        // 同源：可以訪問 Java（Java.type），只禁止黑名單裡的類
        String script = "function dataTransform(data){"
                + " var ArrayList = Java.type('java.util.ArrayList'); var JSONObject = Java.type('com.alibaba.fastjson2.JSONObject');"
                + " var list = new ArrayList(); var row = new JSONObject(); row.put('n', data.size()); list.add(row); return list; }";

        // 呼叫
        List<JSONObject> result = executor.transformJs(script, rows("[{\"a\":1},{\"a\":2},{\"a\":3}]"));

        // 斷言：指令碼透過 Java.type 建立的物件被正確返回
        assertEquals(1, result.size());
        assertEquals(3, result.get(0).getIntValue("n"));
    }

    @Test
    public void testTransformJs_jsArrayReturned() {
        // 準備引數
        // 同源：JS 陣列返回給 Java 是 {"0":{...}} 這樣的物件，按順序取各個值作為資料行
        String script = "function dataTransform(data){ var r = []; for (var i = 0; i < data.size(); i++) {"
                + " r.push({name: data.get(i).name, v: i}); } return r; }";

        // 呼叫
        List<JSONObject> result = executor.transformJs(script, rows("[{\"name\":\"a\"},{\"name\":\"b\"}]"));

        // 斷言：JS 陣列轉成資料行，順序與取值正確
        assertEquals(2, result.size());
        assertEquals("a", result.get(0).getString("name"));
        assertEquals("b", result.get(1).getString("name"));
        assertEquals(1, result.get(1).getIntValue("v"));
    }

    @Test
    public void testTransformJs_nestedArraysAndObjects_serializedAsJson() {
        // 準備引數：返回 JS 陣列，第一行原樣返回入參的 Java 行，第二行是帶混合巢狀陣列、物件的 JS 物件（上游跟進 UP-23）
        List<JSONObject> data = rows("[{\"id\":1,\"keep\":[1,2],\"o\":{\"q\":\"w\"}}]");
        JSONObject first = data.get(0);
        String script = "function dataTransform(data){ return [data[0], {name: 'a', n: 1, f: 1.5, tags: ['x', 'y'],"
                + " items: [{sku: 'p1', qty: 2}, [3, [4]]], meta: {level: 1, path: [1, {z: true}]},"
                + " empty: [], obj: {}, nul: null, und: undefined, holes: [1, null, undefined]}]; }";

        // 呼叫
        List<JSONObject> result = executor.transformJs(script, data);

        // 斷言：原樣返回的行仍是入參物件，欄位不變
        assertEquals(2, result.size());
        assertSame(first, result.get(0));
        assertEquals(JSON.parseObject("{\"id\":1,\"keep\":[1,2],\"o\":{\"q\":\"w\"}}"),
                JSON.parseObject(JsonUtils.toJsonString(result.get(0))));
        // 斷言：行內的 JS 陣列、物件逐層轉成 JSONArray、JSONObject；普通欄位、null 不變，undefined 為 null
        JSONObject row = result.get(1);
        assertEquals(JSONArray.class, row.get("tags").getClass());
        assertEquals("[\"x\",\"y\"]", row.getString("tags"));
        assertEquals(JSONObject.class, row.getJSONObject("meta").getClass());
        assertEquals(JSONArray.class, row.getJSONArray("items").get(1).getClass());
        assertTrue(row.containsKey("nul") && row.get("nul") == null);
        assertTrue(row.containsKey("und") && row.get("und") == null);
        // 斷言：介面的 Jackson 序列化（JsonUtils，忽略 null 值的欄位）與 fastjson 得到同樣的 JSON 陣列、物件
        String expected = "{\"name\":\"a\",\"n\":1,\"f\":1.5,\"tags\":[\"x\",\"y\"],"
                + "\"items\":[{\"sku\":\"p1\",\"qty\":2},[3,[4]]],\"meta\":{\"level\":1,\"path\":[1,{\"z\":true}]},"
                + "\"empty\":[],\"obj\":{},\"holes\":[1,null,null]}";
        assertEquals(expected, JsonUtils.toJsonString(row));
        assertEquals(expected, JSON.toJSONString(row));
    }

    @Test
    public void testTransformJs_sparseArrayByLengthAndSlot() {
        // 準備引數：真正的稀疏陣列（a[3] 賦值留下 1、2 兩個空位，字面量 [, x] 的空位），陣列上另加屬性 note，末尾顯式 undefined、null
        String script = "function dataTransform(data){ var a = [1]; a[3] = 'x'; a.note = 'private';"
                + " var b = [, {k: 1}]; var c = [null, undefined]; c.length = 4;"
                + " return [{a: a, b: b, c: c, n: a.length}]; }";

        // 呼叫
        JSONObject row = executor.transformJs(script, rows("[]")).get(0);

        // 斷言：按 length 逐個下標輸出，空位、null、undefined 為 null，順序不變；附加屬性 note 不作為元素
        assertEquals("[1,null,null,\"x\"]", JsonUtils.toJsonString(row.get("a")));
        assertEquals("[null,{\"k\":1}]", JsonUtils.toJsonString(row.get("b")));
        assertEquals("[null,null,null,null]", JsonUtils.toJsonString(row.get("c")));
        assertEquals(4, row.getIntValue("n"));
        assertEquals("[1,null,null,\"x\"]", JSON.toJSONString(row.get("a"), JSONWriter.Feature.WriteNulls));

        // 呼叫，並斷言異常：只設 length、沒有元素的稀疏陣列，length 超出 Java 的 int 範圍（JS 允許到 2^32 - 1），報指令碼錯誤，不截斷
        for (String length : new String[]{"2147483648", "4294967295"}) {
            ServiceException ex = assertThrows(ServiceException.class, () -> executor.transformJs("function dataTransform(data){"
                    + " var a = []; a.length = " + length + "; return [{a: a}]; }", rows("[]")));
            assertEquals(AJ_SCRIPT_EXECUTE_ERROR.getCode(), ex.getCode());
            assertTrue(ex.getMessage().contains("陣列長度 " + length + " 超出範圍"), ex.getMessage());
        }
    }

    @Test
    public void testTransformJs_nestedObjectOwnEnumerableKeysOnly() {
        // 準備引數：巢狀物件以 {inherited} 為原型，自身有 own、值為 undefined 的 und，另有不可列舉的 hidden
        String script = "function dataTransform(data){ var proto = {inherited: 'p'}; var o = Object.create(proto);"
                + " o.own = 2; o.und = undefined; Object.defineProperty(o, 'hidden', {value: 3, enumerable: false});"
                + " return [{o: o, list: [o]}]; }";

        // 呼叫
        JSONObject row = executor.transformJs(script, rows("[]")).get(0);

        // 斷言：只有自身的可列舉屬性，原型上的 inherited、不可列舉的 hidden 不混入；undefined 為 null
        JSONObject o = row.getJSONObject("o");
        assertEquals(Arrays.asList("own", "und"), new ArrayList<>(o.keySet()));
        assertEquals(2, o.getIntValue("own"));
        assertNull(o.get("und"));
        assertEquals("[{\"own\":2}]", JsonUtils.toJsonString(row.get("list")));
    }

    @Test
    public void testTransformJs_jsValuesWrittenIntoJavaRows() {
        // 準備引數：直接返回入參（Java List），指令碼往 Java 行裡寫入 JS 陣列、物件，另一行不動
        List<JSONObject> data = rows("[{\"id\":1},{\"id\":2,\"keep\":[1,2]}]");
        JSONArray keep = data.get(1).getJSONArray("keep");
        String script = "function dataTransform(data){ data[0].tags = ['x']; data[0].obj = {k: [1, {z: 2}]};"
                + " data[0].s = 'v'; return data; }";

        // 呼叫
        List<JSONObject> result = executor.transformJs(script, data);

        // 斷言：仍是入參列表；寫入的 JS 值轉成 JSON 陣列、物件，字串與另一行原樣保留
        assertSame(data, result);
        assertEquals("[\"x\"]", JsonUtils.toJsonString(result.get(0).get("tags")));
        assertEquals("{\"k\":[1,{\"z\":2}]}", JsonUtils.toJsonString(result.get(0).get("obj")));
        assertEquals("v", result.get(0).getString("s"));
        assertSame(keep, result.get(1).get("keep"));
    }

    @Test
    public void testTransformJs_arrayPushedIntoRowByLengthLoop() {
        // 準備引數：上游 I8Z72F 原帖指令碼，按 data.length 遍歷入參，給每行的 value 賦一個 push 出來的 JS 陣列
        List<JSONObject> data = rows("[{\"create_time\":\"2023-05-05\",\"sum_nums\":25}]");
        String script = "function dataTransform(data){\n"
                + "\tfor(var i = 0;i<data.length;i++){\n"
                + "\t\t//自定義指令碼內容\n"
                + "\t\t//var obj = eval(data[i]);\n"
                + "\t\tvar obj = data[i];\n"
                + "\t\tvar arr = [];\n"
                + "\t\tarr.push(1);\n"
                + "\t\tarr.push(2);\n"
                + "\t\tobj.value =  arr;\n"
                + "\n"
                + "\t}\n"
                + "\treturn data;\n"
                + "}";

        // 呼叫
        List<JSONObject> result = executor.transformJs(script, data);

        // 斷言：value 是陣列 [1,2]，不是原帖的 {"0":1,"1":2}；其餘欄位不變
        assertEquals(1, result.size());
        JSONObject row = result.get(0);
        assertEquals(JSONArray.class, row.get("value").getClass());
        assertEquals("[1,2]", JsonUtils.toJsonString(row.get("value")));
        assertEquals(JSON.parseObject("{\"create_time\":\"2023-05-05\",\"sum_nums\":25,\"value\":[1,2]}"),
                JSON.parseObject(JsonUtils.toJsonString(row)));
    }

    @Test
    public void testTransformJs_blackListedClassesDenied() {
        // 呼叫，並斷言異常：黑名單類（含字串拼接的類名）無法訪問
        // 同源 ClassFilter：Runtime、ProcessBuilder 不能訪問；指令碼文字里的類名也會被去掉
        assertScriptError(() -> executor.transformJs("function dataTransform(data){"
                + " var R = Java.type('java.lang.Run' + 'time'); return data; }", rows("[]")));
        assertScriptError(() -> executor.transformJs("function dataTransform(data){"
                + " var P = Java.type('java.lang.ProcessBuilder'); return data; }", rows("[]")));
        // 斷言：指令碼文字中的黑名單類名被過濾掉
        assertEquals("var P = Java.type('');", AjScriptExecutor.filter("var P = Java.type('java.lang.ProcessBuilder');"));
    }

    @Test
    public void testTransformJs_freshGlobalEachCall() {
        // 呼叫：先執行一個定義了全域性變數 leaked 的指令碼
        executor.transformJs("var leaked = 1; function dataTransform(data){ return data; }", rows("[]"));

        // 上一個指令碼的函式、變數不會殘留：沒有定義 dataTransform 時報錯，而不是呼叫到上一個指令碼的函式
        assertScriptError(() -> executor.transformJs("var x = 1;", rows("[]")));
        // 呼叫：再執行讀取 leaked 的指令碼
        List<JSONObject> result = executor.transformJs("function dataTransform(data){"
                + " data.get(0).put('t', typeof leaked); return data; }", rows("[{}]"));
        // 斷言：上一個指令碼的全域性變數沒有殘留
        assertEquals("undefined", result.get(0).getString("t"));
    }

    @Test
    public void testTransformJs_errors() {
        // 呼叫，並斷言異常：指令碼拋錯、語法錯誤、返回值無法轉成資料行，均報指令碼執行錯誤
        assertScriptError(() -> executor.transformJs("function dataTransform(data){ throw new Error('boom'); }", rows("[]")));
        assertScriptError(() -> executor.transformJs("function dataTransform(data { ", rows("[]")));
        assertScriptError(() -> executor.transformJs("function dataTransform(data){ return 1; }", rows("[]")));
        assertScriptError(() -> executor.transformJs("function dataTransform(data){ return [1, 2]; }", rows("[]")));
    }

    @Test
    public void testTransformJs_processImplDenied() {
        // 同源黑名單的第三個類：ClassFilter 拒絕，指令碼文字里的類名也會被去掉
        // 斷言：三個黑名單類不暴露給指令碼，普通類放行
        assertFalse(AjScriptExecutor.isExposedToScripts("java.lang.ProcessImpl"));
        assertFalse(AjScriptExecutor.isExposedToScripts("java.lang.Runtime"));
        assertFalse(AjScriptExecutor.isExposedToScripts("java.lang.ProcessBuilder"));
        assertTrue(AjScriptExecutor.isExposedToScripts("java.util.ArrayList"));
        // 斷言：指令碼文字中的類名被過濾掉
        assertEquals("Java.type('')", AjScriptExecutor.filter("Java.type('java.lang.ProcessImpl')"));
        // 呼叫，並斷言異常：訪問 ProcessImpl 被拒絕（字串拼接與直接書寫兩種寫法）
        assertScriptError(() -> executor.transformJs("function dataTransform(data){"
                + " Java.type('java.lang.Process' + 'Impl'); return data; }", rows("[]")));
        assertScriptError(() -> executor.transformJs("function dataTransform(data){"
                + " Java.type('java.lang.ProcessImpl'); return data; }", rows("[]")));
    }

    @Test
    public void testCreateJsEngine_selectedByReflection() {
        // JDK 11+ 且類路徑有 nashorn-core 時用獨立的 org.openjdk.nashorn；JDK 8 的回退路徑見 jdk8-check 的冒煙記錄
        // 呼叫
        javax.script.ScriptEngine engine = AjScriptExecutor.createJsEngine();
        // 斷言：使用獨立的 org.openjdk.nashorn 引擎
        assertEquals("org.openjdk.nashorn.api.scripting.NashornScriptEngine", engine.getClass().getName());
    }

    // ========== JS 引數驗證 ==========

    @Test
    public void testValidateParam_fullParamObject() {
        // 準備引數
        // 同源：入參是引數物件，可以讀 sampleItem、paramName 等欄位
        String script = "function verification(data){ return data.paramName + ':' + data.sampleItem + ':' + data.setCode"
                + " + ':' + data.requiredFlag + ':' + data.orderNum + ':' + data.paramDesc + ':' + data.paramType; }";

        // 呼叫，並斷言：指令碼讀到引數物件的各個欄位
        assertEquals("orderNo:A1:set1:1:3:訂單號:String", executor.validateParam(script, verificationParam("A1")));
    }

    @Test
    public void testValidateParam_scriptCanAssignProperty() {
        // 入參的 setter 是鏈式的（返回 this）：指令碼里給屬性賦值仍然生效，同源 DataSetParamDto 的寫法
        // 準備引數
        AjScriptExecutor.VerificationParam param = verificationParam("a1");
        // 呼叫，並斷言：指令碼修改 sampleItem 後返回新值
        assertEquals("A1", executor.validateParam("function verification(data){ data.sampleItem = data.sampleItem.toUpperCase();"
                + " return data.sampleItem; }", param));
        // 斷言：入參物件本身的屬性也被修改
        assertEquals("A1", param.getSampleItem());
    }

    @Test
    public void testValidateParam_resultTypes() {
        // 呼叫，並斷言：以下按返回值型別逐類驗證
        // 布林原樣返回
        assertEquals(true, executor.validateParam("function verification(data){ return data.sampleItem == 'ok'; }",
                verificationParam("ok")));
        assertEquals(false, executor.validateParam("function verification(data){ return data.sampleItem == 'ok'; }",
                verificationParam("no")));
        // 字串、數字轉成字串（同源 Jackson convertValue）
        assertEquals("2099-01-01 00:00:00", executor.validateParam(
                "function verification(data){ return \"2099-01-01 00:00:00\"; }", verificationParam("")));
        assertEquals("5", executor.validateParam("function verification(data){ return 5; }", verificationParam("")));
        // 可以訪問 Java
        assertEquals("cba", executor.validateParam("function verification(data){"
                + " var SB = Java.type('java.lang.StringBuilder'); return new SB(data.sampleItem).reverse().toString(); }",
                verificationParam("abc")));
        // 沒有返回值
        assertNull(executor.validateParam("function verification(data){ }", verificationParam("")));
        assertNull(executor.validateParam("function verification(data){ return null; }", verificationParam("")));
        // 物件：源 Jackson 轉字串失敗
        assertScriptError(() -> executor.validateParam("function verification(data){ return {a: 1}; }", verificationParam("")));
        // 沒有 verification 函式
        assertScriptError(() -> executor.validateParam("var a = 1;", verificationParam("")));
    }

    // ========== Groovy ==========

    /**
     * 前端新建指令碼的範本：新介面 AjGroovyHandler、Fastjson2 的 JSONObject
     */
    private static final String GROOVY_TEMPLATE = "package com;\n\n"
            + "import com.alibaba.fastjson2.JSONObject;\n"
            + "import cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjGroovyHandler;\n\n"
            + "import java.util.List;\n\n"
            + "public class DemoGroovyHandler implements AjGroovyHandler {\n\n"
            + "    @Override\n"
            + "    public List<JSONObject> transform(List<JSONObject> data) {\n"
            + "        for (JSONObject row : data) { row.put(\"g\", row.getIntValue(\"a\") + 1); }\n"
            + "        return data;\n"
            + "    }\n"
            + "}";

    @Test
    public void testTransformGroovy_templateScript() {
        // 呼叫
        List<JSONObject> result = executor.transformGroovy(GROOVY_TEMPLATE, rows("[{\"a\":1},{\"a\":5}]"));

        // 斷言：範本指令碼能編譯執行
        assertEquals(2, result.get(0).getIntValue("g"));
        assertEquals(6, result.get(1).getIntValue("g"));
        // 再次執行命中編譯快取
        assertEquals(2, executor.transformGroovy(GROOVY_TEMPLATE, rows("[{\"a\":1}]")).get(0).getIntValue("g"));
    }

    @Test
    public void testTransformGroovy_createdRowInTransformParams() {
        // 準備引數：前置處理的指令碼自己構造新行返回
        String script = "package com;\n\n"
                + "import com.alibaba.fastjson2.JSONObject;\n"
                + "import cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjGroovyHandler;\n\n"
                + "import java.util.List;\n\n"
                + "public class DemoGroovyHandler implements AjGroovyHandler {\n\n"
                + "    @Override\n"
                + "    public List<JSONObject> transform(List<JSONObject> data) {\n\n"
                + "        return [new JSONObject([label: \"created\"])];\n"
                + "    }\n"
                + "}";

        // 呼叫，並斷言：返回的行作為改寫後的引數
        assertEquals(Collections.singletonMap("label", "created"),
                executor.transformParams(true, script, Collections.singletonMap("label", "input")));
    }

    @Test
    public void testTransformGroovy_fastjson2Template() {
        // 準備引數：前端新建指令碼的範本（Fastjson2 的 JSONObject），指令碼里檢查拿到的行型別
        String script = "package com;\n\n"
                + "import com.alibaba.fastjson2.JSONObject;\n"
                + "import cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjGroovyHandler;\n\n"
                + "import java.util.List;\n\n"
                + "public class DemoGroovyHandler implements AjGroovyHandler {\n\n"
                + "    @Override\n"
                + "    public List<JSONObject> transform(List<JSONObject> data) {\n\n"
                + "        for (JSONObject row : data) { row.put(\"native\", row.getClass() == JSONObject.class); }\n"
                + "        return data;\n"
                + "    }\n"
                + "}";
        List<JSONObject> data = rows("[{\"a\":1}]");

        // 呼叫
        List<JSONObject> result = executor.transformGroovy(script, data);

        // 斷言：直接拿到 Fastjson2 的行，原樣返回時仍是入參
        assertSame(data, result);
        assertTrue(result.get(0).getBooleanValue("native"));
    }

    @Test
    public void testTransformGroovy_returnNull() {
        // 呼叫，並斷言：返回 null 時為 null（由呼叫方按空資料處理）
        String handler = "import " + AjGroovyHandler.class.getName() + "\n";
        assertNull(executor.transformGroovy(handler + "class N implements AjGroovyHandler { List transform(List d) { null } }",
                rows("[{\"a\":1}]")));
    }

    @Test
    public void testTransformGroovy_inProcessJavaAccess() {
        // 同源：在本程序執行，可以使用 Java 類
        // 準備引數
        String script = "import cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjGroovyHandler\n"
                + "import com.alibaba.fastjson2.JSONObject\n"
                + "class H implements AjGroovyHandler {\n"
                + "  List<JSONObject> transform(List<JSONObject> data) {\n"
                + "    def row = new JSONObject(); row.put('n', data.size()); row.put('p', System.getProperty('java.version') != null)\n"
                + "    [row]\n"
                + "  }\n"
                + "}";

        // 呼叫
        List<JSONObject> result = executor.transformGroovy(script, rows("[{},{}]"));

        // 斷言：指令碼在本程序執行，能使用 Java 類
        assertEquals(1, result.size());
        assertEquals(2, result.get(0).getIntValue("n"));
        assertTrue(result.get(0).getBooleanValue("p"));
    }

    @Test
    public void testTransformGroovy_notHandler_returnsDataUnchanged() {
        // 準備引數
        List<JSONObject> data = rows("[{\"a\":1}]");

        // 呼叫，並斷言：指令碼不是處理器時原樣返回入參
        assertSame(data, executor.transformGroovy("class NotHandler { def x = 1 }", data));
    }

    @Test
    public void testTransformGroovy_errors() {
        // 呼叫，並斷言異常
        // 編譯失敗
        assertScriptError(() -> executor.transformGroovy("class Broken implements {", rows("[]")));
        // 執行失敗
        assertScriptError(() -> executor.transformGroovy("import " + AjGroovyHandler.class.getName() + "\n"
                + "class Boom implements AjGroovyHandler { List transform(List d) { throw new IllegalStateException('boom') } }", rows("[]")));
    }

    @Test
    public void testTransformGroovy_newInterface_compiledAndExecuted() {
        // 準備引數：實現 AjGroovyHandler，每行寫入 tag 欄位
        String script = "import " + AjGroovyHandler.class.getName() + "\n"
                + "import com.alibaba.fastjson2.JSONObject\n"
                + "class TagHandler implements AjGroovyHandler {\n"
                + "  List<JSONObject> transform(List<JSONObject> data) {\n"
                + "    data.each { it.put('tag', 'ajhandler') }\n"
                + "    return data\n"
                + "  }\n"
                + "}";

        // 呼叫，並斷言：新介面的處理器被編譯並執行
        assertEquals("ajhandler", executor.transformGroovy(script, rows("[{\"a\":1}]")).get(0).getString("tag"));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testTransformGroovy_cacheHitAndEviction() {
        // 準備引數：透過反射取出指令碼編譯快取
        Map<String, Class<?>> cache = (Map<String, Class<?>>) ReflectionTestUtils.getField(executor, "groovyClassCache");
        String first = "class Cached0 { }";
        // 呼叫：首次執行，編譯並放入快取
        executor.transformGroovy(first, rows("[]"));
        Class<?> firstClass = cache.get(first);
        // 斷言：快取中有該指令碼編譯出的類
        assertNotNull(firstClass);
        // 同一段指令碼命中快取，不重新編譯
        executor.transformGroovy(first, rows("[]"));
        assertSame(firstClass, cache.get(first));

        // 寫滿之後再多一個：最久未用的被淘汰，快取不超過上限
        for (int i = 1; i <= AjScriptExecutor.GROOVY_CACHE_SIZE; i++) {
            executor.transformGroovy("class Cached" + i + " { }", rows("[]"));
        }
        assertEquals(AjScriptExecutor.GROOVY_CACHE_SIZE, cache.size());
        assertFalse(cache.containsKey(first));
        // 被淘汰的指令碼再次執行會重新編譯出新的類
        executor.transformGroovy(first, rows("[]"));
        assertNotSame(firstClass, cache.get(first));
    }

    @Test
    public void testToRows_andBrief() {
        // 呼叫，並斷言：toRows 按鍵順序取出各行
        assertEquals(Arrays.asList("a", "b"), Arrays.asList(
                AjScriptExecutor.toRows(JSON.parseObject("{\"0\":{\"k\":\"a\"},\"1\":{\"k\":\"b\"}}")).get(0).getString("k"),
                AjScriptExecutor.toRows(JSON.parseObject("{\"0\":{\"k\":\"a\"},\"1\":{\"k\":\"b\"}}")).get(1).getString("k")));
        // 呼叫，並斷言異常：入參不是 JSON 物件
        assertThrows(IllegalArgumentException.class, () -> AjScriptExecutor.toRows("x"));
        // 呼叫，並斷言：brief 取最內層異常資訊並去掉換行，無資訊時取異常類名
        assertEquals("inner msg", AjScriptExecutor.brief(new RuntimeException("outer", new IllegalStateException("inner\n msg"))));
        assertEquals("IllegalStateException", AjScriptExecutor.brief(new IllegalStateException()));
    }

    // ========== 前置處理 ==========

    private static Map<String, Object> params(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put((String) kv[i], kv[i + 1]);
        }
        return map;
    }

    @Test
    public void testTransformParams_js() {
        // 準備引數：JS 改寫一個引數、新增一個陣列引數、刪除一個引數；返回的第一行即全部引數
        String script = "function dataTransform(data) {\n"
                + "  var p = data[0];\n"
                + "  p.status = p.status + 'X'; p.ids = [1, '2']; p.removed = undefined;\n"
                + "  return data;\n"
                + "}";
        Map<String, Object> input = params("status", "A", "removed", "r");

        // 呼叫
        Map<String, Object> result = executor.transformParams(false, script, input);

        // 斷言：JS 陣列轉成 List；undefined 為 null；入參不被修改
        assertEquals("AX", result.get("status"));
        assertEquals(Arrays.asList(1, "2"), result.get("ids"));
        assertNull(result.get("removed"));
        assertEquals("A", input.get("status"));
    }

    @Test
    public void testTransformParams_groovy() {
        // 準備引數：Groovy 處理器，入口同資料轉換
        String script = "import cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjGroovyHandler\n"
                + "import com.alibaba.fastjson2.JSONObject\n"
                + "class P implements AjGroovyHandler {\n"
                + "  List<JSONObject> transform(List<JSONObject> data) { data[0].put('status', data[0].getString('status') + 'G'); data }\n"
                + "}";

        // 呼叫，並斷言
        assertEquals("AG", executor.transformParams(true, script, params("status", "A")).get("status"));
    }

    @Test
    public void testTransformParams_groovyPrimitiveArray() {
        // 準備引數：Groovy 返回基本型別陣列 int[]，同 Object[] 作為簡單值的陣列
        String script = "import cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjGroovyHandler\n"
                + "import com.alibaba.fastjson2.JSONObject\n"
                + "class P implements AjGroovyHandler {\n"
                + "  List<JSONObject> transform(List<JSONObject> data) {\n"
                + "    data[0].put('ids', [1, 2] as int[]); data[0].put('names', ['a', 'b'] as String[]); data\n"
                + "  }\n"
                + "}";

        // 呼叫
        Map<String, Object> result = executor.transformParams(true, script, params());

        // 斷言
        assertEquals(Arrays.asList(1, 2), result.get("ids"));
        assertEquals(Arrays.asList("a", "b"), result.get("names"));
    }

    @Test
    public void testToParamValue_arrays() {
        // 呼叫，並斷言：基本型別陣列、Object[] 轉成 List
        assertEquals(Arrays.asList(1L, 2L), AjScriptExecutor.toParamValue(new long[]{1L, 2L}));
        assertEquals(Arrays.asList(true, false), AjScriptExecutor.toParamValue(new boolean[]{true, false}));
        assertEquals(Arrays.asList("a", null), AjScriptExecutor.toParamValue(new Object[]{"a", null}));
        // 呼叫，並斷言：巢狀陣列（含基本型別陣列的陣列）、物件陣列不是簡單值的陣列
        assertFalse(AjScriptExecutor.toParamValue(new int[][]{{1}}) instanceof List);
        assertFalse(AjScriptExecutor.toParamValue(new Object[]{new int[]{1}}) instanceof List);
        assertFalse(AjScriptExecutor.toParamValue(Collections.singletonList(Collections.singletonList(1))) instanceof List);
        assertFalse(AjScriptExecutor.toParamValue(new Object[]{new Object()}) instanceof List);
    }

    @Test
    public void testTransformParams_emptyResultKeepsParams() {
        // 呼叫，並斷言：沒有返回行時引數不變
        Map<String, Object> result = executor.transformParams(false, "function dataTransform(data) { return []; }",
                params("status", "A"));
        assertEquals(Collections.singletonMap("status", "A"), result);
    }

    @Test
    public void testTransformParams_complexValueRejected() {
        // 呼叫，並斷言異常：物件、巢狀陣列不是簡單值
        ServiceException ex = assertThrows(ServiceException.class, () -> executor.transformParams(false,
                "function dataTransform(data) { data[0].o = {a: 1}; return data; }", params()));
        assertEquals(AJ_SCRIPT_EXECUTE_ERROR.getCode(), ex.getCode());
        assertTrue(ex.getMessage().contains("o"));
        assertThrows(ServiceException.class, () -> executor.transformParams(false,
                "function dataTransform(data) { data[0].o = [[1]]; return data; }", params()));
    }

}
