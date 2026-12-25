package cn.iocoder.yudao.module.system.service.oauth2;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.oauth2.vo.token.OAuth2AccessTokenPageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2AccessTokenDO;

import java.util.Collection;
import java.util.List;

/**
 * OAuth2.0 Token Service 介面
 *
 * 從功能上，和 Spring Security OAuth 的 DefaultTokenServices + JdbcTokenStore 的功能，提供訪問權杖、重新整理權杖的操作
 *
 * @author 芋道原始碼
 */
public interface OAuth2TokenService {

    /**
     * 建立訪問權杖
     * 注意：該流程中，會包含建立重新整理權杖的建立
     *
     * 參考 DefaultTokenServices 的 createAccessToken 方法
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param clientId 客戶端編號
     * @param scopes 授權範圍
     * @return 訪問權杖的資訊
     */
    OAuth2AccessTokenDO createAccessToken(Long userId, Integer userType, String clientId, List<String> scopes);

    /**
     * 重新整理訪問權杖
     *
     * 參考 DefaultTokenServices 的 refreshAccessToken 方法
     *
     * @param refreshToken 重新整理權杖
     * @param clientId 客戶端編號
     * @return 訪問權杖的資訊
     */
    OAuth2AccessTokenDO refreshAccessToken(String refreshToken, String clientId);

    /**
     * 獲得訪問權杖
     *
     * 參考 DefaultTokenServices 的 getAccessToken 方法
     *
     * @param accessToken 訪問權杖
     * @return 訪問權杖的資訊
     */
    OAuth2AccessTokenDO getAccessToken(String accessToken);

    /**
     * 驗證訪問權杖
     *
     * @param accessToken 訪問權杖
     * @return 訪問權杖的資訊
     */
    OAuth2AccessTokenDO checkAccessToken(String accessToken);

    /**
     * 移除訪問權杖
     * 注意：該流程中，會移除相關的重新整理權杖
     *
     * 參考 DefaultTokenServices 的 revokeToken 方法
     *
     * @param accessToken 重新整理權杖
     * @return 訪問權杖的資訊
     */
    OAuth2AccessTokenDO removeAccessToken(String accessToken);

    /**
     * 移除訪問權杖
     * 注意：該流程中，會移除相關的重新整理權杖
     *
     * 參考 DefaultTokenServices 的 revokeToken 方法
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     */
    void removeAccessToken(Long userId, Integer userType);

    /**
     * 在帳號禁用或刪除的讀已提交事務中，移除後台使用者的訪問權杖、重新整理權杖和授權碼
     *
     * @param userIds 使用者編號列表
     */
    void removeAdminUserTokens(Collection<Long> userIds);

    /**
     * 獲得訪問權杖分頁
     *
     * @param reqVO 請求
     * @return 訪問權杖分頁
     */
    PageResult<OAuth2AccessTokenDO> getAccessTokenPage(OAuth2AccessTokenPageReqVO reqVO);

    /**
     * 清理過期 exceedDay 天的重新整理權杖
     *
     * @param exceedDay   過期多少天就進行清理
     * @param deleteLimit 清理的間隔條數
     */
    Integer cleanRefreshToken(Integer exceedDay, Integer deleteLimit);

    /**
     * 清理過期 exceedDay 天的訪問權杖
     *
     * @param exceedDay   過期多少天就進行清理
     * @param deleteLimit 清理的間隔條數
     */
    Integer cleanAccessToken(Integer exceedDay, Integer deleteLimit);
}
