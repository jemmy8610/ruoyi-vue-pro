package cn.iocoder.yudao.module.report.enums.ajreport.dataset;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * AJ-Report 資料集型別
 *
 * 取值與 AJ-Report 源的字典 SET_TYPE 一致，匯入匯出的原版定義可以直接使用
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum AjDataSetTypeEnum implements ArrayValuable<String> {

    /**
     * SQL：query 為查詢 SQL，透過資料來源取數
     */
    SQL("sql", "SQL"),
    /**
     * HTTP：query 為請求資訊 JSON，不需要資料來源
     */
    HTTP("http", "HTTP");

    /**
     * 全部型別值
     */
    public static final String[] ARRAYS = Arrays.stream(values()).map(AjDataSetTypeEnum::getType).toArray(String[]::new);

    /**
     * 型別
     */
    private final String type;
    /**
     * 名稱
     */
    private final String name;

    public static AjDataSetTypeEnum of(String type) {
        return Arrays.stream(values()).filter(item -> item.type.equals(type)).findFirst().orElse(null);
    }

    @Override
    public String[] array() {
        return ARRAYS;
    }

}
