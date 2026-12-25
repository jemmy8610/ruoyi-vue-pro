package cn.iocoder.yudao.framework.desensitize.core.regex.annotation;

import cn.iocoder.yudao.framework.desensitize.core.base.annotation.DesensitizeBy;
import cn.iocoder.yudao.framework.desensitize.core.regex.handler.EmailDesensitizationHandler;
import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 信箱脫敏註解
 *
 * @author gaibu
 */
@Documented
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@JacksonAnnotationsInside
@DesensitizeBy(handler = EmailDesensitizationHandler.class)
public @interface EmailDesensitize {

    /**
     * 匹配的正規表示式
     */
    String regex() default "(^.)[^@]*(@.*$)";

    /**
     * 替換規則，信箱;
     *
     * 比如：example@gmail.com 脫敏之後為 e****@gmail.com
     */
    String replacer() default "$1****$2";

    /**
     * 是否禁用脫敏
     *
     * 支援 Spring EL 表示式，如果返回 true 則跳過脫敏
     */
    String disable() default "";

}
