package cn.iocoder.yudao.module.system.enums.sms;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 簡訊的接收狀態列舉
 *
 * @author 芋道原始碼
 * @date 2021/2/1 13:39
 */
@Getter
@AllArgsConstructor
public enum SmsReceiveStatusEnum implements ArrayValuable<Integer> {

    INIT(0), // 初始化
    SUCCESS(10), // 接收成功
    FAILURE(20), // 接收失敗
    ;

    public static final Integer[] ARRAYS = Arrays.stream(values()).map(SmsReceiveStatusEnum::getStatus).toArray(Integer[]::new);

    private final int status;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

}
