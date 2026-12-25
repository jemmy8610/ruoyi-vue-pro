package cn.iocoder.yudao.framework.websocket.core.sender;

import lombok.Data;

/**
 * WebSocket 本節點投遞的訊息
 *
 * 欄位與 Redis、RocketMQ、Kafka、RabbitMQ 廣播訊息保持一致，便於相互轉換
 *
 * @author 芋道原始碼
 */
@Data
public class WebSocketPushMessage {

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
     * 事件編號，傳送端生成一次，叢集各節點共用，用於日誌排查、前端識別
     *
     * 為空時（舊版本訊息），消費端補一個本地編號
     */
    private String eventId;
    /**
     * 租戶編號
     *
     * 為空表示系統級訊息，不按租戶過濾
     */
    private Long tenantId;
    /**
     * 傳送時間，單位：毫秒
     */
    private Long timestamp;

}
