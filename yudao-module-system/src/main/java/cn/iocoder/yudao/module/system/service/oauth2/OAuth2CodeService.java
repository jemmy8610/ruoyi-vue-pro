package cn.iocoder.yudao.module.system.service.oauth2;

import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2CodeDO;

import java.util.List;

/**
 * OAuth2.0 授權碼 Service 介面
 *
 * 從功能上，和 Spring Security OAuth 的 JdbcAuthorizationCodeServices 的功能，提供授權碼的操作
 *
 * @author 芋道原始碼
 */
public interface OAuth2CodeService {

    /**
     * 建立授權碼
     *
     * 參考 JdbcAuthorizationCodeServices 的 createAuthorizationCode 方法
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param clientId 客戶端編號
     * @param scopes 授權範圍
     * @param redirectUri 重定向 URI
     * @param state 狀態
     * @return 授權碼的資訊
     */
    OAuth2CodeDO createAuthorizationCode(Long userId, Integer userType, String clientId,
                                         List<String> scopes, String redirectUri, String state);

    /**
     * 使用授權碼
     *
     * @param code 授權碼
     */
    OAuth2CodeDO consumeAuthorizationCode(String code);

}
