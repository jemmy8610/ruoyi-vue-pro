package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.mongodb;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONObject;
import lombok.AllArgsConstructor;
import lombok.Data;

import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_CONNECT_URL;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_DATABASE;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_PASSWORD;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_USERNAME;

/**
 * AJ-Report MongoDB 資料來源的連線配置
 *
 * 由 {@link #of} 從連線配置 JSON（{@code AjDataSourceDO.config}，或測試連線時提交的配置）轉換，交給 {@link AjMongoExecutor}。
 * 連線地址不帶使用者名稱、口令（儲存、測試時驗證），帳號、口令分欄位儲存；只在記憶體裡使用，{@link #toString()} 不輸出連線地址和口令
 *
 * @author 芋道原始碼
 */
@Data
@AllArgsConstructor
public class AjMongoConnectionConfig {

    /**
     * 連線地址，mongodb:// 或 mongodb+srv:// 開頭，不帶使用者名稱、口令
     */
    private String connectUrl;
    /**
     * 查詢的資料庫
     */
    private String database;
    /**
     * 使用者名稱；為空時不認證
     */
    private String username;
    /**
     * 口令明文
     */
    private String password;

    /**
     * 由連線配置 JSON 轉換：連線地址、資料庫去首尾空白；不驗證（儲存、測試連線時由 {@link AjMongoExecutor#validateConfig} 驗證）
     *
     * @param config 連線配置 JSON
     * @return 連線配置
     */
    public static AjMongoConnectionConfig of(JSONObject config) {
        return new AjMongoConnectionConfig(StrUtil.trim(config.getString(CONFIG_KEY_CONNECT_URL)),
                StrUtil.trim(config.getString(CONFIG_KEY_DATABASE)), config.getString(CONFIG_KEY_USERNAME),
                config.getString(CONFIG_KEY_PASSWORD));
    }

    @Override
    public String toString() { // 不輸出連線地址、口令
        return "AjMongoConnectionConfig(database=" + database + ")";
    }

}
