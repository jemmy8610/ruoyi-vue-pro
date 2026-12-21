package cn.iocoder.yudao.module.system.service.oauth2;

import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2ApproveDO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * OAuth2 批准 Service 介面
 *
 * 從功能上，和 Spring Security OAuth 的 ApprovalStoreUserApprovalHandler 的功能，記錄使用者針對指定客戶端的授權，減少手動確定。
 *
 * @author 芋道原始碼
 */
public interface OAuth2ApproveService {

    /**
     * 獲得指定使用者，針對指定客戶端的指定授權，是否透過
     *
     * 參考 ApprovalStoreUserApprovalHandler 的 checkForPreApproval 方法
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param clientId 客戶端編號
     * @param requestedScopes 授權範圍
     * @return 是否授權透過
     */
    boolean checkForPreApproval(Long userId, Integer userType, String clientId, Collection<String> requestedScopes);

    /**
     * 在使用者發起批准時，基於 scopes 的選項，計算最終是否透過
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param clientId 客戶端編號
     * @param requestedScopes 授權範圍
     * @return 是否授權透過
     */
    boolean updateAfterApproval(Long userId, Integer userType, String clientId, Map<String, Boolean> requestedScopes);

    /**
     * 獲得使用者的批准列表，排除已過期的
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param clientId 客戶端編號
     * @return 是否授權透過
     */
    List<OAuth2ApproveDO> getApproveList(Long userId, Integer userType, String clientId);

}
