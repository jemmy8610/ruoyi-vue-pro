package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRichTextString;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjXlsxSnapshotImporter} 的單元測試（上游跟進 AF.24 的 D03）：POI 讀 xlsx 直接出 Univer 工作簿快照
 *
 * @author 芋道原始碼
 */
class AjXlsxSnapshotImporterTest {

    /**
     * 1×1 的 PNG
     */
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

    static Stream<String> snapshotFixtures() {
        return AjUniverSnapshotAdapterTest.snapshotFixtures();
    }

    /**
     * 一份覆蓋各項讀取內容的 xlsx
     */
    private static byte[] sampleXlsx() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            XSSFSheet sheet = workbook.createSheet("銷售");
            // 標題：合併、粗體 14 磅微軟雅黑、居中、藍底
            XSSFFont titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            titleFont.setFontName("微軟雅黑");
            XSSFCellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFont(titleFont);
            titleStyle.setAlignment(HorizontalAlignment.CENTER);
            titleStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            titleStyle.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 0xd9, (byte) 0xe1, (byte) 0xf2}, null));
            titleStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            XSSFRow title = sheet.createRow(0);
            title.setHeightInPoints(30);
            XSSFCell titleCell = title.createCell(0);
            titleCell.setCellValue("銷售明細");
            titleCell.setCellStyle(titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 2));
            // 資料：數值帶格式與細邊框、紅字；邏輯值；公式
            XSSFFont redFont = workbook.createFont();
            redFont.setColor(new XSSFColor(new byte[]{(byte) 0xff, 0, 0}, null));
            redFont.setItalic(true);
            redFont.setStrikeout(true);
            redFont.setUnderline(XSSFFont.U_SINGLE);
            XSSFCellStyle amountStyle = workbook.createCellStyle();
            amountStyle.setFont(redFont);
            amountStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
            amountStyle.setBorderLeft(BorderStyle.THIN);
            amountStyle.setBorderRight(BorderStyle.THIN);
            amountStyle.setBorderTop(BorderStyle.MEDIUM);
            amountStyle.setBorderBottom(BorderStyle.DASHED);
            amountStyle.setBottomBorderColor(new XSSFColor(new byte[]{0, 0, (byte) 0xff}, null));
            amountStyle.setAlignment(HorizontalAlignment.RIGHT);
            amountStyle.setVerticalAlignment(VerticalAlignment.TOP);
            amountStyle.setWrapText(true);
            XSSFRow first = sheet.createRow(1);
            first.createCell(0).setCellValue("張三");
            XSSFCell amount = first.createCell(1);
            amount.setCellValue(1234.5);
            amount.setCellStyle(amountStyle);
            first.createCell(2).setCellValue(true);
            XSSFRow second = sheet.createRow(2);
            second.createCell(0).setCellValue("李四");
            second.createCell(1).setCellValue(2000);
            XSSFRow total = sheet.createRow(3);
            total.createCell(0).setCellValue("合計");
            total.createCell(1).setCellFormula("SUM(B2:B3)");
            workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
            // 富文字：前兩個字粗體
            XSSFFont bold = workbook.createFont();
            bold.setBold(true);
            XSSFRichTextString rich = new XSSFRichTextString("粗體普通");
            rich.applyFont(0, 2, bold);
            sheet.createRow(4).createCell(0).setCellValue(rich);
            // 旋轉 45°、豎排
            XSSFCellStyle rotated = workbook.createCellStyle();
            rotated.setRotation((short) 45);
            XSSFCell rotatedCell = sheet.getRow(4).createCell(1);
            rotatedCell.setCellValue("斜");
            rotatedCell.setCellStyle(rotated);
            // 行列：隱藏行、列寬、隱藏列、凍結前兩行第一列
            sheet.createRow(6).setZeroHeight(true);
            sheet.setColumnWidth(1, 120 * 32);
            sheet.setColumnHidden(3, true);
            sheet.createFreezePane(1, 2);
            // 圖片：左上角在 E2
            int picture = workbook.addPicture(PNG, Workbook.PICTURE_TYPE_PNG);
            XSSFClientAnchor anchor = new XSSFClientAnchor(0, 0, 0, 0, 4, 1, 6, 4);
            sheet.createDrawingPatriarch().createPicture(anchor, picture);
            // 第二個工作表：隱藏
            workbook.createSheet("隱藏表").createRow(0).createCell(0).setCellValue("x");
            workbook.setSheetHidden(1, true);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    @Test
    void testImportXlsx_snapshotContent() throws IOException {
        // 呼叫
        JSONObject snapshot = AjXlsxSnapshotImporter.importXlsx(sampleXlsx());

        // 斷言：是帶格式版本標記的快照，JSON 文字能被服務端按落庫內容解析
        AjUniverSnapshotUtil.parse(JSON.toJSONString(snapshot));
        assertEquals("[\"sheet-1\",\"sheet-2\"]", JSON.toJSONString(snapshot.getJSONArray("sheetOrder")));
        JSONObject sheet = snapshot.getJSONObject("sheets").getJSONObject("sheet-1");
        assertEquals("銷售", sheet.getString("name"));
        assertEquals(0, sheet.getIntValue("hidden"));
        assertEquals(1, snapshot.getJSONObject("sheets").getJSONObject("sheet-2").getIntValue("hidden"));
        // 斷言：合併、凍結
        assertEquals("[{\"startRow\":0,\"endRow\":0,\"startColumn\":0,\"endColumn\":2}]", JSON.toJSONString(sheet.getJSONArray("mergeData")));
        assertEquals("{\"xSplit\":1,\"ySplit\":2,\"startRow\":2,\"startColumn\":1}", JSON.toJSONString(sheet.getJSONObject("freeze")));
        // 斷言：行高（磅值當畫素，加 1 畫素網格線）、隱藏行、列寬（除以 32 再加 1）、隱藏列
        assertEquals(31, sheet.getJSONObject("rowData").getJSONObject("0").getIntValue("h"));
        assertEquals(1, sheet.getJSONObject("rowData").getJSONObject("6").getIntValue("hd"));
        assertEquals(121, sheet.getJSONObject("columnData").getJSONObject("1").getIntValue("w"));
        assertEquals(1, sheet.getJSONObject("columnData").getJSONObject("3").getIntValue("hd"));
        // 斷言：標題樣式
        JSONObject styles = snapshot.getJSONObject("styles");
        JSONObject cellData = sheet.getJSONObject("cellData");
        JSONObject title = cellData.getJSONObject("0").getJSONObject("0");
        assertEquals("銷售明細", title.getString("v"));
        JSONObject titleStyle = styles.getJSONObject(title.getString("s"));
        assertEquals("微軟雅黑", titleStyle.getString("ff"));
        assertEquals(14, titleStyle.getIntValue("fs"));
        assertEquals(1, titleStyle.getIntValue("bl"));
        assertEquals(2, titleStyle.getIntValue("ht"));
        assertEquals(2, titleStyle.getIntValue("vt"));
        assertEquals("#d9e1f2", titleStyle.getJSONObject("bg").getString("rgb"));
        // 斷言：數值、格式、字型、對齊、邊框（線型按含義換成 Univer 的編號：細線 1、中粗 8、虛線 4）
        JSONObject amount = cellData.getJSONObject("1").getJSONObject("1");
        assertEquals(1234.5, amount.getDoubleValue("v"));
        assertEquals(2, amount.getIntValue("t"));
        JSONObject amountStyle = styles.getJSONObject(amount.getString("s"));
        assertEquals("#,##0.00", amountStyle.getJSONObject("n").getString("pattern"));
        assertEquals("#ff0000", amountStyle.getJSONObject("cl").getString("rgb"));
        assertEquals(1, amountStyle.getIntValue("it"));
        assertEquals(1, amountStyle.getJSONObject("st").getIntValue("s"));
        assertEquals(1, amountStyle.getJSONObject("ul").getIntValue("s"));
        assertEquals(3, amountStyle.getIntValue("ht"));
        assertEquals(1, amountStyle.getIntValue("vt"));
        assertEquals(3, amountStyle.getIntValue("tb"));
        JSONObject border = amountStyle.getJSONObject("bd");
        assertEquals(1, border.getJSONObject("l").getIntValue("s"));
        assertEquals(8, border.getJSONObject("t").getIntValue("s"));
        assertEquals(4, border.getJSONObject("b").getIntValue("s"));
        assertEquals("#0000ff", border.getJSONObject("b").getJSONObject("cl").getString("rgb"));
        // 斷言：沒設垂直對齊的單元格（Excel 預設靠下）不寫 vt，Univer 預設也是靠下
        assertFalse(styles.getJSONObject(cellData.getJSONObject("1").getJSONObject("0").getString("s")).containsKey("vt"));
        // 斷言：邏輯值、整數、公式帶快取結果
        assertEquals(3, cellData.getJSONObject("1").getJSONObject("2").getIntValue("t"));
        assertEquals(1, cellData.getJSONObject("1").getJSONObject("2").getIntValue("v"));
        assertEquals(2000, cellData.getJSONObject("2").getJSONObject("1").getIntValue("v"));
        JSONObject formula = cellData.getJSONObject("3").getJSONObject("1");
        assertEquals("=SUM(B2:B3)", formula.getString("f"));
        assertEquals(3234.5, formula.getDoubleValue("v"));
        // 斷言：富文字
        JSONObject body = cellData.getJSONObject("4").getJSONObject("0").getJSONObject("p").getJSONObject("body");
        assertEquals("粗體普通\r\n", body.getString("dataStream"));
        assertEquals(0, body.getJSONArray("textRuns").getJSONObject(0).getIntValue("st"));
        assertEquals(2, body.getJSONArray("textRuns").getJSONObject(0).getIntValue("ed"));
        assertEquals(1, body.getJSONArray("textRuns").getJSONObject(0).getJSONObject("ts").getIntValue("bl"));
        // 斷言：旋轉，向上 45° 是 -45
        assertEquals(-45, styles.getJSONObject(cellData.getJSONObject("4").getJSONObject("1").getString("s")).getJSONObject("tr").getIntValue("a"));
        // 斷言：圖片嵌入為 data 地址，錨點在 E2
        JSONObject drawings = JSON.parseObject(snapshot.getJSONArray("resources").getJSONObject(0).getString("data"));
        JSONObject image = (JSONObject) drawings.getJSONObject("sheet-1").getJSONObject("data").values().iterator().next();
        assertTrue(image.getString("source").startsWith("data:image/png;base64,"));
        assertEquals(4, image.getJSONObject("sheetTransform").getJSONObject("from").getIntValue("column"));
        assertEquals(1, image.getJSONObject("sheetTransform").getJSONObject("from").getIntValue("row"));
    }

    @Test
    void testImportXlsx_date1904() throws IOException {
        // 準備引數：1904 日期系統的工作簿，A1 日期時間、A2 只有時間、A3 普通數值、A4 日期公式（快取值）
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            (workbook.getCTWorkbook().isSetWorkbookPr() ? workbook.getCTWorkbook().getWorkbookPr()
                    : workbook.getCTWorkbook().addNewWorkbookPr()).setDate1904(true);
            org.apache.poi.xssf.usermodel.XSSFSheet sheet = workbook.createSheet("日期");
            org.apache.poi.ss.usermodel.CellStyle dateTime = workbook.createCellStyle();
            dateTime.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd hh:mm"));
            org.apache.poi.ss.usermodel.CellStyle time = workbook.createCellStyle();
            time.setDataFormat(workbook.createDataFormat().getFormat("h:mm"));
            org.apache.poi.ss.usermodel.Cell a1 = sheet.createRow(0).createCell(0);
            a1.setCellValue(java.time.LocalDateTime.of(2026, 11, 29, 12, 0));
            a1.setCellStyle(dateTime);
            org.apache.poi.ss.usermodel.Cell a2 = sheet.createRow(1).createCell(0);
            a2.setCellValue(0.5);
            a2.setCellStyle(time);
            sheet.createRow(2).createCell(0).setCellValue(100);
            org.apache.poi.ss.usermodel.Cell a4 = sheet.createRow(3).createCell(0);
            a4.setCellFormula("A1+1");
            a4.setCellStyle(dateTime);
            workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
            assertTrue(workbook.isDate1904());
            assertEquals(44893.5, a1.getNumericCellValue(), "檔案裡存的是 1904 系統的序列值");
            workbook.write(out);
        }

        // 呼叫
        JSONObject snapshot = AjXlsxSnapshotImporter.importXlsx(out.toByteArray());

        // 斷言：日期換成 1900 系統的序列值（2026-11-29 12:00 是 46355.5），時間、普通數值不動，日期公式的快取值同樣換算
        JSONObject cells = snapshot.getJSONObject("sheets").getJSONObject("sheet-1").getJSONObject("cellData");
        assertEquals(46355.5, cells.getJSONObject("0").getJSONObject("0").getDoubleValue("v"));
        assertEquals(java.time.LocalDateTime.of(2026, 11, 29, 12, 0), org.apache.poi.ss.usermodel.DateUtil.getLocalDateTime(46355.5));
        assertEquals(0.5, cells.getJSONObject("1").getJSONObject("0").getDoubleValue("v"));
        assertEquals(100, cells.getJSONObject("2").getJSONObject("0").getIntValue("v"));
        assertEquals(46356.5, cells.getJSONObject("3").getJSONObject("0").getDoubleValue("v"));
        // 斷言：讀成內部模型後匯出，日期仍是 2026-11-29 12:00，公式重算後是次日
        byte[] exported = AjXlsExportUtil.toXlsxBytes(AjUniverSnapshotReader.read(snapshot));
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(exported))) {
            assertFalse(workbook.isDate1904());
            assertEquals(java.time.LocalDateTime.of(2026, 11, 29, 12, 0), workbook.getSheetAt(0).getRow(0).getCell(0).getLocalDateTimeCellValue());
            assertEquals(java.time.LocalDateTime.of(2026, 11, 30, 12, 0), workbook.getSheetAt(0).getRow(3).getCell(0).getLocalDateTimeCellValue());
        }
    }

    @Test
    void testImportXlsx_date1904_calendarTimeAndDuration() throws IOException {
        // 準備引數：1904 日期系統的工作簿，同一列裡依次是日曆日期、時刻、累計時長，序列值都直接寫入
        String[] formats = {
                "yyyy-mm-dd", "[Red]yyyy/m/d", "[$-804]yyyy\"年\"m\"月\"d\"日\"", "mmm", "m/d/yy h:mm", // 日曆日期：換算
                "h:mm", "hh:mm:ss", "mm:ss", "h:mm AM/PM",                                              // 時刻：不動
                "[h]:mm", "[hh]:mm:ss", "[m]", "[mm]:ss", "[s]", "[Blue][h]:mm"                         // 累計時長：不動
        };
        double[] serials = {44893, 44893, 44893, 44893, 44893.5, 0.5, 0.75, 0.01, 0.25, 1.5, 1.5, 1.5, 1.5, 1.5, 1.5};
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            (workbook.getCTWorkbook().isSetWorkbookPr() ? workbook.getCTWorkbook().getWorkbookPr()
                    : workbook.getCTWorkbook().addNewWorkbookPr()).setDate1904(true);
            org.apache.poi.xssf.usermodel.XSSFSheet sheet = workbook.createSheet("格式");
            for (int i = 0; i < formats.length; i++) {
                org.apache.poi.ss.usermodel.CellStyle style = workbook.createCellStyle();
                style.setDataFormat(workbook.createDataFormat().getFormat(formats[i]));
                org.apache.poi.ss.usermodel.Row row = sheet.createRow(i);
                row.createCell(0).setCellValue(serials[i]);
                row.getCell(0).setCellStyle(style);
                // B 列是引用 A 列的公式，帶同樣的格式：快取值與常量同樣處理
                row.createCell(1).setCellFormula("A" + (i + 1));
                row.getCell(1).setCellStyle(style);
            }
            workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
            workbook.write(out);
        }

        // 呼叫
        JSONObject snapshot = AjXlsxSnapshotImporter.importXlsx(out.toByteArray());

        // 斷言：前 5 個日曆日期加 1462 天，時刻與累計時長（36:00 是 1.5）原樣
        JSONObject cells = snapshot.getJSONObject("sheets").getJSONObject("sheet-1").getJSONObject("cellData");
        for (int i = 0; i < formats.length; i++) {
            double expected = i < 5 ? serials[i] + 1462 : serials[i];
            assertEquals(expected, cells.getJSONObject(String.valueOf(i)).getJSONObject("0").getDoubleValue("v"), 1e-9, "常量 " + formats[i]);
            assertEquals(expected, cells.getJSONObject(String.valueOf(i)).getJSONObject("1").getDoubleValue("v"), 1e-9, "公式快取值 " + formats[i]);
            assertEquals(i < 5, AjXlsxSnapshotImporter.isCalendarPattern(formats[i]), formats[i]);
        }
        // 斷言：匯出後日歷日期是 2026-11-29，累計時長仍顯示 36:00
        byte[] exported = AjXlsExportUtil.toXlsxBytes(AjUniverSnapshotReader.read(snapshot));
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(exported))) {
            org.apache.poi.ss.usermodel.DataFormatter formatter = new org.apache.poi.ss.usermodel.DataFormatter();
            assertEquals("2026-11-29", formatter.formatCellValue(workbook.getSheetAt(0).getRow(0).getCell(0)));
            assertEquals("36:00", formatter.formatCellValue(workbook.getSheetAt(0).getRow(9).getCell(0)));
            assertEquals(1.5, workbook.getSheetAt(0).getRow(9).getCell(0).getNumericCellValue(), 1e-9);
            assertEquals("12:00", formatter.formatCellValue(workbook.getSheetAt(0).getRow(5).getCell(0)));
        }
    }

    @Test
    void testImportXlsx_errorCell() throws IOException {
        // 準備引數：B1 是錯誤值 #N/A，B2 是同樣文字的文字；A1、A2 分別對它們求 ISERROR、ISNA
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            org.apache.poi.xssf.usermodel.XSSFSheet sheet = workbook.createSheet("錯誤");
            org.apache.poi.ss.usermodel.Row row1 = sheet.createRow(0);
            org.apache.poi.ss.usermodel.Row row2 = sheet.createRow(1);
            row1.createCell(1).setCellErrorValue(org.apache.poi.ss.usermodel.FormulaError.NA.getCode());
            row2.createCell(1).setCellValue("#N/A");
            row1.createCell(0).setCellFormula("ISERROR(B1)");
            row2.createCell(0).setCellFormula("ISERROR(B2)");
            row1.createCell(2).setCellFormula("ISNA(B1)");
            workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
            assertTrue(row1.getCell(0).getBooleanCellValue());
            workbook.write(out);
        }

        // 呼叫
        JSONObject snapshot = AjXlsxSnapshotImporter.importXlsx(out.toByteArray());

        // 斷言：錯誤值帶型別標記，文字沒有
        JSONObject cells = snapshot.getJSONObject("sheets").getJSONObject("sheet-1").getJSONObject("cellData");
        assertEquals("#N/A", cells.getJSONObject("0").getJSONObject("1").getString("v"));
        assertEquals("e", cells.getJSONObject("0").getJSONObject("1").getJSONObject("custom").getString("ajCt"));
        assertNull(cells.getJSONObject("1").getJSONObject("1").get("custom"));
        // 斷言：讀成內部模型後匯出，B1 仍是錯誤值 #N/A、B2 是文字；重算後 ISERROR、ISNA 的結果同原始檔
        byte[] exported = AjXlsExportUtil.toXlsxBytes(AjUniverSnapshotReader.read(snapshot));
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(exported))) {
            org.apache.poi.xssf.usermodel.XSSFSheet sheet = workbook.getSheetAt(0);
            assertEquals(org.apache.poi.ss.usermodel.CellType.ERROR, sheet.getRow(0).getCell(1).getCellType());
            assertEquals(org.apache.poi.ss.usermodel.FormulaError.NA.getCode(), sheet.getRow(0).getCell(1).getErrorCellValue());
            assertEquals(org.apache.poi.ss.usermodel.CellType.STRING, sheet.getRow(1).getCell(1).getCellType());
            assertTrue(sheet.getRow(0).getCell(0).getBooleanCellValue(), "ISERROR(錯誤值)");
            assertFalse(sheet.getRow(1).getCell(0).getBooleanCellValue(), "ISERROR(文字)");
            assertTrue(sheet.getRow(0).getCell(2).getBooleanCellValue(), "ISNA(錯誤值)");
        }
    }

    @Test
    void testImportXlsx_notXlsx() {
        // 呼叫並斷言：不是 xlsx 的內容丟擲異常，由服務層轉成匯入失敗的提示
        assertThrows(Exception.class, () -> AjXlsxSnapshotImporter.importXlsx("not a zip".getBytes()));
    }

    @Test
    void testImportXlsx_thenExport_sameAsSource() throws IOException {
        // 準備引數
        byte[] source = sampleXlsx();

        // 呼叫：匯入成快照，讀成內部模型，再匯出
        List<JSONObject> sheets = AjUniverSnapshotReader.read(
                AjUniverSnapshotUtil.parse(JSON.toJSONString(AjXlsxSnapshotImporter.importXlsx(source))));
        byte[] exported = AjXlsExportUtil.toXlsxBytes(sheets);

        // 斷言：值、公式、合併、隱藏行、數字格式、字型、垂直對齊、換行、旋轉、圖片位置與來源一致。
        // 下列差異來自匯出的既有口徑，與匯入無關，把來源按這些口徑換算後再比較：
        // 1. 沒有設定水平對齊的單元格（Excel 的「常規」）：數值匯出成靠右、邏輯值居中、文字靠左，即常規對齊顯示出來的樣子
        // 2. 非細線的邊框：匯出把線型編號當成 POI 的編號（既有問題，見 progress.md），不比較線型
        // 3. 隱藏的列、凍結窗格，匯出不寫
        String expected = lineStyles(normalize(describe(source)))
                .replaceAll("(NUMERIC [^|]*\\| [^\\n]*?)align=GENERAL,", "$1align=RIGHT,")
                .replaceAll("(BOOLEAN [^|]*\\| [^\\n]*?)align=GENERAL,", "$1align=CENTER,").replace("align=GENERAL,", "align=LEFT,")
                .replace("[銷售] column 3 width=2048 hidden=true\n", "");
        assertEquals(expected, lineStyles(normalize(describe(exported))));
    }

    @ParameterizedTest
    @MethodSource("snapshotFixtures")
    void testExportThenImportThenExport_stable(String resource) throws IOException {
        // 準備引數：樣例快照匯出的 xlsx
        byte[] first = AjXlsExportUtil.toXlsxBytes(AjUniverSnapshotAdapterTest.readSheets(resource));

        // 呼叫：匯入再匯出
        List<JSONObject> sheets = AjUniverSnapshotReader.read(
                AjUniverSnapshotUtil.parse(JSON.toJSONString(AjXlsxSnapshotImporter.importXlsx(first))));
        byte[] second = AjXlsExportUtil.toXlsxBytes(sheets);

        // 斷言：檔案往返後值、合併、樣式、行高列寬、圖片一致
        // 非細線的邊框不比較線型，原因同上
        assertEquals(lineStyles(normalize(describe(first))), lineStyles(normalize(describe(second))), resource);
    }

    private static String describe(byte[] xlsx) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(new java.io.ByteArrayInputStream(xlsx))) {
            return AjXlsxAssert.describe(workbook);
        }
    }

    /**
     * 檔案往返不比較的項：字型、邊框顏色的「自動」與顯式黑色（顯示相同）；頁面方向（匯入不讀頁面設定）；圖表（匯入不讀圖表，同舊的匯入）
     */
    private static String normalize(String description) {
        return description.replace(",FF000000 fill=", ",- fill=").replace("/FF000000", "/-").replaceAll(" landscape=(true|false)", "")
                .replaceAll("(?m)^\\[[^\\]]*\\] chart .*\\n?", "").trim(); // 圖表行在末尾時去掉後會留一個換行
    }

    /**
     * 非細線的邊框線型統一成一個記號：匯出把線型編號當成 POI 的編號，非細線的線型經檔案往返會變（既有問題）
     */
    private static String lineStyles(String description) {
        return description.replaceAll("\\b(MEDIUM_DASH_DOT_DOT|MEDIUM_DASH_DOT|MEDIUM_DASHED|SLANTED_DASH_DOT|DASH_DOT_DOT|DASH_DOT|MEDIUM|DASHED|DOTTED|THICK|DOUBLE|HAIR)/", "OTHER/");
    }

}
