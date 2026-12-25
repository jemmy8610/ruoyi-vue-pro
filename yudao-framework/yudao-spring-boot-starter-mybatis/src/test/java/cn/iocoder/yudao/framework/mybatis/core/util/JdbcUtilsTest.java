package cn.iocoder.yudao.framework.mybatis.core.util;

import cn.hutool.core.exceptions.UtilException;
import cn.hutool.extra.spring.SpringUtil;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;
import com.baomidou.mybatisplus.annotation.DbType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link JdbcUtils} 的單元測試
 *
 * @author 芋道原始碼
 */
public class JdbcUtilsTest {

    private ConfigurableListableBeanFactory originBeanFactory;

    @BeforeEach
    public void setUp() {
        try {
            originBeanFactory = SpringUtil.getConfigurableBeanFactory();
        } catch (UtilException e) {
            originBeanFactory = null;
        }
    }

    @AfterEach
    public void tearDown() {
        DynamicDataSourceContextHolder.clear();
        new SpringUtil().postProcessBeanFactory(originBeanFactory);
    }

    @Test
    public void testGetDbType_cachedPerDataSource() {
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a");
        FakeDataSource sqlServer = new FakeDataSource("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433");

        for (int i = 0; i < 3; i++) {
            assertEquals(DbType.MYSQL, JdbcUtils.getDbType(mysql.getDataSource()));
            assertEquals(DbType.SQL_SERVER, JdbcUtils.getDbType(sqlServer.getDataSource()));
        }
        assertEquals(1, mysql.getConnectionCount());
        assertEquals(1, sqlServer.getConnectionCount());
    }

    @Test
    public void testGetDbType_followsDynamicRouting() {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a");
        FakeDataSource oracle = new FakeDataSource("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe");
        DynamicRoutingDataSource dynamicRoutingDataSource = new DynamicRoutingDataSource(Collections.emptyList());
        dynamicRoutingDataSource.setPrimary("master");
        dynamicRoutingDataSource.addDataSource("master", postgresql.getDataSource());
        dynamicRoutingDataSource.addDataSource("oracle", oracle.getDataSource());
        mockBeanFactory("dynamicRoutingDataSource", dynamicRoutingDataSource);

        for (int i = 0; i < 3; i++) {
            assertSame(postgresql.getDataSource(), JdbcUtils.getDataSource());
            assertEquals(DbType.POSTGRE_SQL, JdbcUtils.getDbType());
            DynamicDataSourceContextHolder.push("oracle");
            assertSame(oracle.getDataSource(), JdbcUtils.getDataSource());
            assertEquals(DbType.ORACLE, JdbcUtils.getDbType());
            DynamicDataSourceContextHolder.poll();
        }
        assertEquals(1, postgresql.getConnectionCount());
        assertEquals(1, oracle.getConnectionCount());
    }

    @Test
    public void testGetDbType_withoutDynamicRoutingDataSource() {
        FakeDataSource h2 = new FakeDataSource("H2", "jdbc:h2:mem:testdb;MODE=MYSQL");
        mockBeanFactory("dataSource", h2.getDataSource());

        assertSame(h2.getDataSource(), JdbcUtils.getDataSource());
        assertEquals(DbType.H2, JdbcUtils.getDbType());
    }

    @Test
    public void testGetDbType_transactionConnectionDoesNotBorrowOrClose() throws SQLException {
        FakeDataSource h2 = new FakeDataSource("H2", "jdbc:h2:mem:single_connection");
        mockBeanFactory("dataSource", h2.getDataSource());
        Connection held = h2.getDataSource().getConnection();
        h2.setFailOnConnection(true);
        TransactionSynchronizationManager.bindResource(h2.getDataSource(), new ConnectionHolder(held));
        try {
            assertEquals(DbType.H2, JdbcUtils.getDbType());
            assertEquals(1, h2.getConnectionCount());
            assertEquals(0, h2.closeCount);
        } finally {
            TransactionSynchronizationManager.unbindResource(h2.getDataSource());
            held.close();
        }
    }

    @Test
    public void testGetDbType_transactionUsesBoundConnectionWithoutPoisoningRouteCache() throws SQLException {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://probe/transaction");
        FakeDataSource oracle = new FakeDataSource("Oracle", "jdbc:oracle:thin:@probe");
        DynamicRoutingDataSource routing = new DynamicRoutingDataSource(Collections.emptyList());
        routing.setPrimary("master");
        routing.addDataSource("master", postgresql.getDataSource());
        routing.addDataSource("oracle", oracle.getDataSource());
        mockBeanFactory("dynamicRoutingDataSource", routing);
        Connection held = postgresql.getDataSource().getConnection();
        TransactionSynchronizationManager.bindResource(routing, new ConnectionHolder(held));
        DynamicDataSourceContextHolder.push("oracle");
        try {
            assertEquals(DbType.POSTGRE_SQL, JdbcUtils.getDbType());
            assertEquals(1, postgresql.getConnectionCount());
            assertEquals(0, oracle.getConnectionCount());
            assertEquals(0, postgresql.closeCount);
        } finally {
            TransactionSynchronizationManager.unbindResource(routing);
            held.close();
        }
        assertEquals(DbType.ORACLE, JdbcUtils.getDbType());
        assertEquals(1, oracle.getConnectionCount());
    }

    @Test
    public void testGetDbType_unregisteredProductName() {
        // 產品名未登記時，按明確的原生驅動 URL 識別，與 getDbType(url) 的歸類一致
        assertEquals(DbType.POSTGRE_SQL, JdbcUtils.getDbType(
                new FakeDataSource("HighGo", "jdbc:highgo://127.0.0.1:5866/highgo").getDataSource()));

        // 完全未識別的產品：明確異常，而不是 NPE；異常資訊不包含 URL
        FakeDataSource sqlite = new FakeDataSource("SQLite", "jdbc:sqlite:/tmp/test.db?user=root&password=secret");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> JdbcUtils.getDbType(sqlite.getDataSource()));
        assertTrue(ex.getMessage().contains("SQLite"));
        assertFalse(ex.getMessage().contains("secret"));
    }

    @Test
    public void testGetDbType_mariaDB() {
        // 產品名 MariaDB 已登記：原生驅動、p6spy 包裝、MySQL 驅動 URL 均識別為 MARIADB
        assertEquals(DbType.MARIADB, JdbcUtils.getDbType(
                new FakeDataSource("MariaDB", "jdbc:mariadb://127.0.0.1:3306/a").getDataSource()));
        assertEquals(DbType.MARIADB, JdbcUtils.getDbType(
                new FakeDataSource("MariaDB", "jdbc:p6spy:mariadb://127.0.0.1:3306/a").getDataSource()));
        assertEquals(DbType.MARIADB, JdbcUtils.getDbType(
                new FakeDataSource("MariaDB", "jdbc:mysql://127.0.0.1:3306/a").getDataSource()));
    }

    @Test
    public void testGetDbType_blankProductName() {
        assertNull(JdbcUtils.getDbType(new FakeDataSource("", "jdbc:mysql://127.0.0.1:3306/a").getDataSource()));
    }

    @Test
    public void testGetDbType_failureNotCached() {
        FakeDataSource broken = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a");
        broken.setFailOnConnection(true);
        assertThrows(IllegalArgumentException.class, () -> JdbcUtils.getDbType(broken.getDataSource()));
        assertThrows(IllegalArgumentException.class, () -> JdbcUtils.getDbType(broken.getDataSource()));
        assertEquals(2, broken.getConnectionCount());

        broken.setFailOnConnection(false);
        assertEquals(DbType.MYSQL, JdbcUtils.getDbType(broken.getDataSource()));
    }

    @Test
    public void testThrowIfDataAccessExceptionInTransaction() {
        // 準備引數
        QueryTimeoutException dataAccessException = new QueryTimeoutException("redis read timeout");
        IllegalStateException otherException = new IllegalStateException("other failed");

        // 呼叫：非事務內，不丟擲
        assertDoesNotThrow(() -> JdbcUtils.throwIfDataAccessExceptionInTransaction(dataAccessException));
        // 呼叫：事務內，只丟擲資料訪問異常
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertSame(dataAccessException, assertThrows(QueryTimeoutException.class,
                    () -> JdbcUtils.throwIfDataAccessExceptionInTransaction(dataAccessException)));
            assertDoesNotThrow(() -> JdbcUtils.throwIfDataAccessExceptionInTransaction(otherException));
            assertDoesNotThrow(() -> JdbcUtils.throwIfDataAccessExceptionInTransaction(null));
        } finally {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    private static void mockBeanFactory(String beanName, Object bean) {
        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        beanFactory.registerSingleton(beanName, bean);
        new SpringUtil().postProcessBeanFactory(beanFactory);
    }

    /**
     * 基於 JDK 動態代理的資料來源，只提供識別 DB 型別所需的後設資料，並記錄取得連線的次數
     */
    private static class FakeDataSource implements InvocationHandler {

        private final String productName;
        private final String url;
        private final DataSource dataSource;
        private int connectionCount;
        private int closeCount;
        private boolean failOnConnection;

        FakeDataSource(String productName, String url) {
            this.productName = productName;
            this.url = url;
            this.dataSource = proxy(DataSource.class);
        }

        DataSource getDataSource() {
            return dataSource;
        }

        int getConnectionCount() {
            return connectionCount;
        }

        void setFailOnConnection(boolean failOnConnection) {
            this.failOnConnection = failOnConnection;
        }

        @SuppressWarnings("unchecked")
        private <T> T proxy(Class<T> type) {
            return (T) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{type}, this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            switch (method.getName()) {
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "equals":
                    return proxy == args[0];
                case "toString":
                    return "FakeDataSource(" + productName + ")";
                case "getConnection":
                    connectionCount++;
                    if (failOnConnection) {
                        throw new SQLException("connection refused");
                    }
                    return proxy(Connection.class);
                case "getMetaData":
                    return proxy(DatabaseMetaData.class);
                case "close":
                    closeCount++;
                    return null;
                case "getDatabaseProductName":
                    return productName;
                case "getURL":
                    return url;
                default:
                    throw new UnsupportedOperationException(method.getName());
            }
        }

    }

}
