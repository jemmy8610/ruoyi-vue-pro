package cn.iocoder.yudao.framework.mybatis.core.util;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.util.object.ObjectUtils;
import cn.iocoder.yudao.framework.common.util.spring.SpringUtils;
import cn.iocoder.yudao.framework.mybatis.core.enums.DbTypeEnum;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.mybatisplus.annotation.DbType;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.ConcurrentReferenceHashMap;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Map;

/**
 * JDBC 工具類
 *
 * @author 芋道原始碼
 */
public class JdbcUtils {

    /**
     * 資料來源與 DB 型別的快取；弱引用資料來源，動態移除的資料來源可被回收
     */
    private static final Map<DataSource, DbType> DB_TYPE_CACHE =
            new ConcurrentReferenceHashMap<>(16, ConcurrentReferenceHashMap.ReferenceType.WEAK);

    /**
     * 判斷連線是否正確
     *
     * @param url      資料來源連線
     * @param username 帳號
     * @param password 密碼
     * @return 是否正確
     */
    public static boolean isConnectionOK(String url, String username, String password) {
        try (Connection ignored = DriverManager.getConnection(url, username, password)) {
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    /**
     * 獲得 URL 對應的 DB 型別
     *
     * 特殊：以下原生驅動連線的資料庫相容 PostgreSQL，按 PostgreSQL 處理，複用其序列主鍵、Quartz、程式碼產生等適配：
     * 1. 瀚高 HighGo（jdbc:highgo:）
     * 2. openGauss、MogDB（jdbc:opengauss:），需要使用 PG 相容模式（DBCOMPATIBILITY = 'PG'）建立的資料庫
     * 3. 華為 GaussDB（jdbc:gaussdb:），需要使用 PG 相容模式（DBCOMPATIBILITY = 'PG'）建立的資料庫
     *
     * 注意：MyBatis Plus 的分頁仍按原生 URL 識別，例如說 GaussDB 使用 GaussDBDialect
     *
     * @param url URL
     * @return DB 型別
     */
    public static DbType getDbType(String url) {
        DbType dbType = com.baomidou.mybatisplus.extension.toolkit.JdbcUtils.getDbType(url);
        return ObjectUtils.equalsAny(dbType, DbType.HIGH_GO, DbType.OPENGAUSS, DbType.GAUSS_DB)
                ? DbType.POSTGRE_SQL : dbType;
    }

    /**
     * 獲得目前執行時路由到的資料來源
     *
     * 存在動態資料來源時，按 {@link DynamicRoutingDataSource#determineDataSource()} 取得目前執行緒路由到的資料來源；否則使用唯一的資料來源
     *
     * @return 資料來源
     */
    public static DataSource getDataSource() {
        DataSource dataSource = getRoutingDataSource();
        return dataSource instanceof DynamicRoutingDataSource
                ? ((DynamicRoutingDataSource) dataSource).determineDataSource() : dataSource;
    }

    /**
     * 取得註冊的路由資料來源；沒有動態資料來源時使用唯一的資料來源。
     *
     * @return 路由資料來源或唯一資料來源
     */
    private static DataSource getRoutingDataSource() {
        try {
            return SpringUtils.getBean(DynamicRoutingDataSource.class);
        } catch (NoSuchBeanDefinitionException e) {
            return SpringUtils.getBean(DataSource.class);
        }
    }

    /**
     * 獲得目前資料來源上 Spring 事務已繫結的連線，不借出新連線，也不轉移連線的關閉責任。
     * 動態資料來源的事務資源繫結在路由資料來源上；事務內再次切換路由鍵，不會改變已繫結的執行連線。
     */
    static Connection getTransactionalConnection() {
        Object resource = TransactionSynchronizationManager.getResource(getRoutingDataSource());
        return resource instanceof ConnectionHolder ? ((ConnectionHolder) resource).getConnection() : null;
    }

    /**
     * 透過目前資料庫連線獲得對應的 DB 型別
     *
     * 事務內複用已繫結連線；其它情況按目前路由到的資料來源例項快取，命中快取時不再取得連線
     *
     * @return DB 型別
     */
    public static DbType getDbType() {
        Connection connection = getTransactionalConnection();
        if (connection != null) {
            try {
                return detectDbType(connection);
            } catch (SQLException e) {
                throw new IllegalArgumentException(e.getMessage());
            }
        }
        return getDbType(getDataSource());
    }

    // TODO DONE @AI：方法註解；已說明連線歸屬、快取或資料來源選擇。
    /**
     * 按實際資料來源例項快取資料庫型別；檢測失敗時不寫入快取。
     *
     * @param dataSource 實際路由到的資料來源
     * @return 資料庫型別
     */
    static DbType getDbType(DataSource dataSource) {
        return DB_TYPE_CACHE.computeIfAbsent(dataSource, JdbcUtils::detectDbType);
    }

    /**
     * 透過自行借用的連線識別資料庫型別，並在結束後關閉該連線。
     *
     * @param dataSource 待識別的資料來源
     * @return 資料庫型別
     */
    private static DbType detectDbType(DataSource dataSource) {
        try (Connection conn = dataSource.getConnection()) {
            return detectDbType(conn);
        } catch (SQLException e) {
            throw new IllegalArgumentException(e.getMessage());
        }
    }

    /**
     * 讀取執行連線的後設資料識別資料庫型別，不關閉呼叫方持有的連線。
     *
     * @param connection 目前執行連線
     * @return 資料庫型別；產品名為空時保留原有 null 返回
     * @throws SQLException 讀取資料庫後設資料失敗
     */
    private static DbType detectDbType(Connection connection) throws SQLException {
        DatabaseMetaData metaData = connection.getMetaData();
        String productName = metaData.getDatabaseProductName();
        DbType dbType = DbTypeEnum.find(productName);
        if (dbType != null || StrUtil.isBlank(productName)) {
            return dbType;
        }
        // 不使用 MyBatis Plus 的 URL 識別，避免其在日誌中列印完整 URL
        dbType = findDbTypeByNativeUrl(metaData.getURL());
        if (dbType == null) {
            throw new IllegalArgumentException("不支援的資料庫產品：" + productName);
        }
        return dbType;
    }

    /**
     * 按原生驅動 URL 識別產品名未登記的資料庫，與 {@link #getDbType(String)} 的歸類保持一致
     *
     * @param url JDBC URL
     * @return DB 型別；無法識別時返回 null
     */
    private static DbType findDbTypeByNativeUrl(String url) {
        if (StrUtil.isBlank(url)) {
            return null;
        }
        String lowerUrl = url.toLowerCase(Locale.ROOT);
        if (lowerUrl.contains(":highgo:")) {
            return DbType.POSTGRE_SQL;
        }
        if (lowerUrl.contains(":mariadb:")) {
            return DbType.MARIADB;
        }
        return null;
    }

    /**
     * 判斷 JDBC 連線是否為 SQLServer 資料庫
     *
     * @param url JDBC 連線
     * @return 是否為 SQLServer 資料庫
     */
    public static boolean isSQLServer(String url) {
        DbType dbType = getDbType(url);
        return isSQLServer(dbType);
    }

    /**
     * 判斷 JDBC 連線是否為 SQLServer 資料庫
     *
     * @param dbType DB 型別
     * @return 是否為 SQLServer 資料庫
     */
    public static boolean isSQLServer(DbType dbType) {
        return ObjectUtils.equalsAny(dbType, DbType.SQL_SERVER, DbType.SQL_SERVER2005);
    }

    // TODO @芋艿：後面看看，還有哪些地方，可以複用下！
    /**
     * 在目前事務提交後執行操作；無事務時立即執行
     *
     * @param action 待執行操作
     */
    public static void executeAfterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {

            @Override
            public void afterCommit() {
                action.run();
            }

        });
    }

    /**
     * 存在實際事務時，重新丟擲資料訪問異常，交給事務回滾
     *
     * 資料訪問異常指 Spring 的 {@link DataAccessException}，包括 JDBC、Redis 等資料訪問的失敗。
     * 不在實際事務中，或者不是資料訪問異常時，不做處理，由呼叫方按原邏輯處理（例如說記錄日誌）
     *
     * @param ex 異常
     */
    public static void throwIfDataAccessExceptionInTransaction(Throwable ex) {
        if (ex instanceof DataAccessException && TransactionSynchronizationManager.isActualTransactionActive()) {
            throw (DataAccessException) ex;
        }
    }

}
