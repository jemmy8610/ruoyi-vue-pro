package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc;

import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.DialectModel;
import com.baomidou.mybatisplus.extension.plugins.pagination.dialects.IDialect;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.type.JdbcType;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DATA_SET_PARAM_INCOMPLETE;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DATA_SET_SQL_DYNAMIC_INVALID;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DATA_SET_SQL_TEMPLATE_INVALID;

/**
 * AJ 資料集 SQL 的引數繫結：把 ${引數名} 解析成 JDBC 的 ? 佔位符，引數值只作為繫結值交給 PreparedStatement，不改變語句結構
 * （上游跟進 UP-01）。解析結果是 MyBatis 的 {@link BoundSql}，繫結使用它的 {@link ParameterMapping} 與 TypeHandler
 *
 * 相容 AJ 原版範本的寫法（P2.T3.C01：舊範本的引數寫法照常可用），按佔位符所在的位置決定怎麼繫結：
 * 1. 單引號字串裡：整個字串換成一個 ?，繫結值是替換後的字串內容，例如 '${startTime}'、'%${name}%'；
 *    引數缺失或為 null 時同源拼入文字 "null"；MySQL 系的字串含引數時，除 \% \_ 外不能有反斜槓轉義（轉義後的含義無法等價換成繫結值）。
 *    PostgreSQL 系的 E'…'（字首前面不是識別符號的字元）同樣按反斜槓轉義識別字串的結束，含引數時不能有反斜槓轉義；其餘字串反斜槓只是文字。
 *    例外：呼叫方指定的服務端引數（登入使用者變數），字串只由它一個佔位符組成且值為 null 時，整個字串寫成 NULL 關鍵字，
 *    比較不成立，不會匹配到值恰好是文字 "null" 的行；與其他文字寫在同一個字串裡時仍拼入文字 "null"。
 *    寫成 NULL 時字串的字首 N（如 N'${loginUsername}'）、PostgreSQL 系的 E 一併換掉
 * 2. 引號外：繫結一個值。數字串按數字繫結（如 id = ${id}、limit ${n}），其餘按字串；null 寫成 NULL 關鍵字（同源替換結果，
 *    也避免 PostgreSQL 推斷不出 NULL 引數的型別）；集合、陣列展開成多個 ?（空集合為 NULL）；作為 in (${ids}) 的唯一元素時，
 *    字串按逗號拆成多個值，元素兩側的單引號去掉（同源文字替換的列表寫法）。
 *    例外：服務端引數（登入使用者變數）的值是服務端寫入的，原樣繫結：字串（如角色標識 001）不轉數字，in 裡的字串不按逗號拆分
 * 3. SQL 片段：引數型別宣告為 sql、且引數值是它的驗證指令碼返回的替換值時，引號外的佔位符原樣拼入指令碼返回的文字，
 *    用於原版文件「不傳參則查詢全部」的寫法（指令碼按引數返回 where 條件或空串）、指令碼里限定的白名單列名。
 *    型別由資料集作者宣告，指令碼需要指令碼許可權才能儲存；沒有宣告的引數，指令碼返回值也只是繫結值。
 *    片段裡的 ${引數名} 按 1、2 繫結，取引數驗證前的原始值；指令碼不要把引數值直接拼進片段
 * 4. 雙引號裡：MySQL 系按字串處理，同 1；其他資料庫是識別符號。反引號裡是識別符號。識別符號位置不能繫結引數值，報錯
 * 5. 註解裡的佔位符原樣保留，不取引數值
 * 6. PostgreSQL 系（PostgreSQL、openGauss、人大金倉，以及瀚高 jdbc:highgo:、GaussDB jdbc:gaussdb: 的原生驅動；
 *    MogDB 用 jdbc:opengauss:）：1 的繫結值按未指定型別（Types.OTHER）傳給驅動，由資料庫按上下文推斷型別，
 *    同字串字面量；按 varchar 繫結時 timestamp、date、數字、布林列與它比較會報 operator does not exist
 * 7. 動態 SQL（上游跟進 UP-F15）：SQL 的第一行寫 --#dynamic 顯式開啟，之後以 --# 開頭的行註解是指令，按引數值決定保留哪段 SQL、
 *    重複幾次；指令本身不進入執行的 SQL（獨佔一行時連同縮排、換行一起去掉）。沒有開啟時 --# 只是普通註解，按 5 原樣保留
 *    - --#if 引數名、--#if !引數名：引數有值、沒有值時，保留到對應的 --#elseif、--#else 或 --#end 之間的 SQL；可以巢狀。
 *      有值：不為 null、不是空白字串、不是空集合或空陣列；0、false 算有值
 *    - --#elseif 引數名（同樣可寫 !）、--#else：分支，只保留第一個成立的分支
 *    - --#for 變數名 in 引數名 [join 分隔符]：按列表的每一項依次重複一遍迴圈體，迴圈體裡的 ${變數名} 是目前項，同其他引數按 1、2 繫結，
 *      --#if 變數名 同樣取目前項；迴圈裡的變數名優先於同名引數。分隔符只能是逗號或關鍵字（如 or、and、union all），寫在兩次重複之間，
 *      只有空白的迴圈體（如裡面的 --#if 不成立）不計入，不會留下連續的分隔符。
 *      列表取值：沒有值時為空列表，迴圈體不出現；集合、陣列按元素；字串按逗號拆分，同 2 的 in 列表：元素去掉首尾空白，
 *      兩側帶單引號的元素去掉引號後按字串繫結（'007' 引號內外都是字串 007，'' 沒有值），不帶引號的元素同普通引數
 *      （引號外數字串按數字，007 為 7；引號裡原樣）；其他單個值為一項。服務端引數（登入使用者變數）的項按服務端引數繫結，字串不拆分
 *    - 指令只來自儲存的 SQL 範本，引數值、迴圈項只決定保留哪段、重複幾次，本身仍按 1、2 繫結；3 的 SQL 片段裡的 --# 不是指令。
 *      2 的空列表照舊為 NULL：in (${ids}) 的 ids 為空時仍是 in (NULL)，需要「為空不過濾」時用 --#if ids 包起來
 *    - 2 的「in (${ids}) 的唯一元素」按展開後的 SQL 判斷：指令寫在 in 括號裡（如 in ( --#if ids / ${ids} / --#else / NULL / --#end )）、
 *      保留的分支裡只有 ${ids} 時，字串仍按逗號拆分；展開後括號裡還有其他內容時同單個值
 *    - 字串、註解同 1～5；PostgreSQL 系另認美元引用 $$…$$、$tag$…$tag$，裡面的 --#、引號、註解都只是文字，
 *      不能寫 ${} 佔位符（驅動不把其中的 ? 當引數），報錯。沒有開啟動態 SQL 時美元引用按原來的規則掃描
 *    - 不論引數值如何，每個分支、迴圈體都至少解析一遍（不成立的分支、空列表的迴圈體解析後丟棄），沒有閉合等錯誤不隨引數值時有時無；
 *      丟棄的內容只檢查結構：裡面的 --#if 不判斷條件、迴圈只解析一遍，引號內外的佔位符都不取值、不展開 SQL 片段
 *    為什麼不直接用 MyBatis 的 XMLLanguageDriver？它的 OGNL 表示式能呼叫任意靜態方法，等同指令碼；它的 ${} 是文字替換，
 *    與這裡的繫結規則衝突。註解指令保持 SQL 原樣可編輯；需要相容 AJ-Report Pro 範本的標籤寫法時見 8
 * 8. MyBatis 動態標籤（AF.35，相容 AJ-Report Pro 的 SQL 範本）：範本以 &lt;script&gt; 開頭，或在 SQL 的字串、帶引號的識別符號、註解、
 *    PostgreSQL 系的美元引用之外含 if、where、trim、choose、foreach、bind 的完整標籤、#{引數名} 時，先由 {@link AjSqlXmlTemplate} 按受限表示式展開（不用 XML 解析器、
 *    不用 OGNL），再按 1～7 繫結；#{引數} 按服務端引數原樣繫結，${引數} 仍是這裡的繫結規則，SQL 片段仍只來自驗證指令碼，
 *    片段裡的文字不再按標籤展開。展開生成的內部佔位符（# 開頭）的值單獨存放，只在範本的佔位符處取用：不是 SQL 片段、
 *    不與同名的呼叫方引數互相覆蓋，SQL 片段、--# 指令裡同名的引用仍取呼叫方引數
 *
 * 與源的差異：源把引數值直接文字替換進 SQL，引數值可以改變語句結構（SQL 注入）；這裡引數值不再拼進語句，
 * 也不再解析引數值裡的 ${}。引號外的表名、列名、函式名等結構位置不能再由引數值決定，需要時用 3 的 SQL 片段；
 * 注意 order by ${列名} 不報錯，繫結後按常量排序，等於不排序
 *
 * 為什麼不用 Druid 的 Lexer 識別引號、註解？實測 1.2.24：PGLexer 把反斜槓當轉義符（PostgreSQL 預設 standard_conforming_strings
 * 下 'C:\' 已經結束，會把後面的 '${x}' 錯認成引號外）；雙引號不分字串與識別符號；註解直接跳過；Impala 沒有對應的 DbType；
 * 取 token 起始位置的 startPos 不是公開 API。這裡只需要識別引號、註解、佔位符三種邊界，按方言手工掃描
 *
 * @author 芋道原始碼
 */
public class AjSqlTemplate {

    /**
     * 構建 {@link ParameterMapping} 用的 MyBatis 配置：只用它的 TypeHandler 登入檔
     */
    private static final Configuration CONFIGURATION = new Configuration();

    /**
     * 佔位符的開頭
     */
    private static final String PLACEHOLDER_PREFIX = "${";
    /**
     * 佔位符的結尾
     */
    private static final char PLACEHOLDER_SUFFIX = '}';

    /**
     * 按數字繫結的取值：十進位制整數或小數，不認指數、十六進位制
     */
    private static final Pattern NUMBER_PATTERN = Pattern.compile("[+-]?[0-9]+(?:\\.[0-9]+)?");

    /**
     * 動態 SQL 的開關：第一行（前面可以有空白）只寫 --#dynamic，見類註解的 7
     */
    private static final Pattern DYNAMIC_HEADER = Pattern.compile("^\\s*--#dynamic[ \\t]*(?:\\r\\n|\\r|\\n|$)",
            Pattern.CASE_INSENSITIVE);
    /**
     * 動態 SQL 指令的開頭
     */
    private static final String DIRECTIVE_PREFIX = "--#";
    /**
     * --#if 引數名、--#elseif 引數名，引數名前可以寫 ! 表示沒有值
     */
    private static final Pattern IF_DIRECTIVE = Pattern.compile("(if|elseif)\\s+(!?)\\s*([^\\s!${}]+)", Pattern.CASE_INSENSITIVE);
    /**
     * --#for 變數名 in 引數名 [join 分隔符]：分隔符只能是逗號或關鍵字
     */
    private static final Pattern FOR_DIRECTIVE = Pattern.compile(
            "for\\s+([A-Za-z_][A-Za-z0-9_]*)\\s+in\\s+([^\\s!${}]+)(?:\\s+join\\s+(,|[A-Za-z]+(?:\\s+[A-Za-z]+)*))?",
            Pattern.CASE_INSENSITIVE);
    /**
     * 指令：if
     */
    private static final String DIRECTIVE_IF = "if";
    /**
     * 指令：elseif
     */
    private static final String DIRECTIVE_ELSEIF = "elseif";
    /**
     * 指令：else
     */
    private static final String DIRECTIVE_ELSE = "else";
    /**
     * 指令：end
     */
    private static final String DIRECTIVE_END = "end";
    /**
     * 指令：for
     */
    private static final String DIRECTIVE_FOR = "for";
    /**
     * 動態 SQL 裡待定的 in 列表在 SQL 中的標記，見 {@link #resolveInLists()}；範本、SQL 片段裡不能有這個字元
     */
    private static final char IN_LIST_MARK = '\0';

    /**
     * 是否 MySQL 系（MySQL、MariaDB）：雙引號是字串、反斜槓是轉義符、# 開始註解
     */
    private final boolean mysql;
    /**
     * 是否 PostgreSQL 系：字串字面量換成的繫結值按未指定型別傳給驅動
     */
    private final boolean postgresql;
    /**
     * 是否 SQL Server（微軟碟機動、jTDS）：單獨的 CR 也結束 -- 行註解（MySQL 等仍只認 LF）
     */
    private final boolean sqlServer;
    /**
     * 引數值，驗證指令碼的替換值已寫入
     */
    private final Map<String, Object> values;
    /**
     * 片段裡使用的引數值：SQL 片段引數取驗證前的原始值
     */
    private final Map<String, Object> fragmentValues;
    /**
     * SQL 片段引數的引數名，見類註解的 3
     */
    private final Set<String> fragmentNames;
    /**
     * 服務端引數（登入使用者變數）的引數名：引號外原樣繫結，見類註解的 2；字串只由它一個佔位符組成且值為 null 時寫成 NULL，見類註解的 1
     */
    private final Set<String> serverNames;
    /**
     * MyBatis 動態標籤展開生成的內部佔位符的值，見類註解的 8：與 {@link #values} 分開存放，只在 SQL 範本本身的佔位符處取用
     */
    private final Map<String, Object> internalValues;
    /**
     * 按服務端引數原樣繫結的內部佔位符，見 {@link #internalValues}
     */
    private final Set<String> internalServerNames;
    /**
     * 是否動態 SQL：範本第一行寫了 --#dynamic，見類註解的 7
     */
    private final boolean dynamic;
    /**
     * 動態 SQL 正在執行的迴圈：變數名 → 目前項
     */
    private final Map<String, LoopItem> loopItems = new HashMap<>();
    /**
     * 動態 SQL 正在解析不保留的內容（不成立的分支、空列表的迴圈體）：只檢查結構，迴圈只解析一遍，引號外的佔位符不取值
     */
    private boolean discarding;

    /**
     * 已生成的 SQL
     */
    private final StringBuilder sql = new StringBuilder();
    /**
     * 繫結值；字串字面量換成的繫結值用 {@link StringLiteral} 標記
     */
    private final List<Object> args = new ArrayList<>();

    private AjSqlTemplate(String jdbcUrl, Map<String, Object> values, Map<String, Object> rawValues, Set<String> fragmentNames,
                          Set<String> serverNames, boolean dynamic, Map<String, Object> internalValues,
                          Set<String> internalServerNames) {
        this.dynamic = dynamic;
        this.mysql = isMysql(jdbcUrl);
        this.postgresql = isPostgresql(jdbcUrl);
        this.sqlServer = isSqlServer(jdbcUrl);
        this.values = values == null ? Collections.emptyMap() : values;
        this.fragmentNames = fragmentNames == null ? Collections.emptySet() : fragmentNames;
        this.serverNames = serverNames == null ? Collections.emptySet() : serverNames;
        this.internalValues = internalValues;
        this.internalServerNames = internalServerNames;
        this.fragmentValues = new HashMap<>(this.values);
        for (String name : this.fragmentNames) {
            this.fragmentValues.put(name, rawValues == null ? null : rawValues.get(name));
        }
    }

    /**
     * 解析 SQL 範本
     *
     * @param template      SQL 範本，含 ${引數名}
     * @param jdbcUrl       JDBC URL，用於判斷方言：MySQL 系、PostgreSQL 系
     * @param values        引數值，驗證指令碼的替換值已寫入；可為 null
     * @param rawValues     驗證前的引數原始值，SQL 片段裡的佔位符使用；可為 null
     * @param fragmentNames SQL 片段引數的引數名（型別宣告為 sql 且值由驗證指令碼返回）；可為 null
     * @return 繫結引數後的 SQL
     */
    public static BoundSql parse(String template, String jdbcUrl, Map<String, Object> values,
                                 Map<String, Object> rawValues, Set<String> fragmentNames) {
        return parse(template, jdbcUrl, values, rawValues, fragmentNames, null);
    }

    /**
     * 解析 SQL 範本
     *
     * @param serverNames 服務端引數（登入使用者變數）的引數名：引號外原樣繫結；字串只由它一個佔位符組成且值為 null 時寫成 NULL；可為 null
     * @see #parse(String, String, Map, Map, Set)
     */
    public static BoundSql parse(String template, String jdbcUrl, Map<String, Object> values,
                                 Map<String, Object> rawValues, Set<String> fragmentNames, Set<String> serverNames) {
        // JDBC URL 在入口去一次首尾空白，之後 MySQL、PostgreSQL、SQL Server 等方言判斷都讀這個值
        String url = StrUtil.trim(jdbcUrl);
        // 含 MyBatis 動態標籤、#{引數} 時先展開（見類註解的 8），得到只含 ${佔位符} 的 SQL 和內部佔位符的值；否則原樣
        String text = StrUtil.nullToEmpty(template);
        Map<String, Object> internalValues = Collections.emptyMap();
        Set<String> internalServerNames = Collections.emptySet();
        if (AjSqlXmlTemplate.isXmlTemplate(text, url)) {
            AjSqlXmlTemplate.Result xml = AjSqlXmlTemplate.expand(text, url, values, serverNames);
            text = xml.getSql();
            internalValues = xml.getInternalValues();
            internalServerNames = xml.getInternalServerNames();
        }
        // 第一行是 --#dynamic 時按動態 SQL 解析，從它的下一行開始；否則同原來整段解析
        Matcher header = DYNAMIC_HEADER.matcher(text);
        boolean dynamic = header.lookingAt();
        if (dynamic && text.indexOf(IN_LIST_MARK) >= 0) { // 標記字元用於待定的 in 列表，見 resolveInLists
            throw exception(AJ_DATA_SET_SQL_TEMPLATE_INVALID, "動態 SQL 裡不能有 NUL 字元");
        }
        AjSqlTemplate parser = new AjSqlTemplate(url, values, rawValues, fragmentNames, serverNames, dynamic,
                internalValues, internalServerNames);
        Directive unmatched = parser.append(text, dynamic ? header.end() : 0, true);
        if (unmatched != null) { // 頂層出現 --#elseif、--#else、--#end：前面沒有對應的 --#if、--#for
            throw exception(AJ_DATA_SET_SQL_DYNAMIC_INVALID, DIRECTIVE_PREFIX + unmatched.keyword + " 前面沒有對應的 --#if 或 --#for");
        }
        parser.resolveInLists();
        return parser.build(parser.sql.toString());
    }

    /**
     * 是否 MySQL 系（MySQL、MariaDB）的 JDBC URL：雙引號是字串、反斜槓是轉義符、# 開始註解
     */
    static boolean isMysql(String jdbcUrl) {
        return StrUtil.startWithAnyIgnoreCase(jdbcUrl, "jdbc:mysql:", "jdbc:mariadb:");
    }

    /**
     * 是否 PostgreSQL 系（PostgreSQL、openGauss、人大金倉、瀚高、GaussDB 原生驅動）的 JDBC URL，見類註解的 6
     */
    static boolean isPostgresql(String jdbcUrl) {
        return StrUtil.startWithAnyIgnoreCase(jdbcUrl, "jdbc:postgresql:", "jdbc:opengauss:", "jdbc:kingbase8:",
                "jdbc:highgo:", "jdbc:gaussdb:");
    }

    /**
     * 是否 SQL Server（微軟碟機動、jTDS）的 JDBC URL：單獨的 CR 也結束 -- 行註解
     */
    static boolean isSqlServer(String jdbcUrl) {
        return StrUtil.startWithAnyIgnoreCase(jdbcUrl, "jdbc:sqlserver:", "jdbc:jtds:sqlserver:");
    }

    /**
     * 從 start 開始的字串、帶引號的識別符號或註解的結束位置，供 {@link AjSqlXmlTemplate} 區分 SQL 可執行結構與其中的文字。
     * 邊界同 {@link #append}：單引號字串（兩個引號轉義一個；MySQL 系、PostgreSQL 系的 E'…' 另認反斜槓轉義；
     * 裡面的 ${…} 整體跳過，同 appendString）、
     * MySQL 系的雙引號字串、其他資料庫的雙引號識別符號、反引號識別符號、-- 行註解（SQL Server 單獨的 CR 也結束）、
     * MySQL 系的 # 註解、塊註解。另認 SQL Server 的 [識別符號]（]] 轉義一個 ]），PostgreSQL 系的美元引用 $$…$$、$tag$…$tag$
     * （同動態 SQL 的 {@link #dollarTag}；這裡的繫結只在動態 SQL 裡區分美元引用，其餘兩種只在識別動態標籤時跳過）
     *
     * @return 結束後的位置（沒有閉合時為末尾）；start 處不是字串、識別符號、註解時返回 -1
     */
    static int skipQuotedOrComment(String text, int start, boolean mysql, boolean sqlServer, boolean postgresql) {
        char c = text.charAt(start);
        if (c == '$' && postgresql) {
            String tag = dollarTag(text, start);
            if (tag != null) {
                return dollarQuotedEnd(text, start, tag);
            }
        }
        if (c == '\'' || (c == '"' && mysql)) {
            return stringEnd(text, start, mysql || isEscapeString(text, start, postgresql));
        }
        if (c == '"' || c == '`') {
            return identifierEnd(text, start, c);
        }
        if (c == '[' && sqlServer) {
            return identifierEnd(text, start, ']');
        }
        if (c == '-' && text.startsWith("--", start)) {
            return sqlServer ? lineCommentEnd(text, start) : commentEnd(text, start, "\n", 1);
        }
        if (c == '#' && mysql) {
            return commentEnd(text, start, "\n", 1);
        }
        if (c == '/' && text.startsWith("/*", start)) {
            return commentEnd(text, start, "*/", 2);
        }
        return -1;
    }

    /**
     * 字串的結束位置，同 {@link #appendString} 的掃描：兩個引號轉義一個，${…} 整體跳過；沒有閉合時為末尾
     *
     * @param backslash 反斜槓是否轉義下一個字元：MySQL 系的字串、PostgreSQL 系的 E'…'（見 {@link #isEscapeString}）
     */
    private static int stringEnd(String text, int start, boolean backslash) {
        char quote = text.charAt(start);
        int i = start + 1;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == quote) {
                if (i + 1 < text.length() && text.charAt(i + 1) == quote) {
                    i += 2;
                    continue;
                }
                return i + 1;
            }
            if (c == '\\' && backslash && i + 1 < text.length()) {
                i += 2;
                continue;
            }
            if (text.startsWith(PLACEHOLDER_PREFIX, i)) {
                int end = text.indexOf(PLACEHOLDER_SUFFIX, i + PLACEHOLDER_PREFIX.length());
                if (end >= 0) {
                    i = end + 1;
                    continue;
                }
            }
            i++;
        }
        return text.length();
    }

    /**
     * 帶引號的識別符號的結束位置：到結束引號（含）為止，兩個結束引號轉義一個（如 "a""b"、[a]]b]）；沒有時為末尾
     */
    private static int identifierEnd(String text, int start, char closeQuote) {
        int i = start + 1;
        while (true) {
            int end = text.indexOf(closeQuote, i);
            if (end < 0) {
                return text.length();
            }
            if (end + 1 < text.length() && text.charAt(end + 1) == closeQuote) {
                i = end + 2;
                continue;
            }
            return end + 1;
        }
    }

    /**
     * 註解的結束位置：到結束標記（含）為止，沒有時為末尾
     */
    private static int commentEnd(String text, int start, String endMark, int startLength) {
        int end = text.indexOf(endMark, start + startLength);
        return end < 0 ? text.length() : end + endMark.length();
    }

    /**
     * SQL Server 的 -- 行註解的結束位置：到 CR 或 LF（含）為止，沒有換行時為末尾
     */
    private static int lineCommentEnd(String text, int start) {
        int stop = start + 2;
        while (stop < text.length() && text.charAt(stop) != '\r' && text.charAt(stop) != '\n') {
            stop++;
        }
        return Math.min(stop + 1, text.length());
    }

    /**
     * 在繫結好的 SQL 前後加上固定文字，引數不變；用於分頁的 count 子查詢、limit
     */
    public static BoundSql wrap(BoundSql boundSql, String prefix, String suffix) {
        return replaceSql(boundSql, prefix + boundSql.getSql() + suffix);
    }

    /**
     * 換成另一段 SQL 文字，繫結值不變；呼叫方保證新文字里 ? 的個數、先後與原來一致
     * （只刪改原文中不含 ? 的部分、加固定文字，如 SQL Server 分頁去掉末尾分號、在 CTE 與主查詢之間插入 count）
     */
    public static BoundSql replaceSql(BoundSql boundSql, String sql) {
        return new BoundSql(CONFIGURATION, sql, boundSql.getParameterMappings(), boundSql.getParameterObject());
    }

    /**
     * 按宿主 MyBatis Plus 的分頁方言給繫結好的 SQL 加分頁：偏移量、條數作為繫結值追加在原有繫結值之後，
     * 兩者的先後由方言決定（如 PostgreSQL 的 LIMIT ? OFFSET ? 先條數、Oracle 12c 的 OFFSET ? ROWS FETCH NEXT ? ROWS ONLY 先偏移量）
     *
     * @param boundSql 繫結好的 SQL
     * @param dialect  分頁方言
     * @param offset   跳過的行數
     * @param limit    每頁條數
     * @return 分頁後的 SQL
     */
    @SuppressWarnings("unchecked")
    public static BoundSql paginate(BoundSql boundSql, IDialect dialect, long offset, long limit) {
        // 換行隔開：語句末尾若是行註解，不會吞掉方言追加的分頁子句
        DialectModel model = dialect.buildPaginationSql(boundSql.getSql() + "\n", offset, limit);
        List<ParameterMapping> mappings = new ArrayList<>(boundSql.getParameterMappings());
        Map<String, Object> parameter = new HashMap<>((Map<String, Object>) boundSql.getParameterObject());
        model.consumers(mappings, CONFIGURATION, parameter);
        return new BoundSql(CONFIGURATION, model.getDialectSql(), mappings, parameter);
    }

    /**
     * 按順序取出繫結值，用於日誌、測試
     */
    @SuppressWarnings("unchecked")
    public static List<Object> getArgs(BoundSql boundSql) {
        Map<String, Object> parameter = (Map<String, Object>) boundSql.getParameterObject();
        List<Object> list = new ArrayList<>(boundSql.getParameterMappings().size());
        for (ParameterMapping mapping : boundSql.getParameterMappings()) {
            list.add(parameter.get(mapping.getProperty()));
        }
        return list;
    }

    /**
     * 把繫結值設定到 PreparedStatement，按 {@link ParameterMapping} 的 TypeHandler 設定；
     * JdbcType 為 OTHER 的字串（PostgreSQL 系的字串字面量）按未指定型別設定
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void bind(PreparedStatement statement, BoundSql boundSql) throws SQLException {
        Map<String, Object> parameter = (Map<String, Object>) boundSql.getParameterObject();
        List<ParameterMapping> mappings = boundSql.getParameterMappings();
        for (int i = 0; i < mappings.size(); i++) {
            ParameterMapping mapping = mappings.get(i);
            Object value = parameter.get(mapping.getProperty());
            if (mapping.getJdbcType() == JdbcType.OTHER && value instanceof String) {
                statement.setObject(i + 1, value, Types.OTHER);
                continue;
            }
            try {
                ((org.apache.ibatis.type.TypeHandler) mapping.getTypeHandler()).setParameter(statement, i + 1,
                        value, mapping.getJdbcType());
            } catch (RuntimeException ex) { // TypeHandler 把 SQLException 包成 TypeException，還原成 SQLException 交給呼叫方統一處理
                Throwable cause = ex.getCause();
                if (cause instanceof SQLException) {
                    throw (SQLException) cause;
                }
                throw new SQLException("第 " + (i + 1) + " 個引數繫結失敗", ex);
            }
        }
    }

    /**
     * 按 {@link #args} 構建 BoundSql：引數名 p1、p2…，按值的型別取 TypeHandler；PostgreSQL 系的字串字面量標記為 OTHER
     */
    private BoundSql build(String text) {
        List<ParameterMapping> mappings = new ArrayList<>(args.size());
        Map<String, Object> parameter = new HashMap<>();
        for (int i = 0; i < args.size(); i++) {
            String property = "p" + (i + 1);
            Object value = args.get(i);
            boolean literal = value instanceof StringLiteral;
            if (literal) {
                value = ((StringLiteral) value).value;
            }
            ParameterMapping.Builder builder = new ParameterMapping.Builder(CONFIGURATION, property, value.getClass());
            if (literal && postgresql) {
                builder.jdbcType(JdbcType.OTHER);
            }
            mappings.add(builder.build());
            parameter.put(property, value);
        }
        return new BoundSql(CONFIGURATION, text, mappings, parameter);
    }

    // ========== 解析 ==========

    /**
     * 解析一段 SQL，結果追加到 {@link #sql}、{@link #args}
     *
     * @param text     SQL 範本或 SQL 片段
     * @param start    開始解析的位置
     * @param topLevel 是否 SQL 範本本身：SQL 片段裡的佔位符不再按片段展開，--# 也不是指令
     * @return 動態 SQL 遇到的 --#elseif、--#else、--#end，交給所在的 --#if、--#for 處理；解析到末尾時為 null
     */
    private Directive append(String text, int start, boolean topLevel) {
        int i = start;
        int length = text.length();
        while (i < length) {
            char c = text.charAt(i);
            if (c == '\'' || (c == '"' && mysql)) { // 字串
                i = appendString(text, i, topLevel);
            } else if (c == '"' || c == '`') { // 識別符號
                i = appendIdentifier(text, i);
            } else if (c == '$' && dynamic && topLevel && postgresql && dollarTag(text, i) != null) { // 美元引用，見類註解的 7
                i = appendDollarQuoted(text, i, dollarTag(text, i));
            } else if (c == '-' && dynamic && topLevel && text.startsWith(DIRECTIVE_PREFIX, i)) { // 動態 SQL 指令，見類註解的 7
                Directive directive = readDirective(text, i);
                if (directive.isBranchEnd()) {
                    return directive;
                }
                i = DIRECTIVE_IF.equals(directive.keyword) ? appendIf(text, directive) : appendFor(text, directive);
            } else if (c == '-' && text.startsWith("--", i) && sqlServer) { // 註解：原樣保留
                i = appendLineComment(text, i);
            } else if ((c == '-' && text.startsWith("--", i)) || (c == '#' && mysql)) {
                i = appendComment(text, i, "\n", 1);
            } else if (c == '/' && text.startsWith("/*", i)) {
                i = appendComment(text, i, "*/", 2);
            } else if (text.startsWith(PLACEHOLDER_PREFIX, i)) { // 引號外的佔位符
                int end = placeholderEnd(text, i);
                String name = text.substring(i + 2, end);
                appendBare(name, topLevel, text, end + 1);
                i = end + 1;
            } else {
                sql.append(c);
                i++;
            }
        }
        return null;
    }

    // ========== 動態 SQL ==========

    /**
     * PostgreSQL 系的美元引用開始標記 $tag$（tag 可為空，同不加引號的識別符號，不能以數字開頭）；不是時為 null。
     * 前面緊挨著識別符號的字元（如 a$b$）、$1（位置引數）、${（佔位符）都不是
     *
     * @param start $ 的位置
     */
    private static String dollarTag(String text, int start) {
        if (start > 0 && isIdentifierChar(text.charAt(start - 1))) {
            return null;
        }
        int i = start + 1;
        while (i < text.length() && (Character.isLetter(text.charAt(i)) || text.charAt(i) == '_'
                || (i > start + 1 && Character.isDigit(text.charAt(i))))) {
            i++;
        }
        return i < text.length() && text.charAt(i) == '$' ? text.substring(start, i + 1) : null;
    }

    /**
     * 美元引用：到同樣的結束標記（含）為止原樣追加，裡面的引號、註解、--# 都只是文字；沒有結束標記時追加到末尾，交給資料庫報錯。
     * 裡面不能寫佔位符：驅動不會把美元引用裡的 ? 當作引數，繫結不上
     *
     * @return 美元引用結束後的位置
     */
    private int appendDollarQuoted(String text, int start, String tag) {
        int stop = dollarQuotedEnd(text, start, tag);
        String quoted = text.substring(start, stop);
        if (quoted.contains(PLACEHOLDER_PREFIX)) {
            throw exception(AJ_DATA_SET_SQL_TEMPLATE_INVALID, "美元引用 " + tag + " 裡的引數不能繫結，請寫在美元引用之外");
        }
        sql.append(quoted);
        return stop;
    }

    /**
     * 美元引用的結束位置：到同樣的結束標記（含）為止，沒有時為末尾
     */
    private static int dollarQuotedEnd(String text, int start, String tag) {
        int end = text.indexOf(tag, start + tag.length());
        return end < 0 ? text.length() : end + tag.length();
    }

    /**
     * 讀取一條指令：從 --# 到行尾。指令獨佔一行時，已追加的縮排去掉，指令後的換行一併跳過，執行的 SQL 不留空行；
     * 與 SQL 寫在同一行時（如 and a = 1 --#end）只去掉指令本身
     *
     * @param start --# 的位置
     */
    private Directive readDirective(String text, int start) {
        // 1. 指令到行尾為止
        int end = start;
        while (end < text.length() && text.charAt(end) != '\r' && text.charAt(end) != '\n') {
            end++;
        }
        String body = text.substring(start + DIRECTIVE_PREFIX.length(), end).trim();
        // 2. 獨佔一行：去掉縮排、跳過換行
        int lineStart = sql.length();
        while (lineStart > 0 && (sql.charAt(lineStart - 1) == ' ' || sql.charAt(lineStart - 1) == '\t')) {
            lineStart--;
        }
        if (lineStart == 0 || sql.charAt(lineStart - 1) == '\n' || sql.charAt(lineStart - 1) == '\r') {
            sql.setLength(lineStart);
            if (text.startsWith("\r\n", end)) {
                end += 2;
            } else if (end < text.length()) {
                end++;
            }
        }
        // 3. 解析指令
        Matcher matcher = IF_DIRECTIVE.matcher(body);
        if (matcher.matches()) {
            return new Directive(matcher.group(1).toLowerCase(Locale.ROOT), matcher.group(3), !matcher.group(2).isEmpty(),
                    null, null, end);
        }
        matcher = FOR_DIRECTIVE.matcher(body);
        if (matcher.matches()) {
            String join = matcher.group(3) == null ? null : matcher.group(3).replaceAll("\\s+", " ");
            return new Directive(DIRECTIVE_FOR, matcher.group(2), false, matcher.group(1), join, end);
        }
        if (DIRECTIVE_ELSE.equalsIgnoreCase(body) || DIRECTIVE_END.equalsIgnoreCase(body)) {
            return new Directive(body.toLowerCase(Locale.ROOT), null, false, null, null, end);
        }
        throw exception(AJ_DATA_SET_SQL_DYNAMIC_INVALID, "無法識別 " + DIRECTIVE_PREFIX + body
                + "，支援 --#if、--#elseif、--#else、--#end、--#for 變數名 in 引數名 [join 分隔符]");
    }

    /**
     * --#if：依次判斷 --#if、--#elseif，保留第一個成立的分支，都不成立時保留 --#else。
     * 每個分支都解析一遍，不成立的分支解析後丟棄，見類註解的 7
     *
     * @param directive --#if 指令
     * @return 對應的 --#end 之後的位置
     */
    private int appendIf(String text, Directive directive) {
        boolean matched = false;
        Directive branch = directive;
        while (true) {
            // 1. 解析分支，直到下一個 --#elseif、--#else、--#end
            // 所在的內容不保留時（外層分支不成立、空列表的迴圈體）不判斷條件，只檢查結構
            boolean active = !discarding && !matched && (DIRECTIVE_ELSE.equals(branch.keyword)
                    || hasValue(valueOf(branch.name, true)) != branch.negate);
            int sqlMark = sql.length();
            int argMark = args.size();
            boolean outerDiscarding = discarding;
            discarding = outerDiscarding || !active;
            Directive next = append(text, branch.end, true);
            discarding = outerDiscarding;
            if (next == null) {
                throw exception(AJ_DATA_SET_SQL_DYNAMIC_INVALID, "--#if " + directive.name + " 沒有對應的 --#end");
            }
            // 2. 不成立的分支丟棄
            if (!active) {
                truncate(sqlMark, argMark);
            }
            matched |= active;
            // 3. 下一個分支
            if (DIRECTIVE_END.equals(next.keyword)) {
                return next.end;
            }
            if (DIRECTIVE_ELSE.equals(branch.keyword)) {
                throw exception(AJ_DATA_SET_SQL_DYNAMIC_INVALID, "--#else 之後只能是 --#end");
            }
            branch = next;
        }
    }

    /**
     * --#for：按列表的每一項重複解析迴圈體，兩次之間寫入分隔符；列表為空、或迴圈本身在不保留的內容裡時，
     * 只解析一遍（找到 --#end、檢查結構），結果丟棄，見類註解的 7
     *
     * @param directive --#for 指令
     * @return 對應的 --#end 之後的位置
     */
    private int appendFor(String text, Directive directive) {
        boolean server = isServerName(directive.name, true);
        List<Object> items = discarding ? Collections.emptyList() : toLoopItems(valueOf(directive.name, true), server);
        LoopItem outer = loopItems.get(directive.var); // 巢狀迴圈用了同名變數：結束後還原
        boolean outerDiscarding = discarding;
        discarding = outerDiscarding || items.isEmpty();
        int end = directive.end;
        boolean written = false; // 是否已寫入過非空的迴圈體：之後的迴圈體前面要加分隔符
        for (int i = 0; i < Math.max(items.size(), 1); i++) {
            // 1. 解析迴圈體，直到 --#end
            int sqlMark = sql.length();
            int argMark = args.size();
            loopItems.put(directive.var, new LoopItem(items.isEmpty() ? null : items.get(i), server));
            Directive next = append(text, directive.end, true);
            if (next == null || !DIRECTIVE_END.equals(next.keyword)) {
                throw exception(AJ_DATA_SET_SQL_DYNAMIC_INVALID, "--#for " + directive.var + " 需要以 --#end 結束"
                        + (next == null ? "" : "，迴圈體裡不能直接寫 --#" + next.keyword));
            }
            end = next.end;
            // 2. 列表為空：解析結果丟棄
            if (items.isEmpty()) {
                truncate(sqlMark, argMark);
                continue;
            }
            // 3. 有分隔符時：只有空白的迴圈體（如裡面的 --#if 不成立）跳過；之後的迴圈體把行首縮排換成分隔符
            if (directive.join == null) {
                continue;
            }
            int contentStart = sqlMark;
            while (contentStart < sql.length() && Character.isWhitespace(sql.charAt(contentStart))) {
                contentStart++;
            }
            if (contentStart == sql.length()) {
                truncate(sqlMark, argMark);
                continue;
            }
            if (written) {
                sql.replace(sqlMark, contentStart, " " + directive.join + " ");
            }
            written = true;
        }
        discarding = outerDiscarding;
        if (outer != null) {
            loopItems.put(directive.var, outer);
        } else {
            loopItems.remove(directive.var);
        }
        return end;
    }

    /**
     * 丟棄標記之後追加的 SQL 和繫結值
     */
    private void truncate(int sqlMark, int argMark) {
        sql.setLength(sqlMark);
        args.subList(argMark, args.size()).clear();
    }

    /**
     * 佔位符、指令裡的名稱對應的值：SQL 範本裡迴圈變數優先，其次是引數值；SQL 片段裡取片段使用的引數值
     */
    private Object valueOf(String name, boolean topLevel) {
        if (!topLevel) {
            return fragmentValues.get(name);
        }
        LoopItem item = loopItems.get(name);
        return item != null ? item.value : values.get(name);
    }

    /**
     * 是否按服務端引數繫結：迴圈變數取所迴圈列表的引數，其餘按 {@link #serverNames}
     */
    private boolean isServerName(String name, boolean topLevel) {
        LoopItem item = topLevel ? loopItems.get(name) : null;
        return item != null ? item.server : serverNames.contains(name);
    }

    /**
     * 是否 MyBatis 動態標籤展開生成的內部佔位符（見類註解的 8）：只認 SQL 範本本身，SQL 片段裡同名的佔位符仍是呼叫方引數
     */
    private boolean isInternalName(String name, boolean topLevel) {
        return topLevel && internalValues.containsKey(name);
    }

    /**
     * 佔位符的值：內部佔位符取 {@link #internalValues}，其餘同 {@link #valueOf}
     */
    private Object placeholderValue(String name, boolean topLevel) {
        return isInternalName(name, topLevel) ? internalValues.get(name) : valueOf(name, topLevel);
    }

    /**
     * 佔位符是否按服務端引數繫結：內部佔位符按 {@link #internalServerNames}，其餘同 {@link #isServerName}
     */
    private boolean isServerPlaceholder(String name, boolean topLevel) {
        return isInternalName(name, topLevel) ? internalServerNames.contains(name) : isServerName(name, topLevel);
    }

    /**
     * 是否有值：不為 null、不是空白字串、不是空集合或空陣列；0、false 算有值。
     * 迴圈項是帶引號的字串（{@link StringLiteral}）時按引號裡的內容判斷，'' 沒有值
     */
    private static boolean hasValue(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof CharSequence || value instanceof StringLiteral) {
            return StrUtil.isNotBlank(value.toString());
        }
        if (value instanceof Collection) {
            return !((Collection<?>) value).isEmpty();
        }
        if (ArrayUtil.isArray(value)) {
            return ArrayUtil.length(value) > 0;
        }
        return true;
    }

    /**
     * 迴圈的列表：沒有值時為空；集合、陣列按元素；字串按 {@link #splitList} 拆分（服務端引數不拆分）；其他單個值為一項
     */
    private static List<Object> toLoopItems(Object value, boolean server) {
        if (!hasValue(value)) {
            return Collections.emptyList();
        }
        if (value instanceof Collection) {
            return new ArrayList<>((Collection<?>) value);
        }
        if (ArrayUtil.isArray(value)) {
            return Arrays.asList(ArrayUtil.wrap(value));
        }
        if (value instanceof CharSequence && !server) {
            return splitList(value.toString());
        }
        return Collections.singletonList(value);
    }

    /**
     * 逗號分隔的字串拆成列表（同源文字替換的列表寫法），in (${ids}) 與 --#for 共用：元素去掉首尾空白；
     * 兩側帶單引號的元素是字串字面量（{@link StringLiteral}），去掉引號、兩個單引號還原成一個，按字串繫結（'007' 保留前導零）；
     * 其餘元素是原樣的字串，由使用的位置決定怎麼繫結（引號外數字串按數字）
     */
    private static List<Object> splitList(String text) {
        List<Object> items = new ArrayList<>();
        for (String item : StrUtil.split(text, ',')) {
            item = item.trim();
            if (item.length() >= 2 && item.startsWith("'") && item.endsWith("'")) {
                items.add(new StringLiteral(item.substring(1, item.length() - 1).replace("''", "'")));
            } else {
                items.add(item);
            }
        }
        return items;
    }

    /**
     * 確定動態 SQL 裡待定的 in 列表（見 {@link #appendBare} 的 3）：in ( 與 ${ids} 之間、或 ${ids} 與 ) 之間有指令時，
     * 解析到佔位符時還不知道它是不是 in 括號裡的唯一元素，先寫入標記 {@link #IN_LIST_MARK}；整段解析完後按最終的 SQL 判斷，
     * 標記後緊跟右括號時同 in 列表按逗號拆成多個值，否則同單個值。標記與繫結值同時寫入、同時丟棄，先後一一對應
     */
    private void resolveInLists() {
        if (!dynamic) {
            return;
        }
        // 一遍拼出替換後的 SQL：標記之後的判斷看原 SQL，後面尚未替換的標記同原來仍是標記字元
        List<Object> resolved = new ArrayList<>(args.size());
        StringBuilder result = null;
        int from = 0;
        for (Object arg : args) {
            if (!(arg instanceof InListCandidate)) {
                resolved.add(arg);
                continue;
            }
            InListCandidate candidate = (InListCandidate) arg;
            int mark = sql.indexOf(String.valueOf(IN_LIST_MARK), from);
            boolean inList = isInListSuffix(sql, mark + 1);
            if (result == null) {
                result = new StringBuilder(sql.length());
            }
            result.append(sql, from, mark)
                    .append(listText(inList ? candidate.items : Collections.singletonList(candidate.value), resolved));
            from = mark + 1;
        }
        if (result != null) {
            result.append(sql, from, sql.length());
            sql.setLength(0);
            sql.append(result);
        }
        args.clear();
        args.addAll(resolved);
    }

    /**
     * 動態 SQL 指令，見類註解的 7
     */
    private static final class Directive {

        /**
         * 指令：if、elseif、else、end、for
         */
        private final String keyword;
        /**
         * if、elseif 判斷的名稱；for 迴圈的列表引數名
         */
        private final String name;
        /**
         * if、elseif 是否寫了 !：沒有值時成立
         */
        private final boolean negate;
        /**
         * for 的迴圈變數名
         */
        private final String var;
        /**
         * for 的分隔符，沒有時為 null
         */
        private final String join;
        /**
         * 指令之後的位置：指令獨佔一行時含換行
         */
        private final int end;

        private Directive(String keyword, String name, boolean negate, String var, String join, int end) {
            this.keyword = keyword;
            this.name = name;
            this.negate = negate;
            this.var = var;
            this.join = join;
            this.end = end;
        }

        /**
         * 是否結束目前分支或迴圈體：elseif、else、end
         */
        private boolean isBranchEnd() {
            return DIRECTIVE_ELSEIF.equals(keyword) || DIRECTIVE_ELSE.equals(keyword) || DIRECTIVE_END.equals(keyword);
        }

    }

    /**
     * 迴圈的目前項
     */
    private static final class LoopItem {

        /**
         * 目前項的值
         */
        private final Object value;
        /**
         * 所迴圈的列表是否服務端引數：是時目前項按服務端引數繫結
         */
        private final boolean server;

        private LoopItem(Object value, boolean server) {
            this.value = value;
            this.server = server;
        }

    }

    /**
     * SQL Server 的 -- 行註解：原樣追加到 CR 或 LF（含）為止，單獨的 CR 也結束行註解（同 SQL Server、Druid）；
     * CRLF 的 LF 隨後按普通字元追加。沒有換行時追加到末尾。其他方言（如 MySQL 把單獨的 CR 仍當作註解內容）只認 LF
     *
     * @return 註解結束後的位置
     */
    private int appendLineComment(String text, int start) {
        int stop = lineCommentEnd(text, start);
        sql.append(text, start, stop);
        return stop;
    }

    /**
     * 註解：原樣追加到結束標記（含）為止；沒有結束標記時追加到末尾
     *
     * @param startLength 開始標記的長度，從它之後查詢結束標記
     * @return 註解結束後的位置
     */
    private int appendComment(String text, int start, String endMark, int startLength) {
        int stop = commentEnd(text, start, endMark, startLength);
        sql.append(text, start, stop);
        return stop;
    }

    /**
     * 佔位符的結束位置，即 } 的下標；沒有閉合時同源報引數替換不完整
     */
    private static int placeholderEnd(String text, int start) {
        int end = text.indexOf(PLACEHOLDER_SUFFIX, start + PLACEHOLDER_PREFIX.length());
        if (end < 0) {
            throw exception(AJ_DATA_SET_PARAM_INCOMPLETE);
        }
        String name = text.substring(start + PLACEHOLDER_PREFIX.length(), end);
        if (name.contains(PLACEHOLDER_PREFIX)) { // 巢狀佔位符
            throw exception(AJ_DATA_SET_PARAM_INCOMPLETE);
        }
        return end;
    }

    /**
     * 字串：不含佔位符時原樣追加；含佔位符時整個字串換成一個 ?，繫結替換後的內容
     *
     * @return 字串結束後的位置
     */
    private int appendString(String text, int start, boolean topLevel) {
        char quote = text.charAt(start);
        // PostgreSQL 系的 E'…'：反斜槓轉義下一個字元，同 MySQL 系的字串
        boolean escapeString = isEscapeString(text, start, postgresql);
        boolean backslash = mysql || escapeString;
        StringBuilder content = new StringBuilder();
        boolean hasPlaceholder = false;
        boolean backslashEscape = false;
        // 字串只由一個佔位符組成時，它的引數名：出現其他文字或第二個佔位符時 otherText 為 true
        String soleName = null;
        boolean otherText = false;
        int i = start + 1;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == quote) {
                if (i + 1 < text.length() && text.charAt(i + 1) == quote) { // 兩個引號轉義一個引號
                    content.append(quote);
                    otherText = true;
                    i += 2;
                    continue;
                }
                // 字串結束
                if (hasPlaceholder && backslashEscape) {
                    throw exception(AJ_DATA_SET_SQL_TEMPLATE_INVALID, escapeString ? "含引數的 E'…' 字串裡不能有反斜槓轉義"
                            : "含引數的字串裡不能有 \\% \\_ 以外的反斜槓轉義");
                }
                if (hasPlaceholder && !otherText && !discarding && isServerPlaceholder(soleName, topLevel)
                        && placeholderValue(soleName, topLevel) == null) {
                    // 服務端引數為 null：見類註解的 1。字串的字首一併換成 NULL，不留下 NNULL、ENULL；
                    // 與前後的關鍵字、列名之間補空格，如 then'${loginUsername}' 不寫成 thenNULL
                    if (isStringPrefix(text, start)) {
                        sql.setLength(sql.length() - 1);
                    }
                    if (sql.length() > 0 && isIdentifierChar(sql.charAt(sql.length() - 1))) {
                        sql.append(' ');
                    }
                    sql.append("NULL");
                    if (i + 1 < text.length() && isIdentifierChar(text.charAt(i + 1))) {
                        sql.append(' ');
                    }
                } else if (hasPlaceholder) {
                    if (escapeString) { // E'…' 的 E 字首一併去掉，不留下資料庫無法執行的 E?
                        sql.setLength(sql.length() - 1);
                    }
                    sql.append('?');
                    args.add(new StringLiteral(content.toString()));
                } else {
                    sql.append(text, start, i + 1);
                }
                return i + 1;
            }
            if (c == '\\' && backslash && i + 1 < text.length()) { // MySQL、PostgreSQL E'…' 的反斜槓轉義
                char next = text.charAt(i + 1);
                // \% \_ 在 MySQL 裡保留反斜槓，繫結值同樣保留；其餘轉義換成繫結值時含義會變，含引數時報錯。
                // E'…' 的任何反斜槓轉義都會被資料庫處理（E'\%' 是 %），含引數時都報錯
                backslashEscape |= escapeString || (next != '%' && next != '_');
                content.append(c).append(next);
                otherText = true;
                i += 2;
                continue;
            }
            if (text.startsWith(PLACEHOLDER_PREFIX, i)) {
                int end = placeholderEnd(text, i);
                String name = text.substring(i + 2, end);
                if (!discarding) { // 動態 SQL 不保留的內容：結果會丟棄，只檢查佔位符閉合，不取值
                    content.append(placeholderValue(name, topLevel)); // 同源：null 拼入 "null"
                }
                otherText |= hasPlaceholder; // 第二個佔位符
                soleName = name;
                hasPlaceholder = true;
                i = end + 1;
                continue;
            }
            content.append(c);
            otherText = true;
            i++;
        }
        // 沒有閉合的字串：不含佔位符時原樣交給資料庫報錯；含佔位符時無法確定字串範圍
        if (hasPlaceholder) {
            throw exception(AJ_DATA_SET_SQL_TEMPLATE_INVALID, "引號沒有閉合");
        }
        sql.append(text, start, text.length());
        return text.length();
    }

    /**
     * 字串前是否緊挨著字首：N'…'（國家字符集字串），PostgreSQL 系的 E'…'（跳脫字元串），大小寫均可；
     * 字首前面不能是識別符號的字元，如 THEN'…' 的 N 不是字首
     *
     * @param quoteIndex 字串開始的引號的下標
     */
    private boolean isStringPrefix(String text, int quoteIndex) {
        return hasStringPrefix(text, quoteIndex, 'N') || isEscapeString(text, quoteIndex, postgresql);
    }

    /**
     * 是否 PostgreSQL 系的跳脫字元串 E'…'（大小寫均可）：裡面的反斜槓轉義下一個字元（如 E'it\'s'），
     * 同 standard_conforming_strings 下 PostgreSQL 的詞法。字首前面不能是識別符號的字元，如 LIKE'C:\' 的 E 不是字首
     *
     * @param quoteIndex 字串開始的引號的下標
     */
    private static boolean isEscapeString(String text, int quoteIndex, boolean postgresql) {
        return postgresql && hasStringPrefix(text, quoteIndex, 'E');
    }

    /**
     * 單引號前是否緊挨著完整的字串字首 prefix（大小寫均可）：字首前面是開頭或不是識別符號的字元
     */
    private static boolean hasStringPrefix(String text, int quoteIndex, char prefix) {
        if (quoteIndex == 0 || text.charAt(quoteIndex) != '\''
                || Character.toUpperCase(text.charAt(quoteIndex - 1)) != prefix) {
            return false;
        }
        return quoteIndex == 1 || !isIdentifierChar(text.charAt(quoteIndex - 2));
    }

    private static boolean isIdentifierChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '$';
    }

    /**
     * 識別符號：原樣追加；含佔位符時報錯，識別符號位置不能繫結引數值
     */
    private int appendIdentifier(String text, int start) {
        int stop = identifierEnd(text, start, text.charAt(start));
        String identifier = text.substring(start, stop);
        if (identifier.contains(PLACEHOLDER_PREFIX)) {
            throw exception(AJ_DATA_SET_SQL_TEMPLATE_INVALID, "識別符號 " + identifier + " 裡的引數不能繫結，表名、列名不能由引數值決定");
        }
        sql.append(identifier);
        return stop;
    }

    /**
     * 引號外的佔位符：SQL 片段、列表或單個值，見類註解的 2、3
     *
     * @param text  佔位符所在的 SQL 範本或片段
     * @param after 佔位符之後的位置，用於判斷 in 列表；按位置判斷，不復制之後的文字（長 SQL 的每個佔位符都複製會重複分配）
     */
    private void appendBare(String name, boolean topLevel, String text, int after) {
        // 0. 動態 SQL 不保留的內容：結果會丟棄，不取值、不展開片段
        if (discarding) {
            return;
        }
        // 1. SQL 片段：作者宣告、指令碼返回的文字作為語句結構，片段裡的佔位符再按值繫結。
        // 迴圈變數、動態標籤的內部佔位符不是片段：即使與宣告為 sql 的引數同名，也只按值繫結
        boolean internal = isInternalName(name, topLevel);
        if (topLevel && !internal && !loopItems.containsKey(name) && fragmentNames.contains(name)) {
            Object fragment = values.get(name);
            String fragmentText = fragment == null ? "" : fragment.toString();
            if (dynamic && fragmentText.indexOf(IN_LIST_MARK) >= 0) { // 標記字元用於待定的 in 列表，見 resolveInLists
                throw exception(AJ_DATA_SET_SQL_TEMPLATE_INVALID, "SQL 片段裡不能有 NUL 字元");
            }
            append(fragmentText, 0, false);
            return;
        }
        Object value = placeholderValue(name, topLevel);
        // 服務端引數（登入使用者變數）原樣繫結，見類註解的 2；迴圈變數按所迴圈的列表
        boolean server = isServerPlaceholder(name, topLevel);
        // 2. 集合、陣列：展開成多個值
        if (value instanceof Collection || ArrayUtil.isArray(value)) {
            List<Object> items = new ArrayList<>();
            for (Object item : value instanceof Collection ? (Collection<?>) value : Arrays.asList(ArrayUtil.wrap(value))) {
                items.add(server ? toServerValue(item) : toBareValue(item));
            }
            appendList(items);
            return;
        }
        // 3. in (${ids}) 的唯一元素：字串按逗號拆分。動態 SQL 裡後面先遇到指令時待定，整段解析完再判斷，見 resolveInLists
        if (!server && value instanceof CharSequence && isInListPrefix(sql)) {
            List<Object> items = new ArrayList<>();
            for (Object item : splitList(value.toString())) {
                items.add(item instanceof StringLiteral ? item : toBareValue(item));
            }
            if (isInListSuffix(text, after)) {
                appendList(items);
                return;
            }
            if (dynamic && topLevel) {
                sql.append(IN_LIST_MARK);
                args.add(new InListCandidate(toBareValue(value), items));
                return;
            }
        }
        // 4. 單個值。--#for 從逗號分隔的字串取出的帶引號元素按字串繫結，見 splitList
        if (value instanceof StringLiteral) {
            appendValue(value);
            return;
        }
        appendValue(server ? toServerValue(value) : toBareValue(value));
    }

    /**
     * in 列表的開頭：已追加的 SQL 以 in ( 結尾（in 不區分大小寫，前面不是識別符號的字元，括號前後可有空白）。
     * 從末尾往前掃描，不隨 SQL 變長而重新掃描整段
     */
    private static boolean isInListPrefix(CharSequence sql) {
        int i = skipSpaceBackward(sql, sql.length());
        if (i == 0 || sql.charAt(i - 1) != '(') {
            return false;
        }
        i = skipSpaceBackward(sql, i - 1);
        char in1 = i < 2 ? 0 : sql.charAt(i - 2);
        char in2 = i < 2 ? 0 : sql.charAt(i - 1);
        if ((in1 != 'i' && in1 != 'I') || (in2 != 'n' && in2 != 'N')) {
            return false;
        }
        if (i == 2) {
            return true;
        }
        char before = sql.charAt(i - 3);
        return !(before == '$' || before == '_' || (before < 128 && Character.isLetterOrDigit(before)));
    }

    /**
     * in 列表的結尾：from 開始（可有空白）是 )
     */
    private static boolean isInListSuffix(CharSequence text, int from) {
        int i = from;
        while (i < text.length() && isSpace(text.charAt(i))) {
            i++;
        }
        return i < text.length() && text.charAt(i) == ')';
    }

    // TODO @AI：方法註解；DONE：已補充
    /**
     * 從 end 往前跳過空白（見 {@link #isSpace}）
     *
     * @param text 文字
     * @param end  開始往前找的位置（不含）
     * @return 跳過空白後的位置：text[返回值 - 1] 是 end 之前最後一個非空白字元；全是空白時為 0
     */
    private static int skipSpaceBackward(CharSequence text, int end) {
        int i = end;
        while (i > 0 && isSpace(text.charAt(i - 1))) {
            i--;
        }
        return i;
    }

    /**
     * 空白：空格、製表符、換行等 ASCII 空白（同正則的 \s）
     */
    private static boolean isSpace(char c) {
        return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\f' || c == '\u000B';
    }

    /**
     * 列表：元素間用逗號分隔；空列表為 NULL，in (NULL) 不匹配任何行
     *
     * @param items 已轉換好的值
     */
    private void appendList(List<Object> items) {
        sql.append(listText(items, args));
    }

    /**
     * 列表的 SQL 文字：元素間用逗號分隔，null 寫 NULL、其餘寫 ? 並把值追加到 target；空列表為 NULL
     */
    private static String listText(List<Object> items, List<Object> target) {
        if (items.isEmpty()) {
            return "NULL";
        }
        StringBuilder text = new StringBuilder();
        for (Object item : items) {
            if (text.length() > 0) {
                text.append(", ");
            }
            if (item == null) {
                text.append("NULL");
                continue;
            }
            text.append('?');
            target.add(item);
        }
        return text.toString();
    }

    /**
     * 動態 SQL 裡待定的 in 列表，見 {@link #resolveInLists()}
     */
    private static final class InListCandidate {

        /**
         * 不是唯一元素時的繫結值，同單個值
         */
        private final Object value;
        /**
         * 是唯一元素時的繫結值，同 in 列表按逗號拆分
         */
        private final List<Object> items;

        private InListCandidate(Object value, List<Object> items) {
            this.value = value;
            this.items = items;
        }

    }

    /**
     * 一個值：null 寫 NULL 關鍵字（固定文字，不來自引數值），其餘換成 ? 繫結
     */
    private void appendValue(Object value) {
        if (value == null) {
            sql.append("NULL");
            return;
        }
        sql.append('?');
        args.add(value);
    }

    /**
     * 字串字面量換成的繫結值：PostgreSQL 系按未指定型別繫結，見類註解的 6
     */
    private static final class StringLiteral {

        /**
         * 字串內容
         */
        private final String value;

        private StringLiteral(String value) {
            this.value = value;
        }

        /**
         * 字串內容：--#for 的迴圈項寫在引號裡（如 '%${v}%'）時拼入的文字
         */
        @Override
        public String toString() {
            return value;
        }

    }

    /**
     * 引號外的繫結值：數字串轉成數字（同源替換後是數字字面量），數字、布林、null 原樣，其餘轉成字串
     */
    private static Object toBareValue(Object value) {
        if (value == null || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        String text = value.toString();
        String trimmed = text.trim();
        if (!isNumber(trimmed)) {
            return text;
        }
        BigDecimal number = new BigDecimal(trimmed);
        if (number.scale() <= 0) {
            try {
                return number.longValueExact();
            } catch (ArithmeticException ignored) { // 超出 long 範圍
            }
        }
        return number;
    }

    /**
     * 服務端引數的繫結值：數字、布林、null 原樣，其餘轉成字串，不按數字串轉換
     */
    private static Object toServerValue(Object value) {
        if (value == null || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        return value.toString();
    }

    private static boolean isNumber(String text) {
        return NUMBER_PATTERN.matcher(text.trim()).matches();
    }

}
