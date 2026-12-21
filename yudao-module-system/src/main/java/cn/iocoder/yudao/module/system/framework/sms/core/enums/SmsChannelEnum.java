package cn.iocoder.yudao.module.system.framework.sms.core.enums;

import cn.hutool.core.util.ArrayUtil;
import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 簡訊渠道列舉
 *
 * @author zzf
 * @since 2021/1/25 10:56
 */
@Getter
@AllArgsConstructor
public enum SmsChannelEnum implements ArrayValuable<String> {

    DEBUG_DING_TALK("DEBUG_DING_TALK", "除錯(釘釘)"),
    ALIYUN("ALIYUN", "阿里雲"),
    TENCENT("TENCENT", "騰訊雲"),
    HUAWEI("HUAWEI", "華為雲"),
    QINIU("QINIU", "七牛雲"),
    ;

    public static final String[] ARRAYS = Arrays.stream(values()).map(SmsChannelEnum::getCode).toArray(String[]::new);

    /**
     * 編碼
     */
    private final String code;
    /**
     * 名字
     */
    private final String name;

    public static SmsChannelEnum getByCode(String code) {
        return ArrayUtil.firstMatch(o -> o.getCode().equals(code), values());
    }

    @Override
    public String[] array() {
        return ARRAYS;
    }

}

