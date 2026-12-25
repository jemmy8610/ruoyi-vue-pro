package cn.iocoder.yudao.module.system.service.auth;

import cn.hutool.core.lang.Pair;
import cn.hutool.core.util.ReflectUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.system.api.sms.SmsCodeApi;
import cn.iocoder.yudao.module.system.api.social.dto.SocialUserBindReqDTO;
import cn.iocoder.yudao.module.system.api.social.dto.SocialUserRespDTO;
import cn.iocoder.yudao.module.system.controller.admin.auth.vo.*;
import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2AccessTokenDO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.enums.auth.AuthQrcodeStatusEnum;
import cn.iocoder.yudao.module.system.enums.logger.LoginLogTypeEnum;
import cn.iocoder.yudao.module.system.enums.logger.LoginResultEnum;
import cn.iocoder.yudao.module.system.enums.oauth2.OAuth2ClientConstants;
import cn.iocoder.yudao.module.system.enums.sms.SmsSceneEnum;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import cn.iocoder.yudao.module.system.service.logger.LoginLogService;
import cn.iocoder.yudao.module.system.service.member.MemberService;
import cn.iocoder.yudao.module.system.service.oauth2.OAuth2TokenService;
import cn.iocoder.yudao.module.system.service.social.SocialUserService;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import com.anji.captcha.model.common.ResponseModel;
import com.anji.captcha.service.CaptchaService;
import jakarta.annotation.Resource;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static cn.hutool.core.util.RandomUtil.randomEle;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomPojo;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomString;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@Import(AdminAuthServiceImpl.class)
public class AdminAuthServiceImplTest extends BaseDbUnitTest {

    @Resource
    private AdminAuthServiceImpl authService;

    @MockitoBean
    private AdminUserService userService;
    @MockitoBean
    private AdminAuthQrcodeService authQrcodeService;
    @MockitoBean
    private CaptchaService captchaService;
    @MockitoBean
    private LoginLogService loginLogService;
    @MockitoBean
    private SocialUserService socialUserService;
    @MockitoBean
    private SmsCodeApi smsCodeApi;
    @MockitoBean
    private OAuth2TokenService oauth2TokenService;
    @MockitoBean
    private MemberService memberService;
    @MockitoBean
    private Validator validator;

    @BeforeEach
    public void setUp() {
        authService.setCaptchaEnable(true);
        // 注入一個 Validator 物件
        ReflectUtil.setFieldValue(authService, "validator",
                Validation.buildDefaultValidatorFactory().getValidator());
    }

    @AfterEach
    public void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    public void testAuthenticate_success() {
        // 準備引數
        String username = randomString();
        String password = randomString();
        // mock user 資料
        AdminUserDO user = randomPojo(AdminUserDO.class, o -> o.setUsername(username)
                .setPassword(password).setStatus(CommonStatusEnum.ENABLE.getStatus()));
        when(userService.getUserByUsername(eq(username))).thenReturn(user);
        // mock password 匹配
        when(userService.isPasswordMatch(eq(password), eq(user.getPassword()))).thenReturn(true);

        // 呼叫
        AdminUserDO loginUser = authService.authenticate(username, password);
        // 驗證
        assertPojoEquals(user, loginUser);
    }

    @Test
    public void testAuthenticate_userNotFound() {
        // 準備引數
        String username = randomString();
        String password = randomString();

        // 呼叫, 並斷言異常
        assertServiceException(() -> authService.authenticate(username, password),
                AUTH_LOGIN_BAD_CREDENTIALS);
        verify(loginLogService).createLoginLog(
                argThat(o -> o.getLogType().equals(LoginLogTypeEnum.LOGIN_USERNAME.getType())
                        && o.getResult().equals(LoginResultEnum.BAD_CREDENTIALS.getResult())
                        && o.getUserId() == null)
        );
    }

    @Test
    public void testAuthenticate_badCredentials() {
        // 準備引數
        String username = randomString();
        String password = randomString();
        // mock user 資料
        AdminUserDO user = randomPojo(AdminUserDO.class, o -> o.setUsername(username)
                .setPassword(password).setStatus(CommonStatusEnum.ENABLE.getStatus()));
        when(userService.getUserByUsername(eq(username))).thenReturn(user);

        // 呼叫, 並斷言異常
        assertServiceException(() -> authService.authenticate(username, password),
                AUTH_LOGIN_BAD_CREDENTIALS);
        verify(loginLogService).createLoginLog(
                argThat(o -> o.getLogType().equals(LoginLogTypeEnum.LOGIN_USERNAME.getType())
                        && o.getResult().equals(LoginResultEnum.BAD_CREDENTIALS.getResult())
                        && o.getUserId().equals(user.getId()))
        );
    }

    @Test
    public void testAuthenticate_userDisabled() {
        // 準備引數
        String username = randomString();
        String password = randomString();
        // mock user 資料
        AdminUserDO user = randomPojo(AdminUserDO.class, o -> o.setUsername(username)
                .setPassword(password).setStatus(CommonStatusEnum.DISABLE.getStatus()));
        when(userService.getUserByUsername(eq(username))).thenReturn(user);
        // mock password 匹配
        when(userService.isPasswordMatch(eq(password), eq(user.getPassword()))).thenReturn(true);

        // 呼叫, 並斷言異常
        assertServiceException(() -> authService.authenticate(username, password),
                AUTH_LOGIN_USER_DISABLED);
        verify(loginLogService).createLoginLog(
                argThat(o -> o.getLogType().equals(LoginLogTypeEnum.LOGIN_USERNAME.getType())
                        && o.getResult().equals(LoginResultEnum.USER_DISABLED.getResult())
                        && o.getUserId().equals(user.getId()))
        );
    }

    @Test
    public void testLogin_success() {
        // 準備引數
        AuthLoginReqVO reqVO = randomPojo(AuthLoginReqVO.class, o ->
                o.setUsername("test_username").setPassword("test_password")
                        .setSocialType(randomEle(SocialTypeEnum.values()).getType()));
        // mock 驗證碼正確
        authService.setCaptchaEnable(false);
        // mock user 資料
        AdminUserDO user = randomPojo(AdminUserDO.class, o -> o.setId(1L).setUsername("test_username")
                .setPassword("test_password").setStatus(CommonStatusEnum.ENABLE.getStatus()));
        when(userService.getUserByUsername(eq("test_username"))).thenReturn(user);
        // mock password 匹配
        when(userService.isPasswordMatch(eq("test_password"), eq(user.getPassword()))).thenReturn(true);
        // mock 快取登入使用者到 Redis
        OAuth2AccessTokenDO accessTokenDO = randomPojo(OAuth2AccessTokenDO.class, o -> o.setUserId(1L)
                .setUserType(UserTypeEnum.ADMIN.getValue()));
        when(oauth2TokenService.createAccessToken(eq(1L), eq(UserTypeEnum.ADMIN.getValue()), eq("default"), isNull()))
                .thenReturn(accessTokenDO);

        // 呼叫，並驗證
        AuthLoginRespVO loginRespVO = authService.login(reqVO);
        assertPojoEquals(accessTokenDO, loginRespVO);
        // 驗證呼叫引數
        verify(loginLogService).createLoginLog(
                argThat(o -> o.getLogType().equals(LoginLogTypeEnum.LOGIN_USERNAME.getType())
                        && o.getResult().equals(LoginResultEnum.SUCCESS.getResult())
                        && o.getUserId().equals(user.getId()))
        );
        verify(socialUserService).bindSocialUser(eq(new SocialUserBindReqDTO(
                user.getId(), UserTypeEnum.ADMIN.getValue(),
                reqVO.getSocialType(), reqVO.getSocialCode(), reqVO.getSocialState(), null)));
    }

    @Test
    public void testSendSmsCode() {
        // 準備引數
        String mobile = randomString();
        Integer scene = SmsSceneEnum.ADMIN_MEMBER_LOGIN.getScene();
        AuthSmsSendReqVO reqVO = new AuthSmsSendReqVO(mobile, scene);
        // mock 方法（使用者資訊）
        AdminUserDO user = randomPojo(AdminUserDO.class);
        when(userService.getUserByMobile(eq(mobile))).thenReturn(user);

        // 呼叫
        authService.sendSmsCode(reqVO);
        // 斷言
        verify(smsCodeApi).sendSmsCode(argThat(sendReqDTO -> {
            assertEquals(mobile, sendReqDTO.getMobile());
            assertEquals(scene, sendReqDTO.getScene());
            return true;
        }));
    }

    @Test
    public void testSmsLogin_success() {
        // 準備引數
        String mobile = randomString();
        String code = randomString();
        AuthSmsLoginReqVO reqVO = new AuthSmsLoginReqVO(mobile, code);
        // mock 方法（驗證碼）
        doNothing().when(smsCodeApi).useSmsCode((argThat(smsCodeUseReqDTO -> {
            assertEquals(mobile, smsCodeUseReqDTO.getMobile());
            assertEquals(code, smsCodeUseReqDTO.getCode());
            assertEquals(SmsSceneEnum.ADMIN_MEMBER_LOGIN.getScene(), smsCodeUseReqDTO.getScene());
            return true;
        })));
        // mock 方法（使用者資訊）
        AdminUserDO user = randomPojo(AdminUserDO.class, o -> o.setId(1L)
                .setStatus(CommonStatusEnum.ENABLE.getStatus()));
        when(userService.getUserByMobile(eq(mobile))).thenReturn(user);
        // mock 快取登入使用者到 Redis
        OAuth2AccessTokenDO accessTokenDO = randomPojo(OAuth2AccessTokenDO.class, o -> o.setUserId(1L)
                .setUserType(UserTypeEnum.ADMIN.getValue()));
        when(oauth2TokenService.createAccessToken(eq(1L), eq(UserTypeEnum.ADMIN.getValue()), eq("default"), isNull()))
                .thenReturn(accessTokenDO);

        // 呼叫，並斷言
        AuthLoginRespVO loginRespVO = authService.smsLogin(reqVO);
        assertPojoEquals(accessTokenDO, loginRespVO);
        // 斷言呼叫
        verify(loginLogService).createLoginLog(
                argThat(o -> o.getLogType().equals(LoginLogTypeEnum.LOGIN_MOBILE.getType())
                        && o.getResult().equals(LoginResultEnum.SUCCESS.getResult())
                        && o.getUserId().equals(user.getId()))
        );
    }

    @Test
    public void testSocialLogin_success() {
        // 準備引數
        AuthSocialLoginReqVO reqVO = randomPojo(AuthSocialLoginReqVO.class);
        // mock 方法（繫結的使用者編號）
        Long userId = 1L;
        when(socialUserService.getSocialUserByCode(eq(UserTypeEnum.ADMIN.getValue()), eq(reqVO.getType()),
                eq(reqVO.getCode()), eq(reqVO.getState()), isNull())).thenReturn(new SocialUserRespDTO(randomString(), randomString(), randomString(), userId));
        // mock（使用者）
        AdminUserDO user = randomPojo(AdminUserDO.class, o -> o.setId(userId)
                .setStatus(CommonStatusEnum.ENABLE.getStatus()));
        when(userService.getUser(eq(userId))).thenReturn(user);
        // mock 快取登入使用者到 Redis
        OAuth2AccessTokenDO accessTokenDO = randomPojo(OAuth2AccessTokenDO.class, o -> o.setUserId(1L)
                .setUserType(UserTypeEnum.ADMIN.getValue()));
        when(oauth2TokenService.createAccessToken(eq(1L), eq(UserTypeEnum.ADMIN.getValue()), eq("default"), isNull()))
                .thenReturn(accessTokenDO);

        // 呼叫，並斷言
        AuthLoginRespVO loginRespVO = authService.socialLogin(reqVO);
        assertPojoEquals(accessTokenDO, loginRespVO);
        // 斷言呼叫
        verify(loginLogService).createLoginLog(
                argThat(o -> o.getLogType().equals(LoginLogTypeEnum.LOGIN_SOCIAL.getType())
                        && o.getResult().equals(LoginResultEnum.SUCCESS.getResult())
                        && o.getUserId().equals(user.getId()))
        );
    }

    @Test
    public void testSmsLogin_userDisabled() {
        // 準備引數
        AuthSmsLoginReqVO reqVO = new AuthSmsLoginReqVO(randomString(), randomString());
        AdminUserDO user = randomPojo(AdminUserDO.class, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus()));
        when(userService.getUserByMobile(eq(reqVO.getMobile()))).thenReturn(user);

        // 呼叫，並斷言
        assertServiceException(() -> authService.smsLogin(reqVO), AUTH_LOGIN_USER_DISABLED);
        verify(loginLogService).createLoginLog(argThat(o ->
                o.getLogType().equals(LoginLogTypeEnum.LOGIN_MOBILE.getType())
                        && o.getResult().equals(LoginResultEnum.USER_DISABLED.getResult())
                        && o.getUserId().equals(user.getId())));
        verify(oauth2TokenService, never()).createAccessToken(anyLong(), anyInt(), anyString(), any());
    }

    @Test
    public void testSocialLogin_userDisabled() {
        // 準備引數
        AuthSocialLoginReqVO reqVO = randomPojo(AuthSocialLoginReqVO.class);
        Long userId = 1L;
        when(socialUserService.getSocialUserByCode(eq(UserTypeEnum.ADMIN.getValue()), eq(reqVO.getType()),
                eq(reqVO.getCode()), eq(reqVO.getState()), isNull()))
                .thenReturn(new SocialUserRespDTO(randomString(), randomString(), randomString(), userId));
        AdminUserDO user = randomPojo(AdminUserDO.class, o -> o.setId(userId)
                .setStatus(CommonStatusEnum.DISABLE.getStatus()));
        when(userService.getUser(eq(userId))).thenReturn(user);

        // 呼叫，並斷言
        assertServiceException(() -> authService.socialLogin(reqVO), AUTH_LOGIN_USER_DISABLED);
        verify(loginLogService).createLoginLog(argThat(o ->
                o.getLogType().equals(LoginLogTypeEnum.LOGIN_SOCIAL.getType())
                        && o.getResult().equals(LoginResultEnum.USER_DISABLED.getResult())
                        && o.getUserId().equals(user.getId())));
        verify(oauth2TokenService, never()).createAccessToken(anyLong(), anyInt(), anyString(), any());
    }

    @Test
    public void testRegister_success() {
        // 準備引數
        AuthRegisterReqVO reqVO = randomPojo(AuthRegisterReqVO.class);
        authService.setCaptchaEnable(false);
        AdminUserDO user = randomPojo(AdminUserDO.class, o -> o.setId(1L)
                .setUsername(reqVO.getUsername()).setStatus(CommonStatusEnum.ENABLE.getStatus()));
        when(userService.registerUser(reqVO)).thenReturn(user);
        OAuth2AccessTokenDO accessTokenDO = randomPojo(OAuth2AccessTokenDO.class, o -> o.setUserId(user.getId())
                .setUserType(UserTypeEnum.ADMIN.getValue()));
        when(oauth2TokenService.createAccessToken(eq(user.getId()), eq(UserTypeEnum.ADMIN.getValue()),
                eq("default"), isNull())).thenReturn(accessTokenDO);

        // 呼叫，並斷言
        AuthLoginRespVO loginRespVO = authService.register(reqVO);
        assertPojoEquals(accessTokenDO, loginRespVO);
        verify(userService, never()).getUser(anyLong());
    }

    @Test
    public void testValidateCaptcha_successWithEnable() {
        // 準備引數
        AuthLoginReqVO reqVO = randomPojo(AuthLoginReqVO.class);
        // mock 驗證透過
        when(captchaService.verification(argThat(captchaVO -> {
            assertEquals(reqVO.getCaptchaVerification(), captchaVO.getCaptchaVerification());
            return true;
        }))).thenReturn(ResponseModel.success());

        // 呼叫，無需斷言
        authService.validateCaptcha(reqVO);
    }

    @Test
    public void testValidateCaptcha_successWithDisable() {
        // 準備引數
        AuthLoginReqVO reqVO = randomPojo(AuthLoginReqVO.class);
        // mock 驗證碼關閉
        authService.setCaptchaEnable(false);

        // 呼叫，無需斷言
        authService.validateCaptcha(reqVO);
    }

    @Test
    public void testCaptcha_fail() {
        // 準備引數
        AuthLoginReqVO reqVO = randomPojo(AuthLoginReqVO.class);
        // mock 驗證透過
        when(captchaService.verification(argThat(captchaVO -> {
            assertEquals(reqVO.getCaptchaVerification(), captchaVO.getCaptchaVerification());
            return true;
        }))).thenReturn(ResponseModel.errorMsg("就是不對"));

        // 呼叫, 並斷言異常
        assertServiceException(() -> authService.validateCaptcha(reqVO), AUTH_LOGIN_CAPTCHA_CODE_ERROR, "就是不對");
        // 驗證呼叫引數
        verify(loginLogService).createLoginLog(
                argThat(o -> o.getLogType().equals(LoginLogTypeEnum.LOGIN_USERNAME.getType())
                        && o.getResult().equals(LoginResultEnum.CAPTCHA_CODE_ERROR.getResult()))
        );
    }

    @Test
    public void testQrcodeLogin_success() {
        // 準備引數與 mock
        AuthQrcodePollReqVO reqVO = mockConfirmedQrcode();
        AdminUserDO user = qrcodeUser();
        when(userService.getUser(1L)).thenReturn(user);
        OAuth2AccessTokenDO token = randomPojo(OAuth2AccessTokenDO.class, o -> o.setUserId(1L));
        when(oauth2TokenService.createAccessToken(1L, UserTypeEnum.ADMIN.getValue(),
                OAuth2ClientConstants.CLIENT_ID_DEFAULT, null)).thenReturn(token);

        // 呼叫
        AuthQrcodePollRespVO result = authService.qrcodeLogin(reqVO);
        // 驗證
        assertEquals(AuthQrcodeStatusEnum.CONFIRMED.getStatus(), result.getStatus());
        assertEquals(token.getAccessToken(), result.getLogin().getAccessToken());
        verify(loginLogService).createLoginLog(argThat(log ->
                log.getLogType().equals(LoginLogTypeEnum.LOGIN_QRCODE.getType())
                        && log.getUserId().equals(1L)
                        && log.getResult().equals(LoginResultEnum.SUCCESS.getResult())));
    }

    @Test
    public void testQrcodeLogin_disabled() {
        // 準備引數與 mock
        AuthQrcodePollReqVO reqVO = mockConfirmedQrcode();
        when(userService.getUser(1L)).thenReturn(qrcodeUser().setStatus(CommonStatusEnum.DISABLE.getStatus()));

        // 呼叫並驗證：複用普通登入的禁用驗證和失敗日誌。
        assertServiceException(() -> authService.qrcodeLogin(reqVO), AUTH_LOGIN_USER_DISABLED);
        verifyNoInteractions(oauth2TokenService);
        verify(loginLogService).createLoginLog(argThat(log ->
                log.getLogType().equals(LoginLogTypeEnum.LOGIN_QRCODE.getType())
                        && log.getResult().equals(LoginResultEnum.USER_DISABLED.getResult())));
    }

    @Test
    public void testQrcodeLogin_deleted() {
        // 準備引數與 mock
        AuthQrcodePollReqVO reqVO = mockConfirmedQrcode();

        // 呼叫並驗證
        assertServiceException(() -> authService.qrcodeLogin(reqVO), USER_NOT_EXISTS);
        verifyNoInteractions(oauth2TokenService);
    }

    @Test
    public void testQrcodeLogin_waiting() {
        // 準備引數與 mock
        AuthQrcodePollReqVO reqVO = qrcodeRequest();
        when(authQrcodeService.pollAuthQrcode(reqVO)).thenReturn(Pair.of(AuthQrcodeStatusEnum.WAITING, null));

        // 呼叫
        AuthQrcodePollRespVO result = authService.qrcodeLogin(reqVO);
        // 驗證
        assertEquals(AuthQrcodeStatusEnum.WAITING.getStatus(), result.getStatus());
        assertNull(result.getLogin());
        verifyNoInteractions(userService, oauth2TokenService, loginLogService);
    }

    @Test
    public void testQrcodeLogin_currentTenant() {
        // 準備引數與 mock：掃碼登入沿用請求已確定的租戶，不切換租戶。
        TenantContextHolder.setTenantId(7L);
        AuthQrcodePollReqVO reqVO = mockConfirmedQrcode();
        when(userService.getUser(1L)).thenReturn(qrcodeUser());
        OAuth2AccessTokenDO token = randomPojo(OAuth2AccessTokenDO.class, o -> o.setUserId(1L));
        when(oauth2TokenService.createAccessToken(1L, UserTypeEnum.ADMIN.getValue(),
                OAuth2ClientConstants.CLIENT_ID_DEFAULT, null)).thenAnswer(invocation -> {
                    assertEquals(7L, TenantContextHolder.getTenantId());
                    assertFalse(TenantContextHolder.isIgnore());
                    return token;
                });

        // 呼叫
        AuthQrcodePollRespVO result = authService.qrcodeLogin(reqVO);
        // 驗證
        assertEquals(token.getAccessToken(), result.getLogin().getAccessToken());
        assertEquals(7L, TenantContextHolder.getTenantId());
        assertFalse(TenantContextHolder.isIgnore());
    }

    @Test
    public void testQrcodeLogin_issueFailure() {
        // 準備引數與 mock
        AuthQrcodePollReqVO reqVO = mockConfirmedQrcode();
        when(userService.getUser(1L)).thenReturn(qrcodeUser());
        when(oauth2TokenService.createAccessToken(any(), any(), any(), any()))
                .thenThrow(new IllegalStateException("issue failed"));

        // 呼叫並驗證：失敗不重領QR Code或重籤權杖。
        assertThrows(IllegalStateException.class, () -> authService.qrcodeLogin(reqVO));
        verify(authQrcodeService, times(1)).pollAuthQrcode(reqVO);
        verify(oauth2TokenService, times(1)).createAccessToken(any(), any(), any(), any());
    }

    /**
     * mock QR Code已被確認：輪詢返回 CONFIRMED，確認人使用者編號為 1，與 {@link #qrcodeUser()} 對應
     */
    private AuthQrcodePollReqVO mockConfirmedQrcode() {
        AuthQrcodePollReqVO reqVO = qrcodeRequest();
        when(authQrcodeService.pollAuthQrcode(reqVO)).thenReturn(Pair.of(AuthQrcodeStatusEnum.CONFIRMED, 1L));
        return reqVO;
    }

    private static AuthQrcodePollReqVO qrcodeRequest() {
        AuthQrcodePollReqVO reqVO = new AuthQrcodePollReqVO().setSecret(randomString());
        reqVO.setQrcodeId(randomString());
        return reqVO;
    }

    /**
     * 掃碼確認的後台使用者：編號 1、預設啟用，租戶編號 7；需要禁用場景時由呼叫方覆蓋狀態
     */
    private static AdminUserDO qrcodeUser() {
        AdminUserDO user = new AdminUserDO().setId(1L).setUsername("qrcode-user")
                .setStatus(CommonStatusEnum.ENABLE.getStatus());
        user.setTenantId(7L);
        return user;
    }

    @Test
    public void testRefreshToken() {
        // 準備引數
        String refreshToken = randomString();
        // mock 方法
        OAuth2AccessTokenDO accessTokenDO = randomPojo(OAuth2AccessTokenDO.class);
        when(oauth2TokenService.refreshAccessToken(eq(refreshToken), eq("default")))
                .thenReturn(accessTokenDO);

        // 呼叫
        AuthLoginRespVO loginRespVO = authService.refreshToken(refreshToken);
        // 斷言
        assertPojoEquals(accessTokenDO, loginRespVO);
    }

    @Test
    public void testLogout_success() {
        // 準備引數
        String token = randomString();
        // mock
        OAuth2AccessTokenDO accessTokenDO = randomPojo(OAuth2AccessTokenDO.class, o -> o.setUserId(1L)
                .setUserType(UserTypeEnum.ADMIN.getValue()));
        when(oauth2TokenService.removeAccessToken(eq(token))).thenReturn(accessTokenDO);

        // 呼叫
        authService.logout(token, LoginLogTypeEnum.LOGOUT_SELF.getType());
        // 驗證呼叫引數
        verify(loginLogService).createLoginLog(
                argThat(o -> o.getLogType().equals(LoginLogTypeEnum.LOGOUT_SELF.getType())
                        && o.getResult().equals(LoginResultEnum.SUCCESS.getResult()))
        );
        // 呼叫，並驗證

    }

    @Test
    public void testLogout_fail() {
        // 準備引數
        String token = randomString();

        // 呼叫
        authService.logout(token, LoginLogTypeEnum.LOGOUT_SELF.getType());
        // 驗證呼叫引數
        verify(loginLogService, never()).createLoginLog(any());
    }

}
