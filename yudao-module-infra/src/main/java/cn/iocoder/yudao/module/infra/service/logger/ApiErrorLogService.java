package cn.iocoder.yudao.module.infra.service.logger;

import cn.iocoder.yudao.framework.common.biz.infra.logger.dto.ApiErrorLogCreateReqDTO;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.infra.controller.admin.logger.vo.apierrorlog.ApiErrorLogPageReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.logger.ApiErrorLogDO;

/**
 * API 錯誤日誌 Service 介面
 *
 * @author 芋道原始碼
 */
public interface ApiErrorLogService {

    /**
     * 建立 API 錯誤日誌
     *
     * @param createReqDTO API 錯誤日誌
     */
    void createApiErrorLog(ApiErrorLogCreateReqDTO createReqDTO);

    /**
     * 獲得 API 錯誤日誌
     *
     * @param id 編號
     * @return API 錯誤日誌
     */
    ApiErrorLogDO getApiErrorLog(Long id);

    /**
     * 獲得 API 錯誤日誌分頁
     *
     * @param pageReqVO 分頁查詢
     * @return API 錯誤日誌分頁
     */
    PageResult<ApiErrorLogDO> getApiErrorLogPage(ApiErrorLogPageReqVO pageReqVO);

    /**
     * 更新 API 錯誤日誌已處理
     *
     * @param id            API 日誌編號
     * @param processStatus 處理結果
     * @param processUserId 處理人
     */
    void updateApiErrorLogProcess(Long id, Integer processStatus, Long processUserId);

    /**
     * 清理 exceedDay 天前的錯誤日誌
     *
     * @param exceedDay   超過多少天就進行清理
     * @param deleteLimit 清理的間隔條數
     */
    Integer cleanApiErrorLog(Integer exceedDay, Integer deleteLimit);

}
