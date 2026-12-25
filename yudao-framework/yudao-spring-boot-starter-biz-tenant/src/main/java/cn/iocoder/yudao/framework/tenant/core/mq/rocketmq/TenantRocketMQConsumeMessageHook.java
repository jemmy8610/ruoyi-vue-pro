package cn.iocoder.yudao.framework.tenant.core.mq.rocketmq;

import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import org.apache.rocketmq.client.hook.ConsumeMessageContext;
import org.apache.rocketmq.client.hook.ConsumeMessageHook;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.messaging.handler.invocation.InvocableHandlerMethod;

import java.util.List;

import static cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils.HEADER_TENANT_ID;

/**
 * RocketMQ 訊息佇列的多租戶 {@link ConsumeMessageHook} 實現類
 *
 * Consumer 消費訊息時，將訊息的 Header 的租戶編號，新增到 {@link TenantContextHolder} 中，透過 {@link InvocableHandlerMethod} 實現
 *
 * @author 芋道原始碼
 */
public class TenantRocketMQConsumeMessageHook implements ConsumeMessageHook {

    @Override
    public String hookName() {
        return getClass().getSimpleName();
    }

    @Override
    public void consumeMessageBefore(ConsumeMessageContext context) {
        // 驗證，訊息必須是單條，不然設定租戶可能不正確
        List<MessageExt> messages = context.getMsgList();
        Assert.isTrue(messages.size() == 1, "訊息條數({})不正確", messages.size());
        // 設定租戶編號
        String tenantId = messages.get(0).getUserProperty(HEADER_TENANT_ID);
        if (StrUtil.isNotEmpty(tenantId)) {
            TenantContextHolder.setTenantId(Long.parseLong(tenantId));
        }
    }

    @Override
    public void consumeMessageAfter(ConsumeMessageContext context) {
        TenantContextHolder.clear();
    }

}
