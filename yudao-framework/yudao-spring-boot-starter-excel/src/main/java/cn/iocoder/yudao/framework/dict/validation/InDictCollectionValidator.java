package cn.iocoder.yudao.framework.dict.validation;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.dict.core.DictFrameworkUtils;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Collection;
import java.util.List;

/**
 * {@link InDict} 集合驗證器，適用於 Collection 欄位，要求每個元素 toString 後忽略大小寫都在字典資料的 value 中
 *
 * 集合為 null 或空集合時放行，且不查詢字典；元素為 null 時驗證失敗。驗證失敗時，提示語中的 {value} 替換為字典的合法 value 列表
 */
public class InDictCollectionValidator implements ConstraintValidator<InDict, Collection<?>> {

    private String dictType;

    @Override
    public void initialize(InDict annotation) {
        this.dictType = annotation.type();
    }

    @Override
    public boolean isValid(Collection<?> list, ConstraintValidatorContext context) {
        // 為空時，預設不驗證，即認為透過
        if (CollUtil.isEmpty(list)) {
            return true;
        }
        // 驗證全部透過：集合內的 null 元素視為無效值
        List<String> dbValues = DictFrameworkUtils.getDictDataValueList(dictType);
        boolean match = list.stream().allMatch(v -> v != null && dbValues.stream()
                .anyMatch(dbValue -> dbValue.equalsIgnoreCase(v.toString())));
        if (match) {
            return true;
        }

        // 驗證不透過，自定義提示語句
        context.disableDefaultConstraintViolation(); // 禁用預設的 message 的值
        context.buildConstraintViolationWithTemplate(
                context.getDefaultConstraintMessageTemplate().replace("{value}", dbValues.toString())
        ).addConstraintViolation(); // 重新新增錯誤提示語句
        return false;
    }

}

