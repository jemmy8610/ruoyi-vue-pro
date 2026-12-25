package cn.iocoder.yudao.module.system.api.user;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.module.system.api.user.dto.AdminUserRespDTO;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Admin 使用者 API 介面
 *
 * @author 芋道原始碼
 */
public interface AdminUserApi {

    /**
     * 透過使用者 ID 查詢使用者
     *
     * @param id 使用者ID
     * @return 使用者物件資訊
     */
    AdminUserRespDTO getUser(Long id);

    /**
     * 透過手機號碼查詢使用者
     *
     * @param mobile 手機號碼
     * @return 使用者物件資訊
     */
    AdminUserRespDTO getUserByMobile(String mobile);

    /**
     * 透過使用者 ID 查詢使用者下屬
     *
     * @param id 使用者編號
     * @return 使用者下屬使用者列表
     */
    List<AdminUserRespDTO> getUserListBySubordinate(Long id);

    /**
     * 透過使用者 ID 查詢使用者們
     *
     * @param ids 使用者 ID 們
     * @return 使用者物件資訊
     */
    List<AdminUserRespDTO> getUserList(Collection<Long> ids);

    /**
     * 獲得指定部門的使用者陣列
     *
     * @param deptIds 部門陣列
     * @return 使用者陣列
     */
    List<AdminUserRespDTO> getUserListByDeptIds(Collection<Long> deptIds);

    /**
     * 獲得指定崗位的使用者陣列
     *
     * @param postIds 崗位陣列
     * @return 使用者陣列
     */
    List<AdminUserRespDTO> getUserListByPostIds(Collection<Long> postIds);

    /**
     * 根據暱稱模糊搜尋使用者
     *
     * @param nickname 暱稱關鍵詞
     * @return 使用者列表
     */
    List<AdminUserRespDTO> getUserListByNickname(String nickname);

    /**
     * 獲得指定狀態的使用者列表
     *
     * @param status 使用者狀態
     * @return 使用者列表
     */
    List<AdminUserRespDTO> getUserListByStatus(Integer status);

    /**
     * 獲得使用者 Map
     *
     * @param ids 使用者編號陣列
     * @return 使用者 Map
     */
    default Map<Long, AdminUserRespDTO> getUserMap(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyMap();
        }
        List<AdminUserRespDTO> users = getUserList(ids);
        return CollectionUtils.convertMap(users, AdminUserRespDTO::getId);
    }

    /**
     * 驗證使用者是否有效。如下情況，視為無效：
     * 1. 使用者編號不存在
     * 2. 使用者被禁用
     *
     * @param id 使用者編號
     * @return 有效的使用者物件資訊
     */
    AdminUserRespDTO validateUser(Long id);

    /**
     * 驗證使用者們是否有效。如下情況，視為無效：
     * 1. 使用者編號不存在
     * 2. 使用者被禁用
     *
     * @param ids 使用者編號陣列
     */
    void validateUserList(Collection<Long> ids);

}
