package cn.iocoder.yudao.framework.ratelimiter.core.redis;

import cn.hutool.core.util.ObjUtil;
import lombok.AllArgsConstructor;
import org.redisson.api.*;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 限流 Redis DAO
 *
 * @author 芋道原始碼
 */
@AllArgsConstructor
public class RateLimiterRedisDAO {

    /**
     * 限流操作
     *
     * KEY 格式：rate_limiter:%s // 引數由 @RateLimiter 指定的 RateLimiterKeyResolver 生成
     * VALUE 格式：Hash，由 Redisson RRateLimiter 維護限流配置
     * 過期時間：初始化或按新配置重設時設為一個限流視窗；配置相同直接複用時不續期
     */
    private static final String RATE_LIMITER = "rate_limiter:%s";

    private final RedissonClient redissonClient;

    public Boolean tryAcquire(String key, int count, int time, TimeUnit timeUnit) {
        // 1. 獲得 RRateLimiter，並設定 rate 速率
        RRateLimiter rateLimiter = getRRateLimiter(key, count, time, timeUnit);
        // 2. 嘗試取得 1 個
        return rateLimiter.tryAcquire();
    }

    private static String formatKey(String key) {
        return String.format(RATE_LIMITER, key);
    }

    /**
     * 獲得限流器，並按本次註解配置初始化或重設速率
     *
     * 1. 讀不到配置時用 trySetRate 初始化。它只在尚無配置時寫入；併發時可能返回 false、保留其它請求寫入的配置，
     *    這裡不檢查返回值、也不回讀驗證，隨後同樣把過期時間設為本次的一個視窗
     * 2. 已有配置且型別為 OVERALL、速率和視窗都相同時直接複用，不續期
     * 3. 配置不同時用 setRate 按本次配置重設，並把過期時間設為一個視窗
     * 設定過期時間是為了避免長期不用的限流器殘留在 Redis 中
     */
    private RRateLimiter getRRateLimiter(String key, long count, int time, TimeUnit timeUnit) {
        String redisKey = formatKey(key);
        RRateLimiter rateLimiter = redissonClient.getRateLimiter(redisKey);
        long rateInterval = timeUnit.toSeconds(time);
        Duration duration = Duration.ofSeconds(rateInterval);
        // 1. 如果不存在，設定 rate 速率
        RateLimiterConfig config = rateLimiter.getConfig();
        if (config == null) {
            rateLimiter.trySetRate(RateType.OVERALL, count, duration);
            // 原因參見 https://t.zsxq.com/lcR0W
            rateLimiter.expire(duration);
            return rateLimiter;
        }
        // 2. 如果存在，並且配置相同，則直接返回
        if (config.getRateType() == RateType.OVERALL
                && ObjUtil.equals(config.getRate(), count)
                && ObjUtil.equals(config.getRateInterval(), TimeUnit.SECONDS.toMillis(rateInterval))) {
            return rateLimiter;
        }
        // 3. 如果存在，並且配置不同，則進行新建
        rateLimiter.setRate(RateType.OVERALL, count, duration);
        // 原因參見 https://t.zsxq.com/lcR0W
        rateLimiter.expire(duration);
        return rateLimiter;
    }

}
