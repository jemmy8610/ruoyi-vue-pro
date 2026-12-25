package cn.iocoder.yudao.framework.datapermission.core.rule;

import java.util.List;

/**
 * {@link DataPermissionRule} 工廠介面
 * 作為 {@link DataPermissionRule} 的容器，提供管理能力
 *
 * @author 芋道原始碼
 */
public interface DataPermissionRuleFactory {

    /**
     * 獲得所有資料許可權規則陣列
     *
     * @return 資料許可權規則陣列
     */
    List<DataPermissionRule> getDataPermissionRules();

    /**
     * 獲得指定 Mapper 的資料許可權規則陣列
     *
     * @param mappedStatementId 指定 Mapper 的編號
     * @return 資料許可權規則陣列
     */
    List<DataPermissionRule> getDataPermissionRule(String mappedStatementId);

}
