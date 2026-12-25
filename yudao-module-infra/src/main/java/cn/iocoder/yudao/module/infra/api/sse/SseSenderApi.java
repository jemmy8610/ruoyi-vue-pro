package cn.iocoder.yudao.module.infra.api.sse;

import cn.iocoder.yudao.framework.common.util.json.JsonUtils;

/**
 * SSE 傳送器的 API 介面
 *
 * 對 SseMessageSender 進行封裝，提供給其它模組使用
 *
 * @author 芋道原始碼
 */
public interface SseSenderApi {

    /**
     * 傳送訊息給指定使用者
     *
     * @param userType 使用者型別
     * @param userId 使用者編號
     * @param messageType 訊息型別，作為 SSE 的 event 名
     * @param messageContent 訊息內容，JSON 格式
     */
    void send(Integer userType, Long userId, String messageType, String messageContent);

    /**
     * 傳送訊息給指定使用者型別
     *
     * @param userType 使用者型別
     * @param messageType 訊息型別，作為 SSE 的 event 名
     * @param messageContent 訊息內容，JSON 格式
     */
    void send(Integer userType, String messageType, String messageContent);

    /**
     * 傳送訊息給指定 SSE 連線
     *
     * @param connectionId SSE 連線編號，以 sse: 開頭
     * @param messageType 訊息型別，作為 SSE 的 event 名
     * @param messageContent 訊息內容，JSON 格式
     */
    void send(String connectionId, String messageType, String messageContent);

    default void sendObject(Integer userType, Long userId, String messageType, Object messageContent) {
        send(userType, userId, messageType, JsonUtils.toJsonString(messageContent));
    }

    default void sendObject(Integer userType, String messageType, Object messageContent) {
        send(userType, messageType, JsonUtils.toJsonString(messageContent));
    }

    default void sendObject(String connectionId, String messageType, Object messageContent) {
        send(connectionId, messageType, JsonUtils.toJsonString(messageContent));
    }

}
