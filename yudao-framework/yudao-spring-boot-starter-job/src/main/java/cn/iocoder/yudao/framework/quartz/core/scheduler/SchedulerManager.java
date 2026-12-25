package cn.iocoder.yudao.framework.quartz.core.scheduler;

import cn.iocoder.yudao.framework.quartz.core.enums.JobDataKeyEnum;
import cn.iocoder.yudao.framework.quartz.core.handler.JobHandlerInvoker;
import org.quartz.*;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.NOT_IMPLEMENTED;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception0;

/**
 * {@link org.quartz.Scheduler} 的管理器，負責建立任務
 *
 * 考慮到實現的簡潔性，我們使用 jobHandlerName 作為唯一標識，即：
 * 1. Job 的 {@link JobDetail#getKey()}
 * 2. Trigger 的 {@link Trigger#getKey()}
 *
 * 另外，jobHandlerName 對應到 Spring Bean 的名字，直接呼叫
 *
 * @author 芋道原始碼
 */
public class SchedulerManager {

    private final Scheduler scheduler;

    public SchedulerManager(Scheduler scheduler) {
        this.scheduler = scheduler;
    }

    /**
     * 新增 Job 到 Quartz 中
     *
     * @param jobId 任務編號
     * @param jobHandlerName 任務處理器的名字
     * @param jobHandlerParam 任務處理器的引數
     * @param cronExpression CRON 表示式
     * @param retryCount 重試次數
     * @param retryInterval 重試間隔
     * @throws SchedulerException 新增異常
     */
    public void addJob(Long jobId, String jobHandlerName, String jobHandlerParam, String cronExpression,
                       Integer retryCount, Integer retryInterval)
            throws SchedulerException {
        validateScheduler();
        // 建立 JobDetail 物件
        JobDetail jobDetail = JobBuilder.newJob(JobHandlerInvoker.class)
                .usingJobData(JobDataKeyEnum.JOB_ID.name(), jobId)
                .usingJobData(JobDataKeyEnum.JOB_HANDLER_NAME.name(), jobHandlerName)
                .withIdentity(jobHandlerName).build();
        // 建立 Trigger 物件
        Trigger trigger = this.buildTrigger(jobHandlerName, jobHandlerParam, cronExpression, retryCount, retryInterval);
        // 新增 Job 排程
        scheduler.scheduleJob(jobDetail, trigger);
    }

    /**
     * 更新 Job 到 Quartz
     *
     * @param jobHandlerName 任務處理器的名字
     * @param jobHandlerParam 任務處理器的引數
     * @param cronExpression CRON 表示式
     * @param retryCount 重試次數
     * @param retryInterval 重試間隔
     * @throws SchedulerException 更新異常
     */
    public void updateJob(String jobHandlerName, String jobHandlerParam, String cronExpression,
                          Integer retryCount, Integer retryInterval)
            throws SchedulerException {
        validateScheduler();
        // 建立新 Trigger 物件
        Trigger newTrigger = this.buildTrigger(jobHandlerName, jobHandlerParam, cronExpression, retryCount, retryInterval);
        // 修改排程
        scheduler.rescheduleJob(new TriggerKey(jobHandlerName), newTrigger);
    }

    /**
     * 刪除 Quartz 中的 Job
     *
     * @param jobHandlerName 任務處理器的名字
     * @throws SchedulerException 刪除異常
     */
    public void deleteJob(String jobHandlerName) throws SchedulerException {
        validateScheduler();
        // 暫停 Trigger 物件
        scheduler.pauseTrigger(new TriggerKey(jobHandlerName));
        // 取消並刪除 Job 排程
        scheduler.unscheduleJob(new TriggerKey(jobHandlerName));
        scheduler.deleteJob(new JobKey(jobHandlerName));
    }

    /**
     * 暫停 Quartz 中的 Job
     *
     * @param jobHandlerName 任務處理器的名字
     * @throws SchedulerException 暫停異常
     */
    public void pauseJob(String jobHandlerName) throws SchedulerException {
        validateScheduler();
        scheduler.pauseJob(new JobKey(jobHandlerName));
    }

    /**
     * 啟動 Quartz 中的 Job
     *
     * @param jobHandlerName 任務處理器的名字
     * @throws SchedulerException 啟動異常
     */
    public void resumeJob(String jobHandlerName) throws SchedulerException {
        validateScheduler();
        scheduler.resumeJob(new JobKey(jobHandlerName));
        scheduler.resumeTrigger(new TriggerKey(jobHandlerName));
    }

    /**
     * 立即觸發一次 Quartz 中的 Job
     *
     * @param jobId 任務編號
     * @param jobHandlerName 任務處理器的名字
     * @param jobHandlerParam 任務處理器的引數
     * @throws SchedulerException 觸發異常
     */
    public void triggerJob(Long jobId, String jobHandlerName, String jobHandlerParam)
            throws SchedulerException {
        validateScheduler();
        // 觸發任務
        JobDataMap data = new JobDataMap(); // 無需重試，所以不設定 retryCount 和 retryInterval
        data.put(JobDataKeyEnum.JOB_ID.name(), jobId);
        data.put(JobDataKeyEnum.JOB_HANDLER_NAME.name(), jobHandlerName);
        data.put(JobDataKeyEnum.JOB_HANDLER_PARAM.name(), jobHandlerParam);
        scheduler.triggerJob(new JobKey(jobHandlerName), data);
    }

    /**
     * 構建 Cron 觸發器
     *
     * 觸發器以處理器名作為標識。處理器引數和重試配置寫入觸發器的 JobDataMap，執行時由 JobHandlerInvoker 讀取。
     */
    private Trigger buildTrigger(String jobHandlerName, String jobHandlerParam, String cronExpression,
                                 Integer retryCount, Integer retryInterval) {
        return TriggerBuilder.newTrigger()
                .withIdentity(jobHandlerName)
                .withSchedule(CronScheduleBuilder.cronSchedule(cronExpression))
                .usingJobData(JobDataKeyEnum.JOB_HANDLER_PARAM.name(), jobHandlerParam)
                .usingJobData(JobDataKeyEnum.JOB_RETRY_COUNT.name(), retryCount)
                .usingJobData(JobDataKeyEnum.JOB_RETRY_INTERVAL.name(), retryInterval)
                .build();
    }

    private void validateScheduler() {
        if (scheduler == null) {
            throw exception0(NOT_IMPLEMENTED.getCode(),
                    "[排程任務 - 已禁用][參考 https://doc.iocoder.cn/job/ 開啟]");
        }
    }

}
