package cn.iocoder.yudao.framework.common.biz.system.permission;

import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;

/**
 * 許可權 API 介面
 *
 * @author 芋道原始碼
 */
public interface PermissionCommonApi {

    /**
     * 判斷是否有許可權，任一一個即可
     *
     * @param userId 使用者編號
     * @param permissions 許可權
     * @return 是否
     */
    boolean hasAnyPermissions(Long userId, String... permissions);

    /**
     * 判斷是否有角色，任一一個即可
     *
     * @param userId 使用者編號
     * @param roles 角色陣列
     * @return 是否
     */
    boolean hasAnyRoles(Long userId, String... roles);

    /**
     * 獲得登陸使用者的部門資料許可權
     *
     * @param userId 使用者編號
     * @return 部門資料許可權
     */
    DeptDataPermissionRespDTO getDeptDataPermission(Long userId);

}
