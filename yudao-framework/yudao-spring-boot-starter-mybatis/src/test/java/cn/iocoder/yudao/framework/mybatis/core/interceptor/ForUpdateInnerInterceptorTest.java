package cn.iocoder.yudao.framework.mybatis.core.interceptor;

import cn.iocoder.yudao.framework.mybatis.core.injector.SelectForUpdateMethod;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.injector.methods.SelectList;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import lombok.Data;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.executor.statement.RoutingStatementHandler;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.RowBounds;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link ForUpdateInnerInterceptor} 的單元測試
 *
 * 使用 {@link SelectForUpdateMethod} 實際注入的 MappedStatement 生成 BoundSql，連線為樁物件
 *
 * @author 芋道原始碼
 */
public class ForUpdateInnerInterceptorTest {

    private static final String SQL_SERVER = "Microsoft SQL Server";
    private static final String MYSQL = "MySQL";
    private static final String ORACLE = "Oracle";

    private final ForUpdateInnerInterceptor interceptor = new ForUpdateInnerInterceptor();

    private MybatisConfiguration configuration;

    @BeforeEach
    public void setUp() {
        configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(LockMapper.class.getName());
        TableInfo tableInfo = TableInfoHelper.initTableInfo(assistant, LockDO.class);
        new SelectList().inject(assistant, LockMapper.class, LockDO.class, tableInfo);
        for (SelectForUpdateMethod.Kind kind : SelectForUpdateMethod.Kind.values()) {
            new SelectForUpdateMethod(kind).inject(assistant, LockMapper.class, LockDO.class, tableInfo);
        }
    }

    // ========== 內建查詢 ==========

    @Test
    public void testMappedStatement() {
        for (SelectForUpdateMethod.Kind kind : SelectForUpdateMethod.Kind.values()) {
            MappedStatement ms = getMappedStatement(kind.getMethod());
            // 斷言：SqlSource 標記、快取
            SelectForUpdateMethod.LockSqlSource sqlSource = assertInstanceOf(SelectForUpdateMethod.LockSqlSource.class, ms.getSqlSource());
            assertSame(kind, sqlSource.getKind());
            assertTrue(ms.isFlushCacheRequired());
            assertFalse(ms.isUseCache());
            // 斷言：加鎖查詢返回實體，主鍵查詢返回主鍵型別
            Class<?> resultType = ms.getResultMaps().get(0).getType();
            assertSame(kind == SelectForUpdateMethod.Kind.FIRST_IDS ? Long.class : LockDO.class, resultType);
        }
    }

    @Test
    public void testBoundSql() {
        // 準備引數：OR 條件
        LambdaQueryWrapper<LockDO> wrapper = new LambdaQueryWrapper<LockDO>()
                .eq(LockDO::getName, "a").or().eq(LockDO::getStatus, 1);

        // 呼叫、斷言：加鎖查詢，OR 條件整體加括號後，再限制主鍵與邏輯刪除；未設定排序時不排序
        String lock = normalize(getBoundSql(SelectForUpdateMethod.Kind.LOCK, wrapper, 1L).getSql());
        assertTrue(Pattern.compile("WHERE \\(\\s*\\(name = \\? OR status = \\?\\)\\s*\\) AND id = \\? AND deleted\\s*=\\s*0 FOR UPDATE$")
                .matcher(lock).find(), lock);
        assertFalse(lock.contains("ORDER BY"), lock);
        // 呼叫、斷言：加鎖查詢，不傳主鍵時不限制主鍵
        String lockWithoutId = normalize(getBoundSql(SelectForUpdateMethod.Kind.LOCK, wrapper, null).getSql());
        assertFalse(lockWithoutId.contains("id = ?"), lockWithoutId);
        // 呼叫、斷言：首行加鎖查詢，未設定排序時不排序
        String lockFirst = normalize(getBoundSql(SelectForUpdateMethod.Kind.LOCK_FIRST, wrapper, null).getSql());
        assertTrue(lockFirst.endsWith("AND deleted=0 LIMIT 1 FOR UPDATE"), lockFirst);
        assertFalse(lockFirst.contains("ORDER BY"), lockFirst);
        // 呼叫、斷言：主鍵查詢，未設定排序時按主鍵排序，不加鎖
        String firstIds = normalize(getBoundSql(SelectForUpdateMethod.Kind.FIRST_IDS, wrapper, null).getSql());
        assertTrue(firstIds.startsWith("SELECT id FROM infra_lock_demo"), firstIds);
        assertTrue(firstIds.endsWith("ORDER BY id"), firstIds);
        // 呼叫、斷言：設定排序時使用 Wrapper 的排序
        wrapper.orderByDesc(LockDO::getStatus);
        assertTrue(normalize(getBoundSql(SelectForUpdateMethod.Kind.LOCK, wrapper, null).getSql())
                .endsWith("ORDER BY status DESC FOR UPDATE"));
        assertTrue(normalize(getBoundSql(SelectForUpdateMethod.Kind.FIRST_IDS, wrapper, null).getSql())
                .endsWith("ORDER BY status DESC"));
    }

    // ========== 攔截 ==========

    @Test
    public void testBeforePrepare_notLockStatement() {
        // 準備引數：普通查詢，即使 SQL 包含 FOR UPDATE
        Map<String, Object> params = new HashMap<>();
        params.put("ew", new LambdaQueryWrapper<LockDO>().eq(LockDO::getName, "for update").last("FOR UPDATE"));
        MappedStatement ms = getMappedStatement("selectList");
        BoundSql boundSql = ms.getBoundSql(params);
        String sql = boundSql.getSql();
        Connection connection = mock(Connection.class);

        // 呼叫
        interceptor.beforePrepare(newHandler(ms, params, boundSql), connection, null);
        // 斷言：SQL 不變，不訪問連線
        assertSame(sql, boundSql.getSql());
        verifyNoInteractions(connection);
    }

    @Test
    public void testBeforePrepare_sqlServerLock() throws SQLException {
        // 準備引數
        BoundSql boundSql = beforePrepare(SelectForUpdateMethod.Kind.LOCK,
                new LambdaQueryWrapper<LockDO>().eq(LockDO::getName, "a").orderByAsc(LockDO::getId), 1L,
                mockConnection(SQL_SERVER, false, Connection.TRANSACTION_READ_COMMITTED));
        String original = getBoundSql(SelectForUpdateMethod.Kind.LOCK,
                new LambdaQueryWrapper<LockDO>().eq(LockDO::getName, "a").orderByAsc(LockDO::getId), 1L).getSql();

        // 斷言：刪除 FOR UPDATE，表之後增加提示
        assertEquals(normalize(original.replace("FROM infra_lock_demo", "FROM infra_lock_demo WITH (UPDLOCK, ROWLOCK)")
                .replace("FOR UPDATE", "")), normalize(boundSql.getSql()));
    }

    @Test
    public void testBeforePrepare_sqlServerLockFirst() throws SQLException {
        // 準備引數
        BoundSql boundSql = beforePrepare(SelectForUpdateMethod.Kind.LOCK_FIRST,
                new LambdaQueryWrapper<LockDO>().eq(LockDO::getName, "a").orderByAsc(LockDO::getId), null,
                mockConnection(SQL_SERVER, false, Connection.TRANSACTION_REPEATABLE_READ));
        String original = getBoundSql(SelectForUpdateMethod.Kind.LOCK_FIRST,
                new LambdaQueryWrapper<LockDO>().eq(LockDO::getName, "a").orderByAsc(LockDO::getId), null).getSql();

        // 斷言：LIMIT 1 改為 TOP (1)，刪除 FOR UPDATE，表之後增加提示
        assertEquals(normalize(original.replaceFirst("SELECT", "SELECT TOP (1)")
                .replace("FROM infra_lock_demo", "FROM infra_lock_demo WITH (UPDLOCK, ROWLOCK)")
                .replace("LIMIT 1 FOR UPDATE", "")), normalize(boundSql.getSql()));
    }

    @Test
    public void testBeforePrepare_sqlServerMarkerAfterCopy() throws SQLException {
        // 準備引數：與 MyBatis Plus Join 一樣，複製 MappedStatement 時保留同一個 SqlSource
        MappedStatement origin = getMappedStatement(SelectForUpdateMethod.Kind.LOCK.getMethod());
        MappedStatement ms = new MappedStatement.Builder(configuration, origin.getId(), origin.getSqlSource(),
                origin.getSqlCommandType()).resultMaps(origin.getResultMaps()).build();
        Map<String, Object> params = buildParams(new LambdaQueryWrapper<LockDO>().eq(LockDO::getName, "a"), null);
        BoundSql boundSql = ms.getBoundSql(params);

        // 呼叫
        interceptor.beforePrepare(newHandler(ms, params, boundSql),
                mockConnection(SQL_SERVER, false, Connection.TRANSACTION_READ_COMMITTED), null);
        // 斷言
        assertTrue(boundSql.getSql().contains("FROM infra_lock_demo WITH (UPDLOCK, ROWLOCK)"), boundSql.getSql());
        assertFalse(boundSql.getSql().contains("FOR UPDATE"), boundSql.getSql());
    }

    @Test
    public void testBeforePrepare_mysql() throws SQLException {
        LambdaQueryWrapper<LockDO> wrapper = new LambdaQueryWrapper<LockDO>().eq(LockDO::getName, "a");
        for (SelectForUpdateMethod.Kind kind : new SelectForUpdateMethod.Kind[]{
                SelectForUpdateMethod.Kind.LOCK, SelectForUpdateMethod.Kind.LOCK_FIRST}) {
            // 準備引數：MySQL 預設的 REPEATABLE READ
            Connection connection = mockConnection(MYSQL, false, Connection.TRANSACTION_REPEATABLE_READ);

            // 呼叫
            BoundSql boundSql = beforePrepare(kind, wrapper, null, connection);
            // 斷言：SQL 不變，不驗證隔離層級
            assertEquals(getBoundSql(kind, wrapper, null).getSql(), boundSql.getSql());
            verify(connection, never()).getTransactionIsolation();
        }
    }

    @Test
    public void testBeforePrepare_autoCommit() throws SQLException {
        LambdaQueryWrapper<LockDO> wrapper = new LambdaQueryWrapper<LockDO>().eq(LockDO::getName, "a");
        for (SelectForUpdateMethod.Kind kind : SelectForUpdateMethod.Kind.values()) {
            // 呼叫，並斷言異常
            IllegalStateException ex = assertThrows(IllegalStateException.class, () -> beforePrepare(kind, wrapper, null,
                    mockConnection(MYSQL, true, Connection.TRANSACTION_READ_COMMITTED)));
            assertTrue(ex.getMessage().contains("自動提交"));
        }
    }

    @Test
    public void testBeforePrepare_firstIds() throws SQLException {
        LambdaQueryWrapper<LockDO> wrapper = new LambdaQueryWrapper<LockDO>().eq(LockDO::getName, "a");

        // 呼叫，並斷言異常：非 READ COMMITTED
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> beforePrepare(SelectForUpdateMethod.Kind.FIRST_IDS,
                wrapper, null, mockConnection(ORACLE, false, Connection.TRANSACTION_SERIALIZABLE)));
        assertTrue(ex.getMessage().contains("READ COMMITTED"));
        // 呼叫：READ COMMITTED
        BoundSql boundSql = beforePrepare(SelectForUpdateMethod.Kind.FIRST_IDS, wrapper, null,
                mockConnection(ORACLE, false, Connection.TRANSACTION_READ_COMMITTED));
        // 斷言：SQL 不變
        assertEquals(getBoundSql(SelectForUpdateMethod.Kind.FIRST_IDS, wrapper, null).getSql(), boundSql.getSql());
    }

    @Test
    public void testBeforePrepare_oracle() throws SQLException {
        LambdaQueryWrapper<LockDO> wrapper = new LambdaQueryWrapper<LockDO>().eq(LockDO::getName, "a");

        // 呼叫：加鎖查詢，SQL 不變
        BoundSql boundSql = beforePrepare(SelectForUpdateMethod.Kind.LOCK, wrapper, 1L,
                mockConnection(ORACLE, false, Connection.TRANSACTION_READ_COMMITTED));
        assertEquals(getBoundSql(SelectForUpdateMethod.Kind.LOCK, wrapper, 1L).getSql(), boundSql.getSql());
        // 呼叫，並斷言異常：首行加鎖查詢
        assertThrows(IllegalStateException.class, () -> beforePrepare(SelectForUpdateMethod.Kind.LOCK_FIRST, wrapper, null,
                mockConnection(ORACLE, false, Connection.TRANSACTION_READ_COMMITTED)));
    }

    // ========== SQL Server 改寫 ==========

    @Test
    public void testRewriteForSqlServer() {
        // 字串中的 for update 不改寫
        assertEquals("SELECT id FROM t WITH (UPDLOCK, ROWLOCK) WHERE name = 'for update' ",
                ForUpdateInnerInterceptor.rewriteForSqlServer("SELECT id FROM t WHERE name = 'for update' FOR UPDATE", false));
        // 子查詢的表不加提示
        assertEquals("SELECT id FROM a WITH (UPDLOCK, ROWLOCK) WHERE (b IN (SELECT id FROM c WHERE site_id = 1)) ORDER BY id ASC ",
                ForUpdateInnerInterceptor.rewriteForSqlServer(
                        "SELECT id FROM a WHERE (b IN (SELECT id FROM c WHERE site_id = 1)) ORDER BY id ASC FOR UPDATE", false));
        // 首行
        assertEquals("SELECT TOP (1) id FROM t WITH (UPDLOCK, ROWLOCK) WHERE (a = ?) ORDER BY id ASC  ",
                ForUpdateInnerInterceptor.rewriteForSqlServer("SELECT id FROM t WHERE (a = ?) ORDER BY id ASC LIMIT 1 FOR UPDATE", true));
        // 多行：按 AST 節點（JSqlParser 5.4 起為 Node）首尾 token 的行列定位，換行保持原樣
        assertEquals("SELECT id\nFROM t WITH (UPDLOCK, ROWLOCK)\nWHERE a = ?\n",
                ForUpdateInnerInterceptor.rewriteForSqlServer("SELECT id\nFROM t\nWHERE a = ?\nFOR UPDATE", false));
        assertEquals("SELECT TOP (1) id\r\nFROM t WITH (UPDLOCK, ROWLOCK)\r\nWHERE a = ?\r\n ",
                ForUpdateInnerInterceptor.rewriteForSqlServer("SELECT id\r\nFROM t\r\nWHERE a = ?\r\nLIMIT 1 FOR UPDATE", true));
    }

    @Test
    public void testRewriteForSqlServer_unsupported() {
        assertThrows(IllegalStateException.class, () -> ForUpdateInnerInterceptor.rewriteForSqlServer(
                "SELECT a.id FROM a JOIN b ON a.id = b.id FOR UPDATE", false));
        assertThrows(IllegalStateException.class, () -> ForUpdateInnerInterceptor.rewriteForSqlServer(
                "SELECT id FROM t FOR UPDATE NOWAIT", false));
        assertThrows(IllegalStateException.class, () -> ForUpdateInnerInterceptor.rewriteForSqlServer(
                "SELECT id FROM t", false));
        assertThrows(IllegalStateException.class, () -> ForUpdateInnerInterceptor.rewriteForSqlServer(
                "SELECT id FROM t LIMIT 1 FOR UPDATE", false));
        assertThrows(IllegalStateException.class, () -> ForUpdateInnerInterceptor.rewriteForSqlServer(
                "SELECT id FROM t LIMIT 2 FOR UPDATE", true));
        assertThrows(IllegalStateException.class, () -> ForUpdateInnerInterceptor.rewriteForSqlServer(
                "SELECT DISTINCT id FROM t LIMIT 1 FOR UPDATE", true));
    }

    // ========== 工具方法 ==========

    private BoundSql beforePrepare(SelectForUpdateMethod.Kind kind, LambdaQueryWrapper<LockDO> wrapper, Object id,
                                   Connection connection) {
        MappedStatement ms = getMappedStatement(kind.getMethod());
        Map<String, Object> params = buildParams(wrapper, id);
        BoundSql boundSql = ms.getBoundSql(params);
        interceptor.beforePrepare(newHandler(ms, params, boundSql), connection, null);
        return boundSql;
    }

    private BoundSql getBoundSql(SelectForUpdateMethod.Kind kind, LambdaQueryWrapper<LockDO> wrapper, Object id) {
        return getMappedStatement(kind.getMethod()).getBoundSql(buildParams(wrapper, id));
    }

    private static Map<String, Object> buildParams(LambdaQueryWrapper<LockDO> wrapper, Object id) {
        Map<String, Object> params = new HashMap<>();
        params.put("ew", wrapper);
        params.put(SelectForUpdateMethod.PARAM_ID, id);
        return params;
    }

    private MappedStatement getMappedStatement(String method) {
        return configuration.getMappedStatement(LockMapper.class.getName() + "." + method);
    }

    private static RoutingStatementHandler newHandler(MappedStatement ms, Object params, BoundSql boundSql) {
        return new RoutingStatementHandler(mock(Executor.class), ms, params, RowBounds.DEFAULT, null, boundSql);
    }

    private static Connection mockConnection(String productName, boolean autoCommit, int isolation) throws SQLException {
        Connection connection = mock(Connection.class, RETURNS_DEEP_STUBS);
        when(connection.getMetaData().getDatabaseProductName()).thenReturn(productName);
        when(connection.getAutoCommit()).thenReturn(autoCommit);
        when(connection.getTransactionIsolation()).thenReturn(isolation);
        return connection;
    }

    private static String normalize(String sql) {
        return sql.replaceAll("\\s+", " ").trim();
    }

    @Data
    @TableName("infra_lock_demo")
    public static class LockDO {

        @TableId
        private Long id;
        private String name;
        private Integer status;
        @TableLogic
        private Boolean deleted;

    }

    public interface LockMapper extends BaseMapper<LockDO> {
    }

}
