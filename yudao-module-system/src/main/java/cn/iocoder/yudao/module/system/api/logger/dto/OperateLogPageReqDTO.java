package cn.iocoder.yudao.module.system.api.logger.dto;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import lombok.Data;

/**
 * 操作日誌分頁 Request DTO
 *
 * @author HUIHUI
 */
@Data
public class OperateLogPageReqDTO extends PageParam {

    /**
     * 模組型別
     */
    private String type;
    /**
     * 模組資料編號
     */
    private Long bizId;

    /**
     * 使用者編號
     */
    private Long userId;

}
