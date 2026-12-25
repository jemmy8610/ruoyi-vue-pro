package cn.iocoder.yudao.module.infra.enums.codegen;

import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.util.object.ObjectUtils;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 程式碼產生範本型別
 *
 * @author 芋道原始碼
 */
@AllArgsConstructor
@Getter
public enum CodegenTemplateTypeEnum {

    ONE(1), // 單表（增刪改查）
    TREE(2), // 樹表（增刪改查）

    MASTER_NORMAL(10), // 主子表 - 主表 - 普通模式
    MASTER_ERP(11), // 主子表 - 主表 - ERP 模式
    MASTER_INNER(12), // 主子表 - 主表 - 內嵌模式
    SUB(15), // 主子表 - 子表
    ;

    /**
     * 型別
     */
    private final Integer type;

    /**
     * 是否為主表
     *
     * @param type 型別
     * @return 是否主表
     */
    public static boolean isMaster(Integer type) {
        return ObjectUtils.equalsAny(type,
                MASTER_NORMAL.type, MASTER_ERP.type, MASTER_INNER.type);
    }

    /**
     * 是否為樹表
     *
     * @param type 型別
     * @return 是否樹表
     */
    public static boolean isTree(Integer type) {
        return ObjUtil.equals(type, TREE.type);
    }

}
