package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.thread.ExecutorBuilder;
import cn.hutool.core.thread.ThreadFactoryBuilder;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import com.alibaba.druid.filter.Filter;
import com.alibaba.druid.filter.stat.StatFilter;
import com.alibaba.druid.pool.DataSourceClosedException;
import com.alibaba.druid.pool.DataSourceDisableException;
import com.alibaba.druid.pool.DruidDataSource;
import com.alibaba.druid.pool.GetConnectionTimeoutException;
import com.alibaba.druid.wall.WallFilter;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.extension.plugins.pagination.dialects.IDialect;
import com.baomidou.mybatisplus.extension.plugins.pagination.dialects.Oracle12cDialect;
import com.baomidou.mybatisplus.extension.plugins.pagination.dialects.PostgreDialect;
import com.baomidou.mybatisplus.extension.plugins.pagination.dialects.SQLServerDialect;
import jakarta.annotation.PreDestroy;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.mapping.BoundSql;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.Driver;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLRecoverableException;
import java.sql.SQLTimeoutException;
import java.sql.SQLTransientException;
import java.sql.Statement;
import java.sql.Types;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.EnumMap;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TimeZone;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_DRIVER_NAME;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_JDBC_URL;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceExecutor.requireKey;

/**
 * AJ-Report 關係型資料來源的連線與查詢，移植自 AJ-Report 的 JdbcServiceImpl、DataSourceServiceImpl#executeRelationalDb
 *
 * 1. 每個資料來源一個 Druid 連線池，鍵為資料來源編號；連線配置變化（按指紋判斷）、資料來源修改或刪除後銷燬舊池。
 *    池的容量、等待、空閒檢測和 stat、wall 過濾器同 AJ-Report 的 spring.druid 預設配置（DruidProperties#dataSource）；
 *    另外借出連線時檢測，斷線恢復後池裡失效的連線不會逐個報錯，見 createPool
 * 2. 查詢同源：預設不設只讀、超時、最大行數；yudao.report.ajreport.sql 配置了 read-only（只讀、關閉自動提交，結束後回滾）、
 *    query-timeout-seconds、max-rows 時才生效。引數按 {@link AjSqlTemplate} 解析出的繫結值交給 PreparedStatement（源是文字替換後執行）
 * 3. 測試連線使用非池化連線，帶連線超時
 * 4. 資料集取數見 {@link #query(Long, AjDataSourceTypeEnum, JSONObject, AjDataSourceQuery)}：引數繫結、分頁
 *
 * @author 芋道原始碼
 */
@Slf4j
@Component
public class AjJdbcManager implements AjDataSourceExecutor {

    /**
     * 建立連線的超時時間，單位：毫秒
     */
    static final int CONNECT_TIMEOUT_MS = 10_000;
    /**
     * 連線池初始連線數，同 AJ-Report 的 spring.druid.initial-size：首次取連線時建立
     */
    static final int POOL_INITIAL_SIZE = 50;
    /**
     * 連線池最小空閒連線數，同 AJ-Report 的 spring.druid.min-idle
     */
    static final int POOL_MIN_IDLE = 50;
    /**
     * 連線池最大連線數，同 AJ-Report 的 spring.druid.max-active
     */
    static final int POOL_MAX_ACTIVE = 100;
    /**
     * 從連線池取得連線的最長等待時間，單位：毫秒；同 AJ-Report 的 spring.druid.max-wait
     *
     * 只管連線都被佔用時的排隊等待；建立物理連線（驅動握手）的超時是 {@link #CONNECT_TIMEOUT_MS}
     */
    static final int POOL_MAX_WAIT_MS = 5_000;
    /**
     * 空閒檢測語句，同 AJ-Report 的 spring.druid.validation-query；Oracle 驅動補 FROM DUAL
     */
    static final String POOL_VALIDATION_QUERY = "select 1";
    /**
     * SAP HANA 的空閒檢測語句：HANA 的 SELECT 必須帶 FROM，用系統的單行表 DUMMY
     */
    static final String POOL_VALIDATION_QUERY_SAP_HANA = "SELECT 1 FROM DUMMY";
    /**
     * stat 過濾器的慢 SQL 閾值，單位：毫秒；同 AJ-Report 的 druid.stat.slowSqlMillis（Druid 預設 3000）
     */
    static final long STAT_SLOW_SQL_MILLIS = 500;
    /**
     * 錯誤資訊的最大長度
     */
    private static final int MAX_ERROR_LENGTH = 300;
    /**
     * 時間戳轉字串的格式，同 AJ-Report 的 spring.jackson.date-format
     */
    private static final String DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";
    /**
     * 時間戳轉字串的時區，同 AJ-Report 的 spring.jackson.time-zone；不隨 JVM 預設時區變化
     */
    private static final String DATE_TIME_ZONE = "GMT+8";
    /**
     * 無時區的日期時間列轉字串的格式，同 {@link #DATE_TIME_PATTERN}，不經時區換算，見 {@link #readValue}
     */
    private static final DateTimeFormatter LOCAL_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);
    /**
     * 舊驅動按 getTimestamp 取無時區的日期時間列時用的固定時區，沒有夏令時，見 {@link #formatLocalDateTime}
     */
    private static final TimeZone UTC_TIME_ZONE = TimeZone.getTimeZone("UTC");
    /**
     * 查 SQL Server 目前庫預設排序規則的比較方式（COLLATIONPROPERTY 的 ComparisonStyle），第 1 位為 1 表示不區分大小寫。
     * 不用 CASE … COLLATE 寫法：Druid 1.2.24 的 WallFilter 解析不了，會拒絕執行
     */
    public static final String SQL_SERVER_CASE_INSENSITIVE_SQL = "select convert(int, collationproperty("
            + "convert(nvarchar(128), databasepropertyex(db_name(), 'Collation')), 'ComparisonStyle')) as style";
    /**
     * Druid WallFilter 拒絕 SQL 時異常訊息的字首；它拋的是普通 SQLException，只能按訊息識別
     */
    private static final String WALL_VIOLATION_PREFIX = "sql injection violation";
    /**
     * WallFilter 拒絕時返回給呼叫方的錯誤資訊：原始訊息帶完整 SQL 和替換進去的引數，只記日誌、不返回
     */
    public static final String WALL_VIOLATION_MESSAGE = "SQL 未透過安全檢查（如多條語句、恆真條件、語法無法解析等），請檢查資料集 SQL 或引數";
    /**
     * 資料集寫了增刪改、DDL 等語句時的錯誤資訊，見 {@link AjSqlServerPageSql#isModify}
     */
    public static final String QUERY_ONLY_MESSAGE = "資料集只支援返回結果的查詢語句（如 SELECT），不支援 INSERT、UPDATE、DELETE、建表等修改資料或結構的語句";
    /**
     * MySQL 驅動的 setMaxRows 透過會話變數 SQL_SELECT_LIMIT 實現，查詢後復原，避免影響連線池中該連線的後續查詢
     */
    private static final String MYSQL_RESET_SELECT_LIMIT_SQL = "SET SQL_SELECT_LIMIT = DEFAULT";
    /**
     * Oracle 官方驅動的列型別 TIMESTAMP WITH TIME ZONE（oracle.jdbc.OracleTypes#TIMESTAMPTZ）
     */
    static final int ORACLE_TIMESTAMPTZ = -101;
    /**
     * Oracle 官方驅動的列型別 TIMESTAMP WITH LOCAL TIME ZONE（oracle.jdbc.OracleTypes#TIMESTAMPLTZ）
     */
    static final int ORACLE_TIMESTAMPLTZ = -102;
    /**
     * SQL Server 官方驅動的列型別 datetimeoffset（microsoft.sql.Types#DATETIMEOFFSET）
     */
    static final int SQL_SERVER_DATETIMEOFFSET = -155;
    /**
     * 無時區日期時間列的型別名（getColumnTypeName，不區分大小寫），按連線串字首區分資料庫；只對列型別是 Types.TIMESTAMP 的列查。
     * Oracle 連線設了 mapDateToTimestamp=false 時，DATE 列報 Types.DATE、getObject 返回 java.sql.Date，仍只輸出日期
     *
     * 列裡存的是不帶時區的「牆上時間」，驅動按 JVM 預設時區解碼成 Timestamp，再按 GMT+8 格式化，JVM 不是東八區時整體平移
     * （如 SQL Server datetime2 的 09:12:34 在 UTC JVM 輸出 17:12:34、洛杉磯輸出次日 01:12:34；上游跟進 UP-29、I8I9N3、IBWUCD）。
     * 這些列改按 LocalDateTime 取值、原樣輸出，見 {@link #readValue}。
     * 只列復現過平移的資料庫：SQL Server（mssql-jdbc 12.10）、PostgreSQL（pgJDBC 42.7）真庫核對過列型別名和 getObject(LocalDateTime)；
     * Oracle 的 DATE 在 UTC 後端預覽同樣差 8 小時（ojdbc11），列型別名 DATE、TIMESTAMP（帶時區的型別名不同，且先按列型別識別）。
     * MySQL 的 DATETIME 驅動本身返回 LocalDateTime、TIMESTAMP 是絕對時刻，不在這裡；
     * 其他資料庫（含 PostgreSQL 系的人大金倉、openGauss）未復現，保持按 GMT+8 輸出 Timestamp
     */
    private static final Map<String, List<String>> LOCAL_DATE_TIME_TYPE_NAMES;
    /**
     * 列值的讀取方式，見 {@link #readValue}：按列名 getObject，再按 {@link #dealResult} 轉換
     */
    private static final byte VALUE_OBJECT = 0;
    /**
     * 列值的讀取方式：Oracle 帶時區的列，getTimestamp 取絕對時刻
     */
    private static final byte VALUE_ORACLE_TIME_ZONE = 1;
    /**
     * 列值的讀取方式：無時區的日期時間列，getObject(LocalDateTime) 取牆上時間，見 {@link #LOCAL_DATE_TIME_TYPE_NAMES}
     */
    private static final byte VALUE_LOCAL_DATE_TIME = 2;
    /**
     * 列值的讀取方式：同 {@link #VALUE_LOCAL_DATE_TIME}，驅動不支援 getObject(LocalDateTime) 時退回按 UTC 日曆 getTimestamp，
     * 見 {@link #formatLocalDateTime}
     */
    private static final byte VALUE_LOCAL_DATE_TIME_LEGACY = 3;
    /**
     * 列值的讀取方式：SQL Server 的 datetimeoffset，getObject(OffsetDateTime) 保留原偏移；驅動不支援時退回 {@link #VALUE_OBJECT}
     */
    private static final byte VALUE_OFFSET_DATE_TIME = 4;
    /**
     * 神通的連線串字首（com.oscar.Driver），通用 jdbc 型別按它分頁，見 {@link #getPageType}
     */
    private static final String OSCAR_URL_PREFIX = "jdbc:oscar:";

    /**
     * 分頁方言：MySQL 同源把 limit 寫成文字，不在這裡；PostgreSQL、Oracle（12c 起的 OFFSET FETCH）用宿主 MyBatis Plus 的方言；
     * SAP HANA 同 MyBatis Plus 的 DbType.SAP_HANA，用 PostgreDialect（LIMIT ? OFFSET ?，HANA 的 limit_clause）；
     * SQL Server 用 2012 起的 OFFSET ? ROWS FETCH NEXT ? ROWS ONLY（MyBatis Plus 的 SQLServerDialect，不補排序），
     * 2008 及更早沒有 OFFSET FETCH，不支援（MyBatis Plus 的 SQLServer2005Dialect 改寫成 ROW_NUMBER 的 CTE，結果多一列 __row_number__，
     * 無排序時補 ORDER BY CURRENT_TIMESTAMP 偽排序，不採用）；
     * 人大金倉、openGauss 同 MyBatis Plus 的 KINGBASE_ES、OPENGAUSS（PostgreSQL 系），用 PostgreDialect（LIMIT ? OFFSET ?）；
     * 達夢同 Oracle 用 12c 寫法的 Oracle12cDialect（DM 支援 OFFSET ? ROWS FETCH NEXT ? ROWS ONLY；MyBatis Plus 對 DM 用的
     * OracleDialect 是 ROWNUM 寫法，結果多一列 ROW_ID，不採用）（上游跟進 UP-F16，方言單測覆蓋，真庫待驗）；
     * 通用 jdbc 型別按連線串對應到這些型別，見 {@link #getPageType}
     */
    private static final Map<AjDataSourceTypeEnum, IDialect> PAGE_DIALECTS;

    static {
        Map<AjDataSourceTypeEnum, IDialect> dialects = new EnumMap<>(AjDataSourceTypeEnum.class);
        dialects.put(AjDataSourceTypeEnum.POSTGRESQL, new PostgreDialect());
        dialects.put(AjDataSourceTypeEnum.ORACLE, new Oracle12cDialect());
        dialects.put(AjDataSourceTypeEnum.SAP_HANA, new PostgreDialect());
        dialects.put(AjDataSourceTypeEnum.SQL_SERVER, new SQLServerDialect());
        dialects.put(AjDataSourceTypeEnum.KINGBASE, new PostgreDialect());
        dialects.put(AjDataSourceTypeEnum.OPENGAUSS, new PostgreDialect());
        dialects.put(AjDataSourceTypeEnum.DAMENG, new Oracle12cDialect());
        PAGE_DIALECTS = Collections.unmodifiableMap(dialects);
        Map<String, List<String>> localDateTimeTypeNames = new HashMap<>();
        localDateTimeTypeNames.put("jdbc:sqlserver:", Arrays.asList("datetime", "datetime2", "smalldatetime"));
        localDateTimeTypeNames.put("jdbc:oracle:", Arrays.asList("DATE", "TIMESTAMP"));
        localDateTimeTypeNames.put("jdbc:postgresql:", Collections.singletonList("timestamp"));
        LOCAL_DATE_TIME_TYPE_NAMES = Collections.unmodifiableMap(localDateTimeTypeNames);
    }

    /**
     * AJ 報表配置，取查詢超時、結果行數上限等
     */
    private final AjReportProperties properties;

    /**
     * 連線池：key 為資料來源編號
     */
    private final Map<Long, PoolHolder> pools = new ConcurrentHashMap<>();
    /**
     * 測試連線的執行執行緒：驅動不支援連線超時屬性時，由 Future 超時兜底
     */
    private final ThreadPoolExecutor connectExecutor = ExecutorBuilder.create()
            .setCorePoolSize(4).setMaxPoolSize(4) // 核心執行緒數必須是 4：佇列未滿時不會增加執行緒
            .setKeepAliveTime(60, TimeUnit.SECONDS).setAllowCoreThreadTimeOut(true) // 空閒時回收執行緒
            .setWorkQueue(new LinkedBlockingQueue<>(16)).setHandler(new ThreadPoolExecutor.AbortPolicy())
            .setThreadFactory(ThreadFactoryBuilder.create().setNamePrefix("aj-report-jdbc-connect-").setDaemon(true).build())
            .build();

    public AjJdbcManager(AjReportProperties properties) {
        this.properties = properties;
    }

    @Override
    public AjDataSourceTypeEnum.Family getFamily() {
        return AjDataSourceTypeEnum.Family.JDBC;
    }

    // ========== 測試連線 ==========

    /**
     * 驗證連線配置：驅動類、連線串必填；不驗證主機、驅動等內容，同 AJ-Report
     */
    @Override
    public void validateConfig(AjDataSourceTypeEnum type, JSONObject config) {
        requireKey(config, CONFIG_KEY_DRIVER_NAME);
        requireKey(config, CONFIG_KEY_JDBC_URL);
    }

    @Override
    public void testConnection(AjDataSourceTypeEnum type, JSONObject config) {
        testConnection(AjJdbcConnectionConfig.of(type, config));
    }

    /**
     * 測試連線：建立一個非池化連線後立即關閉
     *
     * 在獨立執行緒裡連線，最多等 {@link #CONNECT_TIMEOUT_MS} 再加 2 秒；驅動不認連線超時屬性時，由這裡的超時兜底
     *
     * @param config 連線配置
     */
    public void testConnection(AjJdbcConnectionConfig config) {
        // 1. 準備連線串、驅動、連線屬性：驅動未安裝時這裡直接報錯
        String url = buildJdbcUrl(config);
        Driver driver = loadDriver(config.getDriverName());
        Properties info = buildConnectProperties(config);

        // 2. 提交到測試連線執行緒：建立連線、驗證可用後關閉
        Callable<Void> task = () -> {
            try (Connection connection = driver.connect(url, info)) {
                if (connection == null) {
                    throw new SQLException("驅動不接受該連線串");
                }
                connection.isValid(CONNECT_TIMEOUT_MS / 1000);
            }
            return null;
        };
        Future<Void> future;
        try {
            future = connectExecutor.submit(task);
        } catch (RuntimeException ex) { // 執行緒池已滿
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, "目前測試連線的請求過多，請稍後重試");
        }

        // 3. 等待結果：超時、中斷時取消任務；連線失敗時只返回最內層異常的訊息
        try {
            future.get(CONNECT_TIMEOUT_MS + 2000L, TimeUnit.MILLISECONDS);
        } catch (TimeoutException ex) {
            future.cancel(true);
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, "連線超時");
        } catch (InterruptedException ex) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, "連線被中斷");
        } catch (ExecutionException ex) {
            log.warn("[testConnection][資料來源型別({}) 測試連線失敗：{}]", config.getSourceType(), brief(ex.getCause()));
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, brief(ex.getCause()));
        }
    }

    /**
     * 按類名載入 JDBC 驅動並建立例項，不經過 DriverManager 的全域性註冊
     *
     * @param driverName 驅動類名
     * @return 驅動；未安裝或無法例項化時丟擲 AJ_DATA_SOURCE_CONNECTION_FAILED
     */
    private static Driver loadDriver(String driverName) {
        try {
            Class<?> clazz = Class.forName(driverName, true, Thread.currentThread().getContextClassLoader());
            return (Driver) clazz.getDeclaredConstructor().newInstance();
        } catch (ClassNotFoundException ex) {
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, "未安裝驅動 " + driverName + "，請聯絡管理員把驅動加入類路徑");
        } catch (ReflectiveOperationException | ClassCastException ex) {
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, "驅動 " + driverName + " 無法載入");
        }
    }

    /**
     * 構建測試連線用的連線屬性：帳號、密碼，以及各驅動的連線超時
     *
     * @param config 連線配置
     * @return 連線屬性
     */
    private static Properties buildConnectProperties(AjJdbcConnectionConfig config) {
        // 1. 帳號、密碼：使用者名稱為空時不設，密碼允許空串
        Properties info = new Properties();
        if (StrUtil.isNotEmpty(config.getUsername())) {
            info.setProperty("user", config.getUsername());
        }
        if (config.getPassword() != null) {
            info.setProperty("password", config.getPassword());
        }
        // 2. 各驅動的連線超時屬性名不同，一併設定；不認識的屬性會被驅動忽略
        info.setProperty("connectTimeout", String.valueOf(CONNECT_TIMEOUT_MS)); // MySQL、MariaDB、達夢：毫秒
        info.setProperty("loginTimeout", String.valueOf(CONNECT_TIMEOUT_MS / 1000)); // PostgreSQL、SQL Server、openGauss、金倉：秒
        info.setProperty("oracle.net.CONNECT_TIMEOUT", String.valueOf(CONNECT_TIMEOUT_MS)); // Oracle：毫秒
        return info;
    }

    // ========== 連線池 ==========

    /**
     * 銷燬資料來源的連線池；資料來源修改、刪除後呼叫
     */
    public void removePool(Long dataSourceId) {
        if (dataSourceId == null) {
            return;
        }
        PoolHolder holder = pools.remove(dataSourceId);
        if (holder != null) {
            closeQuietly(holder.getDataSource());
        }
    }

    /**
     * 銷燬指定的連線池：仍是該資料來源目前的池時才移除並關閉；已被其他請求換成新池時不動新池
     */
    private void removePool(Long dataSourceId, PoolHolder holder) {
        if (pools.remove(dataSourceId, holder)) {
            closeQuietly(holder.getDataSource());
        }
    }

    /**
     * @return 目前是否存在該資料來源的連線池；用於測試
     */
    boolean hasPool(Long dataSourceId) {
        return pools.containsKey(dataSourceId);
    }

    /**
     * 獲得資料來源的連線池：連線配置沒變時複用；變了（或舊池已關閉）時關閉舊池、新建一個
     *
     * @param dataSourceId 資料來源編號，連線池的鍵
     * @param config       連線配置
     * @param url          JDBC URL
     * @return 連線池及其指紋
     */
    private PoolHolder getPool(Long dataSourceId, AjJdbcConnectionConfig config, String url) {
        // 1. 連線配置的指紋：型別、驅動、URL、帳號、密碼任一變化都換池；只存摘要，不在記憶體裡多留一份明文密碼
        String fingerprint = DigestUtil.sha256Hex(StrUtil.join("\n", config.getSourceType(), config.getDriverName(),
                url, config.getUsername(), config.getPassword()));
        // 2. 原子地複用或替換：同一資料來源併發查詢時只會建立一個池
        return pools.compute(dataSourceId, (id, old) -> {
            if (old != null && old.getFingerprint().equals(fingerprint) && !old.getDataSource().isClosed()) {
                return old;
            }
            if (old != null) { // 連線配置已變化（例如其他節點修改了資料來源）
                closeQuietly(old.getDataSource());
            }
            return new PoolHolder(fingerprint, createPool(dataSourceId, config, url));
        });
    }

    /**
     * 建立 Druid 連線池，同 AJ-Report 的 DruidProperties#dataSource：首次取連線時建立 {@link #POOL_INITIAL_SIZE} 個連線，
     * 最多 {@link #POOL_MAX_ACTIVE} 個；掛載 stat、wall 過濾器；連線失敗直接報給本次請求
     *
     * @param dataSourceId 資料來源編號，用於池名
     * @param config       連線配置
     * @param url          JDBC URL
     * @return 連線池
     */
    private DruidDataSource createPool(Long dataSourceId, AjJdbcConnectionConfig config, String url) {
        // 1. 提前給出「未安裝驅動」的明確錯誤
        loadDriver(config.getDriverName());
        // 2. 連線與池大小，同 AJ-Report：初始、最小空閒 50 個，最多 100 個，取連線最多等 5 秒；建立物理連線的超時另設
        DruidDataSource dataSource = new DruidDataSource();
        dataSource.setName("aj-report-" + dataSourceId);
        dataSource.setDriverClassName(config.getDriverName());
        dataSource.setUrl(url);
        dataSource.setUsername(config.getUsername());
        dataSource.setPassword(config.getPassword());
        dataSource.setInitialSize(POOL_INITIAL_SIZE);
        dataSource.setMinIdle(POOL_MIN_IDLE);
        dataSource.setMaxActive(POOL_MAX_ACTIVE);
        dataSource.setMaxWait(POOL_MAX_WAIT_MS);
        dataSource.setConnectTimeout(CONNECT_TIMEOUT_MS);
        // 3. 同 AJ-Report：預設不設讀超時、不設只讀；配置了查詢超時、只讀時才設定
        if (properties.getSql().getQueryTimeoutSeconds() > 0) {
            dataSource.setSocketTimeout((properties.getSql().getQueryTimeoutSeconds() + 30) * 1000);
        }
        if (properties.getSql().isReadOnly()) {
            dataSource.setDefaultReadOnly(true);
        }
        // 4. 連線檢測：借出時檢測，失效的物理連線（資料庫重啟、網路中斷後池裡留下的）在借出時丟棄、換下一個或新建，
        //    不會讓後續請求逐個取到失效連線而失敗；與 AJ-Report 不同（源只在空閒超過檢測間隔時檢測）。歸還時不檢測。
        //    檢測語句同 AJ-Report（Druid 沒有內建檢測的達夢、金倉等也能檢測）
        dataSource.setValidationQuery(buildValidationQuery(config.getDriverName()));
        dataSource.setTestWhileIdle(true);
        dataSource.setTestOnBorrow(true);
        dataSource.setTestOnReturn(false);
        dataSource.setTimeBetweenEvictionRunsMillis(60_000);
        dataSource.setMinEvictableIdleTimeMillis(300_000);
        // 5. 連線失敗不在後台無限重試：直接把錯誤拋給本次請求
        dataSource.setBreakAfterAcquireFailure(true);
        dataSource.setConnectionErrorRetryAttempts(0);
        dataSource.setFailFast(true);
        // 6. 過濾器：stat、wall，同 AJ-Report 的 spring.druid.filters
        dataSource.setProxyFilters(buildFilters(dataSource));
        return dataSource;
    }

    /**
     * 空閒檢測語句，同 AJ-Report 的 DruidProperties#dataSource：驅動類名含 oracle 時補 FROM DUAL；
     * SAP HANA 的驅動（com.sap.db.jdbc 包）用 FROM DUMMY，Druid 不認 jdbc:sap: 連線串，沒有內建的檢測
     */
    static String buildValidationQuery(String driverName) {
        if (driverName.startsWith("com.sap.db.")) {
            return POOL_VALIDATION_QUERY_SAP_HANA;
        }
        return driverName.contains("oracle") ? POOL_VALIDATION_QUERY + " FROM DUAL" : POOL_VALIDATION_QUERY;
    }

    /**
     * 建立連線池的過濾器，同 AJ-Report 的 spring.druid.filters=stat,wall
     *
     * 1. stat：SQL 統計，合併引數化後的 SQL、慢 SQL 閾值 500 毫秒，同源 connection-properties 的
     *    druid.stat.mergeSql=true、druid.stat.slowSqlMillis=500；這裡直接設到過濾器上，不把 druid.* 屬性傳給驅動
     * 2. wall：SQL 防火牆，預設配置，方言按 Druid 從 JDBC URL 推斷；Druid 不支援的方言（如達夢、人大金倉、Impala）不掛載。
     *    源會在取連線時報 dbType not support，這些型別無法取數
     *
     * @param dataSource 連線池，尚未初始化
     * @return 過濾器
     */
    static List<Filter> buildFilters(DruidDataSource dataSource) {
        List<Filter> filters = new ArrayList<>(2);
        // 1. stat
        StatFilter statFilter = new StatFilter();
        statFilter.setMergeSql(true);
        statFilter.setSlowSqlMillis(STAT_SLOW_SQL_MILLIS);
        filters.add(statFilter);
        // 2. wall：先按連線池的 URL 初始化一次，方言不支援時跳過（連線池初始化時會再次初始化）
        WallFilter wallFilter = new WallFilter();
        try {
            wallFilter.init(dataSource);
            filters.add(wallFilter);
        } catch (IllegalStateException ex) {
            log.warn("[buildFilters][連線池({}) 的方言不支援 wall 過濾器，不掛載：{}]", dataSource.getName(), ex.getMessage());
        }
        return filters;
    }

    @PreDestroy
    public void destroy() {
        pools.values().forEach(holder -> closeQuietly(holder.getDataSource()));
        pools.clear();
        connectExecutor.shutdownNow();
    }

    private static void closeQuietly(DruidDataSource dataSource) {
        try {
            dataSource.close();
        } catch (RuntimeException ex) {
            log.warn("[closeQuietly][連線池({}) 關閉失敗]", dataSource.getName(), ex);
        }
    }

    // ========== 查詢 ==========

    /**
     * 執行資料集的查詢，同源 executeRelationalDb；帶分頁引數時先查總數，再拼分頁
     * 與源的差異：
     * 1. 引數改為 PreparedStatement 繫結值，見 {@link AjSqlTemplate}
     * 2. 分頁在 MySQL 之外增加 PostgreSQL、Oracle（參考 AJ-Report Pro 的資料庫適配），用宿主 MyBatis Plus 的分頁方言，
     *    偏移量、條數是繫結值；Oracle 用 12c 起的 OFFSET FETCH（ROWNUM 寫法會多出一列行號）。
     *    人大金倉、openGauss 同 PostgreSQL，達夢同 Oracle，見 {@link #PAGE_DIALECTS}。其餘型別同源不支援分頁
     * 3. SAP HANA（上游 !65）：sap_hana 型別、或通用 jdbc 型別填 jdbc:sap: 連線串時，分頁追加 LIMIT ? OFFSET ?。
     *    追加在原 SQL 末尾，不包子查詢，SQL 裡的 ORDER BY 保留；翻頁結果穩定需要 SQL 自己按唯一鍵排序（HANA 不保證無排序時的順序）
     * 4. SQL Server（上游 !97，2012 起）：OFFSET ? ROWS FETCH NEXT ? ROWS ONLY 追加在 SQL 末尾，語法上必須跟在頂層 ORDER BY 後面。
     *    不採用源先要求結果裡有 row_number 列、拼 top N 的寫法。SQL 結構由 Druid 解析判斷，見 {@link AjSqlServerPageSql}：
     *    - 沒有頂層 ORDER BY 時報錯，不補 ORDER BY (SELECT NULL) 之類的偽排序（那樣翻頁的行可能重複、遺漏）；
     *      ORDER BY 需按唯一鍵（或帶唯一鍵的組合）才穩定
     *    - 單條語句末尾的分號去掉（否則追加的分頁、count 的右括號落在分號之後），之後的註解保留；WallFilter 原有的註解規則照舊
     *    - count 子查詢用 COUNT_BIG（COUNT 是 INT），末尾加 OFFSET 0 ROWS：SQL Server 不允許派生表裡只有 ORDER BY，加上後合法且不改變行數；
     *      CTE（WITH … SELECT）的 WITH 子句放在 count 語句最前，只包主查詢（派生表裡不能有 WITH）
     *    - 頂層 TOP（含 TOP (?)、PERCENT）、已自帶 OFFSET FETCH：SQL Server 不允許 TOP 與 OFFSET 同層（錯誤 10741），
     *      改為包一層派生表 select * from (原查詢) as gaeaPage order by 結果列 再分頁。原查詢的 TOP、OFFSET FETCH、ORDER BY
     *      原樣保留在派生表裡（有 TOP、OFFSET 時派生表允許 ORDER BY），外層按同一順序：頂層 ORDER BY 的每一項換成結果裡的列
     *      （列名、別名、序號，見 AjSqlServerPageSql#outerOrderBy），換不成時報錯，不猜排序。名稱先按大小寫敏感對應；對不上時用
     *      {@link #SQL_SERVER_CASE_INSENSITIVE_SQL} 查庫的預設排序規則，不區分大小寫時再按忽略大小寫對應（上游跟進 UP-F16）；count 直接包原查詢，
     *      不再追加 OFFSET 0 ROWS，總數即 TOP、OFFSET FETCH 限定後的行數。繫結值先後不變：原查詢的 ? 在前，分頁的 ? 在後
     *    - 邊界：派生表要求列都有名且不重名，計算表示式需起別名（如 qty * price AS amount）；UNION 分支裡的 TOP 不按上一條處理；
     *      OPTION、FOR XML、主查詢以括號開頭的 CTE、Druid 解析不了的 SQL（如 TOP … WITH TIES）不改寫，
     *      由 WallFilter 或資料庫報錯；不分頁時照常執行
     * 5. 通用 jdbc 型別（上游跟進 UP-F16）：按芋道國產信創資料庫文件給出的連線串對應上面已支援的型別分頁，
     *    如 OceanBase、TiDB 的 jdbc:mysql:，瀚高、GaussDB、MogDB 的 jdbc:highgo:、jdbc:gaussdb:、jdbc:opengauss:，神通的 jdbc:oscar:；
     *    另外 Apache Hive 的 jdbc:hive2: 同 MySQL 的 limit 偏移量,條數。見 {@link #getPageType}。其餘連線串不支援分頁，普通取數照常
     * 6. SQL Server（上游 I93S4B）：Druid 能解析出的增刪改、DDL、SELECT … INTO 語句執行前拒絕，見 {@link AjSqlServerPageSql#isModify}
     *
     * @param dataSourceId 資料來源編號，連線池的鍵
     * @param type         資料來源型別，MySQL、PostgreSQL、Oracle、SAP HANA、SQL Server、人大金倉、openGauss、達夢支援分頁；
     *                     通用 jdbc 型別按連線串，見 {@link #getPageType}
     * @param config       已儲存的連線配置，不驗證必填項
     * @param query        取數請求：查詢 SQL 含 ${引數}
     * @return 資料：帶分頁引數時 total 為總數
     */
    @Override
    public PageResult<JSONObject> query(Long dataSourceId, AjDataSourceTypeEnum type, JSONObject config, AjDataSourceQuery query) {
        // 1.1 解析連線配置；引數解析成繫結值，不驗證語句型別（同源），SQL Server 除外，見 1.2
        AjJdbcConnectionConfig connectionConfig = AjJdbcConnectionConfig.of(type, config);
        BoundSql sql = AjSqlTemplate.parse(query.getQuery(), connectionConfig.getJdbcUrl(), query.getParams(),
                query.getRawParams(), query.getFragmentNames(), query.getServerParamNames());
        // 1.2 SQL Server：增刪改、DDL 等語句執行前拒絕（上游 I93S4B）。其驅動的 executeQuery 先執行完語句再報沒有結果集，
        //     預設自動提交時修改已生效；MySQL 驅動則在傳送前拒絕，不受影響
        if (isSqlServer(type, connectionConfig.getJdbcUrl()) && AjSqlServerPageSql.isModify(sql.getSql())) {
            throw exception(AJ_DATA_SOURCE_EXECUTE_FAILED, QUERY_ONLY_MESSAGE);
        }

        // 2. 帶分頁引數時：先查總數，再拼分頁
        PageResult<JSONObject> result = PageResult.empty();
        if (query.containsPage()) {
            // 同源 DataSourceServiceImpl#total：只有 MySQL 型別支援分頁；這裡另外支援 PAGE_DIALECTS 裡的型別，其他關係型資料來源拋錯
            AjDataSourceTypeEnum pageType = getPageType(type, connectionConfig.getJdbcUrl());
            if (pageType != AjDataSourceTypeEnum.MYSQL && !PAGE_DIALECTS.containsKey(pageType)) {
                throw exception(AJ_DATA_SET_PAGE_NOT_SUPPORTED, type.getType());
            }
            PageParam page = query.buildPageParam(properties.getSql().getMaxRows());
            // 換行隔開：語句末尾若是行註解，不會吞掉後面的 limit 或右括號；Oracle、HANA、達夢、神通的表別名前不寫 as，
            // HANA、達夢、神通的 count 列不起別名（按第一列讀取總數）
            boolean oscar = isGenericOscar(type, connectionConfig.getJdbcUrl());
            boolean countAlias = !oscar && pageType != AjDataSourceTypeEnum.SAP_HANA && pageType != AjDataSourceTypeEnum.DAMENG;
            String countPrefix = countAlias ? "select count(1) as count from (" : "select count(1) from (";
            String countSuffix = oscar || pageType == AjDataSourceTypeEnum.ORACLE || pageType == AjDataSourceTypeEnum.SAP_HANA
                    || pageType == AjDataSourceTypeEnum.DAMENG ? "\n) gaeaExecute" : "\n) as gaeaExecute";
            BoundSql countSql;
            if (pageType == AjDataSourceTypeEnum.SQL_SERVER) { // 見方法註解的 4；Druid 解析不了時按原 SQL
                AjSqlServerPageSql pageSql = AjSqlServerPageSql.parse(sql.getSql());
                if (pageSql != null && !pageSql.isOrdered()) {
                    throw exception(AJ_DATA_SET_PAGE_ORDER_REQUIRED, type.getType());
                }
                String with = pageSql != null ? pageSql.getWith() : "";
                String body = pageSql != null ? pageSql.getQuery() : sql.getSql();
                if (pageSql != null && pageSql.isLimited()) {
                    // 已用 TOP、OFFSET FETCH 限定行數：包一層派生表，外層按同一順序分頁；count 直接包原查詢。
                    // 排序項按大小寫敏感對應不上、忽略大小寫能對應上（如 QA_ID 與 ORDER BY qa_id）時，查庫確認不區分大小寫再採用
                    if (pageSql.getOuterOrderBy() == null) {
                        AjSqlServerPageSql ignoreCase = AjSqlServerPageSql.parse(sql.getSql(), true);
                        if (ignoreCase != null && ignoreCase.getOuterOrderBy() != null
                                && isSqlServerCaseInsensitive(dataSourceId, connectionConfig)) {
                            pageSql = ignoreCase;
                        }
                    }
                    if (pageSql.getOuterOrderBy() == null) {
                        throw exception(AJ_DATA_SET_PAGE_ORDER_NOT_COLUMN, type.getType());
                    }
                    countSql = AjSqlTemplate.replaceSql(sql, with + "select count_big(1) as count from (" + body + countSuffix);
                    sql = AjSqlTemplate.replaceSql(sql, with + "select * from (" + body + "\n) as gaeaPage order by "
                            + pageSql.getOuterOrderBy());
                } else {
                    sql = AjSqlTemplate.replaceSql(sql, with + body); // 去掉了末尾分號
                    countSql = AjSqlTemplate.replaceSql(sql, with + "select count_big(1) as count from (" + body
                            + "\nOFFSET 0 ROWS" + countSuffix);
                }
            } else {
                countSql = AjSqlTemplate.wrap(sql, countPrefix, countSuffix);
            }
            List<JSONObject> count = query(dataSourceId, connectionConfig, countSql, null);
            result.setTotal(readCount(count));
            long offset = (page.getPageNo() - 1L) * page.getPageSize();
            sql = pageType == AjDataSourceTypeEnum.MYSQL ? AjSqlTemplate.wrap(sql, "", "\n limit " + offset + "," + page.getPageSize())
                    : AjSqlTemplate.paginate(sql, PAGE_DIALECTS.get(pageType), offset, page.getPageSize());
        }
        // 3. 查詢資料行；呼叫方要列名時（測試預覽）一併寫入結果集的列名，0 行時也有
        result.setList(query(dataSourceId, connectionConfig, sql, query.getColumns()));
        return result;
    }

    /**
     * SQL Server 庫的預設排序規則是否不區分大小寫：經同一連線池執行固定查詢 {@link #SQL_SERVER_CASE_INSENSITIVE_SQL}，
     * 按資料庫返回的排序規則屬性判斷，不按排序規則名稱推斷；查不到（null）按區分大小寫處理。
     * SQL Server 按庫的排序規則解析查詢裡的列名、別名
     */
    private boolean isSqlServerCaseInsensitive(Long dataSourceId, AjJdbcConnectionConfig config) {
        BoundSql sql = AjSqlTemplate.parse(SQL_SERVER_CASE_INSENSITIVE_SQL, config.getJdbcUrl(),
                Collections.emptyMap(), Collections.emptyMap(), Collections.emptySet());
        List<JSONObject> rows = query(dataSourceId, config, sql, null);
        return CollUtil.isNotEmpty(rows) && (rows.get(0).getIntValue("style") & 1) == 1;
    }

    /**
     * 分頁用的資料來源型別：專用型別為型別本身；通用 jdbc 型別按連線串字首（去首尾空白、不區分大小寫）對應已支援的型別，
     * 只認下列芋道國產信創資料庫文件（UP-F16）給出的連線串及 Apache Hive，其餘仍為 jdbc（不支援分頁）：
     * 1. jdbc:sap: → SAP HANA
     * 2. jdbc:mysql:、jdbc:mariadb: → MySQL：含文件裡用 MySQL 驅動連線的 OceanBase、TiDB、PolarDB MySQL 版、PolarDB-X
     * 3. jdbc:postgresql:、jdbc:highgo:、jdbc:opengauss:、jdbc:gaussdb: → PostgreSQL：含瀚高、openGauss、MogDB、
     *    GaussDB（PG 相容庫）、Vastbase G100（p 版驅動、PG 相容模式）、PolarDB PostgreSQL 版；同宿主 JdbcUtils#getDbType 把
     *    HIGH_GO、OPENGAUSS、GAUSS_DB 歸為 POSTGRE_SQL
     * 4. jdbc:kingbase8: → 人大金倉，jdbc:dm: → 達夢，同各自的專用型別
     * 5. jdbc:oscar:（神通）→ MySQL 的 limit 偏移量,條數：同 MyBatis Plus 的 DbType.OSCAR（mysqlSameType，MySqlDialect）；
     *    count 寫法另見 {@link #isGenericOscar}
     * 6. jdbc:hive2:（Apache Hive，HiveServer2 驅動 org.apache.hive.jdbc.HiveDriver）→ MySQL：Hive 2.0 起支援
     *    LIMIT 偏移量,行數（兩者須是非負整數常量），MySQL 分支寫入的正是文字常量；count 同 MySQL。
     *    不用 MyBatis Plus 的 Hive2Dialect：它包一層 ROW_NUMBER() OVER()（無排序），結果多一列 ROW_ID
     *
     * 不認：PolarDB PostgreSQL 版（相容 Oracle）的 jdbc:polardb:，文件標明暫不支援；Vastbase v 版的 jdbc:vastbase:，文件未適配；
     * TongRDS、BES CacheDB 是 Redis 協議，不走 JDBC。不用 MyBatis Plus 的 JdbcUtils#getDbType 識別：認不出的連線串會把完整 URL
     * （可能帶口令）打到 warn 日誌，且會放開文件未驗證的型別
     */
    private static AjDataSourceTypeEnum getPageType(AjDataSourceTypeEnum type, String jdbcUrl) {
        if (type != AjDataSourceTypeEnum.JDBC) {
            return type;
        }
        if (StrUtil.startWithIgnoreCase(jdbcUrl, "jdbc:sap:")) {
            return AjDataSourceTypeEnum.SAP_HANA;
        }
        if (StrUtil.startWithAnyIgnoreCase(jdbcUrl, "jdbc:mysql:", "jdbc:mariadb:", OSCAR_URL_PREFIX, "jdbc:hive2:")) {
            return AjDataSourceTypeEnum.MYSQL;
        }
        if (StrUtil.startWithAnyIgnoreCase(jdbcUrl, "jdbc:postgresql:", "jdbc:highgo:", "jdbc:opengauss:", "jdbc:gaussdb:")) {
            return AjDataSourceTypeEnum.POSTGRESQL;
        }
        if (StrUtil.startWithIgnoreCase(jdbcUrl, "jdbc:kingbase8:")) {
            return AjDataSourceTypeEnum.KINGBASE;
        }
        if (StrUtil.startWithIgnoreCase(jdbcUrl, "jdbc:dm:")) {
            return AjDataSourceTypeEnum.DAMENG;
        }
        return type;
    }

    /**
     * 是否通用 jdbc 型別連線神通（jdbc:oscar:）：分頁按 MySQL（見 {@link #getPageType}），count 同 HANA、達夢，
     * 列不起別名、表別名前不寫 as（MyBatis Plus 的 count 也不在表別名前寫 as），按第一列讀取總數
     */
    private static boolean isGenericOscar(AjDataSourceTypeEnum type, String jdbcUrl) {
        return type == AjDataSourceTypeEnum.JDBC && StrUtil.startWithIgnoreCase(jdbcUrl, OSCAR_URL_PREFIX);
    }

    /**
     * 是否 SQL Server：專用型別，或通用 jdbc 型別填微軟碟機動的 jdbc:sqlserver: 連線串
     */
    private static boolean isSqlServer(AjDataSourceTypeEnum type, String jdbcUrl) {
        return type == AjDataSourceTypeEnum.SQL_SERVER
                || (type == AjDataSourceTypeEnum.JDBC && StrUtil.startWithIgnoreCase(jdbcUrl, "jdbc:sqlserver:"));
    }

    /**
     * 讀取 count 查詢的結果：優先取 count 列，否則取第一列；沒有結果為 0
     */
    private static long readCount(List<JSONObject> rows) {
        if (CollUtil.isEmpty(rows)) {
            return 0;
        }
        JSONObject row = rows.get(0);
        if (row.containsKey("count")) {
            return row.getLongValue("count");
        }
        return row.isEmpty() ? 0 : row.getLongValue(row.keySet().iterator().next());
    }

    /**
     * 執行一條查詢語句，同 AJ-Report 的 executeRelationalDb：prepareStatement(sql).executeQuery()；引數改為繫結值
     *
     * 預設不設只讀、超時、最大行數（同源）；配置了 yudao.report.ajreport.sql 的 read-only、query-timeout-seconds、max-rows 時才生效
     *
     * @param dataSourceId 資料來源編號，連線池的鍵
     * @param config       連線配置
     * @param boundSql     語句及繫結值，見 {@link AjSqlTemplate#parse}
     * @param columns      不為 null 時，依次寫入結果集後設資料的列名（getColumnLabel），查詢 0 行時也寫入，見 {@link AjDataSourceQuery#getColumns()}
     * @return 結果，列名取 getColumnLabel
     */
    public List<JSONObject> query(Long dataSourceId, AjJdbcConnectionConfig config, BoundSql boundSql, List<String> columns) {
        // 1.1 讀取查詢限制：行數、超時、只讀，未配置時為 0 或 false（同源）
        String url = buildJdbcUrl(config);
        int maxRows = properties.getSql().getMaxRows();
        int timeoutSeconds = properties.getSql().getQueryTimeoutSeconds();
        boolean readOnly = properties.getSql().isReadOnly();
        boolean mysqlFamily = StrUtil.startWithAnyIgnoreCase(url, "jdbc:mysql:", "jdbc:mariadb:");
        // 1.2 從連線池取連線：連線都被佔用、等待超時時保留這個池；建不了連線時銷燬這個池，下次重新建立
        PoolHolder holder = getPool(dataSourceId, config, url);
        DruidDataSource pool = holder.getDataSource();
        Connection connection;
        try {
            connection = pool.getConnection();
        } catch (SQLException ex) {
            // 1.3 取連線失敗：等待超時保留池；池被關閉或建不了連線時記原因、移除池
            if (ex instanceof GetConnectionTimeoutException && ex.getCause() == null) {
                // 池本身可用，銷燬會斷開其他請求正在用的連線；Druid 的錯誤資訊附帶執行中的 SQL，不返回給呼叫方
                log.warn("[query][資料來源({}) 等待連線超時：活躍連線 {}，上限 {}]", dataSourceId, pool.getActiveCount(), pool.getMaxActive());
                throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, "連線池繁忙，等待 " + POOL_MAX_WAIT_MS + " 毫秒仍沒有空閒連線");
            }
            // 池已被關閉：其他請求建不了連線、銷燬了這個池（或資料來源已修改、刪除），Druid 只拋 DataSourceDisableException、
            // DataSourceClosedException。Druid 關閉時先置 enable=false 再置 closed=true，這時 isClosed() 可能還是 false，按異常型別識別。
            // 按記錄的銷燬原因報錯，沒有記錄時報 Druid 的原異常；不覆蓋已記錄的原因
            boolean closedByOthers = ex instanceof DataSourceDisableException || ex instanceof DataSourceClosedException || pool.isClosed();
            String reason = closedByOthers ? StrUtil.blankToDefault(holder.getFailure(), brief(ex)) : brief(ex);
            if (!closedByOthers) {
                holder.recordFailure(reason); // 先記原因再關閉，等這個池的請求被喚醒時能讀到；併發失敗時保留先記的
            }
            removePool(dataSourceId, holder); // 連不上的池不保留，下次重新建立；只移除這個池，已換成新池時不動
            log.warn("[query][資料來源({}) 取得連線失敗：{}]", dataSourceId, reason);
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, reason);
        }
        // 2. 執行查詢：按配置設只讀、超時、行數上限；行數多取一行，用來判斷是否超限
        try {
            // 2.1 只讀：設只讀並關閉自動提交，結束時回滾（見 4）
            if (readOnly) {
                setReadOnlyQuietly(connection);
                connection.setAutoCommit(false);
            }
            // 2.2 預編譯並繫結引數，設超時、行數上限
            try (PreparedStatement statement = connection.prepareStatement(boundSql.getSql())) {
                AjSqlTemplate.bind(statement, boundSql);
                if (timeoutSeconds > 0) {
                    statement.setQueryTimeout(timeoutSeconds);
                }
                if (maxRows > 0) {
                    statement.setMaxRows(maxRows + 1);
                }
                // 2.3 執行並讀取列名、資料行
                try (ResultSet rs = statement.executeQuery()) {
                    if (columns != null) {
                        columns.addAll(readColumns(rs.getMetaData()));
                    }
                    return readRows(rs, maxRows, url);
                } finally {
                    // 2.4 復原會話的行數限制
                    if (mysqlFamily && maxRows > 0) { // MySQL 驅動的 setMaxRows 會改會話的 SQL_SELECT_LIMIT，連線歸還前復原
                        resetMysqlSelectLimit(connection);
                    }
                }
            }
        } catch (SQLTimeoutException ex) {
            // 3.1 失敗處理：配置的超時給出專門的錯誤碼，其餘按執行失敗返回最內層異常的訊息
            if (timeoutSeconds > 0) {
                throw exception(AJ_DATA_SOURCE_QUERY_TIMEOUT, timeoutSeconds);
            }
            log.warn("[query][資料來源({}) 執行超時：{}]", dataSourceId, brief(ex));
            throw exception(AJ_DATA_SOURCE_EXECUTE_FAILED, brief(ex));
        } catch (SQLException ex) {
            // 3.2 執行失敗：WallFilter 拒絕時返回固定文案，其餘返回最內層異常的訊息
            if (StrUtil.startWith(ex.getMessage(), WALL_VIOLATION_PREFIX)) {
                // WallFilter 拒絕：訊息裡有完整 SQL 和引數（分享頁匿名可見），詳情只記日誌，返回固定文案；語法無法解析時原因在 cause 裡
                log.warn("[query][資料來源({}) SQL 被 WallFilter 拒絕：{}，原因：{}]", dataSourceId, ex.getMessage(), brief(ex));
                throw exception(AJ_DATA_SOURCE_EXECUTE_FAILED, WALL_VIOLATION_MESSAGE);
            }
            log.warn("[query][資料來源({}) 執行失敗：{}]", dataSourceId, brief(ex));
            throw exception(AJ_DATA_SOURCE_EXECUTE_FAILED, brief(ex));
        } finally {
            // 4. 回滾（只讀模式下關閉了自動提交）並把連線還給連線池
            rollbackAndClose(connection);
        }
    }

    /**
     * 讀取結果，每行按列的順序轉成 JSONObject
     *
     * @param rs      結果集
     * @param maxRows 最多行數，超過時報錯；0 表示不限制
     * @return 資料行，列名取 getColumnLabel（SQL 裡的別名優先）；值按列名 rs.getObject(label) 取（同 AJ-Report），
     *         列名重複（含只差大小寫，取決於驅動）時都取第一列的值；列名為空時按序號取
     */
    static List<JSONObject> readRows(ResultSet rs, int maxRows) throws SQLException {
        return readRows(rs, maxRows, null);
    }

    /**
     * 讀取結果，同 {@link #readRows(ResultSet, int)}；按連線串區分資料庫，無時區的日期時間列原樣輸出，見 {@link #LOCAL_DATE_TIME_TYPE_NAMES}
     *
     * @param jdbcUrl 連線串；為 null 時不區分資料庫
     */
    static List<JSONObject> readRows(ResultSet rs, int maxRows, String jdbcUrl) throws SQLException {
        // 1. 列名、列值的讀取方式
        ResultSetMetaData metaData = rs.getMetaData();
        int columnCount = metaData.getColumnCount();
        List<String> columns = new ArrayList<>(columnCount);
        byte[] valueKinds = new byte[columnCount];
        boolean special = false;
        for (int i = 1; i <= columnCount; i++) {
            columns.add(metaData.getColumnLabel(i));
            valueKinds[i - 1] = getValueKind(metaData, i, jdbcUrl);
            special |= valueKinds[i - 1] != VALUE_OBJECT;
        }
        // 有特殊讀取方式的列時，按列名定位實際取值的列（列名重複時是第一列），按那一列的讀取方式取值；只在讀行之前定位一次
        int[] valueIndexes = special ? new int[columnCount] : null;
        if (special) {
            for (int i = 1; i <= columnCount; i++) {
                String label = columns.get(i - 1);
                valueIndexes[i - 1] = StrUtil.isEmpty(label) ? i : rs.findColumn(label);
            }
        }
        // 2. 逐行讀取：讀到第 maxRows + 1 行時報超限，不截斷
        List<JSONObject> list = new ArrayList<>();
        while (rs.next()) {
            if (maxRows > 0 && list.size() >= maxRows) {
                throw exception(AJ_DATA_SOURCE_ROWS_EXCEED, maxRows);
            }
            JSONObject row = new JSONObject();
            for (int i = 1; i <= columnCount; i++) {
                String label = columns.get(i - 1);
                row.put(label, dealResult(readValue(rs, i, label, valueKinds, valueIndexes)));
            }
            list.add(row);
        }
        return list;
    }

    /**
     * 結果集的列名，按列的順序，同 {@link #readRows} 的列名（getColumnLabel）；不讀取資料行
     */
    static List<String> readColumns(ResultSetMetaData metaData) throws SQLException {
        int columnCount = metaData.getColumnCount();
        List<String> columns = new ArrayList<>(columnCount);
        for (int i = 1; i <= columnCount; i++) {
            columns.add(metaData.getColumnLabel(i));
        }
        return columns;
    }

    /**
     * 讀取一列的值：按列名 getObject（同 AJ-Report），列名為空時按序號取
     *
     * Oracle 官方驅動的 TIMESTAMP WITH (LOCAL) TIME ZONE 列，getObject 返回的 oracle.sql.TIMESTAMPTZ、TIMESTAMPLTZ
     * 要帶連線才能轉換（源原樣輸出驅動物件），改用 getTimestamp 取同一時刻，再同其他時間格式化。
     * 無時區的日期時間列（見 {@link #LOCAL_DATE_TIME_TYPE_NAMES}）用 getObject(LocalDateTime) 取牆上時間，不經 JVM 時區，
     * 按 yyyy-MM-dd HH:mm:ss 輸出（同 Timestamp 原來的格式，東八區 JVM 下輸出不變）；驅動不支援時退回按 UTC 日曆 getTimestamp
     * （見 {@link #formatLocalDateTime}），同一次讀取的後續行不再嘗試。SQL Server 的 datetimeoffset 用 getObject(OffsetDateTime)
     * 保留原偏移，按 ISO 8601 輸出（驅動物件 microsoft.sql.DateTimeOffset 原樣交給 Jackson 會序列化成帶毫秒數的物件）；
     * 舊驅動不支援這種轉換時（見 {@link #isUnsupportedConversion}）退回按列名 getObject，同改動前輸出驅動物件，後續行不再嘗試。
     * 讀取方式看按列名實際取值的那一列（列名重複時是第一列），不是目前序號的列
     *
     * @param valueKinds   各列值的讀取方式，見 {@link #getValueKind}；退回舊方式時會改寫
     * @param valueIndexes 按列名實際取值的列序號；沒有特殊讀取方式的列時為 null，不需要定位
     */
    private static Object readValue(ResultSet rs, int index, String label, byte[] valueKinds, int[] valueIndexes)
            throws SQLException {
        if (valueIndexes != null) {
            int valueIndex = valueIndexes[index - 1];
            switch (valueKinds[valueIndex - 1]) {
                case VALUE_ORACLE_TIME_ZONE:
                    return rs.getTimestamp(valueIndex);
                case VALUE_LOCAL_DATE_TIME:
                    LocalDateTime localDateTime;
                    try {
                        localDateTime = rs.getObject(valueIndex, LocalDateTime.class);
                    } catch (SQLException | AbstractMethodError ex) { // 舊驅動未實現 JDBC 4.2 的 getObject(int, Class)
                        log.debug("[readValue][第 {} 列不支援 getObject(LocalDateTime)，改用 getTimestamp：{}]", valueIndex, brief(ex));
                        valueKinds[valueIndex - 1] = VALUE_LOCAL_DATE_TIME_LEGACY;
                        return formatLocalDateTime(rs, valueIndex);
                    }
                    return localDateTime != null ? LOCAL_DATE_TIME_FORMATTER.format(localDateTime) : null;
                case VALUE_LOCAL_DATE_TIME_LEGACY:
                    return formatLocalDateTime(rs, valueIndex);
                case VALUE_OFFSET_DATE_TIME:
                    try {
                        return rs.getObject(valueIndex, OffsetDateTime.class);
                    } catch (SQLException | AbstractMethodError ex) {
                        if (!isUnsupportedConversion(ex)) {
                            throw ex;
                        }
                        log.debug("[readValue][第 {} 列不支援 getObject(OffsetDateTime)，改用 getObject：{}]", valueIndex, brief(ex));
                        valueKinds[valueIndex - 1] = VALUE_OBJECT;
                    }
                    break;
                default:
                    break;
            }
        }
        return StrUtil.isEmpty(label) ? rs.getObject(index) : rs.getObject(label);
    }

    /**
     * 按 getTimestamp 取無時區的日期時間列（驅動不支援 getObject(LocalDateTime) 時）：驅動按固定的 UTC 日曆解碼，再按 UTC 取年月日時分秒。
     * 不經 JVM 預設時區：按預設時區解碼時，落在它夏令時跳過時段的牆上時間（如洛杉磯的 2026-03-08 02:30）會被順延 1 小時
     */
    private static String formatLocalDateTime(ResultSet rs, int index) throws SQLException {
        Calendar calendar = new GregorianCalendar(UTC_TIME_ZONE); // 驅動可能改寫傳入的日曆，每次新建
        java.sql.Timestamp timestamp = rs.getTimestamp(index, calendar);
        if (timestamp == null) {
            return null;
        }
        calendar.setTimeInMillis(timestamp.getTime());
        return LOCAL_DATE_TIME_FORMATTER.format(LocalDateTime.of(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1,
                calendar.get(Calendar.DAY_OF_MONTH), calendar.get(Calendar.HOUR_OF_DAY),
                calendar.get(Calendar.MINUTE), calendar.get(Calendar.SECOND)));
    }

    /**
     * 是否是驅動不支援這種取值方式的錯誤：未實現 JDBC 4.1 的 getObject(int, Class)（如 sqljdbc4 拋 AbstractMethodError）、
     * 明確不支援（SQLFeatureNotSupportedException），或不支援轉成目標型別（mssql-jdbc 拋 SQLServerException，
     * 12.x 的 SQLState 是 22005，8.x 是 null）。
     * 連線中斷（SQLState 08）、事務回滾（40）、超時、取消等不算，原樣丟擲，不掩蓋真實的 IO 錯誤
     */
    private static boolean isUnsupportedConversion(Throwable ex) {
        if (ex instanceof AbstractMethodError || ex instanceof SQLFeatureNotSupportedException) {
            return true;
        }
        if (!(ex instanceof SQLException) || ex instanceof SQLTransientException
                || ex instanceof SQLRecoverableException || ex instanceof SQLNonTransientConnectionException) {
            return false;
        }
        String sqlState = ((SQLException) ex).getSQLState();
        return sqlState == null || !(sqlState.startsWith("08") || sqlState.startsWith("40") || sqlState.startsWith("HYT")
                || "HY008".equals(sqlState) || "57014".equals(sqlState));
    }

    /**
     * 列值的讀取方式
     *
     * @param jdbcUrl 連線串；為 null 時只識別 Oracle 帶時區的列（列型別是 Oracle 驅動專有的）
     */
    private static byte getValueKind(ResultSetMetaData metaData, int index, String jdbcUrl) throws SQLException {
        int columnType = metaData.getColumnType(index);
        if (columnType == ORACLE_TIMESTAMPTZ || columnType == ORACLE_TIMESTAMPLTZ) {
            return VALUE_ORACLE_TIME_ZONE;
        }
        if (jdbcUrl == null) {
            return VALUE_OBJECT;
        }
        if (columnType == SQL_SERVER_DATETIMEOFFSET && StrUtil.startWithIgnoreCase(jdbcUrl, "jdbc:sqlserver:")) {
            return VALUE_OFFSET_DATE_TIME;
        }
        // 只對 Types.TIMESTAMP 的列查型別名：Types.DATE 的列（如 Oracle mapDateToTimestamp=false 時的 DATE）保持只輸出日期；
        // 也不對每一列都調 getColumnTypeName（PostgreSQL 驅動遇到非內建型別要查 pg_catalog）
        if (columnType != Types.TIMESTAMP) {
            return VALUE_OBJECT;
        }
        for (Map.Entry<String, List<String>> entry : LOCAL_DATE_TIME_TYPE_NAMES.entrySet()) {
            if (StrUtil.startWithIgnoreCase(jdbcUrl, entry.getKey())) {
                String typeName = metaData.getColumnTypeName(index);
                return CollUtil.contains(entry.getValue(), name -> name.equalsIgnoreCase(typeName))
                        ? VALUE_LOCAL_DATE_TIME : VALUE_OBJECT;
            }
        }
        return VALUE_OBJECT;
    }

    /**
     * 處理結果值的型別
     *
     * 1. 移植自 AJ-Report：oracle.sql.TIMESTAMP 無法直接序列化，先轉成時間
     * 2. 日期時間統一轉成字串，與 AJ-Report 介面的輸出一致（它的 Jackson 配置是 date-format: yyyy-MM-dd HH:mm:ss，
     *    且不把日期寫成時間戳）。宿主的 Jackson 會把日期時間寫成毫秒數，不轉換的話圖表、表格、Excel 裡顯示的都是數字：
     *    java.sql.Date → yyyy-MM-dd；java.sql.Time → HH:mm:ss；Timestamp、java.util.Date → yyyy-MM-dd HH:mm:ss，
     *    按 GMT+8 顯示（同它的 time-zone: GMT+8，不隨 JVM 時區變化）；
     *    LocalDateTime → yyyy-MM-ddTHH:mm:ss；LocalDate → yyyy-MM-dd；LocalTime → HH:mm:ss；帶時區的 → ISO 8601。
     *    按 GMT+8 顯示只對絕對時刻成立；SQL Server、Oracle、PostgreSQL 無時區的日期時間列在 {@link #readValue} 按牆上時間轉好，不到這裡
     */
    public static Object dealResult(Object result) {
        if (result == null) {
            return null;
        }
        // 1. Oracle 的 TIMESTAMP 先轉成 java.sql.Timestamp；按反射呼叫，不依賴 Oracle 驅動
        if ("oracle.sql.TIMESTAMP".equals(result.getClass().getName())) {
            try {
                result = result.getClass().getMethod("timestampValue").invoke(result);
            } catch (ReflectiveOperationException | ClassCastException ex) {
                return String.valueOf(result);
            }
        }
        // 2. 舊的日期時間型別：java.sql.Date、Time 用自身格式，其餘 Date（含 Timestamp）按 GMT+8 的 yyyy-MM-dd HH:mm:ss
        if (result instanceof java.sql.Date || result instanceof java.sql.Time) {
            return result.toString();
        }
        if (result instanceof Date) { // 含 java.sql.Timestamp
            SimpleDateFormat format = new SimpleDateFormat(DATE_TIME_PATTERN);
            format.setTimeZone(TimeZone.getTimeZone(DATE_TIME_ZONE));
            return format.format((Date) result);
        }
        // 3. java.time 型別：ISO 格式
        if (result instanceof LocalDateTime) {
            return DateTimeFormatter.ISO_LOCAL_DATE_TIME.format((LocalDateTime) result);
        }
        if (result instanceof LocalDate) {
            return result.toString();
        }
        if (result instanceof LocalTime) {
            return DateTimeFormatter.ISO_LOCAL_TIME.format((LocalTime) result);
        }
        if (result instanceof OffsetDateTime) {
            return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format((OffsetDateTime) result);
        }
        if (result instanceof ZonedDateTime) {
            return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format((ZonedDateTime) result);
        }
        // 4. 其他型別原樣返回
        return result;
    }

    /**
     * 把連線設為只讀；驅動不支援只讀提示時忽略，不落庫仍由關閉自動提交、結束後回滾保證
     *
     * @param connection 連線
     */
    private static void setReadOnlyQuietly(Connection connection) {
        try {
            connection.setReadOnly(true);
        } catch (SQLException ex) { // 個別驅動不支援只讀提示，不影響查詢
            log.debug("[setReadOnlyQuietly][驅動不支援只讀連線：{}]", ex.getMessage());
        }
    }

    /**
     * 復原 MySQL 會話的 SQL_SELECT_LIMIT：setMaxRows 改的是會話變數，不復原的話池裡這個連線後續的查詢也會被截斷
     *
     * @param connection 連線
     */
    private static void resetMysqlSelectLimit(Connection connection) {
        try (Statement statement = connection.createStatement()) {
            statement.execute(MYSQL_RESET_SELECT_LIMIT_SQL);
        } catch (SQLException ex) {
            log.warn("[resetMysqlSelectLimit][復原 SQL_SELECT_LIMIT 失敗：{}]", ex.getMessage());
        }
    }

    /**
     * 結束查詢：未自動提交時回滾並恢復自動提交，再關閉（歸還連線池）；失敗只記日誌，不覆蓋查詢本身的結果或異常
     *
     * @param connection 連線
     */
    private static void rollbackAndClose(Connection connection) {
        // 1. 只讀模式關閉了自動提交：回滾後恢復，歸還給池的連線狀態與借出前一致
        try {
            if (!connection.getAutoCommit()) {
                connection.rollback();
                connection.setAutoCommit(true);
            }
        } catch (SQLException ex) {
            log.debug("[rollbackAndClose][回滾失敗：{}]", ex.getMessage());
        }
        // 2. 關閉即歸還連線池
        try {
            connection.close();
        } catch (SQLException ex) {
            log.debug("[rollbackAndClose][關閉連線失敗：{}]", ex.getMessage());
        }
    }

    /**
     * 錯誤資訊：只取最內層異常的訊息，去掉換行並限長，不帶堆疊
     */
    public static String brief(Throwable ex) {
        Throwable root = ex;
        while (root != null && root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root == null ? null : root.getMessage();
        if (StrUtil.isBlank(message)) {
            message = root == null ? "未知錯誤" : root.getClass().getSimpleName();
        }
        return StrUtil.maxLength(message.replaceAll("\\s+", " ").trim(), MAX_ERROR_LENGTH);
    }

    /**
     * 連線用的 JDBC URL：只驗證非空；首尾空白已由 {@link AjJdbcConnectionConfig#of} 去掉
     */
    private static String buildJdbcUrl(AjJdbcConnectionConfig config) {
        if (StrUtil.isBlank(config.getJdbcUrl())) {
            throw exception(AJ_PARAM_REQUIRED, "jdbcUrl");
        }
        return config.getJdbcUrl();
    }

    /**
     * 連線池及其連線配置的指紋
     */
    @Getter
    @RequiredArgsConstructor
    private static final class PoolHolder {

        /**
         * 連線配置的 SHA-256 摘要，見 {@link AjJdbcManager#getPool}
         */
        private final String fingerprint;
        /**
         * 連線池
         */
        private final DruidDataSource dataSource;
        /**
         * 建立連線失敗的原因：池因此銷燬前設定，同時在等這個池的請求按它報錯，見 {@link AjJdbcManager#query(Long, AjJdbcConnectionConfig, BoundSql, List)}
         */
        private final AtomicReference<String> failure = new AtomicReference<>();

        public String getFailure() {
            return failure.get();
        }

        /**
         * 記錄建立連線失敗的原因：只記第一次，併發失敗時保留先記的
         */
        public void recordFailure(String reason) {
            failure.compareAndSet(null, reason);
        }

    }

}
