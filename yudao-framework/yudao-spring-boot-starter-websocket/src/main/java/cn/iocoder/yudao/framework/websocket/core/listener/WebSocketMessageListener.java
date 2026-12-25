package cn.iocoder.yudao.framework.websocket.core.listener;

import cn.iocoder.yudao.framework.websocket.core.message.JsonWebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

/**
 * WebSocket 訊息監聽器介面
 *
 * 目的：前端傳送訊息給後端後，處理對應 {@link #getType()} 型別的訊息
 *
 * @param <T> 泛型，訊息型別
 */
public interface WebSocketMessageListener<T> {

    /**
     * 處理訊息
     *
     * @param session Session
     * @param message 訊息
     */
    void onMessage(WebSocketSession session, T message);

    /**
     * 獲得訊息型別
     *
     * @see JsonWebSocketMessage#getType()
     * @return 訊息型別
     */
    String getType();

}
