package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

/**
 * 單元格型別，移植自 AJ-Report 的 CellType
 *
 * @author 芋道原始碼
 */
public enum AjExcelCellTypeEnum {

    /**
     * 動態合併單元格
     */
    DYNAMIC_MERGE,
    /**
     * 動態單元格
     */
    DYNAMIC,
    /**
     * 靜態單元格
     */
    STATIC,
    /**
     * 靜態擴充套件單元格
     */
    STATIC_AUTO,
    /**
     * 靜態合併單元格
     */
    STATIC_MERGE,
    /**
     * 靜態合併擴充套件單元格
     */
    STATIC_MERGE_AUTO,
    /**
     * 空白單元格
     */
    BLANK

}
