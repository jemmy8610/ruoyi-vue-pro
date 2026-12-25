package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import com.alibaba.druid.filter.Filter;
import com.alibaba.druid.filter.stat.StatFilter;
import com.alibaba.druid.pool.DruidDataSource;
import com.alibaba.druid.stat.JdbcSqlStat;
import com.alibaba.druid.wall.WallFilter;
import com.alibaba.fastjson2.JSONObject;
import org.apache.ibatis.mapping.BoundSql;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.stubbing.Answer;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.TimeZone;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import cn.hutool.core.util.StrUtil;

import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceExceptionCode;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link AjJdbcManager} 的單元測試類
 *
 * 不連外部庫：用 H2 記憶體庫當目標庫
 *
 * @author 芋道原始碼
 */
public class AjJdbcManagerTest extends BaseMockitoUnitTest {

    private static final String H2_DRIVER = "org.h2.Driver";

    private AjReportProperties properties;
    private AjJdbcManager manager;

    private String url;
    /**
     * 保持一個連線，保證記憶體庫在測試期間存在
     */
    private Connection keeper;

    @BeforeEach
    public void setUp() throws SQLException {
        url = "jdbc:h2:mem:ajjdbc_" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1";
        keeper = DriverManager.getConnection(url, "sa", "");
        try (Statement statement = keeper.createStatement()) {
            statement.execute("create table t_user(id int primary key, name varchar(20), age int)");
            statement.execute("insert into t_user values (1, 'tom', 10), (2, 'jerry', null), (3, '張三', 30), (4, 'x', 40)");
        }
        properties = new AjReportProperties();
        manager = new AjJdbcManager(properties);
    }

    @AfterEach
    public void tearDown() throws SQLException {
        manager.destroy();
        keeper.close();
    }

    private AjJdbcConnectionConfig config() {
        return new AjJdbcConnectionConfig("jdbc", H2_DRIVER, url, "sa", "");
    }

    /**
     * 執行一條語句，不要列名
     */
    private List<JSONObject> query(Long dataSourceId, AjJdbcConnectionConfig config, BoundSql boundSql) {
        return manager.query(dataSourceId, config, boundSql, null);
    }

    /**
     * 沒有引數的語句
     */
    private static BoundSql sql(String sql) {
        return AjSqlTemplate.parse(sql, null, null, null, null);
    }

    @SuppressWarnings("unchecked")
    private DruidDataSource poolOf(Long id) {
        Map<Long, Object> pools = (Map<Long, Object>) ReflectionTestUtils.getField(manager, "pools");
        Object holder = pools.get(id);
        return holder == null ? null : (DruidDataSource) ReflectionTestUtils.getField(holder, "dataSource");
    }

    // ========== 查詢 ==========

    @Test
    public void testQuery_labelsAndRows() {
        // 呼叫：查詢帶別名和不帶別名的列
        List<JSONObject> rows = query(1L, config(),
                sql("select id as \"userId\", name as \"userName\", age from t_user where id <= 3 order by id"));

        // 斷言：別名原樣保留，未別名的列用庫裡的列名，NULL 值保留為 null，中文正常
        assertEquals(3, rows.size());
        assertEquals(Arrays.asList("userId", "userName", "AGE"), new ArrayList<>(rows.get(0).keySet())); // 別名原樣，未別名的是庫裡的列名，順序不變
        assertEquals(1, rows.get(0).get("userId"));
        assertEquals("tom", rows.get(0).get("userName"));
        assertEquals(10, rows.get(0).get("AGE"));
        assertTrue(rows.get(1).containsKey("AGE"));
        assertNull(rows.get(1).get("AGE"));
        assertEquals("張三", rows.get(2).get("userName"));
    }

    @Test
    public void testQuery_boundValues_throughPoolFilters() {
        // 呼叫，並斷言：引數值經連線池（stat、wall 過濾器）作為繫結值執行，引號、註解符不改變語句結構
        assertEquals(1, query(1L, config(), bind("select id from t_user where name = '${name}'", "name", "tom")).size());
        assertTrue(query(1L, config(), bind("select id from t_user where name = '${name}'", "name", "tom' or '1'='1")).isEmpty());
        assertTrue(query(1L, config(), bind("select id from t_user where name = ${name}", "name", "'tom' or 1=1 -- ")).isEmpty());
        // 列表、LIKE、數字、NULL
        List<JSONObject> rows = query(1L, config(), bind("select id from t_user where id in (${ids}) order by id", "ids", "1, 3"));
        assertEquals(Arrays.asList(1, 3), Arrays.asList(rows.get(0).get("ID"), rows.get(1).get("ID")));
        rows = query(1L, config(), bind("select name from t_user where name like '%${k}%'", "k", "err"));
        assertEquals("jerry", rows.get(0).get("NAME"));
        assertEquals(2, query(1L, config(), bind("select id from t_user where age >= ${age}", "age", "30")).size());
        assertTrue(query(1L, config(), bind("select id from t_user where age = ${age}", "age", null)).isEmpty());
    }

    private static BoundSql bind(String template, String name, Object value) {
        Map<String, Object> values = new java.util.HashMap<>();
        values.put(name, value);
        return AjSqlTemplate.parse(template, null, values, values, null);
    }

    @Test
    public void testQuery_duplicateLabels_firstColumnLikeAj() {
        // 呼叫，並斷言
        // 同 AJ-Report 的 rs.getObject(label)：完全同名時取第一列（不是後一列覆蓋）
        List<JSONObject> rows = query(1L, config(), sql("select 11 as \"SameAlias\", 22 as \"SameAlias\""));
        assertEquals(1, rows.get(0).size());
        assertEquals(11, rows.get(0).get("SameAlias"));

        // 呼叫，並斷言
        // 只差大小寫：兩個鍵都保留，值都取第一列（H2 與 MySQL、PostgreSQL 驅動一樣按列名查詢不區分大小寫）
        rows = query(1L, config(), sql("select 11 as \"Id\", 22 as \"id\""));
        assertEquals(Arrays.asList("Id", "id"), new ArrayList<>(rows.get(0).keySet()));
        assertEquals(11, rows.get(0).get("Id"));
        assertEquals(11, rows.get(0).get("id"));
    }

    @Test
    public void testQuery_emptyResult() {
        // 呼叫，並斷言：沒有匹配行時返回空列表
        assertTrue(query(1L, config(), sql("select * from t_user where id < 0")).isEmpty());
    }

    @Test
    public void testQuery_columns() {
        // 呼叫：0 行，要列名
        List<String> columns = new ArrayList<>();
        List<JSONObject> rows = manager.query(1L, config(),
                sql("select id as \"userId\", name, age from t_user where id < 0"), columns);

        // 斷言：資料行仍為空，不補行；列名取結果集後設資料，同有資料時的列名、順序
        assertTrue(rows.isEmpty());
        assertEquals(Arrays.asList("userId", "NAME", "AGE"), columns);

        // 呼叫，並斷言：有資料時列名與第一行的欄位一致
        List<String> dataColumns = new ArrayList<>();
        rows = manager.query(1L, config(), sql("select id as \"userId\", name, age from t_user where id = 1"), dataColumns);
        assertEquals(new ArrayList<>(rows.get(0).keySet()), dataColumns);
    }

    @Test
    public void testQuery_urlTrimmed() {
        // 準備引數
        // 連線串原樣使用，只去掉首尾空白
        AjJdbcConnectionConfig config = new AjJdbcConnectionConfig("jdbc", H2_DRIVER, "  " + url + "  ", "sa", "");

        // 呼叫，並斷言：首尾空白去掉後仍能連上，返回 4 行
        assertEquals(4, query(2L, config, sql("select * from t_user")).size());
    }

    @Test
    public void testQuery_rowsExceed() {
        // 準備引數：最大行數設為 3
        properties.getSql().setMaxRows(3);

        // 正好 3 行不報錯
        assertEquals(3, query(1L, config(), sql("select * from t_user where id <= 3")).size());
        // 4 行超出，拋錯而不是靜默截斷
        ServiceException ex = assertServiceExceptionCode(() -> query(1L, config(), sql("select * from t_user")), AJ_DATA_SOURCE_ROWS_EXCEED);
        assertTrue(ex.getMessage().contains("3"), ex.getMessage());
        // 超限後連線已歸還，池仍然可用
        assertEquals(1, query(1L, config(), sql("select * from t_user where id = 1")).size());
    }

    @Test
    public void testQuery_statementError() {
        // 呼叫，並斷言異常：表不存在，錯誤資訊含表名且不換行
        ServiceException ex = assertServiceExceptionCode(() -> query(1L, config(), sql("select * from no_such_table")), AJ_DATA_SOURCE_EXECUTE_FAILED);
        assertTrue(ex.getMessage().toLowerCase().contains("no_such_table"), ex.getMessage());
        assertFalse(ex.getMessage().contains("\n"));
        // 語句錯誤不銷燬池
        assertTrue(manager.hasPool(1L));
        // 語法錯誤先被 WallFilter 攔下，返回固定文案，不帶 SQL
        ServiceException syntaxEx = assertServiceExceptionCode(() -> query(1L, config(), sql("selec 1")), AJ_DATA_SOURCE_EXECUTE_FAILED);
        assertTrue(syntaxEx.getMessage().contains(AjJdbcManager.WALL_VIOLATION_MESSAGE), syntaxEx.getMessage());
        assertFalse(syntaxEx.getMessage().contains("selec"), syntaxEx.getMessage());
    }

    @Test
    public void testQuery_timeout() {
        // 準備引數：查詢超時設為 1 秒
        properties.getSql().setQueryTimeoutSeconds(1);

        // 呼叫，並斷言異常：長時間執行的查詢超時
        assertServiceExceptionCode(() -> query(1L, config(),
                sql("select count(*) from system_range(1, 1000000000) a, system_range(1, 1000000000) b")), AJ_DATA_SOURCE_QUERY_TIMEOUT);
        // 超時之後同一個池仍能執行後續查詢
        assertEquals(1, query(1L, config(), sql("select 1")).size());
    }

    @Test
    public void testQuery_connectionFailed_poolNotKept() {
        // 準備引數：指向連不上的地址
        AjJdbcConnectionConfig config = new AjJdbcConnectionConfig("jdbc", H2_DRIVER, "jdbc:h2:tcp://127.0.0.1:1/nodb", "sa", "");

        // 呼叫，並斷言異常：連線失敗
        assertServiceExceptionCode(() -> query(5L, config, sql("select 1")), AJ_DATA_SOURCE_CONNECTION_FAILED);

        // 斷言：連不上的池不保留
        assertFalse(manager.hasPool(5L), "連不上的池不保留");
    }

    /**
     * 連線數已滿的驅動：建立連線時稍等後報錯，同 MySQL 連線數達到 max_connections 時的 Too many connections
     *
     * @author 芋道原始碼
     */
    public static class TooManyConnectionsDriver implements java.sql.Driver {

        static final String MESSAGE = "Too many connections";

        @Override
        public Connection connect(String url, java.util.Properties info) throws SQLException {
            if (!acceptsURL(url)) {
                return null;
            }
            try {
                Thread.sleep(100); // 建立連線需要時間：其他請求在這期間進來等待同一個池
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            throw new SQLException(MESSAGE, "08004", 1040);
        }

        @Override
        public boolean acceptsURL(String url) {
            return url != null && url.startsWith("jdbc:h2:");
        }

        @Override
        public java.sql.DriverPropertyInfo[] getPropertyInfo(String url, java.util.Properties info) {
            return new java.sql.DriverPropertyInfo[0];
        }

        @Override
        public int getMajorVersion() {
            return 1;
        }

        @Override
        public int getMinorVersion() {
            return 0;
        }

        @Override
        public boolean jdbcCompliant() {
            return false;
        }

        @Override
        public java.util.logging.Logger getParentLogger() {
            return java.util.logging.Logger.getGlobal();
        }

    }

    @Test
    public void testQuery_concurrentConnectionFailed_eachReportsCause() throws Exception {
        // 準備引數：4 個請求同時查詢同一個資料來源，資料庫連線數已滿
        AjJdbcConnectionConfig config = new AjJdbcConnectionConfig("jdbc", TooManyConnectionsDriver.class.getName(), url, "sa", "");
        int workers = 4;
        java.util.concurrent.ExecutorService callers = java.util.concurrent.Executors.newFixedThreadPool(workers);
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        try {
            // 呼叫：同時發起查詢
            List<java.util.concurrent.Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < workers; i++) {
                futures.add(callers.submit(() -> {
                    start.await();
                    ServiceException ex = assertServiceExceptionCode(() -> query(9L, config, sql("select 1")), AJ_DATA_SOURCE_CONNECTION_FAILED);
                    return ex.getMessage();
                }));
            }
            start.countDown();
            // 斷言：每個請求都報資料庫返回的原因；等待中的請求不因其他請求銷燬連線池而報 DataSourceDisableException、DataSourceClosedException
            for (java.util.concurrent.Future<String> future : futures) {
                String message = future.get(30, java.util.concurrent.TimeUnit.SECONDS);
                assertTrue(message.contains(TooManyConnectionsDriver.MESSAGE), message);
            }
        } finally {
            callers.shutdownNow();
        }
        // 斷言：連不上的池不保留
        assertFalse(manager.hasPool(9L), "連不上的池不保留");
    }

    /**
     * 把資料來源目前的池換成 mock：沿用真實池的連線配置指紋，下次查詢會複用它；返回換上的 holder
     */
    private Object replacePool(Long id, DruidDataSource mockPool, String failure) throws Exception {
        query(id, config(), sql("select 1")); // 建一個真實的池，取它的指紋
        @SuppressWarnings("unchecked")
        Map<Long, Object> pools = (Map<Long, Object>) ReflectionTestUtils.getField(manager, "pools");
        Object real = pools.get(id);
        ((DruidDataSource) ReflectionTestUtils.getField(real, "dataSource")).close();
        java.lang.reflect.Constructor<?> constructor = real.getClass().getDeclaredConstructor(String.class, DruidDataSource.class);
        constructor.setAccessible(true);
        Object holder = constructor.newInstance(ReflectionTestUtils.getField(real, "fingerprint"), mockPool);
        if (failure != null) {
            failureRef(holder).set(failure);
        }
        pools.put(id, holder);
        return holder;
    }

    @SuppressWarnings("unchecked")
    private static java.util.concurrent.atomic.AtomicReference<String> failureRef(Object holder) {
        return (java.util.concurrent.atomic.AtomicReference<String>) ReflectionTestUtils.getField(holder, "failure");
    }

    @Test
    public void testQuery_poolClosingByOthers_keepsRecordedCause() throws Exception {
        // 準備引數：Druid 關閉池時先置 enable=false 再置 closed=true，其間取連線拋 DataSourceDisableException、isClosed() 仍為 false；
        // 先失敗的請求已記下資料庫給出的原因
        DruidDataSource pool = mock(DruidDataSource.class);
        when(pool.getConnection()).thenThrow(new com.alibaba.druid.pool.DataSourceDisableException());
        when(pool.isClosed()).thenReturn(false);
        Object holder = replacePool(12L, pool, TooManyConnectionsDriver.MESSAGE);

        // 呼叫，並斷言異常：按記錄的原因報錯
        ServiceException ex = assertServiceExceptionCode(() -> query(12L, config(), sql("select 1")), AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertTrue(ex.getMessage().contains(TooManyConnectionsDriver.MESSAGE), ex.getMessage());
        // 斷言：記錄的原因沒被 DataSourceDisableException 覆蓋；按 compare-and-remove 移除的是這個池
        assertEquals(TooManyConnectionsDriver.MESSAGE, failureRef(holder).get());
        assertFalse(manager.hasPool(12L));

        // 準備引數：DataSourceClosedException 同樣識別，不覆蓋原因
        DruidDataSource closedPool = mock(DruidDataSource.class);
        when(closedPool.getConnection()).thenThrow(new com.alibaba.druid.pool.DataSourceClosedException("dataSource already closed"));
        Object closedHolder = replacePool(13L, closedPool, TooManyConnectionsDriver.MESSAGE);
        ServiceException closedEx = assertServiceExceptionCode(() -> query(13L, config(), sql("select 1")), AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertTrue(closedEx.getMessage().contains(TooManyConnectionsDriver.MESSAGE), closedEx.getMessage());
        assertEquals(TooManyConnectionsDriver.MESSAGE, failureRef(closedHolder).get());
    }

    @Test
    public void testQuery_poolClosedWithoutRecordedCause_reportsDruidError() throws Exception {
        // 準備引數：池被關閉但沒有記錄原因（例如資料來源修改、刪除時銷燬）
        DruidDataSource pool = mock(DruidDataSource.class);
        when(pool.getConnection()).thenThrow(new com.alibaba.druid.pool.DataSourceClosedException("dataSource already closed"));
        Object holder = replacePool(14L, pool, null);

        // 呼叫，並斷言異常：報 Druid 的原異常，不翻譯成別的文案，也不當作原因記下
        ServiceException ex = assertServiceExceptionCode(() -> query(14L, config(), sql("select 1")), AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertTrue(ex.getMessage().contains("dataSource already closed"), ex.getMessage());
        assertNull(failureRef(holder).get());
    }

    @Test
    public void testQuery_concurrentRealFailures_keepFirstCause() throws Exception {
        // 準備引數：已記下先失敗請求的原因，本請求取連線遇到另一個實質錯誤（池仍未關閉）
        DruidDataSource pool = mock(DruidDataSource.class);
        when(pool.getConnection()).thenThrow(new SQLException("Access denied"));
        when(pool.isClosed()).thenReturn(false);
        Object holder = replacePool(15L, pool, TooManyConnectionsDriver.MESSAGE);

        // 呼叫，並斷言異常：本請求報自己的原因
        ServiceException ex = assertServiceExceptionCode(() -> query(15L, config(), sql("select 1")), AJ_DATA_SOURCE_CONNECTION_FAILED);
        assertTrue(ex.getMessage().contains("Access denied"), ex.getMessage());
        // 斷言：池上保留先記的原因
        assertEquals(TooManyConnectionsDriver.MESSAGE, failureRef(holder).get());
        assertFalse(manager.hasPool(15L));
    }

    @Test
    public void testQuery_sqlServerModifyStatement_rejectedBeforeExecute() throws SQLException {
        // 準備引數：SQL Server 型別（用 H2 當目標庫，拒絕失效時語句會真的執行），以及通用 jdbc 型別填 jdbc:sqlserver: 連線串
        JSONObject sqlServer = new JSONObject();
        sqlServer.put("driverName", H2_DRIVER);
        sqlServer.put("jdbcUrl", url);
        sqlServer.put("username", "sa");
        sqlServer.put("password", "");
        JSONObject generic = new JSONObject();
        generic.putAll(sqlServer);
        generic.put("jdbcUrl", "jdbc:sqlserver://127.0.0.1:1;databaseName=qa");

        // 呼叫，並斷言異常：增刪改執行前拒絕，提示只支援查詢
        for (String statement : Arrays.asList("delete from t_user where id = 1", "update t_user set age = 1",
                "insert into t_user values (9, 'x', 1)", "drop table t_user",
                "select id into t_copy from t_user union select 9")) {
            AjDataSourceQuery query = new AjDataSourceQuery().setQuery(statement);
            ServiceException ex = assertServiceExceptionCode(() -> manager.query(10L, AjDataSourceTypeEnum.SQL_SERVER, sqlServer, query),
                    AJ_DATA_SOURCE_EXECUTE_FAILED);
            assertTrue(ex.getMessage().contains(AjJdbcManager.QUERY_ONLY_MESSAGE), ex.getMessage());
            // 通用 jdbc 型別：同樣在連線之前拒絕，不是連線失敗
            assertServiceExceptionCode(() -> manager.query(11L, AjDataSourceTypeEnum.JDBC, generic, query), AJ_DATA_SOURCE_EXECUTE_FAILED);
        }
        // 斷言：沒有建池，資料未被修改
        assertFalse(manager.hasPool(10L));
        assertFalse(manager.hasPool(11L));
        try (Statement statement = keeper.createStatement(); ResultSet rs = statement.executeQuery("select count(*), sum(age) from t_user")) {
            assertTrue(rs.next());
            assertEquals(4, rs.getInt(1));
            assertEquals(80, rs.getInt(2));
        }
        // 斷言：查詢照常執行
        PageResult<JSONObject> result = manager.query(10L, AjDataSourceTypeEnum.SQL_SERVER, sqlServer,
                new AjDataSourceQuery().setQuery("select count(*) as c from t_user"));
        assertEquals(4, result.getList().get(0).getIntValue("C"));
        // 斷言：普通集合查詢照常執行
        PageResult<JSONObject> union = manager.query(10L, AjDataSourceTypeEnum.SQL_SERVER, sqlServer,
                new AjDataSourceQuery().setQuery("select id from t_user where id = 1 union all select id from t_user where id = 2"));
        assertEquals(2, union.getList().size());
    }

    @Test
    public void testQuery_wrongPassword_connectionFailed() {
        // 準備引數：口令錯誤
        AjJdbcConnectionConfig config = new AjJdbcConnectionConfig("jdbc", H2_DRIVER, url, "sa", "wrong");

        // 呼叫，並斷言異常：連線失敗
        assertServiceExceptionCode(() -> query(6L, config, sql("select 1")), AJ_DATA_SOURCE_CONNECTION_FAILED);
        // 斷言：不留下連線池
        assertFalse(manager.hasPool(6L));
    }

    @Test
    public void testQuery_blankUrl_noPoolCreated() {
        // 準備引數：連線串為空白
        AjJdbcConnectionConfig config = new AjJdbcConnectionConfig("jdbc", H2_DRIVER, " ", "sa", "");

        // 呼叫，並斷言異常：缺少必填引數
        assertServiceExceptionCode(() -> query(7L, config, sql("select 1")), AJ_PARAM_REQUIRED);

        // 斷言：沒有建立連線池
        assertFalse(manager.hasPool(7L));
    }

    @Test
    public void testQuery_driverNotInstalled() {
        // 準備引數：驅動類不存在
        AjJdbcConnectionConfig config = new AjJdbcConnectionConfig("jdbc", "com.nope.NoDriver", url, "sa", "");

        // 呼叫，並斷言異常：連線失敗
        ServiceException ex = assertServiceExceptionCode(() -> query(8L, config, sql("select 1")), AJ_DATA_SOURCE_CONNECTION_FAILED);

        // 斷言：提示未安裝驅動，不留下連線池
        assertTrue(ex.getMessage().contains("未安裝驅動 com.nope.NoDriver"), ex.getMessage());
        assertFalse(manager.hasPool(8L));
    }

    @Test
    public void testQuery_driverClassNotADriver() {
        // 準備引數：驅動類存在，但不是 JDBC 驅動
        AjJdbcConnectionConfig config = new AjJdbcConnectionConfig("jdbc", "java.lang.StringBuilder", url, "sa", "");

        // 呼叫，並斷言異常：連線失敗
        ServiceException ex = assertServiceExceptionCode(() -> query(8L, config, sql("select 1")), AJ_DATA_SOURCE_CONNECTION_FAILED);

        // 斷言：提示無法載入驅動
        assertTrue(ex.getMessage().contains("無法載入"), ex.getMessage());
    }

    // ========== 連線池 ==========

    @Test
    public void testPool_reusedForSameConfig() {
        // 呼叫：多次查詢同一個資料來源（含內容相同的新配置物件）
        query(1L, config(), sql("select 1"));
        DruidDataSource first = poolOf(1L);
        query(1L, config(), sql("select 1"));
        // 內容相同的另一個配置物件也複用
        query(1L, config(), sql("select 2"));

        // 斷言：始終複用同一個池，查詢結束後連線已歸還
        assertNotNull(first);
        assertSame(first, poolOf(1L));
        assertFalse(first.isClosed());
        assertEquals(0, first.getActiveCount(), "查詢結束後連線已歸還");
    }

    @Test
    public void testPool_perDataSourceId() {
        // 呼叫：兩個資料來源各查詢一次
        query(1L, config(), sql("select 1"));
        query(2L, config(), sql("select 1"));

        // 斷言：每個資料來源有各自獨立的池
        assertNotSame(poolOf(1L), poolOf(2L));
    }

    @Test
    public void testPool_replacedWhenFingerprintChanges() throws SQLException {
        // 呼叫：先查詢建池，記錄舊池
        query(1L, config(), sql("select 1"));
        DruidDataSource old = poolOf(1L);

        // 連線串變化（例如其他節點修改了資料來源）：換新池，舊池關閉
        String url2 = "jdbc:h2:mem:ajjdbc_other_" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1";
        try (Connection other = DriverManager.getConnection(url2, "sa", "")) {
            query(1L, new AjJdbcConnectionConfig("jdbc", H2_DRIVER, url2, "sa", ""), sql("select 1"));
            DruidDataSource replaced = poolOf(1L);
            // 斷言：換成新池，舊池已關閉
            assertNotSame(old, replaced);
            assertTrue(old.isClosed());
            assertFalse(replaced.isClosed());
        }
    }

    @Test
    public void testPool_replacedWhenCredentialChanges() {
        // 呼叫：先查詢建池，記錄舊池
        query(1L, config(), sql("select 1"));
        DruidDataSource old = poolOf(1L);

        // 口令變化：換池；新口令錯誤則連線失敗，且不留下池
        assertServiceExceptionCode(() -> query(1L,
                new AjJdbcConnectionConfig("jdbc", H2_DRIVER, url, "sa", "changed"), sql("select 1")), AJ_DATA_SOURCE_CONNECTION_FAILED);

        // 斷言：舊池已關閉，且失敗後不留下新池
        assertTrue(old.isClosed());
        assertFalse(manager.hasPool(1L));
    }

    @Test
    public void testRemovePool_destroysPool() {
        // 呼叫：先查詢建池
        query(1L, config(), sql("select 1"));
        DruidDataSource pool = poolOf(1L);
        assertTrue(manager.hasPool(1L));

        // 呼叫：移除連線池
        manager.removePool(1L);

        // 斷言：池已被移除並銷燬
        assertFalse(manager.hasPool(1L));
        assertTrue(pool.isClosed());
        // 之後再查會新建池
        query(1L, config(), sql("select 1"));
        assertNotSame(pool, poolOf(1L));
        // 空編號、不存在的編號不報錯
        assertDoesNotThrow(() -> manager.removePool(null));
        assertDoesNotThrow(() -> manager.removePool(999L));
    }

    @Test
    public void testPoolSettings() {
        // 呼叫：先查詢建池
        query(1L, config(), sql("select 1"));
        DruidDataSource pool = poolOf(1L);

        // 斷言：連線池的名稱與各項引數同 AJ-Report
        assertEquals("aj-report-1", pool.getName());
        // 同 AJ-Report 的 spring.druid：初始、最小空閒 50，最多 100，取連線等待 5 秒；建立物理連線的超時仍是 10 秒
        assertEquals(50, pool.getInitialSize());
        assertEquals(50, pool.getMinIdle());
        assertEquals(100, pool.getMaxActive());
        assertEquals(5000, pool.getMaxWait());
        assertEquals(AjJdbcManager.CONNECT_TIMEOUT_MS, pool.getConnectTimeout());
        assertEquals(50, pool.getCreateCount(), "首次取連線時建立 initialSize 個連線");
        assertEquals(50, pool.getPoolingCount());
        // 同 AJ-Report：預設不設只讀、讀超時；空閒檢測語句 select 1
        assertNull(pool.getDefaultReadOnly());
        assertEquals(0, pool.getSocketTimeout());
        // 與 AJ-Report 不同：借出時檢測，斷線恢復後不會逐個取到失效連線
        assertTrue(pool.isTestOnBorrow());
        assertTrue(pool.isTestWhileIdle());
        assertEquals("select 1", pool.getValidationQuery());
        assertEquals(60_000, pool.getTimeBetweenEvictionRunsMillis());
        assertEquals(300_000, pool.getMinEvictableIdleTimeMillis());
    }

    @Test
    public void testBuildValidationQuery_oracleAddsFromDual() {
        // 呼叫，並斷言：Oracle 驅動的檢測語句加 FROM DUAL，其他驅動為 select 1
        assertEquals("select 1 FROM DUAL", AjJdbcManager.buildValidationQuery("oracle.jdbc.driver.OracleDriver"));
        assertEquals("select 1", AjJdbcManager.buildValidationQuery("com.mysql.cj.jdbc.Driver"));
        assertEquals("select 1", AjJdbcManager.buildValidationQuery("dm.jdbc.driver.DmDriver"));
    }

    @Test
    public void testSapHana_validationQueryAndDefaultDriver() throws Exception {
        // 呼叫，並斷言：SAP HANA 驅動的檢測語句用 FROM DUMMY（HANA 的 SELECT 必須帶 FROM）
        assertEquals("SELECT 1 FROM DUMMY", AjJdbcManager.buildValidationQuery("com.sap.db.jdbc.Driver"));
        // 斷言：列舉預設的驅動類、連線串與類路徑上的 ngdbc 驅動一致（只驗證驅動接受連線串，不連線資料庫）
        AjDataSourceTypeEnum type = AjDataSourceTypeEnum.SAP_HANA;
        Driver driver = (Driver) Class.forName(type.getFormItems().get(0).getValue()).getDeclaredConstructor().newInstance();
        assertTrue(driver.acceptsURL(type.getFormItems().get(1).getValue()));
    }

    @Test
    public void testPoolFilters_statAndWallMounted_queriesCounted() {
        // 呼叫：執行兩條字面量不同的查詢，取出連線池
        query(1L, config(), sql("select name from t_user where id = 1"));
        query(1L, config(), sql("select name from t_user where id = 2"));
        DruidDataSource pool = poolOf(1L);

        // 過濾器：stat（合併 SQL、慢 SQL 500 毫秒）、wall，同 AJ-Report 的 spring.druid.filters=stat,wall
        List<Filter> filters = pool.getProxyFilters();
        assertEquals(2, filters.size());
        StatFilter statFilter = (StatFilter) filters.get(0);
        assertTrue(statFilter.isMergeSql());
        assertEquals(500, statFilter.getSlowSqlMillis());
        assertInstanceOf(WallFilter.class, filters.get(1));
        assertEquals("h2", ((WallFilter) filters.get(1)).getDbType());
        // 查詢統計：字面量不同的兩條 SQL 合併為一條，執行 2 次
        JdbcSqlStat sqlStat = pool.getDataSourceStat().getSqlStatMap().values().stream()
                .filter(stat -> stat.getSql().toLowerCase().contains("from t_user")).findFirst().orElse(null);
        assertNotNull(sqlStat, String.valueOf(pool.getDataSourceStat().getSqlStatMap().keySet()));
        assertTrue(sqlStat.getSql().contains("?"), sqlStat.getSql());
        assertEquals(2, sqlStat.getExecuteCount());
        assertTrue(((WallFilter) filters.get(1)).getProvider().getCheckCount() >= 2, "wall 檢查過兩條查詢");
    }

    @Test
    public void testPoolFilters_wallRejectsMultiStatement_poolKept() {
        // 呼叫，並斷言異常：多語句被 WallFilter 攔下
        ServiceException ex = assertServiceExceptionCode(() -> query(1L, config(), sql("select * from t_user; delete from t_user")), AJ_DATA_SOURCE_EXECUTE_FAILED);

        // 返回固定文案：不帶 Druid 的原始訊息、SQL、版本號（分享頁匿名可見），詳情只記服務端日誌
        assertTrue(ex.getMessage().contains(AjJdbcManager.WALL_VIOLATION_MESSAGE), ex.getMessage());
        assertFalse(ex.getMessage().contains("sql injection violation"), ex.getMessage());
        assertFalse(ex.getMessage().contains("t_user"), ex.getMessage());
        assertFalse(ex.getMessage().contains("druid"), ex.getMessage());
        assertTrue(manager.hasPool(1L));
        // 沒有執行刪除；正常查詢照常
        assertEquals(4, query(1L, config(), sql("select * from t_user")).size());
    }

    @Test
    public void testBuildFilters_wallByDialect() {
        // Druid 支援 wall 的方言：stat + wall
        for (String jdbcUrl : Arrays.asList("jdbc:mysql://127.0.0.1:3306/db", "jdbc:oracle:thin:@//127.0.0.1:1521/orcl",
                "jdbc:sqlserver://127.0.0.1:1433;DatabaseName=db", "jdbc:postgresql://127.0.0.1:5432/db",
                "jdbc:opengauss://127.0.0.1:5432/db", "jdbc:h2:mem:x")) {
            List<Filter> filters = buildFilters(jdbcUrl);
            assertEquals(2, filters.size(), jdbcUrl);
            assertInstanceOf(StatFilter.class, filters.get(0));
            assertInstanceOf(WallFilter.class, filters.get(1));
        }
        // Druid 不支援 wall 的方言：只掛 stat，不因 dbType not support 無法取數
        for (String jdbcUrl : Arrays.asList("jdbc:dm://127.0.0.1:5236", "jdbc:kingbase8://127.0.0.1:54321/test",
                "jdbc:impala://127.0.0.1:21050/ods")) {
            List<Filter> filters = buildFilters(jdbcUrl);
            assertEquals(1, filters.size(), jdbcUrl);
            assertInstanceOf(StatFilter.class, filters.get(0));
        }
    }

    private static List<Filter> buildFilters(String jdbcUrl) {
        DruidDataSource dataSource = new DruidDataSource();
        try {
            dataSource.setUrl(jdbcUrl);
            return AjJdbcManager.buildFilters(dataSource);
        } finally {
            dataSource.close();
        }
    }

    @Test
    public void testQuery_poolExhausted_waitsThenFails_poolKept() throws SQLException {
        // 呼叫：先查詢建池
        query(1L, config(), sql("select 1"));
        DruidDataSource pool = poolOf(1L);
        // 佔滿 100 個連線
        List<Connection> held = new ArrayList<>();
        try {
            for (int i = 0; i < AjJdbcManager.POOL_MAX_ACTIVE; i++) {
                held.add(pool.getConnection());
            }

            // 呼叫：連線被佔滿後再查詢，並記錄等待時間
            long start = System.currentTimeMillis();
            ServiceException ex = assertServiceExceptionCode(() -> query(1L, config(), sql("select * from t_user where name = 'secret'")), AJ_DATA_SOURCE_CONNECTION_FAILED);
            long waited = System.currentTimeMillis() - start;

            // 等待 maxWait（5 秒）後失敗；池保留、未關閉，錯誤資訊不帶執行中的 SQL
            assertTrue(waited >= 4500 && waited < 9000, "等待毫秒數：" + waited);
            assertTrue(ex.getMessage().contains("連線池繁忙"), ex.getMessage());
            assertFalse(ex.getMessage().contains("t_user"), ex.getMessage());
            assertSame(pool, poolOf(1L));
            assertFalse(pool.isClosed());
        } finally {
            for (Connection connection : held) {
                connection.close();
            }
        }
        // 連線歸還後照常查詢
        assertEquals(4, query(1L, config(), sql("select * from t_user")).size());
    }

    @Test
    public void testPoolSettings_readOnlyAndTimeoutConfigured() {
        // 準備引數：開啟只讀，查詢超時設為 5 秒
        properties.getSql().setReadOnly(true);
        properties.getSql().setQueryTimeoutSeconds(5);
        // 呼叫：先查詢建池
        query(1L, config(), sql("select 1"));
        DruidDataSource pool = poolOf(1L);

        // 斷言：預設只讀，socket 超時為 35 秒
        assertEquals(Boolean.TRUE, pool.getDefaultReadOnly());
        assertEquals(35_000, pool.getSocketTimeout());
        // 只讀模式結束後回滾、恢復自動提交，連線可繼續使用
        assertEquals(1, query(1L, config(), sql("select 1")).size());
        assertEquals(0, pool.getActiveCount());
    }

    @Test
    public void testQuery_defaultsLikeAj_noRowLimit() {
        // 預設不限行數（舊預設 10000）
        assertEquals(20000, query(1L, config(), sql("select x from system_range(1, 20000)")).size());
    }

    @Test
    public void testDestroy_closesAllPools() {
        // 呼叫：對兩個資料來源各查詢一次，建兩個池
        query(1L, config(), sql("select 1"));
        query(2L, config(), sql("select 1"));
        DruidDataSource p1 = poolOf(1L);
        DruidDataSource p2 = poolOf(2L);

        // 呼叫：銷燬管理器
        manager.destroy();

        // 斷言：所有池都已關閉
        assertTrue(p1.isClosed());
        assertTrue(p2.isClosed());
        assertFalse(manager.hasPool(1L));
    }

    // ========== 測試連線 ==========

    @Test
    public void testTestConnection_success() {
        // 呼叫，並斷言：測試連線成功
        assertDoesNotThrow(() -> manager.testConnection(config()));
        // 非池化：不會產生連線池
        assertFalse(manager.hasPool(1L));
    }

    @Test
    public void testTestConnection_wrongCredential() {
        // 呼叫，並斷言異常：口令錯誤
        ServiceException ex = assertServiceExceptionCode(() -> manager.testConnection(new AjJdbcConnectionConfig("jdbc", H2_DRIVER, url, "sa", "wrong")), AJ_DATA_SOURCE_CONNECTION_FAILED);

        // 斷言：錯誤資訊不洩露口令
        assertFalse(ex.getMessage().contains("wrong") && ex.getMessage().contains("password=wrong"));
    }

    @Test
    public void testTestConnection_unreachable() {
        // 呼叫，並斷言異常：地址連不上
        assertServiceExceptionCode(() -> manager.testConnection(
                new AjJdbcConnectionConfig("jdbc", H2_DRIVER, "jdbc:h2:tcp://127.0.0.1:1/nodb", "sa", "")), AJ_DATA_SOURCE_CONNECTION_FAILED);
    }

    @Test
    public void testTestConnection_driverNotInstalled() {
        // 呼叫，並斷言異常：驅動未安裝
        ServiceException ex = assertServiceExceptionCode(() -> manager.testConnection(new AjJdbcConnectionConfig("jdbc", "com.nope.NoDriver", url, "sa", "")), AJ_DATA_SOURCE_CONNECTION_FAILED);

        // 斷言：提示未安裝驅動
        assertTrue(ex.getMessage().contains("未安裝驅動"), ex.getMessage());
    }

    @Test
    public void testTestConnection_driverRejectsUrl() {
        // 準備引數
        // H2 驅動不認識 mysql 字首：connect 返回 null
        AjJdbcConnectionConfig config = new AjJdbcConnectionConfig("jdbc", H2_DRIVER, "jdbc:mysql://127.0.0.1/x", "sa", "");

        // 呼叫，並斷言異常
        ServiceException ex = assertServiceExceptionCode(() -> manager.testConnection(config), AJ_DATA_SOURCE_CONNECTION_FAILED);

        // 斷言：提示驅動不接受該連線串
        assertTrue(ex.getMessage().contains("驅動不接受該連線串"), ex.getMessage());
    }

    @Test
    public void testTestConnection_blankUrl() {
        // 呼叫，並斷言異常：連線串為空
        assertServiceExceptionCode(() -> manager.testConnection(new AjJdbcConnectionConfig("jdbc", H2_DRIVER, null, "sa", "")), AJ_PARAM_REQUIRED);
    }

    /**
     * 併發探測驅動：connect 時等另一個連線也進來，證明測試連線確實是併發執行的
     */
    public static class ConcurrencyProbeDriver implements java.sql.Driver {

        static volatile java.util.concurrent.CountDownLatch latch;

        @Override
        public Connection connect(String url, java.util.Properties info) throws SQLException {
            latch.countDown();
            try {
                if (!latch.await(3, java.util.concurrent.TimeUnit.SECONDS)) {
                    throw new SQLException("沒有併發的連線請求");
                }
            } catch (InterruptedException ex) {
                throw new SQLException("interrupted");
            }
            return null; // 不返回連線；用 isValid 之前的空檢查觸發異常，這裡用「驅動不接受」代替
        }

        @Override
        public boolean acceptsURL(String url) {
            return true;
        }

        @Override
        public java.sql.DriverPropertyInfo[] getPropertyInfo(String url, java.util.Properties info) {
            return new java.sql.DriverPropertyInfo[0];
        }

        @Override
        public int getMajorVersion() {
            return 1;
        }

        @Override
        public int getMinorVersion() {
            return 0;
        }

        @Override
        public boolean jdbcCompliant() {
            return false;
        }

        @Override
        public java.util.logging.Logger getParentLogger() {
            return java.util.logging.Logger.getGlobal();
        }

    }

    @Test
    public void testTestConnection_runsConcurrently() throws Exception {
        // 準備引數
        // 兩個測試連線同時發起：都能進到驅動裡（執行緒池不是隻有一個工作執行緒）
        ConcurrencyProbeDriver.latch = new java.util.concurrent.CountDownLatch(2);
        AjJdbcConnectionConfig config = new AjJdbcConnectionConfig("jdbc", ConcurrencyProbeDriver.class.getName(), url, "sa", "");
        java.util.concurrent.ExecutorService callers = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            // 呼叫：兩個執行緒同時發起測試連線
            List<java.util.concurrent.Future<String>> futures = new java.util.ArrayList<>();
            for (int i = 0; i < 2; i++) {
                futures.add(callers.submit(() -> {
                    try {
                        manager.testConnection(config);
                        return "ok";
                    } catch (ServiceException ex) {
                        return ex.getMessage();
                    }
                }));
            }
            // 斷言：兩個請求都進到驅動裡，說明是併發執行的
            for (java.util.concurrent.Future<String> future : futures) {
                // 驅動返回 null：「驅動不接受該連線串」；如果不是併發，則會是「沒有併發的連線請求」
                String message = future.get(20, java.util.concurrent.TimeUnit.SECONDS);
                assertTrue(message.contains("驅動不接受該連線串"), message);
            }
        } finally {
            callers.shutdownNow();
        }
    }

    // ========== 工具 ==========

    @Test
    public void testBrief() {
        // 呼叫，並斷言：取最內層異常資訊並去掉換行，無資訊取類名，null 返回「未知錯誤」，超長截斷
        assertEquals("root cause", AjJdbcManager.brief(new RuntimeException("outer", new SQLException("middle", new IllegalStateException("root\n  cause")))));
        assertEquals("IllegalStateException", AjJdbcManager.brief(new IllegalStateException()));
        assertEquals("未知錯誤", AjJdbcManager.brief(null));
        String longText = AjJdbcManager.brief(new RuntimeException(StrUtil.repeat('x', 1000)));
        assertEquals(303, longText.length()); // 300 個字元 + 省略號
        assertTrue(longText.endsWith("..."));
    }

    @Test
    public void testConnectionConfig_toStringHidesSecrets() {
        // 準備引數
        AjJdbcConnectionConfig config = new AjJdbcConnectionConfig("mysql", "com.mysql.cj.jdbc.Driver", "jdbc:mysql://h/db?x=1", "root", "s3cr3t");

        // 呼叫
        String text = config.toString();

        // 斷言：不含口令、使用者名稱與連線串，仍含資料庫型別
        assertFalse(text.contains("s3cr3t"));
        assertFalse(text.contains("root"));
        assertFalse(text.contains("jdbc:mysql://h"));
        assertTrue(text.contains("mysql"));
    }

    // ========== dealResult：日期時間轉成與 AJ-Report 介面輸出一致的字串 ==========

    @Test
    public void testDealResult_null() {
        // 呼叫，並斷言：null 返回 null
        assertNull(AjJdbcManager.dealResult(null));
    }

    @Test
    public void testDealResult_sqlDateAndTime() {
        // 呼叫，並斷言：java.sql.Date、Time 轉成日期、時間字串
        assertEquals("2026-11-01", AjJdbcManager.dealResult(java.sql.Date.valueOf("2026-11-01")));
        assertEquals("09:12:00", AjJdbcManager.dealResult(java.sql.Time.valueOf("09:12:00")));
    }

    @Test
    public void testDealResult_timestampAndUtilDate_gmt8InAnyJvmZone() {
        // 準備引數
        // 同一絕對時刻 2024-02-29 05:06:07 UTC：同 AJ-Report 的 Jackson time-zone: GMT+8，UTC、上海兩種 JVM 時區下都輸出 13:06:07
        long epochMillis = Instant.parse("2024-02-29T05:06:07.123Z").toEpochMilli();
        TimeZone original = TimeZone.getDefault();
        try {
            // 呼叫，並斷言：JVM 時區為 UTC、上海時，Timestamp 和 Date 都按 GMT+8 輸出
            for (String zone : new String[]{"UTC", "Asia/Shanghai"}) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone));
                assertEquals("2024-02-29 13:06:07", AjJdbcManager.dealResult(new Timestamp(epochMillis)), zone);
                assertEquals("2024-02-29 13:06:07", AjJdbcManager.dealResult(new Date(epochMillis)), zone);
            }
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    public void testDealResult_javaTime() {
        // 呼叫，並斷言
        // 秒為 0 時也要輸出秒，與 Jackson 的 ISO 輸出一致
        assertEquals("2026-11-01T09:12:00", AjJdbcManager.dealResult(LocalDateTime.of(2026, 11, 1, 9, 12, 0)));
        assertEquals("2026-11-01", AjJdbcManager.dealResult(LocalDate.of(2026, 11, 1)));
        assertEquals("09:12:00", AjJdbcManager.dealResult(LocalTime.of(9, 12, 0)));
        assertEquals("2026-11-01T09:12:00+08:00",
                AjJdbcManager.dealResult(OffsetDateTime.of(2026, 11, 1, 9, 12, 0, 0, ZoneOffset.ofHours(8))));
    }

    @Test
    public void testDealResult_otherTypesUnchanged() {
        // 準備引數
        BigDecimal amount = new BigDecimal("20997.00");
        // 呼叫，並斷言：BigDecimal、字串、數字原樣返回
        assertSame(amount, AjJdbcManager.dealResult(amount));
        assertEquals("華東", AjJdbcManager.dealResult("華東"));
        assertEquals(3, AjJdbcManager.dealResult(3));
    }

    @Test
    public void testReadRows_oracleTimestampWithTimeZone() throws SQLException {
        // 準備引數：Oracle 官方驅動的 TIMESTAMP WITH TIME ZONE（-101）、WITH LOCAL TIME ZONE（-102）列，及普通列。
        // JDBC Mock 模擬驅動的列型別，未連線真實 Oracle
        ResultSet rs = mock(ResultSet.class);
        ResultSetMetaData metaData = mock(ResultSetMetaData.class);
        when(rs.getMetaData()).thenReturn(metaData);
        when(metaData.getColumnCount()).thenReturn(3);
        when(metaData.getColumnLabel(1)).thenReturn("TZ");
        when(metaData.getColumnLabel(2)).thenReturn("LTZ");
        when(metaData.getColumnLabel(3)).thenReturn("NAME");
        when(metaData.getColumnType(1)).thenReturn(AjJdbcManager.ORACLE_TIMESTAMPTZ);
        when(metaData.getColumnType(2)).thenReturn(AjJdbcManager.ORACLE_TIMESTAMPLTZ);
        when(metaData.getColumnType(3)).thenReturn(Types.VARCHAR);
        when(rs.findColumn("TZ")).thenReturn(1);
        when(rs.findColumn("LTZ")).thenReturn(2);
        when(rs.findColumn("NAME")).thenReturn(3);
        when(rs.next()).thenReturn(true, false);
        Timestamp time = Timestamp.from(Instant.parse("2024-02-29T05:06:07Z"));
        when(rs.getTimestamp(1)).thenReturn(time);
        when(rs.getTimestamp(2)).thenReturn(time);
        when(rs.getObject("NAME")).thenReturn("華東");

        // 呼叫
        List<JSONObject> rows = AjJdbcManager.readRows(rs, 0);

        // 斷言：帶時區的列改用 getTimestamp，按 GMT+8 格式化；不取驅動物件
        assertEquals("2024-02-29 13:06:07", rows.get(0).get("TZ"));
        assertEquals("2024-02-29 13:06:07", rows.get(0).get("LTZ"));
        assertEquals("華東", rows.get(0).get("NAME"));
        verify(rs, never()).getObject("TZ");
        verify(rs, never()).getObject("LTZ");
    }

    @Test
    public void testReadRows_duplicateLabelFirstColumnNotTimeZone() throws SQLException {
        // 準備引數：兩列同名 X，第一列是字串，第二列是 Oracle TIMESTAMP WITH TIME ZONE。JDBC Mock，未連線真實 Oracle
        ResultSet rs = mock(ResultSet.class);
        ResultSetMetaData metaData = mock(ResultSetMetaData.class);
        when(rs.getMetaData()).thenReturn(metaData);
        when(metaData.getColumnCount()).thenReturn(2);
        when(metaData.getColumnLabel(1)).thenReturn("X");
        when(metaData.getColumnLabel(2)).thenReturn("X");
        when(metaData.getColumnType(1)).thenReturn(Types.VARCHAR);
        when(metaData.getColumnType(2)).thenReturn(AjJdbcManager.ORACLE_TIMESTAMPTZ);
        when(rs.findColumn("X")).thenReturn(1);
        when(rs.next()).thenReturn(true, true, false);
        // 同名列按列名取值時，驅動在同一行裡都返回第一列的值；每行按列名取兩次
        when(rs.getObject("X")).thenReturn("華東", "華東", "華南", "華南");

        // 呼叫
        List<JSONObject> rows = AjJdbcManager.readRows(rs, 0);

        // 斷言：同源按列名取第一列的值；第一列不是時間，不對它呼叫 getTimestamp；列名只在讀行前定位一次
        assertEquals(2, rows.size());
        assertEquals("華東", rows.get(0).get("X"));
        assertEquals("華南", rows.get(1).get("X"));
        verify(rs, never()).getTimestamp(anyInt());
        verify(rs, never()).getTimestamp(anyString());
        verify(rs, times(2)).findColumn("X");
    }

    @Test
    public void testReadRows_withoutTimeZoneColumnNoFindColumn() throws SQLException {
        // 準備引數：普通列，其中一列列名為空
        ResultSet rs = mock(ResultSet.class);
        ResultSetMetaData metaData = mock(ResultSetMetaData.class);
        when(rs.getMetaData()).thenReturn(metaData);
        when(metaData.getColumnCount()).thenReturn(2);
        when(metaData.getColumnLabel(1)).thenReturn("NAME");
        when(metaData.getColumnLabel(2)).thenReturn("");
        when(metaData.getColumnType(1)).thenReturn(Types.VARCHAR);
        when(metaData.getColumnType(2)).thenReturn(Types.INTEGER);
        when(rs.next()).thenReturn(true, false);
        when(rs.getObject("NAME")).thenReturn("華東");
        when(rs.getObject(2)).thenReturn(7);

        // 呼叫
        List<JSONObject> rows = AjJdbcManager.readRows(rs, 0);

        // 斷言：按列名取值，列名為空時按序號；沒有帶時區的列時不定位列
        assertEquals("華東", rows.get(0).get("NAME"));
        assertEquals(7, rows.get(0).get(""));
        verify(rs, never()).findColumn(anyString());
    }

    @Test
    public void testReadRows_timeZoneWithEmptyLabel() throws SQLException {
        // 準備引數：Oracle TIMESTAMP WITH TIME ZONE 列，列名為空
        ResultSet rs = mock(ResultSet.class);
        ResultSetMetaData metaData = mock(ResultSetMetaData.class);
        when(rs.getMetaData()).thenReturn(metaData);
        when(metaData.getColumnCount()).thenReturn(1);
        when(metaData.getColumnLabel(1)).thenReturn("");
        when(metaData.getColumnType(1)).thenReturn(AjJdbcManager.ORACLE_TIMESTAMPTZ);
        when(rs.next()).thenReturn(true, false);
        when(rs.getTimestamp(1)).thenReturn(Timestamp.from(Instant.parse("2024-02-29T05:06:07Z")));

        // 呼叫
        List<JSONObject> rows = AjJdbcManager.readRows(rs, 0);

        // 斷言：列名為空時按序號取，不按列名定位
        assertEquals("2024-02-29 13:06:07", rows.get(0).get(""));
        verify(rs, never()).findColumn(anyString());
    }

    // ========== readRows：無時區的日期時間列按牆上時間輸出（上游跟進 UP-29、I8I9N3、IBWUCD） ==========

    /**
     * 模擬一列日期時間：列名、列型別、列型別名，列名定位到自身
     */
    private static ResultSet mockTemporalColumn(String label, int columnType, String typeName) throws SQLException {
        ResultSet rs = mock(ResultSet.class);
        ResultSetMetaData metaData = mock(ResultSetMetaData.class);
        when(rs.getMetaData()).thenReturn(metaData);
        when(metaData.getColumnCount()).thenReturn(1);
        when(metaData.getColumnLabel(1)).thenReturn(label);
        when(metaData.getColumnType(1)).thenReturn(columnType);
        // 不區分資料庫、不是特殊讀取方式時不取型別名、不定位列，寬鬆樁
        lenient().when(metaData.getColumnTypeName(1)).thenReturn(typeName);
        lenient().when(rs.findColumn(label)).thenReturn(1);
        when(rs.next()).thenReturn(true, false);
        return rs;
    }

    @Test
    public void testReadRows_sqlServerDatetime2_localDateTime() throws SQLException {
        // 準備引數：SQL Server datetime2，驅動 getObject(LocalDateTime) 返回牆上時間（真庫 mssql-jdbc 12.10 三個 JVM 時區一致）
        ResultSet rs = mockTemporalColumn("QA_DATETIME", Types.TIMESTAMP, "datetime2");
        when(rs.getObject(1, LocalDateTime.class)).thenReturn(LocalDateTime.of(2026, 11, 28, 9, 12, 34, 123_456_700));

        // 呼叫
        List<JSONObject> rows = AjJdbcManager.readRows(rs, 0, "jdbc:sqlserver://127.0.0.1:1433;databaseName=qa");

        // 斷言：原樣輸出到秒，同 Timestamp 原來的格式；不按 getObject 取 Timestamp
        assertEquals("2026-11-28 09:12:34", rows.get(0).get("QA_DATETIME"));
        verify(rs, never()).getObject("QA_DATETIME");
        verify(rs, never()).getTimestamp(anyInt());
    }

    @Test
    public void testReadRows_localDateTime_null() throws SQLException {
        // 準備引數：Oracle DATE 列為 NULL
        ResultSet rs = mockTemporalColumn("QA_DATE", Types.TIMESTAMP, "DATE");
        when(rs.getObject(1, LocalDateTime.class)).thenReturn(null);

        // 呼叫
        List<JSONObject> rows = AjJdbcManager.readRows(rs, 0, "jdbc:oracle:thin:@//127.0.0.1:1521/FREEPDB1");

        // 斷言
        assertTrue(rows.get(0).containsKey("QA_DATE"));
        assertNull(rows.get(0).get("QA_DATE"));
    }

    /**
     * 模擬驅動的 getTimestamp(int, Calendar)：按傳入日曆的時區把牆上時間解碼成 Timestamp（同 JDBC 合同），依次返回
     */
    private static Answer<Timestamp> decodeWithCalendar(LocalDateTime... values) {
        AtomicInteger next = new AtomicInteger();
        return invocation -> {
            LocalDateTime value = values[next.getAndIncrement()];
            Calendar calendar = (Calendar) ((Calendar) invocation.getArgument(1)).clone();
            calendar.clear();
            calendar.set(value.getYear(), value.getMonthValue() - 1, value.getDayOfMonth(),
                    value.getHour(), value.getMinute(), value.getSecond());
            return new Timestamp(calendar.getTimeInMillis());
        };
    }

    @Test
    public void testReadRows_localDateTime_legacyDriverFallback() throws SQLException {
        // 準備引數：PostgreSQL timestamp，兩行；舊驅動不支援 getObject(LocalDateTime)，退回按日曆 getTimestamp
        ResultSet rs = mockTemporalColumn("qa_ts", Types.TIMESTAMP, "timestamp");
        when(rs.next()).thenReturn(true, true, false);
        when(rs.getObject(1, LocalDateTime.class)).thenThrow(new java.sql.SQLFeatureNotSupportedException("legacy"));
        when(rs.getTimestamp(eq(1), any(Calendar.class))).thenAnswer(decodeWithCalendar(
                LocalDateTime.of(2026, 11, 28, 9, 12, 34), LocalDateTime.of(2026, 11, 29, 23, 0, 1)));

        // 呼叫
        List<JSONObject> rows = AjJdbcManager.readRows(rs, 0, "jdbc:postgresql://127.0.0.1:5432/qa");

        // 斷言：還原牆上時間；同一次讀取只嘗試一次 getObject(LocalDateTime)；不按 JVM 時區 getTimestamp
        assertEquals("2026-11-28 09:12:34", rows.get(0).get("qa_ts"));
        assertEquals("2026-11-29 23:00:01", rows.get(1).get("qa_ts"));
        verify(rs, times(1)).getObject(1, LocalDateTime.class);
        verify(rs, never()).getTimestamp(1);
    }

    @Test
    public void testReadRows_localDateTime_legacyDriverDstGap() throws SQLException {
        // 準備引數：JVM 時區為洛杉磯，SQL Server datetime2 的 2026-03-08 02:30:00 落在它夏令時跳過的時段；
        // 舊驅動未實現 getObject(int, Class)（sqljdbc4 拋 AbstractMethodError，真庫核對）
        TimeZone original = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
        try {
            ResultSet rs = mockTemporalColumn("QA_LA_DST_GAP", Types.TIMESTAMP, "datetime2");
            when(rs.getObject(1, LocalDateTime.class)).thenThrow(new AbstractMethodError("legacy"));
            when(rs.getTimestamp(eq(1), any(Calendar.class))).thenAnswer(decodeWithCalendar(LocalDateTime.of(2026, 3, 8, 2, 30)));

            // 呼叫
            List<JSONObject> rows = AjJdbcManager.readRows(rs, 0, "jdbc:sqlserver://127.0.0.1:1433");

            // 斷言：牆上時間不被順延；對照：按 JVM 時區解碼再 toLocalDateTime 會得到 03:30
            assertEquals("2026-03-08 02:30:00", rows.get(0).get("QA_LA_DST_GAP"));
            assertEquals(LocalDateTime.of(2026, 3, 8, 3, 30),
                    Timestamp.valueOf(LocalDateTime.of(2026, 3, 8, 2, 30)).toLocalDateTime());
            verify(rs, never()).getTimestamp(1);
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    public void testReadRows_oracleDateMappedToDate_dateOnly() throws SQLException {
        // 準備引數：Oracle 連線設了 mapDateToTimestamp=false，DATE 列報 Types.DATE、getObject 返回 java.sql.Date（ojdbc11 23）
        ResultSet rs = mockTemporalColumn("QA_DATE", Types.DATE, "DATE");
        ResultSetMetaData metaData = rs.getMetaData();
        when(rs.getObject("QA_DATE")).thenReturn(java.sql.Date.valueOf("2026-11-28"));

        // 呼叫
        List<JSONObject> rows = AjJdbcManager.readRows(rs, 0, "jdbc:oracle:thin:@//127.0.0.1:1521/FREEPDB1");

        // 斷言：仍只輸出日期；不取 LocalDateTime，也不查列型別名
        assertEquals("2026-11-28", rows.get(0).get("QA_DATE"));
        verify(rs, never()).getObject(anyInt(), eq(LocalDateTime.class));
        verify(metaData, never()).getColumnTypeName(anyInt());
    }

    @Test
    public void testReadRows_sqlServerDatetimeOffset_isoOffset() throws SQLException {
        // 準備引數：SQL Server datetimeoffset（-155），驅動 getObject(OffsetDateTime) 保留原偏移
        ResultSet rs = mockTemporalColumn("QA_OFFSET", AjJdbcManager.SQL_SERVER_DATETIMEOFFSET, "datetimeoffset");
        when(rs.getObject(1, OffsetDateTime.class)).thenReturn(OffsetDateTime.of(2026, 11, 28, 9, 12, 34, 0, ZoneOffset.ofHours(8)));

        // 呼叫
        List<JSONObject> rows = AjJdbcManager.readRows(rs, 0, "jdbc:sqlserver://127.0.0.1:1433");

        // 斷言：ISO 8601 帶原偏移，不輸出驅動物件 microsoft.sql.DateTimeOffset
        assertEquals("2026-11-28T09:12:34+08:00", rows.get(0).get("QA_OFFSET"));
        verify(rs, never()).getObject("QA_OFFSET");
    }

    @Test
    public void testReadRows_sqlServerDatetimeOffset_null() throws SQLException {
        // 準備引數：datetimeoffset 列為 NULL
        ResultSet rs = mockTemporalColumn("QA_OFFSET", AjJdbcManager.SQL_SERVER_DATETIMEOFFSET, "datetimeoffset");
        when(rs.getObject(1, OffsetDateTime.class)).thenReturn(null);

        // 呼叫
        List<JSONObject> rows = AjJdbcManager.readRows(rs, 0, "jdbc:sqlserver://127.0.0.1:1433");

        // 斷言
        assertTrue(rows.get(0).containsKey("QA_OFFSET"));
        assertNull(rows.get(0).get("QA_OFFSET"));
    }

    @Test
    public void testReadRows_sqlServerDatetimeOffset_legacyDriverFallback() throws SQLException {
        // 準備引數：舊驅動不支援 getObject(OffsetDateTime)：sqljdbc4 未實現 getObject(int, Class)（AbstractMethodError，真庫核對）、
        // 明確不支援、mssql-jdbc 不支援的轉換（12.x SQLState 22005、8.x 為 null，真庫核對）；兩行，退回按列名 getObject 取驅動物件
        Object driverObject = new Object(); // 代表 microsoft.sql.DateTimeOffset
        Throwable[] errors = {
                new AbstractMethodError("legacy"),
                new java.sql.SQLFeatureNotSupportedException("legacy"),
                new SQLException("The conversion from datetimeoffset to DATETIMEOFFSET is unsupported.", "22005"),
                new SQLException("不支援從 datetimeoffset 到 DATETIMEOFFSET 的轉換。", (String) null),
        };
        for (Throwable error : errors) {
            ResultSet rs = mockTemporalColumn("QA_OFFSET", AjJdbcManager.SQL_SERVER_DATETIMEOFFSET, "datetimeoffset");
            when(rs.next()).thenReturn(true, true, false);
            when(rs.getObject(1, OffsetDateTime.class)).thenThrow(error);
            when(rs.getObject("QA_OFFSET")).thenReturn(driverObject, (Object) null);

            // 呼叫
            List<JSONObject> rows = AjJdbcManager.readRows(rs, 0, "jdbc:sqlserver://127.0.0.1:1433");

            // 斷言：查詢不失敗，同改動前輸出驅動物件；同一次讀取只嘗試一次 getObject(OffsetDateTime)
            assertSame(driverObject, rows.get(0).get("QA_OFFSET"), error.toString());
            assertTrue(rows.get(1).containsKey("QA_OFFSET"));
            assertNull(rows.get(1).get("QA_OFFSET"));
            verify(rs, times(1)).getObject(1, OffsetDateTime.class);
        }
    }

    @Test
    public void testReadRows_sqlServerDatetimeOffset_ioErrorNotMasked() throws SQLException {
        // 準備引數：取 datetimeoffset 時連線中斷、超時，不是不支援轉換
        SQLException[] errors = {
                new SQLException("Connection reset", "08S01"),
                new SQLException("The query has timed out.", "HY008"),
                new java.sql.SQLRecoverableException("socket closed"),
        };
        for (SQLException error : errors) {
            ResultSet rs = mockTemporalColumn("QA_OFFSET", AjJdbcManager.SQL_SERVER_DATETIMEOFFSET, "datetimeoffset");
            when(rs.getObject(1, OffsetDateTime.class)).thenThrow(error);

            // 呼叫，並斷言：原樣丟擲，不退回 getObject
            SQLException ex = assertThrows(SQLException.class,
                    () -> AjJdbcManager.readRows(rs, 0, "jdbc:sqlserver://127.0.0.1:1433"));
            assertSame(error, ex);
            verify(rs, never()).getObject("QA_OFFSET");
        }
    }

    @Test
    public void testReadRows_instantAndOtherDatabasesUnchanged() throws SQLException {
        // 準備引數：同一絕對時刻 2024-02-29 05:06:07 UTC
        Timestamp instant = Timestamp.from(Instant.parse("2024-02-29T05:06:07Z"));
        // MySQL 的 TIMESTAMP（絕對時刻，型別名同為 TIMESTAMP）、PostgreSQL 的 timestamptz、人大金倉的 timestamp（未核對的資料庫）、
        // 不傳連線串時
        String[][] cases = {
                {"jdbc:mysql://127.0.0.1:3306/qa", "TIMESTAMP"},
                {"jdbc:postgresql://127.0.0.1:5432/qa", "timestamptz"},
                {"jdbc:kingbase8://127.0.0.1:54321/qa", "timestamp"},
                {null, "datetime2"},
        };
        for (String[] item : cases) {
            ResultSet rs = mockTemporalColumn("T", Types.TIMESTAMP, item[1]);
            when(rs.getObject("T")).thenReturn(instant);

            // 呼叫
            List<JSONObject> rows = AjJdbcManager.readRows(rs, 0, item[0]);

            // 斷言：仍按 GMT+8 輸出 Timestamp，不取 LocalDateTime
            assertEquals("2024-02-29 13:06:07", rows.get(0).get("T"), item[0] + " " + item[1]);
            verify(rs, never()).getObject(anyInt(), eq(LocalDateTime.class));
        }
    }

    @Test
    public void testReadRows_duplicateLabelFirstColumnNotLocalDateTime() throws SQLException {
        // 準備引數：兩列同名 X，第一列是字串，第二列是 SQL Server datetime2
        ResultSet rs = mock(ResultSet.class);
        ResultSetMetaData metaData = mock(ResultSetMetaData.class);
        when(rs.getMetaData()).thenReturn(metaData);
        when(metaData.getColumnCount()).thenReturn(2);
        when(metaData.getColumnLabel(1)).thenReturn("X");
        when(metaData.getColumnLabel(2)).thenReturn("X");
        when(metaData.getColumnType(1)).thenReturn(Types.NVARCHAR);
        when(metaData.getColumnType(2)).thenReturn(Types.TIMESTAMP);
        when(metaData.getColumnTypeName(2)).thenReturn("datetime2");
        when(rs.findColumn("X")).thenReturn(1);
        when(rs.next()).thenReturn(true, false);
        when(rs.getObject("X")).thenReturn("華東");

        // 呼叫
        List<JSONObject> rows = AjJdbcManager.readRows(rs, 0, "jdbc:sqlserver://127.0.0.1:1433");

        // 斷言：同源按列名取第一列的值，第一列不是時間；不是 Types.TIMESTAMP 的列不查型別名
        assertEquals("華東", rows.get(0).get("X"));
        verify(rs, never()).getObject(anyInt(), eq(LocalDateTime.class));
        verify(metaData, never()).getColumnTypeName(1);
    }

}
