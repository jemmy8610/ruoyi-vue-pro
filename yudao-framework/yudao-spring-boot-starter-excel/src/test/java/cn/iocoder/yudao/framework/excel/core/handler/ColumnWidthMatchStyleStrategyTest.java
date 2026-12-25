package cn.iocoder.yudao.framework.excel.core.handler;

import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ColumnWidthMatchStyleStrategy} 的單元測試
 *
 * @author 芋道原始碼
 */
public class ColumnWidthMatchStyleStrategyTest {

    @Test
    public void testWrite_emptyChineseHeader() throws Exception {
        // 呼叫
        try (XSSFWorkbook workbook = write(Collections.emptyList())) {
            // 斷言：空列表匯出的中文短表頭也保留足夠寬度
            assertEquals("標題", workbook.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
            assertTrue(workbook.getSheetAt(0).getColumnWidth(0) >= 8 * 256);
        }
    }

    @Test
    public void testWrite_longestValue() throws Exception {
        // mock 資料
        TestRow row = new TestRow();
        row.setName("自動化測試工作項標題");

        // 呼叫
        try (XSSFWorkbook workbook = write(Collections.singletonList(row))) {
            // 斷言：資料內容比表頭長時繼續擴充套件列寬
            assertTrue(workbook.getSheetAt(0).getColumnWidth(0) > 8 * 256);
            assertEquals(row.getName(), workbook.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
        }
    }

    @Test
    public void testWrite_maxColumnWidth() throws Exception {
        // mock 資料
        TestRow row = new TestRow();
        row.setName("測試".repeat(100));

        // 呼叫
        try (XSSFWorkbook workbook = write(Collections.singletonList(row))) {
            // 斷言：留白後仍不超過 Excel 的列寬上限
            assertEquals(255 * 256, workbook.getSheetAt(0).getColumnWidth(0));
        }
    }

    private XSSFWorkbook write(List<TestRow> rows) throws Exception {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        FesodSheet.write(outputStream, TestRow.class)
                .registerWriteHandler(new ColumnWidthMatchStyleStrategy()).sheet().doWrite(rows);
        return new XSSFWorkbook(new ByteArrayInputStream(outputStream.toByteArray()));
    }

    public static class TestRow {

        @ExcelProperty("標題")
        private String name;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

    }

}
