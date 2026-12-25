package cn.iocoder.yudao.framework.excel.core.annotations;

import java.lang.annotation.*;

/**
 * 給 Excel 列新增下拉選擇資料
 *
 * 其中 {@link #dictType()} 和 {@link #functionName()} 二選一
 *
 * @author HUIHUI
 */
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
public @interface ExcelColumnSelect {

    /**
     * @return 字典型別
     */
    String dictType() default "";

    /**
     * @return 取得下拉資料來源的方法名稱
     */
    String functionName() default "";

}
