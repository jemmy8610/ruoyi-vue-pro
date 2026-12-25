package cn.iocoder.yudao.framework.sse.core.session;

import cn.hutool.core.util.IdUtil;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

/**
 * SSE 連線
 *
 * 封裝 {@link SseEmitter}、登入使用者資訊、傳送鎖
 *
 * @author 芋道原始碼
 */
@Slf4j
@Getter
public class SseConnection {

    /**
     * 連線編號的字首，用於和 WebSocket 的 sessionId 區分
     */
    public static final String CONNECTION_ID_PREFIX = "sse:";

    /**
     * 傳送結果
     */
    public enum SendResult {

        /**
         * 傳送成功
         */
        SUCCESS,
        /**
         * 等待傳送鎖超時，跳過本條
         */
        SKIPPED,
        /**
         * 傳送失敗，連線已不可用
         */
        FAILED

    }

    private final String connectionId;
    private final SseEmitter emitter;

    private final Long tenantId;
    private final Integer userType;
    private final Long userId;
    private final String clientId;
    /**
     * 訪問權杖的過期時間，心跳時檢查
     */
    private final LocalDateTime expiresTime;
    private final long createTime;

    /**
     * 最近一次傳送成功的時間，單位：毫秒
     */
    private volatile long lastActiveTime;

    /**
     * 傳送鎖：SseEmitter 的 send 不是執行緒安全的，同一連線序列傳送，避免幀交錯
     */
    @Getter(lombok.AccessLevel.NONE)
    private final ReentrantLock sendLock = new ReentrantLock();
    /**
     * 連續傳送失敗（含等待鎖超時）的次數
     */
    @Getter(lombok.AccessLevel.NONE)
    private final AtomicInteger sendFailures = new AtomicInteger();
    /**
     * 是否已關閉
     */
    @Getter(lombok.AccessLevel.NONE)
    private final AtomicBoolean closed = new AtomicBoolean();

    /**
     * 服務端主動關閉時的處理，由 {@link SseEmitterSessionManager} 設定
     */
    @Getter(lombok.AccessLevel.NONE)
    private volatile Consumer<SseCloseReasonEnum> closeHandler;

    public SseConnection(SseEmitter emitter, Long tenantId, Integer userType, Long userId,
                         String clientId, LocalDateTime expiresTime) {
        this.connectionId = CONNECTION_ID_PREFIX + IdUtil.fastSimpleUUID();
        this.emitter = emitter;
        this.tenantId = tenantId;
        this.userType = userType;
        this.userId = userId;
        this.clientId = clientId;
        this.expiresTime = expiresTime;
        this.createTime = System.currentTimeMillis();
        this.lastActiveTime = this.createTime;
    }

    public String getUserKey() {
        return buildUserKey(tenantId, userType, userId);
    }

    /**
     * 構建使用者標識，格式為 tenantId:userType:userId
     *
     * @param tenantId 租戶編號，為空時使用 0
     * @param userType 使用者型別
     * @param userId 使用者編號
     * @return 使用者標識
     */
    public static String buildUserKey(Long tenantId, Integer userType, Long userId) {
        return (tenantId != null ? tenantId : 0L) + ":" + userType + ":" + userId;
    }

    /**
     * 傳送事件
     *
     * @param event 事件
     * @param timeoutMillis 等待傳送鎖的超時時間，單位：毫秒
     * @return 傳送結果
     */
    public SendResult send(SseEmitter.SseEventBuilder event, long timeoutMillis) {
        if (closed.get()) {
            return SendResult.FAILED;
        }
        if (!tryLock(timeoutMillis)) {
            sendFailures.incrementAndGet();
            return SendResult.SKIPPED;
        }
        try {
            // 獲得鎖後再次檢查：等待鎖期間連線可能已關閉，保證 close 事件之後不會再傳送其他事件
            if (closed.get()) {
                return SendResult.FAILED;
            }
            emitter.send(event);
            lastActiveTime = System.currentTimeMillis();
            sendFailures.set(0);
            return SendResult.SUCCESS;
        } catch (Exception ex) { // IOException、IllegalStateException（已完成）等，均視為連線不可用
            log.debug("[send][連線({}) 傳送失敗]", connectionId, ex);
            return SendResult.FAILED;
        } finally {
            sendLock.unlock();
        }
    }

    /**
     * 傳送最後一個事件（例如說 close 事件）並結束 emitter，呼叫前需先 {@link #markClosed()}
     *
     * 與 {@link #send(SseEmitter.SseEventBuilder, long)} 共用傳送鎖，保證最後一個事件之後不會再傳送其他事件；
     * 等待傳送鎖超時時，不再傳送最後一個事件，直接結束 emitter
     *
     * @param event 事件
     * @param timeoutMillis 等待傳送鎖的超時時間，單位：毫秒
     */
    public void closeWithLastEvent(SseEmitter.SseEventBuilder event, long timeoutMillis) {
        boolean locked = tryLock(timeoutMillis);
        try {
            if (locked) {
                try {
                    emitter.send(event);
                } catch (Exception ex) {
                    log.debug("[closeWithLastEvent][連線({}) 傳送最後一個事件失敗]", connectionId, ex);
                }
            }
            emitter.complete();
        } finally {
            if (locked) {
                sendLock.unlock();
            }
        }
    }

    /**
     * 在超時時間內取得傳送鎖
     *
     * 等待時被中斷會恢復執行緒的中斷標記，並按取得失敗處理。
     *
     * @param timeoutMillis 等待的毫秒數
     * @return 是否獲得鎖
     */
    private boolean tryLock(long timeoutMillis) {
        try {
            return sendLock.tryLock(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * @return 連續傳送失敗的次數
     */
    public int getSendFailures() {
        return sendFailures.get();
    }

    /**
     * 標記為已關閉
     *
     * @return 是否首次標記
     */
    public boolean markClosed() {
        return closed.compareAndSet(false, true);
    }

    public boolean isClosed() {
        return closed.get();
    }

    void setCloseHandler(Consumer<SseCloseReasonEnum> closeHandler) {
        this.closeHandler = closeHandler;
    }

    /**
     * 服務端主動關閉連線
     *
     * @param reason 關閉原因
     */
    public void close(SseCloseReasonEnum reason) {
        Consumer<SseCloseReasonEnum> handler = this.closeHandler;
        if (handler != null) {
            handler.accept(reason);
        }
    }

}
