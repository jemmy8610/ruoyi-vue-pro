package cn.iocoder.yudao.module.infra.api.sse;

import cn.iocoder.yudao.framework.sse.core.sender.SseMessageSender;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * SSE 傳送器的 API 實現類
 *
 * @author 芋道原始碼
 */
@Component
public class SseSenderApiImpl implements SseSenderApi {

    @SuppressWarnings("SpringJavaAutowiredFieldsWarningInspection")
    @Autowired(required = false) // 由於 yudao.sse.enable 設定項預設關閉 SSE 的功能，所以這裡只能不強制注入
    private SseMessageSender sseMessageSender;

    @Override
    public void send(Integer userType, Long userId, String messageType, String messageContent) {
        if (sseMessageSender == null) {
            return;
        }
        sseMessageSender.send(userType, userId, messageType, messageContent);
    }

    @Override
    public void send(Integer userType, String messageType, String messageContent) {
        if (sseMessageSender == null) {
            return;
        }
        sseMessageSender.send(userType, messageType, messageContent);
    }

    @Override
    public void send(String connectionId, String messageType, String messageContent) {
        if (sseMessageSender == null) {
            return;
        }
        sseMessageSender.send(connectionId, messageType, messageContent);
    }

}
