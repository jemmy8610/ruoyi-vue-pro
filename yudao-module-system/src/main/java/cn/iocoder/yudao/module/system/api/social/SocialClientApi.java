package cn.iocoder.yudao.module.system.api.social;

import cn.iocoder.yudao.module.system.api.social.dto.*;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 社交應用的 API 介面
 *
 * @author 芋道原始碼
 */
public interface SocialClientApi {

    /**
     * 獲得社交平臺的授權 URL
     *
     * @param socialType  社交平臺的型別 {@link SocialTypeEnum}
     * @param userType    使用者型別
     * @param redirectUri 重定向 URL
     * @return 社交平臺的授權 URL
     */
    String getAuthorizeUrl(Integer socialType, Integer userType, String redirectUri);

    /**
     * 獲得指定使用者型別下，已具備授權配置的社交平臺型別列表
     *
     * 只返回平臺型別，不包含任何憑據；只判斷配置完整，不請求社交平臺校驗憑據
     *
     * @param userType 使用者型別
     * @return 社交平臺的型別列表 {@link SocialTypeEnum}；未開啟 JustAuth 時返回空列表
     */
    List<Integer> getAvailableSocialTypeList(Integer userType);

    /**
     * 建立微信公眾號 JS SDK 初始化所需的簽名
     *
     * @param userType 使用者型別
     * @param url      訪問的 URL 地址
     * @return 簽名
     */
    SocialWxJsapiSignatureRespDTO createWxMpJsapiSignature(Integer userType, String url);

    //======================= 微信小程式獨有 =======================

    /**
     * 獲得微信小程式的手機資訊
     *
     * @param userType  使用者型別
     * @param phoneCode 手機授權碼
     * @return 手機資訊
     */
    SocialWxPhoneNumberInfoRespDTO getWxMaPhoneNumberInfo(Integer userType, String phoneCode);

    /**
     * 獲得小程式二維碼
     *
     * @param reqVO 請求資訊
     * @return 小程式二維碼
     */
    byte[] getWxaQrcode(@Valid SocialWxQrcodeReqDTO reqVO);

    /**
     * 獲得微信小程訂閱模板
     *
     * @return 小程式訂閱訊息模版
     */
    List<SocialWxaSubscribeTemplateRespDTO> getWxaSubscribeTemplateList(Integer userType);

    /**
     * 傳送微信小程式訂閱訊息
     *
     * @param reqDTO 請求
     */
    void sendWxaSubscribeMessage(SocialWxaSubscribeMessageSendReqDTO reqDTO);

    /**
     * 上傳訂單發貨到微信小程式
     *
     * @param userType 使用者型別
     * @param reqDTO 請求
     */
    void uploadWxaOrderShippingInfo(Integer userType, SocialWxaOrderUploadShippingInfoReqDTO reqDTO);

    /**
     * 通知訂單收貨到微信小程式
     *
     * @param userType 使用者型別
     * @param reqDTO 請求
     */
    void notifyWxaOrderConfirmReceive(Integer userType, SocialWxaOrderNotifyConfirmReceiveReqDTO reqDTO);

}
