package cn.iocoder.yudao.module.report.framework.ureport2.core.cache;

import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.report.dal.redis.ureport2.UReport2FileVersionRedisDAO;
import cn.iocoder.yudao.module.report.framework.ureport2.core.util.UReport2FileNameUtils;
import com.bstek.ureport.cache.ReportDefinitionCache;
import com.bstek.ureport.definition.ReportDefinition;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 支援多例項、按租戶隔離的 {@link ReportDefinitionCache} 實現類
 *
 * 1. 本地快取解析後的範本定義，key 為「租戶編號 + 範本名稱」，避免不同租戶的同名範本互相覆蓋；
 *    範本名稱先透過 {@link UReport2FileNameUtils#normalize(String)} 規範化，保證同一條資料庫記錄的不同寫法，共用同一份快取、版本號
 * 2. Redis 只儲存每個範本的版本號，由 {@link UReport2FileVersionRedisDAO} 維護。
 *    範本儲存、刪除時，由 UReport2FileService 先寫入資料庫、再發布新的版本號；
 *    各例項讀取時比對版本號，不一致則返回 null，由 UReport2 重新從資料庫載入、解析
 *
 * 版本號的一致性：快取中的每份範本定義，都至少與它記錄的版本號一樣新
 * 1. 讀取：UReport2 的 ReportRender 在同一執行緒內，依次呼叫 {@link #getReportDefinition(String)}（未命中）、載入並解析範本、
 *    {@link #cacheReportDefinition(String, ReportDefinition)}。所以在未命中時，記錄「載入資料庫之前」讀取到的版本號，寫入快取時使用它
 * 2. 儲存：UReport2 設計器儲存後，會快取本次解析的範本定義，所以使用本次儲存釋出的版本號，見 {@link #onFileSaved(String, String)}
 * 同名範本的併發儲存、刪除不做額外處理。
 *
 * 待寫入快取的版本號記錄在目前執行緒，由 UReport2SecurityFilter 在請求結束時呼叫 {@link #clearPendingVersions()} 清理
 *
 * @author 芋道原始碼
 */
@RequiredArgsConstructor
public class UReport2ReportDefinitionCache implements ReportDefinitionCache {

    /**
     * 目前執行緒待寫入快取的版本號，key 為 {@link #buildKey(Long, String)}，value 允許為 null（範本從未儲存、刪除過）
     *
     * 寫入快取時移除；如果範本不存在、解析失敗，未被移除的記錄在請求結束時，透過 {@link #clearPendingVersions()} 清理
     */
    private static final ThreadLocal<Map<String, String>> PENDING_VERSIONS = new ThreadLocal<>();

    /**
     * 本地快取，key 為 {@link #buildKey(Long, String)}
     */
    private final Map<String, CachedReportDefinition> reportDefinitions = new ConcurrentHashMap<>();

    private final UReport2FileVersionRedisDAO fileVersionRedisDAO;

    @Override
    public ReportDefinition getReportDefinition(String file) {
        file = UReport2FileNameUtils.normalize(file);
        Long tenantId = getTenantId();
        String key = buildKey(tenantId, file);
        // 先讀取版本號，再讀取本地快取：版本號一致，說明本地快取是最新的
        String version = fileVersionRedisDAO.get(tenantId, file);
        CachedReportDefinition cached = reportDefinitions.get(key);
        if (cached != null && Objects.equals(cached.version, version)) {
            return cached.reportDefinition;
        }
        // 未命中：記錄本次讀取到的版本號，UReport2 載入、解析範本後，寫入快取時使用
        setPendingVersion(key, version);
        return null;
    }

    @Override
    public void cacheReportDefinition(String file, ReportDefinition reportDefinition) {
        String key = buildKey(getTenantId(), UReport2FileNameUtils.normalize(file));
        Map<String, String> pendingVersions = PENDING_VERSIONS.get();
        // 沒有記錄版本號，無法判斷範本定義是否最新，所以不快取，下次讀取時重新解析
        if (pendingVersions == null || !pendingVersions.containsKey(key)) {
            return;
        }
        String version = pendingVersions.remove(key);
        if (pendingVersions.isEmpty()) {
            PENDING_VERSIONS.remove();
        }
        reportDefinitions.put(key, new CachedReportDefinition(version, reportDefinition));
    }

    /**
     * 範本儲存、併發布版本號後呼叫：移除本例項的快取
     *
     * UReport2 設計器儲存範本後，會把本次解析的範本定義寫入快取，所以記錄本次儲存釋出的版本號，供寫入快取時使用
     *
     * @param file 範本名稱，包含儲存字首
     * @param version 本次儲存釋出的版本號
     */
    public void onFileSaved(String file, String version) {
        String key = buildKey(getTenantId(), UReport2FileNameUtils.normalize(file));
        reportDefinitions.remove(key);
        setPendingVersion(key, version);
    }

    /**
     * 範本刪除後，由 UReport2FileServiceImpl 呼叫：移除本例項的快取
     *
     * UReport2 刪除範本時不會清理範本快取，並且本地快取沒有過期時間，所以需要主動移除
     *
     * @param file 範本名稱，包含儲存字首
     */
    public void onFileDeleted(String file) {
        reportDefinitions.remove(buildKey(getTenantId(), UReport2FileNameUtils.normalize(file)));
    }

    /**
     * 清理目前執行緒待寫入快取的版本號，在 UReport2 請求結束時呼叫
     */
    public static void clearPendingVersions() {
        PENDING_VERSIONS.remove();
    }

    private static void setPendingVersion(String key, String version) {
        Map<String, String> pendingVersions = PENDING_VERSIONS.get();
        if (pendingVersions == null) {
            pendingVersions = new HashMap<>();
            PENDING_VERSIONS.set(pendingVersions);
        }
        pendingVersions.put(key, version);
    }

    private static Long getTenantId() {
        return ObjUtil.defaultIfNull(TenantContextHolder.getTenantId(), TenantUtils.GLOBAL_TENANT_ID);
    }

    private static String buildKey(Long tenantId, String file) {
        return tenantId + ":" + file;
    }

    /**
     * 本地快取的範本定義，以及它對應的版本號
     *
     * @author 芋道原始碼
     */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private static class CachedReportDefinition {

        private final String version;
        private final ReportDefinition reportDefinition;

    }

}
