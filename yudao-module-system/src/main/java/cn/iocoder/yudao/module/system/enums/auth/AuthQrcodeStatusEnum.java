package cn.iocoder.yudao.module.system.enums.auth;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 掃碼登入狀態
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum AuthQrcodeStatusEnum {

    WAITING(0), // 等待手機確認
    CONFIRMED(1); // 手機已確認，等待電腦領取

    private final int status;

}
