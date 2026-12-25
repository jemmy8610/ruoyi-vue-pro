package cn.iocoder.yudao.framework.common.biz.infra.logger;

import cn.iocoder.yudao.framework.common.biz.infra.logger.dto.ApiAccessLogCreateReqDTO;
import jakarta.validation.Valid;
import org.springframework.scheduling.annotation.Async;

/**
 * API 存取日誌的 API 介面
 *
 * @author 芋道原始碼
 */
public interface ApiAccessLogCommonApi {

    /**
     * 建立 API 存取日誌
     *
     * @param createDTO 建立資訊
     */
    void createApiAccessLog(@Valid ApiAccessLogCreateReqDTO createDTO);

    /**
     * 【非同步】建立 API 存取日誌
     *
     * @param createDTO 存取日誌 DTO
     */
    @Async
    default void createApiAccessLogAsync(ApiAccessLogCreateReqDTO createDTO) {
        createApiAccessLog(createDTO);
    }

}
