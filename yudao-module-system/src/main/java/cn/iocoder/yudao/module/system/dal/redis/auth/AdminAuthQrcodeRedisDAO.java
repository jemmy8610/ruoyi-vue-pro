package cn.iocoder.yudao.module.system.dal.redis.auth;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.Pair;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.system.enums.auth.AuthQrcodeStatusEnum;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.Collections;
import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants.AUTH_QRCODE;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.AUTH_QRCODE_ALREADY_CONFIRMED;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.AUTH_QRCODE_INVALID;

/**
 * 掃碼登入 RedisDAO，一個 Hash 儲存狀態、使用者編號和領取憑證摘要
 *
 * @author 芋道原始碼
 */
@Repository
public class AdminAuthQrcodeRedisDAO {

    public static final Duration EXPIRE_TIME = Duration.ofSeconds(180);

    /**
     * 建立等待確認的QR Code，並原子設定過期時間；已有編號不覆蓋。
     * KEYS[1] 為QR Code key；ARGV 依次為等待狀態、憑證摘要、有效秒數。
     */
    private static final DefaultRedisScript<Boolean> CREATE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('EXISTS', KEYS[1]) == 1 then return 0 end\n" +
            "redis.call('HSET', KEYS[1], 'status', ARGV[1], 'secretHash', ARGV[2])\n" +
            "redis.call('EXPIRE', KEYS[1], ARGV[3])\n" +
            "return 1\n", Boolean.class);

    /**
     * 等待確認時繫結使用者；同一使用者重複確認直接返回，其他使用者不能覆蓋。
     * KEYS[1] 為QR Code key；ARGV 依次為使用者編號、等待狀態、確認狀態；不重新整理 TTL。
     */
    private static final DefaultRedisScript<String> CONFIRM_SCRIPT = new DefaultRedisScript<>(
            "local status = redis.call('HGET', KEYS[1], 'status')\n" +
            "if not status then return nil end\n" +
            "if status == ARGV[3] then return redis.call('HGET', KEYS[1], 'userId') end\n" +
            "if status ~= ARGV[2] then return nil end\n" +
            "redis.call('HSET', KEYS[1], 'userId', ARGV[1], 'status', ARGV[3])\n" +
            "return ARGV[1]\n", String.class);

    /**
     * 驗證領取憑證，返回狀態和使用者；已確認時原子刪除，保證只能領取一次。
     * KEYS[1] 為QR Code key；ARGV 依次為憑證摘要、等待狀態、確認狀態。
     */
    @SuppressWarnings("unchecked") // Redis 要求 List.class；Java 無法直接表示 List<?>.class。
    private static final DefaultRedisScript<List<?>> POLL_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('HGET', KEYS[1], 'secretHash') ~= ARGV[1] then return {} end\n" +
            "local status = redis.call('HGET', KEYS[1], 'status')\n" +
            "if status == ARGV[2] then return {status} end\n" +
            "if status ~= ARGV[3] then return {} end\n" +
            "local userId = redis.call('HGET', KEYS[1], 'userId')\n" +
            "if not userId then return {} end\n" +
            "redis.call('DEL', KEYS[1])\n" +
            "return {status, userId}\n", (Class<List<?>>) (Class<?>) List.class);

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    public void create(String qrcodeId, String secretHash) {
        Boolean created = stringRedisTemplate.execute(CREATE_SCRIPT, Collections.singletonList(formatKey(qrcodeId)),
                String.valueOf(AuthQrcodeStatusEnum.WAITING.getStatus()), secretHash, String.valueOf(EXPIRE_TIME.getSeconds()));
        if (!Boolean.TRUE.equals(created)) {
            throw exception(AUTH_QRCODE_INVALID);
        }
    }

    public void confirm(String qrcodeId, Long userId) {
        String confirmedUserId = stringRedisTemplate.execute(CONFIRM_SCRIPT, Collections.singletonList(formatKey(qrcodeId)),
                String.valueOf(userId), String.valueOf(AuthQrcodeStatusEnum.WAITING.getStatus()),
                String.valueOf(AuthQrcodeStatusEnum.CONFIRMED.getStatus()));
        // QR Code過期或已被領取時，Lua 返回 nil，對應 Java 的 null。
        if (confirmedUserId == null) {
            throw exception(AUTH_QRCODE_INVALID);
        }
        if (ObjUtil.notEqual(confirmedUserId, String.valueOf(userId))) {
            throw exception(AUTH_QRCODE_ALREADY_CONFIRMED);
        }
    }

    public Pair<AuthQrcodeStatusEnum, Long> poll(String qrcodeId, String secretHash) {
        List<?> result = stringRedisTemplate.execute(POLL_SCRIPT, Collections.singletonList(formatKey(qrcodeId)),
                secretHash, String.valueOf(AuthQrcodeStatusEnum.WAITING.getStatus()),
                String.valueOf(AuthQrcodeStatusEnum.CONFIRMED.getStatus()));
        // QR Code過期、已領取或憑證不正確時，Lua 返回空列表。
        if (CollUtil.isEmpty(result)) {
            throw exception(AUTH_QRCODE_INVALID);
        }
        if (ObjUtil.equals(String.valueOf(result.get(0)), String.valueOf(AuthQrcodeStatusEnum.WAITING.getStatus()))) {
            return Pair.of(AuthQrcodeStatusEnum.WAITING, null);
        }
        return Pair.of(AuthQrcodeStatusEnum.CONFIRMED, Long.valueOf(String.valueOf(result.get(1))));
    }

    private static String formatKey(String qrcodeId) {
        String key = String.format(AUTH_QRCODE, qrcodeId);
        Long tenantId = TenantContextHolder.getTenantId();
        // 與專案租戶快取一致，使用租戶字尾隔離；關閉多租戶時沿用普通 key。
        return tenantId != null ? key + ":" + tenantId : key;
    }

}
