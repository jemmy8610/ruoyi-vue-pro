package cn.iocoder.yudao.module.system.service.logger;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.biz.system.logger.dto.OperateLogCreateReqDTO;
import cn.iocoder.yudao.module.system.api.logger.dto.OperateLogPageReqDTO;
import cn.iocoder.yudao.module.system.controller.admin.logger.vo.operatelog.OperateLogPageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.logger.OperateLogDO;

/**
 * 操作日誌 Service 介面
 *
 * @author 芋道原始碼
 */
public interface OperateLogService {

    /**
     * 記錄操作日誌
     *
     * @param createReqDTO 建立請求
     */
    void createOperateLog(OperateLogCreateReqDTO createReqDTO);

    /**
     * 獲得操作日誌
     *
     * @param id 編號
     * @return 操作日誌
     */
    OperateLogDO getOperateLog(Long id);

    /**
     * 獲得操作日誌分頁列表
     *
     * @param pageReqVO 分頁條件
     * @return 操作日誌分頁列表
     */
    PageResult<OperateLogDO> getOperateLogPage(OperateLogPageReqVO pageReqVO);

    /**
     * 獲得操作日誌分頁列表
     *
     * @param pageReqVO 分頁條件
     * @return 操作日誌分頁列表
     */
    PageResult<OperateLogDO> getOperateLogPage(OperateLogPageReqDTO pageReqVO);

}
