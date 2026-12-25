package cn.iocoder.yudao.module.report.service.goview;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.util.collection.SetUtils;
import cn.iocoder.yudao.module.report.controller.admin.goview.vo.data.GoViewDataRespVO;
import com.alibaba.druid.DbType;
import com.alibaba.druid.sql.SQLUtils;
import com.alibaba.druid.sql.ast.SQLStatement;
import com.alibaba.druid.sql.ast.statement.SQLSelectStatement;
import com.alibaba.druid.sql.parser.Lexer;
import com.alibaba.druid.sql.parser.ParserException;
import com.alibaba.druid.sql.parser.SQLParserFeature;
import com.alibaba.druid.sql.parser.SQLParserUtils;
import com.alibaba.druid.sql.parser.Token;
import com.alibaba.druid.wall.WallCheckResult;
import com.alibaba.druid.wall.WallConfig;
import com.alibaba.druid.wall.WallProvider;
import com.alibaba.druid.wall.spi.MySqlWallProvider;
import com.alibaba.druid.wall.spi.PGWallProvider;
import com.baomidou.dynamic.datasource.tx.TransactionContext;
import com.google.common.collect.Maps;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.jdbc.core.SqlRowSetResultSetExtractor;
import org.springframework.jdbc.core.StatementCallback;
import org.springframework.jdbc.support.rowset.SqlRowSet;
import org.springframework.jdbc.support.rowset.SqlRowSetMetaData;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.Assert;
import org.springframework.validation.annotation.Validated;

import jakarta.annotation.Resource;
import java.sql.ResultSet;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;

/**
 * GoView 資料 Service 實現類
 *
 * 補充說明：
 * 1. 目前預設使用 jdbcTemplate 查詢專案配置的資料來源。如果你想查詢其它資料來源，可以新建對應資料來源的 jdbcTemplate 來實現。
 * 2. 預設資料來源是 MySQL 關係資料來源，可能資料量比較大的情況下，會比較慢，可以考慮後續使用 Click House 等等。
 * 3. SQL 查詢只允許讀操作，與資料庫帳號是否有寫許可權無關：
 *    3.1 使用 Druid 的 SQL 防火牆（WallProvider）驗證為單條 SELECT，並執行 Druid 輸出的 SQL，見 {@link #validateSql(String, DbType)}
 *    3.2 在 REQUIRES_NEW 的獨立事務中，由資料庫強制只讀，僅支援 MySQL、MariaDB、PostgreSQL；
 *        其它資料庫（包括 Oracle：自治事務函式可以繞過只讀事務）未經驗證，直接拒絕，不會退化為普通查詢
 *    3.3 查詢語句超時 {@link #QUERY_TIMEOUT_SECONDS} 秒，最多 {@link #MAX_ROWS} 行，只對目前語句設定，不修改共享的 jdbcTemplate、事務管理器
 * 4. 只讀不等於資料許可權：不限制可以讀取的表、列與租戶（jdbcTemplate 也不經過 MyBatis 的租戶、資料許可權外掛），
 *    讀取範圍仍取決於 report:go-view-data:get-by-sql 選單許可權與資料庫帳號的許可權
 *
 * @author 芋道原始碼
 */
@Service
@Validated
public class GoViewDataServiceImpl implements GoViewDataService {

    /**
     * 查詢語句的超時時間，單位：秒
     */
    static final int QUERY_TIMEOUT_SECONDS = 300;
    /**
     * 查詢結果的最大行數
     */
    static final int MAX_ROWS = 100000;
    /**
     * SQL 的最大長度，單位：字元
     */
    static final int MAX_SQL_LENGTH = 100000;

    static final String SET_TRANSACTION_READ_ONLY_SQL = "SET TRANSACTION READ ONLY";
    static final String START_TRANSACTION_READ_ONLY_SQL = "START TRANSACTION READ ONLY";
    /**
     * MySQL 驅動的 setMaxRows 透過會話變數 SQL_SELECT_LIMIT 實現，查詢後需要復原，避免影響連線池中該連線的後續查詢
     */
    static final String RESET_SELECT_LIMIT_SQL = "SET SQL_SELECT_LIMIT = DEFAULT";

    /**
     * 支援只讀事務的資料庫：key 為 DatabaseMetaData#getDatabaseProductName；MariaDB 使用 MySQL 的語法
     */
    private static final Map<String, DbType> DB_TYPES = MapUtil.<String, DbType>builder()
            .put("MySQL", DbType.mysql).put("MariaDB", DbType.mysql).put("PostgreSQL", DbType.postgresql).build();

    /**
     * 在 Druid 預設禁止的函式（sleep、benchmark、load_file、pg_sleep、set_config 等）之外，額外禁止的函式：
     * 只讀事務攔不住它們的副作用
     */
    private static final Set<String> DENY_FUNCTIONS = SetUtils.asSet(
            // 修改會話中的自增 ID：回滾後仍保留在連線上
            "last_insert_id",
            // 會話級的鎖：回滾後仍保留在連線池的連線上
            "get_lock", "release_lock", "release_all_locks",
            "pg_advisory_lock", "pg_advisory_lock_shared", "pg_try_advisory_lock", "pg_try_advisory_lock_shared",
            "pg_advisory_unlock", "pg_advisory_unlock_shared", "pg_advisory_unlock_all",
            // 另開連線執行，不受目前只讀事務約束；dblink_* 由 validateTokens 統一禁止
            "dblink",
            // 字串中的動態 SQL，不經過 Druid 驗證
            "query_to_xml", "query_to_xml_and_xmlschema", "cursor_to_xml",
            // 服務端檔案、管理操作
            "lo_import", "lo_export", "pg_file_write", "pg_file_unlink", "pg_file_rename",
            "pg_terminate_backend", "pg_cancel_backend", "pg_reload_conf");

    private static final WallProvider MYSQL_WALL_PROVIDER = initWallProvider(new MySqlWallProvider());
    private static final WallProvider POSTGRESQL_WALL_PROVIDER = initWallProvider(new PGWallProvider());

    @Resource
    private JdbcTemplate jdbcTemplate;
    @Resource
    private PlatformTransactionManager transactionManager;

    @Override
    public GoViewDataRespVO getDataBySQL(String sql) {
        // 1. dynamic-datasource 本地事務（@DSTransactional）的連線由其代理，無法開啟獨立的只讀事務
        if (StrUtil.isNotEmpty(TransactionContext.getXID())) {
            throw exception(GO_VIEW_SQL_TRANSACTION_NOT_SUPPORTED);
        }

        // 2. 在獨立的只讀事務中執行查詢：不加入外層事務；結束後回滾，由事務管理器復原連線的只讀、自動提交狀態
        // 不設定事務超時：其截止時間會使查詢超時後的 SQL_SELECT_LIMIT 復原語句無法執行；超時由查詢語句自身設定
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transactionTemplate.setReadOnly(true);
        return transactionTemplate.execute(status -> {
            status.setRollbackOnly();
            // 2.1 驗證資料庫型別與 SQL；jdbcTemplate 與事務管理器需為同一資料來源，保證下面的語句都在目前事務的同一連線上執行
            Assert.state(TransactionSynchronizationManager.hasResource(Objects.requireNonNull(jdbcTemplate.getDataSource())),
                    "jdbcTemplate 的資料來源未繫結到目前事務");
            String productName = jdbcTemplate.execute((ConnectionCallback<String>) connection ->
                    connection.getMetaData().getDatabaseProductName());
            DbType dbType = DB_TYPES.get(productName);
            if (dbType == null) {
                throw exception(GO_VIEW_SQL_DB_NOT_SUPPORTED, productName);
            }
            String executeSql = validateSql(sql, dbType);
            // 2.2 由資料庫強制只讀；需要是事務中的第一條語句
            // MySQL、MariaDB 顯式開始事務，避免不訪問表的 SELECT 未開啟事務，留下“下一事務只讀”狀態
            jdbcTemplate.execute(dbType == DbType.mysql ? START_TRANSACTION_READ_ONLY_SQL : SET_TRANSACTION_READ_ONLY_SQL);
            // 2.3 執行查詢；無論如何退出，都復原 SQL_SELECT_LIMIT
            RuntimeException failure = null;
            try {
                SqlRowSet sqlRowSet = jdbcTemplate.execute(executeSql, (PreparedStatementCallback<SqlRowSet>) statement -> {
                    // 在 JdbcTemplate 應用其全域性設定之後設定，只對目前語句生效；多保留一行，用於判斷是否超過最大行數
                    statement.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    statement.setMaxRows(MAX_ROWS + 1);
                    try (ResultSet resultSet = statement.executeQuery()) {
                        return new SqlRowSetResultSetExtractor().extractData(resultSet);
                    }
                });
                return buildRespVO(sqlRowSet);
            } catch (RuntimeException ex) {
                // 記錄查詢的異常，復原失敗時作為 suppressed，保留原始異常
                failure = ex;
                throw ex;
            } finally {
                if (dbType == DbType.mysql) {
                    resetSelectLimit(failure);
                }
            }
        });
    }

    /**
     * 驗證 SQL 為單條只讀 SELECT，返回實際執行的 SQL
     *
     * 1. Druid SQL 防火牆：單條語句，禁止 INTO、寫語句（包括寫入的 CTE）、Druid 預設禁止的系統變數（例如說 @@basedir）
     * 2. 執行 Druid 輸出的 SQL，保證執行的語句與驗證的語句一致；並透過 {@link #validateTokens(String, DbType, Set)} 檢查輸出
     *
     * 注意：這裡無法覆蓋所有資料庫副作用（例如說自定義函式、檢視），寫入由資料庫的只讀事務保證
     *
     * @param sql    SQL
     * @param dbType 資料庫型別
     * @return 實際執行的 SQL
     */
    static String validateSql(String sql, DbType dbType) {
        if (StrUtil.length(sql) > MAX_SQL_LENGTH) {
            throw exception(GO_VIEW_SQL_INVALID, "長度不能超過 " + MAX_SQL_LENGTH);
        }
        WallProvider provider = dbType == DbType.postgresql ? POSTGRESQL_WALL_PROVIDER : MYSQL_WALL_PROVIDER;
        // 1. Druid SQL 防火牆
        WallCheckResult result;
        try {
            result = provider.check(sql);
        } catch (RuntimeException ex) {
            throw exception(GO_VIEW_SQL_INVALID, "僅支援可解析的單條 SELECT 查詢");
        }
        if (CollUtil.isNotEmpty(result.getViolations())) {
            // 截斷提示，避免回顯整段 SQL
            throw exception(GO_VIEW_SQL_INVALID, StrUtil.maxLength(CollUtil.getFirst(result.getViolations()).getMessage(), 100));
        }
        List<SQLStatement> statements = result.getStatementList();
        if (statements.size() != 1 || !(statements.get(0) instanceof SQLSelectStatement)) {
            throw exception(GO_VIEW_SQL_INVALID, "僅支援單條 SELECT 查詢");
        }
        // 2. 執行 Druid 輸出的 SQL，並檢查輸出
        String executeSql = SQLUtils.toSQLString(statements.get(0), dbType);
        validateTokens(executeSql, dbType, provider.getConfig().getDenyFunctions());
        return executeSql;
    }

    /**
     * 使用 Druid 的詞法分析，檢查實際執行的 SQL；字串是單獨的字面量記號，其中的內容不會誤判
     *
     * 1. 註解、提示：Druid 可能在輸出中保留註解；查詢塊上的提示（例如說 MySQL 的可執行註解、SET_VAR 最佳化器提示）不經過防火牆的檢查，卻會原樣輸出
     * 2. 賦值（:=）：MySQL、MariaDB 的使用者變數賦值，回滾後仍保留在連線池的連線上
     * 3. 禁止的函式呼叫（包括整個 dblink_* 系列）：函式名（包括 schema 限定、加引號）後接左括號；防火牆、AST 訪問器會遺漏部分位置，例如說視窗 frame 的起止表示式
     */
    private static void validateTokens(String sql, DbType dbType, Set<String> denyFunctions) {
        Lexer lexer = SQLParserUtils.createLexer(sql, dbType);
        lexer.config(SQLParserFeature.SkipComments, false);
        try {
            String name = null; // 上一個記號的名字：識別符號、關鍵字；字面量為 null
            for (lexer.nextToken(); lexer.token() != Token.EOF; lexer.nextToken()) {
                Token token = lexer.token();
                if (token == Token.HINT || token == Token.MULTI_LINE_COMMENT || token == Token.LINE_COMMENT
                        || token == Token.ERROR) {
                    throw exception(GO_VIEW_SQL_INVALID, "不支援註解與提示");
                }
                if (token == Token.COLONEQ) {
                    throw exception(GO_VIEW_SQL_INVALID, "不支援變數賦值");
                }
                if (token == Token.LPAREN && name != null
                        && (denyFunctions.contains(name) || name.startsWith("dblink_"))) {
                    throw exception(GO_VIEW_SQL_INVALID, "deny function : " + StrUtil.maxLength(name, 64));
                }
                String text = token == Token.IDENTIFIER || token == Token.LITERAL_ALIAS ? lexer.stringVal() : token.name;
                name = text != null ? SQLUtils.normalize(text).toLowerCase(Locale.ROOT) : null;
            }
        } catch (ParserException ex) {
            throw exception(GO_VIEW_SQL_INVALID, "僅支援可解析的單條 SELECT 查詢");
        }
    }

    /**
     * 初始化 SQL 防火牆：保留只讀限制，允許自助查詢中的常量條件等正常寫法，並關閉 SQL 快取
     *
     * @param provider 對應資料庫的 SQL 防火牆
     * @return 初始化後的 SQL 防火牆
     */
    private static WallProvider initWallProvider(WallProvider provider) {
        WallConfig config = provider.getConfig();
        // 只讀：禁止 SELECT INTO、提示，以及寫入的 CTE 中巢狀的寫語句；多語句，Druid 預設已禁止
        // 注意：防火牆不訪問查詢塊上的提示，由 validateSql 檢查 Druid 的輸出
        config.setSelectIntoAllow(false);
        config.setHintAllow(false);
        config.setInsertAllow(false);
        config.setUpdateAllow(false);
        config.setDeleteAllow(false);
        config.setMergeAllow(false);
        config.setReplaceAllow(false);
        // 關閉防 SQL 注入的啟發式檢查：SQL 由有許可權的使用者直接編寫，WHERE 1 = 1、常量 UNION、LIMIT 0 等是正常寫法
        config.setSelectWhereAlwayTrueCheck(false);
        config.setSelectHavingAlwayTrueCheck(false);
        config.setConditionAndAlwayFalseAllow(true);
        config.setConditionDoubleConstAllow(true);
        config.setCaseConditionConstAllow(true);
        config.setSelectUnionCheck(false);
        config.setSelectMinusCheck(false);
        config.setSelectExceptCheck(false);
        config.setSelectIntersectCheck(false);
        config.setLimitZeroAllow(true);
        // 關閉系統庫、系統表的檢查：Druid 對頂層 FROM 系統庫（例如說 information_schema）的查詢放行，並清空已發現的違規（例如說 INTO）；
        // 讀取後設資料也是讀操作，範圍取決於資料庫帳號的許可權
        config.setSchemaCheck(false);
        config.setTableCheck(false);
        config.getDenyTables().clear();
        config.getDenyFunctions().addAll(DENY_FUNCTIONS);
        // 關閉白名單、黑名單快取：命中快取時不返回解析後的語句；也避免快取任意 SQL
        provider.setWhiteListEnable(false);
        provider.setBlackListEnable(false);
        return provider;
    }

    /**
     * MySQL、MariaDB 復原 SQL_SELECT_LIMIT
     *
     * @param failure 查詢的 RuntimeException：存在時，復原的異常作為其 suppressed，保留原始異常；
     *                不存在時（查詢成功，或以 Error 退出），丟擲復原的異常
     */
    private void resetSelectLimit(RuntimeException failure) {
        try {
            jdbcTemplate.execute((StatementCallback<Boolean>) statement -> {
                // 只對目前語句設定超時
                statement.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                return statement.execute(RESET_SELECT_LIMIT_SQL);
            });
        } catch (RuntimeException ex) {
            if (failure == null) {
                throw ex;
            }
            failure.addSuppressed(ex);
        }
    }

    /**
     * 將查詢結果轉換為 GoView 資料，超過最大行數時返回業務異常
     *
     * @param sqlRowSet 查詢結果
     * @return GoView 資料
     */
    private static GoViewDataRespVO buildRespVO(SqlRowSet sqlRowSet) {
        GoViewDataRespVO respVO = new GoViewDataRespVO();
        // 1. 解析後設資料
        SqlRowSetMetaData metaData = sqlRowSet.getMetaData();
        String[] columnNames = metaData.getColumnNames();
        respVO.setDimensions(Arrays.asList(columnNames));
        // 2. 解析資料明細
        respVO.setSource(new LinkedList<>()); // 由於資料量不確認，使用 LinkedList 雖然記憶體佔用大一點，但是不存在擴容複製的問題
        while (sqlRowSet.next()) {
            if (respVO.getSource().size() >= MAX_ROWS) {
                throw exception(GO_VIEW_SQL_ROWS_EXCEED, MAX_ROWS);
            }
            Map<String, Object> data = Maps.newHashMapWithExpectedSize(columnNames.length);
            for (String columnName : columnNames) {
                data.put(columnName, sqlRowSet.getObject(columnName));
            }
            respVO.getSource().add(data);
        }
        return respVO;
    }

}
