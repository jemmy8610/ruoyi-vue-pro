package cn.iocoder.yudao.module.system.api.dept.dto;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import lombok.Data;

/**
 * 部門 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class DeptRespDTO {

    /**
     * 部門編號
     */
    private Long id;
    /**
     * 部門名稱
     */
    private String name;
    /**
     * 父部門編號
     */
    private Long parentId;
    /**
     * 負責人的使用者編號
     */
    private Long leaderUserId;
    /**
     * 部門狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;

}
