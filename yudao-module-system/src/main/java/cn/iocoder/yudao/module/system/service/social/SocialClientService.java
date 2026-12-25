package cn.iocoder.yudao.module.system.service.social;

import cn.binarywang.wx.miniapp.bean.WxMaPhoneNumberInfo;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.api.social.dto.SocialWxQrcodeReqDTO;
import cn.iocoder.yudao.module.system.api.social.dto.SocialWxaOrderNotifyConfirmReceiveReqDTO;
import cn.iocoder.yudao.module.system.api.social.dto.SocialWxaOrderUploadShippingInfoReqDTO;
import cn.iocoder.yudao.module.system.api.social.dto.SocialWxaSubscribeMessageSendReqDTO;
import cn.iocoder.yudao.module.system.controller.admin.social.vo.client.SocialClientPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.social.vo.client.SocialClientSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.social.SocialClientDO;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import jakarta.validation.Valid;
import me.chanjar.weixin.common.bean.WxJsapiSignature;
import me.chanjar.weixin.common.bean.subscribemsg.TemplateInfo;
import me.zhyd.oauth.model.AuthUser;

import java.util.List;

/**
 * 社交應用 Service 介面
 *
 * @author 芋道原始碼
 */
public interface SocialClientService {

    /**
     * 獲得社交平台的授權 URL
     *
     * @param socialType  社交平台的型別 {@link SocialTypeEnum}
     * @param userType    使用者型別
     * @param redirectUri 重定向 URL
     * @return 社交平台的授權 URL
     */
    String getAuthorizeUrl(Integer socialType, Integer userType, String redirectUri);

    /**
     * 請求社交平台，獲得授權的使用者
     *
     * @param socialType 社交平台的型別
     * @param userType   使用者型別
     * @param code        授權碼
     * @param state       授權 state
     * @param redirectUri 發起授權時的回撥地址，換取權杖時需與其一致；為空時使用配置中的回撥地址
     * @return 授權的使用者
     */
    AuthUser getAuthUser(Integer socialType, Integer userType, String code, String state, String redirectUri);

    /**
     * 獲得指定使用者型別下，已具備授權配置的社交平台型別列表
     *
     * 啟用的社交應用覆蓋設定檔中的全域性配置，未啟用時使用全域性配置；只判斷配置完整，不請求社交平台驗證憑據
     *
     * @param userType 使用者型別
     * @return 社交平台的型別列表 {@link SocialTypeEnum}；未開啟 JustAuth 時返回空列表
     */
    List<Integer> getAvailableSocialTypeList(Integer userType);

    // =================== 微信公眾號獨有 ===================

    /**
     * 建立微信公眾號的 JS SDK 初始化所需的簽名
     *
     * @param userType 使用者型別
     * @param url      訪問的 URL 地址
     * @return 簽名
     */
    WxJsapiSignature createWxMpJsapiSignature(Integer userType, String url);

    // =================== 微信小程式獨有 ===================

    /**
     * 獲得微信小程式的手機資訊
     *
     * @param userType  使用者型別
     * @param phoneCode 手機授權碼
     * @return 手機資訊
     */
    WxMaPhoneNumberInfo getWxMaPhoneNumberInfo(Integer userType, String phoneCode);

    /**
     * 獲得小程式QR Code
     *
     * @param reqVO 請求資訊
     * @return 小程式QR Code
     */
    byte[] getWxaQrcode(SocialWxQrcodeReqDTO reqVO);

    /**
     * 獲得微信小程訂閱範本
     *
     * 快取的目的：考慮到微信小程式訂閱訊息選擇好範本後幾乎不會變動，快取增加查詢效率
     *
     * @param userType 使用者型別
     * @return 微信小程訂閱範本
     */
    List<TemplateInfo> getSubscribeTemplateList(Integer userType);

    /**
     * 傳送微信小程式訂閱訊息
     *
     * @param reqDTO     請求
     * @param templateId 範本編號
     * @param openId     會員 openId
     */
    void sendSubscribeMessage(SocialWxaSubscribeMessageSendReqDTO reqDTO, String templateId, String openId);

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

    // =================== 客戶端管理 ===================

    /**
     * 建立社交客戶端
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createSocialClient(@Valid SocialClientSaveReqVO createReqVO);

    /**
     * 更新社交客戶端
     *
     * @param updateReqVO 更新資訊
     */
    void updateSocialClient(@Valid SocialClientSaveReqVO updateReqVO);

    /**
     * 刪除社交客戶端
     *
     * @param id 編號
     */
    void deleteSocialClient(Long id);

    /**
     * 批次刪除社交客戶端
     *
     * @param ids 編號陣列
     */
    void deleteSocialClientList(List<Long> ids);

    /**
     * 獲得社交客戶端
     *
     * @param id 編號
     * @return 社交客戶端
     */
    SocialClientDO getSocialClient(Long id);

    /**
     * 獲得社交客戶端分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 社交客戶端分頁
     */
    PageResult<SocialClientDO> getSocialClientPage(SocialClientPageReqVO pageReqVO);

}
