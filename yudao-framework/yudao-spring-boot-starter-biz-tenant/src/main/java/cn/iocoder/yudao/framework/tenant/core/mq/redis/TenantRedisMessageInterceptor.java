package cn.iocoder.yudao.framework.tenant.core.mq.redis;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.mq.redis.core.interceptor.RedisMessageInterceptor;
import cn.iocoder.yudao.framework.mq.redis.core.message.AbstractRedisMessage;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;

import static cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils.HEADER_TENANT_ID;

/**
 * 多租戶 {@link AbstractRedisMessage} 攔截器
 *
 * 1. Producer 傳送訊息時，將 {@link TenantContextHolder} 租戶編號，新增到訊息的 Header 中
 * 2. Consumer 消費訊息時，將訊息的 Header 的租戶編號，新增到 {@link TenantContextHolder} 中
 *
 * @author 芋道原始碼
 */
public class TenantRedisMessageInterceptor implements RedisMessageInterceptor {

    @Override
    public void sendMessageBefore(AbstractRedisMessage message) {
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null) {
            message.addHeader(HEADER_TENANT_ID, tenantId.toString());
        }
    }

    @Override
    public void consumeMessageBefore(AbstractRedisMessage message) {
        String tenantIdStr = message.getHeader(HEADER_TENANT_ID);
        if (StrUtil.isNotEmpty(tenantIdStr)) {
            TenantContextHolder.setTenantId(Long.valueOf(tenantIdStr));
        }
    }

    @Override
    public void consumeMessageAfter(AbstractRedisMessage message) {
        // 注意，Consumer 是一個邏輯的入口，所以不考慮原本上下文就存在租戶編號的情況
        TenantContextHolder.clear();
    }

}
