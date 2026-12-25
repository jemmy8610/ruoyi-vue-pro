package cn.iocoder.yudao.framework.mybatis.core.util;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.number.NumberUtils;
import cn.iocoder.yudao.framework.mybatis.core.enums.DbTypeEnum;
import cn.iocoder.yudao.framework.mybatis.core.type.OracleClobTypeHandler;
import com.baomidou.mybatisplus.annotation.DbType;
import org.springframework.util.ConcurrentReferenceHashMap;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 日期統計、逗號分隔列表關聯、JSON 陣列匹配、JSON 欄位取值與比較、行數限制、分批刪除、HTML 標籤去除、布林判斷、日期運算 SQL 片段，以及 LIKE 引數轉義的方言工具類
 *
 * 1. 每次生成 SQL 時，按目前執行時路由到的資料來源選擇方言（按資料來源例項快取），不使用啟動時固定的 databaseId 或主庫
 * 2. 只有明確識別的 PostgreSQL（含人大金倉、openGauss、GaussDB、瀚高、MogDB 等相容 PostgreSQL 的資料庫）、Oracle、
 *    SQL Server 2012+ 輸出新片段；MySQL、MariaDB、OceanBase、H2 保持原有 SQL 片段；達夢、神通單獨識別，
 *    只有原有片段經實庫確認不可用的片段單獨處理，其它仍為原有片段，見 {@link Dialect#DM}、{@link Dialect#OSCAR}；
 *    SQL Server 2012 以下（原有的 DATE_FORMAT、LIMIT 等無法執行）與完全未識別的資料庫丟擲異常，見 {@link #resolveDialect(DatabaseMetaData)}。
 *    例外：JSON 陣列匹配單獨識別，只有 PostgreSQL 官方驅動、瀚高原生驅動、人大金倉、openGauss、GaussDB（含 MogDB）使用 PostgreSQL 片段，
 *    產品名為 PostgreSQL 的人大金倉原生驅動等仍保持原有片段，H2 使用嚴格的平面 Long 陣列片段，見 {@link #resolveJsonDialect(DatabaseMetaData)}；
 *    JSON 欄位取值與比較（{@link #jsonText(String, String)} 等）按 {@link #resolveJsonValueDialect(DatabaseMetaData)} 輸出：相容 PostgreSQL 的資料庫在 PostgreSQL 相容模式下
 *    沒有 JSON_EXTRACT 等 MySQL JSON 函式，原有片段明知不可用，因此統一使用 jsonb 寫法（openGauss、GaussDB、MogDB 待實庫驗收）；
 *    JSON 片段的識別結果不隨普通片段的達夢、神通、SQL Server 2012 以下調整而變化；
 *    布林判斷、日期運算按資料庫型別輸出，
 *    見 {@link #isTrue(String)}、{@link #dateDecayScore(String)}、{@link #setMillisVersion(String)}
 * 3. 引數只能是程式碼中固定的列名，經過白名單驗證；JSON 物件的鍵只能是驗證格式後的模型欄位編碼或 Long 編號（見 {@link #JSON_KEY_PATTERN}）；
 *    格式均為常量，業務值必須繼續使用 #{} 或 Wrapper 的編號引數繫結
 *
 * 在 XML 或註解中使用：${@cn.iocoder.yudao.framework.mybatis.core.util.SqlDialectUtils@formatDate('create_time')}
 *
 * @author 芋道原始碼
 */
@SuppressWarnings("EnhancedSwitchMigration")
public class SqlDialectUtils {

    /**
     * SQL Server 2012 的主版本號
     */
    private static final int SQL_SERVER_2012_MAJOR_VERSION = 11;

    /**
     * 按原有 SQL 片段識別的資料庫型別；普通片段再單獨識別達夢、神通，拒絕 SQL Server 2012 以下，見 {@link #resolveDialect(DatabaseMetaData)}
     */
    private static final Set<DbType> ORIGINAL_DB_TYPES = EnumSet.of(DbType.MYSQL, DbType.MARIADB, DbType.OCEAN_BASE,
            DbType.H2, DbType.DM, DbType.OSCAR, DbType.SQL_SERVER2005);

    /**
     * 相容 PostgreSQL、按 PostgreSQL 片段處理的資料庫型別；openGauss、GaussDB 需要使用 PG 相容模式（DBCOMPATIBILITY = 'PG'）建立的資料庫
     */
    private static final Set<DbType> POSTGRESQL_VARIANT_DB_TYPES = EnumSet.of(DbType.KINGBASE_ES,
            DbType.OPENGAUSS, DbType.GAUSS_DB);

    /**
     * 相容 PostgreSQL 的原生驅動 URL：瀚高、openGauss、GaussDB、MogDB、人大金倉；產品名為 PostgreSQL 或未登記時，按 PostgreSQL 片段處理
     *
     * 只匹配 URL 開頭的 JDBC 協議（允許 p6spy 包裝），庫名、路徑、引數、fragment 中出現的 :highgo: 等不參與識別
     */
    private static final Pattern POSTGRESQL_VARIANT_URL_PATTERN =
            Pattern.compile("^jdbc:(p6spy:)?(highgo|opengauss|gaussdb|mogdb|kingbase\\d*):");

    /**
     * MyBatis 引數名：引數或其屬性路徑，例如 limit、reqVO.limit
     */
    private static final Pattern PARAM_NAME_PATTERN =
            Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*");

    /**
     * 資料來源與方言的快取；弱引用資料來源，動態移除的資料來源可被回收
     */
    private static final Map<DataSource, Dialect> DIALECT_CACHE =
            new ConcurrentReferenceHashMap<>(16, ConcurrentReferenceHashMap.ReferenceType.WEAK);

    /**
     * 資料來源與 JSON 方言的快取；與 {@link #DIALECT_CACHE} 分開，H2、產品名為 PostgreSQL 的人大金倉原生驅動等的 JSON 片段使用單獨的寫法
     */
    private static final Map<DataSource, Dialect> JSON_DIALECT_CACHE =
            new ConcurrentReferenceHashMap<>(16, ConcurrentReferenceHashMap.ReferenceType.WEAK);

    /**
     * 資料來源與 JSON 欄位值方言的快取；與 {@link #DIALECT_CACHE} 分開，普通片段單獨識別神通、拒絕 SQL Server 2012 以下時，
     * JSON 欄位值保持原有的識別結果
     */
    private static final Map<DataSource, Dialect> JSON_VALUE_DIALECT_CACHE =
            new ConcurrentReferenceHashMap<>(16, ConcurrentReferenceHashMap.ReferenceType.WEAK);

    /**
     * 神通日期衰減得分的數值型別：NUMERIC 預設標度為 0（0.5 轉為 1），NUMBER 將 1E-300 轉為 0，FLOAT8 的 POWER 下溢時報錯；
     * NUMERIC(1000, 500) 可保留 Double 引數 1E-300，POWER(0.5, 2000) 仍為正數
     */
    private static final String OSCAR_SCORE_DECIMAL = "NUMERIC(1000, 500)";

    /**
     * MySQL DOUBLE 的下溢邊界：ln(2^-1075) = -1075 * ln 2。衰減部分不大於 2^-1075 時，MySQL 的 POWER 舍入為 0，
     * 大於時至少為最小正數 2^-1074（Math.pow(0.5, 1075) 為 0，Math.pow(0.5, 1074.9999) 為 4.9E-324）
     */
    private static final String DOUBLE_UNDERFLOW_LN = "-745.1332191019412";

    /**
     * Double.MIN_NORMAL（2^-1022）：神通的 FLOAT8 不接受次正規數（4.9E-324 轉換時報錯），LN(NUMERIC) 內部也轉為 FLOAT8，
     * 小於該值的衰減係數需先乘以 1E300 歸一化再取對數
     */
    private static final String DOUBLE_MIN_NORMAL = "2.2250738585072014E-308";

    /**
     * ln(2^1074) = 1074 * ln 2：衰減部分除以 Double 最小單位 2^-1074 的比值為 EXP(對數積 + 該值)
     */
    private static final String DOUBLE_MIN_UNIT_SHIFT_LN = "744.4400719213812";

    /**
     * 神通日期衰減按 Double 最小單位舍入的對數積邊界：EXP(-708) 約 3.3E-308，為 FLOAT8 可表示的正規數，且小於 2^-1021，
     * 對數積小於該值時 Double 的間隔與次正規數相同，均為 2^-1074
     */
    private static final int OSCAR_UNIT_GRID_LN = -708;

    /**
     * 2^52：比值不大於 2^52 時，FLOAT8 的 (比值 + 2^52) - 2^52 按 IEEE 就近舍入為整數，平分時取偶數（神通實庫 2.5 為 2）；
     * CAST(FLOAT8 AS BIGINT) 平分時遠離零（2.5 為 3），不用於舍入
     */
    private static final String DOUBLE_TIES_EVEN_SHIFT = "4503599627370496";

    /**
     * 瀚高原生驅動 URL 的字首
     */
    private static final String HIGHGO_URL_PREFIX = "jdbc:highgo:";

    /**
     * 僅 JSON 片段按 PostgreSQL 處理的資料庫型別：人大金倉，以及使用 PG 相容模式（DBCOMPATIBILITY = 'PG'）的 openGauss、GaussDB；
     * MogDB 使用 openGauss 原生驅動時，產品名同為 openGauss
     */
    private static final Set<DbType> JSON_POSTGRESQL_DB_TYPES = EnumSet.of(DbType.KINGBASE_ES,
            DbType.OPENGAUSS, DbType.GAUSS_DB);

    /**
     * openGauss、GaussDB、MogDB 原生驅動 URL 的字首；產品名為 PostgreSQL 或未登記時，僅 JSON 片段按 PostgreSQL 處理
     */
    private static final String[] OPENGAUSS_URL_PREFIXES = {"jdbc:opengauss:", "jdbc:gaussdb:", "jdbc:mogdb:"};

    /**
     * Oracle 平面 Long / null 陣列的整體格式，TAB、LF、CR 需先替換為空格：
     * 元素為 0、不含前導零的 1~19 位整數或小寫 null，元素兩側可有空格；字串、巢狀陣列、物件、小數、指數、空元素均不匹配
     */
    static final String ORACLE_LONG_ARRAY_PATTERN =
            "^ *\\[ *((0|-?[1-9][0-9]{0,18}|null) *(, *(0|-?[1-9][0-9]{0,18}|null) *)*)?\\] *$";

    /**
     * H2 平面 Long / null 陣列的整體格式，規則同 {@link #ORACLE_LONG_ARRAY_PATTERN}
     *
     * 注意：H2 的 REGEXP_LIKE 使用 Java 正則，重複的捕獲組按遞迴匹配，長陣列（例如 1400 個元素）會棧溢位，
     * 因此使用佔有量詞（*+）與非捕獲組；Oracle 的 POSIX 正則不支援該語法，兩者不能混用
     */
    static final String H2_LONG_ARRAY_PATTERN =
            "^ *+\\[ *+(?:(?:0|-?[1-9][0-9]{0,18}|null) *+(?:, *+(?:0|-?[1-9][0-9]{0,18}|null) *+)*+)?\\] *+$";

    /**
     * 超出 Long 範圍的 19 位整數：負數超過 -9223372036854775808，或正數超過 9223372036854775807
     *
     * 只使用分組、字元類與固定次數，Oracle 的 POSIX 正則與 H2 的 Java 正則語義一致，兩者共用
     */
    static final String LONG_OVERFLOW_PATTERN = "(^|[^0-9])" + greaterDigitsPattern("9223372036854775808")
            + "|(^|[^-0-9])9223372036854775808";

    /**
     * SQL Server 驗證整個 XML（&lt;r&gt;&lt;i&gt;元素&lt;/i&gt;...&lt;/r&gt;）為平面 Long / null 陣列的 XQuery：
     * 存在元素，且每個元素去掉兩側空白後非空，並且為 null，或轉為 xs:long 再轉回文字與原文完全相同（拒絕前導零、溢位等）。
     * 轉換失敗時 cast as xs:long? 返回空序列，string() 後為空串，與原文不等，因此非法元素會使整體不匹配
     */
    private static final String SQL_SERVER_LONG_ARRAY_XQUERY = "/r[i and not(i[string-length(string(xs:token(string(.)))) = 0"
            + " or (string(xs:token(string(.))) != \"null\""
            + " and string(xs:token(string(.))) != string((string(xs:token(string(.))) cast as xs:long?)))])]";

    /**
     * JSON 物件的鍵：模型欄位編碼（與 CMS 模型欄位編碼的驗證一致：字母或下劃線開頭，只含字母、數字、下劃線，最長 64 位），
     * 或 Long 編號的十進位制文字（例如問卷題目編號）。鍵會拼接為 JSON 路徑字面量，只允許這兩種格式
     */
    private static final Pattern JSON_KEY_PATTERN = Pattern.compile("[A-Za-z_][A-Za-z0-9_]{0,63}|-?[0-9]{1,19}");

    /**
     * 可比較的 JSON 數字文字：十進位制數，或尾數只有一位整數（或以小數點開頭）、指數最多兩位的科學計數法，
     * 例如 -5、99.99、.5、1.0E+7（BigDecimal 負標度的序列化結果）、1e-7；JSON 數字與數字字串均按此格式識別
     *
     * 配合長度不超過 {@link #JSON_NUMBER_MAX_LENGTH}，絕對值小於 1E+100，各資料庫轉換時不會溢位報錯（Oracle NUMBER 上限約 1E+126）。
     * 只使用分組、字元類與 ?、+ 量詞，MySQL、PostgreSQL、Oracle 的正則語義一致；不含 {n} 量詞，避免被 Wrapper 當作編號引數
     */
    static final String JSON_NUMBER_PATTERN =
            "^-?([0-9]+([.][0-9]+)?|[.][0-9]+|([0-9]([.][0-9]+)?|[.][0-9]+)[eE][-+]?[0-9][0-9]?)$";

    /**
     * JSON 數字文字的最大長度
     */
    private static final int JSON_NUMBER_MAX_LENGTH = 64;

    /**
     * JSON 陣列引數中數字按十進位制文字寫入的最大長度，與 CMS 字典項值的最大長度一致；超過時寫為科學計數法
     */
    private static final int JSON_NUMBER_PLAIN_MAX_LENGTH = 100;

    /**
     * 可比較的 JSON 日期時間文字：yyyy-MM-dd，可帶 [ T]HH:mm、:ss 與 1~9 位小數秒；年份 0001~9999，按公曆驗證月份天數與閏年 2 月 29 日，
     * 時 00~23、分秒 00~59；不接受時區偏移（例如 +08:00、Z）
     *
     * 格式與日曆均在正則中驗證，轉換前即可排除 2026-02-30、25:00 等非法值，PostgreSQL、Oracle 的轉換不會報錯；
     * 只使用分組、字元類與 ? 量詞，不含 {n} 量詞，長度小於 Oracle 正則的 512 位元組上限
     */
    static final String JSON_DATE_TIME_PATTERN = "^("
            // 年-月-日：大月 31 天、小月 30 天、2 月 28 天
            + "([1-9][0-9][0-9][0-9]|0[1-9][0-9][0-9]|00[1-9][0-9]|000[1-9])"
            + "-((0[13578]|1[02])-(0[1-9]|[12][0-9]|3[01])|(0[469]|11)-(0[1-9]|[12][0-9]|30)|02-(0[1-9]|1[0-9]|2[0-8]))"
            // 閏年 2 月 29 日：能被 4 整除且不能被 100 整除，或能被 400 整除，不含 0000 年
            + "|([0-9][0-9](0[48]|[2468][048]|[13579][26])|(0[48]|[2468][048]|[13579][26])00)-02-29)"
            + "([ T]([01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9]([.][0-9][0-9]?[0-9]?[0-9]?[0-9]?[0-9]?[0-9]?[0-9]?[0-9]?)?)?)?$";

    /**
     * 達夢可轉換為 DECIMAL(30, 10) 的 JSON 數字文字：在 {@link #JSON_NUMBER_PATTERN} 的基礎上，十進位制數的整數部分最多 20 位，
     * 科學計數法的正指數最多為 19（尾數只有一位整數），即絕對值小於 1E+20。
     * 達夢轉換溢位時報錯（MySQL 截斷為最大值），超出範圍的值按非法值處理為 NULL；同樣不含 {n} 量詞
     */
    static final String DM_NUMBER_PATTERN = "^-?([0-9]" + StrUtil.repeat("[0-9]?", 19) + "([.][0-9]+)?|[.][0-9]+"
            + "|([0-9]([.][0-9]+)?|[.][0-9]+)[eE]([-][0-9][0-9]?|[+]?1?[0-9]))$";

    /**
     * 達夢 DECIMAL(30, 10) 的範圍：絕對值小於 1E+20，使用整數字面量，比較不經過浮點數
     */
    private static final String DM_NUMBER_LIMIT = "100000000000000000000";

    /**
     * 問答文字的空白字元：Unicode White_Space 的 25 個字元（含空格），與 MySQL 8 的 ICU [[:space:]] 一致；
     * SQL Server、PostgreSQL、達夢直接寫入字面量的字元類，各資料庫口徑相同，不依賴 locale 的 POSIX [:space:]
     *
     * 直接寫入字面量：JSqlParser 5.4 將 CHAR(n)、NCHAR(n) 解析為資料型別的隱式轉換，不能拼接函式呼叫；
     * 字元中沒有單引號、反斜槓與字元類的特殊字元（]、^、-），無需轉義。按碼位生成，原始碼中不出現不可見字元與 U+2028、U+2029
     */
    private static final String JSON_WHITE_SPACES = new String(new int[]{
            0x20, 0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x85, 0xA0, 0x1680,
            0x2000, 0x2001, 0x2002, 0x2003, 0x2004, 0x2005, 0x2006, 0x2007, 0x2008, 0x2009, 0x200A,
            0x2028, 0x2029, 0x202F, 0x205F, 0x3000}, 0, 25);

    /**
     * Oracle JSON 路徑中的空白字元：同 {@link #JSON_WHITE_SPACES}，空格以外的字元寫為 JSON 字串的 Unicode 轉義
     * （反斜槓、u 與 4 位十六進位制），路徑字串的控制字元必須轉義，SQL 文字也只含 ASCII；
     * 轉義在 JSON 路徑中還原為字元後再按 like_regex 匹配，正則為 25 個字元，遠小於 512 位元組上限
     */
    private static final String ORACLE_JSON_WHITE_SPACES = JSON_WHITE_SPACES.codePoints()
            .mapToObj(codePoint -> codePoint == ' ' ? " " : "\\" + 'u' + String.format("%04X", codePoint))
            .collect(Collectors.joining());

    /**
     * Oracle JSON_TABLE 的列：t 為元素的 type()（string、number、boolean、null、array、object），
     * v 為 VARCHAR2(4000) 文字（超過 4000 位元組、陣列與物件為 NULL），r 為 FORMAT JSON WITH WRAPPER 的原文（例如 [1.00E0]），
     * 數字按 r 的原文比較，不經過 NUMBER，見 {@link #oracleJsonNumberKey(String)}
     */
    private static final String ORACLE_JSON_TABLE_COLUMNS = "t VARCHAR2(16) PATH '$.type()', v VARCHAR2(4000) PATH '$',"
            + " r VARCHAR2(4000) FORMAT JSON WITH WRAPPER PATH '$'";

    /**
     * Oracle 包裝為陣列的 JSON 數字原文，例如 [-12.50e+3]：分組 1 為符號，2 為整數部分，4 為小數部分，6 為指數（可帶符號）；
     * 只用於 type() 為 number 的元素，整數與小數部分不會同時為空；整數部分為空（例如 [.5]）時按 0 位整數計算。
     * 方括號用反斜槓轉義（Oracle 與 Java 正則語義一致），只使用分組、字元類與 ?、*、+ 量詞，不含 {n} 量詞，避免被 Wrapper 當作編號引數
     */
    static final String ORACLE_JSON_NUMBER_RAW_PATTERN = "^\\[ *(-?)([0-9]*)([.]([0-9]+))?([eE]([-+]?[0-9]+))? *\\]$";

    /**
     * 方言
     */
    enum Dialect {

        /**
         * 原有 SQL 片段
         */
        ORIGINAL,
        POSTGRESQL,
        ORACLE,
        SQLSERVER,
        /**
         * H2：僅 JSON 片段使用，見 {@link #resolveJsonDialect(DatabaseMetaData)}；其它片段的 H2 仍為 {@link #ORIGINAL}
         */
        H2,
        /**
         * 達夢：JSON 欄位值（見 {@link #resolveJsonValueDialect(DatabaseMetaData)}）與普通片段使用，JSON 陣列匹配仍為 {@link #ORIGINAL}；
         * 普通片段只單獨處理 {@link #findInSetColumn(String, String)}（JOIN ON 中按 &lt;&gt; 0 判斷），其它與原有片段相同；
         * 達夢 8.1.3 實庫中，原有的 DATE_FORMAT、CAST AS DATE、YEAR、MONTH、DAYOFMONTH、HOUR、TIMESTAMPDIFF、TIMESTAMPADD、
         * TRUNCATE、REGEXP_REPLACE、LIMIT（含繫結引數）、DELETE ... LIMIT、LIKE ... ESCAPE 均可執行
         */
        DM,
        /**
         * 神通：僅普通片段使用。沒有 DATE_FORMAT、TIMESTAMPDIFF、FIND_IN_SET、DAY 函式，CAST AS DATE 保留時分秒，DELETE 不支援 LIMIT，
         * 這些片段單獨處理；HOUR、無 FROM 的 SELECT、SELECT 的 LIMIT（含 0 與繫結引數）、REGEXP_REPLACE（三引數預設全域性替換）與原有片段相同。
         * JSON 片段仍為 {@link #ORIGINAL}（未驗收）。
         * 本組原生驗證的是神通 7.0.14、oscarJDBC8-4.1.152（後設資料中的驅動版本為 7.20），其它版本、相容模式仍需驗收
         */
        OSCAR

    }

    // ========== 日期字串 ==========

    /**
     * 按天格式化為 yyyy-MM-dd 字串；原有片段為 DATE_FORMAT(column, '%Y-%m-%d')
     *
     * @param column 列名
     * @return SQL 片段
     */
    public static String formatDate(String column) {
        return formatDate(getDialect(), column);
    }

    /**
     * 按指定方言生成 yyyy-MM-dd 字串，保留各分支原有格式。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return SQL 片段
     */
    static String formatDate(Dialect dialect, String column) {
        return formatDatePattern(dialect, column, "YYYY-MM-DD", 23);
    }

    /**
     * 按月格式化為 yyyyMM 字串；原有片段為 DATE_FORMAT(column, '%Y%m')
     *
     * @param column 列名
     * @return SQL 片段
     */
    public static String formatYearMonth(String column) {
        return formatYearMonth(getDialect(), column);
    }

    /**
     * 按指定方言生成 yyyyMM 字串，供 CRM 按月統計使用。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return SQL 片段
     */
    static String formatYearMonth(Dialect dialect, String column) {
        return formatDatePattern(dialect, column, "YYYYMM", 112);
    }

    /**
     * 按月格式化為 yyyy-MM 字串；原有片段為 DATE_FORMAT(column, '%Y-%m')，與 {@link #formatYearMonth(String)} 同族，月份補零，列為 NULL 時為 NULL
     *
     * 注意：此前的 CONCAT(EXTRACT(YEAR ...), '-', LPAD(CONCAT(EXTRACT(MONTH ...)), 2, '0')) 中，單引數的 CONCAT 在達夢無法解析
     *
     * @param column 列名
     * @return SQL 片段
     */
    public static String formatYearDashMonth(String column) {
        return formatYearDashMonth(getDialect(), column);
    }

    /**
     * 按指定方言生成 yyyy-MM 字串，供交易統計月份標籤使用。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return SQL 片段
     */
    static String formatYearDashMonth(Dialect dialect, String column) {
        return formatDatePattern(dialect, column, "YYYY-MM", 120);
    }

    /**
     * 按日期格式生成日期字串：PostgreSQL、Oracle、神通直接 TO_CHAR；SQL Server 按樣式 CONVERT，並擷取為格式的長度；
     * 原有片段將格式中的 YYYY、MM、DD 換為 DATE_FORMAT 的 %Y、%m、%d
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @param pattern 由 YYYY、MM、DD 與分隔符組成的格式，例如 YYYY-MM-DD
     * @param sqlServerStyle SQL Server CONVERT 的樣式，其結果擷取格式的長度後與格式一致
     * @return SQL 片段
     */
    private static String formatDatePattern(Dialect dialect, String column, String pattern, int sqlServerStyle) {
        checkColumn(column);
        switch (dialect) {
            case POSTGRESQL:
            case ORACLE:
            case OSCAR:
                return "TO_CHAR(" + column + ", '" + pattern + "')";
            case SQLSERVER:
                return "CONVERT(varchar(" + pattern.length() + "), " + column + ", " + sqlServerStyle + ")";
            default:
                return "DATE_FORMAT(" + column + ", '"
                        + pattern.replace("YYYY", "%Y").replace("MM", "%m").replace("DD", "%d") + "')";
        }
    }

    /**
     * 按天分組；原有片段為 CAST(column AS DATE)，新方言輸出 yyyy-MM-dd 字串
     *
     * 適用於同時相容日期值與 yyyy-MM-dd 字串的消費者
     *
     * 注意：此前原有片段為 DATE(column)，達夢不支援 DATE 函式；MySQL 中兩者等價
     *
     * @param column 列名
     * @return SQL 片段
     */
    public static String date(String column) {
        return date(getDialect(), column);
    }

    /**
     * 生成按天分組表示式；與 {@link #castDateText(Dialect, String)} 相同，原路徑為 CAST AS DATE，新分支返回日期文字。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return SQL 片段
     */
    static String date(Dialect dialect, String column) {
        return castDateText(dialect, column);
    }

    /**
     * 按天分組；原有片段為 CAST(column AS DATE)，新方言輸出 yyyy-MM-dd 字串
     *
     * 適用於 String 型別的消費者
     *
     * @param column 列名
     * @return SQL 片段
     */
    public static String castDateText(String column) {
        return castDateText(getDialect(), column);
    }

    /**
     * 生成 String 日期消費者所需的轉換表示式，保留原路徑 CAST AS DATE。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return SQL 片段
     */
    static String castDateText(Dialect dialect, String column) {
        checkColumn(column);
        if (isOriginal(dialect)) {
            return "CAST(" + column + " AS DATE)";
        }
        return formatDate(dialect, column);
    }

    // ========== 日期值 ==========

    /**
     * 按天截斷為日期值；原有片段為 CAST(column AS DATE)
     *
     * 適用於 LocalDate 型別的消費者
     *
     * @param column 列名
     * @return SQL 片段
     */
    public static String castDate(String column) {
        return castDate(getDialect(), column);
    }

    /**
     * 生成 LocalDate 消費者所需的日期值；Oracle 用 TRUNC 去掉時分秒。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return SQL 片段
     */
    static String castDate(Dialect dialect, String column) {
        checkColumn(column);
        if (dialect == Dialect.ORACLE || dialect == Dialect.OSCAR) {
            // Oracle、神通的 DATE 包含時分秒，CAST AS DATE 不會截斷
            return "TRUNC(" + column + ")";
        }
        return "CAST(" + column + " AS DATE)";
    }

    /**
     * 按天截斷為當天零點的日期時間值；原有片段為 CAST(column AS DATE)
     *
     * 適用於 LocalDateTime 型別的消費者
     *
     * @param column 列名
     * @return SQL 片段
     */
    public static String dayStart(String column) {
        return dayStart(getDialect(), column);
    }

    /**
     * 生成 LocalDateTime 消費者所需的當天零點：新方言截斷後再轉為時間戳型別，避免驅動無法將 DATE 對映為 LocalDateTime；
     * 原有路徑沿用 CAST AS DATE，由原有驅動處理對映。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return SQL 片段
     */
    static String dayStart(Dialect dialect, String column) {
        checkColumn(column);
        switch (dialect) {
            case POSTGRESQL:
                return "CAST(CAST(" + column + " AS DATE) AS TIMESTAMP)";
            case ORACLE:
            case OSCAR:
                return "CAST(TRUNC(" + column + ") AS TIMESTAMP)";
            case SQLSERVER:
                return "CAST(CAST(" + column + " AS DATE) AS datetime2)";
            default:
                return "CAST(" + column + " AS DATE)";
        }
    }

    // ========== 日期部件 ==========

    /**
     * 月份（1-12）；原有片段為 MONTH(column)
     *
     * @param column 列名
     * @return SQL 片段
     */
    public static String month(String column) {
        return month(getDialect(), column);
    }

    /**
     * 按指定方言提取月份。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return 月份 SQL 表示式
     */
    static String month(Dialect dialect, String column) {
        return datePart(dialect, column, "MONTH");
    }

    /**
     * 年份；原有片段為 YEAR(column)
     *
     * @param column 列名
     * @return SQL 片段
     */
    public static String year(String column) {
        return year(getDialect(), column);
    }

    /**
     * 按指定方言提取年份，供 CRM 業績目標篩選使用。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return 年份 SQL 表示式
     */
    static String year(Dialect dialect, String column) {
        return datePart(dialect, column, "YEAR");
    }

    /**
     * 日（1-31）；原有片段為 DAYOFMONTH(column)
     *
     * @param column 列名
     * @return SQL 片段
     */
    public static String dayOfMonth(String column) {
        return dayOfMonth(getDialect(), column);
    }

    /**
     * 按指定方言提取月內日，原路徑保留 DAYOFMONTH。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return 日 SQL 表示式
     */
    static String dayOfMonth(Dialect dialect, String column) {
        checkColumn(column);
        if (isOriginal(dialect)) {
            return "DAYOFMONTH(" + column + ")";
        }
        return datePart(dialect, column, "DAY");
    }

    /**
     * 小時（0-23）；原有片段為 HOUR(column)
     *
     * 僅適用於不帶時區的日期時間列（LocalDateTime 契約）
     *
     * @param column 列名
     * @return SQL 片段
     */
    public static String hour(String column) {
        return hour(getDialect(), column);
    }

    /**
     * 按指定方言提取小時：Oracle 的 DATE 不支援 EXTRACT(HOUR)，需先轉為 TIMESTAMP(9)，避免預設精度 6 將小數秒進位到下一小時；
     * SQL Server 沒有 HOUR 函式。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return 小時 SQL 表示式
     */
    static String hour(Dialect dialect, String column) {
        checkColumn(column);
        switch (dialect) {
            case POSTGRESQL:
                return "CAST(EXTRACT(HOUR FROM " + column + ") AS INTEGER)";
            case ORACLE:
                return "EXTRACT(HOUR FROM CAST(" + column + " AS TIMESTAMP(9)))";
            case SQLSERVER:
                return "DATEPART(HOUR, " + column + ")";
            default:
                return "HOUR(" + column + ")";
        }
    }

    /**
     * 日期部件：PostgreSQL 的 EXTRACT 返回 numeric，需要轉為整數；神通沒有 DAY 函式，與 Oracle 一致使用 EXTRACT；
     * 原有片段與 SQL Server 均為 field(column)
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @param field 程式碼中固定的 YEAR、MONTH 或 DAY
     * @return 日期部件 SQL 表示式
     */
    private static String datePart(Dialect dialect, String column, String field) {
        checkColumn(column);
        switch (dialect) {
            case POSTGRESQL:
                return "CAST(EXTRACT(" + field + " FROM " + column + ") AS INTEGER)";
            case ORACLE:
            case OSCAR:
                return "EXTRACT(" + field + " FROM " + column + ")";
            default:
                return field + "(" + column + ")";
        }
    }

    // ========== 聚合 ==========

    /**
     * 平均成交週期（天）：兩個時間之間的完整天數（向零截斷）求平均，保留 1 位小數（截斷），無資料時為 0
     *
     * 原有片段為 COALESCE(TRUNCATE(AVG(TIMESTAMPDIFF(DAY, begin, end)), 1), 0)。
     * 僅適用於不帶時區的日期時間列（LocalDateTime 契約）；帶時區的 TIMESTAMP WITH TIME ZONE、datetimeoffset 不在適用範圍內
     *
     * 1. Oracle：兩列均升格為 TIMESTAMP(9)，DATE、TIMESTAMP(0~9) 均不丟失小數秒，INTERVAL 的 DAY 部分即向零截斷的完整天數
     * 2. SQL Server 2012+：DATEDIFF(DAY) 按日期邊界計數，按時刻修正為完整天數；先轉 datetime2(7) 再取 time(7)，
     *    相容 date、datetime、datetime2；AVG 使用 DECIMAL 避免整數平均，ROUND(..., 1, 1) 為截斷
     * 3. 神通：沒有 TIMESTAMPDIFF，INTERVAL 不支援 EXTRACT；同 SQL Server 按日期差、time(6) 的時刻修正為完整天數，
     *    日期差取 TRUNC 後兩個零點之間的 DATEDIFF('DAY')，與其按邊界還是按完整天數計數無關；AVG 使用 NUMBER
     *    （NUMERIC 預設標度為 0），TRUNC(..., 1) 為截斷
     *
     * @param beginColumn 開始時間列名
     * @param endColumn   結束時間列名
     * @return SQL 片段
     */
    public static String customerDealCycle(String beginColumn, String endColumn) {
        return customerDealCycle(getDialect(), beginColumn, endColumn);
    }

    /**
     * 按指定方言生成平均完整天數；原有路徑繼續使用原表示式。
     *
     * @param dialect 已識別的資料庫方言
     * @param beginColumn 程式碼中固定的開始時間列名
     * @param endColumn 程式碼中固定的結束時間列名
     * @return 平均成交週期 SQL 表示式
     */
    static String customerDealCycle(Dialect dialect, String beginColumn, String endColumn) {
        checkColumn(beginColumn);
        checkColumn(endColumn);
        switch (dialect) {
            case POSTGRESQL:
                return "COALESCE(TRUNC(AVG(CAST(EXTRACT(DAY FROM (CAST(" + endColumn + " AS TIMESTAMP) - CAST("
                        + beginColumn + " AS TIMESTAMP))) AS NUMERIC)), 1), 0)";
            case ORACLE:
                return "COALESCE(TRUNC(AVG(EXTRACT(DAY FROM (CAST(" + endColumn + " AS TIMESTAMP(9)) - CAST("
                        + beginColumn + " AS TIMESTAMP(9))))), 1), 0)";
            case SQLSERVER: {
                String beginTime = "CAST(CAST(" + beginColumn + " AS datetime2(7)) AS time(7))";
                String endTime = "CAST(CAST(" + endColumn + " AS datetime2(7)) AS time(7))";
                String days = "DATEDIFF(DAY, " + beginColumn + ", " + endColumn + ")";
                // 正向時，結束時刻早於開始時刻說明最後一天不完整；反向時同理，均向零修正 1 天
                return "COALESCE(ROUND(AVG(CAST((CASE WHEN " + endColumn + " >= " + beginColumn
                        + " THEN " + days + " - CASE WHEN " + endTime + " < " + beginTime + " THEN 1 ELSE 0 END"
                        + " ELSE " + days + " + CASE WHEN " + endTime + " > " + beginTime + " THEN 1 ELSE 0 END END)"
                        + " AS DECIMAL(19, 4))), 1, 1), 0)";
            }
            case OSCAR: {
                String beginTime = "CAST(" + beginColumn + " AS TIME(6))";
                String endTime = "CAST(" + endColumn + " AS TIME(6))";
                String days = "DATEDIFF('DAY', TRUNC(" + beginColumn + "), TRUNC(" + endColumn + "))";
                return "COALESCE(TRUNC(AVG(CAST((CASE WHEN " + endColumn + " >= " + beginColumn
                        + " THEN " + days + " - CASE WHEN " + endTime + " < " + beginTime + " THEN 1 ELSE 0 END"
                        + " ELSE " + days + " + CASE WHEN " + endTime + " > " + beginTime + " THEN 1 ELSE 0 END END)"
                        + " AS NUMBER)), 1), 0)";
            }
            default:
                return "COALESCE(TRUNCATE(AVG(TIMESTAMPDIFF(DAY, " + beginColumn + ", " + endColumn + ")), 1), 0)";
        }
    }

    // ========== 其它 ==========

    /**
     * 頂層 SELECT 無 FROM 時的補充：Oracle 為 FROM DUAL，其它為空
     *
     * @return SQL 片段
     */
    public static String fromDual() {
        return fromDual(getDialect());
    }

    /**
     * 為無頂層 FROM 的標量彙總補充 Oracle DUAL，其他分支保持空文字。
     *
     * @param dialect 已識別的資料庫方言
     * @return Oracle 為 FROM DUAL，其他為空字串
     */
    static String fromDual(Dialect dialect) {
        return dialect == Dialect.ORACLE ? "FROM DUAL" : "";
    }

    // TODO @AI：後續 creator 和 updater 改成 Long 後，移除使用者編號轉換及相關適配。
    /**
     * 建立者、更新者等文字列中的使用者編號，用於與使用者主鍵等值關聯，例如 u.id = auditUserId("t.creator")
     *
     * 1. 只轉換全為數字的文字，前導零按數值匹配（0030 為 30）；NULL、空串、含非數字字元時為 NULL，不與任何使用者匹配
     * 2. 結果與主鍵同為整數型別，主鍵保持裸列比較，可按主鍵查詢：PostgreSQL、SQL Server、達夢、神通為 BIGINT，
     *    Oracle 為 NUMBER(20)；原有片段為 DECIMAL(20, 0)（MySQL 沒有 CAST AS BIGINT，H2 的 SIGNED 為 INT）
     * 3. CAST 寫在 CASE 之外，CASE 只返回驗證後的文字：達夢會提前計算 CASE 分支中的 CAST
     * 4. 超出 BIGINT 的數字文字不在支援範圍：PostgreSQL、達夢、神通、H2 及 Oracle（超過 20 位）報錯，其它不匹配；
     *    SQL Server 的 TRY_CAST 允許首尾空格與正負號，例如 ' 30'、'+30' 匹配 30
     *
     * @param column 程式碼中固定的文字列名，例如 t.creator
     * @return 使用者編號的 SQL 片段，非使用者編號時為 NULL
     */
    public static String auditUserId(String column) {
        return auditUserId(getDialect(), column);
    }

    /**
     * 按指定方言生成文字列中的使用者編號
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的文字列名
     * @return 使用者編號的 SQL 片段
     */
    static String auditUserId(Dialect dialect, String column) {
        checkColumn(column);
        switch (dialect) {
            case POSTGRESQL:
                // PostgreSQL 的 $ 只匹配文字末尾；轉換為 NUMERIC 與 BIGINT 主鍵比較時不能按主鍵查詢
                return "CAST(CASE WHEN " + column + " ~ '^[0-9]+$' THEN " + column + " END AS BIGINT)";
            case ORACLE:
                // Oracle 的空串即 NULL
                return "CAST(CASE WHEN NOT REGEXP_LIKE(" + column + ", '[^0-9]') THEN " + column + " END AS NUMBER(20))";
            case SQLSERVER:
                // TRY_CAST 的空串為 0，先轉為 NULL；比較時忽略尾部空格，空白串同樣為 NULL
                return "TRY_CAST(NULLIF(" + column + ", '') AS BIGINT)";
            case DM:
            case OSCAR:
                return "CAST(CASE WHEN NOT REGEXP_LIKE(" + column + ", '[^0-9]') THEN NULLIF(" + column + ", '') END AS BIGINT)";
            default:
                // 按“不含非數字”判斷，避免 MySQL 的 $ 匹配末尾換行之前的位置
                return "CAST(CASE WHEN " + column + " NOT REGEXP '[^0-9]' THEN NULLIF(" + column + ", '') END AS DECIMAL(20, 0))";
        }
    }

    // ========== 逗號分隔列表 ==========

    /**
     * 兩列之間的 FIND_IN_SET 關聯條件：數值 ID 列的值是否為逗號分隔列表列中的一個元素；原有片段為 FIND_IN_SET(valueColumn, listColumn)
     *
     * 1. 列表按英文逗號分隔、元素兩側不含空格，與 FIND_IN_SET 一致；元素重複時，同一行仍只匹配一次
     * 2. 任一列為 NULL 時不匹配
     * 3. 原有片段在 MySQL 的 ON / WHERE 中按非 0 為真；達夢不把數值當作條件，與 {@link DbTypeEnum#DM} 的範本一致追加 &lt;&gt; 0；
     *    神通沒有 FIND_IN_SET 函式，使用 POSITION，ID 轉為 TEXT 拼接（不指定長度的 VARCHAR 為 VARCHAR(1)，大編號溢位報錯）
     *
     * 列與引數值比較時，使用 {@link MyBatisUtils#findInSet(String, java.util.Collection)}
     *
     * @param valueColumn 數值型別的 ID 列名，例如 cc.id、contact_id
     * @param listColumn  逗號分隔的列表列名，例如 cfur.contact_ids
     * @return SQL 條件片段
     */
    public static String findInSetColumn(String valueColumn, String listColumn) {
        return findInSetColumn(getDialect(), valueColumn, listColumn);
    }

    /**
     * 按指定方言生成兩列之間的 FIND_IN_SET 關聯條件；兩側補充逗號，避免 1 匹配到 11、21 等相鄰 ID。
     *
     * @param dialect 已識別的資料庫方言
     * @param valueColumn 程式碼中固定的數值 ID 列名，SQL Server 按 varchar(20) 轉換，可容納 bigint
     * @param listColumn 程式碼中固定的逗號分隔列表列名
     * @return SQL 條件片段
     */
    static String findInSetColumn(Dialect dialect, String valueColumn, String listColumn) {
        checkIdColumn(valueColumn);
        checkColumn(listColumn);
        switch (dialect) {
            case POSTGRESQL:
                return "POSITION(',' || CAST(" + valueColumn + " AS VARCHAR) || ',' IN ',' || " + listColumn + " || ',') > 0";
            case ORACLE:
                // Oracle 拼接時 NULL 按空串處理，需要排除 NULL，否則會匹配到列表中的空元素
                return "(" + valueColumn + " IS NOT NULL AND INSTR(',' || " + listColumn + " || ',', ',' || "
                        + valueColumn + " || ',') > 0)";
            case SQLSERVER:
                // SQL Server 2012–2016 可關閉 CONCAT_NULL_YIELDS_NULL，顯式排除 NULL ID，避免匹配列表中的空元素
                return "(" + valueColumn + " IS NOT NULL AND CHARINDEX(',' + CAST(" + valueColumn
                        + " AS varchar(20)) + ',', ',' + " + listColumn + " + ',') > 0)";
            case DM:
                return "FIND_IN_SET(" + valueColumn + ", " + listColumn + ") <> 0";
            case OSCAR:
                // 拼接 NULL 的結果未驗收，與 Oracle 一致顯式排除 NULL ID，避免匹配列表中的空元素
                return "(" + valueColumn + " IS NOT NULL AND POSITION(',' || CAST(" + valueColumn + " AS TEXT) || ',' IN ',' || "
                        + listColumn + " || ',') > 0)";
            default:
                return "FIND_IN_SET(" + valueColumn + ", " + listColumn + ")";
        }
    }

    // ========== JSON 陣列 ==========

    /**
     * JSON 陣列列是否包含 {0} 繫結的數值 ID，供 Wrapper 的 apply 使用，ID 必須作為 apply 的引數繫結
     *
     * 1. 原有片段：wrapArray 為 false 時為 JSON_CONTAINS(column, {0})，引數為 ID 的數字文字；
     *    為 true 時為 JSON_CONTAINS(column, JSON_ARRAY({0}))，引數為 Long
     * 2. PostgreSQL、瀚高（原生驅動 jdbc:highgo:）、人大金倉、openGauss、GaussDB（含 MogDB）：
     *    CAST(column AS jsonb) @&gt; CAST(CONCAT('[', COALESCE(CAST(CAST({0} AS BIGINT) AS TEXT), 'null'), ']') AS jsonb)，
     *    相容 jsonb、json 與 JSON 文字列；引數先轉為 BIGINT（非整數文字報錯），再拼成單元素 JSON 陣列，按數字匹配，
     *    陣列中的字串 "1" 不匹配 1，超出 2^53 的相鄰編號不會互相匹配；
     *    引數為 null 時拼成 [null]，匹配陣列中的 null 元素，與原有 JSON_CONTAINS(column, JSON_ARRAY(NULL)) 一致；列為 NULL 時不匹配。
     *    不使用 jsonb_build_array：openGauss、GaussDB 沒有該函式；不使用 || 拼接：openGauss 的 A、B 相容模式下，
     *    || 會忽略 NULL 或作為邏輯或，因此使用 CONCAT，並由 COALESCE 保證拼接的值不為 NULL
     * 3. Oracle、SQL Server 2012+、H2：僅支援平面 Long / null 陣列（應用以 List&lt;Long&gt; 寫入的資料），元素兩側允許空白；
     *    整個陣列含字串、巢狀陣列、物件、小數、空元素、超出 Long 範圍等非法元素時整體不匹配，不等價於通用 JSON_CONTAINS。
     *    引數為 null 時匹配陣列中的 null 元素，與原有 JSON_CONTAINS(column, JSON_ARRAY(NULL)) 一致；列為 NULL 時不匹配
     * 4. 達夢、神通等其它資料庫保持原有片段
     *
     * @param column    JSON 陣列列名，元素為數值 ID
     * @param wrapArray 原有片段是否使用 JSON_ARRAY 包裝引數
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    public static String jsonArrayContains(String column, boolean wrapArray) {
        return jsonArrayContains(getJsonDialect(), column, wrapArray);
    }

    /**
     * 按指定方言生成 JSON 陣列包含數值 ID 的條件；原有路徑保持 JSON_CONTAINS 片段，{0} 在片段中只出現一次。
     *
     * @param dialect 已識別的 JSON 方言
     * @param column 程式碼中固定的 JSON 陣列列名
     * @param wrapArray 原有片段是否使用 JSON_ARRAY 包裝引數
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    static String jsonArrayContains(Dialect dialect, String column, boolean wrapArray) {
        checkColumn(column);
        switch (dialect) {
            case POSTGRESQL:
                return "CAST(" + column + " AS jsonb) @> CAST(CONCAT('[', COALESCE(CAST(CAST({0} AS BIGINT) AS TEXT), 'null'), ']') AS jsonb)";
            case ORACLE:
                // 數值按 TM9 格式與固定小數點字元轉為文字，不受 NLS 影響
                return longArrayContains(column, ORACLE_LONG_ARRAY_PATTERN,
                        "TO_CHAR(CAST({0} AS NUMBER(19, 0)), 'TM9', 'NLS_NUMERIC_CHARACTERS = ''.,''')");
            case SQLSERVER:
                return sqlServerJsonLongArrayContains(column);
            case H2:
                return longArrayContains(column, H2_LONG_ARRAY_PATTERN, "CAST(CAST({0} AS BIGINT) AS VARCHAR)");
            default:
                return wrapArray ? "JSON_CONTAINS(" + column + ", JSON_ARRAY({0}))" : "JSON_CONTAINS(" + column + ", {0})";
        }
    }

    /**
     * Oracle、H2：先用 REGEXP_LIKE 驗證整個值為平面 Long / null 陣列，再去掉空白、將首尾括號換為逗號，按 ,元素, 精確匹配。
     * 引數為 null 時匹配 null 元素，避免 Oracle 空串即 NULL 的拼接陷阱
     *
     * @param column 程式碼中固定的 JSON 陣列列名
     * @param arrayPattern 整體格式的正則：{@link #ORACLE_LONG_ARRAY_PATTERN} 或 H2 專用的 {@link #H2_LONG_ARRAY_PATTERN}
     * @param idText {0} 繫結的編號轉為十進位制文字的表示式
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    private static String longArrayContains(String column, String arrayPattern, String idText) {
        // 注意：不能使用 TRANSLATE，Oracle 的 CLOB 列超過 4000 位元組時會報 ORA-22835；REPLACE 對 CLOB 返回 CLOB
        String text = "REPLACE(REPLACE(REPLACE(" + column + ", CHR(9), ' '), CHR(10), ' '), CHR(13), ' ')";
        return "(REGEXP_LIKE(" + text + ", '" + arrayPattern + "')"
                + " AND NOT REGEXP_LIKE(" + column + ", '" + LONG_OVERFLOW_PATTERN + "')"
                + " AND INSTR(REPLACE(REPLACE(REPLACE(" + text + ", ' ', ''), '[', ','), ']', ','),"
                + " ',' || COALESCE(" + idText + ", 'null') || ',') > 0)";
    }

    /**
     * SQL Server 2012+：不使用 OPENJSON（要求 2016+ 且相容層級 130+），用 XML 驗證元素
     *
     * 1. TAB、LF、CR 替換為空格後修剪整個值，要求首尾為 [ ]；括號內只允許數字、-、逗號、空格及 null 的小寫字母（BIN2 比較），
     *    此時不含 XML 元字元，按逗號拆成 &lt;r&gt;&lt;i&gt;...&lt;/i&gt;&lt;/r&gt;，其它值拆成空的 &lt;r/&gt;
     * 2. 用 .query('.') 物化一份 XML 副本，再對整個文件執行一次 exist 驗證（見 {@link #SQL_SERVER_LONG_ARRAY_XQUERY}）：
     *    直接對內聯 CAST 的 XML 執行時可能重複解析，本次驗證中 1400 個元素的陣列會明顯變慢
     * 3. 驗證透過後，去掉空格、首尾補逗號，按 ,元素, 用 CHARINDEX 匹配；引數在 SQL 內轉為 bigint 再轉文字，
     *    相容 String、Long 引數；為 null 時匹配 null 元素
     *
     * 注意：最低按 SQL Server 2012 的語法編寫，實際只在 SQL Server 2017（相容層級 110）上驗收。
     * 表別名使用 yd_j 字首，避免遮蔽外層查詢的別名
     *
     * @param column 程式碼中固定的 JSON 陣列列名
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    private static String sqlServerJsonLongArrayContains(String column) {
        return "EXISTS (SELECT 1"
                + " FROM (SELECT LTRIM(RTRIM(REPLACE(REPLACE(REPLACE(CAST(" + column + " AS nvarchar(max)),"
                + "CHAR(9),N' '),CHAR(10),N' '),CHAR(13),N' '))) AS doc) yd_jd"
                + " CROSS APPLY (SELECT CASE WHEN LEFT(yd_jd.doc,1)=N'[' AND RIGHT(yd_jd.doc,1)=N']'"
                + " THEN SUBSTRING(yd_jd.doc,2,CASE WHEN LEN(yd_jd.doc)>=2 THEN LEN(yd_jd.doc)-2 ELSE 0 END)"
                + " ELSE NULL END AS body) yd_jb"
                + " CROSS APPLY (SELECT CAST(CASE WHEN yd_jb.body IS NOT NULL"
                + " AND PATINDEX(N'%[^0-9,nul -]%',COALESCE(yd_jb.body,N'') COLLATE Latin1_General_100_BIN2)=0"
                + " AND LTRIM(RTRIM(yd_jb.body))<>N''"
                + " THEN N'<r><i>'+REPLACE(yd_jb.body,N',',N'</i><i>')+N'</i></r>' ELSE N'<r/>' END AS XML) AS tokens) yd_jx"
                + " CROSS APPLY (SELECT yd_jx.tokens.query('.') AS tokens) yd_jm"
                + " WHERE yd_jm.tokens.exist('" + SQL_SERVER_LONG_ARRAY_XQUERY + "') = 1"
                + " AND CHARINDEX(N','+COALESCE(CONVERT(nvarchar(20),CAST({0} AS BIGINT)),N'null')+N',',"
                + "N','+REPLACE(yd_jb.body,N' ',N'')+N',')>0)";
    }

    /**
     * 生成與 max 位數相同、數值更大的十進位制數字串的正則，例如 max 為 18 時為 (1[9-9]|[2-9][0-9]{1})
     *
     * @param max 不含符號的十進位制數字串
     * @return 正則片段，不含 {0} 這樣會被 Wrapper 當作佔位符的文字
     */
    static String greaterDigitsPattern(String max) {
        String pattern = null;
        for (int i = max.length() - 1; i >= 0; i--) {
            char digit = max.charAt(i);
            int rest = max.length() - 1 - i;
            String greater = digit == '9' ? null
                    : "[" + (char) (digit + 1) + "-9]" + (rest > 0 ? "[0-9]{" + rest + "}" : "");
            String same = pattern == null ? null : digit + pattern;
            if (same == null) {
                pattern = greater;
            } else {
                pattern = greater == null ? same : "(" + same + "|" + greater + ")";
            }
        }
        return pattern;
    }

    // ========== JSON 欄位值 ==========
    //
    // 1. 列為 JSON 物件文字（例如 CMS 模型的 model_values、問卷的 answer_json），按鍵取標量值後比較或排序；
    //    鍵只允許 {@link #JSON_KEY_PATTERN} 的格式，拼接為路徑字面量（Oracle、SQL Server 2016 的 JSON 路徑必須是字面量），業務值均為編號引數
    // 2. 統一語義：鍵缺失、JSON null、列為 NULL 均為 SQL NULL，比較不命中、排序歸入空值；數字、日期按格式識別，非法值為 NULL，不報錯
    // 3. 方言按 {@link #resolveJsonValueDialect(DatabaseMetaData)} 識別：在資料庫產品方言的基礎上單獨識別達夢，神通、SQL Server 2012 以下仍為原有片段；
    //    H2 輸出原有片段，僅用於單元測試驗證 SQL 文字
    // 4. 原有片段：MySQL 8.0 待實庫驗收；MariaDB 沒有 CAST(... AS JSON)，神通、OceanBase、TiDB 未驗收
    // 5. 達夢：沒有 MySQL 的中綴 REGEXP，JSON_UNQUOTE 的結果不能直接轉為 DECIMAL，繫結的 Long 不能 CAST(... AS JSON)，
    //    數字、日期改用 JSON_VALUE 與 REGEXP_LIKE，編號、陣列改用 JSON_OVERLAPS，其它與原有片段相同；
    //    達夢可能先於 CASE 條件執行轉換，格式驗證放在 CAST 的輸入中（非法值先成為 NULL），不依賴 AND、CASE 的短路
    // 6. Oracle：使用 JSON_VALUE、JSON_EXISTS 與路徑中的 type() 方法，文字使用 RETURNING CLOB（不截斷），陣列逐元素按型別比較使用 JSON_TABLE，
    //    需要 Oracle 18c+；RETURNING 與 JSON_TABLE 需要 JSqlParser 5.4+（租戶、資料許可權外掛解析 SQL），不使用 ON ERROR、PASSING 子句
    // 7. SQL Server：JSON_VALUE 需要 2016+；按型別比較的片段使用 OPENJSON，還需要資料庫相容層級 130+，見各方法說明

    /**
     * JSON 物件列中鍵對應的標量文字：字串為原文，數字、布林為其 JSON 文字；鍵缺失、JSON null、陣列、物件均為 NULL
     *
     * 1. 原有片段：CASE WHEN JSON_TYPE(...) NOT IN ('NULL', 'ARRAY', 'OBJECT') THEN JSON_UNQUOTE(JSON_EXTRACT(...)) END，
     *    排除原 JSON_UNQUOTE 將 JSON null 轉為的文字 'null'
     * 2. PostgreSQL：jsonb_typeof 為 string、number、boolean 時取 jsonb_extract_path_text
     * 3. Oracle：JSON_VALUE(... RETURNING CLOB)，長文字不截斷；CLOB 可以 LIKE，但不能直接排序，排序見 {@link #jsonOrderBy(String, String, Class)}
     * 4. SQL Server：OPENJSON 按鍵取值（nvarchar(max)，不截斷），需要相容層級 130+
     *
     * 比較、排序使用各資料庫的預設排序規則，例如 SQL Server 預設不區分大小寫，與 MySQL 的 utf8mb4_bin 不同
     *
     * @param column JSON 物件列名
     * @param key    鍵
     * @return SQL 表示式，不含編號引數
     */
    public static String jsonText(String column, String key) {
        return jsonText(getJsonValueDialect(), column, key);
    }

    /**
     * 按指定方言生成 JSON 標量文字表示式。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @return SQL 表示式
     */
    static String jsonText(Dialect dialect, String column, String key) {
        checkColumn(column);
        checkJsonKey(key);
        switch (dialect) {
            case POSTGRESQL:
                return "CASE WHEN jsonb_typeof(" + postgreSQLJsonNode(column, key) + ") IN ('string', 'number', 'boolean')"
                        + " THEN " + postgreSQLJsonText(column, key) + " END";
            case ORACLE:
                return "JSON_VALUE(" + column + ", " + jsonPathLiteral(key, "") + " RETURNING CLOB)";
            case SQLSERVER:
                return "(SELECT yd_jo.\"value\"" + sqlServerJsonMember(column, key) + " AND yd_jo.\"type\" IN (1, 2, 3))";
            default:
                return "CASE WHEN JSON_TYPE(" + mysqlJsonExtract(column, key) + ") NOT IN ('NULL', 'ARRAY', 'OBJECT')"
                        + " THEN " + mysqlJsonUnquote(column, key) + " END";
        }
    }

    /**
     * JSON 物件列中鍵對應的數值：JSON 數字或數字字串，文字符合 {@link #JSON_NUMBER_PATTERN} 且不超過 64 個字元時轉為數值，其它為 NULL
     *
     * 1. 原有片段：DECIMAL(30, 10)，與原有精度一致，整數部分超過 20 位時按 MySQL 規則截斷為最大值；JSON null、布林、
     *    非數字字串不再被轉為 0
     * 2. PostgreSQL：NUMERIC；Oracle：TO_NUMBER，小數點替換為會話的小數點字元，不受 NLS_NUMERIC_CHARACTERS 影響
     * 3. SQL Server：JSON_VALUE（2016+，不要求相容層級 130），按首字元與字符集初篩後轉為 DECIMAL(38, 10)，
     *    科學計數法按文字精確展開，見 {@link #sqlServerDecimal(String)}；十進位制數的 TRY_CAST 比正則寬鬆，例如 1. 也能轉換，
     *    整數部分超過 28 位時為 NULL
     * 4. 達夢：JSON_VALUE 的文字按 REGEXP_LIKE（{@link #DM_NUMBER_PATTERN}）驗證後轉為 DECIMAL(30, 10)，驗證在 CAST 的輸入中，
     *    絕對值不小於 1E+20 的值為 NULL
     *
     * @param column JSON 物件列名
     * @param key    鍵
     * @return SQL 表示式，不含編號引數
     */
    public static String jsonNumber(String column, String key) {
        return jsonNumber(getJsonValueDialect(), column, key);
    }

    /**
     * 按指定方言生成 JSON 數值表示式；轉換隻在格式驗證透過後執行，非法歷史資料不會使查詢報錯。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @return SQL 表示式
     */
    static String jsonNumber(Dialect dialect, String column, String key) {
        checkColumn(column);
        checkJsonKey(key);
        switch (dialect) {
            case POSTGRESQL: {
                String text = postgreSQLJsonText(column, key);
                return "CASE WHEN " + text + " ~ '" + JSON_NUMBER_PATTERN + "' AND LENGTH(" + text + ") <= "
                        + JSON_NUMBER_MAX_LENGTH + " THEN CAST(" + text + " AS NUMERIC) END";
            }
            case ORACLE: {
                String text = oracleJsonValue(column, key, "");
                return "CASE WHEN REGEXP_LIKE(" + text + ", '" + JSON_NUMBER_PATTERN + "') AND LENGTH(" + text + ") <= "
                        + JSON_NUMBER_MAX_LENGTH + " THEN TO_NUMBER(REPLACE(" + text
                        + ", '.', SUBSTR(TO_CHAR(0.5, 'FM0D0'), 2, 1))) END";
            }
            case SQLSERVER: {
                String text = sqlServerJsonValue(column, key);
                return "CASE WHEN LEN(" + text + ") <= " + JSON_NUMBER_MAX_LENGTH
                        + " AND (" + text + " LIKE N'[0-9]%' OR " + text + " LIKE N'-[0-9]%' OR " + text + " LIKE N'.[0-9]%'"
                        + " OR " + text + " LIKE N'-.[0-9]%')"
                        + " AND SUBSTRING(" + text + ", 2, " + JSON_NUMBER_MAX_LENGTH + ") NOT LIKE N'%[^0-9.Ee+-]%'"
                        + " THEN " + sqlServerDecimal(text) + " END";
            }
            case DM: {
                // 先轉為 DECIMAL(38, 10)（格式驗證後不會溢位），按範圍驗證後再轉為 DECIMAL(30, 10)：
                // 例如 99999999999999999999.99999999995 舍入到 10 位小數後為 1E+20，直接轉 DECIMAL(30, 10) 會溢位報錯；
                // 兩次驗證都在 CAST 的輸入中，比較使用精確的整數字面量，不經過浮點數
                String text = dmJsonValue(column, key);
                String decimal = "CAST(CASE WHEN REGEXP_LIKE(" + text + ", '" + DM_NUMBER_PATTERN + "') AND LENGTH(" + text + ") <= "
                        + JSON_NUMBER_MAX_LENGTH + " THEN " + text + " END AS DECIMAL(38, 10))";
                return "CAST(CASE WHEN " + decimal + " > -" + DM_NUMBER_LIMIT + " AND " + decimal + " < " + DM_NUMBER_LIMIT
                        + " THEN " + decimal + " END AS DECIMAL(30, 10))";
            }
            default: {
                String text = mysqlJsonUnquote(column, key);
                return "CASE WHEN " + text + " REGEXP '" + JSON_NUMBER_PATTERN + "' AND CHAR_LENGTH(" + text + ") <= "
                        + JSON_NUMBER_MAX_LENGTH + " THEN CAST(" + text + " AS DECIMAL(30, 10)) END";
            }
        }
    }

    /**
     * JSON 物件列中鍵對應的日期時間：字串符合 {@link #JSON_DATE_TIME_PATTERN} 時轉為日期時間，其它（含帶時區偏移的文字）為 NULL
     *
     * 1. 原有片段：DATETIME(6)，原有的 DATETIME 會把小數秒進位到下一秒；PostgreSQL：TIMESTAMP（6 位小數秒）
     * 2. Oracle：按長度選擇 TO_TIMESTAMP 的格式（9 位小數秒），格式不受 NLS 影響
     * 3. SQL Server：JSON_VALUE（2016+），按 LIKE 驗證格式後 TRY_CAST 為 datetime2(7)，日曆由 TRY_CAST 驗證；小數秒超過 7 位時截斷
     * 4. 達夢：JSON_VALUE 的文字按 REGEXP_LIKE 驗證後轉為 DATETIME(6)，驗證在 CAST 的輸入中；小數秒超過 6 位時截斷
     *
     * @param column JSON 物件列名
     * @param key    鍵
     * @return SQL 表示式，不含編號引數
     */
    public static String jsonDateTime(String column, String key) {
        return jsonDateTime(getJsonValueDialect(), column, key);
    }

    /**
     * 按指定方言生成 JSON 日期時間表示式；轉換隻在格式與日曆驗證透過後執行，非法歷史資料不會使查詢報錯。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @return SQL 表示式
     */
    static String jsonDateTime(Dialect dialect, String column, String key) {
        checkColumn(column);
        checkJsonKey(key);
        switch (dialect) {
            case POSTGRESQL: {
                String text = postgreSQLJsonText(column, key);
                return "CASE WHEN " + text + " ~ '" + JSON_DATE_TIME_PATTERN + "' THEN CAST(" + text + " AS TIMESTAMP) END";
            }
            case ORACLE: {
                String text = oracleJsonValue(column, key, "");
                String dateTime = "REPLACE(" + text + ", 'T', ' ')";
                return "CASE WHEN REGEXP_LIKE(" + text + ", '" + JSON_DATE_TIME_PATTERN + "') THEN CASE LENGTH(" + text + ")"
                        + " WHEN 10 THEN TO_TIMESTAMP(" + text + ", 'YYYY-MM-DD')"
                        + " WHEN 16 THEN TO_TIMESTAMP(" + dateTime + ", 'YYYY-MM-DD HH24:MI')"
                        + " WHEN 19 THEN TO_TIMESTAMP(" + dateTime + ", 'YYYY-MM-DD HH24:MI:SS')"
                        + " ELSE TO_TIMESTAMP(" + dateTime + ", 'YYYY-MM-DD HH24:MI:SS.FF') END END";
            }
            case SQLSERVER: {
                String text = sqlServerJsonValue(column, key);
                String date = "[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]";
                String minute = date + "[ T][0-9][0-9]:[0-9][0-9]";
                String second = minute + ":[0-9][0-9]";
                return "CASE WHEN " + text + " LIKE N'" + date + "' OR " + text + " LIKE N'" + minute + "'"
                        + " OR " + text + " LIKE N'" + second + "' OR (" + text + " LIKE N'" + second + ".[0-9]%'"
                        + " AND LEN(" + text + ") <= 29 AND SUBSTRING(" + text + ", 21, 9) NOT LIKE N'%[^0-9]%')"
                        + " THEN TRY_CAST(LEFT(REPLACE(" + text + ", N'T', N' '), 27) AS datetime2(7)) END";
            }
            case DM: {
                String text = dmJsonValue(column, key);
                return "CAST(CASE WHEN REGEXP_LIKE(" + text + ", '" + JSON_DATE_TIME_PATTERN + "')"
                        + " THEN SUBSTR(REPLACE(" + text + ", 'T', ' '), 1, 26) END AS DATETIME(6))";
            }
            default: {
                String text = mysqlJsonUnquote(column, key);
                return "CASE WHEN " + text + " REGEXP '" + JSON_DATE_TIME_PATTERN + "' THEN CAST(" + text + " AS DATETIME(6)) END";
            }
        }
    }

    /**
     * 按 JSON 物件列中鍵對應的值排序的 ORDER BY 表示式，依次追加，方向相同：
     * 第一個表示式為空值分組（值為 NULL 時為 0），使空值（含非法值）在升序時排在最前、降序時排在最後，與 MySQL 的 NULL 順序一致
     * （PostgreSQL、Oracle 預設 NULL 排在最後）；第二個表示式為值本身
     *
     * 1. valueType 為 BigDecimal：按 {@link #jsonNumber(String, String)} 分組與排序；非法值（JSON null、布林、非數字字串）為 NULL，
     *    不被轉為 0，與空值組一致
     * 2. valueType 為 LocalDateTime：按 {@link #jsonDateTime(String, String)}
     * 3. valueType 為 String：按 {@link #jsonText(String, String)}，排序規則見該方法；
     *    Oracle 的 CLOB 不能排序，分組與值均為 JSON_VALUE ... RETURNING VARCHAR2(32767)（MAX_STRING_SIZE 為 STANDARD 時也可用），
     *    完整比較 32767 位元組以內的文字；超過 32767 位元組時 JSON_VALUE 為 NULL（預設 NULL ON ERROR），歸入空值組，不按文字排序；
     *    Oracle 的空字串即 NULL，同樣歸入空值組。篩選（LIKE）仍使用完整的 CLOB
     *
     * @param column    JSON 物件列名
     * @param key       鍵
     * @param valueType 值型別：String、BigDecimal、LocalDateTime
     * @return 兩個 ORDER BY 表示式
     */
    public static List<String> jsonOrderBy(String column, String key, Class<?> valueType) {
        return jsonOrderBy(getJsonValueDialect(), column, key, valueType);
    }

    /**
     * 按指定方言生成 JSON 值排序表示式。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @param valueType 值型別
     * @return 空值分組與值兩個 ORDER BY 表示式
     */
    static List<String> jsonOrderBy(Dialect dialect, String column, String key, Class<?> valueType) {
        String value;
        if (valueType == BigDecimal.class) {
            value = jsonNumber(dialect, column, key);
        } else if (valueType == LocalDateTime.class) {
            value = jsonDateTime(dialect, column, key);
        } else if (valueType == String.class && dialect == Dialect.ORACLE) {
            // CLOB 不能排序：改為 VARCHAR2(32767)，空值分組使用同一表示式，空字串、超長文字與 NULL 一致
            checkColumn(column);
            checkJsonKey(key);
            value = "JSON_VALUE(" + column + ", " + jsonPathLiteral(key, "") + " RETURNING VARCHAR2(32767))";
        } else if (valueType == String.class) {
            value = jsonText(dialect, column, key);
        } else {
            throw new IllegalArgumentException("Invalid json value type: " + valueType);
        }
        return Arrays.asList(orderByExpression("CASE WHEN " + value + " IS NULL THEN 0 ELSE 1 END"),
                orderByExpression(value));
    }

    /**
     * ORDER BY 表示式中正則的 ? 量詞改為等價的 {0,1}
     *
     * MyBatis Plus 分頁的 count 最佳化（PaginationInnerInterceptor#autoCountSql）把 toString() 含 ? 的排序表示式當作帶繫結引數，
     * 保留 ORDER BY 後將查詢列替換為 COUNT(*)，PostgreSQL 因此報 GROUP BY 錯誤。排序表示式不含編號引數（{0} 等），
     * 其中的 ? 只能是數字、日期正則的量詞；Wrapper 的 orderBy 不解析編號引數，{0,1} 原樣輸出。
     * 只用於排序表示式，篩選條件經 Wrapper.apply 解析編號引數，仍使用原正則
     *
     * @param expression 排序表示式
     * @return 不含 ? 的排序表示式
     */
    private static String orderByExpression(String expression) {
        return expression.replace("?", "{0,1}");
    }

    /**
     * JSON 物件列中鍵對應的值是否為 {0} 繫結的布林值，引數為 "true" 或 "false"；按 JSON 布林型別比較，字串 "true" 不匹配
     *
     * 1. 原有片段：JSON_EXTRACT(...) = CAST({0} AS JSON)；PostgreSQL：jsonb_extract_path(...) = CAST({0} AS jsonb)
     * 2. Oracle：路徑方法 type() 為 boolean，且 JSON_VALUE 等於引數
     * 3. SQL Server：OPENJSON 的 type 為 3（true、false），需要相容層級 130+
     *
     * @param column JSON 物件列名
     * @param key    鍵
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    public static String jsonBooleanEquals(String column, String key) {
        return jsonBooleanEquals(getJsonValueDialect(), column, key);
    }

    /**
     * 按指定方言生成 JSON 布林值相等條件。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    static String jsonBooleanEquals(Dialect dialect, String column, String key) {
        checkColumn(column);
        checkJsonKey(key);
        switch (dialect) {
            case POSTGRESQL:
                return postgreSQLJsonNode(column, key) + " = CAST({0} AS jsonb)";
            case ORACLE:
                return "(" + oracleJsonValue(column, key, ".type()") + " = 'boolean' AND "
                        + oracleJsonValue(column, key, "") + " = {0})";
            case SQLSERVER:
                return "EXISTS (SELECT 1" + sqlServerJsonMember(column, key) + " AND yd_jo.\"type\" = 3 AND yd_jo.\"value\" = {0})";
            default:
                return mysqlJsonExtract(column, key) + " = CAST({0} AS JSON)";
        }
    }

    /**
     * JSON 物件列中鍵對應的標量值是否等於 {0} 繫結的 JSON 陣列中的任一元素，按 JSON 型別比較；
     * 引數為 {@link #toJsonArrayParam(Class, Collection)} 的結果，空陣列不匹配。儲存值為陣列、物件時不匹配
     *
     * 1. 原有片段與達夢：JSON_CONTAINS({0}, JSON_EXTRACT(...))，JSON 陣列引數直接作為 JSON 文字消費，不 CAST
     *    （MariaDB 的 CAST 不支援 JSON 型別；MariaDB 待實庫驗證）
     * 2. PostgreSQL：jsonb_array_elements 展開引數後按 jsonb 相等比較
     * 3. Oracle：JSON_TABLE 展開引數（CLOB 繫結，見 {@link OracleClobTypeHandler}），按 type() 比較；字串、布林比較文字，
     *    數字比較 JSON_QUERY ... WITH WRAPPER 原文的規範鍵（見 {@link #oracleJsonNumberKey(String)}），不經過 NUMBER
     * 4. SQL Server：OPENJSON 展開引數，按 type 與值比較，見 {@link #sqlServerJsonParamMatch(String, Class)}；需要相容層級 130+
     *
     * @param column    JSON 物件列名
     * @param key       鍵
     * @param valueType 值型別：String、BigDecimal、Boolean
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    public static String jsonIn(String column, String key, Class<?> valueType) {
        return jsonIn(getJsonValueDialect(), column, key, valueType);
    }

    /**
     * 按指定方言生成 JSON 標量值 IN 條件，{0} 為 JSON 陣列引數。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @param valueType 值型別
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    static String jsonIn(Dialect dialect, String column, String key, Class<?> valueType) {
        checkColumn(column);
        checkJsonKey(key);
        checkJsonValueType(valueType);
        switch (dialect) {
            case POSTGRESQL:
                return "EXISTS (SELECT 1 FROM " + postgreSQLJsonArrayParam() + " WHERE yd_jc.\"value\" = "
                        + postgreSQLJsonNode(column, key) + ")";
            case ORACLE: {
                // 數字按原文的規範鍵比較，不經過 NUMBER（42 位的相鄰整數會舍入相等）；字串、布林按文字比較
                String type = oracleJsonType(valueType);
                String match = valueType == BigDecimal.class
                        ? oracleJsonNumberKey("yd_jc.r") + " = " + oracleJsonNumberKey("JSON_QUERY(" + column + ", "
                                + jsonPathLiteral(key, "") + " RETURNING VARCHAR2(4000) WITH WRAPPER)")
                        : "yd_jc.v = " + oracleJsonValue(column, key, "");
                return "(" + oracleJsonValue(column, key, ".type()") + " = '" + type + "' AND EXISTS (SELECT 1 FROM "
                        + oracleJsonArrayParam() + " WHERE yd_jc.t = '" + type + "' AND " + match + "))";
            }
            case SQLSERVER:
                // 引數只展開一次；儲存值只匹配標量（type 1 ~ 3），陣列、物件、null 不匹配
                return "EXISTS (SELECT 1" + sqlServerJsonMember(column, key) + " AND EXISTS (SELECT 1 FROM "
                        + sqlServerJsonArrayParam() + " WHERE " + sqlServerJsonParamMatch("yd_jo", valueType) + "))";
            default: {
                // 原有片段與達夢相同：JSON_CONTAINS 直接消費繫結的 JSON 文字，不 CAST（MariaDB 的 CAST 不支援 JSON 型別，待實庫驗證）
                String extract = mysqlJsonExtract(column, key);
                return "(JSON_TYPE(" + extract + ") <> 'ARRAY' AND JSON_CONTAINS({0}, " + extract + "))";
            }
        }
    }

    /**
     * JSON 物件列中鍵對應的陣列是否包含 {0} 繫結的 JSON 陣列中的任一元素；儲存值為標量時按單元素陣列處理，
     * 只比較直接元素（巢狀陣列不展開），按 JSON 型別比較；引數為 {@link #toJsonArrayParam(Class, Collection)} 的結果，空陣列不匹配
     *
     * 1. 原有片段與達夢：JSON_OVERLAPS(JSON_EXTRACT(...), {0})，需要 MySQL 8.0.17+；JSON 陣列引數直接作為 JSON 文字消費，不 CAST
     *    （MariaDB 的 CAST 不支援 JSON 型別；MariaDB 待實庫驗證）
     * 2. PostgreSQL：儲存值為陣列時展開一層，否則包裝為單元素陣列，與 jsonb_array_elements 展開的引數按 jsonb 相等比較
     * 3. Oracle：JSON_TABLE 分別展開儲存值與引數（CLOB 繫結），按 type() 比較；字串、布林比較文字，數字比較原文 r 的規範鍵，
     *    不經過 NUMBER；字串元素超過 4000 位元組時不匹配
     * 4. SQL Server：OPENJSON 展開引數一次，儲存值的標量與陣列直接元素分別比較；只有陣列才再次 OPENJSON，
     *    見 {@link #sqlServerJsonArrayElements()}；需要相容層級 130+
     *
     * @param column    JSON 物件列名
     * @param key       鍵
     * @param valueType 值型別：String、BigDecimal、Boolean
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    public static String jsonArrayOverlaps(String column, String key, Class<?> valueType) {
        return jsonArrayOverlaps(getJsonValueDialect(), column, key, valueType);
    }

    /**
     * 按指定方言生成 JSON 陣列任一匹配條件，{0} 為 JSON 陣列引數。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @param valueType 值型別
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    static String jsonArrayOverlaps(Dialect dialect, String column, String key, Class<?> valueType) {
        checkColumn(column);
        checkJsonKey(key);
        checkJsonValueType(valueType);
        switch (dialect) {
            case POSTGRESQL: {
                // 儲存值為 SQL NULL、物件等時包裝為 [null]、[{...}]，與標量引數均不相等
                String node = postgreSQLJsonNode(column, key);
                return "EXISTS (SELECT 1 FROM jsonb_array_elements(CASE WHEN jsonb_typeof(" + node + ") = 'array' THEN " + node
                        + " ELSE jsonb_build_array(" + node + ") END) yd_je, " + postgreSQLJsonArrayParam()
                        + " WHERE yd_je.\"value\" = yd_jc.\"value\")";
            }
            case ORACLE: {
                // 數字按原文的規範鍵比較，不經過 NUMBER；字串、布林按文字比較
                String type = oracleJsonType(valueType);
                String match = valueType == BigDecimal.class
                        ? oracleJsonNumberKey("yd_jt.r") + " = " + oracleJsonNumberKey("yd_jc.r") : "yd_jt.v = yd_jc.v";
                return "EXISTS (SELECT 1" + oracleJsonElements(column, key) + ", " + oracleJsonArrayParam()
                        + " WHERE yd_jt.t = '" + type + "' AND yd_jc.t = '" + type + "' AND " + match + ")";
            }
            case SQLSERVER:
                // 引數只展開一次，標量與陣列兩個分支共用；陣列只展開一層，巢狀陣列、物件元素的 type 不匹配
                return "EXISTS (SELECT 1" + sqlServerJsonMember(column, key) + " AND EXISTS (SELECT 1 FROM "
                        + sqlServerJsonArrayParam() + " WHERE " + sqlServerJsonParamMatch("yd_jo", valueType)
                        + " OR (yd_jo.\"type\" = 4 AND EXISTS (SELECT 1 FROM " + sqlServerJsonArrayElements() + " WHERE "
                        + sqlServerJsonParamMatch("yd_je", valueType) + "))))";
            default:
                // 原有片段與達夢相同：JSON_OVERLAPS 直接消費繫結的 JSON 文字，不 CAST（MariaDB 的 CAST 不支援 JSON 型別）
                return "JSON_OVERLAPS(" + mysqlJsonExtract(column, key) + ", {0})";
        }
    }

    /**
     * PostgreSQL：展開 {0} 繫結的 JSON 陣列引數，每個元素為一行，列為 value。
     *
     * @return FROM 之後的表片段，表別名為 yd_jc
     */
    private static String postgreSQLJsonArrayParam() {
        return "jsonb_array_elements(CAST({0} AS jsonb)) yd_jc";
    }

    /**
     * Oracle：JSON_TABLE 展開 {0} 繫結的 JSON 陣列引數，列同 {@link #oracleJsonElements(String, String)}；
     * 引數按 CLOB 繫結（{@link OracleClobTypeHandler}），超過 32767 字元的陣列也不報 ORA-01460
     *
     * @return FROM 之後的表片段，表別名為 yd_jc
     */
    private static String oracleJsonArrayParam() {
        return "JSON_TABLE({0,jdbcType=CLOB,typeHandler=" + OracleClobTypeHandler.class.getName() + "}, '$[*]'"
                + " COLUMNS (" + ORACLE_JSON_TABLE_COLUMNS + ")) yd_jc";
    }

    /**
     * Oracle：JSON 數字原文的規範鍵，數值相等時鍵相同，不限精度與小數位數，不經過 NUMBER（NUMBER 最多約 40 位有效數字，
     * 42 位的相鄰整數會舍入相等）：符號、去掉前導與末尾 0 的有效數字、十進位制指數（原指數 + 整數位數 - 去掉末尾 0 後的數字位數），
     * 例如 1、1.0、10e-1、1e0 均為 1e0，-0、0、0.0 均為 0；1e-11 與 2e-11、相鄰的大整數不會相同
     *
     * 1. 輸入為 FORMAT JSON WITH WRAPPER 的原文，例如 [1.00E0]，按 {@link #ORACLE_JSON_NUMBER_RAW_PATTERN} 驗證；
     *    字串、物件、陣列、NULL 等不符合時為 NULL，不匹配
     * 2. 格式驗證透過後才按分組 REGEXP_REPLACE 取符號、數字與指數；指數不超過 20 個字元時才 TO_NUMBER
     *    （整數文字不含小數點，不受 NLS_NUMERIC_CHARACTERS 影響），否則為 NULL；不按指數補零，不生成超長文字
     * 3. Oracle 的空字串即 NULL：數字全為 0 時去掉末尾 0 後為 NULL，統一為 '0'
     *
     * @param raw 數字原文的表示式，只能為內部固定的列或表示式
     * @return SQL 表示式
     */
    private static String oracleJsonNumberKey(String raw) {
        String pattern = "'" + ORACLE_JSON_NUMBER_RAW_PATTERN + "'";
        // digits 為去掉小數點與末尾 0 的數字（可含前導 0），exponent 為指數文字（沒有時為 NULL）
        String digits = "RTRIM(REGEXP_REPLACE(" + raw + ", " + pattern + ", '\\2\\4'), '0')";
        String exponent = "REGEXP_REPLACE(" + raw + ", " + pattern + ", '\\6')";
        // 尾數至少有一位數字（[]、[-]、[e5] 不是數字）：Oracle 的空字串即 NULL
        return "CASE WHEN REGEXP_LIKE(" + raw + ", " + pattern + ") AND REGEXP_REPLACE(" + raw + ", " + pattern + ", '\\2\\4') IS NOT NULL"
                + " AND NVL(LENGTH(" + exponent + "), 0) <= 20"
                + " THEN CASE WHEN " + digits + " IS NULL THEN '0'"
                + " ELSE REGEXP_REPLACE(" + raw + ", " + pattern + ", '\\1') || LTRIM(" + digits + ", '0') || 'e'"
                + " || TO_CHAR(NVL(TO_NUMBER(" + exponent + "), 0) + NVL(LENGTH(REGEXP_REPLACE(" + raw + ", " + pattern + ", '\\2')), 0)"
                + " - LENGTH(" + digits + "), 'TM9') END END";
    }

    /**
     * SQL Server：OPENJSON 展開 {0} 繫結的 JSON 陣列引數，每個元素為一行。
     *
     * @return FROM 之後的表片段，表別名為 yd_jc
     */
    private static String sqlServerJsonArrayParam() {
        return "OPENJSON(CAST({0} AS nvarchar(max))) yd_jc";
    }

    /**
     * SQL Server：OPENJSON 的一行與引數元素 yd_jc 按型別與值匹配；type 為 1 字串、2 數字、3 布林，兩側型別相同才比較。
     *
     * 1. 字串：BIN2 排序規則，兩側追加同一個字元 N'.'，大小寫與尾部空格均參與比較
     * 2. 數字：按 {@link #sqlServerJsonNumberKey(String)} 的規範鍵比較，不經過固定精度的 DECIMAL 與 FLOAT
     *
     * @param alias OPENJSON 的表別名，只能為內部固定的別名
     * @param valueType 值型別
     * @return SQL 條件片段，帶括號
     */
    private static String sqlServerJsonParamMatch(String alias, Class<?> valueType) {
        String value = alias + ".\"value\"";
        if (valueType == BigDecimal.class) {
            return "(" + alias + ".\"type\" = 2 AND yd_jc.\"type\" = 2 AND " + sqlServerJsonNumberKey(alias)
                    + " = " + sqlServerJsonNumberKey("yd_jc") + ")";
        }
        if (valueType == Boolean.class) {
            return "(" + alias + ".\"type\" = 3 AND yd_jc.\"type\" = 3 AND " + value + " = yd_jc.\"value\")";
        }
        return "(" + alias + ".\"type\" = 1 AND yd_jc.\"type\" = 1 AND (" + value + " + N'.') COLLATE Latin1_General_100_BIN2"
                + " = (yd_jc.\"value\" + N'.') COLLATE Latin1_General_100_BIN2)";
    }

    /**
     * SQL Server：OPENJSON 的一行與 Long 編號 yd_ji 匹配，用於 {@link #jsonLongContains(String, String)}。
     *
     * 1. 字串（type 1）：與編號的十進位制文字按原文精確相等；BIN2 排序規則（全形數字不當作編號），兩側追加 N'.'
     *    （尾部空格參與比較，"123 " 不當作編號 123）；"11.0"、"1.1e1" 不匹配
     * 2. 數字（type 2）：按 {@link #sqlServerJsonNumberKey(String)} 的規範鍵與 yd_jk.k 比較，11.0、1.1e1 匹配編號 11，
     *    11.00000000001 不匹配；不經過固定精度的 DECIMAL、FLOAT 與 BIGINT 轉換
     *
     * @param alias OPENJSON 的表別名，只能為內部固定的別名
     * @return SQL 條件片段，帶括號
     */
    private static String sqlServerJsonLongMatch(String alias) {
        String value = alias + ".\"value\"";
        return "((" + alias + ".\"type\" = 1 AND (" + value + " + N'.') COLLATE Latin1_General_100_BIN2"
                + " = (yd_ji.\"value\" + N'.') COLLATE Latin1_General_100_BIN2)"
                + " OR (" + alias + ".\"type\" = 2 AND " + sqlServerJsonNumberKey(alias) + " = yd_jk.k))";
    }

    /**
     * SQL Server：JSON 數字原文的規範鍵，數值相等時鍵相同，不限精度與小數位數：
     * 符號、去掉前導與末尾 0 的有效數字、十進位制指數（原指數 - 小數位數 + 去掉的末尾 0 個數），例如 1、1.0、10e-1、1e0 均為 1e0，
     * -0、0、0.0 均為 0；1e-11 與 2e-11、相鄰的大 Long 不會相同
     *
     * 1. 文字先 COALESCE 為空串並轉小寫，BIN2 排序規則，鍵按二進位制精確比較
     * 2. 各級 CROSS APPLY 只做取子串等不會報錯的計算：SUBSTRING、LEFT 的長度均不為負數，PATINDEX 追加非 0 字元，
     *    即使最佳化器對其它型別的值提前計算也不會報錯；不按指數補零，不生成超長文字
     * 3. 指數按 TRY_CAST(... AS INT) 轉換後再轉為 BIGINT 計算位移，超出 INT 時為 NULL，不匹配；
     *    使用 TRY_CAST 而不是 TRY_CONVERT，與 {@link #sqlServerDecimal(String)} 一致，便於 JSqlParser 解析
     *
     * @param alias OPENJSON 的表別名，只能為內部固定的別名
     * @return 標量子查詢，表別名使用 yd_nk 字首
     */
    private static String sqlServerJsonNumberKey(String alias) {
        // t 為小寫文字，e 為指數符號的位置，n 為是否負數；m 為不含符號的尾數，x 為指數；
        // d 為去掉小數點的數字，f 為小數位數；r 為去掉前導 0 的數字，z 為 r 末尾 0 的個數
        String r = "yd_nk5.r";
        return "(SELECT CASE WHEN LEN(" + r + ") = 0 THEN N'0' WHEN yd_nk3.x IS NOT NULL"
                + " THEN CASE WHEN yd_nk2.n = 1 THEN N'-' ELSE N'' END"
                + " + LEFT(" + r + ", CASE WHEN LEN(" + r + ") > yd_nk6.z THEN LEN(" + r + ") - yd_nk6.z ELSE 0 END)"
                + " + N'e' + CONVERT(nvarchar(20), yd_nk3.x - yd_nk4.f + yd_nk6.z) END"
                + " FROM (SELECT LOWER(COALESCE(" + alias + ".\"value\", N'') COLLATE Latin1_General_100_BIN2) AS t) yd_nk1"
                + " CROSS APPLY (SELECT CHARINDEX(N'e', yd_nk1.t) AS e,"
                + " CASE WHEN LEFT(yd_nk1.t, 1) = N'-' THEN 1 ELSE 0 END AS n) yd_nk2"
                + " CROSS APPLY (SELECT SUBSTRING(yd_nk1.t, yd_nk2.n + 1, CASE WHEN yd_nk2.e > yd_nk2.n THEN yd_nk2.e - yd_nk2.n - 1"
                + " WHEN yd_nk2.e = 0 THEN LEN(yd_nk1.t) ELSE 0 END) AS m,"
                + " CASE WHEN yd_nk2.e > 0 THEN CAST(TRY_CAST(SUBSTRING(yd_nk1.t, yd_nk2.e + 1, LEN(yd_nk1.t)) AS INT) AS BIGINT)"
                + " ELSE CAST(0 AS bigint) END AS x) yd_nk3"
                + " CROSS APPLY (SELECT REPLACE(yd_nk3.m, N'.', N'') AS d, CASE WHEN CHARINDEX(N'.', yd_nk3.m) > 0"
                + " THEN LEN(yd_nk3.m) - CHARINDEX(N'.', yd_nk3.m) ELSE 0 END AS f) yd_nk4"
                + " CROSS APPLY (SELECT SUBSTRING(yd_nk4.d, PATINDEX(N'%[^0]%', yd_nk4.d + N'1'), LEN(yd_nk4.d)) AS r) yd_nk5"
                + " CROSS APPLY (SELECT PATINDEX(N'%[^0]%', REVERSE(" + r + ") + N'1') - 1 AS z) yd_nk6)";
    }

    /**
     * 將選項值集合轉為一個 JSON 陣列字串，作為 JSON 選項條件的單個繫結引數
     *
     * 1. BigDecimal：接受數值或合法的數字文字，去掉末尾的 0 後按十進位制文字寫為 JSON 數字（不經過全域性 ObjectMapper，
     *    避免大 Long 等被序列化為字串），例如 2.50 為 2.5、1E+3 為 1000；十進位制文字超過
     *    {@link #JSON_NUMBER_PLAIN_MAX_LENGTH} 個字元時（例如 1e999999999）寫為科學計數法，不展開為超長文字
     * 2. Boolean：接受 Boolean 或嚴格的 true、false 文字，寫為 JSON 布林
     * 3. String：接受字串、數值、布林，按 JSON 字串轉義；物件、陣列、集合等非標量拒絕
     *
     * 空集合為 []，不匹配任何值；不限制數量，也不截斷
     *
     * @param valueType 值型別：String、BigDecimal、Boolean
     * @param values    選項值，集合與元素均不能為 null
     * @return JSON 陣列字串
     */
    public static String toJsonArrayParam(Class<?> valueType, Collection<?> values) {
        checkJsonValueType(valueType);
        if (values == null) {
            throw new IllegalArgumentException("Json values must not be null");
        }
        return values.stream().map(value -> toJsonArrayElement(valueType, value))
                .collect(Collectors.joining(",", "[", "]"));
    }

    /**
     * 將單個選項值轉為 JSON 陣列的元素文字，規則見 {@link #toJsonArrayParam(Class, Collection)}
     *
     * @param valueType 值型別：String、BigDecimal、Boolean
     * @param value     選項值
     * @return JSON 元素文字
     */
    private static String toJsonArrayElement(Class<?> valueType, Object value) {
        if (value == null) {
            throw new IllegalArgumentException("Json value must not be null");
        }
        if (valueType == BigDecimal.class) {
            if (!(value instanceof Number) && !(value instanceof String)) {
                throw new IllegalArgumentException("Invalid json number: " + value.getClass());
            }
            try {
                BigDecimal number = (value instanceof BigDecimal ? (BigDecimal) value : new BigDecimal(value.toString()))
                        .stripTrailingZeros();
                // 先計算十進位制文字的長度，不實際展開：例如 1e999999999 展開後約 1GB，超長時改用科學計數法
                return NumberUtils.getPlainStringLength(number) <= JSON_NUMBER_PLAIN_MAX_LENGTH
                        ? number.toPlainString() : number.toString();
            } catch (NumberFormatException | ArithmeticException ex) {
                throw new IllegalArgumentException("Invalid json number: " + value);
            }
        }
        if (valueType == Boolean.class) {
            if (value instanceof Boolean || "true".equals(value) || "false".equals(value)) {
                return value.toString();
            }
            throw new IllegalArgumentException("Invalid json boolean: " + value);
        }
        if (!(value instanceof String) && !(value instanceof Number) && !(value instanceof Boolean)) {
            throw new IllegalArgumentException("Invalid json string: " + value.getClass());
        }
        return JsonUtils.toJsonString(value.toString());
    }

    /**
     * JSON 物件列中鍵對應的值是否為 {0} 繫結的 Long 編號，或包含該編號的陣列；編號可以是 JSON 數字，也可以是十進位制文字的字串
     * （主 ObjectMapper 將絕對值不小於 2^53 - 1 的 Long 序列化為字串），用於問卷選項等編號答案
     *
     * 1. 原有片段：JSON_OVERLAPS 與數字、字串兩種形式的編號比較，只比較直接元素，需要 MySQL 8.0.17+；
     *    原 JSON_CONTAINS(..., CAST({0} AS JSON)) 會遞迴匹配巢狀陣列，[[11]] 也會命中
     * 2. PostgreSQL：jsonb 的 @&gt;，分別按數字、字串匹配
     * 3. Oracle：JSON_TABLE 逐個元素（標量作為單個元素）按 type() 比較，編號只繫結一次，數字按原文的規範鍵比較（不經過 NUMBER），
     *    字串與編號的十進位制文字精確比較；
     *    不依賴 JSON 的序列化格式與陣列長度，需要 JSqlParser 5.4+
     * 4. SQL Server：OPENJSON 逐個元素比較，需要相容層級 130+；只有陣列才再次 OPENJSON，見 {@link #sqlServerJsonArrayElements()}；
     *    編號只繫結一次，數字按規範鍵比較，字串按十進位制文字精確比較，見 {@link #sqlServerJsonLongMatch(String)}
     * 5. 達夢：JSON_OVERLAPS 與數字、字串兩種形式的編號比較；達夢的 CAST(? AS JSON) 不接受 Long 引數，因此不復用原有片段
     *
     * @param column JSON 物件列名
     * @param key    鍵
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    public static String jsonLongContains(String column, String key) {
        return jsonLongContains(getJsonValueDialect(), column, key);
    }

    /**
     * 按指定方言生成 JSON Long 編號包含條件。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @return 包含 {0} 佔位符的 SQL 條件片段
     */
    static String jsonLongContains(Dialect dialect, String column, String key) {
        checkColumn(column);
        checkJsonKey(key);
        switch (dialect) {
            case POSTGRESQL: {
                String node = postgreSQLJsonNode(column, key);
                return "(" + node + " @> to_jsonb(CAST({0} AS BIGINT)) OR " + node
                        + " @> to_jsonb(CAST(CAST({0} AS BIGINT) AS VARCHAR)))";
            }
            case ORACLE:
                // 編號只繫結一次：yd_ji.v 為編號的十進位制文字，引數為 NULL 時不匹配；
                // 數字按原文的規範鍵比較（不經過 NUMBER），字串與十進位制文字精確比較
                return "EXISTS (SELECT 1" + oracleJsonElements(column, key) + ", (SELECT TO_CHAR(CAST({0} AS NUMBER(19, 0)), 'TM9',"
                        + " 'NLS_NUMERIC_CHARACTERS = ''.,''') AS v FROM DUAL) yd_ji"
                        + " WHERE yd_ji.v IS NOT NULL AND ((yd_jt.t = 'number' AND " + oracleJsonNumberKey("yd_jt.r") + " = "
                        + oracleJsonNumberKey("'[' || yd_ji.v || ']'") + ") OR (yd_jt.t = 'string' AND yd_jt.v = yd_ji.v)))";
            case SQLSERVER:
                // 編號只繫結一次：yd_ji 為編號的十進位制文字，yd_jk 為其數字規範鍵，標量與陣列兩個分支共用；
                // 引數為 NULL 時不匹配（規範鍵會把 NULL 當作 0）
                return "EXISTS (SELECT 1 FROM (SELECT CONVERT(nvarchar(20), CAST({0} AS BIGINT)) AS \"value\") yd_ji"
                        + " CROSS APPLY (SELECT " + sqlServerJsonNumberKey("yd_ji") + " AS k) yd_jk"
                        + " WHERE yd_ji.\"value\" IS NOT NULL AND EXISTS (SELECT 1" + sqlServerJsonMember(column, key)
                        + " AND (" + sqlServerJsonLongMatch("yd_jo") + " OR (yd_jo.\"type\" = 4 AND EXISTS (SELECT 1 FROM "
                        + sqlServerJsonArrayElements() + " WHERE " + sqlServerJsonLongMatch("yd_je") + ")))))";
            case DM:
                return "JSON_OVERLAPS(" + mysqlJsonExtract(column, key) + ", JSON_ARRAY(CAST({0} AS BIGINT),"
                        + " CAST(CAST({0} AS BIGINT) AS VARCHAR(20))))";
            default:
                // JSON_OVERLAPS 只比較直接元素（JSON_CONTAINS 會遞迴匹配巢狀陣列 [[11]]），數字與字串兩種形式的編號
                return "JSON_OVERLAPS(" + mysqlJsonExtract(column, key) + ", JSON_ARRAY(CAST({0} AS SIGNED),"
                        + " CAST(CAST({0} AS SIGNED) AS CHAR)))";
        }
    }

    /**
     * JSON 物件列中鍵對應的值是否為含非空白字元的字串，用於問答題的回答篩選
     *
     * 1. 原有片段：JSON_TYPE(...) = 'STRING' AND JSON_UNQUOTE(...) REGEXP '[^[:space:]]'
     * 2. PostgreSQL：jsonb_typeof 為 string，且 ~ 列舉 {@link #JSON_WHITE_SPACES} 的字元類（[:space:] 取決於 locale，
     *    實庫漏 U+0085、U+00A0、U+2007、U+202F）
     * 3. Oracle：路徑方法 type() 為 string，且 JSON_EXISTS 的過濾條件 like_regex 命中，不受 4000 位元組限制；
     *    只用 like_regex 時，寬鬆模式會把數字轉為文字、把陣列展開為元素，數字 123、陣列 ["回答"] 也會命中，因此需要 type() 限定；
     *    空白字元見 {@link #ORACLE_JSON_WHITE_SPACES}
     * 4. SQL Server：OPENJSON 的 type 為 1（字串），按 {@link #JSON_WHITE_SPACES} 列舉空白字元，需要相容層級 130+
     * 5. 達夢：不支援中綴 REGEXP，改為 REGEXP_LIKE，同樣列舉 {@link #JSON_WHITE_SPACES}（[:space:] 實庫漏 19 個字元）；
     *    文字使用 JSON_UNQUOTE（CLOB，長文字不截斷），JSON_VALUE 會截斷長文字
     *
     * @param column JSON 物件列名
     * @param key    鍵
     * @return SQL 條件片段，不含編號引數
     */
    public static String jsonTextNotBlank(String column, String key) {
        return jsonTextNotBlank(getJsonValueDialect(), column, key);
    }

    /**
     * 按指定方言生成 JSON 字串非空白條件。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @return SQL 條件片段
     */
    static String jsonTextNotBlank(Dialect dialect, String column, String key) {
        checkColumn(column);
        checkJsonKey(key);
        switch (dialect) {
            case POSTGRESQL:
                return "(jsonb_typeof(" + postgreSQLJsonNode(column, key) + ") = 'string' AND "
                        + postgreSQLJsonText(column, key) + " ~ '[^" + JSON_WHITE_SPACES + "]')";
            case ORACLE:
                return "(" + oracleJsonValue(column, key, ".type()") + " = 'string' AND JSON_EXISTS(" + column + ", "
                        + jsonPathLiteral(key, "?(@ like_regex \"[^" + ORACLE_JSON_WHITE_SPACES + "]\")") + "))";
            case SQLSERVER:
                return "EXISTS (SELECT 1" + sqlServerJsonMember(column, key) + " AND yd_jo.\"type\" = 1"
                        + " AND yd_jo.\"value\" COLLATE Latin1_General_100_BIN2 LIKE N'%[^" + JSON_WHITE_SPACES + "]%')";
            case DM:
                return "(JSON_TYPE(" + mysqlJsonExtract(column, key) + ") = 'STRING' AND REGEXP_LIKE("
                        + mysqlJsonUnquote(column, key) + ", '[^" + JSON_WHITE_SPACES + "]'))";
            default:
                return "(JSON_TYPE(" + mysqlJsonExtract(column, key) + ") = 'STRING' AND "
                        + mysqlJsonUnquote(column, key) + " REGEXP '[^[:space:]]')";
        }
    }

    /**
     * 達夢：JSON_VALUE 取標量的文字，物件、陣列返回 NULL。
     *
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @return SQL 表示式
     */
    private static String dmJsonValue(String column, String key) {
        return "JSON_VALUE(" + column + ", " + mysqlJsonPath(key) + ")";
    }

    /**
     * 原有片段的 JSON 路徑：欄位編碼不加引號，與原有片段一致；編號需加引號。
     *
     * @param key 已驗證格式的鍵
     * @return SQL 字串字面量
     */
    private static String mysqlJsonPath(String key) {
        char first = key.charAt(0);
        return first == '-' || Character.isDigit(first) ? jsonPathLiteral(key, "") : "'$." + key + "'";
    }

    private static String mysqlJsonExtract(String column, String key) {
        return "JSON_EXTRACT(" + column + ", " + mysqlJsonPath(key) + ")";
    }

    private static String mysqlJsonUnquote(String column, String key) {
        return "JSON_UNQUOTE(" + mysqlJsonExtract(column, key) + ")";
    }

    private static String postgreSQLJsonNode(String column, String key) {
        return "jsonb_extract_path(CAST(" + column + " AS jsonb), '" + key + "')";
    }

    private static String postgreSQLJsonText(String column, String key) {
        return "jsonb_extract_path_text(CAST(" + column + " AS jsonb), '" + key + "')";
    }

    /**
     * Oracle、SQL Server 的 JSON 路徑字面量：鍵加雙引號，可選追加路徑方法或過濾條件。
     *
     * @param key 已驗證格式的鍵
     * @param suffix 追加在鍵後的路徑片段
     * @return SQL 字串字面量
     */
    private static String jsonPathLiteral(String key, String suffix) {
        return "'$.\"" + key + "\"" + suffix + "'";
    }

    private static String oracleJsonValue(String column, String key, String suffix) {
        return "JSON_VALUE(" + column + ", " + jsonPathLiteral(key, suffix) + ")";
    }

    /**
     * Oracle：JSON_TABLE 展開鍵對應的值，每個陣列元素為一行；路徑為寬鬆模式，標量（含物件）作為單個元素，鍵缺失時沒有行。
     * 列見 {@link #ORACLE_JSON_TABLE_COLUMNS}；只按 t 驗證型別後比較 v，或按 r 的規範鍵比較數字
     *
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @return FROM 片段，以空格開頭，表別名為 yd_jt
     */
    private static String oracleJsonElements(String column, String key) {
        return " FROM JSON_TABLE(" + column + ", " + jsonPathLiteral(key, "[*]") + " COLUMNS (" + ORACLE_JSON_TABLE_COLUMNS + ")) yd_jt";
    }

    private static String oracleJsonType(Class<?> valueType) {
        return valueType == BigDecimal.class ? "number" : valueType == Boolean.class ? "boolean" : "string";
    }

    private static String sqlServerJsonValue(String column, String key) {
        return "JSON_VALUE(CAST(" + column + " AS nvarchar(max)), " + jsonPathLiteral(key, "") + ")";
    }

    /**
     * SQL Server：OPENJSON 展開 JSON 物件的直接成員並按鍵過濾；鍵列為 BIN2 排序規則，區分大小寫。
     * 表別名使用 yd_j 字首，避免遮蔽外層查詢的別名
     *
     * @param column 程式碼中固定的 JSON 物件列名
     * @param key 已驗證格式的鍵
     * @return FROM ... WHERE 片段，以空格開頭
     */
    private static String sqlServerJsonMember(String column, String key) {
        return " FROM OPENJSON(CAST(" + column + " AS nvarchar(max))) yd_jo WHERE yd_jo.\"key\" = N'" + key + "'";
    }

    /**
     * SQL Server：OPENJSON 展開外層 yd_jo 行的陣列元素，表別名為 yd_je。
     * 只有 yd_jo 的 type 為 4（陣列）時才展開其值，其它輸入替換為空陣列：最佳化器可能先於外層的 type 條件執行 OPENJSON，
     * 標量文字（例如數字 9007199254740992）作為 OPENJSON 的輸入會報 JSON 格式錯誤
     *
     * @return FROM 之後的表片段
     */
    private static String sqlServerJsonArrayElements() {
        return "OPENJSON(CASE WHEN yd_jo.\"type\" = 4 THEN yd_jo.\"value\" ELSE N'[]' END) yd_je";
    }

    /**
     * SQL Server：數字文字轉為 DECIMAL(38, 10)，不經過 FLOAT；精度為 DECIMAL(38, 10)，超過 10 位的小數按其轉換規則舍入，
     * 整數部分超過 28 位時為 NULL。
     *
     * 1. 不含 e、E 的十進位制文字：TRY_CAST
     * 2. 科學計數法：尾數為一位整數（可帶小數）或以小數點開頭、指數最多兩位（與 {@link #JSON_NUMBER_PATTERN} 一致），
     *    去掉尾數的小數點後按指數移動小數點、補零，展開為十進位制文字再 TRY_CAST，例如 9.007199254740993e15 為 9007199254740993，
     *    1e-7 為 0.0000001；格式不符時為 NULL
     * 3. 各級 CROSS APPLY 只做取子串等不會報錯的計算；LEFT、SUBSTRING 的長度引數均不為負數（REPLICATE 為負數時返回 NULL），
     *    即使最佳化器提前計算 CASE 的分支也不會報錯
     *
     * 注意：極小的值（例如 1e-99）展開後的小數位多於 10 位，按 DECIMAL(38, 10) 的轉換規則舍入，待實庫驗證
     *
     * @param text 數字文字表示式
     * @return 標量子查詢，表別名使用 yd_jn 字首
     */
    private static String sqlServerDecimal(String text) {
        // 尾數 m（不含符號）、指數 xt；d 為去掉小數點的數字，i 為小數點前的位數，p 為展開後小數點前的位數
        String m = "yd_jns.m";
        String xt = "yd_jns.xt";
        String d = "yd_jnd.d";
        String p = "(yd_jnd.i + yd_jnd.x)";
        return "(SELECT CASE WHEN yd_jne.e = 0 THEN TRY_CAST(yd_jnt.t AS DECIMAL(38, 10))"
                + " WHEN (" + m + " LIKE N'[0-9]' OR (" + m + " LIKE N'[0-9].[0-9]%' AND SUBSTRING(" + m + ", 3, 64) NOT LIKE N'%[^0-9]%')"
                + " OR (" + m + " LIKE N'.[0-9]%' AND SUBSTRING(" + m + ", 2, 64) NOT LIKE N'%[^0-9]%'))"
                + " AND (" + xt + " LIKE N'[0-9]' OR " + xt + " LIKE N'[0-9][0-9]' OR " + xt + " LIKE N'[+-][0-9]'"
                + " OR " + xt + " LIKE N'[+-][0-9][0-9]')"
                + " THEN TRY_CAST(yd_jns.s + CASE WHEN " + p + " >= LEN(" + d + ") THEN " + d + " + REPLICATE(N'0', " + p + " - LEN(" + d + "))"
                + " WHEN " + p + " <= 0 THEN N'0.' + REPLICATE(N'0', -" + p + ") + " + d
                + " ELSE LEFT(" + d + ", ABS" + p + ") + N'.' + SUBSTRING(" + d + ", " + p + " + 1, 64) END AS DECIMAL(38, 10)) END"
                + " FROM (SELECT " + text + " AS t) yd_jnt"
                + " CROSS APPLY (SELECT PATINDEX(N'%[eE]%', yd_jnt.t) AS e, CASE WHEN LEFT(yd_jnt.t, 1) = N'-' THEN 1 ELSE 0 END AS n) yd_jne"
                + " CROSS APPLY (SELECT CASE WHEN yd_jne.n = 1 THEN N'-' ELSE N'' END AS s,"
                + " SUBSTRING(yd_jnt.t, yd_jne.n + 1, CASE WHEN yd_jne.e > yd_jne.n + 1 THEN yd_jne.e - yd_jne.n - 1 ELSE 0 END) AS m,"
                + " SUBSTRING(yd_jnt.t, yd_jne.e + 1, 64) AS xt) yd_jns"
                + " CROSS APPLY (SELECT REPLACE(yd_jns.m, N'.', N'') AS d, CASE WHEN CHARINDEX(N'.', yd_jns.m) = 0 THEN LEN(yd_jns.m)"
                + " ELSE CHARINDEX(N'.', yd_jns.m) - 1 END AS i, TRY_CAST(yd_jns.xt AS INT) AS x) yd_jnd)";
    }

    // ========== 行數限制 ==========

    /**
     * 只返回前 rows 行，追加在語句末尾（ORDER BY 之後）；原有片段為 LIMIT rows
     *
     * 僅用於 XML 或註解中手寫的 SQL；使用 Wrapper 查詢時，使用 BaseMapperX 的 selectListLimitN(queryWrapper, limit) 分頁查詢
     *
     * 1. Oracle：FETCH FIRST rows ROWS ONLY，要求 Oracle 12c+
     * 2. SQL Server 2012+：OFFSET 0 ROWS FETCH NEXT rows ROWS ONLY；OFFSET 必須跟在 ORDER BY 之後，
     *    語句沒有排序時補充 ORDER BY (SELECT NULL)，即不保證返回哪幾行，與原有 LIMIT 無排序時一致
     *
     * @param rows    行數，不能為負數；SQL Server 的 FETCH 不支援 0 行
     * @param ordered 語句是否已有 ORDER BY
     * @return SQL 片段
     */
    public static String limitRows(int rows, boolean ordered) {
        return limitRows(getDialect(), rows, ordered);
    }

    /**
     * 生成固定行數限制；負數拒絕，SQL Server 的 FETCH 不接受 0 行。
     *
     * @param dialect 已識別的資料庫方言
     * @param rows 固定行數
     * @param ordered 原查詢是否已有排序
     * @return 追加在查詢末尾的 SQL 片段
     */
    static String limitRows(Dialect dialect, int rows, boolean ordered) {
        if (rows < 0) {
            throw new IllegalArgumentException("行數不能為負數：" + rows);
        }
        if (rows == 0 && dialect == Dialect.SQLSERVER) {
            throw new IllegalArgumentException("SQL Server 的 FETCH 行數必須大於 0");
        }
        return limit(dialect, String.valueOf(rows), ordered);
    }

    /**
     * 只返回前 #{param} 行，行數使用 #{} 繫結；規則同 {@link #limitRows(int, boolean)}
     *
     * 在 XML 或註解中使用：${@cn.iocoder.yudao.framework.mybatis.core.util.SqlDialectUtils@limitParam('limit', true)}
     *
     * @param param   行數的引數名，例如 limit
     * @param ordered 語句是否已有 ORDER BY
     * @return SQL 片段
     */
    public static String limitParam(String param, boolean ordered) {
        return limitParam(getDialect(), param, ordered);
    }

    /**
     * 生成繫結引數的行數限制，引數名透過白名單驗證。
     *
     * @param dialect 已識別的資料庫方言
     * @param param 行數引數名或屬性路徑
     * @param ordered 原查詢是否已有排序
     * @return 包含 MyBatis 引數佔位的 SQL 片段
     */
    static String limitParam(Dialect dialect, String param, boolean ordered) {
        checkParam(param);
        return limit(dialect, "#{" + param + "}", ordered);
    }

    /**
     * 拼裝行數限制；rows 僅來自已驗證的整數或 MyBatis 引數佔位。
     *
     * @param dialect 已識別的資料庫方言
     * @param rows 固定整數文字或已驗證的引數佔位
     * @param ordered 原查詢是否已有排序
     * @return 行數限制 SQL 片段
     */
    private static String limit(Dialect dialect, String rows, boolean ordered) {
        switch (dialect) {
            case ORACLE:
                return "FETCH FIRST " + rows + " ROWS ONLY";
            case SQLSERVER:
                return (ordered ? "" : "ORDER BY (SELECT NULL) ") + "OFFSET 0 ROWS FETCH NEXT " + rows + " ROWS ONLY";
            default:
                return "LIMIT " + rows;
        }
    }

    // ========== 分批刪除 ==========

    /**
     * 分批刪除 column &lt; #{valueParam} 的記錄，每次最多刪除 #{limitParam} 行；
     * 原有語句為 DELETE FROM table WHERE column &lt; #{valueParam} LIMIT #{limitParam}
     *
     * 1. PostgreSQL、神通：DELETE 不支援 LIMIT（神通報語法錯誤），按主鍵 id 的子查詢選出一批
     * 2. Oracle：ROWNUM &lt;= #{limitParam}
     * 3. SQL Server 2012+：按主鍵 id 的子查詢 SELECT TOP (#{limitParam})。
     *    不使用 DELETE TOP (n)，因為 JSqlParser 無法解析，租戶、資料許可權外掛解析 DELETE 時會失敗
     *
     * 要求表的主鍵列為 id；表名、列名只能是程式碼中固定的常量，值均使用 #{} 繫結
     *
     * 在註解中使用：${@cn.iocoder.yudao.framework.mybatis.core.util.SqlDialectUtils@deleteBatchByLessThan('infra_job_log', 'create_time', 'createTime', 'limit')}
     *
     * @param table      表名
     * @param column     比較的列名
     * @param valueParam 比較值的引數名
     * @param limitParam 每批行數的引數名
     * @return SQL 語句
     */
    public static String deleteBatchByLessThan(String table, String column, String valueParam, String limitParam) {
        return deleteBatchByLessThan(getDialect(), table, column, valueParam, limitParam);
    }

    /**
     * 按方言生成主鍵為 id 的分批物理刪除；目前用於忽略租戶的全域性清理任務。
     *
     * @param dialect 已識別的資料庫方言
     * @param table 程式碼中固定的表名
     * @param column 程式碼中固定的時間列名
     * @param valueParam 時間閾值引數名
     * @param limitParam 每批行數引數名
     * @return 引數繫結的 DELETE 語句
     */
    static String deleteBatchByLessThan(Dialect dialect, String table, String column,
                                        String valueParam, String limitParam) {
        checkColumn(table);
        checkColumn(column);
        checkParam(valueParam);
        checkParam(limitParam);
        String condition = column + " < #{" + valueParam + "}";
        String limit = "#{" + limitParam + "}";
        switch (dialect) {
            case POSTGRESQL:
            case OSCAR:
                return "DELETE FROM " + table + " WHERE id IN (SELECT id FROM " + table
                        + " WHERE " + condition + " LIMIT " + limit + ")";
            case ORACLE:
                return "DELETE FROM " + table + " WHERE " + condition + " AND ROWNUM <= " + limit;
            case SQLSERVER:
                return "DELETE FROM " + table + " WHERE id IN (SELECT TOP (" + limit + ") id FROM " + table
                        + " WHERE " + condition + ")";
            default:
                return "DELETE FROM " + table + " WHERE " + condition + " LIMIT " + limit;
        }
    }

    // ========== HTML 標籤 ==========

    /**
     * 去除 HTML 標籤：刪除每一處 &lt;[^&gt;]*&gt;（不跨越 &gt;），未閉合的 &lt; 及其後文字保持原樣，column 為 NULL 時結果為 NULL；
     * 原有片段為 REGEXP_REPLACE(column, '&lt;[^&gt;]*&gt;', '')
     *
     * 1. PostgreSQL（含人大金倉、openGauss、GaussDB、瀚高、MogDB 等相容 PostgreSQL 的資料庫）：REGEXP_REPLACE 預設只替換第一處，
     *    傳 'g' 全域性替換（openGauss、GaussDB、MogDB 待實庫驗收）
     * 2. Oracle、神通、原有片段：預設全域性替換，且第 4 個引數含義不同（MySQL、Oracle、達夢為起始位置，H2 為匹配選項，神通不接受 'g'），
     *    保持原有寫法
     * 3. SQL Server：沒有 REGEXP_REPLACE，按 &gt; 拆分為 JSON 陣列，OPENJSON 逐段處理後用 STRING_AGG 按段序拼接。
     *    僅適用於 SQL Server 2017+ 且資料庫相容層級 130+（STRING_AGG、OPENJSON），2012 ~ 2016 及相容層級更低的資料庫執行時報錯；
     *    column 需為 nvarchar(max) 等字元型別，不支援 ntext、text。
     *    拆分與擷取統一使用二進位制排序規則，按 UTF-16 碼元定位，不受全形 ＜＞、增補字元影響；拼接結果恢復為資料庫預設排序規則，
     *    外層 LIKE 的大小寫語義同資料庫預設。列自定義排序規則與資料庫預設不同時，比較按資料庫預設排序規則進行
     *
     * @param column 列名
     * @return SQL 表示式
     */
    public static String stripHtmlTags(String column) {
        return stripHtmlTags(getDialect(), column);
    }

    /**
     * 按指定方言生成去除 HTML 標籤的表示式。
     *
     * @param dialect 已識別的資料庫方言
     * @param column 程式碼中固定的安全列名
     * @return SQL 表示式
     */
    static String stripHtmlTags(Dialect dialect, String column) {
        checkColumn(column);
        switch (dialect) {
            case POSTGRESQL:
                return "REGEXP_REPLACE(" + column + ", '<[^>]*>', '', 'g')";
            case SQLSERVER: {
                // 1. STRING_ESCAPE 轉為 JSON 字串內容（不轉義 < 和 >），再以 > 為分隔符拼成 JSON 陣列；OPENJSON 的 key 為段序號
                String segments = "OPENJSON(N'[\"' + REPLACE(STRING_ESCAPE(" + column + ", 'json')"
                        + " COLLATE Latin1_General_100_BIN2, N'>', N'\",\"') + N'\"]')";
                // 2. 非最後一段：標籤始於段內第一個 <，保留其之前的文字；沒有 < 時整段保留並補回分隔的 >。
                // 最後一段之後沒有 >，原樣保留。CHARINDEX 與 LEFT 使用同一個二進位制排序規則，位置均按 UTF-16 碼元計算
                String value = "yd_h.value COLLATE Latin1_General_100_BIN2";
                String part = "CASE WHEN yd_h.idx = yd_h.cnt - 1 THEN yd_h.value"
                        + " WHEN CHARINDEX(N'<', " + value + ") > 0 THEN LEFT(" + value + ", CHARINDEX(N'<', " + value + ") - 1)"
                        + " ELSE yd_h.value + N'>' END";
                // 3. 按段序拼接為 nvarchar(max)，避免 8000 位元組截斷；拼接結果恢復為資料庫預設排序規則
                return "CAST((SELECT STRING_AGG(CAST(" + part + " AS nvarchar(max)), N'') WITHIN GROUP (ORDER BY yd_h.idx)"
                        + " FROM (SELECT CAST([key] AS int) AS idx, value, COUNT(*) OVER () AS cnt FROM " + segments + ") yd_h)"
                        + " AS nvarchar(max)) COLLATE DATABASE_DEFAULT";
            }
            default:
                return "REGEXP_REPLACE(" + column + ", '<[^>]*>', '')";
        }
    }

    // ========== LIKE 轉義 ==========

    // DONE @AI：應該放到 sql utils 裡？（處理：已從 CmsCommonUtils 移到本類，與其它按目前資料庫型別處理的 SQL 方言工具放在一起，呼叫方直接使用本方法）
    /**
     * 轉義 SQL LIKE 的萬用字元，使文字按字面量匹配
     *
     * 以 ! 作為轉義符，依次轉義 !、%、_；SQL 中需配合 ESCAPE '!' 使用。
     * SQL Server 的 LIKE 還會將 [...] 解釋為字元類，文字含 [ 時按目前資料庫型別再將 [ 轉義為 ![；
     * 其它資料庫的 [ 本身就是字面量，不轉義（Oracle 的轉義符後只能跟 %、_ 或轉義符本身）
     *
     * @param value 原始文字
     * @return 轉義後的文字
     */
    public static String escapeLike(String value) {
        String escaped = value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        // 不含 [ 時無需識別資料庫型別
        if (escaped.indexOf('[') < 0 || !JdbcUtils.isSQLServer(JdbcUtils.getDbType())) {
            return escaped;
        }
        return escaped.replace("[", "![");
    }

    // ========== 布林 ==========

    /**
     * 布林列為真的條件：PostgreSQL、人大金倉、openGauss、GaussDB、神通、H2 為 column = TRUE，
     * MySQL、MariaDB、OceanBase、Oracle、SQL Server、達夢為 column = 1
     *
     * 1. 僅適用於按專案標準 DDL 對映的 Boolean 業務欄位：MySQL 為 BIT(1)，經 sql/tools/convertor.py 轉換後
     *    PostgreSQL 為 bool、Oracle 為 NUMBER(1, 0)、SQL Server 與達夢為 bit，人大金倉、openGauss、瀚高複用 PostgreSQL 的型別，
     *    神通按 openGauss 指令碼匯入；不適用於 used、deleted 等數值列，或自定義型別的列
     * 2. 按 {@link JdbcUtils#getDbType()} 識別：事務內複用已繫結連線，其它按目前路由到的資料來源快取；
     *    瀚高、透過 PostgreSQL 驅動連線的 MogDB 歸為 PostgreSQL；未識別的資料庫丟擲異常，不按 MySQL 處理
     * 3. 只輸出常量片段、不繫結引數，同一查詢的 SELECT、GROUP BY 多次使用時表示式一致
     *
     * 在 XML 或註解中使用：${@cn.iocoder.yudao.framework.mybatis.core.util.SqlDialectUtils@isTrue('t.new_visitor')}
     *
     * @param column 列名
     * @return SQL 條件片段
     */
    public static String isTrue(String column) {
        return isTrue(JdbcUtils.getDbType(), column);
    }

    /**
     * 按指定資料庫型別生成布林列為真的條件。
     *
     * @param dbType {@link JdbcUtils#getDbType()} 識別的資料庫型別
     * @param column 程式碼中固定的安全列名
     * @return SQL 條件片段
     */
    static String isTrue(DbType dbType, String column) {
        checkColumn(column);
        if (dbType == null) {
            throw new IllegalStateException("布林判斷不支援的資料庫型別：null");
        }
        switch (dbType) {
            case POSTGRE_SQL:
            case KINGBASE_ES:
            case OPENGAUSS:
            case GAUSS_DB:
            case OSCAR:
            case H2:
                return column + " = TRUE";
            case MYSQL:
            case MARIADB:
            case OCEAN_BASE:
            case ORACLE:
            case SQL_SERVER:
            case SQL_SERVER2005:
            case DM:
                return column + " = 1";
            default:
                throw new IllegalStateException("布林判斷不支援的資料庫型別：" + dbType);
        }
    }

    // ========== 日期運算 ==========

    /**
     * 日期衰減得分：{0} 權重 * {1} 衰減係數 ^ (max(|{2} 評分時間 - column| 的天數 - {3} 偏移天數, 0) / {4} 衰減半徑天數)；
     * 原有片段為 {0} * POWER({1}, GREATEST(ABS(TIMESTAMPDIFF(SECOND, column, {2})) / 86400E0 - {3}, 0) / {4})
     *
     * 1. {1} 需在 (0, 1) 之間，{4} 需大於 0；五個引數均須作為 Wrapper 的編號引數繫結傳入，{2} 在片段中會出現多次。
     *    天數為向零截斷的整秒（同 MySQL 的 TIMESTAMPDIFF）除以 86400 的浮點數，未來日期同樣按距離衰減；column 為 NULL 時得分為 NULL
     * 2. MySQL、MariaDB、OceanBase、H2：原有片段。H2 僅用於單元測試，其 TIMESTAMPDIFF 按秒的邊界計數，亞秒差與 MySQL 不同
     * 3. 達夢：TIMESTAMPDIFF 與 MySQL 一致，但除以 86400E0 按整數除法，需顯式轉為 DOUBLE；浮點運算的極小結果（約 1E-38 以下）為 0
     * 4. PostgreSQL（含瀚高、MogDB）、人大金倉、openGauss、GaussDB：EXTRACT(EPOCH) 後 TRUNC 截斷；GREATEST 忽略 NULL，
     *    需顯式保留 NULL；FLOAT8 的 POWER、乘法下溢時報錯（MySQL 返回 0），因此權重、衰減係數、天數均轉為 NUMERIC 計算，
     *    極遠日期的得分仍保持大小次序，不按閾值壓平
     * 5. Oracle：兩列均升格為 TIMESTAMP(9) 相減，按 INTERVAL 的各部分求秒，不丟失小數秒；按 BINARY_DOUBLE 計算
     * 6. SQL Server 2012+：DATEDIFF(SECOND) 超過約 68 年會溢位，按天數差、日內秒差求整秒，再按小數秒向零修正；
     *    沒有 GREATEST，用 CASE 保留 NULL；按 FLOAT 計算
     * 7. 神通：沒有 TIMESTAMPDIFF，INTERVAL 不支援 EXTRACT，TIMESTAMP 最大精度為 6。同 SQL Server 按日期差、日內整秒差求整秒，
     *    日期差取 TRUNC 後兩個零點之間的 DATEDIFF('DAY')，再按 TO_CHAR(..., 'US') 的六位微秒文字向零修正；column 為 NULL 時顯式為 NULL。
     *    指數按 FLOAT8 計算，與 MySQL 的 DOUBLE 一致：寬 NUMERIC 的除法只保留約 9 位小數（1 / 86400 為 0.000011574），
     *    1 秒的得分即與 MySQL 相差約 5E-11。
     *    衰減部分按對數計算：神通的 POWER 在指數為 NUMERIC、BIGINT 時內部轉為 FLOAT8，結果低於 FLOAT8 的正規數範圍
     *    （例如 0.5 的 1074 次方）即報下溢錯誤，因此不對衰減係數直接 POWER。
     *    對數積 = 指數 * LN(衰減係數)；衰減係數小於 {@link #DOUBLE_MIN_NORMAL}（次正規數）時 FLOAT8 無法表示，
     *    按 {@link #OSCAR_SCORE_DECIMAL} 乘以 1E300 歸一化後取對數，正規數仍按 LN(FLOAT8)，不損失精度。
     *    神通對未執行的 CASE 分支也會先轉換引數，因此衰減係數只轉為寬 NUMERIC，不直接轉為 FLOAT8：
     *    正規數分支轉換的是“次正規數取 1，否則取原值”的 CASE 結果，提前求值時也不會轉換次正規數。
     *    同 MySQL 的 POWER 先得到 Double，衰減部分先舍入為 Double，再乘以權重：
     *    對數積不大於 {@link #DOUBLE_UNDERFLOW_LN}（MySQL DOUBLE 舍入為 0）時得分為 0，與 MySQL 一致，該邊界以上的遠日期仍按大小區分；
     *    小於 {@link #OSCAR_UNIT_GRID_LN} 時，衰減部分與 Double 最小單位 2^-1074 的比值 EXP(對數積 + {@link #DOUBLE_MIN_UNIT_SHIFT_LN})
     *    按 {@link #DOUBLE_TIES_EVEN_SHIFT} 就近舍入（平分取偶）為整數，乘以寬 NUMERIC 的 POWER(0.5, 1074)（整數常量指數，精確到
     *    500 位小數，不用 4.9E-324 的近似值）；否則衰減部分為 FLOAT8 的 EXP(對數積)。
     *    例如 0.5 的 1074.5 次方約為 0.707 個最小單位，與 MySQL 同為 1 個最小單位，再乘以權重。
     *    各分支 EXP 的引數先以 GREATEST 限定（次正規區為 -0.7 ~ 36.5，正規區不小於 -708），神通提前求值未執行的分支時也不會上溢或下溢。
     *    權重與乘積按 {@link #OSCAR_SCORE_DECIMAL} 計算，極小的權重、衰減係數（例如 4.9E-324）不丟失（NUMBER 將極小值轉為 0），
     *    乘積不再舍入，讀取為 Double 時舍入一次，與 MySQL 的 DOUBLE 乘法一致；
     *    精度：對數積按 FLOAT8 計算，衰減部分與 MySQL 的相對誤差約為 |對數積| * 1E-16 量級（不超過約 1E-13）；
     *    次正規區先有該相對誤差（不超過約 3E-13），再按最小單位舍入，因此可能多差 1 個最小單位；平分點只在比值準確為 0.5 的整數倍時與 MySQL 一致，
     *    比值超過 2^52（衰減部分為 2^-1022 ~ 3.3E-308）時取偶的間隔為 2，可能多差 1 個最小單位（相對誤差不超過 2^-52）。
     *    本組原生驗證的是神通 7.0.14、oscarJDBC8-4.1.152（後設資料中的驅動版本為 7.20），其它版本、相容模式仍需驗收
     * 8. SQL Server 2005 等其它資料庫未驗收，丟擲異常，不按 MySQL 處理
     *
     * 片段不含 %，可用於 MPJ 的 selectFunc（其範本會再經過 String.format）
     *
     * @param column 日期時間列名，例如 t.publish_time
     * @return 包含 {0} ~ {4} 佔位符的 SQL 片段
     */
    public static String dateDecayScore(String column) {
        return dateDecayScore(JdbcUtils.getDbType(), column);
    }

    /**
     * 按指定資料庫型別生成日期衰減得分。
     *
     * @param dbType {@link JdbcUtils#getDbType()} 識別的資料庫型別
     * @param column 程式碼中固定的日期時間列名
     * @return 包含 {0} ~ {4} 佔位符的 SQL 片段
     */
    static String dateDecayScore(DbType dbType, String column) {
        checkColumn(column);
        if (dbType == null) {
            throw new IllegalStateException("日期運算不支援的資料庫型別：null");
        }
        switch (dbType) {
            case MYSQL:
            case MARIADB:
            case OCEAN_BASE:
            case H2:
                return "{0} * POWER({1}, GREATEST(ABS(TIMESTAMPDIFF(SECOND, " + column + ", {2})) / 86400E0 - {3}, 0) / {4})";
            case DM:
                return "{0} * POWER(CAST({1} AS DOUBLE), GREATEST(CAST(ABS(TIMESTAMPDIFF(SECOND, " + column + ", {2}))"
                        + " AS DOUBLE) / 86400 - {3}, 0) / {4})";
            case POSTGRE_SQL:
            case KINGBASE_ES:
            case OPENGAUSS:
            case GAUSS_DB: {
                // PostgreSQL 14 以下、openGauss 等的 EXTRACT 返回 FLOAT8，整秒截斷後再轉為 NUMERIC；
                // 權重也轉為 NUMERIC，避免 Double 引數把乘積重新提升為 FLOAT8
                String days = "CAST(ABS(TRUNC(EXTRACT(EPOCH FROM (CAST({2} AS TIMESTAMP) - CAST(" + column
                        + " AS TIMESTAMP))))) AS NUMERIC) / 86400";
                return "CASE WHEN " + column + " IS NOT NULL THEN CAST({0} AS NUMERIC) * POWER(CAST({1} AS NUMERIC),"
                        + " GREATEST(" + days + " - {3}, 0) / {4}) END";
            }
            case ORACLE: {
                String interval = "(CAST({2} AS TIMESTAMP(9)) - CAST(" + column + " AS TIMESTAMP(9)))";
                String seconds = "EXTRACT(DAY FROM " + interval + ") * 86400 + EXTRACT(HOUR FROM " + interval + ") * 3600"
                        + " + EXTRACT(MINUTE FROM " + interval + ") * 60 + EXTRACT(SECOND FROM " + interval + ")";
                return "{0} * POWER(CAST({1} AS BINARY_DOUBLE), GREATEST(CAST(ABS(TRUNC(" + seconds + ")) AS BINARY_DOUBLE)"
                        + " / 86400 - {3}, 0) / {4})";
            }
            case SQL_SERVER: {
                String begin = "CAST(" + column + " AS datetime2(7))";
                String end = "CAST({2} AS datetime2(7))";
                // column 為 NULL 時比較結果未知，走 ELSE 分支得到 NULL
                String days = "CAST(CASE WHEN " + end + " >= " + begin + " THEN " + sqlServerWholeSeconds(begin, end)
                        + " ELSE " + sqlServerWholeSeconds(end, begin) + " END AS FLOAT) / 86400 - {3}";
                return "{0} * POWER(CAST({1} AS FLOAT), (CASE WHEN " + days + " < 0 THEN 0 ELSE " + days + " END) / {4})";
            }
            case OSCAR: {
                String begin = "CAST(" + column + " AS TIMESTAMP(6))";
                String end = "CAST({2} AS TIMESTAMP(6))";
                // 指數按 FLOAT8 計算：寬 NUMERIC 的除法只保留約 9 位小數；整秒為整數，FLOAT8 可準確表示
                String exponent = "GREATEST(CAST(CASE WHEN " + end + " >= " + begin + " THEN " + oscarWholeSeconds(begin, end)
                        + " ELSE " + oscarWholeSeconds(end, begin) + " END AS FLOAT8) / 86400 - CAST({3} AS FLOAT8), 0)"
                        + " / CAST({4} AS FLOAT8)";
                // 衰減係數的自然對數：次正規數不能轉為 FLOAT8，按寬 NUMERIC 乘以 1E300 歸一化後再取對數
                // 神通即使不執行 ELSE 分支也會先轉換其中的引數，{1} 只轉為寬 NUMERIC：ELSE 分支對次正規數改為轉換 1
                String decay = "CAST({1} AS " + OSCAR_SCORE_DECIMAL + ")";
                String subnormal = decay + " < CAST(" + DOUBLE_MIN_NORMAL + " AS " + OSCAR_SCORE_DECIMAL + ")";
                String lnDecay = "CASE WHEN " + subnormal
                        + " THEN LN(" + decay + " * CAST(1E300 AS " + OSCAR_SCORE_DECIMAL + ")) - LN(CAST(1E300 AS FLOAT8))"
                        + " ELSE LN(CAST(CASE WHEN " + subnormal + " THEN 1 ELSE " + decay + " END AS FLOAT8)) END";
                String lnScore = "(" + exponent + ") * (" + lnDecay + ")";
                // 同 MySQL 先將衰減部分舍入為 Double，再乘以權重。各分支的 EXP 引數均先限定在安全範圍內，提前求值時也不會上溢、下溢
                // 1. 正規區：EXP 的 FLOAT8 結果即為舍入後的 Double
                String normal = "CAST(EXP(GREATEST(" + lnScore + ", CAST(" + OSCAR_UNIT_GRID_LN + " AS FLOAT8))) AS "
                        + OSCAR_SCORE_DECIMAL + ")";
                // 2. 次正規區：FLOAT8 無法表示，按與最小單位 2^-1074 的比值就近舍入（平分取偶）為整數，再乘以寬 NUMERIC 的 2^-1074
                String ratio = "EXP(CAST(" + DOUBLE_MIN_UNIT_SHIFT_LN + " AS FLOAT8) - GREATEST(CAST(" + -OSCAR_UNIT_GRID_LN
                        + " AS FLOAT8), 0 - GREATEST(" + lnScore + ", CAST(" + DOUBLE_UNDERFLOW_LN + " AS FLOAT8))))";
                String tiesEven = "CAST(" + DOUBLE_TIES_EVEN_SHIFT + " AS FLOAT8)";
                String units = "CAST(CAST((" + ratio + " + " + tiesEven + ") - " + tiesEven + " AS BIGINT) AS "
                        + OSCAR_SCORE_DECIMAL + ") * POWER(CAST(0.5 AS " + OSCAR_SCORE_DECIMAL + "), 1074)";
                // column 為 NULL 時顯式為 NULL，不依賴 GREATEST 的 NULL 語義；按 MySQL DOUBLE 下溢為 0 時不計算 EXP
                return "CASE WHEN " + column + " IS NULL THEN NULL"
                        + " WHEN " + lnScore + " <= " + DOUBLE_UNDERFLOW_LN + " THEN 0"
                        + " WHEN " + lnScore + " < " + OSCAR_UNIT_GRID_LN
                        + " THEN CAST({0} AS " + OSCAR_SCORE_DECIMAL + ") * (" + units + ")"
                        + " ELSE CAST({0} AS " + OSCAR_SCORE_DECIMAL + ") * " + normal + " END";
            }
            default:
                throw new IllegalStateException("日期運算不支援的資料庫型別：" + dbType);
        }
    }

    /**
     * SQL Server：begin 不晚於 end 時，兩者之間向零截斷的整秒數，不受 DATEDIFF(SECOND) 的 int 範圍限制。
     * 天數差、time(7) 的日內秒差均按邊界計數，合計為兩者整秒部分之差；end 的小數秒小於 begin 時，最後一秒不完整，減 1
     *
     * @param begin 較早的 datetime2(7) 表示式
     * @param end   較晚的 datetime2(7) 表示式
     * @return bigint 整秒 SQL 表示式
     */
    private static String sqlServerWholeSeconds(String begin, String end) {
        return "(CAST(DATEDIFF(DAY, " + begin + ", " + end + ") AS BIGINT) * 86400"
                + " + DATEDIFF(SECOND, CAST(" + begin + " AS time(7)), CAST(" + end + " AS time(7)))"
                + " - CASE WHEN DATEPART(NANOSECOND, " + end + ") < DATEPART(NANOSECOND, " + begin + ") THEN 1 ELSE 0 END)";
    }

    /**
     * 神通：begin 不晚於 end 時，兩者之間向零截斷的整秒數。
     * 兩個零點之間的 DATEDIFF('DAY') 為準確的日期差，加上時、分、整秒之差，合計為兩者整秒部分之差；
     * end 的微秒小於 begin 時，最後一秒不完整，減 1。微秒按 TO_CHAR 的六位文字比較，不使用 EXTRACT(SECOND) 的浮點小數
     *
     * @param begin 較早的 TIMESTAMP(6) 表示式
     * @param end   較晚的 TIMESTAMP(6) 表示式
     * @return 整秒 SQL 表示式
     */
    private static String oscarWholeSeconds(String begin, String end) {
        return "(CAST(DATEDIFF('DAY', TRUNC(" + begin + "), TRUNC(" + end + ")) AS BIGINT) * 86400"
                + " + (EXTRACT(HOUR FROM " + end + ") - EXTRACT(HOUR FROM " + begin + ")) * 3600"
                + " + (EXTRACT(MINUTE FROM " + end + ") - EXTRACT(MINUTE FROM " + begin + ")) * 60"
                + " + TRUNC(EXTRACT(SECOND FROM " + end + ")) - TRUNC(EXTRACT(SECOND FROM " + begin + "))"
                + " - CASE WHEN TO_CHAR(" + end + ", 'US') < TO_CHAR(" + begin + ", 'US') THEN 1 ELSE 0 END)";
    }

    /**
     * 毫秒遞增版本的 UPDATE 賦值片段：column = max({0}, column + 1 毫秒)，column 為 NULL 時為 {0}，供 UpdateWrapper 的 setSql 使用；
     * 原有片段為 column = GREATEST(CAST({0} AS DATETIME(3)), COALESCE(TIMESTAMPADD(MICROSECOND, 1000, column), CAST({0} AS DATETIME(3))))
     *
     * 1. {0} 為截斷到毫秒的目前時間，須作為編號引數繫結傳入，在片段中會出現多次；在單條 UPDATE 內基於原值計算，
     *    時鐘回撥、同一毫秒內的併發更新，版本仍嚴格遞增
     * 2. MySQL、MariaDB、OceanBase、H2、達夢：原有片段
     * 3. PostgreSQL（含瀚高、MogDB）、人大金倉、openGauss、GaussDB：引數顯式轉為 TIMESTAMP(3)，加 INTERVAL '0.001' SECOND
     * 4. Oracle：轉為 TIMESTAMP(9) 計算，相容 DATE、TIMESTAMP 列；注意 DATE 列只儲存到秒，無法嚴格遞增，需使用 TIMESTAMP(3) 及以上精度的列
     * 5. SQL Server 2012+：沒有 GREATEST，用 CASE 與 DATEADD(MILLISECOND) 計算；需使用 datetime2 列，datetime 的精度約為 3.33 毫秒
     * 6. 神通：沒有 TIMESTAMPADD；同 SQL Server 用 CASE 計算，不依賴 GREATEST 的 NULL 語義，加 INTERVAL '0.001' SECOND
     * 7. SQL Server 2005 等其它資料庫未驗收，丟擲異常，不按 MySQL 處理
     *
     * 注意：嚴格遞增依賴列能儲存毫秒，片段不改變列的精度。MySQL 需為 DATETIME(3) 及以上精度（DATETIME 會舍入到秒）；
     * Oracle 的 DATE、SQL Server 的 datetime 列寫回時按列的精度捨棄或舍入毫秒，同一秒（或 3.33 毫秒）內的更新不再遞增，
     * 需將列遷移為 TIMESTAMP(3)、datetime2(3) 及以上精度，已有的舊表不會因本片段而升級
     *
     * 在 Wrapper 中使用：setSql(SqlDialectUtils.setMillisVersion("live_update_time"), now)
     *
     * @param column 日期時間列名
     * @return 包含 {0} 佔位符的 SET 片段
     */
    public static String setMillisVersion(String column) {
        return setMillisVersion(JdbcUtils.getDbType(), column);
    }

    /**
     * 按指定資料庫型別生成毫秒遞增版本的 UPDATE 賦值片段。
     *
     * @param dbType {@link JdbcUtils#getDbType()} 識別的資料庫型別
     * @param column 程式碼中固定的日期時間列名
     * @return 包含 {0} 佔位符的 SET 片段
     */
    static String setMillisVersion(DbType dbType, String column) {
        checkColumn(column);
        if (dbType == null) {
            throw new IllegalStateException("日期運算不支援的資料庫型別：null");
        }
        switch (dbType) {
            case MYSQL:
            case MARIADB:
            case OCEAN_BASE:
            case H2:
            case DM:
                return column + " = GREATEST(CAST({0} AS DATETIME(3)), COALESCE(TIMESTAMPADD(MICROSECOND, 1000, "
                        + column + "), CAST({0} AS DATETIME(3))))";
            case POSTGRE_SQL:
            case KINGBASE_ES:
            case OPENGAUSS:
            case GAUSS_DB:
                return column + " = GREATEST(CAST({0} AS TIMESTAMP(3)), COALESCE(" + column
                        + " + INTERVAL '0.001' SECOND, CAST({0} AS TIMESTAMP(3))))";
            case ORACLE:
                return column + " = GREATEST(CAST({0} AS TIMESTAMP(9)), COALESCE(CAST(" + column
                        + " AS TIMESTAMP(9)) + INTERVAL '0.001' SECOND, CAST({0} AS TIMESTAMP(9))))";
            case SQL_SERVER: {
                String next = "DATEADD(MILLISECOND, 1, " + column + ")";
                return column + " = CASE WHEN " + column + " IS NULL OR " + next + " < CAST({0} AS datetime2(3))"
                        + " THEN CAST({0} AS datetime2(3)) ELSE " + next + " END";
            }
            case OSCAR: {
                String next = column + " + INTERVAL '0.001' SECOND";
                return column + " = CASE WHEN " + column + " IS NULL OR " + next + " < CAST({0} AS TIMESTAMP(3))"
                        + " THEN CAST({0} AS TIMESTAMP(3)) ELSE " + next + " END";
            }
            default:
                throw new IllegalStateException("日期運算不支援的資料庫型別：" + dbType);
        }
    }

    // ========== 方言識別 ==========

    /**
     * 是否輸出原有普通片段：原有方言，以及只在個別片段單獨處理的 H2、達夢
     *
     * @param dialect 已識別的資料庫方言
     * @return 是否為原有片段
     */
    private static boolean isOriginal(Dialect dialect) {
        return dialect == Dialect.ORIGINAL || dialect == Dialect.H2 || dialect == Dialect.DM;
    }

    /**
     * 按資料庫後設資料識別方言的規則：{@link #resolveDialect(DatabaseMetaData)}、{@link #resolveJsonDialect(DatabaseMetaData)}
     * 或 {@link #resolveJsonValueDialect(DatabaseMetaData)}
     */
    @FunctionalInterface
    private interface DialectResolver {

        Dialect resolve(DatabaseMetaData metaData) throws SQLException;

    }

    /**
     * 取得目前執行方言；連線與快取規則見 {@link #getDialect(Map, DialectResolver)}
     *
     * @return 目前執行方言
     */
    static Dialect getDialect() {
        return getDialect(DIALECT_CACHE, SqlDialectUtils::resolveDialect);
    }

    /**
     * 按資料來源例項快取方言；識別失敗時不寫入快取。
     *
     * @param dataSource 實際路由到的資料來源
     * @return 資料庫方言
     */
    static Dialect getDialect(DataSource dataSource) {
        return DIALECT_CACHE.computeIfAbsent(dataSource, key -> detectDialect(key, SqlDialectUtils::resolveDialect));
    }

    /**
     * 取得目前執行的 JSON 方言，僅 JSON 陣列片段使用；連線與快取規則見 {@link #getDialect(Map, DialectResolver)}
     *
     * @return JSON 方言
     */
    static Dialect getJsonDialect() {
        return getDialect(JSON_DIALECT_CACHE, SqlDialectUtils::resolveJsonDialect);
    }

    /**
     * 取得目前執行的 JSON 欄位值方言；連線與快取規則見 {@link #getDialect(Map, DialectResolver)}
     *
     * @return JSON 欄位值方言
     */
    private static Dialect getJsonValueDialect() {
        return getDialect(JSON_VALUE_DIALECT_CACHE, SqlDialectUtils::resolveJsonValueDialect);
    }

    /**
     * 按規則識別目前執行方言：事務內複用已繫結連線，不快取；非事務按路由後的資料來源例項快取，識別失敗（含規則拒絕的資料庫）時不寫入快取。
     * 各規則使用各自的快取，同一資料來源的普通片段、JSON 片段可以識別為不同方言
     *
     * @param cache 該規則的方言快取
     * @param resolver 識別規則
     * @return 資料庫方言
     */
    private static Dialect getDialect(Map<DataSource, Dialect> cache, DialectResolver resolver) {
        Connection connection = JdbcUtils.getTransactionalConnection();
        if (connection == null) {
            return cache.computeIfAbsent(JdbcUtils.getDataSource(), dataSource -> detectDialect(dataSource, resolver));
        }
        try {
            // 使用真正執行 SQL 的事務連線；不能將其方言快取到事務內新切換的路由鍵上
            return resolver.resolve(connection.getMetaData());
        } catch (SQLException e) {
            throw new IllegalStateException("取得資料庫方言失敗", e);
        }
    }

    /**
     * 借用一個連線識別資料來源方言，並關閉該次自行取得的連線。
     *
     * @param dataSource 待識別的資料來源
     * @param resolver 識別規則
     * @return 資料庫方言
     */
    private static Dialect detectDialect(DataSource dataSource, DialectResolver resolver) {
        try (Connection conn = dataSource.getConnection()) {
            return resolver.resolve(conn.getMetaData());
        } catch (SQLException e) {
            throw new IllegalStateException("取得資料庫方言失敗", e);
        }
    }

    /**
     * 識別 JSON 方言，其它與 {@link #resolveProductDialect(DatabaseMetaData)} 一致：
     * 1. 相容 PostgreSQL 的資料庫（見 {@link #isPostgreSQLVariant(DbType, String)}）的普通片段按 PostgreSQL 處理，
     *    JSON 片段只有以下資料庫按 PostgreSQL 處理，其它（例如產品名為 PostgreSQL 的人大金倉原生驅動）未驗收，保持原有片段：
     *    1.1 瀚高原生驅動（jdbc:highgo:）、人大金倉（產品名 KingbaseES）：已驗收 jsonb 寫法、且不支援 JSON_CONTAINS
     *    1.2 openGauss、GaussDB（產品名 openGauss、GaussDB，或產品名為 PostgreSQL、未登記時的原生驅動 jdbc:opengauss:、jdbc:gaussdb:、
     *        jdbc:mogdb:）：專案要求 PG 相容模式，原有 JSON_CONTAINS 不存在、或對超出 2^53 的相鄰編號匹配不精確
     * 2. H2：不支援 JSON_CONTAINS，使用 {@link Dialect#H2} 的嚴格平面 Long 陣列片段
     * 3. 達夢、神通、SQL Server 2012 以下：保持原有片段，不隨 {@link #resolveDialect(DatabaseMetaData)} 的單獨識別變化
     *
     * @param metaData 資料庫後設資料
     * @return JSON 方言
     * @throws SQLException 讀取後設資料失敗
     */
    static Dialect resolveJsonDialect(DatabaseMetaData metaData) throws SQLException {
        Dialect dialect = resolveProductDialect(metaData);
        String url = StrUtil.nullToEmpty(metaData.getURL()).toLowerCase(Locale.ROOT);
        DbType dbType = DbTypeEnum.find(metaData.getDatabaseProductName());
        if (isPostgreSQLVariant(dbType, url)) {
            if ((url.startsWith(HIGHGO_URL_PREFIX) || StrUtil.startWithAny(url, OPENGAUSS_URL_PREFIXES))
                    && (dbType == null || dbType == DbType.POSTGRE_SQL)) {
                return Dialect.POSTGRESQL;
            }
            if (JSON_POSTGRESQL_DB_TYPES.contains(dbType)) {
                return Dialect.POSTGRESQL;
            }
            return Dialect.ORIGINAL;
        }
        if (dbType == DbType.H2) {
            return Dialect.H2;
        }
        return dialect;
    }

    /**
     * 識別 JSON 欄位值的方言：在 {@link #resolveProductDialect(DatabaseMetaData)} 的基礎上，單獨識別達夢。
     * 達夢不支援中綴 REGEXP，CAST(JSON_UNQUOTE(...) AS DECIMAL) 報錯，CAST(? AS JSON) 不接受 Long 引數，不能使用原有片段；
     * 神通、SQL Server 2012 以下保持原有片段，不隨 {@link #resolveDialect(DatabaseMetaData)} 的單獨識別變化
     *
     * @param metaData 資料庫後設資料
     * @return JSON 欄位值方言
     * @throws SQLException 讀取後設資料失敗
     */
    static Dialect resolveJsonValueDialect(DatabaseMetaData metaData) throws SQLException {
        Dialect dialect = resolveProductDialect(metaData);
        return dialect == Dialect.ORIGINAL && DbTypeEnum.find(metaData.getDatabaseProductName()) == DbType.DM
                ? Dialect.DM : dialect;
    }

    /**
     * 根據資料庫後設資料識別普通片段的方言：在 {@link #resolveProductDialect(DatabaseMetaData)} 的基礎上
     *
     * 1. 達夢、神通單獨識別為 {@link Dialect#DM}、{@link Dialect#OSCAR}，未單獨處理的片段與原有片段相同
     * 2. SQL Server 2012 以下（含產品名為 Microsoft SQL Server 2005 的驅動）：原有的 DATE_FORMAT、LIMIT、FIND_IN_SET 等
     *    MySQL 片段無法執行，未驗收，丟擲異常，不按 MySQL 處理
     *
     * @param metaData 資料庫後設資料
     * @return 方言
     * @throws SQLException 讀取後設資料失敗
     */
    static Dialect resolveDialect(DatabaseMetaData metaData) throws SQLException {
        Dialect dialect = resolveProductDialect(metaData);
        if (dialect != Dialect.ORIGINAL) {
            return dialect;
        }
        String productName = metaData.getDatabaseProductName();
        DbType dbType = DbTypeEnum.find(productName);
        if (dbType == DbType.DM) {
            return Dialect.DM;
        }
        if (dbType == DbType.OSCAR) {
            return Dialect.OSCAR;
        }
        if (JdbcUtils.isSQLServer(dbType)) {
            throw new IllegalStateException("SQL 方言不支援 SQL Server 2012 以下的版本：" + productName
                    + "，主版本號 " + metaData.getDatabaseMajorVersion());
        }
        return dialect;
    }

    /**
     * 根據資料庫後設資料識別資料庫產品對應的方言，JSON 片段以此為準，普通片段見 {@link #resolveDialect(DatabaseMetaData)}
     *
     * 1. 相容 PostgreSQL 的資料庫（見 {@link #isPostgreSQLVariant(DbType, String)}）按 PostgreSQL 處理；
     *    與 {@link JdbcUtils#getDbType(String)} 將瀚高、openGauss、GaussDB 原生驅動歸為 PostgreSQL 一致，人大金倉按產品名、原生驅動 URL 識別
     * 2. 產品名為 PostgreSQL 時，URL 需為 PostgreSQL 官方驅動或已登記的原生驅動，其它（例如 Vastbase）未驗收，丟擲異常
     * 3. MySQL、MariaDB、OceanBase、H2、達夢、神通，以及 SQL Server 2012 以下為 {@link Dialect#ORIGINAL}
     *
     * 注意：使用 PostgreSQL 官方驅動（jdbc:postgresql:）連線 openGauss、瀚高等相容 PostgreSQL 的資料庫時，
     * 產品名與 URL 均與 PostgreSQL 相同，無法區分，會按 PostgreSQL 處理
     *
     * @param metaData 資料庫後設資料
     * @return 方言
     * @throws SQLException 讀取後設資料失敗
     */
    private static Dialect resolveProductDialect(DatabaseMetaData metaData) throws SQLException {
        String productName = metaData.getDatabaseProductName();
        String url = StrUtil.nullToEmpty(metaData.getURL()).toLowerCase(Locale.ROOT);
        DbType dbType = DbTypeEnum.find(productName);
        if (dbType == DbType.ORACLE) {
            return Dialect.ORACLE;
        }
        if (dbType == DbType.SQL_SERVER) {
            return metaData.getDatabaseMajorVersion() >= SQL_SERVER_2012_MAJOR_VERSION
                    ? Dialect.SQLSERVER : Dialect.ORIGINAL;
        }
        if (isPostgreSQLVariant(dbType, url)) {
            return Dialect.POSTGRESQL;
        }
        if (dbType == DbType.POSTGRE_SQL) {
            if (url.contains(":postgresql:")) {
                return Dialect.POSTGRESQL;
            }
            throw unsupported(productName);
        }
        if (ORIGINAL_DB_TYPES.contains(dbType)) {
            return Dialect.ORIGINAL;
        }
        // 產品名未登記時，僅按明確的原生驅動 URL 識別 MariaDB（與 JdbcUtils 一致）；瀚高、MogDB 等見 isPostgreSQLVariant
        if (dbType == null && url.contains(":mariadb:")) {
            return Dialect.ORIGINAL;
        }
        throw unsupported(productName);
    }

    /**
     * 判斷是否為相容 PostgreSQL 的資料庫（不含 PostgreSQL 官方驅動連線的 PostgreSQL 本身）：
     * 產品名為人大金倉、openGauss、GaussDB；或產品名為 PostgreSQL、未登記時，URL 的 JDBC 協議為已登記的原生驅動（瀚高、openGauss、GaussDB、MogDB、人大金倉），
     * 見 {@link #POSTGRESQL_VARIANT_URL_PATTERN}。
     * 其它產品名（例如 MySQL、達夢）即使 URL 命中，也不按 PostgreSQL 處理
     *
     * @param dbType 按產品名識別的資料庫型別，未登記時為 null
     * @param url 轉為小寫的 JDBC URL
     * @return 是否相容 PostgreSQL
     */
    private static boolean isPostgreSQLVariant(DbType dbType, String url) {
        if (POSTGRESQL_VARIANT_DB_TYPES.contains(dbType)) {
            return true;
        }
        return (dbType == null || dbType == DbType.POSTGRE_SQL) && POSTGRESQL_VARIANT_URL_PATTERN.matcher(url).find();
    }

    /**
     * 建立未識別產品的異常，不將完整 JDBC URL 寫入訊息。
     *
     * @param productName 資料庫產品名
     * @return 不支援該產品的異常
     */
    private static IllegalStateException unsupported(String productName) {
        return new IllegalStateException("SQL 方言不支援的資料庫產品：" + productName);
    }

    /**
     * 驗證程式碼中固定的表名或列名，拒絕表示式與語句片段。
     *
     * @param column 待驗證的表名或列名
     */
    private static void checkColumn(String column) {
        if (!MyBatisUtils.isSafeColumnName(column)) {
            throw new IllegalArgumentException("Invalid column name: " + column);
        }
    }

    /**
     * 驗證 JSON 物件的鍵，見 {@link #JSON_KEY_PATTERN}；鍵會拼接為 JSON 路徑字面量，拒絕引號、點號等路徑與 SQL 字元。
     *
     * @param key 待驗證的鍵
     */
    private static void checkJsonKey(String key) {
        if (key == null || !JSON_KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid json key: " + key);
        }
    }

    /**
     * 驗證 JSON 值比較的值型別。
     *
     * @param valueType 值型別：String、BigDecimal、Boolean
     */
    private static void checkJsonValueType(Class<?> valueType) {
        if (valueType != String.class && valueType != BigDecimal.class && valueType != Boolean.class) {
            throw new IllegalArgumentException("Invalid json value type: " + valueType);
        }
    }

    /**
     * 驗證程式碼中固定的 ID 列名：在列名驗證的基礎上，最後一段需要為 id 或以 _id 結尾，避免用於任意業務字串列。
     *
     * @param column 待驗證的列名，可帶表別名字首
     */
    private static void checkIdColumn(String column) {
        checkColumn(column);
        String name = column.substring(column.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!name.equals("id") && !name.endsWith("_id")) {
            throw new IllegalArgumentException("Invalid id column name: " + column);
        }
    }

    /**
     * 驗證 MyBatis 引數名或屬性路徑，拒絕佔位符逃逸與 SQL 片段。
     *
     * @param param 待驗證的引數名
     */
    private static void checkParam(String param) {
        if (param == null || !PARAM_NAME_PATTERN.matcher(param).matches()) {
            throw new IllegalArgumentException("Invalid param name: " + param);
        }
    }

}
