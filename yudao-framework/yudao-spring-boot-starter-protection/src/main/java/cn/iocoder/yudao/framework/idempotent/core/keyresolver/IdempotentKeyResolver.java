package cn.iocoder.yudao.framework.idempotent.core.keyresolver;

import cn.iocoder.yudao.framework.idempotent.core.annotation.Idempotent;
import org.aspectj.lang.JoinPoint;

/**
 * 冪等 Key 解析器介面
 *
 * @author 芋道原始碼
 */
public interface IdempotentKeyResolver {

    /**
     * 解析一個 Key
     *
     * @param idempotent 冪等註解
     * @param joinPoint  AOP 切面
     * @return Key
     */
    String resolver(JoinPoint joinPoint, Idempotent idempotent);

}
