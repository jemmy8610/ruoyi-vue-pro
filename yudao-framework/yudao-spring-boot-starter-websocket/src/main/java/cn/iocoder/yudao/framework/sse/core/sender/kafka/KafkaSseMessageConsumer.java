package cn.iocoder.yudao.framework.sse.core.sender.kafka;

import cn.iocoder.yudao.framework.sse.core.message.SseMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;

/**
 * {@link SseMessage} 的 Kafka 廣播訊息的消費者，投遞到本節點的 SSE 連線
 *
 * @author 芋道原始碼
 */
@RequiredArgsConstructor
public class KafkaSseMessageConsumer {

    private final KafkaSseMessageSender kafkaSseMessageSender;

    @KafkaListener(
            topics = "${yudao.sse.sender-kafka.topic}",
            // 在 Group 上，使用 UUID 生成其字尾。這樣，啟動的 Consumer 的 Group 不同，以達到廣播消費的目的
            groupId = "${yudao.sse.sender-kafka.consumer-group}" + "-" + "#{T(java.util.UUID).randomUUID()}")
    public void onMessage(SseMessage message) {
        kafkaSseMessageSender.deliver(message);
    }

}
