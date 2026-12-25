package cn.iocoder.yudao.module.report.enums.ajreport.dataset;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * AJ-Report 資料集的資料轉換型別
 *
 * 取值與 AJ-Report 源的字典 TRANSFORM_TYPE 一致，匯入匯出的原版定義可以直接使用
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum AjDataSetTransformTypeEnum implements ArrayValuable<String> {

    /**
     * JS 指令碼：同源在本程序用 Nashorn 執行 dataTransform(data)
     */
    JS("js", "js指令碼", true),
    /**
     * Java 指令碼：取值沿用源的 javaBean，同源在本程序按 Groovy 編譯執行
     */
    GROOVY("javaBean", "java指令碼", true),
    /**
     * 字典翻譯：指令碼內容是 {欄位: {鍵: 顯示值}} 的 JSON
     */
    DICT("dict", "字典翻譯", false);

    /**
     * 全部型別值
     */
    public static final String[] ARRAYS = Arrays.stream(values()).map(AjDataSetTransformTypeEnum::getType).toArray(String[]::new);

    /**
     * 型別
     */
    private final String type;
    /**
     * 名稱
     */
    private final String name;
    /**
     * 是否為指令碼：指令碼型別非空時，新增、修改、複製需要指令碼許可權
     */
    private final boolean script;

    public static AjDataSetTransformTypeEnum of(String type) {
        return Arrays.stream(values()).filter(item -> item.type.equals(type)).findFirst().orElse(null);
    }

    @Override
    public String[] array() {
        return ARRAYS;
    }

}
