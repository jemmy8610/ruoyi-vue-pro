package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.redis;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONObject;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_DATABASE;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_HOST;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_PASSWORD;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_PORT;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_SSL;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_USERNAME;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DATA_SOURCE_CONFIG_INVALID;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_PARAM_REQUIRED;

/**
 * AJ-Report Redis 資料來源的連線配置：單例項
 *
 * 由 {@link #of} 從連線配置 JSON（{@code AjDataSourceDO.config}，或儲存、測試連線時提交的配置）轉換並驗證，交給 {@link AjRedisExecutor}。
 * 只在記憶體裡使用，{@link #toString()} 不輸出口令
 *
 * @author 芋道原始碼
 */
@Data
@AllArgsConstructor
public class AjRedisConnectionConfig {

    /**
     * Redis 主機：域名、IPv4、IPv6
     */
    private static final Pattern HOST_PATTERN = Pattern.compile("[\\w.\\-:\\[\\]]+");

    /**
     * 主機
     */
    private String host;
    /**
     * 埠
     */
    private Integer port;
    /**
     * 庫編號
     */
    private Integer database;
    /**
     * 使用者名稱（Redis 6 起的 ACL）；為空時只用口令認證
     */
    private String username;
    /**
     * 口令明文；為空時不認證
     */
    private String password;
    /**
     * 是否 SSL：驗證服務端證書，同 Lettuce 的預設
     */
    private Boolean ssl;

    /**
     * 由連線配置 JSON 轉換並驗證：儲存、測試連線、取數都按同一規則。
     * 主機必填；埠 1 ~ 65535；庫編號為空時為 0；ssl 為空時為 false，否則只能是 true、false
     *
     * @param config 連線配置 JSON
     * @return 連線配置
     */
    public static AjRedisConnectionConfig of(JSONObject config) {
        String host = StrUtil.trim(config.getString(CONFIG_KEY_HOST));
        if (StrUtil.isBlank(host)) {
            throw exception(AJ_PARAM_REQUIRED, CONFIG_KEY_HOST);
        }
        if (!HOST_PATTERN.matcher(host).matches()) { // 主機會拼進 redis:// 地址，不能帶使用者名稱、路徑等
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "主機只能是域名或 IP");
        }
        Integer port = parseInteger(config.getString(CONFIG_KEY_PORT), null);
        if (port == null || port < 1 || port > 65535) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "埠須是 1 ~ 65535 的整數");
        }
        Integer database = parseInteger(config.getString(CONFIG_KEY_DATABASE), 0);
        if (database == null || database < 0) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "資料庫編號須是不小於 0 的整數");
        }
        String ssl = StrUtil.trim(config.getString(CONFIG_KEY_SSL));
        if (StrUtil.isNotEmpty(ssl) && !"true".equals(ssl) && !"false".equals(ssl)) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "ssl 只能是 true 或 false");
        }
        return new AjRedisConnectionConfig(host, port, database, config.getString(CONFIG_KEY_USERNAME),
                config.getString(CONFIG_KEY_PASSWORD), "true".equals(ssl));
    }

    /**
     * 解析整數：為空時返回預設值，不是整數時返回 null
     */
    private static Integer parseInteger(String text, Integer defaultValue) {
        String value = StrUtil.trim(text);
        if (StrUtil.isEmpty(value)) {
            return defaultValue;
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    @Override
    public String toString() { // 不輸出口令
        return "AjRedisConnectionConfig(host=" + host + ", port=" + port + ", database=" + database + ", ssl=" + ssl + ")";
    }

}
