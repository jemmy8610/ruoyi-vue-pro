package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import com.alibaba.fastjson2.JSONObject;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_PARAM_REQUIRED;

/**
 * AJ-Report 資料來源執行器：按 {@link AjDataSourceTypeEnum.Family} 各有一個實現，負責該類資料來源的配置驗證、測試連線、取數
 *
 * 由 AjDataSourceService 按 family 路由呼叫；執行器不依賴任何 Service，型別驗證、字典啟停由呼叫方負責。
 * 沒有安裝驅動的執行器（如 MongoDB）不建立 Bean，呼叫方找不到執行器時統一提示缺驅動
 *
 * @author 芋道原始碼
 */
public interface AjDataSourceExecutor {

    /**
     * @return 負責的資料來源大類
     */
    AjDataSourceTypeEnum.Family getFamily();

    /**
     * 驗證儲存、測試連線時提交的連線配置：必填項、格式等；不建立連線，不發請求
     *
     * @param type   資料來源型別，屬於 {@link #getFamily()}
     * @param config 提交的連線配置
     */
    void validateConfig(AjDataSourceTypeEnum type, JSONObject config);

    /**
     * 按提交的連線配置測試連線，失敗時丟擲業務異常；呼叫前已經 {@link #validateConfig}
     *
     * @param type   資料來源型別，屬於 {@link #getFamily()}
     * @param config 提交的連線配置
     */
    void testConnection(AjDataSourceTypeEnum type, JSONObject config);

    /**
     * 取數：按連線配置執行資料集的查詢，分頁按各型別自己的規則
     *
     * @param dataSourceId 資料來源編號，關係型按它複用連線池；HTTP 資料集沒有資料來源，為 null
     * @param type         資料來源型別，屬於 {@link #getFamily()}
     * @param config       連線配置：已儲存的資料來源設定，不呼叫 {@link #validateConfig}（只有 Redis 轉換時同儲存時驗證）；
     *                     HTTP 資料集為資料集自身的請求資訊
     * @param query        取數請求
     * @return 資料；分頁時 total 為總數
     */
    PageResult<JSONObject> query(Long dataSourceId, AjDataSourceTypeEnum type, JSONObject config, AjDataSourceQuery query);

    /**
     * 驗證配置的必填項：值不能為空白
     *
     * @param config 連線配置
     * @param key    鍵
     */
    static void requireKey(JSONObject config, String key) {
        if (StrUtil.isBlank(config.getString(key))) {
            throw exception(AJ_PARAM_REQUIRED, key);
        }
    }

}
