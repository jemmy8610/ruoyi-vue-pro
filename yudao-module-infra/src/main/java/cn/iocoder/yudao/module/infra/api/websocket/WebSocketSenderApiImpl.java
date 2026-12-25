package cn.iocoder.yudao.module.infra.api.websocket;

import cn.iocoder.yudao.framework.websocket.core.sender.WebSocketMessageSender;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * WebSocket 傳送器的 API 實現類
 *
 * @author 芋道原始碼
 */
@Component
public class WebSocketSenderApiImpl implements WebSocketSenderApi {

    @SuppressWarnings("SpringJavaAutowiredFieldsWarningInspection")
    @Autowired(required = false) // 由於 yudao.websocket.enable 設定項，可以關閉 WebSocket 的功能，所以這裡只能不強制注入
    private WebSocketMessageSender webSocketMessageSender;

    @Override
    public void send(Integer userType, Long userId, String messageType, String messageContent) {
        if (webSocketMessageSender == null) {
            return;
        }
        webSocketMessageSender.send(userType, userId, messageType, messageContent);
    }

    @Override
    public void send(Integer userType, String messageType, String messageContent) {
        if (webSocketMessageSender == null) {
            return;
        }
        webSocketMessageSender.send(userType, messageType, messageContent);
    }

    @Override
    public void send(String sessionId, String messageType, String messageContent) {
        if (webSocketMessageSender == null) {
            return;
        }
        webSocketMessageSender.send(sessionId, messageType, messageContent);
    }

}
