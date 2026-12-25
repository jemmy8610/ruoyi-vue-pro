package cn.iocoder.yudao.module.infra.enums.config;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ConfigTypeEnum {

    /**
     * 系統設定
     */
    SYSTEM(1),
    /**
     * 自定義配置
     */
    CUSTOM(2);

    private final Integer type;

}
