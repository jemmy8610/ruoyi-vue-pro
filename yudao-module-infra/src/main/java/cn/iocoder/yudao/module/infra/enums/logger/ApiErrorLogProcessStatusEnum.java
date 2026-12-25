package cn.iocoder.yudao.module.infra.enums.logger;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * API 異常資料的處理狀態
 *
 * @author 芋道原始碼
 */
@AllArgsConstructor
@Getter
public enum ApiErrorLogProcessStatusEnum {

    INIT(0, "未處理"),
    DONE(1, "已處理"),
    IGNORE(2, "已忽略");

    /**
     * 狀態
     */
    private final Integer status;
    /**
     * 資源型別名
     */
    private final String name;

}
