package cn.iocoder.yudao.framework.sse.core.scheduler;

import cn.iocoder.yudao.framework.sse.core.codec.SseEventEncoder;
import cn.iocoder.yudao.framework.sse.core.session.SseCloseReasonEnum;
import cn.iocoder.yudao.framework.sse.core.session.SseConnection;
import cn.iocoder.yudao.framework.sse.core.session.SseEmitterSessionManager;
import cn.hutool.core.thread.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * SSE 心跳排程器
 *
 * 1. 心跳：獨立的單執行緒排程器，按週期向全部連線傳送註解幀 : ping
 * 2. 權杖過期：訪問權杖過期的連線，傳送 close: TOKEN_INVALID 後斷開
 * 3. 兜底掃描：超過 3 個心跳週期沒有傳送成功的連線，視為殭屍連線並清理
 * 4. 優雅停機：先於 Web 伺服器的優雅停機執行，向全部連線傳送 close: SHUTDOWN，避免長連線阻塞停機
 *
 * @author 芋道原始碼
 */
@Slf4j
public class SseHeartbeatScheduler implements SmartLifecycle {

    private static final String THREAD_NAME = "yudao-sse-heartbeat-";
    /**
     * 殭屍連線的判定倍數：超過 N 個心跳週期沒有傳送成功
     */
    private static final int ZOMBIE_HEARTBEAT_TIMES = 3;

    private final SseEmitterSessionManager sessionManager;

    private final long heartbeatIntervalMillis;
    private final long sendTimeoutMillis;

    private ScheduledExecutorService executor;
    private volatile boolean running;

    public SseHeartbeatScheduler(SseEmitterSessionManager sessionManager,
                                 long heartbeatIntervalMillis, long sendTimeoutMillis) {
        this.sessionManager = sessionManager;
        this.heartbeatIntervalMillis = heartbeatIntervalMillis;
        this.sendTimeoutMillis = sendTimeoutMillis;
    }

    @Override
    public synchronized void start() {
        if (running) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(ThreadUtil.newNamedThreadFactory(THREAD_NAME, true));
        executor.scheduleWithFixedDelay(this::heartbeat, heartbeatIntervalMillis, heartbeatIntervalMillis, TimeUnit.MILLISECONDS);
        running = true;
    }

    @Override
    public synchronized void stop() {
        running = false;
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        sessionManager.shutdown();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    /**
     * 使用最大的 phase，保證最先停止，早於 Web 伺服器的優雅停機
     */
    @Override
    public int getPhase() {
        return SmartLifecycle.DEFAULT_PHASE;
    }

    /**
     * 執行一輪心跳
     */
    public void heartbeat() {
        long now = System.currentTimeMillis();
        LocalDateTime nowTime = LocalDateTime.now();
        List<SseConnection> connections = new ArrayList<>(sessionManager.getConnections());
        for (SseConnection connection : connections) {
            try {
                heartbeat(connection, now, nowTime);
            } catch (Throwable ex) {
                log.error("[heartbeat][連線({}) 心跳異常]", connection.getConnectionId(), ex);
            }
        }
    }

    /**
     * 處理單個連線：權杖過期則關閉，長時間未活躍則清理，否則傳送心跳
     *
     * @param connection 連線
     * @param now 目前時間戳，單位：毫秒
     * @param nowTime 目前時間，用於比較權杖過期時間
     */
    private void heartbeat(SseConnection connection, long now, LocalDateTime nowTime) {
        // 1. 訪問權杖已過期，斷開連線
        if (connection.getExpiresTime() != null && nowTime.isAfter(connection.getExpiresTime())) {
            sessionManager.close(connection, SseCloseReasonEnum.TOKEN_INVALID);
            return;
        }
        // 2. 兜底掃描：長時間沒有傳送成功，視為殭屍連線
        if (now - connection.getLastActiveTime() > heartbeatIntervalMillis * ZOMBIE_HEARTBEAT_TIMES) {
            log.warn("[heartbeat][連線({}) 超過 {} 個心跳週期未活躍，清理連線]", connection.getConnectionId(), ZOMBIE_HEARTBEAT_TIMES);
            sessionManager.abort(connection, null);
            return;
        }
        // 3. 傳送心跳：失敗說明客戶端已斷開
        SseConnection.SendResult result = connection.send(SseEventEncoder.encodeHeartbeat(), sendTimeoutMillis);
        if (result == SseConnection.SendResult.FAILED) {
            log.info("[heartbeat][連線({}) 心跳傳送失敗，移除連線]", connection.getConnectionId());
            sessionManager.abort(connection, null);
        }
    }

}
