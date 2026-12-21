package cn.iocoder.yudao.module.system.service.social;

import cn.binarywang.wx.miniapp.api.WxMaService;
import cn.binarywang.wx.miniapp.api.WxMaSubscribeService;
import cn.binarywang.wx.miniapp.api.impl.WxMaServiceImpl;
import cn.binarywang.wx.miniapp.bean.WxMaPhoneNumberInfo;
import cn.binarywang.wx.miniapp.bean.WxMaSubscribeMessage;
import cn.binarywang.wx.miniapp.bean.shop.request.shipping.*;
import cn.binarywang.wx.miniapp.bean.shop.response.WxMaOrderShippingInfoBaseResponse;
import cn.binarywang.wx.miniapp.config.impl.WxMaRedisBetterConfigImpl;
import cn.binarywang.wx.miniapp.constant.WxMaConstants;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.DesensitizedUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.cache.CacheUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.system.api.social.dto.SocialWxQrcodeReqDTO;
import cn.iocoder.yudao.module.system.api.social.dto.SocialWxaOrderNotifyConfirmReceiveReqDTO;
import cn.iocoder.yudao.module.system.api.social.dto.SocialWxaOrderUploadShippingInfoReqDTO;
import cn.iocoder.yudao.module.system.api.social.dto.SocialWxaSubscribeMessageSendReqDTO;
import cn.iocoder.yudao.module.system.controller.admin.social.vo.client.SocialClientPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.social.vo.client.SocialClientSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.social.SocialClientDO;
import cn.iocoder.yudao.module.system.dal.mysql.social.SocialClientMapper;
import cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import cn.iocoder.yudao.module.system.framework.justauth.core.AuthRequestFactory;
import com.binarywang.spring.starter.wxjava.miniapp.properties.WxMaProperties;
import com.binarywang.spring.starter.wxjava.mp.properties.WxMpProperties;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import com.xkcoding.justauth.autoconfigure.JustAuthProperties;
import jakarta.annotation.Resource;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import me.chanjar.weixin.common.bean.WxJsapiSignature;
import me.chanjar.weixin.common.bean.subscribemsg.TemplateInfo;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.common.redis.RedisTemplateWxRedisOps;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.api.impl.WxMpServiceImpl;
import me.chanjar.weixin.mp.config.impl.WxMpRedisConfigImpl;
import me.zhyd.oauth.cache.AuthStateCache;
import me.zhyd.oauth.config.AuthConfig;
import me.zhyd.oauth.exception.AuthException;
import me.zhyd.oauth.model.AuthCallback;
import me.zhyd.oauth.model.AuthResponse;
import me.zhyd.oauth.model.AuthUser;
import me.zhyd.oauth.request.AuthAlipayRequest;
import me.zhyd.oauth.request.AuthRequest;
import me.zhyd.oauth.utils.AuthStateUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertMap;
import static cn.iocoder.yudao.framework.common.util.collection.MapUtils.findAndThen;
import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.UTC_MS_WITH_XXX_OFFSET_FORMATTER;
import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.toEpochSecond;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;
import static java.util.Collections.singletonList;

/**
 * 社交應用 Service 實現類
 *
 * @author 芋道原始碼
 */
@Service
@Slf4j
public class SocialClientServiceImpl implements SocialClientService {

    /**
     * 小程式碼要開啟的小程式版本
     *
     * 1. release：正式版
     * 2. trial：體驗版
     * 3. developer：開發版
     */
    @Value("${yudao.wxa-code.env-version:release}")
    public String envVersion;
    /**
     * 訂閱訊息跳轉小程式型別
     *
     * 1. developer：開發版
     * 2. trial：體驗版
     * 3. formal：正式版
     */
    @Value("${yudao.wxa-subscribe-message.miniprogram-state:formal}")
    public String miniprogramState;

    /**
     * 上傳發貨資訊重試間隔（毫秒），陣列長度即重試次數；總等待最壞 1 + 2 + 4 = 7 秒，覆蓋微信支付回撥的常見延遲
     */
    private static final long[] UPLOAD_SHIPPING_INFO_RETRY_BACKOFF_MILLIS = {1000, 2000, 4000};
    /**
     * 微信錯誤碼：支付單不存在
     */
    private static final int WX_ERR_CODE_PAY_ORDER_NOT_EXIST = 10060001;

    @SuppressWarnings("SpringJavaAutowiredFieldsWarningInspection")
    @Autowired(required = false) // 由於 justauth.enable 配置項，可以關閉 AuthRequestFactory 的功能，所以這裡只能不強制注入
    private AuthRequestFactory authRequestFactory;

    @Resource
    private WxMpService wxMpService;
    @Resource
    private WxMpProperties wxMpProperties;
    @Resource
    private StringRedisTemplate stringRedisTemplate; // WxMpService 需要使用到，所以在 Service 注入了它
    /**
     * 快取 WxMpService 物件
     *
     * key：使用微信公眾號的 appId + secret 拼接，即 {@link SocialClientDO} 的 clientId 和 clientSecret 屬性。
     * 為什麼 key 使用這種格式？因為 {@link SocialClientDO} 在管理後臺可以變更，透過這個 key 儲存它的單例。
     *
     * 為什麼要做 WxMpService 快取？因為 WxMpService 構建成本比較大，所以儘量保證它是單例。
     */
    private final LoadingCache<String, WxMpService> wxMpServiceCache = CacheUtils.buildAsyncReloadingCache(
            Duration.ofSeconds(10L),
            new CacheLoader<String, WxMpService>() {

                @Override
                public WxMpService load(String key) {
                    String[] keys = key.split(":");
                    return buildWxMpService(keys[0], keys[1]);
                }

            });

    @Resource
    private WxMaService wxMaService;
    @Resource
    private WxMaProperties wxMaProperties;
    /**
     * 快取 WxMaService 物件
     *
     * 說明同 {@link #wxMpServiceCache} 變數
     */
    private final LoadingCache<String, WxMaService> wxMaServiceCache = CacheUtils.buildAsyncReloadingCache(
            Duration.ofSeconds(10L),
            new CacheLoader<String, WxMaService>() {

                @Override
                public WxMaService load(String key) {
                    String[] keys = key.split(":");
                    return buildWxMaService(keys[0], keys[1]);
                }

            });

    @Resource
    private SocialClientMapper socialClientMapper;

    /**
     * JustAuth 全域性配置；配置類不受 justauth.enabled 控制，始終存在。按請求合併配置時只讀取，不修改
     */
    @Resource
    private JustAuthProperties justAuthProperties;
    @Resource
    private AuthStateCache authStateCache;

    @Override
    public String getAuthorizeUrl(Integer socialType, Integer userType, String redirectUri) {
        // 獲得對應的 AuthRequest 實現：構造時即使用本次回撥地址，換取令牌時需傳入同一個
        AuthRequest authRequest = buildAuthRequest(socialType, userType, redirectUri);
        // 生成跳轉地址
        return authRequest.authorize(AuthStateUtils.createState());
    }

    @Override
    public AuthUser getAuthUser(Integer socialType, Integer userType, String code, String state, String redirectUri) {
        // 構建請求：網頁授權傳入發起授權時的回撥地址，換取令牌時使用同一個
        AuthRequest authRequest = buildAuthRequest(socialType, userType, redirectUri);
        AuthCallback authCallback = AuthCallback.builder().code(code).auth_code(code).state(state).build();
        // 執行請求
        AuthResponse<?> authResponse = authRequest.login(authCallback);
        // 日誌不記錄授權碼和令牌
        log.info("[getAuthUser][請求社交平臺 type({}) state({}) code({}) msg({})]", socialType, state,
                authResponse.getCode(), authResponse.getMsg());
        if (!authResponse.ok()) {
            throw exception(SOCIAL_USER_AUTH_FAILURE, authResponse.getMsg());
        }
        // 部分平臺獲取使用者資訊失敗時，仍然返回成功，但沒有使用者標識。例如說，釘釘新版登入缺少許可權時，介面返回 403，但 JustAuth 不校驗
        AuthUser authUser = (AuthUser) authResponse.getData();
        if (authUser == null || StrUtil.isBlank(authUser.getUuid())) {
            throw exception(SOCIAL_USER_AUTH_FAILURE, "未獲取到使用者標識");
        }
        return authUser;
    }

    @Override
    public List<Integer> getAvailableSocialTypeList(Integer userType) {
        // 未開啟 JustAuth 時，沒有可用的社交平臺
        if (authRequestFactory == null) {
            return Collections.emptyList();
        }
        // 1. 一次查詢該使用者型別的社交應用，按社交平臺型別分組
        Map<Integer, SocialClientDO> clientMap = convertMap(socialClientMapper.selectListByUserType(userType),
                SocialClientDO::getSocialType);
        // 2. 逐個平臺合併有效配置，配置完整時可發起授權
        List<Integer> socialTypes = new ArrayList<>();
        for (SocialTypeEnum socialType : SocialTypeEnum.values()) {
            SocialClientDO client = clientMap.get(socialType.getType());
            AuthConfig authConfig = buildAuthConfig(socialType, client);
            if (isAuthConfigComplete(socialType, authConfig, client)) {
                socialTypes.add(socialType.getType());
            }
        }
        return socialTypes;
    }

    /**
     * 合併社交平臺的有效授權配置
     *
     * 以配置檔案中的全域性配置為基礎並複製一份，不修改共享的全域性配置；
     * 社交應用啟用時，覆蓋 clientId、clientSecret，以及非空的 agentId；未啟用時使用全域性配置
     *
     * @param socialType 社交平臺的型別
     * @param client     該使用者型別的社交應用，可為 null
     * @return 授權配置；全域性未配置且沒有啟用的社交應用時返回 null
     */
    @VisibleForTesting
    AuthConfig buildAuthConfig(SocialTypeEnum socialType, SocialClientDO client) {
        // 1. 複製全域性配置；沒有全域性配置時，由啟用的社交應用單獨提供配置
        AuthConfig defaultConfig = justAuthProperties.getType().get(socialType.getSource());
        boolean clientEnabled = client != null && CommonStatusEnum.isEnable(client.getStatus());
        if (defaultConfig == null && !clientEnabled) {
            return null;
        }
        AuthConfig authConfig;
        if (defaultConfig == null) {
            authConfig = new AuthConfig();
        } else {
            authConfig = ReflectUtil.newInstance(defaultConfig.getClass());
            BeanUtil.copyProperties(defaultConfig, authConfig);
        }
        // 2. 啟用的社交應用覆蓋金鑰
        if (clientEnabled) {
            authConfig.setClientId(client.getClientId());
            authConfig.setClientSecret(client.getClientSecret());
            if (client.getAgentId() != null) { // 如果有 agentId 則修改 agentId
                authConfig.setAgentId(client.getAgentId());
            }
        }
        return authConfig;
    }

    /**
     * 判斷授權配置是否完整，可以用於發起授權；只校驗必填項，不請求社交平臺
     *
     * @param socialType 社交平臺的型別
     * @param authConfig 合併後的授權配置，可為 null
     * @param client     該使用者型別的社交應用，可為 null
     * @return 是否完整
     */
    @SuppressWarnings("deprecation")
    private static boolean isAuthConfigComplete(SocialTypeEnum socialType, AuthConfig authConfig,
                                                SocialClientDO client) {
        if (authConfig == null || StrUtil.hasBlank(authConfig.getClientId(), authConfig.getClientSecret())) {
            return false;
        }
        // 企業微信需要 agentId
        if (socialType == SocialTypeEnum.WECHAT_ENTERPRISE) {
            return StrUtil.isNotBlank(authConfig.getAgentId());
        }
        // 支付寶小程式需要公鑰：啟用的社交應用使用其 publicKey，否則使用全域性配置
        if (socialType == SocialTypeEnum.ALIPAY_MINI_PROGRAM) {
            boolean clientEnabled = client != null
                    && CommonStatusEnum.isEnable(client.getStatus());
            return StrUtil.isNotBlank(clientEnabled ? client.getPublicKey() : authConfig.getAlipayPublicKey());
        }
        return true;
    }

    /**
     * 構建 AuthRequest 物件，支援多租戶配置
     *
     * 先合併全域性配置和啟用的社交應用配置，再構造 AuthRequest：構造時即校驗憑據和回撥地址
     *
     * @param socialType  社交型別
     * @param userType    使用者型別
     * @param redirectUri 本次授權的回撥地址；為空時使用合併後配置中的回撥地址
     * @return AuthRequest 物件
     */
    @VisibleForTesting
    AuthRequest buildAuthRequest(Integer socialType, Integer userType, String redirectUri) {
        // 1. 合併全域性配置和啟用的社交應用配置，配置不完整時不可用
        if (authRequestFactory == null) {
            throw exception(SOCIAL_USER_AUTH_FAILURE, "社交登入未啟用");
        }
        SocialTypeEnum socialTypeEnum = SocialTypeEnum.valueOfType(socialType);
        if (socialTypeEnum == null) {
            throw exception(SOCIAL_USER_AUTH_FAILURE, "社交平臺未開啟");
        }
        SocialClientDO client = socialClientMapper.selectBySocialTypeAndUserType(socialType, userType);
        AuthConfig authConfig = buildAuthConfig(socialTypeEnum, client);
        if (!isAuthConfigComplete(socialTypeEnum, authConfig, client)) {
            throw exception(SOCIAL_USER_AUTH_FAILURE, "社交平臺未配置");
        }
        // 2. 設定本次授權的回撥地址
        if (redirectUri != null) {
            authConfig.setRedirectUri(redirectUri);
        }
        // 3. 構造 AuthRequest：構造時校驗憑據和回撥地址，例如回撥地址為空或不是 HTTP 地址，按授權失敗返回
        try {
            if (SocialTypeEnum.ALIPAY_MINI_PROGRAM == socialTypeEnum && client != null
                    && CommonStatusEnum.isEnable(client.getStatus())) {
                // 特殊：如果是支付寶的小程式，多了 publicKey 屬性，可見 AuthConfig 裡的 alipayPublicKey 欄位說明
                return new AuthAlipayRequest(authConfig, client.getPublicKey());
            }
            // 其它平臺：複製一份全域性配置，只把本次合併後的授權配置放入，再按原有方式構造；不修改共享的全域性配置
            JustAuthProperties properties = BeanUtil.copyProperties(justAuthProperties, JustAuthProperties.class);
            properties.setType(Collections.singletonMap(socialTypeEnum.getSource(), authConfig));
            return new AuthRequestFactory(properties, authStateCache).get(socialTypeEnum.getSource());
        } catch (AuthException ex) {
            throw exception(SOCIAL_USER_AUTH_FAILURE, ex.getMessage());
        }
    }

    // =================== 微信公眾號獨有 ===================

    @Override
    @SneakyThrows
    public WxJsapiSignature createWxMpJsapiSignature(Integer userType, String url) {
        WxMpService service = getWxMpService(userType);
        return service.createJsapiSignature(url);
    }

    /**
     * 獲得 clientId + clientSecret 對應的 WxMpService 物件
     *
     * @param userType 使用者型別
     * @return WxMpService 物件
     */
    @VisibleForTesting
    WxMpService getWxMpService(Integer userType) {
        // 1. 查詢 DB 的配置項，獲得對應的 WxMpService 物件
        SocialClientDO client = socialClientMapper.selectBySocialTypeAndUserType(
                SocialTypeEnum.WECHAT_MP.getType(), userType);
        if (client != null && CommonStatusEnum.isEnable(client.getStatus())) {
            return wxMpServiceCache.getUnchecked(client.getClientId() + ":" + client.getClientSecret());
        }
        // 2. 不存在 DB 配置項，則使用 application-*.yaml 對應的 WxMpService 物件
        return wxMpService;
    }

    /**
     * 建立 clientId + clientSecret 對應的 WxMpService 物件
     *
     * @param clientId     微信公眾號 appId
     * @param clientSecret 微信公眾號 secret
     * @return WxMpService 物件
     */
    public WxMpService buildWxMpService(String clientId, String clientSecret) {
        // 1. 建立 WxMpRedisConfigImpl 物件
        WxMpRedisConfigImpl configStorage = new WxMpRedisConfigImpl(
                new RedisTemplateWxRedisOps(stringRedisTemplate),
                wxMpProperties.getConfigStorage().getKeyPrefix());
        configStorage.setAppId(clientId);
        configStorage.setSecret(clientSecret);

        // 2. 建立 WxMpService 物件
        WxMpService service = new WxMpServiceImpl();
        service.setWxMpConfigStorage(configStorage);
        return service;
    }

    // =================== 微信小程式獨有 ===================

    @Override
    public WxMaPhoneNumberInfo getWxMaPhoneNumberInfo(Integer userType, String phoneCode) {
        WxMaService service = getWxMaService(userType);
        try {
            return service.getUserService().getPhoneNumber(phoneCode);
        } catch (WxErrorException e) {
            log.error("[getPhoneNumber][userType({}) phoneCode({}) 獲得手機號失敗]", userType, phoneCode, e);
            throw exception(SOCIAL_CLIENT_WEIXIN_MINI_APP_PHONE_CODE_ERROR);
        }
    }

    @Override
    public byte[] getWxaQrcode(SocialWxQrcodeReqDTO reqVO) {
        WxMaService service = getWxMaService(UserTypeEnum.MEMBER.getValue());
        try {
            return service.getQrcodeService().createWxaCodeUnlimitBytes(
                    ObjUtil.defaultIfEmpty(reqVO.getScene(), SocialWxQrcodeReqDTO.SCENE),
                    reqVO.getPath(),
                    ObjUtil.defaultIfNull(reqVO.getCheckPath(), SocialWxQrcodeReqDTO.CHECK_PATH),
                    envVersion,
                    ObjUtil.defaultIfNull(reqVO.getWidth(), SocialWxQrcodeReqDTO.WIDTH),
                    ObjUtil.defaultIfNull(reqVO.getAutoColor(), SocialWxQrcodeReqDTO.AUTO_COLOR),
                    null,
                    ObjUtil.defaultIfNull(reqVO.getHyaline(), SocialWxQrcodeReqDTO.HYALINE));
        } catch (WxErrorException e) {
            log.error("[getWxQrcode][reqVO({}) 獲得小程式碼失敗]", reqVO, e);
            throw exception(SOCIAL_CLIENT_WEIXIN_MINI_APP_QRCODE_ERROR);
        }
    }

    @Override
    @Cacheable(cacheNames = RedisKeyConstants.WXA_SUBSCRIBE_TEMPLATE, key = "#userType",
            unless = "#result == null")
    public List<TemplateInfo> getSubscribeTemplateList(Integer userType) {
        WxMaService service = getWxMaService(userType);
        try {
            WxMaSubscribeService subscribeService = service.getSubscribeService();
            return subscribeService.getTemplateList();
        } catch (WxErrorException e) {
            log.error("[getSubscribeTemplate][userType({}) 獲得小程式訂閱訊息模版]", userType, e);
            throw exception(SOCIAL_CLIENT_WEIXIN_MINI_APP_SUBSCRIBE_TEMPLATE_ERROR);
        }
    }

    @Override
    public void sendSubscribeMessage(SocialWxaSubscribeMessageSendReqDTO reqDTO, String templateId, String openId) {
        WxMaService service = getWxMaService(reqDTO.getUserType());
        try {
            WxMaSubscribeService subscribeService = service.getSubscribeService();
            subscribeService.sendSubscribeMsg(buildMessageSendReqDTO(reqDTO, templateId, openId));
        } catch (WxErrorException e) {
            log.error("[sendSubscribeMessage][reqVO({}) templateId({}) openId({}) 傳送小程式訂閱訊息失敗]", reqDTO, templateId, openId, e);
            throw exception(SOCIAL_CLIENT_WEIXIN_MINI_APP_SUBSCRIBE_MESSAGE_ERROR);
        }
    }

    /**
     * 構建傳送訊息請求引數
     *
     * @param reqDTO     請求
     * @param templateId 模版編號
     * @param openId     會員 openId
     * @return 微信小程式訂閱訊息請求引數
     */
    private WxMaSubscribeMessage buildMessageSendReqDTO(SocialWxaSubscribeMessageSendReqDTO reqDTO,
                                                        String templateId, String openId) {
        // 設定訂閱訊息基本引數
        WxMaSubscribeMessage subscribeMessage = new WxMaSubscribeMessage().setLang(WxMaConstants.MiniProgramLang.ZH_CN)
                .setMiniprogramState(miniprogramState).setTemplateId(templateId).setToUser(openId).setPage(reqDTO.getPage());
        // 設定具體訊息引數
        Map<String, String> messages = reqDTO.getMessages();
        if (CollUtil.isNotEmpty(messages)) {
            reqDTO.getMessages().keySet().forEach(key -> findAndThen(messages, key, value ->
                    subscribeMessage.addData(new WxMaSubscribeMessage.MsgData(key, value))));
        }
        return subscribeMessage;
    }

    @Override
    public void uploadWxaOrderShippingInfo(Integer userType, SocialWxaOrderUploadShippingInfoReqDTO reqDTO) {
        WxMaService service = getWxMaService(userType);
        // 1. 組裝物流資訊：只有快遞配送才填物流單號、快遞公司和脫敏後的收件人聯絡方式
        List<ShippingListBean> shippingList;
        if (ObjUtil.equals(reqDTO.getLogisticsType(), SocialWxaOrderUploadShippingInfoReqDTO.LOGISTICS_TYPE_EXPRESS)) {
            shippingList = singletonList(ShippingListBean.builder()
                    .trackingNo(reqDTO.getLogisticsNo())
                    .expressCompany(reqDTO.getExpressCompany())
                    .itemDesc(reqDTO.getItemDesc())
                    .contact(ContactBean.builder().receiverContact(DesensitizedUtil.mobilePhone(reqDTO.getReceiverContact())).build())
                    .build());
        } else {
            shippingList = singletonList(ShippingListBean.builder().itemDesc(reqDTO.getItemDesc()).build());
        }
        // 2. 組裝上傳請求，按支付交易號關聯訂單
        WxMaOrderShippingInfoUploadRequest request = WxMaOrderShippingInfoUploadRequest.builder()
                .orderKey(OrderKeyBean.builder()
                        .orderNumberType(2) // 使用原支付交易對應的微信訂單號，即渠道單號
                        .transactionId(reqDTO.getTransactionId())
                        .build())
                .logisticsType(reqDTO.getLogisticsType()) // 配送方式
                .deliveryMode(1) // 統一發貨
                .shippingList(shippingList)
                .payer(PayerBean.builder().openid(reqDTO.getOpenid()).build())
                .uploadTime(ZonedDateTime.now().format(UTC_MS_WITH_XXX_OFFSET_FORMATTER))
                .build();
        // 3. 上傳發貨資訊。重試機制：解決支付回撥與訂單資訊上傳之間的時間差導致的 10060001 錯誤
        // 對應 ISSUE：https://gitee.com/zhijiantianya/yudao-cloud/pulls/230
        // 注意：wx-java 的 upload 內部對 errCode != 0 直接拋 WxErrorException，所以重試判斷必須基於異常的 errorCode
        int maxAttempts = UPLOAD_SHIPPING_INFO_RETRY_BACKOFF_MILLIS.length + 1;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                WxMaOrderShippingInfoBaseResponse response = service.getWxMaOrderShippingService().upload(request);
                log.info("[uploadWxaOrderShippingInfo][上傳微信小程式發貨資訊成功：request({}) response({})]", request, response);
                return;
            } catch (WxErrorException ex) {
                if (ex.getError().getErrorCode() == WX_ERR_CODE_PAY_ORDER_NOT_EXIST && attempt < maxAttempts) {
                    long delayMillis = UPLOAD_SHIPPING_INFO_RETRY_BACKOFF_MILLIS[attempt - 1];
                    log.warn("[uploadWxaOrderShippingInfo][第 {} 次嘗試失敗，支付單不存在，{} ms 後重試：request({})]",
                            attempt, delayMillis, request, ex);
                    ThreadUtil.sleep(delayMillis);
                    continue;
                }
                log.error("[uploadWxaOrderShippingInfo][上傳微信小程式發貨資訊失敗：request({})]", request, ex);
                throw exception(SOCIAL_CLIENT_WEIXIN_MINI_APP_ORDER_UPLOAD_SHIPPING_INFO_ERROR, ex.getError().getErrorMsg());
            }
        }
    }

    @Override
    public void notifyWxaOrderConfirmReceive(Integer userType, SocialWxaOrderNotifyConfirmReceiveReqDTO reqDTO) {
        WxMaService service = getWxMaService(userType);
        WxMaOrderShippingInfoNotifyConfirmRequest request = WxMaOrderShippingInfoNotifyConfirmRequest.builder()
                .transactionId(reqDTO.getTransactionId())
                .receivedTime(toEpochSecond(reqDTO.getReceivedTime()))
                .build();
        try {
            WxMaOrderShippingInfoBaseResponse response = service.getWxMaOrderShippingService().notifyConfirmReceive(request);
            if (response.getErrCode() != 0) {
                log.error("[notifyWxaOrderConfirmReceive][確認收貨提醒到微信小程式失敗：request({}) response({})]", request, response);
                throw exception(SOCIAL_CLIENT_WEIXIN_MINI_APP_ORDER_NOTIFY_CONFIRM_RECEIVE_ERROR, response.getErrMsg());
            }
            log.info("[notifyWxaOrderConfirmReceive][確認收貨提醒到微信小程式成功：request({}) response({})]", request, response);
        } catch (WxErrorException ex) {
            log.error("[notifyWxaOrderConfirmReceive][確認收貨提醒到微信小程式失敗：request({})]", request, ex);
            throw exception(SOCIAL_CLIENT_WEIXIN_MINI_APP_ORDER_NOTIFY_CONFIRM_RECEIVE_ERROR, ex.getError().getErrorMsg());
        }
    }

    /**
     * 獲得 clientId + clientSecret 對應的 WxMaService 物件
     *
     * @param userType 使用者型別
     * @return WxMaService 物件
     */
    @VisibleForTesting
    WxMaService getWxMaService(Integer userType) {
        // 1. 查詢 DB 的配置項，獲得對應的 WxMaService 物件
        SocialClientDO client = socialClientMapper.selectBySocialTypeAndUserType(
                SocialTypeEnum.WECHAT_MINI_PROGRAM.getType(), userType);
        if (client != null && CommonStatusEnum.isEnable(client.getStatus())) {
            return wxMaServiceCache.getUnchecked(client.getClientId() + ":" + client.getClientSecret());
        }
        // 2. 不存在 DB 配置項，則使用 application-*.yaml 對應的 WxMaService 物件
        return wxMaService;
    }

    /**
     * 建立 clientId + clientSecret 對應的 WxMaService 物件
     *
     * @param clientId     微信小程式 appId
     * @param clientSecret 微信小程式 secret
     * @return WxMaService 物件
     */
    private WxMaService buildWxMaService(String clientId, String clientSecret) {
        // 1. 建立 WxMaRedisBetterConfigImpl 物件
        WxMaRedisBetterConfigImpl configStorage = new WxMaRedisBetterConfigImpl(
                new RedisTemplateWxRedisOps(stringRedisTemplate),
                wxMaProperties.getConfigStorage().getKeyPrefix());
        configStorage.setAppid(clientId);
        configStorage.setSecret(clientSecret);

        // 2. 建立 WxMaService 物件
        WxMaService service = new WxMaServiceImpl();
        service.setWxMaConfig(configStorage);
        return service;
    }

    // =================== 客戶端管理 ===================

    @Override
    public Long createSocialClient(SocialClientSaveReqVO createReqVO) {
        // 校驗重複
        validateSocialClientUnique(null, createReqVO.getUserType(), createReqVO.getSocialType());

        // 插入
        SocialClientDO client = BeanUtils.toBean(createReqVO, SocialClientDO.class);
        socialClientMapper.insert(client);
        return client.getId();
    }

    @Override
    public void updateSocialClient(SocialClientSaveReqVO updateReqVO) {
        // 校驗存在
        validateSocialClientExists(updateReqVO.getId());
        // 校驗重複
        validateSocialClientUnique(updateReqVO.getId(), updateReqVO.getUserType(), updateReqVO.getSocialType());

        // 更新
        SocialClientDO updateObj = BeanUtils.toBean(updateReqVO, SocialClientDO.class);
        socialClientMapper.updateById(updateObj);
    }

    @Override
    public void deleteSocialClient(Long id) {
        // 校驗存在
        validateSocialClientExists(id);
        // 刪除
        socialClientMapper.deleteById(id);
    }

    @Override
    public void deleteSocialClientList(List<Long> ids) {
        socialClientMapper.deleteByIds(ids);
    }

    private void validateSocialClientExists(Long id) {
        if (socialClientMapper.selectById(id) == null) {
            throw exception(SOCIAL_CLIENT_NOT_EXISTS);
        }
    }

    /**
     * 校驗社交應用是否重複，需要保證 userType + socialType 唯一
     * 原因是，不同端（userType）選擇某個社交登入（socialType）時，需要透過 {@link #buildAuthRequest(Integer, Integer)} 構建對應的請求
     *
     * @param id         編號
     * @param userType   使用者型別
     * @param socialType 社交型別
     */
    private void validateSocialClientUnique(Long id, Integer userType, Integer socialType) {
        SocialClientDO client = socialClientMapper.selectBySocialTypeAndUserType(
                socialType, userType);
        if (client == null) {
            return;
        }
        if (id == null // 新增時，說明重複
                || ObjUtil.notEqual(id, client.getId())) { // 更新時，如果 id 不一致，說明重複
            throw exception(SOCIAL_CLIENT_UNIQUE);
        }
    }

    @Override
    public SocialClientDO getSocialClient(Long id) {
        return socialClientMapper.selectById(id);
    }

    @Override
    public PageResult<SocialClientDO> getSocialClientPage(SocialClientPageReqVO pageReqVO) {
        return socialClientMapper.selectPage(pageReqVO);
    }

}
