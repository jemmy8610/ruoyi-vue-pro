package cn.iocoder.yudao.module.member.service.auth;

import cn.iocoder.yudao.module.member.controller.app.auth.vo.*;

import jakarta.validation.Valid;

/**
 * 會員的認證 Service 介面
 *
 * 提供使用者的帳號密碼登入、token 的驗證等認證相關的功能
 *
 * @author 芋道原始碼
 */
public interface MemberAuthService {

    /**
     * 手機驗證碼註冊
     *
     * @param reqVO 註冊資訊
     * @return 登入結果
     */
    AppAuthLoginRespVO register(@Valid AppAuthRegisterReqVO reqVO);

    /**
     * 手機 + 密碼登入
     *
     * @param reqVO 登入資訊
     * @return 登入結果
     */
    AppAuthLoginRespVO login(@Valid AppAuthLoginReqVO reqVO);

    /**
     * 基於 token 退出登入
     *
     * @param token token
     */
    void logout(String token);

    /**
     * 手機 + 驗證碼登陸
     *
     * @param reqVO    登陸資訊
     * @return 登入結果
     */
    AppAuthLoginRespVO smsLogin(@Valid AppAuthSmsLoginReqVO reqVO);

    /**
     * 社交登入，使用 code 授權碼
     *
     * @param reqVO 登入資訊
     * @return 登入結果
     */
    AppAuthLoginRespVO socialLogin(@Valid AppAuthSocialLoginReqVO reqVO);

    /**
     * 微信小程式的一鍵登入
     *
     * @param reqVO 登入資訊
     * @return 登入結果
     */
    AppAuthLoginRespVO weixinMiniAppLogin(AppAuthWeixinMiniAppLoginReqVO reqVO);

    /**
     * 獲得社交認證 URL
     *
     * @param type 社交平台型別
     * @param redirectUri 跳轉地址
     * @return 認證 URL
     */
    String getSocialAuthorizeUrl(Integer type, String redirectUri);

    /**
     * 給使用者傳送簡訊驗證碼
     *
     * @param userId 使用者編號
     * @param reqVO 傳送資訊
     */
    void sendSmsCode(Long userId, AppAuthSmsSendReqVO reqVO);

    /**
     * 驗證簡訊驗證碼是否正確
     *
     * @param userId 使用者編號
     * @param reqVO 驗證資訊
     */
    void validateSmsCode(Long userId, AppAuthSmsValidateReqVO reqVO);

    /**
     * 重新整理訪問權杖
     *
     * @param refreshToken 重新整理權杖
     * @return 登入結果
     */
    AppAuthLoginRespVO refreshToken(String refreshToken);

}
