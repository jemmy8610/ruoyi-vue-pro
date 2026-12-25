package cn.iocoder.yudao.framework.websocket.core.sender.kafka;

import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.websocket.core.sender.WebSocketPushMessage;
import cn.iocoder.yudao.framework.websocket.core.sender.AbstractWebSocketMessageSender;
import cn.iocoder.yudao.framework.websocket.core.sender.WebSocketMessageSender;
import cn.iocoder.yudao.framework.websocket.core.session.WebSocketSessionManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.concurrent.ExecutionException;

/**
 * 基於 Kafka 的 {@link WebSocketMessageSender} 實現類
 *
 * @author 芋道原始碼
 */
@Slf4j
public class KafkaWebSocketMessageSender extends AbstractWebSocketMessageSender {

    private final KafkaTemplate<Object, Object> kafkaTemplate;

    private final String topic;

    public KafkaWebSocketMessageSender(WebSocketSessionManager sessionManager,
                                       KafkaTemplate<Object, Object> kafkaTemplate,
                                       String topic) {
        super(sessionManager);
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    /**
     * 透過 Kafka 廣播訊息
     *
     * @param message 訊息
     */
    @Override
    protected void doPublish(WebSocketPushMessage message) {
        KafkaWebSocketMessage mqMessage = BeanUtils.toBean(message, KafkaWebSocketMessage.class);
        try {
            kafkaTemplate.send(topic, mqMessage).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[doPublish][等待 Kafka 傳送結果時被中斷]", e);
        } catch (ExecutionException e) {
            log.error("[doPublish][傳送訊息({}) 到 Kafka 失敗]", mqMessage, e);
        }
    }

}
