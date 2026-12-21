package cn.iocoder.yudao.module.system.api.permission.dto;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import lombok.Data;

/**
 * 角色 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class RoleRespDTO {

    /**
     * 角色編號
     */
    private Long id;
    /**
     * 角色名稱
     */
    private String name;
    /**
     * 角色編碼
     */
    private String code;
    /**
     * 顯示順序
     */
    private Integer sort;
    /**
     * 角色狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;

}
