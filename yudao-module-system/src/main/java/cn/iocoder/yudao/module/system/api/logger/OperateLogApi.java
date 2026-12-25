package cn.iocoder.yudao.module.system.api.logger;

import cn.iocoder.yudao.framework.common.biz.system.logger.OperateLogCommonApi;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.api.logger.dto.OperateLogPageReqDTO;
import cn.iocoder.yudao.module.system.api.logger.dto.OperateLogRespDTO;

/**
 * 操作日誌 API 介面
 *
 * @author 芋道原始碼
 */
public interface OperateLogApi extends OperateLogCommonApi {

    /**
     * 取得指定模組的指定資料的操作日誌分頁
     *
     * @param pageReqDTO 請求
     * @return 操作日誌分頁
     */
    PageResult<OperateLogRespDTO> getOperateLogPage(OperateLogPageReqDTO pageReqDTO);

}
