package cn.iocoder.yudao.framework.sse.config;

import cn.iocoder.yudao.framework.websocket.config.WebSocketProperties;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * SSE 設定項
 *
 * @author 芋道原始碼
 */
@ConfigurationProperties("yudao.sse")
@Data
@Validated
public class SseProperties {

    /**
     * 是否開啟 SSE，預設關閉
     */
    @NotNull(message = "SSE 是否開啟不能為空")
    private Boolean enable = false;

    /**
     * SSE 的介面路徑字首，提供 {path}/connect、{path}/close 兩個介面
     */
    @NotEmpty(message = "SSE 的介面路徑不能為空")
    private String path = "/infra/sse";

    /**
     * 訊息傳送器的型別
     *
     * 可選值：local、redis、rocketmq、kafka、rabbitmq。與 yudao.websocket.sender-type 一致使用配置字串，
     * 便於 @ConditionalOnProperty 直接匹配，兩套配置各自獨立
     */
    @NotNull(message = "SSE 的訊息傳送者不能為空")
    @Pattern(regexp = "(?i)local|redis|rocketmq|kafka|rabbitmq", message = "SSE 的訊息傳送者必須是 local、redis、rocketmq、kafka、rabbitmq")
    private String senderType = "local";

    /**
     * 心跳間隔，需小於代理（例如說 Nginx）的空閒超時
     */
    @NotNull(message = "SSE 的心跳間隔不能為空")
    @DurationMin(millis = 1, message = "SSE 的心跳間隔必須大於 0")
    private Duration heartbeatInterval = Duration.ofSeconds(25);

    /**
     * SseEmitter 的超時時間，到期後由客戶端按 retry 重連
     */
    @NotNull(message = "SSE 的連線超時時間不能為空")
    @DurationMin(millis = 1, message = "SSE 的連線超時時間必須大於 0")
    private Duration emitterTimeout = Duration.ofMinutes(30);

    /**
     * 客戶端斷線後的重連間隔，透過 retry 欄位下發給客戶端
     */
    @NotNull(message = "SSE 的重連間隔不能為空")
    @DurationMin(millis = 1, message = "SSE 的重連間隔必須大於 0")
    private Duration retryInterval = Duration.ofSeconds(5);

    /**
     * 單次傳送等待連線鎖的超時時間，避免慢客戶端阻塞 MQ 消費執行緒
     */
    @NotNull(message = "SSE 的傳送超時時間不能為空")
    @DurationMin(millis = 1, message = "SSE 的傳送超時時間必須大於 0")
    private Duration sendTimeout = Duration.ofSeconds(3);

    /**
     * 連續傳送失敗（含等待鎖超時）多少次後斷開連線
     */
    @NotNull(message = "SSE 的最大連續失敗次數不能為空")
    @Min(value = 1, message = "SSE 的最大連續失敗次數不能小於 1")
    private Integer maxSendFailures = 3;

    /**
     * RocketMQ 訊息傳送器的配置，sender-type 為 rocketmq 時使用
     */
    private WebSocketProperties.SenderRocketMQ senderRocketmq = new WebSocketProperties.SenderRocketMQ();
    /**
     * RabbitMQ 訊息傳送器的配置，sender-type 為 rabbitmq 時使用
     */
    private WebSocketProperties.SenderRabbitMQ senderRabbitmq = new WebSocketProperties.SenderRabbitMQ();
    /**
     * Kafka 訊息傳送器的配置，sender-type 為 kafka 時使用
     */
    private WebSocketProperties.SenderKafka senderKafka = new WebSocketProperties.SenderKafka();

}
