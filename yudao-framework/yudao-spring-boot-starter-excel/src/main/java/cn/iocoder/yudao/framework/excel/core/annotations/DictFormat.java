package cn.iocoder.yudao.framework.excel.core.annotations;

import java.lang.annotation.*;

/**
 * 字典格式化
 *
 * 實現將字典資料的值，格式化成字典資料的標籤
 */
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
public @interface DictFormat {

    /**
     * 例如說，SysDictTypeConstants、InfDictTypeConstants
     *
     * @return 字典型別
     */
    String value();

}
