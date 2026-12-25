package cn.iocoder.yudao.module.report.enums.ajreport.report;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * AJ-Report 報表型別
 *
 * 取值是簡化後的字串 screen、excel、word、pdf、print（源 ReportTypeEnum 為 report_screen、report_excel）：它是 report_aj_report.type 列的值，
 * 也是報表介面、匿名分享介面返回的 reportType，前端大屏、Excel、Word、PDF 列表的篩選、分享許可權分組和分享頁的展示分支，
 * 以及宿主字典 report_aj_report_type 的取值；已有資料按 sql 遷移語句一次性轉換
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum AjReportTypeEnum implements ArrayValuable<String> {

    /**
     * 大屏報表
     */
    SCREEN("screen", "大屏報表"),
    /**
     * Excel 報表
     */
    EXCEL("excel", "excel報表"),
    /**
     * Word 報表
     */
    WORD("word", "word報表"),
    /**
     * PDF 報表（套打）
     */
    PDF("pdf", "pdf報表"),
    /**
     * 列印範本
     */
    PRINT("print", "列印範本");

    /**
     * 文件域的型別：Excel、Word、PDF
     */
    public static final List<String> DOCUMENT_TYPES = Collections.unmodifiableList(Arrays.asList(EXCEL.type, WORD.type, PDF.type));
    /**
     * 大屏域的型別
     */
    public static final List<String> SCREEN_TYPES = Collections.singletonList(SCREEN.type);
    /**
     * 列印域的型別
     */
    public static final List<String> PRINT_TYPES = Collections.singletonList(PRINT.type);
    /**
     * 全部型別值
     */
    public static final String[] ARRAYS = Arrays.stream(values()).map(AjReportTypeEnum::getType).toArray(String[]::new);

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

    public static AjReportTypeEnum of(String type) {
        return Arrays.stream(values()).filter(item -> item.type.equals(type)).findFirst().orElse(null);
    }

}
