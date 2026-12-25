package cn.iocoder.yudao.module.report.service.ajreport.share;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTPayload;
import cn.hutool.jwt.JWTValidator;
import cn.hutool.jwt.signers.JWTSigner;
import cn.hutool.jwt.signers.JWTSignerUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardGetDataReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareInfoRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.share.AjShareDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.share.AjShareMapper;
import cn.iocoder.yudao.module.report.dal.redis.ajreport.AjShareVerifyRedisDAO;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.service.ajreport.dashboard.AjDashboardService;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportService;
import jakarta.annotation.Resource;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;

/**
 * AJ 報表分享 Service 實現類（匿名訪問端）
 *
 * 安全約定：
 * 1. 每次匿名請求都重新查庫驗證，任何一項不滿足統一返回 {@code AJ_SHARE_LINK_INVALID}，不區分原因
 * 2. 分享碼用常量時間比較；輸錯次數在 Redis 裡按分享編碼計數，超限後鎖定
 * 3. 大屏取數的資料集必須是該報表已儲存元件引用的資料集
 * 4. 取數按匿名處理：資料集的登入使用者變數為空，不採用請求裡碰巧帶著的宿主登入身份，也不接受請求偽造的同名引數；
 *    請求引數只保留資料集宣告的引數和分頁引數（AjDataSetServiceImpl#filterShareContext）
 * 5. 租戶只按庫裡的分享記錄定位，不採用請求頭裡的租戶編號；租戶禁用、過期時同樣返回「連結已失效」，不透露租戶資訊
 *
 * 訪問權杖是 Hutool JWT（HS256）。載荷：
 * shareId、shareCode、reportCode、reportId（report_aj_report.id）、seed（分享記錄 token_seed 列的 SHA-256 前
 * {@value #SEED_DIGEST_LENGTH} 位）、簽發時間、過期時間。權杖只證明「透過了分享碼驗證」，每次請求仍須重新查庫
 *
 * 簽名金鑰：配置了 {@code yudao.report.ajreport.share.token-secret} 時用它；沒有配置時，用每條分享私有的隨機
 * token_seed 派生（見 {@link #buildJWTSigner(String)}），同一個庫的各節點、重啟前後一致，不同分享的權杖互不認可。
 * 驗證時先按權杖裡的 shareId 精確查出分享（這時 shareId 還沒認證，只用於定位），取它的種子驗證簽名，透過後才採用載荷
 *
 * @author 芋道原始碼
 */
@Service
public class AjShareAccessServiceImpl implements AjShareAccessService {

    /**
     * 種子摘要的長度（十六進位制字元數）
     */
    static final int SEED_DIGEST_LENGTH = 32;

    /**
     * 權杖載荷：分享編號
     */
    private static final String CLAIM_SHARE_ID = "shareId";
    /**
     * 權杖載荷：分享編碼
     */
    private static final String CLAIM_SHARE_CODE = "shareCode";
    /**
     * 權杖載荷：報表編碼
     */
    private static final String CLAIM_REPORT_CODE = "reportCode";
    /**
     * 權杖載荷：報表編號
     */
    private static final String CLAIM_REPORT_ID = "reportId";
    /**
     * 權杖載荷：分享記錄 token_seed 的摘要，驗證時與庫裡的種子比對
     */
    private static final String CLAIM_SEED = "seed";

    @Resource
    private AjShareMapper shareMapper;
    @Resource
    private AjReportService reportService;
    @Resource
    private AjDashboardService dashboardService;

    @Resource
    private AjShareVerifyRedisDAO shareVerifyRedisDAO;

    @Resource
    private AjReportProperties properties;

    /**
     * 宿主關閉多租戶（yudao.tenant.enable = false）時沒有該 Bean，此時不驗證租戶
     */
    @Autowired(required = false)
    private TenantFrameworkService tenantFrameworkService;

    @Override
    public AjShareInfoRespVO getShareInfo(String shareCode) {
        AjShareDO share = getAvailableShare(shareCode);
        AjReportDO report = getAvailableReport(share);
        return new AjShareInfoRespVO(report.getType(), report.getName(),
                StrUtil.isNotEmpty(share.getPassword()));
    }

    @Override
    public AjShareVerifyRespVO verify(AjShareVerifyReqVO reqVO) {
        // 1. 驗證分享、報表可用
        AjShareDO share = getAvailableShare(reqVO.getCode());
        AjReportDO report = getAvailableReport(share);

        // 2. 驗證分享碼：有分享碼才驗證，先看是否已鎖定，再常量時間比較
        if (StrUtil.isNotEmpty(share.getPassword())) {
            int maxFailures = properties.getShare().getVerifyMaxFailures();
            if (shareVerifyRedisDAO.getFailureCount(share.getCode()) >= maxFailures) {
                throw exception(AJ_SHARE_VERIFY_LOCKED); // 鎖定期間，即使分享碼正確也拒絕
            }
            if (!constantTimeEquals(share.getPassword(), reqVO.getPassword())) {
                long failures = shareVerifyRedisDAO.increaseFailure(share.getCode(), maxFailures,
                        properties.getShare().getVerifyLockSeconds());
                throw exception(failures >= maxFailures ? AJ_SHARE_VERIFY_LOCKED : AJ_SHARE_VERIFY_FAILED);
            }
            shareVerifyRedisDAO.clearFailure(share.getCode());
        }

        // 3. 簽發訪問權杖：不晚於分享本身的過期時間
        long ttl = resolveTtlSeconds(share);
        if (ttl <= 0) {
            throw exception(AJ_SHARE_LINK_INVALID);
        }
        return new AjShareVerifyRespVO(createAccessToken(share, report.getId(), ttl), ttl);
    }

    @Override
    public AjReportDO validateAccess(String accessToken, String expectedReportType) {
        return validateAccess(accessToken, Collections.singletonList(expectedReportType));
    }

    @Override
    public AjReportDO validateDocumentAccess(String accessToken) {
        return validateAccess(accessToken, AjReportTypeEnum.DOCUMENT_TYPES);
    }

    private AjReportDO validateAccess(String accessToken, Collection<String> expectedReportTypes) {
        // 1. 按權杖裡的 shareId 查出目前租戶的分享，用它的種子驗證簽名、解析訪問權杖
        Long shareId = getUnverifiedShareId(accessToken);
        AjShareDO share = shareId == null ? null : shareMapper.selectById(shareId);
        AccessTokenPayload payload = share == null ? null : parseAccessToken(accessToken, share.getTokenSeed());
        if (payload == null) {
            throw exception(AJ_SHARE_LINK_INVALID);
        }

        // 2.1 驗證分享仍可用，且與權杖一致
        if (!isShareAvailable(share)
                || ObjUtil.notEqual(share.getCode(), payload.getShareCode())
                || ObjUtil.notEqual(share.getReportCode(), payload.getReportCode())
                || !constantTimeEquals(digestSeed(share.getTokenSeed()), payload.getSeed())) {
            throw exception(AJ_SHARE_LINK_INVALID);
        }
        // 2.2 驗證報表仍可用（型別等於分享建立時的型別），且與權杖、期望型別一致
        AjReportDO report = getAvailableReport(share);
        if (ObjUtil.notEqual(report.getId(), payload.getReportId())
                || !expectedReportTypes.contains(report.getType())) {
            throw exception(AJ_SHARE_LINK_INVALID);
        }
        return report;
    }

    @Override
    public AjDashboardDesignRespVO getDashboard(String accessToken) {
        AjReportDO report = validateAccess(accessToken, AjReportTypeEnum.SCREEN.getType());
        return dashboardService.getDashboardForShare(report.getId());
    }

    @Override
    public List<Map<String, Object>> getDashboardData(String accessToken, AjDashboardGetDataReqVO reqVO) {
        // 1. 驗證訪問權杖、資料集範圍
        validateDashboardDataAccess(accessToken, reqVO);

        // 2. 取數：時間軸補全的點數有上限
        return dashboardService.getChartDataListForShare(reqVO);
    }

    @Override
    public PageResult<Map<String, Object>> getDashboardDataPage(String accessToken, AjDashboardGetDataReqVO reqVO) {
        // 1. 驗證訪問權杖、資料集範圍
        validateDashboardDataAccess(accessToken, reqVO);

        // 2. 表格元件分頁取數
        return dashboardService.getChartDataPageForShare(reqVO);
    }

    /**
     * 驗證匿名大屏取數：訪問權杖對應一個有效的大屏分享，資料集必須是這張大屏登記過的（儲存設計時由元件推導）
     */
    private void validateDashboardDataAccess(String accessToken, AjDashboardGetDataReqVO reqVO) {
        // 1. 驗證訪問權杖
        AjReportDO report = validateAccess(accessToken, AjReportTypeEnum.SCREEN.getType());
        // 2. 驗證資料集：用驗證權杖時讀到的那一行的登記，不再按編碼另查
        if (reqVO.getSetCode() == null || !CollUtil.contains(report.getSetCodes(), reqVO.getSetCode())) {
            throw exception(AJ_SHARE_DATA_SET_NOT_ALLOWED);
        }
    }

    /**
     * 按分享編碼取可用的分享：存在（未邏輯刪除）、未過期；否則統一拋「連結已失效」
     */
    private AjShareDO getAvailableShare(String shareCode) {
        AjShareDO share = StrUtil.isEmpty(shareCode) ? null : shareMapper.selectByCode(shareCode);
        if (!isShareAvailable(share)) {
            throw exception(AJ_SHARE_LINK_INVALID);
        }
        return share;
    }

    /**
     * 分享沒有啟停狀態：已刪除（撤銷）的查不到，即為 null；只需再判斷是否過期
     */
    private static boolean isShareAvailable(AjShareDO share) {
        return share != null
                && share.getExpireTime() != null && share.getExpireTime().isAfter(LocalDateTime.now());
    }

    /**
     * 取分享對應的可用報表：同編碼的報表存在、啟用，且型別等於分享建立時記錄的型別；否則統一拋「連結已失效」
     *
     * 分享記錄沒有型別（升級前建立的舊分享）時不可存取，不按目前報表的型別補繫結。
     * 報表經 AjReportService 刪除時它的分享已一併撤銷，同編碼重建後舊連結查不到分享；
     * 已簽發的權杖另按報表編號驗證（見 {@link #validateAccess}），是不依賴撤銷的底層防線
     */
    private AjReportDO getAvailableReport(AjShareDO share) {
        AjReportDO report = reportService.getReportByCode(share.getReportCode());
        if (report == null || !CommonStatusEnum.isEnable(report.getStatus())
                || StrUtil.isEmpty(share.getReportType()) || ObjUtil.notEqual(report.getType(), share.getReportType())) {
            throw exception(AJ_SHARE_LINK_INVALID);
        }
        return report;
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        return MessageDigest.isEqual(StrUtil.nullToEmpty(expected).getBytes(StandardCharsets.UTF_8),
                StrUtil.nullToEmpty(actual).getBytes(StandardCharsets.UTF_8));
    }

    // ========== 訪問權杖 ==========

    /**
     * 訪問權杖的載荷
     */
    @Data
    @AllArgsConstructor
    private static class AccessTokenPayload {

        /**
         * 分享編號，關聯 {@link AjShareDO#getId()}
         */
        private Long shareId;
        /**
         * 分享編碼，關聯 {@link AjShareDO#getCode()}；訪問時與編號一起比對庫裡的分享
         */
        private String shareCode;
        /**
         * 報表編碼
         */
        private String reportCode;
        /**
         * 報表目錄編號：同編碼的報表刪除後重建，編號不同，舊權杖隨之失效
         */
        private Long reportId;
        /**
         * 種子摘要：分享記錄 token_seed 的 SHA-256 前 {@value #SEED_DIGEST_LENGTH} 位，見 {@link #digestSeed(String)}
         */
        private String seed;

    }

    /**
     * 計算訪問權杖的有效期：不超過配置的權杖有效期，也不超過分享本身的剩餘有效期
     *
     * @param share 分享記錄
     * @return 訪問權杖的有效秒數：配置的權杖有效期與分享剩餘有效期的較小值；分享已過期時 ≤ 0
     */
    private long resolveTtlSeconds(AjShareDO share) {
        long remaining = share.getExpireTime() == null ? 0
                : Duration.between(LocalDateTime.now(), share.getExpireTime()).getSeconds();
        return Math.min(properties.getShare().getAccessTokenTtlSeconds(), remaining);
    }

    /**
     * 簽發訪問權杖
     *
     * @param share      分享記錄
     * @param reportId   報表目錄編號
     * @param ttlSeconds 有效秒數，見 {@link #resolveTtlSeconds(AjShareDO)}
     * @return 訪問權杖
     */
    String createAccessToken(AjShareDO share, Long reportId, long ttlSeconds) {
        // 未配置全域性金鑰、且歷史或異常記錄的種子為空時，無法簽名，按連結失效處理
        JWTSigner signer = buildJWTSigner(share.getTokenSeed());
        if (signer == null) {
            throw exception(AJ_SHARE_LINK_INVALID);
        }
        Date now = new Date();
        return JWT.create()
                .setPayload(CLAIM_SHARE_ID, share.getId())
                .setPayload(CLAIM_SHARE_CODE, share.getCode())
                .setPayload(CLAIM_REPORT_CODE, share.getReportCode())
                .setPayload(CLAIM_REPORT_ID, reportId)
                .setPayload(CLAIM_SEED, digestSeed(share.getTokenSeed()))
                .setIssuedAt(now)
                .setExpiresAt(new Date(now.getTime() + ttlSeconds * 1000))
                .setSigner(signer)
                .sign();
    }

    /**
     * 不驗證簽名，讀取權杖裡的 shareId：只用於精確定位分享記錄，取到它的種子後再驗證簽名，不能當作已認證的值
     *
     * @param token 訪問權杖
     * @return 分享編號；權杖為空、格式錯誤時返回 null
     */
    private static Long getUnverifiedShareId(String token) {
        if (StrUtil.isBlank(token)) {
            return null;
        }
        try {
            Object shareId = JWT.of(token).getPayload(CLAIM_SHARE_ID);
            return Convert.toLong(shareId);
        } catch (RuntimeException ex) {
            // 格式錯誤一律視為無效
            return null;
        }
    }

    /**
     * 驗證簽名、演算法和有效期，並解析載荷
     *
     * @param token 訪問權杖
     * @param tokenSeed 權杖裡 shareId 對應分享的 token_seed，未配置全域性金鑰時用於派生簽名金鑰
     * @return 載荷；權杖為空、被篡改、演算法不符、已過期、載荷不全時返回 null
     */
    private AccessTokenPayload parseAccessToken(String token, String tokenSeed) {
        JWTSigner signer = buildJWTSigner(tokenSeed);
        if (StrUtil.isBlank(token) || signer == null) {
            return null;
        }
        try {
            JWTValidator.of(token).validateAlgorithm(signer).validateDate(new Date());
            JWT jwt = JWT.of(token);
            if (jwt.getPayload(JWTPayload.EXPIRES_AT) == null) {
                return null;
            }
            AccessTokenPayload payload = new AccessTokenPayload(Convert.toLong(jwt.getPayload(CLAIM_SHARE_ID)),
                    Convert.toStr(jwt.getPayload(CLAIM_SHARE_CODE)), Convert.toStr(jwt.getPayload(CLAIM_REPORT_CODE)),
                    Convert.toLong(jwt.getPayload(CLAIM_REPORT_ID)), Convert.toStr(jwt.getPayload(CLAIM_SEED)));
            if (ObjUtil.hasNull(payload.getShareId(), payload.getShareCode(), payload.getReportCode(),
                    payload.getReportId(), payload.getSeed())) {
                return null;
            }
            return payload;
        } catch (RuntimeException ex) { // 簽名不符、格式錯誤、過期等一律視為無效
            return null;
        }
    }

    /**
     * @param seed token_seed 列裡的隨機權杖種子
     * @return 種子的 SHA-256 摘要前 {@value #SEED_DIGEST_LENGTH} 位（十六進位制）
     */
    static String digestSeed(String seed) {
        return DigestUtil.sha256Hex(StrUtil.nullToEmpty(seed)).substring(0, SEED_DIGEST_LENGTH);
    }

    /**
     * 構建簽名器（HS256）：配置了全域性金鑰時用它；否則用分享私有的 token_seed 派生
     *
     * 派生金鑰 = SHA-256({@link AjReportProperties.Share#TOKEN_SIGNING_KEY_DOMAIN} + 原始種子)。種子是 32 位元組安全隨機數，只存在庫裡，
     * 不出現在響應、日誌、權杖中；權杖裡的 seed 是對原始種子單獨做的 SHA-256 摘要，與這裡的輸入不同，不能用來推出簽名金鑰
     *
     * @param tokenSeed 分享的 token_seed
     * @return 簽名器；未配置全域性金鑰且種子為空時返回 null
     */
    private JWTSigner buildJWTSigner(String tokenSeed) {
        // 情況一：配置了全域性金鑰，所有分享共用它簽名（原有契約）
        String tokenSecret = properties.getShare().getTokenSecret();
        if (tokenSecret != null) {
            return JWTSignerUtil.hs256(tokenSecret.getBytes(StandardCharsets.UTF_8));
        }
        // 情況二：未配置全域性金鑰，用分享的種子派生；歷史或異常記錄的種子為空時無法簽名
        if (StrUtil.isBlank(tokenSeed)) {
            return null;
        }
        return JWTSignerUtil.hs256(DigestUtil.sha256(AjReportProperties.Share.TOKEN_SIGNING_KEY_DOMAIN + tokenSeed));
    }

    // ========== 多租戶 ==========

    @Override
    public Long getTenantIdByShareCode(String shareCode) {
        // 1. 匿名訪問沒有可信的租戶：忽略租戶，按編碼查分享（仍排除已刪除的）
        AjShareDO share = StrUtil.isEmpty(shareCode) ? null
                : TenantUtils.executeIgnore(() -> shareMapper.selectByCode(shareCode));

        // 2. 按分享記錄的租戶驗證租戶可用
        return validateShareTenant(share != null ? share.getTenantId() : null);
    }

    @Override
    public Long getTenantIdByAccessToken(String accessToken) {
        // 1. 按權杖裡的 shareId 精確查出分享：shareId 還沒認證，只用於定位；忽略租戶，仍排除已刪除的
        Long shareId = getUnverifiedShareId(accessToken);
        AjShareDO share = shareId == null ? null : TenantUtils.executeIgnore(() -> shareMapper.selectById(shareId));

        // 2. 用該分享的種子驗證簽名、演算法、有效期：透過後才採用分享的租戶
        if (share == null || parseAccessToken(accessToken, share.getTokenSeed()) == null) {
            throw exception(AJ_SHARE_LINK_INVALID);
        }

        // 3. 按分享記錄的租戶驗證租戶可用；切換租戶後，呼叫方仍須 validateAccess 完整驗證
        return validateShareTenant(share.getTenantId());
    }

    /**
     * 驗證分享所屬的租戶可用：不存在、禁用、過期，統一拋「連結已失效」
     */
    private Long validateShareTenant(Long tenantId) {
        if (tenantId == null) {
            throw exception(AJ_SHARE_LINK_INVALID);
        }
        if (tenantFrameworkService != null) {
            try {
                tenantFrameworkService.validTenant(tenantId);
            } catch (RuntimeException ex) {
                throw exception(AJ_SHARE_LINK_INVALID);
            }
        }
        return tenantId;
    }

}
