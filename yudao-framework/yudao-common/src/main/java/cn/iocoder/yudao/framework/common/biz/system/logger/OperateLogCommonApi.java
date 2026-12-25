package cn.iocoder.yudao.framework.common.biz.system.logger;

import cn.iocoder.yudao.framework.common.biz.system.logger.dto.OperateLogCreateReqDTO;
import jakarta.validation.Valid;
import org.springframework.scheduling.annotation.Async;

/**
 * 操作日誌 API 介面
 *
 * @author 芋道原始碼
 */
public interface OperateLogCommonApi {

    /**
     * 建立操作日誌
     *
     * @param createReqDTO 請求
     */
    void createOperateLog(@Valid OperateLogCreateReqDTO createReqDTO);

    /**
     * 【非同步】建立操作日誌
     *
     * @param createReqDTO 請求
     */
    @Async
    default void createOperateLogAsync(OperateLogCreateReqDTO createReqDTO) {
        createOperateLog(createReqDTO);
    }

}
