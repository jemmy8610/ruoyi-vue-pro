package cn.iocoder.yudao.module.report.framework.ajreport.core.script;

import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import groovy.lang.GroovyClassLoader;
import lombok.Data;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.script.Invocable;
import javax.script.ScriptContext;
import javax.script.ScriptEngine;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_SCRIPT_EXECUTE_ERROR;

/**
 * AJ-Report 資料集指令碼執行器，移植自 AJ-Report 的 JsEngineUtil、JsTransformServiceImpl、GroovyTransformServiceImpl
 *
 * 1. 與源一致，指令碼在本程序執行，不限執行時間、記憶體，也不做沙箱隔離：
 *    有指令碼許可權（report:aj:data-set:script）的使用者，等同於能在伺服器上執行任意程式碼
 * 2. JS：Nashorn，可以訪問 Java（Java.type 等），只按源的黑名單禁止 java.lang.ProcessBuilder、java.lang.Runtime、
 *    java.lang.ProcessImpl（ClassFilter + 指令碼文字里去掉這三個類名）；入參是 Java 物件：
 *    資料轉換 dataTransform(data) 的 data 是 List&lt;JSONObject&gt;，引數驗證 verification(data) 的 data 是 {@link VerificationParam}
 * 3. Nashorn 按反射建立，相容 JDK 8、17、21：優先使用獨立的 org.openjdk.nashorn（nashorn-core，JDK 11+），
 *    不可用時回退 JDK 8 自帶的 jdk.nashorn
 * 4. Groovy：編譯指令碼，例項實現 {@link AjGroovyHandler} 時呼叫 transform，否則原樣返回資料
 * 5. 前置處理（參考 AJ-Report Pro 的 before 階段，源沒有）：複用 JS、Groovy 資料轉換的入口改寫查詢引數，見 {@link #transformParams}
 * 6. 資料行：JS、Groovy 拿到的都是 Fastjson2 的 JSONObject 本身（不包裝、不復制），按 Map、List 讀寫，如 data[i]、row['k']、row.put；
 *    不提供 fastjson 1.x API（com.alibaba.fastjson、getInnerMap 等）。JS 的返回值見 {@link #toRows}；Groovy 原樣返回 transform 的結果
 *
 * 與源的差異：
 * 1. JS 每次執行使用新的全域性作用域（源的 JsEngineUtil 每個執行緒複用一個引擎，上一個指令碼定義的函式、變數會留下）
 *    為什麼不對齊？同一執行緒先後執行不同資料集的指令碼，源會把上一個指令碼的同名函式、全域性變數帶到下一個，結果取決於執行順序
 * 2. Groovy 編譯結果按指令碼文字快取，最多 {@link #GROOVY_CACHE_SIZE} 個（源用一個共享的 GroovyClassLoader，每次取數都重新編譯）
 *    為什麼不對齊？快取只省掉同一指令碼的重複編譯，轉換結果與源相同
 * 3. 失敗統一拋 {@code AJ_SCRIPT_EXECUTE_ERROR}（源：JS 失敗為 EXECUTE_JS_ERROR，Groovy 執行失敗為 EXECUTE_GROOVY_ERROR，
 *    Groovy 編譯失敗拋編譯異常，由全域性異常處理返回 code 500）
 *    為什麼不對齊？統一成業務錯誤碼，前端按同一種提示展示指令碼錯誤
 *
 * @author 芋道原始碼
 */
@Slf4j
@Component
public class AjScriptExecutor {

    /**
     * JS 禁止訪問的類，同源 JsEngineUtil#blackList
     */
    static final Set<String> JS_BLACK_LIST = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "java.lang.ProcessBuilder", "java.lang.Runtime", "java.lang.ProcessImpl")));
    /**
     * Nashorn 的包名：獨立的 nashorn-core（JDK 11+）優先，JDK 8 自帶的兜底
     */
    private static final String[] NASHORN_PACKAGES = {"org.openjdk.nashorn.api.scripting", "jdk.nashorn.api.scripting"};

    /**
     * Groovy 編譯結果的快取個數
     */
    static final int GROOVY_CACHE_SIZE = 256;
    /**
     * 錯誤資訊的最大長度
     */
    private static final int MAX_ERROR_LENGTH = 300;
    /**
     * 前置處理返回的引數值不是簡單值時的標記，見 {@link #toParamValue(Object)}
     */
    private static final Object INVALID_PARAM_VALUE = new Object();

    /**
     * 同源：每個執行緒一個 JS 引擎
     */
    private final ThreadLocal<ScriptEngine> jsEngineHolder = ThreadLocal.withInitial(AjScriptExecutor::createJsEngine);
    /**
     * Groovy 編譯結果，鍵為指令碼文字；按訪問順序淘汰
     */
    private final Map<String, Class<?>> groovyClassCache = Collections.synchronizedMap(
            new LinkedHashMap<String, Class<?>>(16, 0.75f, true) {

                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Class<?>> eldest) {
                    return size() > GROOVY_CACHE_SIZE;
                }

            });

    /**
     * JS 引數驗證的入參，欄位同源 DataSetParamDto（指令碼里按 data.sampleItem 等訪問）
     */
    @Data
    @Accessors(chain = true)
    public static class VerificationParam {

        /**
         * 資料集編碼
         */
        private String setCode;
        /**
         * 引數名
         */
        private String paramName;
        /**
         * 引數描述
         */
        private String paramDesc;
        /**
         * 引數型別
         */
        private String paramType;
        /**
         * 引數示例項，即引數值
         */
        private String sampleItem;
        /**
         * 是否必填：1 是，0 否
         */
        private Integer requiredFlag;
        /**
         * JS 驗證規則
         */
        private String validationRules;
        /**
         * 排序
         */
        private Integer orderNum;

    }

    // ========== JS ==========

    /**
     * JS 引數驗證，同源 JsEngineUtil#verification：呼叫指令碼里的 verification(data)
     *
     * @param script JS 指令碼
     * @param param  引數，欄位同源 DataSetParamDto
     * @return Boolean（驗證是否透過）；其他返回值轉成字串（替換後的引數值）；沒有返回值時為 null
     */
    public Object validateParam(String script, VerificationParam param) {
        try {
            Object result = invokeJs(script, "verification", param);
            return toVerificationResult(result);
        } catch (ServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            log.info("[validateParam][執行 JS 驗證異常]", ex);
            throw exception(AJ_SCRIPT_EXECUTE_ERROR, brief(ex));
        }
    }

    /**
     * JS 資料轉換，同源 JsTransformServiceImpl、JsEngineUtil#eval：呼叫指令碼里的 dataTransform(data)
     */
    public List<JSONObject> transformJs(String script, List<JSONObject> data) {
        try {
            Object result = invokeJs(script, "dataTransform", data);
            return toRows(result);
        } catch (ServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            log.info("[transformJs][執行 JS 轉換異常]", ex);
            throw exception(AJ_SCRIPT_EXECUTE_ERROR, brief(ex));
        }
    }

    /**
     * 執行 JS 指令碼，再呼叫其中定義的函式
     *
     * @param script   指令碼
     * @param function 函式名：verification 或 dataTransform
     * @param arg      函式的唯一入參
     * @return 函式返回值，Nashorn 的原始物件
     */
    private Object invokeJs(String script, String function, Object arg) throws Exception {
        // 1. 取目前執行緒的引擎，換上新的全域性作用域：上一個指令碼定義的函式、變數不會帶到這次執行
        ScriptEngine engine = jsEngineHolder.get();
        engine.setBindings(engine.createBindings(), ScriptContext.ENGINE_SCOPE);
        // 2. 去掉黑名單類名後執行指令碼，定義出函式
        engine.eval(filter(script));
        // 3. 呼叫函式
        return ((Invocable) engine).invokeFunction(function, arg);
    }

    /**
     * 同源 JsEngineUtil#filter：把黑名單裡的類名從指令碼文字中去掉
     *
     * 只是第一道防線，Java.type 拼接類名等寫法繞得過去；真正攔截靠引擎的 ClassFilter，見 {@link #isExposedToScripts(String)}
     *
     * @param script 指令碼，可為 null
     * @return 去掉黑名單類名後的指令碼
     */
    static String filter(String script) {
        String text = StrUtil.nullToEmpty(script);
        for (String className : JS_BLACK_LIST) {
            text = text.replace(className, "");
        }
        return text;
    }

    /**
     * 轉換 verification 的返回值。同源：布林原樣返回；其他值由 Jackson convertValue 轉成字串（字串、數字可以，物件報錯）
     *
     * @param result 指令碼返回值
     * @return Boolean、String；沒有返回值（null、undefined）時為 null
     */
    static Object toVerificationResult(Object result) {
        // 1. 沒有返回值
        if (result == null || isUndefined(result)) {
            return null;
        }
        // 2. 布林：驗證是否透過
        if (result instanceof Boolean) {
            return result;
        }
        // 3. 其他：轉成字串，作為替換後的引數值；物件、陣列不能轉（源由 Jackson 報錯）
        if (result instanceof Map || result instanceof List) {
            throw new IllegalArgumentException("verification 只能返回 true/false 或字串");
        }
        return String.valueOf(result);
    }

    /**
     * 轉換 dataTransform 的返回值。同源：返回 List（例如直接返回入參）原樣使用；
     * JS 陣列返回給 Java 是 {"0":{...}} 這樣的物件，按順序取各個值作為資料行
     *
     * 與源的差異：
     * 1. 每一行統一轉成 JSONObject（源原樣保留 JS 物件，後續的字典轉換會型別轉換失敗）
     * 2. 行內欄位的 JS 陣列、物件逐層轉成 JSONArray、JSONObject，見 {@link #toJavaValue}（上游跟進 UP-23）
     *
     * @param result 指令碼返回值
     * @return 資料行
     */
    @SuppressWarnings("unchecked")
    static List<JSONObject> toRows(Object result) {
        // 1. 取出各行：Java 的 List 直接用（每行都已是 JSONObject 時原樣返回）；JS 陣列按順序取值
        Iterable<?> values;
        if (result instanceof List) {
            List<?> list = (List<?>) result;
            if (list.stream().allMatch(JSONObject.class::isInstance)) {
                list.forEach(row -> convertJsFields((JSONObject) row));
                return (List<JSONObject>) list;
            }
            values = list;
        } else if (result instanceof Map) {
            values = ((Map<?, ?>) result).values();
        } else {
            throw new IllegalArgumentException("dataTransform 必須返回陣列");
        }
        // 2. 每一行轉成 JSONObject，保持欄位順序；不是物件的行報錯
        List<JSONObject> rows = new ArrayList<>();
        for (Object value : values) {
            if (value instanceof JSONObject) {
                rows.add(convertJsFields((JSONObject) value));
            } else if (value instanceof Map) {
                JSONObject row = new JSONObject();
                ((Map<?, ?>) value).forEach((key, fieldValue) -> row.put(String.valueOf(key), toJavaValue(fieldValue)));
                rows.add(row);
            } else {
                throw new IllegalArgumentException("dataTransform 返回的每一行必須是物件");
            }
        }
        return rows;
    }

    /**
     * 把 Java 資料行裡指令碼寫入的 JS 陣列、物件原地轉成 JSONArray、JSONObject，見 {@link #toJavaValue}；其他欄位不動
     *
     * @param row 資料行
     * @return 同一行
     */
    private static JSONObject convertJsFields(JSONObject row) {
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (isScriptObject(entry.getValue())) {
                entry.setValue(toJavaValue(entry.getValue()));
            }
        }
        return row;
    }

    /**
     * 指令碼返回的值轉成 Java 值（上游跟進 UP-23），逐層轉換：
     * 1. JS 陣列轉成 JSONArray：同 JSON.stringify，按 length 取下標 0 到 length - 1（ScriptObjectMirror#getSlot），
     *    空位、null、undefined 為 null；陣列上另加的屬性（如 a.note）不是元素，不輸出；length 超過 Java 的 int 範圍時報指令碼錯誤
     * 2. JS 物件轉成 JSONObject：只取自身的可列舉屬性（ScriptObjectMirror#getOwnKeys(false)），保持順序，不含原型鏈上的屬性
     * 3. JS 的 undefined 為 null；字串、數字、布林、null，以及 Java 物件原樣返回
     * ScriptObjectMirror 的方法按反射呼叫，同時相容 JDK 8 自帶的 jdk.nashorn 與獨立的 org.openjdk.nashorn
     *
     * 與源的差異：源原樣保留 Nashorn 的 JS 物件，行內的陣列被序列化成 {"0":..,"1":..} 這樣的物件，取字串是 [object Array]
     *
     * @param value 指令碼返回的值
     * @return Java 值
     */
    static Object toJavaValue(Object value) {
        if (value != null && isUndefined(value)) {
            return null;
        }
        if (!isScriptObject(value)) {
            return value;
        }
        Map<?, ?> scriptObject = (Map<?, ?>) value;
        try {
            // 1. JS 陣列：按 length 逐個下標取值；length 由指令碼決定（稀疏陣列可以很大），不按它預分配，超出 Java 陣列下標範圍時報錯
            if (isJsArray(value)) {
                long length = ((Number) scriptObject.get("length")).longValue();
                if (length > Integer.MAX_VALUE) {
                    throw new IllegalArgumentException("dataTransform 返回的陣列長度 " + length + " 超出範圍");
                }
                Method getSlot = value.getClass().getMethod("getSlot", int.class);
                JSONArray array = new JSONArray();
                for (int i = 0; i < length; i++) {
                    array.add(toJavaValue(getSlot.invoke(value, i)));
                }
                return array;
            }
            // 2. JS 物件：自身的可列舉屬性；Map#get 已把 undefined 轉成 null
            String[] keys = (String[]) value.getClass().getMethod("getOwnKeys", boolean.class).invoke(value, false);
            JSONObject object = new JSONObject();
            for (String key : keys) {
                object.put(key, toJavaValue(scriptObject.get(key)));
            }
            return object;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("讀取指令碼返回的 JS 物件失敗", ex);
        }
    }

    private static boolean isUndefined(Object value) {
        return value.getClass().getName().endsWith(".Undefined");
    }

    /**
     * 建立 Nashorn 引擎，帶源的 ClassFilter 黑名單。按反射建立，不在編譯期繫結某一個 Nashorn
     *
     * @return 引擎；目前 JDK 兩種 Nashorn 都沒有時丟擲 AJ_SCRIPT_EXECUTE_ERROR
     */
    static ScriptEngine createJsEngine() {
        for (String pkg : NASHORN_PACKAGES) {
            // 1. 載入工廠和 ClassFilter 介面，載入不了換下一個包
            Class<?> factoryClass;
            Class<?> filterClass;
            try {
                factoryClass = Class.forName(pkg + ".NashornScriptEngineFactory");
                filterClass = Class.forName(pkg + ".ClassFilter");
            } catch (ClassNotFoundException | LinkageError ex) {
                // JDK 8 載入不了為 JDK 11 編譯的 org.openjdk.nashorn；JDK 15+ 沒有 jdk.nashorn
                continue;
            }
            // 2. 用動態代理實現 ClassFilter（介面在執行時才確定），再用工廠建立帶過濾器的引擎
            try {
                Object classFilter = Proxy.newProxyInstance(filterClass.getClassLoader(), new Class<?>[]{filterClass},
                        (proxy, method, args) -> {
                            switch (method.getName()) {
                                case "exposeToScripts":
                                    return isExposedToScripts(String.valueOf(args[0]));
                                case "equals":
                                    return proxy == args[0];
                                case "hashCode":
                                    return System.identityHashCode(proxy);
                                case "toString":
                                    return "AjJsClassFilter";
                                default:
                                    throw new UnsupportedOperationException(method.getName());
                            }
                        });
                Object factory = factoryClass.getDeclaredConstructor().newInstance();
                return (ScriptEngine) factoryClass.getMethod("getScriptEngine", filterClass).invoke(factory, classFilter);
            } catch (ReflectiveOperationException | LinkageError ex) {
                log.warn("[createJsEngine][{} 建立 Nashorn 引擎失敗]", pkg, ex);
            }
        }
        throw exception(AJ_SCRIPT_EXECUTE_ERROR, "目前 JDK 沒有可用的 Nashorn JavaScript 引擎");
    }

    /**
     * 同源 JsEngineUtil 的 ClassFilter：黑名單裡的類不暴露給指令碼
     */
    static boolean isExposedToScripts(String className) {
        return !JS_BLACK_LIST.contains(className);
    }

    // ========== Groovy ==========

    /**
     * Groovy 資料轉換，同源 GroovyTransformServiceImpl：指令碼定義實現 {@link AjGroovyHandler} 的類；不是處理器時原樣返回資料。
     * 資料行是 Fastjson2 的 JSONObject，transform 的返回值原樣返回
     *
     * @param script Groovy 指令碼，資料轉換型別 javaBean 的轉換指令碼
     * @param data   上一步的資料行
     * @return 轉換後的資料行
     */
    public List<JSONObject> transformGroovy(String script, List<JSONObject> data) {
        try {
            // 1. 編譯指令碼（有快取）；指令碼里沒有類時原樣返回
            Class<?> clazz = parseGroovyClass(script);
            if (clazz == null) {
                return data;
            }
            // 2. 每次新建例項，指令碼類裡的欄位不會在兩次取數之間共享；沒有實現處理器介面時原樣返回
            Object instance = clazz.getDeclaredConstructor().newInstance();
            if (!(instance instanceof AjGroovyHandler)) {
                log.warn("[transformGroovy][指令碼類 {} 沒有實現 AjGroovyHandler，原樣返回資料]", clazz.getName());
                return data;
            }
            // 3. 呼叫 transform
            return ((AjGroovyHandler) instance).transform(data);
        } catch (ServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            log.info("[transformGroovy][執行 Groovy 轉換異常]", ex);
            throw exception(AJ_SCRIPT_EXECUTE_ERROR, brief(ex));
        }
    }

    // ========== 前置處理 ==========

    /**
     * 前置處理：查詢前用 js、javaBean 指令碼改寫查詢引數。複用資料轉換的入口（JS 的 dataTransform(data)、
     * Groovy 的 {@link AjGroovyHandler#transform}），不新增指令碼寫法：data 只有一行，即查詢引數；
     * 返回的第一行作為改寫後的全部查詢引數，沒有返回行時引數不變
     *
     * 引數值只接受 null、字串、數字、布林，或由它們組成的陣列（用於 in 列表）；物件等複雜值報錯，
     * 不把複雜物件帶進 SQL 繫結、HTTP 文字替換
     *
     * @param groovy 是否 Groovy（javaBean）指令碼，否則為 JS
     * @param script 指令碼
     * @param params 查詢引數，不會被修改
     * @return 改寫後的查詢引數
     */
    public Map<String, Object> transformParams(boolean groovy, String script, Map<String, Object> params) {
        // 1. 引數作為唯一的一行交給指令碼
        JSONObject input = new JSONObject();
        input.putAll(params);
        List<JSONObject> data = new ArrayList<>();
        data.add(input);
        List<JSONObject> rows = groovy ? transformGroovy(script, data) : transformJs(script, data);
        if (rows == null || rows.isEmpty() || rows.get(0) == null) {
            return new LinkedHashMap<>(params);
        }
        // 2. 第一行即改寫後的引數，逐個轉成簡單值
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : rows.get(0).entrySet()) {
            Object value = toParamValue(entry.getValue());
            if (value == INVALID_PARAM_VALUE) {
                throw exception(AJ_SCRIPT_EXECUTE_ERROR, "前置處理返回的引數 " + entry.getKey() + " 只能是字串、數字、布林或它們的陣列");
            }
            result.put(entry.getKey(), value);
        }
        return result;
    }

    /**
     * 前置處理返回的引數值轉成簡單值：JS 的 undefined 為 null，JS 陣列（Nashorn 以 Map 返回）、Java 陣列（含 Groovy 的 int[]
     * 等基本型別陣列）、集合轉成 List；陣列只取一層，元素是陣列、物件的不支援
     *
     * @return 簡單值或簡單值的 List；不支援的值返回 {@link #INVALID_PARAM_VALUE}
     */
    static Object toParamValue(Object value) {
        // 1. 簡單值
        Object simpleValue = toSimpleValue(value);
        if (simpleValue != INVALID_PARAM_VALUE) {
            return simpleValue;
        }
        // 2. 陣列：元素只能是簡單值
        Iterable<?> items = null;
        if (value instanceof Iterable) {
            items = (Iterable<?>) value;
        } else if (ArrayUtil.isArray(value)) {
            items = Arrays.asList(ArrayUtil.wrap(value));
        } else if (value instanceof Map && isJsArray(value)) {
            items = ((Map<?, ?>) value).values();
        }
        if (items == null) {
            return INVALID_PARAM_VALUE;
        }
        List<Object> list = new ArrayList<>();
        for (Object item : items) {
            Object itemValue = toSimpleValue(item);
            if (itemValue == INVALID_PARAM_VALUE) {
                return INVALID_PARAM_VALUE;
            }
            list.add(itemValue);
        }
        return list;
    }

    /**
     * 簡單值：null（含 JS 的 undefined）、字串、數字、布林；其他返回 {@link #INVALID_PARAM_VALUE}
     */
    private static Object toSimpleValue(Object value) {
        if (value == null || isUndefined(value)) {
            return null;
        }
        if (value instanceof String || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        if (value instanceof CharSequence) {
            return value.toString();
        }
        return INVALID_PARAM_VALUE;
    }

    /**
     * 是否 Nashorn 的 JS 物件（ScriptObjectMirror，含 JS 陣列）；按類名判斷，不依賴具體的 Nashorn 包
     */
    private static boolean isScriptObject(Object value) {
        return value instanceof Map && value.getClass().getName().endsWith(".ScriptObjectMirror");
    }

    /**
     * 是否 Nashorn 的 JS 陣列（ScriptObjectMirror#isArray）；按反射呼叫，不依賴具體的 Nashorn 包
     */
    private static boolean isJsArray(Object value) {
        if (!isScriptObject(value)) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(value.getClass().getMethod("isArray").invoke(value));
        } catch (ReflectiveOperationException ex) {
            return false;
        }
    }

    /**
     * 編譯 Groovy 指令碼，按指令碼文字快取編譯結果
     *
     * @param script 指令碼，可為 null
     * @return 指令碼里的類；指令碼里沒有類時為 null
     */
    private Class<?> parseGroovyClass(String script) {
        // 1. 查快取
        String source = StrUtil.nullToEmpty(script);
        Class<?> clazz = groovyClassCache.get(source);
        if (clazz != null) {
            return clazz;
        }
        // 2. 編譯並放入快取：每段指令碼一個類載入器，快取淘汰後編譯出的類可以被回收
        GroovyClassLoader loader = new GroovyClassLoader(AjScriptExecutor.class.getClassLoader());
        clazz = loader.parseClass(source);
        if (clazz != null) {
            groovyClassCache.put(source, clazz);
        }
        return clazz;
    }

    /**
     * 錯誤資訊：取最內層異常的訊息，去掉換行並限長，不帶堆疊
     *
     * @param ex 異常
     * @return 錯誤資訊；最內層異常沒有訊息時為它的類名
     */
    static String brief(Throwable ex) {
        // 1. 找最內層異常：指令碼引擎會層層包裝，最外層的訊息往往只是「執行失敗」
        Throwable root = ex;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        // 2. 去掉換行並限長，適合放進錯誤提示
        String message = root.getMessage();
        if (StrUtil.isBlank(message)) {
            message = root.getClass().getSimpleName();
        }
        return StrUtil.maxLength(message.replaceAll("\\s+", " ").trim(), MAX_ERROR_LENGTH);
    }

}
