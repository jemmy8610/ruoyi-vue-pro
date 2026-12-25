package cn.iocoder.yudao.module.system.enums.permission;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 資料範圍列舉類
 *
 * 用於實現資料層級的許可權
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum DataScopeEnum implements ArrayValuable<Integer> {

    ALL(1), // 全部資料許可權

    DEPT_CUSTOM(2), // 指定部門資料許可權
    DEPT_ONLY(3), // 部門資料許可權
    DEPT_AND_CHILD(4), // 部門及以下資料許可權

    SELF(5); // 僅本人資料許可權

    /**
     * 範圍
     */
    private final Integer scope;

    public static final Integer[] ARRAYS = Arrays.stream(values()).map(DataScopeEnum::getScope).toArray(Integer[]::new);

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

}
