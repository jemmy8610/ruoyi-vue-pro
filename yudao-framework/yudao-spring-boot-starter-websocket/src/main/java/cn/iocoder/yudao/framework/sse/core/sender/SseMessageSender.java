package cn.iocoder.yudao.framework.sse.core.sender;

import cn.iocoder.yudao.framework.sse.core.message.SseMessage;
import cn.iocoder.yudao.framework.sse.core.session.SseConnection;
import cn.iocoder.yudao.framework.sse.core.session.SseEmitterSessionManager;
import cn.iocoder.yudao.framework.sse.core.codec.SseEventEncoder;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.List;

/**
 * SSE 訊息的傳送器，只在 yudao.sse.enable=true 時存在
 *
 * 1. 傳送：補全 eventId、租戶、時間後，呼叫 {@link #doPublish(SseMessage)}；
 *    local 直接本節點投遞，Redis、RocketMQ、Kafka、RabbitMQ 先廣播，各節點消費後呼叫 {@link #deliver(SseMessage)}
 * 2. 本節點投遞：只投遞到 {@link SseEmitterSessionManager} 的連線
 *    定位：connectionId（以 sse: 開頭）、tenantId + userType + userId、tenantId + userType 廣播；
 *    隔離：訊息租戶不為空時，只投遞給同租戶的連線；
 *    失敗：傳送失敗立即移除連線，等待傳送鎖超時則跳過本條，連續失敗達到上限後斷開
 *
 * @author 芋道原始碼
 */
@Slf4j
public abstract class SseMessageSender {

    private final SseEmitterSessionManager sessionManager;

    /**
     * 等待傳送鎖的超時時間，單位：毫秒
     */
    private final long sendTimeoutMillis;
    /**
     * 連續傳送失敗多少次後斷開
     */
    private final int maxSendFailures;

    public SseMessageSender(SseEmitterSessionManager sessionManager, long sendTimeoutMillis, int maxSendFailures) {
        this.sessionManager = sessionManager;
        this.sendTimeoutMillis = sendTimeoutMillis;
        this.maxSendFailures = maxSendFailures;
    }

    /**
     * 傳送訊息給指定使用者
     *
     * @param userType 使用者型別
     * @param userId 使用者編號
     * @param messageType 訊息型別，作為 SSE 的 event 名
     * @param messageContent 訊息內容，JSON 格式
     */
    public void send(Integer userType, Long userId, String messageType, String messageContent) {
        send(null, userType, userId, messageType, messageContent);
    }

    /**
     * 傳送訊息給指定使用者型別
     *
     * @param userType 使用者型別
     * @param messageType 訊息型別，作為 SSE 的 event 名
     * @param messageContent 訊息內容，JSON 格式
     */
    public void send(Integer userType, String messageType, String messageContent) {
        send(null, userType, null, messageType, messageContent);
    }

    /**
     * 傳送訊息給指定 SSE 連線
     *
     * @param connectionId SSE 連線編號，以 sse: 開頭
     * @param messageType 訊息型別，作為 SSE 的 event 名
     * @param messageContent 訊息內容，JSON 格式
     */
    public void send(String connectionId, String messageType, String messageContent) {
        send(connectionId, null, null, messageType, messageContent);
    }

    public void sendObject(Integer userType, Long userId, String messageType, Object messageContent) {
        send(userType, userId, messageType, JsonUtils.toJsonString(messageContent));
    }

    public void sendObject(Integer userType, String messageType, Object messageContent) {
        send(userType, messageType, JsonUtils.toJsonString(messageContent));
    }

    public void sendObject(String connectionId, String messageType, Object messageContent) {
        send(connectionId, messageType, JsonUtils.toJsonString(messageContent));
    }

    /**
     * 傳送訊息
     *
     * @param connectionId SSE 連線編號，可為空
     * @param userType 使用者型別
     * @param userId 使用者編號，為空時傳送給該使用者型別的全部連線
     * @param messageType 訊息型別
     * @param messageContent 訊息內容，JSON 格式
     * @return 事件編號
     */
    public String send(String connectionId, Integer userType, Long userId,
                       String messageType, String messageContent) {
        SseMessage message = new SseMessage().setConnectionId(connectionId).setUserType(userType).setUserId(userId)
                .setMessageType(messageType).setMessageContent(messageContent)
                .setEventId(IdUtil.fastSimpleUUID()).setTenantId(TenantContextHolder.getTenantId())
                .setTimestamp(System.currentTimeMillis());
        doPublish(message);
        return message.getEventId();
    }

    /**
     * 執行釋出：local 直接呼叫 {@link #deliver(SseMessage)}；Redis、RocketMQ、Kafka、RabbitMQ 廣播到叢集
     *
     * @param message 訊息
     */
    protected abstract void doPublish(SseMessage message);

    // ==================== 本節點投遞 ====================

    /**
     * 投遞訊息到本節點的 SSE 連線
     *
     * local 直接呼叫；Redis、RocketMQ、Kafka、RabbitMQ 的 Consumer 消費廣播訊息後呼叫
     *
     * @param message 訊息
     */
    public void deliver(SseMessage message) {
        // 1. 獲得連線列表
        List<SseConnection> connections = getConnectionList(message);
        if (CollUtil.isEmpty(connections)) {
            if (log.isDebugEnabled()) {
                log.debug("[deliver][connectionId({}) tenantId({}) userType({}) userId({}) messageType({}) 未匹配到 SSE 連線]",
                        message.getConnectionId(), message.getTenantId(), message.getUserType(), message.getUserId(),
                        message.getMessageType());
            }
            return;
        }
        // 2. 逐個傳送
        for (SseConnection connection : connections) {
            doSend(connection, message);
        }
    }

    /**
     * 向單個連線傳送訊息，並按傳送結果處理連線
     *
     * 傳送失敗時移除連線。等待傳送鎖超時視為慢客戶端，跳過本條訊息，連續失敗達到上限後才斷開。
     *
     * @param connection 連線
     * @param message    訊息
     */
    private void doSend(SseConnection connection, SseMessage message) {
        SseConnection.SendResult result = connection.send(SseEventEncoder.encodeMessage(message), sendTimeoutMillis);
        if (result == SseConnection.SendResult.SUCCESS) {
            log.info("[doSend][連線({}) 傳送訊息成功，eventId({}) messageType({})]",
                    connection.getConnectionId(), message.getEventId(), message.getMessageType());
            return;
        }
        if (result == SseConnection.SendResult.FAILED) {
            log.warn("[doSend][連線({}) 傳送訊息失敗，移除連線，eventId({})]", connection.getConnectionId(), message.getEventId());
            sessionManager.abort(connection, null);
            return;
        }
        // 慢客戶端：跳過本條，連續失敗達到上限後斷開
        log.warn("[doSend][連線({}) 等待傳送鎖超時，跳過 eventId({})，連續失敗 {} 次]",
                connection.getConnectionId(), message.getEventId(), connection.getSendFailures());
        if (connection.getSendFailures() >= maxSendFailures) {
            sessionManager.abort(connection, null);
        }
    }

    /**
     * 獲得訊息要投遞的本節點連線
     *
     * 按指定連線、指定使用者、使用者型別廣播的優先順序匹配。訊息帶租戶時只投遞給同租戶的連線，避免跨租戶投遞。
     *
     * @param message 訊息
     * @return 連線列表，沒有匹配時返回空列表
     */
    private List<SseConnection> getConnectionList(SseMessage message) {
        Long tenantId = message.getTenantId();
        // 情況一：指定連線
        if (StrUtil.isNotEmpty(message.getConnectionId())) {
            SseConnection connection = sessionManager.getConnection(message.getConnectionId());
            if (connection == null) {
                return Collections.emptyList();
            }
            if (tenantId != null && ObjUtil.notEqual(tenantId, connection.getTenantId())) {
                log.warn("[getConnectionList][連線({}) 租戶({}) 與訊息租戶({}) 不匹配，忽略投遞]",
                        connection.getConnectionId(), connection.getTenantId(), tenantId);
                return Collections.emptyList();
            }
            return Collections.singletonList(connection);
        }
        // 情況二：指定使用者
        if (message.getUserType() != null && message.getUserId() != null) {
            return sessionManager.getConnectionList(tenantId, message.getUserType(), message.getUserId());
        }
        // 情況三：指定使用者型別廣播；租戶為空時為系統級廣播
        if (message.getUserType() != null) {
            return sessionManager.getConnectionList(tenantId, message.getUserType());
        }
        return Collections.emptyList();
    }

}
