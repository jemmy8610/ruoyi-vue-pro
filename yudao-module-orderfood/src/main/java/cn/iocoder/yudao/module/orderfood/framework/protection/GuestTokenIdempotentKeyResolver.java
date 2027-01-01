package cn.iocoder.yudao.module.orderfood.framework.protection;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.common.util.string.StrUtils;
import cn.iocoder.yudao.framework.idempotent.core.annotation.Idempotent;
import cn.iocoder.yudao.framework.idempotent.core.keyresolver.IdempotentKeyResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.JoinPoint;

/**
 * 依「介面方法 + 請求引數 + 訪客識別碼」計算冪等 Key；
 * 從請求頭讀取 guest-token 並直接雜湊，避免識別碼出現在方法引數而被 AOP 日誌記錄
 */
public class GuestTokenIdempotentKeyResolver implements IdempotentKeyResolver {

    public static final String HEADER_GUEST_TOKEN = "guest-token";

    @Override
    public String resolver(JoinPoint joinPoint, Idempotent idempotent) {
        String methodName = joinPoint.getSignature().toString();
        String argsStr = StrUtils.joinMethodArgs(joinPoint);
        HttpServletRequest request = ServletUtils.getRequest();
        String guestToken = request != null ? StrUtil.nullToEmpty(request.getHeader(HEADER_GUEST_TOKEN)) : "";
        return SecureUtil.md5(methodName + ":" + argsStr + ":" + guestToken);
    }

}
