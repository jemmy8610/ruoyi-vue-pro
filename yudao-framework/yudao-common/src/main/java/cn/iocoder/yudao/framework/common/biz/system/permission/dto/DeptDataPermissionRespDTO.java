package cn.iocoder.yudao.framework.common.biz.system.permission.dto;

import lombok.Data;

import java.util.HashSet;
import java.util.Set;

/**
 * 部門的資料許可權 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class DeptDataPermissionRespDTO {

    /**
     * 是否可檢視全部資料
     */
    private Boolean all;
    /**
     * 是否可檢視自己的資料
     */
    private Boolean self;
    /**
     * 可檢視的部門編號陣列
     */
    private Set<Long> deptIds;

    public DeptDataPermissionRespDTO() {
        this.all = false;
        this.self = false;
        this.deptIds = new HashSet<>();
    }

}
