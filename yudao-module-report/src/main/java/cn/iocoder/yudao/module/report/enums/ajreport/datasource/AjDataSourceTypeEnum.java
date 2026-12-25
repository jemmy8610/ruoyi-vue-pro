package cn.iocoder.yudao.module.report.enums.ajreport.datasource;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * AJ-Report 資料來源型別
 *
 * 型別取值、連線表單定義來自 AJ-Report 源的字典 SOURCE_TYPE（V1.0.0__init.sql、V1.4.2__update.sql 的 gaea_dict_item：
 * item_value 為型別取值，item_name 為名稱，sort 為順序，item_extend 為連線表單）。
 * 注意：openGauss、Kingbase 的取值大小寫與源一致
 *
 * 與宿主字典 {@link cn.iocoder.yudao.module.report.enums.DictTypeConstants#AJ_DATA_SOURCE_TYPE} 的分工：
 * 1. 本列舉定義合法取值：每個型別繫結連線方式和連線表單。
 *    字典裡多出的取值一律不認，新增型別只能改程式碼
 * 2. 宿主字典是可用型別的唯一來源：名稱、排序、啟用狀態都取字典，取值必須是本列舉的子集。字典停用或缺少某個取值，
 *    等於關閉該型別；字典為空或讀取失敗時沒有可用型別。新建、修改、測試連線、取數都拒絕未啟用的型別，
 *    見 AjDataSourceServiceImpl#getDataSourceTypeList。本列舉的 name、sort 與初始化 SQL 的種子一致（AjDataSourceTypeDictSeedTest 驗證）
 * 3. 前端列表、搜尋和新增/修改彈窗的型別下拉直接用宿主字典；/report/aj/data-source/type-list 只按型別提供連線表單欄位（全部取本列舉）
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum AjDataSourceTypeEnum implements ArrayValuable<String> {

    MYSQL("mysql", "mysql", 1, Family.JDBC,
            jdbcForm("com.mysql.cj.jdbc.Driver",
                    "jdbc:mysql://127.0.0.1:3306/test_db?useUnicode=true&characterEncoding=UTF-8&serverTimezone=GMT%2B8",
                    "root", "root")),
    ORACLE("oracle", "oracle", 2, Family.JDBC,
            jdbcForm("oracle.jdbc.driver.OracleDriver", "jdbc:oracle:thin:@//localhost:1521/orcl", "root", "root")),
    SQL_SERVER("mssqlserver", "mssqlserver", 3, Family.JDBC,
            jdbcForm("com.microsoft.sqlserver.jdbc.SQLServerDriver",
                    "jdbc:sqlserver://127.0.0.1:1433;DatabaseName=test_db", "root", "root")),
    POSTGRESQL("postgresql", "postgresql", 4, Family.JDBC,
            jdbcForm("org.postgresql.Driver", "jdbc:postgresql://127.0.0.1:5432/pgdb", "root", "root")),
    DAMENG("dameng", "達夢", 11, Family.JDBC,
            jdbcForm("dm.jdbc.driver.DmDriver", "jdbc:dm://127.0.0.1:5236", "SYSDBA", "SYSDBA")),
    OPENGAUSS("openGauss", "openGauss", 12, Family.JDBC,
            jdbcForm("org.opengauss.Driver", "jdbc:opengauss://127.0.0.1:5432/postgres", "gaussdb", "gaussdb")),
    KINGBASE("Kingbase", "人大金倉", 13, Family.JDBC,
            jdbcForm("com.kingbase8.Driver", "jdbc:kingbase8://127.0.0.1:54321/test", "SYSTEM", "123456")),
    /**
     * SAP HANA：SAP 官方驅動 ngdbc（com.sap.cloud.db.jdbc:ngdbc），需在類路徑上；分頁用 LIMIT ? OFFSET ?。
     * 源 !65 只拼 LIMIT .. OFFSET 文字，這裡複用關係型資料來源的繫結值、分頁與總數；通用 jdbc 型別填 jdbc:sap: 連線串時同樣按 HANA 分頁
     */
    SAP_HANA("sap_hana", "SAP HANA", 14, Family.JDBC,
            jdbcForm("com.sap.db.jdbc.Driver", "jdbc:sap://127.0.0.1:30013/?databaseName=HXE", "SYSTEM", "")),
    ELASTIC_SEARCH_SQL("elasticsearch_sql", "elasticsearch_sql", 31, Family.HTTP,
            httpForm("http://10.108.26.164:9200/_xpack/sql?format=json", "POST",
                    "{\"Content-Type\":\"application/json\"}", "{\"query\":\"select 1\"}")),
    KUDU_IMPALA("kudu_impala", "kudu impala", 32, Family.JDBC,
            jdbcForm("com.cloudera.impala.jdbc41.Driver", "jdbc:impala://10.108.3.111:21050/ods", "", "")),
    /**
     * 通用 JDBC：驅動類、連線串由使用者填寫
     */
    JDBC("jdbc", "jdbc", 33, Family.JDBC,
            jdbcForm("com.mysql.cj.jdbc.Driver",
                    "jdbc:mysql://127.0.0.1:3306/test_db?useUnicode=true&characterEncoding=UTF-8&serverTimezone=GMT%2B8",
                    "root", "root")),
    HTTP("http", "http", 34, Family.HTTP,
            httpForm("https://gateway.test.com/api/getdata", "POST",
                    "{\"Content-Type\":\"application/json;charset=UTF-8\"}",
                    "{\"username\":\"admin\",\"password\":\"de12878c0ef5beb7d8848c3af8f54afb\",\"verifyCode\":\"\"}")),
    /**
     * TDengine：預設經 taosAdapter 的 WebSocket 連線（taos-jdbcdriver 的 WebSocketDriver），驅動需在類路徑上。
     * 源 !179 的取值為 TDEngine、預設 REST 驅動；這裡取值統一小寫，預設改為 WebSocket，表單裡仍可改用其他驅動
     */
    TDENGINE("tdengine", "TDengine", 35, Family.JDBC,
            jdbcForm("com.taosdata.jdbc.ws.WebSocketDriver", "jdbc:TAOS-WS://127.0.0.1:6041/資料庫名", "root", "taosdata")),
    /**
     * MongoDB：只讀的文件查詢（collection + filter、projection、sort），見 AjMongoExecutor。
     * 連線地址不帶使用者名稱、口令，帳號、口令單獨填寫（源 !63 的 connectUrl 帶帳號口令）
     */
    MONGODB("mongodb", "MongoDB", 36, Family.MONGODB,
            Collections.unmodifiableList(Arrays.asList(new FormItem("connectUrl", "mongodb://127.0.0.1:27017/?authSource=admin", "連線地址"),
                    new FormItem("database", "test", "資料庫"), new FormItem("username", "", "使用者名稱"),
                    new FormItem("password", "", "密碼")))),
    /**
     * Redis：單例項，只讀單個 key 的字串、列表、雜湊、集合、有序集合，見 AjRedisExecutor（源 !107、!125 用 Jedis）
     */
    REDIS("redis", "Redis", 37, Family.REDIS,
            Collections.unmodifiableList(Arrays.asList(new FormItem("host", "127.0.0.1", "主機"),
                    new FormItem("port", "6379", "埠"), new FormItem("database", "0", "資料庫編號"),
                    new FormItem("username", "", "使用者名稱"), new FormItem("password", "", "密碼"),
                    new FormItem("ssl", "false", "SSL（true/false）"))));

    /**
     * 全部型別值
     */
    public static final String[] ARRAYS = Arrays.stream(values()).map(AjDataSourceTypeEnum::getType).toArray(String[]::new);

    /**
     * 型別取值，即 report_aj_data_source.type 列的值
     */
    private final String type;
    /**
     * 名稱
     */
    private final String name;
    /**
     * 順序
     */
    private final Integer sort;
    /**
     * 連線方式
     */
    private final Family family;
    /**
     * 連線表單定義，原樣來自源字典的 item_extend
     */
    private final List<FormItem> formItems;

    public static AjDataSourceTypeEnum of(String type) {
        return Arrays.stream(values()).filter(item -> item.type.equals(type)).findFirst().orElse(null);
    }

    @Override
    public String[] array() {
        return ARRAYS;
    }

    public boolean isJdbc() {
        return family == Family.JDBC;
    }

    public boolean isHttp() {
        return family == Family.HTTP;
    }

    public boolean isMongodb() {
        return family == Family.MONGODB;
    }

    public boolean isRedis() {
        return family == Family.REDIS;
    }

    public enum Family {
        /**
         * 關係型資料庫，經 JDBC 連線
         */
        JDBC,
        /**
         * HTTP 介面（含 Elasticsearch SQL）
         */
        HTTP,
        /**
         * MongoDB，經 MongoDB Java 驅動連線
         */
        MONGODB,
        /**
         * Redis，經 Redisson 的低層客戶端連線
         */
        REDIS
    }

    /**
     * 連線表單的一項，對應源 item_extend 的元素：label 為設定項的鍵，value 為預設值，labelValue 為顯示名
     */
    @Data
    @AllArgsConstructor
    public static class FormItem {

        /**
         * 設定項的鍵
         */
        private String label;
        /**
         * 預設值
         */
        private String value;
        /**
         * 顯示名
         */
        private String labelValue;

    }

    private static List<FormItem> jdbcForm(String driverName, String jdbcUrl, String username, String password) {
        return Collections.unmodifiableList(Arrays.asList(new FormItem("driverName", driverName, "驅動類"), new FormItem("jdbcUrl", jdbcUrl, "連線串"),
                new FormItem("username", username, "使用者名稱"), new FormItem("password", password, "密碼")));
    }

    private static List<FormItem> httpForm(String apiUrl, String method, String header, String body) {
        return Collections.unmodifiableList(Arrays.asList(new FormItem("apiUrl", apiUrl, "請求路徑"), new FormItem("method", method, "請求方式"),
                new FormItem("header", header, "請求頭"), new FormItem("body", body, "請求體")));
    }

}
