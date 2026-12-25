package cn.iocoder.yudao.module.report.enums.ajreport.excel;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * AJ Excel 報表的匯出型別，取值是匯出介面（含匿名分享）的 exportType 引數
 *
 * 與 AJ-Report 的差異：源的 ExportTypeEnum 取 gaea_template_excel、gaea_template_pdf，這裡改為 excel、pdf、word，
 * 舊取值不再接受；word 是芋道新增，見 AjDocumentExcelHandler 類註解的差異 10
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum AjExcelExportTypeEnum implements ArrayValuable<String> {

    /**
     * xlsx
     */
    EXCEL("excel", "Excel"),
    /**
     * PDF，只轉第一個工作表
     */
    PDF("pdf", "PDF"),
    /**
     * Word（docx），第一個工作表寫成可編輯的表格
     */
    WORD("word", "Word");

    /**
     * 全部型別值
     */
    public static final String[] ARRAYS = Arrays.stream(values()).map(AjExcelExportTypeEnum::getType).toArray(String[]::new);

    /**
     * 型別
     */
    private final String type;
    /**
     * 名稱
     */
    private final String name;

    @Override
    public String[] array() {
        return ARRAYS;
    }

    public static AjExcelExportTypeEnum of(String type) {
        return Arrays.stream(values()).filter(item -> item.type.equals(type)).findFirst().orElse(null);
    }

}
