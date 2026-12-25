package cn.iocoder.yudao.framework.sse.core.codec;

import cn.iocoder.yudao.framework.sse.core.message.SseMessage;
import cn.iocoder.yudao.framework.sse.core.session.SseCloseReasonEnum;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * SSE 事件幀編碼器
 *
 * 1. 業務事件：id: {eventId}、event: {messageType}、data: {type, content, eventId, timestamp}，data 與 WebSocket 的 {type, content} 相容
 * 2. 連線事件：retry: {retryInterval}、event: connected、data: {connectionId, heartbeatInterval, serverTime}
 * 3. 關閉事件：event: close、data: {reason, reconnect, message}
 * 4. 心跳：註解幀 : ping {timestamp}，不會觸發前端的 onmessage
 *
 * @author 芋道原始碼
 */
public class SseEventEncoder {

    public static final String EVENT_CONNECTED = "connected";
    public static final String EVENT_CLOSE = "close";
    /**
     * 未指定訊息型別時的事件名，與瀏覽器 EventSource 的預設事件一致
     */
    public static final String EVENT_DEFAULT = "message";

    /**
     * 編碼業務事件
     *
     * @param message 訊息
     * @return 事件
     */
    public static SseEmitter.SseEventBuilder encodeMessage(SseMessage message) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("type", message.getMessageType());
        data.put("content", message.getMessageContent());
        data.put("eventId", message.getEventId());
        data.put("timestamp", message.getTimestamp());
        String eventName = StrUtil.blankToDefault(sanitizeField(message.getMessageType()), EVENT_DEFAULT);
        SseEmitter.SseEventBuilder event = SseEmitter.event().name(eventName);
        String eventId = sanitizeField(message.getEventId());
        if (StrUtil.isNotEmpty(eventId)) {
            event.id(eventId);
        }
        return appendData(event, JsonUtils.toJsonString(data));
    }

    /**
     * 編碼連線成功事件
     *
     * @param connectionId 連線編號
     * @param heartbeatIntervalMillis 心跳間隔，單位：毫秒
     * @param retryIntervalMillis 重連間隔，單位：毫秒
     * @return 事件
     */
    public static SseEmitter.SseEventBuilder encodeConnected(String connectionId,
                                                             long heartbeatIntervalMillis, long retryIntervalMillis) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("connectionId", connectionId);
        data.put("heartbeatInterval", heartbeatIntervalMillis);
        data.put("retryInterval", retryIntervalMillis);
        data.put("serverTime", System.currentTimeMillis());
        SseEmitter.SseEventBuilder event = SseEmitter.event().reconnectTime(retryIntervalMillis).name(EVENT_CONNECTED);
        return appendData(event, JsonUtils.toJsonString(data));
    }

    /**
     * 編碼關閉事件
     *
     * @param reason 關閉原因
     * @return 事件
     */
    public static SseEmitter.SseEventBuilder encodeClose(SseCloseReasonEnum reason) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reason", reason.name());
        data.put("reconnect", reason.isReconnect());
        data.put("message", reason.getDescription());
        SseEmitter.SseEventBuilder event = SseEmitter.event().name(EVENT_CLOSE);
        return appendData(event, JsonUtils.toJsonString(data));
    }

    /**
     * 編碼心跳註解幀
     *
     * @return 事件
     */
    public static SseEmitter.SseEventBuilder encodeHeartbeat() {
        return SseEmitter.event().comment("ping " + System.currentTimeMillis());
    }

    /**
     * 追加 data 欄位：含換行時按行拆分為多個 data 欄位，客戶端會用 \n 重新拼接
     */
    private static SseEmitter.SseEventBuilder appendData(SseEmitter.SseEventBuilder event, String data) {
        String[] lines = StrUtil.nullToEmpty(data).split("\r\n|\r|\n", -1);
        for (String line : lines) {
            event.data(line);
        }
        return event;
    }

    /**
     * 清理 id、event 欄位中的換行，避免注入額外的欄位
     */
    private static String sanitizeField(String value) {
        if (value == null) {
            return null;
        }
        return value.replaceAll("[\r\n]", "");
    }

}
