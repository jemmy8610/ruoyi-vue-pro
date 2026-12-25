package cn.iocoder.yudao.module.system.service.social;

import cn.binarywang.wx.miniapp.api.WxMaOrderShippingService;
import cn.binarywang.wx.miniapp.api.WxMaService;
import cn.binarywang.wx.miniapp.api.WxMaUserService;
import cn.binarywang.wx.miniapp.bean.WxMaPhoneNumberInfo;
import cn.binarywang.wx.miniapp.bean.shop.request.shipping.WxMaOrderShippingInfoUploadRequest;
import cn.binarywang.wx.miniapp.bean.shop.response.WxMaOrderShippingInfoBaseResponse;
import cn.hutool.core.net.url.UrlBuilder;
import cn.hutool.core.util.ReflectUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.system.api.social.dto.SocialWxaOrderUploadShippingInfoReqDTO;
import cn.iocoder.yudao.module.system.controller.admin.social.vo.client.SocialClientPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.social.vo.client.SocialClientSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.social.SocialClientDO;
import cn.iocoder.yudao.module.system.dal.mysql.social.SocialClientMapper;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import cn.iocoder.yudao.module.system.framework.justauth.core.AuthRequestFactory;
import com.binarywang.spring.starter.wxjava.miniapp.properties.WxMaProperties;
import com.binarywang.spring.starter.wxjava.mp.properties.WxMpProperties;
import com.xkcoding.justauth.autoconfigure.JustAuthProperties;
import jakarta.annotation.Resource;
import me.chanjar.weixin.common.bean.WxJsapiSignature;
import me.chanjar.weixin.common.error.WxError;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.mp.api.WxMpService;
import me.zhyd.oauth.cache.AuthDefaultStateCache;
import me.zhyd.oauth.cache.AuthStateCache;
import me.zhyd.oauth.config.AuthConfig;
import me.zhyd.oauth.model.AuthResponse;
import me.zhyd.oauth.model.AuthUser;
import me.zhyd.oauth.request.AuthRequest;
import me.zhyd.oauth.request.AuthWechatMiniProgramRequest;
import me.zhyd.oauth.utils.AuthStateUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

import static cn.hutool.core.util.RandomUtil.randomEle;
import static cn.iocoder.yudao.framework.common.util.object.ObjectUtils.cloneIgnoreId;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.*;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link SocialClientServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import({SocialClientServiceImpl.class, SocialClientServiceImplTest.JustAuthTestConfiguration.class})
public class SocialClientServiceImplTest extends BaseDbUnitTest {

    private static final String REDIRECT_URI = "https://cms.test:8443/portal/social-login";

    @Resource
    private SocialClientServiceImpl socialClientService;

    @Resource
    private SocialClientMapper socialClientMapper;
    @Resource
    private JustAuthProperties justAuthProperties;

    /**
     * 只用於表示已開啟 JustAuth；請求由 Service 按本次合併後的配置另行構造
     */
    @MockitoBean
    private AuthRequestFactory authRequestFactory;

    @MockitoBean
    private WxMpService wxMpService;
    @MockitoBean
    private WxMpProperties wxMpProperties;
    @MockitoBean
    private StringRedisTemplate stringRedisTemplate;
    @MockitoBean
    private WxMaService wxMaService;
    @MockitoBean
    private WxMaProperties wxMaProperties;

    private final List<JustAuthProperties> constructedProperties = new ArrayList<>();

    @AfterEach
    public void tearDown() {
        justAuthProperties.getType().clear();
    }

    @Test
    public void testGetAuthorizeUrl_justAuthDisabled() {
        // 準備引數
        Integer socialType = SocialTypeEnum.WECHAT_MP.getType();
        Integer userType = UserTypeEnum.ADMIN.getValue();
        String redirectUri = "https://example.invalid";
        // mock 關閉 JustAuth 後，可選的請求工廠未注入
        ReflectUtil.setFieldValue(socialClientService, "authRequestFactory", null);
        try {
            // 呼叫、斷言
            assertServiceException(() -> socialClientService.getAuthorizeUrl(socialType, userType, redirectUri),
                    SOCIAL_USER_AUTH_FAILURE, "社交登入未啟用");
        } finally {
            ReflectUtil.setFieldValue(socialClientService, "authRequestFactory", authRequestFactory);
        }
    }

    @Test
    public void testGetAuthorizeUrl_sameRedirectUriForAccessToken() {
        // 使用真實的 SDK Request 在本地構造授權地址和換取權杖地址，不請求社交平台，不代表真實平台授權透過
        for (SocialTypeEnum socialType : Arrays.asList(SocialTypeEnum.QQ, SocialTypeEnum.WEIBO)) {
            // 準備引數：沒有全域性配置，只有啟用的會員社交應用
            Integer userType = UserTypeEnum.MEMBER.getValue();
            insertClient(socialType.getType(), userType, CommonStatusEnum.ENABLE.getStatus());

            // 呼叫
            String authorizeUrl = socialClientService.getAuthorizeUrl(socialType.getType(), userType, REDIRECT_URI);
            AuthRequest authRequest = socialClientService.buildAuthRequest(socialType.getType(), userType, REDIRECT_URI);
            String accessTokenUrl = (String) ReflectUtil.invoke(authRequest, "accessTokenUrl", "C1");

            // 斷言：授權地址和換取權杖地址的 redirect_uri 都是本次回撥地址，憑據來自社交應用
            assertEquals(REDIRECT_URI, getQueryParam(authorizeUrl, "redirect_uri"), socialType.name());
            assertEquals(REDIRECT_URI, getQueryParam(accessTokenUrl, "redirect_uri"), socialType.name());
            assertEquals("db-id", getQueryParam(authorizeUrl, "client_id"), socialType.name());
            assertNotNull(getQueryParam(authorizeUrl, "state"), socialType.name());
        }
    }

    @Test
    public void testAuthSocialUser_success() {
        // 準備引數
        Integer socialType = SocialTypeEnum.WECHAT_MP.getType();
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        String code = randomString();
        String state = randomString();
        putDefaultConfig("WECHAT_MP");
        // mock 方法（AuthResponse）
        AuthRequest authRequest = mock(AuthRequest.class);
        AuthUser authUser = randomPojo(AuthUser.class);
        when(authRequest.login(argThat(authCallback -> {
            assertEquals(code, authCallback.getCode());
            assertEquals(state, authCallback.getState());
            return true;
        }))).thenReturn(new AuthResponse<>(2000, null, authUser));

        try (MockedConstruction<AuthRequestFactory> ignored = mockAuthRequest(authRequest)) {
            // 呼叫
            AuthUser result = socialClientService.getAuthUser(socialType, userType, code, state, null);
            // 斷言
            assertSame(authUser, result);
        }
    }

    @Test
    public void testAuthSocialUser_fail() {
        // 準備引數
        Integer socialType = SocialTypeEnum.WECHAT_MP.getType();
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        putDefaultConfig("WECHAT_MP");
        // mock 方法（AuthResponse）
        AuthRequest authRequest = mock(AuthRequest.class);
        when(authRequest.login(any())).thenReturn(new AuthResponse<>(0, "模擬失敗", null));

        try (MockedConstruction<AuthRequestFactory> ignored = mockAuthRequest(authRequest)) {
            // 呼叫並斷言
            assertServiceException(
                    () -> socialClientService.getAuthUser(socialType, userType, randomString(), randomString(), null),
                    SOCIAL_USER_AUTH_FAILURE, "模擬失敗");
        }
    }

    @Test
    public void testAuthSocialUser_uuidBlank() {
        // 準備引數
        Integer socialType = SocialTypeEnum.DINGTALK.getType();
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        putDefaultConfig("DINGTALK_V2");
        for (String uuid : new String[]{null, " "}) {
            // mock 方法（AuthResponse）：取得使用者資訊失敗時，JustAuth 仍然返回成功，但 uuid 為空
            AuthRequest authRequest = mock(AuthRequest.class);
            when(authRequest.login(any())).thenReturn(new AuthResponse<>(2000, null,
                    randomPojo(AuthUser.class, o -> o.setUuid(uuid))));

            try (MockedConstruction<AuthRequestFactory> ignored = mockAuthRequest(authRequest)) {
                // 呼叫並斷言
                assertServiceException(
                        () -> socialClientService.getAuthUser(socialType, userType, randomString(), randomString(), null),
                        SOCIAL_USER_AUTH_FAILURE, "未取得到使用者標識");
            }
        }
    }

    @Test
    public void testGetAuthUser_redirectUri() {
        // 準備引數：微博只有啟用的社交應用，換取權杖時傳入發起授權時的回撥地址
        Integer socialType = SocialTypeEnum.WEIBO.getType();
        Integer userType = UserTypeEnum.MEMBER.getValue();
        insertClient(socialType, userType, CommonStatusEnum.ENABLE.getStatus());
        AuthRequest authRequest = mock(AuthRequest.class);
        AuthUser authUser = randomPojo(AuthUser.class);
        when(authRequest.login(any())).thenReturn(new AuthResponse<>(2000, null, authUser));

        try (MockedConstruction<AuthRequestFactory> ignored = mockAuthRequest(authRequest)) {
            // 呼叫
            AuthUser result = socialClientService.getAuthUser(socialType, userType, "C1", "S1", REDIRECT_URI);
            // 斷言：按本次合併後的配置構造，回撥地址為傳入的值
            assertSame(authUser, result);
            AuthConfig config = constructedProperties.get(0).getType().get("WEIBO");
            assertEquals("db-id", config.getClientId());
            assertEquals(REDIRECT_URI, config.getRedirectUri());
        }
    }

    @Test
    public void testBuildAuthRequest_globalConfig() {
        // 準備引數：QQ 只有全域性配置，沒有社交應用
        Integer socialType = SocialTypeEnum.QQ.getType();
        Integer userType = UserTypeEnum.MEMBER.getValue();
        AuthConfig defaultConfig = putDefaultConfig("QQ");

        // 呼叫：未傳回撥地址時使用全域性回撥地址；傳入時使用本次回撥地址
        String globalUrl = socialClientService.buildAuthRequest(socialType, userType, null).authorize("S1");
        String requestUrl = socialClientService.buildAuthRequest(socialType, userType, REDIRECT_URI).authorize("S2");
        // 斷言：使用全域性憑據，不修改共享的全域性配置
        assertEquals("global-id", getQueryParam(globalUrl, "client_id"));
        assertEquals("https://global.test/callback", getQueryParam(globalUrl, "redirect_uri"));
        assertEquals(REDIRECT_URI, getQueryParam(requestUrl, "redirect_uri"));
        assertEquals("https://global.test/callback", defaultConfig.getRedirectUri());
        assertSame(defaultConfig, justAuthProperties.getType().get("QQ"));
        assertEquals(1, justAuthProperties.getType().size());
    }

    @Test
    public void testBuildAuthRequest_clientDisable() {
        // 準備引數：社交應用未啟用，回落全域性配置
        Integer socialType = SocialTypeEnum.QQ.getType();
        Integer userType = UserTypeEnum.MEMBER.getValue();
        putDefaultConfig("QQ");
        insertClient(socialType, userType, CommonStatusEnum.DISABLE.getStatus());

        // 呼叫
        String url = socialClientService.buildAuthRequest(socialType, userType, REDIRECT_URI).authorize("S1");
        // 斷言
        assertEquals("global-id", getQueryParam(url, "client_id"));
    }

    @Test
    public void testBuildAuthRequest_clientEnable() {
        // 準備引數：啟用的社交應用覆蓋全域性配置的金鑰
        Integer socialType = SocialTypeEnum.QQ.getType();
        Integer userType = UserTypeEnum.MEMBER.getValue();
        AuthConfig defaultConfig = putDefaultConfig("QQ");
        insertClient(socialType, userType, CommonStatusEnum.ENABLE.getStatus());

        // 呼叫
        String url = socialClientService.buildAuthRequest(socialType, userType, REDIRECT_URI).authorize("S1");
        // 斷言：覆蓋副本，不修改共享的全域性配置
        assertEquals("db-id", getQueryParam(url, "client_id"));
        assertEquals("global-id", defaultConfig.getClientId());
        assertEquals("global-secret", defaultConfig.getClientSecret());
        assertNull(defaultConfig.getAgentId());
    }

    @Test
    public void testBuildAuthRequest_miniProgram() {
        // 準備引數：微信小程式沒有回撥地址
        Integer socialType = SocialTypeEnum.WECHAT_MINI_PROGRAM.getType();
        AuthConfig defaultConfig = AuthConfig.builder().clientId("wx-id").clientSecret("wx-secret").build();
        justAuthProperties.getType().put("WECHAT_MINI_PROGRAM", defaultConfig);

        // 呼叫
        AuthRequest authRequest = socialClientService.buildAuthRequest(socialType, UserTypeEnum.MEMBER.getValue(), null);
        // 斷言：仍按小程式構造；不驗證回撥地址的設定只作用於本次副本
        assertInstanceOf(AuthWechatMiniProgramRequest.class, authRequest);
        assertFalse(defaultConfig.isIgnoreCheckRedirectUri());
    }

    @Test
    public void testBuildAuthRequest_notConfigured() {
        // 準備引數：沒有全域性配置，社交應用未啟用
        Integer socialType = SocialTypeEnum.WEIBO.getType();
        Integer userType = UserTypeEnum.MEMBER.getValue();
        insertClient(socialType, userType, CommonStatusEnum.DISABLE.getStatus());

        // 呼叫並斷言：業務錯誤，不構造 AuthRequest
        assertServiceException(() -> socialClientService.buildAuthRequest(socialType, userType, null),
                SOCIAL_USER_AUTH_FAILURE, "社交平台未配置");
    }

    @Test
    public void testBuildAuthRequest_illegalRedirectUri() {
        // 使用真實的 SDK Request 在本地構造，不請求社交平台
        // 準備引數：QQ 只有啟用的會員社交應用
        Integer userType = UserTypeEnum.MEMBER.getValue();
        Integer qq = SocialTypeEnum.QQ.getType();
        insertClient(qq, userType, CommonStatusEnum.ENABLE.getStatus());

        // 呼叫並斷言：回撥地址為空或不是 HTTP 地址時，SDK 構造失敗按授權失敗返回，不作為系統異常
        for (String redirectUri : Arrays.asList("", "javascript:alert(1)")) {
            assertAuthFailure(() -> socialClientService.getAuthorizeUrl(qq, userType, redirectUri));
            assertAuthFailure(() -> socialClientService.getAuthUser(qq, userType, "C1", "S1", redirectUri));
        }
        // 呼叫並斷言：正常回撥地址不受影響
        assertEquals(REDIRECT_URI, getQueryParam(socialClientService.getAuthorizeUrl(qq, userType, REDIRECT_URI),
                "redirect_uri"));
    }

    private static void assertAuthFailure(Runnable runnable) {
        ServiceException exception = assertThrows(ServiceException.class, runnable::run);
        assertEquals(SOCIAL_USER_AUTH_FAILURE.getCode(), exception.getCode());
    }

    @Test
    public void testJustAuthDisabled() {
        // 準備引數：未開啟 JustAuth 時沒有 AuthRequestFactory
        Object factory = ReflectUtil.getFieldValue(socialClientService, "authRequestFactory");
        ReflectUtil.setFieldValue(socialClientService, "authRequestFactory", null);
        try {
            // 呼叫並斷言
            assertTrue(socialClientService.getAvailableSocialTypeList(UserTypeEnum.MEMBER.getValue()).isEmpty());
            assertServiceException(() -> socialClientService.buildAuthRequest(SocialTypeEnum.QQ.getType(),
                    UserTypeEnum.MEMBER.getValue(), null), SOCIAL_USER_AUTH_FAILURE, "社交登入未啟用");
        } finally {
            ReflectUtil.setFieldValue(socialClientService, "authRequestFactory", factory);
        }
    }

    @Test
    public void testGetAvailableSocialTypeList() {
        // 準備引數
        Integer userType = UserTypeEnum.MEMBER.getValue();
        // 公眾號：全域性配置完整
        putDefaultConfig("WECHAT_MP");
        // 企業微信：全域性配置缺少 agentId
        putDefaultConfig("WECHAT_ENTERPRISE");
        // QQ：只有啟用的社交應用
        insertClient(SocialTypeEnum.QQ.getType(), userType, CommonStatusEnum.ENABLE.getStatus());
        // 微博：社交應用未啟用，且沒有全域性配置
        insertClient(SocialTypeEnum.WEIBO.getType(), userType, CommonStatusEnum.DISABLE.getStatus());
        // 開放平台：只為管理員啟用
        insertClient(SocialTypeEnum.WECHAT_OPEN.getType(), UserTypeEnum.ADMIN.getValue(), CommonStatusEnum.ENABLE.getStatus());
        // 支付寶小程式：啟用的社交應用缺少公鑰
        socialClientMapper.insert(insertClient(SocialTypeEnum.ALIPAY_MINI_PROGRAM.getType(), userType,
                CommonStatusEnum.ENABLE.getStatus(), false));

        // 呼叫
        List<Integer> socialTypes = socialClientService.getAvailableSocialTypeList(userType);
        // 斷言：按平台定義順序返回配置完整的平台
        assertEquals(Arrays.asList(SocialTypeEnum.WECHAT_MP.getType(), SocialTypeEnum.QQ.getType()), socialTypes);
        verify(authRequestFactory, never()).get(anyString());
    }

    private AuthConfig putDefaultConfig(String source) {
        AuthConfig config = AuthConfig.builder().clientId("global-id").clientSecret("global-secret")
                .redirectUri("https://global.test/callback").build();
        justAuthProperties.getType().put(source, config);
        return config;
    }

    /**
     * 攔截 Service 按本次配置構造的 AuthRequestFactory，返回指定的 AuthRequest，並記錄構造時傳入的配置
     */
    private MockedConstruction<AuthRequestFactory> mockAuthRequest(AuthRequest authRequest) {
        constructedProperties.clear();
        return mockConstruction(AuthRequestFactory.class, (factory, context) -> {
            constructedProperties.add((JustAuthProperties) context.arguments().get(0));
            when(factory.get(anyString())).thenReturn(authRequest);
        });
    }

    private static String getQueryParam(String url, String name) {
        CharSequence value = UrlBuilder.of(url, StandardCharsets.UTF_8).getQuery().get(name);
        return value == null ? null : value.toString();
    }

    private void insertClient(Integer socialType, Integer userType, Integer status) {
        socialClientMapper.insert(insertClient(socialType, userType, status, true));
    }

    private static SocialClientDO insertClient(Integer socialType, Integer userType, Integer status, boolean publicKey) {
        return randomPojo(SocialClientDO.class, o -> o.setId(null).setSocialType(socialType).setUserType(userType)
                .setStatus(status).setClientId("db-id").setClientSecret("db-secret").setAgentId("1001")
                .setPublicKey(publicKey ? "db-public-key" : ""));
    }

    // =================== 微信公眾號獨有 ===================

    @Test
    public void testCreateWxMpJsapiSignature() throws WxErrorException {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        String url = randomString();
        // mock 方法
        WxJsapiSignature signature = randomPojo(WxJsapiSignature.class);
        when(wxMpService.createJsapiSignature(eq(url))).thenReturn(signature);

        // 呼叫
        WxJsapiSignature result = socialClientService.createWxMpJsapiSignature(userType, url);
        // 斷言
        assertSame(signature, result);
    }

    @Test
    public void testGetWxMpService_clientNull() {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        // mock 方法

        // 呼叫
        WxMpService result = socialClientService.getWxMpService(userType);
        // 斷言
        assertSame(wxMpService, result);
    }

    @Test
    public void testGetWxMpService_clientDisable() {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        // mock 資料
        SocialClientDO client = randomPojo(SocialClientDO.class, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())
                .setUserType(userType).setSocialType(SocialTypeEnum.WECHAT_MP.getType()));
        socialClientMapper.insert(client);

        // 呼叫
        WxMpService result = socialClientService.getWxMpService(userType);
        // 斷言
        assertSame(wxMpService, result);
    }

    @Test
    public void testGetWxMpService_clientEnable() {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        // mock 資料
        SocialClientDO client = randomPojo(SocialClientDO.class, o -> o.setStatus(CommonStatusEnum.ENABLE.getStatus())
                .setUserType(userType).setSocialType(SocialTypeEnum.WECHAT_MP.getType()));
        socialClientMapper.insert(client);
        // mock 方法
        WxMpProperties.ConfigStorage configStorage = mock(WxMpProperties.ConfigStorage.class);
        when(wxMpProperties.getConfigStorage()).thenReturn(configStorage);

        // 呼叫
        WxMpService result = socialClientService.getWxMpService(userType);
        // 斷言
        assertNotSame(wxMpService, result);
        assertEquals(client.getClientId(), result.getWxMpConfigStorage().getAppId());
        assertEquals(client.getClientSecret(), result.getWxMpConfigStorage().getSecret());
    }

    // =================== 微信小程式獨有 ===================

    @Test
    public void testGetWxMaPhoneNumberInfo_success() throws WxErrorException {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        String phoneCode = randomString();
        // mock 方法
        WxMaUserService userService = mock(WxMaUserService.class);
        when(wxMaService.getUserService()).thenReturn(userService);
        WxMaPhoneNumberInfo phoneNumber = randomPojo(WxMaPhoneNumberInfo.class);
        when(userService.getPhoneNumber(eq(phoneCode))).thenReturn(phoneNumber);

        // 呼叫
        WxMaPhoneNumberInfo result = socialClientService.getWxMaPhoneNumberInfo(userType, phoneCode);
        // 斷言
        assertSame(phoneNumber, result);
    }

    @Test
    public void testGetWxMaPhoneNumberInfo_exception() throws WxErrorException {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        String phoneCode = randomString();
        // mock 方法
        WxMaUserService userService = mock(WxMaUserService.class);
        when(wxMaService.getUserService()).thenReturn(userService);
        WxErrorException wxErrorException = new WxErrorException(new NullPointerException());
        when(userService.getPhoneNumber(eq(phoneCode))).thenThrow(wxErrorException);

        // 呼叫並斷言異常
        assertServiceException(() -> socialClientService.getWxMaPhoneNumberInfo(userType, phoneCode),
                SOCIAL_CLIENT_WEIXIN_MINI_APP_PHONE_CODE_ERROR);
    }

    @Test
    public void testGetWxMaService_clientNull() {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        // mock 方法

        // 呼叫
        WxMaService result = socialClientService.getWxMaService(userType);
        // 斷言
        assertSame(wxMaService, result);
    }

    @Test
    public void testGetWxMaService_clientDisable() {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        // mock 資料
        SocialClientDO client = randomPojo(SocialClientDO.class, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())
                .setUserType(userType).setSocialType(SocialTypeEnum.WECHAT_MINI_PROGRAM.getType()));
        socialClientMapper.insert(client);

        // 呼叫
        WxMaService result = socialClientService.getWxMaService(userType);
        // 斷言
        assertSame(wxMaService, result);
    }

    @Test
    public void testGetWxMaService_clientEnable() {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        // mock 資料
        SocialClientDO client = randomPojo(SocialClientDO.class, o -> o.setStatus(CommonStatusEnum.ENABLE.getStatus())
                .setUserType(userType).setSocialType(SocialTypeEnum.WECHAT_MINI_PROGRAM.getType()));
        socialClientMapper.insert(client);
        // mock 方法
        WxMaProperties.ConfigStorage configStorage = mock(WxMaProperties.ConfigStorage.class);
        when(wxMaProperties.getConfigStorage()).thenReturn(configStorage);

        // 呼叫
        WxMaService result = socialClientService.getWxMaService(userType);
        // 斷言
        assertNotSame(wxMaService, result);
        assertEquals(client.getClientId(), result.getWxMaConfig().getAppid());
        assertEquals(client.getClientSecret(), result.getWxMaConfig().getSecret());
    }

    // =================== 客戶端管理 ===================

    @Test
    public void testCreateSocialClient_success() {
        // 準備引數
        SocialClientSaveReqVO reqVO = randomPojo(SocialClientSaveReqVO.class,
                o -> o.setSocialType(randomEle(SocialTypeEnum.values()).getType())
                        .setUserType(randomEle(UserTypeEnum.values()).getValue())
                        .setStatus(randomCommonStatus()))
                .setId(null); // 防止 id 被賦值

        // 呼叫
        Long socialClientId = socialClientService.createSocialClient(reqVO);
        // 斷言
        assertNotNull(socialClientId);
        // 驗證記錄的屬性是否正確
        SocialClientDO socialClient = socialClientMapper.selectById(socialClientId);
        assertPojoEquals(reqVO, socialClient, "id");
    }

    @Test
    public void testUpdateSocialClient_success() {
        // mock 資料
        SocialClientDO dbSocialClient = randomPojo(SocialClientDO.class);
        socialClientMapper.insert(dbSocialClient);// @Sql: 先插入出一條存在的資料
        // 準備引數
        SocialClientSaveReqVO reqVO = randomPojo(SocialClientSaveReqVO.class, o -> {
            o.setId(dbSocialClient.getId()); // 設定更新的 ID
            o.setSocialType(randomEle(SocialTypeEnum.values()).getType())
                    .setUserType(randomEle(UserTypeEnum.values()).getValue())
                    .setStatus(randomCommonStatus());
        });

        // 呼叫
        socialClientService.updateSocialClient(reqVO);
        // 驗證是否更新正確
        SocialClientDO socialClient = socialClientMapper.selectById(reqVO.getId()); // 取得最新的
        assertPojoEquals(reqVO, socialClient);
    }

    @Test
    public void testUpdateSocialClient_notExists() {
        // 準備引數
        SocialClientSaveReqVO reqVO = randomPojo(SocialClientSaveReqVO.class);

        // 呼叫, 並斷言異常
        assertServiceException(() -> socialClientService.updateSocialClient(reqVO), SOCIAL_CLIENT_NOT_EXISTS);
    }

    @Test
    public void testDeleteSocialClient_success() {
        // mock 資料
        SocialClientDO dbSocialClient = randomPojo(SocialClientDO.class);
        socialClientMapper.insert(dbSocialClient);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbSocialClient.getId();

        // 呼叫
        socialClientService.deleteSocialClient(id);
        // 驗證資料不存在了
        assertNull(socialClientMapper.selectById(id));
    }

    @Test
    public void testDeleteSocialClient_notExists() {
        // 準備引數
        Long id = randomLongId();

        // 呼叫, 並斷言異常
        assertServiceException(() -> socialClientService.deleteSocialClient(id), SOCIAL_CLIENT_NOT_EXISTS);
    }

    @Test
    public void testGetSocialClient() {
        // mock 資料
        SocialClientDO dbSocialClient = randomPojo(SocialClientDO.class);
        socialClientMapper.insert(dbSocialClient);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbSocialClient.getId();

        // 呼叫
        SocialClientDO socialClient = socialClientService.getSocialClient(id);
        // 驗證資料正確
        assertPojoEquals(dbSocialClient, socialClient);
    }

    @Test
    public void testGetSocialClientPage() {
        // 準備引數
        SocialClientPageReqVO reqVO = new SocialClientPageReqVO();
        reqVO.setName("芋");
        reqVO.setSocialType(SocialTypeEnum.GITEE.getType());
        reqVO.setUserType(UserTypeEnum.ADMIN.getValue());
        reqVO.setClientId("yu");
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        // mock 資料
        SocialClientDO dbSocialClient = randomPojo(SocialClientDO.class, o -> { // 等會查詢到
            o.setName("芋頭");
            o.setSocialType(SocialTypeEnum.GITEE.getType());
            o.setUserType(UserTypeEnum.ADMIN.getValue());
            o.setClientId("yudao");
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
        });
        socialClientMapper.insert(dbSocialClient);
        // 測試 name 不匹配
        socialClientMapper.insert(cloneIgnoreId(dbSocialClient, o -> o.setName(randomString())));
        // 測試 socialType 不匹配
        socialClientMapper.insert(cloneIgnoreId(dbSocialClient, o -> o.setSocialType(SocialTypeEnum.DINGTALK.getType())));
        // 測試 userType 不匹配
        socialClientMapper.insert(cloneIgnoreId(dbSocialClient, o -> o.setUserType(UserTypeEnum.MEMBER.getValue())));
        // 測試 clientId 不匹配
        socialClientMapper.insert(cloneIgnoreId(dbSocialClient, o -> o.setClientId("dao")));
        // 測試 status 不匹配
        socialClientMapper.insert(cloneIgnoreId(dbSocialClient, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())));

        // 呼叫
        PageResult<SocialClientDO> pageResult = socialClientService.getSocialClientPage(reqVO);
        // 斷言
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertPojoEquals(dbSocialClient, pageResult.getList().get(0));
    }

    // =================== 微信小程式訂單發貨 ===================

    @BeforeAll
    public static void setUpUploadShippingBackoff() {
        // 測試場景下把退避陣列的每一項改為 1ms，避免拖慢用例（陣列引用是 final 但元素可改）
        long[] backoff = (long[]) ReflectUtil.getFieldValue(SocialClientServiceImpl.class,
                "UPLOAD_SHIPPING_INFO_RETRY_BACKOFF_MILLIS");
        for (int i = 0; i < backoff.length; i++) {
            backoff[i] = 1L;
        }
    }

    @Test
    public void testUploadWxaOrderShippingInfo_success() throws WxErrorException {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        SocialWxaOrderUploadShippingInfoReqDTO reqDTO = randomUploadShippingReqDTO();
        // mock 方法：首次呼叫就成功
        WxMaOrderShippingService shippingService = mockWxMaOrderShippingService();
        when(shippingService.upload(any(WxMaOrderShippingInfoUploadRequest.class)))
                .thenReturn(new WxMaOrderShippingInfoBaseResponse());

        // 呼叫
        socialClientService.uploadWxaOrderShippingInfo(userType, reqDTO);
        // 斷言：僅呼叫 1 次，無重試
        verify(shippingService, times(1)).upload(any(WxMaOrderShippingInfoUploadRequest.class));
    }

    @Test
    public void testUploadWxaOrderShippingInfo_retryThenSuccess() throws WxErrorException {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        SocialWxaOrderUploadShippingInfoReqDTO reqDTO = randomUploadShippingReqDTO();
        // mock 方法：首次拋 10060001，第二次成功
        WxMaOrderShippingService shippingService = mockWxMaOrderShippingService();
        when(shippingService.upload(any(WxMaOrderShippingInfoUploadRequest.class)))
                .thenThrow(buildWxErrorException(10060001))
                .thenReturn(new WxMaOrderShippingInfoBaseResponse());

        // 呼叫
        socialClientService.uploadWxaOrderShippingInfo(userType, reqDTO);
        // 斷言：上傳呼叫了 2 次，觸發了 1 次重試
        verify(shippingService, times(2)).upload(any(WxMaOrderShippingInfoUploadRequest.class));
    }

    @Test
    public void testUploadWxaOrderShippingInfo_retryExhausted() throws WxErrorException {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        SocialWxaOrderUploadShippingInfoReqDTO reqDTO = randomUploadShippingReqDTO();
        // mock 方法：始終拋 10060001
        WxMaOrderShippingService shippingService = mockWxMaOrderShippingService();
        when(shippingService.upload(any(WxMaOrderShippingInfoUploadRequest.class)))
                .thenThrow(buildWxErrorException(10060001));

        // 呼叫並斷言：重試用盡拋業務異常
        assertServiceException(() -> socialClientService.uploadWxaOrderShippingInfo(userType, reqDTO),
                SOCIAL_CLIENT_WEIXIN_MINI_APP_ORDER_UPLOAD_SHIPPING_INFO_ERROR);
        // 斷言：共 4 次嘗試（1 次首發 + 3 次重試）
        verify(shippingService, times(4)).upload(any(WxMaOrderShippingInfoUploadRequest.class));
    }

    @Test
    public void testUploadWxaOrderShippingInfo_otherErrorNoRetry() throws WxErrorException {
        // 準備引數
        Integer userType = randomPojo(UserTypeEnum.class).getValue();
        SocialWxaOrderUploadShippingInfoReqDTO reqDTO = randomUploadShippingReqDTO();
        // mock 方法：拋非 10060001 錯誤（如 access_token 失效）
        WxMaOrderShippingService shippingService = mockWxMaOrderShippingService();
        when(shippingService.upload(any(WxMaOrderShippingInfoUploadRequest.class)))
                .thenThrow(buildWxErrorException(40001));

        // 呼叫並斷言：立即拋業務異常，無重試
        assertServiceException(() -> socialClientService.uploadWxaOrderShippingInfo(userType, reqDTO),
                SOCIAL_CLIENT_WEIXIN_MINI_APP_ORDER_UPLOAD_SHIPPING_INFO_ERROR);
        verify(shippingService, times(1)).upload(any(WxMaOrderShippingInfoUploadRequest.class));
    }

    /** 構造一個發貨上傳請求 */
    private SocialWxaOrderUploadShippingInfoReqDTO randomUploadShippingReqDTO() {
        return randomPojo(SocialWxaOrderUploadShippingInfoReqDTO.class,
                o -> o.setLogisticsType(SocialWxaOrderUploadShippingInfoReqDTO.LOGISTICS_TYPE_EXPRESS));
    }

    /** mock 出 wxMaService.getWxMaOrderShippingService() 的返回值並返回該 mock */
    private WxMaOrderShippingService mockWxMaOrderShippingService() {
        WxMaOrderShippingService shippingService = mock(WxMaOrderShippingService.class);
        when(wxMaService.getWxMaOrderShippingService()).thenReturn(shippingService);
        return shippingService;
    }

    /** 構造指定 errorCode 的 WxErrorException */
    private WxErrorException buildWxErrorException(int errorCode) {
        return new WxErrorException(WxError.builder().errorCode(errorCode).errorMsg("mock error").build());
    }

    @Configuration(proxyBeanMethods = false)
    public static class JustAuthTestConfiguration {

        @Bean
        public JustAuthProperties justAuthProperties() {
            JustAuthProperties properties = new JustAuthProperties();
            properties.setType(new HashMap<>());
            return properties;
        }

        @Bean
        public AuthStateCache authStateCache() {
            return AuthDefaultStateCache.INSTANCE;
        }

    }

}
