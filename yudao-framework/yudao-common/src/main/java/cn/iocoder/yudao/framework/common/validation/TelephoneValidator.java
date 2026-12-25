package cn.iocoder.yudao.framework.common.validation;

import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.core.util.PhoneUtil;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class TelephoneValidator implements ConstraintValidator<Telephone, String> {

    @Override
    public void initialize(Telephone annotation) {
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // 如果手機號碼為空，預設不驗證，即驗證透過
        if (CharSequenceUtil.isEmpty(value)) {
            return true;
        }
        // 驗證手機
        return PhoneUtil.isTel(value) || PhoneUtil.isPhone(value);
    }

}
