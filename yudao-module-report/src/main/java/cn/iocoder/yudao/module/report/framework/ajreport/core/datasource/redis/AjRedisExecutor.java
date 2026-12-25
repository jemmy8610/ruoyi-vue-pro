package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.redis;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc.AjJdbcManager;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONReader;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.nio.NioIoHandler;
import io.netty.resolver.DefaultAddressResolverGroup;
import io.netty.util.HashedWheelTimer;
import io.netty.util.concurrent.DefaultThreadFactory;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.redisson.client.RedisClient;
import org.redisson.client.RedisClientConfig;
import org.redisson.client.RedisConnection;
import org.redisson.client.RedisException;
import org.redisson.client.RedisTimeoutException;
import org.redisson.client.codec.StringCodec;
import org.redisson.client.protocol.RedisCommand;
import org.redisson.client.protocol.RedisCommands;
import org.redisson.client.protocol.ScoredEntry;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;

/**
 * AJ-Report Redis 資料來源的連線與查詢，參考 AJ-Report 上游 PR !107、!125 的思路重新實現
 * （上游用 Jedis，這裡複用宿主 yudao-spring-boot-starter-redis 已帶的 Redisson，只用它的低層 {@link RedisClient}）
 *
 * 1. 只讀：按查詢配置的 dataType 執行固定的讀命令，不接受命令名，不能執行任意命令；不支援叢集、哨兵和 WebSocket 推送
 * 2. 每次請求按該資料來源的配置建立一個 RedisClient、一個連線，用完關閉：不用宿主的 RedissonClient 和快取連線，
 *    不建連線池，不同租戶、資料來源之間不共用會話和憑據；只共用 2 個 Netty 執行緒、定時器等（不含任何連線資訊），應用關閉時釋放
 * 3. 查詢配置見 {@link #parseQuery}，返回行格式見 {@link #query}
 * 4. 用到的命令（便於給只讀帳號配置 ACL）：建立連線時，配置了口令發 AUTH（無需授權），庫編號不為 0 時發 SELECT；
 *    測試連線發 PING；查詢按型別發 GET，LLEN、LRANGE，HGET 或 HLEN、HGETALL，SCARD、SMEMBERS，ZCARD、ZRANGE 或 ZREVRANGE。
 *    不發 HELLO、CLIENT、INFO 等其他命令，例如：ACL SETUSER reader on >口令 ~report:* -@all +ping +select +get +llen +lrange
 *    +hget +hlen +hgetall +scard +smembers +zcard +zrange +zrevrange
 *
 * @author 芋道原始碼
 */
@Slf4j
@Component
public class AjRedisExecutor implements AjDataSourceExecutor {

    /**
     * 建立連線、執行命令的預設超時時間，單位：毫秒；配置了 query-timeout-seconds 時命令超時取配置
     */
    static final int TIMEOUT_MS = 10_000;

    /**
     * 查詢配置的鍵：資料型別
     */
    static final String QUERY_KEY_DATA_TYPE = "dataType";
    /**
     * 查詢配置的鍵：key
     */
    static final String QUERY_KEY_KEY = "key";
    /**
     * 查詢配置的鍵：雜湊的欄位，可選
     */
    static final String QUERY_KEY_FIELD = "field";
    /**
     * 查詢配置的鍵：有序集合是否按分數從高到低，可選
     */
    static final String QUERY_KEY_REVERSE = "reverse";
    private static final Set<String> QUERY_KEYS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            QUERY_KEY_DATA_TYPE, QUERY_KEY_KEY, QUERY_KEY_FIELD, QUERY_KEY_REVERSE)));

    /**
     * 資料型別：string
     */
    static final String DATA_TYPE_STRING = "string";
    /**
     * 資料型別：list
     */
    static final String DATA_TYPE_LIST = "list";
    /**
     * 資料型別：hash
     */
    static final String DATA_TYPE_HASH = "hash";
    /**
     * 資料型別：set
     */
    static final String DATA_TYPE_SET = "set";
    /**
     * 資料型別：zset
     */
    static final String DATA_TYPE_ZSET = "zset";
    private static final Set<String> DATA_TYPES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            DATA_TYPE_STRING, DATA_TYPE_LIST, DATA_TYPE_HASH, DATA_TYPE_SET, DATA_TYPE_ZSET)));

    /**
     * 返回行的欄位：值（不是 JSON 物件時）
     */
    static final String ROW_VALUE = "value";
    /**
     * 返回行的欄位：雜湊的欄位名
     */
    static final String ROW_FIELD = "field";
    /**
     * 返回行的欄位：有序集合的分數
     */
    static final String ROW_SCORE = "score";

    /**
     * 引數佔位符：${引數名}
     */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]+)}");

    /**
     * 報表配置
     */
    private final AjReportProperties properties;

    // 共用的 Netty 執行緒、回撥執行緒、超時定時器：每次請求的 RedisClient 關閉時不會釋放它們（不傳時 Redisson 每個客戶端各建一套）
    private final EventLoopGroup eventLoopGroup = new MultiThreadIoEventLoopGroup(2,
            new DefaultThreadFactory("aj-redis-io", true), NioIoHandler.newFactory());
    /**
     * 共用的回撥執行緒池
     */
    private final ExecutorService executor = Executors.newFixedThreadPool(2, new DefaultThreadFactory("aj-redis-executor", true));
    /**
     * 共用的超時定時器
     */
    private final HashedWheelTimer timer = new HashedWheelTimer(new DefaultThreadFactory("aj-redis-timer", true));

    public AjRedisExecutor(AjReportProperties properties) {
        this.properties = properties;
    }

    @PreDestroy
    public void destroy() {
        eventLoopGroup.shutdownGracefully(0, 2, TimeUnit.SECONDS);
        executor.shutdown();
        timer.stop();
    }

    @Override
    public AjDataSourceTypeEnum.Family getFamily() {
        return AjDataSourceTypeEnum.Family.REDIS;
    }

    /**
     * 驗證連線配置：規則見 {@link AjRedisConnectionConfig#of}
     */
    @Override
    public void validateConfig(AjDataSourceTypeEnum type, JSONObject config) {
        AjRedisConnectionConfig.of(config);
    }

    @Override
    public void testConnection(AjDataSourceTypeEnum type, JSONObject config) {
        testConnection(AjRedisConnectionConfig.of(config));
    }

    /**
     * 測試連線：連線（含認證、選庫）後執行 PING
     *
     * @param config 連線配置
     */
    public void testConnection(AjRedisConnectionConfig config) {
        execute(config, connection -> sync(connection, RedisCommands.PING));
    }

    /**
     * 執行資料集的查詢：連線配置按 {@link AjRedisConnectionConfig#of} 轉換並驗證；分頁引數按 {@link AjDataSourceQuery#buildPageParam} 解析
     */
    @Override
    public PageResult<JSONObject> query(Long dataSourceId, AjDataSourceTypeEnum type, JSONObject config, AjDataSourceQuery query) {
        AjRedisConnectionConfig connectionConfig = AjRedisConnectionConfig.of(config);
        return query(connectionConfig, query.getQuery(), query.getParams(), query.buildPageParam(properties.getSql().getMaxRows()));
    }

    /**
     * 執行查詢，返回行格式：
     *
     * 1. 每個值（字串的值、列表元素、雜湊的欄位值、集合成員、有序集合成員）一行：值是 JSON 物件時取它的欄位（同上遊），
     *    否則為 {"value": 值}。字串的值是 JSON 陣列時每個元素一行（同上遊），元素不是物件時為 {"value": 元素}
     * 2. 雜湊的行加 field（欄位名），有序集合的行加 score（分數）；JSON 物件裡有同名欄位時以 JSON 物件為準
     * 3. 順序：列表按下標，有序集合按分數（reverse 為 true 時從高到低），雜湊按欄位名、集合按成員的字典序
     * 4. key 不存在、雜湊沒有該欄位時沒有資料行（空列表，total 為 0），不返回 null 行；型別與 dataType 不符時報執行失敗
     * 5. 分頁：列表、有序集合按下標取（LRANGE、ZRANGE），total 為長度；雜湊、集合、字串在記憶體裡排序後擷取，total 為行數。
     *    不分頁時按 yudao.report.ajreport.sql.max-rows 限制行數；雜湊、集合分頁時元素數同樣不能超過 max-rows
     *
     * @param config 連線配置
     * @param query  查詢配置 JSON，見 {@link #parseQuery}
     * @param params 查詢引數
     * @param page   分頁；為 null 時不分頁
     * @return 資料
     */
    public PageResult<JSONObject> query(AjRedisConnectionConfig config, String query, Map<String, Object> params, PageParam page) {
        // 1. 解析查詢配置，繫結引數
        JSONObject queryObject = parseQuery(query);
        String dataType = queryObject.getString(QUERY_KEY_DATA_TYPE);
        String key = bindParams(queryObject.getString(QUERY_KEY_KEY), params);
        String field = queryObject.containsKey(QUERY_KEY_FIELD) ? bindParams(queryObject.getString(QUERY_KEY_FIELD), params) : null;
        boolean reverse = Boolean.TRUE.equals(queryObject.getBoolean(QUERY_KEY_REVERSE));

        // 2. 按資料型別執行固定的讀命令
        int maxRows = properties.getSql().getMaxRows();
        return execute(config, connection -> {
            switch (dataType) {
                case DATA_TYPE_STRING:
                    return slice(parseStringValue(sync(connection, RedisCommands.GET, key)), page, maxRows);
                case DATA_TYPE_LIST:
                    return queryList(connection, key, page, maxRows);
                case DATA_TYPE_HASH:
                    return queryHash(connection, key, field, page, maxRows);
                case DATA_TYPE_SET:
                    return querySet(connection, key, page, maxRows);
                default:
                    return queryZset(connection, key, reverse, page, maxRows);
            }
        });
    }

    private static PageResult<JSONObject> queryList(RedisConnection connection, String key, PageParam page, int maxRows) {
        Integer size = sync(connection, RedisCommands.LLEN_INT, key);
        long[] range = buildRange(size, page, maxRows);
        PageResult<JSONObject> result = new PageResult<>(new ArrayList<>(), range[0]);
        if (range[1] <= range[2]) {
            List<Object> values = sync(connection, RedisCommands.LRANGE, key, range[1], range[2]);
            values.forEach(value -> result.getList().add(buildRow(null, null, (String) value)));
        }
        return result;
    }

    private static PageResult<JSONObject> queryZset(RedisConnection connection, String key, boolean reverse,
                                                    PageParam page, int maxRows) {
        Long size = sync(connection, RedisCommands.ZCARD, key);
        long[] range = buildRange(size, page, maxRows);
        PageResult<JSONObject> result = new PageResult<>(new ArrayList<>(), range[0]);
        if (range[1] <= range[2]) {
            List<ScoredEntry<Object>> values = sync(connection, reverse ? RedisCommands.ZREVRANGE_ENTRY : RedisCommands.ZRANGE_ENTRY,
                    key, range[1], range[2], "WITHSCORES");
            values.forEach(value -> result.getList().add(buildRow(null, value.getScore(), (String) value.getValue())));
        }
        return result;
    }

    private static PageResult<JSONObject> queryHash(RedisConnection connection, String key, String field,
                                                    PageParam page, int maxRows) {
        // 指定欄位：HGET
        List<JSONObject> rows = new ArrayList<>();
        if (field != null) {
            String value = sync(connection, RedisCommands.HGET, key, field);
            if (value != null) {
                rows.add(buildRow(field, null, value));
            }
            return slice(rows, page, maxRows);
        }
        // 全部欄位：HGETALL，按欄位名排序
        Long size = sync(connection, RedisCommands.HLEN_LONG, key);
        validateSize(size, maxRows);
        Map<Object, Object> values = sync(connection, RedisCommands.HGETALL, key);
        Map<String, String> sorted = new TreeMap<>();
        values.forEach((name, value) -> sorted.put((String) name, (String) value));
        sorted.forEach((name, value) -> rows.add(buildRow(name, null, value)));
        return slice(rows, page, maxRows);
    }

    private static PageResult<JSONObject> querySet(RedisConnection connection, String key, PageParam page, int maxRows) {
        Long size = sync(connection, RedisCommands.SCARD, key);
        validateSize(size, maxRows);
        Set<Object> values = sync(connection, RedisCommands.SMEMBERS, key);
        Set<String> sorted = new TreeSet<>();
        values.forEach(value -> sorted.add((String) value));
        List<JSONObject> rows = new ArrayList<>();
        sorted.forEach(value -> rows.add(buildRow(null, null, value)));
        return slice(rows, page, maxRows);
    }

    /**
     * 列表、有序集合的取數範圍
     *
     * @param size 長度
     * @return [總數, 起始下標, 結束下標]；結束下標小於起始下標時不取
     */
    private static long[] buildRange(long size, PageParam page, int maxRows) {
        if (page == null) {
            validateSize(size, maxRows);
            return new long[]{size, 0, size - 1};
        }
        long start = (page.getPageNo() - 1L) * page.getPageSize();
        return new long[]{size, start, Math.min(start + page.getPageSize(), size) - 1};
    }

    private static void validateSize(long size, int maxRows) {
        if (maxRows > 0 && size > maxRows) {
            throw exception(AJ_DATA_SOURCE_ROWS_EXCEED, maxRows);
        }
    }

    /**
     * 在記憶體裡分頁：total 為全部行數；不分頁時驗證行數上限
     */
    private static PageResult<JSONObject> slice(List<JSONObject> rows, PageParam page, int maxRows) {
        if (page == null) {
            validateSize(rows.size(), maxRows);
            return new PageResult<>(rows, (long) rows.size());
        }
        long start = (page.getPageNo() - 1L) * page.getPageSize();
        if (start >= rows.size()) {
            return new PageResult<>(new ArrayList<>(), (long) rows.size());
        }
        int end = (int) Math.min(start + page.getPageSize(), rows.size());
        return new PageResult<>(new ArrayList<>(rows.subList((int) start, end)), (long) rows.size());
    }

    /**
     * 字串的值：JSON 陣列每個元素一行，其餘同 {@link #buildRow}；key 不存在時沒有資料行
     */
    static List<JSONObject> parseStringValue(String value) {
        List<JSONObject> rows = new ArrayList<>();
        if (value == null) {
            return rows;
        }
        String text = value.trim();
        if (text.startsWith("[") && text.endsWith("]")) {
            JSONArray array = parseJsonArray(text);
            if (array != null) {
                for (Object item : array) {
                    if (item instanceof JSONObject) {
                        rows.add((JSONObject) item);
                    } else {
                        JSONObject row = new JSONObject();
                        row.put(ROW_VALUE, item);
                        rows.add(row);
                    }
                }
                return rows;
            }
        }
        rows.add(buildRow(null, null, value));
        return rows;
    }

    /**
     * 一個值的資料行：先寫 field、score（有時），再寫值——JSON 物件取它的欄位（同名欄位以 JSON 物件為準），否則寫入 value
     */
    static JSONObject buildRow(String field, Double score, String value) {
        JSONObject row = new JSONObject();
        if (field != null) {
            row.put(ROW_FIELD, field);
        }
        if (score != null) {
            row.put(ROW_SCORE, score);
        }
        JSONObject object = parseJsonObject(value);
        if (object != null) {
            row.putAll(object);
        } else {
            row.put(ROW_VALUE, value);
        }
        return row;
    }

    private static JSONObject parseJsonObject(String value) {
        String text = StrUtil.trim(value);
        if (text == null || !text.startsWith("{") || !text.endsWith("}")) {
            return null;
        }
        try {
            // 同 fastjson 1.x API 的寬鬆解析：鍵可以不帶引號，見 parseQuery
            return JSON.parseObject(text, JSONReader.Feature.AllowUnQuotedFieldNames);
        } catch (RuntimeException ex) { // 不是合法的 JSON，按普通文字
            return null;
        }
    }

    private static JSONArray parseJsonArray(String text) {
        try {
            return JSON.parseArray(text, JSONReader.Feature.AllowUnQuotedFieldNames);
        } catch (RuntimeException ex) { // 不是合法的 JSON，按普通文字
            return null;
        }
    }

    // ========== 查詢配置 ==========

    /**
     * 解析查詢配置：JSON 物件，例如 {"dataType": "hash", "key": "report:sales:${month}", "field": "total"}
     *
     * 1. dataType 必填：string、list、hash、set、zset
     * 2. key 必填，可以含 ${引數}；field 只用於 hash，可選，可以含 ${引數}；reverse 只用於 zset，可選的布林
     * 3. 只允許以上鍵，出現其他鍵（如 command）直接報錯
     *
     * @param query 查詢配置
     * @return 查詢配置，引數尚未繫結
     */
    static JSONObject parseQuery(String query) {
        // 1. 解析 JSON 物件
        if (StrUtil.isBlank(query)) {
            throw exception(AJ_DATA_SET_QUERY_INVALID, "查詢配置不能為空");
        }
        JSONObject object;
        try {
            // 同遷移前 fastjson 1.x API 的寬鬆解析：鍵可以不帶引號、可以用單引號，如 {dataType:'string',key:'sku'}；
            // Fastjson2 預設不允許不帶引號的鍵，這裡顯式開啟，只作用於本次解析
            object = JSON.parseObject(query, JSONReader.Feature.AllowUnQuotedFieldNames);
        } catch (RuntimeException ex) {
            object = null;
        }
        if (object == null) {
            throw exception(AJ_DATA_SET_QUERY_INVALID, "不是合法的 JSON 物件");
        }
        // 2. 只允許約定的鍵
        for (String key : object.keySet()) {
            if (!QUERY_KEYS.contains(key)) {
                throw exception(AJ_DATA_SET_QUERY_INVALID, "不支援 " + key + "，只支援 " + String.join("、", QUERY_KEYS));
            }
        }
        // 3. 各鍵的取值
        String dataType = object.getString(QUERY_KEY_DATA_TYPE);
        if (!DATA_TYPES.contains(dataType)) {
            throw exception(AJ_DATA_SET_QUERY_INVALID, "dataType 只支援 " + String.join("、", DATA_TYPES));
        }
        if (!(object.get(QUERY_KEY_KEY) instanceof String) || StrUtil.isEmpty(object.getString(QUERY_KEY_KEY))) {
            throw exception(AJ_DATA_SET_QUERY_INVALID, "key 必須是非空字串");
        }
        if (object.containsKey(QUERY_KEY_FIELD)
                && (!DATA_TYPE_HASH.equals(dataType) || !(object.get(QUERY_KEY_FIELD) instanceof String))) {
            throw exception(AJ_DATA_SET_QUERY_INVALID, "field 只用於 hash，且必須是字串");
        }
        if (object.containsKey(QUERY_KEY_REVERSE)
                && (!DATA_TYPE_ZSET.equals(dataType) || !(object.get(QUERY_KEY_REVERSE) instanceof Boolean))) {
            throw exception(AJ_DATA_SET_QUERY_INVALID, "reverse 只用於 zset，且必須是 true 或 false");
        }
        return object;
    }

    /**
     * 繫結引數：key、field 裡的 ${引數} 按文字替換（引數不存在時為 "null"，同 HTTP 資料集），
     * 結果只作為命令的一個引數傳送，不改變命令；引數值只能是數字、文字或布林
     */
    static String bindParams(String text, Map<String, Object> params) {
        if (text == null || !text.contains("${")) {
            return text;
        }
        Matcher matcher = PLACEHOLDER.matcher(text);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            Object value = params != null ? params.get(matcher.group(1)) : null;
            if (value != null && !(value instanceof String) && !(value instanceof Number) && !(value instanceof Boolean)) {
                throw exception(AJ_DATA_SET_QUERY_INVALID, "引數 " + matcher.group(1) + " 只能是數字、文字或布林");
            }
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(String.valueOf(value)));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    // ========== 連線 ==========

    /**
     * 建立連線執行命令，結束後關閉連線和客戶端
     */
    private <T> T execute(AjRedisConnectionConfig config, Function<RedisConnection, T> function) {
        RedisClient client = RedisClient.create(buildRedisClientConfig(config, properties.getSql().getQueryTimeoutSeconds())
                .setGroup(eventLoopGroup).setExecutor(executor).setTimer(timer)
                // 用 JDK 解析主機名：不傳時 Redisson 自建 DNS 解析器，並會引用宿主未帶的 netty kqueue 類而報 NoClassDefFoundError
                .setResolverGroup(DefaultAddressResolverGroup.INSTANCE));
        try {
            // 1. 建立連線：連線、認證、選庫失敗都算連線失敗
            RedisConnection connection;
            try {
                connection = client.connect();
            } catch (RedisException ex) {
                log.warn("[execute][Redis({}) 連線失敗：{}]", config, AjJdbcManager.brief(ex));
                throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, AjJdbcManager.brief(ex));
            }
            // 2. 執行命令
            try {
                return function.apply(connection);
            } catch (RedisTimeoutException ex) {
                int timeoutSeconds = properties.getSql().getQueryTimeoutSeconds();
                if (timeoutSeconds > 0) {
                    throw exception(AJ_DATA_SOURCE_QUERY_TIMEOUT, timeoutSeconds);
                }
                throw exception(AJ_DATA_SOURCE_EXECUTE_FAILED, AjJdbcManager.brief(ex));
            } catch (RedisException ex) {
                log.warn("[execute][Redis({}) 執行失敗：{}]", config, AjJdbcManager.brief(ex));
                throw exception(AJ_DATA_SOURCE_EXECUTE_FAILED, AjJdbcManager.brief(ex));
            }
        } finally {
            // 關閉本次的連線；共用的執行緒、定時器不會隨之釋放
            client.shutdown();
        }
    }

    /**
     * 執行一條固定的讀命令，按字串編解碼
     */
    private static <R> R sync(RedisConnection connection, RedisCommand<?> command, Object... params) {
        return connection.sync(StringCodec.INSTANCE, command, params);
    }

    /**
     * 連線配置：主機、埠、庫編號、SSL（驗證證書和主機名）、超時；有使用者名稱時按 ACL 認證（AUTH 使用者名稱 口令），
     * 否則只有口令時按口令認證。其餘握手項保持 Redisson 預設關閉：不發 HELLO、CLIENT SETNAME、READONLY、定時 PING
     */
    static RedisClientConfig buildRedisClientConfig(AjRedisConnectionConfig config, int queryTimeoutSeconds) {
        RedisClientConfig clientConfig = new RedisClientConfig()
                .setAddress((Boolean.TRUE.equals(config.getSsl()) ? "rediss://" : "redis://") + config.getHost() + ":" + config.getPort())
                .setDatabase(config.getDatabase())
                .setConnectTimeout(TIMEOUT_MS)
                .setCommandTimeout(queryTimeoutSeconds > 0 ? queryTimeoutSeconds * 1000 : TIMEOUT_MS);
        if (StrUtil.isNotEmpty(config.getUsername())) {
            clientConfig.setUsername(config.getUsername()).setPassword(StrUtil.nullToEmpty(config.getPassword()));
        } else if (StrUtil.isNotEmpty(config.getPassword())) {
            clientConfig.setPassword(config.getPassword());
        }
        return clientConfig;
    }

}
