package cn.iocoder.yudao.framework.excel.core.function;

import java.util.List;

/**
 * Excel 列下拉資料來源取得介面
 *
 * 為什麼不直接解析字典還搞個介面？考慮到有的下拉資料不是從字典中取得的所有需要做一個相容

 * @author HUIHUI
 */
public interface ExcelColumnSelectFunction {

    /**
     * 獲得方法名稱
     *
     * @return 方法名稱
     */
    String getName();

    /**
     * 獲得列下拉資料來源
     *
     * @return 下拉資料來源
     */
    List<String> getOptions();

}
