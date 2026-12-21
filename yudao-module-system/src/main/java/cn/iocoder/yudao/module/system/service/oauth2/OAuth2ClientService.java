package cn.iocoder.yudao.module.system.service.oauth2;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.oauth2.vo.client.OAuth2ClientPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.oauth2.vo.client.OAuth2ClientSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2ClientDO;
import jakarta.validation.Valid;

import java.util.Collection;
import java.util.List;

/**
 * OAuth2.0 Client Service 介面
 *
 * 從功能上，和 JdbcClientDetailsService 的功能，提供客戶端的操作
 *
 * @author 芋道原始碼
 */
public interface OAuth2ClientService {

    /**
     * 建立 OAuth2 客戶端
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createOAuth2Client(@Valid OAuth2ClientSaveReqVO createReqVO);

    /**
     * 更新 OAuth2 客戶端
     *
     * @param updateReqVO 更新資訊
     */
    void updateOAuth2Client(@Valid OAuth2ClientSaveReqVO updateReqVO);

    /**
     * 刪除 OAuth2 客戶端
     *
     * @param id 編號
     */
    void deleteOAuth2Client(Long id);

    /**
     * 批次刪除 OAuth2 客戶端
     *
     * @param ids 編號陣列
     */
    void deleteOAuth2ClientList(List<Long> ids);

    /**
     * 獲得 OAuth2 客戶端
     *
     * @param id 編號
     * @return OAuth2 客戶端
     */
    OAuth2ClientDO getOAuth2Client(Long id);

    /**
     * 獲得 OAuth2 客戶端，從快取中
     *
     * @param clientId 客戶端編號
     * @return OAuth2 客戶端
     */
    OAuth2ClientDO getOAuth2ClientFromCache(String clientId);

    /**
     * 獲得 OAuth2 客戶端分頁
     *
     * @param pageReqVO 分頁查詢
     * @return OAuth2 客戶端分頁
     */
    PageResult<OAuth2ClientDO> getOAuth2ClientPage(OAuth2ClientPageReqVO pageReqVO);

    /**
     * 從快取中，校驗客戶端是否合法
     *
     * @return 客戶端
     */
    default OAuth2ClientDO validateOAuth2ClientFromCache(String clientId) {
        return validateOAuth2ClientFromCache(clientId, null, null, null, null);
    }

    /**
     * 從快取中，校驗客戶端是否合法
     *
     * 非空時，進行校驗
     *
     * @param clientId 客戶端編號
     * @param clientSecret 客戶端金鑰
     * @param authorizedGrantType 授權方式
     * @param scopes 授權範圍
     * @param redirectUri 重定向地址
     * @return 客戶端
     */
    OAuth2ClientDO validateOAuth2ClientFromCache(String clientId, String clientSecret, String authorizedGrantType,
                                                 Collection<String> scopes, String redirectUri);

}
