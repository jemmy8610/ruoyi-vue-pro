package cn.iocoder.yudao.module.infra.service.logger;

import cn.iocoder.yudao.framework.common.biz.infra.logger.dto.ApiAccessLogCreateReqDTO;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.infra.controller.admin.logger.vo.apiaccesslog.ApiAccessLogPageReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.logger.ApiAccessLogDO;

/**
 * API 存取日誌 Service 介面
 *
 * @author 芋道原始碼
 */
public interface ApiAccessLogService {

    /**
     * 建立 API 存取日誌
     *
     * @param createReqDTO API 存取日誌
     */
    void createApiAccessLog(ApiAccessLogCreateReqDTO createReqDTO);

    /**
     * 獲得 API 存取日誌
     *
     * @param id 編號
     * @return API 存取日誌
     */
    ApiAccessLogDO getApiAccessLog(Long id);

    /**
     * 獲得 API 存取日誌分頁
     *
     * @param pageReqVO 分頁查詢
     * @return API 存取日誌分頁
     */
    PageResult<ApiAccessLogDO> getApiAccessLogPage(ApiAccessLogPageReqVO pageReqVO);

    /**
     * 清理 exceedDay 天前的存取日誌
     *
     * @param exceedDay   超過多少天就進行清理
     * @param deleteLimit 清理的間隔條數
     */
    Integer cleanApiAccessLog(Integer exceedDay, Integer deleteLimit);

}
