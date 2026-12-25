package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.redis;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import com.alibaba.fastjson2.JSONObject;
import io.netty.resolver.DefaultAddressResolverGroup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.redisson.client.RedisClient;
import org.redisson.client.RedisClientConfig;
import org.redisson.client.RedisConnection;
import org.redisson.client.codec.StringCodec;
import org.redisson.client.protocol.RedisCommand;
import org.redisson.client.protocol.RedisCommands;
import org.redisson.config.SslVerificationMode;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceExceptionCode;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * {@link AjRedisExecutor} 的單元測試：查詢配置驗證、引數繫結、行格式、連線配置。
 * 另有 {@link RedisIntegrationTest} 連線真實 Redis，沒有 AJ_IT_REDIS_HOST 環境變數時只跳過這一組
 *
 * @author 芋道原始碼
 */
public class AjRedisExecutorTest {

    private static Map<String, Object> params(Object... kv) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put((String) kv[i], kv[i + 1]);
        }
        return map;
    }

    private static PageParam page(int pageNo, int pageSize) {
        PageParam page = new PageParam();
        page.setPageNo(pageNo);
        page.setPageSize(pageSize);
        return page;
    }

    // ========== 查詢配置 ==========

    @Test
    public void testParseQuery_valid() {
        // 呼叫，並斷言：五種型別；hash 可帶 field，zset 可帶 reverse
        for (String dataType : Arrays.asList("string", "list", "hash", "set", "zset")) {
            assertEquals(dataType, AjRedisExecutor.parseQuery("{\"dataType\":\"" + dataType + "\",\"key\":\"k\"}").getString("dataType"));
        }
        assertEquals("f", AjRedisExecutor.parseQuery("{\"dataType\":\"hash\",\"key\":\"k\",\"field\":\"f\"}").getString("field"));
        assertTrue(AjRedisExecutor.parseQuery("{\"dataType\":\"zset\",\"key\":\"k\",\"reverse\":true}").getBoolean("reverse"));
    }

    @Test
    public void testParseQuery_lenientJson() {
        // 呼叫，並斷言：同遷移前 fastjson 1.x API 的寬鬆解析，鍵不帶引號、單引號也可以
        JSONObject query = AjRedisExecutor.parseQuery("{dataType:'hash',key:'sku',field:'f'}");
        assertEquals("{\"dataType\":\"hash\",\"key\":\"sku\",\"field\":\"f\"}", query.toJSONString());
        // 呼叫，並斷言異常：寬鬆寫法不放寬結構驗證，未約定的鍵照樣報錯
        assertServiceExceptionCode(() -> AjRedisExecutor.parseQuery("{dataType:'string',key:'k',command:'FLUSHALL'}"),
                AJ_DATA_SET_QUERY_INVALID);
    }

    @Test
    public void testParseQuery_invalid() {
        // 呼叫，並斷言異常：非 JSON、傳命令、未知型別、缺 key、key 不是字串
        assertServiceExceptionCode(() -> AjRedisExecutor.parseQuery("GET k"), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjRedisExecutor.parseQuery("{\"dataType\":\"string\",\"key\":\"k\",\"command\":\"FLUSHALL\"}"),
                AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjRedisExecutor.parseQuery("{\"dataType\":\"eval\",\"key\":\"k\"}"), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjRedisExecutor.parseQuery("{\"dataType\":\"string\"}"), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjRedisExecutor.parseQuery("{\"dataType\":\"string\",\"key\":1}"), AJ_DATA_SET_QUERY_INVALID);
        // 呼叫，並斷言異常：field 只用於 hash、reverse 只用於 zset 且是布林
        assertServiceExceptionCode(() -> AjRedisExecutor.parseQuery("{\"dataType\":\"list\",\"key\":\"k\",\"field\":\"f\"}"),
                AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjRedisExecutor.parseQuery("{\"dataType\":\"zset\",\"key\":\"k\",\"reverse\":\"true\"}"),
                AJ_DATA_SET_QUERY_INVALID);
    }

    @Test
    public void testBindParams() {
        // 呼叫，並斷言：按文字替換為一個完整的引數；不存在的引數為 "null"；空格、換行原樣保留在 key 裡，不會變成第二條命令
        assertEquals("report:2026-11:7", AjRedisExecutor.bindParams("report:${month}:${id}", params("month", "2026-11", "id", 7)));
        assertEquals("k:null", AjRedisExecutor.bindParams("k:${none}", params()));
        assertEquals("k:a\r\nFLUSHALL", AjRedisExecutor.bindParams("k:${v}", params("v", "a\r\nFLUSHALL")));
        // 呼叫，並斷言異常：引數值不能是物件、陣列
        assertServiceExceptionCode(() -> AjRedisExecutor.bindParams("k:${v}", params("v", Collections.singletonList(1))),
                AJ_DATA_SET_QUERY_INVALID);
    }

    // ========== 行格式 ==========

    @Test
    public void testBuildRow() {
        // 呼叫，並斷言：普通文字為 {"value": 值}；JSON 物件取其欄位；雜湊、有序集合先寫 field、score，JSON 物件的同名欄位優先
        assertEquals("{\"value\":\"abc\"}", AjRedisExecutor.buildRow(null, null, "abc").toJSONString());
        assertEquals("{\"name\":\"a\",\"n\":1}", AjRedisExecutor.buildRow(null, null, " {\"name\":\"a\",\"n\":1} ").toJSONString());
        assertEquals("{\"field\":\"f1\",\"value\":\"{bad\"}", AjRedisExecutor.buildRow("f1", null, "{bad").toJSONString());
        assertEquals("{\"score\":2.5,\"value\":\"m\"}", AjRedisExecutor.buildRow(null, 2.5, "m").toJSONString());
        assertEquals("{\"field\":\"own\"}", AjRedisExecutor.buildRow("f1", null, "{\"field\":\"own\"}").toJSONString());
    }

    @Test
    public void testParseStringValue() {
        // 呼叫，並斷言：key 不存在沒有資料行；JSON 陣列每個元素一行，非物件元素為 {"value": 元素}；其餘一行
        assertTrue(AjRedisExecutor.parseStringValue(null).isEmpty());
        List<JSONObject> rows = AjRedisExecutor.parseStringValue("[{\"a\":1},2,\"x\"]");
        assertEquals(Arrays.asList("{\"a\":1}", "{\"value\":2}", "{\"value\":\"x\"}"),
                rows.stream().map(row -> row.toJSONString()).collect(Collectors.toList()));
        assertEquals("{\"value\":\"\"}", AjRedisExecutor.parseStringValue("").get(0).toJSONString());
        assertEquals("{\"value\":\"[not json\"}", AjRedisExecutor.parseStringValue("[not json").get(0).toJSONString());
    }

    @Test
    public void testParseValue_lenientJson() {
        // 呼叫，並斷言：值是鍵不帶引號的物件、陣列時，同遷移前 fastjson 1.x API 展開欄位，不落入整段 value
        assertEquals("{\"sku\":\"A\"}", AjRedisExecutor.buildRow(null, null, "{sku:'A'}").toJSONString());
        assertEquals("{\"field\":\"f1\",\"sku\":\"A\"}", AjRedisExecutor.buildRow("f1", null, "{sku:'A'}").toJSONString());
        List<JSONObject> rows = AjRedisExecutor.parseStringValue("[{sku:'A'},{sku:'B',n:2},3]");
        assertEquals(Arrays.asList("{\"sku\":\"A\"}", "{\"sku\":\"B\",\"n\":2}", "{\"value\":3}"),
                rows.stream().map(row -> row.toJSONString()).collect(Collectors.toList()));
        // 呼叫，並斷言：高精度小數、值為 null 的欄位原樣保留
        JSONObject row = AjRedisExecutor.buildRow(null, null, "{amount:12345678901234567890.123456789,remark:null}");
        assertEquals(new BigDecimal("12345678901234567890.123456789"), row.get("amount"));
        assertTrue(row.containsKey("remark") && row.get("remark") == null);
    }

    // ========== 連線配置 ==========

    @Test
    public void testBuildRedisClientConfig() {
        // 呼叫：有使用者名稱時按 ACL 認證
        RedisClientConfig config = AjRedisExecutor.buildRedisClientConfig(new AjRedisConnectionConfig("h", 6380, 3, "reader", "p", true), 0);

        // 斷言：主機、埠、SSL（預設驗證證書和主機名）、庫、超時、認證
        assertEquals("h", config.getAddress().getHost());
        assertEquals(6380, config.getAddress().getPort());
        assertTrue(config.getAddress().isSsl());
        assertEquals(SslVerificationMode.STRICT, config.getSslVerificationMode());
        assertEquals(3, config.getDatabase());
        assertEquals(10_000, config.getConnectTimeout());
        assertEquals(10_000, config.getCommandTimeout());
        assertEquals("reader", config.getUsername());
        assertEquals("p", config.getPassword());
        // 斷言：握手只有 AUTH、SELECT，不發 HELLO、CLIENT SETNAME、READONLY、定時 PING，避免只讀帳號需要額外的 ACL
        assertNull(config.getClientName());
        assertFalse(config.isReadOnly());
        assertEquals(0, config.getPingConnectionInterval());
        assertTrue(config.getCapabilities().isEmpty());
        // 呼叫，並斷言：只有口令、配置了查詢超時；都沒有時不認證
        RedisClientConfig passwordOnly = AjRedisExecutor.buildRedisClientConfig(new AjRedisConnectionConfig("h", 6379, 0, "", "p", false), 5);
        assertFalse(passwordOnly.getAddress().isSsl());
        assertNull(passwordOnly.getUsername());
        assertEquals("p", passwordOnly.getPassword());
        assertEquals(5_000, passwordOnly.getCommandTimeout());
        assertNull(AjRedisExecutor.buildRedisClientConfig(new AjRedisConnectionConfig("h", 6379, 0, null, null, false), 0).getPassword());
    }

    // ========== 真實 Redis ==========

    /**
     * 真實 Redis：五種型別的讀取、分頁、空值、型別不符、行數上限、錯誤口令。
     *
     * 需要顯式提供一個可隨意讀寫的 Redis 單例項，否則只跳過這一組：AJ_IT_REDIS_HOST、AJ_IT_REDIS_PORT（預設 6379），
     * 可選 AJ_IT_REDIS_PASSWORD；用例在 15 號庫裡寫入隨機字首的 key，結束後刪除。
     * 另可提供只讀帳號 AJ_IT_REDIS_READER_USERNAME、AJ_IT_REDIS_READER_PASSWORD，驗證最小 ACL
     */
    @Nested
    @EnabledIfEnvironmentVariable(named = "AJ_IT_REDIS_HOST", matches = ".+")
    class RedisIntegrationTest {

        private final AjReportProperties properties = new AjReportProperties();
        private final AjRedisExecutor executor = new AjRedisExecutor(properties);
        private final AjRedisConnectionConfig config = new AjRedisConnectionConfig(System.getenv("AJ_IT_REDIS_HOST"),
                Integer.valueOf(StrUtil.blankToDefault(System.getenv("AJ_IT_REDIS_PORT"), "6379")), 15, null,
                System.getenv("AJ_IT_REDIS_PASSWORD"), false);
        private final String prefix = "aj_it:" + UUID.randomUUID() + ":";

        private RedisClient client;
        private RedisConnection connection;

        @BeforeEach
        public void setUp() {
            // 測試資料只經由測試自己的連線寫入；執行器本身只讀
            client = RedisClient.create(AjRedisExecutor.buildRedisClientConfig(config, 0)
                    .setResolverGroup(DefaultAddressResolverGroup.INSTANCE));
            connection = client.connect();
            write(RedisCommands.SET, prefix + "s", "[{\"name\":\"a\",\"n\":1},{\"name\":\"b\",\"n\":2}]");
            write(RedisCommands.RPUSH, prefix + "l", "x0", "{\"k\":\"x1\"}", "x2", "x3", "x4");
            write(RedisCommands.HSET, prefix + "h", "b", "2");
            write(RedisCommands.HSET, prefix + "h", "a", "{\"name\":\"甲\"}");
            write(RedisCommands.SADD, prefix + "set", "m3", "m1", "m2");
            write(RedisCommands.ZADD, prefix + "z", 3, "c", 1, "a", 2, "b");
        }

        @AfterEach
        public void tearDown() {
            write(RedisCommands.DEL, prefix + "s", prefix + "l", prefix + "h", prefix + "set", prefix + "z");
            client.shutdown();
            executor.destroy();
        }

        private void write(RedisCommand<?> command, Object... params) {
            connection.sync(StringCodec.INSTANCE, command, params);
        }

        private PageResult<JSONObject> query(String dataType, String key, String extra, PageParam page) {
            return query(config, dataType, key, extra, page);
        }

        private PageResult<JSONObject> query(AjRedisConnectionConfig config, String dataType, String key, String extra, PageParam page) {
            return executor.query(config, "{\"dataType\":\"" + dataType + "\",\"key\":\"" + key + "\"" + extra + "}", params("p", prefix), page);
        }

        private static List<String> json(PageResult<JSONObject> result) {
            return result.getList().stream().map(row -> row.toJSONString()).collect(Collectors.toList());
        }

        @Test
        public void testConnection() {
            executor.testConnection(config);
        }

        @Test
        public void testQuery_allTypes() {
            // 呼叫，並斷言：字串的 JSON 陣列每個元素一行；key 用引數拼接
            assertEquals(Arrays.asList("{\"name\":\"a\",\"n\":1}", "{\"name\":\"b\",\"n\":2}"), json(query("string", "${p}s", "", null)));
            // 列表按下標，第 2 頁
            PageResult<JSONObject> list = query("list", "${p}l", "", page(2, 2));
            assertEquals(5L, list.getTotal());
            assertEquals(Arrays.asList("{\"value\":\"x2\"}", "{\"value\":\"x3\"}"), json(list));
            assertEquals("{\"k\":\"x1\"}", json(query("list", "${p}l", "", null)).get(1));
            // 雜湊按欄位名排序；指定欄位
            assertEquals(Arrays.asList("{\"field\":\"a\",\"name\":\"甲\"}", "{\"field\":\"b\",\"value\":\"2\"}"), json(query("hash", "${p}h", "", null)));
            assertEquals(Collections.singletonList("{\"field\":\"b\",\"value\":\"2\"}"), json(query("hash", "${p}h", ",\"field\":\"b\"", null)));
            // 集合按成員排序
            assertEquals(Arrays.asList("{\"value\":\"m1\"}", "{\"value\":\"m2\"}", "{\"value\":\"m3\"}"), json(query("set", "${p}set", "", null)));
            // 有序集合按分數，reverse 從高到低，分頁
            assertEquals(Arrays.asList("{\"score\":1.0,\"value\":\"a\"}", "{\"score\":2.0,\"value\":\"b\"}", "{\"score\":3.0,\"value\":\"c\"}"),
                    json(query("zset", "${p}z", "", null)));
            PageResult<JSONObject> zset = query("zset", "${p}z", ",\"reverse\":true", page(1, 2));
            assertEquals(3L, zset.getTotal());
            assertEquals(Arrays.asList("{\"score\":3.0,\"value\":\"c\"}", "{\"score\":2.0,\"value\":\"b\"}"), json(zset));
        }

        @Test
        public void testQuery_emptyWrongTypeAndMaxRows() {
            // 呼叫，並斷言：key 不存在、雜湊沒有該欄位時沒有資料行，total 為 0
            for (String dataType : Arrays.asList("string", "list", "hash", "set", "zset")) {
                PageResult<JSONObject> result = query(dataType, "${p}none", "", null);
                assertTrue(result.getList().isEmpty(), dataType);
                assertEquals(0L, result.getTotal(), dataType);
            }
            assertTrue(query("hash", "${p}h", ",\"field\":\"zz\"", null).getList().isEmpty());
            // 呼叫，並斷言異常：型別不符報執行失敗；不分頁時超過 max-rows 報錯，分頁取列表不受影響
            assertServiceExceptionCode(() -> query("list", "${p}s", "", null), AJ_DATA_SOURCE_EXECUTE_FAILED);
            properties.getSql().setMaxRows(4);
            assertServiceExceptionCode(() -> query("list", "${p}l", "", null), AJ_DATA_SOURCE_ROWS_EXCEED);
            assertEquals(1, query("list", "${p}l", "", page(3, 2)).getList().size());
        }

        @Test
        public void testQuery_readOnlyAcl() {
            // 準備引數：只讀帳號，ACL 只開 AjRedisExecutor 類註解裡列出的命令；沒有 AJ_IT_REDIS_READER_USERNAME 時跳過
            assumeTrue(StrUtil.isNotEmpty(System.getenv("AJ_IT_REDIS_READER_USERNAME")));
            AjRedisConnectionConfig reader = new AjRedisConnectionConfig(config.getHost(), config.getPort(), 15,
                    System.getenv("AJ_IT_REDIS_READER_USERNAME"), System.getenv("AJ_IT_REDIS_READER_PASSWORD"), false);

            // 呼叫，並斷言：認證、選庫、PING 及五種型別的讀命令都不會因 ACL 被拒
            executor.testConnection(reader);
            assertEquals(2, query(reader, "string", "${p}s", "", null).getList().size());
            assertEquals(2, query(reader, "list", "${p}l", "", page(2, 2)).getList().size());
            assertEquals(2, query(reader, "hash", "${p}h", "", null).getList().size());
            assertEquals(1, query(reader, "hash", "${p}h", ",\"field\":\"b\"", null).getList().size());
            assertEquals(3, query(reader, "set", "${p}set", "", null).getList().size());
            assertEquals(3, query(reader, "zset", "${p}z", "", null).getList().size());
            assertEquals(2, query(reader, "zset", "${p}z", ",\"reverse\":true", page(1, 2)).getList().size());
        }

        @Test
        public void testConnection_wrongPassword() {
            // 呼叫，並斷言異常：錯誤口令時連線失敗（未設口令的例項同樣拒絕 AUTH）
            AjRedisConnectionConfig wrong = new AjRedisConnectionConfig(config.getHost(), config.getPort(), 15, null, "wrong-" + UUID.randomUUID(), false);
            assertServiceExceptionCode(() -> executor.testConnection(wrong), AJ_DATA_SOURCE_CONNECTION_FAILED);
        }

    }

}
