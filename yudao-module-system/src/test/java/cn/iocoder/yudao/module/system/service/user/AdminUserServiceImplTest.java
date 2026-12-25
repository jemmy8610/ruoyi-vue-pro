package cn.iocoder.yudao.module.system.service.user;

import cn.hutool.core.util.RandomUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.collection.ArrayUtils;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.infra.api.config.ConfigApi;
import cn.iocoder.yudao.module.infra.api.file.FileApi;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.profile.UserProfileUpdatePasswordReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.profile.UserProfileUpdateReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserImportExcelVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserImportRespVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.DeptDO;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.PostDO;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.UserPostDO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.RoleDO;
import cn.iocoder.yudao.module.system.dal.dataobject.tenant.TenantDO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.dal.mysql.dept.UserPostMapper;
import cn.iocoder.yudao.module.system.dal.mysql.user.AdminUserMapper;
import cn.iocoder.yudao.module.system.enums.common.SexEnum;
import cn.iocoder.yudao.module.system.enums.permission.RoleCodeEnum;
import cn.iocoder.yudao.module.system.mq.producer.user.AdminUserProducer;
import cn.iocoder.yudao.module.system.service.dept.DeptService;
import cn.iocoder.yudao.module.system.service.dept.PostService;
import cn.iocoder.yudao.module.system.service.oauth2.OAuth2TokenService;
import cn.iocoder.yudao.module.system.service.permission.PermissionService;
import cn.iocoder.yudao.module.system.service.permission.RoleService;
import cn.iocoder.yudao.module.system.service.tenant.TenantService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.stubbing.Answer;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static cn.hutool.core.util.RandomUtil.randomEle;
import static cn.iocoder.yudao.framework.common.util.collection.SetUtils.asSet;
import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.buildBetweenTime;
import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.buildTime;
import static cn.iocoder.yudao.framework.common.util.object.ObjectUtils.cloneIgnoreId;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.*;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.system.service.user.AdminUserServiceImpl.USER_INIT_PASSWORD_KEY;
import static java.util.Collections.singleton;
import static java.util.Collections.singletonList;
import static org.assertj.core.util.Lists.newArrayList;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Import(AdminUserServiceImpl.class)
public class AdminUserServiceImplTest extends BaseDbUnitTest {

    @Resource
    private AdminUserServiceImpl userService;

    @Resource
    private AdminUserMapper userMapper;
    @Resource
    private UserPostMapper userPostMapper;

    @MockitoBean
    private DeptService deptService;
    @MockitoBean
    private PostService postService;
    @MockitoBean
    private PermissionService permissionService;
    @MockitoBean
    private RoleService roleService;
    @MockitoBean
    private PasswordEncoder passwordEncoder;
    @MockitoBean
    private TenantService tenantService;
    @MockitoBean
    private FileApi fileApi;
    @MockitoBean
    private ConfigApi configApi;
    @MockitoBean
    private OAuth2TokenService oauth2TokenService;
    @MockitoBean
    private AdminUserProducer adminUserProducer;

    @BeforeEach
    public void before() {
        // mock 初始化密碼
        when(configApi.getConfigValueByKey(USER_INIT_PASSWORD_KEY)).thenReturn("yudaoyuanma");
    }

    @Test
    public void testCreatUser_success() {
        // 準備引數
        UserSaveReqVO reqVO = randomPojo(UserSaveReqVO.class, o -> {
            o.setSex(RandomUtil.randomEle(SexEnum.values()).getSex());
            o.setMobile(randomString());
            o.setPostIds(asSet(1L, 2L));
        }).setId(null); // 避免 id 被賦值
        // mock 帳戶額度充足
        TenantDO tenant = randomPojo(TenantDO.class, o -> o.setAccountCount(1));
        doNothing().when(tenantService).handleTenantInfo(argThat(handler -> {
            handler.handle(tenant);
            return true;
        }));
        // mock deptService 的方法
        DeptDO dept = randomPojo(DeptDO.class, o -> {
            o.setId(reqVO.getDeptId());
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
        });
        when(deptService.getDept(eq(dept.getId()))).thenReturn(dept);
        // mock postService 的方法
        List<PostDO> posts = CollectionUtils.convertList(reqVO.getPostIds(), postId ->
                randomPojo(PostDO.class, o -> {
                    o.setId(postId);
                    o.setStatus(CommonStatusEnum.ENABLE.getStatus());
                }));
        when(postService.getPostList(eq(reqVO.getPostIds()), isNull())).thenReturn(posts);
        // mock passwordEncoder 的方法
        when(passwordEncoder.encode(eq(reqVO.getPassword()))).thenReturn("yudaoyuanma");

        // 呼叫
        Long userId = userService.createUser(reqVO);
        // 斷言
        AdminUserDO user = userMapper.selectById(userId);
        assertPojoEquals(reqVO, user, "password", "id");
        assertEquals("yudaoyuanma", user.getPassword());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), user.getStatus());
        // 斷言關聯崗位：按使用者查詢不保證順序，按崗位編號集合比較
        List<UserPostDO> userPosts = userPostMapper.selectListByUserId(user.getId());
        assertEquals(2, userPosts.size());
        assertEquals(asSet(1L, 2L), CollectionUtils.convertSet(userPosts, UserPostDO::getPostId));
    }

    @Test
    public void testCreatUser_max() {
        // 準備引數
        UserSaveReqVO reqVO = randomPojo(UserSaveReqVO.class);
        // mock 帳戶額度不足
        TenantDO tenant = randomPojo(TenantDO.class, o -> o.setAccountCount(-1));
        doNothing().when(tenantService).handleTenantInfo(argThat(handler -> {
            handler.handle(tenant);
            return true;
        }));

        // 呼叫，並斷言異常
        assertServiceException(() -> userService.createUser(reqVO), USER_COUNT_MAX, -1);
    }

    @Test
    public void testUpdateUser_success() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO(o -> o.setPostIds(asSet(1L, 2L)));
        userMapper.insert(dbUser);
        userPostMapper.insert(new UserPostDO().setUserId(dbUser.getId()).setPostId(1L));
        userPostMapper.insert(new UserPostDO().setUserId(dbUser.getId()).setPostId(2L));
        // 準備引數
        UserSaveReqVO reqVO = randomPojo(UserSaveReqVO.class, o -> {
            o.setId(dbUser.getId());
            o.setSex(RandomUtil.randomEle(SexEnum.values()).getSex());
            o.setMobile(randomString());
            o.setPostIds(asSet(2L, 3L));
        });
        // mock deptService 的方法
        DeptDO dept = randomPojo(DeptDO.class, o -> {
            o.setId(reqVO.getDeptId());
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
        });
        when(deptService.getDept(eq(dept.getId()))).thenReturn(dept);
        // mock postService 的方法
        List<PostDO> posts = CollectionUtils.convertList(reqVO.getPostIds(), postId ->
                randomPojo(PostDO.class, o -> {
                    o.setId(postId);
                    o.setStatus(CommonStatusEnum.ENABLE.getStatus());
                }));
        when(postService.getPostList(eq(reqVO.getPostIds()), isNull())).thenReturn(posts);

        // 呼叫
        userService.updateUser(reqVO);
        // 斷言
        AdminUserDO user = userMapper.selectById(reqVO.getId());
        assertPojoEquals(reqVO, user, "password");
        // 斷言關聯崗位：按使用者查詢不保證順序，按崗位編號集合比較
        List<UserPostDO> userPosts = userPostMapper.selectListByUserId(user.getId());
        assertEquals(2, userPosts.size());
        assertEquals(asSet(2L, 3L), CollectionUtils.convertSet(userPosts, UserPostDO::getPostId));
    }

    @Test
    public void testUpdateUserLogin() {
        // mock 資料
        AdminUserDO user = randomAdminUserDO(o -> o.setLoginDate(null));
        userMapper.insert(user);
        // 準備引數
        Long id = user.getId();
        String loginIp = randomString();

        // 呼叫
        userService.updateUserLogin(id, loginIp);
        // 斷言
        AdminUserDO dbUser = userMapper.selectById(id);
        assertEquals(loginIp, dbUser.getLoginIp());
        assertNotNull(dbUser.getLoginDate());
    }

    @Test
    public void testUpdateUserProfile_success() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO();
        userMapper.insert(dbUser);
        // 準備引數
        Long userId = dbUser.getId();
        UserProfileUpdateReqVO reqVO = randomPojo(UserProfileUpdateReqVO.class, o -> {
            o.setMobile(randomString());
            o.setSex(RandomUtil.randomEle(SexEnum.values()).getSex());
            o.setAvatar(randomURL());
        });

        // 呼叫
        userService.updateUserProfile(userId, reqVO);
        // 斷言
        AdminUserDO user = userMapper.selectById(userId);
        assertPojoEquals(reqVO, user);
    }

    @Test
    public void testUpdateUserPassword_success() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO(o -> o.setPassword("encode:tudou"));
        userMapper.insert(dbUser);
        // 準備引數
        Long userId = dbUser.getId();
        UserProfileUpdatePasswordReqVO reqVO = randomPojo(UserProfileUpdatePasswordReqVO.class, o -> {
            o.setOldPassword("tudou");
            o.setNewPassword("yuanma");
        });
        // mock 方法
        when(passwordEncoder.encode(anyString())).then(
                (Answer<String>) invocationOnMock -> "encode:" + invocationOnMock.getArgument(0));
        when(passwordEncoder.matches(eq(reqVO.getOldPassword()), eq(dbUser.getPassword()))).thenReturn(true);

        // 呼叫
        userService.updateUserPassword(userId, reqVO);
        // 斷言
        AdminUserDO user = userMapper.selectById(userId);
        assertEquals("encode:yuanma", user.getPassword());
    }

    @Test
    public void testUpdateUserPassword02_success() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO();
        userMapper.insert(dbUser);
        // 準備引數
        Long userId = dbUser.getId();
        String password = "yudao";
        // mock 方法
        when(passwordEncoder.encode(anyString())).then(
                (Answer<String>) invocationOnMock -> "encode:" + invocationOnMock.getArgument(0));

        // 呼叫
        userService.updateUserPassword(userId, password);
        // 斷言
        AdminUserDO user = userMapper.selectById(userId);
        assertEquals("encode:" + password, user.getPassword());
    }

    @Test
    public void testUpdateUserStatus() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO();
        userMapper.insert(dbUser);
        // 準備引數
        Long userId = dbUser.getId();
        Integer status = CommonStatusEnum.DISABLE.getStatus();

        // 呼叫
        userService.updateUserStatus(userId, status);
        // 斷言
        AdminUserDO user = userMapper.selectById(userId);
        assertEquals(status, user.getStatus());
        verify(oauth2TokenService).removeAdminUserTokens(Arrays.asList(userId));
    }

    @Test
    public void testUpdateUserStatus_tokenRemovalFails() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO(o -> o.setStatus(CommonStatusEnum.ENABLE.getStatus()));
        userMapper.insert(dbUser);
        doThrow(new IllegalStateException()).when(oauth2TokenService).removeAdminUserTokens(Arrays.asList(dbUser.getId()));

        // 呼叫，並斷言帳號狀態回滾
        assertThrows(IllegalStateException.class,
                () -> userService.updateUserStatus(dbUser.getId(), CommonStatusEnum.DISABLE.getStatus()));
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), userMapper.selectById(dbUser.getId()).getStatus());
    }

    @Test
    public void testUpdateUserStatus_adminCannotDisable() {
        for (RoleCodeEnum roleCode : new RoleCodeEnum[]{RoleCodeEnum.SUPER_ADMIN, RoleCodeEnum.TENANT_ADMIN}) {
            // mock 資料
            AdminUserDO dbUser = randomAdminUserDO(o -> o.setStatus(CommonStatusEnum.ENABLE.getStatus()));
            userMapper.insert(dbUser);
            mockUserRole(dbUser.getId(), roleCode);

            // 呼叫，並斷言異常
            assertServiceException(() -> userService.updateUserStatus(dbUser.getId(), CommonStatusEnum.DISABLE.getStatus()),
                    USER_ADMIN_NOT_ALLOW_DISABLE);
            assertEquals(CommonStatusEnum.ENABLE.getStatus(), userMapper.selectById(dbUser.getId()).getStatus());
        }
        verify(oauth2TokenService, never()).removeAdminUserTokens(anyCollection());
    }

    @Test
    public void testUpdateUserStatus_adminCanEnable() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO(o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus()));
        userMapper.insert(dbUser);
        mockUserRole(dbUser.getId(), RoleCodeEnum.TENANT_ADMIN);

        // 呼叫
        userService.updateUserStatus(dbUser.getId(), CommonStatusEnum.ENABLE.getStatus());
        // 斷言
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), userMapper.selectById(dbUser.getId()).getStatus());
    }

    @Test
    public void testDeleteUser_success(){
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO();
        userMapper.insert(dbUser);
        // 準備引數
        Long userId = dbUser.getId();

        // 呼叫資料
        userService.deleteUser(userId);
        // 驗證結果
        assertNull(userMapper.selectById(userId));
        // 驗證呼叫次數
        verify(permissionService, times(1)).processUserDeleted(eq(userId));
        verify(oauth2TokenService).removeAdminUserTokens(Arrays.asList(userId));
    }

    @Test
    public void testDeleteUser_adminCannotDelete() {
        for (RoleCodeEnum roleCode : new RoleCodeEnum[]{RoleCodeEnum.SUPER_ADMIN, RoleCodeEnum.TENANT_ADMIN}) {
            // mock 資料
            AdminUserDO dbUser = randomAdminUserDO();
            userMapper.insert(dbUser);
            mockUserRole(dbUser.getId(), roleCode);

            // 呼叫，並斷言異常
            assertServiceException(() -> userService.deleteUser(dbUser.getId()), USER_ADMIN_NOT_ALLOW_DELETE);
            assertNotNull(userMapper.selectById(dbUser.getId()));
        }
    }

    @Test
    public void testDeleteUserList_adminCannotDelete() {
        // mock 資料
        AdminUserDO ordinaryUser = randomAdminUserDO();
        userMapper.insert(ordinaryUser);
        AdminUserDO adminUser = randomAdminUserDO();
        userMapper.insert(adminUser);
        mockUserRole(adminUser.getId(), RoleCodeEnum.TENANT_ADMIN);

        // 呼叫，並斷言整批未刪除
        assertServiceException(() -> userService.deleteUserList(newArrayList(ordinaryUser.getId(), adminUser.getId())),
                USER_ADMIN_NOT_ALLOW_DELETE);
        assertNotNull(userMapper.selectById(ordinaryUser.getId()));
        assertNotNull(userMapper.selectById(adminUser.getId()));
        verify(oauth2TokenService, never()).removeAdminUserTokens(anyCollection());
    }

    @Test
    public void testDeleteUserList_success() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO();
        userMapper.insert(dbUser);
        Long missingUserId = randomLongId();

        // 呼叫
        userService.deleteUserList(Arrays.asList(dbUser.getId(), missingUserId));
        // 斷言
        assertNull(userMapper.selectById(dbUser.getId()));
        verify(oauth2TokenService).removeAdminUserTokens(Arrays.asList(dbUser.getId()));
    }

    private void mockUserRole(Long userId, RoleCodeEnum roleCode) {
        Long roleId = 100L;
        when(permissionService.getUserRoleIdListByUserId(userId)).thenReturn(asSet(roleId));
        when(roleService.getRoleList(asSet(roleId))).thenReturn(singletonList(
                randomPojo(RoleDO.class, role -> role.setCode(roleCode.getCode()))));
    }

    @Test
    public void testGetUserByUsername() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO();
        userMapper.insert(dbUser);
        // 準備引數
        String username = dbUser.getUsername();

        // 呼叫
        AdminUserDO user = userService.getUserByUsername(username);
        // 斷言
        assertPojoEquals(dbUser, user);
    }

    @Test
    public void testGetUserByMobile() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO();
        userMapper.insert(dbUser);
        // 準備引數
        String mobile = dbUser.getMobile();

        // 呼叫
        AdminUserDO user = userService.getUserByMobile(mobile);
        // 斷言
        assertPojoEquals(dbUser, user);
    }

    @Test
    public void testGetUserPage() {
        // 準備引數
        UserPageReqVO reqVO = new UserPageReqVO();
        reqVO.setUsername("tu");
        reqVO.setNickname("土");
        reqVO.setMobile("1560");
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        reqVO.setCreateTime(buildBetweenTime(2020, 12, 1, 2020, 12, 24));
        reqVO.setDeptId(1L); // 其中，1L 是 2L 的父部門
        // mock 資料
        AdminUserDO dbUser = initGetUserPageData();
        // mock 方法
        List<DeptDO> deptList = newArrayList(randomPojo(DeptDO.class, o -> o.setId(2L)));
        when(deptService.getChildDeptList(eq(reqVO.getDeptId()))).thenReturn(deptList);

        // 呼叫
        PageResult<AdminUserDO> pageResult = userService.getUserPage(reqVO);
        // 斷言
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertPojoEquals(dbUser, pageResult.getList().get(0));
    }

    /**
     * 初始化 getUserPage 方法的測試資料
     */
    private AdminUserDO initGetUserPageData() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO(o -> { // 等會查詢到
            o.setUsername("tudou");
            o.setNickname("土豆");
            o.setMobile("15601691300");
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
            o.setCreateTime(buildTime(2020, 12, 12));
            o.setDeptId(2L);
        });
        userMapper.insert(dbUser);
        // 測試 username 不匹配
        userMapper.insert(cloneIgnoreId(dbUser, o -> o.setUsername("dou")));
        // 測試 nickname 不匹配
        userMapper.insert(cloneIgnoreId(dbUser, o -> o.setNickname("芋艿")));
        // 測試 mobile 不匹配
        userMapper.insert(cloneIgnoreId(dbUser, o -> o.setMobile("18818260888")));
        // 測試 status 不匹配
        userMapper.insert(cloneIgnoreId(dbUser, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())));
        // 測試 createTime 不匹配
        userMapper.insert(cloneIgnoreId(dbUser, o -> o.setCreateTime(buildTime(2020, 11, 11))));
        // 測試 dept 不匹配
        userMapper.insert(cloneIgnoreId(dbUser, o -> o.setDeptId(0L)));
        return dbUser;
    }

    @Test
    public void testGetUser() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO();
        userMapper.insert(dbUser);
        // 準備引數
        Long userId = dbUser.getId();

        // 呼叫
        AdminUserDO user = userService.getUser(userId);
        // 斷言
        assertPojoEquals(dbUser, user);
    }

    @Test
    public void testGetUserListByDeptIds() {
        // 準備引數
        Collection<Long> deptIds = singleton(1L);
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO(o -> o.setDeptId(1L));
        userMapper.insert(dbUser);
        // 測試 deptId 不匹配
        userMapper.insert(cloneIgnoreId(dbUser, o -> o.setDeptId(2L)));

        // 呼叫
        List<AdminUserDO> list = userService.getUserListByDeptIds(deptIds);
        // 斷言
        assertEquals(1, list.size());
        assertEquals(dbUser, list.get(0));
    }

    /**
     * 情況一，驗證不透過，導致插入失敗
     */
    @Test
    public void testImportUserList_01() {
        // 準備引數
        UserImportExcelVO importUser = randomPojo(UserImportExcelVO.class, o -> {
            o.setSex(randomEle(SexEnum.values()).getSex()); // 保證 sex 的範圍
            o.setEmail(randomEmail());
            o.setMobile(randomMobile());
        });
        // mock 方法，模擬失敗
        doThrow(new ServiceException(DEPT_NOT_FOUND)).when(deptService).validateDeptList(any());

        // 呼叫
        UserImportRespVO respVO = userService.importUserList(newArrayList(importUser), true);
        // 斷言
        assertEquals(0, respVO.getCreateUsernames().size());
        assertEquals(0, respVO.getUpdateUsernames().size());
        assertEquals(1, respVO.getFailureUsernames().size());
        assertEquals(DEPT_NOT_FOUND.getMsg(), respVO.getFailureUsernames().get(importUser.getUsername()));
    }

    /**
     * 情況二，不存在，進行插入
     */
    @Test
    public void testImportUserList_02() {
        // 準備引數
        UserImportExcelVO importUser = randomPojo(UserImportExcelVO.class, o -> {
            o.setStatus(randomEle(CommonStatusEnum.values()).getStatus()); // 保證 status 的範圍
            o.setSex(randomEle(SexEnum.values()).getSex()); // 保證 sex 的範圍
            o.setEmail(randomEmail());
            o.setMobile(randomMobile());
        });
        // mock deptService 的方法
        DeptDO dept = randomPojo(DeptDO.class, o -> {
            o.setId(importUser.getDeptId());
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
        });
        when(deptService.getDept(eq(dept.getId()))).thenReturn(dept);
        // mock passwordEncoder 的方法
        when(passwordEncoder.encode(eq("yudaoyuanma"))).thenReturn("java");

        // 呼叫
        UserImportRespVO respVO = userService.importUserList(newArrayList(importUser), true);
        // 斷言
        assertEquals(1, respVO.getCreateUsernames().size());
        AdminUserDO user = userMapper.selectByUsername(respVO.getCreateUsernames().get(0));
        assertPojoEquals(importUser, user);
        assertEquals("java", user.getPassword());
        assertEquals(0, respVO.getUpdateUsernames().size());
        assertEquals(0, respVO.getFailureUsernames().size());
    }

    /**
     * 情況三，存在，但是不強制更新
     */
    @Test
    public void testImportUserList_03() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO();
        userMapper.insert(dbUser);
        // 準備引數
        UserImportExcelVO importUser = randomPojo(UserImportExcelVO.class, o -> {
            o.setStatus(randomEle(CommonStatusEnum.values()).getStatus()); // 保證 status 的範圍
            o.setSex(randomEle(SexEnum.values()).getSex()); // 保證 sex 的範圍
            o.setUsername(dbUser.getUsername());
            o.setEmail(randomEmail());
            o.setMobile(randomMobile());
        });
        // mock deptService 的方法
        DeptDO dept = randomPojo(DeptDO.class, o -> {
            o.setId(importUser.getDeptId());
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
        });
        when(deptService.getDept(eq(dept.getId()))).thenReturn(dept);

        // 呼叫
        UserImportRespVO respVO = userService.importUserList(newArrayList(importUser), false);
        // 斷言
        assertEquals(0, respVO.getCreateUsernames().size());
        assertEquals(0, respVO.getUpdateUsernames().size());
        assertEquals(1, respVO.getFailureUsernames().size());
        assertEquals(USER_USERNAME_EXISTS.getMsg(), respVO.getFailureUsernames().get(importUser.getUsername()));
    }

    /**
     * 情況四，存在，強制更新
     */
    @Test
    public void testImportUserList_04() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO();
        userMapper.insert(dbUser);
        // 準備引數
        UserImportExcelVO importUser = randomPojo(UserImportExcelVO.class, o -> {
            o.setStatus(CommonStatusEnum.DISABLE.getStatus());
            o.setSex(randomEle(SexEnum.values()).getSex()); // 保證 sex 的範圍
            o.setUsername(dbUser.getUsername());
            o.setEmail(randomEmail());
            o.setMobile(randomMobile());
        });
        // mock deptService 的方法
        DeptDO dept = randomPojo(DeptDO.class, o -> {
            o.setId(importUser.getDeptId());
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
        });
        when(deptService.getDept(eq(dept.getId()))).thenReturn(dept);

        // 呼叫
        UserImportRespVO respVO = userService.importUserList(newArrayList(importUser), true);
        // 斷言
        assertEquals(0, respVO.getCreateUsernames().size());
        assertEquals(1, respVO.getUpdateUsernames().size());
        AdminUserDO user = userMapper.selectByUsername(respVO.getUpdateUsernames().get(0));
        assertPojoEquals(importUser, user);
        assertEquals(0, respVO.getFailureUsernames().size());
        verify(oauth2TokenService).removeAdminUserTokens(singleton(dbUser.getId()));
    }

    @Test
    public void testImportUserList_adminCannotDisable() {
        // mock 資料
        AdminUserDO dbUser = randomAdminUserDO(o -> o.setStatus(CommonStatusEnum.ENABLE.getStatus()));
        userMapper.insert(dbUser);
        mockUserRole(dbUser.getId(), RoleCodeEnum.TENANT_ADMIN);
        // 準備引數
        UserImportExcelVO importUser = randomPojo(UserImportExcelVO.class, o -> {
            o.setUsername(dbUser.getUsername());
            o.setStatus(CommonStatusEnum.DISABLE.getStatus());
            o.setSex(randomEle(SexEnum.values()).getSex());
            o.setEmail(randomEmail());
            o.setMobile(randomMobile());
        });

        // 呼叫
        UserImportRespVO respVO = userService.importUserList(singletonList(importUser), true);
        // 斷言
        assertEquals(USER_ADMIN_NOT_ALLOW_DISABLE.getMsg(), respVO.getFailureUsernames().get(importUser.getUsername()));
        assertTrue(respVO.getUpdateUsernames().isEmpty());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), userMapper.selectById(dbUser.getId()).getStatus());
    }

    @Test
    public void testValidateUserExists_notExists() {
        assertServiceException(() -> userService.validateUserExists(randomLongId()), USER_NOT_EXISTS);
    }

    @Test
    public void testValidateUsernameUnique_usernameExistsForCreate() {
        // 準備引數
        String username = randomString();
        // mock 資料
        userMapper.insert(randomAdminUserDO(o -> o.setUsername(username)));

        // 呼叫，驗證異常
        assertServiceException(() -> userService.validateUsernameUnique(null, username),
                USER_USERNAME_EXISTS);
    }

    @Test
    public void testValidateUsernameUnique_usernameExistsForUpdate() {
        // 準備引數
        Long id = randomLongId();
        String username = randomString();
        // mock 資料
        userMapper.insert(randomAdminUserDO(o -> o.setUsername(username)));

        // 呼叫，驗證異常
        assertServiceException(() -> userService.validateUsernameUnique(id, username),
                USER_USERNAME_EXISTS);
    }

    @Test
    public void testValidateEmailUnique_emailExistsForCreate() {
        // 準備引數
        String email = randomString();
        // mock 資料
        userMapper.insert(randomAdminUserDO(o -> o.setEmail(email)));

        // 呼叫，驗證異常
        assertServiceException(() -> userService.validateEmailUnique(null, email),
                USER_EMAIL_EXISTS);
    }

    @Test
    public void testValidateEmailUnique_emailExistsForUpdate() {
        // 準備引數
        Long id = randomLongId();
        String email = randomString();
        // mock 資料
        userMapper.insert(randomAdminUserDO(o -> o.setEmail(email)));

        // 呼叫，驗證異常
        assertServiceException(() -> userService.validateEmailUnique(id, email),
                USER_EMAIL_EXISTS);
    }

    @Test
    public void testValidateMobileUnique_mobileExistsForCreate() {
        // 準備引數
        String mobile = randomString();
        // mock 資料
        userMapper.insert(randomAdminUserDO(o -> o.setMobile(mobile)));

        // 呼叫，驗證異常
        assertServiceException(() -> userService.validateMobileUnique(null, mobile),
                USER_MOBILE_EXISTS);
    }

    @Test
    public void testValidateMobileUnique_mobileExistsForUpdate() {
        // 準備引數
        Long id = randomLongId();
        String mobile = randomString();
        // mock 資料
        userMapper.insert(randomAdminUserDO(o -> o.setMobile(mobile)));

        // 呼叫，驗證異常
        assertServiceException(() -> userService.validateMobileUnique(id, mobile),
                USER_MOBILE_EXISTS);
    }

    @Test
    public void testValidateOldPassword_notExists() {
        assertServiceException(() -> userService.validateOldPassword(randomLongId(), randomString()),
                USER_NOT_EXISTS);
    }

    @Test
    public void testValidateOldPassword_passwordFailed() {
        // mock 資料
        AdminUserDO user = randomAdminUserDO();
        userMapper.insert(user);
        // 準備引數
        Long id = user.getId();
        String oldPassword = user.getPassword();

        // 呼叫，驗證異常
        assertServiceException(() -> userService.validateOldPassword(id, oldPassword),
                USER_PASSWORD_FAILED);
        // 驗證呼叫
        verify(passwordEncoder, times(1)).matches(eq(oldPassword), eq(user.getPassword()));
    }

    @Test
    public void testUserListByPostIds() {
        // 準備引數
        Collection<Long> postIds = asSet(10L, 20L);
        // mock user1 資料
        AdminUserDO user1 = randomAdminUserDO(o -> o.setPostIds(asSet(10L, 30L)));
        userMapper.insert(user1);
        userPostMapper.insert(new UserPostDO().setUserId(user1.getId()).setPostId(10L));
        userPostMapper.insert(new UserPostDO().setUserId(user1.getId()).setPostId(30L));
        // mock user2 資料
        AdminUserDO user2 = randomAdminUserDO(o -> o.setPostIds(singleton(100L)));
        userMapper.insert(user2);
        userPostMapper.insert(new UserPostDO().setUserId(user2.getId()).setPostId(100L));

        // 呼叫
        List<AdminUserDO> result = userService.getUserListByPostIds(postIds);
        // 斷言
        assertEquals(1, result.size());
        assertEquals(user1, result.get(0));
    }

    @Test
    public void testGetUserList() {
        // mock 資料
        AdminUserDO user = randomAdminUserDO();
        userMapper.insert(user);
        // 測試 id 不匹配
        userMapper.insert(randomAdminUserDO());
        // 準備引數
        Collection<Long> ids = singleton(user.getId());

        // 呼叫
        List<AdminUserDO> result = userService.getUserList(ids);
        // 斷言
        assertEquals(1, result.size());
        assertEquals(user, result.get(0));
    }

    @Test
    public void testGetUserMap() {
        // mock 資料
        AdminUserDO user = randomAdminUserDO();
        userMapper.insert(user);
        // 測試 id 不匹配
        userMapper.insert(randomAdminUserDO());
        // 準備引數
        Collection<Long> ids = singleton(user.getId());

        // 呼叫
        Map<Long, AdminUserDO> result = userService.getUserMap(ids);
        // 斷言
        assertEquals(1, result.size());
        assertEquals(user, result.get(user.getId()));
    }

    @Test
    public void testGetUserListByNickname() {
        // 準備引數
        String nickname = "芋";
        // mock 資料
        AdminUserDO user = randomAdminUserDO(o -> o.setNickname("芋頭"));
        userMapper.insert(user);
        // 測試 nickname 不匹配
        userMapper.insert(randomAdminUserDO(o -> o.setNickname("原始碼")));

        // 呼叫
        List<AdminUserDO> result = userService.getUserListByNickname(nickname);
        // 斷言
        assertEquals(1, result.size());
        assertEquals(user, result.get(0));
    }

    @Test
    public void testGetUserListByStatus() {
        // 準備引數
        Integer status = CommonStatusEnum.DISABLE.getStatus();
        // mock 資料
        AdminUserDO user = randomAdminUserDO(o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus()));
        userMapper.insert(user);
        // 測試 status 不匹配
        userMapper.insert(randomAdminUserDO(o -> o.setStatus(CommonStatusEnum.ENABLE.getStatus())));

        // 呼叫
        List<AdminUserDO> result = userService.getUserListByStatus(status);
        // 斷言
        assertEquals(1, result.size());
        assertEquals(user, result.get(0));
    }

    @Test
    public void testGetUserListByStatusAndDeptId() {
        // mock 資料
        AdminUserDO user = randomAdminUserDO(o -> o.setStatus(CommonStatusEnum.ENABLE.getStatus()).setDeptId(1L));
        userMapper.insert(user);
        // 測試 status 不匹配
        userMapper.insert(cloneIgnoreId(user, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())));
        // 測試 deptId 不匹配
        userMapper.insert(cloneIgnoreId(user, o -> o.setDeptId(2L)));

        // 呼叫
        List<AdminUserDO> result = userService.getUserListByStatus(CommonStatusEnum.ENABLE.getStatus(), 1L);
        // 斷言
        assertEquals(1, result.size());
        assertEquals(user, result.get(0));
    }

    @Test
    public void testValidateUser_success() {
        // mock 資料
        AdminUserDO user = randomAdminUserDO().setStatus(CommonStatusEnum.ENABLE.getStatus());
        userMapper.insert(user);

        // 呼叫
        AdminUserDO result = userService.validateUser(user.getId());
        // 斷言
        assertEquals(user, result);
    }

    @Test
    public void testValidateUser_notFound() {
        // 呼叫，並斷言異常
        assertServiceException(() -> userService.validateUser(randomLongId()), USER_NOT_EXISTS);
    }

    @Test
    public void testValidateUser_notEnable() {
        // mock 資料
        AdminUserDO user = randomAdminUserDO().setStatus(CommonStatusEnum.DISABLE.getStatus());
        userMapper.insert(user);

        // 呼叫，並斷言異常
        assertServiceException(() -> userService.validateUser(user.getId()), USER_IS_DISABLE, user.getNickname());
    }

    @Test
    public void testValidateUserList_success() {
        // mock 資料
        AdminUserDO userDO = randomAdminUserDO().setStatus(CommonStatusEnum.ENABLE.getStatus());
        userMapper.insert(userDO);
        // 準備引數
        List<Long> ids = singletonList(userDO.getId());

        // 呼叫，無需斷言
        userService.validateUserList(ids);
    }

    @Test
    public void testValidateUserList_notFound() {
        // 準備引數
        List<Long> ids = singletonList(randomLongId());

        // 呼叫, 並斷言異常
        assertServiceException(() -> userService.validateUserList(ids), USER_NOT_EXISTS);
    }

    @Test
    public void testValidateUserList_notEnable() {
        // mock 資料
        AdminUserDO userDO = randomAdminUserDO().setStatus(CommonStatusEnum.DISABLE.getStatus());
        userMapper.insert(userDO);
        // 準備引數
        List<Long> ids = singletonList(userDO.getId());

        // 呼叫, 並斷言異常
        assertServiceException(() -> userService.validateUserList(ids), USER_IS_DISABLE,
                userDO.getNickname());
    }

    // ========== 隨機物件 ==========

    @SafeVarargs
    private static AdminUserDO randomAdminUserDO(Consumer<AdminUserDO>... consumers) {
        Consumer<AdminUserDO> consumer = (o) -> {
            o.setStatus(randomEle(CommonStatusEnum.values()).getStatus()); // 保證 status 的範圍
            o.setSex(randomEle(SexEnum.values()).getSex()); // 保證 sex 的範圍
        };
        return randomPojo(AdminUserDO.class, ArrayUtils.append(consumer, consumers));
    }

}
