package cn.iocoder.yudao.framework.excel.core.util;

import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import lombok.experimental.UtilityClass;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.ClientAnchor;
import org.apache.poi.ss.usermodel.Comment;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;

import java.math.BigDecimal;
import java.util.Collection;

/**
 * 原生 POI 的 Excel 工具類
 *
 * 全域性 {@link ExcelUtils}（Fesod）無法表達單元格鎖定、公式、動態列等複雜範本時，各模組基於本類實現自定義 Excel 讀寫
 *
 * @author 芋道原始碼
 */
@UtilityClass
public class PoiExcelUtils {

    /**
     * 讀取公式計算值必須 DataFormatter + FormulaEvaluator，hutool 沒有更簡的等價寫法
     */
    private static final DataFormatter DATA_FORMATTER = new DataFormatter();

    // ==================== 讀取 ====================

    /**
     * 讀取單元格文字，公式單元格取公式計算值
     *
     * @param row 行
     * @param column 列
     * @param evaluator 公式計算器，不需要求值時傳 null
     * @return 文字，空單元格返回空字串
     */
    public static String getCellText(Row row, Integer column, FormulaEvaluator evaluator) {
        if (row == null || column == null || row.getCell(column) == null) {
            return "";
        }
        return evaluator == null
                ? DATA_FORMATTER.formatCellValue(row.getCell(column))
                : DATA_FORMATTER.formatCellValue(row.getCell(column), evaluator);
    }

    /**
     * 讀取單元格數字，相容千分位文字
     *
     * @param row 行
     * @param column 列
     * @param evaluator 公式計算器，不需要求值時傳 null
     * @return 數字，空單元格返回 null；格式不正確時丟擲 {@link NumberFormatException}
     */
    public static BigDecimal getDecimal(Row row, Integer column, FormulaEvaluator evaluator) {
        String value = getCellText(row, column, evaluator).replace(",", "");
        return StrUtil.isBlank(value) ? null : NumberUtil.toBigDecimal(value);
    }

    /**
     * 判斷指定列是否全部為空
     *
     * @param row 行
     * @param evaluator 公式計算器，不需要求值時傳 null
     * @param columns 列陣列
     * @return 是否全部為空
     */
    public static boolean isEmptyRow(Row row, FormulaEvaluator evaluator, Collection<Integer> columns) {
        if (row == null) {
            return true;
        }
        for (Integer column : columns) {
            if (StrUtil.isNotBlank(getCellText(row, column, evaluator))) {
                return false;
            }
        }
        return true;
    }

    // ==================== 寫入 ====================

    /**
     * 寫入文字單元格，null 按空字串處理
     */
    public static void writeText(Row row, int column, String value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(StrUtil.nullToEmpty(value));
        cell.setCellStyle(style);
    }

    /**
     * 寫入數字單元格，null 時留空
     */
    public static void writeNumber(Row row, int column, BigDecimal value, CellStyle style) {
        Cell cell = row.createCell(column);
        if (value != null) {
            cell.setCellValue(value.doubleValue());
        }
        cell.setCellStyle(style);
    }

    /**
     * 寫入公式單元格
     */
    public static void writeFormula(Row row, int column, String formula, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellFormula(formula);
        cell.setCellStyle(style);
    }

    /**
     * 寫入跨兩行的合併表頭
     */
    public static void mergeHeader(Sheet sheet, Row firstRow, Row secondRow,
                                   int beginColumn, int endColumn, String title, CellStyle style) {
        sheet.addMergedRegion(new CellRangeAddress(firstRow.getRowNum(), secondRow.getRowNum(),
                beginColumn, endColumn));
        Cell cell = firstRow.createCell(beginColumn);
        cell.setCellValue(title);
        cell.setCellStyle(style);
        secondRow.createCell(beginColumn).setCellStyle(style);
    }

    /**
     * 新增單元格批註
     *
     * @param cell 單元格
     * @param text 批註內容
     */
    public static void addComment(Cell cell, String text) {
        CreationHelper helper = cell.getSheet().getWorkbook().getCreationHelper();
        ClientAnchor anchor = helper.createClientAnchor();
        anchor.setCol1(cell.getColumnIndex());
        anchor.setCol2(cell.getColumnIndex() + 3);
        anchor.setRow1(cell.getRowIndex());
        anchor.setRow2(cell.getRowIndex() + 3);
        Comment comment = cell.getSheet().createDrawingPatriarch().createCellComment(anchor);
        comment.setString(helper.createRichTextString(text));
        cell.setCellComment(comment);
    }

    // ==================== 樣式 ====================

    /**
     * 建立細邊框樣式
     */
    public static CellStyle createBorderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        return style;
    }

    /**
     * 建立資料單元格樣式：細邊框、垂直居中，可指定鎖定和填充色
     *
     * @param workbook 工作簿
     * @param locked 是否鎖定，配合 protectSheet 使用
     * @param fillColor 填充色，傳 null 時不填充
     */
    public static CellStyle createDataStyle(Workbook workbook, boolean locked, IndexedColors fillColor) {
        CellStyle style = createBorderStyle(workbook);
        style.setLocked(locked);
        if (fillColor != null) {
            style.setFillForegroundColor(fillColor.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    /**
     * 基於已有樣式建立數字格式樣式
     */
    public static CellStyle createNumberStyle(Workbook workbook, CellStyle base, String format) {
        CellStyle style = workbook.createCellStyle();
        style.cloneStyleFrom(base);
        style.setDataFormat(workbook.createDataFormat().getFormat(format));
        return style;
    }

    /**
     * 建立表頭樣式：細邊框、指定填充色、加粗居中
     */
    public static CellStyle createHeaderStyle(Workbook workbook, IndexedColors fillColor) {
        CellStyle style = createBorderStyle(workbook);
        style.setFillForegroundColor(fillColor.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    /**
     * 建立標題樣式：大號加粗居中
     */
    public static CellStyle createTitleStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setAlignment(HorizontalAlignment.CENTER);
        Font font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 20);
        style.setFont(font);
        return style;
    }

}
