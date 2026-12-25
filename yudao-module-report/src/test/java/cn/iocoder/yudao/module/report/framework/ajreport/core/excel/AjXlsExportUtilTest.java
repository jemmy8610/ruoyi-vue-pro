package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.util.Units;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFPicture;
import org.apache.poi.xssf.usermodel.XSSFRichTextString;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjXlsExportUtil} 的單元測試：生成 xlsx 後用 POI 讀回斷言
 *
 * @author 芋道原始碼
 */
public class AjXlsExportUtilTest {

    private static List<JSONObject> parse(String json) {
        return new ArrayList<>(JSON.parseArray(json).toJavaList(JSONObject.class));
    }

    private static XSSFWorkbook roundTrip(List<JSONObject> sheets) throws IOException {
        return new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(sheets)));
    }

    private static final String WORKBOOK = "[{\"name\":\"銷售報表\",\"status\":1,\"config\":{"
            + "\"columnlen\":{\"0\":100,\"1\":80},\"rowlen\":{\"0\":30},"
            + "\"borderInfo\":["
            + "{\"rangeType\":\"cell\",\"value\":{\"row_index\":1,\"col_index\":0,\"l\":{\"style\":1,\"color\":\"rgb(255, 0, 0)\"},"
            + "\"r\":{\"style\":1,\"color\":\"rgb(255, 0, 0)\"},\"t\":{\"style\":1,\"color\":\"rgb(255, 0, 0)\"},\"b\":{\"style\":1,\"color\":\"rgb(255, 0, 0)\"}}},"
            + "{\"rangeType\":\"range\",\"borderType\":\"border-bottom\",\"style\":\"5\",\"color\":\"#000000\","
            + "\"range\":[{\"row\":[2,2],\"column\":[0,1]}]}]},"
            + "\"celldata\":["
            // 合併單元格（標題）：A1:C1，加粗、16 號、背景色、紅色字、居中
            + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"銷售報表\",\"m\":\"銷售報表\",\"bl\":1,\"fs\":16,\"ht\":0,\"bg\":\"#ffcc00\",\"fc\":\"rgb(255, 0, 0)\","
            + "\"mc\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":3}}},"
            // 被合併覆蓋的單元格
            + "{\"r\":0,\"c\":1,\"v\":{\"mc\":{\"r\":0,\"c\":0}}},"
            + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"名稱\",\"m\":\"名稱\"}},"
            // 數值單元格（ct.t = n）
            + "{\"r\":1,\"c\":1,\"v\":{\"v\":123.5,\"m\":\"123.5\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
            // 字串（ct.t = s），數字轉文字：保留前導零
            + "{\"r\":1,\"c\":2,\"v\":{\"v\":\"007\",\"m\":\"007\",\"ct\":{\"fa\":\"@\",\"t\":\"s\"}}},"
            // 資料集展開出來的數字文字，格式為數值：寫成數值
            + "{\"r\":2,\"c\":1,\"v\":{\"v\":\"76.5\",\"m\":\"76.5\",\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"}}},"
            // 公式
            + "{\"r\":3,\"c\":1,\"v\":{\"v\":\"\",\"f\":\"=SUM(B2:B3)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
            // 縱向合併 A5:A6
            + "{\"r\":4,\"c\":0,\"v\":{\"v\":\"合併\",\"m\":\"合併\",\"mc\":{\"r\":4,\"c\":0,\"rs\":2,\"cs\":1}}},"
            // 日期
            + "{\"r\":6,\"c\":0,\"v\":{\"v\":\"2024-03-05\",\"m\":\"2024-03-05\",\"ct\":{\"fa\":\"yyyy-MM-dd\",\"t\":\"d\"}}},"
            // v 直接是字串
            + "{\"r\":7,\"c\":0,\"v\":\"純文字\"}"
            + "]}]";

    @Test
    public void testToXlsx_valuesMergesFormulasAndDimensions() throws IOException {
        // 呼叫：用樣例工作簿 WORKBOOK 生成 xlsx 並用 POI 讀回
        try (XSSFWorkbook wb = roundTrip(parse(WORKBOOK))) {
            // 斷言：工作表、單元格值與型別、合併區域、行列尺寸（分項見下）
            assertEquals(1, wb.getNumberOfSheets());
            Sheet sheet = wb.getSheetAt(0);
            assertEquals("銷售報表", sheet.getSheetName());

            // 中文
            assertEquals("銷售報表", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("名稱", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("純文字", sheet.getRow(7).getCell(0).getStringCellValue());
            // 數字：ct.t = n 的數值與數字文字都是數值單元格
            Cell number = sheet.getRow(1).getCell(1);
            assertEquals(CellType.NUMERIC, number.getCellType());
            assertEquals(123.5, number.getNumericCellValue(), 0.0001);
            Cell numberText = sheet.getRow(2).getCell(1);
            assertEquals(CellType.NUMERIC, numberText.getCellType());
            assertEquals(76.5, numberText.getNumericCellValue(), 0.0001);
            assertEquals("#,##0.00", numberText.getCellStyle().getDataFormatString());
            // 字串格式保留前導零
            Cell text = sheet.getRow(1).getCell(2);
            assertEquals(CellType.STRING, text.getCellType());
            assertEquals("007", text.getStringCellValue());
            // 公式：去掉開頭的 =，POI 能計算出 123.5 + 76.5 = 200
            Cell formula = sheet.getRow(3).getCell(1);
            assertEquals(CellType.FORMULA, formula.getCellType());
            assertEquals("SUM(B2:B3)", formula.getCellFormula());
            assertEquals(200.0, wb.getCreationHelper().createFormulaEvaluator().evaluate(formula).getNumberValue(), 0.0001);
            // 日期
            Cell date = sheet.getRow(6).getCell(0);
            assertTrue(DateUtil.isCellDateFormatted(date));
            assertEquals(LocalDate.of(2024, 3, 5), date.getLocalDateTimeCellValue().toLocalDate());

            // 合併區域：A1:C1、A5:A6（被覆蓋的單元格不產生合併）
            List<String> merged = sheet.getMergedRegions().stream().map(CellRangeAddress::formatAsString)
                    .sorted().collect(Collectors.toList());
            assertEquals(java.util.Arrays.asList("A1:C1", "A5:A6"), merged);

            // 行列數：最後一行 7（第 8 行），第 1 行有 3 個單元格
            assertEquals(7, sheet.getLastRowNum());
            assertEquals(3, sheet.getRow(1).getLastCellNum());
            // 列寬 = 畫素 × 32；行高 30pt
            assertEquals(100 * 32, sheet.getColumnWidth(0));
            assertEquals(80 * 32, sheet.getColumnWidth(1));
            assertEquals(30f, sheet.getRow(0).getHeightInPoints(), 0.01);
        }
    }

    /**
     * 設計器裡儲存的公式結果（v）是對著未展開的佔位符算出來的（0、#VALUE!）；匯出的快取值必須按展開後的資料重算，
     * 不能保留設計器裡的舊結果。不依賴公式計算器讀取：直接讀快取值
     */
    @Test
    public void testToXlsx_formulaCachedValuesRecalculatedFromExpandedData() throws IOException {
        // 準備引數：帶設計器舊公式結果的工作表（各行含義見下方說明）
        String json = "[{\"name\":\"s\",\"celldata\":["
                // 展開後的數值列（資料集展開出來的數字文字，格式為數值）
                + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"20997.00\",\"ct\":{\"fa\":\"##0.00\",\"t\":\"n\"}}},"
                + "{\"r\":2,\"c\":0,\"v\":{\"v\":\"3990.00\",\"ct\":{\"fa\":\"##0.00\",\"t\":\"n\"}}},"
                + "{\"r\":3,\"c\":0,\"v\":{\"v\":\"4485.00\",\"ct\":{\"fa\":\"##0.00\",\"t\":\"n\"}}},"
                // 靜態單價
                + "{\"r\":0,\"c\":2,\"v\":{\"v\":2,\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
                // 帶舊結果的公式：求和 0、行內計算 #VALUE!、引用靜態單元格、計數、平均值
                + "{\"r\":0,\"c\":1,\"v\":{\"v\":0,\"f\":\"=SUM(A2:A4)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
                + "{\"r\":1,\"c\":1,\"v\":{\"v\":\"#VALUE!\",\"f\":\"=A2*0.1\",\"ct\":{\"fa\":\"General\",\"t\":\"e\"}}},"
                + "{\"r\":2,\"c\":1,\"v\":{\"v\":\"#VALUE!\",\"f\":\"=A3*$C$1\",\"ct\":{\"fa\":\"General\",\"t\":\"e\"}}},"
                + "{\"r\":3,\"c\":1,\"v\":{\"v\":0,\"f\":\"COUNT(A2:A4)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
                + "{\"r\":4,\"c\":1,\"v\":{\"v\":\"#VALUE!\",\"f\":\"=AVERAGE(A2:A4)\",\"ct\":{\"fa\":\"General\",\"t\":\"e\"}}},"
                // 迴圈引用：匯出不失敗，快取值是錯誤值
                + "{\"r\":5,\"c\":1,\"v\":{\"v\":0,\"f\":\"=B7\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
                + "{\"r\":6,\"c\":1,\"v\":{\"v\":0,\"f\":\"=B6\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
                // 不認識的函式：公式照寫，計算失敗不影響匯出
                + "{\"r\":7,\"c\":1,\"v\":{\"v\":0,\"f\":\"=NO_SUCH_FUNC(A2)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
                // 無法解析的公式：設計器存的舊結果 5 不保留
                + "{\"r\":8,\"c\":1,\"v\":{\"v\":5,\"f\":\"=SUM((\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}}"
                + "]}]";
        // 呼叫：生成 xlsx 並讀回
        try (XSSFWorkbook wb = roundTrip(parse(json))) {
            Sheet sheet = wb.getSheetAt(0);
            // 斷言：公式的快取值按展開後的資料重算
            assertEquals("SUM(A2:A4)", sheet.getRow(0).getCell(1).getCellFormula());
            assertEquals(29472.0, sheet.getRow(0).getCell(1).getNumericCellValue(), 0.0001);
            assertEquals(2099.7, sheet.getRow(1).getCell(1).getNumericCellValue(), 0.0001);
            assertEquals(7980.0, sheet.getRow(2).getCell(1).getNumericCellValue(), 0.0001);
            assertEquals(3.0, sheet.getRow(3).getCell(1).getNumericCellValue(), 0.0001);
            assertEquals(9824.0, sheet.getRow(4).getCell(1).getNumericCellValue(), 0.0001);
            // 斷言：迴圈引用不使匯出失敗，快取值統一為 #VALUE!（不是 POI 內部的 ~CIRCULAR~REF~）
            Cell circular = sheet.getRow(5).getCell(1);
            assertEquals(CellType.FORMULA, circular.getCellType());
            assertEquals(CellType.ERROR, circular.getCachedFormulaResultType());
            assertEquals(FormulaError.VALUE.getCode(), circular.getErrorCellValue());
            // 斷言：不認識的函式公式照寫，計算失敗的快取值統一為 #VALUE!
            Cell unknownFunc = sheet.getRow(7).getCell(1);
            assertEquals(CellType.FORMULA, unknownFunc.getCellType());
            assertEquals("NO_SUCH_FUNC(A2)", unknownFunc.getCellFormula());
            assertEquals(CellType.ERROR, unknownFunc.getCachedFormulaResultType());
            assertEquals(FormulaError.VALUE.getCode(), unknownFunc.getErrorCellValue());
            // 斷言：無法解析的公式同計算失敗顯示 #VALUE!，不保留舊結果
            Cell unparsable = sheet.getRow(8).getCell(1);
            assertEquals(CellType.ERROR, unparsable.getCellType());
            assertEquals(FormulaError.VALUE.getCode(), unparsable.getErrorCellValue());
        }
    }

    /**
     * 公式工作簿：第一個工作表「彙總」的 B 列都是帶設計器舊結果的公式，引用第二個工作表「明細」、日期、無法計算、Excel 錯誤值、
     * 無法解析各一種；預覽、xlsx、PDF 共用（{@link AjXlsPdfWriterTest}）
     */
    static final String FORMULA_WORKBOOK = "[{\"name\":\"彙總\",\"celldata\":["
            + "{\"r\":0,\"c\":0,\"v\":{\"v\":46023,\"m\":\"2026-01-01\",\"ct\":{\"fa\":\"yyyy-MM-dd\",\"t\":\"d\"}}},"
            // 跨工作表：明細!A1 * 2，千分位兩位小數
            + "{\"r\":0,\"c\":1,\"v\":{\"v\":0,\"m\":\"0.00\",\"f\":\"=明細!A1*2\",\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"}}},"
            // 跨工作表，舊結果是錯誤值：算出數值後值型別改回 n
            + "{\"r\":1,\"c\":1,\"v\":{\"v\":\"#VALUE!\",\"m\":\"#VALUE!\",\"f\":\"=明細!A1+明細!A2\",\"ct\":{\"fa\":\"General\",\"t\":\"e\"}}},"
            // 日期：A1 加一天，按日期格式顯示
            + "{\"r\":2,\"c\":1,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=A1+1\",\"ct\":{\"fa\":\"yyyy-MM-dd\",\"t\":\"d\"}}},"
            // 無法計算：不認識的函式、迴圈引用
            + "{\"r\":3,\"c\":1,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=NO_SUCH_FUNC(1)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
            + "{\"r\":4,\"c\":1,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=B5\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
            // Excel 自己的錯誤值照常顯示
            + "{\"r\":5,\"c\":1,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=1/0\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
            // 無法解析：舊結果 5 不保留
            + "{\"r\":6,\"c\":1,\"v\":{\"v\":5,\"m\":\"5\",\"f\":\"=SUM((\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}}"
            + "]},{\"name\":\"明細\",\"celldata\":["
            + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"1234.5\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
            + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"10\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}}"
            + "]}]";

    @Test
    public void testRecalculateFormulas_sameResultAsXlsx() throws IOException {
        // 準備引數：帶設計器舊結果的公式工作簿
        List<JSONObject> preview = parse(FORMULA_WORKBOOK);

        // 呼叫：預覽重算
        AjXlsExportUtil.recalculateFormulas(preview);

        // 斷言：v.m 按值格式顯示重算結果，v.v 是原始值，公式 f 保留
        JSONArray cells = preview.get(0).getJSONArray("celldata");
        JSONObject crossSheet = cells.getJSONObject(1).getJSONObject("v");
        assertEquals(2469.0, crossSheet.getDoubleValue("v"), 0.0001);
        assertEquals("2,469.00", crossSheet.getString("m"));
        assertEquals("=明細!A1*2", crossSheet.getString("f"));
        assertEquals("#,##0.00", crossSheet.getJSONObject("ct").getString("fa")); // 值格式保留
        // 舊結果是錯誤值、現在算出數值：值型別改回 n
        JSONObject oldError = cells.getJSONObject(2).getJSONObject("v");
        assertEquals("1244.5", oldError.getString("m"));
        assertEquals("n", oldError.getJSONObject("ct").getString("t"));
        // 日期：按日期格式顯示，值是日期序列號，值型別仍是 d
        JSONObject date = cells.getJSONObject(3).getJSONObject("v");
        assertEquals("2026-01-02", date.getString("m"));
        assertEquals(46024.0, date.getDoubleValue("v"), 0.0001);
        assertEquals("d", date.getJSONObject("ct").getString("t"));
        // 無法計算：不認識的函式、迴圈引用統一顯示 #VALUE!，值型別 e
        for (int i : new int[]{4, 5}) {
            JSONObject failed = cells.getJSONObject(i).getJSONObject("v");
            assertEquals("#VALUE!", failed.getString("v"));
            assertEquals("#VALUE!", failed.getString("m"));
            assertEquals("e", failed.getJSONObject("ct").getString("t"));
        }
        // Excel 的錯誤值照常顯示
        assertEquals("#DIV/0!", cells.getJSONObject(6).getJSONObject("v").getString("m"));
        // 無法解析的公式同樣顯示 #VALUE!，公式保留，便於在設計器裡修改
        JSONObject unparsable = cells.getJSONObject(7).getJSONObject("v");
        assertEquals("#VALUE!", unparsable.getString("v"));
        assertEquals("#VALUE!", unparsable.getString("m"));
        assertEquals("e", unparsable.getJSONObject("ct").getString("t"));
        assertEquals("=SUM((", unparsable.getString("f"));

        // 斷言：與匯出的 xlsx 快取值逐格一致（按同一個格式化器讀快取值）
        try (XSSFWorkbook wb = roundTrip(parse(FORMULA_WORKBOOK))) {
            DataFormatter formatter = AjXlsExportUtil.newFormulaResultFormatter();
            Sheet sheet = wb.getSheetAt(0);
            for (int r = 0; r <= 6; r++) {
                assertEquals(cells.getJSONObject(r + 1).getJSONObject("v").getString("m"),
                        formatter.formatCellValue(sheet.getRow(r).getCell(1)), "B" + (r + 1));
            }
        }
    }

    @Test
    public void testRecalculateFormulas_noFormula_unchanged() {
        // 準備引數：沒有公式的工作簿，舊顯示文字 m 與值 v 不同，被改寫就能看出來
        List<JSONObject> sheets = parse("[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":1234.5,\"m\":\"舊文字\",\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"}}},"
                + "{\"r\":1,\"c\":0,\"v\":\"文字\"}]}]");
        String before = JSON.toJSONString(sheets);

        // 呼叫
        AjXlsExportUtil.recalculateFormulas(sheets);

        // 斷言：內容不變
        assertEquals(before, JSON.toJSONString(sheets));
    }

    @Test
    public void testToXlsx_styles_fontFillAlignmentAndBorders() throws IOException {
        // 呼叫：用樣例工作簿 WORKBOOK 生成 xlsx 並讀回
        try (XSSFWorkbook wb = roundTrip(parse(WORKBOOK))) {
            Sheet sheet = wb.getSheetAt(0);
            // 斷言：標題單元格的字型、填充、對齊
            CellStyle title = sheet.getRow(0).getCell(0).getCellStyle();
            XSSFFont font = (XSSFFont) wb.getFontAt(title.getFontIndex());
            assertTrue(font.getBold());
            assertEquals(16, font.getFontHeightInPoints());
            // 精確顏色：fc rgb(255, 0, 0)、背景 #ffcc00（源會近似到調色盤）
            assertArrayEquals(new byte[]{(byte) 255, 0, 0}, font.getXSSFColor().getRGB());
            assertEquals(FillPatternType.SOLID_FOREGROUND, title.getFillPattern());
            assertArrayEquals(new byte[]{(byte) 0xff, (byte) 0xcc, 0}, ((XSSFColor) title.getFillForegroundColorColor()).getRGB());
            assertEquals(HorizontalAlignment.CENTER, title.getAlignment());
            assertEquals(VerticalAlignment.CENTER, title.getVerticalAlignment()); // 預設居中

            // 單個單元格邊框：四邊都有，紅色
            CellStyle bordered = sheet.getRow(1).getCell(0).getCellStyle();
            assertEquals(BorderStyle.THIN, bordered.getBorderLeft());
            assertEquals(BorderStyle.THIN, bordered.getBorderTop());
            assertArrayEquals(new byte[]{(byte) 255, 0, 0},
                    ((org.apache.poi.xssf.usermodel.XSSFCellStyle) bordered).getLeftBorderXSSFColor().getRGB());
            // 選區邊框 border-bottom（style 5 = THICK）：只改選區內的單元格自己的樣式
            assertEquals(BorderStyle.THICK, sheet.getRow(2).getCell(1).getCellStyle().getBorderBottom());
            // 沒有邊框的單元格不受影響（源會改到共用樣式）
            assertEquals(BorderStyle.NONE, sheet.getRow(1).getCell(2).getCellStyle().getBorderLeft());
            assertEquals(BorderStyle.NONE, sheet.getRow(1).getCell(2).getCellStyle().getBorderBottom());
            // 選區裡原本不存在的單元格被建立出來
            assertNotNull(sheet.getRow(2).getCell(0));
            assertEquals(BorderStyle.THICK, sheet.getRow(2).getCell(0).getCellStyle().getBorderBottom());
        }
    }

    @Test
    public void testToXlsx_manyCellsShareStyles_noStyleOverflow() throws IOException {
        // 源每個單元格新建一個樣式，超過 64000 個會失敗；這裡 70000 個同樣式單元格
        StringBuilder cells = new StringBuilder();
        for (int r = 0; r < 70000; r++) {
            if (r > 0) {
                cells.append(',');
            }
            cells.append("{\"r\":").append(r).append(",\"c\":0,\"v\":{\"v\":\"行").append(r).append("\",\"bl\":1,\"bg\":\"#eeeeee\"}}");
        }
        List<JSONObject> sheets = parse("[{\"name\":\"big\",\"celldata\":[" + cells + "]}]");

        // 呼叫：生成 xlsx 並讀回
        try (XSSFWorkbook wb = roundTrip(sheets)) {
            // 斷言：70000 行全部寫出，樣式被共用，樣式數遠小於單元格數
            Sheet sheet = wb.getSheetAt(0);
            assertEquals(69999, sheet.getLastRowNum());
            assertEquals("行69999", sheet.getRow(69999).getCell(0).getStringCellValue());
            assertTrue(wb.getNumCellStyles() < 10, "樣式數：" + wb.getNumCellStyles());
        }
    }

    @Test
    public void testToXlsx_expandedStyledCellsWithoutValue_keepFillAndMerge() throws IOException {
        // 準備引數：只有背景色的 A1、左上角為空的合併區域 A2:B3（背景色），經展開器處理後匯出（UP-04：源展開時丟棄這兩類單元格）
        List<JSONObject> sheets = parse("[{\"name\":\"s\",\"config\":{\"merge\":{\"1_0\":{\"r\":1,\"c\":0,\"rs\":2,\"cs\":2}}},\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"bg\":\"#ff0000\"}},"
                + "{\"r\":1,\"c\":0,\"v\":{\"bg\":\"#00ff00\",\"mc\":{\"r\":1,\"c\":0,\"rs\":2,\"cs\":2}}},"
                + "{\"r\":1,\"c\":1,\"v\":{\"mc\":{\"r\":1,\"c\":0}}}]}]");
        new AjExcelSheetExpander(null, null, null).expand(sheets);

        // 呼叫
        try (XSSFWorkbook wb = roundTrip(sheets)) {
            Sheet sheet = wb.getSheetAt(0);
            // 斷言：A1 保留紅色填充，內容為空
            CellStyle a1 = sheet.getRow(0).getCell(0).getCellStyle();
            assertEquals(FillPatternType.SOLID_FOREGROUND, a1.getFillPattern());
            assertArrayEquals(new byte[]{(byte) 0xff, 0, 0}, ((XSSFColor) a1.getFillForegroundColorColor()).getRGB());
            assertEquals("", sheet.getRow(0).getCell(0).getStringCellValue());
            // 斷言：A2:B3 保留合併與綠色填充
            assertEquals(1, sheet.getNumMergedRegions());
            assertEquals("A2:B3", sheet.getMergedRegion(0).formatAsString());
            assertArrayEquals(new byte[]{0, (byte) 0xff, 0},
                    ((XSSFColor) sheet.getRow(1).getCell(0).getCellStyle().getFillForegroundColorColor()).getRGB());
        }
    }

    /**
     * 沒有值的富文字：A1:B1 合併（被覆蓋的 B1 帶隱藏值），A1 沒有 v.v 鍵，A2 的 v.v 為空串，A3 的 v.v 為 null；C 列用 LEN 引用它們
     */
    private static final String RICH_TEXT_JSON = "[{\"name\":\"s\",\"config\":{\"merge\":{\"0_0\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":2}}},"
            + "\"celldata\":["
            + "{\"r\":0,\"c\":0,\"v\":{\"ct\":{\"fa\":\"General\",\"t\":\"inlineStr\",\"s\":[{\"v\":\"AB\",\"bl\":1},"
            + "{\"v\":\"CD\",\"fc\":\"#ff0000\"}]},\"mc\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":2}}},"
            + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"隱藏\",\"m\":\"隱藏\",\"mc\":{\"r\":0,\"c\":0}}},"
            + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"\",\"ct\":{\"fa\":\"General\",\"t\":\"inlineStr\",\"s\":[{\"v\":\"甲\"},{\"v\":\"乙丙\"}]}}},"
            + "{\"r\":2,\"c\":0,\"v\":{\"v\":null,\"ct\":{\"fa\":\"General\",\"t\":\"inlineStr\",\"s\":[{\"v\":\"x\"},{\"v\":\"yz\"}]}}},"
            + "{\"r\":0,\"c\":2,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=LEN(A1)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
            + "{\"r\":1,\"c\":2,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=LEN(A2)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
            + "{\"r\":2,\"c\":2,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=LEN(A3)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}}]}]";

    @Test
    public void testRecalculateAndToXlsx_richTextWithoutValue_fullTextAndJsonUnchanged() throws IOException {
        // 準備引數：經展開器處理（同預覽、匯出）
        List<JSONObject> sheets = parse(RICH_TEXT_JSON);
        new AjExcelSheetExpander(null, null, null).expand(sheets);
        // 展開時深複製會丟掉值為 null 的鍵，這裡補回 A3 顯式的 v.v = null
        for (Object item : sheets.get(0).getJSONArray("celldata")) {
            JSONObject cell = (JSONObject) item;
            if (cell.getIntValue("r") == 2 && cell.getIntValue("c") == 0) {
                cell.getJSONObject("v").put("v", null);
            }
        }
        String richCellsBefore = richTextCells(sheets);
        assertTrue(richCellsBefore.contains("\"v\":null"), richCellsBefore);

        // 呼叫：預覽用的公式重算
        AjXlsExportUtil.recalculateFormulas(sheets);

        // 斷言：LEN 按全部段落計算；富文字單元格的 JSON 不被改寫（不補 v.v，各段原樣）
        JSONArray cells = sheets.get(0).getJSONArray("celldata");
        assertEquals(richCellsBefore, richTextCells(sheets));
        assertEquals("4", formulaText(cells, 0));
        assertEquals("3", formulaText(cells, 1));
        assertEquals("3", formulaText(cells, 2));

        // 呼叫：匯出 xlsx
        try (XSSFWorkbook wb = roundTrip(sheets)) {
            Sheet sheet = wb.getSheetAt(0);
            // 斷言：完整文字；A1 兩段保留各自的字型；合併保留，被覆蓋的 B1 不寫隱藏值
            XSSFRichTextString a1 = (XSSFRichTextString) sheet.getRow(0).getCell(0).getRichStringCellValue();
            assertEquals("ABCD", a1.getString());
            assertEquals(2, a1.numFormattingRuns());
            assertTrue(a1.getFontOfFormattingRun(0).getBold());
            assertFalse(a1.getFontOfFormattingRun(1).getBold());
            assertArrayEquals(new byte[]{(byte) 0xff, 0, 0}, a1.getFontOfFormattingRun(1).getXSSFColor().getRGB());
            assertTrue(sheet.getRow(0).getCell(0).getCellStyle().getWrapText());
            assertEquals("甲乙丙", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("xyz", sheet.getRow(2).getCell(0).getStringCellValue());
            assertEquals("A1:B1", sheet.getMergedRegion(0).formatAsString());
            assertEquals("", sheet.getRow(0).getCell(1).getStringCellValue());
            assertEquals(4, sheet.getRow(0).getCell(2).getNumericCellValue());
        }
    }

    /**
     * 第 0 列（富文字）單元格的 JSON
     */
    private static String richTextCells(List<JSONObject> sheets) {
        return sheets.get(0).getJSONArray("celldata").stream()
                .filter(cell -> ((JSONObject) cell).getIntValue("c") == 0)
                .map(cell -> JSON.toJSONString(cell, com.alibaba.fastjson2.JSONWriter.Feature.WriteNulls))
                .collect(Collectors.joining("\n"));
    }

    /**
     * 第 row 行 C 列公式的顯示文字
     */
    private static String formulaText(JSONArray cells, int row) {
        for (Object item : cells) {
            JSONObject cell = (JSONObject) item;
            if (cell.getIntValue("r") == row && cell.getIntValue("c") == 2) {
                return cell.getJSONObject("v").getString("m");
            }
        }
        return fail("沒有 (" + row + ",2)");
    }

    @Test
    public void testToXlsx_sheetNamesAreSanitizedAndDeduplicated() throws IOException {
        // 呼叫：匯出兩個非法字元的同名工作表和一個沒有名稱的工作表
        try (XSSFWorkbook wb = roundTrip(parse("[{\"name\":\"a/b\"},{\"name\":\"a/b\"},{}]"))) {
            // 斷言：非法字元被替換，重名自動加序號，沒有名稱的按位置命名
            assertEquals(3, wb.getNumberOfSheets());
            assertEquals("a b", wb.getSheetName(0)); // POI 把非法字元換成空格
            assertEquals("a b(1)", wb.getSheetName(1));
            assertEquals("sheet2", wb.getSheetName(2));
        }
    }

    @Test
    public void testToXlsx_noSheets_stillProducesAValidWorkbook() throws IOException {
        // 呼叫：沒有任何工作表
        try (XSSFWorkbook wb = roundTrip(new ArrayList<>())) {
            // 斷言：仍生成合法的工作簿
            assertEquals(1, wb.getNumberOfSheets());
        }
    }

    @Test
    public void testToXlsx_invalidInputsAreTolerated() throws IOException {
        // 重疊的合併區域、1x1 合併、超界的行列、非法邊框樣式、無法解析的顏色和公式：都不能讓匯出失敗
        String json = "[{\"name\":\"s\",\"config\":{\"columnlen\":{\"3\":99999},\"borderInfo\":[{\"rangeType\":\"cell\",\"value\":{\"row_index\":2,\"col_index\":2,\"l\":{\"style\":99}}}]},\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"A\",\"bg\":\"not-a-color\",\"mc\":{\"r\":0,\"c\":0,\"rs\":2,\"cs\":2}}},"
                + "{\"r\":1,\"c\":1,\"v\":{\"v\":\"B\",\"mc\":{\"r\":1,\"c\":1,\"rs\":2,\"cs\":2}}},"
                + "{\"r\":5,\"c\":0,\"v\":{\"v\":\"C\",\"mc\":{\"r\":5,\"c\":0,\"rs\":1,\"cs\":1}}},"
                + "{\"r\":5,\"c\":1,\"v\":{\"v\":\"D\",\"f\":\"=NOT_A_FUNC((\"}},"
                + "{\"r\":2000000,\"c\":0,\"v\":{\"v\":\"越界\"}},"
                + "{\"r\":0,\"c\":99999,\"v\":{\"v\":\"越界\"}}]}]";
        // 呼叫：生成 xlsx 並讀回
        try (XSSFWorkbook wb = roundTrip(parse(json))) {
            // 斷言：匯出成功，非法內容被忽略或限制
            Sheet sheet = wb.getSheetAt(0);
            assertEquals(1, sheet.getNumMergedRegions()); // 與已有區域重疊的、1x1 的都被忽略
            assertEquals("A1:B2", sheet.getMergedRegion(0).formatAsString());
            assertEquals(FormulaError.VALUE.getCode(), sheet.getRow(5).getCell(1).getErrorCellValue()); // 無法解析的公式不保留舊值
            assertEquals(255 * 256, sheet.getColumnWidth(3)); // 列寬被限制在上限
        }
    }

    @Test
    public void testToXlsx_rangeBorderBeyondSheet_onlyInsidePartApplied() throws IOException {
        // 選區不限大小（同源），超出 xlsx 行列範圍的部分不遍歷：右下角超出到 int 上限、左上角為負數
        String json = "[{\"name\":\"s\",\"config\":{\"borderInfo\":["
                + "{\"rangeType\":\"range\",\"borderType\":\"border-all\",\"style\":\"1\",\"color\":\"#000000\","
                + "\"range\":[{\"row\":[1048574,2147483647],\"column\":[16382,2147483647]}]},"
                + "{\"rangeType\":\"range\",\"borderType\":\"border-all\",\"style\":\"5\",\"color\":\"#000000\","
                + "\"range\":[{\"row\":[-3,0],\"column\":[-3,0]}]}]},"
                + "\"celldata\":[{\"r\":0,\"c\":0,\"v\":{\"v\":\"A\"}}]}]";
        // 呼叫：生成 xlsx 並讀回
        try (XSSFWorkbook wb = roundTrip(parse(json))) {
            Sheet sheet = wb.getSheetAt(0);
            // 斷言：右下角超界選區中位於工作表範圍內的單元格被加上邊框
            for (int r = 1048574; r <= 1048575; r++) {
                for (int c = 16382; c <= 16383; c++) {
                    assertEquals(BorderStyle.THIN, sheet.getRow(r).getCell(c).getCellStyle().getBorderBottom());
                }
            }
            // 斷言：左上角為負數的選區只作用到範圍內的 A1
            assertEquals(BorderStyle.THICK, sheet.getRow(0).getCell(0).getCellStyle().getBorderTop());
            assertEquals("A", sheet.getRow(0).getCell(0).getStringCellValue());
        }
    }

    @Test
    public void testParseColor() {
        // 呼叫，並斷言：rgb、rgba、3/6/8 位十六進位制轉成 RGB 整數，非法值返回 -1
        assertEquals(0xff0000, AjXlsExportUtil.parseColor("rgb(255, 0, 0)"));
        assertEquals(0x0a141e, AjXlsExportUtil.parseColor("rgba(10, 20, 30, 0.5)"));
        assertEquals(0xffcc00, AjXlsExportUtil.parseColor("#ffcc00"));
        assertEquals(0x112233, AjXlsExportUtil.parseColor("#123"));
        assertEquals(0x000000, AjXlsExportUtil.parseColor("#000"));
        assertEquals(0x336699, AjXlsExportUtil.parseColor("#ff336699")); // 帶透明度的 8 位，同源丟棄前兩位
        assertEquals(-1, AjXlsExportUtil.parseColor("rgb(300, 0, 0)"));
        assertEquals(-1, AjXlsExportUtil.parseColor("red"));
        assertEquals(-1, AjXlsExportUtil.parseColor(null));
    }

    // ========== 上游跟進：圖片、頁面設定 ==========

    /**
     * @return 指定大小的 PNG 圖片內容
     */
    private static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static String image(String src, int left, int top, int width, int height, String crop) {
        return "{\"type\":\"3\",\"src\":\"" + src + "\",\"default\":{\"left\":" + left + ",\"top\":" + top + ",\"width\":" + width
                + ",\"height\":" + height + "}" + (crop == null ? "" : ",\"crop\":" + crop) + "}";
    }

    private static List<XSSFPicture> pictures(Sheet sheet) {
        XSSFDrawing drawing = ((XSSFSheet) sheet).getDrawingPatriarch();
        if (drawing == null) {
            return new ArrayList<>();
        }
        return drawing.getShapes().stream().filter(shape -> shape instanceof XSSFPicture)
                .map(shape -> (XSSFPicture) shape).collect(Collectors.toList());
    }

    /**
     * @return 錨點覆蓋的寬度（EMU），從起始格的偏移量走到結束格的偏移量
     */
    private static long anchorWidth(Sheet sheet, XSSFClientAnchor anchor) {
        long width = 0;
        for (int c = anchor.getCol1(); c < anchor.getCol2(); c++) {
            width += Math.round(sheet.getColumnWidthInPixels(c) * Units.EMU_PER_PIXEL);
        }
        return width - anchor.getDx1() + anchor.getDx2();
    }

    private static long anchorHeight(Sheet sheet, XSSFClientAnchor anchor) {
        long height = 0;
        for (int r = anchor.getRow1(); r < anchor.getRow2(); r++) {
            Row row = sheet.getRow(r);
            height += Math.round((row != null ? row.getHeightInPoints() : sheet.getDefaultRowHeightInPoints()) * Units.EMU_PER_POINT);
        }
        return height - anchor.getDy1() + anchor.getDy2();
    }

    @Test
    public void testToXlsx_images_embeddedAndReaderOnly_atPreviewPosition() throws IOException {
        // 準備引數（上游跟進 UP-06）：預覽預設列寬 73、行高 19，每格另加 1 畫素網格線
        // 1. 嵌入的 PNG：left 84 落在 B 列（74 起）內 10 畫素，top 25 落在第 2 行（20 起）內 5 畫素，40×20
        // 2. 宿主檔案服務的地址：由 imageReader 讀取，放在 C5（left 148、top 80）
        // 3. 裁剪過的嵌入圖片：原圖 100×50，可見區域為中間 50×50，放在 A8
        // 4. 讀不到的外部地址、壞的 base64、不是圖片的內容、缺少位置：跳過，不中斷匯出
        byte[] png = png(40, 20);
        String dataUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(png);
        String hostUrl = "https://example.com/admin-api/infra/file/4/get/a.png";
        String json = "[{\"name\":\"圖片\",\"celldata\":[{\"r\":0,\"c\":0,\"v\":{\"v\":\"標題\"}}],\"images\":{"
                + "\"img1\":" + image(dataUrl, 84, 25, 40, 20, "{\"width\":40,\"height\":20,\"offsetLeft\":0,\"offsetTop\":0}") + ","
                + "\"img2\":" + image(hostUrl, 148, 80, 30, 30, null) + ","
                + "\"img3\":" + image(dataUrl, -25, 140, 100, 50, "{\"width\":50,\"height\":50,\"offsetLeft\":25,\"offsetTop\":0}") + ","
                + "\"img4\":" + image("http://10.0.0.1/inner.png", 0, 0, 10, 10, null) + ","
                + "\"img5\":" + image("data:image/png;base64,@@@", 0, 0, 10, 10, null) + ","
                + "\"img6\":" + image("data:text/plain;base64,aGVsbG8=", 0, 0, 10, 10, null) + ","
                + "\"img7\":{\"src\":\"" + dataUrl + "\"}}}]";
        List<String> requested = new ArrayList<>();

        // 呼叫
        byte[] xlsx = AjXlsExportUtil.toXlsxBytes(parse(json), url -> {
            requested.add(url);
            return url.equals(hostUrl) ? png : null;
        });

        // 斷言：只有非嵌入的地址交給 imageReader，工具本身不讀地址
        assertEquals(Arrays.asList("http://10.0.0.1/inner.png", hostUrl), requested.stream().sorted().collect(Collectors.toList()));
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals("標題", sheet.getRow(0).getCell(0).getStringCellValue());
            List<XSSFPicture> pictures = pictures(sheet);
            assertEquals(3, pictures.size());
            pictures.sort(Comparator.comparingInt((XSSFPicture p) -> p.getClientAnchor().getRow1())
                    .thenComparingInt(p -> p.getClientAnchor().getCol1()));
            // 嵌入的圖片：B2，格內偏移按預覽比例，大小 40×20 畫素
            XSSFClientAnchor anchor1 = pictures.get(0).getClientAnchor();
            assertEquals(1, anchor1.getCol1());
            assertEquals(1, anchor1.getRow1());
            assertEquals(Math.round(10.0 / 74 * sheet.getColumnWidthInPixels(1) * Units.EMU_PER_PIXEL), anchor1.getDx1(), 1);
            assertEquals(40L * Units.EMU_PER_PIXEL, anchorWidth(sheet, anchor1), 2);
            assertEquals(20L * Units.EMU_PER_PIXEL, anchorHeight(sheet, anchor1), 2);
            assertEquals(Workbook.PICTURE_TYPE_PNG, pictures.get(0).getPictureData().getPictureType());
            assertArrayEquals(png, pictures.get(0).getPictureData().getData());
            // 宿主檔案服務的圖片：C5 左上角
            XSSFClientAnchor anchor2 = pictures.get(1).getClientAnchor();
            assertEquals(2, anchor2.getCol1());
            assertEquals(4, anchor2.getRow1());
            assertEquals(0, anchor2.getDx1());
            assertEquals(30L * Units.EMU_PER_PIXEL, anchorWidth(sheet, anchor2), 2);
            // 裁剪過的圖片：按可見區域擺放（-25 + 25 = 0 → A 列），寫入左右各裁掉 25% 的比例
            XSSFPicture cropped = pictures.get(2);
            assertEquals(0, cropped.getClientAnchor().getCol1());
            assertEquals(7, cropped.getClientAnchor().getRow1());
            assertEquals(50L * Units.EMU_PER_PIXEL, anchorWidth(sheet, cropped.getClientAnchor()), 2);
            assertEquals(25_000, cropped.getCTPicture().getBlipFill().getSrcRect().getL());
            assertEquals(25_000, cropped.getCTPicture().getBlipFill().getSrcRect().getR());
            assertEquals(0, cropped.getCTPicture().getBlipFill().getSrcRect().getT());
        }

        // 呼叫、斷言：不傳 imageReader 時只寫嵌入的圖片
        try (XSSFWorkbook wb = roundTrip(parse(json))) {
            assertEquals(2, pictures(wb.getSheetAt(0)).size());
        }
    }

    @Test
    public void testToXlsx_imagesFollowPreviewColumnWidthsAndHiddenRows() throws IOException {
        // 準備引數：A 列預覽寬 199（另加 1 畫素網格線共 200），第 1 行隱藏、第 2 行高 39；圖片 left 200、top 40
        String dataUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(png(10, 10));
        String json = "[{\"name\":\"s\",\"config\":{\"columnlen\":{\"0\":199},\"rowlen\":{\"1\":39},\"rowhidden\":{\"0\":0}},"
                + "\"celldata\":[],\"images\":{\"img\":" + image(dataUrl, 200, 40, 10, 10, null) + "}}]";

        // 呼叫
        try (XSSFWorkbook wb = roundTrip(parse(json))) {
            // 斷言：隱藏的第 1 行不佔位，第 2 行佔 40 畫素，圖片落在 B3 的左上角
            XSSFClientAnchor anchor = pictures(wb.getSheetAt(0)).get(0).getClientAnchor();
            assertEquals(1, anchor.getCol1());
            assertEquals(2, anchor.getRow1());
            assertEquals(0, anchor.getDx1());
            assertEquals(0, anchor.getDy1());
        }
    }

    @Test
    public void testToXlsx_pageOrientation_onlyWhenConfigured() throws IOException {
        // 準備引數（上游跟進 UP-F03）：檢視設定放在第一個工作表上，作用於全部工作表
        String landscape = "[{\"name\":\"a\",\"ajViewConfig\":{\"pageOrientation\":\"landscape\"},\"celldata\":[]},"
                + "{\"name\":\"b\",\"celldata\":[]}]";
        String portrait = "[{\"name\":\"a\",\"ajViewConfig\":{\"pageOrientation\":\"portrait\"},\"celldata\":[]}]";
        String none = "[{\"name\":\"a\",\"ajViewConfig\":{\"hideHeaders\":true},\"celldata\":[]}]";

        assertTrue(AjXlsExportUtil.isStreamable(parse(landscape)));

        // 記憶體寫出、流式寫出（純表格匯出時預設走流式）的頁面設定相同
        for (boolean streaming : new boolean[]{false, true}) {
            String writer = streaming ? "流式" : "記憶體";
            // 呼叫、斷言：橫向，A4、寬度縮放到一頁、高度自動分頁
            try (XSSFWorkbook wb = streaming ? streamingRoundTrip(parse(landscape)) : roundTrip(parse(landscape))) {
                for (Sheet sheet : wb) {
                    assertTrue(sheet.getPrintSetup().getLandscape(), writer);
                    assertEquals(PrintSetup.A4_PAPERSIZE, sheet.getPrintSetup().getPaperSize(), writer);
                    assertTrue(sheet.getFitToPage(), writer);
                    assertEquals(1, sheet.getPrintSetup().getFitWidth(), writer);
                    assertEquals(0, sheet.getPrintSetup().getFitHeight(), writer);
                }
            }
            // 呼叫、斷言：縱向
            try (XSSFWorkbook wb = streaming ? streamingRoundTrip(parse(portrait)) : roundTrip(parse(portrait))) {
                assertFalse(wb.getSheetAt(0).getPrintSetup().getLandscape(), writer);
                assertEquals(PrintSetup.A4_PAPERSIZE, wb.getSheetAt(0).getPrintSetup().getPaperSize(), writer);
            }
            // 呼叫、斷言：沒有選紙張方向，不寫頁面設定（同源）
            try (XSSFWorkbook wb = streaming ? streamingRoundTrip(parse(none)) : roundTrip(parse(none))) {
                assertFalse(((XSSFSheet) wb.getSheetAt(0)).getCTWorksheet().isSetPageSetup(), writer);
                assertFalse(wb.getSheetAt(0).getFitToPage(), writer);
            }
        }
    }

    @Test
    public void testToXlsxBytes_lineBreakWrap() throws IOException {
        // 準備引數：CRLF、單獨 CR、LF 的未設 tb、tb 為 1（溢位）、0（截斷）、2（自動換行），不帶換行的（上游 ICC9BM、ICCAAJ）
        List<JSONObject> sheets = parse("[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"甲\\r\\n乙\",\"m\":\"甲\\r\\n乙\"}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"甲\\r乙\",\"ct\":{\"fa\":\"@\",\"t\":\"s\"}}},"
                + "{\"r\":0,\"c\":2,\"v\":{\"v\":\"甲\\n乙\",\"tb\":\"1\"}},"
                + "{\"r\":0,\"c\":3,\"v\":{\"v\":\"甲\\n乙\",\"tb\":0}},"
                + "{\"r\":0,\"c\":4,\"v\":{\"v\":\"甲\\n乙\",\"tb\":\"2\"}},"
                + "{\"r\":0,\"c\":5,\"v\":{\"v\":\"甲乙\"}}]}]");
        assertTrue(AjXlsExportUtil.isStreamable(sheets));
        ByteArrayOutputStream streamed = new ByteArrayOutputStream();
        AjXlsExportUtil.writeXlsxStreaming(sheets, streamed);

        // 呼叫：記憶體寫出、流式寫出
        try (XSSFWorkbook wb = roundTrip(sheets);
             XSSFWorkbook streaming = new XSSFWorkbook(new ByteArrayInputStream(streamed.toByteArray()))) {
            for (XSSFWorkbook workbook : Arrays.asList(wb, streaming)) {
                Row row = workbook.getSheetAt(0).getRow(0);
                // 斷言：值原樣（CRLF、單獨 CR 不改寫）
                assertEquals("甲\r\n乙", row.getCell(0).getStringCellValue());
                assertEquals("甲\r乙", row.getCell(1).getStringCellValue());
                // 斷言：未設 tb 的帶換行文字自動換行；tb 為 1、0 不換行，tb 為 2 換行，不帶換行的不變
                assertTrue(row.getCell(0).getCellStyle().getWrapText());
                assertTrue(row.getCell(1).getCellStyle().getWrapText());
                assertFalse(row.getCell(2).getCellStyle().getWrapText());
                assertFalse(row.getCell(3).getCellStyle().getWrapText());
                assertTrue(row.getCell(4).getCellStyle().getWrapText());
                assertFalse(row.getCell(5).getCellStyle().getWrapText());
            }
        }
    }

    // ========== 上游 I9AKF7：流式寫出 ==========

    private static XSSFWorkbook streamingRoundTrip(List<JSONObject> sheets) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        AjXlsExportUtil.writeXlsxStreaming(sheets, out);
        return new XSSFWorkbook(new ByteArrayInputStream(out.toByteArray()));
    }

    @Test
    public void testIsStreamable() {
        // 純表格（合併、邊框、格式、自動擴充套件）可以流式寫出，見 AjExcelSheetExpanderTest#testExpand_deferred_streamingSameAsInMemory
        // 有公式、富文字、圖片、圖表的不能流式寫出
        for (String extra : Arrays.asList(
                "\"celldata\":[{\"r\":0,\"c\":0,\"v\":{\"v\":1,\"f\":\"=SUM(A2:A3)\"}}]",
                "\"celldata\":[{\"r\":0,\"c\":0,\"v\":{\"ct\":{\"t\":\"inlineStr\",\"s\":[{\"v\":\"a\"}]}}}]",
                "\"images\":{\"img1\":{\"src\":\"data:image/png;base64,AA==\"}}",
                "\"chart\":[{\"chart_id\":\"c1\"}]")) {
            List<JSONObject> sheets = parse("[{\"name\":\"s\"," + extra + "}]");
            assertFalse(AjXlsExportUtil.isStreamable(sheets), extra);
        }
    }

    @Test
    public void testWriteXlsxStreaming_legacyRowLenKeysSameAsInMemory() throws IOException {
        // 準備引數：rowlen 的舊存法鍵（"0.0"、"002"、"4px"）；同一行號有多個鍵時取遍歷順序上最後一個有效值，
        // 0、負數、不是數字的行高不覆蓋；沒有內容的第 1 行不建；隱藏的空白第 3 行只建空的隱藏行，不設行高
        List<JSONObject> sheets = parse("[{\"name\":\"s\",\"config\":{\"rowhidden\":{\"3\":0}},\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"a\"}},{\"r\":2,\"c\":0,\"v\":{\"v\":\"b\"}},"
                + "{\"r\":4,\"c\":0,\"v\":{\"v\":\"c\"}},{\"r\":5,\"c\":0,\"v\":{\"v\":\"d\"}},"
                + "{\"r\":6,\"c\":0,\"v\":{\"v\":\"e\"}}]}]");
        JSONObject rowLen = new JSONObject();
        rowLen.put("0.0", 36);
        rowLen.put("002", 30);
        rowLen.put("4px", 32);
        rowLen.put("1", 50);
        rowLen.put("3.0", 40);
        rowLen.put("5", 20);
        rowLen.put("5.0", 0);
        rowLen.put("05", 26);
        rowLen.put("5px", "bad");
        rowLen.put("6", 28);
        rowLen.put("6.9", -1);
        sheets.get(0).getJSONObject("config").put("rowlen", rowLen);
        assertTrue(AjXlsExportUtil.isStreamable(sheets));

        // 呼叫：記憶體寫出、流式寫出
        try (XSSFWorkbook memory = roundTrip(sheets);
             XSSFWorkbook streaming = streamingRoundTrip(sheets)) {
            for (XSSFWorkbook wb : Arrays.asList(memory, streaming)) {
                // 斷言：舊存法的鍵按行號生效，重複行號取最後一個有效值
                Sheet sheet = wb.getSheetAt(0);
                assertEquals(36f, sheet.getRow(0).getHeightInPoints());
                assertEquals(30f, sheet.getRow(2).getHeightInPoints());
                assertEquals(32f, sheet.getRow(4).getHeightInPoints());
                assertEquals(26f, sheet.getRow(5).getHeightInPoints());
                assertEquals(28f, sheet.getRow(6).getHeightInPoints());
                // 斷言：沒有內容的行不建；隱藏的空白行不設行高
                assertNull(sheet.getRow(1));
                assertTrue(sheet.getRow(3).getZeroHeight());
                assertEquals(sheet.getDefaultRowHeightInPoints(), sheet.getRow(3).getHeightInPoints());
            }
        }
    }

    @Test
    public void testWriteXlsxStreaming_noCells() throws IOException {
        // 沒有工作表、空工作表也能寫出合法的 xlsx
        try (XSSFWorkbook workbook = streamingRoundTrip(null)) {
            assertEquals(1, workbook.getNumberOfSheets());
        }
        List<JSONObject> sheets = parse("[{\"name\":\"空\",\"celldata\":[]}]");
        try (XSSFWorkbook workbook = streamingRoundTrip(sheets)) {
            assertEquals("空", workbook.getSheetName(0));
        }
    }

}
