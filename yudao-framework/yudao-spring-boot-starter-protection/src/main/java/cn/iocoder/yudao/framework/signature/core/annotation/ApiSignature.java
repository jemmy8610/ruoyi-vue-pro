package cn.iocoder.yudao.framework.signature.core.annotation;

import cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants;

import java.lang.annotation.*;
import java.util.concurrent.TimeUnit;


/**
 * HTTP API 簽名註解
 *
 * @author Zhougang
 */
@Inherited
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ApiSignature {

    /**
     * 同一個請求多長時間內有效 預設 60 秒
     */
    int timeout() default 60;

    /**
     * 時間單位，預設為 SECONDS 秒
     */
    TimeUnit timeUnit() default TimeUnit.SECONDS;

    // ========================== 簽名引數 ==========================

    /**
     * 提示資訊，簽名失敗的提示
     *
     * @see GlobalErrorCodeConstants#BAD_REQUEST
     */
    String message() default "簽名不正確"; // 為空時，使用 BAD_REQUEST 錯誤提示

    /**
     * 簽名欄位：appId 應用ID
     */
    String appId() default "appId";

    /**
     * 簽名欄位：timestamp 時間戳
     */
    String timestamp() default "timestamp";

    /**
     * 簽名欄位：nonce 隨機數，10 位以上
     */
    String nonce() default "nonce";

    /**
     * sign 客戶端簽名
     */
    String sign() default "sign";

}
