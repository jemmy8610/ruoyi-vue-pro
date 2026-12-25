package cn.iocoder.yudao.framework.idempotent.core.annotation;

import cn.iocoder.yudao.framework.idempotent.core.keyresolver.impl.DefaultIdempotentKeyResolver;
import cn.iocoder.yudao.framework.idempotent.core.keyresolver.IdempotentKeyResolver;
import cn.iocoder.yudao.framework.idempotent.core.keyresolver.impl.ExpressionIdempotentKeyResolver;
import cn.iocoder.yudao.framework.idempotent.core.keyresolver.impl.UserIdempotentKeyResolver;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.concurrent.TimeUnit;

/**
 * 冪等註解
 *
 * @author 芋道原始碼
 */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {

    /**
     * 冪等的超時時間，預設為 1 秒
     *
     * 注意，如果執行時間超過它，請求還是會進來
     */
    int timeout() default 1;
    /**
     * 時間單位，預設為 SECONDS 秒
     */
    TimeUnit timeUnit() default TimeUnit.SECONDS;

    /**
     * 提示資訊，正在執行中的提示
     */
    String message() default "重複請求，請稍後重試";

    /**
     * 使用的 Key 解析器
     *
     * @see DefaultIdempotentKeyResolver 全域性層級
     * @see UserIdempotentKeyResolver 使用者層級
     * @see ExpressionIdempotentKeyResolver 自定義表示式，透過 {@link #keyArg()} 計算
     */
    Class<? extends IdempotentKeyResolver> keyResolver() default DefaultIdempotentKeyResolver.class;
    /**
     * 使用的 Key 引數
     */
    String keyArg() default "";

    /**
     * 刪除 Key，當發生異常時候
     *
     * 問題：為什麼發生異常時，需要刪除 Key 呢？
     * 回答：發生異常時，說明業務發生錯誤，此時需要刪除 Key，避免下次請求無法正常執行。
     *
     * 問題：為什麼不搞 deleteWhenSuccess 執行成功時，需要刪除 Key 呢？
     * 回答：這種情況下，本質上是分散式鎖，推薦使用 @Lock4j 註解
     */
    boolean deleteKeyWhenException() default true;

}
