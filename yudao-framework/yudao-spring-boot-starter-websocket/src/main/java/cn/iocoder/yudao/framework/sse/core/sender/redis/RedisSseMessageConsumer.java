package cn.iocoder.yudao.framework.sse.core.sender.redis;

import cn.iocoder.yudao.framework.mq.redis.core.pubsub.AbstractRedisChannelMessageListener;
import lombok.RequiredArgsConstructor;

/**
 * {@link RedisSseMessage} 廣播訊息的消費者，投遞到本節點的 SSE 連線
 *
 * @author 芋道原始碼
 */
@RequiredArgsConstructor
public class RedisSseMessageConsumer extends AbstractRedisChannelMessageListener<RedisSseMessage> {

    private final RedisSseMessageSender redisSseMessageSender;

    @Override
    public void onMessage(RedisSseMessage message) {
        redisSseMessageSender.deliver(message.getMessage());
    }

}
