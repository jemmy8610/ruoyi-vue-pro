package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import com.alibaba.fastjson2.JSONObject;
import lombok.AllArgsConstructor;
import lombok.Data;

import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_DRIVER_NAME;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_JDBC_URL;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_PASSWORD;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_USERNAME;

/**
 * AJ-Report 關係型資料來源的連線配置
 *
 * 由 {@link #of} 從連線配置 JSON（{@code AjDataSourceDO.config}，或測試連線時提交的配置）轉換，交給 {@link AjJdbcManager} 建連線池、測試連線。
 * 只在記憶體裡使用：不落庫、不返回前端、不寫日誌（{@link #toString()} 不輸出連線串和口令）。
 * 不放進 DO：DO 的 config 是 JSON 原文，結構隨型別變化；本類只是執行時的連線引數
 *
 * @author 芋道原始碼
 */
@Data
@AllArgsConstructor
public class AjJdbcConnectionConfig {

    /**
     * 資料來源型別，AjDataSourceTypeEnum 的 type
     */
    private String sourceType;
    /**
     * JDBC 驅動類名
     */
    private String driverName;
    /**
     * JDBC 連線串
     */
    private String jdbcUrl;
    /**
     * 使用者名稱
     */
    private String username;
    /**
     * 口令明文
     */
    private String password;

    /**
     * 由連線配置 JSON 轉換：驅動類、連線串去首尾空白；不驗證必填項（儲存、測試連線時由 {@link AjJdbcManager#validateConfig} 驗證）
     *
     * @param type   資料來源型別
     * @param config 連線配置 JSON
     * @return 連線配置
     */
    public static AjJdbcConnectionConfig of(AjDataSourceTypeEnum type, JSONObject config) {
        return new AjJdbcConnectionConfig(type.getType(), StrUtil.trim(config.getString(CONFIG_KEY_DRIVER_NAME)),
                StrUtil.trim(config.getString(CONFIG_KEY_JDBC_URL)), config.getString(CONFIG_KEY_USERNAME), config.getString(CONFIG_KEY_PASSWORD));
    }

    @Override
    public String toString() { // 不輸出口令
        return "AjJdbcConnectionConfig(sourceType=" + sourceType + ", driverName=" + driverName + ")";
    }

}
