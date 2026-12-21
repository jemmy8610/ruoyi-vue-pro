package cn.iocoder.yudao.module.system.enums.notice;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 通知型別
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum NoticeTypeEnum implements ArrayValuable<Integer> {

    NOTICE(1),
    ANNOUNCEMENT(2);

    public static final Integer[] ARRAYS = Arrays.stream(values()).map(NoticeTypeEnum::getType).toArray(Integer[]::new);

    /**
     * 型別
     */
    private final Integer type;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

}
