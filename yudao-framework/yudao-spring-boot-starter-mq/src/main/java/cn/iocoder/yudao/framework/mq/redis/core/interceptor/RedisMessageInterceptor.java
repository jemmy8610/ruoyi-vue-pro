package cn.iocoder.yudao.framework.mq.redis.core.interceptor;

import cn.iocoder.yudao.framework.mq.redis.core.message.AbstractRedisMessage;

/**
 * {@link AbstractRedisMessage} 訊息攔截器
 * 透過攔截器，作為外掛機制，實現拓展。
 * 例如說，多租戶場景下的 MQ 訊息處理
 *
 * @author 芋道原始碼
 */
public interface RedisMessageInterceptor {

    default void sendMessageBefore(AbstractRedisMessage message) {
    }

    default void sendMessageAfter(AbstractRedisMessage message) {
    }

    default void consumeMessageBefore(AbstractRedisMessage message) {
    }

    default void consumeMessageAfter(AbstractRedisMessage message) {
    }

}
