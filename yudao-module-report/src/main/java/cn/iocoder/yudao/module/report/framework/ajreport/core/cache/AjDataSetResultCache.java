package cn.iocoder.yudao.module.report.framework.ajreport.core.cache;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * AJ 資料集結果快取（AF.07）：按資料集的 cacheTime（秒）快取取數結果，預設 0 不快取；
 * 對應 AJ-Report Pro 的 report_data_set.cache_time（Pro 只有欄位和「快取時長，預設兩分鐘」的註解，公開取數鏈沒有使用）
 *
 * 儲存：目前節點記憶體，複用宿主 yudao-common 的 Guava Cache（同 CacheUtils），按總行數限容、最久未用淘汰。
 * 為什麼不放 Redis？結果行裡是 JDBC 返回的 Timestamp、BigDecimal、byte[] 等物件，經 JSON 序列化後型別會變（如時間變成數字），
 * 之後的大屏時間軸、Excel 單元格格式按型別處理，結果會和不走快取時不同；
 * 多節點各自快取時，鍵裡帶資料集、資料來源的版本號和定義摘要（每次取數都從庫裡讀），任一節點改動後其它節點同樣取不到舊結果，
 * 不需要跨節點通知；本節點的 {@link #invalidateDataSet}、{@link #invalidateDataSource} 只是提前釋放記憶體
 *
 * 鍵由呼叫方（AjDataSetServiceImpl）按租戶、資料集版本與定義、資料來源版本與配置、登入身份與登入使用者變數、請求引數（含分頁）、
 * 是否要求總數計算摘要，這裡只按鍵存取；生效範圍（哪些取數會走快取）見 AjDataSetServiceImpl#buildResultCacheKey
 *
 * 存取都複製：呼叫方之後改動返回的行（如大屏按時間軸補點、Excel 展開）不會影響快取裡的結果，快取的結果也不會被後來的取數改動
 *
 * @author 芋道原始碼
 */
@Component
@Slf4j
public class AjDataSetResultCache {

    /**
     * 快取配置：單條行數上限、總行數上限、時長上限，見 yudao.report.ajreport.cache
     */
    private final AjReportProperties.Cache properties;

    /**
     * 快取：鍵 → 結果；按總行數（每條行數 + 1）限容，最久未用淘汰
     */
    private final Cache<String, Entry> cache;

    public AjDataSetResultCache(AjReportProperties properties) {
        this.properties = properties.getCache();
        this.cache = CacheBuilder.newBuilder()
                .maximumWeight(this.properties.getMaxTotalRows())
                .weigher((String key, Entry entry) -> entry.rows.size() + 1)
                // 各條按自己的時長過期（見 get），這裡按上限兜底清理
                .expireAfterWrite(Math.max(this.properties.getMaxTtlSeconds(), 1), TimeUnit.SECONDS)
                .build();
    }

    /**
     * 實際生效的快取時長：資料集配置的 cacheTime 與全域性上限取小；任一為 0（或資料集為空）時不快取
     *
     * @param cacheTime 資料集配置的快取時長，單位：秒
     * @return 快取時長，單位：秒；0 表示不快取
     */
    public int getTtlSeconds(Integer cacheTime) {
        if (cacheTime == null || cacheTime <= 0 || properties.getMaxTtlSeconds() <= 0) {
            return 0;
        }
        return Math.min(cacheTime, properties.getMaxTtlSeconds());
    }

    /**
     * 取快取的結果
     *
     * @param key 鍵
     * @return 結果的副本；沒有或已過期時為 null
     */
    public PageResult<JSONObject> get(String key) {
        // 1. 查詢：沒有快取時返回 null
        Entry entry = cache.getIfPresent(key);
        if (entry == null) {
            return null;
        }
        // 2. 已過各條自己的時長（Guava 只按上限統一過期）時移除，按沒有快取處理
        if (System.nanoTime() - entry.expireAt >= 0) {
            cache.invalidate(key);
            return null;
        }
        // 3. 返回副本：呼叫方改動返回的行不影響快取
        return new PageResult<>(copyRows(entry.rows), entry.total);
    }

    /**
     * 快取結果：行數超過 max-entry-rows 時不快取
     *
     * @param key          鍵
     * @param dataSetId    資料集編號，用於資料集改動時釋放
     * @param dataSourceId 資料來源編號，用於資料來源改動時釋放
     * @param ttlSeconds   快取時長，見 {@link #getTtlSeconds(Integer)}
     * @param result       結果，存入副本
     */
    public void put(String key, Long dataSetId, Long dataSourceId, int ttlSeconds, PageResult<JSONObject> result) {
        // 1. 不快取：時長為 0，或沒有結果
        if (ttlSeconds <= 0 || result == null) {
            return;
        }
        // 2. 行數超過單條上限時不快取，避免一條大結果擠掉其它快取
        List<JSONObject> rows = result.getList() == null ? Collections.emptyList() : result.getList();
        if (rows.size() > properties.getMaxEntryRows()) {
            log.debug("[put][資料集({}) 結果 {} 行，超過 max-entry-rows，不快取]", dataSetId, rows.size());
            return;
        }
        // 3. 存入副本：過期時刻按本條的時長計算；呼叫方之後改動結果不影響快取
        long expireAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(ttlSeconds);
        Entry entry = new Entry(dataSetId, dataSourceId, expireAt, copyRows(rows), result.getTotal());
        cache.put(key, entry);
    }

    /**
     * 資料集修改、刪除後釋放它的快取
     */
    public void invalidateDataSet(Long dataSetId) {
        cache.asMap().values().removeIf(entry -> Objects.equals(entry.dataSetId, dataSetId));
    }

    /**
     * 資料來源修改、刪除後釋放引用它的資料集的快取
     */
    public void invalidateDataSource(Long dataSourceId) {
        cache.asMap().values().removeIf(entry -> Objects.equals(entry.dataSourceId, dataSourceId));
    }

    /**
     * 釋放全部快取，用於測試、運維
     */
    public void invalidateAll() {
        cache.invalidateAll();
    }

    /**
     * 目前快取的條數，用於測試
     */
    public long size() {
        cache.cleanUp();
        return cache.size();
    }

    private static List<JSONObject> copyRows(List<JSONObject> rows) {
        List<JSONObject> copy = new ArrayList<>(rows.size());
        for (JSONObject row : rows) {
            copy.add(row == null ? null : (JSONObject) copyValue(row));
        }
        return copy;
    }

    /**
     * 複製一個值：物件、陣列逐層複製，Date（含 Timestamp）、byte[] 複製，其餘（字串、數字等不可變值）原樣
     */
    @SuppressWarnings("unchecked")
    private static Object copyValue(Object value) {
        if (value instanceof Map) {
            Map<String, Object> map = new LinkedHashMap<>();
            ((Map<Object, Object>) value).forEach((k, v) -> map.put(k == null ? null : k.toString(), copyValue(v)));
            return value instanceof JSONObject ? new JSONObject(map) : map;
        }
        if (value instanceof List) {
            List<Object> list = new ArrayList<>(((List<?>) value).size());
            ((List<?>) value).forEach(item -> list.add(copyValue(item)));
            return value instanceof JSONArray ? new JSONArray(list) : list;
        }
        if (value instanceof byte[]) {
            return ((byte[]) value).clone();
        }
        if (value instanceof Date) {
            return ((Date) value).clone();
        }
        return value;
    }

    /**
     * 快取的一條結果
     */
    @AllArgsConstructor
    private static final class Entry {

        /**
         * 資料集編號，資料集改動時按它釋放
         */
        private final Long dataSetId;
        /**
         * 資料來源編號，資料來源改動時按它釋放
         */
        private final Long dataSourceId;
        /**
         * 過期時刻，System.nanoTime()
         */
        private final long expireAt;
        /**
         * 結果行的副本
         */
        private final List<JSONObject> rows;
        /**
         * 總數
         */
        private final Long total;

    }

}
