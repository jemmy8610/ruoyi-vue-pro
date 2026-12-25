package cn.iocoder.yudao.framework.tenant.core.aop;

import cn.iocoder.yudao.framework.common.util.spring.SpringExpressionUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;

import java.lang.reflect.Method;

/**
 * 忽略多租戶的 Aspect，基於 {@link TenantIgnore} 註解實現，用於一些全域性的邏輯。
 * 例如說，一個排程任務，讀取所有資料，進行處理。
 * 又例如說，讀取所有資料，進行快取。
 *
 * 整體邏輯的實現，和 {@link TenantUtils#executeIgnore(Runnable)} 需要保持一致
 *
 * @author 芋道原始碼
 */
@Aspect
@Slf4j
public class TenantIgnoreAspect {

    @Around("@within(cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore)"
            + " || @annotation(cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        TenantIgnore tenantIgnore = getTenantIgnoreAnnotation(joinPoint);
        Boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            // 計算條件，滿足的情況下，才進行忽略
            Object enable = SpringExpressionUtils.parseExpression(tenantIgnore.enable());
            if (Boolean.TRUE.equals(enable)) {
                TenantContextHolder.setIgnore(true);
            }

            // 執行邏輯
            return joinPoint.proceed();
        } finally {
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    /**
     * 獲得忽略租戶註解，方法級配置優先於類級配置
     */
    static TenantIgnore getTenantIgnoreAnnotation(ProceedingJoinPoint joinPoint) {
        Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
        Class<?> targetClass = AopUtils.getTargetClass(joinPoint.getTarget());
        Method targetMethod = AopUtils.getMostSpecificMethod(method, targetClass);
        TenantIgnore annotation = AnnotatedElementUtils.findMergedAnnotation(targetMethod, TenantIgnore.class);
        return annotation != null ? annotation
                : AnnotatedElementUtils.findMergedAnnotation(targetClass, TenantIgnore.class);
    }

}
