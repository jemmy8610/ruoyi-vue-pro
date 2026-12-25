package cn.iocoder.yudao.framework.desensitize.core.regex.annotation;

import cn.iocoder.yudao.framework.desensitize.core.base.annotation.DesensitizeBy;
import cn.iocoder.yudao.framework.desensitize.core.regex.handler.DefaultRegexDesensitizationHandler;
import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 正則脫敏註解
 *
 * @author gaibu
 */
@Documented
@Target({ElementType.FIELD, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@JacksonAnnotationsInside
@DesensitizeBy(handler = DefaultRegexDesensitizationHandler.class)
public @interface RegexDesensitize {

    /**
     * 匹配的正規表示式（預設匹配所有）
     */
    String regex() default "^[\\s\\S]*$";

    /**
     * 替換規則，會將匹配到的字串全部替換成 replacer
     *
     * 例如：regex=123; replacer=******
     * 原始字串 123456789
     * 脫敏後字串 ******456789
     */
    String replacer() default "******";

    /**
     * 是否禁用脫敏
     *
     * 支援 Spring EL 表示式，如果返回 true 則跳過脫敏
     */
    String disable() default "";

}
