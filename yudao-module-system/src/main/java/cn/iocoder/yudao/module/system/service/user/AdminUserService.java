package cn.iocoder.yudao.module.system.service.user;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.module.system.controller.admin.auth.vo.AuthRegisterReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.profile.UserProfileUpdatePasswordReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.profile.UserProfileUpdateReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserImportExcelVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserImportRespVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import jakarta.validation.Valid;
import org.springframework.lang.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 後台使用者 Service 介面
 *
 * @author 芋道原始碼
 */
public interface AdminUserService {

    /**
     * 建立使用者
     *
     * @param createReqVO 使用者資訊
     * @return 使用者編號
     */
    Long createUser(@Valid UserSaveReqVO createReqVO);

    /**
     * 註冊使用者
     *
     * @param registerReqVO 使用者資訊
     * @return 使用者資訊
     */
    AdminUserDO registerUser(@Valid AuthRegisterReqVO registerReqVO);

    /**
     * 修改使用者
     *
     * @param updateReqVO 使用者資訊
     */
    void updateUser(@Valid UserSaveReqVO updateReqVO);

    /**
     * 更新使用者的最後登陸資訊
     *
     * @param id 使用者編號
     * @param loginIp 登陸 IP
     */
    void updateUserLogin(Long id, String loginIp);

    /**
     * 修改使用者個人資訊
     *
     * @param id 使用者編號
     * @param reqVO 使用者個人資訊
     */
    void updateUserProfile(Long id, @Valid UserProfileUpdateReqVO reqVO);

    /**
     * 修改使用者個人密碼
     *
     * @param id 使用者編號
     * @param reqVO 更新使用者個人密碼
     */
    void updateUserPassword(Long id, @Valid UserProfileUpdatePasswordReqVO reqVO);

    /**
     * 修改密碼
     *
     * @param id       使用者編號
     * @param password 密碼
     */
    void updateUserPassword(Long id, String password);

    /**
     * 修改狀態
     *
     * @param id     使用者編號
     * @param status 狀態
     */
    void updateUserStatus(Long id, Integer status);

    /**
     * 刪除使用者
     *
     * @param id 使用者編號
     */
    void deleteUser(Long id);

    /**
     * 批次刪除使用者
     *
     * @param ids 使用者編號陣列
     */
    void deleteUserList(List<Long> ids);

    /**
     * 透過使用者名稱查詢使用者
     *
     * @param username 使用者名稱
     * @return 使用者物件資訊
     */
    AdminUserDO getUserByUsername(String username);

    /**
     * 透過手機號碼取得使用者
     *
     * @param mobile 手機號碼
     * @return 使用者物件資訊
     */
    AdminUserDO getUserByMobile(String mobile);

    /**
     * 獲得使用者分頁列表
     *
     * @param reqVO 分頁條件
     * @return 分頁列表
     */
    PageResult<AdminUserDO> getUserPage(UserPageReqVO reqVO);

    /**
     * 透過使用者 ID 查詢使用者
     *
     * @param id 使用者ID
     * @return 使用者物件資訊
     */
    AdminUserDO getUser(Long id);

    /**
     * 獲得指定部門的使用者陣列
     *
     * @param deptIds 部門陣列
     * @return 使用者陣列
     */
    List<AdminUserDO> getUserListByDeptIds(Collection<Long> deptIds);

    /**
     * 獲得指定崗位的使用者陣列
     *
     * @param postIds 崗位陣列
     * @return 使用者陣列
     */
    List<AdminUserDO> getUserListByPostIds(Collection<Long> postIds);

    /**
     * 獲得使用者列表
     *
     * @param ids 使用者編號陣列
     * @return 使用者列表
     */
    List<AdminUserDO> getUserList(Collection<Long> ids);


    /**
     * 獲得全部使用者列表
     *
     * @return 使用者列表
     */
    List<AdminUserDO> getUserList();

    /**
     * 驗證使用者們是否有效。如下情況，視為無效：
     * 1. 使用者編號不存在
     * 2. 使用者被禁用
     *
     * @param ids 使用者編號陣列
     */
    void validateUserList(Collection<Long> ids);

    /**
     * 驗證使用者存在且未被禁用
     *
     * @param id 使用者編號
     * @return 有效的使用者
     */
    AdminUserDO validateUser(Long id);

    /**
     * 獲得使用者 Map
     *
     * @param ids 使用者編號陣列
     * @return 使用者 Map
     */
    default Map<Long, AdminUserDO> getUserMap(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return new HashMap<>();
        }
        return CollectionUtils.convertMap(getUserList(ids), AdminUserDO::getId);
    }

    /**
     * 獲得使用者列表，基於暱稱模糊匹配
     *
     * @param nickname 暱稱
     * @return 使用者列表
     */
    List<AdminUserDO> getUserListByNickname(String nickname);

    /**
     * 批次匯入使用者
     *
     * @param importUsers     匯入使用者列表
     * @param isUpdateSupport 是否支援更新
     * @return 匯入結果
     */
    UserImportRespVO importUserList(List<UserImportExcelVO> importUsers, boolean isUpdateSupport);

    /**
     * 獲得指定狀態的使用者們
     *
     * @param status 狀態
     * @return 使用者們
     */
    List<AdminUserDO> getUserListByStatus(Integer status);

    /**
     * 獲得指定狀態和部門的使用者們
     *
     * @param status 狀態
     * @param deptId 部門編號，{@code null} 表示不篩選部門
     * @return 使用者們
     */
    List<AdminUserDO> getUserListByStatus(Integer status, @Nullable Long deptId);

    /**
     * 判斷密碼是否匹配
     *
     * @param rawPassword 未加密的密碼
     * @param encodedPassword 加密後的密碼
     * @return 是否匹配
     */
    boolean isPasswordMatch(String rawPassword, String encodedPassword);

}
