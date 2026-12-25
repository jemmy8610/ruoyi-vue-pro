package cn.iocoder.yudao.framework.tenant.core.mq.rabbitmq;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import org.apache.kafka.clients.producer.ProducerInterceptor;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.messaging.handler.invocation.InvocableHandlerMethod;

import static cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils.HEADER_TENANT_ID;

/**
 * RabbitMQ 訊息佇列的多租戶 {@link ProducerInterceptor} 實現類
 *
 * 1. Producer 傳送訊息時，將 {@link TenantContextHolder} 租戶編號，新增到訊息的 Header 中
 * 2. Consumer 消費訊息時，將訊息的 Header 的租戶編號，新增到 {@link TenantContextHolder} 中，透過 {@link InvocableHandlerMethod} 實現
 *
 * @author 芋道原始碼
 */
public class TenantRabbitMQMessagePostProcessor implements MessagePostProcessor {

    @Override
    public Message postProcessMessage(Message message) throws AmqpException {
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null) {
            message.getMessageProperties().getHeaders().put(HEADER_TENANT_ID, tenantId);
        }
        return message;
    }

}
