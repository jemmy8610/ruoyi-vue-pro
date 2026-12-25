package cn.iocoder.yudao.framework.excel.core.convert;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import org.apache.fesod.sheet.converters.Converter;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.metadata.property.ExcelContentProperty;

import java.util.Collections;
import java.util.List;

/**
 * Excel 字串列表轉換器
 *
 * @author 芋道原始碼
 */
public class StringListConvert implements Converter<List<String>> {

    /**
     * 將 Excel 單元格中的分隔字串解析為字串列表。
     *
     * @param value               Excel 單元格資料
     * @param contentProperty     Excel 欄位屬性
     * @param globalConfiguration Excel 全域性配置
     * @return 字串列表
     */
    @Override
    public List<String> convertToJavaData(ReadCellData<?> value, ExcelContentProperty contentProperty,
                                          GlobalConfiguration globalConfiguration) {
        String text = value == null ? null : value.getStringValue();
        if (StrUtil.isBlank(text)) {
            return Collections.emptyList();
        }
        // 相容匯入範本常用的英文逗號、中文逗號、頓號，以及匯出時使用的斜槓。
        return StrUtil.splitTrim(text.replace('，', ',').replace('、', ',').replace('/', ','), ',');
    }

    @Override
    public WriteCellData<String> convertToExcelData(List<String> value,
            ExcelContentProperty contentProperty, GlobalConfiguration globalConfiguration) {
        return new WriteCellData<>(CollUtil.isEmpty(value) ? "" : String.join("/", value));
    }

}
