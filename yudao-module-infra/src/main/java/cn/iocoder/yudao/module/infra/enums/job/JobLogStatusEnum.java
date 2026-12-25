package cn.iocoder.yudao.module.infra.enums.job;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 任務日誌的狀態列舉
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum JobLogStatusEnum {

    RUNNING(0), // 執行中
    SUCCESS(1), // 成功
    FAILURE(2); // 失敗

    /**
     * 狀態
     */
    private final Integer status;

}
