package cn.iocoder.yudao.framework.common.biz.system.dict.dto;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import lombok.Data;

/**
 * 字典資料 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class DictDataRespDTO {

    /**
     * 字典標籤
     */
    private String label;
    /**
     * 字典值
     */
    private String value;
    /**
     * 字典型別
     */
    private String dictType;
    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;

}
