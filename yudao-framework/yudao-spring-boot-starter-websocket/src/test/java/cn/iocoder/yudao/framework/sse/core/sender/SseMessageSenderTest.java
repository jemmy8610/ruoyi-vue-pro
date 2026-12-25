package cn.iocoder.yudao.framework.sse.core.sender;

import cn.iocoder.yudao.framework.sse.core.codec.SseEventEncoder;
import cn.iocoder.yudao.framework.sse.core.message.SseMessage;
import cn.iocoder.yudao.framework.sse.core.sender.local.LocalSseMessageSender;
import cn.iocoder.yudao.framework.sse.core.session.RecordingSseEmitter;
import cn.iocoder.yudao.framework.sse.core.session.SseConnection;
import cn.iocoder.yudao.framework.sse.core.session.SseEmitterSessionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static cn.iocoder.yudao.framework.sse.core.session.SseEmitterSessionManagerTest.newConnection;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link SseMessageSender} 的單元測試
 *
 * @author 芋道原始碼
 */
public class SseMessageSenderTest {

    private SseEmitterSessionManager sessionManager;
    private SseMessageSender messageSender;

    @BeforeEach
    public void setUp() {
        sessionManager = new SseEmitterSessionManager(50L);
        messageSender = new LocalSseMessageSender(sessionManager, 50L, 2);
    }

    @Test
    public void testSend_success() {
        // 準備引數
        SseConnection connection = newConnection(1L, 2, 100L, null);
        sessionManager.register(connection);

        // 呼叫
        messageSender.send(2, 100L, "notice-push", "{}");
        String eventId = messageSender.send(null, 2, null, "demo", "{}");
        messageSender.send(connection.getConnectionId(), "demo", "{}");
        // 斷言
        assertNotNull(eventId);
        assertEquals(3, emitter(connection).frames.size());
        assertTrue(emitter(connection).frames.get(1).contains("id:" + eventId));
    }

    @Test
    public void testDeliver_tenant() {
        // 準備引數
        SseConnection tenant1 = newConnection(1L, 2, 100L, null);
        SseConnection tenant2 = newConnection(2L, 2, 100L, null);
        SseConnection otherType = newConnection(1L, 1, 100L, null);
        sessionManager.register(tenant1);
        sessionManager.register(tenant2);
        sessionManager.register(otherType);

        // 呼叫：指定使用者，只投遞給同租戶、同使用者型別
        messageSender.deliver(message("E1").setTenantId(1L).setUserType(2).setUserId(100L));
        // 斷言
        assertEquals(1, emitter(tenant1).frames.size());
        assertEquals(0, emitter(tenant2).frames.size());
        assertEquals(0, emitter(otherType).frames.size());

        // 呼叫：使用者型別廣播，按租戶過濾
        messageSender.deliver(message("E2").setTenantId(2L).setUserType(2));
        // 斷言
        assertEquals(1, emitter(tenant1).frames.size());
        assertEquals(1, emitter(tenant2).frames.size());
    }

    @Test
    public void testDeliver_nullTenant() {
        // 準備引數
        SseConnection tenant1 = newConnection(1L, 2, 100L, null);
        SseConnection tenant2 = newConnection(2L, 2, 200L, null);
        sessionManager.register(tenant1);
        sessionManager.register(tenant2);

        // 呼叫：租戶為空，系統級廣播
        messageSender.deliver(message("E1").setUserType(2));
        // 斷言
        assertEquals(1, emitter(tenant1).frames.size());
        assertEquals(1, emitter(tenant2).frames.size());
    }

    @Test
    public void testDeliver_connectionIdOtherTenant() {
        // 準備引數
        SseConnection connection = newConnection(1L, 2, 100L, null);
        sessionManager.register(connection);

        // 呼叫：其它租戶的訊息
        messageSender.deliver(message("E1").setTenantId(2L).setConnectionId(connection.getConnectionId()));
        // 斷言
        assertTrue(emitter(connection).frames.isEmpty());

        // 呼叫：同租戶的訊息
        messageSender.deliver(message("E2").setTenantId(1L).setConnectionId(connection.getConnectionId()));
        // 斷言
        assertEquals(1, emitter(connection).frames.size());
        assertTrue(emitter(connection).frames.get(0).contains("id:E2"));
    }

    @Test
    public void testDeliver_connectionIdNotExists() {
        // 準備引數
        SseConnection connection = newConnection(1L, 2, 100L, null);
        sessionManager.register(connection);

        // 呼叫
        messageSender.deliver(message("E1").setTenantId(1L).setConnectionId("ws-session-1"));
        // 斷言
        assertTrue(emitter(connection).frames.isEmpty());
    }

    @Test
    public void testDeliver_sendFailed() {
        // 準備引數
        SseConnection broken = newConnection(1L, 2, 100L, null);
        SseConnection healthy = newConnection(1L, 2, 100L, null);
        emitter(broken).failure = new IOException("broken pipe");
        sessionManager.register(broken);
        sessionManager.register(healthy);

        // 呼叫
        messageSender.deliver(message("E1").setTenantId(1L).setUserType(2).setUserId(100L));
        // 斷言：失敗的連線被移除，不影響其它連線
        assertNull(sessionManager.getConnection(broken.getConnectionId()));
        assertTrue(emitter(broken).completed);
        assertEquals(1, emitter(healthy).frames.size());
    }

    @Test
    public void testDeliver_lockTimeout() throws Exception {
        // 準備引數
        SseConnection slow = newConnection(1L, 2, 100L, null);
        emitter(slow).sendDelayMillis = 500;
        sessionManager.register(slow);
        // mock 慢客戶端：另一個執行緒長時間持有傳送鎖
        ExecutorService executor = Executors.newSingleThreadExecutor();
        CountDownLatch started = new CountDownLatch(1);
        executor.execute(() -> {
            started.countDown();
            slow.send(SseEventEncoder.encodeHeartbeat(), 1000L);
        });
        assertTrue(started.await(1, TimeUnit.SECONDS));
        Thread.sleep(50);

        // 呼叫：第一次等待鎖超時，跳過本條
        messageSender.deliver(message("E1").setTenantId(1L).setUserType(2).setUserId(100L));
        // 斷言
        assertNotNull(sessionManager.getConnection(slow.getConnectionId()));
        assertEquals(1, slow.getSendFailures());

        // 呼叫：第二次連續失敗達到上限，斷開
        messageSender.deliver(message("E2").setTenantId(1L).setUserType(2).setUserId(100L));
        // 斷言
        assertNull(sessionManager.getConnection(slow.getConnectionId()));
        executor.shutdown();
        assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS));
    }

    @Test
    public void testDeliver_concurrent() throws InterruptedException {
        // 準備引數
        SseConnection connection = newConnection(1L, 2, 100L, null);
        emitter(connection).sendDelayMillis = 1;
        sessionManager.register(connection);
        messageSender = new LocalSseMessageSender(sessionManager, 5000L, 3);
        ExecutorService executor = Executors.newFixedThreadPool(8);
        CountDownLatch latch = new CountDownLatch(200);

        // 呼叫
        for (int i = 0; i < 200; i++) {
            String eventId = "E" + i;
            executor.execute(() -> {
                try {
                    messageSender.deliver(message(eventId).setTenantId(1L).setUserType(2).setUserId(100L));
                } finally {
                    latch.countDown();
                }
            });
        }
        assertTrue(latch.await(30, TimeUnit.SECONDS));
        executor.shutdown();
        // 斷言：傳送鎖保證序列，不出現併發寫
        assertFalse(emitter(connection).overlapped);
        assertEquals(200, emitter(connection).frames.size());
    }

    private static SseMessage message(String eventId) {
        return new SseMessage().setEventId(eventId).setMessageType("demo").setMessageContent("{}")
                .setTimestamp(System.currentTimeMillis());
    }

    private static RecordingSseEmitter emitter(SseConnection connection) {
        return (RecordingSseEmitter) connection.getEmitter();
    }

}
