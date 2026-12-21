package cn.iocoder.yudao.module.system.api.permission;

import cn.iocoder.yudao.framework.common.biz.system.permission.PermissionCommonApi;

import java.util.Collection;
import java.util.Set;

/**
 * 許可權 API 介面
 *
 * @author 芋道原始碼
 */
public interface PermissionApi extends PermissionCommonApi {

    /**
     * 獲得擁有多個角色的使用者編號集合
     *
     * @param roleIds 角色編號集合
     * @return 使用者編號集合
     */
    Set<Long> getUserRoleIdListByRoleIds(Collection<Long> roleIds);

    /**
     * 獲得使用者擁有的、開啟狀態的角色標識集合
     *
     * @param userId 使用者編號
     * @return 角色標識集合
     */
    Set<String> getEnabledUserRoleCodeList(Long userId);

}
