package cn.iocoder.yudao.module.system.api.dept;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.module.system.api.dept.dto.DeptRespDTO;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 部門 API 介面
 *
 * @author 芋道原始碼
 */
public interface DeptApi {

    /**
     * 獲得部門資訊
     *
     * @param id 部門編號
     * @return 部門資訊
     */
    DeptRespDTO getDept(Long id);

    /**
     * 獲得部門資訊陣列
     *
     * @param ids 部門編號陣列
     * @return 部門資訊陣列
     */
    List<DeptRespDTO> getDeptList(Collection<Long> ids);

    /**
     * 驗證部門們是否有效。如下情況，視為無效：
     * 1. 部門編號不存在
     * 2. 部門被禁用
     *
     * @param ids 角色編號陣列
     */
    void validateDeptList(Collection<Long> ids);

    /**
     * 獲得指定編號的部門 Map
     *
     * @param ids 部門編號陣列
     * @return 部門 Map
     */
    default Map<Long, DeptRespDTO> getDeptMap(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyMap();
        }
        List<DeptRespDTO> list = getDeptList(ids);
        return CollectionUtils.convertMap(list, DeptRespDTO::getId);
    }

    /**
     * 獲得指定部門的所有子部門
     *
     * @param id 部門編號
     * @return 子部門列表
     */
    default List<DeptRespDTO> getChildDeptList(Long id) {
        return getChildDeptList(Collections.singleton(id));
    }

    /**
     * 獲得指定部門的所有子部門
     *
     * @param ids 部門編號陣列
     * @return 子部門列表
     */
    List<DeptRespDTO> getChildDeptList(Collection<Long> ids);

    /**
     * 獲得指定部門的所有父部門
     *
     * 按直屬父部門到根部門的順序返回，不包含指定部門自身。
     *
     * @param id 部門編號
     * @return 父部門列表
     */
    List<DeptRespDTO> getParentDeptList(Long id);

}
