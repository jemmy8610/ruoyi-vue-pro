package cn.iocoder.yudao.module.system.mq.consumer.mail;

import cn.iocoder.yudao.module.system.mq.message.mail.MailSendMessage;
import cn.iocoder.yudao.module.system.service.mail.MailSendService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * 針對 {@link MailSendMessage} 的消費者
 *
 * @author 芋道原始碼
 */
@Component
@Slf4j
public class MailSendConsumer {

    @Resource
    private MailSendService mailSendService;

    @EventListener
    @Async // Spring Event 預設在 Producer 傳送的執行緒，透過 @Async 實現非同步
    public void onMessage(MailSendMessage message) {
        log.info("[onMessage][訊息內容({})]", message);
        mailSendService.doSendMail(message);
    }

}
