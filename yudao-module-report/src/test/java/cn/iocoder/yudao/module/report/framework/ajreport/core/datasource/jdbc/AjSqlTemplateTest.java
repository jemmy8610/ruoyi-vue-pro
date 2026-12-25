package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc;

import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import com.baomidou.mybatisplus.extension.plugins.pagination.dialects.PostgreDialect;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.type.JdbcType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.*;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceExceptionCode;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DATA_SET_PARAM_INCOMPLETE;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DATA_SET_SQL_DYNAMIC_INVALID;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DATA_SET_SQL_TEMPLATE_INVALID;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjSqlTemplate} 的單元測試類
 *
 * @author 芋道原始碼
 */
public class AjSqlTemplateTest extends BaseMockitoUnitTest {

    private static final String MYSQL_URL = "jdbc:mysql://127.0.0.1:3306/db";
    private static final String PG_URL = "jdbc:postgresql://127.0.0.1:5432/db";

    private static Map<String, Object> ctx(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    private static BoundSql parse(String template, Map<String, Object> values) {
        return AjSqlTemplate.parse(template, MYSQL_URL, values, values, null);
    }

    // ========== 原版示例範本（doc/example、文件） ==========

    @Test
    public void testParse_ajExampleTemplates() {
        // 呼叫：原版示例資料集 aj_report_city_total、aj_report_single_city
        BoundSql total = parse("SELECT city_name,sum(nums) sum_nums  FROM aj_report_city where create_time>='${startTime}'"
                + " and create_time < '${endTime}' group by city_name", ctx("startTime", "2023-05-12", "endTime", "2023-05-13"));
        BoundSql single = parse("SELECT DATE_FORMAT(create_time,'%Y-%m-%d') create_time,sum(nums) sum_nums  FROM aj_report_city"
                + " where city_name ='${city_name}' group by create_time ;", ctx("city_name", "北京"));

        // 斷言：引號裡的引數整個換成 ?，不含引數的字串（日期格式）原樣保留
        assertEquals("SELECT city_name,sum(nums) sum_nums  FROM aj_report_city where create_time>=? and create_time < ? group by city_name",
                total.getSql());
        assertEquals(Arrays.asList("2023-05-12", "2023-05-13"), AjSqlTemplate.getArgs(total));
        assertEquals("SELECT DATE_FORMAT(create_time,'%Y-%m-%d') create_time,sum(nums) sum_nums  FROM aj_report_city"
                + " where city_name =? group by create_time ;", single.getSql());
        assertEquals(Collections.singletonList("北京"), AjSqlTemplate.getArgs(single));
    }

    // ========== 引號裡的引數 ==========

    @Test
    public void testParse_quotedValue_structureUnchanged() {
        // 呼叫：引數值含引號、註解符、分號、佔位符
        BoundSql boundSql = parse("select * from t where a = '${a}' and b = 'x'", ctx("a", "1' or '1'='1; -- ${b}"));

        // 斷言：只是一個繫結值，引數值裡的佔位符不再解析
        assertEquals("select * from t where a = ? and b = 'x'", boundSql.getSql());
        assertEquals(Collections.singletonList("1' or '1'='1; -- ${b}"), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testParse_quotedValue_mixedTextAndEscapes() {
        // 呼叫：LIKE、多個引數、兩個單引號轉義、MySQL 的 \% 與雙引號字串
        BoundSql like = parse("select * from t where name like '%${k}%' or code = '${a}-''${b}'''", ctx("k", "張", "a", 1, "b", 2));
        BoundSql escape = parse("select * from t where name like '\\%${k}' or n = \"${k}\"", ctx("k", "x"));

        // 斷言
        assertEquals("select * from t where name like ? or code = ?", like.getSql());
        assertEquals(Arrays.asList("%張%", "1-'2'"), AjSqlTemplate.getArgs(like));
        assertEquals("select * from t where name like ? or n = ?", escape.getSql());
        assertEquals(Arrays.asList("\\%x", "x"), AjSqlTemplate.getArgs(escape));
    }

    @Test
    public void testParse_quotedValue_nullLikeAj() {
        // 呼叫，並斷言：同源，引數缺失或為 null 時拼入文字 null
        BoundSql boundSql = parse("select * from t where a = '${a}' and b = '${b}'", ctx("b", null));
        assertEquals(Arrays.asList("null", "null"), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testParse_quotedValue_nullableNames() {
        // 準備引數：u 是可空引數（登入使用者變數），值為 null；v 是可空引數，有值；p 是普通引數，值為 null
        Set<String> serverNames = new HashSet<>(Arrays.asList("u", "v"));
        Map<String, Object> values = ctx("u", null, "v", "alice", "p", null);

        // 呼叫
        BoundSql boundSql = AjSqlTemplate.parse("select * from t where a = '${u}' and b = \"${u}\" and c = '${v}'"
                + " and d like '%${u}%' and e = '${u}${u}' and f = '${u}''' and g = '${p}'", MYSQL_URL, values, values, null, serverNames);

        // 斷言：只由一個可空引陣列成、值為 null 的字串寫成 NULL（單引號、MySQL 雙引號都是）；有值時同普通引數繫結；
        // 與其他文字、第二個佔位符、轉義引號寫在一起時，以及普通引數，仍按同源拼入文字 null
        assertEquals("select * from t where a = NULL and b = NULL and c = ? and d like ? and e = ? and f = ? and g = ?",
                boundSql.getSql());
        assertEquals(Arrays.asList("alice", "%null%", "nullnull", "null'", "null"), AjSqlTemplate.getArgs(boundSql));
        // 斷言：不傳可空引數名時與原約定一致
        assertEquals(Arrays.asList("null", "null"), AjSqlTemplate.getArgs(
                AjSqlTemplate.parse("select * from t where a = '${u}' and b = '${p}'", MYSQL_URL, values, values, null)));
    }

    @Test
    public void testParse_quotedValue_serverNullWithPrefix() {
        // 準備引數：u 是服務端引數（登入使用者變數），值為 null；v 是服務端引數，有值；p 是普通引數，值為 null
        Set<String> serverNames = new HashSet<>(Arrays.asList("u", "v"));
        Map<String, Object> values = ctx("u", null, "v", "alice", "p", null);
        String template = "select * from t where a = N'${u}' and b = n'${u}' and c in (N'${u}') and d = N'${v}' and e = N'${p}'"
                + " and f = N'%${u}%' and g = case when x = 1 then'${u}'end and h = colN'${u}'";

        // 呼叫：Oracle、MySQL、PostgreSQL 都有 N'…' 字串
        for (String url : new String[]{"jdbc:oracle:thin:@//127.0.0.1:1521/orcl", MYSQL_URL, PG_URL}) {
            BoundSql boundSql = AjSqlTemplate.parse(template, url, values, values, null, serverNames);

            // 斷言：只由服務端引陣列成、值為 null 時，N 字首一併換成 NULL；有值、普通引數、與其他文字寫在一起時同原約定（N 後接 ?）；
            // then'…' 的 N 屬於關鍵字，不是字首，NULL 與前後的關鍵字之間補空格；colN 也不是字首
            assertEquals("select * from t where a = NULL and b = NULL and c in (NULL) and d = N? and e = N?"
                    + " and f = N? and g = case when x = 1 then NULL end and h = colN NULL", boundSql.getSql(), url);
            assertEquals(Arrays.asList("alice", "null", "%null%"), AjSqlTemplate.getArgs(boundSql), url);
        }
    }

    @Test
    public void testParse_quotedValue_serverNullWithPostgresEscapePrefix() {
        // 準備引數：u 是服務端引數，值為 null；v 是服務端引數，有值
        Set<String> serverNames = new HashSet<>(Arrays.asList("u", "v"));
        Map<String, Object> values = ctx("u", null, "v", "alice");
        String template = "select * from t where a = E'${u}' and b = e'${u}' and c = E'${v}' and d = 'x'||E'${u}'";

        // 呼叫
        BoundSql boundSql = AjSqlTemplate.parse(template, PG_URL, values, values, null, serverNames);

        // 斷言：PostgreSQL 系的 E'…' 字首一併換成 NULL；有值時字首一併換成 ?
        assertEquals("select * from t where a = NULL and b = NULL and c = ? and d = 'x'||NULL", boundSql.getSql());
        assertEquals(Collections.singletonList("alice"), AjSqlTemplate.getArgs(boundSql));
        // 斷言：E 字首只認 PostgreSQL 系；MySQL 的 E'…' 不是字串字首，原樣保留
        assertEquals("select * from t where a = E NULL", AjSqlTemplate.parse("select * from t where a = E'${u}'",
                MYSQL_URL, values, values, null, serverNames).getSql());
    }

    @Test
    public void testParse_postgresEscapeString_boundValue() {
        // 呼叫：含引數的 E'…'、e'…' 整段換成一個 ?；不含引數的 E'…' 原樣
        BoundSql boundSql = AjSqlTemplate.parse("select E'it\\'s' as a from t where b = e'${v}' and c like E'%${v}%'",
                PG_URL, ctx("v", "it's"), null, null);

        // 斷言：不留下 E?，繫結值保留原值和整段文字
        assertEquals("select E'it\\'s' as a from t where b = ? and c like ?", boundSql.getSql());
        assertEquals(Arrays.asList("it's", "%it's%"), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testParse_postgresEscapeString_skippedAsLiteral() {
        // 呼叫：PostgreSQL 系的 E'…'（大小寫均可）裡反斜槓轉義引號、反斜槓；普通字串裡的反斜槓只是文字
        String template = "select E'it\\'s' as a, e'C:\\\\' as b, 'C:\\' as c, E'\\'' as d from t"
                + " where id = ${id} and name = '${name}'";
        for (String url : Arrays.asList(PG_URL, "jdbc:opengauss://h:5432/d", "jdbc:kingbase8://h:54321/d")) {
            BoundSql boundSql = AjSqlTemplate.parse(template, url, ctx("id", 1, "name", "n"), null, null);

            // 斷言：E'…' 整段原樣，之後的佔位符照常繫結
            assertEquals("select E'it\\'s' as a, e'C:\\\\' as b, 'C:\\' as c, E'\\'' as d from t where id = ? and name = ?",
                    boundSql.getSql(), url);
            assertEquals(Arrays.asList(1, "n"), AjSqlTemplate.getArgs(boundSql), url);
        }

        // 呼叫，並斷言：字首須完整，LIKE'C:\' 的 E 屬於關鍵字，字串仍到 \' 結束
        BoundSql like = AjSqlTemplate.parse("select * from t where p LIKE'C:\\' and id = ${id}", PG_URL, ctx("id", 1), null, null);
        assertEquals("select * from t where p LIKE'C:\\' and id = ?", like.getSql());
        assertEquals(Collections.singletonList(1), AjSqlTemplate.getArgs(like));
        // 呼叫，並斷言：動態 SQL 同樣跳過 E'…'，裡面的 --# 只是文字
        BoundSql dynamic = AjSqlTemplate.parse("--#dynamic\nselect E'--#if \\'' as a from t\n--#if id\nwhere id = ${id}\n--#end",
                PG_URL, ctx("id", 1), null, null);
        assertEquals("select E'--#if \\'' as a from t\nwhere id = ?\n", dynamic.getSql());
        assertEquals(Collections.singletonList(1), AjSqlTemplate.getArgs(dynamic));

        // 呼叫，並斷言：E'…' 含引數時沒有反斜槓轉義照常繫結；有反斜槓轉義時報錯（E'\%' 是 %，換成繫結值含義會變）
        BoundSql escaped = AjSqlTemplate.parse("select * from t where a like E'%${k}%'", PG_URL, ctx("k", "x"), null, null);
        assertEquals("select * from t where a like ?", escaped.getSql());
        assertEquals(Collections.singletonList("%x%"), AjSqlTemplate.getArgs(escaped));
        assertServiceExceptionCode(() -> AjSqlTemplate.parse("select * from t where a like E'\\%${k}'", PG_URL,
                ctx("k", "x"), null, null), AJ_DATA_SET_SQL_TEMPLATE_INVALID);
        // 斷言：非 PostgreSQL 系沒有 E'…'，同原來
        assertEquals("select * from t where a like E?", AjSqlTemplate.parse("select * from t where a like E'\\%${k}'",
                "jdbc:oracle:thin:@//127.0.0.1:1521/orcl", ctx("k", "x"), null, null).getSql());
    }

    @Test
    public void testParse_quotedValue_nullableNames_executeOnH2() throws SQLException {
        // 準備引數：H2 記憶體庫，有一行 name 恰好是文字 'null'
        String url = "jdbc:h2:mem:ajsql_" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1";
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("create table t(id int, name varchar(20))");
            statement.execute("insert into t values (1, 'null'), (2, 'alice'), (3, null)");
            String template = "select id from t where name = '${u}' order by id";
            Map<String, Object> values = ctx("u", null);

            // 呼叫，並斷言：可空引數為 null 時比較不成立，查不到文字 'null' 的行，也查不到 SQL NULL 的行
            assertEquals(Collections.emptyList(), queryIds(connection,
                    AjSqlTemplate.parse(template, url, values, values, null, Collections.singleton("u"))));
            // 呼叫，並斷言：普通引數按同源約定，匹配文字 'null' 的行
            assertEquals(Collections.singletonList(1), queryIds(connection, AjSqlTemplate.parse(template, url, values, values, null)));
        }
    }

    @Test
    public void testParse_serverNames_bindRawValues() {
        // 準備引數：r 是服務端引數（登入角色標識），元素是數字形式的字串；p 是普通引數；e 是服務端引數的空列表
        Set<String> serverNames = new HashSet<>(Arrays.asList("r", "u", "e"));
        Map<String, Object> values = ctx("r", Arrays.asList("001", "1", "admin"), "u", "007", "p", "001",
                "e", Collections.emptyList(), "cond", "and role_code in (${r})");
        String template = "select * from t where role_code in (${r}) and owner = ${u} and id = ${p} and x in (${e}) ${cond}";

        for (String url : new String[]{MYSQL_URL, PG_URL}) {
            // 呼叫：cond 是 SQL 片段，片段裡的服務端引數同樣原樣繫結
            BoundSql boundSql = AjSqlTemplate.parse(template, url, values, values, Collections.singleton("cond"), serverNames);

            // 斷言：服務端引數的字串原樣繫結，不轉數字；普通引數的數字串仍按數字；空列表仍為 NULL
            assertEquals("select * from t where role_code in (?, ?, ?) and owner = ? and id = ? and x in (NULL) and role_code in (?, ?, ?)",
                    boundSql.getSql(), url);
            assertEquals(Arrays.asList("001", "1", "admin", "007", 1L, "001", "1", "admin"), AjSqlTemplate.getArgs(boundSql), url);
            assertEquals(String.class, boundSql.getParameterMappings().get(0).getJavaType(), url);
        }
        // 斷言：服務端引數的字串在 in 裡不按逗號拆分
        Map<String, Object> single = ctx("u", "a,b");
        assertEquals(Collections.singletonList("a,b"), AjSqlTemplate.getArgs(AjSqlTemplate.parse(
                "select * from t where owner in (${u})", MYSQL_URL, single, single, null, serverNames)));
    }

    @Test
    public void testParse_serverNames_roleCodesOnH2() throws SQLException {
        // 準備引數：H2 記憶體庫，角色標識 001、1、01 是不同的字串
        String url = "jdbc:h2:mem:ajsql_" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1";
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("create table t(id int, role_code varchar(20))");
            statement.execute("insert into t values (1, '001'), (2, '1'), (3, '01')");
            String template = "select id from t where role_code in (${r}) order by id";
            Set<String> serverNames = Collections.singleton("r");

            // 呼叫，並斷言：按字串比較，只查到標識完全相同的行
            Map<String, Object> values = ctx("r", Collections.singletonList("001"));
            assertEquals(Collections.singletonList(1), queryIds(connection, AjSqlTemplate.parse(template, url, values, values, null, serverNames)));
            values = ctx("r", Arrays.asList("1", "admin"));
            assertEquals(Collections.singletonList(2), queryIds(connection, AjSqlTemplate.parse(template, url, values, values, null, serverNames)));
            // 呼叫，並斷言：普通引數同源按數字繫結，資料庫按數字比較，三行都匹配
            values = ctx("r", Collections.singletonList("001"));
            assertEquals(Arrays.asList(1, 2, 3), queryIds(connection, AjSqlTemplate.parse(template, url, values, values, null)));
        }
    }

    @Test
    public void testParse_quotedValue_invalid() {
        // 呼叫，並斷言異常：MySQL 字串裡除 \% \_ 外的反斜槓轉義、沒有閉合的引號
        assertServiceExceptionCode(() -> parse("select * from t where a = '\\n${a}'", ctx("a", "1")), AJ_DATA_SET_SQL_TEMPLATE_INVALID);
        assertServiceExceptionCode(() -> parse("select * from t where a = '${a}", ctx("a", "1")), AJ_DATA_SET_SQL_TEMPLATE_INVALID);
        // 不含引數的字串原樣保留，由資料庫判斷
        assertEquals("select 'a\\'b'", parse("select 'a\\'b'", ctx()).getSql());
    }

    // ========== 引號外的引數 ==========

    @Test
    public void testParse_bareValue_types() {
        // 呼叫
        BoundSql boundSql = parse("select * from t where id = ${id} and amount > ${amount} and big = ${big} and flag = ${flag}"
                        + " and n = ${n} and s = ${s} and m = ${missing} limit ${size}",
                ctx("id", "5", "amount", "-1.50", "big", "123456789012345678901234567890", "flag", true, "n", 7, "s", "1 or 1=1",
                        "size", "10"));

        // 斷言：數字串按數字繫結，數字、布林原樣，其餘按字串，缺失為 NULL 關鍵字
        assertEquals("select * from t where id = ? and amount > ? and big = ? and flag = ? and n = ? and s = ? and m = NULL limit ?",
                boundSql.getSql());
        assertEquals(Arrays.asList(5L, new BigDecimal("-1.50"), new BigDecimal("123456789012345678901234567890"), true, 7,
                "1 or 1=1", 10L), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testParse_bareValue_lists() {
        // 呼叫：in (${ids}) 的逗號字串、帶單引號的元素、集合、陣列、空集合
        BoundSql text = parse("select * from t where id in (${ids}) and code IN ( ${codes} )", ctx("ids", "1, 2,3", "codes", "'a','b''c'"));
        BoundSql collection = parse("select * from t where id in (${ids}) or k = ${arr}", ctx("ids", Arrays.asList("1", "x"),
                "arr", new String[]{"a", "b"}));
        BoundSql empty = parse("select * from t where id in (${ids})", ctx("ids", Collections.emptyList()));
        // 不是 in 列表的唯一元素時，逗號字串是一個值
        BoundSql notList = parse("select * from t where id in (0, ${ids}) or v = ${ids}", ctx("ids", "1,2"));

        // 斷言
        assertEquals("select * from t where id in (?, ?, ?) and code IN ( ?, ? )", text.getSql());
        assertEquals(Arrays.asList(1L, 2L, 3L, "a", "b'c"), AjSqlTemplate.getArgs(text));
        assertEquals("select * from t where id in (?, ?) or k = ?, ?", collection.getSql());
        assertEquals(Arrays.asList(1L, "x", "a", "b"), AjSqlTemplate.getArgs(collection));
        assertEquals("select * from t where id in (NULL)", empty.getSql());
        assertTrue(AjSqlTemplate.getArgs(empty).isEmpty());
        assertEquals("select * from t where id in (0, ?) or v = ?", notList.getSql());
        assertEquals(Arrays.asList("1,2", "1,2"), AjSqlTemplate.getArgs(notList));
    }

    @Test
    public void testParse_structurePositions() {
        // 呼叫，並斷言：表名、列名、函式名的位置也只得到繫結值，由資料庫報語法錯誤
        BoundSql boundSql = parse("select ${fn}(1) from ${tbl} order by ${col}", ctx("fn", "sleep", "tbl", "t where 1=1", "col", "id"));
        assertEquals("select ?(1) from ? order by ?", boundSql.getSql());
        // 呼叫，並斷言異常：引號裡的識別符號不能繫結
        assertServiceExceptionCode(() -> parse("select `${col}` from t", ctx("col", "id")), AJ_DATA_SET_SQL_TEMPLATE_INVALID);
        assertServiceExceptionCode(() -> AjSqlTemplate.parse("select \"${col}\" from t", PG_URL, ctx("col", "id"), null, null),
                AJ_DATA_SET_SQL_TEMPLATE_INVALID);
    }

    @Test
    public void testParse_standardDialects_damengAndOracle() {
        // 達夢、Oracle 等沒有單獨區分的資料庫，按標準 SQL 的詞法：單引號是字串（反斜槓不轉義）、雙引號是識別符號、只認 -- 與 /* */ 註解
        String template = "select \"NAME\" from t where p = 'C:\\' and a = '${a}' and b = ${b} -- ${a}\n# ${b} /* '${a}' */";
        for (String url : new String[]{"jdbc:dm://127.0.0.1:5236", "jdbc:oracle:thin:@//127.0.0.1:1521/orcl"}) {
            // 呼叫
            BoundSql boundSql = AjSqlTemplate.parse(template, url, ctx("a", "x", "b", 2), null, null);
            // 斷言：反斜槓之後的 '${a}' 仍在引號外開始，繫結為字串；# 不是註解
            assertEquals("select \"NAME\" from t where p = 'C:\\' and a = ? and b = ? -- ${a}\n# ? /* '${a}' */", boundSql.getSql(), url);
            assertEquals(Arrays.asList("x", 2, 2), AjSqlTemplate.getArgs(boundSql), url);
            // 呼叫，並斷言異常：雙引號裡是識別符號，不能繫結
            assertServiceExceptionCode(() -> AjSqlTemplate.parse("select \"${col}\" from t", url, ctx("col", "id"), null, null),
                    AJ_DATA_SET_SQL_TEMPLATE_INVALID);
        }
    }

    @Test
    public void testParse_commentsAndPlaceholderErrors() {
        // 呼叫，並斷言：註解原樣保留，不取引數值
        BoundSql boundSql = parse("select 1 -- ${a} '\n# ${a}\n/* '${a}' */ from t where a = ${a}", ctx("a", "x"));
        assertEquals("select 1 -- ${a} '\n# ${a}\n/* '${a}' */ from t where a = ?", boundSql.getSql());
        assertEquals(Collections.singletonList("x"), AjSqlTemplate.getArgs(boundSql));
        // SQL Server：-- 行註解到 CR 或 LF 結束，單獨的 CR、CRLF 原樣保留，之後的列表引數按順序繫結
        String crTemplate = "select id from t -- ${a}\rwhere id in (${members}) -- ${a}\r\nand b = ${b} -- ${a}\nand c = ${a}";
        Map<String, Object> crValues = ctx("a", "x", "b", 3, "members", Arrays.asList(2, "6"));
        boundSql = AjSqlTemplate.parse(crTemplate, "jdbc:sqlserver://127.0.0.1:1433", crValues, null, null);
        assertEquals("select id from t -- ${a}\rwhere id in (?, ?) -- ${a}\r\nand b = ? -- ${a}\nand c = ?", boundSql.getSql());
        assertEquals(Arrays.asList(2, 6L, 3, "x"), AjSqlTemplate.getArgs(boundSql));
        // jTDS 寫法同 SQL Server，大小寫不敏感
        assertEquals(boundSql.getSql(), AjSqlTemplate.parse(crTemplate, "JDBC:JTDS:SQLSERVER://127.0.0.1:1433", crValues, null, null).getSql());
        // MySQL 對照：單獨的 CR 不結束行註解（MySQL 仍當作註解內容），註解只到 LF，CR 後的引數不繫結
        boundSql = AjSqlTemplate.parse(crTemplate, MYSQL_URL, crValues, null, null);
        assertEquals("select id from t -- ${a}\rwhere id in (${members}) -- ${a}\r\nand b = ? -- ${a}\nand c = ?", boundSql.getSql());
        assertEquals(Arrays.asList(3, "x"), AjSqlTemplate.getArgs(boundSql));
        // 非 MySQL 系：# 不是註解
        assertEquals("select a # ?", AjSqlTemplate.parse("select a # ${b}", PG_URL, ctx("b", 1), null, null).getSql());
        // 呼叫，並斷言異常：佔位符沒有閉合、巢狀，同源報引數替換不完整
        assertServiceException(() -> parse("select ${a", ctx()), AJ_DATA_SET_PARAM_INCOMPLETE);
        assertServiceException(() -> parse("select '${a'", ctx()), AJ_DATA_SET_PARAM_INCOMPLETE);
        assertServiceException(() -> parse("select ${a${b}}", ctx()), AJ_DATA_SET_PARAM_INCOMPLETE);
        // 沒有引數、空白範本
        assertEquals("select 1", parse("select 1", null).getSql());
        assertEquals("", parse(null, null).getSql());
    }

    // ========== SQL 片段 ==========

    @Test
    public void testParse_sqlFragment() {
        // 準備引數：驗證指令碼把 city_name 換成 where 條件（原版文件「不傳參則查詢全部」的寫法），片段裡引用引數自身
        Map<String, Object> raw = ctx("city_name", "北京", "n", "3");
        Map<String, Object> values = ctx("city_name", "where city_name = '${city_name}' and n > ${n}", "n", "3");
        Set<String> fragments = new HashSet<>(Collections.singletonList("city_name"));

        // 呼叫
        BoundSql boundSql = AjSqlTemplate.parse("select * from aj_report_city ${city_name} group by create_time",
                MYSQL_URL, values, raw, fragments);

        // 斷言：片段是語句結構，片段裡的引數取原始值繫結
        assertEquals("select * from aj_report_city where city_name = ? and n > ? group by create_time", boundSql.getSql());
        assertEquals(Arrays.asList("北京", 3L), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testParse_sqlFragment_emptyAndQuoted() {
        // 準備引數：片段引數 cond 為空串；片段引數 d 出現在引號裡
        Set<String> fragments = new HashSet<>(Arrays.asList("cond", "d"));
        Map<String, Object> values = ctx("cond", "", "d", "2026-01-01");

        // 呼叫
        BoundSql boundSql = AjSqlTemplate.parse("select * from t ${cond} where d = '${d}'", MYSQL_URL,
                values, ctx("cond", "x", "d", "today"), fragments);

        // 斷言：空串片段去掉條件；引號裡只是繫結值，取替換值（同源，例如指令碼把日期換成當天）
        assertEquals("select * from t  where d = ?", boundSql.getSql());
        assertEquals(Collections.singletonList("2026-01-01"), AjSqlTemplate.getArgs(boundSql));
        // 不是片段引數時，即使值像 SQL 也只是繫結值
        assertEquals(Collections.singletonList("where 1=1"), AjSqlTemplate.getArgs(AjSqlTemplate.parse("select * from t ${cond}",
                MYSQL_URL, ctx("cond", "where 1=1"), null, null)));
    }

    @Test
    public void testBind_postgresqlStringLiteralUntyped() throws SQLException {
        // 準備引數：PostgreSQL 資料來源，引號裡的引數、in 列表裡帶引號的元素、引號外的引數
        BoundSql boundSql = AjSqlTemplate.parse("select * from t where d >= '${d}' and code in (${codes}) and id = ${id} and n = ${n}",
                PG_URL, ctx("d", "2024-01-01", "codes", "'a',2", "id", "3", "n", "x"), null, null);
        PreparedStatement statement = org.mockito.Mockito.mock(PreparedStatement.class);

        // 呼叫
        AjSqlTemplate.bind(statement, boundSql);

        // 斷言：字串字面量按未指定型別繫結（同字面量由資料庫推斷型別），其餘按值的型別繫結
        org.mockito.Mockito.verify(statement).setObject(1, "2024-01-01", java.sql.Types.OTHER);
        org.mockito.Mockito.verify(statement).setObject(2, "a", java.sql.Types.OTHER);
        org.mockito.Mockito.verify(statement).setLong(3, 2L);
        org.mockito.Mockito.verify(statement).setLong(4, 3L);
        org.mockito.Mockito.verify(statement).setString(5, "x");
        // MySQL：字串字面量按字串繫結
        PreparedStatement mysql = org.mockito.Mockito.mock(PreparedStatement.class);
        AjSqlTemplate.bind(mysql, parse("select * from t where d >= '${d}'", ctx("d", "2024-01-01")));
        org.mockito.Mockito.verify(mysql).setString(1, "2024-01-01");
    }

    @Test
    public void testBind_domesticPostgresqlUrlsUntyped() throws SQLException {
        // 準備引數：瀚高、GaussDB、MogDB 的原生驅動連線串（UP-F16），同 PostgreSQL 系
        Set<String> serverNames = Collections.singleton("u");
        Map<String, Object> nullValues = ctx("u", null);
        for (String url : Arrays.asList(" JDBC:HIGHGO://h:5866/highgo", "jdbc:gaussdb://h:8000/postgres", "jdbc:opengauss://h:15432/postgres")) {
            BoundSql boundSql = AjSqlTemplate.parse("select * from t where d >= '${d}' and n = '${n}'", url,
                    ctx("d", "2024-01-01", "n", "a"), null, null);
            PreparedStatement statement = org.mockito.Mockito.mock(PreparedStatement.class);

            // 呼叫
            AjSqlTemplate.bind(statement, boundSql);

            // 斷言：字串字面量按未指定型別繫結
            org.mockito.Mockito.verify(statement).setObject(1, "2024-01-01", java.sql.Types.OTHER);
            org.mockito.Mockito.verify(statement).setObject(2, "a", java.sql.Types.OTHER);
            // 斷言：E'…' 按 PostgreSQL 系的字串字首，服務端引數為 null 時一併換成 NULL
            assertEquals("select * from t where a = NULL", AjSqlTemplate.parse("select * from t where a = E'${u}'",
                    url, nullValues, nullValues, null, serverNames).getSql(), url);
        }
        // 神通不是 PostgreSQL 系：字串字面量按字串繫結
        PreparedStatement oscar = org.mockito.Mockito.mock(PreparedStatement.class);
        AjSqlTemplate.bind(oscar, AjSqlTemplate.parse("select * from t where d >= '${d}'", "jdbc:oscar://h:2003/OSRDB",
                ctx("d", "2024-01-01"), null, null));
        org.mockito.Mockito.verify(oscar).setString(1, "2024-01-01");
    }

    // ========== 動態 SQL（UP-F15） ==========

    @Test
    public void testParse_dynamic_ifKeepsWhenHasValue() {
        // 準備引數：可選條件，--#if 獨佔一行、帶縮排
        String template = "--#dynamic\n"
                + "select id from t\n"
                + "where 1 = 1\n"
                + "  --#if status\n"
                + "  and status = ${status}\n"
                + "  --#end\n"
                + "  --#if flag\n"
                + "  and flag = ${flag}\n"
                + "  --#end\n"
                + "  --#if name\n"
                + "  and name like '%${name}%'\n"
                + "  --#end\n"
                + "  --#if ids\n"
                + "  and id in (${ids})\n"
                + "  --#end\n"
                + "order by id";

        // 呼叫：0、false 有值；空白字串、空列表沒有值
        BoundSql zero = parse(template, ctx("status", 0, "flag", false, "name", "  ", "ids", Collections.emptyList()));
        // 呼叫：都沒有值（缺失、null）
        BoundSql none = parse(template, ctx("status", null));
        // 呼叫：字串、列表有值
        BoundSql all = parse(template, ctx("name", "張", "ids", Arrays.asList(1, 2)));

        // 斷言：只保留有值的條件，指令行整行去掉；引數值仍是繫結值
        assertEquals("select id from t\nwhere 1 = 1\n  and status = ?\n  and flag = ?\norder by id", zero.getSql());
        assertEquals(Arrays.asList(0, false), AjSqlTemplate.getArgs(zero));
        assertEquals("select id from t\nwhere 1 = 1\norder by id", none.getSql());
        assertTrue(AjSqlTemplate.getArgs(none).isEmpty());
        assertEquals("select id from t\nwhere 1 = 1\n  and name like ?\n  and id in (?, ?)\norder by id", all.getSql());
        assertEquals(Arrays.asList("%張%", 1, 2), AjSqlTemplate.getArgs(all));
    }

    @Test
    public void testParse_dynamic_nestedIfElseifElse() {
        // 準備引數：巢狀的 --#if !、--#else，外層 --#elseif、--#else
        String template = "--#dynamic\n"
                + "select id from t where 1 = 1\n"
                + "--#if type\n"
                + "  --#if !sub\n"
                + "  and type = ${type}\n"
                + "  --#else\n"
                + "  and type = ${type} and sub = '${sub}'\n"
                + "  --#end\n"
                + "--#elseif kw\n"
                + "  and name like '%${kw}%'\n"
                + "--#else\n"
                + "  and status = 'A'\n"
                + "--#end\n"
                + "order by id";

        // 呼叫
        BoundSql typeOnly = parse(template, ctx("type", 1, "kw", "k"));
        BoundSql typeAndSub = parse(template, ctx("type", "2", "sub", "x"));
        BoundSql kwOnly = parse(template, ctx("kw", "k"));
        BoundSql none = parse(template, ctx());

        // 斷言：只保留第一個成立的分支；內層分支按 sub 選擇；都不成立時保留 --#else
        assertEquals("select id from t where 1 = 1\n  and type = ?\norder by id", typeOnly.getSql());
        assertEquals(Collections.singletonList(1), AjSqlTemplate.getArgs(typeOnly));
        assertEquals("select id from t where 1 = 1\n  and type = ? and sub = ?\norder by id", typeAndSub.getSql());
        assertEquals(Arrays.asList(2L, "x"), AjSqlTemplate.getArgs(typeAndSub));
        assertEquals("select id from t where 1 = 1\n  and name like ?\norder by id", kwOnly.getSql());
        assertEquals(Collections.singletonList("%k%"), AjSqlTemplate.getArgs(kwOnly));
        assertEquals("select id from t where 1 = 1\n  and status = 'A'\norder by id", none.getSql());
        assertTrue(AjSqlTemplate.getArgs(none).isEmpty());
    }

    @Test
    public void testParse_dynamic_forKeepsItemOrder() {
        // 準備引數：按關鍵字列表重複 like 條件，用 or 連線；前後各有普通引數
        String template = "--#dynamic\n"
                + "select id from t where status = '${status}'\n"
                + "--#if kws\n"
                + "and (\n"
                + "  --#for kw in kws join or\n"
                + "  name like '%${kw}%'\n"
                + "  --#end\n"
                + ")\n"
                + "--#end\n"
                + "and id > ${min}";
        String expectedSql = "select id from t where status = ?\nand (\n  name like ?\n or name like ?\n or name like ?\n)\nand id > ?";
        List<Object> expectedArgs = Arrays.asList("A", "%b%", "%a%", "%c%", 5);

        // 呼叫，並斷言：列表、陣列、逗號分隔的字串（預覽的示例值）結果相同，繫結值按列表順序，迴圈體裡的值不拼進 SQL
        for (Object kws : new Object[]{Arrays.asList("b", "a", "c"), new String[]{"b", "a", "c"}, "b, a,'c'"}) {
            BoundSql boundSql = parse(template, ctx("status", "A", "kws", kws, "min", 5));
            assertEquals(expectedSql, boundSql.getSql());
            assertEquals(expectedArgs, AjSqlTemplate.getArgs(boundSql));
        }
        // 呼叫，並斷言：列表項是 SQL 文字時仍只是繫結值
        BoundSql injected = parse(template, ctx("status", "A", "kws", Collections.singletonList("x' or '1'='1"), "min", 5));
        assertEquals("select id from t where status = ?\nand (\n  name like ?\n)\nand id > ?", injected.getSql());
        assertEquals(Arrays.asList("A", "%x' or '1'='1%", 5), AjSqlTemplate.getArgs(injected));
        // 呼叫，並斷言：空列表、空串時整段條件去掉
        assertEquals("select id from t where status = ?\nand id > ?",
                parse(template, ctx("status", "A", "kws", "", "min", 5)).getSql());
    }

    @Test
    public void testParse_dynamic_forWithIfSkipsBlankItems() {
        // 準備引數：迴圈體裡按目前項判斷；數字串按數字繫結
        String template = "--#dynamic\n"
                + "select id from t where\n"
                + "--#for v in vals join or\n"
                + "  --#if v\n"
                + "  id = ${v}\n"
                + "  --#end\n"
                + "--#end";

        // 呼叫
        BoundSql boundSql = parse(template, ctx("vals", Arrays.asList(3, null, "", 0, "7")));

        // 斷言：null、空串這兩項的迴圈體為空，不留下連續的 or；0 有值
        assertEquals("select id from t where\n  id = ?\n or id = ?\n or id = ?\n", boundSql.getSql());
        assertEquals(Arrays.asList(3, 0, 7L), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testParse_dynamic_nestedForAndShadow() {
        // 準備引數：巢狀迴圈，內層用同名變數；迴圈結束後變數恢復為同名引數
        String template = "--#dynamic\n"
                + "select ${x} as a from t where\n"
                + "--#for x in groups join and\n"
                + "(\n"
                + "--#for x in x join ,\n"
                + "${x}\n"
                + "--#end\n"
                + ")\n"
                + "--#end\n"
                + "and b = ${x}";

        // 呼叫
        BoundSql boundSql = parse(template, ctx("x", "p", "groups", Arrays.asList(Arrays.asList(1, 2), Collections.singletonList(3))));

        // 斷言：外層按組、內層按組內元素，繫結順序同列表順序
        assertEquals("select ? as a from t where\n(\n?\n , ?\n)\n and (\n?\n)\nand b = ?", boundSql.getSql());
        assertEquals(Arrays.asList("p", 1, 2, 3, "p"), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testParse_dynamic_serverListItemsBoundAsServerValues() {
        // 準備引數：登入使用者的角色標識列表，與普通引數列表對比
        String template = "--#dynamic\n"
                + "select id from t where\n"
                + "--#for r in %s join or\n"
                + "role = ${r}\n"
                + "--#end";
        Map<String, Object> values = ctx("loginRoleCodes", Arrays.asList("001", "1"), "codes", "001, 1");

        // 呼叫
        BoundSql server = AjSqlTemplate.parse(String.format(template, "loginRoleCodes"), MYSQL_URL, values, values, null,
                Collections.singleton("loginRoleCodes"));
        BoundSql normal = AjSqlTemplate.parse(String.format(template, "codes"), MYSQL_URL, values, values, null,
                Collections.singleton("loginRoleCodes"));

        // 斷言：服務端引數的項原樣按字串繫結；普通引數的項同引號外的規則，數字串轉數字
        assertEquals("select id from t where\nrole = ?\n or role = ?\n", server.getSql());
        assertEquals(Arrays.asList("001", "1"), AjSqlTemplate.getArgs(server));
        assertEquals(Arrays.asList(1L, 1L), AjSqlTemplate.getArgs(normal));
    }

    @Test
    public void testParse_dynamic_emptyListInStillNull() {
        // 呼叫，並斷言：動態 SQL 裡沒有用 --#if 包起來的 in 列表，空列表照舊為 in (NULL)
        BoundSql boundSql = parse("--#dynamic\nselect id from t where id in (${ids})", ctx("ids", Collections.emptyList()));
        assertEquals("select id from t where id in (NULL)", boundSql.getSql());
        assertTrue(AjSqlTemplate.getArgs(boundSql).isEmpty());
    }

    @Test
    public void testParse_notDynamic_unchanged() {
        // 準備引數：沒有 --#dynamic 的舊 SQL 裡碰巧有 --# 註解
        String template = "select id from t where 1 = 1\n--#if a\n and a = ${a}\n--#end\n and id in (${ids})";
        Map<String, Object> values = ctx("a", null, "ids", Collections.emptyList());

        // 呼叫，並斷言：註解原樣保留，佔位符同原來繫結（null 為 NULL、空列表為 NULL）
        BoundSql old = parse(template, values);
        assertEquals("select id from t where 1 = 1\n--#if a\n and a = NULL\n--#end\n and id in (NULL)", old.getSql());
        assertTrue(AjSqlTemplate.getArgs(old).isEmpty());
        // 呼叫，並斷言：--#dynamic 不在第一行、後面還有其他文字時都不開啟
        assertEquals("select 1\n--#dynamic\n" + old.getSql(), parse("select 1\n--#dynamic\n" + template, values).getSql());
        assertEquals("--#dynamic on\n" + old.getSql(), parse("--#dynamic on\n" + template, values).getSql());
    }

    @Test
    public void testParse_dynamic_directiveOnlyOutsideStringsAndComments() {
        // 呼叫：字串、塊註解、普通行註解裡的 --#，以及 SQL 片段裡的 --#
        BoundSql boundSql = parse("--#dynamic\nselect '--#if x' as a /* --#end */ from t\n-- --#else\nwhere b = ${b}", ctx("b", 1));
        Map<String, Object> values = ctx("cond", "and c = ${c} --#end", "c", 2);
        BoundSql fragment = AjSqlTemplate.parse("--#dynamic\nselect id from t where 1 = 1 ${cond}", MYSQL_URL, values,
                values, Collections.singleton("cond"));

        // 斷言：都不是指令，原樣保留
        assertEquals("select '--#if x' as a /* --#end */ from t\n-- --#else\nwhere b = ?", boundSql.getSql());
        assertEquals("select id from t where 1 = 1 and c = ? --#end", fragment.getSql());
        assertEquals(Collections.singletonList(2), AjSqlTemplate.getArgs(fragment));
    }

    @Test
    public void testParse_dynamic_invalid() {
        // 呼叫，並斷言異常：沒有閉合、多餘的結束、else 之後的分支、無法識別的指令、迴圈裡的 else、不支援的分隔符
        String[] templates = {
                "select 1\n--#if a\nand 1",
                "select 1\n--#end",
                "select 1\n--#if a\n--#else\n--#elseif b\n--#end",
                "select 1\n--#unless a\n--#end",
                "select 1\n--#if ${a}\n--#end",
                "select 1\n--#for x in xs\n${x}\n--#else\n--#end",
                "select 1\n--#for x in xs join ;\n--#end",
                "select 1\n--#for x in xs\n${x}",
                // 外層 --#if 不成立、內層列表為空：結構錯誤照樣報出，不隨引數值時有時無
                "select 1\n--#if a\n--#for x in xs\n--#end",
        };
        for (String template : templates) {
            assertServiceExceptionCode(() -> parse("--#dynamic\n" + template, ctx()), AJ_DATA_SET_SQL_DYNAMIC_INVALID);
        }
        // 呼叫，並斷言異常：不成立的分支裡的繫結錯誤同樣報出
        assertServiceExceptionCode(() -> parse("--#dynamic\nselect 1\n--#if a\nselect `${a}`\n--#end", ctx()),
                AJ_DATA_SET_SQL_TEMPLATE_INVALID);
    }

    @Test
    public void testParse_dynamic_inListDecidedAfterExpansion() {
        // 準備引數：指令寫在 in 括號裡，保留的分支只有 ${ids}
        String template = "--#dynamic\nselect id from t where id in (\n--#if ids\n${ids}\n--#else\nNULL\n--#end\n) order by id";

        // 呼叫，並斷言：展開後是 in 括號裡的唯一元素，逗號分隔的字串照舊拆成多個值，帶引號的元素按字串
        BoundSql csv = parse(template, ctx("ids", "2,3"));
        assertEquals("select id from t where id in (\n?, ?\n) order by id", csv.getSql());
        assertEquals(Arrays.asList(2L, 3L), AjSqlTemplate.getArgs(csv));
        assertEquals(Arrays.asList("007", "a"), AjSqlTemplate.getArgs(parse(template, ctx("ids", "'007', 'a'"))));
        // 呼叫，並斷言：沒有值時走 --#else
        BoundSql none = parse(template, ctx("ids", ""));
        assertEquals("select id from t where id in (\nNULL\n) order by id", none.getSql());
        assertTrue(AjSqlTemplate.getArgs(none).isEmpty());

        // 準備引數：括號裡另有按條件保留的元素
        String withExtra = "--#dynamic\nselect id from t where id in (\n${ids}\n--#if extra\n, ${extra}\n--#end\n)";
        // 呼叫，並斷言：保留了其他元素時同單個值（同 in (${ids}, ${extra})）；沒有保留時仍是唯一元素
        BoundSql extra = parse(withExtra, ctx("ids", "2,3", "extra", 9));
        assertEquals("select id from t where id in (\n?\n, ?\n)", extra.getSql());
        assertEquals(Arrays.asList("2,3", 9), AjSqlTemplate.getArgs(extra));
        BoundSql noExtra = parse(withExtra, ctx("ids", "2,3"));
        assertEquals("select id from t where id in (\n?, ?\n)", noExtra.getSql());
        assertEquals(Arrays.asList(2L, 3L), AjSqlTemplate.getArgs(noExtra));

        // 呼叫，並斷言：in 括號裡用 --#for 逐項寫時，每一項都不是唯一元素，同單個值
        BoundSql loop = parse("--#dynamic\nselect id from t where id in (\n--#for i in ids join ,\n${i}\n--#end\n)",
                ctx("ids", "2,3"));
        assertEquals("select id from t where id in (\n?\n , ?\n)", loop.getSql());
        assertEquals(Arrays.asList(2L, 3L), AjSqlTemplate.getArgs(loop));
    }

    @Test
    public void testParse_dynamic_forQuotedCsvItemsKeepStrings() {
        // 準備引數：迴圈項在引號外、引號裡各用一次；逗號分隔的字串裡有帶引號、不帶引號、空的元素
        String template = "--#dynamic\n"
                + "select id from t where\n"
                + "--#for c in codes join or\n"
                + "--#if c\n"
                + "(code = ${c} or name = '${c}')\n"
                + "--#end\n"
                + "--#end";

        // 呼叫
        BoundSql boundSql = parse(template, ctx("codes", "'007', 008, '', 'O''Brien'"));

        // 斷言：帶引號的元素引號內外都按字串（保留前導零、還原轉義的引號），'' 沒有值；不帶引號的元素引號外按數字
        assertEquals("select id from t where\n(code = ? or name = ?)\n or (code = ? or name = ?)\n or (code = ? or name = ?)\n",
                boundSql.getSql());
        assertEquals(Arrays.asList("007", "007", 8L, "008", "O'Brien", "O'Brien"), AjSqlTemplate.getArgs(boundSql));
        // 斷言：PostgreSQL 系同 in 列表的帶引號元素，按未指定型別繫結
        BoundSql pg = AjSqlTemplate.parse(template, PG_URL, ctx("codes", "'007'"), null, null);
        assertEquals(JdbcType.OTHER, pg.getParameterMappings().get(0).getJdbcType());
    }

    @Test
    public void testParse_dynamic_postgresqlDollarQuoted() {
        // 準備引數：不帶 tag、帶 tag 的美元引用裡有 --# 指令、單引號、換行
        String template = "--#dynamic\nselect $$ a --#end ' $$ as a, $fn$ x\n--#else\n--#end\n $fn$ as b from t\n"
                + "--#if id\nwhere id = ${id}\n--#end";

        // 呼叫，並斷言：美元引用原樣保留，裡面的 --# 不是指令；外面的指令照常
        BoundSql boundSql = AjSqlTemplate.parse(template, PG_URL, ctx("id", 1), null, null);
        assertEquals("select $$ a --#end ' $$ as a, $fn$ x\n--#else\n--#end\n $fn$ as b from t\nwhere id = ?\n", boundSql.getSql());
        assertEquals(Collections.singletonList(1), AjSqlTemplate.getArgs(boundSql));
        // 呼叫，並斷言異常：美元引用裡的佔位符繫結不上，報錯
        assertServiceExceptionCode(() -> AjSqlTemplate.parse("--#dynamic\nselect $q$ ${id} $q$", PG_URL, ctx("id", 1), null, null),
                AJ_DATA_SET_SQL_TEMPLATE_INVALID);
        // 呼叫，並斷言：舊模式（沒有 --#dynamic）同原來，美元引用不單獨識別
        BoundSql old = AjSqlTemplate.parse("select $$ '${id}' $$", PG_URL, ctx("id", 1), null, null);
        assertEquals("select $$ ? $$", old.getSql());
        // 呼叫，並斷言：${ 是佔位符，不是美元引用
        assertEquals("select ?", AjSqlTemplate.parse("--#dynamic\nselect ${id}", PG_URL, ctx("id", 1), null, null).getSql());
    }

    @Test
    public void testParse_dynamic_discardedNotExpanded() {
        // 準備引數：記錄取值；不成立的分支裡有大列表的迴圈、SQL 片段、引號裡的佔位符、巢狀的 --#if
        List<Object> big = new ArrayList<>();
        for (int i = 0; i < 100000; i++) {
            big.add(i);
        }
        List<Object> readNames = new ArrayList<>();
        Map<String, Object> values = new HashMap<String, Object>() {
            @Override
            public Object get(Object key) {
                readNames.add(key);
                return super.get(key);
            }
        };
        values.put("big", big);
        values.put("frag", "and 1 = 1");
        values.put("inner", "x");
        values.put("loginUsername", null);
        String template = "--#dynamic\nselect 1\n--#if flag\n--#for i in big join or\nid = ${i} ${frag}\n--#end\n"
                + "and name like '%${name}%' and owner = '${loginUsername}'\n"
                + "--#if inner\nand a = '${inner}'\n--#elseif !other\nand b = 1\n--#end\n--#end";

        // 呼叫
        BoundSql boundSql = AjSqlTemplate.parse(template, MYSQL_URL, values, ctx("frag", "and 1 = 1"), Collections.singleton("frag"),
                Collections.singleton("loginUsername"));

        // 斷言：只取了外層條件的值；迴圈列表、片段、引號裡的佔位符、巢狀 --#if 的條件都沒有取值
        assertTrue(AjSqlTemplate.getArgs(boundSql).isEmpty());
        assertEquals("select 1\n", boundSql.getSql());
        assertEquals(Collections.singletonList("flag"), readNames);
    }

    @Test
    public void testParse_dynamic_executeOnH2() throws SQLException {
        // 準備引數：H2 記憶體庫，編號字串帶前導零
        String url = "jdbc:h2:mem:ajsqldyn_" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1";
        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("create table t(id int, code varchar(10))");
                statement.execute("insert into t values (1, '007'), (2, '7'), (3, '008'), (4, '8')");
            }
            BoundSql in = AjSqlTemplate.parse("--#dynamic\nselect id from t where id in (\n--#if ids\n${ids}\n--#else\nNULL\n--#end\n)"
                    + " order by id", url, ctx("ids", "2,3"), null, null);
            BoundSql loop = AjSqlTemplate.parse("--#dynamic\nselect id from t where\n--#for c in codes join or\ncode = ${c}\n--#end\n"
                    + "order by id", url, ctx("codes", "'007', '008'"), null, null);

            // 呼叫，並斷言：in 括號裡的指令不影響拆分；帶引號的迴圈項按字串比較，不會匹配 7、8
            assertEquals(Arrays.asList(2, 3), queryIds(connection, in));
            assertEquals(Arrays.asList(1, 3), queryIds(connection, loop));
        }
    }

    @Test
    public void testParse_dynamic_countAndPageShareBinding() {
        // 準備引數：PostgreSQL，分支 + 迴圈
        String template = "--#dynamic\n"
                + "select id from t where 1 = 1\n"
                + "--#if status\n"
                + "and status = '${status}'\n"
                + "--#end\n"
                + "--#if ids\n"
                + "and id in (\n"
                + "--#for id in ids join ,\n"
                + "${id}\n"
                + "--#end\n"
                + ")\n"
                + "--#end\n"
                + "order by id";
        BoundSql boundSql = AjSqlTemplate.parse(template, PG_URL, ctx("status", "A", "ids", Arrays.asList(9, 8)), null, null);

        // 呼叫：同 AjJdbcManager#query，count 與當頁基於同一次解析
        BoundSql count = AjSqlTemplate.wrap(boundSql, "select count(1) as count from (", "\n) as gaeaExecute");
        BoundSql page = AjSqlTemplate.paginate(boundSql, new PostgreDialect(), 10, 5);

        // 斷言：count、當頁的範本部分完全相同；分頁的繫結值追加在範本的繫結值之後
        String body = "select id from t where 1 = 1\nand status = ?\nand id in (\n?\n , ?\n)\norder by id";
        assertEquals("select count(1) as count from (" + body + "\n) as gaeaExecute", count.getSql());
        assertEquals(body + "\n LIMIT ? OFFSET ?", page.getSql());
        assertEquals(Arrays.asList("A", 9, 8), AjSqlTemplate.getArgs(count));
        assertEquals(Arrays.asList("A", 9, 8, 5L, 10L), AjSqlTemplate.getArgs(page));
    }

    @Test
    public void testParse_manyPlaceholders_inListAndPageUnchanged() {
        // 準備引數：常見批次查詢規模的長 SQL，10000 個引號外佔位符：in 括號裡的唯一元素、單值、
        // 前面是 bin ( 的單值（in 前緊挨識別符號字元不是 in 列表）、in 括號裡還有其他元素的單值
        StringBuilder template = new StringBuilder("select id from t where 1 = 1");
        StringBuilder expected = new StringBuilder("select id from t where 1 = 1");
        Map<String, Object> values = new HashMap<>();
        List<Object> expectedArgs = new ArrayList<>();
        for (int i = 0; i < 10000; i++) {
            String name = "p" + i;
            if (i % 100 == 0) {
                template.append("\n or id IN ( ${").append(name).append("} )");
                expected.append("\n or id IN ( ?, ? )");
                values.put(name, i + ",'" + i + "'");
                expectedArgs.add((long) i);
                expectedArgs.add(String.valueOf(i));
            } else if (i % 3 == 1) {
                template.append(" or code = ${").append(name).append('}');
                expected.append(" or code = ?");
                values.put(name, "c" + i);
                expectedArgs.add("c" + i);
            } else if (i % 3 == 2) {
                template.append(" or bin (${").append(name).append("})");
                expected.append(" or bin (?)");
                values.put(name, "1,2");
                expectedArgs.add("1,2");
            } else {
                template.append(" or code in(x, ${").append(name).append("})");
                expected.append(" or code in(x, ?)");
                values.put(name, "a,b");
                expectedArgs.add("a,b");
            }
        }

        // 呼叫：同 AjJdbcManager#query，解析後分頁
        BoundSql boundSql = AjSqlTemplate.parse(template.toString(), PG_URL, values, null, null);
        BoundSql page = AjSqlTemplate.paginate(boundSql, new PostgreDialect(), 10, 5);

        // 斷言：結果同逐個繫結；分頁的繫結值追加在範本的繫結值之後
        assertEquals(expected.toString(), boundSql.getSql());
        assertEquals(expectedArgs, AjSqlTemplate.getArgs(boundSql));
        assertEquals(expected + "\n LIMIT ? OFFSET ?", page.getSql());
        List<Object> pageArgs = new ArrayList<>(expectedArgs);
        pageArgs.addAll(Arrays.asList(5L, 10L));
        assertEquals(pageArgs, AjSqlTemplate.getArgs(page));
    }

    @Test
    public void testParse_dynamic_manyInListsDecidedAfterExpansion() {
        // 準備引數：動態 SQL 裡 2000 處待定的 in 列表，交替為括號裡的唯一元素、括號裡另有元素
        StringBuilder template = new StringBuilder("--#dynamic\nselect id from t where 1 = 1");
        StringBuilder expected = new StringBuilder("select id from t where 1 = 1");
        Map<String, Object> values = new HashMap<>();
        List<Object> expectedArgs = new ArrayList<>();
        for (int i = 0; i < 2000; i++) {
            String name = "p" + i;
            values.put(name, i + "," + (i + 1));
            template.append("\nor id in (\n--#if ").append(name).append("\n${").append(name).append("}\n--#end\n");
            if (i % 2 == 0) {
                template.append(')');
                expected.append("\nor id in (\n?, ?\n)");
                expectedArgs.add((long) i);
                expectedArgs.add((long) (i + 1));
            } else {
                template.append(", 0)");
                expected.append("\nor id in (\n?\n, 0)");
                expectedArgs.add(i + "," + (i + 1));
            }
        }

        // 呼叫
        BoundSql boundSql = AjSqlTemplate.parse(template.toString(), MYSQL_URL, values, values, null);

        // 斷言：每處按展開後的 SQL 判斷，標記與繫結值一一對應
        assertEquals(expected.toString(), boundSql.getSql());
        assertEquals(expectedArgs, AjSqlTemplate.getArgs(boundSql));
    }

    // ========== 繫結、包裝 ==========

    @Test
    public void testBindAndWrap_executeOnH2() throws SQLException {
        // 準備引數：H2 記憶體庫
        String url = "jdbc:h2:mem:ajsql_" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1";
        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("create table t(id int, name varchar(20), d date)");
                statement.execute("insert into t values (1, 'a', date '2024-01-01'), (2, 'b''x', date '2024-02-01'), (3, null, null)");
            }
            BoundSql boundSql = AjSqlTemplate.parse("select id from t where (name = '${name}' or id in (${ids}) or d >= '${d}'"
                    + " or name = ${missing}) and id < ${max} order by id", url, ctx("name", "b'x", "ids", "1", "d", "2024-02-01",
                    "max", "9"), null, null);
            BoundSql count = AjSqlTemplate.wrap(boundSql, "select count(1) from (", "\n) as c");

            // 呼叫，並斷言：字串、列表、日期字串、NULL、數字都能繫結執行
            assertEquals(Arrays.asList(1, 2), queryIds(connection, boundSql));
            assertEquals(Collections.singletonList(2), queryIds(connection, count));
        }
    }

    private static List<Integer> queryIds(Connection connection, BoundSql boundSql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(boundSql.getSql())) {
            AjSqlTemplate.bind(statement, boundSql);
            List<Integer> ids = new ArrayList<>();
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt(1));
                }
            }
            return ids;
        }
    }

}
