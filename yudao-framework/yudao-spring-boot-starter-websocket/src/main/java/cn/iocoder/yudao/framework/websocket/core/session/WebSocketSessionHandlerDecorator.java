package cn.iocoder.yudao.framework.websocket.core.session;

import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.websocket.core.util.WebSocketFrameworkUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;

import java.io.IOException;

/**
 * {@link WebSocketHandler} 的裝飾類，實現了以下功能：
 *
 * 1. {@link WebSocketSession} 連線或關閉時，使用 {@link #sessionManager} 進行管理
 * 2. 封裝 {@link WebSocketSession} 支援併發操作
 * 3. 同一使用者、同一 clientId 重新連線時，關閉舊連線
 *
 * @author 芋道原始碼
 */
@Slf4j
public class WebSocketSessionHandlerDecorator extends WebSocketHandlerDecorator {

    /**
     * 傳送時間的限制，單位：毫秒
     */
    private static final Integer SEND_TIME_LIMIT = 1000 * 5;
    /**
     * 傳送訊息緩衝上線，單位：bytes
     */
    private static final Integer BUFFER_SIZE_LIMIT = 1024 * 100;

    /**
     * 同一客戶端重新連線，舊連線被替換時的關閉狀態
     */
    public static final CloseStatus CLOSE_STATUS_REPLACED = new CloseStatus(4001, "REPLACED");

    private final WebSocketSessionManager sessionManager;

    public WebSocketSessionHandlerDecorator(WebSocketHandler delegate,
                                            WebSocketSessionManager sessionManager) {
        super(delegate);
        this.sessionManager = sessionManager;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        // 實現 session 支援併發，可參考 https://blog.csdn.net/abu935009066/article/details/131218149
        session = new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT, BUFFER_SIZE_LIMIT);
        // 同一 clientId 的舊連線，關閉替換
        closeReplacedSessions(session);
        // 新增到 WebSocketSessionManager 中
        sessionManager.addSession(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus closeStatus) {
        sessionManager.removeSession(session);
    }

    /**
     * 關閉被新連線替換的舊連線
     *
     * 同一使用者、同一租戶、同一客戶端編號的舊連線，先從管理器移除，再以 REPLACED 狀態關閉。
     * 沒有客戶端編號或登入使用者時不處理，允許同一使用者保持多個連線。
     *
     * @param session 新建立的連線
     */
    private void closeReplacedSessions(WebSocketSession session) {
        String clientId = WebSocketFrameworkUtils.getClientId(session);
        LoginUser user = WebSocketFrameworkUtils.getLoginUser(session);
        if (clientId == null || user == null) {
            return;
        }
        for (WebSocketSession oldSession : sessionManager.getSessionList(user.getUserType(), user.getId())) {
            if (!clientId.equals(WebSocketFrameworkUtils.getClientId(oldSession))
                    || ObjUtil.notEqual(user.getTenantId(), WebSocketFrameworkUtils.getTenantId(oldSession))) {
                continue;
            }
            sessionManager.removeSession(oldSession);
            try {
                oldSession.close(CLOSE_STATUS_REPLACED);
            } catch (IOException ex) {
                log.warn("[closeReplacedSessions][session({}) 關閉失敗]", oldSession.getId(), ex);
            }
        }
    }

}
