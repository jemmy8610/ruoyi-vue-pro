package cn.iocoder.yudao.framework.mq.redis.core.stream;

import cn.iocoder.yudao.framework.mq.redis.core.message.AbstractRedisMessage;
import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * Redis Stream Message 抽象類
 *
 * @author 芋道原始碼
 */
public abstract class AbstractRedisStreamMessage extends AbstractRedisMessage {

    /**
     * 獲得 Redis Stream Key，預設使用類名
     *
     * @return Channel
     */
    @JsonIgnore // 避免序列化
    public String getStreamKey() {
        return getClass().getSimpleName();
    }

}
