package cn.iocoder.yudao.framework.websocket.core.sender;

import cn.iocoder.yudao.framework.common.util.json.JsonUtils;

/**
 * WebSocket 訊息的傳送器介面
 *
 * @author 芋道原始碼
 */
public interface WebSocketMessageSender {

    /**
     * 傳送訊息給指定使用者
     *
     * @param userType 使用者型別
     * @param userId 使用者編號
     * @param messageType 訊息型別
     * @param messageContent 訊息內容，JSON 格式
     */
    void send(Integer userType, Long userId, String messageType, String messageContent);

    /**
     * 傳送訊息給指定使用者型別
     *
     * @param userType 使用者型別
     * @param messageType 訊息型別
     * @param messageContent 訊息內容，JSON 格式
     */
    void send(Integer userType, String messageType, String messageContent);

    /**
     * 傳送訊息給指定 Session
     *
     * @param sessionId Session 編號
     * @param messageType 訊息型別
     * @param messageContent 訊息內容，JSON 格式
     */
    void send(String sessionId, String messageType, String messageContent);

    default void sendObject(Integer userType, Long userId, String messageType, Object messageContent) {
        send(userType, userId, messageType, JsonUtils.toJsonString(messageContent));
    }

    default void sendObject(Integer userType, String messageType, Object messageContent) {
        send(userType, messageType, JsonUtils.toJsonString(messageContent));
    }

    default void sendObject(String sessionId, String messageType, Object messageContent) {
        send(sessionId, messageType, JsonUtils.toJsonString(messageContent));
    }

}
