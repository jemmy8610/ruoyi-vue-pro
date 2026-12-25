package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.mongodb;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import org.bson.Document;
import org.bson.types.Binary;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceExceptionCode;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjMongoExecutor} 的單元測試：查詢配置驗證、引數繫結、BSON 值轉換、連線地址驗證。
 * 另有 {@link MongoIntegrationTest} 連線真實 MongoDB，沒有 AJ_IT_MONGODB_URL 環境變數時只跳過這一組
 *
 * @author 芋道原始碼
 */
public class AjMongoExecutorTest {

    private static Map<String, Object> params(Object... kv) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put((String) kv[i], kv[i + 1]);
        }
        return map;
    }

    // ========== 查詢配置 ==========

    @Test
    public void testParseQuery_valid() {
        // 呼叫
        Document query = AjMongoExecutor.parseQuery("{\"collection\":\"orders\",\"filter\":{\"createTime\":{\"$gte\":{\"$date\":\"2026-01-01T00:00:00Z\"}}},"
                + "\"projection\":{\"_id\":0},\"sort\":{\"createTime\":-1},\"limit\":100}");

        // 斷言：Extended JSON 的日期解析為 Date
        assertEquals("orders", query.getString("collection"));
        assertTrue(((Document) ((Document) query.get("filter")).get("createTime")).get("$gte") instanceof Date);
        assertEquals(100, query.get("limit"));
    }

    @Test
    public void testParseQuery_invalid() {
        // 呼叫，並斷言異常：空、非 JSON、未加引號的佔位符、不支援的鍵（如 runCommand 風格）
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery(" "), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("select 1"), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("{\"collection\":\"a\",\"filter\":{\"n\":${n}}}"), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("{\"collection\":\"a\",\"command\":{\"drop\":\"a\"}}"), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("{\"collection\":\"a\",\"pipeline\":[]}"), AJ_DATA_SET_QUERY_INVALID);
        // 呼叫，並斷言異常：集合缺失、系統集合；filter 不是物件；limit 不是正整數
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("{\"filter\":{}}"), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("{\"collection\":\"system.users\"}"), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("{\"collection\":\"a\",\"filter\":[]}"), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("{\"collection\":\"a\",\"limit\":0}"), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("{\"collection\":\"a\",\"limit\":\"10\"}"), AJ_DATA_SET_QUERY_INVALID);
    }

    @Test
    public void testParseQuery_serverScriptRejected() {
        // 呼叫，並斷言異常：任意層級的 $where、$function、$accumulator 都拒絕
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("{\"collection\":\"a\",\"filter\":{\"$where\":\"sleep(1000)\"}}"),
                AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("{\"collection\":\"a\",\"filter\":{\"$expr\":{\"$function\":"
                + "{\"body\":\"function(){return true}\",\"args\":[],\"lang\":\"js\"}}}}"), AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjMongoExecutor.parseQuery("{\"collection\":\"a\",\"filter\":{\"$or\":[{\"$where\":\"1\"}]}}"),
                AJ_DATA_SET_QUERY_INVALID);
    }

    // ========== 引數繫結 ==========

    @Test
    public void testBindParams_typedWholeValueAndText() {
        // 準備引數：整體佔位按型別繫結，混寫按文字替換，鍵不替換
        Document filter = Document.parse("{\"age\":{\"$gte\":\"${minAge}\"},\"status\":{\"$in\":\"${statuses}\"},"
                + "\"name\":\"${name}\",\"code\":\"P-${code}\",\"${key}\":1,\"missing\":\"${none}\"}");

        // 呼叫
        Document result = (Document) AjMongoExecutor.bindParams(filter, params("minAge", 18, "statuses", Arrays.asList(1, 2),
                "name", "{\"$ne\":null}", "code", 7, "key", "x"));

        // 斷言：數字、陣列保持型別；文字里的運算子寫法只是字串；引數不存在時整體佔位為 null
        assertEquals(18, ((Document) result.get("age")).get("$gte"));
        assertEquals(Arrays.asList(1, 2), ((Document) result.get("status")).get("$in"));
        assertEquals("{\"$ne\":null}", result.get("name"));
        assertEquals("P-7", result.get("code"));
        assertEquals(1, result.get("${key}"));
        assertTrue(result.containsKey("missing"));
        assertNull(result.get("missing"));
        // 斷言：原查詢配置不變
        assertEquals("${minAge}", ((Document) filter.get("age")).get("$gte"));
    }

    @Test
    public void testBindParams_objectValueRejected() {
        // 呼叫，並斷言異常：引數值是物件（可注入 {"$ne": null}）、陣列元素是物件
        Map<String, Object> operator = Collections.singletonMap("$ne", null);
        assertServiceExceptionCode(() -> AjMongoExecutor.bindParams(Document.parse("{\"name\":\"${name}\"}"), params("name", operator)),
                AJ_DATA_SET_QUERY_INVALID);
        assertServiceExceptionCode(() -> AjMongoExecutor.bindParams(Document.parse("{\"name\":{\"$in\":\"${names}\"}}"),
                params("names", Collections.singletonList(operator))), AJ_DATA_SET_QUERY_INVALID);
    }

    // ========== 結果 ==========

    @Test
    public void testConvertValue_bsonTypes() {
        // 準備引數：ObjectId、日期、Decimal128、二進位制、巢狀文件、陣列
        ObjectId id = new ObjectId("65f0a1b2c3d4e5f6a7b8c9d0");
        Document document = new Document("_id", id)
                .append("createTime", new Date(1767225600000L)) // 2026-01-01 00:00:00 UTC
                .append("amount", new Decimal128(new BigDecimal("12.30")))
                .append("nan", Decimal128.NaN)
                .append("data", new Binary(new byte[]{1, 2, 3}))
                .append("buyer", new Document("name", "張三").append("tags", Arrays.asList("a", new ObjectId(id.toHexString()))))
                .append("count", 3L)
                .append("empty", null);

        // 呼叫
        JSONObject row = (JSONObject) AjMongoExecutor.convertValue(document);

        // 斷言：欄位順序同文件；ObjectId 轉十六進位制，日期按 GMT+8 格式化，Decimal128 轉 BigDecimal，二進位制轉 Base64
        assertEquals(Arrays.asList("_id", "createTime", "amount", "nan", "data", "buyer", "count", "empty"), Arrays.asList(row.keySet().toArray()));
        assertEquals("65f0a1b2c3d4e5f6a7b8c9d0", row.get("_id"));
        assertEquals("2026-01-01 08:00:00", row.get("createTime"));
        assertEquals(new BigDecimal("12.30"), row.get("amount"));
        assertEquals("NaN", row.get("nan"));
        assertEquals("AQID", row.get("data"));
        JSONObject buyer = row.getJSONObject("buyer");
        assertEquals("張三", buyer.get("name"));
        assertEquals(Arrays.asList("a", "65f0a1b2c3d4e5f6a7b8c9d0"), buyer.get("tags"));
        assertTrue(buyer.get("tags") instanceof JSONArray);
        assertEquals(3L, row.get("count"));
        assertNull(row.get("empty"));
    }

    // ========== 連線地址 ==========

    @Test
    public void testParseConnectUrl() {
        // 呼叫，並斷言：不帶帳號的地址可以解析
        assertEquals(Collections.singletonList("127.0.0.1:27017"),
                AjMongoExecutor.parseConnectUrl(" mongodb://127.0.0.1:27017/?authSource=admin ").getHosts());
        // 呼叫，並斷言異常：帶帳號口令、非 MongoDB 連線串、格式錯誤；錯誤資訊不回顯口令
        ServiceException ex = assertServiceExceptionCode(() -> AjMongoExecutor.parseConnectUrl("mongodb://u:s3cret@h:27017"),
                AJ_DATA_SOURCE_CONFIG_INVALID);
        assertFalse(ex.getMessage().contains("s3cret"));
        assertServiceExceptionCode(() -> AjMongoExecutor.parseConnectUrl("jdbc:mongodb://h"), AJ_DATA_SOURCE_CONFIG_INVALID);
        ex = assertServiceExceptionCode(() -> AjMongoExecutor.parseConnectUrl("mongodb://h:notport/?x=s3cret"), AJ_DATA_SOURCE_CONFIG_INVALID);
        assertFalse(ex.getMessage().contains("s3cret"));
    }

    @Test
    public void testBuildSettings_credentialSeparated() {
        // 呼叫：認證庫取連線地址的 authSource
        MongoClientSettings settings = AjMongoExecutor.buildSettings(new AjMongoConnectionConfig(
                "mongodb://h:27017/biz?authSource=auth%5Fdb", "report", "reader", "p"));

        // 斷言：帳號、口令、認證庫
        assertEquals("reader", settings.getCredential().getUserName());
        assertEquals("auth_db", settings.getCredential().getSource());
        assertArrayEquals("p".toCharArray(), settings.getCredential().getPassword());
        // 呼叫，並斷言：沒有 authSource 時取連線地址裡的庫，沒有使用者名稱時不認證
        assertEquals("biz", AjMongoExecutor.buildSettings(new AjMongoConnectionConfig("mongodb://h:27017/biz", "report", "u", ""))
                .getCredential().getSource());
        assertNull(AjMongoExecutor.buildSettings(new AjMongoConnectionConfig("mongodb://h:27017", "report", "", "p")).getCredential());
    }

    // ========== 真實 MongoDB ==========

    /**
     * 真實 MongoDB：find、分頁（總數、預設按 _id 穩定排序）、型別繫結、行數上限、測試連線。
     *
     * 需要顯式提供一個可隨意讀寫的 MongoDB，否則只跳過這一組：AJ_IT_MONGODB_URL（如 mongodb://127.0.0.1:27117，不帶帳號），
     * 可選 AJ_IT_MONGODB_USERNAME、AJ_IT_MONGODB_PASSWORD；用例在 aj_it 庫裡建一個隨機名的集合，結束後刪除
     */
    @Nested
    @EnabledIfEnvironmentVariable(named = "AJ_IT_MONGODB_URL", matches = "mongodb(\\+srv)?://.+")
    class MongoIntegrationTest {

        private final AjReportProperties properties = new AjReportProperties();
        private final AjMongoExecutor executor = new AjMongoExecutor(properties);
        private final AjMongoConnectionConfig config = new AjMongoConnectionConfig(System.getenv("AJ_IT_MONGODB_URL"), "aj_it",
                System.getenv("AJ_IT_MONGODB_USERNAME"), System.getenv("AJ_IT_MONGODB_PASSWORD"));
        private final String collectionName = "orders_" + UUID.randomUUID().toString().replace("-", "");

        private MongoClient client;

        @BeforeEach
        public void setUp() {
            // 測試資料只經由測試自己的客戶端寫入；執行器本身只讀
            client = MongoClients.create(AjMongoExecutor.buildSettings(config));
            MongoCollection<Document> collection = client.getDatabase("aj_it").getCollection(collectionName);
            for (int i = 1; i <= 12; i++) {
                collection.insertOne(new Document("no", i).append("status", i % 2).append("name", "訂單" + i)
                        .append("createTime", new Date(1767225600000L + i * 1000L))
                        .append("buyer", new Document("level", i % 3)));
            }
        }

        @AfterEach
        public void tearDown() {
            client.getDatabase("aj_it").getCollection(collectionName).drop();
            client.close();
        }

        @Test
        public void testConnection() {
            executor.testConnection(config);
        }

        @Test
        public void testQuery_filterProjectionSortAndPage() {
            // 準備引數
            String query = "{\"collection\":\"" + collectionName + "\",\"filter\":{\"status\":\"${status}\"},"
                    + "\"projection\":{\"_id\":0,\"no\":1,\"buyer\":1,\"createTime\":1},\"sort\":{\"no\":-1}}";
            PageParam page = new PageParam();
            page.setPageNo(2);
            page.setPageSize(2);

            // 呼叫：status 按數字繫結
            PageResult<JSONObject> result = executor.query(config, query, params("status", 1), page);

            // 斷言：status = 1 的 6 條（no 為奇數），倒序第 2 頁為 no 7、5；字串 "1" 不會匹配數字
            assertEquals(6L, result.getTotal());
            assertEquals(Arrays.asList(7, 5), Arrays.asList(result.getList().get(0).get("no"), result.getList().get(1).get("no")));
            assertEquals(Arrays.asList("no", "createTime", "buyer"), Arrays.asList(result.getList().get(0).keySet().toArray()));
            assertEquals("2026-01-01 08:00:05", result.getList().get(1).get("createTime"));
            assertEquals(2, result.getList().get(1).getJSONObject("buyer").get("level"));
            assertEquals(0L, executor.query(config, query, params("status", "1"), page).getTotal());
        }

        @Test
        public void testQuery_defaultIdOrderLimitAndMaxRows() {
            // 呼叫：不寫 sort 時分頁按 _id 升序，即插入順序；limit 限制總數和取數
            PageParam page = new PageParam();
            page.setPageNo(3);
            page.setPageSize(4);
            PageResult<JSONObject> result = executor.query(config, "{\"collection\":\"" + collectionName + "\",\"limit\":10}", null, page);

            // 斷言：總數受 limit 限制為 10，第 3 頁只剩 2 條：no 9、10
            assertEquals(10L, result.getTotal());
            assertEquals(2, result.getList().size());
            assertEquals(9, result.getList().get(0).get("no"));
            assertTrue(result.getList().get(0).get("_id") instanceof String);

            // 呼叫，並斷言異常：不分頁時超過 max-rows 報錯
            properties.getSql().setMaxRows(5);
            assertServiceExceptionCode(() -> executor.query(config, "{\"collection\":\"" + collectionName + "\"}", null, null),
                    AJ_DATA_SOURCE_ROWS_EXCEED);
            assertEquals(5, executor.query(config, "{\"collection\":\"" + collectionName + "\",\"limit\":5}", null, null).getList().size());
        }

    }

}
