package cn.iocoder.yudao.framework.sse.core.scheduler;

import cn.iocoder.yudao.framework.sse.core.session.RecordingSseEmitter;
import cn.iocoder.yudao.framework.sse.core.session.SseConnection;
import cn.iocoder.yudao.framework.sse.core.session.SseEmitterSessionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.sse.core.session.SseEmitterSessionManagerTest.newConnection;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link SseHeartbeatScheduler} 的單元測試
 *
 * @author 芋道原始碼
 */
public class SseHeartbeatSchedulerTest {

    private SseEmitterSessionManager sessionManager;
    private SseHeartbeatScheduler scheduler;

    @BeforeEach
    public void setUp() {
        sessionManager = new SseEmitterSessionManager(100L);
        scheduler = new SseHeartbeatScheduler(sessionManager, 1000L, 100L);
    }

    @Test
    public void testHeartbeat_success() {
        // 準備引數
        SseConnection connection = newConnection(1L, 2, 100L, null);
        sessionManager.register(connection);

        // 呼叫
        scheduler.heartbeat();
        // 斷言
        RecordingSseEmitter emitter = (RecordingSseEmitter) connection.getEmitter();
        assertEquals(1, emitter.frames.size());
        assertTrue(emitter.frames.get(0).startsWith(":ping "));
        assertNotNull(sessionManager.getConnection(connection.getConnectionId()));
    }

    @Test
    public void testHeartbeat_sendFailed() {
        // 準備引數
        SseConnection broken = newConnection(1L, 2, 100L, null);
        ((RecordingSseEmitter) broken.getEmitter()).failure = new IOException("client gone");
        SseConnection healthy = newConnection(1L, 2, 200L, null);
        sessionManager.register(broken);
        sessionManager.register(healthy);

        // 呼叫
        scheduler.heartbeat();
        // 斷言：失敗的連線被移除，不影響其它連線
        assertNull(sessionManager.getConnection(broken.getConnectionId()));
        assertEquals(1, ((RecordingSseEmitter) healthy.getEmitter()).frames.size());
    }

    @Test
    public void testHeartbeat_tokenExpired() {
        // 準備引數
        SseConnection connection = new SseConnection(new RecordingSseEmitter(), 1L, 2, 100L, null,
                LocalDateTime.now().minusSeconds(1));
        sessionManager.register(connection);

        // 呼叫
        scheduler.heartbeat();
        // 斷言
        RecordingSseEmitter emitter = (RecordingSseEmitter) connection.getEmitter();
        assertTrue(emitter.frames.get(0).contains("\"reason\":\"TOKEN_INVALID\""));
        assertTrue(emitter.completed);
        assertNull(sessionManager.getConnection(connection.getConnectionId()));
    }

    @Test
    public void testHeartbeat_tokenNotExpired() {
        // 準備引數
        SseConnection connection = new SseConnection(new RecordingSseEmitter(), 1L, 2, 100L, null,
                LocalDateTime.now().plusMinutes(30));
        sessionManager.register(connection);

        // 呼叫
        scheduler.heartbeat();
        // 斷言
        assertNotNull(sessionManager.getConnection(connection.getConnectionId()));
    }

    @Test
    public void testHeartbeat_zombie() {
        // 準備引數：超過 3 個心跳週期沒有傳送成功
        SseConnection connection = newConnection(1L, 2, 100L, null);
        sessionManager.register(connection);
        ReflectionTestUtils.setField(connection, "lastActiveTime", System.currentTimeMillis() - 3001L);

        // 呼叫
        scheduler.heartbeat();
        // 斷言
        assertTrue(((RecordingSseEmitter) connection.getEmitter()).frames.isEmpty());
        assertNull(sessionManager.getConnection(connection.getConnectionId()));
    }

    @Test
    public void testStop_success() throws InterruptedException {
        // 準備引數
        scheduler = new SseHeartbeatScheduler(sessionManager, 50L, 100L);
        SseConnection connection = newConnection(1L, 2, 100L, null);
        sessionManager.register(connection);

        // 呼叫
        scheduler.start();
        scheduler.start(); // 重複啟動
        assertTrue(scheduler.isRunning());
        Thread.sleep(200);
        scheduler.stop();
        // 斷言：停止前傳送過心跳，停止時關閉所有連線
        RecordingSseEmitter emitter = (RecordingSseEmitter) connection.getEmitter();
        assertFalse(scheduler.isRunning());
        assertTrue(emitter.countFrames(":ping") >= 1);
        assertTrue(emitter.frames.get(emitter.frames.size() - 1).contains("\"reason\":\"SHUTDOWN\""));
        assertTrue(emitter.completed);
        assertEquals(0, sessionManager.getConnectionCount());
        assertEquals(Integer.MAX_VALUE, scheduler.getPhase()); // 早於 Web 伺服器的優雅停機執行
    }

}
