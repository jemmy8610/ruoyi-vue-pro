package cn.iocoder.yudao.framework.mybatis.core.query;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;

import java.util.Objects;

/**
 * 拓展 MyBatis Plus LambdaUpdateWrapper 類，主要增加如下功能：
 * <p>
 * 1. 增加 setNullIfAbsent 方法，在欄位值為 null 時，顯式更新為空；空字串、空集合不視為缺失。
 * 2. 支援傳入實體和多個欄位，統一處理空值更新；實體不加入 WHERE 條件。
 *
 * @param <T> 資料型別
 */
public class LambdaUpdateWrapperX<T> extends LambdaUpdateWrapper<T> {

    public LambdaUpdateWrapperX<T> setNullIfAbsent(SFunction<T, ?> column, Object value) {
        super.set(value == null, column, null);
        return this;
    }

    /**
     * 根據實體中的值，統一處理指定欄位的空值更新
     *
     * @param entity 提供欄位值的實體，不加入 WHERE 條件
     * @param columns 允許清空的欄位
     * @return 更新條件
     */
    @SafeVarargs
    public final LambdaUpdateWrapperX<T> setNullIfAbsent(T entity, SFunction<T, ?>... columns) {
        Objects.requireNonNull(entity, "entity");
        for (SFunction<T, ?> column : columns) {
            setNullIfAbsent(column, column.apply(entity));
        }
        return this;
    }

    // ========== 重寫父類方法，方便鏈式呼叫 ==========

    @Override
    public LambdaUpdateWrapperX<T> eq(boolean condition, SFunction<T, ?> column, Object value) {
        super.eq(condition, column, value);
        return this;
    }

    @Override
    public LambdaUpdateWrapperX<T> eq(SFunction<T, ?> column, Object value) {
        super.eq(column, value);
        return this;
    }

}
