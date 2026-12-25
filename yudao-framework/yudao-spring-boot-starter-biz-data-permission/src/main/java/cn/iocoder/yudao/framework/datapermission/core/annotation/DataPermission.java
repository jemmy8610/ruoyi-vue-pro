package cn.iocoder.yudao.framework.datapermission.core.annotation;

import cn.iocoder.yudao.framework.datapermission.core.rule.DataPermissionRule;

import java.lang.annotation.*;

/**
 * 資料許可權註解
 * 可宣告在類或者方法上，標識使用的資料許可權規則
 *
 * @author 芋道原始碼
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DataPermission {

    /**
     * 目前類或方法是否開啟資料許可權
     * 即使不新增 @DataPermission 註解，預設是開啟狀態
     * 可透過設定 enable 為 false 禁用
     */
    boolean enable() default true;

    /**
     * 生效的資料許可權規則陣列，優先順序高於 {@link #excludeRules()}
     */
    Class<? extends DataPermissionRule>[] includeRules() default {};

    /**
     * 排除的資料許可權規則陣列，優先順序最低
     */
    Class<? extends DataPermissionRule>[] excludeRules() default {};

}
