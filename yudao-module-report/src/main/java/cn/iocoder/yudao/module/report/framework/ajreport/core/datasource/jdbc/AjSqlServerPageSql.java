package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc;

import com.alibaba.druid.DbType;
import com.alibaba.druid.sql.SQLUtils;
import com.alibaba.druid.sql.ast.SQLExpr;
import com.alibaba.druid.sql.ast.SQLName;
import com.alibaba.druid.sql.ast.SQLOrderBy;
import com.alibaba.druid.sql.ast.SQLOrderingSpecification;
import com.alibaba.druid.sql.ast.SQLStatement;
import com.alibaba.druid.sql.ast.expr.SQLAllColumnExpr;
import com.alibaba.druid.sql.ast.expr.SQLIdentifierExpr;
import com.alibaba.druid.sql.ast.expr.SQLIntegerExpr;
import com.alibaba.druid.sql.ast.expr.SQLPropertyExpr;
import com.alibaba.druid.sql.ast.expr.SQLVariantRefExpr;
import com.alibaba.druid.sql.ast.statement.SQLDDLStatement;
import com.alibaba.druid.sql.ast.statement.SQLDeleteStatement;
import com.alibaba.druid.sql.ast.statement.SQLExprTableSource;
import com.alibaba.druid.sql.ast.statement.SQLInsertStatement;
import com.alibaba.druid.sql.ast.statement.SQLJoinTableSource;
import com.alibaba.druid.sql.ast.statement.SQLMergeStatement;
import com.alibaba.druid.sql.ast.statement.SQLSelect;
import com.alibaba.druid.sql.ast.statement.SQLSelectItem;
import com.alibaba.druid.sql.ast.statement.SQLSelectOrderByItem;
import com.alibaba.druid.sql.ast.statement.SQLSelectQuery;
import com.alibaba.druid.sql.ast.statement.SQLSelectQueryBlock;
import com.alibaba.druid.sql.ast.statement.SQLSelectStatement;
import com.alibaba.druid.sql.ast.statement.SQLTableSource;
import com.alibaba.druid.sql.ast.statement.SQLTruncateStatement;
import com.alibaba.druid.sql.ast.statement.SQLUnionQuery;
import com.alibaba.druid.sql.ast.statement.SQLUpdateStatement;
import com.alibaba.druid.sql.dialect.sqlserver.ast.SQLServerSelectQueryBlock;
import com.alibaba.druid.sql.parser.Lexer;
import com.alibaba.druid.sql.parser.SQLParserUtils;
import com.alibaba.druid.sql.parser.Token;
import com.alibaba.druid.sql.visitor.SQLASTVisitorAdapter;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/**
 * SQL Server 分頁（上游 !97）對繫結好的 SQL 的結構判斷：用 Druid 按 SQL Server 方言解析（同 WallFilter 的解析器），
 * 只讀 AST 和詞法位置，不用它重新生成 SQL。改寫只在原文上刪掉末尾分號、在 CTE 與主查詢之間切開，
 * 其餘位元組（含註解）與 ? 的個數、順序不變，繫結值照舊
 *
 * 1. 只處理 Druid 能解析成單條 SELECT 的 SQL（含 UNION、CTE）；解析不了、多條語句或不是 SELECT 時 {@link #parse} 返回 null，
 *    由呼叫方按原 SQL 分頁，交給 WallFilter、資料庫報錯（WallFilter 同樣拒絕 Druid 解析不了的 SQL）
 * 2. 頂層 ORDER BY：AST 裡最外層查詢（含 UNION）的排序；子查詢、開窗函式、字串、註解、識別符號裡的不算
 * 3. 末尾分號：已確認是單條語句時，最後一個 token 是分號就去掉這一個字元，之後的註解保留
 * 4. CTE：WITH 子句之後第一個括號外的 SELECT 是主查詢的開頭；主查詢以括號開頭時不拆，返回 null
 * 5. 已限定行數：主查詢頂層的 TOP（含 TOP (?)、PERCENT），或已自帶的 OFFSET FETCH（含 UNION 的）。SQL Server 不允許 TOP 與 OFFSET
 *    在同一層（錯誤 10741），也不能再追加一個 OFFSET，由呼叫方包一層派生表分頁；外層的排序由頂層 ORDER BY 換成結果裡的列，
 *    見 {@link #outerOrderBy}。UNION 分支裡的 TOP 不算（分支是各自的查詢）；TOP … WITH TIES 等 Druid 解析不了的寫法同 1
 * 6. 名稱的大小寫：預設只認寫法完全相同的（大小寫敏感的庫裡，僅大小寫不同的可能是另一列）；呼叫方查明庫的排序規則不區分大小寫時，
 *    按 {@link #parse(String, boolean)} 忽略大小寫對應，同 SQL Server 自身的解析（上游跟進 UP-F16）
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public class AjSqlServerPageSql {

    /**
     * SELECT 關鍵字的長度：詞法器的 {@link Lexer#pos()} 是 token 的結束位置
     */
    private static final int SELECT_LENGTH = "select".length();

    /**
     * CTE 的 WITH 子句，到主查詢的 SELECT 之前（含其間的空白、註解）；沒有 CTE 時為空串
     */
    private final String with;
    /**
     * 主查詢：WITH 子句之後的部分，已去掉末尾分號
     */
    private final String query;
    /**
     * 是否有頂層 ORDER BY
     */
    private final boolean ordered;
    /**
     * 是否已限定行數：頂層 TOP，或已自帶 OFFSET FETCH
     */
    private final boolean limited;
    /**
     * 已限定行數時，外層派生表的排序（ORDER BY 之後的部分）：頂層 ORDER BY 的每一項換成結果裡的列，方向不變——
     * 序號原樣（外層 SELECT * 的列順序相同），其餘按結果的列名加方括號；
     * 有換不成結果列的項（不在結果裡的表示式、COLLATE 等）時為 null。沒有限定行數時為 null
     */
    private final String outerOrderBy;

    /**
     * 解析：名稱按大小寫敏感對應
     *
     * @param sql 繫結好的 SQL，引數已是 ?
     * @return 結構；不是 Druid 能解析的單條 SELECT 時為 null
     */
    public static AjSqlServerPageSql parse(String sql) {
        return parse(sql, false);
    }

    /**
     * 是否為修改資料或結構的單條語句：INSERT、UPDATE、DELETE、MERGE、TRUNCATE、CREATE / ALTER / DROP 等 DDL，以及 SELECT … INTO 建表
     *
     * SQL Server 驅動的 executeQuery 先在庫裡執行完語句，再報「The statement did not return a result set.」，
     * 預設自動提交時修改已經生效（上游 I93S4B），呼叫方據此在執行前拒絕。只認 Druid 能解析的單條語句；
     * 解析不了、多條語句、EXEC 儲存過程等返回 false，照舊交給 WallFilter、資料庫
     *
     * @param sql 繫結好的 SQL，引數已是 ?
     * @return 是否修改資料或結構
     */
    public static boolean isModify(String sql) {
        SQLStatement statement;
        try {
            statement = SQLUtils.parseSingleStatement(sql, DbType.sqlserver);
        } catch (RuntimeException ex) { // ParserException 等：語法不支援、多條語句
            return false;
        }
        if (statement instanceof SQLSelectStatement) {
            return hasInto(((SQLSelectStatement) statement).getSelect().getQuery());
        }
        return statement instanceof SQLInsertStatement || statement instanceof SQLUpdateStatement
                || statement instanceof SQLDeleteStatement || statement instanceof SQLMergeStatement
                || statement instanceof SQLTruncateStatement || statement instanceof SQLDDLStatement;
    }

    /**
     * 查詢是否帶 INTO（建表）：集合查詢（UNION、UNION ALL、EXCEPT、INTERSECT，可巢狀）的 INTO 在 Druid 裡留在分支上，逐個分支查
     */
    private static boolean hasInto(SQLSelectQuery query) {
        if (query instanceof SQLSelectQueryBlock) {
            return ((SQLSelectQueryBlock) query).getInto() != null;
        }
        if (query instanceof SQLUnionQuery) {
            for (SQLSelectQuery relation : ((SQLUnionQuery) query).getRelations()) {
                if (hasInto(relation)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 解析
     *
     * @param sql             繫結好的 SQL，引數已是 ?
     * @param caseInsensitive 庫的排序規則是否不區分大小寫：是時排序項與結果列、原列名、來源的名稱忽略大小寫對應
     * @return 結構；不是 Druid 能解析的單條 SELECT 時為 null
     */
    public static AjSqlServerPageSql parse(String sql, boolean caseInsensitive) {
        // 1. 解析成 AST：單條 SELECT
        SQLStatement statement;
        try {
            statement = SQLUtils.parseSingleStatement(sql, DbType.sqlserver);
        } catch (RuntimeException ex) { // ParserException 等：語法不支援、多條語句
            return null;
        }
        if (!(statement instanceof SQLSelectStatement)) {
            return null;
        }
        SQLSelect select = ((SQLSelectStatement) statement).getSelect();
        SQLSelectQuery query = select.getQuery();
        boolean ordered = select.getOrderBy() != null
                || (query instanceof SQLSelectQueryBlock && ((SQLSelectQueryBlock) query).getOrderBy() != null)
                || (query instanceof SQLUnionQuery && ((SQLUnionQuery) query).getOrderBy() != null);
        // 1.2 已限定行數（頂層 TOP、OFFSET FETCH）時，外層派生表的排序
        boolean limited = isLimited(select);
        SQLOrderBy orderBy = select.getOrderBy() != null ? select.getOrderBy()
                : query instanceof SQLSelectQueryBlock ? ((SQLSelectQueryBlock) query).getOrderBy()
                : query instanceof SQLUnionQuery ? ((SQLUnionQuery) query).getOrderBy() : null;
        String outerOrderBy = limited && orderBy != null ? buildOuterOrderBy(orderBy, getFirstBlock(query), caseInsensitive) : null;

        // 2. 詞法位置：括號、方括號外 WITH 之後的第一個 SELECT；最後一個 token 是否分號（註解不是 token）
        boolean cte = select.getWithSubQuery() != null;
        int queryStart = cte ? -1 : 0;
        int semicolon = -1;
        int depth = 0;
        Lexer lexer = SQLParserUtils.createLexer(sql, DbType.sqlserver);
        for (lexer.nextToken(); lexer.token() != Token.EOF; lexer.nextToken()) {
            Token token = lexer.token();
            semicolon = token == Token.SEMI ? lexer.pos() - 1 : -1;
            if (token == Token.LPAREN || token == Token.LBRACKET) {
                depth++;
            } else if (token == Token.RPAREN || token == Token.RBRACKET) {
                depth--;
            } else if (queryStart < 0 && depth == 0 && token == Token.SELECT) {
                queryStart = lexer.pos() - SELECT_LENGTH;
            }
        }
        // 非 CTE 的主查詢即整條 SQL（可有前導空白、註解），AST 已確定；CTE 才驗證切分位置是 SELECT
        if (queryStart < 0 || (cte && !sql.regionMatches(true, queryStart, "select", 0, SELECT_LENGTH))) {
            return null;
        }
        String text = semicolon >= 0 && sql.charAt(semicolon) == ';'
                ? sql.substring(0, semicolon) + sql.substring(semicolon + 1) : sql;
        return new AjSqlServerPageSql(text.substring(0, queryStart), text.substring(queryStart), ordered, limited, outerOrderBy);
    }

    /**
     * 是否已限定行數：頂層查詢塊的 TOP，或主查詢（含 UNION）已自帶的 OFFSET FETCH
     */
    private static boolean isLimited(SQLSelect select) {
        SQLSelectQuery query = select.getQuery();
        if (select.getLimit() != null || select.getOffset() != null || select.getRowCount() != null) {
            return true;
        }
        if (query instanceof SQLServerSelectQueryBlock && ((SQLServerSelectQueryBlock) query).getTop() != null) {
            return true;
        }
        if (query instanceof SQLSelectQueryBlock) {
            return ((SQLSelectQueryBlock) query).getLimit() != null;
        }
        return query instanceof SQLUnionQuery && ((SQLUnionQuery) query).getLimit() != null;
    }

    /**
     * 第一個查詢塊：UNION 的結果列名取自第一個分支
     */
    private static SQLSelectQueryBlock getFirstBlock(SQLSelectQuery query) {
        while (query instanceof SQLUnionQuery) {
            query = ((SQLUnionQuery) query).getLeft();
        }
        return query instanceof SQLSelectQueryBlock ? (SQLSelectQueryBlock) query : null;
    }

    /**
     * 外層派生表的排序：頂層 ORDER BY 的每一項換成結果裡的列，見 {@link #outerOrderBy}
     *
     * @return 排序；有換不成結果列的項時為 null
     */
    private static String buildOuterOrderBy(SQLOrderBy orderBy, SQLSelectQueryBlock block, boolean caseInsensitive) {
        if (block == null) {
            return null;
        }
        List<String> items = new ArrayList<>();
        for (SQLSelectOrderByItem item : orderBy.getItems()) {
            if (item.getCollate() != null) {
                return null;
            }
            String column = item.getExpr() instanceof SQLIntegerExpr ? item.getExpr().toString()
                    : findColumn(item.getExpr(), block, caseInsensitive);
            if (column == null) {
                return null;
            }
            items.add(item.getType() == SQLOrderingSpecification.DESC ? column + " DESC" : column);
        }
        return String.join(", ", items);
    }

    /**
     * 排序項對應的結果列，同 SQL Server 解析 ORDER BY 的先後。不知道表結構；名稱（結果列名、原列名、來源）預設只認寫法完全相同的，
     * 不把僅大小寫不同的已投影列猜成要排的列（大小寫敏感的庫裡可能是另一列，如未投影的 [id]）；
     * caseInsensitive 為 true（呼叫方查明庫不區分大小寫）時名稱忽略大小寫對應，結果列按投影裡的寫法。表示式始終按寫法完全相同：
     * 1. 有來源限定（t.列名）時只按來源對應，見 {@link #findQualifiedColumn}，同名的投影別名不搶先
     * 2. 名稱與某個選擇項的結果列名（別名，或列名）完全相同：沒有來源限定的名稱，SQL Server 優先按投影別名解析
     * 3. 選擇項有 *（含 t.*）時，名稱按原樣當作結果列名，由資料庫按自身的大小寫規則解析；不存在時由資料庫報錯
     * 4. 名稱是某個選擇項的原列名：沒有來源限定的列（id AS x）；FROM 只有一個來源、且不在 UNION 裡時，也認該來源限定的列（t.id AS x）。
     *    大小寫敏感對應時，有僅大小寫不同的結果列名（大小寫不敏感的庫按投影別名解析），不確定，返回 null
     * 5. 與某個選擇項的表示式相同，如 ORDER BY qty * price 對應 qty * price AS amount，見 {@link #findExprColumn}
     * 對不上時返回 null，由呼叫方提示寫成投影裡同樣大小寫的別名或序號
     *
     * @return 方括號括起的列名；找不到時為 null
     */
    private static String findColumn(SQLExpr expr, SQLSelectQueryBlock block, boolean caseInsensitive) {
        if (expr instanceof SQLPropertyExpr) {
            return findQualifiedColumn((SQLPropertyExpr) expr, block, caseInsensitive);
        }
        if (expr instanceof SQLAllColumnExpr) {
            return null;
        }
        if (!(expr instanceof SQLName)) {
            return findExprColumn(expr, block.getSelectList());
        }
        String name = unquote(((SQLName) expr).getSimpleName());
        // 各選擇項的結果列名、原列名（不是列時為 null）
        List<SQLSelectItem> selectList = block.getSelectList();
        String source = block.getParent() instanceof SQLUnionQuery ? null : getSingleSource(block.getFrom());
        List<String> columns = new ArrayList<>();
        List<String> names = new ArrayList<>();
        boolean allColumns = false;
        boolean caseColumn = false;
        for (SQLSelectItem item : selectList) {
            SQLExpr itemExpr = item.getExpr();
            String column = getColumnName(item);
            columns.add(column);
            allColumns |= isAllColumns(itemExpr);
            caseColumn |= name.equalsIgnoreCase(column);
            String itemName = null;
            if (itemExpr instanceof SQLIdentifierExpr) {
                itemName = unquote(((SQLIdentifierExpr) itemExpr).getName());
            } else if (source != null && itemExpr instanceof SQLPropertyExpr && !isAllColumns(itemExpr)
                    && same(source, getOwnerName(((SQLPropertyExpr) itemExpr).getOwner()), caseInsensitive)) {
                itemName = unquote(((SQLPropertyExpr) itemExpr).getName());
            }
            names.add(itemName);
        }
        // 1. 結果列名（同名）
        int column = indexOf(columns, name, caseInsensitive);
        if (column >= 0) {
            return quote(columns.get(column));
        }
        // 2. *
        if (allColumns) {
            return quote(name);
        }
        // 3. 原列名（同名）；大小寫敏感對應時，有僅大小寫不同的結果列名時不確定
        int origin = indexOf(names, name, caseInsensitive);
        return origin >= 0 && (caseInsensitive || !caseColumn) ? quote(columns.get(origin)) : null;
    }

    /**
     * 名稱在列表裡的位置：按大小寫敏感或忽略大小寫對應；列表裡的 null 不對應
     */
    private static int indexOf(List<String> list, String name, boolean caseInsensitive) {
        for (int i = 0; i < list.size(); i++) {
            if (same(list.get(i), name, caseInsensitive)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 兩個名稱是否相同：按大小寫敏感或忽略大小寫；null 不與任何名稱相同
     */
    private static boolean same(String a, String b, boolean caseInsensitive) {
        return a != null && b != null && (caseInsensitive ? a.equalsIgnoreCase(b) : a.equals(b));
    }

    /**
     * 計算表示式的排序項對應的結果列：寫法完全相同（含識別符號大小寫）的第一個選擇項。
     * 含 ? 等變數時，寫法相同、繫結的值也可能不同（如 id * ? 與 id * ?），不比較，返回 null
     *
     * @return 方括號括起的列名；找不到時為 null
     */
    private static String findExprColumn(SQLExpr expr, List<SQLSelectItem> selectList) {
        if (hasVariable(expr)) {
            return null;
        }
        String sql = SQLUtils.toSQLString(expr, DbType.sqlserver);
        for (SQLSelectItem item : selectList) {
            String column = getColumnName(item);
            if (column != null && !hasVariable(item.getExpr())
                    && sql.equals(SQLUtils.toSQLString(item.getExpr(), DbType.sqlserver))) {
                return quote(column);
            }
        }
        return null;
    }

    /**
     * 有來源限定的排序項（t.列名）對應的結果列：只認確定來自該來源的選擇項，按選擇項的先後
     * 1. 同一來源、同名的列，如 t.id AS actual_id；同名的投影別名（如 -t.id AS id）不算
     * 2. FROM 只有一個來源、且就是 t 時，沒有來源限定的同名列（id、id AS x）
     * 3. t.* 或不帶來源的 *：列名按原樣當作結果列名；不存在、重名時由資料庫報錯
     * 其餘（如 t.x 沒有投影、只有 s.x）不按同名猜測，返回 null。列名、來源的大小寫同 {@link #findColumn}
     *
     * @return 方括號括起的列名；找不到時為 null
     */
    private static String findQualifiedColumn(SQLPropertyExpr expr, SQLSelectQueryBlock block, boolean caseInsensitive) {
        String owner = getOwnerName(expr.getOwner());
        String name = unquote(expr.getName());
        boolean singleSource = same(owner, getSingleSource(block.getFrom()), caseInsensitive);
        boolean allColumns = false;
        for (SQLSelectItem item : block.getSelectList()) {
            SQLExpr itemExpr = item.getExpr();
            if (isAllColumns(itemExpr)) {
                SQLExpr itemOwner = itemExpr instanceof SQLAllColumnExpr ? ((SQLAllColumnExpr) itemExpr).getOwner()
                        : ((SQLPropertyExpr) itemExpr).getOwner();
                allColumns |= itemOwner == null || same(owner, getOwnerName(itemOwner), caseInsensitive);
            } else if (itemExpr instanceof SQLPropertyExpr) {
                SQLPropertyExpr property = (SQLPropertyExpr) itemExpr;
                if (same(owner, getOwnerName(property.getOwner()), caseInsensitive)
                        && same(name, unquote(property.getName()), caseInsensitive)) {
                    return quote(getColumnName(item));
                }
            } else if (singleSource && itemExpr instanceof SQLIdentifierExpr
                    && same(name, unquote(((SQLIdentifierExpr) itemExpr).getName()), caseInsensitive)) {
                return quote(getColumnName(item));
            }
        }
        return allColumns ? quote(name) : null;
    }

    /**
     * 來源名：t、[t] 為 t，dbo.t 取最後一段 t
     */
    private static String getOwnerName(SQLExpr owner) {
        return owner instanceof SQLName ? unquote(((SQLName) owner).getSimpleName()) : String.valueOf(owner);
    }

    /**
     * FROM 只有一個來源時，它的名稱：別名，沒有別名時為表名（最後一段）；其餘（JOIN、沒有 FROM 等）為 null
     */
    private static String getSingleSource(SQLTableSource from) {
        if (from == null || from instanceof SQLJoinTableSource) {
            return null;
        }
        if (from.getAlias() != null) {
            return unquote(from.getAlias());
        }
        return from instanceof SQLExprTableSource && ((SQLExprTableSource) from).getExpr() instanceof SQLName
                ? unquote(((SQLName) ((SQLExprTableSource) from).getExpr()).getSimpleName()) : null;
    }

    /**
     * 是否 * 或 t.*
     */
    private static boolean isAllColumns(SQLExpr expr) {
        return expr instanceof SQLAllColumnExpr
                || (expr instanceof SQLPropertyExpr && "*".equals(((SQLPropertyExpr) expr).getName()));
    }

    /**
     * 是否含 ? 等變數
     */
    private static boolean hasVariable(SQLExpr expr) {
        final boolean[] found = {false};
        expr.accept(new SQLASTVisitorAdapter() {

            @Override
            public boolean visit(SQLVariantRefExpr x) {
                found[0] = true;
                return false;
            }

        });
        return found[0];
    }

    /**
     * 選擇項的結果列名：別名，或列名（含 t.列名）；計算表示式沒有別名、* 時為 null
     */
    private static String getColumnName(SQLSelectItem item) {
        if (item.getAlias() != null) {
            return unquote(item.getAlias());
        }
        SQLExpr expr = item.getExpr();
        if (!(expr instanceof SQLName) || expr instanceof SQLAllColumnExpr) {
            return null;
        }
        String name = unquote(((SQLName) expr).getSimpleName());
        return "*".equals(name) ? null : name;
    }

    /**
     * 去掉識別符號、別名的引號：[a]]b] 為 a]b，"a""b" 為 a"b，'a''b' 為 a'b；沒有引號時原樣
     */
    private static String unquote(String name) {
        if (name == null || name.length() < 2) {
            return name;
        }
        char first = name.charAt(0);
        char last = name.charAt(name.length() - 1);
        String inner = name.substring(1, name.length() - 1);
        if (first == '[' && last == ']') {
            return inner.replace("]]", "]");
        }
        if ((first == '"' || first == '\'') && last == first) {
            return inner.replace(String.valueOf(first) + first, String.valueOf(first));
        }
        return name;
    }

    /**
     * 方括號括起列名，其中的 ] 寫成 ]]
     */
    private static String quote(String column) {
        return "[" + column.replace("]", "]]") + "]";
    }

}
