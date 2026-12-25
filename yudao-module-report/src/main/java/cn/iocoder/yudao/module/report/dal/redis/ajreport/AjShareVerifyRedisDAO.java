package cn.iocoder.yudao.module.report.dal.redis.ajreport;

import cn.hutool.core.util.NumberUtil;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;

import static cn.iocoder.yudao.module.report.dal.redis.RedisKeyConstants.AJ_SHARE_VERIFY_FAIL;

/**
 * 分享碼輸錯次數的 Redis DAO
 *
 * @author 芋道原始碼
 */
@Repository
public class AjShareVerifyRedisDAO {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * @return 目前累計輸錯次數，沒有記錄為 0
     */
    public long getFailureCount(String shareCode) {
        String value = stringRedisTemplate.opsForValue().get(formatKey(shareCode));
        return NumberUtil.isLong(value) ? Long.parseLong(value) : 0L;
    }

    /**
     * 輸錯次數加一
     *
     * 第一次輸錯時開始計時（視窗為鎖定時長）；累計達到上限後重新整理過期時間，鎖定從這一刻起持續 lockSeconds
     *
     * @param shareCode   分享編碼
     * @param maxFailures 最多允許輸錯的次數
     * @param lockSeconds 鎖定時長，單位：秒
     * @return 加一後的累計次數
     */
    public long increaseFailure(String shareCode, int maxFailures, int lockSeconds) {
        String key = formatKey(shareCode);
        Long count = stringRedisTemplate.opsForValue().increment(key);
        long result = count == null ? 1L : count;
        if (result == 1L || result >= maxFailures) {
            stringRedisTemplate.expire(key, Duration.ofSeconds(lockSeconds));
        }
        return result;
    }

    /**
     * 口令正確後清零
     */
    public void clearFailure(String shareCode) {
        stringRedisTemplate.delete(formatKey(shareCode));
    }

    private static String formatKey(String shareCode) {
        return String.format(AJ_SHARE_VERIFY_FAIL, shareCode);
    }

}
