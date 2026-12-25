package cn.iocoder.yudao.framework.quartz.core.handler;

import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.thread.ThreadUtil;
import cn.iocoder.yudao.framework.quartz.core.enums.JobDataKeyEnum;
import cn.iocoder.yudao.framework.quartz.core.service.JobLogFrameworkService;
import lombok.extern.slf4j.Slf4j;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.quartz.PersistJobDataAfterExecution;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.quartz.QuartzJobBean;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;

import static cn.hutool.core.exceptions.ExceptionUtil.getRootCauseMessage;

/**
 * 基礎 Job 呼叫者，負責呼叫 {@link JobHandler#execute(String)} 執行任務
 *
 * @author 芋道原始碼
 */
@DisallowConcurrentExecution
@PersistJobDataAfterExecution
@Slf4j
public class JobHandlerInvoker extends QuartzJobBean {

    @Resource
    private ApplicationContext applicationContext;

    @Resource
    private JobLogFrameworkService jobLogFrameworkService;

    @Override
    protected void executeInternal(JobExecutionContext executionContext) throws JobExecutionException {
        // 第一步，獲得 Job 資料
        Long jobId = executionContext.getMergedJobDataMap().getLong(JobDataKeyEnum.JOB_ID.name());
        String jobHandlerName = executionContext.getMergedJobDataMap().getString(JobDataKeyEnum.JOB_HANDLER_NAME.name());
        String jobHandlerParam = executionContext.getMergedJobDataMap().getString(JobDataKeyEnum.JOB_HANDLER_PARAM.name());
        int refireCount  = executionContext.getRefireCount();
        int retryCount = (Integer) executionContext.getMergedJobDataMap().getOrDefault(JobDataKeyEnum.JOB_RETRY_COUNT.name(), 0);
        int retryInterval = (Integer) executionContext.getMergedJobDataMap().getOrDefault(JobDataKeyEnum.JOB_RETRY_INTERVAL.name(), 0);

        // 第二步，執行任務
        Long jobLogId = null;
        LocalDateTime startTime = LocalDateTime.now();
        String data = null;
        Throwable exception = null;
        try {
            // 記錄 Job 日誌（初始）
            jobLogId = jobLogFrameworkService.createJobLog(jobId, startTime, jobHandlerName, jobHandlerParam, refireCount + 1);
            // 執行任務
            data = this.executeInternal(jobHandlerName, jobHandlerParam);
        } catch (Throwable ex) {
            exception = ex;
        }

        // 第三步，記錄執行日誌
        this.updateJobLogResultAsync(jobLogId, startTime, data, exception, executionContext);

        // 第四步，處理有異常的情況
        handleException(exception, refireCount, retryCount, retryInterval);
    }

    /**
     * 按 Bean 名稱取得 JobHandler 並執行，返回執行結果
     *
     * Bean 不存在、型別不符或執行失敗時丟擲異常，由呼叫方記錄到 Job 日誌並按重試配置處理
     */
    private String executeInternal(String jobHandlerName, String jobHandlerParam) throws Exception {
        // 獲得 JobHandler 物件
        JobHandler jobHandler = applicationContext.getBean(jobHandlerName, JobHandler.class);
        Assert.notNull(jobHandler, "JobHandler 不會為空");
        // 執行任務
        return jobHandler.execute(jobHandlerParam);
    }

    /**
     * 更新 Job 日誌的執行結果
     *
     * 執行失敗時，結果記錄異常的根因資訊。更新日誌失敗只列印錯誤，不影響任務本身的結果與重試。
     */
    private void updateJobLogResultAsync(Long jobLogId, LocalDateTime startTime, String data, Throwable exception,
                                         JobExecutionContext executionContext) {
        LocalDateTime endTime = LocalDateTime.now();
        // 處理是否成功
        boolean success = exception == null;
        if (!success) {
            data = getRootCauseMessage(exception);
        }
        // 更新日誌
        try {
            jobLogFrameworkService.updateJobLogResultAsync(jobLogId, endTime, (int) LocalDateTimeUtil.between(startTime, endTime).toMillis(), success, data);
        } catch (Exception ex) {
            log.error("[executeInternal][Job({}) logId({}) 記錄執行日誌失敗({}/{})]",
                    executionContext.getJobDetail().getKey(), jobLogId, success, data);
        }
    }

    /**
     * 處理任務執行的異常，按需觸發 Quartz 重試
     *
     * refireCount 是 Quartz 已重新觸發的次數。未到 retryCount 上限時，等待 retryInterval 毫秒後丟擲
     * refireImmediately 為 true 的 JobExecutionException，由 Quartz 立即重新執行。到達上限後直接丟擲異常。
     *
     * @param exception 執行異常，為 null 表示成功
     * @param refireCount 已重新觸發的次數
     * @param retryCount 重試次數上限
     * @param retryInterval 重試間隔，單位毫秒
     * @throws JobExecutionException 需要重試或已到達上限時丟擲
     */
    private void handleException(Throwable exception,
                                 int refireCount, int retryCount, int retryInterval) throws JobExecutionException {
        // 如果有異常，則進行重試
        if (exception == null) {
            return;
        }
        // 情況一：如果到達重試上限，則直接丟擲異常即可
        if (refireCount >= retryCount) {
            throw new JobExecutionException(exception);
        }

        // 情況二：如果未到達重試上限，則 sleep 一定間隔時間，然後重試
        // 這裡使用 sleep 來實現，主要還是希望實現比較簡單。因為，同一時間，不會存在大量失敗的 Job。
        if (retryInterval > 0) {
            ThreadUtil.sleep(retryInterval);
        }
        // 第二個引數，refireImmediately = true，表示立即重試
        throw new JobExecutionException(exception, true);
    }

}
