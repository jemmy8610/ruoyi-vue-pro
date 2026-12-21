package cn.iocoder.yudao.module.system.mq.consumer.sms;

import cn.iocoder.yudao.module.system.mq.message.sms.SmsSendMessage;
import cn.iocoder.yudao.module.system.service.sms.SmsSendService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * 針對 {@link SmsSendMessage} 的消費者
 *
 * @author zzf
 */
@Component
@Slf4j
public class SmsSendConsumer {

    @Resource
    private SmsSendService smsSendService;

    @EventListener
    @Async // Spring Event 預設在 Producer 傳送的執行緒，透過 @Async 實現非同步
    public void onMessage(SmsSendMessage message) {
        log.info("[onMessage][訊息內容({})]", message);
        smsSendService.doSendSms(message);
    }

}
