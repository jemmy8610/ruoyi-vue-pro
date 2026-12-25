package cn.iocoder.yudao.framework.mq.redis.core.message;

import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * Redis 訊息抽象基類
 *
 * @author 芋道原始碼
 */
@Data
public abstract class AbstractRedisMessage {

    /**
     * 頭
     */
    private Map<String, String> headers = new HashMap<>();

    public String getHeader(String key) {
        return headers.get(key);
    }

    public void addHeader(String key, String value) {
        headers.put(key, value);
    }

}
