package cn.iocoder.yudao.module.infra.service.job;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.infra.controller.admin.job.vo.job.JobPageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.job.vo.job.JobSaveReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.job.JobDO;
import jakarta.validation.Valid;
import org.quartz.SchedulerException;

import java.util.List;

/**
 * 排程任務 Service 介面
 *
 * @author 芋道原始碼
 */
public interface JobService {

    /**
     * 建立排程任務
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createJob(@Valid JobSaveReqVO createReqVO) throws SchedulerException;

    /**
     * 更新排程任務
     *
     * @param updateReqVO 更新資訊
     */
    void updateJob(@Valid JobSaveReqVO updateReqVO) throws SchedulerException;

    /**
     * 更新排程任務的狀態
     *
     * @param id     任務編號
     * @param status 狀態
     */
    void updateJobStatus(Long id, Integer status) throws SchedulerException;

    /**
     * 觸發排程任務
     *
     * @param id 任務編號
     */
    void triggerJob(Long id) throws SchedulerException;

    /**
     * 同步排程任務
     *
     * 目的：自己儲存的 Job 資訊，強制同步到 Quartz 中
     */
    void syncJob() throws SchedulerException;

    /**
     * 刪除排程任務
     *
     * @param id 編號
     */
    void deleteJob(Long id) throws SchedulerException;

    /**
     * 批次刪除排程任務
     *
     * @param ids 編號列表
     */
    void deleteJobList(List<Long> ids) throws SchedulerException;

    /**
     * 獲得排程任務
     *
     * @param id 編號
     * @return 排程任務
     */
    JobDO getJob(Long id);

    /**
     * 獲得排程任務分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 排程任務分頁
     */
    PageResult<JobDO> getJobPage(JobPageReqVO pageReqVO);

}
