package cn.iocoder.yudao.module.system.service.permission;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.permission.vo.role.RolePageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.permission.vo.role.RoleSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.RoleDO;
import jakarta.validation.Valid;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 角色 Service 介面
 *
 * @author 芋道原始碼
 */
public interface RoleService {

    /**
     * 建立角色
     *
     * @param createReqVO 建立角色資訊
     * @param type 角色型別
     * @return 角色編號
     */
    Long createRole(@Valid RoleSaveReqVO createReqVO, Integer type);

    /**
     * 更新角色
     *
     * @param updateReqVO 更新角色資訊
     */
    void updateRole(@Valid RoleSaveReqVO updateReqVO);

    /**
     * 刪除角色
     *
     * @param id 角色編號
     */
    void deleteRole(Long id);

    /**
     * 批次刪除角色
     *
     * @param ids 角色編號陣列
     */
    void deleteRoleList(List<Long> ids);

    /**
     * 設定角色的資料許可權
     *
     * @param id 角色編號
     * @param dataScope 資料範圍
     * @param dataScopeDeptIds 部門編號陣列
     */
    void updateRoleDataScope(Long id, Integer dataScope, Set<Long> dataScopeDeptIds);

    /**
     * 獲得角色
     *
     * @param id 角色編號
     * @return 角色
     */
    RoleDO getRole(Long id);

    /**
     * 獲得角色，從快取中
     *
     * @param id 角色編號
     * @return 角色
     */
    RoleDO getRoleFromCache(Long id);

    /**
     * 獲得角色列表
     *
     * @param ids 角色編號陣列
     * @return 角色列表
     */
    List<RoleDO> getRoleList(Collection<Long> ids);

    /**
     * 獲得角色陣列，從快取中
     *
     * @param ids 角色編號陣列
     * @return 角色陣列
     */
    List<RoleDO> getRoleListFromCache(Collection<Long> ids);

    /**
     * 獲得角色列表
     *
     * @param statuses 篩選的狀態
     * @return 角色列表
     */
    List<RoleDO> getRoleListByStatus(Collection<Integer> statuses);

    /**
     * 獲得所有角色列表
     *
     * @return 角色列表
     */
    List<RoleDO> getRoleList();

    /**
     * 獲得角色分頁
     *
     * @param reqVO 角色分頁查詢
     * @return 角色分頁結果
     */
    PageResult<RoleDO> getRolePage(RolePageReqVO reqVO);

    /**
     * 判斷角色編號陣列中，是否有管理員
     *
     * @param ids 角色編號陣列
     * @return 是否有管理員
     */
    boolean hasAnySuperAdmin(Collection<Long> ids);

    /**
     * 校驗角色們是否有效。如下情況，視為無效：
     * 1. 角色編號不存在
     * 2. 角色被禁用
     *
     * @param ids 角色編號陣列
     */
    void validateRoleList(Collection<Long> ids);

}
