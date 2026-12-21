package cn.iocoder.yudao.module.system.service.logger;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.api.logger.dto.LoginLogCreateReqDTO;
import cn.iocoder.yudao.module.system.controller.admin.logger.vo.loginlog.LoginLogPageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.logger.LoginLogDO;

import jakarta.validation.Valid;

/**
 * 登入日誌 Service 介面
 */
public interface LoginLogService {

    /**
     * 獲得登入日誌
     *
     * @param id 編號
     * @return 登入日誌
     */
    LoginLogDO getLoginLog(Long id);

    /**
     * 獲得登入日誌分頁
     *
     * @param pageReqVO 分頁條件
     * @return 登入日誌分頁
     */
    PageResult<LoginLogDO> getLoginLogPage(LoginLogPageReqVO pageReqVO);

    /**
     * 建立登入日誌
     *
     * @param reqDTO 日誌資訊
     */
    void createLoginLog(@Valid LoginLogCreateReqDTO reqDTO);

}
