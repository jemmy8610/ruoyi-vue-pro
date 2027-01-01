package cn.iocoder.yudao.module.orderfood.framework.protection;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.framework.ratelimiter.core.keyresolver.RateLimiterKeyResolver;
import org.aspectj.lang.JoinPoint;

/**
 * 依「介面方法 + 客戶端 IP」計算限流 Key，不含請求引數，避免變更備註等欄位繞過限流
 */
public class MethodIpRateLimiterKeyResolver implements RateLimiterKeyResolver {

    @Override
    public String resolver(JoinPoint joinPoint, RateLimiter rateLimiter) {
        String methodName = joinPoint.getSignature().toString();
        String clientIp = StrUtil.nullToEmpty(ServletUtils.getClientIP());
        return SecureUtil.md5(methodName + ":" + clientIp);
    }

}
