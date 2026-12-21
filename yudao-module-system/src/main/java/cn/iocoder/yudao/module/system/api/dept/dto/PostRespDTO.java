package cn.iocoder.yudao.module.system.api.dept.dto;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import lombok.Data;

/**
 * 崗位 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class PostRespDTO {

    /**
     * 崗位序號
     */
    private Long id;
    /**
     * 崗位名稱
     */
    private String name;
    /**
     * 崗位編碼
     */
    private String code;
    /**
     * 崗位排序
     */
    private Integer sort;
    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;

}
