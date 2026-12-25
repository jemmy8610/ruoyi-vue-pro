package cn.iocoder.yudao.framework.websocket.config;

import jakarta.validation.constraints.Pattern;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * WebSocket 設定項
 *
 * @author xingyu4j
 */
@ConfigurationProperties("yudao.websocket")
@Data
@Validated
public class WebSocketProperties {

    /**
     * WebSocket 的連線路徑
     */
    @NotEmpty(message = "WebSocket 的連線路徑不能為空")
    private String path = "/ws";

    /**
     * 訊息傳送器的型別
     *
     * 可選值：local、redis、rocketmq、kafka、rabbitmq。與原版一致使用配置字串，
     * 便於 @ConditionalOnProperty 直接匹配，與 yudao.sse.sender-type 各自獨立
     */
    @NotNull(message = "WebSocket 的訊息傳送者不能為空")
    @Pattern(regexp = "(?i)local|redis|rocketmq|kafka|rabbitmq", message = "WebSocket 的訊息傳送者必須是 local、redis、rocketmq、kafka、rabbitmq")
    private String senderType = "local";

    /**
     * RocketMQ 訊息傳送器的配置，sender-type 為 rocketmq 時使用
     */
    private SenderRocketMQ senderRocketmq = new SenderRocketMQ();
    /**
     * RabbitMQ 訊息傳送器的配置，sender-type 為 rabbitmq 時使用
     */
    private SenderRabbitMQ senderRabbitmq = new SenderRabbitMQ();
    /**
     * Kafka 訊息傳送器的配置，sender-type 為 kafka 時使用
     */
    private SenderKafka senderKafka = new SenderKafka();

    // ==================== MQ 訊息傳送器的配置：SseProperties 複用該結構 ====================

    /**
     * RocketMQ 訊息傳送器的配置
     */
    @Data
    public static class SenderRocketMQ {

        /**
         * 訊息傳送的 Topic
         */
        private String topic;
        /**
         * 訊息消費的 Consumer Group，使用廣播消費
         */
        private String consumerGroup;

    }

    /**
     * RabbitMQ 訊息傳送器的配置
     */
    @Data
    public static class SenderRabbitMQ {

        /**
         * 訊息傳送的 Exchange
         */
        private String exchange;
        /**
         * 訊息消費的 Queue 名字字首，每個節點會追加 UUID 字尾，以達到廣播消費的目的
         */
        private String queue;

    }

    /**
     * Kafka 訊息傳送器的配置
     */
    @Data
    public static class SenderKafka {

        /**
         * 訊息傳送的 Topic
         */
        private String topic;
        /**
         * 訊息消費的 Consumer Group 字首，每個節點會追加 UUID 字尾，以達到廣播消費的目的
         */
        private String consumerGroup;

    }

}
