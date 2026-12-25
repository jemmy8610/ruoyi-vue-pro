package cn.iocoder.yudao.framework.tenant.core.aop;

import cn.iocoder.yudao.framework.tenant.config.TenantProperties;

import java.lang.annotation.*;

/**
 * 忽略租戶，標記指定方法不進行租戶的自動過濾
 *
 * 注意，只有 DB 的場景會過濾，其它場景暫時不過濾：
 * 1、Redis 場景：因為是基於 Key 實現多租戶的能力，所以忽略沒有意義，不像 DB 是一個 column 實現的
 * 2、MQ 場景：有點難以抉擇，目前可以透過 Consumer 手動在消費的方法上，新增 @TenantIgnore 進行忽略
 *
 * 特殊：
 * 1、如果新增到 Controller 類上，則該 URL 自動新增到 {@link TenantProperties#getIgnoreUrls()} 中
 * 2、如果新增到 DO 實體類上，由 TenantDatabaseInterceptor#ignoreTable 判斷是否忽略對應的表：
 *    全域性忽略租戶、或表已配置在 {@link TenantProperties#getIgnoreTables()} 中時優先忽略；
 *    否則才按 DO 計算（computeIgnoreTable），繼承 TenantBaseDO 的 DO 即使帶本註解仍按租戶過濾，
 *    其餘 DO 帶本註解時忽略（只看註解是否存在，不解析 enable）
 *
 * @author 芋道原始碼
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
public @interface TenantIgnore {

    /**
     * 是否開啟忽略租戶，預設為 true 開啟
     *
     * 支援 Spring EL 表示式，如果返回 true 則滿足條件，進行租戶的忽略
     */
    String enable() default "true";

}
