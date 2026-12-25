package cn.iocoder.yudao.framework.websocket.core.sender;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.framework.websocket.core.message.JsonWebSocketMessage;
import cn.iocoder.yudao.framework.websocket.core.session.WebSocketSessionManager;
import cn.iocoder.yudao.framework.websocket.core.util.WebSocketFrameworkUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * WebSocketMessageSender 實現類
 *
 * local 直接本節點投遞；Redis、RocketMQ、Kafka、RabbitMQ 先廣播，各節點消費後呼叫 {@link #send(WebSocketPushMessage)} 投遞
 *
 * @author 芋道原始碼
 */
@Slf4j
@RequiredArgsConstructor
public abstract class AbstractWebSocketMessageSender implements WebSocketMessageSender {

    private final WebSocketSessionManager sessionManager;

    @Override
    public void send(Integer userType, Long userId, String messageType, String messageContent) {
        send(null, userType, userId, messageType, messageContent);
    }

    @Override
    public void send(Integer userType, String messageType, String messageContent) {
        send(null, userType, null, messageType, messageContent);
    }

    @Override
    public void send(String sessionId, String messageType, String messageContent) {
        send(sessionId, null, null, messageType, messageContent);
    }

    /**
     * 傳送 WebSocket 訊息
     *
     * @param sessionId Session 編號，可為空
     * @param userType 使用者型別
     * @param userId 使用者編號，為空時傳送給該使用者型別的全部連線
     * @param messageType 訊息型別
     * @param messageContent 訊息內容，JSON 格式
     * @return 事件編號
     */
    public String send(String sessionId, Integer userType, Long userId,
                       String messageType, String messageContent) {
        WebSocketPushMessage message = new WebSocketPushMessage().setSessionId(sessionId).setUserType(userType).setUserId(userId)
                .setMessageType(messageType).setMessageContent(messageContent);
        publish(message);
        return message.getEventId();
    }

    /**
     * 釋出訊息：補全 eventId、租戶、時間後，呼叫 {@link #doPublish(WebSocketPushMessage)}
     *
     * @param message 訊息
     */
    public void publish(WebSocketPushMessage message) {
        if (StrUtil.isEmpty(message.getEventId())) {
            message.setEventId(IdUtil.fastSimpleUUID());
        }
        if (message.getTenantId() == null) {
            message.setTenantId(TenantContextHolder.getTenantId());
        }
        if (message.getTimestamp() == null) {
            message.setTimestamp(System.currentTimeMillis());
        }
        doPublish(message);
    }

    /**
     * 執行釋出，預設本節點投遞；Redis、RocketMQ、Kafka、RabbitMQ 重寫為叢集廣播
     *
     * @param message 訊息
     */
    protected void doPublish(WebSocketPushMessage message) {
        send(message);
    }

    /**
     * 傳送訊息到本節點的連線
     *
     * local 直接呼叫；Redis、RocketMQ、Kafka、RabbitMQ 的 Consumer 消費廣播訊息後呼叫
     *
     * @param message 訊息
     */
    public void send(WebSocketPushMessage message) {
        // 1. 相容舊版本訊息：未攜帶 tenantId 時，使用 MQ 租戶攔截器恢復的上下文租戶；未攜帶 eventId 時，補本地編號
        if (message.getTenantId() == null) {
            message.setTenantId(TenantContextHolder.getTenantId());
        }
        if (StrUtil.isEmpty(message.getEventId())) {
            message.setEventId(IdUtil.fastSimpleUUID());
        }
        // 2. 投遞到本節點的 WebSocket 連線
        doSend(getSessionList(message), message);
    }

    /**
     * 獲得訊息要投遞的本節點 Session
     *
     * 按指定 Session、指定使用者、指定使用者型別的優先順序匹配，結果都按訊息的租戶過濾。
     *
     * @param message 訊息
     * @return Session 列表，沒有匹配時返回空列表
     */
    private List<WebSocketSession> getSessionList(WebSocketPushMessage message) {
        Long tenantId = message.getTenantId();
        List<WebSocketSession> sessions = Collections.emptyList();
        // 情況一：指定 Session。驗證租戶，避免偽造 sessionId 跨租戶投遞
        if (StrUtil.isNotEmpty(message.getSessionId())) {
            WebSocketSession session = sessionManager.getSession(message.getSessionId());
            if (session != null) {
                sessions = filterByTenant(Collections.singletonList(session), tenantId);
            }
        // 情況二：指定使用者
        } else if (message.getUserType() != null && message.getUserId() != null) {
            sessions = filterByTenant(sessionManager.getSessionList(message.getUserType(), message.getUserId()), tenantId);
        // 情況三：指定使用者型別。WebSocketSessionManager 按上下文租戶過濾，這裡切換為訊息的租戶；租戶為空時為系統級廣播
        } else if (message.getUserType() != null) {
            sessions = filterByTenant(TenantUtils.execute(tenantId,
                    () -> sessionManager.getSessionList(message.getUserType())), tenantId);
        }
        if (CollUtil.isEmpty(sessions) && log.isDebugEnabled()) {
            log.debug("[send][sessionId({}) userType({}) userId({}) messageType({}) messageContent({}) 未匹配到會話]",
                    message.getSessionId(), message.getUserType(), message.getUserId(),
                    message.getMessageType(), message.getMessageContent());
        }
        return sessions;
    }

    /**
     * 按租戶過濾 Session
     *
     * 租戶為空表示系統級訊息，不過濾。
     *
     * @param sessions Session 列表
     * @param tenantId 訊息的租戶編號
     * @return 過濾後的 Session 列表
     */
    private static List<WebSocketSession> filterByTenant(Collection<WebSocketSession> sessions, Long tenantId) {
        if (CollUtil.isEmpty(sessions)) {
            return Collections.emptyList();
        }
        List<WebSocketSession> result = new ArrayList<>(sessions.size());
        for (WebSocketSession session : sessions) {
            if (tenantId == null || ObjUtil.equals(tenantId, WebSocketFrameworkUtils.getTenantId(session))) {
                result.add(session);
            }
        }
        return result;
    }

    /**
     * 傳送訊息的具體實現
     *
     * @param sessions Session 列表
     * @param message 訊息
     */
    public void doSend(Collection<WebSocketSession> sessions, WebSocketPushMessage message) {
        JsonWebSocketMessage jsonMessage = new JsonWebSocketMessage().setType(message.getMessageType())
                .setContent(message.getMessageContent());
        String payload = JsonUtils.toJsonString(jsonMessage); // 關鍵，使用 JSON 序列化
        sessions.forEach(session -> {
            // 1. 各種驗證，保證 Session 可以被髮送
            if (session == null) {
                log.error("[doSend][session 為空, message({})]", jsonMessage);
                return;
            }
            if (!session.isOpen()) {
                log.error("[doSend][session({}) 已關閉, message({})]", session.getId(), jsonMessage);
                return;
            }
            // 2. 執行傳送。併發由 ConcurrentWebSocketSessionDecorator 保證
            try {
                session.sendMessage(new TextMessage(payload));
                log.info("[doSend][session({}) 傳送訊息成功，message({})]", session.getId(), jsonMessage);
            } catch (IOException ex) {
                log.error("[doSend][session({}) 傳送訊息失敗，message({})]", session.getId(), jsonMessage, ex);
            }
        });
    }

}
