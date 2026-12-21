package cn.iocoder.yudao.module.system.enums.permission;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 選單型別列舉類
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum MenuTypeEnum {

    DIR(1), // 目錄
    MENU(2), // 選單
    BUTTON(3) // 按鈕
    ;

    /**
     * 型別
     */
    private final Integer type;

}
