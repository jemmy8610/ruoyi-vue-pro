package cn.iocoder.yudao.framework.sse.core.message;

import lombok.Data;

/**
 * SSE 的訊息
 *
 * 本節點投遞，以及 RocketMQ、Kafka、RabbitMQ 廣播時使用；Redis 廣播時包裝為 RedisSseMessage
 *
 * @author 芋道原始碼
 */
@Data
public class SseMessage {

    /**
     * SSE 連線編號，以 sse: 開頭
     */
    private String connectionId;
    /**
     * 使用者型別
     */
    private Integer userType;
    /**
     * 使用者編號
     */
    private Long userId;

    /**
     * 訊息型別，作為 SSE 的 event 名
     */
    private String messageType;
    /**
     * 訊息內容
     */
    private String messageContent;

    /**
     * 事件編號，傳送端生成一次，叢集各節點共用，用於日誌排查、前端識別
     */
    private String eventId;
    /**
     * 租戶編號，為空表示系統級訊息，不按租戶過濾
     */
    private Long tenantId;
    /**
     * 傳送時間，單位：毫秒
     */
    private Long timestamp;

}
