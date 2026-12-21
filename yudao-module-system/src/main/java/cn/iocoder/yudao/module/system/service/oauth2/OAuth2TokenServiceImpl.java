package cn.iocoder.yudao.module.system.service.oauth2;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.date.DateUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.system.controller.admin.oauth2.vo.token.OAuth2AccessTokenPageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2AccessTokenDO;
import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2ClientDO;
import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2CodeDO;
import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2RefreshTokenDO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.dal.mysql.oauth2.OAuth2AccessTokenMapper;
import cn.iocoder.yudao.module.system.dal.mysql.oauth2.OAuth2CodeMapper;
import cn.iocoder.yudao.module.system.dal.mysql.oauth2.OAuth2RefreshTokenMapper;
import cn.iocoder.yudao.module.system.dal.redis.oauth2.OAuth2AccessTokenRedisDAO;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception0;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertSet;

/**
 * OAuth2.0 Token Service 實現類
 *
 * @author 芋道原始碼
 */
@Service
@Slf4j
public class OAuth2TokenServiceImpl implements OAuth2TokenService {

    private static final int REMOVE_ADMIN_USER_TOKENS_BATCH_SIZE = 500;

    @Resource
    private OAuth2AccessTokenMapper oauth2AccessTokenMapper;
    @Resource
    private OAuth2RefreshTokenMapper oauth2RefreshTokenMapper;
    @Resource
    private OAuth2CodeMapper oauth2CodeMapper;

    @Resource
    private OAuth2AccessTokenRedisDAO oauth2AccessTokenRedisDAO;

    @Resource
    private OAuth2ClientService oauth2ClientService;
    @Resource
    @Lazy // 懶載入，避免迴圈依賴
    private AdminUserService adminUserService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OAuth2AccessTokenDO createAccessToken(Long userId, Integer userType, String clientId, List<String> scopes) {
        OAuth2ClientDO clientDO = oauth2ClientService.validateOAuth2ClientFromCache(clientId);
        // 建立重新整理令牌
        OAuth2RefreshTokenDO refreshTokenDO = createOAuth2RefreshToken(userId, userType, clientDO, scopes);
        // 建立訪問令牌
        return createOAuth2AccessToken(refreshTokenDO, clientDO);
    }

    @Override
    @Transactional(noRollbackFor = ServiceException.class)
    public OAuth2AccessTokenDO refreshAccessToken(String refreshToken, String clientId) {
        // 查詢訪問令牌
        OAuth2RefreshTokenDO refreshTokenDO = oauth2RefreshTokenMapper.selectByRefreshToken(refreshToken);
        if (refreshTokenDO == null) {
            throw exception0(GlobalErrorCodeConstants.BAD_REQUEST.getCode(), "無效的重新整理令牌");
        }

        // 校驗 Client 匹配
        OAuth2ClientDO clientDO = oauth2ClientService.validateOAuth2ClientFromCache(clientId);
        if (ObjUtil.notEqual(clientId, refreshTokenDO.getClientId())) {
            throw exception0(GlobalErrorCodeConstants.BAD_REQUEST.getCode(), "重新整理令牌的客戶端編號不正確");
        }

        // 已過期的情況下，刪除重新整理令牌及其訪問令牌
        if (DateUtils.isExpired(refreshTokenDO.getExpiresTime())) {
            removeAccessTokenListByRefreshToken(refreshToken, null);
            oauth2RefreshTokenMapper.deleteById(refreshTokenDO.getId());
            throw exception0(GlobalErrorCodeConstants.UNAUTHORIZED.getCode(), "重新整理令牌已過期");
        }

        // 建立訪問令牌
        // 注意：不刪除該重新整理令牌下的舊訪問令牌，由其有效期自然結束，退出登入時再一併刪除
        // 原因是：多個標籤頁共享同一個重新整理令牌，若重新整理時刪除，會使其它標籤頁的訪問令牌失效，導致互相重新整理甚至被踢下線
        // 相關 issue：https://github.com/YunaiV/ruoyi-vue-pro/issues/1332
        return createOAuth2AccessToken(refreshTokenDO, clientDO);
    }

    @Override
    public OAuth2AccessTokenDO getAccessToken(String accessToken) {
        // 優先從 Redis 中獲取
        OAuth2AccessTokenDO accessTokenDO = oauth2AccessTokenRedisDAO.get(accessToken);
        if (accessTokenDO != null) {
            return accessTokenDO;
        }

        // 獲取不到，從 MySQL 中獲取訪問令牌
        accessTokenDO = oauth2AccessTokenMapper.selectByAccessToken(accessToken);
        if (accessTokenDO == null) {
            // 特殊：從 MySQL 中獲取重新整理令牌。原因：解決部分場景不方便重新整理訪問令牌場景
            // 例如說，積木報表只允許傳遞 token，不允許傳遞 refresh_token，導致無法重新整理訪問令牌
            // 再例如說，前端 WebSocket 的 token 直接跟在 url 上，無法傳遞 refresh_token
            OAuth2RefreshTokenDO refreshTokenDO = oauth2RefreshTokenMapper.selectByRefreshToken(accessToken);
            if (refreshTokenDO != null && !DateUtils.isExpired(refreshTokenDO.getExpiresTime())) {
                accessTokenDO = convertToAccessToken(refreshTokenDO);
            }
        }

        // 如果在 MySQL 存在，則往 Redis 中寫入
        if (accessTokenDO != null && !DateUtils.isExpired(accessTokenDO.getExpiresTime())) {
            oauth2AccessTokenRedisDAO.set(accessTokenDO);
        }
        return accessTokenDO;
    }

    @Override
    public OAuth2AccessTokenDO checkAccessToken(String accessToken) {
        OAuth2AccessTokenDO accessTokenDO = getAccessToken(accessToken);
        if (accessTokenDO == null) {
            throw exception0(GlobalErrorCodeConstants.UNAUTHORIZED.getCode(), "訪問令牌不存在");
        }
        if (DateUtils.isExpired(accessTokenDO.getExpiresTime())) {
            throw exception0(GlobalErrorCodeConstants.UNAUTHORIZED.getCode(), "訪問令牌已過期");
        }
        return accessTokenDO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OAuth2AccessTokenDO removeAccessToken(String accessToken) {
        // 刪除訪問令牌
        OAuth2AccessTokenDO accessTokenDO = oauth2AccessTokenMapper.selectByAccessToken(accessToken);
        if (accessTokenDO == null) {
            return null;
        }
        // 刪除同一重新整理令牌下的所有訪問令牌。原因是：重新整理時保留了舊訪問令牌，多個標籤頁可能各持有一個，需一併刪除
        // 相關 issue：https://github.com/YunaiV/ruoyi-vue-pro/issues/1332
        removeAccessTokenListByRefreshToken(accessTokenDO.getRefreshToken(), accessTokenDO);
        // 刪除重新整理令牌
        oauth2RefreshTokenMapper.deleteByRefreshToken(accessTokenDO.getRefreshToken());
        oauth2AccessTokenRedisDAO.delete(accessTokenDO.getRefreshToken());
        return accessTokenDO;
    }

    @Override
    public void removeAccessToken(Long userId, Integer userType) {
        List<OAuth2AccessTokenDO> accessTokens = oauth2AccessTokenMapper.selectListByUserIdAndUserType(userId, userType);
        if (CollUtil.isEmpty(accessTokens)) {
            return;
        }
        accessTokens.forEach(accessToken -> {
            // 刪除訪問令牌
            oauth2AccessTokenMapper.deleteById(accessToken.getId());
            oauth2AccessTokenRedisDAO.delete(accessToken.getAccessToken());
            // 刪除重新整理令牌
            oauth2RefreshTokenMapper.deleteByRefreshToken(accessToken.getRefreshToken());
            oauth2AccessTokenRedisDAO.delete(accessToken.getRefreshToken());
        });
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void removeAdminUserTokens(Collection<Long> userIds) {
        if (CollUtil.isEmpty(userIds)) {
            return;
        }
        // 1. 刪除後臺使用者憑證
        Integer userType = UserTypeEnum.ADMIN.getValue();
        Set<String> tokens = new HashSet<>();
        for (List<Long> batchIds : CollUtil.split(new LinkedHashSet<>(userIds), REMOVE_ADMIN_USER_TOKENS_BATCH_SIZE)) {
            // 1.1 分別查詢憑證，覆蓋沒有關聯訪問令牌的重新整理令牌
            List<OAuth2CodeDO> codes = oauth2CodeMapper.selectListByUserIdsAndUserType(batchIds, userType);
            List<OAuth2RefreshTokenDO> refreshTokens = oauth2RefreshTokenMapper.selectListByUserIdsAndUserType(batchIds, userType);
            List<OAuth2AccessTokenDO> accessTokens = oauth2AccessTokenMapper.selectListByUserIdsAndUserType(batchIds, userType);
            // 1.2 按查到的主鍵刪除，避免無索引的使用者條件擴大寫鎖範圍
            CollUtil.split(convertList(codes, OAuth2CodeDO::getId), REMOVE_ADMIN_USER_TOKENS_BATCH_SIZE)
                    .forEach(oauth2CodeMapper::deleteByIds);
            deleteAccessTokens(accessTokens);
            CollUtil.split(convertList(refreshTokens, OAuth2RefreshTokenDO::getId), REMOVE_ADMIN_USER_TOKENS_BATCH_SIZE)
                    .forEach(oauth2RefreshTokenMapper::deleteByIds);
            // 1.3 收集對應的 Redis key。重新整理令牌也可能作為訪問令牌被快取
            tokens.addAll(convertSet(accessTokens, OAuth2AccessTokenDO::getAccessToken));
            tokens.addAll(convertSet(accessTokens, OAuth2AccessTokenDO::getRefreshToken));
            tokens.addAll(convertSet(refreshTokens, OAuth2RefreshTokenDO::getRefreshToken));
        }
        if (CollUtil.isEmpty(tokens)) {
            return;
        }

        // 2. 提交後清理 Redis，回滾時保留原會話快取
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {

            @Override
            public void afterCompletion(int status) {
                // 即使其他提交回撥失敗，也要清理令牌快取
                if (status != STATUS_COMMITTED) {
                    return;
                }
                try {
                    oauth2AccessTokenRedisDAO.deleteList(tokens);
                } catch (RuntimeException ex) {
                    log.warn("[removeAdminUserTokens][清理 {} 個帳號的令牌快取失敗，重試一次]", userIds.size(), ex);
                    try {
                        oauth2AccessTokenRedisDAO.deleteList(tokens);
                    } catch (RuntimeException retryEx) {
                        log.error("[removeAdminUserTokens][帳號變更已提交，清理 {} 個帳號的令牌快取失敗]", userIds.size(), retryEx);
                        // DONE @AI：也沒必要丟擲吧？打好 error log 就好；額
                    }
                }
            }

        });
    }

    @Override
    public PageResult<OAuth2AccessTokenDO> getAccessTokenPage(OAuth2AccessTokenPageReqVO reqVO) {
        return oauth2AccessTokenMapper.selectPage(reqVO);
    }

    /**
     * 基於重新整理令牌簽發訪問令牌，寫入資料庫後同步寫入 Redis
     *
     * 使用者、授權範圍、租戶都繼承自重新整理令牌；重新整理令牌沒有租戶編號時，才回退到當前租戶上下文
     *
     * @param refreshTokenDO 重新整理令牌
     * @param clientDO 客戶端，決定訪問令牌的有效期
     * @return 訪問令牌
     */
    private OAuth2AccessTokenDO createOAuth2AccessToken(OAuth2RefreshTokenDO refreshTokenDO, OAuth2ClientDO clientDO) {
        OAuth2AccessTokenDO accessTokenDO = new OAuth2AccessTokenDO().setAccessToken(generateAccessToken())
                .setUserId(refreshTokenDO.getUserId()).setUserType(refreshTokenDO.getUserType())
                .setUserInfo(buildUserInfo(refreshTokenDO.getUserId(), refreshTokenDO.getUserType()))
                .setClientId(clientDO.getClientId()).setScopes(refreshTokenDO.getScopes())
                .setRefreshToken(refreshTokenDO.getRefreshToken())
                .setExpiresTime(LocalDateTime.now().plusSeconds(clientDO.getAccessTokenValiditySeconds()));
        // 優先從 refreshToken 獲取租戶編號，避免 ThreadLocal 被汙染時導致 tenantId 為 null
        // 可能關聯的 issue：https://t.zsxq.com/JIi5G
        Long tenantId = refreshTokenDO.getTenantId();
        if (tenantId == null) {
            tenantId = TenantContextHolder.getTenantId();
        }
        accessTokenDO.setTenantId(tenantId);
        oauth2AccessTokenMapper.insert(accessTokenDO);
        // 記錄到 Redis 中
        oauth2AccessTokenRedisDAO.set(accessTokenDO);
        return accessTokenDO;
    }

    /**
     * 簽發重新整理令牌並寫入資料庫，有效期取自客戶端配置；重新整理令牌不寫 Redis
     */
    private OAuth2RefreshTokenDO createOAuth2RefreshToken(Long userId, Integer userType, OAuth2ClientDO clientDO, List<String> scopes) {
        OAuth2RefreshTokenDO refreshToken = new OAuth2RefreshTokenDO().setRefreshToken(generateRefreshToken())
                .setUserId(userId).setUserType(userType)
                .setClientId(clientDO.getClientId()).setScopes(scopes)
                .setExpiresTime(LocalDateTime.now().plusSeconds(clientDO.getRefreshTokenValiditySeconds()));
        oauth2RefreshTokenMapper.insert(refreshToken);
        return refreshToken;
    }

    /**
     * 刪除重新整理令牌下的所有訪問令牌
     *
     * @param refreshToken 重新整理令牌
     * @param accessTokenDO 登出時提供的訪問令牌
     */
    private void removeAccessTokenListByRefreshToken(String refreshToken, OAuth2AccessTokenDO accessTokenDO) {
        List<OAuth2AccessTokenDO> accessTokenDOs = new ArrayList<>(oauth2AccessTokenMapper.selectListByRefreshToken(refreshToken));
        if (accessTokenDO != null && accessTokenDOs.stream().noneMatch(token -> token.getId().equals(accessTokenDO.getId()))) {
            accessTokenDOs.add(accessTokenDO);
        }
        if (CollUtil.isEmpty(accessTokenDOs)) {
            return;
        }
        deleteAccessTokens(accessTokenDOs);
        oauth2AccessTokenRedisDAO.deleteList(convertSet(accessTokenDOs, OAuth2AccessTokenDO::getAccessToken));
    }

    /**
     * 按主鍵升序逐條刪除訪問令牌，只刪資料庫記錄，Redis 由呼叫方清理
     *
     * 統一的刪除順序讓撤權、登出、過期重新整理併發時按相同順序加鎖，避免死鎖
     */
    private void deleteAccessTokens(List<OAuth2AccessTokenDO> accessTokens) {
        // 撤權、登出和過期重新整理都先按主鍵順序刪除訪問令牌，再刪除重新整理令牌
        accessTokens.stream().map(OAuth2AccessTokenDO::getId).sorted().forEach(oauth2AccessTokenMapper::deleteById);
    }

    /**
     * 把未過期的重新整理令牌當作訪問令牌使用，相容只能傳一個 token 的場景（見 {@link #getAccessToken(String)}）
     *
     * 訪問令牌值就是重新整理令牌值；使用者資訊在重新整理令牌所屬租戶下載入，不依賴當前請求的租戶上下文
     */
    private OAuth2AccessTokenDO convertToAccessToken(OAuth2RefreshTokenDO refreshTokenDO) {
        OAuth2AccessTokenDO accessTokenDO = BeanUtils.toBean(refreshTokenDO, OAuth2AccessTokenDO.class)
                .setAccessToken(refreshTokenDO.getRefreshToken());
        TenantUtils.execute(refreshTokenDO.getTenantId(),
                        () -> accessTokenDO.setUserInfo(buildUserInfo(refreshTokenDO.getUserId(), refreshTokenDO.getUserType())));
        return accessTokenDO;
    }

    /**
     * 載入使用者資訊，方便 {@link cn.iocoder.yudao.framework.security.core.LoginUser} 獲取到暱稱、部門等資訊
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @return 使用者資訊
     */
    private Map<String, String> buildUserInfo(Long userId, Integer userType) {
        if (userId == null || userId <= 0) {
            return Collections.emptyMap();
        }
        if (userType.equals(UserTypeEnum.ADMIN.getValue())) {
            AdminUserDO user = adminUserService.getUser(userId);
            return MapUtil.builder(LoginUser.INFO_KEY_NICKNAME, user.getNickname())
                    .put(LoginUser.INFO_KEY_DEPT_ID, StrUtil.toStringOrNull(user.getDeptId())).build();
        } else if (userType.equals(UserTypeEnum.MEMBER.getValue())) {
            // 注意：目前 Member 暫時不讀取，可以按需實現
            return Collections.emptyMap();
        }
        throw new IllegalArgumentException("未知使用者型別：" + userType);
    }

    private static String generateAccessToken() {
        return IdUtil.fastSimpleUUID();
    }

    private static String generateRefreshToken() {
        return IdUtil.fastSimpleUUID();
    }

    @Override
    public Integer cleanRefreshToken(Integer exceedDay, Integer deleteLimit) {
        int count = 0;
        LocalDateTime expireDate = LocalDateTime.now().minusDays(exceedDay);
        // 迴圈刪除，直到沒有滿足條件的資料
        for (int i = 0; i < Short.MAX_VALUE; i++) {
            int deleteCount = oauth2RefreshTokenMapper.deleteByExpiresTimeLt(expireDate, deleteLimit);
            count += deleteCount;
            // 達到刪除預期條數，說明到底了
            if (deleteCount < deleteLimit) {
                break;
            }
        }
        return count;
    }

    @Override
    public Integer cleanAccessToken(Integer exceedDay, Integer deleteLimit) {
        int count = 0;
        LocalDateTime expireDate = LocalDateTime.now().minusDays(exceedDay);
        // 迴圈刪除，直到沒有滿足條件的資料
        for (int i = 0; i < Short.MAX_VALUE; i++) {
            int deleteCount = oauth2AccessTokenMapper.deleteByExpiresTimeLt(expireDate, deleteLimit);
            count += deleteCount;
            // 達到刪除預期條數，說明到底了
            if (deleteCount < deleteLimit) {
                break;
            }
        }
        return count;
    }
}
