package cn.iocoder.yudao.framework.apilog.core.annotation;

import cn.iocoder.yudao.framework.apilog.core.enums.OperateTypeEnum;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 存取日誌註解
 *
 * @author 芋道原始碼
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ApiAccessLog {

    // ========== 開關欄位 ==========

    /**
     * 是否記錄存取日誌
     */
    boolean enable() default true;
    /**
     * 是否記錄請求引數
     *
     * 預設記錄，主要考慮請求資料一般不大。可手動設定為 false 進行關閉
     */
    boolean requestEnable() default true;
    /**
     * 是否記錄響應結果
     *
     * 預設不記錄，主要考慮響應資料可能比較大。可手動設定為 true 進行開啟
     */
    boolean responseEnable() default false;
    /**
     * 敏感引數陣列
     *
     * 新增後，請求引數、響應結果不會記錄該引數
     */
    String[] sanitizeKeys() default {};

    // ========== 模組欄位 ==========

    /**
     * 操作模組
     *
     * 為空時，會嘗試讀取 {@link io.swagger.v3.oas.annotations.tags.Tag#name()} 屬性
     */
    String operateModule() default "";
    /**
     * 操作名
     *
     * 為空時，會嘗試讀取 {@link io.swagger.v3.oas.annotations.Operation#summary()} 屬性
     */
    String operateName() default "";
    /**
     * 操作分類
     *
     * 實際並不是陣列，因為列舉不能設定 null 作為預設值
     */
    OperateTypeEnum[] operateType() default {};

}
