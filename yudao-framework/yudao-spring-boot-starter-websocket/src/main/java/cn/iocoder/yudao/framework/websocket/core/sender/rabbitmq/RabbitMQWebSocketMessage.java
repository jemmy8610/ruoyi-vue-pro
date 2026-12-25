package cn.iocoder.yudao.framework.websocket.core.sender.rabbitmq;

import lombok.Data;

import java.io.Serializable;

/**
 * RabbitMQ 廣播 WebSocket 的訊息
 *
 * @author 芋道原始碼
 */
@Data
public class RabbitMQWebSocketMessage implements Serializable {

    /**
     * Session 編號
     */
    private String sessionId;
    /**
     * 使用者型別
     */
    private Integer userType;
    /**
     * 使用者編號
     */
    private Long userId;

    /**
     * 訊息型別
     */
    private String messageType;
    /**
     * 訊息內容
     */
    private String messageContent;

    /**
     * 事件編號
     */
    private String eventId;
    /**
     * 租戶編號
     */
    private Long tenantId;
    /**
     * 傳送時間，單位：毫秒
     */
    private Long timestamp;

}
