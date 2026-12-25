package cn.iocoder.yudao.framework.sse.core.session;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link SseEmitterSessionManager} 的單元測試
 *
 * @author 芋道原始碼
 */
public class SseEmitterSessionManagerTest {

    private SseEmitterSessionManager sessionManager;

    @BeforeEach
    public void setUp() {
        sessionManager = new SseEmitterSessionManager(1000L);
    }

    public static SseConnection newConnection(Long tenantId, Integer userType, Long userId, String clientId) {
        return new SseConnection(new RecordingSseEmitter(), tenantId, userType, userId, clientId, null);
    }

    @Test
    public void testGetConnectionList() {
        // 準備引數
        SseConnection c1 = newConnection(1L, 2, 100L, null);
        SseConnection c2 = newConnection(1L, 2, 100L, null);
        SseConnection c3 = newConnection(2L, 2, 100L, null); // 其它租戶的同編號使用者
        SseConnection c4 = newConnection(1L, 1, 200L, null); // 其它使用者型別

        // 呼叫
        List.of(c1, c2, c3, c4).forEach(c -> assertTrue(sessionManager.register(c)));
        // 斷言
        assertTrue(c1.getConnectionId().startsWith(SseConnection.CONNECTION_ID_PREFIX));
        assertSame(c1, sessionManager.getConnection(c1.getConnectionId()));
        assertEquals(2, sessionManager.getConnectionList(1L, 2, 100L).size());
        assertEquals(1, sessionManager.getConnectionList(2L, 2, 100L).size());
        assertEquals(3, sessionManager.getConnectionList(null, 2, 100L).size()); // 租戶為空，匹配所有租戶
        assertEquals(2, sessionManager.getConnectionList(1L, 2).size());
        assertEquals(3, sessionManager.getConnectionList(null, 2).size());
        assertEquals(1, sessionManager.getConnectionList(null, 1).size());
        assertEquals(4, sessionManager.getConnectionCount());
    }

    @Test
    public void testRemove_idempotent() {
        // 準備引數
        SseConnection connection = newConnection(1L, 2, 100L, null);
        sessionManager.register(connection);

        // 呼叫
        sessionManager.remove(connection.getConnectionId());
        sessionManager.remove(connection.getConnectionId());
        sessionManager.remove((String) null);
        // 斷言
        assertNull(sessionManager.getConnection(connection.getConnectionId()));
        assertTrue(sessionManager.getConnectionList(1L, 2, 100L).isEmpty());
        assertEquals(0, sessionManager.getConnectionCount());
    }

    @Test
    public void testRegister_sameClientId() {
        // 準備引數
        SseConnection old = newConnection(1L, 2, 100L, "tab-1");
        SseConnection newer = newConnection(1L, 2, 100L, "tab-1");

        // 呼叫
        sessionManager.register(old);
        sessionManager.register(newer);
        // 斷言：舊連線收到 REPLACED 關閉事件後被移除
        RecordingSseEmitter oldEmitter = (RecordingSseEmitter) old.getEmitter();
        assertTrue(oldEmitter.completed);
        assertTrue(oldEmitter.frames.get(0).contains("\"reason\":\"REPLACED\""));
        assertNull(sessionManager.getConnection(old.getConnectionId()));
        assertSame(newer, sessionManager.getConnection(newer.getConnectionId()));
        assertEquals(1, sessionManager.getConnectionList(1L, 2, 100L).size());
    }

    @Test
    public void testRegister_closed() {
        // 準備引數：客戶端立即斷開，onCompletion 回撥先於 register 執行
        SseConnection connection = newConnection(1L, 2, 100L, "tab-1");
        connection.markClosed();
        sessionManager.remove(connection.getConnectionId());

        // 呼叫
        assertFalse(sessionManager.register(connection));
        // 斷言：註冊被回滾，兩個索引都沒有殘留
        assertNull(sessionManager.getConnection(connection.getConnectionId()));
        assertEquals(0, sessionManager.getConnectionCount());
        assertTrue(((Map<?, ?>) ReflectionTestUtils.getField(sessionManager, "userConnectionIds")).isEmpty());
    }

    @Test
    public void testRegister_concurrent() throws InterruptedException {
        // 準備引數
        ExecutorService executor = Executors.newFixedThreadPool(8);
        CountDownLatch latch = new CountDownLatch(400);

        // 呼叫
        for (int i = 0; i < 400; i++) {
            long userId = i % 5;
            executor.execute(() -> {
                try {
                    SseConnection connection = newConnection(1L, 2, userId, null);
                    sessionManager.register(connection);
                    sessionManager.getConnectionList(1L, 2);
                    sessionManager.remove(connection.getConnectionId());
                } finally {
                    latch.countDown();
                }
            });
        }
        assertTrue(latch.await(10, TimeUnit.SECONDS));
        executor.shutdown();
        // 斷言
        assertEquals(0, sessionManager.getConnectionCount());
        for (long userId = 0; userId < 5; userId++) {
            assertTrue(sessionManager.getConnectionList(1L, 2, userId).isEmpty());
        }
    }

    @Test
    public void testRegister_concurrentSameUser() throws InterruptedException {
        // 準備引數
        int count = 2000;
        ExecutorService executor = Executors.newFixedThreadPool(16);
        CountDownLatch latch = new CountDownLatch(count);
        List<SseConnection> kept = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger registerFailures = new AtomicInteger();

        // 呼叫：同一使用者併發註冊、移除，覆蓋 register 與 removeIndex 對同一使用者索引的競爭
        for (int i = 0; i < count; i++) {
            boolean keep = i % 2 == 0;
            executor.execute(() -> {
                try {
                    SseConnection connection = newConnection(1L, 2, 100L, null);
                    if (!sessionManager.register(connection)) {
                        registerFailures.incrementAndGet();
                        return;
                    }
                    if (keep) {
                        kept.add(connection);
                    } else {
                        sessionManager.remove(connection.getConnectionId());
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        assertTrue(latch.await(10, TimeUnit.SECONDS));
        executor.shutdown();
        // 斷言：保留的連線全部可以透過使用者索引查到
        assertEquals(0, registerFailures.get());
        assertEquals(kept.size(), sessionManager.getConnectionCount());
        assertEquals(kept.size(), sessionManager.getConnectionList(1L, 2, 100L).size());
    }

    @Test
    public void testClose_success() {
        // 準備引數
        SseConnection connection = newConnection(1L, 2, 100L, null);
        sessionManager.register(connection);

        // 呼叫：重複關閉
        sessionManager.close(connection, SseCloseReasonEnum.CLIENT_CLOSE);
        sessionManager.close(connection, SseCloseReasonEnum.CLIENT_CLOSE);
        // 斷言：只傳送一次 close 事件
        RecordingSseEmitter emitter = (RecordingSseEmitter) connection.getEmitter();
        assertEquals(1, emitter.countFrames("event:close"));
        assertTrue(emitter.frames.get(0).contains("CLIENT_CLOSE"));
        assertTrue(emitter.completed);
        assertTrue(connection.isClosed());
        assertNull(sessionManager.getConnection(connection.getConnectionId()));
        assertEquals(0, sessionManager.getConnectionCount());
    }

    @Test
    public void testClose_waitSending() throws Exception {
        // 準備引數
        SseConnection connection = newConnection(1L, 2, 100L, null);
        sessionManager.register(connection);
        RecordingSseEmitter emitter = (RecordingSseEmitter) connection.getEmitter();
        CountDownLatch blocker = new CountDownLatch(1);
        emitter.sendBlocker = blocker;
        AtomicReference<SseConnection.SendResult> waitingResult = new AtomicReference<>();
        // 幀 A 已持有傳送鎖，正在傳送
        Thread sending = new Thread(() -> connection.send(SseEmitter.event().name("demo").data("A"), 5000L));
        sending.start();
        waitUntil(() -> emitter.concurrentSends.get() == 1);
        // 幀 B 已透過關閉檢查，正在等待傳送鎖
        Thread waiting = new Thread(() -> waitingResult.set(connection.send(SseEmitter.event().name("demo").data("B"), 5000L)));
        waiting.start();
        waitUntil(() -> waiting.getState() == Thread.State.TIMED_WAITING);

        // 呼叫：關閉連線，等待傳送鎖；隨後放行幀 A
        Thread closing = new Thread(() -> sessionManager.close(connection, SseCloseReasonEnum.CLIENT_CLOSE));
        closing.start();
        waitUntil(() -> connection.isClosed() && closing.getState() == Thread.State.TIMED_WAITING);
        blocker.countDown();
        sending.join(5000L);
        waiting.join(5000L);
        closing.join(5000L);
        // 斷言：幀 B 不會發出，close 事件是最後一幀
        assertEquals(SseConnection.SendResult.FAILED, waitingResult.get());
        assertEquals(2, emitter.frames.size());
        assertTrue(emitter.frames.get(0).contains("A"));
        assertTrue(emitter.frames.get(1).contains("event:close"));
        assertTrue(emitter.completed);
        assertEquals(SseConnection.SendResult.FAILED, connection.send(SseEmitter.event().data("C"), 100L));
        assertEquals(2, emitter.frames.size());
    }

    @Test
    public void testClose_sendFailed() {
        // 準備引數
        SseConnection connection = newConnection(1L, 2, 100L, null);
        ((RecordingSseEmitter) connection.getEmitter()).failure = new IOException("broken pipe");
        sessionManager.register(connection);

        // 呼叫
        sessionManager.close(connection, SseCloseReasonEnum.TOKEN_INVALID);
        // 斷言
        assertNull(sessionManager.getConnection(connection.getConnectionId()));
        assertEquals(0, sessionManager.getConnectionCount());
    }

    @Test
    public void testAbort_success() {
        // 準備引數
        SseConnection connection = newConnection(1L, 2, 100L, null);
        sessionManager.register(connection);
        IllegalStateException ex = new IllegalStateException("test");

        // 呼叫
        sessionManager.abort(connection, ex);
        sessionManager.abort(connection, ex);
        // 斷言：異常結束，不傳送 close 事件
        RecordingSseEmitter emitter = (RecordingSseEmitter) connection.getEmitter();
        assertSame(ex, emitter.error);
        assertTrue(emitter.frames.isEmpty());
        assertNull(sessionManager.getConnection(connection.getConnectionId()));
    }

    @Test
    public void testShutdown_success() {
        // 準備引數
        SseConnection c1 = newConnection(1L, 2, 100L, null);
        SseConnection c2 = newConnection(2L, 2, 200L, null);
        sessionManager.register(c1);
        sessionManager.register(c2);

        // 呼叫
        sessionManager.shutdown();
        // 斷言：所有連線收到 SHUTDOWN 事件，停機後拒絕新連線
        for (SseConnection connection : List.of(c1, c2)) {
            RecordingSseEmitter emitter = (RecordingSseEmitter) connection.getEmitter();
            assertTrue(emitter.frames.get(0).contains("\"reason\":\"SHUTDOWN\""));
            assertTrue(emitter.frames.get(0).contains("\"reconnect\":true"));
            assertTrue(emitter.completed);
        }
        assertEquals(0, sessionManager.getConnectionCount());
        assertTrue(sessionManager.isShutdown());
        assertFalse(sessionManager.register(newConnection(1L, 2, 300L, null)));
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000L;
        while (!condition.getAsBoolean()) {
            assertTrue(System.currentTimeMillis() < deadline, "等待條件超時");
            Thread.sleep(5L);
        }
    }

}
