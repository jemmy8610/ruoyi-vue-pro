package cn.iocoder.yudao.framework.mq.rabbitmq.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;

/**
 * RabbitMQ 訊息佇列配置類
 *
 * @author 芋道原始碼
 */
@AutoConfiguration
@Slf4j
@ConditionalOnClass(name = "org.springframework.amqp.rabbit.core.RabbitTemplate")
public class YudaoRabbitMQAutoConfiguration {

    /**
     * JacksonJsonMessageConverter Bean：使用 jackson 序列化訊息
     */
    @Bean
    public MessageConverter createMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

}
