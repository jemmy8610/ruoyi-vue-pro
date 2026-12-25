package cn.iocoder.yudao.framework.sse.core.sender.rabbitmq;

import cn.iocoder.yudao.framework.sse.core.message.SseMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.*;

/**
 * {@link SseMessage} 的 RabbitMQ 廣播訊息的消費者，投遞到本節點的 SSE 連線
 *
 * @author 芋道原始碼
 */
@RabbitListener(
        bindings = @QueueBinding(
                value = @Queue(
                        // 在 Queue 的名字上，使用 UUID 生成其字尾。這樣，啟動的 Consumer 的 Queue 不同，以達到廣播消費的目的
                        name = "${yudao.sse.sender-rabbitmq.queue}" + "-" + "#{T(java.util.UUID).randomUUID()}",
                        // Consumer 關閉時，該佇列就可以被自動刪除了
                        autoDelete = "true"
                ),
                exchange = @Exchange(
                        name = "${yudao.sse.sender-rabbitmq.exchange}",
                        type = ExchangeTypes.TOPIC,
                        declare = "false"
                )
        )
)
@RequiredArgsConstructor
public class RabbitMQSseMessageConsumer {

    private final RabbitMQSseMessageSender rabbitMQSseMessageSender;

    @RabbitHandler
    public void onMessage(SseMessage message) {
        rabbitMQSseMessageSender.deliver(message);
    }

}
