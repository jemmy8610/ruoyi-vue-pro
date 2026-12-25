package cn.iocoder.yudao.framework.datapermission.core.rule.dept;

/**
 * {@link DeptDataPermissionRule} 的自定義配置介面
 *
 * @author 芋道原始碼
 */
@FunctionalInterface
public interface DeptDataPermissionRuleCustomizer {

    /**
     * 自定義該許可權規則
     * 1. 呼叫 {@link DeptDataPermissionRule#addDeptColumn(Class, String)} 方法，配置基於 dept_id 的過濾規則
     * 2. 呼叫 {@link DeptDataPermissionRule#addUserColumn(Class, String)} 方法，配置基於 user_id 的過濾規則
     *
     * @param rule 許可權規則
     */
    void customize(DeptDataPermissionRule rule);

}
