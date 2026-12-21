package cn.iocoder.yudao.module.system.enums.mail;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 郵件的傳送狀態列舉
 *
 * @author wangjingyi
 * @since 2022/4/10 13:39
 */
@Getter
@AllArgsConstructor
public enum MailSendStatusEnum implements ArrayValuable<Integer> {

    INIT(0), // 初始化
    SUCCESS(10), // 傳送成功
    FAILURE(20), // 傳送失敗
    IGNORE(30), // 忽略，即不傳送
    ;

    public static final Integer[] ARRAYS = Arrays.stream(values()).map(MailSendStatusEnum::getStatus).toArray(Integer[]::new);

    private final int status;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

}
