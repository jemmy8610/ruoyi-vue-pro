package cn.iocoder.yudao.framework.common.util.cache;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;

import java.time.Duration;
import java.util.concurrent.Executors;

/**
 * Cache 工具類
 *
 * @author 芋道原始碼
 */
public class CacheUtils {

    /**
     * 非同步重新整理的 LoadingCache 最大快取數量
     *
     * @see <a href="">本地快取 CacheUtils 工具類建議</a>
     */
    private static final Integer CACHE_MAX_SIZE = 10000;

    /**
     * 構建非同步重新整理的 LoadingCache 物件
     *
     * 注意：如果你的快取和 ThreadLocal 有關係，要麼自己處理 ThreadLocal 的傳遞，要麼使用 {@link #buildCache(Duration, CacheLoader)} 方法
     *
     * 或者簡單理解：
     * 1、和“人”相關的，使用 {@link #buildCache(Duration, CacheLoader)} 方法
     * 2、和“全域性”、“系統”相關的，使用目前快取方法
     *
     * @param duration 過期時間
     * @param loader  CacheLoader 物件
     * @return LoadingCache 物件
     */
    public static <K, V> LoadingCache<K, V> buildAsyncReloadingCache(Duration duration, CacheLoader<K, V> loader) {
        return CacheBuilder.newBuilder()
                .maximumSize(CACHE_MAX_SIZE)
                // 只阻塞目前資料載入執行緒，其他執行緒返回舊值
                .refreshAfterWrite(duration)
                // 透過 asyncReloading 實現全非同步載入，包括 refreshAfterWrite 被阻塞的載入執行緒
                .build(CacheLoader.asyncReloading(loader, Executors.newCachedThreadPool())); // TODO 芋艿：可能要思考下，未來要不要做成可配置
    }

    /**
     * 構建同步重新整理的 LoadingCache 物件
     *
     * @param duration 過期時間
     * @param loader  CacheLoader 物件
     * @return LoadingCache 物件
     */
    public static <K, V> LoadingCache<K, V> buildCache(Duration duration, CacheLoader<K, V> loader) {
        return CacheBuilder.newBuilder()
                .maximumSize(CACHE_MAX_SIZE)
                // 只阻塞目前資料載入執行緒，其他執行緒返回舊值
                .refreshAfterWrite(duration)
                .build(loader);
    }

}
