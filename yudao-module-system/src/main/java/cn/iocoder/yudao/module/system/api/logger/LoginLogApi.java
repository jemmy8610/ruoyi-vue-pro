package cn.iocoder.yudao.module.system.api.logger;

import cn.iocoder.yudao.module.system.api.logger.dto.LoginLogCreateReqDTO;

import jakarta.validation.Valid;

/**
 * 登入日誌的 API 介面
 *
 * @author 芋道原始碼
 */
public interface LoginLogApi {

    /**
     * 建立登入日誌
     *
     * @param reqDTO 日誌資訊
     */
    void createLoginLog(@Valid LoginLogCreateReqDTO reqDTO);

}
