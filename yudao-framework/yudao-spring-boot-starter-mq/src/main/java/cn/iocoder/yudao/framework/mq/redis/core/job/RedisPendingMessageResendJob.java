package cn.iocoder.yudao.framework.mq.redis.core.job;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.mq.redis.core.RedisMQTemplate;
import cn.iocoder.yudao.framework.mq.redis.core.stream.AbstractRedisStreamMessageListener;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 這個任務用於處理，crash 之後的消費者未消費完的訊息
 */
@Slf4j
@AllArgsConstructor
public class RedisPendingMessageResendJob {

    public static final String DEFAULT_RESEND_LOCK_KEY = "redis:stream:pending-message-resend:lock";

    public static final String IOT_RESEND_LOCK_KEY = "redis:stream:pending-message-resend:lock:iot";

    /**
     * 訊息超時時間，預設 5 分鐘
     *
     * 1. 超時的訊息才會被重新投遞
     * 2. 由於排程任務 1 分鐘一次，訊息超時後不會被立即重投，極端情況下訊息 5 分鐘過期後，再等 1 分鐘才會被掃瞄到
     */
    private static final int EXPIRE_TIME = 5 * 60;

    /**
     * 每個消費者每輪最多掃描的 pending 訊息數量
     *
     * 避免 pending 堆積時，單次 XPENDING 返回過多資料而長時間佔用 Redis；未掃描到的訊息，由後續輪次繼續處理
     */
    private static final int PENDING_BATCH_SIZE = 1000;

    private final List<AbstractRedisStreamMessageListener<?>> listeners;
    private final RedisMQTemplate redisTemplate;
    private final RedissonClient redissonClient;
    private final String resendLockKey;

    /**
     * 一分鐘執行一次,這裡選擇每分鐘的 35 秒執行，是為了避免整點任務過多的問題
     */
    @Scheduled(cron = "35 * * * * ?")
    public void messageResend() {
        RLock lock = redissonClient.getLock(resendLockKey);
        if (lock.tryLock()) {
            try {
                execute();
            } catch (Exception ex) {
                log.error("[messageResend][執行異常][lockKey={}]", resendLockKey, ex);
            } finally {
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        } else {
            log.debug("[messageResend][未取得到鎖，跳過本輪][lockKey={}]", resendLockKey);
        }
    }

    /**
     * 掃描各消費者超時未 ack 的 pending 訊息，重新投遞後 ack 原訊息
     *
     * 訊息體已被裁剪時無法重投，直接 ack，避免 pending 永久滯留。
     *
     * @see <a href="https://gitee.com/zhijiantianya/ruoyi-vue-pro/pulls/480/files">討論</a>
     */
    private void execute() {
        StreamOperations<String, Object, Object> ops = redisTemplate.getRedisTemplate().opsForStream();
        listeners.forEach(listener -> {
            PendingMessagesSummary pendingMessagesSummary = Objects.requireNonNull(ops.pending(listener.getStreamKey(), listener.getGroup()));
            // 每個消費者的 pending 佇列訊息數量
            Map<String, Long> pendingMessagesPerConsumer = pendingMessagesSummary.getPendingMessagesPerConsumer();
            pendingMessagesPerConsumer.forEach((consumerName, pendingMessageCount) -> {
                log.info("[processPendingMessage][消費者({}) 訊息數量({})]", consumerName, pendingMessageCount);
                // 每個消費者的 pending訊息的詳情資訊，分批掃描：https://github.com/YunaiV/ruoyi-vue-pro/issues/1271
                PendingMessages pendingMessages = ops.pending(listener.getStreamKey(), Consumer.from(listener.getGroup(), consumerName),
                        Range.unbounded(), Math.min(pendingMessageCount, PENDING_BATCH_SIZE));
                if (pendingMessages.isEmpty()) {
                    return;
                }
                pendingMessages.forEach(pendingMessage -> {
                    // 取得訊息上一次傳遞到 consumer 的時間,
                    long lastDelivery = pendingMessage.getElapsedTimeSinceLastDelivery().getSeconds();
                    if (lastDelivery < EXPIRE_TIME){
                        return;
                    }
                    // 取得指定 id 的訊息體
                    List<MapRecord<String, Object, Object>> records = ops.range(listener.getStreamKey(),
                            Range.of(Range.Bound.inclusive(pendingMessage.getIdAsString()), Range.Bound.inclusive(pendingMessage.getIdAsString())));
                    if (CollUtil.isEmpty(records)) {
                        // 訊息體已不存在（例如被 RedisStreamMessageCleanupJob 裁剪），無法重新投遞，直接 ack 避免 pending 永久滯留
                        redisTemplate.getRedisTemplate().opsForStream().acknowledge(listener.getStreamKey(),
                                listener.getGroup(), pendingMessage.getId());
                        log.warn("[processPendingMessage][訊息({}) 的訊息體已不存在，無法重新投遞，直接 ack]",
                                pendingMessage.getIdAsString());
                        return;
                    }
                    // 重新投遞訊息
                    redisTemplate.getRedisTemplate().opsForStream().add(StreamRecords.newRecord()
                            .ofObject(records.get(0).getValue()) // 設定內容
                            .withStreamKey(listener.getStreamKey()));
                    // ack 訊息消費完成
                    redisTemplate.getRedisTemplate().opsForStream().acknowledge(listener.getGroup(), records.get(0));
                    log.info("[processPendingMessage][訊息({})重新投遞成功]", records.get(0).getId());
                });
            });
        });
    }
}
