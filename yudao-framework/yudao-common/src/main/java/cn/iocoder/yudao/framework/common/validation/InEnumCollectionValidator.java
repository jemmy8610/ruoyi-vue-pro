package cn.iocoder.yudao.framework.common.validation;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * {@link InEnum} 集合驗證器，適用於 Collection 欄位，要求每個元素都在列舉的 {@link ArrayValuable#array()} 候選值中
 *
 * 集合為 null 或空集合時放行；集合中的每個元素須出現在列舉候選值中。驗證失敗時，提示語中的 {value} 替換為合法候選值
 */
public class InEnumCollectionValidator implements ConstraintValidator<InEnum, Collection<?>> {

    private List<?> values;

    @Override
    public void initialize(InEnum annotation) {
        ArrayValuable<?>[] values = annotation.value().getEnumConstants();
        if (values.length == 0) {
            this.values = Collections.emptyList();
        } else {
            this.values = Arrays.asList(values[0].array());
        }
    }

    @Override
    public boolean isValid(Collection<?> list, ConstraintValidatorContext context) {
        if (list == null) {
            return true;
        }
        // 驗證透過
        if (CollUtil.containsAll(values, list)) {
            return true;
        }
        // 驗證不透過，自定義提示語句
        context.disableDefaultConstraintViolation(); // 禁用預設的 message 的值
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate()
                .replace("{value}", values.toString())).addConstraintViolation(); // 重新新增錯誤提示語句
        return false;
    }

}

