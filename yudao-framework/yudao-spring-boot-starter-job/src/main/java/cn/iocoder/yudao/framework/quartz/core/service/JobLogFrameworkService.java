package cn.iocoder.yudao.framework.quartz.core.service;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * Job 日誌 Framework Service 介面
 *
 * @author 芋道原始碼
 */
public interface JobLogFrameworkService {

    /**
     * 建立 Job 日誌
     *
     * @param jobId           任務編號
     * @param beginTime       開始時間
     * @param jobHandlerName  Job 處理器的名字
     * @param jobHandlerParam Job 處理器的引數
     * @param executeIndex    第幾次執行
     * @return Job 日誌的編號
     */
    Long createJobLog(@NotNull(message = "任務編號不能為空") Long jobId,
                      @NotNull(message = "開始時間") LocalDateTime beginTime,
                      @NotEmpty(message = "Job 處理器的名字不能為空") String jobHandlerName,
                      String jobHandlerParam,
                      @NotNull(message = "第幾次執行不能為空") Integer executeIndex);

    /**
     * 更新 Job 日誌的執行結果
     *
     * @param logId    日誌編號
     * @param endTime  結束時間。因為是非同步，避免記錄時間不準去
     * @param duration 執行時長，單位：毫秒
     * @param success  是否成功
     * @param result   成功資料
     */
    void updateJobLogResultAsync(@NotNull(message = "日誌編號不能為空") Long logId,
                                 @NotNull(message = "結束時間不能為空") LocalDateTime endTime,
                                 @NotNull(message = "執行時長不能為空") Integer duration,
                                 boolean success, String result);
}
