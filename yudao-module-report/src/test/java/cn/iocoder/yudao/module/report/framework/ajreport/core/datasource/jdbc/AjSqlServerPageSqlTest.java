package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc;

import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import com.alibaba.druid.wall.spi.SQLServerWallProvider;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjSqlServerPageSql} 的單元測試
 *
 * @author 芋道原始碼
 */
public class AjSqlServerPageSqlTest extends BaseMockitoUnitTest {

    private static final String RAW = "SELECT qa_id FROM (VALUES (1),(2),(3),(4)) AS qa(qa_id)";

    @Test
    public void testParse_ordered() {
        // 斷言：最外層查詢（含 UNION）的 ORDER BY；ORDER 與 BY 之間的換行、註解，單獨 CR 結尾的行註解不吞掉 ORDER BY
        for (String sql : Arrays.asList(
                RAW + " ORDER BY qa_id",
                RAW + "\nORDER\n/* 註解 */ BY qa_id DESC",
                RAW + " -- comment\rORDER BY qa_id",
                RAW + " -- comment\r\nORDER BY qa_id",
                RAW + " WHERE qa_id IN (?, ?) ORDER BY qa_id -- 末尾註解",
                "SELECT [a)b], N'it''s (' AS s FROM t ORDER BY 1",
                RAW + " UNION ALL SELECT 6 AS qa_id ORDER BY qa_id")) {
            AjSqlServerPageSql pageSql = AjSqlServerPageSql.parse(sql);
            assertNotNull(pageSql, sql);
            assertTrue(pageSql.isOrdered(), sql);
            assertEquals("", pageSql.getWith(), sql);
            assertEquals(sql, pageSql.getQuery(), sql);
        }
    }

    @Test
    public void testParse_notOrdered() {
        // 斷言：ORDER BY 只在子查詢、開窗函式、字串、註解、識別符號裡
        for (String sql : Arrays.asList(
                RAW,
                RAW + " WHERE 'ORDER BY' = 'ORDER BY'",
                "SELECT o.id FROM (SELECT TOP 5 id FROM t ORDER BY id) o",
                "SELECT id, SUM(v) OVER (PARTITION BY g ORDER BY id) AS s FROM t",
                "SELECT id FROM t -- ORDER BY id",
                "SELECT id AS [order by] FROM t /* order by id */",
                "\n  /* 前導註解 */ -- 說明\n" + RAW)) {
            AjSqlServerPageSql pageSql = AjSqlServerPageSql.parse(sql);
            assertNotNull(pageSql, sql);
            assertFalse(pageSql.isOrdered(), sql);
        }
    }

    @Test
    public void testParse_trailingSemicolon() {
        // 斷言：去掉單條語句末尾的分號，之後的空白、註解保留；字串、識別符號裡的分號不動
        String[][] cases = {
                {RAW + " ORDER BY qa_id;", RAW + " ORDER BY qa_id"},
                {RAW + " ORDER BY qa_id; -- report", RAW + " ORDER BY qa_id -- report"},
                {RAW + " ORDER BY qa_id ;\n/* c */\n", RAW + " ORDER BY qa_id \n/* c */\n"},
                {"SELECT N'a;' AS [b;] FROM t ORDER BY 1", "SELECT N'a;' AS [b;] FROM t ORDER BY 1"},
                // 前導空白、註解：整條都是主查詢，原樣保留
                {"\n  " + RAW + " ORDER BY qa_id;", "\n  " + RAW + " ORDER BY qa_id"},
                {"/* 報表 */\n-- 說明\n" + RAW + " ORDER BY qa_id; -- 末尾註解",
                        "/* 報表 */\n-- 說明\n" + RAW + " ORDER BY qa_id -- 末尾註解"},
        };
        for (String[] c : cases) {
            AjSqlServerPageSql pageSql = AjSqlServerPageSql.parse(c[0]);
            assertNotNull(pageSql, c[0]);
            assertEquals("", pageSql.getWith(), c[0]);
            assertTrue(pageSql.isOrdered(), c[0]);
            assertEquals(c[1], pageSql.getQuery(), c[0]);
        }
    }

    @Test
    public void testParse_cte() {
        // 斷言：WITH 子句與主查詢在原文上切開，? 的先後不變；多個 CTE、列清單、方括號裡的 select 不當作主查詢
        AjSqlServerPageSql pageSql = AjSqlServerPageSql.parse(
                "WITH items AS (" + RAW + " WHERE qa_id > ?)\nSELECT qa_id FROM items WHERE qa_id < ? ORDER BY qa_id;");
        assertNotNull(pageSql);
        assertTrue(pageSql.isOrdered());
        assertEquals("WITH items AS (" + RAW + " WHERE qa_id > ?)\n", pageSql.getWith());
        assertEquals("SELECT qa_id FROM items WHERE qa_id < ? ORDER BY qa_id", pageSql.getQuery());

        pageSql = AjSqlServerPageSql.parse("WITH a(x) AS (SELECT 1), [select] AS (SELECT x FROM a) select x FROM [select] ORDER BY x");
        assertNotNull(pageSql);
        assertEquals("WITH a(x) AS (SELECT 1), [select] AS (SELECT x FROM a) ", pageSql.getWith());
        assertEquals("select x FROM [select] ORDER BY x", pageSql.getQuery());

        // 斷言：CTE 裡有 ORDER BY、主查詢沒有，不算
        pageSql = AjSqlServerPageSql.parse("WITH a AS (SELECT TOP 3 x FROM t ORDER BY x) SELECT x FROM a");
        assertNotNull(pageSql);
        assertFalse(pageSql.isOrdered());
    }

    @Test
    public void testParse_limited() {
        // 斷言：頂層 TOP、已自帶 OFFSET FETCH 算已限定行數；外層排序換成結果列，方向、序號不變，別名優先
        String[][] cases = {
                {"SELECT TOP 5 id, name AS n FROM t ORDER BY id DESC", "[id] DESC"},
                {"SELECT TOP (?) id FROM t WHERE x = ? ORDER BY 1", "1"},
                {"SELECT TOP 10 PERCENT * FROM t ORDER BY t.id", "[id]"},
                {"SELECT id AS k FROM t ORDER BY id OFFSET 5 ROWS FETCH NEXT 10 ROWS ONLY", "[k]"},
                {"SELECT id FROM t ORDER BY id OFFSET ? ROWS", "[id]"},
                {"SELECT TOP 5 qty * price AS amount, [my col] FROM t ORDER BY qty * price, [my col] DESC", "[amount], [my col] DESC"},
                {"SELECT TOP 5 x AS a, a AS y FROM t ORDER BY a", "[a]"},
                {"SELECT a FROM t UNION ALL SELECT b FROM u UNION ALL SELECT c FROM v ORDER BY a OFFSET 1 ROWS", "[a]"},
        };
        for (String[] c : cases) {
            AjSqlServerPageSql pageSql = AjSqlServerPageSql.parse(c[0]);
            assertNotNull(pageSql, c[0]);
            assertTrue(pageSql.isOrdered(), c[0]);
            assertTrue(pageSql.isLimited(), c[0]);
            assertEquals(c[1], pageSql.getOuterOrderBy(), c[0]);
            assertEquals(c[0], pageSql.getQuery(), c[0]);
        }

        // 斷言：有來源限定的排序項（t.列名）按來源對應選擇項，同名的投影別名不搶先；沒有來源限定時仍是投影別名優先
        String[][] qualified = {
                {"SELECT TOP (3) -t.item_id AS item_id, t.item_id AS actual_id FROM (SELECT 1 AS item_id UNION ALL SELECT 2) t"
                        + " ORDER BY t.item_id DESC", "[actual_id] DESC"},
                {"SELECT TOP (3) -t.item_id AS item_id, t.item_id AS actual_id FROM (SELECT 1 AS item_id UNION ALL SELECT 2) t"
                        + " ORDER BY item_id DESC", "[item_id] DESC"},
                {"SELECT TOP 3 [t].[item_id] AS a FROM t ORDER BY t.item_id", "[a]"},
                {"SELECT TOP 3 item_id AS a, -item_id AS item_id FROM dbo.t ORDER BY t.item_id", "[a]"},
                {"SELECT TOP 3 t.*, s.y FROM t JOIN s ON t.id = s.id ORDER BY t.id DESC", "[id] DESC"},
                // 大小寫：只認寫法完全相同的；有 * 時名稱原樣交給資料庫解析
                {"SELECT TOP (3) -t.n AS [ID], t.n AS [id] FROM t ORDER BY [id] DESC", "[id] DESC"},
                {"SELECT TOP (3) -t.n AS [ID], t.n AS [id] FROM t ORDER BY [ID] DESC", "[ID] DESC"},
                {"SELECT TOP (3) t.[ID] AS [ID] FROM t ORDER BY [ID] DESC", "[ID] DESC"},
                {"SELECT TOP 3 *, n AS Id FROM t ORDER BY id", "[id]"},
                {"SELECT TOP 3 -t.n AS n, t.N AS a, t.n AS b FROM t ORDER BY t.n", "[b]"},
                {"SELECT TOP 5 QTY * price AS a, qty * price AS b FROM t ORDER BY qty * price", "[b]"},
                // 含 ? 的表示式不比較，寫成投影別名可以
                {"SELECT TOP (?) id * ? AS item_id FROM t ORDER BY item_id DESC", "[item_id] DESC"},
                // 沒有來源限定的原列名：FROM 只有一個來源時對到該來源限定的列，投影別名仍優先；多來源時只認沒有來源限定的列
                {"SELECT TOP (3) t.item_id AS item_id_copy FROM (SELECT 1 AS item_id UNION ALL SELECT 2) t"
                        + " ORDER BY item_id DESC", "[item_id_copy] DESC"},
                {"SELECT TOP 3 t.item_id AS copy, -t.item_id AS item_id FROM t ORDER BY item_id", "[item_id]"},
                {"SELECT TOP 3 t.x AS a FROM dbo.t ORDER BY x", "[a]"},
                {"SELECT TOP 3 x AS a FROM t JOIN s ON t.id = s.id ORDER BY x", "[a]"},
        };
        for (String[] c : qualified) {
            AjSqlServerPageSql qualifiedSql = AjSqlServerPageSql.parse(c[0]);
            assertNotNull(qualifiedSql, c[0]);
            assertEquals(c[1], qualifiedSql.getOuterOrderBy(), c[0]);
        }

        // 斷言：CTE 的主查詢有 TOP，CTE 裡的 TOP 不影響切分
        AjSqlServerPageSql pageSql = AjSqlServerPageSql.parse(
                "WITH c AS (SELECT TOP 1 x FROM s ORDER BY x) SELECT TOP 3 x FROM c ORDER BY x;");
        assertNotNull(pageSql);
        assertTrue(pageSql.isLimited());
        assertEquals("WITH c AS (SELECT TOP 1 x FROM s ORDER BY x) ", pageSql.getWith());
        assertEquals("SELECT TOP 3 x FROM c ORDER BY x", pageSql.getQuery());
        assertEquals("[x]", pageSql.getOuterOrderBy());

        // 斷言：排序項不在結果裡，換不成結果列
        for (String sql : Arrays.asList("SELECT TOP 5 id FROM t ORDER BY name", "SELECT TOP 5 id FROM t ORDER BY id + 1",
                // 有來源限定：不按同名猜測其他來源、同名的投影別名、多來源時沒有來源限定的列
                "SELECT TOP 3 s.x FROM t JOIN s ON t.id = s.id ORDER BY t.x",
                "SELECT TOP 3 s.* FROM t JOIN s ON t.id = s.id ORDER BY t.x",
                "SELECT TOP 3 x FROM t JOIN s ON t.id = s.id ORDER BY t.x",
                "SELECT TOP 3 -t.x AS x FROM t ORDER BY t.x",
                "SELECT TOP 3 T.x AS a FROM t JOIN s T ON t.id = T.id ORDER BY t.x",
                // 含 ? 的表示式：寫法相同、繫結的值也可能不同
                "SELECT TOP (3) id * ? AS item_id FROM t ORDER BY id * ? DESC",
                // 大小寫不同：不知道庫的大小寫規則、表結構，不把僅大小寫不同的已投影列當作要排的列
                // （大小寫敏感的庫裡 [id] 是未投影的另一列，實庫復現過錯頁）
                "SELECT TOP (3) t.[ID] AS [ID] FROM (SELECT 1 AS [ID], 3 AS [id] UNION ALL SELECT 2, 2"
                        + " UNION ALL SELECT 3, 1) t ORDER BY [id] DESC",
                "SELECT TOP 3 n AS Total FROM t ORDER BY total",
                "SELECT TOP 3 T.n AS a FROM t ORDER BY t.n",
                "SELECT TOP 3 t.N AS a FROM t ORDER BY t.n",
                "SELECT TOP 5 QTY * price AS amount FROM t ORDER BY qty * price",
                "SELECT TOP 3 a AS Total, b AS TOTAL FROM t ORDER BY total",
                // 原列名完全同名、但有僅大小寫不同的投影別名：大小寫不敏感的庫按別名解析
                "SELECT TOP 3 n AS ID, t.id AS z FROM t ORDER BY id",
                "SELECT TOP 5 QTY * price AS a, Qty * price AS b FROM t ORDER BY qty * price",
                // 多來源、UNION 時，不按沒有來源限定的原列名猜來源
                "SELECT TOP 3 t.x AS a FROM t JOIN s ON t.id = s.id ORDER BY x",
                "SELECT t.x AS a FROM t UNION ALL SELECT y FROM u ORDER BY x OFFSET 1 ROWS")) {
            pageSql = AjSqlServerPageSql.parse(sql);
            assertNotNull(pageSql, sql);
            assertTrue(pageSql.isLimited(), sql);
            assertNull(pageSql.getOuterOrderBy(), sql);
        }

        // 斷言：子查詢、UNION 分支裡的 TOP，沒有 TOP、OFFSET 的，不算
        for (String sql : Arrays.asList(
                RAW + " ORDER BY qa_id",
                "SELECT o.id FROM (SELECT TOP 5 id FROM t ORDER BY id) o ORDER BY o.id",
                "SELECT TOP 5 a FROM t UNION ALL SELECT b FROM u ORDER BY a")) {
            pageSql = AjSqlServerPageSql.parse(sql);
            assertNotNull(pageSql, sql);
            assertFalse(pageSql.isLimited(), sql);
            assertNull(pageSql.getOuterOrderBy(), sql);
        }
    }

    @Test
    public void testParse_limitedCaseInsensitive() {
        // 呼叫，並斷言：庫不區分大小寫時，名稱（結果列名、原列名、來源）忽略大小寫對應，結果列按投影裡的寫法
        String[][] cases = {
                {"SELECT TOP (7) x.qa_id AS QA_ID FROM (SELECT 1 AS qa_id) x WHERE x.qa_id >= ? ORDER BY qa_id", "[QA_ID]"},
                {"SELECT TOP 3 n AS Total FROM t ORDER BY total DESC", "[Total] DESC"},
                {"SELECT TOP (3) t.[ID] AS [ID] FROM t ORDER BY [id] DESC", "[ID] DESC"},
                {"SELECT TOP 3 n AS ID, t.id AS z FROM t ORDER BY id", "[ID]"}, // 投影別名優先
                {"SELECT TOP 3 T.n AS a FROM t ORDER BY t.n", "[a]"},
                {"SELECT TOP 3 t.N AS a FROM t ORDER BY t.n", "[a]"},
                {"SELECT TOP 3 X AS a FROM dbo.t ORDER BY x", "[a]"},
        };
        for (String[] c : cases) {
            assertNull(AjSqlServerPageSql.parse(c[0]).getOuterOrderBy(), c[0]); // 預設大小寫敏感：照舊不對應
            assertEquals(c[1], AjSqlServerPageSql.parse(c[0], true).getOuterOrderBy(), c[0]);
        }
        // 呼叫，並斷言：忽略大小寫也不放寬其餘規則——同名的投影別名不搶有來源限定的列，表示式按寫法，多來源不猜
        for (String sql : Arrays.asList("SELECT TOP 3 -t.x AS X FROM t ORDER BY T.x",
                "SELECT TOP 5 QTY * price AS amount FROM t ORDER BY qty * price",
                "SELECT TOP 3 t.x AS a FROM t JOIN s ON t.id = s.id ORDER BY X",
                "SELECT TOP 5 id FROM t ORDER BY NAME")) {
            assertNull(AjSqlServerPageSql.parse(sql, true).getOuterOrderBy(), sql);
        }
        // 呼叫，並斷言：寫法完全相同的，兩種方式結果一致
        assertEquals("[id] DESC", AjSqlServerPageSql.parse("SELECT TOP 3 id FROM t ORDER BY id DESC", true).getOuterOrderBy());
    }

    @Test
    public void testParse_notSupported() {
        // 斷言：多條語句、非 SELECT、Druid 解析不了的寫法返回 null，由 WallFilter、資料庫按原 SQL 報錯
        for (String sql : Arrays.asList(
                RAW + " ORDER BY qa_id; SELECT 1",
                "UPDATE t SET a = 1",
                "SELECT [x]] y] FROM t ORDER BY 1",
                "SELECT TOP 3 WITH TIES id FROM t ORDER BY id")) {
            assertNull(AjSqlServerPageSql.parse(sql), sql);
        }
    }

    @Test
    public void testIsModify_true() {
        // 斷言：增刪改、MERGE、TRUNCATE、DDL、SELECT … INTO 建表，含末尾分號、前導註解
        for (String sql : Arrays.asList(
                "DELETE FROM t WHERE id = ?",
                "delete t where id in (select id from s);",
                "INSERT INTO t (id, name) VALUES (?, ?)",
                "INSERT INTO t SELECT id, name FROM s",
                "UPDATE t SET name = ? WHERE id = ?",
                "UPDATE t SET name = 'x' OUTPUT inserted.id WHERE id = 1",
                "MERGE INTO t USING s ON t.id = s.id WHEN MATCHED THEN UPDATE SET t.name = s.name;",
                "TRUNCATE TABLE t",
                "CREATE TABLE t2 (id int)",
                "ALTER TABLE t ADD c int",
                "DROP TABLE t",
                "SELECT id, name INTO #tmp FROM t",
                // 集合查詢：INTO 在第一個分支上，Druid 的頂層是 SQLUnionQuery；含括號分支、CTE、多層巢狀
                "SELECT a INTO #t FROM x UNION SELECT b FROM y",
                "SELECT a INTO #t FROM x UNION ALL SELECT b FROM y UNION ALL SELECT c FROM z",
                "SELECT a INTO #t FROM x EXCEPT SELECT b FROM y",
                "SELECT a INTO #t FROM x INTERSECT SELECT b FROM y ORDER BY 1",
                "(SELECT a INTO #t FROM x) UNION SELECT b FROM y",
                "WITH c AS (SELECT 1 AS a) SELECT a INTO #t FROM c UNION SELECT 2",
                "SELECT * INTO #t FROM (SELECT a FROM x UNION SELECT b FROM y) u",
                "/* 說明 */ -- 行註解\nDELETE FROM t")) {
            assertTrue(AjSqlServerPageSql.isModify(sql), sql);
        }
    }

    @Test
    public void testIsModify_false() {
        // 斷言：查詢（含 CTE、UNION、字串裡的 DELETE）、EXEC 儲存過程、解析不了或多條語句的不算，照舊交給 WallFilter、資料庫
        for (String sql : Arrays.asList(
                RAW,
                RAW + " ORDER BY qa_id",
                "WITH items AS (" + RAW + ") SELECT qa_id FROM items ORDER BY qa_id",
                RAW + " UNION ALL SELECT 6 AS qa_id",
                "SELECT a FROM x UNION SELECT b FROM y UNION ALL SELECT c FROM z ORDER BY 1",
                "SELECT a FROM x EXCEPT SELECT b FROM y",
                "(SELECT a FROM x) INTERSECT (SELECT b FROM y)",
                "SELECT 'INTO #t' AS s FROM x UNION SELECT [into] FROM y",
                "SELECT 'DELETE FROM t' AS s, [insert] FROM t",
                "EXEC dbo.report_proc ?",
                "SELECT TOP 3 WITH TIES id FROM t ORDER BY id",
                "SELECT 1; DELETE FROM t",
                "not a sql")) {
            assertFalse(AjSqlServerPageSql.isModify(sql), sql);
        }
    }

    @Test
    public void testWallFilter() {
        // 斷言：末尾分號後再追加分頁，被 WallFilter（SQL Server 方言的預設配置，同 AjJdbcManager）當作多條語句拒絕，即去掉分號的原因
        assertFalse(wallAllows(RAW + " ORDER BY qa_id;\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY"));
        // 斷言：去掉分號的分頁、CTE 的 count 都能透過；原有的尾註解接上分頁後不再位於末尾
        for (String sql : Arrays.asList(
                RAW + " ORDER BY qa_id -- 末尾註解\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                "WITH items AS (" + RAW + " WHERE qa_id > ?)\nselect count_big(1) as count from (SELECT qa_id FROM items"
                        + " ORDER BY qa_id\nOFFSET 0 ROWS\n) as gaeaExecute")) {
            assertTrue(wallAllows(sql), sql);
        }
        // 斷言：WallFilter 原有的註解規則不變（與分頁無關）：末尾的註解、含 or 等關鍵字的註解（如 report）拒絕
        assertFalse(wallAllows(RAW + " ORDER BY qa_id; -- 末尾註解"));
        assertFalse(wallAllows(RAW + " -- report\nORDER BY qa_id"));
        assertFalse(wallAllows(RAW + " ORDER BY qa_id -- report\n OFFSET ? ROWS FETCH NEXT ? ROWS ONLY"));
    }

    /**
     * WallFilter 是否放行；每次新建：它按引數化後的 SQL 快取結論，只差註解、分號的 SQL 會共用一個結論
     */
    private static boolean wallAllows(String sql) {
        return new SQLServerWallProvider().check(sql).getViolations().isEmpty();
    }

}
