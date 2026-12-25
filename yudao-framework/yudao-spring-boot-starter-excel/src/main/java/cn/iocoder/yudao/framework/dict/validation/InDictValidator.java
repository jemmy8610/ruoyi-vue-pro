package cn.iocoder.yudao.framework.dict.validation;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.dict.core.DictFrameworkUtils;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.List;

/**
 * {@link InDict} 單值驗證器，適用於非集合欄位，按 toString 後忽略大小寫判斷是否在字典資料的 value 中
 *
 * 值為 null 時放行，必填由 @NotNull 判斷。驗證失敗時，提示語中的 {value} 替換為字典的合法 value 列表
 */
public class InDictValidator implements ConstraintValidator<InDict, Object> {

    private String dictType;

    @Override
    public void initialize(InDict annotation) {
        this.dictType = annotation.type();
    }

    @Override
    public boolean isValid(Object value, ConstraintValidatorContext context) {
        // 為空時，預設不驗證，即認為透過
        if (value == null) {
            return true;
        }
        // 驗證透過
        final List<String> values = DictFrameworkUtils.getDictDataValueList(dictType);
        boolean match = values.stream().anyMatch(v -> StrUtil.equalsIgnoreCase(v, value.toString()));
        if (match) {
            return true;
        }

        // 驗證不透過，自定義提示語句
        context.disableDefaultConstraintViolation(); // 禁用預設的 message 的值
        context.buildConstraintViolationWithTemplate(
                context.getDefaultConstraintMessageTemplate().replace("{value}", values.toString())
        ).addConstraintViolation(); // 重新新增錯誤提示語句
        return false;
    }

}

