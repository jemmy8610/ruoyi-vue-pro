package cn.iocoder.yudao.module.system.service.dept;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.datapermission.core.annotation.DataPermission;
import cn.iocoder.yudao.framework.datapermission.core.aop.DataPermissionContextHolder;
import cn.iocoder.yudao.module.system.controller.admin.dept.vo.dept.DeptListReqVO;
import cn.iocoder.yudao.module.system.controller.admin.dept.vo.dept.DeptSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.DeptDO;
import cn.iocoder.yudao.module.system.dal.mysql.dept.DeptMapper;
import cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants;
import cn.iocoder.yudao.module.system.service.permission.PermissionService;
import com.google.common.annotations.VisibleForTesting;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import jakarta.annotation.Resource;
import java.util.*;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertSet;
import static cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils.skipPermissionCheck;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;

/**
 * 部門 Service 實現類
 *
 * @author 芋道原始碼
 */
@Service
@Validated
@Slf4j
public class DeptServiceImpl implements DeptService {

    @Resource
    private DeptMapper deptMapper;

    @Resource
    @Lazy // 延遲，避免迴圈依賴報錯
    private PermissionService permissionService;

    @Override
    @CacheEvict(cacheNames = RedisKeyConstants.DEPT_CHILDREN_ID_LIST,
            allEntries = true) // allEntries 清空所有快取，因為操作一個部門，涉及到多個快取
    public Long createDept(DeptSaveReqVO createReqVO) {
        if (createReqVO.getParentId() == null) {
            createReqVO.setParentId(DeptDO.PARENT_ID_ROOT);
        }
        // 校驗父部門的有效性
        validateParentDept(null, createReqVO.getParentId());
        // 校驗部門名的唯一性
        validateDeptNameUnique(null, createReqVO.getParentId(), createReqVO.getName());

        // 插入部門
        DeptDO dept = BeanUtils.toBean(createReqVO, DeptDO.class);
        deptMapper.insert(dept);
        return dept.getId();
    }

    @Override
    @CacheEvict(cacheNames = RedisKeyConstants.DEPT_CHILDREN_ID_LIST,
            allEntries = true) // allEntries 清空所有快取，因為操作一個部門，涉及到多個快取
    public void updateDept(DeptSaveReqVO updateReqVO) {
        if (updateReqVO.getParentId() == null) {
            updateReqVO.setParentId(DeptDO.PARENT_ID_ROOT);
        }
        // 校驗自己存在
        validateDeptExists(updateReqVO.getId());
        // 校驗父部門的有效性
        validateParentDept(updateReqVO.getId(), updateReqVO.getParentId());
        // 校驗部門名的唯一性
        validateDeptNameUnique(updateReqVO.getId(), updateReqVO.getParentId(), updateReqVO.getName());

        // 更新部門
        DeptDO updateObj = BeanUtils.toBean(updateReqVO, DeptDO.class);
        deptMapper.updateById(updateObj);
    }

    @Override
    @CacheEvict(cacheNames = RedisKeyConstants.DEPT_CHILDREN_ID_LIST,
            allEntries = true) // allEntries 清空所有快取，因為操作一個部門，涉及到多個快取
    public void deleteDept(Long id) {
        // 校驗是否存在
        validateDeptExists(id);
        // 校驗是否有子部門
        if (deptMapper.selectCountByParentId(id) > 0) {
            throw exception(DEPT_EXITS_CHILDREN);
        }
        // 刪除部門
        deptMapper.deleteById(id);
    }

    @Override
    @CacheEvict(cacheNames = RedisKeyConstants.DEPT_CHILDREN_ID_LIST,
            allEntries = true) // allEntries 清空所有快取，因為操作一個部門，涉及到多個快取
    public void deleteDeptList(List<Long> ids, Long userId) {
        // 校驗資料許可權
        validateDeptListDataScope(ids, userId);
        // 校驗是否有子部門
        for (Long id : ids) {
            if (deptMapper.selectCountByParentId(id) > 0) {
                throw exception(DEPT_EXITS_CHILDREN);
            }
        }

        // 批次刪除部門
        deptMapper.deleteByIds(ids);
    }

    /**
     * 校驗部門們是否都在使用者的資料許可權範圍內，任一不在則整體拒絕
     *
     * 原因：資料許可權外掛只會刪除範圍內的部門，導致批次刪除時“部分成功”
     * 相關 PR：https://gitee.com/zhijiantianya/ruoyi-vue-pro/pulls/1582
     *
     * @param ids 部門編號陣列
     * @param userId 使用者編號
     */
    @VisibleForTesting
    void validateDeptListDataScope(Collection<Long> ids, Long userId) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        // 特殊：跨租戶訪問、忽略資料許可權時，與資料許可權外掛保持一致，無需校驗
        if (skipPermissionCheck()) {
            return;
        }
        DataPermission dataPermission = DataPermissionContextHolder.get();
        if (dataPermission != null && !dataPermission.enable()) {
            return;
        }

        // 校驗每個部門：與 DeptDataPermissionRule 對部門表的過濾保持一致
        DeptDataPermissionRespDTO deptDataPermission = permissionService.getDeptDataPermission(userId);
        if (Boolean.TRUE.equals(deptDataPermission.getAll())) {
            return;
        }
        for (Long id : ids) {
            if (!CollUtil.contains(deptDataPermission.getDeptIds(), id)) {
                throw exception(DEPT_NOT_IN_SCOPE, id);
            }
        }
    }

    @VisibleForTesting
    void validateDeptExists(Long id) {
        if (id == null) {
            return;
        }
        DeptDO dept = deptMapper.selectById(id);
        if (dept == null) {
            throw exception(DEPT_NOT_FOUND);
        }
    }

    @VisibleForTesting
    void validateParentDept(Long id, Long parentId) {
        if (parentId == null || DeptDO.PARENT_ID_ROOT.equals(parentId)) {
            return;
        }
        // 1. 不能設定自己為父部門
        if (ObjUtil.equals(id, parentId)) {
            throw exception(DEPT_PARENT_ERROR);
        }
        // 2. 父部門不存在
        DeptDO parentDept = deptMapper.selectById(parentId);
        if (parentDept == null) {
            throw exception(DEPT_PARENT_NOT_EXITS);
        }
        // 3. 遞迴校驗父部門，如果父部門是自己的子部門，則報錯，避免形成環路
        if (id == null) { // id 為空，說明新增，不需要考慮環路
            return;
        }
        for (int i = 0; i < Short.MAX_VALUE; i++) {
            // 3.1 校驗環路
            parentId = parentDept.getParentId();
            if (ObjUtil.equals(id, parentId)) {
                throw exception(DEPT_PARENT_IS_CHILD);
            }
            // 3.2 繼續遞迴下一級父部門
            if (parentId == null || DeptDO.PARENT_ID_ROOT.equals(parentId)) {
                break;
            }
            parentDept = deptMapper.selectById(parentId);
            if (parentDept == null) {
                break;
            }
        }
    }

    @VisibleForTesting
    void validateDeptNameUnique(Long id, Long parentId, String name) {
        DeptDO dept = deptMapper.selectByParentIdAndName(parentId, name);
        if (dept == null) {
            return;
        }
        // 如果 id 為空，說明不用比較是否為相同 id 的部門
        if (id == null) {
            throw exception(DEPT_NAME_DUPLICATE);
        }
        if (ObjUtil.notEqual(dept.getId(), id)) {
            throw exception(DEPT_NAME_DUPLICATE);
        }
    }

    @Override
    public DeptDO getDept(Long id) {
        return deptMapper.selectById(id);
    }

    @Override
    public List<DeptDO> getDeptList(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyList();
        }
        return deptMapper.selectByIds(ids);
    }

    @Override
    public List<DeptDO> getDeptList(DeptListReqVO reqVO) {
        List<DeptDO> list = deptMapper.selectList(reqVO);
        list.sort(Comparator.comparing(DeptDO::getSort));
        return list;
    }

    @Override
    public List<DeptDO> getChildDeptList(Collection<Long> ids) {
        List<DeptDO> children = new LinkedList<>();
        // 遍歷每一層
        Collection<Long> parentIds = ids;
        for (int i = 0; i < Short.MAX_VALUE; i++) { // 使用 Short.MAX_VALUE 避免 bug 場景下，存在死迴圈
            // 查詢當前層，所有的子部門
            List<DeptDO> depts = deptMapper.selectListByParentId(parentIds);
            // 1. 如果沒有子部門，則結束遍歷
            if (CollUtil.isEmpty(depts)) {
                break;
            }
            // 2. 如果有子部門，繼續遍歷
            children.addAll(depts);
            parentIds = convertSet(depts, DeptDO::getId);
        }
        return children;
    }

    @Override
    public List<DeptDO> getParentDeptList(Long id) {
        List<DeptDO> parents = new ArrayList<>();
        Set<Long> visitedDeptIds = new HashSet<>();
        visitedDeptIds.add(id);
        DeptDO dept = getDept(id);
        for (int i = 0; i < Short.MAX_VALUE; i++) {
            if (dept == null || dept.getParentId() == null
                    || ObjUtil.equals(dept.getParentId(), DeptDO.PARENT_ID_ROOT)
                    || visitedDeptIds.contains(dept.getParentId())) {
                break;
            }
            visitedDeptIds.add(dept.getParentId());
            dept = getDept(dept.getParentId());
            if (dept == null) {
                break;
            }
            parents.add(dept);
        }
        return parents;
    }

    @Override
    public List<DeptDO> getDeptListByLeaderUserId(Long id) {
        return deptMapper.selectListByLeaderUserId(id);
    }

    @Override
    @DataPermission(enable = false) // 禁用資料許可權，避免建立不正確的快取
    @Cacheable(cacheNames = RedisKeyConstants.DEPT_CHILDREN_ID_LIST, key = "#id")
    public Set<Long> getChildDeptIdListFromCache(Long id) {
        List<DeptDO> children = getChildDeptList(id);
        return convertSet(children, DeptDO::getId);
    }

    @Override
    public void validateDeptList(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        // 獲得科室資訊
        Map<Long, DeptDO> deptMap = getDeptMap(ids);
        // 校驗
        ids.forEach(id -> {
            DeptDO dept = deptMap.get(id);
            if (dept == null) {
                throw exception(DEPT_NOT_FOUND);
            }
            if (CommonStatusEnum.isDisable(dept.getStatus())) {
                throw exception(DEPT_NOT_ENABLE, dept.getName());
            }
        });
    }

}
