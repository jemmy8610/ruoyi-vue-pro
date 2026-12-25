package cn.iocoder.yudao.module.system.enums.sms;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 簡訊的範本型別列舉
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum SmsTemplateTypeEnum implements ArrayValuable<Integer> {

    VERIFICATION_CODE(1), // 驗證碼
    NOTICE(2), // 通知
    PROMOTION(3), // 營銷
    ;

    public static final Integer[] ARRAYS = Arrays.stream(values()).map(SmsTemplateTypeEnum::getType).toArray(Integer[]::new);

    /**
     * 型別
     */
    private final int type;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

}
