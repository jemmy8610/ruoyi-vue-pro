package cn.iocoder.yudao.framework.common.biz.infra.logger;

import cn.iocoder.yudao.framework.common.biz.infra.logger.dto.ApiErrorLogCreateReqDTO;

import jakarta.validation.Valid;
import org.springframework.scheduling.annotation.Async;

/**
 * API 錯誤日誌的 API 介面
 *
 * @author 芋道原始碼
 */
public interface ApiErrorLogCommonApi {

    /**
     * 建立 API 錯誤日誌
     *
     * @param createDTO 建立資訊
     */
    void createApiErrorLog(@Valid ApiErrorLogCreateReqDTO createDTO);

    /**
     * 【非同步】建立 API 異常日誌
     *
     * @param createDTO 異常日誌 DTO
     */
    @Async
    default void createApiErrorLogAsync(ApiErrorLogCreateReqDTO createDTO) {
        createApiErrorLog(createDTO);
    }

}
