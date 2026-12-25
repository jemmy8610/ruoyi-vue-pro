package cn.iocoder.yudao.module.system.service.sms;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.sms.vo.log.SmsLogPageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.sms.SmsLogDO;
import cn.iocoder.yudao.module.system.dal.dataobject.sms.SmsTemplateDO;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 簡訊日誌 Service 介面
 *
 * @author zzf
 * @since 13:48 2021/3/2
 */
public interface SmsLogService {

    /**
     * 建立簡訊日誌
     *
     * @param mobile 手機號碼
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param isSend 是否傳送
     * @param template 簡訊範本
     * @param templateContent 簡訊內容
     * @param templateParams 簡訊引數
     * @return 傳送日誌編號
     */
    Long createSmsLog(String mobile, Long userId, Integer userType, Boolean isSend,
                      SmsTemplateDO template, String templateContent, Map<String, Object> templateParams);

    /**
     * 更新日誌的傳送結果
     *
     * @param id 日誌編號
     * @param success 傳送是否成功
     * @param apiSendCode 簡訊 API 傳送結果的編碼
     * @param apiSendMsg 簡訊 API 傳送失敗的提示
     * @param apiRequestId 簡訊 API 傳送返回的唯一請求 ID
     * @param apiSerialNo 簡訊 API 傳送返回的序號
     */
    void updateSmsSendResult(Long id, Boolean success,
                             String apiSendCode, String apiSendMsg,
                             String apiRequestId, String apiSerialNo);

    /**
     * 更新日誌的接收結果
     *
     * @param id 日誌編號
     * @param apiSerialNo 傳送編號
     * @param success 是否接收成功
     * @param receiveTime 使用者接收時間
     * @param apiReceiveCode API 接收結果的編碼
     * @param apiReceiveMsg API 接收結果的說明
     */
    void updateSmsReceiveResult(Long id, String apiSerialNo, Boolean success,
                                LocalDateTime receiveTime, String apiReceiveCode, String apiReceiveMsg);

    /**
     * 獲得簡訊日誌
     *
     * @param id 日誌編號
     * @return 簡訊日誌
     */
    SmsLogDO getSmsLog(Long id);

    /**
     * 獲得簡訊日誌分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 簡訊日誌分頁
     */
    PageResult<SmsLogDO> getSmsLogPage(SmsLogPageReqVO pageReqVO);

}
