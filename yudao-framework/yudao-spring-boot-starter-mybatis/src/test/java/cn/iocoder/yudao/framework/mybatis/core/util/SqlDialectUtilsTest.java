package cn.iocoder.yudao.framework.mybatis.core.util;

import cn.hutool.core.exceptions.UtilException;
import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.mybatis.core.type.OracleClobTypeHandler;
import cn.iocoder.yudao.framework.mybatis.core.util.SqlDialectUtils.Dialect;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlSource;
import org.apache.ibatis.scripting.xmltags.XMLLanguageDriver;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.type.JdbcType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

/**
 * {@link SqlDialectUtils} 的單元測試
 *
 * @author 芋道原始碼
 */
public class SqlDialectUtilsTest {

    private static final String P = "${@cn.iocoder.yudao.framework.mybatis.core.util.SqlDialectUtils@";

    /**
     * 輸出日期運算片段的資料庫型別
     */
    private static final List<DbType> DATE_DB_TYPES = List.of(DbType.MYSQL, DbType.MARIADB, DbType.OCEAN_BASE,
            DbType.H2, DbType.DM, DbType.POSTGRE_SQL, DbType.KINGBASE_ES, DbType.OPENGAUSS, DbType.GAUSS_DB,
            DbType.ORACLE, DbType.SQL_SERVER, DbType.OSCAR);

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

    // ========== SQL 片段 ==========

    @Test
    public void testFormatDate() {
        assertEquals("DATE_FORMAT(create_time, '%Y-%m-%d')", SqlDialectUtils.formatDate(Dialect.ORIGINAL, "create_time"));
        assertEquals("TO_CHAR(t.create_time, 'YYYY-MM-DD')", SqlDialectUtils.formatDate(Dialect.POSTGRESQL, "t.create_time"));
        assertEquals("TO_CHAR(create_time, 'YYYY-MM-DD')", SqlDialectUtils.formatDate(Dialect.ORACLE, "create_time"));
        assertEquals("CONVERT(varchar(10), create_time, 23)", SqlDialectUtils.formatDate(Dialect.SQLSERVER, "create_time"));
        // 達夢：原有片段；神通：沒有 DATE_FORMAT
        assertEquals("DATE_FORMAT(create_time, '%Y-%m-%d')", SqlDialectUtils.formatDate(Dialect.DM, "create_time"));
        assertEquals("TO_CHAR(create_time, 'YYYY-MM-DD')", SqlDialectUtils.formatDate(Dialect.OSCAR, "create_time"));
    }

    @Test
    public void testFormatYearMonth() {
        assertEquals("DATE_FORMAT(order_date, '%Y%m')", SqlDialectUtils.formatYearMonth(Dialect.ORIGINAL, "order_date"));
        assertEquals("TO_CHAR(order_date, 'YYYYMM')", SqlDialectUtils.formatYearMonth(Dialect.POSTGRESQL, "order_date"));
        assertEquals("TO_CHAR(order_date, 'YYYYMM')", SqlDialectUtils.formatYearMonth(Dialect.ORACLE, "order_date"));
        assertEquals("CONVERT(varchar(6), order_date, 112)", SqlDialectUtils.formatYearMonth(Dialect.SQLSERVER, "order_date"));
        assertEquals("DATE_FORMAT(order_date, '%Y%m')", SqlDialectUtils.formatYearMonth(Dialect.DM, "order_date"));
        assertEquals("TO_CHAR(order_date, 'YYYYMM')", SqlDialectUtils.formatYearMonth(Dialect.OSCAR, "order_date"));
    }

    @Test
    public void testFormatYearDashMonth() {
        // 原有片段：與 formatDate、formatYearMonth 同族的 DATE_FORMAT；%m 為補零的兩位月份（%c 不補零），不再使用達夢無法解析的單引數 CONCAT
        assertEquals("DATE_FORMAT(pay_time, '%Y-%m')", SqlDialectUtils.formatYearDashMonth(Dialect.ORIGINAL, "pay_time"));
        assertEquals("DATE_FORMAT(pay_time, '%Y-%m')", SqlDialectUtils.formatYearDashMonth(Dialect.H2, "pay_time"));
        assertEquals("TO_CHAR(pay_time, 'YYYY-MM')", SqlDialectUtils.formatYearDashMonth(Dialect.POSTGRESQL, "pay_time"));
        assertEquals("TO_CHAR(pay_time, 'YYYY-MM')", SqlDialectUtils.formatYearDashMonth(Dialect.ORACLE, "pay_time"));
        assertEquals("CONVERT(varchar(7), pay_time, 120)", SqlDialectUtils.formatYearDashMonth(Dialect.SQLSERVER, "pay_time"));
        assertEquals("DATE_FORMAT(pay_time, '%Y-%m')", SqlDialectUtils.formatYearDashMonth(Dialect.DM, "pay_time"));
        assertEquals("TO_CHAR(pay_time, 'YYYY-MM')", SqlDialectUtils.formatYearDashMonth(Dialect.OSCAR, "pay_time"));
        for (Dialect dialect : Dialect.values()) {
            assertFalse(SqlDialectUtils.formatYearDashMonth(dialect, "pay_time").contains("CONCAT("), dialect.name());
        }
    }

    @Test
    public void testDate() {
        // 原有片段：標準 CAST AS DATE，不再使用達夢不支援的 DATE 函式
        assertEquals("CAST(send_time AS DATE)", SqlDialectUtils.date(Dialect.ORIGINAL, "send_time"));
        assertEquals("TO_CHAR(send_time, 'YYYY-MM-DD')", SqlDialectUtils.date(Dialect.POSTGRESQL, "send_time"));
        assertEquals("TO_CHAR(send_time, 'YYYY-MM-DD')", SqlDialectUtils.date(Dialect.ORACLE, "send_time"));
        assertEquals("CONVERT(varchar(10), send_time, 23)", SqlDialectUtils.date(Dialect.SQLSERVER, "send_time"));
        // 與 castDateText 的契約一致：原路徑返回日期值，新方言返回 yyyy-MM-dd 文字
        for (Dialect dialect : Dialect.values()) {
            assertEquals(SqlDialectUtils.castDateText(dialect, "t.send_time"), SqlDialectUtils.date(dialect, "t.send_time"));
        }
    }

    @Test
    public void testCastDateText() {
        assertEquals("CAST(create_time AS DATE)", SqlDialectUtils.castDateText(Dialect.ORIGINAL, "create_time"));
        assertEquals("TO_CHAR(create_time, 'YYYY-MM-DD')", SqlDialectUtils.castDateText(Dialect.POSTGRESQL, "create_time"));
        assertEquals("TO_CHAR(create_time, 'YYYY-MM-DD')", SqlDialectUtils.castDateText(Dialect.ORACLE, "create_time"));
        assertEquals("CONVERT(varchar(10), create_time, 23)", SqlDialectUtils.castDateText(Dialect.SQLSERVER, "create_time"));
        assertEquals("CAST(create_time AS DATE)", SqlDialectUtils.castDateText(Dialect.DM, "create_time"));
        // 神通：CAST AS DATE 保留時分秒，不能按天分組
        assertEquals("TO_CHAR(create_time, 'YYYY-MM-DD')", SqlDialectUtils.castDateText(Dialect.OSCAR, "create_time"));
    }

    @Test
    public void testCastDate() {
        assertEquals("CAST(create_time AS DATE)", SqlDialectUtils.castDate(Dialect.ORIGINAL, "create_time"));
        assertEquals("CAST(create_time AS DATE)", SqlDialectUtils.castDate(Dialect.POSTGRESQL, "create_time"));
        assertEquals("TRUNC(create_time)", SqlDialectUtils.castDate(Dialect.ORACLE, "create_time"));
        assertEquals("CAST(create_time AS DATE)", SqlDialectUtils.castDate(Dialect.SQLSERVER, "create_time"));
        assertEquals("CAST(create_time AS DATE)", SqlDialectUtils.castDate(Dialect.DM, "create_time"));
        assertEquals("TRUNC(create_time)", SqlDialectUtils.castDate(Dialect.OSCAR, "create_time"));
    }

    @Test
    public void testDayStart() {
        assertEquals("CAST(t.create_time AS DATE)", SqlDialectUtils.dayStart(Dialect.ORIGINAL, "t.create_time"));
        assertEquals("CAST(CAST(t.create_time AS DATE) AS TIMESTAMP)", SqlDialectUtils.dayStart(Dialect.POSTGRESQL, "t.create_time"));
        assertEquals("CAST(TRUNC(t.create_time) AS TIMESTAMP)", SqlDialectUtils.dayStart(Dialect.ORACLE, "t.create_time"));
        assertEquals("CAST(CAST(t.create_time AS DATE) AS datetime2)", SqlDialectUtils.dayStart(Dialect.SQLSERVER, "t.create_time"));
        assertEquals("CAST(t.create_time AS DATE)", SqlDialectUtils.dayStart(Dialect.H2, "t.create_time"));
        assertEquals("CAST(t.create_time AS DATE)", SqlDialectUtils.dayStart(Dialect.DM, "t.create_time"));
        assertEquals("CAST(TRUNC(t.create_time) AS TIMESTAMP)", SqlDialectUtils.dayStart(Dialect.OSCAR, "t.create_time"));
    }

    @Test
    public void testMonth() {
        assertEquals("MONTH(order_date)", SqlDialectUtils.month(Dialect.ORIGINAL, "order_date"));
        assertEquals("CAST(EXTRACT(MONTH FROM order_date) AS INTEGER)", SqlDialectUtils.month(Dialect.POSTGRESQL, "order_date"));
        assertEquals("EXTRACT(MONTH FROM order_date)", SqlDialectUtils.month(Dialect.ORACLE, "order_date"));
        assertEquals("MONTH(order_date)", SqlDialectUtils.month(Dialect.SQLSERVER, "order_date"));
        assertEquals("MONTH(order_date)", SqlDialectUtils.month(Dialect.DM, "order_date"));
        assertEquals("EXTRACT(MONTH FROM order_date)", SqlDialectUtils.month(Dialect.OSCAR, "order_date"));
    }

    @Test
    public void testYear() {
        assertEquals("YEAR(return_time)", SqlDialectUtils.year(Dialect.ORIGINAL, "return_time"));
        assertEquals("CAST(EXTRACT(YEAR FROM return_time) AS INTEGER)", SqlDialectUtils.year(Dialect.POSTGRESQL, "return_time"));
        assertEquals("EXTRACT(YEAR FROM return_time)", SqlDialectUtils.year(Dialect.ORACLE, "return_time"));
        assertEquals("YEAR(return_time)", SqlDialectUtils.year(Dialect.SQLSERVER, "return_time"));
        assertEquals("YEAR(return_time)", SqlDialectUtils.year(Dialect.DM, "return_time"));
        assertEquals("EXTRACT(YEAR FROM return_time)", SqlDialectUtils.year(Dialect.OSCAR, "return_time"));
    }

    @Test
    public void testDayOfMonth() {
        assertEquals("DAYOFMONTH(birthday)", SqlDialectUtils.dayOfMonth(Dialect.ORIGINAL, "birthday"));
        assertEquals("CAST(EXTRACT(DAY FROM birthday) AS INTEGER)", SqlDialectUtils.dayOfMonth(Dialect.POSTGRESQL, "birthday"));
        assertEquals("EXTRACT(DAY FROM birthday)", SqlDialectUtils.dayOfMonth(Dialect.ORACLE, "birthday"));
        assertEquals("DAY(birthday)", SqlDialectUtils.dayOfMonth(Dialect.SQLSERVER, "birthday"));
        assertEquals("DAYOFMONTH(birthday)", SqlDialectUtils.dayOfMonth(Dialect.DM, "birthday"));
        // 神通：沒有 DAY 函式
        assertEquals("EXTRACT(DAY FROM birthday)", SqlDialectUtils.dayOfMonth(Dialect.OSCAR, "birthday"));
    }

    @Test
    public void testHour() {
        assertEquals("HOUR(t.create_time)", SqlDialectUtils.hour(Dialect.ORIGINAL, "t.create_time"));
        assertEquals("CAST(EXTRACT(HOUR FROM t.create_time) AS INTEGER)", SqlDialectUtils.hour(Dialect.POSTGRESQL, "t.create_time"));
        // Oracle：DATE 不支援 EXTRACT(HOUR)，先轉為 TIMESTAMP(9)，避免預設精度 6 將小數秒進位到下一小時
        assertEquals("EXTRACT(HOUR FROM CAST(t.create_time AS TIMESTAMP(9)))", SqlDialectUtils.hour(Dialect.ORACLE, "t.create_time"));
        assertEquals("DATEPART(HOUR, t.create_time)", SqlDialectUtils.hour(Dialect.SQLSERVER, "t.create_time"));
        assertEquals("HOUR(t.create_time)", SqlDialectUtils.hour(Dialect.H2, "t.create_time"));
        assertEquals("HOUR(t.create_time)", SqlDialectUtils.hour(Dialect.DM, "t.create_time"));
        assertEquals("HOUR(t.create_time)", SqlDialectUtils.hour(Dialect.OSCAR, "t.create_time"));
    }

    @Test
    public void testCustomerDealCycle() {
        String original = "COALESCE(TRUNCATE(AVG(TIMESTAMPDIFF(DAY, customer.create_time, contract.order_date)), 1), 0)";
        assertEquals(original, SqlDialectUtils.customerDealCycle(Dialect.ORIGINAL, "customer.create_time", "contract.order_date"));
        // PostgreSQL：兩個 TIMESTAMP 相減為 interval，EXTRACT(DAY) 即完整天數（向零截斷、保留負號），TRUNC 截斷保留 1 位
        assertEquals("COALESCE(TRUNC(AVG(CAST(EXTRACT(DAY FROM (CAST(contract.order_date AS TIMESTAMP) - "
                        + "CAST(customer.create_time AS TIMESTAMP))) AS NUMERIC)), 1), 0)",
                SqlDialectUtils.customerDealCycle(Dialect.POSTGRESQL, "customer.create_time", "contract.order_date"));
        // Oracle：升格為 TIMESTAMP(9)，DATE 與 TIMESTAMP(9) 均不丟失精度，INTERVAL 的 DAY 部分即完整天數
        assertEquals("COALESCE(TRUNC(AVG(EXTRACT(DAY FROM (CAST(contract.order_date AS TIMESTAMP(9)) - "
                        + "CAST(customer.create_time AS TIMESTAMP(9))))), 1), 0)",
                SqlDialectUtils.customerDealCycle(Dialect.ORACLE, "customer.create_time", "contract.order_date"));
        // SQL Server：DATEDIFF(DAY) 按時刻向零修正，DECIMAL 平均，ROUND(..., 1, 1) 截斷
        String beginTime = "CAST(CAST(customer.create_time AS datetime2(7)) AS time(7))";
        String endTime = "CAST(CAST(contract.order_date AS datetime2(7)) AS time(7))";
        String days = "DATEDIFF(DAY, customer.create_time, contract.order_date)";
        assertEquals("COALESCE(ROUND(AVG(CAST((CASE WHEN contract.order_date >= customer.create_time THEN "
                        + days + " - CASE WHEN " + endTime + " < " + beginTime + " THEN 1 ELSE 0 END ELSE "
                        + days + " + CASE WHEN " + endTime + " > " + beginTime + " THEN 1 ELSE 0 END END)"
                        + " AS DECIMAL(19, 4))), 1, 1), 0)",
                SqlDialectUtils.customerDealCycle(Dialect.SQLSERVER, "customer.create_time", "contract.order_date"));
        assertEquals(original, SqlDialectUtils.customerDealCycle(Dialect.DM, "customer.create_time", "contract.order_date"));
        // 神通：沒有 TIMESTAMPDIFF，兩個零點之間的 DATEDIFF('DAY') 按 time(6) 的時刻向零修正，NUMBER 平均，TRUNC 截斷
        String oscarBeginTime = "CAST(customer.create_time AS TIME(6))";
        String oscarEndTime = "CAST(contract.order_date AS TIME(6))";
        String oscarDays = "DATEDIFF('DAY', TRUNC(customer.create_time), TRUNC(contract.order_date))";
        assertEquals("COALESCE(TRUNC(AVG(CAST((CASE WHEN contract.order_date >= customer.create_time THEN "
                        + oscarDays + " - CASE WHEN " + oscarEndTime + " < " + oscarBeginTime + " THEN 1 ELSE 0 END ELSE "
                        + oscarDays + " + CASE WHEN " + oscarEndTime + " > " + oscarBeginTime + " THEN 1 ELSE 0 END END)"
                        + " AS NUMBER)), 1), 0)",
                SqlDialectUtils.customerDealCycle(Dialect.OSCAR, "customer.create_time", "contract.order_date"));
    }

    @Test
    public void testFromDual() {
        assertEquals("", SqlDialectUtils.fromDual(Dialect.ORIGINAL));
        assertEquals("", SqlDialectUtils.fromDual(Dialect.POSTGRESQL));
        assertEquals("FROM DUAL", SqlDialectUtils.fromDual(Dialect.ORACLE));
        assertEquals("", SqlDialectUtils.fromDual(Dialect.SQLSERVER));
        assertEquals("", SqlDialectUtils.fromDual(Dialect.OSCAR));
    }

    @Test
    public void testAuditUserId() {
        // 原有片段：MySQL、H2 共用，DECIMAL(20, 0) 可容納 Long 最大值
        assertEquals("CAST(CASE WHEN t.creator NOT REGEXP '[^0-9]' THEN NULLIF(t.creator, '') END AS DECIMAL(20, 0))",
                SqlDialectUtils.auditUserId(Dialect.ORIGINAL, "t.creator"));
        // PostgreSQL：轉為 BIGINT，與 BIGINT 主鍵同型別比較
        assertEquals("CAST(CASE WHEN t.creator ~ '^[0-9]+$' THEN t.creator END AS BIGINT)",
                SqlDialectUtils.auditUserId(Dialect.POSTGRESQL, "t.creator"));
        assertEquals("CAST(CASE WHEN NOT REGEXP_LIKE(t.creator, '[^0-9]') THEN t.creator END AS NUMBER(20))",
                SqlDialectUtils.auditUserId(Dialect.ORACLE, "t.creator"));
        // SQL Server：TRY_CAST 的空串為 0，先轉為 NULL
        assertEquals("TRY_CAST(NULLIF(t.updater, '') AS BIGINT)",
                SqlDialectUtils.auditUserId(Dialect.SQLSERVER, "t.updater"));
        // 達夢、神通：CAST 寫在 CASE 之外
        for (Dialect dialect : List.of(Dialect.DM, Dialect.OSCAR)) {
            assertEquals("CAST(CASE WHEN NOT REGEXP_LIKE(t.creator, '[^0-9]') THEN NULLIF(t.creator, '') END AS BIGINT)",
                    SqlDialectUtils.auditUserId(dialect, "t.creator"));
        }
    }

    @Test
    public void testAuditUserId_invalidColumn() {
        for (Dialect dialect : Dialect.values()) {
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.auditUserId(dialect, "t.creator) OR (1=1"));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.auditUserId(dialect, "'1'"));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.auditUserId(dialect, ""));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.auditUserId(dialect, null));
        }
    }

    /**
     * 與 CMS 標籤、表單提交記錄按名稱排序相同的查詢列，租戶外掛會解析查詢列中的子查詢，所有方言均需可被 JSqlParser 解析
     */
    @Test
    public void testAuditUserId_parsedByJSqlParser() throws Exception {
        for (Dialect dialect : Dialect.values()) {
            String sql = "SELECT t.*, (SELECT u.nickname FROM system_users u WHERE u.id = "
                    + SqlDialectUtils.auditUserId(dialect, "t.creator") + " AND u.deleted = 0) AS sorting_creator_name"
                    + " FROM cms_tag t WHERE t.deleted = 0 ORDER BY sorting_creator_name ASC";
            assertNotNull(CCJSqlParserUtil.parse(sql), dialect + " " + sql);
        }
    }

    @Test
    public void testAuditUserId_followsDynamicRouting() {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17);
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);
        FakeDataSource sqlServer = new FakeDataSource("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 16);
        mockDynamicRoutingDataSource(Map.of("master", postgresql, "mysql", mysql, "sqlserver", sqlServer));

        // 同一執行緒依次切換資料來源，每次呼叫按目前資料來源生成
        assertEquals(SqlDialectUtils.auditUserId(Dialect.POSTGRESQL, "t.creator"), SqlDialectUtils.auditUserId("t.creator"));
        DynamicDataSourceContextHolder.push("mysql");
        assertEquals(SqlDialectUtils.auditUserId(Dialect.ORIGINAL, "t.creator"), SqlDialectUtils.auditUserId("t.creator"));
        DynamicDataSourceContextHolder.push("sqlserver");
        assertEquals(SqlDialectUtils.auditUserId(Dialect.SQLSERVER, "t.creator"), SqlDialectUtils.auditUserId("t.creator"));
        DynamicDataSourceContextHolder.poll();
        DynamicDataSourceContextHolder.poll();
        assertEquals(SqlDialectUtils.auditUserId(Dialect.POSTGRESQL, "t.creator"), SqlDialectUtils.auditUserId("t.creator"));
    }

    @Test
    public void testInvalidColumnName() {
        List<BiFunction<Dialect, String, String>> fragments = List.of(SqlDialectUtils::formatDate,
                SqlDialectUtils::formatYearMonth, SqlDialectUtils::formatYearDashMonth, SqlDialectUtils::date,
                SqlDialectUtils::castDateText, SqlDialectUtils::castDate, SqlDialectUtils::dayStart,
                SqlDialectUtils::month, SqlDialectUtils::year, SqlDialectUtils::dayOfMonth, SqlDialectUtils::hour,
                SqlDialectUtils::stripHtmlTags);
        for (BiFunction<Dialect, String, String> fragment : fragments) {
            for (Dialect dialect : Dialect.values()) {
                assertThrows(IllegalArgumentException.class, () -> fragment.apply(dialect, "create_time) OR (1=1"));
                assertThrows(IllegalArgumentException.class, () -> fragment.apply(dialect, "create_time;drop table t"));
                assertThrows(IllegalArgumentException.class, () -> fragment.apply(dialect, "'2026-01-01'"));
                assertThrows(IllegalArgumentException.class, () -> fragment.apply(dialect, ""));
                assertThrows(IllegalArgumentException.class, () -> fragment.apply(dialect, null));
            }
        }
        for (Dialect dialect : Dialect.values()) {
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.customerDealCycle(dialect, "customer.create_time", "NOW()"));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.customerDealCycle(dialect, "1) - (1", "contract.order_date"));
        }
    }

    /**
     * MyBatis Plus 租戶等外掛會使用 JSqlParser 解析最終 SQL，所有方言的片段均需可被解析
     */
    @Test
    public void testFragments_parsedByJSqlParser() throws Exception {
        for (Dialect dialect : Dialect.values()) {
            List<String> expressions = List.of(
                    SqlDialectUtils.formatDate(dialect, "t.create_time"),
                    SqlDialectUtils.formatYearMonth(dialect, "t.create_time"),
                    SqlDialectUtils.formatYearDashMonth(dialect, "t.create_time"),
                    SqlDialectUtils.date(dialect, "t.create_time"),
                    SqlDialectUtils.castDateText(dialect, "t.create_time"),
                    SqlDialectUtils.castDate(dialect, "t.create_time"),
                    SqlDialectUtils.dayStart(dialect, "t.create_time"),
                    SqlDialectUtils.month(dialect, "t.create_time"),
                    SqlDialectUtils.year(dialect, "t.create_time"),
                    SqlDialectUtils.dayOfMonth(dialect, "t.create_time"));
            for (String expression : expressions) {
                String sql = "SELECT " + expression + " AS statDate, COUNT(1) AS total FROM crm_customer t"
                        + " WHERE t.create_time >= ? GROUP BY " + expression + " ORDER BY statDate";
                assertNotNull(CCJSqlParserUtil.parse(sql), dialect + " " + expression);
            }
            String dealCycleSql = "SELECT customer.owner_user_id, "
                    + SqlDialectUtils.customerDealCycle(dialect, "customer.create_time", "contract.order_date")
                    + " AS customer_deal_cycle FROM crm_customer customer"
                    + " LEFT JOIN crm_contract contract ON contract.customer_id = customer.id"
                    + " GROUP BY customer.owner_user_id";
            assertNotNull(CCJSqlParserUtil.parse(dealCycleSql), dialect + " customerDealCycle");
            String summarySql = "SELECT (SELECT COUNT(1) FROM ai1_agent) AS agentCount, "
                    + "(SELECT COUNT(1) FROM ai1_model) AS modelCount " + SqlDialectUtils.fromDual(dialect);
            assertNotNull(CCJSqlParserUtil.parse(summarySql), dialect + " fromDual");
        }
    }

    // ========== 逗號分隔列表 ==========

    @Test
    public void testFindInSetColumn() {
        // 原有片段保持不變，不追加 <> 0
        assertEquals("FIND_IN_SET(cc.id, cfur.contact_ids)",
                SqlDialectUtils.findInSetColumn(Dialect.ORIGINAL, "cc.id", "cfur.contact_ids"));
        assertEquals("POSITION(',' || CAST(cc.id AS VARCHAR) || ',' IN ',' || cfur.contact_ids || ',') > 0",
                SqlDialectUtils.findInSetColumn(Dialect.POSTGRESQL, "cc.id", "cfur.contact_ids"));
        assertEquals("(cc.id IS NOT NULL AND INSTR(',' || cfur.contact_ids || ',', ',' || cc.id || ',') > 0)",
                SqlDialectUtils.findInSetColumn(Dialect.ORACLE, "cc.id", "cfur.contact_ids"));
        assertEquals("(cc.id IS NOT NULL AND CHARINDEX(',' + CAST(cc.id AS varchar(20)) + ',', ',' + cfur.contact_ids + ',') > 0)",
                SqlDialectUtils.findInSetColumn(Dialect.SQLSERVER, "cc.id", "cfur.contact_ids"));
        // 達夢：數值不能直接作為布林條件，與 DbTypeEnum#DM 的範本一致比較 <> 0
        assertEquals("FIND_IN_SET(cc.id, cfur.contact_ids) <> 0",
                SqlDialectUtils.findInSetColumn(Dialect.DM, "cc.id", "cfur.contact_ids"));
        // 神通：沒有 FIND_IN_SET；ID 轉為 TEXT（不指定長度的 VARCHAR 為 VARCHAR(1)），顯式排除 NULL ID
        assertEquals("(cc.id IS NOT NULL AND POSITION(',' || CAST(cc.id AS TEXT) || ',' IN ',' || cfur.contact_ids || ',') > 0)",
                SqlDialectUtils.findInSetColumn(Dialect.OSCAR, "cc.id", "cfur.contact_ids"));
        // 不帶表別名、以 _id 結尾的 ID 列
        assertEquals("FIND_IN_SET(contact_id, contact_ids)",
                SqlDialectUtils.findInSetColumn(Dialect.ORIGINAL, "contact_id", "contact_ids"));
        assertEquals("(t.CONTACT_ID IS NOT NULL AND CHARINDEX(',' + CAST(t.CONTACT_ID AS varchar(20)) + ',', ',' + t.contact_ids + ',') > 0)",
                SqlDialectUtils.findInSetColumn(Dialect.SQLSERVER, "t.CONTACT_ID", "t.contact_ids"));
    }

    @Test
    public void testFindInSetColumn_invalidColumn() {
        for (Dialect dialect : Dialect.values()) {
            // 值列：只能是 ID 列名，不能是表示式、字面量或業務字串列
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "cc.id) OR (1=1", "cfur.contact_ids"));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "'1'", "cfur.contact_ids"));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "1", "cfur.contact_ids"));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "cc.name", "cfur.contact_ids"));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "cc.idx", "cfur.contact_ids"));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "id.name", "cfur.contact_ids"));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "", "cfur.contact_ids"));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, null, "cfur.contact_ids"));
            // 列表列
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "cc.id", "cfur.contact_ids) OR (1=1"));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "cc.id", "'1,2,3'"));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "cc.id", "cfur.contact_ids;drop table t"));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "cc.id", ""));
            assertThrows(IllegalArgumentException.class,
                    () -> SqlDialectUtils.findInSetColumn(dialect, "cc.id", null));
        }
    }

    /**
     * 與 CRM 跟進次數排行相同的 LEFT JOIN 條件，所有方言均需可被 JSqlParser 解析
     */
    @Test
    public void testFindInSetColumn_parsedByJSqlParser() throws Exception {
        for (Dialect dialect : Dialect.values()) {
            String sql = "SELECT COUNT(DISTINCT cc.id) AS count, cc.owner_user_id FROM crm_follow_up_record cfur"
                    + " LEFT JOIN crm_contact cc ON " + SqlDialectUtils.findInSetColumn(dialect, "cc.id", "cfur.contact_ids")
                    + " WHERE cfur.deleted = 0 AND cc.deleted = 0 AND cc.owner_user_id IN (?, ?)"
                    + " AND cfur.create_time BETWEEN ? AND ? GROUP BY cc.owner_user_id";
            assertNotNull(CCJSqlParserUtil.parse(sql), dialect + " " + sql);
        }
    }

    @Test
    public void testBoundSql_findInSetColumn() throws Exception {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17);
        FakeDataSource oracle = new FakeDataSource("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe", 21);
        FakeDataSource sqlServer = new FakeDataSource("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 16);
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);
        mockDynamicRoutingDataSource(Map.of("master", postgresql, "oracle", oracle, "sqlserver", sqlServer, "mysql", mysql));
        // 與 CrmStatisticsRankMapper.xml 的 selectFollowCustomerCountRank 相同
        SqlSource sqlSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "<script>SELECT COUNT(DISTINCT cc.id) AS count, cc.owner_user_id FROM crm_follow_up_record cfur"
                        + " LEFT JOIN crm_contact cc ON " + P + "findInSetColumn('cc.id', 'cfur.contact_ids')}"
                        + " WHERE cfur.deleted = 0 AND cc.deleted = 0 AND cc.owner_user_id in"
                        + " <foreach collection=\"userIds\" item=\"userId\" open=\"(\" close=\")\" separator=\",\">#{userId}</foreach>"
                        + " AND cfur.create_time between #{times[0],javaType=java.time.LocalDateTime}"
                        + " and #{times[1],javaType=java.time.LocalDateTime}"
                        + " GROUP BY cc.owner_user_id</script>", Map.class);
        Map<String, Object> params = new HashMap<>();
        params.put("userIds", List.of(1L, 2L));
        params.put("times", new LocalDateTime[]{LocalDateTime.of(2026, 1, 1, 0, 0),
                LocalDateTime.of(2026, 1, 31, 23, 59, 59)});
        // 依次切換：主庫 PostgreSQL、Oracle、SQL Server、MySQL
        Map<String, Dialect> routes = new LinkedHashMap<>();
        routes.put("master", Dialect.POSTGRESQL);
        routes.put("oracle", Dialect.ORACLE);
        routes.put("sqlserver", Dialect.SQLSERVER);
        routes.put("mysql", Dialect.ORIGINAL);

        for (Map.Entry<String, Dialect> route : routes.entrySet()) {
            DynamicDataSourceContextHolder.push(route.getKey());
            BoundSql boundSql = sqlSource.getBoundSql(params);
            String sql = normalize(boundSql.getSql());
            String fragment = SqlDialectUtils.findInSetColumn(route.getValue(), "cc.id", "cfur.contact_ids");
            assertTrue(sql.startsWith("SELECT COUNT(DISTINCT cc.id) AS count, cc.owner_user_id FROM crm_follow_up_record cfur"
                    + " LEFT JOIN crm_contact cc ON " + fragment + " WHERE cfur.deleted = 0 AND cc.deleted = 0"), sql);
            assertTrue(sql.endsWith("AND cfur.create_time between ? and ? GROUP BY cc.owner_user_id"), sql);
            // 列對列的片段不引入引數：只有 2 個使用者編號與 2 個時間
            List<ParameterMapping> parameterMappings = boundSql.getParameterMappings();
            assertEquals(4, parameterMappings.size(), sql);
            assertEquals("times[0]", parameterMappings.get(2).getProperty());
            assertEquals("times[1]", parameterMappings.get(3).getProperty());
            assertNotNull(CCJSqlParserUtil.parse(sql), route.getValue() + " " + sql);
        }
    }

    // ========== JSON 陣列 ==========

    @Test
    public void testJsonArrayContains() {
        // 原有片段：保持原有 JSON_CONTAINS
        assertEquals("JSON_CONTAINS(booking_user_ids, {0})",
                SqlDialectUtils.jsonArrayContains(Dialect.ORIGINAL, "booking_user_ids", false));
        assertEquals("JSON_CONTAINS(t.label_ids, JSON_ARRAY({0}))",
                SqlDialectUtils.jsonArrayContains(Dialect.ORIGINAL, "t.label_ids", true));
        // PostgreSQL：兩種原有片段統一為 jsonb 包含，引數按 BIGINT 匹配數字元素
        assertEquals(postgreSQLJsonArrayContains("booking_user_ids"),
                SqlDialectUtils.jsonArrayContains(Dialect.POSTGRESQL, "booking_user_ids", false));
        assertEquals(postgreSQLJsonArrayContains("t.label_ids"),
                SqlDialectUtils.jsonArrayContains(Dialect.POSTGRESQL, "t.label_ids", true));
        // PostgreSQL：{0} 只出現一次；openGauss、GaussDB 沒有 jsonb_build_array，
        // openGauss 的 A、B 相容模式下 || 會忽略 NULL 或作為邏輯或，所以不使用；null 引數由 COALESCE 拼成 [null]
        String postgreSQL = SqlDialectUtils.jsonArrayContains(Dialect.POSTGRESQL, "t.label_ids", true);
        assertEquals(1, postgreSQL.split("\\{0}", -1).length - 1, postgreSQL);
        assertTrue(postgreSQL.contains("CAST({0} AS BIGINT)"), postgreSQL);
        assertTrue(postgreSQL.contains("COALESCE(CAST(CAST({0} AS BIGINT) AS TEXT), 'null')"), postgreSQL);
        assertFalse(postgreSQL.contains("jsonb_build_array"), postgreSQL);
        assertFalse(postgreSQL.contains("||"), postgreSQL);
        // Oracle、SQL Server、H2：兩種原有片段相同，{0} 只出現一次，不使用 JSON 函式
        for (Dialect dialect : List.of(Dialect.ORACLE, Dialect.SQLSERVER, Dialect.H2)) {
            String condition = SqlDialectUtils.jsonArrayContains(dialect, "t.label_ids", true);
            assertEquals(condition, SqlDialectUtils.jsonArrayContains(dialect, "t.label_ids", false), dialect.name());
            assertEquals(1, condition.split("\\{0}", -1).length - 1, condition);
            assertFalse(condition.toUpperCase().contains("JSON"), condition);
        }
        String oracle = SqlDialectUtils.jsonArrayContains(Dialect.ORACLE, "t.label_ids", true);
        // CLOB 超過 4000 位元組時 TRANSLATE 報 ORA-22835，空白只能用 REPLACE 替換
        assertTrue(oracle.contains("REGEXP_LIKE(REPLACE(REPLACE(REPLACE(t.label_ids, CHR(9), ' '), CHR(10), ' '), CHR(13), ' '), "),
                oracle);
        assertFalse(oracle.toUpperCase().contains("TRANSLATE"), oracle);
        assertTrue(oracle.contains("'" + SqlDialectUtils.ORACLE_LONG_ARRAY_PATTERN + "'"), oracle);
        assertFalse(oracle.contains(SqlDialectUtils.H2_LONG_ARRAY_PATTERN), oracle);
        assertTrue(oracle.contains("NOT REGEXP_LIKE(t.label_ids, '" + SqlDialectUtils.LONG_OVERFLOW_PATTERN + "')"), oracle);
        assertTrue(oracle.contains("COALESCE(TO_CHAR(CAST({0} AS NUMBER(19, 0)), 'TM9', "
                + "'NLS_NUMERIC_CHARACTERS = ''.,'''), 'null')"), oracle);
        // SQL Server：與原生驗收的 SQL 一致；XML 用 .query('.') 物化後整體 exist 驗證，再按逗號邊界 CHARINDEX 匹配
        String sqlServer = SqlDialectUtils.jsonArrayContains(Dialect.SQLSERVER, "t.label_ids", true);
        assertEquals("EXISTS (SELECT 1"
                + " FROM (SELECT LTRIM(RTRIM(REPLACE(REPLACE(REPLACE(CAST(t.label_ids AS nvarchar(max)),CHAR(9),N' '),CHAR(10),N' '),CHAR(13),N' '))) AS doc) yd_jd"
                + " CROSS APPLY (SELECT CASE WHEN LEFT(yd_jd.doc,1)=N'[' AND RIGHT(yd_jd.doc,1)=N']'"
                + " THEN SUBSTRING(yd_jd.doc,2,CASE WHEN LEN(yd_jd.doc)>=2"
                + " THEN LEN(yd_jd.doc)-2 ELSE 0 END) ELSE NULL END AS body) yd_jb"
                + " CROSS APPLY (SELECT CAST(CASE WHEN yd_jb.body IS NOT NULL"
                + " AND PATINDEX(N'%[^0-9,nul -]%',COALESCE(yd_jb.body,N'') COLLATE Latin1_General_100_BIN2)=0"
                + " AND LTRIM(RTRIM(yd_jb.body))<>N''"
                + " THEN N'<r><i>'+REPLACE(yd_jb.body,N',',N'</i><i>')+N'</i></r>' ELSE N'<r/>' END AS XML) AS tokens) yd_jx"
                + " CROSS APPLY (SELECT yd_jx.tokens.query('.') AS tokens) yd_jm"
                + " WHERE yd_jm.tokens.exist('/r[i and not(i[string-length(string(xs:token(string(.)))) = 0"
                + " or (string(xs:token(string(.))) != \"null\""
                + " and string(xs:token(string(.))) != string((string(xs:token(string(.))) cast as xs:long?)))])]') = 1"
                + " AND CHARINDEX(N','+COALESCE(CONVERT(nvarchar(20),CAST({0} AS BIGINT)),N'null')+N',',N','+REPLACE(yd_jb.body,N' ',N'')+N',')>0)",
                sqlServer);
        // SQL Server 2012~2016 不支援 OPENJSON，任何分支都不能出現；不逐個遍歷節點，XQuery 中不嵌入業務列
        assertFalse(sqlServer.toUpperCase().contains("OPENJSON"), sqlServer);
        assertFalse(sqlServer.contains(".nodes("), sqlServer);
        assertFalse(sqlServer.contains("sql:column"), sqlServer);
        // H2：與 Oracle 共用拼裝，使用 H2 專用的正則（Java 正則的佔有量詞），不使用 Oracle 的正則；INSTR 為 H2 的相容函式
        String h2 = SqlDialectUtils.jsonArrayContains(Dialect.H2, "t.label_ids", true);
        assertEquals("^ *+\\[ *+(?:(?:0|-?[1-9][0-9]{0,18}|null) *+(?:, *+(?:0|-?[1-9][0-9]{0,18}|null) *+)*+)?\\] *+$",
                SqlDialectUtils.H2_LONG_ARRAY_PATTERN);
        assertEquals("(REGEXP_LIKE(REPLACE(REPLACE(REPLACE(t.label_ids, CHR(9), ' '), CHR(10), ' '), CHR(13), ' '), '"
                        + SqlDialectUtils.H2_LONG_ARRAY_PATTERN + "')"
                        + " AND NOT REGEXP_LIKE(t.label_ids, '" + SqlDialectUtils.LONG_OVERFLOW_PATTERN + "')"
                        + " AND INSTR(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(t.label_ids, CHR(9), ' '), CHR(10), ' '), CHR(13), ' '),"
                        + " ' ', ''), '[', ','), ']', ','),"
                        + " ',' || COALESCE(CAST(CAST({0} AS BIGINT) AS VARCHAR), 'null') || ',') > 0)",
                h2);
        assertFalse(h2.contains(SqlDialectUtils.ORACLE_LONG_ARRAY_PATTERN), h2);
    }

    /**
     * Oracle 片段的匹配語義：按 REGEXP_LIKE、REPLACE、INSTR 的組合在 Java 中復現，驗證嚴格的平面 Long / null 陣列契約
     */
    @Test
    public void testJsonArrayContains_oracleLongArraySemantics() {
        // 普通匹配：相鄰 ID、負數、大 ID、Long 邊界、空白
        assertTrue(oracleJsonContains("[1,11]", 1L));
        assertTrue(oracleJsonContains("[1,11]", 11L));
        assertFalse(oracleJsonContains("[11,21]", 1L));
        assertTrue(oracleJsonContains("[2115311103682412546,2115311103682412547]", 2115311103682412546L));
        assertFalse(oracleJsonContains("[2115311103682412546]", 211531110368241254L));
        assertTrue(oracleJsonContains("[-1, 1]", -1L));
        assertFalse(oracleJsonContains("[-1]", 1L));
        assertTrue(oracleJsonContains("[" + Long.MIN_VALUE + "," + Long.MAX_VALUE + "]", Long.MIN_VALUE));
        assertTrue(oracleJsonContains("[" + Long.MIN_VALUE + "," + Long.MAX_VALUE + "]", Long.MAX_VALUE));
        assertTrue(oracleJsonContains(" [ 1 ,\t2 ,\r\n 3 ] ", 2L));
        assertTrue(oracleJsonContains("[0]", 0L));
        // null 元素：引數為 null 時匹配 null 元素
        assertTrue(oracleJsonContains("[null]", null));
        assertTrue(oracleJsonContains("[1, null]", null));
        assertTrue(oracleJsonContains("[1, null]", 1L));
        assertFalse(oracleJsonContains("[1]", null));
        assertFalse(oracleJsonContains("[NULL]", null));
        // 非陣列、空陣列、列為 NULL
        assertFalse(oracleJsonContains(null, 1L));
        assertFalse(oracleJsonContains(null, null));
        assertFalse(oracleJsonContains("null", null));
        assertFalse(oracleJsonContains("[]", 1L));
        assertFalse(oracleJsonContains("[ ]", null));
        assertFalse(oracleJsonContains("1", 1L));
        // 字串、巢狀、物件、小數、指數、前導零、空元素、缺分隔符：整體不匹配
        assertFalse(oracleJsonContains("[\"1\"]", 1L));
        assertFalse(oracleJsonContains("[\"x,1,y\"]", 1L));
        assertFalse(oracleJsonContains("[1,\"x\"]", 1L));
        assertFalse(oracleJsonContains("[[1]]", 1L));
        assertFalse(oracleJsonContains("[1,[2]]", 1L));
        assertFalse(oracleJsonContains("[{\"a\":1}]", 1L));
        assertFalse(oracleJsonContains("[1.0]", 1L));
        assertFalse(oracleJsonContains("[1e3]", 1000L));
        assertFalse(oracleJsonContains("[01]", 1L));
        assertFalse(oracleJsonContains("[-0]", 0L));
        assertFalse(oracleJsonContains("[1,,2]", 1L));
        assertFalse(oracleJsonContains("[,1]", 1L));
        assertFalse(oracleJsonContains("[1,]", 1L));
        assertFalse(oracleJsonContains("[1 2]", 12L));
        assertFalse(oracleJsonContains("[1 2]", 1L));
        assertFalse(oracleJsonContains("[1]]", 1L));
        // 超出 Long 範圍：整個陣列不匹配
        assertFalse(oracleJsonContains("[9223372036854775808,1]", 1L));
        assertFalse(oracleJsonContains("[-9223372036854775809,1]", 1L));
        assertFalse(oracleJsonContains("[9999999999999999999,1]", 1L));
        assertFalse(oracleJsonContains("[99999999999999999999,1]", 1L));
        assertTrue(oracleJsonContains("[-9223372036854775808,1]", 1L));
        assertTrue(oracleJsonContains("[9223372036854775807,1]", 1L));
        assertTrue(oracleJsonContains("[1000000000000000000,1]", 1L));
        // 長 CLOB 陣列由 Oracle 實庫驗證；Java Pattern 的遞迴棧不代表 Oracle 的正則執行能力。
        // H2 使用 Java 正則，其長陣列邊界由 testJsonArrayContains_h2LongArraySemantics 驗證。
    }

    /**
     * H2 片段的匹配語義：H2 的 REGEXP_LIKE 使用 Java 正則，H2 專用的正則在長陣列上不能棧溢位
     *
     * 注意：僅驗證正則與匹配規則，不代替 H2 實庫驗收
     */
    @Test
    public void testJsonArrayContains_h2LongArraySemantics() {
        // 普通匹配、null 元素、空白
        assertTrue(h2JsonContains("[1,11]", 1L));
        assertFalse(h2JsonContains("[11,21]", 1L));
        assertTrue(h2JsonContains("[2115311103682412546,2115311103682412547]", 2115311103682412547L));
        assertTrue(h2JsonContains("[" + Long.MIN_VALUE + "," + Long.MAX_VALUE + "]", Long.MIN_VALUE));
        assertTrue(h2JsonContains(" [ 1 ,\t2 ,\r\n 3 ] ", 2L));
        assertTrue(h2JsonContains("[1, null]", null));
        assertFalse(h2JsonContains("[1]", null));
        // 非陣列、字串、巢狀、小數、前導零、空元素、缺分隔符、超出 Long 範圍：整體不匹配
        assertFalse(h2JsonContains(null, 1L));
        assertFalse(h2JsonContains("null", null));
        assertFalse(h2JsonContains("[]", 1L));
        assertFalse(h2JsonContains("[\"1\"]", 1L));
        assertFalse(h2JsonContains("[\"x,1,y\"]", 1L));
        assertFalse(h2JsonContains("[[1]]", 1L));
        assertFalse(h2JsonContains("[1.0]", 1L));
        assertFalse(h2JsonContains("[01]", 1L));
        assertFalse(h2JsonContains("[1,,2]", 1L));
        assertFalse(h2JsonContains("[1 2]", 1L));
        assertFalse(h2JsonContains("[9223372036854775808,1]", 1L));
        assertFalse(h2JsonContains("[-9223372036854775809,1]", 1L));
        // 1400 個元素的長陣列：佔有量詞不回溯、不遞迴，不能棧溢位；末尾非法元素整體不匹配
        StringBuilder longArray = new StringBuilder("[0");
        for (int i = 1; i < 1400; i++) {
            longArray.append(i % 2 == 0 ? ",\n" : " , ").append(2115311103682412546L + i);
        }
        String longJson = longArray.append(']').toString();
        assertTrue(h2JsonContains(longJson, 2115311103682412546L + 1399));
        assertFalse(h2JsonContains(longJson, 2115311103682412546L + 1400));
        assertFalse(h2JsonContains(longJson.replace("]", ",\"x\"]"), 0L));
    }

    /**
     * H2 片段在 H2 記憶體庫中實際執行：INSTR 的引數順序、null 元素、大 Long、非法陣列整體不匹配
     *
     * 列值為內聯的 CLOB，編號按 JDBC 引數繫結，不建表；分別在預設模式與單元測試使用的 MySQL 模式下執行
     */
    @Test
    public void testJsonArrayContains_h2Executed() throws SQLException {
        String condition = SqlDialectUtils.jsonArrayContains(Dialect.H2, "j.label_ids", true).replace("{0}", "?");
        for (String url : List.of("jdbc:h2:mem:", "jdbc:h2:mem:;MODE=MYSQL;DATABASE_TO_UPPER=false;NON_KEYWORDS=value,day")) {
            try (Connection connection = DriverManager.getConnection(url)) {
                // 匹配：INSTR 在列表中查詢 ,元素,，相鄰 ID 不誤中；空白、Long 邊界、大 ID 的字首不誤中
                assertTrue(h2Execute(connection, condition, "[1,11]", 11L), url);
                assertTrue(h2Execute(connection, condition, "[1,11]", 1L), url);
                assertFalse(h2Execute(connection, condition, "[11,21]", 1L), url);
                assertTrue(h2Execute(connection, condition, " [ 1 ,\t2 ,\r\n 3 ] ", 2L), url);
                assertTrue(h2Execute(connection, condition, "[" + Long.MIN_VALUE + "," + Long.MAX_VALUE + "]", Long.MAX_VALUE), url);
                assertTrue(h2Execute(connection, condition, "[" + Long.MIN_VALUE + "," + Long.MAX_VALUE + "]", Long.MIN_VALUE), url);
                assertTrue(h2Execute(connection, condition, "[2115311103682412546,2115311103682412547]", 2115311103682412547L), url);
                assertFalse(h2Execute(connection, condition, "[2115311103682412546]", 211531110368241254L), url);
                // null 元素：引數為 null 時只匹配 null 元素
                assertTrue(h2Execute(connection, condition, "[1, null]", null), url);
                assertFalse(h2Execute(connection, condition, "[1]", null), url);
                // 非法陣列整體不匹配：巢狀、字串、前導零、超出 Long 範圍；列為 NULL 時不匹配
                assertFalse(h2Execute(connection, condition, "[[1]]", 1L), url);
                assertFalse(h2Execute(connection, condition, "[1,[2]]", 1L), url);
                assertFalse(h2Execute(connection, condition, "[\"1\"]", 1L), url);
                assertFalse(h2Execute(connection, condition, "[01]", 1L), url);
                assertFalse(h2Execute(connection, condition, "[9223372036854775808,1]", 1L), url);
                assertFalse(h2Execute(connection, condition, "[-9223372036854775809,1]", 1L), url);
                assertFalse(h2Execute(connection, condition, null, 1L), url);
                // 1400 個元素的長陣列：H2 的 Java 正則不能棧溢位
                StringBuilder longArray = new StringBuilder("[0");
                for (int i = 1; i < 1400; i++) {
                    longArray.append(i % 2 == 0 ? ",\n" : " , ").append(2115311103682412546L + i);
                }
                String longJson = longArray.append(']').toString();
                assertTrue(h2Execute(connection, condition, longJson, 2115311103682412546L + 1399), url);
                assertFalse(h2Execute(connection, condition, longJson, 2115311103682412546L + 1400), url);
            }
        }
    }

    @Test
    public void testGreaterDigitsPattern() {
        assertEquals("(1[9-9]|[2-9][0-9]{1})", SqlDialectUtils.greaterDigitsPattern("18"));
        Pattern pattern = Pattern.compile(SqlDialectUtils.greaterDigitsPattern("9223372036854775808"));
        assertTrue(pattern.matcher("9223372036854775809").matches());
        assertTrue(pattern.matcher("9223372036854775810").matches());
        assertTrue(pattern.matcher("9300000000000000000").matches());
        assertTrue(pattern.matcher("9999999999999999999").matches());
        assertFalse(pattern.matcher("9223372036854775808").matches());
        assertFalse(pattern.matcher("9223372036854775807").matches());
        assertFalse(pattern.matcher("8999999999999999999").matches());
        assertFalse(pattern.matcher("1000000000000000000").matches());
        // Oracle 正則最長 512 位元組；也不能包含會被 Wrapper 當作佔位符的 {0}
        assertTrue(SqlDialectUtils.LONG_OVERFLOW_PATTERN.length() < 512);
        assertTrue(SqlDialectUtils.ORACLE_LONG_ARRAY_PATTERN.length() < 512);
        assertFalse(SqlDialectUtils.LONG_OVERFLOW_PATTERN.contains("{0}"));
        assertFalse(SqlDialectUtils.H2_LONG_ARRAY_PATTERN.contains("{0}"));
    }

    @Test
    public void testResolveJsonDialect() throws SQLException {
        // 瀚高原生驅動：JSON 片段與其它片段均使用 PostgreSQL 寫法
        assertEquals(Dialect.POSTGRESQL, resolveJson("HighGo", "jdbc:highgo://127.0.0.1:5866/highgo", 6));
        assertEquals(Dialect.POSTGRESQL, resolveJson("PostgreSQL", "jdbc:highgo://127.0.0.1:5866/highgo", 6));
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL", "jdbc:highgo://127.0.0.1:5866/highgo", 6));
        // 人大金倉（產品名 KingbaseES）：JSON 片段與其它片段均使用 PostgreSQL 寫法
        assertEquals(Dialect.POSTGRESQL, resolveJson("KingbaseES", "jdbc:kingbase8://127.0.0.1:54321/test", 8));
        assertEquals(Dialect.POSTGRESQL, resolve("KingbaseES", "jdbc:kingbase8://127.0.0.1:54321/test", 8));
        // H2：僅 JSON 片段使用嚴格的平面 Long 陣列寫法，其它片段仍保持原有
        assertEquals(Dialect.H2, resolveJson("H2", "jdbc:h2:mem:testdb;MODE=MYSQL", 2));
        assertEquals(Dialect.ORIGINAL, resolve("H2", "jdbc:h2:mem:testdb;MODE=MYSQL", 2));
        // openGauss、GaussDB：JSON 片段使用 PostgreSQL 寫法，見 testResolveJsonDialect_openGauss
        assertEquals(Dialect.POSTGRESQL, resolveJson("PostgreSQL", "jdbc:opengauss://127.0.0.1:5432/test", 9));
        assertEquals(Dialect.POSTGRESQL, resolveJson("openGauss", "jdbc:opengauss://127.0.0.1:5432/test", 5));
        // 其它 PostgreSQL 變種（含產品名為 PostgreSQL 的金倉 URL）、達夢、神通、MySQL：保持原有 JSON_CONTAINS
        assertEquals(Dialect.ORIGINAL, resolveJson("PostgreSQL", "jdbc:kingbase8://127.0.0.1:54321/test", 12));
        assertEquals(Dialect.ORIGINAL, resolveJson("DM DBMS", "jdbc:dm://127.0.0.1:5236", 8));
        assertEquals(Dialect.ORIGINAL, resolveJson("OSCAR", "jdbc:oscar://127.0.0.1:2003/osrdb", 7));
        assertEquals(Dialect.ORIGINAL, resolveJson("MySQL", "jdbc:mysql://127.0.0.1:3306/highgo", 8));
        assertEquals(Dialect.ORIGINAL, resolveJson("MariaDB", "jdbc:mariadb://127.0.0.1:3306/a", 11));
        assertEquals(Dialect.ORIGINAL, resolveJson("MariaDB", "jdbc:p6spy:mariadb://127.0.0.1:3306/a", 11));
        assertEquals(Dialect.ORIGINAL, resolveJson("MariaDB", "jdbc:mysql://127.0.0.1:3306/a", 11));
        assertEquals(Dialect.ORIGINAL, resolveJson("Microsoft SQL Server 2005", "jdbc:jtds:sqlserver://127.0.0.1:1433", 9));
        // 其它與 resolveDialect 一致
        assertEquals(Dialect.POSTGRESQL, resolveJson("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17));
        assertEquals(Dialect.ORACLE, resolveJson("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe", 21));
        assertEquals(Dialect.SQLSERVER, resolveJson("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 11));
        assertThrows(IllegalStateException.class, () -> resolveJson("SQLite", "jdbc:sqlite:/tmp/test.db", 3));
    }

    /**
     * 相容 PostgreSQL 的資料庫：普通片段均按 PostgreSQL 處理；JSON 片段只有已驗收 jsonb 寫法的瀚高原生驅動、人大金倉，
     * 以及 openGauss、GaussDB（含 MogDB，見 {@link #testResolveJsonDialect_openGauss()}）使用 jsonb 寫法，其它保持原有片段
     */
    @Test
    public void testResolveJsonDialect_postgreSQLVariant() throws SQLException {
        // 已驗收 jsonb 寫法：瀚高原生驅動（產品名未登記或為 PostgreSQL）、人大金倉（產品名 KingbaseES，任意 URL）
        assertEquals(Dialect.POSTGRESQL, resolveJson("HighGo", "jdbc:highgo://127.0.0.1:5866/highgo", 6));
        assertEquals(Dialect.POSTGRESQL, resolveJson("KingbaseES", "jdbc:postgresql://127.0.0.1:54321/test", 8));
        // 產品名為 PostgreSQL 的 openGauss、GaussDB、MogDB 原生驅動：使用 jsonb 寫法；人大金倉原生驅動見下方產品名未登記的用例
        assertEquals(Dialect.POSTGRESQL, resolveJson("PostgreSQL", "jdbc:gaussdb://127.0.0.1:8000/test", 9));
        assertEquals(Dialect.POSTGRESQL, resolveJson("PostgreSQL", "jdbc:mogdb://127.0.0.1:5432/test", 9));
        // 瀚高僅識別 jdbc:highgo: 字首，經 p6spy 等包裝的 URL 保持原有 JSON_CONTAINS
        assertEquals(Dialect.ORIGINAL, resolveJson("PostgreSQL", "jdbc:p6spy:highgo://127.0.0.1:5866/highgo", 6));
        // 產品名為 openGauss、GaussDB：無論原生驅動還是 PostgreSQL 驅動，使用 jsonb 寫法
        assertEquals(Dialect.POSTGRESQL, resolveJson("openGauss", "jdbc:postgresql://127.0.0.1:5432/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolveJson("GaussDB", "jdbc:gaussdb://127.0.0.1:8000/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolveJson("GaussDB", "jdbc:postgresql://127.0.0.1:8000/test", 5));
        // 產品名未登記：瀚高、openGauss、GaussDB、MogDB 原生驅動使用 jsonb 寫法；
        // 人大金倉原生驅動、經 p6spy 等包裝的 URL 保持原有 JSON_CONTAINS
        assertEquals(Dialect.POSTGRESQL, resolveJson("Highgo Database", "jdbc:highgo://127.0.0.1:5866/highgo", 6));
        assertEquals(Dialect.POSTGRESQL, resolveJson("MogDB", "jdbc:mogdb://127.0.0.1:5432/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolveJson("MogDB", "jdbc:opengauss://127.0.0.1:5432/test", 5));
        assertEquals(Dialect.ORIGINAL, resolveJson("Kingbase", "jdbc:kingbase8://127.0.0.1:54321/test", 8));
        assertEquals(Dialect.POSTGRESQL, resolveJson("Vastbase", "jdbc:gaussdb://127.0.0.1:8000/test", 5));
        assertEquals(Dialect.ORIGINAL, resolveJson("MogDB", "jdbc:p6spy:mogdb://127.0.0.1:5432/test", 5));
        // PostgreSQL 官方驅動：只按 JDBC 協議識別，引數中的 :opengauss:、:highgo: 不再使其誤判為變種
        assertEquals(Dialect.POSTGRESQL, resolveJson("PostgreSQL",
                "jdbc:postgresql://127.0.0.1:5432/a?ApplicationName=:opengauss:", 17));
        assertEquals(Dialect.POSTGRESQL, resolveJson("PostgreSQL",
                "jdbc:p6spy:postgresql://127.0.0.1:5432/a?ApplicationName=:highgo:", 17));
        // 上述 JSON 片段按各自規則識別，普通片段均已按 PostgreSQL 處理
        assertEquals(Dialect.POSTGRESQL, resolve("openGauss", "jdbc:postgresql://127.0.0.1:5432/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolve("MogDB", "jdbc:mogdb://127.0.0.1:5432/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolve("Kingbase", "jdbc:kingbase8://127.0.0.1:54321/test", 8));
        // 未識別的產品與 URL 仍丟擲異常
        assertThrows(IllegalStateException.class, () -> resolveJson("Vastbase", "jdbc:vastbase://127.0.0.1:5432/test", 9));
        assertThrows(IllegalStateException.class, () -> resolveJson("PostgreSQL", "jdbc:vastbase://127.0.0.1:5432/test", 9));
    }

    /**
     * openGauss、GaussDB（含 MogDB）：JSON 片段與普通片段均按 PostgreSQL 處理
     *
     * 專案要求使用 PG 相容模式，原有 JSON_CONTAINS 不存在或匹配不精確，所以 JSON 片段按 PostgreSQL 處理；
     * 普通片段按相容 PostgreSQL 的資料庫處理，見 {@link #testResolveJsonDialect_postgreSQLVariant()}
     */
    @Test
    public void testResolveJsonDialect_openGauss() throws SQLException {
        // 原生產品名：openGauss（含 openGauss 原生驅動連線的 MogDB）、GaussDB
        assertEquals(Dialect.POSTGRESQL, resolveJson("openGauss", "jdbc:opengauss://127.0.0.1:15434/postgres", 9));
        assertEquals(Dialect.POSTGRESQL, resolve("openGauss", "jdbc:opengauss://127.0.0.1:15434/postgres", 9));
        assertEquals(Dialect.POSTGRESQL, resolveJson("GaussDB", "jdbc:gaussdb://127.0.0.1:8000/postgres", 9));
        assertEquals(Dialect.POSTGRESQL, resolve("GaussDB", "jdbc:gaussdb://127.0.0.1:8000/postgres", 9));
        // 產品名為 PostgreSQL 或未登記時，按原生驅動 URL 識別，不區分大小寫
        for (String url : List.of("jdbc:opengauss://127.0.0.1:5432/test", "jdbc:gaussdb://127.0.0.1:8000/test",
                "jdbc:mogdb://127.0.0.1:5432/test", "JDBC:OPENGAUSS://127.0.0.1:5432/test")) {
            assertEquals(Dialect.POSTGRESQL, resolveJson("PostgreSQL", url, 9), url);
            assertEquals(Dialect.POSTGRESQL, resolveJson("MogDB", url, 5), url);
            assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL", url, 9), url);
        }
        // URL 只按開頭的協議識別：庫名中出現 opengauss 的 MySQL 仍保持原有片段
        assertEquals(Dialect.ORIGINAL, resolveJson("MySQL", "jdbc:mysql://127.0.0.1:3306/opengauss", 8));
        assertEquals(Dialect.ORIGINAL, resolveJson("DM DBMS", "jdbc:dm://127.0.0.1:5236?schema=gaussdb", 8));
    }

    @Test
    public void testJsonArrayContains_invalidColumn() {
        for (Dialect dialect : Dialect.values()) {
            for (boolean wrapArray : new boolean[]{true, false}) {
                assertThrows(IllegalArgumentException.class,
                        () -> SqlDialectUtils.jsonArrayContains(dialect, "label_ids, '[1]') OR (1=1", wrapArray));
                assertThrows(IllegalArgumentException.class,
                        () -> SqlDialectUtils.jsonArrayContains(dialect, "'[1, 2]'", wrapArray));
                assertThrows(IllegalArgumentException.class,
                        () -> SqlDialectUtils.jsonArrayContains(dialect, "label_ids;drop table t", wrapArray));
                assertThrows(IllegalArgumentException.class,
                        () -> SqlDialectUtils.jsonArrayContains(dialect, "", wrapArray));
                assertThrows(IllegalArgumentException.class,
                        () -> SqlDialectUtils.jsonArrayContains(dialect, null, wrapArray));
            }
        }
    }

    /**
     * 與 PMS 工作項任一標籤篩選相同的 OR 條件，所有方言均需可被 JSqlParser 解析
     */
    @Test
    public void testJsonArrayContains_parsedByJSqlParser() throws Exception {
        for (Dialect dialect : Dialect.values()) {
            for (boolean wrapArray : new boolean[]{true, false}) {
                String condition = SqlDialectUtils.jsonArrayContains(dialect, "label_ids", wrapArray).replace("{0}", "?");
                String sql = "SELECT id FROM pms_work_item WHERE project_id = ? AND (" + condition + " OR " + condition + ")";
                assertNotNull(CCJSqlParserUtil.parse(sql), dialect + " " + sql);
            }
        }
    }

    /**
     * 與 Mapper 相同：透過 MyBatis Plus Wrapper 的 apply 繫結引數，再由 MyBatis 生成 BoundSql
     */
    @Test
    public void testBoundSql_jsonArrayContains() throws Exception {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17);
        FakeDataSource oracle = new FakeDataSource("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe", 21);
        FakeDataSource sqlServer = new FakeDataSource("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 16);
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);
        FakeDataSource h2 = new FakeDataSource("H2", "jdbc:h2:mem:testdb;MODE=MYSQL", 2);
        FakeDataSource kingbase = new FakeDataSource("KingbaseES", "jdbc:kingbase8://127.0.0.1:54321/test", 8);
        mockDynamicRoutingDataSource(Map.of("master", postgresql, "oracle", oracle, "sqlserver", sqlServer,
                "mysql", mysql, "h2", h2, "kingbase", kingbase));
        SqlSource sqlSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "<script>SELECT id FROM pms_work_item ${ew.customSqlSegment}</script>", Map.class);
        // 依次切換：主庫 PostgreSQL、Oracle、SQL Server、MySQL、H2、人大金倉
        Map<String, Dialect> routes = new LinkedHashMap<>();
        routes.put("master", Dialect.POSTGRESQL);
        routes.put("oracle", Dialect.ORACLE);
        routes.put("sqlserver", Dialect.SQLSERVER);
        routes.put("mysql", Dialect.ORIGINAL);
        routes.put("h2", Dialect.H2);
        routes.put("kingbase", Dialect.POSTGRESQL);

        for (Map.Entry<String, Dialect> route : routes.entrySet()) {
            DynamicDataSourceContextHolder.push(route.getKey());
            // PMS：多個標籤按 OR 匹配任一標籤，引數為 Long
            String labelCondition = SqlDialectUtils.jsonArrayContains("label_ids", true);
            QueryWrapper<Object> labelWrapper = new QueryWrapper<>();
            labelWrapper.eq("project_id", 100L).and(w -> w.or().apply(labelCondition, 1L).or().apply(labelCondition, 11L));
            BoundSql boundSql = sqlSource.getBoundSql(Map.of("ew", labelWrapper));
            String sql = normalize(boundSql.getSql());
            String expected = SqlDialectUtils.jsonArrayContains(route.getValue(), "label_ids", true).replace("{0}", "?");
            assertTrue(sql.startsWith("SELECT id FROM pms_work_item WHERE"), sql);
            assertTrue(sql.contains(expected + " OR " + expected), sql);
            assertFalse(sql.replace(expected, "").contains("11"), sql); // 值只透過引數繫結，不拼接到 SQL 中
            assertEquals(List.of(100L, 1L, 11L), getParameterValues(boundSql, labelWrapper));
            assertNotNull(CCJSqlParserUtil.parse(sql), route.getValue() + " " + sql);

            // OA：引數仍為 ID 的數字文字
            String bookingCondition = SqlDialectUtils.jsonArrayContains("booking_user_ids", false);
            QueryWrapper<Object> bookingWrapper = new QueryWrapper<>();
            bookingWrapper.eq("booking_scope", 1).apply(bookingCondition, "1024");
            boundSql = sqlSource.getBoundSql(Map.of("ew", bookingWrapper));
            sql = normalize(boundSql.getSql());
            expected = SqlDialectUtils.jsonArrayContains(route.getValue(), "booking_user_ids", false).replace("{0}", "?");
            assertTrue(sql.contains(expected), sql);
            assertFalse(sql.replace(expected, "").contains("1024"), sql);
            assertEquals(List.of(1, "1024"), getParameterValues(boundSql, bookingWrapper));
            assertNotNull(CCJSqlParserUtil.parse(sql), route.getValue() + " " + sql);
        }
    }

    /**
     * openGauss、GaussDB 路由到 PostgreSQL 的 JSON 片段：超出 2^53 的相鄰編號仍各自作為引數繫結，按 BIGINT 比較。
     * 這裡只驗證片段與引數結構，資料庫中的實際匹配結果需在實庫驗收
     */
    @Test
    public void testBoundSql_jsonArrayContains_openGauss() throws Exception {
        FakeDataSource openGauss = new FakeDataSource("openGauss", "jdbc:opengauss://127.0.0.1:15434/postgres", 9);
        FakeDataSource gaussDB = new FakeDataSource("GaussDB", "jdbc:gaussdb://127.0.0.1:8000/postgres", 9);
        mockDynamicRoutingDataSource(Map.of("master", openGauss, "gaussdb", gaussDB));
        SqlSource sqlSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "<script>SELECT id FROM pms_work_item ${ew.customSqlSegment}</script>", Map.class);
        long id = 9007199254740992L; // 2^53，與相鄰編號轉為 double 後相同

        for (String route : List.of("master", "gaussdb")) {
            DynamicDataSourceContextHolder.push(route);
            // PMS：引數為 Long
            String labelCondition = SqlDialectUtils.jsonArrayContains("label_ids", true);
            assertEquals(postgreSQLJsonArrayContains("label_ids"), labelCondition, route);
            QueryWrapper<Object> labelWrapper = new QueryWrapper<>();
            labelWrapper.and(w -> w.or().apply(labelCondition, id).or().apply(labelCondition, id + 1));
            BoundSql boundSql = sqlSource.getBoundSql(Map.of("ew", labelWrapper));
            String sql = normalize(boundSql.getSql());
            String expected = labelCondition.replace("{0}", "?");
            assertTrue(sql.contains(expected + " OR " + expected), sql);
            assertFalse(sql.toUpperCase().contains("JSON_CONTAINS"), sql);
            assertFalse(sql.contains(String.valueOf(id)), sql); // 值只透過引數繫結，不拼接到 SQL 中
            assertEquals(List.of(id, id + 1), getParameterValues(boundSql, labelWrapper));
            assertNotNull(CCJSqlParserUtil.parse(sql), route + " " + sql);

            // OA：引數仍為 ID 的數字文字，由 CAST(? AS BIGINT) 轉為整數
            String bookingCondition = SqlDialectUtils.jsonArrayContains("booking_user_ids", false);
            assertEquals(postgreSQLJsonArrayContains("booking_user_ids"), bookingCondition, route);
            QueryWrapper<Object> bookingWrapper = new QueryWrapper<>();
            bookingWrapper.apply(bookingCondition, String.valueOf(id + 1));
            boundSql = sqlSource.getBoundSql(Map.of("ew", bookingWrapper));
            sql = normalize(boundSql.getSql());
            assertTrue(sql.contains(bookingCondition.replace("{0}", "?")), sql);
            assertEquals(List.of("9007199254740993"), getParameterValues(boundSql, bookingWrapper));
            assertNotNull(CCJSqlParserUtil.parse(sql), route + " " + sql);

            // null 引數仍只繫結一次，由片段中的 COALESCE 拼成 [null]，不拼接到 SQL 中
            QueryWrapper<Object> nullWrapper = new QueryWrapper<>();
            nullWrapper.apply(bookingCondition, (Object) null);
            boundSql = sqlSource.getBoundSql(Map.of("ew", nullWrapper));
            assertEquals(Collections.singletonList(null), getParameterValues(boundSql, nullWrapper));
            DynamicDataSourceContextHolder.poll();
        }
        // 普通片段按相容 PostgreSQL 的資料庫處理
        DynamicDataSourceContextHolder.push("gaussdb");
        assertEquals(Dialect.POSTGRESQL, SqlDialectUtils.getDialect());
        assertEquals(Dialect.POSTGRESQL, SqlDialectUtils.getJsonDialect());
    }

    // ========== 行數限制 ==========

    @Test
    public void testLimitRows() {
        assertEquals("LIMIT 1", SqlDialectUtils.limitRows(Dialect.ORIGINAL, 1, false));
        assertEquals("LIMIT 10", SqlDialectUtils.limitRows(Dialect.POSTGRESQL, 10, true));
        assertEquals("FETCH FIRST 1 ROWS ONLY", SqlDialectUtils.limitRows(Dialect.ORACLE, 1, false));
        assertEquals("FETCH FIRST 10 ROWS ONLY", SqlDialectUtils.limitRows(Dialect.ORACLE, 10, true));
        // SQL Server：OFFSET 必須跟在 ORDER BY 之後，無排序時補充常量排序
        assertEquals("OFFSET 0 ROWS FETCH NEXT 10 ROWS ONLY", SqlDialectUtils.limitRows(Dialect.SQLSERVER, 10, true));
        assertEquals("ORDER BY (SELECT NULL) OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY",
                SqlDialectUtils.limitRows(Dialect.SQLSERVER, 1, false));
        // 達夢、神通：原有 LIMIT（神通 SELECT 的 LIMIT 1、LIMIT 0、LIMIT ? 均可執行）
        assertEquals("LIMIT 10", SqlDialectUtils.limitRows(Dialect.DM, 10, true));
        assertEquals("LIMIT 10", SqlDialectUtils.limitRows(Dialect.OSCAR, 10, false));
    }

    @Test
    public void testLimitRows_zeroAndNegative() {
        assertEquals("LIMIT 0", SqlDialectUtils.limitRows(Dialect.ORIGINAL, 0, true));
        assertEquals("LIMIT 0", SqlDialectUtils.limitRows(Dialect.POSTGRESQL, 0, true));
        assertEquals("FETCH FIRST 0 ROWS ONLY", SqlDialectUtils.limitRows(Dialect.ORACLE, 0, true));
        assertEquals("LIMIT 0", SqlDialectUtils.limitRows(Dialect.OSCAR, 0, true));
        // SQL Server 的 FETCH 不支援 0 行
        assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.limitRows(Dialect.SQLSERVER, 0, true));
        for (Dialect dialect : Dialect.values()) {
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.limitRows(dialect, -1, true));
        }
    }

    @Test
    public void testLimitParam() {
        assertEquals("LIMIT #{limit}", SqlDialectUtils.limitParam(Dialect.ORIGINAL, "limit", true));
        assertEquals("LIMIT #{reqVO.limit}", SqlDialectUtils.limitParam(Dialect.POSTGRESQL, "reqVO.limit", true));
        assertEquals("FETCH FIRST #{limit} ROWS ONLY", SqlDialectUtils.limitParam(Dialect.ORACLE, "limit", false));
        assertEquals("OFFSET 0 ROWS FETCH NEXT #{limit} ROWS ONLY", SqlDialectUtils.limitParam(Dialect.SQLSERVER, "limit", true));
        assertEquals("ORDER BY (SELECT NULL) OFFSET 0 ROWS FETCH NEXT #{limit} ROWS ONLY",
                SqlDialectUtils.limitParam(Dialect.SQLSERVER, "limit", false));
        assertEquals("LIMIT #{limit}", SqlDialectUtils.limitParam(Dialect.DM, "limit", false));
        assertEquals("LIMIT #{limit}", SqlDialectUtils.limitParam(Dialect.OSCAR, "limit", false));
        // 引數名只能是識別符號或屬性路徑
        for (Dialect dialect : Dialect.values()) {
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.limitParam(dialect, "limit} OR 1=1 #{a", true));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.limitParam(dialect, "1", true));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.limitParam(dialect, "", true));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.limitParam(dialect, null, true));
        }
    }

    // ========== 分批刪除 ==========

    @Test
    public void testDeleteBatchByLessThan() {
        // 原有語句保持不變
        assertEquals("DELETE FROM infra_job_log WHERE create_time < #{createTime} LIMIT #{limit}",
                SqlDialectUtils.deleteBatchByLessThan(Dialect.ORIGINAL, "infra_job_log", "create_time", "createTime", "limit"));
        assertEquals("DELETE FROM infra_job_log WHERE id IN (SELECT id FROM infra_job_log"
                        + " WHERE create_time < #{createTime} LIMIT #{limit})",
                SqlDialectUtils.deleteBatchByLessThan(Dialect.POSTGRESQL, "infra_job_log", "create_time", "createTime", "limit"));
        assertEquals("DELETE FROM system_oauth2_access_token WHERE expires_time < #{expiresTime} AND ROWNUM <= #{limit}",
                SqlDialectUtils.deleteBatchByLessThan(Dialect.ORACLE, "system_oauth2_access_token", "expires_time", "expiresTime", "limit"));
        assertEquals("DELETE FROM system_oauth2_access_token WHERE id IN (SELECT TOP (#{limit}) id FROM system_oauth2_access_token"
                        + " WHERE expires_time < #{expiresTime})",
                SqlDialectUtils.deleteBatchByLessThan(Dialect.SQLSERVER, "system_oauth2_access_token", "expires_time", "expiresTime", "limit"));
        // 達夢：原有語句
        assertEquals("DELETE FROM infra_job_log WHERE create_time < #{createTime} LIMIT #{limit}",
                SqlDialectUtils.deleteBatchByLessThan(Dialect.DM, "infra_job_log", "create_time", "createTime", "limit"));
        // 神通：DELETE ... LIMIT 報語法錯誤，與 PostgreSQL 一致按主鍵 id 的子查詢選出一批
        assertEquals("DELETE FROM infra_job_log WHERE id IN (SELECT id FROM infra_job_log"
                        + " WHERE create_time < #{createTime} LIMIT #{limit})",
                SqlDialectUtils.deleteBatchByLessThan(Dialect.OSCAR, "infra_job_log", "create_time", "createTime", "limit"));
    }

    @Test
    public void testDeleteBatchByLessThan_invalidName() {
        for (Dialect dialect : Dialect.values()) {
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.deleteBatchByLessThan(dialect,
                    "infra_job_log; DROP TABLE t", "create_time", "createTime", "limit"));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.deleteBatchByLessThan(dialect,
                    "infra_job_log", "create_time) OR (1=1", "createTime", "limit"));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.deleteBatchByLessThan(dialect,
                    "infra_job_log", "create_time", "createTime} OR 1=1 OR #{a", "limit"));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.deleteBatchByLessThan(dialect,
                    "infra_job_log", "create_time", "createTime", null));
        }
    }

    /**
     * MyBatis Plus 租戶、資料許可權外掛會使用 JSqlParser 解析最終 SQL，所有方言的語句均需可被解析
     *
     * 注意：JSqlParser 5.2 不支援 DELETE TOP (?)，因此 SQL Server 使用主鍵子查詢
     */
    @Test
    public void testLimitAndDelete_parsedByJSqlParser() throws Exception {
        for (Dialect dialect : Dialect.values()) {
            String deleteSql = SqlDialectUtils.deleteBatchByLessThan(dialect, "infra_job_log", "create_time", "createTime", "limit");
            assertNotNull(CCJSqlParserUtil.parse(bind(deleteSql)), dialect + " " + deleteSql);

            String orderedSql = "SELECT user_id AS userId, COUNT(*) AS messageCount FROM im_private_message"
                    + " WHERE send_time >= ? GROUP BY user_id ORDER BY messageCount DESC "
                    + SqlDialectUtils.limitParam(dialect, "limit", true);
            assertNotNull(CCJSqlParserUtil.parse(bind(orderedSql)), dialect + " " + orderedSql);
            String unorderedSql = "SELECT * FROM hrm_salary_option WHERE code = ? "
                    + SqlDialectUtils.limitRows(dialect, 1, false);
            assertNotNull(CCJSqlParserUtil.parse(unorderedSql), dialect + " " + unorderedSql);
        }
    }

    // ========== HTML 標籤 ==========

    @Test
    public void testStripHtmlTags() {
        // 原有片段（含 H2、達夢）與 Oracle 保持原有寫法，PostgreSQL 系傳 'g' 全域性替換
        assertEquals("REGEXP_REPLACE(extension.html, '<[^>]*>', '')",
                SqlDialectUtils.stripHtmlTags(Dialect.ORIGINAL, "extension.html"));
        assertEquals("REGEXP_REPLACE(extension.html, '<[^>]*>', '')",
                SqlDialectUtils.stripHtmlTags(Dialect.H2, "extension.html"));
        assertEquals("REGEXP_REPLACE(extension.html, '<[^>]*>', '')",
                SqlDialectUtils.stripHtmlTags(Dialect.DM, "extension.html"));
        // 神通：三引數預設全域性替換，不接受第 4 個引數 'g'
        assertEquals("REGEXP_REPLACE(extension.html, '<[^>]*>', '')",
                SqlDialectUtils.stripHtmlTags(Dialect.OSCAR, "extension.html"));
        assertEquals("REGEXP_REPLACE(extension.html, '<[^>]*>', '')",
                SqlDialectUtils.stripHtmlTags(Dialect.ORACLE, "extension.html"));
        assertEquals("REGEXP_REPLACE(extension.html, '<[^>]*>', '', 'g')",
                SqlDialectUtils.stripHtmlTags(Dialect.POSTGRESQL, "extension.html"));
        // SQL Server：按 > 拆分為 JSON 陣列，CHARINDEX 與 LEFT 使用同一個二進位制排序規則，按段序拼接後恢復資料庫預設排序規則
        String value = "yd_h.value COLLATE Latin1_General_100_BIN2";
        assertEquals("CAST((SELECT STRING_AGG(CAST(CASE WHEN yd_h.idx = yd_h.cnt - 1 THEN yd_h.value"
                        + " WHEN CHARINDEX(N'<', " + value + ") > 0 THEN LEFT(" + value + ", CHARINDEX(N'<', " + value + ") - 1)"
                        + " ELSE yd_h.value + N'>' END AS nvarchar(max)), N'') WITHIN GROUP (ORDER BY yd_h.idx)"
                        + " FROM (SELECT CAST([key] AS int) AS idx, value, COUNT(*) OVER () AS cnt"
                        + " FROM OPENJSON(N'[\"' + REPLACE(STRING_ESCAPE(extension.html, 'json') COLLATE Latin1_General_100_BIN2,"
                        + " N'>', N'\",\"') + N'\"]')) yd_h) AS nvarchar(max)) COLLATE DATABASE_DEFAULT",
                SqlDialectUtils.stripHtmlTags(Dialect.SQLSERVER, "extension.html"));
        // 片段不含 {、%，可直接用於 Wrapper 的 apply 與 selectFunc（會經過 String.format）範本
        for (Dialect dialect : Dialect.values()) {
            String sql = SqlDialectUtils.stripHtmlTags(dialect, "extension.html");
            assertFalse(sql.contains("{") || sql.contains("%"), dialect + " " + sql);
        }
    }

    /**
     * CMS 搜尋正文的用法：WHERE 中的 LIKE 條件、SELECT 中的得分 CASE WHEN，以及分頁計數，所有方言均需可被 JSqlParser 解析
     */
    @Test
    public void testStripHtmlTags_parsedByJSqlParser() throws Exception {
        for (Dialect dialect : Dialect.values()) {
            String text = "REPLACE(REPLACE(REPLACE(REPLACE(REPLACE("
                    + SqlDialectUtils.stripHtmlTags(dialect, "extension.html") + ", "
                    + "'&nbsp;', ' '), '&lt;', '<'), '&gt;', '>'), '&quot;', '\"'), '&amp;', '&')";
            String like = "(" + text + " LIKE CONCAT(CONCAT('%', ?), '%') ESCAPE '!'"
                    + " OR (COALESCE(extension.html, '') = '' AND extension.markdown LIKE CONCAT(CONCAT('%', ?), '%') ESCAPE '!'))";
            String from = " FROM cms_article t INNER JOIN cms_article_extension extension ON extension.id = t.id"
                    + " WHERE t.site_id = ? AND " + like;
            String selectSql = "SELECT t.id, CASE WHEN " + like + " THEN 1 ELSE 0 END AS search_score"
                    + from + " ORDER BY search_score DESC";
            assertNotNull(CCJSqlParserUtil.parse(selectSql), dialect + " " + selectSql);
            String countSql = "SELECT COUNT(*) AS total" + from;
            assertNotNull(CCJSqlParserUtil.parse(countSql), dialect + " " + countSql);
            String groupSql = "SELECT t.status, COUNT(*) AS total" + from + " GROUP BY t.status";
            assertNotNull(CCJSqlParserUtil.parse(groupSql), dialect + " " + groupSql);
        }
    }

    /**
     * 按目前路由到的資料來源生成：SQL Server 2012+ 使用 OPENJSON 片段，相容 PostgreSQL 的資料庫傳 'g'；
     * 關鍵詞只透過引數繫結，不拼接到 SQL 中
     */
    @Test
    public void testBoundSql_stripHtmlTags() throws Exception {
        mockDynamicRoutingDataSource(Map.of(
                "master", new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8),
                "oracle", new FakeDataSource("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe", 21),
                "sqlserver", new FakeDataSource("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 14),
                "postgresql", new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 16),
                "kingbase", new FakeDataSource("KingbaseES", "jdbc:kingbase8://127.0.0.1:54321/test", 8),
                "opengauss", new FakeDataSource("openGauss", "jdbc:opengauss://127.0.0.1:5432/test", 5),
                "highgo", new FakeDataSource("HighGo", "jdbc:highgo://127.0.0.1:5866/highgo", 6),
                "h2", new FakeDataSource("H2", "jdbc:h2:mem:testdb;MODE=MYSQL", 2),
                "dm", new FakeDataSource("DM DBMS", "jdbc:dm://127.0.0.1:5236", 8)));
        Map<String, Dialect> routes = new LinkedHashMap<>();
        routes.put("master", Dialect.ORIGINAL);
        routes.put("oracle", Dialect.ORACLE);
        routes.put("sqlserver", Dialect.SQLSERVER);
        routes.put("postgresql", Dialect.POSTGRESQL);
        routes.put("kingbase", Dialect.POSTGRESQL);
        routes.put("opengauss", Dialect.POSTGRESQL);
        routes.put("highgo", Dialect.POSTGRESQL);
        routes.put("h2", Dialect.ORIGINAL);
        routes.put("dm", Dialect.ORIGINAL);
        SqlSource sqlSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "<script>SELECT t.id FROM cms_article t INNER JOIN cms_article_extension extension ON extension.id = t.id"
                        + " ${ew.customSqlSegment}</script>", Map.class);

        for (Map.Entry<String, Dialect> route : routes.entrySet()) {
            DynamicDataSourceContextHolder.push(route.getKey());
            try {
                String text = SqlDialectUtils.stripHtmlTags("extension.html");
                assertEquals(SqlDialectUtils.stripHtmlTags(route.getValue(), "extension.html"), text, route.getKey());
                String like = text + " LIKE CONCAT(CONCAT('%', {0}), '%') ESCAPE '!'";
                QueryWrapper<Object> wrapper = new QueryWrapper<>();
                wrapper.eq("t.site_id", 1L).apply(like, "50!%");
                BoundSql boundSql = sqlSource.getBoundSql(Map.of("ew", wrapper));
                String sql = normalize(boundSql.getSql());
                assertTrue(sql.contains(normalize(bindIndexParams(like))), route.getKey() + " " + sql);
                assertFalse(sql.contains("50!%"), sql);
                assertEquals(List.of(1L, "50!%"), getParameterValues(boundSql, wrapper), route.getKey());
                assertNotNull(CCJSqlParserUtil.parse(sql), route.getKey() + " " + sql);
            } finally {
                DynamicDataSourceContextHolder.poll();
            }
        }
    }

    // ========== LIKE 轉義 ==========

    @Test
    public void testEscapeLike_wildcardsWithEscapeCharFirst() {
        // 先轉義轉義符本身，原文中的 ! 不會與後續生成的 !% 混淆
        assertEquals("100!% !_off !!!%", SqlDialectUtils.escapeLike("100% _off !%"));
        assertEquals("普通文字", SqlDialectUtils.escapeLike("普通文字"));
    }

    @Test
    public void testEscapeLike_bracketOnlyForSqlServer() {
        try (MockedStatic<JdbcUtils> jdbcUtils = mockStatic(JdbcUtils.class)) {
            jdbcUtils.when(() -> JdbcUtils.isSQLServer(any(DbType.class))).thenCallRealMethod();
            // 不含 [ 時不識別資料庫型別，單獨的 ] 在各資料庫均為字面量
            assertEquals("100!% !_off !!!%", SqlDialectUtils.escapeLike("100% _off !%"));
            assertEquals("a]b", SqlDialectUtils.escapeLike("a]b"));
            jdbcUtils.verify(JdbcUtils::getDbType, never());

            // SQL Server：先轉義 !、%、_，再將每個 [ 轉義一次為 ![，包括重複、不成對、範圍、取反的字元類
            Map<String, String> sqlServerCases = Map.of(
                    "![a]%_", "!!![a]!%!_",
                    "[[a", "![![a",
                    "[", "![",
                    "[a-z]", "![a-z]",
                    "[^a]", "![^a]",
                    "a]", "a]");
            for (DbType dbType : List.of(DbType.SQL_SERVER, DbType.SQL_SERVER2005)) {
                jdbcUtils.when(JdbcUtils::getDbType).thenReturn(dbType);
                sqlServerCases.forEach((value, expected) ->
                        assertEquals(expected, SqlDialectUtils.escapeLike(value), dbType + " " + value));
            }

            // 其它資料庫的 [ 本身就是字面量，保持不轉義（Oracle 的轉義符後不能跟 [）
            for (DbType dbType : List.of(DbType.MYSQL, DbType.POSTGRE_SQL, DbType.ORACLE, DbType.DM)) {
                jdbcUtils.when(JdbcUtils::getDbType).thenReturn(dbType);
                assertEquals("!![a]!%!_", SqlDialectUtils.escapeLike("![a]%_"), dbType.name());
                assertEquals("[^a]", SqlDialectUtils.escapeLike("[^a]"), dbType.name());
            }
        }
    }

    @Test
    public void testEscapeLike_resolveDbTypeForEachCall() {
        try (MockedStatic<JdbcUtils> jdbcUtils = mockStatic(JdbcUtils.class)) {
            jdbcUtils.when(() -> JdbcUtils.isSQLServer(any(DbType.class))).thenCallRealMethod();
            // 每次呼叫按目前路由到的資料來源識別，切換資料來源後不沿用 SQL Server 的轉義
            jdbcUtils.when(JdbcUtils::getDbType).thenReturn(DbType.SQL_SERVER, DbType.ORACLE, DbType.SQL_SERVER);
            assertEquals("![a]", SqlDialectUtils.escapeLike("[a]"));
            assertEquals("[a]", SqlDialectUtils.escapeLike("[a]"));
            assertEquals("![a]", SqlDialectUtils.escapeLike("[a]"));
            jdbcUtils.verify(JdbcUtils::getDbType, times(3));
        }
    }

    // ========== 布林 ==========

    @Test
    public void testIsTrue() {
        // 標準 DDL 中 Boolean 欄位為 bool 的資料庫
        assertEquals("t.new_visitor = TRUE", SqlDialectUtils.isTrue(DbType.POSTGRE_SQL, "t.new_visitor"));
        assertEquals("t.new_visitor = TRUE", SqlDialectUtils.isTrue(DbType.KINGBASE_ES, "t.new_visitor"));
        assertEquals("t.new_visitor = TRUE", SqlDialectUtils.isTrue(DbType.OPENGAUSS, "t.new_visitor"));
        assertEquals("t.new_visitor = TRUE", SqlDialectUtils.isTrue(DbType.GAUSS_DB, "t.new_visitor"));
        assertEquals("t.new_visitor = TRUE", SqlDialectUtils.isTrue(DbType.OSCAR, "t.new_visitor"));
        assertEquals("t.new_visitor = TRUE", SqlDialectUtils.isTrue(DbType.H2, "t.new_visitor"));
        // 標準 DDL 中 Boolean 欄位為 bit、NUMBER(1, 0) 的資料庫
        assertEquals("extended = 1", SqlDialectUtils.isTrue(DbType.MYSQL, "extended"));
        assertEquals("extended = 1", SqlDialectUtils.isTrue(DbType.MARIADB, "extended"));
        assertEquals("extended = 1", SqlDialectUtils.isTrue(DbType.OCEAN_BASE, "extended"));
        assertEquals("extended = 1", SqlDialectUtils.isTrue(DbType.ORACLE, "extended"));
        assertEquals("extended = 1", SqlDialectUtils.isTrue(DbType.SQL_SERVER, "extended"));
        assertEquals("extended = 1", SqlDialectUtils.isTrue(DbType.SQL_SERVER2005, "extended"));
        assertEquals("extended = 1", SqlDialectUtils.isTrue(DbType.DM, "extended"));
    }

    @Test
    public void testIsTrue_unsupportedDbType() {
        // 未識別的資料庫不按 MySQL 處理
        assertThrows(IllegalStateException.class, () -> SqlDialectUtils.isTrue(null, "extended"));
        for (DbType dbType : List.of(DbType.SQLITE, DbType.DB2, DbType.VASTBASE, DbType.OTHER)) {
            assertThrows(IllegalStateException.class, () -> SqlDialectUtils.isTrue(dbType, "extended"), dbType.name());
        }
    }

    @Test
    public void testIsTrue_invalidColumn() {
        for (DbType dbType : List.of(DbType.POSTGRE_SQL, DbType.MYSQL, DbType.ORACLE, DbType.SQL_SERVER)) {
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.isTrue(dbType, "extended) OR (1=1"));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.isTrue(dbType, "extended = 0 OR extended"));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.isTrue(dbType, "extended;drop table t"));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.isTrue(dbType, "'1'"));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.isTrue(dbType, ""));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.isTrue(dbType, null));
        }
    }

    @Test
    public void testIsTrue_resolvedByProduct() {
        assertEquals("extended = TRUE", isTrue("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a"));
        assertEquals("extended = TRUE", isTrue("KingbaseES", "jdbc:kingbase8://127.0.0.1:54321/test"));
        assertEquals("extended = TRUE", isTrue("openGauss", "jdbc:opengauss://127.0.0.1:5432/test"));
        assertEquals("extended = TRUE", isTrue("GaussDB", "jdbc:gaussdb://127.0.0.1:8000/test"));
        assertEquals("extended = TRUE", isTrue("OSCAR", "jdbc:oscar://127.0.0.1:2003/osrdb"));
        assertEquals("extended = TRUE", isTrue("H2", "jdbc:h2:mem:testdb;MODE=MYSQL"));
        // 瀚高原生驅動的產品名未登記，按 URL 歸為 PostgreSQL；MogDB 透過 PostgreSQL 驅動連線時產品名為 PostgreSQL
        assertEquals("extended = TRUE", isTrue("HighGo", "jdbc:highgo://127.0.0.1:5866/highgo"));
        assertEquals("extended = TRUE", isTrue("PostgreSQL", "jdbc:mogdb://127.0.0.1:5432/test"));
        assertEquals("extended = 1", isTrue("MySQL", "jdbc:mysql://127.0.0.1:3306/a"));
        assertEquals("extended = 1", isTrue("MariaDB", "jdbc:mariadb://127.0.0.1:3306/a"));
        assertEquals("extended = 1", isTrue("OceanBase", "jdbc:oceanbase://127.0.0.1:2881/a"));
        assertEquals("extended = 1", isTrue("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe"));
        assertEquals("extended = 1", isTrue("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433"));
        assertEquals("extended = 1", isTrue("DM DBMS", "jdbc:dm://127.0.0.1:5236"));
        // 未識別的產品、產品名為空
        assertThrows(IllegalArgumentException.class, () -> isTrue("SQLite", "jdbc:sqlite:/tmp/test.db"));
        assertThrows(IllegalStateException.class, () -> isTrue(null, "jdbc:unknown://127.0.0.1/test"));
    }

    @Test
    public void testIsTrue_followsDynamicRouting() {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17);
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);
        FakeDataSource h2 = new FakeDataSource("H2", "jdbc:h2:mem:testdb;MODE=MYSQL", 2);
        mockDynamicRoutingDataSource(Map.of("master", postgresql, "mysql", mysql, "h2", h2));

        for (int i = 0; i < 3; i++) {
            // 未切換時為主庫
            assertEquals("t.new_visitor = TRUE", SqlDialectUtils.isTrue("t.new_visitor"));
            DynamicDataSourceContextHolder.push("mysql");
            assertEquals("t.new_visitor = 1", SqlDialectUtils.isTrue("t.new_visitor"));
            DynamicDataSourceContextHolder.push("h2");
            assertEquals("t.new_visitor = TRUE", SqlDialectUtils.isTrue("t.new_visitor"));
            DynamicDataSourceContextHolder.poll();
            assertEquals("t.new_visitor = 1", SqlDialectUtils.isTrue("t.new_visitor"));
            DynamicDataSourceContextHolder.poll();
        }
        assertEquals(1, postgresql.getConnectionCount());
        assertEquals(1, mysql.getConnectionCount());
        assertEquals(1, h2.getConnectionCount());
    }

    @Test
    public void testIsTrue_transactionUsesBoundConnection() throws SQLException {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://probe/boolean", 17);
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://probe/boolean", 8);
        mockDynamicRoutingDataSource(Map.of("master", postgresql, "mysql", mysql));
        DynamicRoutingDataSource routing = SpringUtil.getBean(DynamicRoutingDataSource.class);
        Connection held = postgresql.getDataSource().getConnection();
        TransactionSynchronizationManager.bindResource(routing, new ConnectionHolder(held));
        DynamicDataSourceContextHolder.push("mysql");
        try {
            // Spring 事務的執行連線仍為 PG，切換執行緒路由鍵不會改變它
            assertEquals("extended = TRUE", SqlDialectUtils.isTrue("extended"));
            assertEquals(1, postgresql.getConnectionCount());
            assertEquals(0, mysql.getConnectionCount());
            assertEquals(0, postgresql.closeCount);
        } finally {
            TransactionSynchronizationManager.unbindResource(routing);
            held.close();
        }
        // 事務結束後該路由真正使用 MySQL
        assertEquals("extended = 1", SqlDialectUtils.isTrue("extended"));
        assertEquals(1, mysql.getConnectionCount());
    }

    /**
     * MyBatis Plus 租戶等外掛會使用 JSqlParser 解析最終 SQL，所有資料庫型別的片段均需可被解析
     */
    @Test
    public void testIsTrue_parsedByJSqlParser() throws Exception {
        for (DbType dbType : List.of(DbType.POSTGRE_SQL, DbType.KINGBASE_ES, DbType.OPENGAUSS, DbType.GAUSS_DB,
                DbType.OSCAR, DbType.H2, DbType.MYSQL, DbType.MARIADB, DbType.OCEAN_BASE, DbType.ORACLE,
                DbType.SQL_SERVER, DbType.SQL_SERVER2005, DbType.DM)) {
            String condition = SqlDialectUtils.isTrue(dbType, "t.new_visitor");
            String name = "CASE WHEN " + condition + " THEN '1' ELSE '0' END";
            String sql = "SELECT t.site_id AS siteId, " + name + " AS name,"
                    + " SUM(CASE WHEN " + condition + " THEN 1 ELSE 0 END) AS nvCount FROM cms_visit_log t"
                    + " WHERE t.create_time >= ? GROUP BY t.site_id, " + name + ", t.session_id";
            assertNotNull(CCJSqlParserUtil.parse(sql), dbType + " " + condition);
        }
    }

    @Test
    public void testBoundSql_isTrue() {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17);
        FakeDataSource oracle = new FakeDataSource("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe", 21);
        mockDynamicRoutingDataSource(Map.of("master", postgresql, "oracle", oracle));
        SqlSource sqlSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "<script>SELECT type_id AS typeId, SUM(CASE WHEN " + P + "isTrue('extended')} THEN 1 ELSE 0 END) AS extendedCount"
                        + " FROM cms_mailbox WHERE deleted = 0 AND site_id = #{siteId} GROUP BY type_id</script>", Map.class);
        Map<String, Object> params = Map.of("siteId", 1L);

        // 主庫：PostgreSQL
        BoundSql boundSql = sqlSource.getBoundSql(params);
        assertEquals("SELECT type_id AS typeId, SUM(CASE WHEN extended = TRUE THEN 1 ELSE 0 END) AS extendedCount"
                + " FROM cms_mailbox WHERE deleted = 0 AND site_id = ? GROUP BY type_id", normalize(boundSql.getSql()));
        assertParameters(boundSql, "siteId");

        // 同一個 SqlSource 在下一次執行時，跟隨路由切換到 Oracle
        DynamicDataSourceContextHolder.push("oracle");
        boundSql = sqlSource.getBoundSql(params);
        assertEquals("SELECT type_id AS typeId, SUM(CASE WHEN extended = 1 THEN 1 ELSE 0 END) AS extendedCount"
                + " FROM cms_mailbox WHERE deleted = 0 AND site_id = ? GROUP BY type_id", normalize(boundSql.getSql()));
        assertParameters(boundSql, "siteId");
    }

    // ========== 日期運算 ==========

    // DONE @AI：是不是融合到一個 SqlDialectUtilsTest 單測裡；（已合併：原 SqlDialectUtilsDateTest 的 9 個用例遷入本分段，
    // 同名的 JSqlParser 用例改名為 testDateFragments_parsedByJSqlParser，編號引數替換使用 bindIndexParams，原獨立測試類已刪除）
    // 各資料庫的執行結果需在真實資料庫上驗證，這裡只驗證片段的分支、引數佔位與可解析性

    @Test
    public void testDateDecayScore() {
        // MySQL 系、H2：原有片段
        String mysql = "{0} * POWER({1}, GREATEST(ABS(TIMESTAMPDIFF(SECOND, t.publish_time, {2})) / 86400E0 - {3}, 0) / {4})";
        for (DbType dbType : List.of(DbType.MYSQL, DbType.MARIADB, DbType.OCEAN_BASE, DbType.H2)) {
            assertEquals(mysql, SqlDialectUtils.dateDecayScore(dbType, "t.publish_time"), dbType.name());
        }
        // 達夢：顯式轉為 DOUBLE，避免整數除法
        assertEquals("{0} * POWER(CAST({1} AS DOUBLE), GREATEST(CAST(ABS(TIMESTAMPDIFF(SECOND, t.publish_time, {2}))"
                + " AS DOUBLE) / 86400 - {3}, 0) / {4})", SqlDialectUtils.dateDecayScore(DbType.DM, "t.publish_time"));
        // PostgreSQL 系：顯式保留 NULL；權重、衰減係數、天數均按 NUMERIC 計算，避免 FLOAT8 下溢報錯，也不按閾值截斷指數
        String postgresql = "CASE WHEN t.publish_time IS NOT NULL THEN CAST({0} AS NUMERIC) * POWER(CAST({1} AS NUMERIC),"
                + " GREATEST(CAST(ABS(TRUNC(EXTRACT(EPOCH FROM (CAST({2} AS TIMESTAMP) - CAST(t.publish_time AS TIMESTAMP)))))"
                + " AS NUMERIC) / 86400 - {3}, 0) / {4}) END";
        for (DbType dbType : List.of(DbType.POSTGRE_SQL, DbType.KINGBASE_ES, DbType.OPENGAUSS, DbType.GAUSS_DB)) {
            String sql = SqlDialectUtils.dateDecayScore(dbType, "t.publish_time");
            assertEquals(postgresql, sql, dbType.name());
            assertFalse(sql.contains("DOUBLE PRECISION"), dbType.name());
            assertFalse(sql.contains("LEAST"), dbType.name());
        }
        // Oracle：TIMESTAMP(9) 相減，按 INTERVAL 各部分求秒
        String interval = "(CAST({2} AS TIMESTAMP(9)) - CAST(t.publish_time AS TIMESTAMP(9)))";
        assertEquals("{0} * POWER(CAST({1} AS BINARY_DOUBLE), GREATEST(CAST(ABS(TRUNC("
                + "EXTRACT(DAY FROM " + interval + ") * 86400 + EXTRACT(HOUR FROM " + interval + ") * 3600"
                + " + EXTRACT(MINUTE FROM " + interval + ") * 60 + EXTRACT(SECOND FROM " + interval + ")"
                + ")) AS BINARY_DOUBLE) / 86400 - {3}, 0) / {4})", SqlDialectUtils.dateDecayScore(DbType.ORACLE, "t.publish_time"));
    }

    /**
     * 神通：沒有 TIMESTAMPDIFF，INTERVAL 不支援 EXTRACT，TIMESTAMP 最大精度為 6；按日期差、日內整秒差求整秒，再按六位微秒文字向零修正。
     * 顯式保留 NULL。指數按 FLOAT8 計算（寬 NUMERIC 的除法只保留約 9 位小數，1 秒的得分與 MySQL 相差約 5E-11）；
     * 權重、衰減係數、乘積按 NUMERIC(1000, 500) 計算（FLOAT8 的 POWER 下溢報錯，NUMBER 丟失 1E-300）；
     * 衰減部分按 MySQL DOUBLE 舍入為 0（不大於 2^-1075）時為 0；同 MySQL 先將衰減部分舍入為 Double，再乘以權重
     */
    @Test
    public void testDateDecayScore_oscar() {
        String begin = "CAST(t.publish_time AS TIMESTAMP(6))";
        String end = "CAST({2} AS TIMESTAMP(6))";
        String forward = "(CAST(DATEDIFF('DAY', TRUNC(" + begin + "), TRUNC(" + end + ")) AS BIGINT) * 86400"
                + " + (EXTRACT(HOUR FROM " + end + ") - EXTRACT(HOUR FROM " + begin + ")) * 3600"
                + " + (EXTRACT(MINUTE FROM " + end + ") - EXTRACT(MINUTE FROM " + begin + ")) * 60"
                + " + TRUNC(EXTRACT(SECOND FROM " + end + ")) - TRUNC(EXTRACT(SECOND FROM " + begin + "))"
                + " - CASE WHEN TO_CHAR(" + end + ", 'US') < TO_CHAR(" + begin + ", 'US') THEN 1 ELSE 0 END)";
        String backward = "(CAST(DATEDIFF('DAY', TRUNC(" + end + "), TRUNC(" + begin + ")) AS BIGINT) * 86400"
                + " + (EXTRACT(HOUR FROM " + begin + ") - EXTRACT(HOUR FROM " + end + ")) * 3600"
                + " + (EXTRACT(MINUTE FROM " + begin + ") - EXTRACT(MINUTE FROM " + end + ")) * 60"
                + " + TRUNC(EXTRACT(SECOND FROM " + begin + ")) - TRUNC(EXTRACT(SECOND FROM " + end + "))"
                + " - CASE WHEN TO_CHAR(" + begin + ", 'US') < TO_CHAR(" + end + ", 'US') THEN 1 ELSE 0 END)";
        String exponent = "GREATEST(CAST(CASE WHEN " + end + " >= " + begin + " THEN " + forward + " ELSE " + backward
                + " END AS FLOAT8) / 86400 - CAST({3} AS FLOAT8), 0) / CAST({4} AS FLOAT8)";
        String sql = SqlDialectUtils.dateDecayScore(DbType.OSCAR, "t.publish_time");

        // 衰減係數的對數：次正規數不能轉為 FLOAT8，按寬 NUMERIC 乘以 1E300 歸一化；正規數仍按 LN(FLOAT8)
        // 神通對未執行的 ELSE 分支也會先轉換引數：ELSE 分支只轉換“次正規數取 1，否則取原值”的 CASE 結果
        String subnormal = "CAST({1} AS NUMERIC(1000, 500)) < CAST(2.2250738585072014E-308 AS NUMERIC(1000, 500))";
        String lnDecay = "CASE WHEN " + subnormal
                + " THEN LN(CAST({1} AS NUMERIC(1000, 500)) * CAST(1E300 AS NUMERIC(1000, 500))) - LN(CAST(1E300 AS FLOAT8))"
                + " ELSE LN(CAST(CASE WHEN " + subnormal + " THEN 1 ELSE CAST({1} AS NUMERIC(1000, 500)) END AS FLOAT8)) END";
        String lnScore = "(" + exponent + ") * (" + lnDecay + ")";
        // 對數積 L 出現 4 次，按 L 核對結構：先將衰減部分舍入為 Double（次正規區按 2^-1074 的整數倍），再乘以權重
        assertEquals("CASE WHEN t.publish_time IS NULL THEN NULL"
                + " WHEN L <= -745.1332191019412 THEN 0"
                + " WHEN L < -708 THEN CAST({0} AS NUMERIC(1000, 500)) * (CAST(CAST((EXP(CAST(744.4400719213812 AS FLOAT8)"
                + " - GREATEST(CAST(708 AS FLOAT8), 0 - GREATEST(L, CAST(-745.1332191019412 AS FLOAT8))))"
                + " + CAST(4503599627370496 AS FLOAT8)) - CAST(4503599627370496 AS FLOAT8) AS BIGINT) AS NUMERIC(1000, 500))"
                + " * POWER(CAST(0.5 AS NUMERIC(1000, 500)), 1074))"
                + " ELSE CAST({0} AS NUMERIC(1000, 500)) * CAST(EXP(GREATEST(L, CAST(-708 AS FLOAT8))) AS NUMERIC(1000, 500)) END",
                sql.replace(lnScore, "L"));
        // 不使用神通不支援的 TIMESTAMPDIFF、INTERVAL 的 EXTRACT、TIMESTAMP(9)
        assertFalse(sql.contains("TIMESTAMPDIFF"));
        assertFalse(sql.contains("EPOCH"));
        assertFalse(sql.contains(" - CAST(t.publish_time"));
        assertFalse(sql.contains("TIMESTAMP(9)"));
        // 歸零邊界為 MySQL DOUBLE 的下溢邊界 ln(2^-1075)，不是任意閾值：0.5 的 1075 次方為 0，1074.9999 次方仍為正數
        assertEquals(-1075 * Math.log(2), Double.parseDouble("-745.1332191019412"), 1E-12);
        assertEquals(0D, Math.pow(0.5, 1075));
        assertTrue(Math.pow(0.5, 1074.9999) > 0);
        assertFalse(sql.contains("-600"));
        // 次正規數的判斷邊界為 Double.MIN_NORMAL；Double.MIN_VALUE（4.9E-324）走歸一化分支，乘以 1E300 後為正規數
        assertEquals(Double.toString(Double.MIN_NORMAL), "2.2250738585072014E-308");
        assertTrue(Double.MIN_VALUE < Double.MIN_NORMAL);
        assertTrue(Double.MIN_VALUE * 1E300 >= Double.MIN_NORMAL);
        // 不使用預設標度為 0 的 NUMERIC、丟失極小值的 NUMBER
        assertFalse(sql.contains("AS NUMERIC)"));
        assertFalse(sql.contains("NUMBER"));
        // 神通的 POWER 在指數為 NUMERIC、BIGINT 時轉為 FLOAT8，結果低於正規數範圍即報錯：不對衰減係數直接 POWER，
        // 只對 0.5 按整數常量 1074 次方得到寬 NUMERIC 的最小單位，不用 4.9E-324 的近似值
        assertFalse(sql.contains("POWER(CAST({1}"));
        assertFalse(sql.contains("4.9E-324"));
        // 衰減係數在任何分支都只轉為寬 NUMERIC，不直接轉為 FLOAT8
        assertFalse(sql.contains("CAST({1} AS FLOAT8"));
        assertEquals(sql.split("\\{1}", -1).length, sql.split("CAST\\(\\{1} AS NUMERIC\\(1000, 500\\)\\)", -1).length);

        // 常量：744.4400719213812 為 ln(2^1074)；EXP(-708) 為正規數且小於 2^-1021，小於該值時 Double 的間隔同為 2^-1074
        assertEquals(1074 * Math.log(2), 744.4400719213812, 1E-12);
        assertTrue(Math.exp(-708) >= Double.MIN_NORMAL && Math.exp(-708) < 2 * Double.MIN_NORMAL);
        // 未執行的分支提前求值時 EXP 的引數也在安全範圍內：次正規區的比值為 0.5 ~ 1.49 * 2^52，正規區不小於 EXP(-708)
        assertTrue(Math.exp(744.4400719213812 - 745.1332191019412) < 0.5);
        assertTrue(Math.exp(744.4400719213812 - 708) < 2 * 4503599627370496D);
        // (比值 + 2^52) - 2^52 平分時取偶數，同 IEEE 的就近舍入；CAST AS BIGINT 只轉換已舍入的整數
        assertEquals(0D, (0.5 + 4503599627370496D) - 4503599627370496D);
        assertEquals(2D, (1.5 + 4503599627370496D) - 4503599627370496D);
        assertEquals(2D, (2.5 + 4503599627370496D) - 4503599627370496D);
        assertEquals(1D, (0.7071067811865476 + 4503599627370496D) - 4503599627370496D);

        // 實際文章評分（衰減係數 0.5、半徑 2 天、偏移 0）：MySQL 的 POWER 先舍入為 Double，2149 天的 0.707 個最小單位為 1 個，
        // 再乘以 Float 權重；2150 天為 0
        assertEquals(Double.MIN_VALUE, Math.pow(0.5, 1074.5));
        for (float boost : new float[]{10F, 1E20F, 1E30F}) {
            for (int days : new int[]{2148, 2149, 2150}) {
                double lnValue = days / 2D * Math.log(0.5);
                assertEquals(boost * Math.pow(0.5, days / 2D), oscarDateDecayScore(boost, lnValue), days + " " + boost);
            }
        }
        // 下溢邊界兩側、極小的衰減係數與權重
        assertEquals(Math.pow(0.5, 1074.9999), oscarDateDecayScore(1, 1074.9999 * Math.log(0.5)));
        assertEquals(0D, oscarDateDecayScore(1, 1075 * Math.log(0.5)));
        double lnMinValue = Math.log(Double.MIN_VALUE * 1E300) - Math.log(1E300);
        assertEquals(1D, oscarDateDecayScore(1, 0 * lnMinValue));
        assertEquals(Double.MIN_VALUE, oscarDateDecayScore(1, lnMinValue));
        assertEquals(Double.MIN_VALUE, oscarDateDecayScore(Double.MIN_VALUE, 0));
        // 正規區：相對誤差約為 |對數積| * 1E-16
        for (double exponentValue : new double[]{1 / 86400D, 86399 / 86400D, 900, 1000, 1021.9}) {
            double expected = Math.pow(0.5, exponentValue);
            assertEquals(expected, oscarDateDecayScore(1, exponentValue * Math.log(0.5)), expected * 1E-13);
        }
    }

    /**
     * 神通日期衰減得分：Double.MIN_VALUE 等極小的權重、衰減係數只作為 Wrapper 的編號引數繫結，不拼接到 SQL 中；
     * 引數保持 Double 型別，由 SQL 中的 CAST 決定按寬 NUMERIC 或 FLOAT8 計算
     */
    @Test
    public void testDateDecayScore_oscarBoundByWrapper() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 2, 10, 0, 0);
        QueryWrapper<Object> wrapper = new QueryWrapper<>();
        wrapper.apply(SqlDialectUtils.dateDecayScore(DbType.OSCAR, "t.publish_time") + " > 0",
                Double.MIN_VALUE, Double.MIN_VALUE, now, 0, 1);
        String sql = wrapper.getSqlSegment();

        assertFalse(sql.matches("(?s).*\\{[0-4]}.*"), sql);
        assertFalse(sql.contains("4.9E-324") || sql.contains("2026"), sql);
        // 五個編號引數各繫結一次，{2} 等在片段中重複出現時複用同一個引數
        assertEquals(5, wrapper.getParamNameValuePairs().size());
        assertTrue(wrapper.getParamNameValuePairs().values().containsAll(List.of(Double.MIN_VALUE, now, 0, 1)));
        assertEquals(2, wrapper.getParamNameValuePairs().values().stream().filter(Double.valueOf(Double.MIN_VALUE)::equals).count());
    }

    @Test
    public void testDateDecayScore_sqlServer() {
        String begin = "CAST(t.publish_time AS datetime2(7))";
        String end = "CAST({2} AS datetime2(7))";
        String forward = "(CAST(DATEDIFF(DAY, " + begin + ", " + end + ") AS BIGINT) * 86400"
                + " + DATEDIFF(SECOND, CAST(" + begin + " AS time(7)), CAST(" + end + " AS time(7)))"
                + " - CASE WHEN DATEPART(NANOSECOND, " + end + ") < DATEPART(NANOSECOND, " + begin + ") THEN 1 ELSE 0 END)";
        String backward = "(CAST(DATEDIFF(DAY, " + end + ", " + begin + ") AS BIGINT) * 86400"
                + " + DATEDIFF(SECOND, CAST(" + end + " AS time(7)), CAST(" + begin + " AS time(7)))"
                + " - CASE WHEN DATEPART(NANOSECOND, " + begin + ") < DATEPART(NANOSECOND, " + end + ") THEN 1 ELSE 0 END)";
        String days = "CAST(CASE WHEN " + end + " >= " + begin + " THEN " + forward + " ELSE " + backward
                + " END AS FLOAT) / 86400 - {3}";
        String sql = SqlDialectUtils.dateDecayScore(DbType.SQL_SERVER, "t.publish_time");

        assertEquals("{0} * POWER(CAST({1} AS FLOAT), (CASE WHEN " + days + " < 0 THEN 0 ELSE " + days + " END) / {4})", sql);
        // 不使用 2016+ 的 DATEDIFF_BIG，也不對整個時間差使用會溢位的 DATEDIFF(SECOND)
        assertFalse(sql.contains("DATEDIFF_BIG"));
        assertFalse(sql.contains("DATEDIFF(SECOND, " + begin));
        assertFalse(sql.contains("GREATEST"));
    }

    @Test
    public void testDateDecayScore_placeholders() {
        for (DbType dbType : DATE_DB_TYPES) {
            String sql = SqlDialectUtils.dateDecayScore(dbType, "t.publish_time");
            // 五個編號引數全部出現，沒有多餘的編號；片段經過 MPJ selectFunc 的 String.format 時不能含 %
            assertEquals(List.of("{0}", "{1}", "{2}", "{3}", "{4}"), distinctPlaceholders(sql), dbType.name());
            assertFalse(sql.contains("%"), dbType.name());
        }
    }

    @Test
    public void testDateDecayScore_unsupportedDbType() {
        // 未驗收的資料庫不按 MySQL 處理
        assertThrows(IllegalStateException.class, () -> SqlDialectUtils.dateDecayScore(null, "t.publish_time"));
        for (DbType dbType : List.of(DbType.SQL_SERVER2005, DbType.SQLITE, DbType.DB2, DbType.OTHER)) {
            assertThrows(IllegalStateException.class, () -> SqlDialectUtils.dateDecayScore(dbType, "t.publish_time"),
                    dbType.name());
        }
    }

    @Test
    public void testSetMillisVersion() {
        // MySQL 系、H2、達夢：原有片段
        String mysql = "live_update_time = GREATEST(CAST({0} AS DATETIME(3)),"
                + " COALESCE(TIMESTAMPADD(MICROSECOND, 1000, live_update_time), CAST({0} AS DATETIME(3))))";
        for (DbType dbType : List.of(DbType.MYSQL, DbType.MARIADB, DbType.OCEAN_BASE, DbType.H2, DbType.DM)) {
            assertEquals(mysql, SqlDialectUtils.setMillisVersion(dbType, "live_update_time"), dbType.name());
        }
        // PostgreSQL 系：引數顯式轉換型別
        String postgresql = "live_update_time = GREATEST(CAST({0} AS TIMESTAMP(3)),"
                + " COALESCE(live_update_time + INTERVAL '0.001' SECOND, CAST({0} AS TIMESTAMP(3))))";
        for (DbType dbType : List.of(DbType.POSTGRE_SQL, DbType.KINGBASE_ES, DbType.OPENGAUSS, DbType.GAUSS_DB)) {
            assertEquals(postgresql, SqlDialectUtils.setMillisVersion(dbType, "live_update_time"), dbType.name());
        }
        // Oracle：相容 DATE、TIMESTAMP 列
        assertEquals("live_update_time = GREATEST(CAST({0} AS TIMESTAMP(9)),"
                        + " COALESCE(CAST(live_update_time AS TIMESTAMP(9)) + INTERVAL '0.001' SECOND, CAST({0} AS TIMESTAMP(9))))",
                SqlDialectUtils.setMillisVersion(DbType.ORACLE, "live_update_time"));
        // SQL Server：沒有 GREATEST，原值為 NULL 時取引數
        assertEquals("live_update_time = CASE WHEN live_update_time IS NULL"
                        + " OR DATEADD(MILLISECOND, 1, live_update_time) < CAST({0} AS datetime2(3))"
                        + " THEN CAST({0} AS datetime2(3)) ELSE DATEADD(MILLISECOND, 1, live_update_time) END",
                SqlDialectUtils.setMillisVersion(DbType.SQL_SERVER, "live_update_time"));
        // 神通：不依賴 GREATEST 的 NULL 語義，原值為 NULL 時取引數
        assertEquals("live_update_time = CASE WHEN live_update_time IS NULL"
                        + " OR live_update_time + INTERVAL '0.001' SECOND < CAST({0} AS TIMESTAMP(3))"
                        + " THEN CAST({0} AS TIMESTAMP(3)) ELSE live_update_time + INTERVAL '0.001' SECOND END",
                SqlDialectUtils.setMillisVersion(DbType.OSCAR, "live_update_time"));
    }

    @Test
    public void testSetMillisVersion_unsupportedDbType() {
        assertThrows(IllegalStateException.class, () -> SqlDialectUtils.setMillisVersion(null, "live_update_time"));
        for (DbType dbType : List.of(DbType.SQL_SERVER2005, DbType.SQLITE, DbType.DB2, DbType.OTHER)) {
            assertThrows(IllegalStateException.class, () -> SqlDialectUtils.setMillisVersion(dbType, "live_update_time"),
                    dbType.name());
        }
    }

    /**
     * UpdateWrapper 的 setSql 將片段中的同一編號引數全部替換為同一個繫結值，不拼接引數值
     */
    @Test
    public void testSetMillisVersion_boundByWrapper() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 22, 0, 0, 0, 123_000_000);
        for (DbType dbType : DATE_DB_TYPES) {
            UpdateWrapper<Object> wrapper = new UpdateWrapper<>()
                    .setSql(SqlDialectUtils.setMillisVersion(dbType, "live_update_time"), now);
            String sqlSet = wrapper.getSqlSet();

            assertFalse(sqlSet.contains("{0}"), dbType.name());
            assertFalse(sqlSet.contains("2026"), dbType.name());
            assertEquals(1, wrapper.getParamNameValuePairs().size(), dbType.name());
            assertEquals(now, wrapper.getParamNameValuePairs().values().iterator().next(), dbType.name());
        }
    }

    @Test
    public void testDateFragments_invalidColumn() {
        for (DbType dbType : DATE_DB_TYPES) {
            for (String column : new String[]{"t.publish_time) OR (1=1", "publish_time;drop table t", "'1'", "", null}) {
                assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.dateDecayScore(dbType, column),
                        dbType + " " + column);
                assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.setMillisVersion(dbType, column),
                        dbType + " " + column);
            }
        }
    }

    /**
     * MyBatis Plus 租戶等外掛會使用 JSqlParser 解析最終 SQL，所有資料庫型別的日期運算片段均需可被解析
     */
    @Test
    public void testDateFragments_parsedByJSqlParser() throws Exception {
        for (DbType dbType : DATE_DB_TYPES) {
            String score = SqlDialectUtils.dateDecayScore(dbType, "t.publish_time");
            String select = "SELECT t.id, " + score + " + CASE WHEN t.slug LIKE ? THEN 3 ELSE 0 END AS search_score"
                    + " FROM cms_article t WHERE t.deleted = 0 ORDER BY search_score DESC, t.publish_time DESC, t.id DESC";
            assertNotNull(CCJSqlParserUtil.parse(bindIndexParams(select)), dbType + " " + score);

            String set = SqlDialectUtils.setMillisVersion(dbType, "live_update_time");
            String update = "UPDATE cms_interview SET status = ?, end_time = NULL, " + set
                    + " WHERE id = ? AND status = ? AND deleted = 0";
            assertNotNull(CCJSqlParserUtil.parse(bindIndexParams(update)), dbType + " " + set);
        }
    }

    // ========== 方言識別 ==========

    @Test
    public void testResolveDialect_accepted() throws SQLException {
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/ruoyi-vue-pro", 17));
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL", "jdbc:p6spy:postgresql://127.0.0.1:5432/ruoyi-vue-pro", 17));
        assertEquals(Dialect.ORACLE, resolve("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe", 21));
        assertEquals(Dialect.SQLSERVER, resolve("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 16));
        assertEquals(Dialect.SQLSERVER, resolve("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 11));
    }

    @Test
    public void testResolveDialect_original() throws SQLException {
        // MySQL 族
        assertEquals(Dialect.ORIGINAL, resolve("MySQL", "jdbc:mysql://127.0.0.1:3306/ruoyi-vue-pro", 8));
        assertEquals(Dialect.ORIGINAL, resolve("MariaDB", "jdbc:mariadb://127.0.0.1:3306/ruoyi-vue-pro", 11));
        // MariaDB 產品名已登記：p6spy 包裝、MySQL 驅動 URL 同樣為原有片段，不因登記而變為不支援
        assertEquals(Dialect.ORIGINAL, resolve("MariaDB", "jdbc:p6spy:mariadb://127.0.0.1:3306/ruoyi-vue-pro", 11));
        assertEquals(Dialect.ORIGINAL, resolve("MariaDB", "jdbc:mysql://127.0.0.1:3306/ruoyi-vue-pro", 11));
        assertEquals(Dialect.ORIGINAL, resolve("OceanBase", "jdbc:oceanbase://127.0.0.1:2881/ruoyi-vue-pro", 4));
        // 已有舊路徑：H2
        assertEquals(Dialect.ORIGINAL, resolve("H2", "jdbc:h2:mem:testdb;MODE=MYSQL", 2));
        // 達夢、神通：單獨識別，未單獨處理的片段仍為原有片段
        assertEquals(Dialect.DM, resolve("DM DBMS", "jdbc:dm://127.0.0.1:5236", 8));
        assertEquals(Dialect.OSCAR, resolve("OSCAR", "jdbc:oscar://127.0.0.1:2003/osrdb", 7));
        // 產品名已登記為其它資料庫時，URL 命中 PostgreSQL 變種的原生驅動也不按 PostgreSQL 處理
        assertEquals(Dialect.ORIGINAL, resolve("MySQL", "jdbc:p6spy:highgo://127.0.0.1:5866/highgo", 8));
        assertEquals(Dialect.DM, resolve("DM DBMS", "jdbc:p6spy:kingbase8://127.0.0.1:54321/test", 8));
    }

    /**
     * SQL Server 2012 以下：原有的 DATE_FORMAT、LIMIT、FIND_IN_SET 等 MySQL 片段無法執行，普通片段不再按 MySQL 處理；
     * JSON 片段不隨之變化，仍為原有片段
     */
    @Test
    public void testResolveDialect_legacySqlServer() throws SQLException {
        String secretUrl = "jdbc:sqlserver://127.0.0.1:1433;user=sa;password=secret";
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> resolve("Microsoft SQL Server", secretUrl, 10));
        assertTrue(ex.getMessage().contains("SQL Server 2012"), ex.getMessage());
        assertTrue(ex.getMessage().contains("10"), ex.getMessage());
        assertFalse(ex.getMessage().contains("secret"));
        assertFalse(ex.getMessage().contains("jdbc:"));
        assertThrows(IllegalStateException.class,
                () -> resolve("Microsoft SQL Server 2005", "jdbc:jtds:sqlserver://127.0.0.1:1433", 9));
        // 與 JSON 片段的識別相互獨立
        assertEquals(Dialect.ORIGINAL, resolveJson("Microsoft SQL Server", secretUrl, 10));
        assertEquals(Dialect.ORIGINAL, resolveJson("Microsoft SQL Server 2005", "jdbc:jtds:sqlserver://127.0.0.1:1433", 9));
        assertEquals(Dialect.ORIGINAL, resolveJsonValue("Microsoft SQL Server", secretUrl, 10));
        assertEquals(Dialect.ORIGINAL, resolveJsonValue("Microsoft SQL Server 2005", "jdbc:jtds:sqlserver://127.0.0.1:1433", 9));
    }

    /**
     * JSON 欄位值：在資料庫產品方言的基礎上只單獨識別達夢，不隨普通片段對神通、SQL Server 2012 以下的識別變化
     */
    @Test
    public void testResolveJsonValueDialect() throws SQLException {
        assertEquals(Dialect.DM, resolveJsonValue("DM DBMS", "jdbc:dm://127.0.0.1:5236", 8));
        assertEquals(Dialect.DM, resolveJsonValue("DM DBMS", "jdbc:p6spy:kingbase8://127.0.0.1:54321/test", 8));
        assertEquals(Dialect.ORIGINAL, resolveJsonValue("OSCAR", "jdbc:oscar://127.0.0.1:2003/osrdb", 7));
        assertEquals(Dialect.ORIGINAL, resolveJsonValue("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8));
        assertEquals(Dialect.ORIGINAL, resolveJsonValue("MariaDB", "jdbc:mariadb://127.0.0.1:3306/a", 11));
        assertEquals(Dialect.ORIGINAL, resolveJsonValue("MariaDB", "jdbc:mysql://127.0.0.1:3306/a", 11));
        assertEquals(Dialect.ORIGINAL, resolveJsonValue("H2", "jdbc:h2:mem:testdb;MODE=MYSQL", 2));
        assertEquals(Dialect.POSTGRESQL, resolveJsonValue("openGauss", "jdbc:opengauss://127.0.0.1:5432/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolveJsonValue("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17));
        assertEquals(Dialect.ORACLE, resolveJsonValue("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe", 21));
        assertEquals(Dialect.SQLSERVER, resolveJsonValue("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 11));
        assertThrows(IllegalStateException.class, () -> resolveJsonValue("SQLite", "jdbc:sqlite:/tmp/test.db", 3));
    }

    /**
     * 相容 PostgreSQL 的資料庫：與 {@link JdbcUtils#getDbType(String)} 一致，普通片段按 PostgreSQL 處理
     */
    @Test
    public void testResolveDialect_postgreSQLVariant() throws SQLException {
        // 產品名已登記：人大金倉、openGauss、GaussDB，原生驅動或 PostgreSQL 驅動均可
        assertEquals(Dialect.POSTGRESQL, resolve("KingbaseES", "jdbc:kingbase8://127.0.0.1:54321/test", 8));
        assertEquals(Dialect.POSTGRESQL, resolve("KingbaseES", "jdbc:kingbase://127.0.0.1:54321/test", 7));
        assertEquals(Dialect.POSTGRESQL, resolve("KingbaseES", "jdbc:postgresql://127.0.0.1:54321/test", 8));
        assertEquals(Dialect.POSTGRESQL, resolve("openGauss", "jdbc:opengauss://127.0.0.1:5432/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolve("openGauss", "jdbc:postgresql://127.0.0.1:5432/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolve("GaussDB", "jdbc:gaussdb://127.0.0.1:8000/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolve("GaussDB", "jdbc:postgresql://127.0.0.1:8000/test", 5));
        // 產品名為 PostgreSQL：按原生驅動 URL 識別，含 p6spy 等包裝
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL", "jdbc:highgo://127.0.0.1:5866/highgo", 6));
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL", "jdbc:p6spy:highgo://127.0.0.1:5866/highgo", 6));
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL", "jdbc:opengauss://127.0.0.1:5432/test", 9));
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL", "jdbc:mogdb://127.0.0.1:5432/test", 9));
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL", "jdbc:gaussdb://127.0.0.1:8000/test", 9));
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL", "jdbc:kingbase8://127.0.0.1:54321/test", 12));
        // 產品名未登記：按原生驅動 URL 識別，例如瀚高原生驅動的產品名 HighGo、MogDB
        assertEquals(Dialect.POSTGRESQL, resolve("HighGo", "jdbc:highgo://127.0.0.1:5866/highgo", 6));
        assertEquals(Dialect.POSTGRESQL, resolve("Highgo Database", "JDBC:HIGHGO://127.0.0.1:5866/highgo", 6));
        assertEquals(Dialect.POSTGRESQL, resolve("MogDB", "jdbc:mogdb://127.0.0.1:5432/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolve("MogDB", "jdbc:opengauss://127.0.0.1:5432/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolve("Kingbase", "jdbc:kingbase86://127.0.0.1:54321/test", 8));
        assertEquals(Dialect.POSTGRESQL, resolve("Vastbase", "jdbc:gaussdb://127.0.0.1:8000/test", 5));
        // 只識別 JDBC 協議：p6spy 包裝、大寫均可
        assertEquals(Dialect.POSTGRESQL, resolve("MogDB", "jdbc:p6spy:mogdb://127.0.0.1:5432/test", 5));
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL", "JDBC:P6SPY:OPENGAUSS://127.0.0.1:5432/test", 9));
        // PostgreSQL 官方驅動：引數、fragment 中的 :opengauss: 等不影響，按真實協議識別為 PostgreSQL
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL",
                "jdbc:postgresql://127.0.0.1:5432/a?ApplicationName=:opengauss:", 17));
        assertEquals(Dialect.POSTGRESQL, resolve("PostgreSQL",
                "jdbc:p6spy:postgresql://127.0.0.1:5432/a?ApplicationName=:highgo:#:mogdb:", 17));
    }

    @Test
    public void testResolveDialect_unsupported() {
        String secretUrl = "jdbc:sqlite:/tmp/test.db?user=root&password=secret";
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> resolve("SQLite", secretUrl, 3));
        assertTrue(ex.getMessage().contains("SQLite"));
        assertFalse(ex.getMessage().contains("secret"));
        assertFalse(ex.getMessage().contains("jdbc:"));
        // 產品名為 PostgreSQL，但 URL 不是 PostgreSQL 或已識別的變種
        assertThrows(IllegalStateException.class, () -> resolve("PostgreSQL", "jdbc:vastbase://127.0.0.1:5432/test", 9));
        // 產品名未登記，URL 也不是已識別的原生驅動；URL 中的 PostgreSQL 變種名稱（庫名、引數）不參與識別
        String secretVariantUrl = "jdbc:vastbase://127.0.0.1:5432/opengauss?user=root&password=secret";
        ex = assertThrows(IllegalStateException.class, () -> resolve("Vastbase", secretVariantUrl, 9));
        assertFalse(ex.getMessage().contains("secret"));
        assertFalse(ex.getMessage().contains("jdbc:"));
        assertThrows(IllegalStateException.class, () -> resolve("PostgreSQL", "jdbc:vastbase://127.0.0.1:5432/highgo", 9));
        // 未識別的 JDBC 協議：引數、路徑、fragment 中的 :highgo:、:opengauss: 等不能啟用 PostgreSQL 變種的識別
        for (String productName : new String[]{"PostgreSQL", "Vastbase"}) {
            for (String url : List.of("jdbc:vastbase://127.0.0.1:5432/db?ApplicationName=:opengauss:",
                    "jdbc:vastbase://127.0.0.1:5432/db?ApplicationName=:highgo:",
                    "jdbc:vastbase://127.0.0.1:5432/db:kingbase8:/x",
                    "jdbc:vastbase://127.0.0.1:5432/db#:mogdb:",
                    "jdbc:unknown:highgo://127.0.0.1:5866/highgo")) {
                assertThrows(IllegalStateException.class, () -> resolve(productName, url, 9), productName + " " + url);
                assertThrows(IllegalStateException.class, () -> resolveJson(productName, url, 9), productName + " " + url);
            }
        }
        // 產品名為空
        assertThrows(IllegalStateException.class, () -> resolve(null, "jdbc:unknown://127.0.0.1/test", 1));
    }

    @Test
    public void testGetDialect_cachedPerDataSource() {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17);
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);

        assertEquals(Dialect.POSTGRESQL, SqlDialectUtils.getDialect(postgresql.getDataSource()));
        assertEquals(Dialect.ORIGINAL, SqlDialectUtils.getDialect(mysql.getDataSource()));
        assertEquals(Dialect.POSTGRESQL, SqlDialectUtils.getDialect(postgresql.getDataSource()));
        assertEquals(Dialect.ORIGINAL, SqlDialectUtils.getDialect(mysql.getDataSource()));
        assertEquals(1, postgresql.getConnectionCount());
        assertEquals(1, mysql.getConnectionCount());
    }

    @Test
    public void testGetDialect_failureNotCached() {
        FakeDataSource broken = new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17);
        broken.setFailOnConnection(true);
        assertThrows(IllegalStateException.class, () -> SqlDialectUtils.getDialect(broken.getDataSource()));
        assertThrows(IllegalStateException.class, () -> SqlDialectUtils.getDialect(broken.getDataSource()));
        assertEquals(2, broken.getConnectionCount());

        // 恢復後可以正常識別
        broken.setFailOnConnection(false);
        assertEquals(Dialect.POSTGRESQL, SqlDialectUtils.getDialect(broken.getDataSource()));
    }

    @Test
    public void testFormatDate_transactionConnectionDoesNotBorrowOrClose() throws SQLException {
        FakeDataSource h2 = new FakeDataSource("H2", "jdbc:h2:mem:single_connection", 2);
        Connection held = h2.getDataSource().getConnection();
        h2.setFailOnConnection(true); // 目前事務已佔用唯一連線，任何額外借用都會失敗
        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        beanFactory.registerSingleton("dataSource", h2.getDataSource());
        new SpringUtil().postProcessBeanFactory(beanFactory);
        TransactionSynchronizationManager.bindResource(h2.getDataSource(), new ConnectionHolder(held));
        try {
            assertEquals("DATE_FORMAT(create_time, '%Y-%m-%d')", SqlDialectUtils.formatDate("create_time"));
            assertEquals(1, h2.getConnectionCount());
            assertEquals(0, h2.closeCount);
        } finally {
            TransactionSynchronizationManager.unbindResource(h2.getDataSource());
            held.close();
        }
    }

    @Test
    public void testGetDialect_transactionUsesBoundConnectionWithoutPoisoningRouteCache() throws SQLException {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://probe/transaction", 17);
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://probe/other", 8);
        mockDynamicRoutingDataSource(Map.of("master", postgresql, "mysql", mysql));
        DynamicRoutingDataSource routing = SpringUtil.getBean(DynamicRoutingDataSource.class);
        Connection held = postgresql.getDataSource().getConnection();
        TransactionSynchronizationManager.bindResource(routing, new ConnectionHolder(held));
        DynamicDataSourceContextHolder.push("mysql");
        try {
            // Spring 事務的執行連線仍為 PG，切換執行緒路由鍵不會改變它
            assertEquals("CAST(EXTRACT(MONTH FROM birthday) AS INTEGER)", SqlDialectUtils.month("birthday"));
            assertEquals(1, postgresql.getConnectionCount());
            assertEquals(0, mysql.getConnectionCount());
            assertEquals(0, postgresql.closeCount);
        } finally {
            TransactionSynchronizationManager.unbindResource(routing);
            held.close();
        }
        // 事務結束後該路由真正使用 MySQL，不能命中錯誤的 PG 快取
        assertEquals("MONTH(birthday)", SqlDialectUtils.month("birthday"));
        assertEquals(1, mysql.getConnectionCount());
    }

    @Test
    public void testFormatDate_followsDynamicRouting() {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17);
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);
        FakeDataSource oracle = new FakeDataSource("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe", 21);
        mockDynamicRoutingDataSource(Map.of("master", postgresql, "mysql", mysql, "oracle", oracle));

        for (int i = 0; i < 3; i++) {
            // 未切換時為主庫
            assertEquals("TO_CHAR(create_time, 'YYYY-MM-DD')", SqlDialectUtils.formatDate("create_time"));
            DynamicDataSourceContextHolder.push("mysql");
            assertEquals("DATE_FORMAT(create_time, '%Y-%m-%d')", SqlDialectUtils.formatDate("create_time"));
            DynamicDataSourceContextHolder.push("oracle");
            assertEquals("TO_CHAR(create_time, 'YYYY-MM-DD')", SqlDialectUtils.formatDate("create_time"));
            assertEquals("FROM DUAL", SqlDialectUtils.fromDual());
            DynamicDataSourceContextHolder.poll();
            assertEquals("", SqlDialectUtils.fromDual());
            DynamicDataSourceContextHolder.poll();
        }
        assertEquals(1, postgresql.getConnectionCount());
        assertEquals(1, mysql.getConnectionCount());
        assertEquals(1, oracle.getConnectionCount());
    }

    /**
     * 相容 PostgreSQL 的原生驅動：動態路由後，普通片段使用 PostgreSQL 寫法、不含 MySQL 專用函式；JSON 片段按 JSON 方言識別
     */
    @Test
    public void testFragments_postgreSQLVariantFollowsDynamicRouting() throws Exception {
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);
        Map<String, FakeDataSource> variants = new LinkedHashMap<>();
        variants.put("highgo", new FakeDataSource("HighGo", "jdbc:highgo://127.0.0.1:15866/highgo", 6));
        variants.put("kingbase", new FakeDataSource("KingbaseES", "jdbc:kingbase8://127.0.0.1:54321/test", 8));
        variants.put("opengauss", new FakeDataSource("openGauss", "jdbc:opengauss://127.0.0.1:5432/test", 5));
        variants.put("gaussdb", new FakeDataSource("GaussDB", "jdbc:gaussdb://127.0.0.1:8000/test", 5));
        variants.put("mogdb", new FakeDataSource("MogDB", "jdbc:mogdb://127.0.0.1:5432/test", 5));
        // PostgreSQL 官方驅動，引數中帶 :opengauss:：按真實協議識別為 PostgreSQL
        variants.put("postgresqlParam", new FakeDataSource("PostgreSQL",
                "jdbc:postgresql://127.0.0.1:5432/a?ApplicationName=:opengauss:", 17));
        // 未識別的協議，引數中帶 :highgo:：不能誤路由為 PostgreSQL，丟擲異常
        FakeDataSource fakeProtocol = new FakeDataSource("PostgreSQL",
                "jdbc:vastbase://127.0.0.1:5432/a?ApplicationName=:highgo:", 9);
        Map<String, FakeDataSource> dataSources = new HashMap<>(variants);
        dataSources.put("master", mysql);
        dataSources.put("fakeProtocol", fakeProtocol);
        mockDynamicRoutingDataSource(dataSources);
        // JSON 片段：PostgreSQL 官方驅動、瀚高原生驅動、人大金倉、openGauss、GaussDB（含 MogDB）使用 jsonb 寫法
        Map<String, Dialect> jsonDialects = Map.of("highgo", Dialect.POSTGRESQL, "kingbase", Dialect.POSTGRESQL,
                "opengauss", Dialect.POSTGRESQL, "gaussdb", Dialect.POSTGRESQL, "mogdb", Dialect.POSTGRESQL,
                "postgresqlParam", Dialect.POSTGRESQL);
        Pattern mysqlFunction = Pattern.compile(
                "\\b(DATE_FORMAT|DATE|HOUR|MONTH|YEAR|DAYOFMONTH|FIND_IN_SET|TIMESTAMPDIFF|TRUNCATE)\\(");
        // 與 CmsVisitLogMapper 的小時統計相同
        SqlSource visitSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "<script>SELECT " + P + "hour('t.create_time')} AS hourOfDay, COUNT(1) AS pv FROM cms_visit_log t"
                        + " WHERE t.create_time BETWEEN #{beginTime} AND #{endTime}"
                        + " GROUP BY " + P + "hour('t.create_time')} ORDER BY " + P + "hour('t.create_time')} ASC</script>",
                Map.class);
        Map<String, Object> params = new HashMap<>();
        params.put("beginTime", LocalDateTime.of(2026, 1, 1, 0, 0));
        params.put("endTime", LocalDateTime.of(2026, 1, 31, 23, 59, 59));
        String pgHour = "CAST(EXTRACT(HOUR FROM t.create_time) AS INTEGER)";
        String pgDayStart = "CAST(CAST(t.create_time AS DATE) AS TIMESTAMP)";

        for (int i = 0; i < 2; i++) {
            for (String name : variants.keySet()) {
                DynamicDataSourceContextHolder.push(name);
                List<String> fragments = List.of(SqlDialectUtils.formatDate("t.create_time"),
                        SqlDialectUtils.formatYearMonth("t.create_time"), SqlDialectUtils.formatYearDashMonth("t.create_time"),
                        SqlDialectUtils.date("t.create_time"), SqlDialectUtils.castDateText("t.create_time"),
                        SqlDialectUtils.castDate("t.create_time"), SqlDialectUtils.dayStart("t.create_time"),
                        SqlDialectUtils.month("t.create_time"), SqlDialectUtils.year("t.create_time"),
                        SqlDialectUtils.dayOfMonth("t.create_time"), SqlDialectUtils.hour("t.create_time"),
                        SqlDialectUtils.customerDealCycle("customer.create_time", "contract.order_date"),
                        SqlDialectUtils.findInSetColumn("cc.id", "cfur.contact_ids"),
                        SqlDialectUtils.limitRows(10, true), SqlDialectUtils.limitParam("limit", false),
                        SqlDialectUtils.deleteBatchByLessThan("infra_job_log", "create_time", "createTime", "limit"),
                        SqlDialectUtils.fromDual());
                List<String> expected = List.of(SqlDialectUtils.formatDate(Dialect.POSTGRESQL, "t.create_time"),
                        SqlDialectUtils.formatYearMonth(Dialect.POSTGRESQL, "t.create_time"),
                        SqlDialectUtils.formatYearDashMonth(Dialect.POSTGRESQL, "t.create_time"),
                        SqlDialectUtils.date(Dialect.POSTGRESQL, "t.create_time"),
                        SqlDialectUtils.castDateText(Dialect.POSTGRESQL, "t.create_time"),
                        SqlDialectUtils.castDate(Dialect.POSTGRESQL, "t.create_time"), pgDayStart,
                        SqlDialectUtils.month(Dialect.POSTGRESQL, "t.create_time"),
                        SqlDialectUtils.year(Dialect.POSTGRESQL, "t.create_time"),
                        SqlDialectUtils.dayOfMonth(Dialect.POSTGRESQL, "t.create_time"), pgHour,
                        SqlDialectUtils.customerDealCycle(Dialect.POSTGRESQL, "customer.create_time", "contract.order_date"),
                        SqlDialectUtils.findInSetColumn(Dialect.POSTGRESQL, "cc.id", "cfur.contact_ids"),
                        "LIMIT 10", "LIMIT #{limit}",
                        SqlDialectUtils.deleteBatchByLessThan(Dialect.POSTGRESQL, "infra_job_log", "create_time", "createTime", "limit"),
                        "");
                assertEquals(expected, fragments, name);
                for (String fragment : fragments) {
                    assertFalse(mysqlFunction.matcher(fragment).find(), name + " " + fragment);
                }

                // CMS 訪問小時統計
                BoundSql boundSql = visitSource.getBoundSql(params);
                String sql = normalize(boundSql.getSql());
                assertEquals("SELECT " + pgHour + " AS hourOfDay, COUNT(1) AS pv FROM cms_visit_log t"
                        + " WHERE t.create_time BETWEEN ? AND ? GROUP BY " + pgHour + " ORDER BY " + pgHour + " ASC", sql);
                assertParameters(boundSql, "beginTime", "endTime");
                assertNotNull(CCJSqlParserUtil.parse(sql), name + " " + sql);
                // CMS 附件按天統計：與 CmsAttachmentMapper 相同，按 dayStart 分組
                String attachmentSql = "SELECT " + pgDayStart + " AS createDate, COUNT(1) AS total FROM cms_attachment t"
                        + " WHERE t.create_time >= ? GROUP BY " + pgDayStart;
                assertNotNull(CCJSqlParserUtil.parse(attachmentSql), name + " " + attachmentSql);

                // JSON 片段按 JSON 方言識別
                assertEquals(SqlDialectUtils.jsonArrayContains(jsonDialects.get(name), "label_ids", true),
                        SqlDialectUtils.jsonArrayContains("label_ids", true), name);
                DynamicDataSourceContextHolder.poll();
            }
            // 主庫 MySQL 保持原有片段
            assertEquals("HOUR(t.create_time)", SqlDialectUtils.hour("t.create_time"));
            assertEquals("CAST(t.create_time AS DATE)", SqlDialectUtils.dayStart("t.create_time"));
            assertEquals("JSON_CONTAINS(label_ids, JSON_ARRAY({0}))", SqlDialectUtils.jsonArrayContains("label_ids", true));
        }
        // 普通片段與 JSON 片段分別按資料來源快取，各至少識別一次；快取為弱引用的條目，GC 回收後會再次識別，
        // 因此只斷言下限，不斷言固定次數。每次識別借用的連線都已關閉，快取未命中時也不洩漏
        for (Map.Entry<String, FakeDataSource> dataSource : dataSources.entrySet()) {
            if (dataSource.getValue() != fakeProtocol) {
                assertTrue(dataSource.getValue().getConnectionCount() >= 2, dataSource.getKey());
                assertEquals(dataSource.getValue().getConnectionCount(), dataSource.getValue().closeCount,
                        dataSource.getKey());
            }
        }

        // 未識別的協議：普通片段、JSON 片段均丟擲異常
        DynamicDataSourceContextHolder.push("fakeProtocol");
        assertThrows(IllegalStateException.class, () -> SqlDialectUtils.hour("t.create_time"));
        assertThrows(IllegalStateException.class, () -> SqlDialectUtils.jsonArrayContains("label_ids", true));
        DynamicDataSourceContextHolder.poll();
    }

    @Test
    public void testFragments_postgreSQLVariantTransactionUsesBoundConnection() throws SQLException {
        FakeDataSource openGauss = new FakeDataSource("openGauss", "jdbc:opengauss://probe/transaction", 5);
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://probe/other", 8);
        mockDynamicRoutingDataSource(Map.of("master", openGauss, "mysql", mysql));
        DynamicRoutingDataSource routing = SpringUtil.getBean(DynamicRoutingDataSource.class);
        Connection held = openGauss.getDataSource().getConnection();
        TransactionSynchronizationManager.bindResource(routing, new ConnectionHolder(held));
        DynamicDataSourceContextHolder.push("mysql");
        try {
            // Spring 事務的執行連線仍為 openGauss：普通片段與 JSON 片段均按 PostgreSQL 處理
            assertEquals("CAST(EXTRACT(HOUR FROM t.create_time) AS INTEGER)", SqlDialectUtils.hour("t.create_time"));
            assertEquals("CAST(CAST(t.create_time AS DATE) AS TIMESTAMP)", SqlDialectUtils.dayStart("t.create_time"));
            assertEquals(postgreSQLJsonArrayContains("label_ids"), SqlDialectUtils.jsonArrayContains("label_ids", true));
            assertEquals(1, openGauss.getConnectionCount());
            assertEquals(0, mysql.getConnectionCount());
            assertEquals(0, openGauss.closeCount);
        } finally {
            TransactionSynchronizationManager.unbindResource(routing);
            held.close();
        }
        // 事務結束後該路由真正使用 MySQL，不能命中 openGauss 的方言
        assertEquals("HOUR(t.create_time)", SqlDialectUtils.hour("t.create_time"));
        assertEquals(1, mysql.getConnectionCount());
    }

    @Test
    public void testBoundSql_xmlScript() {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17);
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);
        mockDynamicRoutingDataSource(Map.of("master", postgresql, "mysql", mysql));
        SqlSource sqlSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "<script>SELECT " + P + "formatDate('create_time')} AS time, COUNT(*) AS customerCreateCount"
                        + " FROM crm_customer WHERE create_time BETWEEN #{beginTime} AND #{endTime}"
                        + " GROUP BY " + P + "formatDate('create_time')}</script>", Map.class);
        Map<String, Object> params = new HashMap<>();
        params.put("beginTime", LocalDateTime.of(2026, 1, 1, 0, 0));
        params.put("endTime", LocalDateTime.of(2026, 1, 31, 23, 59, 59));

        // 主庫：PostgreSQL
        BoundSql boundSql = sqlSource.getBoundSql(params);
        assertEquals("SELECT TO_CHAR(create_time, 'YYYY-MM-DD') AS time, COUNT(*) AS customerCreateCount"
                + " FROM crm_customer WHERE create_time BETWEEN ? AND ?"
                + " GROUP BY TO_CHAR(create_time, 'YYYY-MM-DD')", normalize(boundSql.getSql()));
        assertParameters(boundSql, "beginTime", "endTime");

        // 同一個 SqlSource 在下一次執行時，跟隨路由切換到 MySQL
        DynamicDataSourceContextHolder.push("mysql");
        boundSql = sqlSource.getBoundSql(params);
        assertEquals("SELECT DATE_FORMAT(create_time, '%Y-%m-%d') AS time, COUNT(*) AS customerCreateCount"
                + " FROM crm_customer WHERE create_time BETWEEN ? AND ?"
                + " GROUP BY DATE_FORMAT(create_time, '%Y-%m-%d')", normalize(boundSql.getSql()));
        assertParameters(boundSql, "beginTime", "endTime");
    }

    @Test
    public void testBoundSql_annotation() {
        FakeDataSource sqlServer = new FakeDataSource("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 16);
        FakeDataSource h2 = new FakeDataSource("H2", "jdbc:h2:mem:testdb;MODE=MYSQL", 2);
        mockDynamicRoutingDataSource(Map.of("master", sqlServer, "h2", h2));
        // 與 @Select 註解相同：不使用 <script>，僅包含 ${} 時按動態 SQL 處理
        SqlSource sqlSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "SELECT " + P + "date('send_time')} AS statDate, COUNT(*) AS count FROM im_private_message"
                        + " WHERE send_time >= #{beginTime} AND send_time < #{endTime}"
                        + " GROUP BY " + P + "date('send_time')}", Map.class);
        Map<String, Object> params = new HashMap<>();
        params.put("beginTime", LocalDateTime.of(2026, 1, 1, 0, 0));
        params.put("endTime", LocalDateTime.of(2026, 2, 1, 0, 0));

        BoundSql boundSql = sqlSource.getBoundSql(params);
        assertEquals("SELECT CONVERT(varchar(10), send_time, 23) AS statDate, COUNT(*) AS count FROM im_private_message"
                + " WHERE send_time >= ? AND send_time < ?"
                + " GROUP BY CONVERT(varchar(10), send_time, 23)", normalize(boundSql.getSql()));
        assertParameters(boundSql, "beginTime", "endTime");

        DynamicDataSourceContextHolder.push("h2");
        boundSql = sqlSource.getBoundSql(params);
        assertEquals("SELECT CAST(send_time AS DATE) AS statDate, COUNT(*) AS count FROM im_private_message"
                + " WHERE send_time >= ? AND send_time < ?"
                + " GROUP BY CAST(send_time AS DATE)", normalize(boundSql.getSql()));
        assertParameters(boundSql, "beginTime", "endTime");
    }

    /**
     * MySQL、達夢等原有路徑：與 TradeOrderStatisticsMapper 的按月統計、ImStatisticsManagerMapper 的按天統計相同，
     * 不再輸出達夢無法解析的單引數 CONCAT 與 DATE 函式；僅驗證生成的 SQL，達夢上的實際執行由原生驗收覆蓋
     */
    @Test
    public void testBoundSql_originalDateFragments() throws Exception {
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);
        FakeDataSource dm = new FakeDataSource("DM DBMS", "jdbc:dm://127.0.0.1:5236", 8);
        mockDynamicRoutingDataSource(Map.of("master", mysql, "dm", dm));
        SqlSource monthSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "<script>SELECT " + P + "formatYearDashMonth('pay_time')} AS statDate, COUNT(1) AS order_pay_count,"
                        + " SUM(pay_price) AS order_pay_price FROM trade_order"
                        + " WHERE pay_status = #{trueValue} AND pay_time BETWEEN #{beginTime} AND #{endTime}"
                        + " GROUP BY " + P + "formatYearDashMonth('pay_time')} ORDER BY statDate</script>", Map.class);
        SqlSource daySource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "SELECT " + P + "date('create_time')} AS statDate, COUNT(*) AS count FROM system_users"
                        + " WHERE create_time >= #{beginTime} AND create_time < #{endTime}"
                        + " GROUP BY " + P + "date('create_time')}", Map.class);
        Map<String, Object> params = new HashMap<>();
        params.put("trueValue", true);
        params.put("beginTime", LocalDateTime.of(2026, 1, 1, 0, 0));
        params.put("endTime", LocalDateTime.of(2026, 12, 31, 23, 59, 59));

        for (String route : List.of("master", "dm")) {
            DynamicDataSourceContextHolder.push(route);
            BoundSql boundSql = monthSource.getBoundSql(params);
            String sql = normalize(boundSql.getSql());
            assertEquals("SELECT DATE_FORMAT(pay_time, '%Y-%m') AS statDate, COUNT(1) AS order_pay_count,"
                    + " SUM(pay_price) AS order_pay_price FROM trade_order"
                    + " WHERE pay_status = ? AND pay_time BETWEEN ? AND ?"
                    + " GROUP BY DATE_FORMAT(pay_time, '%Y-%m') ORDER BY statDate", sql, route);
            assertParameters(boundSql, "trueValue", "beginTime", "endTime");
            assertNotNull(CCJSqlParserUtil.parse(sql), route + " " + sql);

            boundSql = daySource.getBoundSql(params);
            sql = normalize(boundSql.getSql());
            assertEquals("SELECT CAST(create_time AS DATE) AS statDate, COUNT(*) AS count FROM system_users"
                    + " WHERE create_time >= ? AND create_time < ?"
                    + " GROUP BY CAST(create_time AS DATE)", sql, route);
            assertParameters(boundSql, "beginTime", "endTime");
            assertNotNull(CCJSqlParserUtil.parse(sql), route + " " + sql);
            DynamicDataSourceContextHolder.poll();
        }
        assertEquals(1, mysql.getConnectionCount());
        assertEquals(1, dm.getConnectionCount());
    }

    /**
     * 達夢：普通片段只單獨處理逗號分隔列表；神通：單獨處理日期字串、日期值、日部件與逗號分隔列表；
     * SQL Server 2012 以下的普通片段丟擲異常。JSON 陣列匹配、JSON 欄位值的識別結果不隨之變化
     */
    @Test
    public void testBoundSql_ordinaryDialectIsolatedFromJson() {
        mockDynamicRoutingDataSource(Map.of(
                "dm", new FakeDataSource("DM DBMS", "jdbc:dm://127.0.0.1:5236", 8),
                "oscar", new FakeDataSource("OSCAR", "jdbc:oscar://127.0.0.1:2003/osrdb", 7),
                "sqlserver2008", new FakeDataSource("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 10)));
        Map<String, Dialect> routes = new LinkedHashMap<>();
        routes.put("dm", Dialect.DM);
        routes.put("oscar", Dialect.OSCAR);
        for (Map.Entry<String, Dialect> route : routes.entrySet()) {
            DynamicDataSourceContextHolder.push(route.getKey());
            try {
                Dialect dialect = route.getValue();
                assertEquals(SqlDialectUtils.findInSetColumn(dialect, "cc.id", "cfur.contact_ids"),
                        SqlDialectUtils.findInSetColumn("cc.id", "cfur.contact_ids"), route.getKey());
                assertNotEquals(SqlDialectUtils.findInSetColumn(Dialect.ORIGINAL, "cc.id", "cfur.contact_ids"),
                        SqlDialectUtils.findInSetColumn("cc.id", "cfur.contact_ids"), route.getKey());
                assertEquals(SqlDialectUtils.formatDate(dialect, "t.create_time"),
                        SqlDialectUtils.formatDate("t.create_time"), route.getKey());
                assertEquals(SqlDialectUtils.castDateText(dialect, "t.create_time"),
                        SqlDialectUtils.castDateText("t.create_time"), route.getKey());
                assertEquals(SqlDialectUtils.dayOfMonth(dialect, "t.create_time"),
                        SqlDialectUtils.dayOfMonth("t.create_time"), route.getKey());
                assertEquals(SqlDialectUtils.hour(Dialect.ORIGINAL, "t.create_time"),
                        SqlDialectUtils.hour("t.create_time"), route.getKey());
                assertEquals(SqlDialectUtils.stripHtmlTags(Dialect.ORIGINAL, "extension.html"),
                        SqlDialectUtils.stripHtmlTags("extension.html"), route.getKey());
                assertEquals(SqlDialectUtils.jsonArrayContains(Dialect.ORIGINAL, "t.label_ids", true),
                        SqlDialectUtils.jsonArrayContains("t.label_ids", true), route.getKey());
            } finally {
                DynamicDataSourceContextHolder.poll();
            }
        }
        // 神通：普通片段、日期運算均不含實庫確認不支援的函式，也不用保留時分秒的 CAST AS DATE 按天截斷
        Pattern oscarUnsupported = Pattern.compile(
                "\\b(DATE_FORMAT|DAY|DAYOFMONTH|FIND_IN_SET|TIMESTAMPDIFF|TIMESTAMPADD|TRUNCATE)\\(|AS DATE\\)|TIMESTAMP\\(9\\)"
                        + "|CAST\\(\\{1} AS FLOAT8\\)");
        DynamicDataSourceContextHolder.push("oscar");
        try {
            List<String> fragments = List.of(SqlDialectUtils.formatDate("t.create_time"),
                    SqlDialectUtils.formatYearMonth("t.create_time"), SqlDialectUtils.formatYearDashMonth("t.create_time"),
                    SqlDialectUtils.date("t.create_time"), SqlDialectUtils.castDateText("t.create_time"),
                    SqlDialectUtils.castDate("t.create_time"), SqlDialectUtils.dayStart("t.create_time"),
                    SqlDialectUtils.month("t.create_time"), SqlDialectUtils.year("t.create_time"),
                    SqlDialectUtils.dayOfMonth("t.create_time"), SqlDialectUtils.hour("t.create_time"),
                    SqlDialectUtils.customerDealCycle("customer.create_time", "contract.order_date"),
                    SqlDialectUtils.findInSetColumn("cc.id", "cfur.contact_ids"),
                    SqlDialectUtils.stripHtmlTags("extension.html"),
                    SqlDialectUtils.dateDecayScore("t.publish_time"), SqlDialectUtils.setMillisVersion("live_update_time"));
            for (String fragment : fragments) {
                assertFalse(oscarUnsupported.matcher(fragment).find(), fragment);
            }
            // DELETE 不支援 LIMIT：LIMIT 只出現在子查詢中；SELECT 的 LIMIT 保持原有
            assertEquals(SqlDialectUtils.deleteBatchByLessThan(Dialect.POSTGRESQL, "infra_job_log", "create_time", "createTime", "limit"),
                    SqlDialectUtils.deleteBatchByLessThan("infra_job_log", "create_time", "createTime", "limit"));
            assertEquals("LIMIT #{limit}", SqlDialectUtils.limitParam("limit", true));
            assertEquals(SqlDialectUtils.dateDecayScore(DbType.OSCAR, "t.publish_time"), SqlDialectUtils.dateDecayScore("t.publish_time"));
            assertEquals(SqlDialectUtils.setMillisVersion(DbType.OSCAR, "live_update_time"),
                    SqlDialectUtils.setMillisVersion("live_update_time"));
        } finally {
            DynamicDataSourceContextHolder.poll();
        }
        // JSON 欄位值：僅達夢單獨處理，神通仍為原有片段
        DynamicDataSourceContextHolder.push("dm");
        try {
            assertEquals(SqlDialectUtils.jsonText(Dialect.DM, "t.model_values", "amount"),
                    SqlDialectUtils.jsonText("t.model_values", "amount"));
        } finally {
            DynamicDataSourceContextHolder.poll();
        }
        DynamicDataSourceContextHolder.push("oscar");
        try {
            assertEquals(SqlDialectUtils.jsonText(Dialect.ORIGINAL, "t.model_values", "amount"),
                    SqlDialectUtils.jsonText("t.model_values", "amount"));
        } finally {
            DynamicDataSourceContextHolder.poll();
        }
        // SQL Server 2012 以下：普通片段不再輸出無法執行的 MySQL 片段，JSON 片段保持原有片段
        DynamicDataSourceContextHolder.push("sqlserver2008");
        try {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> SqlDialectUtils.formatDate("t.create_time"));
            assertTrue(causeMessages(ex).contains("SQL Server 2012"), causeMessages(ex));
            assertThrows(IllegalStateException.class, () -> SqlDialectUtils.findInSetColumn("cc.id", "cfur.contact_ids"));
            assertEquals(SqlDialectUtils.jsonArrayContains(Dialect.ORIGINAL, "t.label_ids", true),
                    SqlDialectUtils.jsonArrayContains("t.label_ids", true));
            assertEquals(SqlDialectUtils.jsonText(Dialect.ORIGINAL, "t.model_values", "amount"),
                    SqlDialectUtils.jsonText("t.model_values", "amount"));
        } finally {
            DynamicDataSourceContextHolder.poll();
        }
    }

    @Test
    public void testBoundSql_deleteBatch() {
        FakeDataSource postgresql = new FakeDataSource("PostgreSQL", "jdbc:postgresql://127.0.0.1:5432/a", 17);
        FakeDataSource sqlServer = new FakeDataSource("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 16);
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);
        FakeDataSource oracle = new FakeDataSource("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe", 21);
        mockDynamicRoutingDataSource(Map.of("master", postgresql, "sqlserver", sqlServer, "mysql", mysql, "oracle", oracle));
        // 與 @Delete 註解相同
        SqlSource sqlSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                P + "deleteBatchByLessThan('infra_job_log', 'create_time', 'createTime', 'limit')}", Map.class);
        Map<String, Object> params = new HashMap<>();
        params.put("createTime", LocalDateTime.of(2026, 1, 1, 0, 0));
        params.put("limit", 100);

        // 主庫：PostgreSQL
        BoundSql boundSql = sqlSource.getBoundSql(params);
        assertEquals("DELETE FROM infra_job_log WHERE id IN (SELECT id FROM infra_job_log WHERE create_time < ? LIMIT ?)",
                normalize(boundSql.getSql()));
        assertParameters(boundSql, "createTime", "limit");

        DynamicDataSourceContextHolder.push("sqlserver");
        boundSql = sqlSource.getBoundSql(params);
        assertEquals("DELETE FROM infra_job_log WHERE id IN (SELECT TOP (?) id FROM infra_job_log WHERE create_time < ?)",
                normalize(boundSql.getSql()));
        assertParameters(boundSql, "limit", "createTime");

        DynamicDataSourceContextHolder.push("oracle");
        boundSql = sqlSource.getBoundSql(params);
        assertEquals("DELETE FROM infra_job_log WHERE create_time < ? AND ROWNUM <= ?", normalize(boundSql.getSql()));
        assertParameters(boundSql, "createTime", "limit");

        DynamicDataSourceContextHolder.push("mysql");
        boundSql = sqlSource.getBoundSql(params);
        assertEquals("DELETE FROM infra_job_log WHERE create_time < ? LIMIT ?", normalize(boundSql.getSql()));
        assertParameters(boundSql, "createTime", "limit");
    }

    @Test
    public void testBoundSql_limit() {
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);
        FakeDataSource oracle = new FakeDataSource("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe", 21);
        FakeDataSource sqlServer = new FakeDataSource("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 16);
        mockDynamicRoutingDataSource(Map.of("master", mysql, "oracle", oracle, "sqlserver", sqlServer));
        // 與 @Select 註解相同：已有排序時使用引數繫結的行數，無排序時使用固定行數
        SqlSource orderedSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "SELECT user_id, COUNT(*) AS messageCount FROM im_private_message WHERE send_time >= #{beginTime}"
                        + " GROUP BY user_id ORDER BY messageCount DESC " + P + "limitParam('limit', true)}", Map.class);
        SqlSource unorderedSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "SELECT * FROM hrm_salary_option WHERE code = #{code} " + P + "limitRows(1, false)}", Map.class);
        Map<String, Object> params = new HashMap<>();
        params.put("beginTime", LocalDateTime.of(2026, 1, 1, 0, 0));
        params.put("limit", 10);
        params.put("code", 1);
        String ordered = "SELECT user_id, COUNT(*) AS messageCount FROM im_private_message WHERE send_time >= ?"
                + " GROUP BY user_id ORDER BY messageCount DESC ";

        // 主庫：MySQL，保持原有 LIMIT
        BoundSql boundSql = orderedSource.getBoundSql(params);
        assertEquals(ordered + "LIMIT ?", normalize(boundSql.getSql()));
        assertParameters(boundSql, "beginTime", "limit");
        assertEquals("SELECT * FROM hrm_salary_option WHERE code = ? LIMIT 1",
                normalize(unorderedSource.getBoundSql(params).getSql()));

        DynamicDataSourceContextHolder.push("oracle");
        boundSql = orderedSource.getBoundSql(params);
        assertEquals(ordered + "FETCH FIRST ? ROWS ONLY", normalize(boundSql.getSql()));
        assertParameters(boundSql, "beginTime", "limit");
        assertEquals("SELECT * FROM hrm_salary_option WHERE code = ? FETCH FIRST 1 ROWS ONLY",
                normalize(unorderedSource.getBoundSql(params).getSql()));

        DynamicDataSourceContextHolder.push("sqlserver");
        boundSql = orderedSource.getBoundSql(params);
        assertEquals(ordered + "OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY", normalize(boundSql.getSql()));
        assertParameters(boundSql, "beginTime", "limit");
        boundSql = unorderedSource.getBoundSql(params);
        assertEquals("SELECT * FROM hrm_salary_option WHERE code = ? ORDER BY (SELECT NULL) OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY",
                normalize(boundSql.getSql()));
        assertParameters(boundSql, "code");
    }

    @Test
    public void testBoundSql_unsupportedProduct() {
        FakeDataSource sqlite = new FakeDataSource("SQLite", "jdbc:sqlite:/tmp/test.db", 3);
        mockDynamicRoutingDataSource(Map.of("master", sqlite));
        SqlSource sqlSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "SELECT " + P + "month('order_date')} AS month FROM crm_contract"
                        + " WHERE " + P + "year('order_date')} = #{year}", Map.class);

        // OGNL 會包裝異常，因此按異常鏈的資訊斷言
        Exception ex = assertThrows(Exception.class, () -> sqlSource.getBoundSql(Map.of("year", 2026)));
        assertTrue(causeMessages(ex).contains("不支援的資料庫產品：SQLite"), causeMessages(ex));
    }

    // ========== JSON 欄位值 ==========

    @Test
    public void testJsonValue_original() {
        String x = "JSON_EXTRACT(t.model_values, '$.amount')";
        String u = "JSON_UNQUOTE(" + x + ")";
        String number = "CASE WHEN " + u + " REGEXP '" + SqlDialectUtils.JSON_NUMBER_PATTERN + "' AND CHAR_LENGTH(" + u
                + ") <= 64 THEN CAST(" + u + " AS DECIMAL(30, 10)) END";
        for (Dialect dialect : List.of(Dialect.ORIGINAL, Dialect.H2)) {
            assertEquals("CASE WHEN JSON_TYPE(" + x + ") NOT IN ('NULL', 'ARRAY', 'OBJECT') THEN " + u + " END",
                    SqlDialectUtils.jsonText(dialect, "t.model_values", "amount"));
            assertEquals(number, SqlDialectUtils.jsonNumber(dialect, "t.model_values", "amount"));
            assertEquals("CASE WHEN " + u + " REGEXP '" + SqlDialectUtils.JSON_DATE_TIME_PATTERN + "' THEN CAST(" + u
                    + " AS DATETIME(6)) END", SqlDialectUtils.jsonDateTime(dialect, "t.model_values", "amount"));
            // 數字排序：先按空值分組，再按數值排序，與其它方言一致；非法值（JSON null 等）為 NULL，不被 CAST 轉為 0，與空值組一致；
            // 排序表示式中正則的 ? 量詞為 {0,1}，見 testJsonValue_orderByCountSql
            assertEquals(List.of(orderBy("CASE WHEN " + number + " IS NULL THEN 0 ELSE 1 END"), orderBy(number)),
                    SqlDialectUtils.jsonOrderBy(dialect, "t.model_values", "amount", BigDecimal.class));
            assertEquals(x + " = CAST({0} AS JSON)", SqlDialectUtils.jsonBooleanEquals(dialect, "t.model_values", "amount"));
            // IN：儲存值為陣列時不匹配（原有 JSON_CONTAINS 的子集規則會使 ["a"] 命中 IN ('a')）
            // 引數 {0} 為完整的 JSON 陣列，按 JSON 型別比較，各值型別的片段相同；直接使用繫結的 JSON 文字，
            // 不 CAST(... AS JSON)（MariaDB 不支援），與達夢相同
            String notArray = "JSON_TYPE(" + x + ") <> 'ARRAY'";
            for (Class<?> valueType : List.of(String.class, BigDecimal.class, Boolean.class)) {
                String in = SqlDialectUtils.jsonIn(dialect, "t.model_values", "amount", valueType);
                assertEquals("(" + notArray + " AND JSON_CONTAINS({0}, " + x + "))", in, valueType.getName());
                assertFalse(in.contains("AS JSON"), in);
                // 陣列任一匹配：JSON_OVERLAPS 只比較直接元素，JSON_CONTAINS 會遞迴匹配巢狀陣列（[["java"]] 被 "java" 命中）
                assertEquals("JSON_OVERLAPS(" + x + ", {0})",
                        SqlDialectUtils.jsonArrayOverlaps(dialect, "t.model_values", "amount", valueType), valueType.getName());
            }
            // 問卷：題目編號以數字開頭，路徑需加引號；同樣只比較直接元素，編號按數字與字串兩種形式
            String answer = "JSON_EXTRACT(answer_json, '$.\"11\"')";
            assertEquals("JSON_OVERLAPS(" + answer + ", JSON_ARRAY(CAST({0} AS SIGNED), CAST(CAST({0} AS SIGNED) AS CHAR)))",
                    SqlDialectUtils.jsonLongContains(dialect, "answer_json", "11"));
            for (String fragment : List.of(SqlDialectUtils.jsonArrayOverlaps(dialect, "t.model_values", "amount", String.class),
                    SqlDialectUtils.jsonLongContains(dialect, "answer_json", "11"))) {
                assertFalse(fragment.contains("JSON_CONTAINS"), fragment);
            }
            assertEquals("(JSON_TYPE(" + answer + ") = 'STRING' AND JSON_UNQUOTE(" + answer + ") REGEXP '[^[:space:]]')",
                    SqlDialectUtils.jsonTextNotBlank(dialect, "answer_json", "11"));
        }
    }

    /**
     * 達夢：沒有中綴 REGEXP，JSON_UNQUOTE 的結果不能轉為 DECIMAL，Long 引數不能 CAST(... AS JSON)；
     * 文字、布林、IN 與原有片段相同
     */
    @Test
    public void testJsonValue_dm() {
        String x = "JSON_EXTRACT(t.model_values, '$.amount')";
        String u = "JSON_UNQUOTE(" + x + ")";
        String v = "JSON_VALUE(t.model_values, '$.amount')";
        String text = "CASE WHEN JSON_TYPE(" + x + ") NOT IN ('NULL', 'ARRAY', 'OBJECT') THEN " + u + " END";
        assertEquals(text, SqlDialectUtils.jsonText(Dialect.DM, "t.model_values", "amount"));
        // 格式驗證在 CAST 的輸入中：非法值先成為 NULL，達夢提前轉換也不會報錯
        // 先轉為 DECIMAL(38, 10)，按 1E+20 的範圍驗證後再轉為 DECIMAL(30, 10)：99999999999999999999.99999999995 舍入進位後超出範圍，
        // 為 NULL 而不是溢位報錯；兩次驗證都在 CAST 的輸入中
        String decimal = "CAST(CASE WHEN REGEXP_LIKE(" + v + ", '" + SqlDialectUtils.DM_NUMBER_PATTERN + "') AND LENGTH(" + v
                + ") <= 64 THEN " + v + " END AS DECIMAL(38, 10))";
        String number = "CAST(CASE WHEN " + decimal + " > -100000000000000000000 AND " + decimal
                + " < 100000000000000000000 THEN " + decimal + " END AS DECIMAL(30, 10))";
        assertEquals(number, SqlDialectUtils.jsonNumber(Dialect.DM, "t.model_values", "amount"));
        String dateTime = "CAST(CASE WHEN REGEXP_LIKE(" + v + ", '" + SqlDialectUtils.JSON_DATE_TIME_PATTERN + "')"
                + " THEN SUBSTR(REPLACE(" + v + ", 'T', ' '), 1, 26) END AS DATETIME(6))";
        assertEquals(dateTime, SqlDialectUtils.jsonDateTime(Dialect.DM, "t.model_values", "amount"));
        // 數字排序不復用原有的 CAST(JSON_UNQUOTE(...) AS DECIMAL)
        assertEquals(List.of(orderBy("CASE WHEN " + number + " IS NULL THEN 0 ELSE 1 END"), orderBy(number)),
                SqlDialectUtils.jsonOrderBy(Dialect.DM, "t.model_values", "amount", BigDecimal.class));
        assertEquals(List.of(orderBy("CASE WHEN " + dateTime + " IS NULL THEN 0 ELSE 1 END"), orderBy(dateTime)),
                SqlDialectUtils.jsonOrderBy(Dialect.DM, "t.model_values", "amount", LocalDateTime.class));
        assertEquals(List.of("CASE WHEN " + text + " IS NULL THEN 0 ELSE 1 END", text),
                SqlDialectUtils.jsonOrderBy(Dialect.DM, "t.model_values", "amount", String.class));
        assertEquals(x + " = CAST({0} AS JSON)", SqlDialectUtils.jsonBooleanEquals(Dialect.DM, "t.model_values", "amount"));
        // IN 與陣列任一匹配：直接使用繫結的 JSON 陣列文字，不 CAST(... AS JSON)，按 JSON 型別比較
        for (Class<?> valueType : List.of(String.class, BigDecimal.class, Boolean.class)) {
            assertEquals("(JSON_TYPE(" + x + ") <> 'ARRAY' AND JSON_CONTAINS({0}, " + x + "))",
                    SqlDialectUtils.jsonIn(Dialect.DM, "t.model_values", "amount", valueType), valueType.getName());
            assertEquals("JSON_OVERLAPS(" + x + ", {0})",
                    SqlDialectUtils.jsonArrayOverlaps(Dialect.DM, "t.model_values", "amount", valueType), valueType.getName());
        }
        // 問卷：編號按數字與字串兩種形式匹配
        String answer = "JSON_EXTRACT(answer_json, '$.\"11\"')";
        assertEquals("JSON_OVERLAPS(" + answer + ", JSON_ARRAY(CAST({0} AS BIGINT), CAST(CAST({0} AS BIGINT) AS VARCHAR(20))))",
                SqlDialectUtils.jsonLongContains(Dialect.DM, "answer_json", "11"));
        // 問答：JSON_UNQUOTE 的 CLOB 不截斷長文字（JSON_VALUE 會截斷）；空白字元列舉 Unicode White_Space 的 25 個字元，
        // 達夢的 [:space:] 實庫漏 19 個字元
        assertEquals("(JSON_TYPE(" + answer + ") = 'STRING' AND REGEXP_LIKE(JSON_UNQUOTE(" + answer + "), '[^"
                        + whiteSpaces() + "]'))",
                SqlDialectUtils.jsonTextNotBlank(Dialect.DM, "answer_json", "11"));
    }

    @Test
    public void testJsonValue_postgreSQL() {
        String n = "jsonb_extract_path(CAST(t.model_values AS jsonb), 'amount')";
        String t = "jsonb_extract_path_text(CAST(t.model_values AS jsonb), 'amount')";
        String text = "CASE WHEN jsonb_typeof(" + n + ") IN ('string', 'number', 'boolean') THEN " + t + " END";
        assertEquals(text, SqlDialectUtils.jsonText(Dialect.POSTGRESQL, "t.model_values", "amount"));
        String number = "CASE WHEN " + t + " ~ '" + SqlDialectUtils.JSON_NUMBER_PATTERN + "' AND LENGTH(" + t
                + ") <= 64 THEN CAST(" + t + " AS NUMERIC) END";
        assertEquals(number, SqlDialectUtils.jsonNumber(Dialect.POSTGRESQL, "t.model_values", "amount"));
        assertEquals("CASE WHEN " + t + " ~ '" + SqlDialectUtils.JSON_DATE_TIME_PATTERN + "' THEN CAST(" + t
                + " AS TIMESTAMP) END", SqlDialectUtils.jsonDateTime(Dialect.POSTGRESQL, "t.model_values", "amount"));
        // PostgreSQL 預設 NULL 排在最後，空值分組使其與 MySQL 一致；排序表示式中正則的 ? 量詞為 {0,1}
        assertEquals(List.of(orderBy("CASE WHEN " + number + " IS NULL THEN 0 ELSE 1 END"), orderBy(number)),
                SqlDialectUtils.jsonOrderBy(Dialect.POSTGRESQL, "t.model_values", "amount", BigDecimal.class));
        assertEquals(List.of("CASE WHEN " + text + " IS NULL THEN 0 ELSE 1 END", text),
                SqlDialectUtils.jsonOrderBy(Dialect.POSTGRESQL, "t.model_values", "amount", String.class));
        assertEquals(n + " = CAST({0} AS jsonb)", SqlDialectUtils.jsonBooleanEquals(Dialect.POSTGRESQL, "t.model_values", "amount"));
        // IN 與陣列任一匹配：jsonb_array_elements 展開 {0} 繫結的 JSON 陣列，按 jsonb 相等比較（型別不同不相等）；
        // 陣列任一匹配時儲存值為陣列則展開一層，否則包裝為單元素陣列
        String param = "jsonb_array_elements(CAST({0} AS jsonb)) yd_jc";
        for (Class<?> valueType : List.of(String.class, BigDecimal.class, Boolean.class)) {
            assertEquals("EXISTS (SELECT 1 FROM " + param + " WHERE yd_jc.\"value\" = " + n + ")",
                    SqlDialectUtils.jsonIn(Dialect.POSTGRESQL, "t.model_values", "amount", valueType), valueType.getName());
            assertEquals("EXISTS (SELECT 1 FROM jsonb_array_elements(CASE WHEN jsonb_typeof(" + n + ") = 'array' THEN " + n
                            + " ELSE jsonb_build_array(" + n + ") END) yd_je, " + param + " WHERE yd_je.\"value\" = yd_jc.\"value\")",
                    SqlDialectUtils.jsonArrayOverlaps(Dialect.POSTGRESQL, "t.model_values", "amount", valueType), valueType.getName());
        }
        String answer = "jsonb_extract_path(CAST(answer_json AS jsonb), '11')";
        assertEquals("(" + answer + " @> to_jsonb(CAST({0} AS BIGINT)) OR " + answer
                        + " @> to_jsonb(CAST(CAST({0} AS BIGINT) AS VARCHAR)))",
                SqlDialectUtils.jsonLongContains(Dialect.POSTGRESQL, "answer_json", "11"));
        // 問答：列舉 Unicode White_Space 的 25 個字元，[:space:] 取決於 locale，實庫漏 U+0085、U+00A0、U+2007、U+202F
        assertEquals("(jsonb_typeof(" + answer + ") = 'string' AND jsonb_extract_path_text(CAST(answer_json AS jsonb), '11')"
                + " ~ '[^" + whiteSpaces() + "]')", SqlDialectUtils.jsonTextNotBlank(Dialect.POSTGRESQL, "answer_json", "11"));
    }

    @Test
    public void testJsonValue_oracle() throws Exception {
        String v = "JSON_VALUE(t.model_values, '$.\"amount\"')";
        String type = "JSON_VALUE(t.model_values, '$.\"amount\".type()')";
        // 文字：RETURNING CLOB，超過 4000 位元組的文字不截斷；排序不能使用 CLOB，分組與值均為 VARCHAR2(32767)，二者一致
        String clob = "JSON_VALUE(t.model_values, '$.\"amount\"' RETURNING CLOB)";
        assertEquals(clob, SqlDialectUtils.jsonText(Dialect.ORACLE, "t.model_values", "amount"));
        String sortText = "JSON_VALUE(t.model_values, '$.\"amount\"' RETURNING VARCHAR2(32767))";
        assertEquals(List.of("CASE WHEN " + sortText + " IS NULL THEN 0 ELSE 1 END", sortText),
                SqlDialectUtils.jsonOrderBy(Dialect.ORACLE, "t.model_values", "amount", String.class));
        String number = "CASE WHEN REGEXP_LIKE(" + v + ", '" + SqlDialectUtils.JSON_NUMBER_PATTERN + "') AND LENGTH(" + v
                + ") <= 64 THEN TO_NUMBER(REPLACE(" + v + ", '.', SUBSTR(TO_CHAR(0.5, 'FM0D0'), 2, 1))) END";
        assertEquals(number, SqlDialectUtils.jsonNumber(Dialect.ORACLE, "t.model_values", "amount"));
        String dateTime = "REPLACE(" + v + ", 'T', ' ')";
        assertEquals("CASE WHEN REGEXP_LIKE(" + v + ", '" + SqlDialectUtils.JSON_DATE_TIME_PATTERN + "') THEN CASE LENGTH(" + v + ")"
                        + " WHEN 10 THEN TO_TIMESTAMP(" + v + ", 'YYYY-MM-DD')"
                        + " WHEN 16 THEN TO_TIMESTAMP(" + dateTime + ", 'YYYY-MM-DD HH24:MI')"
                        + " WHEN 19 THEN TO_TIMESTAMP(" + dateTime + ", 'YYYY-MM-DD HH24:MI:SS')"
                        + " ELSE TO_TIMESTAMP(" + dateTime + ", 'YYYY-MM-DD HH24:MI:SS.FF') END END",
                SqlDialectUtils.jsonDateTime(Dialect.ORACLE, "t.model_values", "amount"));
        // 按 JSON 型別比較：字串 "true"、"12" 不與布林 true、數字 12 匹配
        assertEquals("(" + type + " = 'boolean' AND " + v + " = {0})",
                SqlDialectUtils.jsonBooleanEquals(Dialect.ORACLE, "t.model_values", "amount"));
        // IN 與陣列任一匹配：JSON_TABLE 展開 {0} 繫結的 JSON 陣列引數，引數按 CLOB 繫結（超過 32767 字元不報 ORA-01460），只繫結一次；
        // 數字按原文（FORMAT JSON WITH WRAPPER）的規範鍵比較，不經過 NUMBER 的有效數字轉換（42 位的相鄰整數不相等）；
        // 規範鍵為私有實現，這裡只驗證結構，語義由實庫迴歸驗證
        String param = "JSON_TABLE({0,jdbcType=CLOB,typeHandler=" + OracleClobTypeHandler.class.getName() + "}, '$[*]'";
        String stored = "JSON_TABLE(t.model_values, '$.\"amount\"[*]'";
        String raw = "FORMAT JSON WITH WRAPPER PATH '$'";
        Pattern numberColumn = Pattern.compile("yd_j[a-z]\\.n\\b");
        Map<Class<?>, String> oracleTypes = Map.of(String.class, "string", BigDecimal.class, "number", Boolean.class, "boolean");
        for (Map.Entry<Class<?>, String> oracleType : oracleTypes.entrySet()) {
            String typeName = oracleType.getValue();
            String in = SqlDialectUtils.jsonIn(Dialect.ORACLE, "t.model_values", "amount", oracleType.getKey());
            String overlaps = SqlDialectUtils.jsonArrayOverlaps(Dialect.ORACLE, "t.model_values", "amount", oracleType.getKey());
            // 按 JSON 型別比較：IN 的儲存值只匹配標量，不展開陣列；陣列任一匹配展開一層，標量作為單個元素
            assertTrue(in.contains(type + " = '" + typeName + "'") && in.contains("yd_jc.t = '" + typeName + "'"), in);
            assertFalse(in.contains(stored), in);
            assertTrue(overlaps.startsWith("EXISTS (SELECT 1 FROM " + stored), overlaps);
            assertTrue(overlaps.contains("yd_jt.t = '" + typeName + "' AND yd_jc.t = '" + typeName + "'"), overlaps);
            for (String fragment : List.of(in, overlaps)) {
                assertEquals(1, fragment.split(Pattern.quote(param), -1).length - 1, fragment);
                assertEquals(List.of("{0}"), distinctPlaceholders(fragment.replaceAll("\\{0,[^}]+}", "{0}")), fragment);
                assertTrue(fragment.contains(raw), fragment);
                assertFalse(numberColumn.matcher(fragment).find(), fragment);
                assertNotNull(CCJSqlParserUtil.parse("SELECT id FROM cms_article t WHERE "
                        + fragment.replaceAll("\\{0(,[^}]+)?}", "?")), fragment);
            }
            if (oracleType.getKey() == BigDecimal.class) {
                // 數字：引數元素與儲存值均取原文的規範鍵；IN 的儲存值為 JSON_QUERY 包裝後的原文，不復用 jsonNumber
                assertTrue(in.contains("yd_jc.r") && in.contains("JSON_QUERY(t.model_values, '$.\"amount\"'")
                        && in.contains("WITH WRAPPER)"), in);
                assertFalse(in.contains(number), in);
                assertTrue(overlaps.contains("yd_jt.r") && overlaps.contains("yd_jc.r"), overlaps);
            } else {
                // 字串、布林：仍按文字比較
                assertTrue(in.contains("yd_jc.v = " + v), in);
                assertTrue(overlaps.contains("yd_jt.v = yd_jc.v"), overlaps);
                assertFalse(in.contains("yd_jc.r") || overlaps.contains("yd_jt.r"), in + " " + overlaps);
            }
        }
        // 問卷：儲存值按 JSON_TABLE 展開一層；編號只繫結一次，轉為十進位制文字的候選 yd_ji，引數為 NULL 時不匹配；
        // 數字按原文的規範鍵比較（不經過 NUMBER），字串與十進位制文字精確比較
        String oracleLongContains = SqlDialectUtils.jsonLongContains(Dialect.ORACLE, "answer_json", "11");
        assertTrue(oracleLongContains.startsWith("EXISTS (SELECT 1 FROM JSON_TABLE(answer_json, '$.\"11\"[*]'"), oracleLongContains);
        assertTrue(oracleLongContains.contains(raw), oracleLongContains);
        assertEquals(1, oracleLongContains.split("\\{0}", -1).length - 1, oracleLongContains);
        assertTrue(oracleLongContains.contains("CAST({0} AS NUMBER(19, 0))") && oracleLongContains.contains(") yd_ji"),
                oracleLongContains);
        assertTrue(oracleLongContains.contains("yd_ji.v IS NOT NULL"), oracleLongContains);
        assertTrue(oracleLongContains.contains("yd_jt.t = 'number'") && oracleLongContains.contains("yd_jt.r"), oracleLongContains);
        assertTrue(oracleLongContains.contains("yd_jt.t = 'string' AND yd_jt.v = yd_ji.v"), oracleLongContains);
        assertFalse(numberColumn.matcher(oracleLongContains).find(), oracleLongContains);
        // 真實 Wrapper：只繫結一個 Long 引數，生成的 SQL 可解析
        QueryWrapper<Object> oracleLongWrapper = new QueryWrapper<>();
        oracleLongWrapper.apply(oracleLongContains, 11L);
        BoundSql oracleLongSql = new XMLLanguageDriver().createSqlSource(new Configuration(),
                        "<script>SELECT id FROM cms_survey_record ${ew.customSqlSegment}</script>", Map.class)
                .getBoundSql(Map.of("ew", oracleLongWrapper));
        assertEquals(List.of(11L), getParameterValues(oracleLongSql, oracleLongWrapper));
        assertNotNull(CCJSqlParserUtil.parse(normalize(oracleLongSql.getSql())), oracleLongSql.getSql());
        // 問答：type() 限定為字串，數字 123、陣列 ["回答"] 不命中；空白字元為 25 個字元的 JSON 轉義，SQL 文字只含 ASCII
        String oracleNotBlank = SqlDialectUtils.jsonTextNotBlank(Dialect.ORACLE, "answer_json", "11");
        assertEquals("(JSON_VALUE(answer_json, '$.\"11\".type()') = 'string'"
                        + " AND JSON_EXISTS(answer_json, '$.\"11\"?(@ like_regex \"[^" + oracleWhiteSpaces() + "]\")'))",
                oracleNotBlank);
        assertTrue(oracleNotBlank.chars().allMatch(c -> c >= 0x20 && c < 0x7F), oracleNotBlank);
        assertFalse(oracleNotBlank.contains("[:space:]"), oracleNotBlank);
    }

    @Test
    public void testJsonValue_sqlServer() throws Exception {
        String member = " FROM OPENJSON(CAST(t.model_values AS nvarchar(max))) yd_jo WHERE yd_jo.\"key\" = N'amount'";
        String sv = "JSON_VALUE(CAST(t.model_values AS nvarchar(max)), '$.\"amount\"')";
        assertEquals("(SELECT yd_jo.\"value\"" + member + " AND yd_jo.\"type\" IN (1, 2, 3))",
                SqlDialectUtils.jsonText(Dialect.SQLSERVER, "t.model_values", "amount"));
        // 數字：科學計數法按文字精確展開後 TRY_CAST，不經過 FLOAT
        String number = SqlDialectUtils.jsonNumber(Dialect.SQLSERVER, "t.model_values", "amount");
        // 字首包含 -.5 這類負的純小數（共享正則合法）
        assertEquals("CASE WHEN LEN(" + sv + ") <= 64 AND (" + sv + " LIKE N'[0-9]%' OR " + sv + " LIKE N'-[0-9]%' OR "
                        + sv + " LIKE N'.[0-9]%' OR " + sv + " LIKE N'-.[0-9]%') AND SUBSTRING(" + sv
                        + ", 2, 64) NOT LIKE N'%[^0-9.Ee+-]%' THEN " + sqlServerDecimal(sv) + " END", number);
        assertFalse(number.contains("FLOAT"), number);
        String date = "[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]";
        String second = date + "[ T][0-9][0-9]:[0-9][0-9]:[0-9][0-9]";
        assertEquals("CASE WHEN " + sv + " LIKE N'" + date + "' OR " + sv + " LIKE N'" + date + "[ T][0-9][0-9]:[0-9][0-9]'"
                        + " OR " + sv + " LIKE N'" + second + "' OR (" + sv + " LIKE N'" + second + ".[0-9]%' AND LEN(" + sv
                        + ") <= 29 AND SUBSTRING(" + sv + ", 21, 9) NOT LIKE N'%[^0-9]%')"
                        + " THEN TRY_CAST(LEFT(REPLACE(" + sv + ", N'T', N' '), 27) AS datetime2(7)) END",
                SqlDialectUtils.jsonDateTime(Dialect.SQLSERVER, "t.model_values", "amount"));
        assertEquals("EXISTS (SELECT 1" + member + " AND yd_jo.\"type\" = 3 AND yd_jo.\"value\" = {0})",
                SqlDialectUtils.jsonBooleanEquals(Dialect.SQLSERVER, "t.model_values", "amount"));
        // IN 與陣列任一匹配：{0} 為完整的 JSON 陣列，只在外層 OPENJSON 一次，按 type 與值比較
        // 陣列任一匹配：只有陣列才再次 OPENJSON，標量替換為空陣列，避免最佳化器提前展開標量時報 JSON 格式錯誤
        String elements = "OPENJSON(CASE WHEN yd_jo.\"type\" = 4 THEN yd_jo.\"value\" ELSE N'[]' END) yd_je";
        String param = "OPENJSON(CAST({0} AS nvarchar(max))) yd_jc";
        Map<Class<?>, Integer> jsonTypes = Map.of(String.class, 1, BigDecimal.class, 2, Boolean.class, 3);
        for (Map.Entry<Class<?>, Integer> jsonType : jsonTypes.entrySet()) {
            String in = SqlDialectUtils.jsonIn(Dialect.SQLSERVER, "t.model_values", "amount", jsonType.getKey());
            String overlaps = SqlDialectUtils.jsonArrayOverlaps(Dialect.SQLSERVER, "t.model_values", "amount", jsonType.getKey());
            assertFalse(in.contains(elements), in);
            assertTrue(overlaps.contains(elements), overlaps);
            for (String fragment : List.of(in, overlaps)) {
                assertTrue(fragment.startsWith("EXISTS (SELECT 1" + member + " AND "), fragment);
                assertTrue(fragment.contains(param) && fragment.indexOf(param) == fragment.lastIndexOf(param), fragment);
                assertEquals(List.of("{0}"), distinctPlaceholders(fragment), fragment);
                assertTrue(fragment.contains("yd_jo.\"type\" = " + jsonType.getValue() + " AND yd_jc.\"type\" = "
                        + jsonType.getValue()), fragment);
                // 數字按規範鍵比較，不經過固定精度的 DECIMAL 與 FLOAT
                assertFalse(fragment.contains("DECIMAL") || fragment.contains("FLOAT"), fragment);
                assertNotNull(CCJSqlParserUtil.parse("SELECT id FROM cms_article t WHERE " + bindIndexParams(fragment)), fragment);
            }
        }
        // 字串按原文精確相等：兩側先追加 N'.' 再按 BIN2 比較，區分大小寫，尾部空格參與比較
        String exact = "(yd_jo.\"value\" + N'.') COLLATE Latin1_General_100_BIN2 = (yd_jc.\"value\" + N'.') COLLATE Latin1_General_100_BIN2";
        assertTrue(SqlDialectUtils.jsonIn(Dialect.SQLSERVER, "t.model_values", "amount", String.class).contains(exact));
        String stringOverlaps = SqlDialectUtils.jsonArrayOverlaps(Dialect.SQLSERVER, "t.model_values", "amount", String.class);
        assertTrue(stringOverlaps.contains(exact), stringOverlaps);
        assertTrue(stringOverlaps.contains(exact.replace("yd_jo.", "yd_je.")), stringOverlaps);
        String answer = " FROM OPENJSON(CAST(answer_json AS nvarchar(max))) yd_jo WHERE yd_jo.\"key\" = N'11'";
        // 問卷：數字編號按規範鍵比較，11.0、1.1e1 與 11 相等，11.00000000001 不相等；字串編號按原文精確相等，
        // "11.0"、"123 "、全形數字不當作編號；語義由實庫迴歸驗證，這裡只驗證結構，不復制完整 SQL
        String longContains = SqlDialectUtils.jsonLongContains(Dialect.SQLSERVER, "answer_json", "11");
        assertTrue(longContains.startsWith("EXISTS ("), longContains);
        assertTrue(longContains.contains("FROM OPENJSON(CAST(answer_json AS nvarchar(max))) yd_jo"), longContains);
        assertTrue(longContains.contains("yd_jo.\"key\" = N'11'"), longContains);
        // {0} 只出現一次：在外層候選行按 BIGINT 轉為十進位制文字，標量與陣列元素共用
        assertEquals(1, longContains.split("\\{0}", -1).length - 1, longContains);
        assertTrue(longContains.contains("CAST({0} AS BIGINT)"), longContains);
        // 只展開一層陣列：外層成員與陣列元素各一次 OPENJSON
        assertTrue(longContains.contains(elements), longContains);
        assertEquals(2, longContains.split("OPENJSON\\(", -1).length - 1, longContains);
        // 字串（type 1）與數字（type 2）分開比較，標量與陣列元素均如此
        assertFalse(longContains.contains("IN (1, 2)"), longContains);
        for (String alias : List.of("yd_jo", "yd_je")) {
            for (int type : new int[]{1, 2}) {
                assertTrue(longContains.contains(alias + ".\"type\" = " + type), alias + " " + type + " " + longContains);
            }
        }
        assertTrue(longContains.contains("COLLATE Latin1_General_100_BIN2") && longContains.contains(" + N'.'"), longContains);
        // 數字按規範鍵（CROSS APPLY 逐級計算）比較，不經過固定精度的 DECIMAL 與 FLOAT
        Pattern numberKey = Pattern.compile("\\(SELECT CASE WHEN LEN\\(yd_nk5\\.r\\).*?yd_nk6\\)");
        assertTrue(numberKey.matcher(longContains).find(), longContains);
        assertTrue(longContains.contains("CROSS APPLY"), longContains);
        assertFalse(longContains.contains("DECIMAL") || longContains.contains("FLOAT"), longContains);
        // 候選顯式非 NULL 保護：去掉規範鍵自身的 IS NOT NULL 後仍存在
        assertTrue(numberKey.matcher(longContains).replaceAll("").contains("IS NOT NULL"), longContains);
        assertNotNull(CCJSqlParserUtil.parse("SELECT id FROM cms_survey_record WHERE " + bindIndexParams(longContains)),
                longContains);
        // 真實 Wrapper：只繫結一個 Long 引數，生成的 SQL 可解析
        QueryWrapper<Object> longWrapper = new QueryWrapper<>();
        longWrapper.apply(longContains, 11L);
        BoundSql longSql = new XMLLanguageDriver().createSqlSource(new Configuration(),
                        "<script>SELECT id FROM cms_survey_record ${ew.customSqlSegment}</script>", Map.class)
                .getBoundSql(Map.of("ew", longWrapper));
        assertEquals(List.of(11L), getParameterValues(longSql, longWrapper));
        assertNotNull(CCJSqlParserUtil.parse(normalize(longSql.getSql())), longSql.getSql());
        String notBlank = SqlDialectUtils.jsonTextNotBlank(Dialect.SQLSERVER, "answer_json", "11");
        String prefix = "EXISTS (SELECT 1" + answer + " AND yd_jo.\"type\" = 1"
                + " AND yd_jo.\"value\" COLLATE Latin1_General_100_BIN2 LIKE N'%[^";
        assertTrue(notBlank.startsWith(prefix), notBlank);
        assertTrue(notBlank.endsWith("]%')"), notBlank);
        // 字元類直接寫在字面量中，為 Unicode White_Space 的全部 25 個字元（含空格）；不拼接 CHAR(n)、NCHAR(n)，
        // JSqlParser 5.4 會將其解析為資料型別的隱式轉換
        int[] whiteSpaces = notBlank.substring(prefix.length(), notBlank.length() - "]%')".length()).codePoints().toArray();
        assertArrayEquals(new int[]{0x20, 0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x85, 0xA0, 0x1680,
                0x2000, 0x2001, 0x2002, 0x2003, 0x2004, 0x2005, 0x2006, 0x2007, 0x2008, 0x2009, 0x200A,
                0x2028, 0x2029, 0x202F, 0x205F, 0x3000}, whiteSpaces, notBlank);
        Pattern whiteSpace = Pattern.compile("\\p{IsWhite_Space}");
        List<Integer> expectedWhiteSpaces = new ArrayList<>();
        for (int codePoint = 0; codePoint <= 0xFFFF; codePoint++) {
            if (whiteSpace.matcher(String.valueOf((char) codePoint)).matches()) {
                expectedWhiteSpaces.add(codePoint);
            }
        }
        assertEquals(expectedWhiteSpaces, Arrays.stream(whiteSpaces).sorted().boxed().toList());
        assertFalse(notBlank.contains("CHAR("), notBlank);
        // 原樣（不壓縮空白）可被 JSqlParser 解析
        assertNotNull(CCJSqlParserUtil.parse("SELECT id FROM cms_survey_record WHERE " + notBlank), notBlank);
    }

    @Test
    public void testJsonValue_invalidArguments() {
        // 鍵：模型欄位編碼（最長 64 位）或 Long 編號的十進位制文字，其它（路徑、引號、超長）均拒絕
        String code64 = "a" + "b".repeat(63);
        for (String key : List.of("amount", "_", code64, "A_1", "11", "-1", "9223372036854775807")) {
            for (Dialect dialect : List.of(Dialect.ORIGINAL, Dialect.DM, Dialect.POSTGRESQL, Dialect.ORACLE, Dialect.SQLSERVER)) {
                assertNotNull(SqlDialectUtils.jsonText(dialect, "model_values", key), dialect + " " + key);
            }
        }
        List<String> invalidKeys = new ArrayList<>(List.of("", "1a", "a.b", "a'b", "a\"b", "a b", "a-b", "$.a", "-",
                code64 + "c", "12345678901234567890", "a[0]", "a*"));
        invalidKeys.add(null);
        for (String key : invalidKeys) {
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonText(Dialect.ORIGINAL, "model_values", key), key);
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonIn(Dialect.ORACLE, "model_values", key,
                    String.class), key);
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonArrayOverlaps(Dialect.ORIGINAL,
                    "model_values", key, BigDecimal.class), key);
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonLongContains(Dialect.SQLSERVER,
                    "answer_json", key), key);
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonOrderBy(Dialect.POSTGRESQL,
                    "model_values", key, BigDecimal.class), key);
        }
        // 列名
        assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonText(Dialect.ORIGINAL, "a; DROP", "amount"));
        assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonTextNotBlank(Dialect.ORACLE, "(1)", "11"));
        assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonIn(Dialect.POSTGRESQL, "a; DROP", "amount",
                String.class));
        assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonArrayOverlaps(Dialect.SQLSERVER, "(1)",
                "amount", String.class));
        // 值型別：只支援 String、BigDecimal、Boolean
        for (Class<?> valueType : List.of(Integer.class, Long.class, LocalDateTime.class, Object.class)) {
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonIn(Dialect.ORIGINAL, "model_values", "a",
                    valueType), valueType.getName());
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonArrayOverlaps(Dialect.POSTGRESQL,
                    "model_values", "a", valueType), valueType.getName());
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.toJsonArrayParam(valueType, List.of(1)),
                    valueType.getName());
        }
        assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonIn(Dialect.ORIGINAL, "model_values", "a", null));
        assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.jsonOrderBy(Dialect.ORIGINAL, "model_values",
                "a", Boolean.class));
    }

    @Test
    public void testJsonValue_placeholders() {
        for (Dialect dialect : List.of(Dialect.ORIGINAL, Dialect.DM, Dialect.POSTGRESQL, Dialect.ORACLE, Dialect.SQLSERVER)) {
            for (Class<?> valueType : List.of(String.class, BigDecimal.class, Boolean.class)) {
                for (String fragment : List.of(SqlDialectUtils.jsonIn(dialect, "model_values", "a", valueType),
                        SqlDialectUtils.jsonArrayOverlaps(dialect, "model_values", "a", valueType))) {
                    // 只有 {0} 一個編號引數（完整的 JSON 陣列），與選項數量無關；Oracle 的 {0,jdbcType=CLOB,...} 為同一引數
                    assertEquals(List.of("{0}"), distinctPlaceholders(fragment.replaceAll("\\{0,[^}]+}", "{0}")),
                            dialect + " " + fragment);
                    assertFalse(fragment.contains("{1"), fragment);
                    if (dialect != Dialect.ORACLE) {
                        assertFalse(Pattern.compile("\\{\\d+,").matcher(fragment).find(), fragment);
                    }
                }
            }
            // 單引數片段只有 {0}，不含正則量詞等其它花括號
            String longContains = SqlDialectUtils.jsonLongContains(dialect, "answer_json", "11");
            assertEquals(List.of("{0}"), distinctPlaceholders(longContains));
            assertFalse(longContains.replace("{0}", "").contains("{"), longContains);
            assertEquals(List.of("{0}"), distinctPlaceholders(SqlDialectUtils.jsonBooleanEquals(dialect, "model_values", "a")));
            // 取值、排序片段不含編號引數
            for (String fragment : List.of(SqlDialectUtils.jsonText(dialect, "model_values", "a"),
                    SqlDialectUtils.jsonNumber(dialect, "model_values", "a"),
                    SqlDialectUtils.jsonDateTime(dialect, "model_values", "a"),
                    SqlDialectUtils.jsonTextNotBlank(dialect, "answer_json", "11"))) {
                assertFalse(fragment.contains("{"), fragment);
            }
        }
    }

    /**
     * JSON 選項條件的引數：一個完整的 JSON 陣列；數字保留為 JSON 數字（大 Long 不轉為字串），布林嚴格驗證，
     * 空集合為 []，不限制數量
     */
    @Test
    public void testToJsonArrayParam() {
        for (Class<?> valueType : List.of(String.class, BigDecimal.class, Boolean.class)) {
            assertEquals("[]", SqlDialectUtils.toJsonArrayParam(valueType, Collections.emptyList()), valueType.getName());
        }
        // 字串：按 JSON 字串轉義，數值、布林也寫為字串
        assertEquals("[\"a\\\"b\",\"x'y\",\"\\\\\",\"12\",\"9007199254740993\",\"true\"]",
                SqlDialectUtils.toJsonArrayParam(String.class, List.of("a\"b", "x'y", "\\", 12, 9007199254740993L, true)));
        // 數字：去掉末尾的 0，相鄰的大 Long 與 11 位小數不丟精度
        assertEquals("[2.5,1000,0,9007199254740992,9007199254740993,0.00000000001,0.00000000002,-5,0.1]",
                SqlDialectUtils.toJsonArrayParam(BigDecimal.class, List.of(new BigDecimal("2.50"), "1E+3",
                        new BigDecimal("0.00"), 9007199254740992L, 9007199254740993L, new BigDecimal("0.00000000001"),
                        "2e-11", -5, 0.1)));
        // 十進位制文字不超過 100 個字元時展開，超過時寫為科學計數法，1e999999999 不展開為超長文字
        String plain100 = "1" + "0".repeat(99);
        assertEquals("[" + plain100 + "]", SqlDialectUtils.toJsonArrayParam(BigDecimal.class, List.of(plain100)));
        assertEquals("[1E+100]", SqlDialectUtils.toJsonArrayParam(BigDecimal.class, List.of(plain100 + "0")));
        assertEquals("[1E+999999999]", SqlDialectUtils.toJsonArrayParam(BigDecimal.class, List.of("1e999999999")));
        // 布林：只接受 Boolean 與嚴格的 true、false 文字
        assertEquals("[true,false,true]", SqlDialectUtils.toJsonArrayParam(Boolean.class, List.of(true, "false", "true")));
        // 數量不限：1101 個選項為一個陣列
        List<Long> ids = new ArrayList<>();
        for (long i = 0; i < 1101; i++) {
            ids.add(i);
        }
        String idsJson = SqlDialectUtils.toJsonArrayParam(BigDecimal.class, ids);
        assertTrue(idsJson.startsWith("[0,1,2,") && idsJson.endsWith(",1099,1100]"), idsJson);
        assertEquals(1101, idsJson.split(",").length);

        // 非法值均拒絕
        for (Object value : List.of("abc", "", " 1", "1,5", "NaN", Double.NaN, true, List.of(1), Map.of("a", 1))) {
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.toJsonArrayParam(BigDecimal.class,
                    List.of(value)), String.valueOf(value));
        }
        for (Object value : List.of("TRUE", "True", "1", " true", "yes", 1, List.of(true))) {
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.toJsonArrayParam(Boolean.class,
                    List.of(value)), String.valueOf(value));
        }
        for (Object value : List.of(List.of("a"), Map.of("a", "b"), new Object(), LocalDateTime.of(2026, 10, 31, 0, 0))) {
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.toJsonArrayParam(String.class,
                    List.of(value)), String.valueOf(value));
        }
        for (Class<?> valueType : List.of(String.class, BigDecimal.class, Boolean.class)) {
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.toJsonArrayParam(valueType, null));
            assertThrows(IllegalArgumentException.class, () -> SqlDialectUtils.toJsonArrayParam(valueType,
                    Arrays.asList("true", null)));
        }
    }

    /**
     * 排序表示式與 MyBatis Plus 分頁的 count 最佳化：排序表示式不含 ?，autoCountSql 才會去掉 ORDER BY；
     * 否則保留 ORDER BY 並將查詢列替換為 COUNT(*)，PostgreSQL 報 GROUP BY 錯誤
     */
    @Test
    public void testJsonValue_orderByCountSql() {
        // MyBatis Plus 分頁外掛實際的 count 最佳化（autoCountSql），不連線資料庫
        PaginationInnerInterceptor interceptor = new PaginationInnerInterceptor();
        for (Dialect dialect : List.of(Dialect.ORIGINAL, Dialect.DM, Dialect.POSTGRESQL, Dialect.ORACLE, Dialect.SQLSERVER)) {
            for (Class<?> valueType : List.of(BigDecimal.class, LocalDateTime.class, String.class)) {
                List<String> orderBy = SqlDialectUtils.jsonOrderBy(dialect, "extension.model_values", "price", valueType);
                for (String expression : orderBy) {
                    assertFalse(expression.contains("?"), dialect + " " + expression);
                    assertTrue(distinctPlaceholders(expression).isEmpty(), dialect + " " + expression);
                }
                String sql = "SELECT t.id, t.title FROM cms_article t LEFT JOIN cms_article_extension extension"
                        + " ON extension.article_id = t.id WHERE t.site_id = ? ORDER BY " + String.join(" DESC, ", orderBy) + " DESC";
                String countSql = normalize(interceptor.autoCountSql(new Page<>(1, 10), sql));
                // 最佳化後的查詢列為 COUNT(*)（可帶別名 total）；解析失敗時退化為 SELECT COUNT(*) FROM (原 SQL)，
                // 同樣保留 ORDER BY，且不以 FROM cms_article 開頭，因此也能發現解析問題
                assertTrue(Pattern.compile("^SELECT COUNT\\(\\*\\)( AS total)? FROM cms_article t ", Pattern.CASE_INSENSITIVE)
                        .matcher(countSql).find(), dialect + " " + valueType + " " + countSql);
                assertFalse(countSql.contains("ORDER BY"), dialect + " " + valueType + " " + countSql);
                assertTrue(countSql.contains("t.site_id = ?"), countSql);
            }
        }
        // 對照：排序表示式含正則的 ? 量詞時，count 保留 ORDER BY（原問題）
        String number = SqlDialectUtils.jsonNumber(Dialect.POSTGRESQL, "extension.model_values", "price");
        assertTrue(number.contains("?"), number);
        assertTrue(normalize(interceptor.autoCountSql(new Page<>(1, 10), "SELECT t.id FROM cms_article t LEFT JOIN cms_article_extension extension"
                + " ON extension.article_id = t.id ORDER BY " + number + " DESC")).contains("ORDER BY"));
    }

    /**
     * 數字、日期正則在 Java 中的語義與 MySQL、PostgreSQL、Oracle 一致（只使用分組、字元類與 ?、+、* 量詞）
     */
    @Test
    public void testJsonValue_patterns() {
        Pattern number = Pattern.compile(SqlDialectUtils.JSON_NUMBER_PATTERN);
        for (String value : List.of("0", "-5", "99.99", ".5", "-.5", "1.0E+7", "1e-7", "5E10", "1.5e99", "-0.0",
                "12345678901234567890.1234567890")) {
            assertTrue(number.matcher(value).find(), value);
        }
        for (String value : List.of("", "-", ".", "abc", "1.", "1..2", "+5", "1e300", "12e5", "1e", "1,5", " 1", "1 ",
                "0x10", "NaN", "Infinity", "--1", "true", "1-2")) {
            assertFalse(number.matcher(value).find(), value);
        }
        Pattern dateTime = Pattern.compile(SqlDialectUtils.JSON_DATE_TIME_PATTERN);
        for (String value : List.of("2024-02-29", "2000-02-29", "1600-02-29", "2400-02-29", "0004-02-29", "0001-01-01",
                "2026-10-31 23:59:59", "2026-10-31T08:30", "2026-10-31 08:30:15.123", "2026-10-31T08:30:15.123456789",
                "9999-12-31 23:59:59.999999999", "2026-04-30", "2026-01-31")) {
            assertTrue(dateTime.matcher(value).find(), value);
        }
        for (String value : List.of("2026-02-30", "2026-02-29", "1900-02-29", "2100-02-29", "0000-02-29", "0000-01-01",
                "2026-04-31", "2026-13-01", "2026-00-10", "2026-10-00", "2026-10-31 24:00", "2026-10-31 25:00:00",
                "2026-10-31 23:60", "2026-10-31 08:30:60", "2026-10-31 08:30:15+08:00", "2026-10-31T08:30:15Z",
                "2026-10-31 08:30:15.1234567890", "2026-10-31 08:30:15.", "2026-1-1", "20261031", "2026-10-31 8:30",
                " 2026-10-31", "2026-10-31 08", "2026/10/31")) {
            assertFalse(dateTime.matcher(value).find(), value);
        }
        // 達夢數字：在 JSON 數字的基礎上限定小於 1E+20（DECIMAL(30, 10) 的整數部分），超出時為 NULL，不報溢位
        Pattern dmNumber = Pattern.compile(SqlDialectUtils.DM_NUMBER_PATTERN);
        for (String value : List.of("0", "-5", "99.99", ".5", "-.5", "1.0E+7", "1e-7", "1e-99", "9.9e19", "-1.5e19", "1E+19",
                "12345678901234567890", "-12345678901234567890.1234567890")) {
            assertTrue(dmNumber.matcher(value).find(), value);
        }
        for (String value : List.of("", "abc", "true", "1.", "+5", "123456789012345678901", "1e20", "1E+20", "1.5e99",
                "1e999", "12e5", "1e", " 1")) {
            assertFalse(dmNumber.matcher(value).find(), value);
        }
        // 不含 {n} 量詞，避免被 Wrapper 當作編號引數；長度小於 Oracle 正則的 512 位元組上限
        for (String pattern : List.of(SqlDialectUtils.JSON_NUMBER_PATTERN, SqlDialectUtils.JSON_DATE_TIME_PATTERN,
                SqlDialectUtils.DM_NUMBER_PATTERN)) {
            assertFalse(pattern.contains("{"), pattern);
            assertFalse(pattern.contains("'"), pattern);
            assertTrue(pattern.length() < 512, pattern);
        }
    }

    /**
     * JSON 欄位值按普通方言路由：openGauss 等相容 PostgreSQL 的資料庫使用 jsonb 寫法（與 JSON 陣列匹配分開識別），
     * 值均為繫結引數，生成的 SQL 可被 JSqlParser 解析（租戶、資料許可權外掛）
     */
    @Test
    public void testBoundSql_jsonValue() throws Exception {
        FakeDataSource mysql = new FakeDataSource("MySQL", "jdbc:mysql://127.0.0.1:3306/a", 8);
        FakeDataSource oracle = new FakeDataSource("Oracle", "jdbc:oracle:thin:@127.0.0.1:1521:xe", 21);
        FakeDataSource sqlServer = new FakeDataSource("Microsoft SQL Server", "jdbc:sqlserver://127.0.0.1:1433", 16);
        FakeDataSource kingbase = new FakeDataSource("KingbaseES", "jdbc:kingbase8://127.0.0.1:54321/test", 8);
        FakeDataSource openGauss = new FakeDataSource("openGauss", "jdbc:opengauss://127.0.0.1:5432/test", 5);
        FakeDataSource h2 = new FakeDataSource("H2", "jdbc:h2:mem:testdb;MODE=MYSQL", 2);
        FakeDataSource dm = new FakeDataSource("DM DBMS", "jdbc:dm://127.0.0.1:5236", 8);
        mockDynamicRoutingDataSource(Map.of("master", mysql, "oracle", oracle, "sqlserver", sqlServer,
                "kingbase", kingbase, "opengauss", openGauss, "h2", h2, "dm", dm));
        SqlSource sqlSource = new XMLLanguageDriver().createSqlSource(new Configuration(),
                "<script>SELECT t.id FROM cms_article t LEFT JOIN cms_article_extension extension ON extension.article_id = t.id"
                        + " ${ew.customSqlSegment}</script>", Map.class);
        Map<String, Dialect> routes = new LinkedHashMap<>();
        routes.put("master", Dialect.ORIGINAL);
        routes.put("oracle", Dialect.ORACLE);
        routes.put("sqlserver", Dialect.SQLSERVER);
        routes.put("kingbase", Dialect.POSTGRESQL);
        routes.put("opengauss", Dialect.POSTGRESQL);
        routes.put("h2", Dialect.H2);
        routes.put("dm", Dialect.DM);
        String column = "extension.model_values";

        for (Map.Entry<String, Dialect> route : routes.entrySet()) {
            DynamicDataSourceContextHolder.push(route.getKey());
            Dialect dialect = route.getValue();
            String like = SqlDialectUtils.jsonText(column, "title") + " LIKE CONCAT(CONCAT('%', {0}), '%') ESCAPE '!'";
            String number = SqlDialectUtils.jsonNumber(column, "price") + " >= {0}";
            String date = SqlDialectUtils.jsonDateTime(column, "eventTime") + " <= {0}";
            String equal = SqlDialectUtils.jsonBooleanEquals(column, "recommended");
            String in = SqlDialectUtils.jsonIn(column, "level", String.class);
            List<String> orderBy = SqlDialectUtils.jsonOrderBy(column, "price", BigDecimal.class);
            assertEquals(SqlDialectUtils.jsonText(dialect, column, "title") + " LIKE CONCAT(CONCAT('%', {0}), '%') ESCAPE '!'",
                    like, route.getKey());
            assertEquals(SqlDialectUtils.jsonIn(dialect, column, "level", String.class), in, route.getKey());
            assertEquals(SqlDialectUtils.jsonOrderBy(dialect, column, "price", BigDecimal.class), orderBy, route.getKey());
            String inJson = SqlDialectUtils.toJsonArrayParam(String.class, List.of("x'y", "z"));
            String topicsJson = SqlDialectUtils.toJsonArrayParam(BigDecimal.class, List.of(new BigDecimal("1"),
                    new BigDecimal("2.50"), 9007199254740993L));
            QueryWrapper<Object> wrapper = new QueryWrapper<>();
            wrapper.eq("t.site_id", 1L).apply(like, "50!%").apply(number, new BigDecimal("80.5"))
                    .apply(date, LocalDateTime.of(2026, 10, 31, 23, 59, 59, 999_000_000)).apply(equal, "true")
                    .apply(in, inJson);
            // Oracle 的 JSON_TABLE、JSON_VALUE ... RETURNING CLOB 需要 JSqlParser 5.4+ 才能解析
            wrapper.apply(SqlDialectUtils.jsonArrayOverlaps(column, "topics", BigDecimal.class), topicsJson);
            wrapper.apply(SqlDialectUtils.jsonLongContains("answer_json", "11"), 9007199254740993L)
                    .apply(SqlDialectUtils.jsonTextNotBlank("answer_json", "12"));
            for (String expression : SqlDialectUtils.jsonOrderBy(column, "title", String.class)) {
                wrapper.orderBy(true, true, expression);
            }
            for (String expression : orderBy) {
                wrapper.orderBy(true, false, expression);
            }
            BoundSql boundSql = sqlSource.getBoundSql(Map.of("ew", wrapper));
            String sql = normalize(boundSql.getSql());
            assertTrue(sql.contains(normalize(bindIndexParams(like))), route.getKey() + " " + sql);
            // Oracle 的 {0,jdbcType=CLOB,typeHandler=...} 同樣由 Wrapper 轉為一個 JDBC 佔位符
            assertTrue(sql.contains(normalize(in.replaceAll("\\{0(,[^}]+)?}", "?"))), route.getKey() + " " + sql);
            assertTrue(sql.contains(normalize(bindIndexParams(
                    SqlDialectUtils.jsonLongContains(dialect, "answer_json", "11")))), route.getKey() + " " + sql);
            assertTrue(sql.endsWith(" DESC"), sql);
            // 值只透過引數繫結，不拼接到 SQL 中
            assertFalse(sql.contains("x'y") || sql.contains("50!%") || sql.contains("9007199254740993"), sql);
            List<Object> values = getParameterValues(boundSql, wrapper);
            assertEquals(1L, values.get(0));
            assertTrue(values.containsAll(List.of("50!%", new BigDecimal("80.5"), "true", "[\"x'y\",\"z\"]",
                    "[1,2.5,9007199254740993]", 9007199254740993L)), values.toString());
            assertNotNull(CCJSqlParserUtil.parse(sql), route.getKey() + " " + sql);
            // 選項條件：1101 個選項也只繫結一個完整的 JSON 陣列引數，選項值不拼接到 SQL 中
            List<String> options = new ArrayList<>();
            for (int i = 0; i < 1101; i++) {
                options.add("v" + i);
            }
            String optionsJson = SqlDialectUtils.toJsonArrayParam(String.class, options);
            for (String condition : List.of(SqlDialectUtils.jsonIn(column, "level", String.class),
                    SqlDialectUtils.jsonArrayOverlaps(column, "tags", String.class))) {
                QueryWrapper<Object> optionWrapper = new QueryWrapper<>();
                optionWrapper.eq("t.site_id", 1L).apply(condition, optionsJson);
                BoundSql optionSql = sqlSource.getBoundSql(Map.of("ew", optionWrapper));
                assertEquals(List.of(1L, optionsJson), getParameterValues(optionSql, optionWrapper), route.getKey());
                assertFalse(optionSql.getSql().contains("v1100"), optionSql.getSql());
                if (dialect == Dialect.ORACLE) {
                    ParameterMapping mapping = optionSql.getParameterMappings().get(1);
                    assertEquals(JdbcType.CLOB, mapping.getJdbcType(), route.getKey());
                    assertInstanceOf(OracleClobTypeHandler.class, mapping.getTypeHandler(), route.getKey());
                }
                assertNotNull(CCJSqlParserUtil.parse(normalize(optionSql.getSql())), route.getKey() + " " + optionSql.getSql());
            }
            // 原樣（不壓縮空白）也可解析：SQL Server 問答的字元類中含有換行等空白字元
            assertTrue(boundSql.getSql().contains(SqlDialectUtils.jsonTextNotBlank(dialect, "answer_json", "12")), route.getKey());
            assertNotNull(CCJSqlParserUtil.parse(boundSql.getSql()), route.getKey() + " " + boundSql.getSql());
            DynamicDataSourceContextHolder.poll();
        }
        // 不斷言連線次數：方言快取為弱引用，本用例較長，GC 後可回收並重新識別；快取行為由
        // testGetDialect_cachedPerDataSource 等專門用例驗證
    }

    // ========== 工具方法 ==========

    private static Dialect resolveJson(String productName, String url, int majorVersion) throws SQLException {
        return SqlDialectUtils.resolveJsonDialect(new FakeDataSource(productName, url, majorVersion).getMetaData());
    }

    private static Dialect resolveJsonValue(String productName, String url, int majorVersion) throws SQLException {
        return SqlDialectUtils.resolveJsonValueDialect(new FakeDataSource(productName, url, majorVersion).getMetaData());
    }

    /**
     * 排序表示式的期望：正則的 ? 量詞改為等價的 {0,1}，見 {@link #testJsonValue_orderByCountSql()}
     */
    private static String orderBy(String expression) {
        return expression.replace("?", "{0,1}");
    }

    /**
     * 問答空白字元的期望：Unicode White_Space 的 25 個字元（含空格），按碼位生成
     */
    private static String whiteSpaces() {
        return new String(new int[]{0x20, 0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x85, 0xA0, 0x1680,
                0x2000, 0x2001, 0x2002, 0x2003, 0x2004, 0x2005, 0x2006, 0x2007, 0x2008, 0x2009, 0x200A,
                0x2028, 0x2029, 0x202F, 0x205F, 0x3000}, 0, 25);
    }

    /**
     * Oracle JSON 路徑中空白字元的期望：空格原樣，其它為 JSON 字串的 Unicode 轉義（反斜槓、u 與 4 位大寫十六進位制）
     */
    private static String oracleWhiteSpaces() {
        StringBuilder builder = new StringBuilder();
        whiteSpaces().codePoints().forEach(codePoint -> builder.append(codePoint == ' ' ? " "
                : "\\" + 'u' + String.format("%04X", codePoint)));
        return builder.toString();
    }

    /**
     * SQL Server 數字文字轉 DECIMAL(38, 10) 的期望片段：十進位制文字直接 TRY_CAST；科學計數法驗證尾數、指數格式後，
     * 按指數移動小數點、補零展開為十進位制文字再 TRY_CAST，不經過 FLOAT
     */
    private static String sqlServerDecimal(String text) {
        String p = "(yd_jnd.i + yd_jnd.x)";
        return "(SELECT CASE WHEN yd_jne.e = 0 THEN TRY_CAST(yd_jnt.t AS DECIMAL(38, 10))"
                + " WHEN (yd_jns.m LIKE N'[0-9]' OR (yd_jns.m LIKE N'[0-9].[0-9]%' AND SUBSTRING(yd_jns.m, 3, 64) NOT LIKE N'%[^0-9]%')"
                + " OR (yd_jns.m LIKE N'.[0-9]%' AND SUBSTRING(yd_jns.m, 2, 64) NOT LIKE N'%[^0-9]%'))"
                + " AND (yd_jns.xt LIKE N'[0-9]' OR yd_jns.xt LIKE N'[0-9][0-9]' OR yd_jns.xt LIKE N'[+-][0-9]'"
                + " OR yd_jns.xt LIKE N'[+-][0-9][0-9]')"
                + " THEN TRY_CAST(yd_jns.s + CASE WHEN " + p + " >= LEN(yd_jnd.d) THEN yd_jnd.d + REPLICATE(N'0', " + p
                + " - LEN(yd_jnd.d)) WHEN " + p + " <= 0 THEN N'0.' + REPLICATE(N'0', -" + p + ") + yd_jnd.d"
                + " ELSE LEFT(yd_jnd.d, ABS" + p + ") + N'.' + SUBSTRING(yd_jnd.d, " + p + " + 1, 64) END AS DECIMAL(38, 10)) END"
                + " FROM (SELECT " + text + " AS t) yd_jnt"
                + " CROSS APPLY (SELECT PATINDEX(N'%[eE]%', yd_jnt.t) AS e, CASE WHEN LEFT(yd_jnt.t, 1) = N'-' THEN 1 ELSE 0 END AS n) yd_jne"
                + " CROSS APPLY (SELECT CASE WHEN yd_jne.n = 1 THEN N'-' ELSE N'' END AS s,"
                + " SUBSTRING(yd_jnt.t, yd_jne.n + 1, CASE WHEN yd_jne.e > yd_jne.n + 1 THEN yd_jne.e - yd_jne.n - 1 ELSE 0 END) AS m,"
                + " SUBSTRING(yd_jnt.t, yd_jne.e + 1, 64) AS xt) yd_jns"
                + " CROSS APPLY (SELECT REPLACE(yd_jns.m, N'.', N'') AS d, CASE WHEN CHARINDEX(N'.', yd_jns.m) = 0 THEN LEN(yd_jns.m)"
                + " ELSE CHARINDEX(N'.', yd_jns.m) - 1 END AS i, TRY_CAST(yd_jns.xt AS INT) AS x) yd_jnd)";
    }

    /**
     * 在 Java 中復現神通日期衰減得分的舍入順序：對數積按 FLOAT8 已知時，衰減部分先舍入為 Double（次正規區按 2^-1074 的整數倍
     * 就近舍入、平分取偶），再與權重按寬 NUMERIC 精確相乘，讀取為 Double 時舍入一次
     *
     * @param boost 權重
     * @param lnScore 對數積
     * @return 得分
     */
    private static double oscarDateDecayScore(double boost, double lnScore) {
        if (lnScore <= -745.1332191019412) {
            return 0;
        }
        BigDecimal factor;
        if (lnScore < -708) {
            double ratio = Math.exp(744.4400719213812 - Math.max(708, 0 - Math.max(lnScore, -745.1332191019412)));
            long units = (long) ((ratio + 4503599627370496D) - 4503599627370496D);
            factor = BigDecimal.valueOf(units).multiply(new BigDecimal(Double.MIN_VALUE));
        } else {
            factor = new BigDecimal(Math.exp(Math.max(lnScore, -708)));
        }
        return new BigDecimal(boost).multiply(factor).doubleValue();
    }

    /**
     * PostgreSQL 及其相容資料庫的 JSON 陣列包含片段：引數轉為 BIGINT 後拼成單元素 JSON 陣列，null 引數拼成 [null]
     *
     * @param column JSON 陣列列名
     * @return 期望的 SQL 片段
     */
    private static String postgreSQLJsonArrayContains(String column) {
        return "CAST(" + column + " AS jsonb) @> CAST(CONCAT('[', COALESCE(CAST(CAST({0} AS BIGINT) AS TEXT), 'null'), ']') AS jsonb)";
    }

    /**
     * 在 Java 中復現 Oracle 片段：REPLACE 空白、REGEXP_LIKE 整體格式與溢位、去空白後 INSTR 匹配 ,元素,
     *
     * @param json 列值，null 表示 SQL NULL
     * @param value 繫結引數
     * @return 是否匹配
     */
    private static boolean oracleJsonContains(String json, Long value) {
        return jsonContains(SqlDialectUtils.ORACLE_LONG_ARRAY_PATTERN, json, value);
    }

    /**
     * 在 Java 中復現 H2 片段，規則同 {@link #oracleJsonContains(String, Long)}，整體格式使用 H2 專用的正則
     */
    private static boolean h2JsonContains(String json, Long value) {
        return jsonContains(SqlDialectUtils.H2_LONG_ARRAY_PATTERN, json, value);
    }

    private static boolean jsonContains(String arrayPattern, String json, Long value) {
        if (json == null) {
            return false;
        }
        String text = json.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
        if (!Pattern.compile(arrayPattern).matcher(text).find()) {
            return false;
        }
        if (Pattern.compile(SqlDialectUtils.LONG_OVERFLOW_PATTERN).matcher(json).find()) {
            return false;
        }
        String elements = text.replace(" ", "").replace('[', ',').replace(']', ',');
        return elements.contains("," + (value == null ? "null" : value.toString()) + ",");
    }

    /**
     * 在 H2 中執行 JSON 陣列包含條件，列 j.label_ids 為內聯的 CLOB
     *
     * @param connection H2 連線
     * @param condition 條件片段，{0} 已替換為 JDBC 引數
     * @param json 列值，null 表示 SQL NULL
     * @param value 繫結引數
     * @return 是否匹配
     */
    private static boolean h2Execute(Connection connection, String condition, String json, Long value) throws SQLException {
        // 條件中的引數在前，列值的引數在後
        String sql = "SELECT CASE WHEN " + condition + " THEN 1 ELSE 0 END FROM (SELECT CAST(? AS CLOB) AS label_ids) j";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            if (value == null) {
                statement.setNull(1, Types.BIGINT);
            } else {
                statement.setLong(1, value);
            }
            if (json == null) {
                statement.setNull(2, Types.CLOB);
            } else {
                statement.setString(2, json);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());
                return resultSet.getInt(1) == 1;
            }
        }
    }

    private static Dialect resolve(String productName, String url, int majorVersion) throws SQLException {
        return SqlDialectUtils.resolveDialect(new FakeDataSource(productName, url, majorVersion).getMetaData());
    }

    /**
     * 按 {@link JdbcUtils#getDbType()} 相同的識別規則取得資料庫型別，再生成 extended 列的布林判斷
     */
    private static String isTrue(String productName, String url) {
        DbType dbType = JdbcUtils.getDbType(new FakeDataSource(productName, url, 1).getDataSource());
        return SqlDialectUtils.isTrue(dbType, "extended");
    }

    private static void mockDynamicRoutingDataSource(Map<String, FakeDataSource> dataSources) {
        DynamicRoutingDataSource dynamicRoutingDataSource = new DynamicRoutingDataSource(Collections.emptyList());
        dynamicRoutingDataSource.setPrimary("master");
        dataSources.forEach((name, dataSource) -> dynamicRoutingDataSource.addDataSource(name, dataSource.getDataSource()));
        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        beanFactory.registerSingleton("dynamicRoutingDataSource", dynamicRoutingDataSource);
        new SpringUtil().postProcessBeanFactory(beanFactory);
    }

    private static String normalize(String sql) {
        return sql.replaceAll("\\s+", " ").trim();
    }

    /**
     * 將 #{} 引數替換為 JDBC 佔位符，模擬 MyBatis 生成的最終 SQL
     */
    private static String bind(String sql) {
        return sql.replaceAll("#\\{[^}]+}", "?");
    }

    /**
     * 將 {0} 等編號引數替換為 JDBC 佔位符，模擬 Wrapper 生成的最終 SQL
     */
    private static String bindIndexParams(String sql) {
        return sql.replaceAll("\\{\\d+}", "?");
    }

    private static List<String> distinctPlaceholders(String sql) {
        Matcher matcher = Pattern.compile("\\{\\d+}").matcher(sql);
        return matcher.results().map(result -> result.group()).distinct().sorted().toList();
    }

    /**
     * 按 BoundSql 的引數順序，取得 Wrapper 中繫結的引數值
     */
    private static List<Object> getParameterValues(BoundSql boundSql, QueryWrapper<?> wrapper) {
        String prefix = "ew.paramNameValuePairs.";
        List<Object> values = new ArrayList<>();
        for (ParameterMapping parameterMapping : boundSql.getParameterMappings()) {
            String property = parameterMapping.getProperty();
            assertTrue(property.startsWith(prefix), property);
            values.add(wrapper.getParamNameValuePairs().get(property.substring(prefix.length())));
        }
        return values;
    }

    private static void assertParameters(BoundSql boundSql, String... properties) {
        List<ParameterMapping> parameterMappings = boundSql.getParameterMappings();
        assertEquals(properties.length, parameterMappings.size());
        for (int i = 0; i < properties.length; i++) {
            assertEquals(properties[i], parameterMappings.get(i).getProperty());
        }
    }

    private static String causeMessages(Throwable ex) {
        StringBuilder messages = new StringBuilder();
        for (Throwable cause = ex; cause != null && cause != cause.getCause(); cause = cause.getCause()) {
            messages.append(cause).append('\n');
        }
        return messages.toString();
    }

    /**
     * 基於 JDK 動態代理的資料來源，只提供識別方言所需的後設資料，並記錄取得連線的次數
     */
    private static class FakeDataSource implements InvocationHandler {

        private final String productName;
        private final String url;
        private final int majorVersion;
        private final DataSource dataSource;
        private int connectionCount;
        private int closeCount;
        private boolean failOnConnection;

        FakeDataSource(String productName, String url, int majorVersion) {
            this.productName = productName;
            this.url = url;
            this.majorVersion = majorVersion;
            this.dataSource = proxy(DataSource.class);
        }

        DataSource getDataSource() {
            return dataSource;
        }

        DatabaseMetaData getMetaData() {
            return proxy(DatabaseMetaData.class);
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
                case "getDatabaseMajorVersion":
                    return majorVersion;
                default:
                    throw new UnsupportedOperationException(method.getName());
            }
        }

    }

}
