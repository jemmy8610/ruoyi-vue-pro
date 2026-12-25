package cn.iocoder.yudao.framework.mybatis.core.interceptor;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.common.util.object.ObjectUtils;
import cn.iocoder.yudao.framework.mybatis.core.enums.DbTypeEnum;
import cn.iocoder.yudao.framework.mybatis.core.injector.SelectForUpdateMethod;
import cn.iocoder.yudao.framework.mybatis.core.util.JdbcUtils;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.toolkit.PluginUtils;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.parser.CCJSqlParserConstants;
import net.sf.jsqlparser.parser.Token;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.ForMode;
import net.sf.jsqlparser.statement.select.Limit;
import net.sf.jsqlparser.statement.select.PlainSelect;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.mapping.SqlSource;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * 鎖定讀的攔截器，需要位於攔截器鏈的末尾：在 prepare 階段處理，此時租戶、資料許可權、分頁等外掛已完成 SQL 改寫
 *
 * 只處理 SqlSource 為 {@link SelectForUpdateMethod.LockSqlSource} 的內建查詢，其它 SQL 不做任何處理：
 * 1. 在實際執行的連線上驗證事務：要求非自動提交；Oracle 首行鎖定的主鍵查詢（{@link SelectForUpdateMethod.Kind#FIRST_IDS}）
 *    還要求隔離層級為 READ COMMITTED，其它隔離層級下，鎖定後的重新讀取可能讀不到其它事務已提交的記錄
 * 2. SQL Server 不支援 FOR UPDATE、LIMIT：將末尾的 FOR UPDATE 改寫為基表的 WITH (UPDLOCK, ROWLOCK)，首行的 LIMIT 1 改寫為 TOP (1)；
 *    只按 SQL 的 token 修改，字串中的 for update 不會被改寫；僅支援單表，不支援時直接報錯，不會退化為不加鎖的 SQL
 * 3. Oracle 不支援 LIMIT 1 FOR UPDATE：首行加鎖查詢（{@link SelectForUpdateMethod.Kind#LOCK_FIRST}）直接報錯，
 *    正常情況下 BaseMapperX 已按資料庫型別改為多次查詢
 *
 * @author 芋道原始碼
 */
public class ForUpdateInnerInterceptor implements InnerInterceptor {

    /**
     * SQL Server 的行鎖提示：UPDLOCK 持有更新鎖到事務結束，與 FOR UPDATE 一樣阻塞其它事務的加鎖讀與修改；ROWLOCK 儘量使用行鎖
     */
    static final String SQL_SERVER_LOCK_HINTS = " WITH (UPDLOCK, ROWLOCK)";
    /**
     * SQL Server 的首行限制，替代 LIMIT 1
     */
    static final String SQL_SERVER_TOP_ONE = " TOP (1)";

    @Override
    public void beforePrepare(StatementHandler sh, Connection connection, Integer transactionTimeout) {
        PluginUtils.MPStatementHandler mpSh = PluginUtils.mpStatementHandler(sh);
        SqlSource sqlSource = mpSh.mappedStatement().getSqlSource();
        if (!(sqlSource instanceof SelectForUpdateMethod.LockSqlSource)) {
            return;
        }
        SelectForUpdateMethod.Kind kind = ((SelectForUpdateMethod.LockSqlSource) sqlSource).getKind();
        // 1. 驗證實際連線的事務
        checkTransaction(connection, kind);
        // 2. 按實際連線的資料庫型別處理：首行主鍵查詢不加鎖，無需改寫
        if (kind == SelectForUpdateMethod.Kind.FIRST_IDS) {
            return;
        }
        DbType dbType = getDbType(connection);
        if (JdbcUtils.isSQLServer(dbType)) {
            PluginUtils.MPBoundSql mpBoundSql = mpSh.mPBoundSql();
            mpBoundSql.sql(rewriteForSqlServer(mpBoundSql.sql(), kind == SelectForUpdateMethod.Kind.LOCK_FIRST));
            return;
        }
        if (kind == SelectForUpdateMethod.Kind.LOCK_FIRST && ObjectUtils.equalsAny(dbType, DbType.ORACLE, DbType.ORACLE_12C)) {
            throw new IllegalStateException("Oracle 不支援 LIMIT 1 FOR UPDATE，首行鎖定需要使用多次查詢");
        }
    }

    /**
     * 驗證連線在事務中；首行主鍵查詢還要求隔離層級為 READ COMMITTED
     *
     * @param connection 實際執行的連線
     * @param kind       內建查詢的型別
     */
    static void checkTransaction(Connection connection, SelectForUpdateMethod.Kind kind) {
        try {
            if (connection.getAutoCommit()) {
                throw new IllegalStateException("鎖定讀需要在事務中執行，目前連線為自動提交");
            }
            if (kind != SelectForUpdateMethod.Kind.FIRST_IDS) {
                return;
            }
            int isolation = connection.getTransactionIsolation();
            if (isolation != Connection.TRANSACTION_READ_COMMITTED) {
                throw new IllegalStateException("首行鎖定要求事務隔離層級為 READ COMMITTED，目前為：" + isolation);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("取得連線的事務狀態失敗", e);
        }
    }

    private static DbType getDbType(Connection connection) {
        try {
            return DbTypeEnum.find(connection.getMetaData().getDatabaseProductName());
        } catch (SQLException e) {
            throw new IllegalStateException("取得資料庫型別失敗", e);
        }
    }

    /**
     * 將單表 SELECT 末尾的 FOR UPDATE 改寫為表的 WITH (UPDLOCK, ROWLOCK)；首行時將 LIMIT 1 改寫為 TOP (1)
     *
     * @param sql   SQL
     * @param first 是否為首行加鎖查詢
     * @return 改寫後的 SQL
     */
    static String rewriteForSqlServer(String sql, boolean first) {
        Statement statement;
        try {
            statement = SqlTokenUtils.parse(sql);
        } catch (JSQLParserException e) {
            throw new IllegalStateException("解析行鎖 SQL 失敗：" + sql, e);
        }
        // 驗證：僅支援單表、無修飾的 FOR UPDATE
        if (!(statement instanceof PlainSelect)) {
            throw unsupported("僅支援單個 SELECT", sql);
        }
        PlainSelect plainSelect = (PlainSelect) statement;
        if (plainSelect.getForMode() != ForMode.UPDATE || plainSelect.getForUpdateTable() != null
                || plainSelect.getWait() != null || plainSelect.isNoWait() || plainSelect.isSkipLocked()) {
            throw unsupported("僅支援 FOR UPDATE，不支援 OF、WAIT、NOWAIT、SKIP LOCKED 等", sql);
        }
        if (CollUtil.isNotEmpty(plainSelect.getWithItemsList())) {
            throw unsupported("不支援 WITH", sql);
        }
        if (!(plainSelect.getFromItem() instanceof Table) || CollUtil.isNotEmpty(plainSelect.getJoins())) {
            throw unsupported("僅支援單表", sql);
        }
        Table table = (Table) plainSelect.getFromItem();
        if (table.getSqlServerHints() != null || table.getIndexHint() != null || table.getSampleClause() != null
                || table.getPivot() != null || table.getUnPivot() != null) {
            throw unsupported("表已有提示等修飾", sql);
        }
        if (plainSelect.getTop() != null || plainSelect.getOffset() != null || plainSelect.getFetch() != null) {
            throw unsupported("不支援 TOP、OFFSET、FETCH", sql);
        }
        Limit limit = plainSelect.getLimit();
        if (first ? !isLimitOne(limit) || plainSelect.getDistinct() != null : limit != null) {
            throw unsupported(first ? "首行僅支援 LIMIT 1，且不支援 DISTINCT" : "不支援 LIMIT", sql);
        }
        // getASTNode() 的返回型別：JSqlParser 4.9 為 SimpleNode，5.4 為 Node，二者都有 jjtGetFirstToken、jjtGetLastToken；
        // 不宣告節點型別，只鏈式取得 token，同一份原始碼可分別按 4.9、5.4 編譯
        // DONE @AI：這裡要注意，jdk8 用的 jsqlparser 4.9 ；因為 jsqlparser 5.4 要 jdk17 了；；；
        // 處理：去掉 Node / SimpleNode 的 import 與變數型別，改為 getASTNode().jjtGetXxxToken() 的鏈式訪問，4.9、5.4 均可編譯；
        // 實際 5.4 的最低版本為 Java 11（不是 17），4.9 為 Java 8。僅指本類，Oracle JSON_TABLE 等片段在 4.9 下的解析不在此列
        Token tableLastToken = table.getASTNode() != null ? table.getASTNode().jjtGetLastToken() : null;
        if (tableLastToken == null) {
            throw unsupported("無法定位表", sql);
        }

        // 末尾的 FOR UPDATE：表之後的 token 中，最後兩個（不含分號）
        List<Token> tokens = new ArrayList<>();
        for (Token token = tableLastToken.next; token != null && token.kind != CCJSqlParserConstants.EOF;
             token = token.next) {
            tokens.add(token);
        }
        while (!tokens.isEmpty() && tokens.get(tokens.size() - 1).kind == CCJSqlParserConstants.ST_SEMICOLON) {
            tokens.remove(tokens.size() - 1);
        }
        if (tokens.size() < 2 || tokens.get(tokens.size() - 2).kind != CCJSqlParserConstants.K_FOR
                || tokens.get(tokens.size() - 1).kind != CCJSqlParserConstants.K_UPDATE) {
            throw unsupported("FOR UPDATE 不在末尾", sql);
        }

        // 刪除 FOR UPDATE，在表（含別名）之後增加提示
        int[] lineStarts = SqlTokenUtils.lineStarts(sql);
        Token forToken = tokens.get(tokens.size() - 2);
        Token updateToken = tokens.get(tokens.size() - 1);
        int tableEnd = SqlTokenUtils.end(sql, lineStarts, tableLastToken);
        List<SqlTokenUtils.Patch> patches = new ArrayList<>();
        patches.add(new SqlTokenUtils.Patch(SqlTokenUtils.begin(sql, lineStarts, forToken),
                SqlTokenUtils.end(sql, lineStarts, updateToken), ""));
        patches.add(new SqlTokenUtils.Patch(tableEnd, tableEnd, SQL_SERVER_LOCK_HINTS));
        // 首行：刪除 LIMIT 1，在 SELECT 之後增加 TOP (1)
        if (first) {
            Token selectToken = plainSelect.getASTNode() != null ? plainSelect.getASTNode().jjtGetFirstToken() : null;
            Token limitFirstToken = limit.getASTNode() != null ? limit.getASTNode().jjtGetFirstToken() : null;
            Token limitLastToken = limit.getASTNode() != null ? limit.getASTNode().jjtGetLastToken() : null;
            if (selectToken == null || limitFirstToken == null || limitLastToken == null
                    || selectToken.kind != CCJSqlParserConstants.K_SELECT) {
                throw unsupported("無法定位 SELECT、LIMIT", sql);
            }
            int selectEnd = SqlTokenUtils.end(sql, lineStarts, selectToken);
            patches.add(new SqlTokenUtils.Patch(selectEnd, selectEnd, SQL_SERVER_TOP_ONE));
            patches.add(new SqlTokenUtils.Patch(SqlTokenUtils.begin(sql, lineStarts, limitFirstToken),
                    SqlTokenUtils.end(sql, lineStarts, limitLastToken), ""));
        }
        return SqlTokenUtils.apply(sql, patches);
    }

    /**
     * 是否為不帶 OFFSET、行數為常量 1 的 LIMIT
     */
    private static boolean isLimitOne(Limit limit) {
        if (limit == null || limit.getOffset() != null) {
            return false;
        }
        Expression rowCount = limit.getRowCount();
        return rowCount instanceof LongValue && ((LongValue) rowCount).getValue() == 1L;
    }

    private static IllegalStateException unsupported(String reason, String sql) {
        return new IllegalStateException("SQL Server 不支援的行鎖查詢（" + reason + "）：" + sql);
    }

}
