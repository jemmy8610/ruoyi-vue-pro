package cn.iocoder.yudao.module.system.service.auth;

import cn.iocoder.yudao.module.system.controller.admin.auth.vo.*;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;

import jakarta.validation.Valid;

/**
 * 管理後台的認證 Service 介面
 *
 * 提供使用者的登入、登出的能力
 *
 * @author 芋道原始碼
 */
public interface AdminAuthService {

    /**
     * 驗證帳號 + 密碼。如果透過，則返回使用者
     *
     * @param username 帳號
     * @param password 密碼
     * @return 使用者
     */
    AdminUserDO authenticate(String username, String password);

    /**
     * 帳號登入
     *
     * @param reqVO 登入資訊
     * @return 登入結果
     */
    AuthLoginRespVO login(@Valid AuthLoginReqVO reqVO);

    /**
     * 輪詢QR Code，確認後登入並簽發電腦端權杖
     *
     * @param reqVO QR Code編號及領取憑證
     * @return QR Code狀態及登入結果
     */
    AuthQrcodePollRespVO qrcodeLogin(@Valid AuthQrcodePollReqVO reqVO);

    /**
     * 基於 token 退出登入
     *
     * @param token token
     * @param logType 登出型別
     */
    void logout(String token, Integer logType);

    /**
     * 簡訊驗證碼傳送
     *
     * @param reqVO 傳送請求
     */
    void sendSmsCode(AuthSmsSendReqVO reqVO);

    /**
     * 簡訊登入
     *
     * @param reqVO 登入資訊
     * @return 登入結果
     */
    AuthLoginRespVO smsLogin(AuthSmsLoginReqVO reqVO);

    /**
     * 社交快捷登入，使用 code 授權碼
     *
     * @param reqVO 登入資訊
     * @return 登入結果
     */
    AuthLoginRespVO socialLogin(@Valid AuthSocialLoginReqVO reqVO);

    /**
     * 重新整理訪問權杖
     *
     * @param refreshToken 重新整理權杖
     * @return 登入結果
     */
    AuthLoginRespVO refreshToken(String refreshToken);

    /**
     * 使用者註冊
     *
     * @param createReqVO 註冊使用者
     * @return 註冊結果
     */
    AuthLoginRespVO register(AuthRegisterReqVO createReqVO);

    /**
     * 重設密碼
     *
     * @param reqVO 驗證碼資訊
     */
    void resetPassword(AuthResetPasswordReqVO reqVO);

}
