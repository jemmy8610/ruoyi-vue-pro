package cn.iocoder.yudao.framework.datapermission.core.rule;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.iocoder.yudao.framework.datapermission.core.annotation.DataPermission;
import cn.iocoder.yudao.framework.datapermission.core.aop.DataPermissionContextHolder;
import org.dromara.trans.service.impl.SimpleTransService;
import lombok.RequiredArgsConstructor;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 預設的 DataPermissionRuleFactoryImpl 實現類
 * 支援透過 {@link DataPermissionContextHolder} 過濾資料許可權
 *
 * @author 芋道原始碼
 */
@RequiredArgsConstructor
public class DataPermissionRuleFactoryImpl implements DataPermissionRuleFactory {

    /**
     * 資料許可權規則陣列
     */
    private final List<DataPermissionRule> rules;

    @Override
    public List<DataPermissionRule> getDataPermissionRules() {
        return rules;
    }

    @Override // mappedStatementId 引數，暫時沒有用。以後，可以基於 mappedStatementId + DataPermission 進行快取
    public List<DataPermissionRule> getDataPermissionRule(String mappedStatementId) {
        // 1.1 無資料許可權
        if (CollUtil.isEmpty(rules)) {
            return Collections.emptyList();
        }
        // 1.2 未配置，則預設開啟
        DataPermission dataPermission = DataPermissionContextHolder.get();
        if (dataPermission == null) {
            return rules;
        }
        // 1.3 已配置，但禁用
        if (!dataPermission.enable()) {
            return Collections.emptyList();
        }
        // 1.4 特殊：資料翻譯時，強制忽略資料許可權 https://github.com/YunaiV/ruoyi-vue-pro/issues/1007
        if (isTranslateCall()) {
            return Collections.emptyList();
        }

        // 2.1 情況一：已配置，只選擇部分規則
        if (ArrayUtil.isNotEmpty(dataPermission.includeRules())) {
            return rules.stream().filter(rule -> ArrayUtil.contains(dataPermission.includeRules(), rule.getClass()))
                    .collect(Collectors.toList()); // 一般規則不會太多，所以不採用 HashSet 查詢
        }
        // 2.2 已配置，只排除部分規則
        if (ArrayUtil.isNotEmpty(dataPermission.excludeRules())) {
            return rules.stream().filter(rule -> !ArrayUtil.contains(dataPermission.excludeRules(), rule.getClass()))
                    .collect(Collectors.toList()); // 一般規則不會太多，所以不採用 HashSet 查詢
        }
        // 2.3 已配置，全部規則
        return rules;
    }

    /**
     * 判斷是否為資料翻譯 {@link org.dromara.core.trans.anno.Trans} 的呼叫
     *
     * 目前暫時只有這個辦法，已經和 easy-trans 做過溝通
     *
     * @return 是否
     */
    private boolean isTranslateCall() {
        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        for (StackTraceElement e : stack) {
            if (SimpleTransService.class.getName().equals(e.getClassName())) {
                return true;
            }
        }
        return false;
    }

}
