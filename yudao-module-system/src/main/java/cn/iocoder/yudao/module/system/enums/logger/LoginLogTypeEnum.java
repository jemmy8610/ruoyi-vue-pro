package cn.iocoder.yudao.module.system.enums.logger;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 登入日誌的型別列舉
 */
@Getter
@AllArgsConstructor
public enum LoginLogTypeEnum {

    LOGIN_USERNAME(100), // 使用帳號登入
    LOGIN_SOCIAL(101), // 使用社交登入
    LOGIN_MOBILE(103), // 使用手機登陸
    LOGIN_SMS(104), // 使用簡訊登陸
    LOGIN_QRCODE(105), // 使用掃碼登入

    LOGOUT_SELF(200),  // 自己主動登出
    LOGOUT_DELETE(202), // 強制退出
    ;

    /**
     * 日誌型別
     */
    private final Integer type;

}
