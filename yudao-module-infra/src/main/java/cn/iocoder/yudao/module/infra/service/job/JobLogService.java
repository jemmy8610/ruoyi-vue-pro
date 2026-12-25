package cn.iocoder.yudao.module.infra.service.job;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.quartz.core.service.JobLogFrameworkService;
import cn.iocoder.yudao.module.infra.controller.admin.job.vo.log.JobLogPageReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.job.JobLogDO;

/**
 * Job 日誌 Service 介面
 *
 * @author 芋道原始碼
 */
public interface JobLogService extends JobLogFrameworkService {

    /**
     * 獲得排程任務
     *
     * @param id 編號
     * @return 排程任務
     */
    JobLogDO getJobLog(Long id);

    /**
     * 獲得排程任務分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 排程任務分頁
     */
    PageResult<JobLogDO> getJobLogPage(JobLogPageReqVO pageReqVO);

    /**
     * 清理 exceedDay 天前的任務日誌
     *
     * @param exceedDay   超過多少天就進行清理
     * @param deleteLimit 清理的間隔條數
     */
    Integer cleanJobLog(Integer exceedDay, Integer deleteLimit);

}
