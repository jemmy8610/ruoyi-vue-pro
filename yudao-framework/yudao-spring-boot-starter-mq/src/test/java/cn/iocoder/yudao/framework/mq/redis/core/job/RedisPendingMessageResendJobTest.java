package cn.iocoder.yudao.framework.mq.redis.core.job;

import cn.iocoder.yudao.framework.mq.redis.core.RedisMQTemplate;
import cn.iocoder.yudao.framework.mq.redis.core.stream.AbstractRedisStreamMessage;
import cn.iocoder.yudao.framework.mq.redis.core.stream.AbstractRedisStreamMessageListener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.Record;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StreamOperations;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static java.util.Collections.singletonList;
import static java.util.Collections.singletonMap;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * {@link RedisPendingMessageResendJob} 的單元測試類
 *
 * @author 芋道原始碼
 */
@ExtendWith(MockitoExtension.class)
public class RedisPendingMessageResendJobTest {

    private static final String STREAM_KEY = "test_stream";
    private static final String GROUP = "test_group";
    private static final String CONSUMER_NAME = "test_consumer";

    private RedisPendingMessageResendJob resendJob;

    @Mock
    private RedisMQTemplate redisMQTemplate;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private StreamOperations<String, Object, Object> streamOperations;
    @Mock
    private RedissonClient redissonClient;
    @Mock
    private RLock lock;

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void setUp() {
        AbstractRedisStreamMessageListener<?> listener = new AbstractRedisStreamMessageListener<>(STREAM_KEY, GROUP) {

            @Override
            public void onMessage(AbstractRedisStreamMessage message) {
            }

        };
        resendJob = new RedisPendingMessageResendJob(singletonList(listener), redisMQTemplate, redissonClient,
                RedisPendingMessageResendJob.DEFAULT_RESEND_LOCK_KEY);
        // mock 分散式鎖
        when(redissonClient.getLock(eq(RedisPendingMessageResendJob.DEFAULT_RESEND_LOCK_KEY))).thenReturn(lock);
        when(lock.tryLock()).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        // mock Redis Stream 操作
        when(redisMQTemplate.getRedisTemplate()).thenReturn((RedisTemplate) redisTemplate);
        when(redisTemplate.opsForStream()).thenReturn((StreamOperations) streamOperations);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testMessageResend_success() {
        // mock 資料：一條超時訊息，一條未超時訊息
        RecordId expiredId = RecordId.of("1-0");
        RecordId freshId = RecordId.of("2-0");
        mockPending(2L, List.of(buildPendingMessage(expiredId, Duration.ofMinutes(6)),
                buildPendingMessage(freshId, Duration.ofMinutes(1))));
        Map<Object, Object> body = singletonMap("payload", "{\"id\":1}");
        MapRecord<String, Object, Object> record = StreamRecords.newRecord().in(STREAM_KEY).withId(expiredId).ofMap(body);
        when(streamOperations.range(eq(STREAM_KEY), eq(buildIdRange(expiredId)))).thenReturn(singletonList(record));

        // 呼叫
        resendJob.messageResend();
        // 斷言：超時訊息重新投遞完整訊息體，並 ack 原 pending 訊息
        ArgumentCaptor<Record<String, ?>> recordCaptor = ArgumentCaptor.forClass(Record.class);
        verify(streamOperations).add(recordCaptor.capture());
        assertEquals(STREAM_KEY, recordCaptor.getValue().getStream());
        assertEquals(body, recordCaptor.getValue().getValue());
        verify(streamOperations).acknowledge(eq(GROUP), eq(record));
        // 斷言：未超時訊息不處理
        verify(streamOperations, never()).range(eq(STREAM_KEY), eq(buildIdRange(freshId)));
        verify(lock).unlock();
    }

    @Test
    public void testMessageResend_messageBodyNotExists() {
        // mock 資料：訊息體已被裁剪
        RecordId recordId = RecordId.of("1-0");
        mockPending(1L, singletonList(buildPendingMessage(recordId, Duration.ofMinutes(6))));
        when(streamOperations.range(eq(STREAM_KEY), eq(buildIdRange(recordId)))).thenReturn(Collections.emptyList());

        // 呼叫
        resendJob.messageResend();
        // 斷言：無法重新投遞，直接 ack 清理 pending
        verify(streamOperations).acknowledge(eq(STREAM_KEY), eq(GROUP), eq(recordId));
        verify(streamOperations, never()).add(any(Record.class));
    }

    @Test
    public void testMessageResend_pendingBatchSize() {
        // mock 資料：pending 數量超過單批上限
        mockPending(5000L, Collections.emptyList());

        // 呼叫
        resendJob.messageResend();
        // 斷言：單次 XPENDING 最多掃描 1000 條
        verify(streamOperations).pending(eq(STREAM_KEY), eq(Consumer.from(GROUP, CONSUMER_NAME)),
                eq(Range.unbounded()), eq(1000L));
    }

    @Test
    public void testMessageResend_pendingLessThanBatchSize() {
        // mock 資料：pending 數量未超過單批上限
        mockPending(3L, Collections.emptyList());

        // 呼叫
        resendJob.messageResend();
        // 斷言：按實際數量掃描
        verify(streamOperations).pending(eq(STREAM_KEY), eq(Consumer.from(GROUP, CONSUMER_NAME)),
                eq(Range.unbounded()), eq(3L));
    }

    @Test
    public void testMessageResend_redisException() {
        // mock 資料：讀取訊息體時 Redis 超時
        RecordId recordId = RecordId.of("1-0");
        mockPending(1L, singletonList(buildPendingMessage(recordId, Duration.ofMinutes(6))));
        when(streamOperations.range(eq(STREAM_KEY), eq(buildIdRange(recordId))))
                .thenThrow(new QueryTimeoutException("Redis 超時"));

        // 呼叫
        resendJob.messageResend();
        // 斷言：保留 pending，不 ack 也不重新投遞，等待下一輪重試
        verify(streamOperations, never()).acknowledge(anyString(), anyString(), any(RecordId[].class));
        verify(streamOperations, never()).acknowledge(anyString(), any(Record.class));
        verify(streamOperations, never()).add(any(Record.class));
        verify(lock).unlock();
    }

    // ========== 隨機物件 ==========

    private void mockPending(Long pendingCount, List<PendingMessage> pendingMessages) {
        when(streamOperations.pending(eq(STREAM_KEY), eq(GROUP))).thenReturn(new PendingMessagesSummary(GROUP,
                pendingCount, Range.unbounded(), singletonMap(CONSUMER_NAME, pendingCount)));
        when(streamOperations.pending(eq(STREAM_KEY), eq(Consumer.from(GROUP, CONSUMER_NAME)), eq(Range.unbounded()),
                anyLong())).thenReturn(new PendingMessages(GROUP, pendingMessages));
    }

    private static PendingMessage buildPendingMessage(RecordId recordId, Duration elapsedTime) {
        return new PendingMessage(recordId, Consumer.from(GROUP, CONSUMER_NAME), elapsedTime, 1L);
    }

    private static Range<String> buildIdRange(RecordId recordId) {
        return Range.of(Range.Bound.inclusive(recordId.getValue()), Range.Bound.inclusive(recordId.getValue()));
    }

}
