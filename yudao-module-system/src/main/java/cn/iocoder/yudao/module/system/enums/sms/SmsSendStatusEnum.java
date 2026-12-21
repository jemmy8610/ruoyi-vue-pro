package cn.iocoder.yudao.module.system.enums.sms;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 簡訊的傳送狀態列舉
 *
 * @author zzf
 * @date 2021/2/1 13:39
 */
@Getter
@AllArgsConstructor
public enum SmsSendStatusEnum implements ArrayValuable<Integer> {

    INIT(0), // 初始化
    SUCCESS(10), // 傳送成功
    FAILURE(20), // 傳送失敗
    IGNORE(30), // 忽略，即不傳送
    ;

    public static final Integer[] ARRAYS = Arrays.stream(values()).map(SmsSendStatusEnum::getStatus).toArray(Integer[]::new);

    private final int status;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

}
