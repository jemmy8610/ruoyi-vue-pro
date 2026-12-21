package cn.iocoder.yudao.module.system.service.dept;

import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.module.system.controller.admin.dept.vo.dept.DeptListReqVO;
import cn.iocoder.yudao.module.system.controller.admin.dept.vo.dept.DeptSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.DeptDO;

import java.util.*;

/**
 * 部門 Service 介面
 *
 * @author 芋道原始碼
 */
public interface DeptService {

    /**
     * 建立部門
     *
     * @param createReqVO 部門資訊
     * @return 部門編號
     */
    Long createDept(DeptSaveReqVO createReqVO);

    /**
     * 更新部門
     *
     * @param updateReqVO 部門資訊
     */
    void updateDept(DeptSaveReqVO updateReqVO);

    /**
     * 刪除部門
     *
     * @param id 部門編號
     */
    void deleteDept(Long id);

    /**
     * 批次刪除部門
     *
     * @param ids 部門編號陣列
     * @param userId 操作的使用者編號，用於校驗資料許可權
     */
    void deleteDeptList(List<Long> ids, Long userId);

    /**
     * 獲得部門資訊
     *
     * @param id 部門編號
     * @return 部門資訊
     */
    DeptDO getDept(Long id);

    /**
     * 獲得部門資訊陣列
     *
     * @param ids 部門編號陣列
     * @return 部門資訊陣列
     */
    List<DeptDO> getDeptList(Collection<Long> ids);

    /**
     * 篩選部門列表
     *
     * @param reqVO 篩選條件請求 VO
     * @return 部門列表
     */
    List<DeptDO> getDeptList(DeptListReqVO reqVO);

    /**
     * 獲得指定編號的部門 Map
     *
     * @param ids 部門編號陣列
     * @return 部門 Map
     */
    default Map<Long, DeptDO> getDeptMap(Collection<Long> ids) {
        List<DeptDO> list = getDeptList(ids);
        return CollectionUtils.convertMap(list, DeptDO::getId);
    }

    /**
     * 獲得指定部門的所有子部門
     *
     * @param id 部門編號
     * @return 子部門列表
     */
    default List<DeptDO> getChildDeptList(Long id) {
        return getChildDeptList(Collections.singleton(id));
    }

    /**
     * 獲得指定部門的所有子部門
     *
     * @param ids 部門編號陣列
     * @return 子部門列表
     */
    List<DeptDO> getChildDeptList(Collection<Long> ids);

    /**
     * 獲得指定部門的所有父部門
     *
     * 按直屬父部門到根部門的順序返回，不包含指定部門自身。
     *
     * @param id 部門編號
     * @return 父部門列表
     */
    List<DeptDO> getParentDeptList(Long id);

    /**
     * 獲得指定領導者的部門列表
     *
     * @param id 領導者編號
     * @return 部門列表
     */
    List<DeptDO> getDeptListByLeaderUserId(Long id);

    /**
     * 獲得所有子部門，從快取中
     *
     * @param id 父部門編號
     * @return 子部門列表
     */
    Set<Long> getChildDeptIdListFromCache(Long id);

    /**
     * 校驗部門們是否有效。如下情況，視為無效：
     * 1. 部門編號不存在
     * 2. 部門被禁用
     *
     * @param ids 角色編號陣列
     */
    void validateDeptList(Collection<Long> ids);

}
