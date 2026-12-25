package cn.iocoder.yudao.framework.desensitize.core.slider.annotation;

import cn.iocoder.yudao.framework.desensitize.core.base.annotation.DesensitizeBy;
import cn.iocoder.yudao.framework.desensitize.core.slider.handler.IdCardDesensitization;
import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 身份證
 *
 * @author gaibu
 */
@Documented
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@JacksonAnnotationsInside
@DesensitizeBy(handler = IdCardDesensitization.class)
public @interface IdCardDesensitize {

    /**
     * 字首保留長度
     */
    int prefixKeep() default 6;

    /**
     * 字尾保留長度
     */
    int suffixKeep() default 2;

    /**
     * 替換規則，身份證號碼;比如：530321199204074611 脫敏之後為 530321**********11
     */
    String replacer() default "*";

    /**
     * 是否禁用脫敏
     *
     * 支援 Spring EL 表示式，如果返回 true 則跳過脫敏
     */
    String disable() default "";

}
