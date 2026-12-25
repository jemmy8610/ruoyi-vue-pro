package cn.iocoder.yudao.framework.common.enums;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

/**
 * 終端的列舉
 *
 * @author 芋道原始碼
 */
@RequiredArgsConstructor
@Getter
public enum TerminalEnum implements ArrayValuable<Integer> {

    UNKNOWN(0, "未知"), // 目的：在無法解析到 terminal 時，使用它
    WECHAT_MINI_PROGRAM(10, "微信小程式"),
    WECHAT_WAP(11, "微信公眾號"),
    H5(20, "H5 網頁"),
    APP(31, "手機 App"),
    ;

    public static final Integer[] ARRAYS = Arrays.stream(values()).map(TerminalEnum::getTerminal).toArray(Integer[]::new);

    /**
     * 終端
     */
    private final Integer terminal;
    /**
     * 終端名
     */
    private final String name;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }
}
