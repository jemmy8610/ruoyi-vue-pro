package cn.iocoder.yudao.module.system.service.permission;

import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.RoleDO;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import static java.util.Collections.singleton;

/**
 * 許可權 Service 介面
 * <p>
 * 提供使用者-角色、角色-選單、角色-部門的關聯許可權處理
 *
 * @author 芋道原始碼
 */
public interface PermissionService {

    /**
     * 判斷是否有許可權，任一一個即可
     *
     * @param userId      使用者編號
     * @param permissions 許可權
     * @return 是否
     */
    boolean hasAnyPermissions(Long userId, String... permissions);

    /**
     * 判斷是否有角色，任一一個即可
     *
     * @param roles 角色陣列
     * @return 是否
     */
    boolean hasAnyRoles(Long userId, String... roles);

    // ========== 角色-選單的相關方法  ==========

    /**
     * 設定角色選單
     *
     * @param roleId  角色編號
     * @param menuIds 選單編號集合
     */
    void assignRoleMenu(Long roleId, Set<Long> menuIds);

    /**
     * 處理角色刪除時，刪除關聯授權資料
     *
     * @param roleId 角色編號
     */
    void processRoleDeleted(Long roleId);

    /**
     * 處理選單刪除時，刪除關聯授權資料
     *
     * @param menuId 選單編號
     */
    void processMenuDeleted(Long menuId);

    /**
     * 獲得角色擁有的選單編號集合
     *
     * @param roleId 角色編號
     * @return 選單編號集合
     */
    default Set<Long> getMenuIdListByRoleId(Long roleId) {
        return getMenuIdListByRoleIds(singleton(roleId));
    }

    /**
     * 獲得角色們擁有的選單編號集合
     *
     * @param roleIds 角色編號陣列
     * @return 選單編號集合
     */
    Set<Long> getMenuIdListByRoleIds(Collection<Long> roleIds);

    /**
     * 獲得擁有指定選單的角色編號陣列，從快取中取得
     *
     * @param menuId 選單編號
     * @return 角色編號陣列
     */
    Set<Long> getMenuRoleIdListByMenuIdFromCache(Long menuId);

    // ========== 使用者-角色的相關方法  ==========

    /**
     * 設定使用者角色
     *
     * @param userId  角色編號
     * @param roleIds 角色編號集合
     */
    void assignUserRole(Long userId, Set<Long> roleIds);

    /**
     * 處理使用者刪除時，刪除關聯授權資料
     *
     * @param userId 使用者編號
     */
    void processUserDeleted(Long userId);

    /**
     * 獲得擁有多個角色的使用者編號集合
     *
     * @param roleIds 角色編號集合
     * @return 使用者編號集合
     */
    Set<Long> getUserIdListByRoleIds(Collection<Long> roleIds);

    /**
     * 獲得使用者擁有的角色編號集合
     *
     * @param userId 使用者編號
     * @return 角色編號集合
     */
    Set<Long> getUserRoleIdListByUserId(Long userId);

    /**
     * 獲得使用者擁有的角色編號集合，從快取中取得
     *
     * @param userId 使用者編號
     * @return 角色編號集合
     */
    Set<Long> getUserRoleIdListByUserIdFromCache(Long userId);

    /**
     * 獲得使用者擁有的角色，並且這些角色是開啟狀態的，從快取中取得
     *
     * @param userId 使用者編號
     * @return 使用者擁有的角色
     */
    List<RoleDO> getEnableUserRoleListByUserIdFromCache(Long userId);

    // ========== 使用者-部門的相關方法  ==========

    /**
     * 設定角色的資料許可權
     *
     * @param roleId           角色編號
     * @param dataScope        資料範圍
     * @param dataScopeDeptIds 部門編號陣列
     */
    void assignRoleDataScope(Long roleId, Integer dataScope, Set<Long> dataScopeDeptIds);

    /**
     * 獲得登陸使用者的部門資料許可權
     *
     * @param userId 使用者編號
     * @return 部門資料許可權
     */
    DeptDataPermissionRespDTO getDeptDataPermission(Long userId);

}
