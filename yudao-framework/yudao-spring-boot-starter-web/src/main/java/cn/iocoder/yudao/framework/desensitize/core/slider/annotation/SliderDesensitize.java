package cn.iocoder.yudao.framework.desensitize.core.slider.annotation;

import cn.iocoder.yudao.framework.desensitize.core.base.annotation.DesensitizeBy;
import cn.iocoder.yudao.framework.desensitize.core.slider.handler.DefaultDesensitizationHandler;
import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 滑動脫敏註解
 *
 * @author gaibu
 */
@Documented
@Target({ElementType.FIELD, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@JacksonAnnotationsInside
@DesensitizeBy(handler = DefaultDesensitizationHandler.class)
public @interface SliderDesensitize {

    /**
     * 字尾保留長度
     */
    int suffixKeep() default 0;

    /**
     * 替換規則，會將字首字尾保留後，全部替換成 replacer
     *
     * 例如：prefixKeep = 1; suffixKeep = 2; replacer = "*";
     * 原始字串  123456
     * 脫敏後     1***56
     */
    String replacer() default "*";

    /**
     * 字首保留長度
     */
    int prefixKeep() default 0;

    /**
     * 是否禁用脫敏
     *
     * 支援 Spring EL 表示式，如果返回 true 則跳過脫敏
     */
    String disable() default "";

}
