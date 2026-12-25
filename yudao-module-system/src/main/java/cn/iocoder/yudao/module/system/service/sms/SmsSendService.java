package cn.iocoder.yudao.module.system.service.sms;

import cn.iocoder.yudao.module.system.mq.message.sms.SmsSendMessage;

import java.util.List;
import java.util.Map;

/**
 * 簡訊傳送 Service 介面
 *
 * @author 芋道原始碼
 */
public interface SmsSendService {

    /**
     * 傳送單條簡訊給管理後台的使用者
     *
     * 在 mobile 為空時，使用 userId 載入對應管理員的手機號碼
     *
     * @param mobile 手機號碼
     * @param userId 使用者編號
     * @param templateCode 簡訊範本編號
     * @param templateParams 簡訊範本引數
     * @return 傳送日誌編號
     */
    Long sendSingleSmsToAdmin(String mobile, Long userId,
                              String templateCode, Map<String, Object> templateParams);

    /**
     * 傳送單條簡訊給使用者 APP 的使用者
     *
     * 在 mobile 為空時，使用 userId 載入對應會員的手機號碼
     *
     * @param mobile 手機號碼
     * @param userId 使用者編號
     * @param templateCode 簡訊範本編號
     * @param templateParams 簡訊範本引數
     * @return 傳送日誌編號
     */
    Long sendSingleSmsToMember(String mobile, Long userId,
                               String templateCode, Map<String, Object> templateParams);

    /**
     * 傳送單條簡訊給使用者
     *
     * @param mobile 手機號碼
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param templateCode 簡訊範本編號
     * @param templateParams 簡訊範本引數
     * @return 傳送日誌編號
     */
    Long sendSingleSms(String mobile, Long userId, Integer userType,
                       String templateCode, Map<String, Object> templateParams);

    default void sendBatchSms(List<String> mobiles, List<Long> userIds, Integer userType,
                              String templateCode, Map<String, Object> templateParams) {
        throw new UnsupportedOperationException("暫時不支援該操作，感興趣可以實現該功能喲！");
    }

    /**
     * 執行真正的簡訊傳送
     * 注意，該方法僅僅提供給 MQ Consumer 使用
     *
     * @param message 簡訊
     */
    void doSendSms(SmsSendMessage message);

    /**
     * 接收簡訊的接收結果
     *
     * @param channelCode 渠道編碼
     * @param text 結果內容
     * @throws Throwable 處理失敗時，丟擲異常
     */
    void receiveSmsStatus(String channelCode, String text) throws Throwable;

}
