package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.apache.poi.xddf.usermodel.chart.*;
import org.apache.poi.xssf.usermodel.XSSFChart;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFGraphicFrame;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.openxmlformats.schemas.drawingml.x2006.chart.CTAxDataSource;
import org.openxmlformats.schemas.drawingml.x2006.chart.CTLineSer;
import org.openxmlformats.schemas.drawingml.x2006.chart.CTNumData;
import org.openxmlformats.schemas.drawingml.x2006.chart.CTNumDataSource;
import org.openxmlformats.schemas.drawingml.x2006.chart.CTNumVal;
import org.openxmlformats.schemas.drawingml.x2006.chart.CTSerTx;
import org.openxmlformats.schemas.drawingml.x2006.chart.CTStrData;
import org.openxmlformats.schemas.drawingml.x2006.chart.CTStrVal;
import org.openxmlformats.schemas.drawingml.x2006.chart.STLegendPos;
import org.apache.xmlbeans.XmlObject;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

/**
 * {@link AjExcelChartUtil} 的單元測試：圖表隨資料展開（上游 IB74GZ）
 *
 * @author 芋道原始碼
 */
public class AjExcelChartUtilTest {

    private AjDataSetService dataSetService;

    @BeforeEach
    public void setUp() {
        dataSetService = Mockito.mock(AjDataSetService.class);
        List<JSONObject> rows = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            rows.add(new JSONObject().fluentPut("name", "n" + i).fluentPut("score", i * 10).fluentPut("text", String.valueOf(i)));
        }
        Mockito.when(dataSetService.getDataSetDataPage(eq("s"), any())).thenReturn(new PageResult<>(rows, 0L));
    }

    /**
     * 同真實設計器儲存的範本（N/r3/item10-chart-base.json）：A1:B2 為表頭和佔位符行，插入圖表時 chartData 快取的是佔位符
     *
     * @param type     圖表型別，如 echarts|pie|default
     * @param position 圖表的 left、top
     */
    private static String chart(String id, String type, String range, int rows, int left, int top) {
        return "{\"chart_id\":\"" + id + "\",\"width\":400,\"height\":250,\"left\":" + left + ",\"top\":" + top
                + ",\"chartOptions\":{\"chart_id\":\"" + id + "\",\"chartAllType\":\"" + type + "\",\"rangeTxt\":\"" + range + "\","
                + "\"rangeArray\":[{\"row\":[0," + (rows - 1) + "],\"column\":[0,1],\"top\":0,\"height\":19}],"
                + "\"chartData\":[[{\"v\":\"姓名\"},{\"v\":\"分數\"}],[{\"v\":\"#{s.name}\"},{\"v\":\"#{s.score}\"}]],"
                + "\"rangeColCheck\":{\"exits\":false,\"range\":[0,0]},\"rangeRowCheck\":{\"exits\":false,\"range\":[0,0]},"
                + "\"defaultOption\":{\"title\":{\"show\":true,\"text\":\"成績\"},\"legend\":{\"show\":true}}}}";
    }

    private static List<JSONObject> sheets(String scoreCell, String... charts) {
        String json = "[{\"name\":\"圖表\",\"config\":{},\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"姓名\",\"m\":\"姓名\",\"ct\":{\"fa\":\"General\",\"t\":\"g\"}}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"分數\",\"m\":\"分數\",\"ct\":{\"fa\":\"General\",\"t\":\"g\"}}},"
                + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"#{s.name}\",\"m\":\"#{s.name}\",\"ct\":{\"fa\":\"@\",\"t\":\"s\"}}},"
                + scoreCell + "],\"chart\":[" + String.join(",", charts) + "]}]";
        return new ArrayList<>(JSON.parseArray(json).toJavaList(JSONObject.class));
    }

    private static final String SCORE_NUMBER = "{\"r\":1,\"c\":1,\"v\":{\"v\":\"#{s.score}\",\"m\":\"#{s.score}\"}}";
    private static final String SCORE_TEXT = "{\"r\":1,\"c\":1,\"v\":{\"v\":\"#{s.text}\",\"m\":\"#{s.text}\",\"ct\":{\"fa\":\"@\",\"t\":\"s\"}}}";

    private List<JSONObject> expand(List<JSONObject> sheets) {
        new AjExcelSheetExpander(dataSetService, null, null).expand(sheets);
        return sheets;
    }

    private static JSONObject options(List<JSONObject> sheets, int index) {
        return sheets.get(0).getJSONArray("chart").getJSONObject(index).getJSONObject("chartOptions");
    }

    @Test
    public void testExpandCharts_rangeAndChartData() {
        // 呼叫：展開只改資料區域；預覽在重算後取 chartData
        List<JSONObject> sheets = expand(sheets(SCORE_NUMBER, chart("c1", "echarts|column|default", "A1:B2", 2, 300, 0)));
        assertEquals(2, options(sheets, 0).getJSONArray("chartData").size());
        AjExcelChartUtil.refreshCharts(sheets);

        // 斷言：資料區域隨展開改為 A1:B4，chartData 是展開後的單元格
        JSONObject options = options(sheets, 0);
        assertEquals("A1:B4", options.getString("rangeTxt"));
        assertEquals(Arrays.asList(0, 3), options.getJSONArray("rangeArray").getJSONObject(0).getJSONArray("row").toJavaList(Integer.class));
        JSONArray chartData = options.getJSONArray("chartData");
        assertEquals(4, chartData.size());
        assertEquals("n3", chartData.getJSONArray(3).getJSONObject(0).getString("v"));
        assertEquals(30, chartData.getJSONArray(3).getJSONObject(1).getIntValue("v"));
        // 斷言：標題行、標題列按 chartmix 規則識別，區域劃分為 normal
        assertTrue(options.getJSONObject("rangeRowCheck").getBooleanValue("exits"));
        assertTrue(options.getJSONObject("rangeColCheck").getBooleanValue("exits"));
        JSONObject split = options.getJSONObject("rangeSplitArray");
        assertEquals("normal", split.getString("type"));
        assertEquals(Arrays.asList(1, 3), split.getJSONObject("content").getJSONArray("row").toJavaList(Integer.class));
        assertEquals(Arrays.asList(1, 1), split.getJSONObject("content").getJSONArray("column").toJavaList(Integer.class));
        // 斷言：圖表在 D 列右側（沒有擴充套件的列），位置不變
        assertEquals(0, sheets.get(0).getJSONArray("chart").getJSONObject(0).getIntValue("top"));
    }

    @Test
    public void testExpandCharts_positionBelowTable() {
        // 準備引數：圖表左上角在第 4 行（top 80 = 4 行 × 20 畫素），橫跨 A、B 列，與擴充套件的列重疊
        List<JSONObject> sheets = expand(sheets(SCORE_NUMBER, chart("c1", "echarts|line|default", "A1:B2", 2, 10, 85)));

        // 斷言：擴充套件多出 2 行，圖表下移 2 行（每行 19 + 1 畫素），格內偏移 5 不變
        assertEquals(125, sheets.get(0).getJSONArray("chart").getJSONObject(0).getDoubleValue("top"), 0.001);
    }

    @Test
    public void testRowColCheck() {
        // 全是數值：contentonly
        JSONArray numbers = JSON.parseArray("[[{\"v\":1},{\"v\":2}],[{\"v\":3},{\"v\":4}]]");
        JSONObject[] checks = AjExcelChartUtil.rowColCheck(numbers);
        assertFalse(checks[0].getBooleanValue("exits"));
        assertFalse(checks[1].getBooleanValue("exits"));
        assertEquals("contentonly", AjExcelChartUtil.splitArray(numbers, new JSONObject(), checks[1], checks[0]).getString("type"));
        // 第一列是文字：leftright
        JSONArray labels = JSON.parseArray("[[{\"v\":\"a\"},{\"v\":2}],[{\"v\":\"b\"},{\"v\":\"4\"}]]");
        checks = AjExcelChartUtil.rowColCheck(labels);
        assertFalse(checks[0].getBooleanValue("exits"));
        assertTrue(checks[1].getBooleanValue("exits"));
        assertEquals("leftright", AjExcelChartUtil.splitArray(labels, new JSONObject(), checks[1], checks[0]).getString("type"));
        // 範本裡的佔位符（都是文字）：標題佔滿全部行列，不算標題
        JSONArray placeholders = JSON.parseArray("[[{\"v\":\"姓名\"},{\"v\":\"分數\"}],[{\"v\":\"#{s.name}\"},{\"v\":\"#{s.score}\"}]]");
        checks = AjExcelChartUtil.rowColCheck(placeholders);
        assertFalse(checks[0].getBooleanValue("exits"));
        assertFalse(checks[1].getBooleanValue("exits"));
    }

    @Test
    public void testWriteCharts_xlsx() throws IOException {
        // 準備引數：柱狀圖（數值列）、餅圖（文字格式的數字列）、雷達圖（不支援匯出）
        List<JSONObject> column = expand(sheets(SCORE_NUMBER, chart("c1", "echarts|column|stack", "A1:B2", 2, 300, 0),
                chart("c2", "echarts|radar|default", "A1:B2", 2, 300, 300)));
        List<JSONObject> pie = expand(sheets(SCORE_TEXT, chart("c3", "echarts|pie|ring", "A1:B2", 2, 300, 0)));

        // 呼叫、斷言：柱狀圖引用展開後的區域，帶快取值；雷達圖跳過
        byte[] columnBytes = AjXlsExportUtil.toXlsxBytes(column);
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(columnBytes))) {
            XSSFDrawing drawing = workbook.getSheetAt(0).getDrawingPatriarch();
            List<XSSFChart> charts = drawing.getCharts();
            assertEquals(1, charts.size());
            XSSFChart chart = charts.get(0);
            assertTrue(chart.getCTChart().getTitle().xmlText().contains("成績"));
            assertFalse(chart.getCTChart().isSetAutoTitleDeleted() && chart.getCTChart().getAutoTitleDeleted().getVal());
            XDDFChartData data = chart.getChartSeries().get(0);
            assertInstanceOf(XDDFBarChartData.class, data);
            assertEquals(BarGrouping.STACKED, ((XDDFBarChartData) data).getBarGrouping());
            assertTrue(chart.getCTChart().getPlotArea().getBarChartArray(0).getOverlap().xmlText().contains("val=\"100\""));
            XDDFChartData.Series series = data.getSeries(0);
            assertEquals("圖表!$B$2:$B$4", series.getValuesData().getDataRangeReference());
            assertEquals("圖表!$A$2:$A$4", series.getCategoryData().getDataRangeReference());
            assertEquals(30d, series.getValuesData().getPointAt(2).doubleValue(), 0.001);
            assertEquals("n1", series.getCategoryData().getPointAt(0));
            // 錨點：left 300 畫素在 E 列（4 × 74 = 296）
            XSSFClientAnchor anchor = drawing.getShapes().stream().filter(shape -> shape instanceof XSSFGraphicFrame)
                    .map(shape -> ((XSSFGraphicFrame) shape).getAnchor()).findFirst().orElseThrow(IllegalStateException::new);
            assertEquals(4, anchor.getCol1());
            assertEquals(0, anchor.getRow1());
        }
        // 呼叫、斷言：環形餅圖；值是文字格式的數字，只寫快取值不引用單元格
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(pie)))) {
            XSSFChart chart = workbook.getSheetAt(0).getDrawingPatriarch().getCharts().get(0);
            XDDFChartData data = chart.getChartSeries().get(0);
            assertInstanceOf(XDDFDoughnutChartData.class, data);
            XDDFChartData.Series series = data.getSeries(0);
            assertTrue(series.getValuesData().isLiteral());
            assertEquals(3, series.getValuesData().getPointCount());
            assertEquals(2d, series.getValuesData().getPointAt(1).doubleValue(), 0.001);
        }
    }

    @Test
    public void testWriteCharts_xlsx_deferredCellsBeyondDeclaredColumns() throws IOException {
        // 準備引數：圖表區域 B1:C1 超出範本宣告的列數 column（1、2），兩列都是縱向擴充套件的動態單元格
        for (int declaredColumns : new int[]{1, 2}) {
            List<List<JSONObject>> results = new ArrayList<>();
            for (boolean defer : new boolean[]{false, true}) {
                List<JSONObject> sheets = new ArrayList<>(JSON.parseArray("[{\"name\":\"圖表\",\"config\":{},\"column\":" + declaredColumns
                        + ",\"celldata\":[{\"r\":0,\"c\":1,\"v\":{\"v\":\"#{s.name}\",\"m\":\"#{s.name}\"}},"
                        + "{\"r\":0,\"c\":2,\"v\":{\"v\":\"#{s.score}\",\"m\":\"#{s.score}\"}}],"
                        + "\"chart\":[" + chart("c1", "echarts|column|default", "B1:C1", 1, 200, 200)
                        .replace("\"column\":[0,1]", "\"column\":[1,2]") + "]}]").toJavaList(JSONObject.class));
                new AjExcelSheetExpander(dataSetService, null, null).setDeferDynamicCells(defer).expand(sheets);
                results.add(sheets);
            }
            List<JSONObject> eager = results.get(0);
            List<JSONObject> deferred = results.get(1);
            assertEquals(2 * 3, AjExcelSheetExpander.countDeferredCells(deferred));

            // 呼叫、斷言：有效範圍計入延遲生成的單元格，同逐格展開
            assertArrayEquals(AjExcelChartUtil.sheetExtent(eager.get(0)), AjExcelChartUtil.sheetExtent(deferred.get(0)));
            assertEquals(3, AjExcelChartUtil.sheetExtent(deferred.get(0))[1]);
            // 呼叫、斷言：寫出的圖表與逐格展開時一致，資料區域含 C 列
            try (XSSFWorkbook expected = new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(eager)));
                 XSSFWorkbook actual = new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(deferred)))) {
                assertEquals(30d, actual.getSheetAt(0).getRow(2).getCell(2).getNumericCellValue(), 0.001);
                List<XSSFChart> expectedCharts = expected.getSheetAt(0).getDrawingPatriarch().getCharts();
                XSSFDrawing drawing = actual.getSheetAt(0).getDrawingPatriarch();
                assertNotNull(drawing, "宣告列數 " + declaredColumns);
                assertEquals(1, drawing.getCharts().size());
                String chartXml = drawing.getCharts().get(0).getCTChart().xmlText();
                assertEquals(expectedCharts.get(0).getCTChart().xmlText(), chartXml);
                assertTrue(chartXml.contains("圖表!$C$1:$C$3"), chartXml);
            }
        }
    }

    // TODO @AI：應該AjDataSetService 所愛 的 Test 噢。DONE：（原 AjExcelChartPairingTest，併入為本類的 @Nested PairingTest；實際被測的是 AjExcelChartUtil.refreshCharts，AjDataSetService 只是 mock 的資料來源）
    /**
     * 圖表（上游 IB74GZ）的配對與系列順序：
     * 1. 只有部分列擴充套件、各列下移的行數不同時，同一圖表裡的 x 值、y 值按範本行（及擴充套件序號）配對，不按展開後的物理行
     * 2. 作者在 chartmix 裡拖動的系列順序（chartDataSeriesOrder）在預覽、xlsx 裡保留；系列數隨展開變化時無法對應，按原順序
     * 3. 同一範本行左側的橫向擴充套件使圖表的單元格右移時，按範本單元格展開後的列取數（同公式引用的改寫）
     */
    @Nested
    class PairingTest {

        private AjDataSetService dataSetService;

        @BeforeEach
        public void setUp() {
            dataSetService = Mockito.mock(AjDataSetService.class);
            List<JSONObject> rows = new ArrayList<>();
            int[] scores = {80, 50, 70};
            for (int i = 0; i < scores.length; i++) {
                rows.add(new JSONObject().fluentPut("name", "n" + (i + 1)).fluentPut("score", scores[i]));
            }
            Mockito.when(dataSetService.getDataSetDataPage(eq("s"), any())).thenReturn(new PageResult<>(rows, 0L));
        }

        // ========== 範本 ==========

        private static String cell(int r, int c, String v) {
            return "{\"r\":" + r + ",\"c\":" + c + ",\"v\":" + v + "}";
        }

        private static String text(int r, int c, String text) {
            return cell(r, c, "{\"v\":\"" + text + "\",\"m\":\"" + text + "\"}");
        }

        private static String number(int r, int c, int value) {
            return cell(r, c, "{\"v\":" + value + ",\"m\":\"" + value + "\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}");
        }

        private static String chart(String id, String type, int[] rows, int[] columns, String chartData,
                                    String rowCheck, String columnCheck, boolean transpose, String seriesOrder) {
            return "{\"chart_id\":\"" + id + "\",\"width\":400,\"height\":250,\"left\":600,\"top\":0,"
                    + "\"chartOptions\":{\"chart_id\":\"" + id + "\",\"chartAllType\":\"" + type + "\",\"rangeTxt\":\"\","
                    + "\"rangeArray\":[{\"row\":[" + rows[0] + "," + rows[1] + "],\"column\":[" + columns[0] + "," + columns[1] + "]}],"
                    + "\"chartData\":" + chartData + ",\"rangeRowCheck\":" + rowCheck + ",\"rangeColCheck\":" + columnCheck
                    + ",\"rangeConfigCheck\":" + transpose
                    + (seriesOrder == null ? "" : ",\"chartDataSeriesOrder\":" + seriesOrder)
                    + ",\"defaultOption\":{\"title\":{\"show\":false},\"legend\":{\"show\":true}}}}";
        }

        private static List<JSONObject> sheets(String cells, String charts) {
            String json = "[{\"name\":\"s\",\"config\":{},\"celldata\":[" + cells + "],\"chart\":[" + charts + "]}]";
            return new ArrayList<>(JSON.parseArray(json).toJavaList(JSONObject.class));
        }

        private static final String CHECK_NONE = "{\"exits\":false,\"range\":[0,0]}";
        private static final String CHECK_FIRST = "{\"exits\":true,\"range\":[0,0]}";

        /**
         * Codex 復現（qa/codex-chart-row-origin.py）：A1 是圖外的單列動態單元格（展開 3 行，A 列下移 2 行），
         * 圖表選 A2:B3：A2 甲類、B2 10，A3 乙類、B3 =B2*2（範本快取 0）；B 列不下移
         */
        private static List<JSONObject> originRow() {
            return sheets(text(0, 0, "#{s.score}") + "," + text(1, 0, "甲類") + "," + number(1, 1, 10) + ","
                            + text(2, 0, "乙類") + "," + cell(2, 1, "{\"v\":0,\"m\":\"0\",\"f\":\"=B2*2\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}"),
                    chart("origin", "echarts|column|default", new int[]{1, 2}, new int[]{0, 1},
                            "[[{\"v\":\"甲類\"},{\"v\":10}],[{\"v\":\"乙類\"},{\"v\":20,\"f\":\"=B2*2\"}]]",
                            CHECK_NONE, CHECK_FIRST, false, null));
        }

        /**
         * 圖表 A2:B3 裡 A2 是動態單元格（展開 3 行）、B2 靜態 5；下一範本行 A3「尾」、B3 7：
         * 按範本行配對是 [n1,5] [n2,空] [n3,空] [尾,7]；按物理行會把 7 配給 n2
         */
        private static List<JSONObject> mixedRows() {
            return sheets(text(1, 0, "#{s.name}") + "," + number(1, 1, 5) + "," + text(2, 0, "尾") + "," + number(2, 1, 7),
                    chart("mixed", "echarts|column|default", new int[]{1, 2}, new int[]{0, 1},
                            "[[{\"v\":\"#{s.name}\"},{\"v\":5}],[{\"v\":\"尾\"},{\"v\":7}]]", CHECK_NONE, CHECK_FIRST, false, null));
        }

        /**
         * Codex 復現（qa/codex-chart-col-origin.py）：A1 橫向擴充套件 3 列（同一範本行右側的 B1「類別」、C1「銷量」右移到 D1、E1），
         * 圖表 B1:C3：B2 甲類、C2 10，B3 乙類、C3 =C2*2（範本快取 0）；第 2、3 行不右移。圖表 row1 只選 B1:C1（整體右移）
         */
        private static List<JSONObject> originColumn() {
            return sheets(cell(0, 0, "{\"v\":\"#{s.score}\",\"m\":\"#{s.score}\",\"expand\":\"h\"}") + ","
                            + text(0, 1, "類別") + "," + text(0, 2, "銷量") + ","
                            + text(1, 1, "甲類") + "," + number(1, 2, 10) + ","
                            + text(2, 1, "乙類") + "," + cell(2, 2, "{\"v\":0,\"m\":\"0\",\"f\":\"=C2*2\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}"),
                    chart("origin", "echarts|column|default", new int[]{0, 2}, new int[]{1, 2},
                            "[[{\"v\":\"類別\"},{\"v\":\"銷量\"}],[{\"v\":\"甲類\"},{\"v\":10}],[{\"v\":\"乙類\"},{\"v\":20,\"f\":\"=C2*2\"}]]",
                            CHECK_FIRST, CHECK_FIRST, false, null) + ","
                            + chart("row1", "echarts|column|default", new int[]{0, 0}, new int[]{1, 2},
                            "[[{\"v\":\"類別\"},{\"v\":\"銷量\"}]]", CHECK_NONE, CHECK_NONE, false, null));
        }

        /**
         * 靜態表 A1:C3（表頭 + 兩行數值，兩個系列「分數」「加分」）；作者把「加分」拖到第一位：chartDataSeriesOrder {0:1, 1:0}
         */
        private static String staticTable() {
            return text(0, 0, "姓名") + "," + text(0, 1, "分數") + "," + text(0, 2, "加分") + ","
                    + text(1, 0, "甲") + "," + number(1, 1, 80) + "," + number(1, 2, 3) + ","
                    + text(2, 0, "乙") + "," + number(2, 1, 50) + "," + number(2, 2, 4);
        }

        private static final String STATIC_DATA = "[[{\"v\":\"姓名\"},{\"v\":\"分數\"},{\"v\":\"加分\"}],"
                + "[{\"v\":\"甲\"},{\"v\":80},{\"v\":3}],[{\"v\":\"乙\"},{\"v\":50},{\"v\":4}]]";
        private static final String SWAPPED = "{\"0\":1,\"1\":0,\"length\":2}";

        // ========== 呼叫 ==========

        private List<JSONObject> preview(List<JSONObject> sheets) {
            new AjExcelSheetExpander(dataSetService, null, null).expand(sheets);
            AjXlsExportUtil.recalculateFormulas(sheets);
            AjExcelChartUtil.refreshCharts(sheets);
            return sheets;
        }

        private XSSFWorkbook xlsx(List<JSONObject> sheets) throws IOException {
            new AjExcelSheetExpander(dataSetService, null, null).expand(sheets);
            AjExcelSheetExpander.materialize(sheets);
            return new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(sheets)));
        }

        private static JSONObject options(List<JSONObject> sheets, int index) {
            return sheets.get(0).getJSONArray("chart").getJSONObject(index).getJSONObject("chartOptions");
        }

        /**
         * chartData 的取值：每格取 v，沒有單元格為 null
         */
        private static List<List<Object>> values(JSONArray chartData) {
            List<List<Object>> result = new ArrayList<>();
            for (Object line : chartData) {
                List<Object> row = new ArrayList<>();
                for (Object o : (List<?>) line) {
                    row.add(o == null ? null : ((JSONObject) o).get("v"));
                }
                result.add(row);
            }
            return result;
        }

        private static XSSFChart xlsxChart(XSSFWorkbook workbook, int index) {
            return workbook.getSheetAt(0).getDrawingPatriarch().getCharts().get(index);
        }

        /**
         * 第 index 個系列（柱狀或餅圖）的 ser 元素
         */
        private static XmlObject ser(XSSFChart chart, int index) {
            if (chart.getCTChart().getPlotArea().sizeOfPieChartArray() > 0) {
                return chart.getCTChart().getPlotArea().getPieChartArray(0).getSerArray(index);
            }
            return chart.getCTChart().getPlotArea().getBarChartArray(0).getSerArray(index);
        }

        private static int seriesCount(XSSFChart chart) {
            if (chart.getCTChart().getPlotArea().sizeOfPieChartArray() > 0) {
                return chart.getCTChart().getPlotArea().getPieChartArray(0).sizeOfSerArray();
            }
            return chart.getCTChart().getPlotArea().getBarChartArray(0).sizeOfSerArray();
        }

        private static CTSerTx tx(XmlObject ser) {
            return ser instanceof org.openxmlformats.schemas.drawingml.x2006.chart.CTPieSer
                    ? ((org.openxmlformats.schemas.drawingml.x2006.chart.CTPieSer) ser).getTx()
                    : ((org.openxmlformats.schemas.drawingml.x2006.chart.CTBarSer) ser).getTx();
        }

        /**
         * 系列名：引用單元格時取快取，否則取文字
         */
        private static String seriesName(XmlObject ser) {
            CTSerTx tx = tx(ser);
            return tx.isSetStrRef() ? tx.getStrRef().getStrCache().getPtArray(0).getV() : tx.getV();
        }

        private static CTAxDataSource cat(XmlObject ser) {
            return ser instanceof org.openxmlformats.schemas.drawingml.x2006.chart.CTPieSer
                    ? ((org.openxmlformats.schemas.drawingml.x2006.chart.CTPieSer) ser).getCat()
                    : ((org.openxmlformats.schemas.drawingml.x2006.chart.CTBarSer) ser).getCat();
        }

        private static CTNumDataSource val(XmlObject ser) {
            return ser instanceof org.openxmlformats.schemas.drawingml.x2006.chart.CTPieSer
                    ? ((org.openxmlformats.schemas.drawingml.x2006.chart.CTPieSer) ser).getVal()
                    : ((org.openxmlformats.schemas.drawingml.x2006.chart.CTBarSer) ser).getVal();
        }

        /**
         * 分類的快取文字：按 ptCount、各點的 idx 讀出，沒有的點為 null
         */
        private static List<String> categories(XmlObject ser) {
            CTAxDataSource cat = cat(ser);
            CTStrData data = cat.isSetStrRef() ? cat.getStrRef().getStrCache() : cat.getStrLit();
            String[] values = new String[(int) data.getPtCount().getVal()];
            for (CTStrVal point : data.getPtList()) {
                values[(int) point.getIdx()] = point.getV();
            }
            return Arrays.asList(values);
        }

        private static String categoryReference(XmlObject ser) {
            return cat(ser).isSetStrRef() ? cat(ser).getStrRef().getF() : null;
        }

        /**
         * 值的快取：按 ptCount、各點的 idx 讀出，沒有的點為 null
         */
        private static List<Double> values(XmlObject ser) {
            CTNumDataSource val = val(ser);
            CTNumData data = val.isSetNumRef() ? val.getNumRef().getNumCache() : val.getNumLit();
            Double[] values = new Double[(int) data.getPtCount().getVal()];
            for (CTNumVal point : data.getPtList()) {
                values[(int) point.getIdx()] = Double.valueOf(point.getV());
            }
            return Arrays.asList(values);
        }

        private static String valueReference(XmlObject ser) {
            return val(ser).isSetNumRef() ? val(ser).getNumRef().getF() : null;
        }

        // ========== 1. 按範本行配對 ==========

        @Test
        public void testPreview_pairsByTemplateRow_notPhysicalRow() {
            List<JSONObject> sheets = preview(originRow());

            // 斷言：A 列的甲類、乙類下移到 A4、A5，B 列的 10、=B2*2 仍在 B2、B3：按範本行配對，公式取重算後的 20
            JSONArray chartData = options(sheets, 0).getJSONArray("chartData");
            assertEquals(Arrays.asList(Arrays.asList("甲類", 10), Arrays.asList("乙類", 20d)), values(chartData));
            // 斷言：暫存的佈局用完即移除，不返回給檢視器
            assertFalse(options(sheets, 0).containsKey(AjExcelChartUtil.KEY_LAYOUT));
        }

        @Test
        public void testXlsx_pairsByTemplateRow_notPhysicalRow() throws IOException {
            try (XSSFWorkbook workbook = xlsx(originRow())) {
                XmlObject ser = ser(xlsxChart(workbook, 0), 0);
                // 斷言：分類引用 A4:A5（甲類、乙類），值引用 B2:B3（10、公式重算後的 20），同預覽
                assertEquals(Arrays.asList("甲類", "乙類"), categories(ser));
                assertEquals("s!$A$4:$A$5", categoryReference(ser));
                assertEquals(Arrays.asList(10d, 20d), values(ser));
                assertEquals("s!$B$2:$B$3", valueReference(ser));
            }
        }

        @Test
        public void testPreview_expandedRowPaddedWithinTemplateRow() {
            List<JSONObject> sheets = preview(mixedRows());

            // 斷言：範本第 2 行的擴充套件序號 0~2 配 B2 的 5 與空，範本第 3 行的「尾」配 7（物理行配對會把 7 配給 n2）
            assertEquals(Arrays.asList(Arrays.asList("n1", 5), Arrays.asList("n2", null), Arrays.asList("n3", null),
                    Arrays.asList("尾", 7)), values(options(sheets, 0).getJSONArray("chartData")));
        }

        @Test
        public void testXlsx_expandedRowPaddedWithinTemplateRow() throws IOException {
            try (XSSFWorkbook workbook = xlsx(mixedRows())) {
                XmlObject ser = ser(xlsxChart(workbook, 0), 0);
                // 斷言：分類引用連續的 A2:A5；值不連續（B2、空、空、B3），只寫快取值，不引用單元格
                assertEquals(Arrays.asList("n1", "n2", "n3", "尾"), categories(ser));
                assertEquals("s!$A$2:$A$5", categoryReference(ser));
                assertEquals(Arrays.asList(5d, null, null, 7d), values(ser));
                assertNull(valueReference(ser));
            }
        }

        // ========== 3. 橫向擴充套件右移 ==========

        @Test
        public void testPreview_horizontalShift_mapsTemplateColumn() {
            List<JSONObject> sheets = preview(originColumn());

            // 斷言：表頭取右移後的 D1、E1，資料仍取 B2:C3，公式取重算後的 20（按物理列會取到 B1 的 80 等擴充套件值）
            JSONObject options = options(sheets, 0);
            assertEquals(Arrays.asList(Arrays.asList("類別", "銷量"), Arrays.asList("甲類", 10), Arrays.asList("乙類", 20d)),
                    values(options.getJSONArray("chartData")));
            // 斷言：區域記各列的並集，只用於顯示；暫存的佈局用完即移除
            assertEquals("B1:E3", options.getString("rangeTxt"));
            assertFalse(options.containsKey(AjExcelChartUtil.KEY_LAYOUT));
            // 斷言：整體右移的 B1:C1 改成 D1:E1，仍是矩形
            JSONObject row1 = options(sheets, 1);
            assertEquals("D1:E1", row1.getString("rangeTxt"));
            assertEquals(Arrays.asList(3, 4), row1.getJSONArray("rangeArray").getJSONObject(0).getJSONArray("column"));
            assertEquals(Collections.singletonList(Arrays.asList("類別", "銷量")), values(row1.getJSONArray("chartData")));
        }

        @Test
        public void testXlsx_horizontalShift_mapsTemplateColumn() throws IOException {
            try (XSSFWorkbook workbook = xlsx(originColumn())) {
                XmlObject ser = ser(xlsxChart(workbook, 0), 0);
                // 斷言：系列名取右移後的 E1，分類引用 B2:B3，值引用 C2:C3（10、公式重算後的 20），同預覽
                assertEquals(1, seriesCount(xlsxChart(workbook, 0)));
                assertEquals("銷量", seriesName(ser));
                assertEquals(Arrays.asList("甲類", "乙類"), categories(ser));
                assertEquals("s!$B$2:$B$3", categoryReference(ser));
                assertEquals(Arrays.asList(10d, 20d), values(ser));
                assertEquals("s!$C$2:$C$3", valueReference(ser));
            }
        }

        // ========== 2. 系列順序 ==========

        @Test
        public void testXlsx_seriesOrderKept_columnAndPie() throws IOException {
            List<JSONObject> sheets = sheets(staticTable(),
                    chart("column", "echarts|column|default", new int[]{0, 2}, new int[]{0, 2}, STATIC_DATA,
                            CHECK_FIRST, CHECK_FIRST, false, SWAPPED) + ","
                            + chart("pie", "echarts|pie|default", new int[]{0, 2}, new int[]{0, 2}, STATIC_DATA,
                            CHECK_FIRST, CHECK_FIRST, false, SWAPPED) + ","
                            + chart("plain", "echarts|column|default", new int[]{0, 2}, new int[]{0, 2}, STATIC_DATA,
                            CHECK_FIRST, CHECK_FIRST, false, null));
            try (XSSFWorkbook workbook = xlsx(sheets)) {
                // 斷言：柱狀圖按作者的順序，第一個系列是「加分」（C 列），第二個是「分數」
                XSSFChart column = xlsxChart(workbook, 0);
                assertEquals(2, seriesCount(column));
                assertEquals("加分", seriesName(ser(column, 0)));
                assertEquals("s!$C$2:$C$3", valueReference(ser(column, 0)));
                assertEquals("分數", seriesName(ser(column, 1)));
                // 斷言：餅圖只畫排在第一位的系列（chartmix 取順序為 0 的系列），即「加分」
                XSSFChart pie = xlsxChart(workbook, 1);
                assertEquals(1, seriesCount(pie));
                assertEquals(Arrays.asList(3d, 4d), values(ser(pie, 0)));
                // 斷言：沒有順序（或順序不變）的普通圖表不變
                XSSFChart plain = xlsxChart(workbook, 2);
                assertEquals("分數", seriesName(ser(plain, 0)));
                assertEquals("s!$B$2:$B$3", valueReference(ser(plain, 0)));
            }
        }

        @Test
        public void testPreview_seriesOrderKept_orResetWhenSeriesCountChanges() {
            // 準備引數：靜態圖表保留作者的順序；轉置的動態圖表（每個資料行一個系列）展開後系列數由 1 變成 3，順序無法對應
            String dynamic = text(4, 0, "#{s.name}") + "," + cell(4, 1, "{\"v\":\"#{s.score}\",\"m\":\"#{s.score}\"}");
            List<JSONObject> sheets = preview(sheets(staticTable() + "," + dynamic,
                    chart("column", "echarts|column|default", new int[]{0, 2}, new int[]{0, 2}, STATIC_DATA,
                            CHECK_FIRST, CHECK_FIRST, false, SWAPPED) + ","
                            + chart("trans", "echarts|column|default", new int[]{4, 4}, new int[]{0, 1},
                            "[[{\"v\":\"#{s.name}\"},{\"v\":\"#{s.score}\"}]]", CHECK_NONE, CHECK_FIRST, true,
                            "{\"0\":0,\"length\":1}")));

            // 斷言：靜態圖表的系列順序原樣返回，檢視器按它重畫
            assertEquals(JSON.parseObject(SWAPPED), options(sheets, 0).getJSONObject("chartDataSeriesOrder"));
            // 斷言：轉置後 3 個系列（n1~n3），儲存的 1 個系列的順序無法對應，按原順序返回（不冒充作者的設定）
            assertEquals(3, options(sheets, 1).getJSONArray("chartData").size());
            assertEquals(JSON.parseObject("{\"0\":0,\"1\":1,\"2\":2,\"length\":3}"), options(sheets, 1).getJSONObject("chartDataSeriesOrder"));
        }
    }

    // TODO @AI：應該AjDataSetService 所愛 的 Test 噢。DONE：（原 AjExcelChartReviewTest，併入為本類的 @Nested ReviewTest；實際被測的是 AjExcelChartUtil.refreshCharts，AjDataSetService 只是 mock 的資料來源）
    /**
     * 圖表（上游 IB74GZ）的評審場景：公式重算後的 chartData 與 xlsx 快取、作者顯式的轉置與標題設定、
     * 不需要圖表的路徑與大範圍圖表的 chartData、只有部分列擴充套件的資料區域、資料恰好一行（展開前後行列數相同）時的標題識別
     */
    @Nested
    class ReviewTest {

        private AjDataSetService dataSetService;

        @BeforeEach
        public void setUp() {
            dataSetService = Mockito.mock(AjDataSetService.class);
            List<JSONObject> rows = new ArrayList<>();
            for (int i = 1; i <= 3; i++) {
                rows.add(new JSONObject().fluentPut("name", "n" + i).fluentPut("score", i * 10).fluentPut("bonus", i));
            }
            Mockito.when(dataSetService.getDataSetDataPage(eq("s"), any())).thenReturn(new PageResult<>(rows, 0L));
            List<JSONObject> one = new ArrayList<>();
            one.add(new JSONObject().fluentPut("name", "單").fluentPut("score", 42));
            Mockito.when(dataSetService.getDataSetDataPage(eq("one"), any())).thenReturn(new PageResult<>(one, 0L));
        }

        // ========== 範本 ==========

        private static final String CHECK_NONE = "{\"exits\":false,\"range\":[0,0]}";
        private static final String CHECK_FIRST = "{\"exits\":true,\"range\":[0,0]}";

        /**
         * 「圖表」工作表 A1:C3：表頭、佔位符行（分數、加分是數值）、合計行（SUM 公式，範本快取的是對著佔位符算出的 0）
         */
        private static final String TABLE_CHART_DATA = "[[{\"v\":\"姓名\"},{\"v\":\"分數\"},{\"v\":\"加分\"}],"
                + "[{\"v\":\"#{s.name}\"},{\"v\":\"#{s.score}\"},{\"v\":\"#{s.bonus}\"}],"
                + "[{\"v\":\"合計\"},{\"v\":0,\"m\":\"0\",\"f\":\"=SUM(B2:B2)\"},{\"v\":0,\"m\":\"0\",\"f\":\"=SUM(C2:C2)\"}]]";
        /**
         * 「彙總」工作表 A1:D3：3 行 × 4 列，D2 跨表引用「圖表」的分數列（範本快取 0）
         */
        private static final String SUMMARY_CHART_DATA = "[[null,{\"v\":\"一月\"},{\"v\":\"二月\"},{\"v\":\"三月\"}],"
                + "[{\"v\":\"甲\"},{\"v\":1},{\"v\":2},{\"v\":0,\"m\":\"0\",\"f\":\"=SUM(圖表!B2:B2)\"}],"
                + "[{\"v\":\"乙\"},{\"v\":4},{\"v\":5},{\"v\":6}]]";

        private static String chart(String id, String type, int[] rows, int[] columns, int left, int top, String chartData,
                                    String rowCheck, String columnCheck, boolean transpose) {
            return "{\"chart_id\":\"" + id + "\",\"width\":400,\"height\":250,\"left\":" + left + ",\"top\":" + top
                    + ",\"chartOptions\":{\"chart_id\":\"" + id + "\",\"chartAllType\":\"" + type + "\",\"rangeTxt\":\"\","
                    + "\"rangeArray\":[{\"row\":[" + rows[0] + "," + rows[1] + "],\"column\":[" + columns[0] + "," + columns[1] + "]}],"
                    + "\"chartData\":" + chartData + ",\"rangeRowCheck\":" + rowCheck + ",\"rangeColCheck\":" + columnCheck
                    + ",\"rangeConfigCheck\":" + transpose + ",\"defaultOption\":{\"title\":{\"show\":false},\"legend\":{\"show\":true}}}}";
        }

        private static String cell(int r, int c, String v) {
            return "{\"r\":" + r + ",\"c\":" + c + ",\"v\":" + v + "}";
        }

        /**
         * 工作簿：
         * 1. 「圖表」：A1:C3 展開成 A1:C5，合計行在第 5 行；三個圖表引用 A1:C3：自動識別的柱狀圖、顯式轉置的柱狀圖、顯式轉置的餅圖
         * 2. 「彙總」：靜態表格，顯式轉置的圖表（A1:D3，非方形，含跨表公式）、自定義標題的純數值圖表（A5:C6，首行為標題）
         * 3. 「換行」：A2 是三行文字，圖表在第 4 行（top 65 = 3 行 × 20 + 5）
         * 4. 「大範圍」：只有兩個單元格，圖表的資料區域是 A1:D200000
         * 4. 「單列」：圖表 A1:B2，只有 A2 是動態單元格（展開成 3 行），B2 是靜態數值；B3、B4 是圖表區域外的其他內容（文字、數值）
         * 5. 「一行」：圖表 A1:B2，表頭 + 佔位符行，資料集恰好一行（展開前後行列數相同）；儲存的標題行列是 chartmix 對佔位符的識別結果（都沒有）
         */
        private static List<JSONObject> workbook() {
            String chartSheet = "{\"name\":\"圖表\",\"config\":{},\"celldata\":["
                    + cell(0, 0, "{\"v\":\"姓名\",\"m\":\"姓名\"}") + "," + cell(0, 1, "{\"v\":\"分數\",\"m\":\"分數\"}") + ","
                    + cell(0, 2, "{\"v\":\"加分\",\"m\":\"加分\"}") + ","
                    + cell(1, 0, "{\"v\":\"#{s.name}\",\"m\":\"#{s.name}\",\"ct\":{\"fa\":\"@\",\"t\":\"s\"}}") + ","
                    + cell(1, 1, "{\"v\":\"#{s.score}\",\"m\":\"#{s.score}\"}") + ","
                    + cell(1, 2, "{\"v\":\"#{s.bonus}\",\"m\":\"#{s.bonus}\"}") + ","
                    + cell(2, 0, "{\"v\":\"合計\",\"m\":\"合計\"}") + ","
                    + cell(2, 1, "{\"v\":0,\"m\":\"0\",\"f\":\"=SUM(B2:B2)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}") + ","
                    + cell(2, 2, "{\"v\":0,\"m\":\"0\",\"f\":\"=SUM(C2:C2)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}")
                    + "],\"chart\":["
                    // 自動：儲存的標題行列就是 chartmix 對範本快取的識別結果（標題行 0~1、標題列 0），沒有轉置
                    + chart("auto", "echarts|column|default", new int[]{0, 2}, new int[]{0, 2}, 300, 0, TABLE_CHART_DATA,
                    "{\"exits\":true,\"range\":[0,1]}", CHECK_FIRST, false) + ","
                    + chart("trans", "echarts|column|default", new int[]{0, 2}, new int[]{0, 2}, 300, 300, TABLE_CHART_DATA,
                    CHECK_FIRST, CHECK_FIRST, true) + ","
                    + chart("pie", "echarts|pie|default", new int[]{0, 2}, new int[]{0, 2}, 300, 600, TABLE_CHART_DATA,
                    CHECK_FIRST, CHECK_FIRST, true)
                    + "]}";
            String summarySheet = "{\"name\":\"彙總\",\"config\":{},\"celldata\":["
                    + cell(0, 1, "{\"v\":\"一月\",\"m\":\"一月\"}") + "," + cell(0, 2, "{\"v\":\"二月\",\"m\":\"二月\"}") + ","
                    + cell(0, 3, "{\"v\":\"三月\",\"m\":\"三月\"}") + ","
                    + cell(1, 0, "{\"v\":\"甲\",\"m\":\"甲\"}") + "," + cell(1, 1, "{\"v\":1,\"m\":\"1\"}") + ","
                    + cell(1, 2, "{\"v\":2,\"m\":\"2\"}") + ","
                    + cell(1, 3, "{\"v\":0,\"m\":\"0\",\"f\":\"=SUM(圖表!B2:B2)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}") + ","
                    + cell(2, 0, "{\"v\":\"乙\",\"m\":\"乙\"}") + "," + cell(2, 1, "{\"v\":4,\"m\":\"4\"}") + ","
                    + cell(2, 2, "{\"v\":5,\"m\":\"5\"}") + "," + cell(2, 3, "{\"v\":6,\"m\":\"6\"}") + ","
                    + cell(4, 0, "{\"v\":1,\"m\":\"1\"}") + "," + cell(4, 1, "{\"v\":2,\"m\":\"2\"}") + "," + cell(4, 2, "{\"v\":3,\"m\":\"3\"}") + ","
                    + cell(5, 0, "{\"v\":4,\"m\":\"4\"}") + "," + cell(5, 1, "{\"v\":5,\"m\":\"5\"}") + "," + cell(5, 2, "{\"v\":6,\"m\":\"6\"}")
                    + "],\"chart\":["
                    + chart("static", "echarts|line|default", new int[]{0, 2}, new int[]{0, 3}, 400, 40, SUMMARY_CHART_DATA,
                    CHECK_FIRST, CHECK_FIRST, true) + ","
                    // 自定義標題：純數值區域，作者勾選了「第 1 行為標題」（chartmix 自動識別為沒有標題）
                    + chart("custom", "echarts|column|default", new int[]{4, 5}, new int[]{0, 2}, 400, 400,
                    "[[{\"v\":1},{\"v\":2},{\"v\":3}],[{\"v\":4},{\"v\":5},{\"v\":6}]]", CHECK_FIRST, CHECK_NONE, false)
                    + "]}";
            String bigSheet = "{\"name\":\"大範圍\",\"config\":{},\"celldata\":["
                    + cell(0, 0, "{\"v\":\"x\",\"m\":\"x\"}") + "," + cell(1, 0, "{\"v\":1,\"m\":\"1\"}")
                    + "],\"chart\":["
                    + chart("big", "echarts|column|default", new int[]{0, 199_999}, new int[]{0, 3}, 400, 0,
                    "[[{\"v\":\"x\"},null,null,null],[{\"v\":1},null,null,null]]", CHECK_NONE, CHECK_NONE, false)
                    + "]}";
            String singleSheet = "{\"name\":\"單列\",\"config\":{},\"celldata\":["
                    + cell(0, 0, "{\"v\":\"名稱\",\"m\":\"名稱\"}") + "," + cell(0, 1, "{\"v\":\"分數\",\"m\":\"分數\"}") + ","
                    + cell(1, 0, "{\"v\":\"#{s.name}\",\"m\":\"#{s.name}\"}") + "," + cell(1, 1, "{\"v\":5,\"m\":\"5\"}") + ","
                    + cell(2, 1, "{\"v\":\"鄰列\",\"m\":\"鄰列\"}") + "," + cell(3, 1, "{\"v\":99,\"m\":\"99\"}")
                    + "],\"chart\":["
                    + chart("single", "echarts|column|default", new int[]{0, 1}, new int[]{0, 1}, 400, 0,
                    "[[{\"v\":\"名稱\"},{\"v\":\"分數\"}],[{\"v\":\"#{s.name}\"},{\"v\":5}]]", CHECK_FIRST, CHECK_FIRST, false)
                    + "]}";
            String oneSheet = "{\"name\":\"一行\",\"config\":{},\"celldata\":["
                    + cell(0, 0, "{\"v\":\"姓名\",\"m\":\"姓名\"}") + "," + cell(0, 1, "{\"v\":\"分數\",\"m\":\"分數\"}") + ","
                    + cell(1, 0, "{\"v\":\"#{one.name}\",\"m\":\"#{one.name}\"}") + ","
                    + cell(1, 1, "{\"v\":\"#{one.score}\",\"m\":\"#{one.score}\"}")
                    + "],\"chart\":["
                    + chart("one", "echarts|column|default", new int[]{0, 1}, new int[]{0, 1}, 400, 0,
                    "[[{\"v\":\"姓名\"},{\"v\":\"分數\"}],[{\"v\":\"#{one.name}\"},{\"v\":\"#{one.score}\"}]]",
                    CHECK_NONE, CHECK_NONE, false)
                    + "]}";
            String json = "[" + chartSheet + "," + summarySheet + "," + bigSheet + "," + singleSheet + "," + oneSheet + "]";
            return new ArrayList<>(JSON.parseArray(json).toJavaList(JSONObject.class));
        }

        // ========== 呼叫 ==========

        private List<JSONObject> expand() {
            List<JSONObject> sheets = workbook();
            new AjExcelSheetExpander(dataSetService, null, null).expand(sheets);
            return sheets;
        }

        /**
         * 預覽：同 AjExcelServiceImpl#buildPreviewRespVO 的順序
         */
        private List<JSONObject> preview() {
            List<JSONObject> sheets = expand();
            AjXlsExportUtil.recalculateFormulas(sheets);
            AjExcelChartUtil.refreshCharts(sheets);
            return sheets;
        }

        /**
         * 匯出 xlsx；指定了 -Daj.review.out（檔案路徑）時另存一份，供人工開啟、比對
         */
        private XSSFWorkbook xlsx() throws IOException {
            List<JSONObject> sheets = expand();
            AjExcelSheetExpander.materialize(sheets);
            byte[] bytes = AjXlsExportUtil.toXlsxBytes(sheets);
            String out = System.getProperty("aj.review.out");
            if (out != null && !out.isEmpty()) {
                Files.write(Paths.get(out), bytes);
            }
            return new XSSFWorkbook(new ByteArrayInputStream(bytes));
        }

        private static JSONObject chartObj(List<JSONObject> sheets, int sheet, String id) {
            for (Object item : sheets.get(sheet).getJSONArray("chart")) {
                if (id.equals(((JSONObject) item).getString("chart_id"))) {
                    return (JSONObject) item;
                }
            }
            throw new IllegalArgumentException(id);
        }

        private static JSONObject options(List<JSONObject> sheets, int sheet, String id) {
            return chartObj(sheets, sheet, id).getJSONObject("chartOptions");
        }

        private static XDDFChartData chartData(XSSFWorkbook workbook, int sheet, int index) {
            List<XSSFChart> charts = workbook.getSheetAt(sheet).getDrawingPatriarch().getCharts();
            return charts.get(index).getChartSeries().get(0);
        }

        private static List<Double> values(XDDFChartData.Series series) {
            List<Double> values = new ArrayList<>();
            for (int i = 0; i < series.getValuesData().getPointCount(); i++) {
                Number value = series.getValuesData().getPointAt(i);
                values.add(value == null ? null : value.doubleValue());
            }
            return values;
        }

        private static List<String> categories(XDDFChartData.Series series) {
            List<String> categories = new ArrayList<>();
            for (int i = 0; i < series.getCategoryData().getPointCount(); i++) {
                categories.add(String.valueOf(series.getCategoryData().getPointAt(i)));
            }
            return categories;
        }

        /**
         * 柱狀圖第 index 個系列的快取值：按 ptCount、各點的 idx 讀出，沒有的點為 null（只寫快取值時空值不寫點，POI 的 getPointAt 讀不了）
         */
        private static List<Double> barCachedValues(XSSFWorkbook workbook, int sheet, int chart, int index) {
            XSSFChart xssfChart = workbook.getSheetAt(sheet).getDrawingPatriarch().getCharts().get(chart);
            CTNumDataSource val = xssfChart.getCTChart().getPlotArea().getBarChartArray(0).getSerArray(index).getVal();
            CTNumData data = val.isSetNumRef() ? val.getNumRef().getNumCache() : val.getNumLit();
            Double[] values = new Double[(int) data.getPtCount().getVal()];
            for (CTNumVal point : data.getPtList()) {
                values[(int) point.getIdx()] = Double.valueOf(point.getV());
            }
            return Arrays.asList(values);
        }

        /**
         * 柱狀圖第 index 個系列的名稱
         */
        private static String barSeriesName(XSSFWorkbook workbook, int sheet, int chart, int index) {
            XSSFChart xssfChart = workbook.getSheetAt(sheet).getDrawingPatriarch().getCharts().get(chart);
            return xssfChart.getCTChart().getPlotArea().getBarChartArray(0).getSerArray(index).getTx().getV();
        }

        // ========== 1. 公式重算後的值 ==========

        @Test
        public void testPreview_chartDataAfterFormulaRecalculation() {
            List<JSONObject> sheets = preview();

            // 展開後合計行在第 5 行：chartData 取重算後的 60，不是範本快取的 0
            JSONArray data = options(sheets, 0, "auto").getJSONArray("chartData");
            assertEquals(5, data.size());
            assertEquals(60d, data.getJSONArray(4).getJSONObject(1).getDoubleValue("v"), 0.001);
            assertEquals("60", data.getJSONArray(4).getJSONObject(1).getString("m"));
            // 跨表公式：彙總!D2 = SUM(圖表!B2:B4)
            JSONArray summary = options(sheets, 1, "static").getJSONArray("chartData");
            assertEquals(60d, summary.getJSONArray(1).getJSONObject(3).getDoubleValue("v"), 0.001);
        }

        @Test
        public void testXlsx_seriesCacheAfterFormulaRecalculation() throws IOException {
            try (XSSFWorkbook workbook = xlsx()) {
                // 自動識別的柱狀圖：每個內容列一個系列，合計行的快取是重算後的 60、6
                XDDFChartData auto = chartData(workbook, 0, 0);
                assertEquals(2, auto.getSeriesCount());
                assertEquals(Arrays.asList(10d, 20d, 30d, 60d), values(auto.getSeries(0)));
                assertEquals(Arrays.asList(1d, 2d, 3d, 6d), values(auto.getSeries(1)));
                assertEquals("圖表!$B$2:$B$5", auto.getSeries(0).getValuesData().getDataRangeReference());
                // 跨表公式的快取：彙總!D2 是 60
                XDDFChartData summary = chartData(workbook, 1, 0);
                assertEquals(Arrays.asList(1d, 2d, 60d), values(summary.getSeries(0)));
            }
        }

        // ========== 2. 作者顯式的轉置、標題設定 ==========

        @Test
        public void testPreview_explicitSettingsKept() {
            List<JSONObject> sheets = preview();

            // 顯式轉置（擴行）：保留轉置與標題行列，區域劃分按展開後的行數
            JSONObject trans = options(sheets, 0, "trans");
            assertTrue(trans.getBooleanValue("rangeConfigCheck"));
            assertEquals(JSON.parseObject(CHECK_FIRST), trans.getJSONObject("rangeRowCheck"));
            assertEquals(JSON.parseObject(CHECK_FIRST), trans.getJSONObject("rangeColCheck"));
            JSONObject split = trans.getJSONObject("rangeSplitArray");
            assertEquals("normal", split.getString("type"));
            assertEquals(Arrays.asList(1, 4), split.getJSONObject("content").getJSONArray("row").toJavaList(Integer.class));
            // 自動識別（擴行）：按展開後的資料重新識別為標題行 0、標題列 0
            JSONObject auto = options(sheets, 0, "auto");
            assertFalse(auto.getBooleanValue("rangeConfigCheck"));
            assertEquals(JSON.parseObject(CHECK_FIRST), auto.getJSONObject("rangeRowCheck"));
            assertEquals(JSON.parseObject(CHECK_FIRST), auto.getJSONObject("rangeColCheck"));
            // 靜態圖表：轉置、自定義標題原樣保留
            assertTrue(options(sheets, 1, "static").getBooleanValue("rangeConfigCheck"));
            JSONObject custom = options(sheets, 1, "custom");
            assertEquals(JSON.parseObject(CHECK_FIRST), custom.getJSONObject("rangeRowCheck"));
            assertEquals(JSON.parseObject(CHECK_NONE), custom.getJSONObject("rangeColCheck"));
            assertEquals("topbottom", custom.getJSONObject("rangeSplitArray").getString("type"));
        }

        @Test
        public void testXlsx_explicitTransposeAndTitles() throws IOException {
            try (XSSFWorkbook workbook = xlsx()) {
                // 顯式轉置（擴行）：每個內容行一個系列（n1、n2、n3、合計），分類取標題行
                XDDFChartData trans = chartData(workbook, 0, 1);
                assertEquals(4, trans.getSeriesCount());
                assertEquals(Arrays.asList(10d, 1d), values(trans.getSeries(0)));
                assertEquals(Arrays.asList(60d, 6d), values(trans.getSeries(3)));
                assertEquals(Arrays.asList("分數", "加分"), categories(trans.getSeries(0)));
                assertEquals("圖表!$B$2:$C$2", trans.getSeries(0).getValuesData().getDataRangeReference());
                assertEquals("圖表!$B$1:$C$1", trans.getSeries(0).getCategoryData().getDataRangeReference());
                assertEquals("合計", barSeriesName(workbook, 0, 1, 3));
                // 顯式轉置的餅圖：取第一個內容行
                XDDFChartData pie = chartData(workbook, 0, 2);
                assertInstanceOf(XDDFPieChartData.class, pie);
                assertEquals(1, pie.getSeriesCount());
                assertEquals(Arrays.asList(10d, 1d), values(pie.getSeries(0)));
                assertEquals(Arrays.asList("分數", "加分"), categories(pie.getSeries(0)));
                // 靜態、顯式轉置、非方形：甲、乙兩個系列，各 3 個分類
                XDDFChartData summary = chartData(workbook, 1, 0);
                assertEquals(2, summary.getSeriesCount());
                assertEquals(Arrays.asList("一月", "二月", "三月"), categories(summary.getSeries(0)));
                assertEquals(Arrays.asList(4d, 5d, 6d), values(summary.getSeries(1)));
                // 自定義標題（首行為標題、沒有標題列）：3 個系列，系列名取首行，一個分類
                XDDFChartData custom = chartData(workbook, 1, 1);
                assertEquals(3, custom.getSeriesCount());
                assertEquals(Arrays.asList(5d), values(custom.getSeries(1)));
                assertEquals("2", barSeriesName(workbook, 1, 1, 1));
            }
        }

        // ========== 3. 不需要圖表的路徑、大範圍圖表 ==========

        @Test
        public void testExpand_noChartDataForPdf() {
            // 公共的展開（PDF、xlsx 都經過）不生成 chartData：大範圍圖表保留範本裡的 2 行
            List<JSONObject> sheets = expand();
            assertEquals(2, options(sheets, 2, "big").getJSONArray("chartData").size());
        }

        @Test
        public void testPreview_bigRangeClampedToSheet() throws IOException {
            // 預覽：chartData 只到工作表的有效行數（Luckysheet 預設 84 行），沒有單元格的行共用一個空行
            List<JSONObject> sheets = preview();
            JSONArray data = options(sheets, 2, "big").getJSONArray("chartData");
            assertEquals(84, data.size());
            assertSame(data.get(10), data.get(80));
            assertEquals(4, data.getJSONArray(10).size());
            // xlsx：同樣只到有效行數
            try (XSSFWorkbook workbook = xlsx()) {
                XDDFChartData big = chartData(workbook, 2, 0);
                assertTrue(big.getSeries(0).getValuesData().getPointCount() <= 84);
            }
        }

        // ========== 4. 只有部分列擴充套件、資料恰好一行 ==========

        @Test
        public void testPreview_singleColumnExpand_noNeighbourRowsMixedIn() {
            List<JSONObject> sheets = preview();

            // 資料區域按 A 列擴充套件到 A1:B4；A 列 3 行資料全部保留（不截斷），B 列只有原來的 B1:B2，B3「鄰列」、B4 99 不混入
            JSONObject options = options(sheets, 3, "single");
            assertEquals(Arrays.asList(0, 3), options.getJSONArray("rangeArray").getJSONObject(0).getJSONArray("row").toJavaList(Integer.class));
            assertEquals("A1:B4", options.getString("rangeTxt"));
            JSONArray data = options.getJSONArray("chartData");
            assertEquals(4, data.size());
            assertEquals(Arrays.asList("名稱", "n1", "n2", "n3"), Arrays.asList(data.getJSONArray(0).getJSONObject(0).getString("v"),
                    data.getJSONArray(1).getJSONObject(0).getString("v"), data.getJSONArray(2).getJSONObject(0).getString("v"),
                    data.getJSONArray(3).getJSONObject(0).getString("v")));
            assertEquals(5, data.getJSONArray(1).getJSONObject(1).getIntValue("v"));
            assertNull(data.getJSONArray(2).get(1));
            assertNull(data.getJSONArray(3).get(1));
            // 暫存的佈局用完即移除，不返回給檢視器
            assertFalse(options.containsKey(AjExcelChartUtil.KEY_LAYOUT));
        }

        @Test
        public void testXlsx_singleColumnExpand_sameDataAsPreview() throws IOException {
            try (XSSFWorkbook workbook = xlsx()) {
                // 同預覽：分類 n1~n3（引用 A2:A4），「分數」系列 5、空、空；B 列只寫快取值，不引用 B2:B4（會帶進鄰列的 99）
                XDDFChartData single = chartData(workbook, 3, 0);
                assertEquals(1, single.getSeriesCount());
                assertEquals(Arrays.asList("n1", "n2", "n3"), categories(single.getSeries(0)));
                assertEquals("單列!$A$2:$A$4", single.getSeries(0).getCategoryData().getDataRangeReference());
                assertEquals(Arrays.asList(5d, null, null), barCachedValues(workbook, 3, 0, 0));
                assertFalse(workbook.getSheetAt(3).getDrawingPatriarch().getCharts().get(0).getCTChart().getPlotArea()
                        .getBarChartArray(0).getSerArray(0).getVal().isSetNumRef());
                assertEquals("分數", barSeriesName(workbook, 3, 0, 0));
            }
        }

        @Test
        public void testPreview_oneRowDynamic_headerInferenceRefreshed() {
            List<JSONObject> sheets = preview();

            // 展開前後都是 2 行 × 2 列：儲存的「都沒有標題」是對佔位符的識別結果，按展開後的資料重新識別為標題行 0、標題列 0
            JSONObject options = options(sheets, 4, "one");
            assertEquals(2, options.getJSONArray("chartData").size());
            assertEquals(JSON.parseObject(CHECK_FIRST), options.getJSONObject("rangeRowCheck"));
            assertEquals(JSON.parseObject(CHECK_FIRST), options.getJSONObject("rangeColCheck"));
            assertEquals("normal", options.getJSONObject("rangeSplitArray").getString("type"));
        }

        @Test
        public void testXlsx_oneRowDynamic_headerInferenceRefreshed() throws IOException {
            try (XSSFWorkbook workbook = xlsx()) {
                // 同預覽：一個系列「分數」，分類「單」，值 42
                XDDFChartData one = chartData(workbook, 4, 0);
                assertEquals(1, one.getSeriesCount());
                assertEquals("分數", barSeriesName(workbook, 4, 0, 0));
                assertEquals(Arrays.asList("單"), categories(one.getSeries(0)));
                assertEquals(Arrays.asList(42d), values(one.getSeries(0)));
            }
        }
    }

    /**
     * 顯式系列（瀏覽器匯入的跨工作表圖表，chartOptions.seriesRefs）：展開按公式引用改寫、預覽重取 chartData、匯出 xlsx 寫跨表引用
     */
    @Nested
    class SeriesRefsTest {

        /**
         * 瀏覽器匯入時持久化的顯式系列（前端 xlsxNative.ts 的 toSeriesRefs，harness/xlsx-native-check.mjs 斷言同一寫法）：
         * 分類、數值即使是一格也寫成區域（$A$2:$A$2），系列名是一格（$B$1）
         */
        private static final String BROWSER_REFS = "{\"categoryRef\":\"'銷售資料'!$A$2:$A$2\",\"series\":["
                + "{\"nameRef\":\"'銷售資料'!$B$1\",\"valueRef\":\"'銷售資料'!$B$2:$B$2\"},"
                + "{\"name\":\"預算\",\"valueRef\":\"'趨勢'!$B$2:$B$4\"}]}";

        private List<JSONObject> workbook(String type) {
            return workbook(type, BROWSER_REFS);
        }

        /**
         * 工作表 0「趨勢」放圖表，B2:B4 是靜態的「預算」；工作表 1「銷售資料」A2、B2 是佔位符，展開成 3 行。
         * 圖表兩個系列：「分數」引用銷售資料的 B 列（系列名引用 B1），「預算」是字面名、引用趨勢的 B2:B4；分類取銷售資料的 A 列
         */
        private List<JSONObject> workbook(String type, String refs) {
            String chart = "{\"chart_id\":\"x\",\"width\":400,\"height\":250,\"left\":300,\"top\":0,\"chartOptions\":{"
                    + "\"chart_id\":\"x\",\"chartAllType\":\"" + type + "\",\"rangeArray\":[],\"rangeTxt\":\"\","
                    + "\"seriesRefs\":" + refs + ","
                    + "\"chartData\":[],\"rangeRowCheck\":{\"exits\":true,\"range\":[0,0]},\"rangeColCheck\":{\"exits\":true,\"range\":[0,0]},"
                    + "\"defaultOption\":{\"title\":{\"show\":true,\"text\":\"跨表\"},\"legend\":{\"show\":false}}}}";
            String json = "[{\"name\":\"趨勢\",\"config\":{},\"celldata\":["
                    + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"預算\",\"m\":\"預算\"}},"
                    + "{\"r\":1,\"c\":1,\"v\":{\"v\":15,\"m\":\"15\"}},{\"r\":2,\"c\":1,\"v\":{\"v\":18,\"m\":\"18\"}},"
                    + "{\"r\":3,\"c\":1,\"v\":{\"v\":32,\"m\":\"32\"}}],\"chart\":[" + chart + "]},"
                    + "{\"name\":\"銷售資料\",\"config\":{},\"celldata\":["
                    + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"姓名\",\"m\":\"姓名\"}},{\"r\":0,\"c\":1,\"v\":{\"v\":\"分數\",\"m\":\"分數\"}},"
                    + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"#{s.name}\",\"m\":\"#{s.name}\"}}," + SCORE_NUMBER + "]}]";
            return expand(new ArrayList<>(JSON.parseArray(json).toJavaList(JSONObject.class)));
        }

        /**
         * 不展開的兩表：「趨勢」放圖表；「資料」A2:A5 為 m1..m4，B2、B4、B5 為 1、3、4（B3 空），工作表宣告 10 行。
         * 圖表的分類、數值引用到第 70 行（末尾超出宣告的行數、全空），一個系列沒有系列名，圖例在右上
         */
        private static List<JSONObject> blankTailWorkbook() {
            String chart = "{\"chart_id\":\"t\",\"width\":400,\"height\":250,\"left\":300,\"top\":0,\"chartOptions\":{"
                    + "\"chart_id\":\"t\",\"chartAllType\":\"echarts|line|default\",\"rangeArray\":[],\"rangeTxt\":\"\","
                    + "\"seriesRefs\":{\"categoryRef\":\"'資料'!$A$2:$A$70\",\"series\":[{\"valueRef\":\"'資料'!$B$2:$B$70\"}]},"
                    + "\"chartData\":[],\"rangeRowCheck\":{\"exits\":true,\"range\":[0,0]},\"rangeColCheck\":{\"exits\":true,\"range\":[0,0]},"
                    + "\"defaultOption\":{\"title\":{\"show\":false},"
                    + "\"legend\":{\"show\":true,\"position\":{\"value\":\"right-top\",\"direction\":\"vertical\"}}}}}";
            StringBuilder cells = new StringBuilder();
            int[] values = {1, 0, 3, 4};
            for (int i = 0; i < values.length; i++) {
                cells.append(cells.length() > 0 ? "," : "").append("{\"r\":").append(i + 1)
                        .append(",\"c\":0,\"v\":{\"v\":\"m").append(i + 1).append("\",\"m\":\"m").append(i + 1).append("\"}}");
                if (values[i] != 0) {
                    cells.append(",{\"r\":").append(i + 1).append(",\"c\":1,\"v\":{\"v\":").append(values[i])
                            .append(",\"m\":\"").append(values[i]).append("\"}}");
                }
            }
            String json = "[{\"name\":\"趨勢\",\"config\":{},\"celldata\":[],\"chart\":[" + chart + "]},"
                    + "{\"name\":\"資料\",\"row\":10,\"config\":{},\"celldata\":[" + cells + "]}]";
            return new ArrayList<>(JSON.parseArray(json).toJavaList(JSONObject.class));
        }

        /**
         * chartData 的各行（第 0 行之後）：每格取 v 的文字（數值不區分 Integer、Long），沒有為 null
         */
        private static List<List<Object>> points(JSONArray chartData) {
            List<List<Object>> result = new ArrayList<>();
            for (int i = 1; i < chartData.size(); i++) {
                List<Object> line = new ArrayList<>();
                for (Object cell : chartData.getJSONArray(i)) {
                    line.add(cell == null ? null : StrUtil.toStringOrNull(((JSONObject) cell).get("v")));
                }
                result.add(line);
            }
            return result;
        }

        private JSONObject refs(List<JSONObject> sheets) {
            return options(sheets, 0).getJSONObject("seriesRefs");
        }

        @Test
        public void testExpand_refsShiftedLikeFormulas() {
            List<JSONObject> sheets = workbook("echarts|line|smooth");

            // 斷言：銷售資料的分類、數值隨展開延伸到 3 行（工作表名是否加引號按 POI 的公式寫法）；沒有擴充套件的系列名、趨勢的引用不變
            JSONObject refs = refs(sheets);
            assertEquals("銷售資料!$A$2:$A$4", refs.getString("categoryRef").replace("'", ""));
            JSONArray series = refs.getJSONArray("series");
            assertEquals("'銷售資料'!$B$1", series.getJSONObject(0).getString("nameRef"));
            assertEquals("銷售資料!$B$2:$B$4", series.getJSONObject(0).getString("valueRef").replace("'", ""));
            assertEquals("'趨勢'!$B$2:$B$4", series.getJSONObject(1).getString("valueRef"));
            // 斷言：資料區域不變（仍為空），圖表位置不變
            assertTrue(options(sheets, 0).getJSONArray("rangeArray").isEmpty());
            assertEquals(0, sheets.get(0).getJSONArray("chart").getJSONObject(0).getIntValue("top"));
        }

        @Test
        public void testPreview_chartDataFromRefs() {
            List<JSONObject> sheets = workbook("echarts|line|smooth");
            AjExcelChartUtil.refreshCharts(sheets);

            // 斷言：第 0 行系列名（引用的「分數」、字面的「預算」），之後每行 [分類, 分數, 預算]
            JSONObject options = options(sheets, 0);
            JSONArray chartData = options.getJSONArray("chartData");
            assertEquals(4, chartData.size());
            assertNull(chartData.getJSONArray(0).get(0));
            assertEquals("分數", chartData.getJSONArray(0).getJSONObject(1).getString("v"));
            assertEquals("預算", chartData.getJSONArray(0).getJSONObject(2).getString("v"));
            assertEquals("n3", chartData.getJSONArray(3).getJSONObject(0).getString("v"));
            assertEquals(30, chartData.getJSONArray(3).getJSONObject(1).getIntValue("v"));
            assertEquals(32, chartData.getJSONArray(3).getJSONObject(2).getIntValue("v"));
            // 斷言：標題行列固定、不轉置，區域劃分為 normal，內容是 2 列
            assertEquals(JSON.parseObject("{\"exits\":true,\"range\":[0,0]}"), options.getJSONObject("rangeRowCheck"));
            assertEquals(JSON.parseObject("{\"exits\":true,\"range\":[0,0]}"), options.getJSONObject("rangeColCheck"));
            assertFalse(options.getBooleanValue("rangeConfigCheck"));
            JSONObject split = options.getJSONObject("rangeSplitArray");
            assertEquals("normal", split.getString("type"));
            assertEquals(Arrays.asList(1, 2), split.getJSONObject("content").getJSONArray("column").toJavaList(Integer.class));
        }

        @Test
        public void testExpand_singleCellRefs() {
            // 準備：分類、數值寫成單格（舊的寫法、手寫的引用），系列名引用一格展開的佔位符
            List<JSONObject> sheets = workbook("echarts|line|default", "{\"categoryRef\":\"'銷售資料'!$A$2\",\"series\":["
                    + "{\"nameRef\":\"'銷售資料'!$B$1\",\"valueRef\":\"'銷售資料'!$B$2\"},"
                    + "{\"nameRef\":\"'銷售資料'!$A$2\",\"valueRef\":\"'趨勢'!$B$2:$B$4\"}]}");

            // 斷言：分類、數值按區域延伸到展開後的 3 行；系列名仍是一格（展開出的第一行）
            JSONObject refs = refs(sheets);
            assertEquals("銷售資料!$A$2:$A$4", refs.getString("categoryRef").replace("'", ""));
            JSONArray series = refs.getJSONArray("series");
            assertEquals("'銷售資料'!$B$1", series.getJSONObject(0).getString("nameRef"));
            assertEquals("銷售資料!$B$2:$B$4", series.getJSONObject(0).getString("valueRef").replace("'", ""));
            assertEquals("'銷售資料'!$A$2", series.getJSONObject(1).getString("nameRef"));
            // 斷言：預覽三個點，第二個系列名取展開的第一行
            AjExcelChartUtil.refreshCharts(sheets);
            JSONArray chartData = options(sheets, 0).getJSONArray("chartData");
            assertEquals(Arrays.asList(Arrays.asList("n1", "10", "15"), Arrays.asList("n2", "20", "18"), Arrays.asList("n3", "30", "32")),
                    points(chartData));
            assertEquals("n1", chartData.getJSONArray(0).getJSONObject(2).getString("v"));
        }

        @Test
        public void testPreview_invalidRefsClearStaleData() {
            for (boolean delete : new boolean[]{false, true}) {
                // 準備：先按有效的引用生成 chartData（舊快取）
                List<JSONObject> sheets = workbook("echarts|line|default");
                AjExcelChartUtil.refreshCharts(sheets);
                assertEquals(Arrays.asList("n3", "30", "32"), points(options(sheets, 0).getJSONArray("chartData")).get(2));
                // 引用的工作表改名或刪除
                if (delete) {
                    sheets.remove(1);
                } else {
                    sheets.get(1).put("name", "銷售資料（舊）");
                }
                AjExcelChartUtil.refreshCharts(sheets);

                // 斷言：圖表保留，系列名保留，分類、數值清空，不顯示舊的資料
                JSONArray chartData = options(sheets, 0).getJSONArray("chartData");
                assertEquals(4, chartData.size());
                assertEquals("分數", chartData.getJSONArray(0).getJSONObject(1).getString("v"));
                for (List<Object> line : points(chartData)) {
                    assertEquals(Arrays.asList(null, null, null), line);
                }
            }
        }

        @Test
        public void testPreview_refBeyondExcelLimitClearsData() {
            List<JSONObject> sheets = blankTailWorkbook();
            AjExcelChartUtil.refreshCharts(sheets);
            JSONObject refs = options(sheets, 0).getJSONObject("seriesRefs");
            refs.getJSONArray("series").getJSONObject(0).put("valueRef", "'資料'!$B$2:$B$1048577");
            AjExcelChartUtil.refreshCharts(sheets);

            // 斷言：超出 xlsx 的 1,048,576 行時按引用失效處理，不逐格讀取
            for (List<Object> line : points(options(sheets, 0).getJSONArray("chartData"))) {
                assertEquals(Arrays.asList(null, null), line);
            }
        }

        @Test
        public void testPreview_blankTailTrimmedGapKept() {
            List<JSONObject> sheets = blankTailWorkbook();
            AjExcelChartUtil.refreshCharts(sheets);

            // 斷言：引用到第 70 行，末尾全空的行去掉，中間 B3 的空位保留；沒有系列名時為「系列1」
            JSONArray chartData = options(sheets, 0).getJSONArray("chartData");
            assertEquals(Arrays.asList(Arrays.asList("m1", "1"), Arrays.asList("m2", null), Arrays.asList("m3", "3"),
                    Arrays.asList("m4", "4")), points(chartData));
            assertEquals("系列1", chartData.getJSONArray(0).getJSONObject(1).getString("v"));
        }

        @Test
        public void testXlsx_blankPointsKeepRefsAndNoFakeTitle() throws IOException {
            List<JSONObject> sheets = blankTailWorkbook();

            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(sheets)))) {
                XSSFChart chart = workbook.getSheetAt(0).getDrawingPatriarch().getCharts().get(0);
                CTLineSer ser = chart.getCTChart().getPlotArea().getLineChartArray(0).getSerArray(0);
                // 斷言：分類、數值按設定的區域引用（不截到有資料的行），中間的空格不讓數值退化成字面快取
                assertEquals("資料!$A$2:$A$70", ser.getCat().getStrRef().getF().replace("'", ""));
                assertTrue(ser.getVal().isSetNumRef());
                assertEquals("資料!$B$2:$B$70", ser.getVal().getNumRef().getF().replace("'", ""));
                CTNumData cache = ser.getVal().getNumRef().getNumCache();
                assertEquals(69, cache.getPtCount().getVal());
                List<Long> indexes = new ArrayList<>();
                for (CTNumVal pt : cache.getPtArray()) {
                    indexes.add(pt.getIdx());
                }
                assertEquals(Arrays.asList(0L, 2L, 3L), indexes);
                // 斷言：沒有系列名時不寫 tx（不把「系列1」寫成真的標題）
                assertFalse(ser.isSetTx());
                // 斷言：圖例右上
                assertEquals(STLegendPos.TR, chart.getCTChart().getLegend().getLegendPos().getVal());
            }
        }

        @Test
        public void testXlsx_invalidSeriesSheetLeavesNoChartPart() throws IOException {
            // 分類引用合法，只有某個系列的數值表或系列名所在的表不存在（改名、刪除）
            String[][] cases = {{"1", "valueRef", "'不存在'!$B$2:$B$4"}, {"0", "nameRef", "'不存在'!$B$1"}};
            for (String[] item : cases) {
                List<JSONObject> sheets = workbook("echarts|line|default");
                refs(sheets).getJSONArray("series").getJSONObject(Integer.parseInt(item[0])).put(item[1], item[2]);

                try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(sheets)))) {
                    // 斷言：整個圖表跳過，匯出件裡沒有圖表的部件與關係，不殘留半成品
                    assertTrue(workbook.getPackage().getPartsByContentType(
                            "application/vnd.openxmlformats-officedocument.drawingml.chart+xml").isEmpty(), item[1]);
                    XSSFDrawing drawing = workbook.getSheetAt(0).getDrawingPatriarch();
                    assertTrue(drawing == null || drawing.getCharts().isEmpty(), item[1]);
                }
            }
        }

        @Test
        public void testXlsx_legendPositions() throws IOException {
            String[][] cases = {{"center-top", "t"}, {"center-bottom", "b"}, {"left-middle", "l"}, {"right-middle", "r"},
                    {"right-top", "tr"}, {"left-top", "t"}};
            for (String[] item : cases) {
                List<JSONObject> sheets = workbook("echarts|line|smooth");
                options(sheets, 0).getJSONObject("defaultOption").put("legend",
                        JSON.parseObject("{\"show\":true,\"position\":{\"value\":\"" + item[0] + "\"}}"));
                try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(sheets)))) {
                    XSSFChart chart = workbook.getSheetAt(0).getDrawingPatriarch().getCharts().get(0);
                    // 斷言：五個原生位置一一對應；Excel 沒有的左上等在頂部（同舊的匯出）
                    assertEquals(item[1], chart.getCTChart().getLegend().getLegendPos().getVal().toString(), item[0]);
                }
            }
        }

        @Test
        public void testXlsx_crossSheetSeries() throws IOException {
            List<JSONObject> sheets = workbook("echarts|line|smooth");

            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(sheets)))) {
                XSSFChart chart = workbook.getSheetAt(0).getDrawingPatriarch().getCharts().get(0);
                XDDFChartData data = chart.getChartSeries().get(0);
                assertInstanceOf(XDDFLineChartData.class, data);
                assertEquals(2, data.getSeriesCount());
                // 斷言：「分數」系列引用銷售資料展開後的區域，系列名引用 B1，平滑
                XDDFChartData.Series score = data.getSeries(0);
                assertTrue(score.getValuesData().getDataRangeReference().endsWith("!$B$2:$B$4"));
                assertTrue(score.getValuesData().getDataRangeReference().contains("銷售資料"));
                assertTrue(score.getCategoryData().getDataRangeReference().endsWith("!$A$2:$A$4"));
                assertEquals(Arrays.asList("n1", "n2", "n3"), Arrays.asList(score.getCategoryData().getPointAt(0),
                        score.getCategoryData().getPointAt(1), score.getCategoryData().getPointAt(2)));
                assertEquals(30d, score.getValuesData().getPointAt(2).doubleValue(), 0.001);
                CTSerTx tx = chart.getCTChart().getPlotArea().getLineChartArray(0).getSerArray(0).getTx();
                assertTrue(tx.isSetStrRef());
                assertTrue(tx.getStrRef().getF().endsWith("!$B$1"));
                assertTrue(chart.getCTChart().getPlotArea().getLineChartArray(0).getSerArray(0).getSmooth().getVal());
                // 斷言：「預算」系列引用趨勢的 B2:B4，系列名是字面的
                XDDFChartData.Series budget = data.getSeries(1);
                assertEquals("趨勢!$B$2:$B$4", budget.getValuesData().getDataRangeReference().replace("'", ""));
                assertEquals(32d, budget.getValuesData().getPointAt(2).doubleValue(), 0.001);
                CTSerTx budgetTx = chart.getCTChart().getPlotArea().getLineChartArray(0).getSerArray(1).getTx();
                assertFalse(budgetTx.isSetStrRef());
                assertEquals("預算", budgetTx.getV());
                // 斷言：圖例按設定隱藏
                assertFalse(chart.getCTChart().isSetLegend());
            }
        }

    }

}
