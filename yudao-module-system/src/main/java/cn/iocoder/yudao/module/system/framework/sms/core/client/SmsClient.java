package cn.iocoder.yudao.module.system.framework.sms.core.client;

import cn.iocoder.yudao.framework.common.core.KeyValue;
import cn.iocoder.yudao.module.system.framework.sms.core.client.dto.SmsReceiveRespDTO;
import cn.iocoder.yudao.module.system.framework.sms.core.client.dto.SmsSendRespDTO;
import cn.iocoder.yudao.module.system.framework.sms.core.client.dto.SmsTemplateRespDTO;

import java.util.List;

/**
 * 簡訊客戶端，用於對接各簡訊平台的 SDK，實現簡訊傳送等功能
 *
 * @author zzf
 * @since 2021/1/25 14:14
 */
public interface SmsClient {

    /**
     * 獲得渠道編號
     *
     * @return 渠道編號
     */
    Long getId();

    /**
     * 傳送訊息
     *
     * @param logId 日誌編號
     * @param mobile 手機號碼
     * @param apiTemplateId 簡訊 API 的範本編號
     * @param templateParams 簡訊範本引數。透過 List 陣列，保證引數的順序
     * @return 簡訊傳送結果
     */
    SmsSendRespDTO sendSms(Long logId, String mobile, String apiTemplateId,
                           List<KeyValue<String, Object>> templateParams) throws Throwable;

    /**
     * 解析接收簡訊的接收結果
     *
     * @param text 結果
     * @return 結果內容
     * @throws Throwable 當解析 text 發生異常時，則會丟擲異常
     */
    List<SmsReceiveRespDTO> parseSmsReceiveStatus(String text) throws Throwable;

    /**
     * 查詢指定的簡訊範本
     *
     * 如果查詢失敗，則返回 null 空
     *
     * @param apiTemplateId 簡訊 API 的範本編號
     * @return 簡訊範本
     */
    SmsTemplateRespDTO getSmsTemplate(String apiTemplateId) throws Throwable;

}
