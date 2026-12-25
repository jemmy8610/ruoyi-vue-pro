package cn.iocoder.yudao.module.system.service.user;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.exception.ErrorCode;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.common.util.object.ObjectUtils;
import cn.iocoder.yudao.framework.common.util.validation.ValidationUtils;
import cn.iocoder.yudao.framework.datapermission.core.util.DataPermissionUtils;
import cn.iocoder.yudao.module.infra.api.config.ConfigApi;
import cn.iocoder.yudao.module.system.controller.admin.auth.vo.AuthRegisterReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.profile.UserProfileUpdatePasswordReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.profile.UserProfileUpdateReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserImportExcelVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserImportRespVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.DeptDO;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.UserPostDO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.RoleDO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.dal.mysql.dept.UserPostMapper;
import cn.iocoder.yudao.module.system.dal.mysql.user.AdminUserMapper;
import cn.iocoder.yudao.module.system.enums.permission.RoleCodeEnum;
import cn.iocoder.yudao.module.system.mq.producer.user.AdminUserProducer;
import cn.iocoder.yudao.module.system.service.dept.DeptService;
import cn.iocoder.yudao.module.system.service.dept.PostService;
import cn.iocoder.yudao.module.system.service.oauth2.OAuth2TokenService;
import cn.iocoder.yudao.module.system.service.permission.PermissionService;
import cn.iocoder.yudao.module.system.service.permission.RoleService;
import cn.iocoder.yudao.module.system.service.tenant.TenantService;
import com.google.common.annotations.VisibleForTesting;
import com.mzt.logapi.context.LogRecordContext;
import com.mzt.logapi.service.impl.DiffParseFunction;
import com.mzt.logapi.starter.annotation.LogRecord;
import jakarta.annotation.Resource;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.*;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.system.enums.LogRecordConstants.*;

/**
 * 後台使用者 Service 實現類
 *
 * @author 芋道原始碼
 */
@Service("adminUserService")
@Slf4j
public class AdminUserServiceImpl implements AdminUserService {

    static final String USER_INIT_PASSWORD_KEY = "system.user.init-password";

    static final String USER_REGISTER_ENABLED_KEY = "system.user.register-enabled";

    @Resource
    private AdminUserMapper userMapper;
    @Resource
    private UserPostMapper userPostMapper;

    @Resource
    private DeptService deptService;
    @Resource
    private PostService postService;
    @Resource
    private PermissionService permissionService;
    @Resource
    private RoleService roleService;
    @Resource
    @Lazy // 延遲，避免迴圈依賴報錯
    private TenantService tenantService;
    @Resource
    @Lazy // 懶載入，避免迴圈依賴
    private OAuth2TokenService oauth2TokenService;

    @Resource
    private ConfigApi configApi;

    @Resource
    private PasswordEncoder passwordEncoder;
    @Resource
    private AdminUserProducer adminUserProducer;

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = SYSTEM_USER_TYPE, subType = SYSTEM_USER_CREATE_SUB_TYPE, bizNo = "{{#user.id}}",
            success = SYSTEM_USER_CREATE_SUCCESS)
    public Long createUser(UserSaveReqVO createReqVO) {
        // 1.1 驗證帳戶額度
        tenantService.handleTenantInfo(tenant -> {
            long count = userMapper.selectCount();
            if (count >= tenant.getAccountCount()) {
                throw exception(USER_COUNT_MAX, tenant.getAccountCount());
            }
        });
        // 1.2 驗證正確性
        validateUserForCreateOrUpdate(null, createReqVO.getUsername(),
                createReqVO.getMobile(), createReqVO.getEmail(), createReqVO.getDeptId(), createReqVO.getPostIds());
        // 2.1 插入使用者
        AdminUserDO user = BeanUtils.toBean(createReqVO, AdminUserDO.class);
        user.setStatus(CommonStatusEnum.ENABLE.getStatus()); // 預設開啟
        user.setPassword(encodePassword(createReqVO.getPassword())); // 加密密碼
        userMapper.insert(user);
        // 2.2 插入關聯崗位
        if (CollectionUtil.isNotEmpty(user.getPostIds())) {
            userPostMapper.insertBatch(convertList(user.getPostIds(),
                    postId -> new UserPostDO().setUserId(user.getId()).setPostId(postId)));
        }

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("user", user);
        return user.getId();
    }

    @Override
    public AdminUserDO registerUser(AuthRegisterReqVO registerReqVO) {
        // 1.1 驗證是否開啟註冊
        if (ObjUtil.notEqual(configApi.getConfigValueByKey(USER_REGISTER_ENABLED_KEY), "true")) {
            throw exception(USER_REGISTER_DISABLED);
        }
        // 1.2 驗證帳戶額度
        tenantService.handleTenantInfo(tenant -> {
            long count = userMapper.selectCount();
            if (count >= tenant.getAccountCount()) {
                throw exception(USER_COUNT_MAX, tenant.getAccountCount());
            }
        });
        // 1.3 驗證正確性
        validateUserForCreateOrUpdate(null, registerReqVO.getUsername(), null, null, null, null);

        // 2. 插入使用者
        AdminUserDO user = BeanUtils.toBean(registerReqVO, AdminUserDO.class);
        user.setStatus(CommonStatusEnum.ENABLE.getStatus()); // 預設開啟
        user.setPassword(encodePassword(registerReqVO.getPassword())); // 加密密碼
        userMapper.insert(user);
        return user;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = SYSTEM_USER_TYPE, subType = SYSTEM_USER_UPDATE_SUB_TYPE, bizNo = "{{#updateReqVO.id}}",
            success = SYSTEM_USER_UPDATE_SUCCESS)
    public void updateUser(UserSaveReqVO updateReqVO) {
        updateReqVO.setPassword(null); // 特殊：此處不更新密碼
        // 1. 驗證正確性
        AdminUserDO oldUser = validateUserForCreateOrUpdate(updateReqVO.getId(), updateReqVO.getUsername(),
                updateReqVO.getMobile(), updateReqVO.getEmail(), updateReqVO.getDeptId(), updateReqVO.getPostIds());

        // 2.1 更新使用者
        AdminUserDO updateObj = BeanUtils.toBean(updateReqVO, AdminUserDO.class);
        userMapper.updateById(updateObj);
        // 2.2 更新崗位
        updateUserPost(updateReqVO, updateObj);
        // 2.3 暱稱 / 頭像變化時，傳送訊息供下游訂閱（如 IM 模組推 FRIEND_INFO_UPDATED）
        publishUserProfileUpdatedIfChanged(oldUser, updateReqVO.getNickname(), updateReqVO.getAvatar());

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable(DiffParseFunction.OLD_OBJECT, BeanUtils.toBean(oldUser, UserSaveReqVO.class));
        LogRecordContext.putVariable("user", oldUser);
    }

    /**
     * 按差集同步使用者的崗位關聯：只新增缺少的、刪除多餘的，已有的保持不動
     *
     * 崗位編號為 null 時視為清空該使用者的全部崗位
     */
    private void updateUserPost(UserSaveReqVO reqVO, AdminUserDO updateObj) {
        Long userId = reqVO.getId();
        Set<Long> dbPostIds = convertSet(userPostMapper.selectListByUserId(userId), UserPostDO::getPostId);
        // 計算新增和刪除的崗位編號
        Set<Long> postIds = CollUtil.emptyIfNull(updateObj.getPostIds());
        Collection<Long> createPostIds = CollUtil.subtract(postIds, dbPostIds);
        Collection<Long> deletePostIds = CollUtil.subtract(dbPostIds, postIds);
        // 執行新增和刪除。對於已經授權的崗位，不用做任何處理
        if (CollectionUtil.isNotEmpty(createPostIds)) {
            userPostMapper.insertBatch(convertList(createPostIds,
                    postId -> new UserPostDO().setUserId(userId).setPostId(postId)));
        }
        if (CollectionUtil.isNotEmpty(deletePostIds)) {
            userPostMapper.deleteByUserIdAndPostId(userId, deletePostIds);
        }
    }

    @Override
    public void updateUserLogin(Long id, String loginIp) {
        userMapper.updateById(new AdminUserDO().setId(id).setLoginIp(loginIp).setLoginDate(LocalDateTime.now()));
    }

    @Override
    public void updateUserProfile(Long id, UserProfileUpdateReqVO reqVO) {
        // 1. 驗證正確性
        AdminUserDO oldUser = validateUserExists(id);
        validateEmailUnique(id, reqVO.getEmail());
        validateMobileUnique(id, reqVO.getMobile());

        // 2. 執行更新
        userMapper.updateById(BeanUtils.toBean(reqVO, AdminUserDO.class).setId(id));

        // 3. 暱稱 / 頭像變化時，傳送訊息供下游訂閱（如 IM 模組推 FRIEND_INFO_UPDATED）
        publishUserProfileUpdatedIfChanged(oldUser, reqVO.getNickname(), reqVO.getAvatar());
    }

    /**
     * 僅當 nickname 或 avatar 跟舊值不一致時，傳送 AdminUserProfileUpdateMessage
     *
     * @param oldUser 更新前的使用者
     * @param newNickname 新暱稱，為 null 表示本次不修改暱稱
     * @param newAvatar 新頭像，為 null 表示本次不修改頭像
     */
    private void publishUserProfileUpdatedIfChanged(AdminUserDO oldUser, String newNickname, String newAvatar) {
        boolean nicknameChanged = newNickname != null && ObjUtil.notEqual(oldUser.getNickname(), newNickname);
        boolean avatarChanged = newAvatar != null && ObjUtil.notEqual(oldUser.getAvatar(), newAvatar);
        if (!nicknameChanged && !avatarChanged) {
            return;
        }
        adminUserProducer.sendUserProfileUpdateMessage(oldUser.getId(),
                nicknameChanged ? newNickname : null,
                avatarChanged ? newAvatar : null);
    }

    @Override
    public void updateUserPassword(Long id, UserProfileUpdatePasswordReqVO reqVO) {
        // 驗證舊密碼密碼
        validateOldPassword(id, reqVO.getOldPassword());
        // 執行更新
        AdminUserDO updateObj = new AdminUserDO().setId(id);
        updateObj.setPassword(encodePassword(reqVO.getNewPassword())); // 加密密碼
        userMapper.updateById(updateObj);
    }

    @Override
    @LogRecord(type = SYSTEM_USER_TYPE, subType = SYSTEM_USER_UPDATE_PASSWORD_SUB_TYPE, bizNo = "{{#id}}",
            success = SYSTEM_USER_UPDATE_PASSWORD_SUCCESS)
    public void updateUserPassword(Long id, String password) {
        // 1. 驗證使用者存在
        AdminUserDO user = validateUserExists(id);

        // 2. 更新密碼
        AdminUserDO updateObj = new AdminUserDO();
        updateObj.setId(id);
        updateObj.setPassword(encodePassword(password)); // 加密密碼
        userMapper.updateById(updateObj);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("nickname", user.getNickname());
    }

    @Override
    // MySQL 預設的 REPEATABLE_READ 會沿用首次查詢的快照，可能漏掉帳號驗證後、狀態更新前提交的權杖。
    // READ_COMMITTED 讓撤權查詢讀取當時已提交的權杖，將這些權杖一併作廢。
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void updateUserStatus(Long id, Integer status) {
        // 1.1 驗證使用者存在
        validateUserExists(id);
        // 1.2 管理員不能禁用
        if (CommonStatusEnum.isDisable(status)) {
            validateUserNotAdmin(id, USER_ADMIN_NOT_ALLOW_DISABLE);
        }

        // 2. 更新狀態
        AdminUserDO updateObj = new AdminUserDO();
        updateObj.setId(id);
        updateObj.setStatus(status);
        int updated = userMapper.updateById(updateObj);

        // 3. 如果是禁用使用者，則刪除其 Token 資訊
        if (updated > 0 && CommonStatusEnum.isDisable(status)) {
            oauth2TokenService.removeAdminUserTokens(Collections.singletonList(id));
        }
    }

    @Override
    // MySQL 預設的 REPEATABLE_READ 會沿用首次查詢的快照，可能漏掉帳號驗證後、狀態更新前提交的權杖。
    // READ_COMMITTED 讓撤權查詢讀取當時已提交的權杖，將這些權杖一併作廢。
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @LogRecord(type = SYSTEM_USER_TYPE, subType = SYSTEM_USER_DELETE_SUB_TYPE, bizNo = "{{#id}}",
            success = SYSTEM_USER_DELETE_SUCCESS)
    public void deleteUser(Long id) {
        // 1.1 驗證使用者存在
        AdminUserDO user = validateUserExists(id);
        // 1.2 管理員不能刪除
        validateUserNotAdmin(id, USER_ADMIN_NOT_ALLOW_DELETE);

        // 2.1 刪除使用者
        if (userMapper.deleteById(id) > 0) {
            oauth2TokenService.removeAdminUserTokens(Collections.singletonList(id));
        }
        // 2.2 刪除使用者關聯資料
        permissionService.processUserDeleted(id);
        // 2.2 刪除使用者崗位
        userPostMapper.deleteByUserId(id);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("user", user);
    }

    @Override
    // MySQL 預設的 REPEATABLE_READ 會沿用首次查詢的快照，可能漏掉帳號驗證後、狀態更新前提交的權杖。
    // READ_COMMITTED 讓撤權查詢讀取當時已提交的權杖，將這些權杖一併作廢。
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void deleteUserList(List<Long> ids) {
        // 1. 驗證不能刪除管理員
        ids.forEach(id -> validateUserNotAdmin(id, USER_ADMIN_NOT_ALLOW_DELETE));

        // 2. 刪除使用者並記錄實際受影響的帳號，避免帳號資料許可權變化時誤撤權
        List<Long> deletedUserIds = new ArrayList<>();
        ids.stream().filter(Objects::nonNull).distinct().sorted().forEach(id -> {
            if (userMapper.deleteById(id) > 0) {
                deletedUserIds.add(id);
            }
        });
        oauth2TokenService.removeAdminUserTokens(deletedUserIds);

        // 3. 批次刪除使用者關聯資料
        ids.forEach(id -> {
            permissionService.processUserDeleted(id);
            userPostMapper.deleteByUserId(id);
        });
    }

    /**
     * 驗證使用者不是管理員（超級管理員或租戶管理員），用於禁止禁用、刪除管理員
     *
     * @param id 使用者編號
     * @param errorCode 是管理員時丟擲的錯誤碼，由呼叫方按禁用或刪除場景傳入
     */
    private void validateUserNotAdmin(Long id, ErrorCode errorCode) {
        Set<Long> roleIds = permissionService.getUserRoleIdListByUserId(id);
        if (CollUtil.isEmpty(roleIds)) {
            return;
        }
        for (RoleDO role : roleService.getRoleList(roleIds)) {
            if (ObjectUtils.equalsAny(role.getCode(),
                    RoleCodeEnum.SUPER_ADMIN.getCode(), RoleCodeEnum.TENANT_ADMIN.getCode())) {
                throw exception(errorCode);
            }
        }
    }

    @Override
    public AdminUserDO getUserByUsername(String username) {
        return userMapper.selectByUsername(username);
    }

    @Override
    public AdminUserDO getUserByMobile(String mobile) {
        return userMapper.selectByMobile(mobile);
    }

    @Override
    public PageResult<AdminUserDO> getUserPage(UserPageReqVO reqVO) {
        // 如果有角色編號，查詢角色對應的使用者編號
        Set<Long> userIds = null;
        if (reqVO.getRoleId() != null) {
            userIds = permissionService.getUserIdListByRoleIds(singleton(reqVO.getRoleId()));
            if (CollUtil.isEmpty(userIds)) {
                return PageResult.empty();
            }
        }

        // 分頁查詢
        return userMapper.selectPage(reqVO, getDeptCondition(reqVO.getDeptId()), userIds);
    }

    @Override
    public AdminUserDO getUser(Long id) {
        return userMapper.selectById(id);
    }

    @Override
    public List<AdminUserDO> getUserListByDeptIds(Collection<Long> deptIds) {
        if (CollUtil.isEmpty(deptIds)) {
            return Collections.emptyList();
        }
        return userMapper.selectListByDeptIds(deptIds);
    }

    @Override
    public List<AdminUserDO> getUserListByPostIds(Collection<Long> postIds) {
        if (CollUtil.isEmpty(postIds)) {
            return Collections.emptyList();
        }
        Set<Long> userIds = convertSet(userPostMapper.selectListByPostIds(postIds), UserPostDO::getUserId);
        if (CollUtil.isEmpty(userIds)) {
            return Collections.emptyList();
        }
        return userMapper.selectByIds(userIds);
    }

    @Override
    public List<AdminUserDO> getUserList(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyList();
        }
        return userMapper.selectByIds(ids);
    }

    public List<AdminUserDO> getUserList() {
        return userMapper.selectList();
    }


    @Override
    public AdminUserDO validateUser(Long id) {
        AdminUserDO user = userMapper.selectById(id);
        if (user == null) {
            throw exception(USER_NOT_EXISTS);
        }
        if (!CommonStatusEnum.isEnable(user.getStatus())) {
            throw exception(USER_IS_DISABLE, user.getNickname());
        }
        return user;
    }

    @Override
    public void validateUserList(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        // 獲得崗位資訊
        List<AdminUserDO> users = userMapper.selectByIds(ids);
        Map<Long, AdminUserDO> userMap = CollectionUtils.convertMap(users, AdminUserDO::getId);
        // 驗證
        ids.forEach(id -> {
            AdminUserDO user = userMap.get(id);
            if (user == null) {
                throw exception(USER_NOT_EXISTS);
            }
            if (!CommonStatusEnum.isEnable(user.getStatus())) {
                throw exception(USER_IS_DISABLE, user.getNickname());
            }
        });
    }

    @Override
    public List<AdminUserDO> getUserListByNickname(String nickname) {
        return userMapper.selectListByNickname(nickname);
    }

    /**
     * 獲得部門條件：查詢指定部門的子部門編號們，包括自身
     *
     * @param deptId 部門編號
     * @return 部門編號集合
     */
    private Set<Long> getDeptCondition(Long deptId) {
        if (deptId == null) {
            return Collections.emptySet();
        }
        Set<Long> deptIds = convertSet(deptService.getChildDeptList(deptId), DeptDO::getId);
        deptIds.add(deptId); // 包括自身
        return deptIds;
    }

    /**
     * 建立、修改使用者前的統一驗證：使用者存在，使用者名稱、手機號碼、信箱唯一，部門和崗位處於開啟狀態
     *
     * 唯一性要跨部門判斷，所以整體關閉資料許可權執行
     *
     * @param id 使用者編號，新增時為 null
     * @return 修改時返回更新前的使用者，新增時返回 null
     */
    private AdminUserDO validateUserForCreateOrUpdate(Long id, String username, String mobile, String email,
                                               Long deptId, Set<Long> postIds) {
        // 關閉資料許可權，避免因為沒有資料許可權，查詢不到資料，進而導致唯一驗證不正確
        return DataPermissionUtils.executeIgnore(() -> {
            // 驗證使用者存在
            AdminUserDO user = validateUserExists(id);
            // 驗證使用者名稱唯一
            validateUsernameUnique(id, username);
            // 驗證手機號碼唯一
            validateMobileUnique(id, mobile);
            // 驗證信箱唯一
            validateEmailUnique(id, email);
            // 驗證部門處於開啟狀態
            deptService.validateDeptList(CollectionUtils.singleton(deptId));
            // 驗證崗位處於開啟狀態
            postService.validatePostList(postIds);
            return user;
        });
    }

    @VisibleForTesting
    AdminUserDO validateUserExists(Long id) {
        if (id == null) {
            return null;
        }
        AdminUserDO user = userMapper.selectById(id);
        if (user == null) {
            throw exception(USER_NOT_EXISTS);
        }
        return user;
    }

    @VisibleForTesting
    void validateUsernameUnique(Long id, String username) {
        if (StrUtil.isBlank(username)) {
            return;
        }
        AdminUserDO user = userMapper.selectByUsername(username);
        if (user == null) {
            return;
        }
        // 如果 id 為空，說明不用比較是否為相同 id 的使用者
        if (id == null) {
            throw exception(USER_USERNAME_EXISTS);
        }
        if (!user.getId().equals(id)) {
            throw exception(USER_USERNAME_EXISTS);
        }
    }

    @VisibleForTesting
    void validateEmailUnique(Long id, String email) {
        if (StrUtil.isBlank(email)) {
            return;
        }
        AdminUserDO user = userMapper.selectByEmail(email);
        if (user == null) {
            return;
        }
        // 如果 id 為空，說明不用比較是否為相同 id 的使用者
        if (id == null) {
            throw exception(USER_EMAIL_EXISTS);
        }
        if (!user.getId().equals(id)) {
            throw exception(USER_EMAIL_EXISTS);
        }
    }

    @VisibleForTesting
    void validateMobileUnique(Long id, String mobile) {
        if (StrUtil.isBlank(mobile)) {
            return;
        }
        AdminUserDO user = userMapper.selectByMobile(mobile);
        if (user == null) {
            return;
        }
        // 如果 id 為空，說明不用比較是否為相同 id 的使用者
        if (id == null) {
            throw exception(USER_MOBILE_EXISTS);
        }
        if (!user.getId().equals(id)) {
            throw exception(USER_MOBILE_EXISTS);
        }
    }

    /**
     * 驗證舊密碼
     * @param id          使用者 id
     * @param oldPassword 舊密碼
     */
    @VisibleForTesting
    void validateOldPassword(Long id, String oldPassword) {
        AdminUserDO user = userMapper.selectById(id);
        if (user == null) {
            throw exception(USER_NOT_EXISTS);
        }
        if (!isPasswordMatch(oldPassword, user.getPassword())) {
            throw exception(USER_PASSWORD_FAILED);
        }
    }

    @Override
    // MySQL 預設的 REPEATABLE_READ 會沿用首次查詢的快照，可能漏掉帳號驗證後、狀態更新前提交的權杖。
    // READ_COMMITTED 讓撤權查詢讀取當時已提交的權杖，將這些權杖一併作廢。
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public UserImportRespVO importUserList(List<UserImportExcelVO> importUsers, boolean isUpdateSupport) {
        // 1.1 引數驗證
        if (CollUtil.isEmpty(importUsers)) {
            throw exception(USER_IMPORT_LIST_IS_EMPTY);
        }
        // 1.2 初始化密碼不能為空
        String initPassword = configApi.getConfigValueByKey(USER_INIT_PASSWORD_KEY);
        if (StrUtil.isEmpty(initPassword)) {
            throw exception(USER_IMPORT_INIT_PASSWORD);
        }

        // 2. 遍歷，逐個建立 or 更新
        UserImportRespVO respVO = UserImportRespVO.builder().createUsernames(new ArrayList<>())
                .updateUsernames(new ArrayList<>()).failureUsernames(new LinkedHashMap<>()).build();
        AtomicInteger index = new AtomicInteger(1);
        Set<Long> disabledUserIds = new LinkedHashSet<>();
        importUsers.forEach(importUser -> {
            int currentIndex = index.getAndIncrement();
            // 2.1.1 驗證欄位是否符合要求
            try {
                ValidationUtils.validate(BeanUtils.toBean(importUser, UserSaveReqVO.class).setPassword(initPassword));
            } catch (ConstraintViolationException ex) {
                String key = StrUtil.blankToDefault(importUser.getUsername(), "第 " + currentIndex + " 行");
                respVO.getFailureUsernames().put(key, ex.getMessage());
                return;
            }
            // 2.1.2 驗證，判斷是否有不符合的原因
            try {
                validateUserForCreateOrUpdate(null, null, importUser.getMobile(), importUser.getEmail(),
                        importUser.getDeptId(), null);
            } catch (ServiceException ex) {
                respVO.getFailureUsernames().put(importUser.getUsername(), ex.getMessage());
                return;
            }

            // 2.2.1 判斷如果不存在，在進行插入
            AdminUserDO existUser = userMapper.selectByUsername(importUser.getUsername());
            if (existUser == null) {
                userMapper.insert(BeanUtils.toBean(importUser, AdminUserDO.class)
                        .setPassword(encodePassword(initPassword)).setPostIds(new HashSet<>())); // 設定預設密碼及空崗位編號陣列
                respVO.getCreateUsernames().add(importUser.getUsername());
                return;
            }
            // 2.2.2 如果存在，判斷是否允許更新
            if (!isUpdateSupport) {
                respVO.getFailureUsernames().put(importUser.getUsername(), USER_USERNAME_EXISTS.getMsg());
                return;
            }
            // 2.2.3 驗證管理員不能禁用
            if (CommonStatusEnum.isDisable(importUser.getStatus())) {
                try {
                    validateUserNotAdmin(existUser.getId(), USER_ADMIN_NOT_ALLOW_DISABLE);
                } catch (ServiceException ex) {
                    respVO.getFailureUsernames().put(importUser.getUsername(), ex.getMessage());
                    return;
                }
            }
            // 2.2.4 更新使用者
            AdminUserDO updateUser = BeanUtils.toBean(importUser, AdminUserDO.class);
            updateUser.setId(existUser.getId());
            int updated = userMapper.updateById(updateUser);
            if (updated > 0 && CommonStatusEnum.isDisable(importUser.getStatus())) {
                disabledUserIds.add(existUser.getId());
            }
            respVO.getUpdateUsernames().add(importUser.getUsername());
        });
        // 3. 匯入後被禁用的使用者，移除其權杖
        oauth2TokenService.removeAdminUserTokens(disabledUserIds);
        return respVO;
    }

    @Override
    public List<AdminUserDO> getUserListByStatus(Integer status) {
        return getUserListByStatus(status, null);
    }

    @Override
    public List<AdminUserDO> getUserListByStatus(Integer status, Long deptId) {
        return userMapper.selectListByStatusAndDeptId(status, deptId);
    }

    @Override
    public boolean isPasswordMatch(String rawPassword, String encodedPassword) {
        return passwordEncoder.matches(rawPassword, encodedPassword);
    }

    /**
     * 對密碼進行加密
     *
     * @param password 密碼
     * @return 加密後的密碼
     */
    private String encodePassword(String password) {
        return passwordEncoder.encode(password);
    }

}
