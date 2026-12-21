package cn.iocoder.yudao.module.system.mq.producer.mail;

import cn.iocoder.yudao.module.system.mq.message.mail.MailSendMessage;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.Collection;

/**
 * Mail 郵件相關訊息的 Producer
 *
 * @author wangjingyi
 * @since 2021/4/19 13:33
 */
@Slf4j
@Component
public class MailProducer {

    @Resource
    private ApplicationContext applicationContext;

    /**
     * 傳送 {@link MailSendMessage} 訊息
     *
     * @param sendLogId   傳送日誌編碼
     * @param toMails     接收郵件地址
     * @param ccMails     抄送郵件地址
     * @param bccMails    密送郵件地址
     * @param accountId   郵件帳號編號
     * @param nickname    郵件發件人
     * @param title       郵件標題
     * @param content     郵件內容
     * @param attachments 附件
     */
    public void sendMailSendMessage(Long sendLogId,
                                    Collection<String> toMails, Collection<String> ccMails, Collection<String> bccMails,
                                    Long accountId, String nickname, String title, String content,
                                    File[] attachments) {
        MailSendMessage message = new MailSendMessage()
                .setLogId(sendLogId)
                .setToMails(toMails).setCcMails(ccMails).setBccMails(bccMails)
                .setAccountId(accountId).setNickname(nickname)
                .setTitle(title).setContent(content).setAttachments(attachments);
        applicationContext.publishEvent(message);
    }

}
