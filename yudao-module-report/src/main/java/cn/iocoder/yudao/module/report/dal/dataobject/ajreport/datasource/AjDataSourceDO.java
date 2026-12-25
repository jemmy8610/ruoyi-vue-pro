package cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.*;

/**
 * AJ 資料來源 DO
 *
 * @author 芋道原始碼
 */
@TableName("report_aj_data_source")
@KeySequence("report_aj_data_source_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AjDataSourceDO extends BaseDO {

    /**
     * {@link #config} 的最大長度，與表欄位長度一致
     */
    public static final int CONFIG_MAX_LENGTH = 2048;

    /**
     * {@link #config} 的鍵：驅動類名，關係型資料來源使用
     */
    public static final String CONFIG_KEY_DRIVER_NAME = "driverName";
    /**
     * {@link #config} 的鍵：JDBC 地址，關係型資料來源使用
     */
    public static final String CONFIG_KEY_JDBC_URL = "jdbcUrl";
    /**
     * {@link #config} 的鍵：使用者名稱，關係型資料來源使用
     */
    public static final String CONFIG_KEY_USERNAME = "username";
    /**
     * {@link #config} 的鍵：口令；詳情介面一律置空
     */
    public static final String CONFIG_KEY_PASSWORD = "password";
    /**
     * {@link #config} 的鍵：請求地址，HTTP 類資料來源使用
     */
    public static final String CONFIG_KEY_API_URL = "apiUrl";
    /**
     * {@link #config} 的鍵：請求方式，HTTP 類資料來源使用
     */
    public static final String CONFIG_KEY_METHOD = "method";
    /**
     * {@link #config} 的鍵：請求頭 JSON，HTTP 類資料來源使用
     */
    public static final String CONFIG_KEY_HEADER = "header";
    /**
     * {@link #config} 的鍵：請求體，HTTP 類資料來源使用
     */
    public static final String CONFIG_KEY_BODY = "body";
    /**
     * {@link #config} 的鍵：第三方權限驗證，HTTP 資料來源可選，沒有時同源直接發請求。
     *
     * JSON 物件：請求地址、請求方式、請求頭、請求體同上面的 apiUrl、method、header、body，另有 AUTH_KEY_ 開頭的鍵；
     * 取數、測試連線時先發權限驗證請求，從 JSON 響應中取出權杖，寫入業務請求的請求頭。詳情介面不返回其中的 header、body
     */
    public static final String CONFIG_KEY_AUTH = "auth";
    /**
     * {@link #CONFIG_KEY_AUTH} 的鍵：權杖在權限驗證響應中的路徑，例如說 data.token、data.list[0].token
     */
    public static final String AUTH_KEY_TOKEN_PATH = "tokenPath";
    /**
     * {@link #CONFIG_KEY_AUTH} 的鍵：寫入權杖的請求頭名稱，例如說 Authorization
     */
    public static final String AUTH_KEY_TOKEN_HEADER = "tokenHeader";
    /**
     * {@link #CONFIG_KEY_AUTH} 的鍵：權杖字首，可空，例如說「Bearer 」
     */
    public static final String AUTH_KEY_TOKEN_PREFIX = "tokenPrefix";
    /**
     * {@link #config} 的鍵：連線地址，MongoDB 使用；不能帶使用者名稱、口令
     */
    public static final String CONFIG_KEY_CONNECT_URL = "connectUrl";
    /**
     * {@link #config} 的鍵：資料庫，MongoDB 為庫名，Redis 為庫編號
     */
    public static final String CONFIG_KEY_DATABASE = "database";
    /**
     * {@link #config} 的鍵：主機，Redis 使用
     */
    public static final String CONFIG_KEY_HOST = "host";
    /**
     * {@link #config} 的鍵：埠，Redis 使用
     */
    public static final String CONFIG_KEY_PORT = "port";
    /**
     * {@link #config} 的鍵：是否 SSL（true、false），Redis 使用
     */
    public static final String CONFIG_KEY_SSL = "ssl";

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 資料來源編碼，唯一，建立後不可修改
     */
    private String code;
    /**
     * 資料來源名稱
     */
    private String name;
    /**
     * 資料來源描述
     */
    private String description;
    /**
     * 資料來源型別
     *
     * 列舉 {@link AjDataSourceTypeEnum}
     */
    private String type;
    /**
     * 連線配置 JSON
     *
     * 結構隨 {@link #type} 變化，鍵見 CONFIG_KEY_ 開頭的常量；直接以 JSON 原文儲存（不加密），詳情介面不返回 password；
     * 長度不超過 {@link #CONFIG_MAX_LENGTH}，由請求 VO 驗證
     */
    private String config;
    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}；關閉的資料來源不出現在精簡列表裡
     */
    private Integer status;
    /**
     * 版本號，樂觀鎖
     */
    @Version
    private Integer version;

}
