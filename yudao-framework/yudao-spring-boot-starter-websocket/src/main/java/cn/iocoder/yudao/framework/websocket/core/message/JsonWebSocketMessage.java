package cn.iocoder.yudao.framework.websocket.core.message;

import cn.iocoder.yudao.framework.websocket.core.listener.WebSocketMessageListener;
import lombok.Data;

import java.io.Serializable;

/**
 * JSON 格式的 WebSocket 訊息幀
 *
 * @author 芋道原始碼
 */
@Data
public class JsonWebSocketMessage implements Serializable {

    /**
     * 訊息型別
     *
     * 目的：用於分發到對應的 {@link WebSocketMessageListener} 實現類
     */
    private String type;
    /**
     * 訊息內容
     *
     * 要求 JSON 物件
     */
    private String content;

}
