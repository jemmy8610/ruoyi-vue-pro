package cn.iocoder.yudao.module.system.api.permission;

import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.module.system.api.permission.dto.RoleRespDTO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 角色 API 介面
 *
 * @author 芋道原始碼
 */
public interface RoleApi {

    /**
     * 校驗角色們是否有效。如下情況，視為無效：
     * 1. 角色編號不存在
     * 2. 角色被禁用
     *
     * @param ids 角色編號陣列
     */
    void validRoleList(Collection<Long> ids);

    /**
     * 獲得角色資訊
     *
     * @param id 角色編號
     * @return 角色資訊
     */
    RoleRespDTO getRole(Long id);

    /**
     * 獲得角色資訊陣列
     *
     * @param ids 角色編號陣列
     * @return 角色資訊陣列
     */
    List<RoleRespDTO> getRoleList(Collection<Long> ids);

    /**
     * 獲得指定編號的角色 Map
     *
     * @param ids 角色編號陣列
     * @return 角色 Map
     */
    default Map<Long, RoleRespDTO> getRoleMap(Collection<Long> ids) {
        List<RoleRespDTO> list = getRoleList(ids);
        return CollectionUtils.convertMap(list, RoleRespDTO::getId);
    }

}
