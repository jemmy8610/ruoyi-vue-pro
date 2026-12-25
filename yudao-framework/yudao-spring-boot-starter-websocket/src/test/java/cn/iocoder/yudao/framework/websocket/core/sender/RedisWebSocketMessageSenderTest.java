package cn.iocoder.yudao.framework.websocket.core.sender;

import cn.iocoder.yudao.framework.mq.redis.config.YudaoRedisMQConsumerAutoConfiguration;
import cn.iocoder.yudao.framework.mq.redis.config.YudaoRedisMQProducerAutoConfiguration;
import cn.iocoder.yudao.framework.mq.redis.core.RedisMQTemplate;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.redis.config.YudaoRedisAutoConfiguration;
import cn.iocoder.yudao.framework.test.config.RedisTestConfiguration;
import org.redisson.spring.starter.RedissonAutoConfigurationV4;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import cn.iocoder.yudao.framework.websocket.core.sender.redis.RedisWebSocketMessageConsumer;
import cn.iocoder.yudao.framework.websocket.core.sender.redis.RedisWebSocketMessageSender;
import cn.iocoder.yudao.framework.websocket.core.session.WebSocketSessionManagerImpl;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.time.Duration;

import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;

/**
 * {@link RedisWebSocketMessageSender} 的單元測試
 *
 * @author 芋道原始碼
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, classes = RedisWebSocketMessageSenderTest.Application.class)
@ActiveProfiles("unit-test")
public class RedisWebSocketMessageSenderTest {

    /**
     * 與 BaseRedisUnitTest 相同的記憶體 Redis 配置，額外引入 Redis MQ 的生產者、消費者配置
     */
    @Import({
            RedisTestConfiguration.class, // Redis 測試配置類，用於啟動 RedisServer
            YudaoRedisAutoConfiguration.class, // 自己的 Redis 配置類，需要先於 DataRedisAutoConfiguration 註冊 redisTemplate
            SpringUtil.class,
            SenderConfig.class, // 先註冊 Consumer，YudaoRedisMQConsumerAutoConfiguration 才會建立 Pub/Sub 監聽容器
            YudaoRedisMQProducerAutoConfiguration.class, YudaoRedisMQConsumerAutoConfiguration.class,
            // Spring Boot 4 的 DataRedisAutoConfiguration 也會按名稱註冊 redisMessageListenerContainer，需放在 Redis MQ 之後，由其 @ConditionalOnMissingBean 跳過
            DataRedisAutoConfiguration.class, // Spring Redis 自動配置類
            RedissonAutoConfigurationV4.class // Redisson 自動配置類
    })
    public static class Application {
    }

    @Configuration(proxyBeanMethods = false)
    public static class SenderConfig {

        @Bean
        public RedisWebSocketMessageSender redisWebSocketMessageSender(RedisMQTemplate redisMQTemplate) {
            WebSocketSessionManagerImpl sessionManager = new WebSocketSessionManagerImpl();
            sessionManager.addSession(SESSION);
            return new RedisWebSocketMessageSender(sessionManager, redisMQTemplate);
        }

        @Bean
        public RedisWebSocketMessageConsumer redisWebSocketMessageConsumer(RedisWebSocketMessageSender sender) {
            return new RedisWebSocketMessageConsumer(sender);
        }

    }

    private static final WebSocketSession SESSION = LocalWebSocketMessageSenderTest.mockSession("ws-1", 1L, 1, 100L);

    @Resource
    private RedisWebSocketMessageSender sender;

    @AfterEach
    public void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    public void testSendAndConsume() {
        // 準備引數
        TenantContextHolder.setTenantId(1L);

        // 呼叫
        sender.send(1, 100L, "notify-message-receive", "{\"id\":1}");
        // 斷言：經 Redis Pub/Sub 廣播後，投遞到本節點的 WebSocket 連線
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> verify(SESSION).sendMessage(
                argThat(message -> ((TextMessage) message).getPayload().contains("notify-message-receive"))));
    }

}
