package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.mongodb;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.net.URLDecoder;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc.AjJdbcManager;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCredential;
import com.mongodb.MongoException;
import com.mongodb.MongoExecutionTimeoutException;
import com.mongodb.MongoSecurityException;
import com.mongodb.MongoTimeoutException;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.model.CountOptions;
import lombok.extern.slf4j.Slf4j;
import org.bson.BsonTimestamp;
import org.bson.BsonUndefined;
import org.bson.Document;
import org.bson.json.JsonParseException;
import org.bson.types.Binary;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_CONNECT_URL;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_DATABASE;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceExecutor.requireKey;

/**
 * AJ-Report MongoDB 資料來源的連線與查詢，參考 AJ-Report 上游 PR !63 的思路重新實現
 *
 * 1. 只讀：只執行 find（可帶 filter、projection、sort、limit）、countDocuments，以及測試連線的 ping；
 *    不支援 runCommand、聚合、指令碼和任何寫操作（上游 !63 直接執行 runCommand，可以寫庫）
 * 2. 查詢配置是 JSON 物件，見 {@link #parseQuery}；filter 等裡禁止 $where、$function、$accumulator 這類服務端指令碼
 * 3. 引數：字串值整體是 ${引數} 時按引數值的型別繫結（數字、文字、布林、null 及其陣列），不改變查詢結構；
 *    與其他文字混寫時按文字替換進這個字串。引數值不能是物件，避免傳入 {"$ne": null} 這類運算子
 * 4. 每次請求建立一個 MongoClient，用完關閉：不快取連線，不同租戶、資料來源之間不共用會話和憑據
 * 5. 結果每個文件一行，值轉換見 {@link #convertValue}
 * 6. MongoDB 驅動（mongodb-driver-sync）是可選依賴：沒有驅動時不建立本 Bean，選擇 MongoDB 資料來源時報 {@link #DRIVER_MISSING_MESSAGE}；
 *    其他類只經 {@link AjDataSourceExecutor} 呼叫本類，方法簽名裡不出現驅動的型別，沒有驅動時也能正常載入
 *
 * @author 芋道原始碼
 */
@Slf4j
@Component
@ConditionalOnClass(name = "com.mongodb.client.MongoClient") // 目的：按需啟用 MongoDB 資料來源，沒有驅動時其他功能正常啟動
public class AjMongoExecutor implements AjDataSourceExecutor {

    /**
     * 沒有安裝 MongoDB 驅動時的提示
     */
    public static final String DRIVER_MISSING_MESSAGE = "未安裝 MongoDB 驅動 mongodb-driver-sync，請聯絡管理員把驅動加入類路徑";

    /**
     * 建立連線、選擇伺服器的超時時間，單位：毫秒
     */
    static final int CONNECT_TIMEOUT_MS = 10_000;

    /**
     * 查詢配置的鍵：集合
     */
    static final String QUERY_KEY_COLLECTION = "collection";
    /**
     * 查詢配置的鍵：過濾條件
     */
    static final String QUERY_KEY_FILTER = "filter";
    /**
     * 查詢配置的鍵：返回欄位
     */
    static final String QUERY_KEY_PROJECTION = "projection";
    /**
     * 查詢配置的鍵：排序
     */
    static final String QUERY_KEY_SORT = "sort";
    /**
     * 查詢配置的鍵：最多返回的條數
     */
    static final String QUERY_KEY_LIMIT = "limit";
    /**
     * 查詢配置允許的鍵：出現其他鍵（如 pipeline、command）直接報錯，不靜默忽略
     */
    private static final Set<String> QUERY_KEYS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            QUERY_KEY_COLLECTION, QUERY_KEY_FILTER, QUERY_KEY_PROJECTION, QUERY_KEY_SORT, QUERY_KEY_LIMIT)));
    /**
     * 禁止的運算子：在服務端執行 JavaScript
     */
    private static final Set<String> FORBIDDEN_OPERATORS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "$where", "$function", "$accumulator")));

    /**
     * 整體是一個引數佔位符的字串：${引數名}
     */
    private static final Pattern WHOLE_PLACEHOLDER = Pattern.compile("^\\$\\{([^}]+)}$");
    /**
     * 引數佔位符：${引數名}
     */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]+)}");
    /**
     * 連線地址裡的 authSource 引數
     */
    private static final Pattern AUTH_SOURCE = Pattern.compile("[?&]authSource=([^&]*)", Pattern.CASE_INSENSITIVE);
    /**
     * 認證庫的預設值，同 MongoDB 驅動
     */
    private static final String DEFAULT_AUTH_SOURCE = "admin";

    /**
     * 報表配置
     */
    private final AjReportProperties properties;

    public AjMongoExecutor(AjReportProperties properties) {
        this.properties = properties;
    }

    @Override
    public AjDataSourceTypeEnum.Family getFamily() {
        return AjDataSourceTypeEnum.Family.MONGODB;
    }

    /**
     * 驗證連線配置：連線地址、資料庫必填，連線地址的規則見 {@link #parseConnectUrl}（不能帶使用者名稱、口令）
     */
    @Override
    public void validateConfig(AjDataSourceTypeEnum type, JSONObject config) {
        requireKey(config, CONFIG_KEY_CONNECT_URL);
        requireKey(config, CONFIG_KEY_DATABASE);
        parseConnectUrl(config.getString(CONFIG_KEY_CONNECT_URL));
    }

    @Override
    public void testConnection(AjDataSourceTypeEnum type, JSONObject config) {
        testConnection(AjMongoConnectionConfig.of(config));
    }

    /**
     * 測試連線：連上後對配置的資料庫執行 ping
     *
     * @param config 連線配置
     */
    public void testConnection(AjMongoConnectionConfig config) {
        try (MongoClient client = MongoClients.create(buildSettings(config))) {
            client.getDatabase(config.getDatabase()).runCommand(new Document("ping", 1));
        } catch (MongoException | IllegalArgumentException ex) {
            log.warn("[testConnection][MongoDB({}) 測試連線失敗：{}]", config, AjJdbcManager.brief(ex));
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, AjJdbcManager.brief(ex));
        }
    }

    /**
     * 執行資料集的查詢：連線配置原樣轉換，不驗證；分頁引數按 {@link AjDataSourceQuery#buildPageParam} 解析
     */
    @Override
    public PageResult<JSONObject> query(Long dataSourceId, AjDataSourceTypeEnum type, JSONObject config, AjDataSourceQuery query) {
        AjMongoConnectionConfig connectionConfig = AjMongoConnectionConfig.of(config);
        return query(connectionConfig, query.getQuery(), query.getParams(), query.buildPageParam(properties.getSql().getMaxRows()));
    }

    /**
     * 執行查詢
     *
     * @param config 連線配置
     * @param query  查詢配置 JSON，見 {@link #parseQuery}
     * @param params 查詢引數
     * @param page   分頁；為 null 時不分頁，按 yudao.report.ajreport.sql.max-rows 限制行數
     * @return 資料：分頁時 total 為總數（countDocuments，受 limit 限制）
     */
    public PageResult<JSONObject> query(AjMongoConnectionConfig config, String query, Map<String, Object> params, PageParam page) {
        // 1. 解析查詢配置、繫結引數
        Document document = parseQuery(query);
        String collectionName = document.getString(QUERY_KEY_COLLECTION);
        Document filter = (Document) bindParams(getDocument(document, QUERY_KEY_FILTER), params);
        Document projection = (Document) bindParams(getDocument(document, QUERY_KEY_PROJECTION), params);
        Document sort = (Document) bindParams(getDocument(document, QUERY_KEY_SORT), params);
        Integer limit = getLimit(document);
        // 分頁時沒有排序則按 _id 升序，翻頁結果穩定
        if (page != null && sort == null) {
            sort = new Document("_id", 1);
        }

        // 2. 查詢：每次請求一個 MongoClient，用完關閉
        int maxRows = properties.getSql().getMaxRows();
        int timeoutSeconds = properties.getSql().getQueryTimeoutSeconds();
        try (MongoClient client = MongoClients.create(buildSettings(config))) {
            MongoCollection<Document> collection = client.getDatabase(config.getDatabase()).getCollection(collectionName);
            FindIterable<Document> find = collection.find(filter != null ? filter : new Document());
            if (projection != null) {
                find.projection(projection);
            }
            if (sort != null) {
                find.sort(sort);
            }
            if (timeoutSeconds > 0) {
                find.maxTime(timeoutSeconds, TimeUnit.SECONDS);
            }
            PageResult<JSONObject> result = PageResult.empty();
            if (page != null) {
                // 2.1 分頁：先查總數，再 skip + limit；配置了 limit 時總數、取數都不超過 limit
                CountOptions countOptions = new CountOptions();
                if (limit != null) {
                    countOptions.limit(limit);
                }
                if (timeoutSeconds > 0) {
                    countOptions.maxTime(timeoutSeconds, TimeUnit.SECONDS);
                }
                result.setTotal(collection.countDocuments(filter != null ? filter : new Document(), countOptions));
                long skip = (page.getPageNo() - 1L) * page.getPageSize();
                long size = limit != null ? Math.min(page.getPageSize(), limit - skip) : page.getPageSize();
                if (skip > Integer.MAX_VALUE || size <= 0) {
                    result.setList(new ArrayList<>());
                    return result;
                }
                find.skip((int) skip).limit((int) size);
            } else if (maxRows > 0) {
                // 2.2 不分頁：多取一行，用來判斷是否超過行數上限
                find.limit(limit != null ? Math.min(limit, maxRows + 1) : maxRows + 1);
            } else if (limit != null) {
                find.limit(limit);
            }
            result.setList(readRows(find, page == null ? maxRows : 0));
            return result;
        } catch (MongoExecutionTimeoutException ex) {
            throw exception(AJ_DATA_SOURCE_QUERY_TIMEOUT, timeoutSeconds);
        } catch (MongoTimeoutException | MongoSecurityException ex) {
            log.warn("[query][MongoDB({}) 連線失敗：{}]", config, AjJdbcManager.brief(ex));
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, AjJdbcManager.brief(ex));
        } catch (MongoException | IllegalArgumentException ex) {
            log.warn("[query][MongoDB({}) 查詢失敗：{}]", config, AjJdbcManager.brief(ex));
            throw exception(AJ_DATA_SOURCE_EXECUTE_FAILED, AjJdbcManager.brief(ex));
        }
    }

    private static List<JSONObject> readRows(FindIterable<Document> find, int maxRows) {
        List<JSONObject> rows = new ArrayList<>();
        try (MongoCursor<Document> cursor = find.iterator()) {
            while (cursor.hasNext()) {
                if (maxRows > 0 && rows.size() >= maxRows) {
                    throw exception(AJ_DATA_SOURCE_ROWS_EXCEED, maxRows);
                }
                rows.add((JSONObject) convertValue(cursor.next()));
            }
        }
        return rows;
    }

    // ========== 連線 ==========

    /**
     * 構建客戶端配置：連線地址、超時，帳號口令單獨設定
     */
    static MongoClientSettings buildSettings(AjMongoConnectionConfig config) {
        ConnectionString connectionString = parseConnectUrl(config.getConnectUrl());
        if (StrUtil.isBlank(config.getDatabase())) {
            throw exception(AJ_PARAM_REQUIRED, "database");
        }
        MongoClientSettings.Builder builder = MongoClientSettings.builder()
                .applyConnectionString(connectionString)
                .applyToClusterSettings(cluster -> cluster.serverSelectionTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS))
                .applyToSocketSettings(socket -> socket.connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS));
        if (StrUtil.isNotEmpty(config.getUsername())) {
            builder.credential(MongoCredential.createCredential(config.getUsername(),
                    getAuthSource(config.getConnectUrl(), connectionString),
                    StrUtil.nullToEmpty(config.getPassword()).toCharArray()));
        }
        return builder.build();
    }

    /**
     * 驗證並解析連線地址：mongodb:// 或 mongodb+srv:// 開頭，不能帶使用者名稱、口令。
     * 解析失敗時不返回驅動的原始訊息，避免把連線地址的內容帶進錯誤資訊
     *
     * @param connectUrl 連線地址
     * @return 連線地址
     */
    static ConnectionString parseConnectUrl(String connectUrl) {
        String url = StrUtil.trim(connectUrl);
        if (StrUtil.isBlank(url)) {
            throw exception(AJ_PARAM_REQUIRED, "connectUrl");
        }
        if (!StrUtil.startWithAny(url, "mongodb://", "mongodb+srv://")) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "連線地址須以 mongodb:// 或 mongodb+srv:// 開頭");
        }
        // 主機部分（scheme 之後、第一個 / 或 ? 之前）有 @ 即帶了使用者資訊
        String hosts = StrUtil.subBefore(StrUtil.subBefore(StrUtil.subAfter(url, "://", false), "/", false), "?", false);
        if (hosts.contains("@")) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "連線地址不能帶使用者名稱、密碼，請填寫在使用者名稱、密碼中");
        }
        ConnectionString connectionString;
        try {
            connectionString = new ConnectionString(url);
        } catch (IllegalArgumentException ex) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "連線地址不是合法的 MongoDB 連線串");
        }
        if (connectionString.getUsername() != null || connectionString.getPassword() != null) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "連線地址不能帶使用者名稱、密碼，請填寫在使用者名稱、密碼中");
        }
        return connectionString;
    }

    /**
     * 認證庫：連線地址的 authSource，其次是連線地址裡的庫名，都沒有時為 admin（同驅動）
     */
    private static String getAuthSource(String connectUrl, ConnectionString connectionString) {
        Matcher matcher = AUTH_SOURCE.matcher(connectUrl);
        if (matcher.find() && StrUtil.isNotBlank(matcher.group(1))) {
            return URLDecoder.decode(matcher.group(1), StandardCharsets.UTF_8);
        }
        return StrUtil.blankToDefault(connectionString.getDatabase(), DEFAULT_AUTH_SOURCE);
    }

    // ========== 查詢配置 ==========

    /**
     * 解析查詢配置：JSON 物件（MongoDB Extended JSON，可寫 {"$date": ...}、{"$oid": ...}），例如
     * {"collection": "orders", "filter": {"status": "${status}"}, "projection": {"_id": 0}, "sort": {"createTime": -1}, "limit": 100}
     *
     * 1. collection 必填，不能是 system. 開頭的系統集合
     * 2. filter、projection、sort 可選，須是物件；limit 可選，須是正整數
     * 3. 只允許以上鍵；任意層級裡出現 $where、$function、$accumulator 報錯
     *
     * @param query 查詢配置
     * @return 查詢配置，引數尚未繫結
     */
    static Document parseQuery(String query) {
        // 1. 解析 JSON 物件
        if (StrUtil.isBlank(query)) {
            throw exception(AJ_DATA_SET_QUERY_INVALID, "查詢配置不能為空");
        }
        Document document;
        try {
            document = Document.parse(query);
        } catch (JsonParseException | IllegalArgumentException ex) {
            throw exception(AJ_DATA_SET_QUERY_INVALID, "不是合法的 JSON 物件，引數佔位符需寫在引號裡，如 \"${status}\"");
        }
        // 2. 只允許約定的鍵
        for (String key : document.keySet()) {
            if (!QUERY_KEYS.contains(key)) {
                throw exception(AJ_DATA_SET_QUERY_INVALID, "不支援 " + key + "，只支援 " + String.join("、", QUERY_KEYS));
            }
        }
        // 3. 集合、各部分的型別
        Object collection = document.get(QUERY_KEY_COLLECTION);
        if (!(collection instanceof String) || StrUtil.isBlank((String) collection)) {
            throw exception(AJ_DATA_SET_QUERY_INVALID, "collection 必須是非空的集合名");
        }
        if (((String) collection).startsWith("system.")) {
            throw exception(AJ_DATA_SET_QUERY_INVALID, "不能查詢 system. 開頭的系統集合");
        }
        for (String key : Arrays.asList(QUERY_KEY_FILTER, QUERY_KEY_PROJECTION, QUERY_KEY_SORT)) {
            Object value = document.get(key);
            if (value != null && !(value instanceof Document)) {
                throw exception(AJ_DATA_SET_QUERY_INVALID, key + " 必須是 JSON 物件");
            }
            validateOperators(value);
        }
        getLimit(document);
        return document;
    }

    /**
     * 驗證各層級的鍵：不能有執行 JavaScript 的運算子
     */
    private static void validateOperators(Object value) {
        if (value instanceof Document) {
            for (Map.Entry<String, Object> entry : ((Document) value).entrySet()) {
                if (FORBIDDEN_OPERATORS.contains(entry.getKey())) {
                    throw exception(AJ_DATA_SET_QUERY_INVALID, "不支援 " + entry.getKey());
                }
                validateOperators(entry.getValue());
            }
        } else if (value instanceof List) {
            ((List<?>) value).forEach(AjMongoExecutor::validateOperators);
        }
    }

    private static Document getDocument(Document document, String key) {
        return (Document) document.get(key);
    }

    private static Integer getLimit(Document document) {
        Object limit = document.get(QUERY_KEY_LIMIT);
        if (limit == null) {
            return null;
        }
        if (!(limit instanceof Integer) || (Integer) limit <= 0) {
            throw exception(AJ_DATA_SET_QUERY_INVALID, "limit 必須是正整數");
        }
        return (Integer) limit;
    }

    /**
     * 繫結引數：只替換字串值，不替換鍵
     *
     * 1. 字串整體是 ${引數}：替換為引數值本身，引數不存在時為 null；引數值只能是數字、文字、布林或它們的陣列
     * 2. 字串裡混有 ${引數}：按文字替換（引數值轉字串，不存在時為 "null"，同 HTTP 資料集），結果仍是一個字串
     *
     * @param value  待繫結的值：Document、List 或單個值
     * @param params 查詢引數
     * @return 繫結後的值，原值不變
     */
    static Object bindParams(Object value, Map<String, Object> params) {
        if (value instanceof Document) {
            Document result = new Document();
            ((Document) value).forEach((key, item) -> result.put(key, bindParams(item, params)));
            return result;
        }
        if (value instanceof List) {
            List<Object> result = new ArrayList<>();
            ((List<?>) value).forEach(item -> result.add(bindParams(item, params)));
            return result;
        }
        if (!(value instanceof String) || !((String) value).contains("${")) {
            return value;
        }
        // 整體是一個引數：按引數值的型別繫結
        String text = (String) value;
        Matcher whole = WHOLE_PLACEHOLDER.matcher(text);
        if (whole.matches()) {
            return toBsonValue(whole.group(1), params != null ? params.get(whole.group(1)) : null);
        }
        // 與其他文字混寫：按文字替換，引數值裡的 ${ 不再解析
        Matcher matcher = PLACEHOLDER.matcher(text);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            Object param = toBsonValue(matcher.group(1), params != null ? params.get(matcher.group(1)) : null);
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(String.valueOf(param)));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    /**
     * 引數值轉 BSON 值：數字、文字、布林、null 原樣；集合轉陣列，元素同樣只能是這幾種
     */
    private static Object toBsonValue(String name, Object value) {
        if (value == null || value instanceof String || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        if (value instanceof Collection) {
            List<Object> list = new ArrayList<>();
            for (Object item : (Collection<?>) value) {
                if (item != null && !(item instanceof String) && !(item instanceof Number) && !(item instanceof Boolean)) {
                    throw exception(AJ_DATA_SET_QUERY_INVALID, "引數 " + name + " 的陣列元素只能是數字、文字或布林");
                }
                list.add(item);
            }
            return list;
        }
        throw exception(AJ_DATA_SET_QUERY_INVALID, "引數 " + name + " 只能是數字、文字、布林或它們的陣列");
    }

    // ========== 結果 ==========

    /**
     * BSON 值轉 JSON 行的值
     *
     * 1. 文件 → JSON 物件，陣列 → JSON 陣列，逐層轉換，欄位順序同文件
     * 2. ObjectId → 24 位十六進位制字串；日期 → yyyy-MM-dd HH:mm:ss（GMT+8，同關係型資料來源）；Timestamp 按其秒數同日期
     * 3. Decimal128 → BigDecimal（NaN、Infinity 為字串）；二進位制 → Base64 字串；undefined → null
     * 4. 字串、數字、布林原樣；其餘型別（如正則、JavaScript 程式碼、MinKey）轉字串
     */
    static Object convertValue(Object value) {
        if (value == null || value instanceof BsonUndefined) {
            return null;
        }
        if (value instanceof Document) {
            JSONObject object = new JSONObject();
            ((Document) value).forEach((key, item) -> object.put(key, convertValue(item)));
            return object;
        }
        if (value instanceof List) {
            JSONArray array = new JSONArray();
            ((List<?>) value).forEach(item -> array.add(convertValue(item)));
            return array;
        }
        if (value instanceof Decimal128) { // Decimal128 也是 Number，先於數字判斷
            Decimal128 decimal = (Decimal128) value;
            return decimal.isNaN() || decimal.isInfinite() ? decimal.toString() : decimal.bigDecimalValue();
        }
        if (value instanceof String || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        if (value instanceof ObjectId) {
            return ((ObjectId) value).toHexString();
        }
        if (value instanceof Date) {
            return AjJdbcManager.dealResult(value);
        }
        if (value instanceof BsonTimestamp) {
            return AjJdbcManager.dealResult(new Date(((BsonTimestamp) value).getTime() * 1000L));
        }
        if (value instanceof Binary) {
            return Base64.encode(((Binary) value).getData());
        }
        return value.toString();
    }

}
