package cn.iocoder.yudao.framework.sse.core.sender.rocketmq;

import cn.iocoder.yudao.framework.sse.core.message.SseMessage;
import lombok.RequiredArgsConstructor;
import org.apache.rocketmq.spring.annotation.MessageModel;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;

/**
 * {@link SseMessage} 的 RocketMQ 廣播訊息的消費者，投遞到本節點的 SSE 連線
 *
 * @author 芋道原始碼
 */
@RocketMQMessageListener( // 重點：新增 @RocketMQMessageListener 註解，宣告消費的 topic
        topic = "${yudao.sse.sender-rocketmq.topic}",
        consumerGroup = "${yudao.sse.sender-rocketmq.consumer-group}",
        messageModel = MessageModel.BROADCASTING // 設定為廣播模式，保證每個例項都能收到訊息
)
@RequiredArgsConstructor
public class RocketMQSseMessageConsumer implements RocketMQListener<SseMessage> {

    private final RocketMQSseMessageSender rocketMQSseMessageSender;

    @Override
    public void onMessage(SseMessage message) {
        rocketMQSseMessageSender.deliver(message);
    }

}
