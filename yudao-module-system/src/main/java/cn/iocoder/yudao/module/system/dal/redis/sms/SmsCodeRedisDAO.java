package cn.iocoder.yudao.module.system.dal.redis.sms;

import cn.hutool.core.date.DateUtil;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;

import static cn.hutool.core.date.DatePattern.PURE_DATE_PATTERN;
import static cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants.SMS_CODE_SEND_IP_COUNT;
import static cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants.SMS_CODE_SEND_IP_HOUR_COUNT;
import static cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants.SMS_CODE_VALIDATE_COUNT;

/**
 * 簡訊驗證碼的 RedisDAO
 *
 * 1. 驗證次數：按驗證碼記錄計數，每次驗證先預佔一次，驗證正確時歸還、錯誤時保留，達到上限後該驗證碼作廢；
 *    重新傳送會生成新的驗證碼記錄，因此重新計數
 * 2. IP 傳送數量：按自然日、自然小時跨手機號碼累計，達到任一上限後拒絕傳送
 *
 * 次數透過 Lua 指令碼原子預佔，併發請求不會超過上限。
 *
 * @author 芋道原始碼
 */
@Repository
public class SmsCodeRedisDAO {

    /**
     * IP 傳送數量的有效期，覆蓋當日剩餘時間即可
     */
    private static final Duration SEND_IP_COUNT_TIMEOUT = Duration.ofDays(1);
    /**
     * IP 每小時傳送數量的有效期，覆蓋目前小時剩餘時間即可
     */
    private static final Duration SEND_IP_HOUR_COUNT_TIMEOUT = Duration.ofHours(1);
    /**
     * IP 每小時傳送數量的時間格式，按自然小時分桶
     */
    private static final String SEND_IP_HOUR_PATTERN = "yyyyMMddHH";

    // DONE @AI：評估過 Redisson，不簡化。RRateLimiter 是權杖桶，不能歸還許可（正確驗證不消耗次數），
    // 也無法對齊自然日、自然小時，且每次需讀取或設定速率配置，狀態和請求更多；RAtomicLong 的自增、設定有效期、
    // 超限回滾、歸還是多次獨立請求，不是原子操作，歸還時還可能把已過期的 Key 以無有效期的方式重新建立。
    // 保留下面兩段簡短的 Lua 指令碼，一次請求原子完成預佔或歸還
    /**
     * 預佔次數的指令碼：ARGV 依次為上限、有效期秒數；首次計數時設定有效期，超過上限時回滾並返回 0
     */
    private static final RedisScript<Long> RESERVE_SCRIPT = new DefaultRedisScript<>(
            "local count = redis.call('INCR', KEYS[1])\n"
                    + "if count == 1 then\n"
                    + "    redis.call('EXPIRE', KEYS[1], ARGV[2])\n"
                    + "end\n"
                    + "if count > tonumber(ARGV[1]) then\n"
                    + "    redis.call('DECR', KEYS[1])\n"
                    + "    return 0\n"
                    + "end\n"
                    + "return 1\n", Long.class);
    /**
     * 歸還次數的指令碼：計數大於 0 時扣減，保留原有效期；已過期或不存在時不處理
     */
    private static final RedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            "if tonumber(redis.call('GET', KEYS[1]) or '0') > 0 then\n"
                    + "    return redis.call('DECR', KEYS[1])\n"
                    + "end\n"
                    + "return 0\n", Long.class);

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 預佔驗證碼的一次驗證次數
     *
     * @param id 驗證碼編號
     * @param limit 最大驗證錯誤次數
     * @param timeout 計數有效期，與驗證碼有效期一致
     * @return 是否預佔成功；已達上限時返回 false
     */
    public boolean tryReserveValidateCount(Long id, int limit, Duration timeout) {
        return tryReserve(String.format(SMS_CODE_VALIDATE_COUNT, id), limit, timeout);
    }

    /**
     * 歸還驗證碼已預佔的驗證次數
     *
     * @param id 驗證碼編號
     */
    public void releaseValidateCount(Long id) {
        release(String.format(SMS_CODE_VALIDATE_COUNT, id));
    }

    /**
     * 預佔 IP 當日的一次傳送數量
     *
     * @param ip 傳送 IP
     * @param time 傳送時間，決定所屬自然日
     * @param limit 每日傳送最大數量
     * @return 是否預佔成功；已達上限時返回 false
     */
    public boolean tryReserveSendIpDayCount(String ip, LocalDateTime time, int limit) {
        return tryReserve(formatSendIpDayKey(ip, time), limit, SEND_IP_COUNT_TIMEOUT);
    }

    /**
     * 歸還 IP 當日已預佔的一次傳送數量
     *
     * @param ip 傳送 IP
     * @param time 預佔時使用的傳送時間
     */
    public void releaseSendIpDayCount(String ip, LocalDateTime time) {
        release(formatSendIpDayKey(ip, time));
    }

    /**
     * 預佔 IP 目前小時的一次傳送數量
     *
     * @param ip 傳送 IP
     * @param time 傳送時間，決定所屬自然小時
     * @param limit 每小時傳送最大數量
     * @return 是否預佔成功；已達上限時返回 false
     */
    public boolean tryReserveSendIpHourCount(String ip, LocalDateTime time, int limit) {
        String redisKey = String.format(SMS_CODE_SEND_IP_HOUR_COUNT, DateUtil.format(time, SEND_IP_HOUR_PATTERN), ip);
        return tryReserve(redisKey, limit, SEND_IP_HOUR_COUNT_TIMEOUT);
    }

    private static String formatSendIpDayKey(String ip, LocalDateTime time) {
        return String.format(SMS_CODE_SEND_IP_COUNT, DateUtil.format(time, PURE_DATE_PATTERN), ip);
    }

    private boolean tryReserve(String redisKey, int limit, Duration timeout) {
        Long result = stringRedisTemplate.execute(RESERVE_SCRIPT, Collections.singletonList(redisKey),
                String.valueOf(limit), String.valueOf(timeout.getSeconds()));
        return result != null && result == 1;
    }

    private void release(String redisKey) {
        stringRedisTemplate.execute(RELEASE_SCRIPT, Collections.singletonList(redisKey));
    }

}
