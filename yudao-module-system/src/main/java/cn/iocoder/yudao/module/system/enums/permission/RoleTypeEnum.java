package cn.iocoder.yudao.module.system.enums.permission;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RoleTypeEnum {

    /**
     * 內建角色
     */
    SYSTEM(1),
    /**
     * 自定義角色
     */
    CUSTOM(2);

    private final Integer type;

}
