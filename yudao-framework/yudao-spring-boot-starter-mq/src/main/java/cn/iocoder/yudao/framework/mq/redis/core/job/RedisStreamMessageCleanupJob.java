package cn.iocoder.yudao.framework.mq.redis.core.job;

import cn.iocoder.yudao.framework.mq.redis.core.RedisMQTemplate;
import cn.iocoder.yudao.framework.mq.redis.core.stream.AbstractRedisStreamMessageListener;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.List;

/**
 * Redis Stream 訊息清理任務
 * 用於定期清理已消費的訊息，防止記憶體佔用過大
 *
 * @see <a href="https://www.cnblogs.com/nanxiang/p/16179519.html">記一次 redis stream 資料型別記憶體不釋放問題</a>
 *
 * @author 芋道原始碼
 */
@Slf4j
@AllArgsConstructor
public class RedisStreamMessageCleanupJob {

    /**
     * 業務 MQ（Spring 容器內 AbstractRedisStreamMessageListener）清理任務使用的分散式鎖
     */
    public static final String DEFAULT_CLEANUP_LOCK_KEY = "redis:stream:message-cleanup:lock";

    /**
     * IoT Redis 匯流排清理任務使用的分散式鎖（須與 {@link #DEFAULT_CLEANUP_LOCK_KEY} 區分，否則會共搶一把鎖，
     * 同一時刻只有一側能執行 XTRIM，另一側 Stream 可能無限積壓）
     */
    public static final String IOT_CLEANUP_LOCK_KEY = "redis:stream:message-cleanup:lock:iot";

    /**
     * 保留的訊息數量，預設保留最近 10000 條訊息
     */
    private static final long MAX_COUNT = 10000;

    private final List<AbstractRedisStreamMessageListener<?>> listeners;
    private final RedisMQTemplate redisTemplate;
    private final RedissonClient redissonClient;
    /**
     * Redisson 鎖鍵（多 Bean 註冊清理任務時必須各不相同）
     */
    private final String cleanupLockKey;

    /**
     * 每小時執行一次清理任務
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void cleanup() {
        RLock lock = redissonClient.getLock(cleanupLockKey);
        if (lock.tryLock()) {
            try {
                execute();
            } catch (Exception ex) {
                log.error("[cleanup][執行異常][lockKey={}]", cleanupLockKey, ex);
            } finally {
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        } else {
            log.debug("[cleanup][未取得到鎖，跳過本輪][lockKey={}]", cleanupLockKey);
        }
    }

    /**
     * 執行清理邏輯
     */
    private void execute() {
        StreamOperations<String, Object, Object> ops = redisTemplate.getRedisTemplate().opsForStream();
        listeners.forEach(listener -> {
            try {
                // 使用 XTRIM MAXLEN 精確裁剪（approximate=false），避免 ~ 模式下長期明顯高於上限
                Long trimCount = ops.trim(listener.getStreamKey(), MAX_COUNT, false);
                if (trimCount != null && trimCount > 0) {
                    log.info("[execute][Stream({}) 清理訊息數量({})]", listener.getStreamKey(), trimCount);
                }
            } catch (Exception ex) {
                log.error("[execute][Stream({}) 清理異常]", listener.getStreamKey(), ex);
            }
        });
    }
}