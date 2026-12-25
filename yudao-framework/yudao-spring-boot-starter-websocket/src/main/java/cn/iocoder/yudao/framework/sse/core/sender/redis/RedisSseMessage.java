package cn.iocoder.yudao.framework.sse.core.sender.redis;

import cn.iocoder.yudao.framework.mq.redis.core.pubsub.AbstractRedisChannelMessage;
import cn.iocoder.yudao.framework.sse.core.message.SseMessage;
import lombok.Data;

/**
 * Redis 廣播 SSE 的訊息
 *
 * Channel 預設使用類名，與 WebSocket 的 RedisWebSocketMessage 天然隔離
 *
 * @author 芋道原始碼
 */
@Data
public class RedisSseMessage extends AbstractRedisChannelMessage {

    /**
     * SSE 的訊息
     */
    private SseMessage message;

}
