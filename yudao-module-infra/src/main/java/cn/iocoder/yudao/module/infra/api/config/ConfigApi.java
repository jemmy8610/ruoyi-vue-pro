package cn.iocoder.yudao.module.infra.api.config;

/**
 * 參數設定 API 介面
 *
 * @author 芋道原始碼
 */
public interface ConfigApi {


    /**
     * 根據參數鍵查詢參數值
     *
     * @param key 參數鍵
     * @return 參數值
     */
    String getConfigValueByKey(String key);

}
