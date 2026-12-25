package cn.iocoder.yudao.module.report.enums.ajreport.report;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * AJ 報表的可見範圍
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum AjReportViewScopeEnum implements ArrayValuable<Integer> {

    /**
     * 全部：有功能域許可權的使用者都能看
     */
    ALL(0, "全部"),
    /**
     * 指定：只有建立人、指定的使用者和角色、管理員能看
     */
    ASSIGN(1, "指定");

    /**
     * 全部範圍值
     */
    public static final Integer[] ARRAYS = Arrays.stream(values()).map(AjReportViewScopeEnum::getScope).toArray(Integer[]::new);

    /**
     * 範圍
     */
    private final Integer scope;
    /**
     * 名稱
     */
    private final String name;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

}
