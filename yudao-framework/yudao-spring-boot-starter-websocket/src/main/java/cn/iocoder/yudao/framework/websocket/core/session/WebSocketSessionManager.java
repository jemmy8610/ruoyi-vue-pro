package cn.iocoder.yudao.framework.websocket.core.session;

import org.springframework.web.socket.WebSocketSession;

import java.util.Collection;

/**
 * {@link WebSocketSession} 管理器的介面
 *
 * @author 芋道原始碼
 */
public interface WebSocketSessionManager {

    /**
     * 新增 Session
     *
     * @param session Session
     */
    void addSession(WebSocketSession session);

    /**
     * 移除 Session
     *
     * @param session Session
     */
    void removeSession(WebSocketSession session);

    /**
     * 獲得指定編號的 Session
     *
     * @param id Session 編號
     * @return Session
     */
    WebSocketSession getSession(String id);

    /**
     * 獲得指定使用者型別的 Session 列表
     *
     * @param userType 使用者型別
     * @return Session 列表
     */
    Collection<WebSocketSession> getSessionList(Integer userType);

    /**
     * 獲得指定使用者編號的 Session 列表
     *
     * @param userType 使用者型別
     * @param userId 使用者編號
     * @return Session 列表
     */
    Collection<WebSocketSession> getSessionList(Integer userType, Long userId);

}