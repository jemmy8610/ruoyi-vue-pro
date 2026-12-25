package cn.iocoder.yudao.framework.common.exception;

import cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants;
import cn.iocoder.yudao.framework.common.exception.enums.ServiceErrorCodeRange;
import lombok.Data;

/**
 * 錯誤碼物件
 *
 * 全域性錯誤碼，佔用 [0, 999], 參見 {@link GlobalErrorCodeConstants}
 * 業務異常錯誤碼，佔用 [1 000 000 000, +∞)，參見 {@link ServiceErrorCodeRange}
 *
 * TODO 錯誤碼設計成物件的原因，為未來的 i18 國際化做準備
 */
@Data
public class ErrorCode {

    /**
     * 錯誤碼
     */
    private final Integer code;
    /**
     * 錯誤提示
     */
    private final String msg;

    public ErrorCode(Integer code, String message) {
        this.code = code;
        this.msg = message;
    }

}
