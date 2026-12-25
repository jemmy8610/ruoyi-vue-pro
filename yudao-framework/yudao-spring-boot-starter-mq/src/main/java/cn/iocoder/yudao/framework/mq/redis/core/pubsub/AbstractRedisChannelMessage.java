package cn.iocoder.yudao.framework.mq.redis.core.pubsub;

import cn.iocoder.yudao.framework.mq.redis.core.message.AbstractRedisMessage;
import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * Redis Channel Message 抽象類
 *
 * @author 芋道原始碼
 */
public abstract class AbstractRedisChannelMessage extends AbstractRedisMessage {

    /**
     * 獲得 Redis Channel，預設使用類名
     *
     * @return Channel
     */
    @JsonIgnore // 避免序列化。原因是，Redis 釋出 Channel 訊息的時候，已經會指定。
    public String getChannel() {
        return getClass().getSimpleName();
    }

}
