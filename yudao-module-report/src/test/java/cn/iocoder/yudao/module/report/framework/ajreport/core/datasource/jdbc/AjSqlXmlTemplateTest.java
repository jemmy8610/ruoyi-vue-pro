package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc;

import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlSource;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.ibatis.scripting.xmltags.XMLLanguageDriver;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceExceptionCode;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DATA_SET_SQL_XML_INVALID;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjSqlXmlTemplate} 的單元測試類（AF.35）
 *
 * 語義對照：合法範本用 AJ-Report Pro 實際使用的 MyBatis XMLLanguageDriver（AbstractProcess#parseToBoundSql 同樣包一層 &lt;script&gt;）
 * 解析出 SQL 與繫結值，和 {@link AjSqlTemplate#parse} 的結果比對（空白規整後相同）。表名、欄位名都是合成的
 *
 * @author 芋道原始碼
 */
public class AjSqlXmlTemplateTest extends BaseMockitoUnitTest {

    private static final String MYSQL_URL = "jdbc:mysql://127.0.0.1:3306/db";
    private static final String PG_URL = "jdbc:postgresql://127.0.0.1:5432/db";
    private static final String SQLSERVER_URL = "jdbc:sqlserver://127.0.0.1:1433;databaseName=db";

    private static Map<String, Object> ctx(Object... keyValues) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    private static BoundSql parse(String template, Map<String, Object> values) {
        return AjSqlTemplate.parse(template, MYSQL_URL, values, values, null, null);
    }

    private static String normalize(String sql) {
        return sql.replaceAll("\\s+", " ").trim();
    }

    /**
     * MyBatis 的結果：[規整後的 SQL, 繫結值]
     */
    private static List<Object> mybatis(String template, Map<String, Object> params) {
        Configuration configuration = new Configuration();
        SqlSource source = new XMLLanguageDriver().createSqlSource(configuration, "<script>" + template + "</script>", Map.class);
        BoundSql boundSql = source.getBoundSql(params);
        MetaObject meta = configuration.newMetaObject(params);
        List<Object> args = new ArrayList<>();
        for (ParameterMapping mapping : boundSql.getParameterMappings()) {
            String property = mapping.getProperty();
            args.add(boundSql.hasAdditionalParameter(property) ? boundSql.getAdditionalParameter(property) : meta.getValue(property));
        }
        return Arrays.asList(normalize(boundSql.getSql()), args);
    }

    private static List<Object> ours(String template, Map<String, Object> params) {
        BoundSql boundSql = parse(template, params);
        return Arrays.asList(normalize(boundSql.getSql()), AjSqlTemplate.getArgs(boundSql));
    }

    private static void assertSameAsMybatis(String template, Map<String, Object> params) {
        assertEquals(mybatis(template, params), ours(template, params), "範本：" + template + "，引數：" + params);
    }

    // ========== 與 MyBatis 對照 ==========

    @Test
    public void testIf_sameAsMybatis() {
        String template = "select id, amount from t_demo_order where 1 = 1\n"
                + "<if test=\"status != null and status != ''\">\n  and status = #{status}\n</if>\n"
                + "<if test=\"minAmount != null and minAmount &gt; 0\">\n  and amount &gt;= #{minAmount}\n</if>\n"
                + "order by id";
        assertSameAsMybatis(template, ctx("status", "PAID", "minAmount", 10));
        assertSameAsMybatis(template, ctx("status", "", "minAmount", 0));
        assertSameAsMybatis(template, ctx("status", null, "minAmount", null));
        assertSameAsMybatis(template, ctx());
        // 斷言：可選條件不成立時整段不出現，值仍是 ?
        assertEquals(Arrays.asList("select id, amount from t_demo_order where 1 = 1 and status = ? order by id",
                Collections.singletonList("PAID")), ours(template, ctx("status", "PAID")));
    }

    @Test
    public void testWhere_sameAsMybatis() {
        String template = "select id from t_demo_order\n<where>\n"
                + "  <if test=\"status != null\">AND status = #{status}</if>\n"
                + "  <if test=\"region != null\">\n  and region = #{region}\n  </if>\n"
                + "  <if test=\"keyword != null\">OR name = #{keyword}</if>\n"
                + "</where>";
        assertSameAsMybatis(template, ctx("status", "PAID", "region", "east"));
        assertSameAsMybatis(template, ctx("region", "east"));
        assertSameAsMybatis(template, ctx("keyword", "k"));
        assertSameAsMybatis(template, ctx());
        // 斷言：沒有條件時不出現 WHERE；開頭的 AND、OR 去掉
        assertEquals("select id from t_demo_order", ours(template, ctx()).get(0));
        assertEquals("select id from t_demo_order WHERE region = ?", ours(template, ctx("region", "east")).get(0));
    }

    @Test
    public void testTrim_sameAsMybatis() {
        String template = "select id from t_demo_order\n"
                + "<trim prefix=\"WHERE\" prefixOverrides=\"AND |OR \">\n"
                + "  <if test=\"a != null\">and col_a = #{a}</if>\n"
                + "  <if test=\"b != null\">or col_b = #{b}</if>\n"
                + "</trim>\n"
                + "group by <trim suffixOverrides=\",\"><if test=\"g1\">col_a,</if><if test=\"g2\">col_b,</if></trim>";
        assertSameAsMybatis(template, ctx("a", 1, "b", 2, "g1", true, "g2", true));
        assertSameAsMybatis(template, ctx("b", 2, "g1", true, "g2", false));
        assertSameAsMybatis(template, ctx("g1", false, "g2", true));
    }

    @Test
    public void testChoose_sameAsMybatis() {
        String template = "select id from t_demo_order where 1 = 1\n<choose>\n"
                + "  <when test=\"status != null\">and status = #{status}</when>\n"
                + "  <when test=\"includeClosed == null or !includeClosed\">and status &lt;&gt; 'CLOSED'</when>\n"
                + "  <otherwise>and amount &gt; 0</otherwise>\n"
                + "</choose>";
        assertSameAsMybatis(template, ctx("status", "PAID", "includeClosed", true));
        assertSameAsMybatis(template, ctx("includeClosed", false));
        assertSameAsMybatis(template, ctx("includeClosed", true));
    }

    @Test
    public void testForeach_sameAsMybatis() {
        String template = "select id from t_demo_order where 1 = 1\n"
                + "<if test=\"ids != null and ids.size() > 0\">\n"
                + "  and id in <foreach collection=\"ids\" item=\"id\" index=\"i\" open=\"(\" separator=\",\" close=\")\">#{id}</foreach>\n"
                + "</if>\n"
                + "<if test=\"items != null\">\n"
                + "  and (<foreach collection=\"items\" item=\"it\" separator=\" or \">(code = #{it.code} and qty &gt; #{it.qty})</foreach>)\n"
                + "</if>";
        assertSameAsMybatis(template, ctx("ids", Arrays.asList(3, 1, 2)));
        assertSameAsMybatis(template, ctx("ids", Collections.emptyList()));
        assertSameAsMybatis(template, ctx("ids", Collections.singletonList(7)));
        assertSameAsMybatis(template, ctx("items", Arrays.asList(ctx("code", "A1", "qty", 2), ctx("code", "B2", "qty", 5))));
        // 斷言：空集合時 open、close 都不出現
        assertEquals("select id from t_demo_order where 1 = 1 and id in",
                ours("select id from t_demo_order where 1 = 1 and id in <foreach collection=\"ids\" item=\"id\" open=\"(\" "
                        + "separator=\",\" close=\")\">#{id}</foreach>", ctx("ids", Collections.emptyList())).get(0));
    }

    @Test
    public void testForeach_mapAndNestedIf_sameAsMybatis() {
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("col_a", "x");
        filters.put("col_b", null);
        filters.put("col_c", "z");
        String template = "select id from t_demo_order where 1 = 1\n"
                + "<foreach collection=\"filters\" index=\"key\" item=\"value\">"
                + "<if test=\"value != null\"> and tag_value = #{value}</if></foreach>\n"
                + "<foreach collection=\"ids\" item=\"id\" open=\" and id in (\" separator=\",\" close=\")\">"
                + "<if test=\"id != null\">#{id}</if></foreach>";
        assertSameAsMybatis(template, ctx("filters", filters, "ids", Arrays.asList(null, 4, 5)));
    }

    @Test
    public void testBindAndCdata_sameAsMybatis() {
        String template = "select id from t_demo_order\n<where>\n"
                + "  <if test=\"keyword != null and keyword.trim() != ''\">\n"
                + "    <bind name=\"pattern\" value=\"'%' + keyword.trim() + '%'\"/>\n"
                + "    and name like #{pattern}\n  </if>\n"
                + "  <if test=\"maxAmount != null\"><![CDATA[ and amount < #{maxAmount} ]]></if>\n"
                + "  <if test=\"name != null and name.length() &gt;= 2\">and nick = #{name,jdbcType=VARCHAR}</if>\n"
                + "</where>";
        assertSameAsMybatis(template, ctx("keyword", " abc ", "maxAmount", 100, "name", "bob"));
        assertSameAsMybatis(template, ctx("keyword", "  ", "name", "b"));
    }

    @Test
    public void testScriptWrapper_sameAsUnwrapped() {
        String body = "select id from t_demo_order <where><if test=\"status != null\">and status = #{status}</if></where>";
        Map<String, Object> params = ctx("status", "PAID");
        assertEquals(ours(body, params), ours("  <script>" + body + "</script>\n", params));
        assertSameAsMybatis(body, params);
    }

    // ========== 芋道規則：值只繫結，${} 不是文字替換 ==========

    @Test
    public void testValues_neverParsedAsSqlOrTags() {
        // 呼叫：引數值裡有引號、註解、標籤、佔位符
        String evil = "x' or '1'='1 -- <if test=\"1\">${a}</if> #{a}";
        BoundSql boundSql = parse("select id from t_demo_order <where><if test=\"name != null\">and name = #{name}"
                + " and nick = '${name}' and code = ${name}</if></where>", ctx("name", evil, "a", "A"));

        // 斷言：語句結構不變，引數值原樣作為 3 個繫結值
        assertEquals("select id from t_demo_order WHERE name = ? and nick = ? and code = ?", normalize(boundSql.getSql()));
        assertEquals(Arrays.asList(evil, evil, evil), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testDollar_isBindingNotTextSubstitution() {
        // 呼叫：Pro 裡 ${} 是文字替換（order by ${col} 會拼進列名），這裡仍按芋道規則繫結
        BoundSql boundSql = parse("select id from t_demo_order <where><if test=\"id != null\">id = ${id}</if></where>"
                + " order by ${col}", ctx("id", "7", "col", "amount desc"));

        // 斷言：都是繫結值；引號外數字串按數字
        assertEquals("select id from t_demo_order WHERE id = ? order by ?", normalize(boundSql.getSql()));
        assertEquals(Arrays.asList(7L, "amount desc"), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testHash_bindsRawValue() {
        // 呼叫：#{} 原樣繫結（同 MyBatis），${} 引號外數字串轉數字、in 裡按逗號拆分
        BoundSql boundSql = parse("select id from t_demo_order where code = #{code} and code2 = ${code}"
                + " and region in (#{regions}) and region2 in (${regions})", ctx("code", "007", "regions", "a,b"));

        assertEquals("select id from t_demo_order where code = ? and code2 = ? and region in (?) and region2 in (?, ?)",
                boundSql.getSql());
        assertEquals(Arrays.asList("007", 7L, "a,b", "a", "b"), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testForeach_stringListAndServerItems() {
        // 呼叫：前端傳逗號分隔的字串；服務端引數（登入使用者變數）的列表
        Map<String, Object> values = ctx("codes", "'007', 8", "loginRoleCodes", Arrays.asList("001", "1"));
        BoundSql boundSql = AjSqlTemplate.parse("select id from t_demo_order where code in "
                        + "<foreach collection=\"codes\" item=\"c\" open=\"(\" separator=\",\" close=\")\">${c}</foreach>"
                        + " and role in <foreach collection=\"loginRoleCodes\" item=\"r\" open=\"(\" separator=\",\" close=\")\">${r}</foreach>",
                MYSQL_URL, values, values, null, Collections.singleton("loginRoleCodes"));

        // 斷言：帶引號的元素按字串，不帶的數字串按數字；服務端引數的項不轉數字
        // 同 MyBatis：foreach 的 open、各項、separator、close 之間補空格
        assertEquals("select id from t_demo_order where code in ( ? , ? ) and role in ( ? , ? )", normalize(boundSql.getSql()));
        assertEquals(Arrays.asList("007", 8L, "001", "1"), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testFragment_onlyFromDeclaredScriptParam() {
        // 呼叫：sql 型別引數（驗證指令碼返回的片段）寫在 if 裡；片段文字里的標籤不再展開
        Map<String, Object> values = ctx("cond", "and amount > ${min} <if test=\"1\">x</if>", "min", "5", "on", true);
        BoundSql boundSql = AjSqlTemplate.parse("select id from t_demo_order where 1 = 1 <if test=\"on\">${cond}</if>",
                MYSQL_URL, values, values, Collections.singleton("cond"), null);

        // 斷言：片段按原規則拼入，片段裡的佔位符仍繫結；片段裡的 <if> 原樣（交給資料庫），不是標籤
        assertEquals("select id from t_demo_order where 1 = 1 and amount > ? <if test=\"1\">x</if>", normalize(boundSql.getSql()));
        assertEquals(Collections.singletonList(5L), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testPlainSql_notTreatedAsXml() {
        // 呼叫：沒有標籤、#{} 的 SQL：小於號、&lt; 文字、--#dynamic 原樣
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select * from t where a < 1 and b <> 2 and c = '&lt;'"));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("--#dynamic\nselect 1\n--#if a\nand a = ${a}\n--#end"));
        BoundSql boundSql = parse("select * from t where a < ${a} and c = '&lt;'", ctx("a", 1));
        assertEquals("select * from t where a < ? and c = '&lt;'", boundSql.getSql());
        // 呼叫：XML 模式下不認識的 < 原樣保留
        BoundSql xml = parse("select * from t where a < #{a} and b <> 2 <if test=\"a &lt; 5\">and c <= 3</if>", ctx("a", 1));
        assertEquals("select * from t where a < ? and b <> 2 and c <= 3", normalize(xml.getSql()));
    }

    @Test
    public void testExpression_numericAndStringCompare() {
        // 呼叫：數字與數字串按數值比較；'' 與 0 不相等（OGNL 會當作相等，見類註解）
        String template = "select 1 <where><if test=\"n == 10\"> and a = 1</if><if test=\"s == 10\"> and b = 1</if>"
                + "<if test=\"z == ''\"> and c = 1</if><if test=\"s gt 9 and s lte '10'\"> and d = 1</if></where>";
        assertEquals("select 1 WHERE a = 1 and b = 1 and d = 1", normalize(parse(template, ctx("n", 10, "s", "10", "z", 0)).getSql()));
    }

    // ========== 安全與錯誤 ==========

    @Test
    public void testExpression_noStaticOrMethodOrConstructor() {
        for (String test : Arrays.asList("@java.lang.Runtime@getRuntime() != null", "new java.io.File('a') != null",
                "name.getClass() != null", "name.toString() != null", "#this != null", "a = 1", "{1, 2}.size() > 0",
                "name.size(1) > 0", "T(java.lang.System).exit(0)")) {
            assertServiceExceptionCode(() -> parse("select 1 <if test=\"" + test.replace("\"", "&quot;") + "\">x</if>",
                    ctx("name", "n")), AJ_DATA_SET_SQL_XML_INVALID);
        }
    }

    @Test
    public void testXml_noDtdEntityOrUnsupportedTags() {
        for (String template : Arrays.asList(
                "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><if test=\"a\">&e;</if>",
                "<?xml version=\"1.0\"?><if test=\"a\">x</if>",
                "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><script>select &e;</script>",
                "<?xml version=\"1.0\"?><script>select 1</script>", "select 1 <!entity e 'x'>",
                "select 1 <include refid=\"base\"/>", "update t <set>a = #{a}</set>", "select 1 <sql id=\"x\">a</sql>",
                "select 1 <if test=\"a\">x", "select 1 </if>", "select 1 <if test=\"a\">x</where>",
                "select 1 <when test=\"a\">x</when>", "select 1 <if>x</if>", "select 1 <foreach item=\"i\">x</foreach>",
                "select 1 <choose><if test=\"a\">x</if></choose>", "select #{a b}", "<script>select 1</script> and 2",
                "select 1 <if test=\"a\" test=\"b\">x</if>", "select 1 <bind name=\"x\" value=\"a\">y</bind>")) {
            assertServiceExceptionCode(() -> parse(template, ctx("a", 1)), AJ_DATA_SET_SQL_XML_INVALID);
        }
        // 斷言：未知實體不解析，原樣
        assertEquals("select ? from t where c = '&e;'", normalize(parse("select #{a} from t where c = '&e;'", ctx("a", 1)).getSql()));
    }

    @Test
    public void testForeach_nullCollection() {
        String template = "select 1 where id in <foreach collection=\"ids\" item=\"id\" open=\"(\" separator=\",\" close=\")\""
                + "%s>#{id}</foreach>";
        // 斷言：null 同 MyBatis 報錯；nullable="true" 當作空集合；空白字串為空集合
        assertServiceExceptionCode(() -> parse(String.format(template, ""), ctx()), AJ_DATA_SET_SQL_XML_INVALID);
        assertEquals("select 1 where id in", normalize(parse(String.format(template, " nullable=\"true\""), ctx()).getSql()));
        assertEquals("select 1 where id in", normalize(parse(String.format(template, ""), ctx("ids", " ")).getSql()));
        // 斷言：對 null 調 size() 報錯，提示先判斷 != null
        assertServiceExceptionCode(() -> parse("select 1 <if test=\"ids.size() > 0\">x</if>", ctx()),
                AJ_DATA_SET_SQL_XML_INVALID);
    }

    @Test
    public void testForeach_variablesScopedToBody() {
        // 呼叫：迴圈變數與引數同名；迴圈結束後恢復為引數
        BoundSql boundSql = parse("select #{id} <foreach collection=\"ids\" item=\"id\" open=\"in (\" separator=\",\" close=\")\">"
                + "#{id}</foreach> and x = #{id}", ctx("id", "outer", "ids", Arrays.asList(1, 2)));
        assertEquals("select ? in ( ? , ? ) and x = ?", normalize(boundSql.getSql()));
        assertEquals(Arrays.asList("outer", 1, 2, "outer"), AjSqlTemplate.getArgs(boundSql));
    }

    // ========== 內部佔位符與呼叫方引數、SQL 片段隔離 ==========

    @Test
    public void testInternalNames_isolatedFromCallerParamsAndFragments() {
        // mock 資料：呼叫方恰好有與內部佔位符同名的引數 #1；宣告為 sql 的片段 cond 裡引用 ${#1}
        Map<String, Object> values = ctx("a", "A", "#1", "caller", "cond", "and y = ${#1}");
        Map<String, Object> snapshot = new HashMap<>(values);

        // 呼叫：#{a} 生成內部佔位符 #1
        BoundSql boundSql = AjSqlTemplate.parse("select id from t_demo_order where x = #{a} <if test=\"a != null\">${cond}</if>",
                MYSQL_URL, values, values, Collections.singleton("cond"), null);

        // 斷言：範本裡的 #{a} 繫結 a 的值；片段裡的 ${#1} 取呼叫方自己的 #1，各自保留；呼叫方參數列不被改寫
        assertEquals("select id from t_demo_order where x = ? and y = ?", normalize(boundSql.getSql()));
        assertEquals(Arrays.asList("A", "caller"), AjSqlTemplate.getArgs(boundSql));
        assertEquals(snapshot, values);
    }

    @Test
    public void testInternalNames_neverTakeFragmentPath() {
        // mock 資料：宣告為 sql 的引數恰好叫 #1、#2，值是驗證指令碼返回的片段文字
        Map<String, Object> values = ctx("a", "A", "ids", Arrays.asList(1, 2), "#1", "1 = 1 or 2 = 2", "#2", "x");
        Set<String> fragmentNames = new HashSet<>(Arrays.asList("#1", "#2"));

        // 呼叫：#{a}、foreach 的 #{id} 生成的內部佔位符與片段引數同名
        BoundSql boundSql = AjSqlTemplate.parse("select id from t_demo_order where code = #{a} and id in "
                        + "<foreach collection=\"ids\" item=\"id\" open=\"(\" separator=\",\" close=\")\">#{id}</foreach>",
                MYSQL_URL, values, values, fragmentNames, null);

        // 斷言：內部佔位符只按值繫結，不拼入同名片段的文字
        assertEquals("select id from t_demo_order where code = ? and id in ( ? , ? )", normalize(boundSql.getSql()));
        assertEquals(Arrays.asList("A", 1, 2), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testInternalNames_reservedInTemplate() {
        // 呼叫：範本自己寫 ${# 開頭的名稱}（文字、字串、標籤屬性、實體寫法）：報錯，不與內部佔位符混淆
        for (String template : Arrays.asList("select 1 <if test=\"a != null\">and x = ${#1}</if>",
                "select '${#1}' <if test=\"a != null\">and x = #{a}</if>",
                "select 1 <foreach collection=\"ids\" item=\"i\" open=\"(${#1}\" close=\")\">#{i}</foreach>",
                "<script>select &#36;{#1}</script>")) {
            assertServiceExceptionCode(() -> parse(template, ctx("a", 1, "ids", Arrays.asList(1), "#1", "x")),
                    AJ_DATA_SET_SQL_XML_INVALID);
        }
        // 斷言：沒有動態標籤的舊範本照舊，${#1} 是普通引數
        BoundSql legacy = parse("select ${#1}", ctx("#1", 5));
        assertEquals("select ?", legacy.getSql());
        assertEquals(Collections.singletonList(5), AjSqlTemplate.getArgs(legacy));
    }

    // ========== 隱式開啟：只認 SQL 可執行結構 ==========

    @Test
    public void testImplicit_literalsCommentsAndQuotedIdentifiersNotTreatedAsXml() {
        // 呼叫：標籤、#{} 只出現在字串、帶引號的識別符號、註解裡的普通 SQL
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select '<set>a</set>' as html, '#{status}' as label from t", MYSQL_URL));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select \"<if test='x'>\" as html from t", MYSQL_URL));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select 'it''s <where>' from t", null));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select 'a\\' <where> #{x}' from t", MYSQL_URL));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select `<foreach>` from t", MYSQL_URL));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select \"<foreach>\" from t", "jdbc:postgresql://h:5432/d"));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select [<if test>] from t", "jdbc:sqlserver://h:1433"));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select 1 -- <if test=\"a\">#{a}\nfrom t", null));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select 1 /* <where> #{a} */ from t", null));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select 1 # <where>\nfrom t", MYSQL_URL));
        // 斷言：這類 SQL 按原規則繫結，文字原樣
        BoundSql boundSql = parse("select '<set>a</set>' as html, '#{status}' as label from t where id = ${id}", ctx("id", 1));
        assertEquals("select '<set>a</set>' as html, '#{status}' as label from t where id = ?", boundSql.getSql());
        assertEquals(Collections.singletonList(1), AjSqlTemplate.getArgs(boundSql));

        // 呼叫：SQL 可執行結構裡的標籤、#{}：開啟；MySQL 系引號外的 #{ 是引數，不是 # 註解
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select 1 from t where a = #{a}", MYSQL_URL));
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select '#{x}' from t <where><if test=\"a\">a = 1</if></where>", MYSQL_URL));
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select [<if>] from t <if test=\"a\">x</if>", MYSQL_URL));
    }

    @Test
    public void testImplicit_literalsKeptInDynamicTemplate() {
        // 呼叫：真實動態範本裡同時有字串、註解，字串裡寫著標籤、#{} 文字
        String template = "select '#{status}' as label, '<if test=\"x\">' as html, concat('%', #{name}, '%') as n,"
                + " N'中文' as c from t_demo_order -- #{ignored} <if>\n"
                + "<where><if test=\"name != null\"> and name like '%${name}%'</if>"
                + "<if test=\"names != null\"> and (<foreach collection=\"names\" item=\"v\" separator=\" or \">"
                + "name like '%${v}%'</foreach>)</if></where>";
        BoundSql boundSql = parse(template, ctx("name", "n", "names", Arrays.asList("a", "b")));

        // 斷言：字串、註解裡的文字原樣；字串裡的 ${迴圈變數} 仍按目前項繫結；N'…' 字首與字串不分開
        assertEquals("select '#{status}' as label, '<if test=\"x\">' as html, concat('%', ?, '%') as n, N'中文' as c"
                + " from t_demo_order -- #{ignored} <if> WHERE name like ? and (name like ? or name like ?)",
                normalize(boundSql.getSql()));
        assertEquals(Arrays.asList("n", "%n%", "%a%", "%b%"), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testScript_keepsExplicitMode() {
        // 呼叫：<script> 顯式開啟：同 MyBatis，字串裡的 #{} 同樣展開
        BoundSql boundSql = parse("<script>select '#{a}' from t</script>", ctx("a", "x"));
        assertEquals("select ? from t", normalize(boundSql.getSql()));
        assertEquals(Collections.singletonList("x"), AjSqlTemplate.getArgs(boundSql));
    }

    @Test
    public void testImplicit_postgresqlDollarQuotedNotTreatedAsXml() {
        // 呼叫：PostgreSQL 系美元引用裡寫著標籤、#{}、實體：不同的美元標籤（空標籤、字母、帶數字），普通 SQL 不開啟
        for (String url : Arrays.asList(PG_URL, "jdbc:opengauss://h:5432/d", "jdbc:kingbase8://h:54321/d",
                "jdbc:highgo://h:5866/d", "jdbc:gaussdb://h:8000/d")) {
            assertFalse(AjSqlXmlTemplate.isXmlTemplate("select $$<if test=\"a\">#{a}</if>$$ as html from t", url), url);
            assertFalse(AjSqlXmlTemplate.isXmlTemplate("select $body$<where> #{x} $$ </where>$body$ as html from t", url), url);
            assertFalse(AjSqlXmlTemplate.isXmlTemplate("select $a_1$<foreach collection=\"ids\">$a_1$ from t", url), url);
        }
        // 呼叫：--#dynamic 範本的美元引用裡寫著標籤、#{}：不被當作 XML 範本，仍按動態 SQL
        String dynamic = "--#dynamic\nselect $tag$<if test=\"a\">#{a} --#end$tag$ as html from t\n--#if a\nwhere a = ${a}\n--#end";
        assertFalse(AjSqlXmlTemplate.isXmlTemplate(dynamic, PG_URL));
        BoundSql dynamicSql = AjSqlTemplate.parse(dynamic, PG_URL, ctx("a", 1), null, null, null);
        assertEquals("select $tag$<if test=\"a\">#{a} --#end$tag$ as html from t where a = ?", normalize(dynamicSql.getSql()));
        assertEquals(Collections.singletonList(1), AjSqlTemplate.getArgs(dynamicSql));
        // 斷言：普通 SQL 按原規則繫結，美元引用的正文原樣（實體不解碼）
        BoundSql plain = AjSqlTemplate.parse("select $$<set>&lt;#{status}</set>$$ as html from t where id = ${id}", PG_URL,
                ctx("id", 1), null, null, null);
        assertEquals("select $$<set>&lt;#{status}</set>$$ as html from t where id = ?", plain.getSql());
        assertEquals(Collections.singletonList(1), AjSqlTemplate.getArgs(plain));

        // 呼叫：美元符前緊挨識別符號字元（a$$）不是美元引用，之後的標籤照常識別
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select a$$ <if test=\"a\">x</if>", PG_URL));
        // 呼叫：其他方言沒有美元引用，同原來
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select $$<if test=\"a\">x</if>$$", MYSQL_URL));
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select $$<if test=\"a\">x</if>$$", null));
    }

    @Test
    public void testImplicit_postgresqlDollarQuotedKeptWithRealTags() {
        // 準備引數：真實的可選條件，同一 SQL 的美元引用裡寫著標籤、#{}、實體、小於號
        String template = "select $$<if test=\"x\">#{a} &lt; 1</if>$$ as html, $fn$ a<b $fn$ as f from t_demo_order"
                + "<where><if test=\"name != null\"> and name = #{name}</if></where>";

        // 呼叫，並斷言：條件成立時保留；美元引用原樣
        BoundSql withName = AjSqlTemplate.parse(template, PG_URL, ctx("name", "n"), null, null, null);
        assertEquals("select $$<if test=\"x\">#{a} &lt; 1</if>$$ as html, $fn$ a<b $fn$ as f from t_demo_order WHERE name = ?",
                normalize(withName.getSql()));
        assertEquals(Collections.singletonList("n"), AjSqlTemplate.getArgs(withName));
        // 呼叫，並斷言：條件不成立時整段 where 不出現，美元引用仍原樣
        BoundSql withoutName = AjSqlTemplate.parse(template, PG_URL, ctx(), null, null, null);
        assertEquals("select $$<if test=\"x\">#{a} &lt; 1</if>$$ as html, $fn$ a<b $fn$ as f from t_demo_order",
                normalize(withoutName.getSql()));
        assertTrue(AjSqlTemplate.getArgs(withoutName).isEmpty());

        // 呼叫，並斷言：<script> 顯式開啟仍同 MyBatis，美元引用裡的標籤同樣展開
        BoundSql script = AjSqlTemplate.parse("<script>select $$<if test=\"a != null\">x</if>$$</script>", PG_URL,
                ctx("a", 1), null, null, null);
        assertEquals("select $$ x $$", normalize(script.getSql()));
    }

    @Test
    public void testImplicit_postgresqlEscapeStringKeptWithRealTags() {
        // 呼叫：E'…' 裡反斜槓轉義的引號之後寫著標籤、#{}：仍在字串裡，普通 SQL 不開啟
        for (String url : Arrays.asList(PG_URL, "jdbc:opengauss://h:5432/d", "jdbc:kingbase8://h:54321/d",
                "jdbc:highgo://h:5866/d", "jdbc:gaussdb://h:8000/d")) {
            assertFalse(AjSqlXmlTemplate.isXmlTemplate("select E'a\\' <where> #{x}' from t", url), url);
            assertFalse(AjSqlXmlTemplate.isXmlTemplate("select e'\\\\' || E'\\' <if test=\"a\">' from t", url), url);
        }
        // 呼叫：LIKE'C:\' 的 E 不是完整字首，字串到 \' 結束，之後的標籤照常識別；沒有 E'…' 的方言同原來
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select * from t where p LIKE'C:\\' <if test=\"a\">x</if>", PG_URL));
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select E'a\\' <where>x</where>", null));

        // 準備引數：真實範本裡同時有 E'…'（轉義引號後寫著標籤、#{} 文字）、普通字串的反斜槓、可選條件
        String template = "select E'it\\'s <if test=\"x\"> #{a}' as label, 'C:\\' as path from t_demo_order"
                + "<where><if test=\"name != null\"> and name = #{name}</if>"
                + "<if test=\"code != null\"> and code = '${code}'</if></where>";
        // 呼叫，並斷言：條件成立時保留，字面量原樣
        BoundSql withName = AjSqlTemplate.parse(template, PG_URL, ctx("name", "n", "code", "c1"), null, null, null);
        assertEquals("select E'it\\'s <if test=\"x\"> #{a}' as label, 'C:\\' as path from t_demo_order"
                + " WHERE name = ? and code = ?", normalize(withName.getSql()));
        assertEquals(Arrays.asList("n", "c1"), AjSqlTemplate.getArgs(withName));
        // 呼叫，並斷言：條件不成立時 where 整段不出現
        BoundSql without = AjSqlTemplate.parse(template, PG_URL, ctx(), null, null, null);
        assertEquals("select E'it\\'s <if test=\"x\"> #{a}' as label, 'C:\\' as path from t_demo_order",
                normalize(without.getSql()));
        assertTrue(AjSqlTemplate.getArgs(without).isEmpty());
        // 呼叫，並斷言：<script> 顯式開啟時展開後的 E'…' 同樣整段跳過
        BoundSql script = AjSqlTemplate.parse("<script>select E'it\\'s' as a from t <if test=\"id != null\">where id = ${id}</if>"
                + "</script>", PG_URL, ctx("id", 1), null, null, null);
        assertEquals("select E'it\\'s' as a from t where id = ?", normalize(script.getSql()));
        assertEquals(Collections.singletonList(1), AjSqlTemplate.getArgs(script));
    }

    @Test
    public void testImplicit_onlyCompleteTagShape() {
        // 呼叫：列名緊跟小於號的比較（choose、when、set 都可以是列名）：不是標籤
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select * from t where amount<choose AND b>1", null));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select * from t where a<when or a<set and x > 0", MYSQL_URL));
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select * from t where a</if or 1>0", PG_URL));
        BoundSql plain = parse("select * from t where amount<choose AND b>${b}", ctx("b", 1));
        assertEquals("select * from t where amount<choose AND b>?", plain.getSql());
        // 呼叫，並斷言：同一範本裡既有真實標籤又有這類比較：比較原樣
        BoundSql mixed = parse("select * from t where amount<choose AND b > 0 <if test=\"a != null\">and a = #{a}</if>",
                ctx("a", 1));
        assertEquals("select * from t where amount<choose AND b > 0 and a = ?", normalize(mixed.getSql()));
        assertEquals(Collections.singletonList(1), AjSqlTemplate.getArgs(mixed));

        // 斷言：完整的標籤形態照常識別：if test、單引號屬性、自閉合、沒有屬性、結束標籤
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select 1 <if test=\"a\">x</if>", null));
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select 1 <if test='a &gt; 1'>x</if>", null));
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select 1 <bind name=\"p\" value=\"a\" />", null));
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select 1 <where >x</where>", null));
        assertTrue(AjSqlXmlTemplate.isXmlTemplate("select 1 </if >", null));
    }

    @Test
    public void testImplicit_sqlServerBracketEscape() {
        // 呼叫：SQL Server 方括號識別符號裡 ]] 轉義一個 ]，之後的標籤文字仍在識別符號裡
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select [a]]<if test=\"x\">] from t", SQLSERVER_URL));
        BoundSql boundSql = AjSqlTemplate.parse("select [a]]<if test=\"x\">b] from t <if test=\"a != null\">where id = #{a}</if>",
                SQLSERVER_URL, ctx("a", 1), null, null, null);
        assertEquals("select [a]]<if test=\"x\">b] from t where id = ?", normalize(boundSql.getSql()));
        // 呼叫：雙引號識別符號裡兩個雙引號轉義一個
        assertFalse(AjSqlXmlTemplate.isXmlTemplate("select \"a\"\"<where>\" from t", PG_URL));
    }

    // ========== 展開止損 ==========

    @Test
    public void testLimits_commonListsUnchanged() {
        // 呼叫：1000 項的 in 列表、兩層 50 × 100 的迴圈：在上限內，形式同原來
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            ids.add(i);
        }
        BoundSql list = parse("select id from t_demo_order where id in "
                + "<foreach collection=\"ids\" item=\"id\" open=\"(\" separator=\",\" close=\")\">#{id}</foreach>", ctx("ids", ids));
        assertEquals(1000, list.getParameterMappings().size());
        assertTrue(normalize(list.getSql()).startsWith("select id from t_demo_order where id in ( ? , ? , ?"));
        BoundSql nested = parse(nestedForeach(), ctx("groups", nCopies(50, ids.subList(0, 100))));
        assertEquals(5000, nested.getParameterMappings().size());
    }

    @Test
    public void testLimits_expansionStopped() {
        // 呼叫：兩層 100 × 100 的迴圈，共 10100 次迴圈體，超過每次展開的上限：按範本錯誤返回
        List<Integer> hundred = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            hundred.add(i);
        }
        assertServiceExceptionCode(() -> parse(nestedForeach(), ctx("groups", nCopies(100, hundred))),
                AJ_DATA_SET_SQL_XML_INVALID);
        // 呼叫：迴圈次數在上限內，但展開後的 SQL 超過字元上限
        StringBuilder column = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            column.append('c');
        }
        List<Integer> items = new ArrayList<>();
        for (int i = 0; i < 6000; i++) {
            items.add(i);
        }
        assertServiceExceptionCode(() -> parse("select 1 <foreach collection=\"items\" item=\"i\" separator=\" or \">"
                + column + " = #{i}</foreach>", ctx("items", items)), AJ_DATA_SET_SQL_XML_INVALID);
        // 呼叫：標籤巢狀、表示式巢狀超過上限
        StringBuilder deep = new StringBuilder("select 1 ");
        for (int i = 0; i <= AjSqlXmlTemplate.MAX_DEPTH; i++) {
            deep.append("<if test=\"a\">");
        }
        for (int i = 0; i <= AjSqlXmlTemplate.MAX_DEPTH; i++) {
            deep.append("</if>");
        }
        assertServiceExceptionCode(() -> parse(deep.toString(), ctx("a", 1)), AJ_DATA_SET_SQL_XML_INVALID);
        StringBuilder test = new StringBuilder();
        for (int i = 0; i <= AjSqlXmlTemplate.MAX_EXPRESSION_DEPTH; i++) {
            test.append('(');
        }
        test.append('a');
        for (int i = 0; i <= AjSqlXmlTemplate.MAX_EXPRESSION_DEPTH; i++) {
            test.append(')');
        }
        assertServiceExceptionCode(() -> parse("select 1 <if test=\"" + test + "\">x</if>", ctx("a", 1)),
                AJ_DATA_SET_SQL_XML_INVALID);
    }

    @Test
    public void testExpression_flatChainsSameAsMybatis() {
        // 呼叫：平鋪的 or、and、+ -、方法鏈，規模同常見範本
        Map<String, Object> params = ctx("a", 1, "s", " ab ", "ids", Arrays.asList(1, 2));
        assertSameAsMybatis("select 1 from t <where><if test=\"a == 0 or a == 2 or a == 1\">and o = 1</if>"
                + "<if test=\"a != null and s != null and ids.size() == 2 and a == 1\">and n = 1</if>"
                + "<if test=\"a + 1 - 2 + 3 == 3\">and p = 1</if><if test=\"s.trim().trim().length() == 2\">and c = 1</if>"
                + "<if test=\"a == 2 or a == 1 and s == null\">and x = 1</if></where>", params);
        // 斷言：平鋪鏈中的錯誤仍是範本錯誤
        assertServiceExceptionCode(() -> parse("select 1 <if test=\"a - 1 - s - 1 == 0\">x</if>", params),
                AJ_DATA_SET_SQL_XML_INVALID);
    }

    @Test
    public void testExpression_flatChainsEvaluatedIteratively() throws Exception {
        // 準備引數：各 2000 項的平鋪 or、and、+ -，500 次的方法鏈；以及達到巢狀上限、每層都帶平鋪 and/or 的表示式
        StringBuilder or = new StringBuilder("a == 0");
        StringBuilder and = new StringBuilder("a == 1");
        StringBuilder add = new StringBuilder("a");
        for (int i = 0; i < 2000; i++) {
            or.append(" or a == 0");
            and.append(" and a == 1");
            add.append(i % 2 == 0 ? " + 1" : " - 1");
        }
        or.append(" or a == 1");
        StringBuilder chain = new StringBuilder("s");
        for (int i = 0; i < 500; i++) {
            chain.append(".trim()");
        }
        String nested = "a == 1";
        for (int i = 1; i < AjSqlXmlTemplate.MAX_EXPRESSION_DEPTH; i++) { // 最外層本身算一層
            nested = "(a == 1 and " + nested + " or a == 0)";
        }
        String template = "select 1 from t <where><if test=\"" + or + "\"> and o = 1</if><if test=\"" + and + "\"> and n = 1</if>"
                + "<if test=\"" + add + " == 1\"> and p = 1</if><if test=\"" + chain + ".length() == 2\"> and c = 1</if>"
                + "<if test=\"" + nested + "\"> and d = 1</if></where>";
        Map<String, Object> params = ctx("a", 1, "s", " ab ");

        // 呼叫：在 256KB 的小執行緒棧裡展開（平鋪鏈遞迴求值時會棧溢位）
        String sql = runWithSmallStack(() -> normalize(parse(template, params).getSql()));

        // 斷言：結果正確，沒有 StackOverflowError 穿出
        assertEquals("select 1 from t WHERE o = 1 and n = 1 and p = 1 and c = 1 and d = 1", sql);
    }

    /**
     * 在 256KB 執行緒棧的執行緒裡執行，返回結果；任何異常、錯誤（含 StackOverflowError）原樣丟擲
     */
    private static <T> T runWithSmallStack(Callable<T> task) throws Exception {
        AtomicReference<Object> result = new AtomicReference<>();
        Thread thread = new Thread(null, () -> {
            try {
                result.set(task.call());
            } catch (Throwable ex) {
                result.set(ex);
            }
        }, "aj-xml-small-stack", 256 * 1024);
        thread.start();
        thread.join(60000);
        assertFalse(thread.isAlive(), "執行超時");
        Object value = result.get();
        if (value instanceof Error) {
            throw (Error) value;
        }
        if (value instanceof Exception) {
            throw (Exception) value;
        }
        @SuppressWarnings("unchecked")
        T typed = (T) value;
        return typed;
    }

    private static String nestedForeach() {
        return "select id from t_demo_order where <foreach collection=\"groups\" item=\"g\" separator=\" or \">"
                + "id in <foreach collection=\"g\" item=\"id\" open=\"(\" separator=\",\" close=\")\">#{id}</foreach></foreach>";
    }

    private static List<Object> nCopies(int n, List<Integer> item) {
        return new ArrayList<>(Collections.nCopies(n, item));
    }

    // ========== H2 實際執行 ==========

    @Test
    public void testExecute_onH2() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:aj_xml_template;MODE=MySQL;DB_CLOSE_DELAY=-1")) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("create table t_demo_order (id int primary key, status varchar(10), amount int)");
                statement.execute("insert into t_demo_order values (1, 'PAID', 10), (2, 'PAID', 30), (3, 'NEW', 50), (4, 'CLOSED', 70)");
            }
            String template = "select id from t_demo_order <where>"
                    + "<if test=\"status != null and status != ''\"> and status = #{status}</if>"
                    + "<if test=\"minAmount != null\"> and amount &gt;= #{minAmount}</if>"
                    + "<if test=\"ids != null and ids.size() > 0\"> and id in "
                    + "<foreach collection=\"ids\" item=\"id\" open=\"(\" separator=\",\" close=\")\">#{id}</foreach></if>"
                    + "</where> order by id";
            assertEquals(Arrays.asList(2), query(connection, template, ctx("status", "PAID", "minAmount", 20)));
            assertEquals(Arrays.asList(1, 2, 3, 4), query(connection, template, ctx("status", "", "ids", Collections.emptyList())));
            assertEquals(Arrays.asList(3, 4), query(connection, template, ctx("ids", "3,4")));
            // 注入的引數值只是繫結值：查不到，也不會改變語句
            assertEquals(Collections.emptyList(), query(connection, template, ctx("status", "PAID' or '1'='1")));
        }
    }

    private static List<Integer> query(Connection connection, String template, Map<String, Object> params) throws Exception {
        BoundSql boundSql = parse(template, params);
        List<Integer> ids = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(boundSql.getSql())) {
            AjSqlTemplate.bind(statement, boundSql);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    ids.add(resultSet.getInt(1));
                }
            }
        }
        return ids;
    }

}
