package cn.iocoder.yudao.module.member.service.user;

import cn.iocoder.yudao.framework.common.biz.system.oauth2.OAuth2TokenCommonApi;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.TerminalEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.member.controller.admin.user.vo.MemberUserPageReqVO;
import cn.iocoder.yudao.module.member.controller.admin.user.vo.MemberUserUpdateReqVO;
import cn.iocoder.yudao.module.member.controller.app.user.vo.AppMemberUserResetPasswordReqVO;
import cn.iocoder.yudao.module.member.controller.app.user.vo.AppMemberUserUpdateMobileReqVO;
import cn.iocoder.yudao.module.member.controller.app.user.vo.AppMemberUserUpdatePasswordReqVO;
import cn.iocoder.yudao.module.member.controller.app.user.vo.AppMemberUserUpdateReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.user.MemberUserDO;
import cn.iocoder.yudao.module.member.dal.mysql.user.MemberUserMapper;
import cn.iocoder.yudao.module.member.mq.producer.user.MemberUserProducer;
import cn.iocoder.yudao.module.system.api.sms.SmsCodeApi;
import cn.iocoder.yudao.module.system.api.sms.dto.code.SmsCodeUseReqDTO;
import cn.iocoder.yudao.module.system.api.social.SocialClientApi;
import cn.iocoder.yudao.module.system.enums.sms.SmsSceneEnum;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.USER_EMAIL_USED;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.USER_MOBILE_NOT_EXISTS;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.USER_MOBILE_USED;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link MemberUserServiceImpl} 的單元測試類
 *
 * @author 宋天
 */
@Import(MemberUserServiceImpl.class)
public class MemberUserServiceImplTest extends BaseDbUnitTest {

    private static final String MOBILE = "15601691300";
    private static final String OTHER_MOBILE = "15601691301";

    @Resource
    private MemberUserServiceImpl memberUserService;

    @Resource
    private MemberUserMapper memberUserMapper;
    @Resource
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private SmsCodeApi smsCodeApi;
    @MockitoBean
    private SocialClientApi socialClientApi;
    @MockitoBean
    private OAuth2TokenCommonApi oauth2TokenApi;
    @MockitoBean
    private PasswordEncoder passwordEncoder;
    @MockitoBean
    private MemberUserProducer memberUserProducer;

    // ========== createUserIfAbsent、createUserForRegister ==========

    @Test
    public void testCreateUserIfAbsent_exists() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道");

        // 呼叫
        MemberUserDO user = memberUserService.createUserIfAbsent(MOBILE, "127.0.0.2",
                TerminalEnum.WECHAT_MINI_PROGRAM.getTerminal());
        // 斷言：返回已有使用者，不新建，也不傳送使用者建立訊息
        assertEquals(dbUser.getId(), user.getId());
        assertEquals(1, memberUserMapper.selectCount());
        verify(memberUserProducer, never()).sendUserCreateMessage(any());
    }

    @Test
    public void testCreateUserIfAbsent_create() {
        // mock 方法
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-password");

        // 呼叫：外層再包一層事務，提交之前先核對訊息還沒有傳送
        MemberUserDO user = new TransactionTemplate(transactionManager).execute(status -> {
            MemberUserDO result = memberUserService.createUserIfAbsent(MOBILE, "127.0.0.1",
                    TerminalEnum.WECHAT_MINI_PROGRAM.getTerminal());
            verify(memberUserProducer, never()).sendUserCreateMessage(any());
            return result;
        });
        // 斷言：落庫的使用者
        MemberUserDO dbUser = memberUserMapper.selectById(user.getId());
        assertEquals(MOBILE, dbUser.getMobile());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), dbUser.getStatus());
        assertEquals("encoded-password", dbUser.getPassword());
        assertEquals("127.0.0.1", dbUser.getRegisterIp());
        assertEquals(TerminalEnum.WECHAT_MINI_PROGRAM.getTerminal(), dbUser.getRegisterTerminal());
        assertTrue(dbUser.getNickname().startsWith("使用者")); // 沒有暱稱時隨機生成
        // 斷言：外層事務提交後，才傳送使用者建立訊息
        verify(memberUserProducer).sendUserCreateMessage(eq(user.getId()));
    }

    @Test
    public void testCreateUserIfAbsent_outerTransactionRollback() {
        // mock 方法
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-password");

        // 呼叫：外層事務回滾
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            memberUserService.createUserIfAbsent(MOBILE, "127.0.0.1",
                    TerminalEnum.WECHAT_MINI_PROGRAM.getTerminal());
            status.setRollbackOnly();
        });
        // 斷言：使用者沒有落庫，也不傳送使用者建立訊息
        assertEquals(0, memberUserMapper.selectCount());
        verify(memberUserProducer, never()).sendUserCreateMessage(any());
    }

    @Test
    public void testCreateUserForRegister_success() {
        // mock 方法
        when(passwordEncoder.encode(eq("yudao123"))).thenReturn("encoded-password");

        // 呼叫
        MemberUserDO user = memberUserService.createUserForRegister(MOBILE, "芋道", "yudao123", "127.0.0.1",
                TerminalEnum.WECHAT_MINI_PROGRAM.getTerminal());
        // 斷言：落庫的使用者
        MemberUserDO dbUser = memberUserMapper.selectById(user.getId());
        assertEquals(MOBILE, dbUser.getMobile());
        assertEquals("芋道", dbUser.getNickname());
        assertEquals("encoded-password", dbUser.getPassword());
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), dbUser.getStatus());
        // 斷言：事務提交後傳送使用者建立訊息
        verify(memberUserProducer).sendUserCreateMessage(eq(user.getId()));
    }

    @Test
    public void testCreateUserForRegister_mobileUsed() {
        // mock 資料
        insertUser(MOBILE, "芋道");

        // 呼叫，並斷言異常
        assertServiceException(() -> memberUserService.createUserForRegister(MOBILE, "土豆", "yudao123",
                "127.0.0.1", TerminalEnum.WECHAT_MINI_PROGRAM.getTerminal()), USER_MOBILE_USED, MOBILE);
        // 斷言：沒有新建使用者，也不傳送使用者建立訊息
        assertEquals(1, memberUserMapper.selectCount());
        verify(memberUserProducer, never()).sendUserCreateMessage(any());
    }

    // ========== updateUser（會員） ==========

    @Test
    public void testUpdateUser_app() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道", o -> o.setEmail("yudao@iocoder.cn"));
        MemberUserDO otherUser = insertUser(OTHER_MOBILE, "土豆");
        // 準備引數（信箱是自己正在用的，不算被使用）
        AppMemberUserUpdateReqVO reqVO = new AppMemberUserUpdateReqVO().setNickname("芋道原始碼")
                .setEmail("yudao@iocoder.cn");

        // 呼叫
        memberUserService.updateUser(dbUser.getId(), reqVO);
        // 斷言：暱稱已更新，沒有傳的欄位保持不變
        MemberUserDO user = memberUserMapper.selectById(dbUser.getId());
        assertEquals("芋道原始碼", user.getNickname());
        assertEquals(MOBILE, user.getMobile());
        // 斷言：其它使用者不受影響
        assertEquals("土豆", memberUserMapper.selectById(otherUser.getId()).getNickname());
    }

    @Test
    public void testUpdateUser_app_emailUsed() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道");
        insertUser(OTHER_MOBILE, "土豆", o -> o.setEmail("tudou@iocoder.cn"));
        // 準備引數（信箱屬於另一個使用者）
        AppMemberUserUpdateReqVO reqVO = new AppMemberUserUpdateReqVO().setNickname("芋道原始碼")
                .setEmail("tudou@iocoder.cn");

        // 呼叫，並斷言異常
        assertServiceException(() -> memberUserService.updateUser(dbUser.getId(), reqVO),
                USER_EMAIL_USED, "tudou@iocoder.cn");
        // 斷言：使用者沒有被修改
        assertEquals("芋道", memberUserMapper.selectById(dbUser.getId()).getNickname());
    }

    // ========== updateUserMobile ==========

    @Test
    public void testUpdateUserMobile_success() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道");
        // 準備引數
        AppMemberUserUpdateMobileReqVO reqVO = new AppMemberUserUpdateMobileReqVO().setMobile(OTHER_MOBILE)
                .setCode("1111").setOldCode("2222");

        // 呼叫
        memberUserService.updateUserMobile(dbUser.getId(), reqVO);
        // 斷言：原手機號碼消費原驗證碼，新手機號碼消費新驗證碼
        verify(smsCodeApi).useSmsCode(argThat((SmsCodeUseReqDTO o) -> MOBILE.equals(o.getMobile())
                && "2222".equals(o.getCode()) && SmsSceneEnum.MEMBER_UPDATE_MOBILE.getScene().equals(o.getScene())));
        verify(smsCodeApi).useSmsCode(argThat((SmsCodeUseReqDTO o) -> OTHER_MOBILE.equals(o.getMobile())
                && "1111".equals(o.getCode()) && SmsSceneEnum.MEMBER_UPDATE_MOBILE.getScene().equals(o.getScene())));
        // 斷言：手機號碼已更新，其它欄位不變
        MemberUserDO user = memberUserMapper.selectById(dbUser.getId());
        assertEquals(OTHER_MOBILE, user.getMobile());
        assertEquals("芋道", user.getNickname());
    }

    @Test
    public void testUpdateUserMobile_withoutOldCode() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道");
        // 準備引數（不傳原手機的驗證碼）
        AppMemberUserUpdateMobileReqVO reqVO = new AppMemberUserUpdateMobileReqVO().setMobile(OTHER_MOBILE)
                .setCode("1111");

        // 呼叫
        memberUserService.updateUserMobile(dbUser.getId(), reqVO);
        // 斷言：只消費新手機號碼的驗證碼
        verify(smsCodeApi, times(1)).useSmsCode(any());
        verify(smsCodeApi).useSmsCode(argThat((SmsCodeUseReqDTO o) -> OTHER_MOBILE.equals(o.getMobile())
                && "1111".equals(o.getCode())));
        assertEquals(OTHER_MOBILE, memberUserMapper.selectById(dbUser.getId()).getMobile());
    }

    @Test
    public void testUpdateUserMobile_mobileUsed() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道");
        insertUser(OTHER_MOBILE, "土豆");
        // 準備引數（新手機號碼屬於另一個使用者）
        AppMemberUserUpdateMobileReqVO reqVO = new AppMemberUserUpdateMobileReqVO().setMobile(OTHER_MOBILE)
                .setCode("1111");

        // 呼叫，並斷言異常
        assertServiceException(() -> memberUserService.updateUserMobile(dbUser.getId(), reqVO),
                USER_MOBILE_USED, OTHER_MOBILE);
        // 斷言：不消費驗證碼，手機號碼沒有被修改
        verifyNoInteractions(smsCodeApi);
        assertEquals(MOBILE, memberUserMapper.selectById(dbUser.getId()).getMobile());
    }

    // ========== updateUserPassword、resetUserPassword ==========

    @Test
    public void testUpdateUserPassword_success() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道");
        // 準備引數
        AppMemberUserUpdatePasswordReqVO reqVO = new AppMemberUserUpdatePasswordReqVO().setPassword("new-password")
                .setCode("1111");
        // mock 方法
        when(passwordEncoder.encode(eq("new-password"))).thenReturn("encoded-new-password");

        // 呼叫
        memberUserService.updateUserPassword(dbUser.getId(), reqVO);
        // 斷言：驗證碼發到使用者自己的手機號碼，由它消費
        verify(smsCodeApi).useSmsCode(argThat((SmsCodeUseReqDTO o) -> MOBILE.equals(o.getMobile())
                && "1111".equals(o.getCode()) && SmsSceneEnum.MEMBER_UPDATE_PASSWORD.getScene().equals(o.getScene())));
        // 斷言：密碼已更新
        assertEquals("encoded-new-password", memberUserMapper.selectById(dbUser.getId()).getPassword());
    }

    @Test
    public void testResetUserPassword_success() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道");
        MemberUserDO otherUser = insertUser(OTHER_MOBILE, "土豆");
        // 準備引數
        AppMemberUserResetPasswordReqVO reqVO = new AppMemberUserResetPasswordReqVO().setMobile(MOBILE)
                .setCode("1111").setPassword("new-password");
        // mock 方法
        when(passwordEncoder.encode(eq("new-password"))).thenReturn("encoded-new-password");

        // 呼叫
        memberUserService.resetUserPassword(reqVO);
        // 斷言：消費重設密碼場景的驗證碼
        verify(smsCodeApi).useSmsCode(argThat((SmsCodeUseReqDTO o) -> MOBILE.equals(o.getMobile())
                && "1111".equals(o.getCode()) && SmsSceneEnum.MEMBER_RESET_PASSWORD.getScene().equals(o.getScene())));
        // 斷言：只更新該手機號碼對應使用者的密碼
        assertEquals("encoded-new-password", memberUserMapper.selectById(dbUser.getId()).getPassword());
        assertEquals("old-password", memberUserMapper.selectById(otherUser.getId()).getPassword());
    }

    @Test
    public void testResetUserPassword_mobileNotExists() {
        // 準備引數
        AppMemberUserResetPasswordReqVO reqVO = new AppMemberUserResetPasswordReqVO().setMobile(MOBILE)
                .setCode("1111").setPassword("new-password");

        // 呼叫，並斷言異常
        assertServiceException(() -> memberUserService.resetUserPassword(reqVO), USER_MOBILE_NOT_EXISTS);
        // 斷言：不消費驗證碼
        verifyNoInteractions(smsCodeApi);
    }

    // ========== updateUser（管理員） ==========

    @Test
    public void testUpdateUser_admin_mobileUsed() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道");
        insertUser(OTHER_MOBILE, "土豆");
        // 準備引數（手機號碼屬於另一個使用者）
        MemberUserUpdateReqVO reqVO = new MemberUserUpdateReqVO().setId(dbUser.getId());
        reqVO.setMobile(OTHER_MOBILE);

        // 呼叫，並斷言異常
        assertServiceException(() -> memberUserService.updateUser(reqVO), USER_MOBILE_USED, OTHER_MOBILE);
        // 斷言：使用者沒有被修改，也沒有撤銷權杖
        assertEquals(MOBILE, memberUserMapper.selectById(dbUser.getId()).getMobile());
        verifyNoInteractions(oauth2TokenApi);
    }

    // ========== updateUserLevel、updateUserPoint ==========

    @Test
    public void testUpdateUserLevel_cancel() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道", o -> o.setLevelId(10L).setExperience(200));

        // 呼叫：等級編號為空，表示取消等級
        memberUserService.updateUserLevel(dbUser.getId(), null, 0);
        // 斷言：等級編號落庫為 0，代表沒有等級
        MemberUserDO user = memberUserMapper.selectById(dbUser.getId());
        assertEquals(0L, user.getLevelId());
        assertEquals(0, user.getExperience());
    }

    @Test
    public void testUpdateUserPoint() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道", o -> o.setPoint(100));
        MemberUserDO otherUser = insertUser(OTHER_MOBILE, "土豆", o -> o.setPoint(100));

        // 呼叫：增加積分
        boolean success = memberUserService.updateUserPoint(dbUser.getId(), 50);
        // 斷言
        assertTrue(success);
        assertEquals(150, memberUserMapper.selectById(dbUser.getId()).getPoint());

        // 呼叫：扣減積分，剛好扣完
        success = memberUserService.updateUserPoint(dbUser.getId(), -150);
        // 斷言
        assertTrue(success);
        assertEquals(0, memberUserMapper.selectById(dbUser.getId()).getPoint());

        // 呼叫：扣減積分，積分不夠
        success = memberUserService.updateUserPoint(dbUser.getId(), -1);
        // 斷言：扣減失敗，積分沒有被扣成負數
        assertFalse(success);
        assertEquals(0, memberUserMapper.selectById(dbUser.getId()).getPoint());
        // 斷言：其它使用者的積分不受影響
        assertEquals(100, memberUserMapper.selectById(otherUser.getId()).getPoint());
    }

    @Test
    public void testUpdateUserPoint_minValue() {
        // mock 資料
        MemberUserDO dbUser = insertUser(MOBILE, "芋道", o -> o.setPoint(100));

        // 呼叫：扣減 Integer.MIN_VALUE
        boolean success = memberUserService.updateUserPoint(dbUser.getId(), Integer.MIN_VALUE);
        // 斷言：取反不溢位，按積分不夠處理，積分沒有變化
        assertFalse(success);
        assertEquals(100, memberUserMapper.selectById(dbUser.getId()).getPoint());
    }

    // ========== 查詢 ==========

    @Test
    public void testGetUserPage() {
        // mock 資料
        Consumer<MemberUserDO> matched = o -> o.setLevelId(1L).setGroupId(2L);
        MemberUserDO dbUser = insertUser(MOBILE, "芋道原始碼", matched);
        // 測試 nickname 不匹配
        insertUser(MOBILE, "土豆", matched);
        // 測試 mobile 不匹配
        insertUser(OTHER_MOBILE, "芋道原始碼", matched);
        // 測試 status 不匹配
        insertUser(MOBILE, "芋道原始碼", matched.andThen(o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())));
        // 測試 levelId 不匹配
        insertUser(MOBILE, "芋道原始碼", matched.andThen(o -> o.setLevelId(3L)));
        // 測試 groupId 不匹配
        insertUser(MOBILE, "芋道原始碼", matched.andThen(o -> o.setGroupId(3L)));
        // 準備引數
        MemberUserPageReqVO reqVO = new MemberUserPageReqVO().setNickname("芋道").setMobile(MOBILE)
                .setStatus(CommonStatusEnum.ENABLE.getStatus()).setLevelId(1L).setGroupId(2L);

        // 呼叫
        PageResult<MemberUserDO> pageResult = memberUserService.getUserPage(reqVO);
        // 斷言
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertEquals(dbUser.getId(), pageResult.getList().get(0).getId());
    }

    @Test
    public void testGetUserPage_tagIds() {
        // mock 資料（標籤分別是：1 和 2、2 和 3、只有 12、沒有標籤）
        MemberUserDO user12 = insertUser(MOBILE, "芋道", o -> o.setTagIds(Arrays.asList(1L, 2L)));
        MemberUserDO user23 = insertUser(MOBILE, "土豆", o -> o.setTagIds(Arrays.asList(2L, 3L)));
        insertUser(MOBILE, "番茄", o -> o.setTagIds(Collections.singletonList(12L)));
        insertUser(MOBILE, "黃瓜");

        // 呼叫：按一個標籤篩選
        PageResult<MemberUserDO> pageResult = memberUserService.getUserPage(
                new MemberUserPageReqVO().setTagIds(Collections.singletonList(1L)));
        // 斷言：按完整的標籤編號匹配，12 不算包含 1
        assertEquals(1, pageResult.getTotal());
        assertEquals(Collections.singletonList(user12.getId()),
                convertList(pageResult.getList(), MemberUserDO::getId));

        // 呼叫：按多個標籤篩選，不帶其它條件
        pageResult = memberUserService.getUserPage(new MemberUserPageReqVO().setTagIds(Arrays.asList(1L, 3L)));
        // 斷言：帶其中任意一個標籤的會員都返回，按編號倒序
        assertEquals(2, pageResult.getTotal());
        assertEquals(Arrays.asList(user23.getId(), user12.getId()),
                convertList(pageResult.getList(), MemberUserDO::getId));
    }

    @Test
    public void testGetUserCountByTagId() {
        // mock 資料（標籤分別是：1 和 2、2 和 3、只有 12、沒有標籤）
        insertUser(MOBILE, "芋道", o -> o.setTagIds(Arrays.asList(1L, 2L)));
        insertUser(MOBILE, "土豆", o -> o.setTagIds(Arrays.asList(2L, 3L)));
        insertUser(MOBILE, "番茄", o -> o.setTagIds(Collections.singletonList(12L)));
        insertUser(MOBILE, "黃瓜");

        // 呼叫
        Long tag2Count = memberUserService.getUserCountByTagId(2L);
        Long tag1Count = memberUserService.getUserCountByTagId(1L);
        Long tag4Count = memberUserService.getUserCountByTagId(4L);
        // 斷言：按完整的標籤編號統計，12 不算包含 1 或 2
        assertEquals(2L, tag2Count);
        assertEquals(1L, tag1Count);
        assertEquals(0L, tag4Count);
    }

    @Test
    public void testGetUserList_empty() {
        // 呼叫
        List<MemberUserDO> users = memberUserService.getUserList(Collections.<Long>emptyList());
        // 斷言：編號為空時直接返回空列表
        assertTrue(users.isEmpty());
    }

    // ========== 私有方法 ==========

    private MemberUserDO insertUser(String mobile, String nickname) {
        return insertUser(mobile, nickname, null);
    }

    private MemberUserDO insertUser(String mobile, String nickname, Consumer<MemberUserDO> consumer) {
        MemberUserDO user = new MemberUserDO().setMobile(mobile).setNickname(nickname)
                .setStatus(CommonStatusEnum.ENABLE.getStatus()).setRegisterIp("127.0.0.1")
                .setPassword("old-password").setPoint(0);
        if (consumer != null) {
            consumer.accept(user);
        }
        memberUserMapper.insert(user);
        return user;
    }

}
