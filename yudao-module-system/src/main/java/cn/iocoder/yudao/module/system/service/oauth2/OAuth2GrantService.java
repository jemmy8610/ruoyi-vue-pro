package cn.iocoder.yudao.module.system.service.oauth2;

import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2AccessTokenDO;

import java.util.List;

/**
 * OAuth2 授予 Service 介面
 *
 * 從功能上，和 Spring Security OAuth 的 TokenGranter 的功能，提供訪問權杖、重新整理權杖的操作
 *
 * 將自身的 AdminUser 使用者，授權給第三方應用，採用 OAuth2.0 的協議。
 *
 * 問題：為什麼自身也作為一個第三方應用，也走這套流程呢？
 * 回覆：當然可以這麼做，採用 password 模式。考慮到大多數開發者使用不到這個特性，OAuth2.0 畢竟有一定學習成本，所以暫時沒有采取這種方式。
 *
 * @author 芋道原始碼
 */
public interface OAuth2GrantService {

    /**
     * 簡化模式
     *
     * 對應 Spring Security OAuth2 的 ImplicitTokenGranter 功能
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param clientId 客戶端編號
     * @param scopes 授權範圍
     * @return 訪問權杖
     */
    OAuth2AccessTokenDO grantImplicit(Long userId, Integer userType,
                                      String clientId, List<String> scopes);

    /**
     * 授權碼模式，第一階段，獲得 code 授權碼
     *
     * 對應 Spring Security OAuth2 的 AuthorizationEndpoint 的 generateCode 方法
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param clientId 客戶端編號
     * @param scopes 授權範圍
     * @param redirectUri 重定向 URI
     * @param state 狀態
     * @return 授權碼
     */
    String grantAuthorizationCodeForCode(Long userId, Integer userType,
                                         String clientId, List<String> scopes,
                                         String redirectUri, String state);

    /**
     * 授權碼模式，第二階段，獲得 accessToken 訪問權杖
     *
     * 對應 Spring Security OAuth2 的 AuthorizationCodeTokenGranter 功能
     *
     * @param clientId 客戶端編號
     * @param code 授權碼
     * @param redirectUri 重定向 URI
     * @param state 狀態
     * @return 訪問權杖
     */
    OAuth2AccessTokenDO grantAuthorizationCodeForAccessToken(String clientId, String code,
                                                             String redirectUri, String state);

    /**
     * 密碼模式
     *
     * 對應 Spring Security OAuth2 的 ResourceOwnerPasswordTokenGranter 功能
     *
     * @param username 帳號
     * @param password 密碼
     * @param clientId 客戶端編號
     * @param scopes 授權範圍
     * @return 訪問權杖
     */
    OAuth2AccessTokenDO grantPassword(String username, String password,
                                      String clientId, List<String> scopes);

    /**
     * 重新整理模式
     *
     * 對應 Spring Security OAuth2 的 ResourceOwnerPasswordTokenGranter 功能
     *
     * @param refreshToken 重新整理權杖
     * @param clientId 客戶端編號
     * @return 訪問權杖
     */
    OAuth2AccessTokenDO grantRefreshToken(String refreshToken, String clientId);

    /**
     * 客戶端模式
     *
     * 對應 Spring Security OAuth2 的 ClientCredentialsTokenGranter 功能
     *
     * @param clientId 客戶端編號
     * @param scopes 授權範圍
     * @return 訪問權杖
     */
    OAuth2AccessTokenDO grantClientCredentials(String clientId, List<String> scopes);

    /**
     * 移除訪問權杖
     *
     * 對應 Spring Security OAuth2 的 ConsumerTokenServices 的 revokeToken 方法
     *
     * @param accessToken 訪問權杖
     * @param clientId 客戶端編號
     * @return 是否移除到
     */
    boolean revokeToken(String clientId, String accessToken);

}
