package cn.iocoder.yudao.module.system.service.mail;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.module.system.mq.message.mail.MailSendMessage;

import java.io.File;
import java.util.Collection;
import java.util.Map;

/**
 * 郵件傳送 Service 介面
 *
 * @author wangjingyi
 * @since 2022-03-21
 */
public interface MailSendService {

    /**
     * 傳送單條郵件給管理後台的使用者
     *
     * @param userId 使用者編碼
     * @param toMails 收件信箱
     * @param ccMails 抄送信箱
     * @param bccMails 密送信箱
     * @param templateCode 郵件範本編碼
     * @param templateParams 郵件範本引數
     * @param attachments 附件
     * @return 傳送日誌編號
     */
    default Long sendSingleMailToAdmin(Long userId,
                                       Collection<String> toMails, Collection<String> ccMails, Collection<String> bccMails,
                                       String templateCode, Map<String, Object> templateParams,
                                       File... attachments) {
        return sendSingleMail(toMails, ccMails, bccMails, userId, UserTypeEnum.ADMIN.getValue(),
                templateCode, templateParams, attachments);
    }

    /**
     * 傳送單條郵件給使用者 APP 的使用者
     *
     * @param userId 使用者編碼
     * @param toMails 收件信箱
     * @param ccMails 抄送信箱
     * @param bccMails 密送信箱
     * @param templateCode 郵件範本編碼
     * @param templateParams 郵件範本引數
     * @param attachments 附件
     * @return 傳送日誌編號
     */
    default Long sendSingleMailToMember(Long userId,
                                        Collection<String> toMails, Collection<String> ccMails, Collection<String> bccMails,
                                        String templateCode, Map<String, Object> templateParams,
                                        File... attachments) {
        return sendSingleMail(toMails, ccMails, bccMails, userId, UserTypeEnum.MEMBER.getValue(),
                templateCode, templateParams, attachments);
    }

    /**
     * 傳送單條郵件
     *
     * @param toMails 收件信箱
     * @param ccMails 抄送信箱
     * @param bccMails 密送信箱
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param templateCode 郵件範本編碼
     * @param templateParams 郵件範本引數
     * @param attachments 附件
     * @return 傳送日誌編號
     */
    Long sendSingleMail(Collection<String> toMails, Collection<String> ccMails, Collection<String> bccMails,
                        Long userId, Integer userType,
                        String templateCode, Map<String, Object> templateParams,
                        File... attachments);

    /**
     * 執行真正的郵件傳送
     * 注意，該方法僅僅提供給 MQ Consumer 使用
     *
     * @param message 郵件
     */
    void doSendMail(MailSendMessage message);

}
