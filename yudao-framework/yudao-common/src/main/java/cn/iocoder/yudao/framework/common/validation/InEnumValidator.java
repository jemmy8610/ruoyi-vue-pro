package cn.iocoder.yudao.framework.common.validation;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * {@link InEnum} 單值驗證器，適用於非集合欄位，按 equals 判斷是否在列舉的 {@link ArrayValuable#array()} 候選值中
 *
 * 值為 null 時放行，必填由 @NotNull 判斷。驗證失敗時，提示語中的 {value} 替換為合法候選值
 */
public class InEnumValidator implements ConstraintValidator<InEnum, Object> {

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
    public boolean isValid(Object value, ConstraintValidatorContext context) {
        // 為空時，預設不驗證，即認為透過
        if (value == null) {
            return true;
        }
        // 驗證透過
        if (values.contains(value)) {
            return true;
        }
        // 驗證不透過，自定義提示語句
        context.disableDefaultConstraintViolation(); // 禁用預設的 message 的值
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate()
                .replace("{value}", values.toString())).addConstraintViolation(); // 重新新增錯誤提示語句
        return false;
    }

}

