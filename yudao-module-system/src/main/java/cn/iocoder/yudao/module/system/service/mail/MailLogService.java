package cn.iocoder.yudao.module.system.service.mail;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.log.MailLogPageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.mail.MailAccountDO;
import cn.iocoder.yudao.module.system.dal.dataobject.mail.MailLogDO;
import cn.iocoder.yudao.module.system.dal.dataobject.mail.MailTemplateDO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 郵件日誌 Service 介面
 *
 * @author wangjingyi
 * @since 2022-03-21
 */
public interface MailLogService {

    /**
     * 郵件日誌分頁
     *
     * @param pageVO 分頁引數
     * @return 分頁結果
     */
    PageResult<MailLogDO> getMailLogPage(MailLogPageReqVO pageVO);

    /**
     * 獲得指定編號的郵件日誌
     *
     * @param id 日誌編號
     * @return 郵件日誌
     */
    MailLogDO getMailLog(Long id);

    /**
     * 建立郵件日誌
     *
     * @param userId          使用者編碼
     * @param userType        使用者型別
     * @param toMails         收件人郵件
     * @param ccMails         收件人郵件
     * @param bccMails        收件人郵件
     * @param account         郵件帳號資訊
     * @param template        模版資訊
     * @param templateContent 模版內容
     * @param templateParams  模版引數
     * @param isSend          是否傳送成功
     * @return 日誌編號
     */
    Long createMailLog(Long userId, Integer userType,
                       Collection<String> toMails, Collection<String> ccMails, Collection<String> bccMails,
                       MailAccountDO account, MailTemplateDO template,
                       String templateContent, Map<String, Object> templateParams, Boolean isSend);

    /**
     * 更新郵件傳送結果
     *
     * @param logId  日誌編號
     * @param messageId 傳送後的訊息編號
     * @param exception 傳送異常
     */
    void updateMailSendResult(Long logId, String messageId, Exception exception);

}
