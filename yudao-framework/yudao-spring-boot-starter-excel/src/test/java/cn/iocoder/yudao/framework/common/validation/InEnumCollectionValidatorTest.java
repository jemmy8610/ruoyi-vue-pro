package cn.iocoder.yudao.framework.common.validation;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link InEnumCollectionValidator} 的單元測試
 *
 * @author 芋道原始碼
 */
public class InEnumCollectionValidatorTest {

    @Test
    public void testIsValid_messageUsesCandidates() {
        // 準備引數
        InEnum annotation = mock(InEnum.class);
        doReturn(CommonStatusEnum.class).when(annotation).value();
        InEnumCollectionValidator validator = new InEnumCollectionValidator();
        validator.initialize(annotation);
        // mock 方法
        ConstraintValidatorContext context = mock(ConstraintValidatorContext.class);
        ConstraintValidatorContext.ConstraintViolationBuilder builder =
                mock(ConstraintValidatorContext.ConstraintViolationBuilder.class);
        when(context.getDefaultConstraintMessageTemplate()).thenReturn("必須在指定範圍 {value}");
        when(context.buildConstraintViolationWithTemplate("必須在指定範圍 [0, 1]")).thenReturn(builder);

        // 呼叫，並斷言：提示語給出合法候選值，而不是請求裡的值
        assertFalse(validator.isValid(Arrays.asList(0, 2), context));
        verify(context).disableDefaultConstraintViolation();
        verify(builder).addConstraintViolation();
    }

}
