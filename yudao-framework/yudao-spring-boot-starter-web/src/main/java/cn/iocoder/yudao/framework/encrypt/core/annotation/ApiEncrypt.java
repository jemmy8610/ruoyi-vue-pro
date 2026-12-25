package cn.iocoder.yudao.framework.encrypt.core.annotation;

import java.lang.annotation.*;

/**
 * HTTP API 加解密註解
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ApiEncrypt {

    /**
     * 是否對請求引數進行解密，預設 true
     */
    boolean request() default true;

    /**
     * 是否對響應結果進行加密，預設 true
     */
    boolean response() default true;

}
