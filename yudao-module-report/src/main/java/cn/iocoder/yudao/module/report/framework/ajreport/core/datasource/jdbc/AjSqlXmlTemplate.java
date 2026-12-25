package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc;

import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DATA_SET_SQL_XML_INVALID;

/**
 * AJ 資料集 SQL 的 MyBatis 動態標籤（AF.35，相容 AJ-Report Pro 的 SQL 範本）：展開 if、where、trim、choose/when/otherwise、
 * foreach、bind 標籤和 #{引數}，得到只含 ${佔位符} 的 SQL，再交給 {@link AjSqlTemplate} 按原規則繫結成 PreparedStatement 的 ? 引數。
 * 引數值、迴圈項只決定保留哪段 SQL、重複幾次，本身只是繫結值，不會拼進語句
 *
 * Pro 的做法：AbstractProcess#parseToBoundSql 把整段 SQL 包進 &lt;script&gt;，交給 MyBatis 的 XMLLanguageDriver 解析，
 * 表示式是 OGNL（可以呼叫任意靜態方法、new 任意類，等同指令碼），${} 是文字替換。這裡不用 XMLLanguageDriver、XML 解析器和 OGNL：
 * 1. 標籤由本類按字元掃描識別，不解析 DTD、外部實體、處理指令（遇到 &lt;!DOCTYPE、&lt;!ENTITY、&lt;? 報錯），不讀檔案、不訪問網路；
 *    實體只認 XML 預定義的 &amp;lt; &amp;gt; &amp;amp; &amp;quot; &amp;apos; 和 &amp;#數字;，其餘原樣
 * 2. test、collection、bind 的 value 是受限表示式，見 {@link ExpressionParser}：只有字面量、引數名、屬性路徑（Map 取鍵、列表下標）、
 *    比較、and/or/not、+ -，以及 size()、length()、isEmpty()、trim() 四個無參方法；沒有 @類@方法、new、賦值、其它方法呼叫
 * 3. #{引數} 按服務端引數的規則原樣繫結（同 MyBatis 的 #{}：字串 001 不轉數字、逗號文字不拆分）；
 *    ${引數} 仍是芋道的繫結規則（不是 MyBatis 的文字替換），引數型別為 sql 的 SQL 片段照舊只來自驗證指令碼，見 {@link AjSqlTemplate} 的 3。
 *    foreach、bind 裡的變數各自換成內部佔位符（# 開頭），值單獨存放（{@link Result#getInternalValues()}），同樣按值繫結。
 *    內部佔位符與呼叫方引數隔離：呼叫方有同名引數時兩邊各自保留；內部佔位符不會被當作 SQL 片段；
 *    範本自己寫的 ${# 開頭的名稱} 報錯（# 開頭的名稱留給內部佔位符）
 *
 * 開啟分兩種：
 * 1. 顯式：範本以 &lt;script&gt; 開頭，整段按 XML 標籤展開（同 MyBatis：標籤、#{} 不區分是否在 SQL 的引號、註解裡），再按 SQL 規則繫結
 * 2. 隱式：沒有 &lt;script&gt; 時，只認 SQL 的字串、帶引號的識別符號（含 SQL Server 的方括號）、註解、
 *    PostgreSQL 系的美元引用（$$…$$、$tag$…$tag$）之外的上述標籤、#{引數名}；
 *    字串、識別符號、註解、美元引用按 {@link AjSqlTemplate#skipQuotedOrComment} 的邊界原樣保留：裡面的標籤、#{…}、實體都是文字，
 *    字串裡的 ${foreach、bind 的變數} 仍換成內部佔位符（同 AjSqlTemplate 引號裡的繫結），美元引用裡的整段原樣。
 *    例如返回 '&lt;set&gt;' 文字、把 '#{status}' 作為報表內容的普通 SQL 不會被當作範本。MySQL 系引號外的 #{ 是引數，不是 # 註解。
 *    標籤只認完整的標籤形態：&lt;標籤名&gt;、&lt;標籤名/&gt;、&lt;標籤名 屬性="值" …&gt;、&lt;/標籤名&gt;；
 *    amount&lt;choose AND … 這類列名緊跟小於號的比較不是標籤，原樣作為 SQL
 * 都沒有時 SQL 原樣交給 {@link AjSqlTemplate}，現有寫法不受影響。
 * 展開的止損（每次展開共計，超過時按範本錯誤返回）：標籤巢狀 {@value #MAX_DEPTH} 層、表示式巢狀 {@value #MAX_EXPRESSION_DEPTH} 層、
 * foreach 迴圈 {@value #MAX_ITERATIONS} 次、展開後的 SQL（及 bind 拼接的字串）{@value #MAX_SQL_LENGTH} 個字元。
 * 表示式巢狀只計括號、not、負號、下標；平鋪的 and/or、+ -、方法鏈按項迴圈求值，不加深語法樹，不計層數。
 * 與 MyBatis 的語義對齊：
 * - if test 成立時保留；choose 只保留第一個成立的 when，都不成立時 otherwise
 * - trim：內容去首尾空白後為空則整段不出現；否則去掉 prefixOverrides、suffixOverrides（以 | 分隔，忽略大小寫）中匹配的開頭、結尾，
 *   再加 prefix、suffix；where 等於 prefix="WHERE" prefixOverrides="AND |OR |AND\n|OR\n|AND\r|OR\r|AND\t|OR\t" 的 trim
 * - foreach：集合為空時 open、close 都不出現；separator 只寫在兩次非空白的迴圈體之間；item、index 只在迴圈體內可見；Map 的 index 是鍵
 * - 標籤前後的文字之間補一個空格（同 MyBatis DynamicContext），trim、where 的內容裡不補
 * - test 的真假同 MyBatis ExpressionEvaluator：布林取值，數字非 0 為真，其餘非 null 為真
 * 與 MyBatis 的差異（更嚴格或更寬鬆，都寫在這裡）：
 * - 數字與字串比較時，字串須是數字才按數值比較，'' == 0 不成立（OGNL 會把 '' 當作 0）；單引號的單個字元也是字串
 * - 屬性路徑的中間為 null 時結果為 null（OGNL 報錯）；對 null 呼叫 size() 等方法同 OGNL 報錯，請寫 ids != null and ids.size() &gt; 0
 * - foreach 的集合為逗號分隔的字串時按逗號拆分（同 {@link AjSqlTemplate} 的 in 列表、--#for），兩側帶單引號的元素按字串繫結；
 *   空白字串為空集合；null 同 MyBatis 報錯，可加 nullable="true" 當作空集合；單個數字等其它值算一項
 * - 字串的 size() 按逗號拆分後的項數（與 foreach 一致），length() 是字元數
 * - 不支援 include、sql、set、selectKey 標籤（資料集只做查詢，也沒有 Mapper 上下文），出現時報錯
 * - 不認識的 &lt; 原樣保留（如 a &lt; 1、&lt;&gt;），不要求轉義；需要寫標籤名本身時用 &amp;lt;
 *
 * @author 芋道原始碼
 */
public final class AjSqlXmlTemplate {

    /**
     * 識別的標籤名：支援的，以及 MyBatis 有、這裡不支援的（展開時報錯）
     */
    private static final String TAG_NAMES = "script|if|where|trim|choose|when|otherwise|foreach|bind|include|sql|set|selectKey";
    /**
     * 完整的標籤形態：結束標籤 &lt;/標籤名&gt;；開始標籤 &lt;標籤名 屬性="值" …&gt; 或自閉合，屬性值寫在單引號或雙引號裡。
     * 隱式開啟時只認這種形態（見類註解），amount&lt;choose AND … 不是標籤
     */
    private static final String TAG_SHAPE_REGEX = "<(?:/(?:" + TAG_NAMES + ")\\s*+>|(?:" + TAG_NAMES + ")"
            + "(?:\\s++[A-Za-z_][A-Za-z0-9_.:-]*+\\s*+=\\s*+(?:\"[^\"]*+\"|'[^']*+'))*+\\s*+/?>)";
    /**
     * {@link #TAG_SHAPE_REGEX} 編譯後的 Pattern：解析時在目前位置判斷 &lt; 是否完整的標籤形態
     */
    private static final Pattern TAG_SHAPE = Pattern.compile(TAG_SHAPE_REGEX);
    /**
     * 是否按本類展開：SQL 的字串、識別符號、註解、美元引用之外含 MyBatis 的完整標籤（開始或結束，含 script 與不支援的，展開時報錯）、#{，
     * 或 &lt;!DOCTYPE、&lt;!ENTITY、&lt;?xml（展開時報錯，不交給資料庫）；在目前位置匹配，見 {@link #isXmlTemplate(String, String)}
     */
    private static final Pattern XML_DETECT = Pattern.compile(TAG_SHAPE_REGEX
            + "|#\\{|<!(?i:DOCTYPE|ENTITY)|<\\?(?i:xml)");

    /**
     * 標籤名：script
     */
    private static final String TAG_SCRIPT = "script";
    /**
     * 標籤名：if
     */
    private static final String TAG_IF = "if";
    /**
     * 標籤名：where
     */
    private static final String TAG_WHERE = "where";
    /**
     * 標籤名：trim
     */
    private static final String TAG_TRIM = "trim";
    /**
     * 標籤名：choose
     */
    private static final String TAG_CHOOSE = "choose";
    /**
     * 標籤名：when
     */
    private static final String TAG_WHEN = "when";
    /**
     * 標籤名：otherwise
     */
    private static final String TAG_OTHERWISE = "otherwise";
    /**
     * 標籤名：foreach
     */
    private static final String TAG_FOREACH = "foreach";
    /**
     * 標籤名：bind
     */
    private static final String TAG_BIND = "bind";
    /**
     * 支援的標籤
     */
    private static final Set<String> TAGS = new HashSet<>(Arrays.asList(TAG_SCRIPT, TAG_IF, TAG_WHERE, TAG_TRIM,
            TAG_CHOOSE, TAG_WHEN, TAG_OTHERWISE, TAG_FOREACH, TAG_BIND));
    /**
     * MyBatis 有、這裡不支援的標籤：出現時報錯，不當作普通文字交給資料庫
     */
    private static final Set<String> UNSUPPORTED_TAGS = new HashSet<>(Arrays.asList("include", "sql", "set", "selectKey"));

    /**
     * where 標籤去掉的開頭，同 MyBatis WhereSqlNode
     */
    private static final List<String> WHERE_PREFIX_OVERRIDES = Collections.unmodifiableList(Arrays.asList(
            "AND ", "OR ", "AND\n", "OR\n", "AND\r", "OR\r", "AND\t", "OR\t"));

    /**
     * 標籤名
     */
    private static final Pattern TAG_NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_-]*");
    /**
     * 變數名：foreach 的 item、index，bind 的 name
     */
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    /**
     * 佔位符裡的屬性路徑：引數名或 引數名.屬性
     */
    private static final Pattern PROPERTY = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(?:\\.[A-Za-z_][A-Za-z0-9_]*)*");
    /**
     * 按數值比較的字串：十進位制整數或小數，同 {@link AjSqlTemplate}
     */
    private static final Pattern NUMBER = Pattern.compile("[+-]?[0-9]+(?:\\.[0-9]+)?");
    /**
     * 顯式開啟：範本以 &lt;script&gt; 開頭
     */
    private static final Pattern SCRIPT_HEADER = Pattern.compile("^\\s*<script\\s*>");
    /**
     * 內部佔位符的字首：內部佔位符的值單獨存放（見 {@link Result#getInternalValues()}），不與呼叫方引數共用名稱空間；
     * 範本自己寫的 ${# 開頭的名稱} 報錯，展開後 SQL 裡 # 開頭的佔位符只來自本類
     */
    private static final String SYNTHETIC_PREFIX = "#";

    /**
     * 標籤巢狀的最大層數
     */
    static final int MAX_DEPTH = 32;
    /**
     * 表示式（括號、not、負號、下標）巢狀的最大層數
     */
    static final int MAX_EXPRESSION_DEPTH = 24;
    /**
     * 每次展開 foreach 迴圈體的最大總次數（含巢狀的內外層）：常用的 in 列表、兩層 100 × 100 的迴圈都在範圍內
     */
    static final int MAX_ITERATIONS = 10000;
    /**
     * 展開後 SQL 的最大字元數，bind 拼接的字串同樣受限
     */
    static final int MAX_SQL_LENGTH = 1000000;

    /**
     * 文欄位：標籤之間的文字，#{}、${變數} 都展開
     */
    private static final int SEGMENT_XML = 0;
    /**
     * 文欄位：隱式開啟時 SQL 的字串，只展開 ${foreach、bind 的變數}，#{…} 是文字
     */
    private static final int SEGMENT_STRING = 1;
    /**
     * 文欄位：隱式開啟時 SQL 的註解、帶引號的識別符號，原樣
     */
    private static final int SEGMENT_RAW = 2;

    /**
     * 展開結果
     */
    @Getter
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    public static final class Result {

        /**
         * 展開後的 SQL：只含 ${佔位符}
         */
        private final String sql;
        /**
         * 內部佔位符（# 開頭）的值：不含呼叫方的引數值，呼叫方引數與它同名時各自保留
         */
        private final Map<String, Object> internalValues;
        /**
         * 按服務端引數原樣繫結的內部佔位符：#{} 的、來自服務端引數的迴圈項
         */
        private final Set<String> internalServerNames;

    }

    /**
     * 是否需要先按本類展開，方言不確定時：字串、識別符號、註解按通用規則識別（單引號字串，雙引號、反引號識別符號，-- 與塊註解）
     *
     * @see #isXmlTemplate(String, String)
     */
    public static boolean isXmlTemplate(String template) {
        return isXmlTemplate(template, null);
    }

    /**
     * 是否需要先按本類展開：以 &lt;script&gt; 開頭；或在 SQL 的字串、帶引號的識別符號、註解、美元引用之外含 MyBatis 動態標籤、#{引數}，見類註解
     *
     * @param jdbcUrl JDBC URL，決定字串、註解的方言（MySQL 系的雙引號字串與 # 註解、SQL Server 的方括號識別符號、
     *                PostgreSQL 系的美元引用）；可為 null
     */
    public static boolean isXmlTemplate(String template, String jdbcUrl) {
        // 1. 空範本不需要展開
        if (template == null) {
            return false;
        }
        // 2. 顯式開啟：以 <script> 開頭
        if (SCRIPT_HEADER.matcher(template).lookingAt()) {
            return true;
        }
        // 3. 隱式開啟：逐字元掃描，跳過 SQL 的字串、識別符號、註解、美元引用，只在其之外找標籤、#{ 等
        boolean mysql = AjSqlTemplate.isMysql(jdbcUrl);
        boolean sqlServer = AjSqlTemplate.isSqlServer(jdbcUrl);
        boolean postgresql = AjSqlTemplate.isPostgresql(jdbcUrl);
        Matcher matcher = XML_DETECT.matcher(template);
        int i = 0;
        while (i < template.length()) {
            // 3.1 SQL 字面量整段跳過，裡面的標籤、#{ 都是文字
            int end = sqlLiteralEnd(template, i, mysql, sqlServer, postgresql);
            if (end > i) {
                i = end;
                continue;
            }
            // 3.2 字面量之外，目前位置匹配到標籤形態、#{、DOCTYPE 等即需要展開
            char c = template.charAt(i);
            if ((c == '<' || c == '#') && matcher.region(i, template.length()).lookingAt()) {
                return true;
            }
            i++;
        }
        return false;
    }

    /**
     * SQL 的字串、帶引號的識別符號、註解、美元引用的結束位置，同 {@link AjSqlTemplate#skipQuotedOrComment}；
     * 另外 MySQL 系的 #{ 是引數，不是 # 註解
     *
     * @return 結束後的位置；start 處不是時返回 -1
     */
    private static int sqlLiteralEnd(String text, int start, boolean mysql, boolean sqlServer, boolean postgresql) {
        if (text.startsWith("#{", start)) {
            return -1;
        }
        return AjSqlTemplate.skipQuotedOrComment(text, start, mysql, sqlServer, postgresql);
    }

    /**
     * 展開 MyBatis 動態標籤
     *
     * @param template    SQL 範本
     * @param jdbcUrl     JDBC URL，隱式開啟時識別 SQL 字串、註解的方言；可為 null
     * @param values      引數值，可為 null；只讀，內部佔位符的值不寫入
     * @param serverNames 服務端引數（登入使用者變數）的引數名，可為 null
     * @return 展開結果
     */
    public static Result expand(String template, String jdbcUrl, Map<String, Object> values, Set<String> serverNames) {
        // 1. 解析標籤
        MixedNode root = new Parser(StrUtil.nullToEmpty(template), jdbcUrl).parseDocument();
        // 2. 按引數值展開：內部佔位符的值單獨存放，不與呼叫方引數合併
        Evaluation evaluation = new Evaluation(values == null ? Collections.emptyMap() : values,
                serverNames == null ? Collections.emptySet() : serverNames);
        RootContext context = new RootContext();
        root.apply(evaluation, context);
        return new Result(context.getSql(), evaluation.extraValues, evaluation.extraServerNames);
    }

    // ========== 解析標籤 ==========

    /**
     * 按字元掃描識別標籤：只認 {@link #TAGS}，不認識的 &lt; 原樣作為文字
     */
    private static final class Parser {

        /**
         * 範本全文
         */
        private final String text;
        /**
         * 方言：決定隱式開啟時 SQL 字串、註解、美元引用的邊界
         */
        private final boolean mysql;
        /**
         * 方言是否 SQL Server
         */
        private final boolean sqlServer;
        /**
         * 方言是否 PostgreSQL 系
         */
        private final boolean postgresql;
        /**
         * 是否隱式開啟（沒有 &lt;script&gt;）：SQL 的字串、識別符號、註解原樣作為文欄位，見類註解
         */
        private boolean implicit;
        /**
         * 目前掃描位置
         */
        private int pos;
        /**
         * 目前標籤巢狀的層數
         */
        private int depth;
        /**
         * 正在收集的文字：已完成的文欄位，以及 buffer 裡標籤之間的文字
         */
        private final List<String> segments = new ArrayList<>();
        /**
         * segments 各段的種類：{@link #SEGMENT_XML}、{@link #SEGMENT_STRING}、{@link #SEGMENT_RAW}
         */
        private final List<Integer> segmentKinds = new ArrayList<>();
        /**
         * 標籤之間尚未結束的普通文字（已解碼實體）
         */
        private final StringBuilder buffer = new StringBuilder();

        private Parser(String text, String jdbcUrl) {
            this.text = text;
            this.mysql = AjSqlTemplate.isMysql(jdbcUrl);
            this.sqlServer = AjSqlTemplate.isSqlServer(jdbcUrl);
            this.postgresql = AjSqlTemplate.isPostgresql(jdbcUrl);
        }

        /**
         * 整段範本：以 &lt;script&gt; 開頭時取它的內容，之後只能有空白；否則隱式開啟
         */
        private MixedNode parseDocument() {
            Matcher script = SCRIPT_HEADER.matcher(text);
            if (!script.lookingAt()) {
                implicit = true;
                return parseChildren(null);
            }
            pos = script.end();
            MixedNode body = parseChildren(TAG_SCRIPT);
            if (StrUtil.isNotBlank(text.substring(pos))) {
                throw invalid("</script> 之後不能再有內容");
            }
            return body;
        }

        /**
         * 解析子節點，直到對應的結束標籤（含）或末尾
         *
         * @param closing 結束標籤名；null 表示解析到末尾
         */
        private MixedNode parseChildren(String closing) {
            List<Node> children = new ArrayList<>();
            while (pos < text.length()) {
                char c = text.charAt(pos);
                // 0. 隱式開啟時 SQL 的字串、帶引號的識別符號、註解、美元引用：原樣作為文欄位，裡面的標籤、#{}、實體都是文字
                if (implicit) {
                    int end = sqlLiteralEnd(text, pos, mysql, sqlServer, postgresql);
                    if (end > pos) {
                        boolean string = c == '\'' || (c == '"' && mysql);
                        addSegment(text.substring(pos, end), string ? SEGMENT_STRING : SEGMENT_RAW);
                        pos = end;
                        continue;
                    }
                }
                if (c == '&') {
                    pos = decodeEntity(text, pos, buffer);
                    continue;
                }
                if (c != '<') {
                    buffer.append(c);
                    pos++;
                    continue;
                }
                // 1. CDATA：原樣作為文字，不解碼實體
                if (text.startsWith("<![CDATA[", pos)) {
                    int end = text.indexOf("]]>", pos + 9);
                    if (end < 0) {
                        throw invalid("<![CDATA[ 沒有閉合");
                    }
                    buffer.append(text, pos + 9, end);
                    pos = end + 3;
                    continue;
                }
                // 2. XML 註解：去掉，同 MyBatis
                if (text.startsWith("<!--", pos)) {
                    int end = text.indexOf("-->", pos + 4);
                    if (end < 0) {
                        throw invalid("<!-- 沒有閉合");
                    }
                    pos = end + 3;
                    continue;
                }
                // 3. DTD、實體宣告、處理指令：不解析
                if (text.startsWith("<!", pos) || text.startsWith("<?", pos)) {
                    throw invalid("不支援 <!DOCTYPE、<!ENTITY 等宣告和 <? 處理指令");
                }
                // 4. 結束標籤
                if (text.startsWith("</", pos)) {
                    String name = readTagName(pos + 2);
                    if (name != null && (TAGS.contains(name) || UNSUPPORTED_TAGS.contains(name)) && isTagShape()) {
                        int end = skipWhitespace(pos + 2 + name.length());
                        if (end >= text.length() || text.charAt(end) != '>') {
                            throw invalid("</" + name + " 缺少 >");
                        }
                        if (!name.equals(closing)) {
                            throw invalid("</" + name + "> 前面沒有對應的 <" + name + ">"
                                    + (closing == null ? "" : "，應先結束 <" + closing + ">"));
                        }
                        flushText(children);
                        pos = end + 1;
                        return new MixedNode(children);
                    }
                    buffer.append(c);
                    pos++;
                    continue;
                }
                // 5. 開始標籤：只認支援的標籤，其餘 < 原樣；隱式開啟時只認完整的標籤形態
                String name = readTagName(pos + 1);
                if (name == null || !isTagBoundary(pos + 1 + name.length())
                        || ((TAGS.contains(name) || UNSUPPORTED_TAGS.contains(name)) && !isTagShape())) {
                    buffer.append(c);
                    pos++;
                    continue;
                }
                if (UNSUPPORTED_TAGS.contains(name)) {
                    throw invalid("不支援 <" + name + "> 標籤");
                }
                if (!TAGS.contains(name)) {
                    buffer.append(c);
                    pos++;
                    continue;
                }
                flushText(children);
                Node element = parseElement(name);
                if ((element instanceof WhenNode || element instanceof OtherwiseNode) && !TAG_CHOOSE.equals(closing)) {
                    throw invalid("<" + name + "> 只能寫在 <choose> 裡");
                }
                children.add(element);
            }
            if (closing != null) {
                throw invalid("<" + closing + "> 沒有對應的 </" + closing + ">");
            }
            flushText(children);
            return new MixedNode(children);
        }

        /**
         * 解析一個元素：pos 在 &lt; 上
         */
        private Node parseElement(String name) {
            // 1. 屬性
            pos += 1 + name.length();
            Map<String, String> attributes = new HashMap<>();
            boolean selfClosing = readAttributes(name, attributes);
            // 2. 內容：巢狀層數有上限
            if (++depth > MAX_DEPTH) {
                throw invalid("標籤巢狀超過 " + MAX_DEPTH + " 層");
            }
            MixedNode body = selfClosing ? new MixedNode(Collections.emptyList()) : parseChildren(name);
            depth--;
            switch (name) {
                case TAG_IF:
                    return new IfNode(TAG_IF, compile(required(name, attributes, "test"), name), body);
                case TAG_WHEN:
                    return new WhenNode(new IfNode(TAG_WHEN, compile(required(name, attributes, "test"), name), body));
                case TAG_OTHERWISE:
                    return new OtherwiseNode(body);
                case TAG_WHERE:
                    return new TrimNode("WHERE", null, WHERE_PREFIX_OVERRIDES, null, body);
                case TAG_TRIM:
                    return new TrimNode(attributes.get("prefix"), attributes.get("suffix"),
                            parseOverrides(attributes.get("prefixOverrides")), parseOverrides(attributes.get("suffixOverrides")), body);
                case TAG_CHOOSE:
                    return buildChoose(body);
                case TAG_FOREACH:
                    return buildForeach(attributes, body);
                case TAG_BIND:
                    if (!body.children.isEmpty()) {
                        throw invalid("<bind> 不能有內容");
                    }
                    return new BindNode(identifier(required(name, attributes, "name"), "bind 的 name"),
                            compile(required(name, attributes, "value"), name));
                default: // script 只能在開頭
                    throw invalid("<script> 只能寫在 SQL 的開頭");
            }
        }

        /**
         * 組裝 choose：子節點只能是 when、otherwise（空白文字忽略），when 在 otherwise 之前，otherwise 至多一個
         *
         * @param body choose 標籤的內容
         */
        private Node buildChoose(MixedNode body) {
            List<IfNode> whens = new ArrayList<>();
            MixedNode otherwise = null;
            for (Node child : body.children) {
                if (child instanceof TextNode && ((TextNode) child).isBlank()) {
                    continue;
                }
                if (child instanceof WhenNode) {
                    if (otherwise != null) {
                        throw invalid("<choose> 裡 <when> 要寫在 <otherwise> 之前");
                    }
                    whens.add(((WhenNode) child).node);
                } else if (child instanceof OtherwiseNode) {
                    if (otherwise != null) {
                        throw invalid("<choose> 裡只能有一個 <otherwise>");
                    }
                    otherwise = ((OtherwiseNode) child).body;
                } else {
                    throw invalid("<choose> 裡只能寫 <when>、<otherwise>");
                }
            }
            return new ChooseNode(whens, otherwise);
        }

        /**
         * 組裝 foreach：item、index 至少有一個，collection 必填，item、index 須是合法變數名，nullable 為 true 時 null 當作空集合
         *
         * @param attributes foreach 標籤的屬性
         * @param body       迴圈體
         */
        private Node buildForeach(Map<String, String> attributes, MixedNode body) {
            String item = attributes.get("item");
            String index = attributes.get("index");
            if (item == null && index == null) {
                throw invalid("<foreach> 需要 item 或 index");
            }
            return new ForeachNode(compile(required(TAG_FOREACH, attributes, "collection"), TAG_FOREACH),
                    required(TAG_FOREACH, attributes, "collection"),
                    item == null ? null : identifier(item, "foreach 的 item"),
                    index == null ? null : identifier(index, "foreach 的 index"),
                    attributes.get("open"), attributes.get("close"), attributes.get("separator"),
                    "true".equalsIgnoreCase(StrUtil.trim(attributes.get("nullable"))), body);
        }

        /**
         * 讀取屬性，到 &gt; 或 /&gt; 為止
         *
         * @return 是否自閉合
         */
        private boolean readAttributes(String tag, Map<String, String> attributes) {
            while (true) {
                // 1. 跳過空白；到末尾仍沒有 > 報錯
                pos = skipWhitespace(pos);
                if (pos >= text.length()) {
                    throw invalid("<" + tag + " 缺少 >");
                }
                // 2. 標籤結束：/> 是自閉合，> 後面還有內容
                if (text.startsWith("/>", pos)) {
                    pos += 2;
                    return true;
                }
                if (text.charAt(pos) == '>') {
                    pos++;
                    return false;
                }
                // 3. 屬性名，之後必須是 =
                Matcher matcher = Pattern.compile("[A-Za-z_][A-Za-z0-9_.:-]*").matcher(text);
                if (!matcher.find(pos) || matcher.start() != pos) {
                    throw invalid("<" + tag + "> 的屬性不合法");
                }
                String name = matcher.group();
                pos = skipWhitespace(matcher.end());
                if (pos >= text.length() || text.charAt(pos) != '=') {
                    throw invalid("<" + tag + "> 的屬性 " + name + " 缺少 =");
                }
                // 4. 屬性值：必須寫在單引號或雙引號裡
                pos = skipWhitespace(pos + 1);
                char quote = pos < text.length() ? text.charAt(pos) : 0;
                if (quote != '"' && quote != '\'') {
                    throw invalid("<" + tag + "> 的屬性 " + name + " 的值要寫在引號裡");
                }
                int end = text.indexOf(quote, pos + 1);
                if (end < 0) {
                    throw invalid("<" + tag + "> 的屬性 " + name + " 的引號沒有閉合");
                }
                // 5. 解碼實體，檢查保留寫法與重複屬性，再儲存
                StringBuilder value = new StringBuilder();
                String raw = text.substring(pos + 1, end);
                for (int i = 0; i < raw.length(); ) {
                    if (raw.charAt(i) == '&') {
                        i = decodeEntity(raw, i, value);
                    } else {
                        value.append(raw.charAt(i++));
                    }
                }
                checkReservedPlaceholder(value.toString());
                if (attributes.put(name, value.toString()) != null) {
                    throw invalid("<" + tag + "> 的屬性 " + name + " 重複");
                }
                pos = end + 1;
            }
        }

        private String readTagName(int start) {
            Matcher matcher = TAG_NAME.matcher(text);
            return matcher.find(start) && matcher.start() == start ? matcher.group() : null;
        }

        /**
         * pos 處的 &lt; 是否標籤：顯式開啟時同 MyBatis 都按標籤解析（不完整的報錯）；隱式開啟時只認完整的標籤形態，
         * 其餘（如 amount&lt;choose AND …）是 SQL 的小於號，見 {@link #TAG_SHAPE}
         */
        private boolean isTagShape() {
            return !implicit || TAG_SHAPE.matcher(text).region(pos, text.length()).lookingAt();
        }

        /**
         * 標籤名之後是否是邊界：空白、&gt;、/，用來排除 &lt;choosex 這類名稱只是字首相同的情況
         *
         * @param index 標籤名之後的位置
         */
        private boolean isTagBoundary(int index) {
            if (index >= text.length()) {
                return false;
            }
            char c = text.charAt(index);
            return Character.isWhitespace(c) || c == '>' || c == '/';
        }

        /**
         * 跳過空白
         *
         * @return 第一個非空白字元的位置；全是空白時為文字末尾
         */
        private int skipWhitespace(int index) {
            while (index < text.length() && Character.isWhitespace(text.charAt(index))) {
                index++;
            }
            return index;
        }

        /**
         * 結束 buffer 裡標籤之間的文字，追加一個文欄位
         */
        private void addSegment(String segment, int kind) {
            // 1. 先把 buffer 裡標籤之間的普通文字結束成一段
            if (buffer.length() > 0) {
                segments.add(buffer.toString());
                segmentKinds.add(SEGMENT_XML);
                buffer.setLength(0);
            }
            // 2. 再追加這一段
            segments.add(segment);
            segmentKinds.add(kind);
        }

        /**
         * 收集的文字作為一個文字節點：同一段連續文字的各段之間直接相接，不補空格（如 N'…' 的字首與字串）
         */
        private void flushText(List<Node> children) {
            // 1. 先把 buffer 裡的普通文字結束成一段
            if (buffer.length() > 0) {
                segments.add(buffer.toString());
                segmentKinds.add(SEGMENT_XML);
                buffer.setLength(0);
            }
            // 2. 各段合成一個文字節點，並清空，供下一段文字使用
            if (!segments.isEmpty()) {
                children.add(new TextNode(new ArrayList<>(segments), new ArrayList<>(segmentKinds)));
                segments.clear();
                segmentKinds.clear();
            }
        }

    }

    /**
     * 解碼實體：XML 預定義的 5 個和 &amp;#數字;、&amp;#x十六進位制;，其餘 &amp; 原樣
     *
     * @return 實體之後的位置
     */
    private static int decodeEntity(String text, int start, StringBuilder out) {
        // 1. 找實體的結束 ;，實體名過長的不是實體
        int end = text.indexOf(';', start + 1);
        if (end > start + 1 && end - start <= 10) {
            String name = text.substring(start + 1, end);
            String decoded = null;
            // 2. 預定義實體，或數字字元引用（十進位制、十六進位制）
            switch (name) {
                case "lt": decoded = "<"; break;
                case "gt": decoded = ">"; break;
                case "amp": decoded = "&"; break;
                case "quot": decoded = "\""; break;
                case "apos": decoded = "'"; break;
                default:
                    if (name.matches("#[0-9]{1,7}")) {
                        decoded = codePoint(Integer.parseInt(name.substring(1)));
                    } else if (name.matches("#[xX][0-9A-Fa-f]{1,6}")) {
                        decoded = codePoint(Integer.parseInt(name.substring(2), 16));
                    }
            }
            // 3. 識別出的實體寫入解碼後的字元
            if (decoded != null) {
                out.append(decoded);
                return end + 1;
            }
        }
        // 4. 不是實體：& 原樣保留，從下一個字元繼續
        out.append('&');
        return start + 1;
    }

    /**
     * 字元引用的碼點轉字串：0 和非法碼點報錯
     */
    private static String codePoint(int codePoint) {
        if (codePoint == 0 || !Character.isValidCodePoint(codePoint)) {
            throw invalid("字元引用 &#" + codePoint + "; 不合法");
        }
        return new String(Character.toChars(codePoint));
    }

    /**
     * 取必填屬性：缺失或空白時報錯
     *
     * @param tag  標籤名，用於報錯資訊
     * @param name 屬性名
     */
    private static String required(String tag, Map<String, String> attributes, String name) {
        String value = attributes.get(name);
        if (StrUtil.isBlank(value)) {
            throw invalid("<" + tag + "> 缺少 " + name + " 屬性");
        }
        return value;
    }

    /**
     * 驗證變數名（foreach 的 item、index，bind 的 name）：去空白後須匹配 {@link #IDENTIFIER}
     *
     * @param what 屬性說明，用於報錯資訊
     * @return 去空白後的變數名
     */
    private static String identifier(String value, String what) {
        String name = StrUtil.trim(value);
        if (name == null || !IDENTIFIER.matcher(name).matches()) {
            throw invalid(what + " 只能是字母、數字、下劃線組成的名稱：" + value);
        }
        return name;
    }

    /**
     * 範本自己寫的 ${# 開頭的名稱}：# 開頭的名稱留給內部佔位符，報錯，不與內部佔位符混淆
     */
    private static void checkReservedPlaceholder(String text) {
        if (text.contains("${" + SYNTHETIC_PREFIX)) {
            throw invalid("${" + SYNTHETIC_PREFIX + "…} 是內部保留的寫法，引數名不能以 " + SYNTHETIC_PREFIX + " 開頭");
        }
    }

    /**
     * trim 的 prefixOverrides、suffixOverrides：以 | 分隔，轉大寫比較，不去空白，同 MyBatis TrimSqlNode#parseOverrides
     */
    private static List<String> parseOverrides(String overrides) {
        if (overrides == null) {
            return null;
        }
        List<String> list = new ArrayList<>();
        for (String item : overrides.split("\\|")) {
            if (!item.isEmpty()) {
                list.add(item.toUpperCase(Locale.ENGLISH));
            }
        }
        return list;
    }

    /**
     * 編譯受限表示式，見 {@link ExpressionParser}
     *
     * @param expression 表示式文字
     * @param tag        所在標籤名，用於報錯資訊
     */
    private static Expr compile(String expression, String tag) {
        return new ExpressionParser(expression, tag).parse();
    }

    /**
     * 範本不合法的異常：錯誤碼 {@code AJ_DATA_SET_SQL_XML_INVALID}
     */
    private static RuntimeException invalid(String message) {
        return exception(AJ_DATA_SET_SQL_XML_INVALID, message);
    }

    // ========== 展開 ==========

    /**
     * 展開時的狀態：引數值、foreach 與 bind 的變數、內部佔位符
     */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class Evaluation {

        /**
         * 呼叫方的引數值：只讀
         */
        private final Map<String, Object> values;
        /**
         * 服務端引數（登入使用者變數）的引數名
         */
        private final Set<String> serverNames;
        /**
         * foreach 的 item、index 和 bind 的變數：優先於同名引數
         */
        private final Map<String, Object> bindings = new HashMap<>();
        /**
         * 來自服務端引數的 foreach item：按服務端引數繫結
         */
        private final Set<String> serverBindings = new HashSet<>();
        /**
         * 內部佔位符的值
         */
        private final Map<String, Object> extraValues = new HashMap<>();
        /**
         * 按服務端引數原樣繫結的內部佔位符
         */
        private final Set<String> extraServerNames = new HashSet<>();
        /**
         * 內部佔位符的序號：# 加序號即佔位符名
         */
        private int counter;
        /**
         * 已展開的 foreach 迴圈體次數、SQL 字元數：本次展開共計，見 {@link #MAX_ITERATIONS}、{@link #MAX_SQL_LENGTH}
         */
        private int iterations;
        /**
         * 已展開的 SQL 字元數，見 {@link #MAX_SQL_LENGTH}
         */
        private long sqlLength;

        /**
         * 變數的值：foreach、bind 的變數優先於同名引數
         */
        private Object lookup(String name) {
            return bindings.containsKey(name) ? bindings.get(name) : values.get(name);
        }

        /**
         * 變數是否按服務端引數繫結：foreach、bind 的變數看 serverBindings，其餘看 serverNames
         */
        private boolean isServer(String name) {
            return bindings.containsKey(name) ? serverBindings.contains(name) : serverNames.contains(name);
        }

        /**
         * 屬性路徑的值：引數名.屬性.屬性，中間為 null 時為 null；只能從 Map 取屬性
         */
        private Object resolve(String path) {
            String[] parts = path.split("\\.");
            Object value = lookup(parts[0]);
            for (int i = 1; i < parts.length && value != null; i++) {
                value = property(unwrap(value), parts[i], parts[i - 1]);
            }
            return value;
        }

        /**
         * 新的內部佔位符
         *
         * @param server 是否按服務端引數原樣繫結
         * @return 佔位符名
         */
        private String newPlaceholder(Object value, boolean server) {
            String name = SYNTHETIC_PREFIX + (++counter);
            boolean quoted = value instanceof QuotedItem;
            extraValues.put(name, unwrap(value));
            if (server || quoted) {
                extraServerNames.add(name);
            }
            return name;
        }

        /**
         * 計入展開後 SQL 的字元數：超過 {@link #MAX_SQL_LENGTH} 時報錯
         *
         * @return 原樣返回 sql
         */
        private String count(String sql) {
            sqlLength += sql == null ? 0 : sql.length();
            if (sqlLength > MAX_SQL_LENGTH) {
                throw invalid("展開後的 SQL 超過 " + MAX_SQL_LENGTH + " 個字元，請縮小列表或減少迴圈");
            }
            return sql;
        }

        /**
         * 計入 foreach 迴圈體的次數：超過 {@link #MAX_ITERATIONS} 時報錯
         *
         * @param times 本次將要展開的次數
         */
        private void iterate(int times) {
            iterations += times;
            if (iterations > MAX_ITERATIONS) {
                throw invalid("<foreach> 共展開超過 " + MAX_ITERATIONS + " 次，請縮小列表或減少巢狀迴圈");
            }
        }

        /**
         * 文字里的佔位符：#{屬性路徑[,選項]} 換成按服務端引數原樣繫結的內部佔位符；
         * ${名稱} 引用 foreach、bind 的變數或屬性路徑時換成內部佔位符，其餘（普通引數、SQL 片段引數）原樣交給 {@link AjSqlTemplate}。
         * ${# 開頭的名稱} 是內部保留的寫法，報錯
         *
         * @param hashParams 是否展開 #{}：隱式開啟時 SQL 字串裡的 #{…} 是文字，為 false
         */
        private String render(String text, boolean hashParams) {
            // 1. 沒有 { 就沒有佔位符；有則先檢查 ${# 開頭的保留寫法
            if (text.indexOf('{') < 0) {
                return text;
            }
            checkReservedPlaceholder(text);
            StringBuilder out = new StringBuilder(text.length());
            int i = 0;
            while (i < text.length()) {
                // 2. #{屬性路徑[,選項]}：取值後換成按服務端引數繫結的內部佔位符
                if (hashParams && text.startsWith("#{", i)) {
                    int end = text.indexOf('}', i + 2);
                    if (end < 0) {
                        throw invalid("#{ 沒有閉合");
                    }
                    String content = text.substring(i + 2, end);
                    int comma = content.indexOf(',');
                    String property = (comma < 0 ? content : content.substring(0, comma)).trim();
                    if (!PROPERTY.matcher(property).matches()) {
                        throw invalid("#{" + content + "} 只能寫引數名或 引數名.屬性");
                    }
                    out.append("${").append(newPlaceholder(resolve(property), true)).append('}');
                    i = end + 1;
                    continue;
                }
                // 3. ${名稱}：foreach、bind 的變數或屬性路徑換成內部佔位符，其餘原樣交給 AjSqlTemplate
                if (text.startsWith("${", i)) {
                    int end = text.indexOf('}', i + 2);
                    if (end < 0) { // 交給 AjSqlTemplate 報佔位符不完整
                        out.append(text, i, text.length());
                        break;
                    }
                    String name = text.substring(i + 2, end);
                    String root = name.contains(".") ? name.substring(0, name.indexOf('.')) : name;
                    if (PROPERTY.matcher(name).matches() && (bindings.containsKey(root) || !root.equals(name))) {
                        out.append("${").append(newPlaceholder(resolve(name), isServer(root))).append('}');
                    } else {
                        out.append(text, i, end + 1);
                    }
                    i = end + 1;
                    continue;
                }
                // 4. 其它字元原樣
                out.append(text.charAt(i++));
            }
            return out.toString();
        }

    }

    /**
     * foreach 從逗號分隔的字串取出、兩側帶單引號的元素：按字串原樣繫結
     */
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class QuotedItem {

        /**
         * 元素的字串內容
         */
        private final String value;

        @Override
        public String toString() {
            return value;
        }

    }

    /**
     * 去掉 {@link QuotedItem} 的包裝，取原始字串；其它值原樣返回
     */
    private static Object unwrap(Object value) {
        return value instanceof QuotedItem ? ((QuotedItem) value).value : value;
    }

    /**
     * 取屬性：只能從 Map 取鍵，其它型別報錯
     *
     * @param target 取屬性的物件
     * @param name   屬性名
     * @param owner  target 的路徑名，用於報錯資訊
     */
    private static Object property(Object target, String name, String owner) {
        if (target instanceof Map) {
            return ((Map<?, ?>) target).get(name);
        }
        throw invalid(owner + " 不是物件，不能取屬性 " + name);
    }

    /**
     * 拼接 SQL 的上下文，同 MyBatis DynamicContext 及其子類
     */
    private interface Context {

        /**
         * 追加一段展開後的 SQL
         */
        void append(String sql);

    }

    /**
     * 最外層：各段之間補一個空格，結果去首尾空白，同 MyBatis DynamicContext
     */
    private static final class RootContext implements Context {

        /**
         * 各段的拼接器：以空格連線
         */
        private final StringJoiner joiner = new StringJoiner(" ");

        @Override
        public void append(String sql) {
            joiner.add(sql);
        }

        private String getSql() {
            return joiner.toString().trim();
        }

    }

    /**
     * trim、where 的內容：直接相接，同 MyBatis TrimSqlNode.FilteredDynamicContext
     */
    private static final class BufferContext implements Context {

        /**
         * 已收集的內容，trim、where 展開完後整體處理
         */
        private final StringBuilder buffer = new StringBuilder();

        @Override
        public void append(String sql) {
            buffer.append(sql);
        }

    }

    /**
     * foreach 的一次迴圈體：第一段非空白內容之前寫入分隔符，同 MyBatis ForEachSqlNode.PrefixedContext
     */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class PrefixedContext implements Context {

        /**
         * 外層上下文，內容最終寫到這裡
         */
        private final Context delegate;
        /**
         * 分隔符：第一個迴圈體為空串
         */
        private final String prefix;
        /**
         * 分隔符是否已寫入：只在第一段非空白內容之前寫一次
         */
        private boolean prefixApplied;

        @Override
        public void append(String sql) {
            if (!prefixApplied && sql != null && sql.trim().length() > 0) {
                delegate.append(prefix);
                prefixApplied = true;
            }
            delegate.append(sql);
        }

    }

    /**
     * 範本的語法樹節點
     */
    private abstract static class Node {

        /**
         * 按引數值展開，結果寫入 context
         */
        abstract void apply(Evaluation evaluation, Context context);

    }

    /**
     * 一組子節點：標籤的內容，按順序展開
     */
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class MixedNode extends Node {

        /**
         * 按順序展開的子節點
         */
        private final List<Node> children;

        @Override
        void apply(Evaluation evaluation, Context context) {
            for (Node child : children) {
                // 1. when、otherwise 只能由 choose 處理，出現在其它位置報錯
                if (child instanceof WhenNode || child instanceof OtherwiseNode) {
                    throw invalid("<when>、<otherwise> 只能寫在 <choose> 裡");
                }
                // 2. 按順序展開
                child.apply(evaluation, context);
            }
        }

    }

    /**
     * 一段連續的文字：標籤之間的文字，隱式開啟時另有 SQL 的字串、註解、帶引號的識別符號，各段按種類展開後直接相接
     */
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class TextNode extends Node {

        /**
         * 各段的文字
         */
        private final List<String> segments;
        /**
         * 各段的種類：{@link #SEGMENT_XML}、{@link #SEGMENT_STRING}、{@link #SEGMENT_RAW}
         */
        private final List<Integer> kinds;

        private boolean isBlank() {
            for (String segment : segments) {
                if (StrUtil.isNotBlank(segment)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        void apply(Evaluation evaluation, Context context) {
            // 1. 各段按種類展開：RAW 原樣；XML 展開 #{}、${}；STRING 只展開 ${}
            StringBuilder sql = new StringBuilder();
            for (int i = 0; i < segments.size(); i++) {
                int kind = kinds.get(i);
                String segment = segments.get(i);
                sql.append(kind == SEGMENT_RAW ? segment : evaluation.render(segment, kind == SEGMENT_XML));
            }
            // 2. 計入 SQL 長度（超限報錯）後追加
            context.append(evaluation.count(sql.toString()));
        }

    }

    /**
     * if（及 when 裡的條件）：test 成立時展開內容
     */
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class IfNode extends Node {

        /**
         * 標籤名：if 或 when，用於報錯提示
         */
        private final String tag;
        /**
         * 條件表示式
         */
        private final Expr test;
        /**
         * 條件成立時展開的內容
         */
        private final MixedNode body;

        private boolean matches(Evaluation evaluation) {
            return toBoolean(test.eval(evaluation));
        }

        @Override
        void apply(Evaluation evaluation, Context context) {
            // 1. test 成立才展開內容
            if (matches(evaluation)) {
                body.apply(evaluation, context);
            }
        }

    }

    /**
     * when：只在 choose 裡使用，解析時包一層，便於檢查位置
     */
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class WhenNode extends Node {

        /**
         * when 的條件及內容
         */
        private final IfNode node;

        @Override
        void apply(Evaluation evaluation, Context context) {
            // 1. 正常由 choose 取走 node 處理；直接被展開說明位置不對
            throw invalid("<when> 只能寫在 <choose> 裡");
        }

    }

    /**
     * otherwise：只在 choose 裡使用，解析時單獨成節點，便於檢查位置
     */
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class OtherwiseNode extends Node {

        /**
         * otherwise 的內容
         */
        private final MixedNode body;

        @Override
        void apply(Evaluation evaluation, Context context) {
            // 1. 正常由 choose 取走 body 處理；直接被展開說明位置不對
            throw invalid("<otherwise> 只能寫在 <choose> 裡");
        }

    }

    /**
     * choose：只展開第一個成立的 when，都不成立時展開 otherwise
     */
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class ChooseNode extends Node {

        /**
         * 按順序判斷的 when
         */
        private final List<IfNode> whens;
        /**
         * 都不成立時展開的內容，可為 null
         */
        private final MixedNode otherwise;

        @Override
        void apply(Evaluation evaluation, Context context) {
            // 1. 第一個成立的 when，展開後結束
            for (IfNode when : whens) {
                if (when.matches(evaluation)) {
                    when.body.apply(evaluation, context);
                    return;
                }
            }
            // 2. 都不成立時展開 otherwise
            if (otherwise != null) {
                otherwise.apply(evaluation, context);
            }
        }

    }

    /**
     * trim、where，同 MyBatis TrimSqlNode
     */
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class TrimNode extends Node {

        /**
         * 內容非空時加在前面的文字，可為 null
         */
        private final String prefix;
        /**
         * 內容非空時加在後面的文字，可為 null
         */
        private final String suffix;
        /**
         * 要去掉的內容開頭，可為空
         */
        private final List<String> prefixOverrides;
        /**
         * 要去掉的內容結尾，可為空
         */
        private final List<String> suffixOverrides;
        /**
         * 標籤的內容
         */
        private final MixedNode body;

        @Override
        void apply(Evaluation evaluation, Context context) {
            // 1. 內容先展開到緩衝（直接相接），去首尾空白
            BufferContext buffer = new BufferContext();
            body.apply(evaluation, buffer);
            StringBuilder sql = new StringBuilder(buffer.buffer.toString().trim());
            String upper = sql.toString().toUpperCase(Locale.ENGLISH);
            // 2. 內容為空則整段不出現
            if (upper.length() > 0) {
                // 2.1 去掉匹配的開頭
                if (prefixOverrides != null) {
                    for (String override : prefixOverrides) {
                        if (upper.startsWith(override)) {
                            sql.delete(0, override.trim().length());
                            break;
                        }
                    }
                }
                // 2.2 加 prefix
                if (prefix != null) {
                    sql.insert(0, " ").insert(0, evaluation.count(prefix));
                }
                // 2.3 去掉匹配的結尾（按去開頭之前的內容判斷，同 MyBatis）
                if (suffixOverrides != null) {
                    for (String override : suffixOverrides) {
                        if (upper.endsWith(override)) {
                            int length = override.trim().length();
                            sql.delete(sql.length() - length, sql.length());
                            break;
                        }
                    }
                }
                // 2.4 加 suffix
                if (suffix != null) {
                    sql.append(' ').append(evaluation.count(suffix));
                }
            }
            // 3. 追加到外層
            context.append(sql.toString());
        }

    }

    /**
     * foreach，同 MyBatis ForEachSqlNode
     */
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class ForeachNode extends Node {

        /**
         * 集合表示式
         */
        private final Expr collection;
        /**
         * 集合表示式的原文，用於報錯提示
         */
        private final String collectionText;
        /**
         * 目前項的變數名，可為 null
         */
        private final String item;
        /**
         * 目前下標的變數名，可為 null
         */
        private final String index;
        /**
         * 集合非空時加在前面的文字
         */
        private final String open;
        /**
         * 集合非空時加在後面的文字
         */
        private final String close;
        /**
         * 各項之間的分隔文字
         */
        private final String separator;
        /**
         * 集合為 null 時是否當作空集合
         */
        private final boolean nullable;
        /**
         * 每一項展開的內容
         */
        private final MixedNode body;

        @Override
        void apply(Evaluation evaluation, Context context) {
            // 1. 集合：為空時 open、close 都不出現
            Object value = collection.eval(evaluation);
            boolean server = collection instanceof PathExpr && ((PathExpr) collection).isServer(evaluation);
            List<Object[]> entries = toEntries(value);
            if (entries.isEmpty()) {
                return;
            }
            // 1.1 止損：迴圈次數按本次展開共計（含巢狀的內外層），展開前先計入，超過時不再逐項展開
            evaluation.iterate(entries.size());
            // 2. 逐項展開：item、index 只在迴圈體內可見，結束後還原同名的外層變數
            Map<String, Object> saved = new HashMap<>();
            Set<String> savedServer = new HashSet<>();
            for (String name : Arrays.asList(item, index)) {
                if (name != null && evaluation.bindings.containsKey(name)) {
                    saved.put(name, evaluation.bindings.get(name));
                    if (evaluation.serverBindings.contains(name)) {
                        savedServer.add(name);
                    }
                }
            }
            // 2.1 open；之後逐項展開迴圈體，separator 只寫在兩次非空白的迴圈體之間
            if (open != null) {
                context.append(evaluation.count(open));
            }
            boolean first = true;
            for (Object[] entry : entries) {
                String prefix = first || separator == null ? "" : evaluation.count(separator);
                PrefixedContext itemContext = new PrefixedContext(context, prefix);
                if (index != null) {
                    evaluation.bindings.put(index, entry[0]);
                    evaluation.serverBindings.remove(index);
                }
                if (item != null) {
                    evaluation.bindings.put(item, entry[1]);
                    if (server) {
                        evaluation.serverBindings.add(item);
                    } else {
                        evaluation.serverBindings.remove(item);
                    }
                }
                body.apply(evaluation, itemContext);
                if (first) {
                    first = !itemContext.prefixApplied;
                }
            }
            // 3. close
            if (close != null) {
                context.append(evaluation.count(close));
            }
            // 4. 移除 item、index，並還原同名的外層變數
            for (String name : Arrays.asList(item, index)) {
                if (name == null) {
                    continue;
                }
                evaluation.bindings.remove(name);
                evaluation.serverBindings.remove(name);
                if (saved.containsKey(name)) {
                    evaluation.bindings.put(name, saved.get(name));
                    if (savedServer.contains(name)) {
                        evaluation.serverBindings.add(name);
                    }
                }
            }
        }

        /**
         * 集合的各項 [index, item]：Map 按鍵值；集合、陣列按下標；逗號分隔的字串拆分；其它單個值算一項
         */
        private List<Object[]> toEntries(Object value) {
            List<Object[]> entries = new ArrayList<>();
            Object target = unwrap(value);
            if (target == null) {
                if (nullable) {
                    return entries;
                }
                throw invalid("<foreach> 的 collection（" + collectionText + "）為 null，可加 nullable=\"true\" 或先用 <if> 判斷");
            }
            if (target instanceof Map) {
                for (Map.Entry<?, ?> entry : ((Map<?, ?>) target).entrySet()) {
                    entries.add(new Object[]{entry.getKey(), entry.getValue()});
                }
            } else if (target instanceof Iterable || ArrayUtil.isArray(target)) {
                Iterable<?> items = target instanceof Iterable ? (Iterable<?>) target : Arrays.asList(ArrayUtil.wrap(target));
                int i = 0;
                for (Object element : items) {
                    entries.add(new Object[]{i++, element});
                }
            } else if (target instanceof CharSequence) {
                List<Object> items = splitList(target.toString());
                for (int i = 0; i < items.size(); i++) {
                    entries.add(new Object[]{i, items.get(i)});
                }
            } else {
                entries.add(new Object[]{0, target});
            }
            return entries;
        }

    }

    /**
     * bind：把表示式的值繫結為變數，不輸出 SQL
     */
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class BindNode extends Node {

        /**
         * 變數名
         */
        private final String name;
        /**
         * 變數值的表示式
         */
        private final Expr value;

        @Override
        void apply(Evaluation evaluation, Context context) {
            // 1. 求值後繫結為變數，優先於同名引數
            evaluation.bindings.put(name, value.eval(evaluation));
            // 2. bind 的值不是服務端引數，清除可能殘留的服務端標記
            evaluation.serverBindings.remove(name);
        }

    }

    /**
     * 逗號分隔的字串拆成列表，同 {@link AjSqlTemplate} 的 in 列表：去首尾空白，兩側帶單引號的元素去掉引號按字串繫結；空白為空列表
     */
    private static List<Object> splitList(String text) {
        List<Object> items = new ArrayList<>();
        if (StrUtil.isBlank(text)) {
            return items;
        }
        for (String item : StrUtil.split(text, ',')) {
            item = item.trim();
            if (item.length() >= 2 && item.startsWith("'") && item.endsWith("'")) {
                items.add(new QuotedItem(item.substring(1, item.length() - 1).replace("''", "'")));
            } else {
                items.add(item);
            }
        }
        return items;
    }

    // ========== 受限表示式 ==========

    /**
     * 表示式的語法樹節點
     */
    private interface Expr {

        Object eval(Evaluation evaluation);

    }

    /**
     * 引數名或屬性路徑：foreach 判斷是否來自服務端引數時使用
     */
    private static final class PathExpr implements Expr {

        /**
         * 引數名
         */
        private final String root;
        private final List<Object> segments; // String 屬性名；Expr 下標

        private PathExpr(String root, List<Object> segments) {
            this.root = root;
            this.segments = segments;
        }

        private boolean isServer(Evaluation evaluation) {
            return evaluation.isServer(root);
        }

        @Override
        public Object eval(Evaluation evaluation) {
            Object value = evaluation.lookup(root);
            String owner = root;
            for (Object segment : segments) {
                if (value == null) {
                    return null;
                }
                Object target = unwrap(value);
                if (segment instanceof String) {
                    value = property(target, (String) segment, owner);
                    owner = (String) segment;
                    continue;
                }
                Object key = unwrap(((Expr) segment).eval(evaluation));
                value = index(target, key, owner);
            }
            return value;
        }

        private static Object index(Object target, Object key, String owner) {
            if (target instanceof Map) {
                return ((Map<?, ?>) target).get(key == null ? null : key.toString());
            }
            BigDecimal number = toNumber(key);
            if (number == null || number.scale() > 0 && number.stripTrailingZeros().scale() > 0) {
                throw invalid(owner + " 的下標須是整數");
            }
            int i = number.intValue();
            if (target instanceof List) {
                List<?> list = (List<?>) target;
                return i >= 0 && i < list.size() ? list.get(i) : null;
            }
            if (ArrayUtil.isArray(target)) {
                return i >= 0 && i < ArrayUtil.length(target) ? ArrayUtil.get(target, i) : null;
            }
            throw invalid(owner + " 不是列表或物件，不能取下標");
        }

    }

    /**
     * 平鋪的 a or b or …、a and b and …：從左到右依次求值，短路；結果為布林，同 OGNL
     */
    private static final class LogicalExpr implements Expr {

        /**
         * 參與運算的各項
         */
        private final List<Expr> operands;
        /**
         * true 為 or，false 為 and
         */
        private final boolean or;

        private LogicalExpr(List<Expr> operands, boolean or) {
            this.operands = operands;
            this.or = or;
        }

        @Override
        public Object eval(Evaluation evaluation) {
            for (Expr operand : operands) {
                if (toBoolean(operand.eval(evaluation)) == or) {
                    return or;
                }
            }
            return !or;
        }

    }

    /**
     * 平鋪的 a + b - …：從左到右依次計算，同左結合
     */
    private static final class AddExpr implements Expr {

        /**
         * 第一項
         */
        private final Expr first;
        /**
         * 每一項前的運算子：true 為 +，false 為 -
         */
        private final List<Boolean> pluses;
        /**
         * 第一項之後的各項，與 pluses 一一對應
         */
        private final List<Expr> operands;

        private AddExpr(Expr first, List<Boolean> pluses, List<Expr> operands) {
            this.first = first;
            this.pluses = pluses;
            this.operands = operands;
        }

        @Override
        public Object eval(Evaluation evaluation) {
            Object value = first.eval(evaluation);
            for (int i = 0; i < operands.size(); i++) {
                if (pluses.get(i)) {
                    value = plus(unwrap(value), unwrap(operands.get(i).eval(evaluation)));
                } else {
                    BigDecimal left = requireNumber(value, "-");
                    value = left.subtract(requireNumber(operands.get(i).eval(evaluation), "-"));
                }
            }
            return value;
        }

    }

    /**
     * 方法鏈 x.trim().size()…：依次呼叫
     */
    private static final class MethodsExpr implements Expr {

        /**
         * 被呼叫方法的物件表示式
         */
        private final Expr target;
        /**
         * 依次呼叫的方法名
         */
        private final List<String> methods;

        private MethodsExpr(Expr target, List<String> methods) {
            this.target = target;
            this.methods = methods;
        }

        @Override
        public Object eval(Evaluation evaluation) {
            Object value = target.eval(evaluation);
            for (String method : methods) {
                value = invoke(method, unwrap(value));
            }
            return value;
        }

    }

    /**
     * 受限表示式的解析，語法（優先順序從低到高）：
     * <pre>
     * or      := and (('or' | '||') and)*
     * and     := not (('and' | '&amp;&amp;') not)*
     * not     := ('!' | 'not') not | compare
     * compare := add (('==' | '!=' | '&lt;' | '&lt;=' | '&gt;' | '&gt;=' | 'eq' | 'neq' | 'lt' | 'lte' | 'gt' | 'gte') add)?
     * add     := unary (('+' | '-') unary)*
     * unary   := '-' unary | postfix
     * postfix := primary ('.' 名稱 ['()'] | '[' or ']')*      方法只能是 size()、length()、isEmpty()、trim()
     * primary := null | true | false | 數字 | '字串' | "字串" | 名稱 | '(' or ')'
     * </pre>
     * 其它字元（@ # = , { } ; 等）一律報錯，沒有靜態訪問、構造、賦值、任意方法呼叫
     */
    private static final class ExpressionParser {

        /**
         * 允許呼叫的方法
         */
        private static final Set<String> METHODS = new HashSet<>(Arrays.asList("size", "length", "isEmpty", "trim"));
        /**
         * 表示式關鍵字，不能當作變數名
         */
        private static final Set<String> KEYWORDS = new HashSet<>(Arrays.asList("and", "or", "not",
                "eq", "neq", "lt", "lte", "gt", "gte", "null", "true", "false"));

        /**
         * 表示式原文
         */
        private final String text;
        /**
         * 所在標籤名，用於報錯提示
         */
        private final String tag;
        /**
         * 詞法分析得到的記號
         */
        private final List<String> tokens = new ArrayList<>();
        /**
         * 目前解析到的記號下標
         */
        private int index;
        /**
         * 目前巢狀的層數：括號、下標、not、負號，見 {@link #MAX_EXPRESSION_DEPTH}
         */
        private int depth;

        private ExpressionParser(String text, String tag) {
            this.text = text;
            this.tag = tag;
            tokenize();
        }

        private Expr parse() {
            if (tokens.isEmpty()) {
                throw error("表示式為空");
            }
            Expr expr = parseOr();
            if (index < tokens.size()) {
                throw error("多餘的 " + tokens.get(index));
            }
            return expr;
        }

        private void tokenize() {
            int i = 0;
            while (i < text.length()) {
                char c = text.charAt(i);
                if (Character.isWhitespace(c)) {
                    i++;
                } else if (c == '\'' || c == '"') {
                    StringBuilder value = new StringBuilder();
                    int j = i + 1;
                    while (j < text.length() && text.charAt(j) != c) {
                        if (text.charAt(j) == '\\' && j + 1 < text.length()) {
                            j++;
                        }
                        value.append(text.charAt(j++));
                    }
                    if (j >= text.length()) {
                        throw error("字串的引號沒有閉合");
                    }
                    tokens.add("'" + value); // 字串以單引號開頭標記
                    i = j + 1;
                } else if (Character.isDigit(c)) {
                    Matcher matcher = Pattern.compile("[0-9]+(?:\\.[0-9]+)?").matcher(text);
                    matcher.find(i);
                    if (matcher.end() < text.length() && Character.isLetter(text.charAt(matcher.end()))) {
                        throw error("數字 " + matcher.group() + " 後不能緊跟字母");
                    }
                    tokens.add(matcher.group());
                    i = matcher.end();
                } else if (Character.isLetter(c) || c == '_') {
                    int j = i;
                    while (j < text.length() && (Character.isLetterOrDigit(text.charAt(j)) || text.charAt(j) == '_')) {
                        j++;
                    }
                    tokens.add(text.substring(i, j));
                    i = j;
                } else {
                    String two = i + 1 < text.length() ? text.substring(i, i + 2) : "";
                    if (Arrays.asList("==", "!=", "<=", ">=", "&&", "||").contains(two)) {
                        tokens.add(two);
                        i += 2;
                    } else if ("<>!+-().[]".indexOf(c) >= 0) {
                        tokens.add(String.valueOf(c));
                        i++;
                    } else {
                        throw error("不支援字元 " + c + "（只能用引數名、字面量、比較、and/or/not、+ -）");
                    }
                }
            }
        }

        private String peek() {
            return index < tokens.size() ? tokens.get(index) : null;
        }

        private boolean accept(String... candidates) {
            String token = peek();
            for (String candidate : candidates) {
                if (candidate.equals(token)) {
                    index++;
                    return true;
                }
            }
            return false;
        }

        private void expect(String token) {
            if (!accept(token)) {
                throw error("缺少 " + token);
            }
        }

        /**
         * 進入一層巢狀：超過 {@link #MAX_EXPRESSION_DEPTH} 時報錯；與 {@code depth--} 成對使用
         */
        private void enter() {
            if (++depth > MAX_EXPRESSION_DEPTH) {
                throw error("巢狀超過 " + MAX_EXPRESSION_DEPTH + " 層");
            }
        }

        /**
         * 平鋪的 a or b or …、a and b and …、a + b - …、x.trim().size() 各自收成一個節點、求值時迴圈，
         * 不按左結合一層套一層：語法樹的深度只隨括號、not、負號、下標的巢狀增加（受 {@link #MAX_EXPRESSION_DEPTH} 限制），
         * 不隨平鋪的項數增加，求值不會因項數多而棧溢位
         */
        private Expr parseOr() {
            enter();
            Expr first = parseAnd();
            List<Expr> operands = null;
            while (accept("or", "||")) {
                if (operands == null) {
                    operands = new ArrayList<>();
                    operands.add(first);
                }
                operands.add(parseAnd());
            }
            depth--;
            return operands == null ? first : new LogicalExpr(operands, true);
        }

        private Expr parseAnd() {
            Expr first = parseNot();
            List<Expr> operands = null;
            while (accept("and", "&&")) {
                if (operands == null) {
                    operands = new ArrayList<>();
                    operands.add(first);
                }
                operands.add(parseNot());
            }
            return operands == null ? first : new LogicalExpr(operands, false);
        }

        private Expr parseNot() {
            if (accept("!", "not")) {
                enter();
                Expr operand = parseNot();
                depth--;
                return e -> !toBoolean(operand.eval(e));
            }
            return parseCompare();
        }

        private Expr parseCompare() {
            Expr left = parseAdd();
            String op = peek();
            if (op == null) {
                return left;
            }
            switch (op) {
                case "==": case "eq": case "!=": case "neq":
                case "<": case "lt": case "<=": case "lte":
                case ">": case "gt": case ">=": case "gte":
                    index++;
                    break;
                default:
                    return left;
            }
            Expr right = parseAdd();
            String operator = op;
            return e -> compare(operator, unwrap(left.eval(e)), unwrap(right.eval(e)));
        }

        private Expr parseAdd() {
            Expr first = parseUnary();
            List<Boolean> pluses = null;
            List<Expr> operands = null;
            while (true) {
                boolean add = accept("+");
                if (!add && !accept("-")) {
                    return operands == null ? first : new AddExpr(first, pluses, operands);
                }
                if (operands == null) {
                    pluses = new ArrayList<>();
                    operands = new ArrayList<>();
                }
                pluses.add(add);
                operands.add(parseUnary());
            }
        }

        private Expr parseUnary() {
            if (accept("-")) {
                enter();
                Expr operand = parseUnary();
                depth--;
                return e -> requireNumber(operand.eval(e), "-").negate();
            }
            return parsePostfix();
        }

        private Expr parsePostfix() {
            String token = peek();
            if (token == null) {
                throw error("表示式不完整");
            }
            // 1. 引數名開頭的屬性路徑：可以接 .屬性、[下標]、.方法()
            if (isName(token)) {
                index++;
                List<Object> segments = new ArrayList<>();
                while (true) {
                    if (accept("[")) {
                        segments.add(parseOr());
                        expect("]");
                    } else if ("."
                            .equals(peek()) && index + 1 < tokens.size() && isName(tokens.get(index + 1))
                            && !"(".equals(index + 2 < tokens.size() ? tokens.get(index + 2) : null)) {
                        segments.add(tokens.get(index + 1));
                        index += 2;
                    } else {
                        break;
                    }
                }
                return parseMethods(new PathExpr(token, segments));
            }
            // 2. 字面量、括號
            Expr primary = parsePrimary(token);
            return parseMethods(primary);
        }

        private Expr parseMethods(Expr target) {
            List<String> methods = null;
            while (accept(".")) {
                String method = peek();
                if (method == null || !METHODS.contains(method)) {
                    throw error("只能呼叫 size()、length()、isEmpty()、trim()，不支援 " + method);
                }
                index++;
                expect("(");
                expect(")");
                if (methods == null) {
                    methods = new ArrayList<>();
                }
                methods.add(method);
            }
            return methods == null ? target : new MethodsExpr(target, methods);
        }

        private Expr parsePrimary(String token) {
            index++;
            switch (token) {
                case "null":
                    return e -> null;
                case "true":
                    return e -> Boolean.TRUE;
                case "false":
                    return e -> Boolean.FALSE;
                case "(":
                    Expr inner = parseOr();
                    expect(")");
                    return inner;
                default:
                    if (token.startsWith("'")) {
                        String value = token.substring(1);
                        return e -> value;
                    }
                    if (Character.isDigit(token.charAt(0))) {
                        BigDecimal value = new BigDecimal(token);
                        return e -> value;
                    }
                    throw error("不支援 " + token);
            }
        }

        private static boolean isName(String token) {
            return IDENTIFIER.matcher(token).matches() && !KEYWORDS.contains(token);
        }

        private RuntimeException error(String message) {
            return invalid("<" + tag + "> 的表示式 " + text + " 不合法：" + message);
        }

    }

    /**
     * 真假，同 MyBatis ExpressionEvaluator#evaluateBoolean：布林取值，數字非 0 為真，其餘非 null 為真
     */
    private static boolean toBoolean(Object value) {
        Object target = unwrap(value);
        if (target instanceof Boolean) {
            return (Boolean) target;
        }
        if (target instanceof Number) {
            return new BigDecimal(target.toString()).compareTo(BigDecimal.ZERO) != 0;
        }
        return target != null;
    }

    /**
     * 數值：數字，或數字形式的字串；其餘為 null
     */
    private static BigDecimal toNumber(Object value) {
        Object target = unwrap(value);
        if (target instanceof BigDecimal) {
            return (BigDecimal) target;
        }
        if (target instanceof Number) {
            try {
                return new BigDecimal(target.toString());
            } catch (NumberFormatException ex) { // NaN、Infinity
                return null;
            }
        }
        if (target instanceof CharSequence && NUMBER.matcher(target.toString().trim()).matches()) {
            return new BigDecimal(target.toString().trim());
        }
        return null;
    }

    private static BigDecimal requireNumber(Object value, String op) {
        BigDecimal number = toNumber(value);
        if (number == null) {
            throw invalid("運算 " + op + " 需要數字，實際是 " + value);
        }
        return number;
    }

    private static Object plus(Object left, Object right) {
        if (left instanceof CharSequence || right instanceof CharSequence) { // 字串拼接：null 寫作 null，同 OGNL
            String l = String.valueOf(left);
            String r = String.valueOf(right);
            if ((long) l.length() + r.length() > MAX_SQL_LENGTH) { // 止損：bind 在迴圈裡反覆拼接時不會無限變長
                throw invalid("字串拼接超過 " + MAX_SQL_LENGTH + " 個字元");
            }
            return l + r;
        }
        return requireNumber(left, "+").add(requireNumber(right, "+"));
    }

    private static boolean compare(String op, Object left, Object right) {
        switch (op) {
            case "==": case "eq":
                return isEqual(left, right);
            case "!=": case "neq":
                return !isEqual(left, right);
            default:
                break;
        }
        // 大小比較：兩側都是數值時按數值，都是字串時按字典序；有 null 時不成立
        if (left == null || right == null) {
            return false;
        }
        int result;
        BigDecimal l = isNumeric(left, right) ? toNumber(left) : null;
        BigDecimal r = l != null ? toNumber(right) : null;
        if (l != null && r != null) {
            result = l.compareTo(r);
        } else if (left instanceof CharSequence && right instanceof CharSequence) {
            result = left.toString().compareTo(right.toString());
        } else {
            throw invalid("不能比較 " + left + " 與 " + right + " 的大小");
        }
        switch (op) {
            case "<": case "lt":
                return result < 0;
            case "<=": case "lte":
                return result <= 0;
            case ">": case "gt":
                return result > 0;
            default:
                return result >= 0;
        }
    }

    /**
     * 是否按數值比較：至少一側是數字，另一側是數字或數字形式的字串；兩側都是字串時按字串
     */
    private static boolean isNumeric(Object left, Object right) {
        return (left instanceof Number || right instanceof Number) && toNumber(left) != null && toNumber(right) != null;
    }

    private static boolean isEqual(Object left, Object right) {
        if (left == null || right == null) {
            return left == right;
        }
        if (isNumeric(left, right)) {
            return toNumber(left).compareTo(toNumber(right)) == 0;
        }
        if (left instanceof Boolean || right instanceof Boolean) {
            return left.toString().equalsIgnoreCase(right.toString());
        }
        if (left instanceof CharSequence && right instanceof CharSequence) {
            return left.toString().equals(right.toString());
        }
        return left.equals(right);
    }

    /**
     * 允許的四個無參方法
     */
    private static Object invoke(String method, Object target) {
        if (target == null) {
            throw invalid("值為 null，不能呼叫 " + method + "()，請先判斷 != null");
        }
        switch (method) {
            case "size":
                if (target instanceof Collection) {
                    return ((Collection<?>) target).size();
                }
                if (target instanceof Map) {
                    return ((Map<?, ?>) target).size();
                }
                if (ArrayUtil.isArray(target)) {
                    return ArrayUtil.length(target);
                }
                if (target instanceof CharSequence) { // 逗號分隔的列表，與 foreach 一致
                    return splitList(target.toString()).size();
                }
                break;
            case "length":
                if (target instanceof CharSequence) {
                    return ((CharSequence) target).length();
                }
                if (ArrayUtil.isArray(target)) {
                    return ArrayUtil.length(target);
                }
                break;
            case "isEmpty":
                if (target instanceof Collection) {
                    return ((Collection<?>) target).isEmpty();
                }
                if (target instanceof Map) {
                    return ((Map<?, ?>) target).isEmpty();
                }
                if (ArrayUtil.isArray(target)) {
                    return ArrayUtil.length(target) == 0;
                }
                if (target instanceof CharSequence) {
                    return ((CharSequence) target).length() == 0;
                }
                break;
            default: // trim
                if (target instanceof CharSequence) {
                    return target.toString().trim();
                }
                break;
        }
        throw invalid(target + " 不能呼叫 " + method + "()");
    }

}
