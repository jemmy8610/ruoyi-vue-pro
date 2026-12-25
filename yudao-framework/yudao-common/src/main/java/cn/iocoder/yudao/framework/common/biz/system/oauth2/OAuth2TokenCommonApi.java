package cn.iocoder.yudao.framework.common.biz.system.oauth2;

import cn.iocoder.yudao.framework.common.biz.system.oauth2.dto.OAuth2AccessTokenCheckRespDTO;
import cn.iocoder.yudao.framework.common.biz.system.oauth2.dto.OAuth2AccessTokenCreateReqDTO;
import cn.iocoder.yudao.framework.common.biz.system.oauth2.dto.OAuth2AccessTokenRespDTO;

import jakarta.validation.Valid;

/**
 * OAuth2.0 Token API 介面
 *
 * @author 芋道原始碼
 */
public interface OAuth2TokenCommonApi {

    /**
     * 建立訪問權杖
     *
     * @param reqDTO 訪問權杖的建立資訊
     * @return 訪問權杖的資訊
     */
    OAuth2AccessTokenRespDTO createAccessToken(@Valid OAuth2AccessTokenCreateReqDTO reqDTO);

    /**
     * 驗證訪問權杖
     *
     * @param accessToken 訪問權杖
     * @return 訪問權杖的資訊
     */
    OAuth2AccessTokenCheckRespDTO checkAccessToken(String accessToken);

    /**
     * 移除訪問權杖
     *
     * @param accessToken 訪問權杖
     * @return 訪問權杖的資訊
     */
    OAuth2AccessTokenRespDTO removeAccessToken(String accessToken);

    /**
     * 移除使用者的所有訪問權杖
     * 注意：該流程中，會移除相關的重新整理權杖
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     */
    void removeAccessToken(Long userId, Integer userType);

    /**
     * 重新整理訪問權杖
     *
     * @param refreshToken 重新整理權杖
     * @param clientId 客戶端編號
     * @return 訪問權杖的資訊
     */
    OAuth2AccessTokenRespDTO refreshAccessToken(String refreshToken, String clientId);

}
