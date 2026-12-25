package cn.iocoder.yudao.framework.security.core.service;

/**
 * Security 框架 Service 介面，定義許可權相關的驗證操作
 *
 * @author 芋道原始碼
 */
public interface SecurityFrameworkService {

    /**
     * 判斷是否有許可權
     *
     * @param permission 許可權
     * @return 是否
     */
    boolean hasPermission(String permission);

    /**
     * 判斷是否有許可權，任一一個即可
     *
     * @param permissions 許可權
     * @return 是否
     */
    boolean hasAnyPermissions(String... permissions);

    /**
     * 判斷是否有角色
     *
     * 注意，角色使用的是 SysRoleDO 的 code 標識
     *
     * @param role 角色
     * @return 是否
     */
    boolean hasRole(String role);

    /**
     * 判斷是否有角色，任一一個即可
     *
     * @param roles 角色陣列
     * @return 是否
     */
    boolean hasAnyRoles(String... roles);

    /**
     * 判斷是否有授權
     *
     * @param scope 授權
     * @return 是否
     */
    boolean hasScope(String scope);

    /**
     * 判斷是否有授權範圍，任一一個即可
     *
     * @param scope 授權範圍陣列
     * @return 是否
     */
    boolean hasAnyScopes(String... scope);
}
