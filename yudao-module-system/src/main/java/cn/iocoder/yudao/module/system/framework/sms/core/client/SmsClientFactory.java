package cn.iocoder.yudao.module.system.framework.sms.core.client;

import cn.iocoder.yudao.module.system.framework.sms.core.property.SmsChannelProperties;

/**
 * 簡訊客戶端的工廠介面
 *
 * @author zzf
 * @since 2021/1/28 14:01
 */
public interface SmsClientFactory {

    /**
     * 獲得簡訊 Client
     *
     * @param channelId 渠道編號
     * @return 簡訊 Client
     */
    SmsClient getSmsClient(Long channelId);

    /**
     * 獲得簡訊 Client
     *
     * @param channelCode 渠道編碼
     * @return 簡訊 Client
     */
    SmsClient getSmsClient(String channelCode);

    /**
     * 建立簡訊 Client
     *
     * @param properties 配置物件
     * @return 簡訊 Client
     */
    SmsClient createOrUpdateSmsClient(SmsChannelProperties properties);

}
