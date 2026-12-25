package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFChart;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_EXCEL_LAYOUT_UNSUPPORTED;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * {@link AjExcelSheetExpander} 的單元測試：工作簿 JSON 都是手寫的，斷言值按 AJ-Report 源的展開演算法推出
 *
 * 約定：一個單元格 JSON 是 {"r":行,"c":列,"v":{"v":文字,...}}；展開後按 (r,c) 取單元格
 *
 * @author 芋道原始碼
 */
public class AjExcelSheetExpanderTest {

    private AjDataSetService dataSetService;

    @BeforeEach
    public void setUp() {
        dataSetService = Mockito.mock(AjDataSetService.class);
    }

    // ========== 構造工具 ==========

    private static String cell(int r, int c, String text) {
        return "{\"r\":" + r + ",\"c\":" + c + ",\"v\":{\"v\":\"" + text + "\",\"m\":\"" + text + "\"}}";
    }

    private static String cell(int r, int c, String text, String extra) {
        return "{\"r\":" + r + ",\"c\":" + c + ",\"v\":{\"v\":\"" + text + "\",\"m\":\"" + text + "\"," + extra + "}}";
    }

    private static List<JSONObject> sheets(String... cells) {
        String json = "[{\"name\":\"Sheet1\",\"index\":\"1\",\"config\":{\"merge\":{\"9_9\":{\"r\":9,\"c\":9,\"rs\":1,\"cs\":1}}},"
                + "\"celldata\":[" + String.join(",", cells) + "]}]";
        return new ArrayList<>(JSON.parseArray(json).toJavaList(JSONObject.class));
    }

    private static JSONObject rowOf(Object... keyValues) {
        JSONObject row = new JSONObject();
        for (int i = 0; i < keyValues.length; i += 2) {
            row.put((String) keyValues[i], keyValues[i + 1]);
        }
        return row;
    }

    private void mockData(String setCode, JSONObject... rows) {
        Mockito.when(dataSetService.getDataSetDataPage(eq(setCode), any()))
                .thenReturn(new PageResult<>(Arrays.asList(rows), 0L));
    }

    private AjExcelSheetExpander expander(String setParam) {
        return new AjExcelSheetExpander(dataSetService, setParam == null ? null : JSON.parseObject(setParam), null);
    }

    /**
     * 展開後的單元格：key 為 "r,c"
     */
    private static Map<String, JSONObject> cells(JSONObject sheet) {
        Map<String, JSONObject> map = new LinkedHashMap<>();
        for (Object o : sheet.getJSONArray("celldata")) {
            JSONObject cell = (JSONObject) o;
            map.put(cell.getInteger("r") + "," + cell.getInteger("c"), cell);
        }
        return map;
    }

    private static String text(Map<String, JSONObject> cells, int r, int c) {
        JSONObject cell = cells.get(r + "," + c);
        assertNotNull(cell, "(" + r + "," + c + ") 應該有單元格，實際有 " + cells.keySet());
        return cell.getJSONObject("v").getString("v");
    }

    // ========== 靜態單元格 ==========

    @Test
    public void testExpand_staticOnly_keepsStyledCellsAndDropsBlank() {
        // 準備引數：兩個有值的靜態單元格，另有一個無值但有背景色的單元格和一個空白文字的單元格
        List<JSONObject> sheets = sheets(
                cell(0, 0, "標題"),
                cell(1, 0, "ABC"),
                "{\"r\":2,\"c\":0,\"v\":{\"bg\":\"#ff0000\"}}", // 沒有值但有背景色：按靜態單元格輸出（源丟棄）
                "{\"r\":3,\"c\":0,\"v\":{\"v\":\"  \"}}"); // 空白文字、沒有樣式：空白單元格，不輸出

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：輸出有值和有樣式的單元格，config.merge 被清空，不取數
        JSONObject sheet = sheets.get(0);
        Map<String, JSONObject> cells = cells(sheet);
        assertEquals(new ArrayList<>(Arrays.asList("0,0", "1,0", "2,0")), new ArrayList<>(cells.keySet()));
        assertEquals("標題", text(cells, 0, 0));
        assertEquals("ABC", text(cells, 1, 0));
        assertEquals(JSON.parseObject("{\"bg\":\"#ff0000\"}"), cells.get("2,0").getJSONObject("v"), "樣式原樣保留，不補值");
        // config.merge 先清空，再由展開過程重建：原來的 9_9 不應保留
        assertTrue(sheet.getJSONObject("config").getJSONObject("merge").isEmpty());
        Mockito.verifyNoInteractions(dataSetService);
    }

    @Test
    public void testExpand_missingConfigOrMerge_mergeAddedOnlyWhenCellsMerged() {
        // 沒有 config（源拋 NPE）：建立 config；沒有合併單元格時不加 merge，同源只清空已有的 merge
        List<JSONObject> sheets = new ArrayList<>(JSON.parseArray("[{\"celldata\":[" + cell(0, 0, "a") + "]}]")
                .toJavaList(JSONObject.class));
        // 呼叫
        expander(null).expand(sheets);
        // 斷言：沒有 config 時建立空 config，沒有合併單元格則不加 merge
        assertEquals(new JSONObject(), sheets.get(0).getJSONObject("config"));
        assertEquals(1, sheets.get(0).getJSONArray("celldata").size());

        // config 沒有 merge 但有合併單元格（源拋 NPE）：建立 merge，登記合併資訊
        sheets = new ArrayList<>(JSON.parseArray("[{\"config\":{},\"celldata\":["
                + cell(0, 0, "a", "\"mc\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":2}") + "]}]").toJavaList(JSONObject.class));
        // 呼叫
        expander(null).expand(sheets);
        // 斷言：有合併單元格時建立 merge 並登記 0_0
        assertEquals(Collections.singleton("0_0"), sheets.get(0).getJSONObject("config").getJSONObject("merge").keySet());
    }

    /**
     * 空白單元格、合併單元格的邊界，對照 AJ-Report V1.7.1 編譯產物的實際輸出：
     * 夾具 preview-blank-cells.json 含帶樣式無值、v 為空串、空白、NBSP、只有 m、v 為 null、有值與無值的合併錨點及其被覆蓋格、
     * 未配置的座標、動態單元格的空白 / NBSP / null 欄位值；第二個工作表的 config 沒有 merge。
     * 夾具按現行內部模型只帶 celldata（快照讀出的內部模型沒有二維 data），源 jar 的輸出同樣不帶 data。
     * 期望值 preview-blank-cells-source-expanded.json 由源 jar（aj-report-1.7.1.RELEASE.jar）裡的
     * ReportExcelServiceImpl.analysisReportData 展開同一夾具、同一資料得到。
     * 與源的唯一差異（類註解差異 3）：無值但有樣式的單元格、無值的合併起始格不再丟棄，按靜態單元格輸出；
     * 斷言把這些單元格單獨拿出來核對，其餘單元格與 config 仍須和源 jar 的輸出逐個一致
     */
    @Test
    public void testExpand_blankAndMergeCells_sameAsSourceJar() {
        // 準備引數：讀取夾具 preview-blank-cells.json
        List<JSONObject> sheets = new ArrayList<>(JSON.parseArray(resource("preview-blank-cells.json")).toJavaList(JSONObject.class));
        // mock 方法：資料集 sales 返回含空白、NBSP、null 的三行資料
        mockData("sales", rowOf("name", "張三", "note", "  "), rowOf("name", "\u00a0", "note", null),
                rowOf("name", "王五", "note", "超額"));

        // 呼叫：傳入 sales 的查詢引數
        expander("{\"sales\":{\"region\":\"華南\"}}").expand(sheets);

        // 斷言：無值但有樣式、無值的合併起始格按靜態輸出（源丟棄），位置隨本列擴充套件下移，樣式原樣保留；
        // (6,1) 所在的第 1 列被第 5 行的動態單元格擴充套件了 2 行，下移到 (8,1)；被覆蓋的格子仍不輸出
        JSONArray expected = JSON.parseArray(resource("preview-blank-cells-source-expanded.json"));
        JSONArray actual = JSON.parseArray(JSON.toJSONString(sheets));
        // 這些位置在源 jar 的輸出裡都沒有單元格（動態單元格空值替換出的空串不在其中）
        List<String> keptPositions = Arrays.asList("1,0", "1,1", "2,0", "8,1"); // (1,3) 是 NBSP，源已輸出
        JSONArray sheet0Cells = actual.getJSONObject(0).getJSONArray("celldata");
        Map<String, JSONObject> keptWithoutValue = new LinkedHashMap<>();
        for (Iterator<Object> it = sheet0Cells.iterator(); it.hasNext(); ) {
            JSONObject cell = (JSONObject) it.next();
            String position = cell.getInteger("r") + "," + cell.getInteger("c");
            if (keptPositions.contains(position)) {
                keptWithoutValue.put(position, cell.getJSONObject("v"));
                it.remove();
            }
        }
        assertEquals(keptPositions, new ArrayList<>(keptWithoutValue.keySet()));
        assertEquals(JSON.parseObject("{\"bg\":\"#ffe599\",\"bl\":1}"), keptWithoutValue.get("1,0"));
        assertEquals(JSON.parseObject("{\"v\":\"\",\"m\":\"\",\"bg\":\"#ff0000\"}"), keptWithoutValue.get("1,1"));
        assertEquals(JSON.parseObject("{\"bg\":\"#cccccc\",\"mc\":{\"r\":2,\"c\":0,\"rs\":2,\"cs\":2}}"), keptWithoutValue.get("2,0"));
        assertEquals(JSON.parseObject("{\"bg\":\"#eeeeee\"}"), keptWithoutValue.get("8,1"));
        // 斷言：無值的合併起始格保留合併，config.merge 多出 2_0；其餘單元格與 config 和源 jar 的輸出逐個工作表一致
        JSONObject actualMerge = actual.getJSONObject(0).getJSONObject("config").getJSONObject("merge");
        assertEquals(JSON.parseObject("{\"r\":2,\"c\":0,\"rs\":2,\"cs\":2}"), actualMerge.remove("2_0"));
        for (int i = 0; i < expected.size(); i++) {
            assertEquals(expected.getJSONObject(i), actual.getJSONObject(i), "工作表 " + i);
        }
        assertEquals(expected.size(), actual.size());
        // 斷言：資料集只取一次，且帶的是自己的查詢引數
        verify(dataSetService).getDataSetDataPage("sales", Collections.singletonMap("region", "華南"));
    }

    @Test
    public void testExpand_richTextWithoutValue_keptAsStatic() {
        // 準備引數：只有富文欄位 ct.s 的單元格（合併後換行的文字常這樣存）；只有格式 ct、沒有 s 的單元格
        List<JSONObject> sheets = sheets(
                "{\"r\":0,\"c\":0,\"v\":{\"ct\":{\"fa\":\"General\",\"t\":\"inlineStr\","
                        + "\"s\":[{\"v\":\"第一行\\r\\n\",\"fc\":\"#ff0000\"},{\"v\":\"第二行\"}]}}}",
                "{\"r\":1,\"c\":0,\"v\":{\"ct\":{\"fa\":\"General\",\"t\":\"inlineStr\",\"s\":[]}}}",
                "{\"r\":2,\"c\":0,\"v\":{\"ct\":{\"fa\":\"General\",\"t\":\"g\"}}}");

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：富文字單元格原樣輸出；空的 s、只有格式的單元格仍是空白
        Map<String, JSONObject> cells = cells(sheets.get(0));
        assertEquals(Collections.singletonList("0,0"), new ArrayList<>(cells.keySet()));
        assertEquals(2, cells.get("0,0").getJSONObject("v").getJSONObject("ct").getJSONArray("s").size());
        Mockito.verifyNoInteractions(dataSetService);
    }

    @Test
    public void testExpand_emptyMergeStart_keepsMerge_coveredCellsDoNotOverwrite() {
        // 準備引數：左上角為空、有邊框樣式的合併區域 (0,0) 2 行 2 列，三個被覆蓋的格子帶背景色；左邊的 (0,2) 有值
        List<JSONObject> sheets = sheets(
                "{\"r\":0,\"c\":0,\"v\":{\"ht\":0,\"mc\":{\"r\":0,\"c\":0,\"rs\":2,\"cs\":2}}}",
                "{\"r\":0,\"c\":1,\"v\":{\"bg\":\"#ff0000\",\"mc\":{\"r\":0,\"c\":0}}}",
                "{\"r\":1,\"c\":0,\"v\":{\"bg\":\"#ff0000\",\"mc\":{\"r\":0,\"c\":0}}}",
                "{\"r\":1,\"c\":1,\"v\":{\"bg\":\"#ff0000\",\"mc\":{\"r\":0,\"c\":0}}}",
                cell(0, 2, "右側"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：只輸出合併起始格和有值的格子；config.merge 只有完整的 0_0
        JSONObject sheet = sheets.get(0);
        assertEquals(new ArrayList<>(Arrays.asList("0,0", "0,2")), new ArrayList<>(cells(sheet).keySet()));
        assertEquals(JSON.parseObject("{\"0_0\":{\"r\":0,\"c\":0,\"rs\":2,\"cs\":2}}"),
                sheet.getJSONObject("config").getJSONObject("merge"));
    }

    @Test
    public void testExpand_coveredCellsWithHiddenValue_keepMergeStart() {
        // 準備引數：第 0、1 列第 0 行是 3 行資料的動態單元格（兩列各下移 2 行）；
        // (1,0) 起 1 行 2 列的合併區域，被覆蓋的 (1,1) 帶隱藏值、顯示文字、背景色和格式；
        // (3,0) 起 2 行 1 列的合併區域，被覆蓋的 (4,0) 帶隱藏的佔位符並勾選了自動擴充套件；(6,0) 是普通格子
        List<JSONObject> sheets = sheets(
                cell(0, 0, "#{sales.name}"),
                cell(0, 1, "#{sales.name}"),
                "{\"r\":1,\"c\":0,\"v\":{\"v\":\"合計\",\"m\":\"合計\",\"mc\":{\"r\":1,\"c\":0,\"rs\":1,\"cs\":2}}}",
                "{\"r\":1,\"c\":1,\"v\":{\"v\":\"隱藏\",\"m\":\"隱藏\",\"bg\":\"#ff0000\","
                        + "\"ct\":{\"fa\":\"General\",\"t\":\"g\"},\"mc\":{\"r\":1,\"c\":0}}}",
                "{\"r\":3,\"c\":0,\"v\":{\"v\":\"備註\",\"mc\":{\"r\":3,\"c\":0,\"rs\":2,\"cs\":1}}}",
                "{\"r\":4,\"c\":0,\"v\":{\"v\":\"#{sales.name}\",\"auto\":\"1\",\"mc\":{\"r\":3,\"c\":0}}}",
                cell(6, 0, "尾"));
        mockData("sales", rowOf("name", "a"), rowOf("name", "b"), rowOf("name", "c"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：config.merge 只有兩個起始格，rs、cs 完整，行號隨本列下移
        JSONObject sheet = sheets.get(0);
        assertEquals(JSON.parseObject("{\"3_0\":{\"r\":3,\"c\":0,\"rs\":1,\"cs\":2},\"5_0\":{\"r\":5,\"c\":0,\"rs\":2,\"cs\":1}}"),
                sheet.getJSONObject("config").getJSONObject("merge"));
        // 斷言：被覆蓋的格子原樣輸出（隱藏值、樣式、格式不變），mc 指向下移後的起始格；隱藏的佔位符不取數、不擴充套件
        Map<String, JSONObject> cells = cells(sheet);
        assertEquals(JSON.parseObject("{\"v\":\"隱藏\",\"m\":\"隱藏\",\"bg\":\"#ff0000\","
                + "\"ct\":{\"fa\":\"General\",\"t\":\"g\"},\"mc\":{\"r\":3,\"c\":0}}"), cells.get("3,1").getJSONObject("v"));
        assertEquals(JSON.parseObject("{\"v\":\"#{sales.name}\",\"auto\":\"1\",\"mc\":{\"r\":5,\"c\":0}}"),
                cells.get("6,0").getJSONObject("v"));
        assertEquals("尾", text(cells, 8, 0));
        assertEquals(Arrays.asList("0,0", "1,0", "2,0", "0,1", "1,1", "2,1", "3,0", "3,1", "5,0", "6,0", "8,0"),
                new ArrayList<>(cells.keySet()));
        verify(dataSetService).getDataSetDataPage(eq("sales"), any());
    }

    @Test
    public void testExpand_coveredCellWithHiddenValue_columnsExpandedDifferently() {
        // 準備引數：第 0、2、3 列第 0 行是 3 行資料的動態單元格（下移 2 行），第 1 列第 0 行是靜態格子（不下移）；
        // 反例：(1,0) 起 1 行 2 列的合併區域，被覆蓋的 (1,1) 帶隱藏值，兩列下移的行數不同；第 1 列的 (2,1) 是普通格子
        // 正例：(1,2) 起 1 行 2 列的合併區域，被覆蓋的 (1,3) 帶隱藏值，兩列下移的行數相同
        List<JSONObject> sheets = sheets(
                cell(0, 0, "#{sales.name}"),
                cell(0, 1, "b1"),
                cell(0, 2, "#{sales.name}"),
                cell(0, 3, "#{sales.name}"),
                "{\"r\":1,\"c\":0,\"v\":{\"v\":\"合計\",\"mc\":{\"r\":1,\"c\":0,\"rs\":1,\"cs\":2}}}",
                "{\"r\":1,\"c\":1,\"v\":{\"v\":\"隱藏B2\",\"bg\":\"#ff0000\",\"mc\":{\"r\":1,\"c\":0}}}",
                "{\"r\":1,\"c\":2,\"v\":{\"v\":\"右合計\",\"mc\":{\"r\":1,\"c\":2,\"rs\":1,\"cs\":2}}}",
                "{\"r\":1,\"c\":3,\"v\":{\"v\":\"隱藏D2\",\"ct\":{\"fa\":\"General\",\"t\":\"g\"},\"mc\":{\"r\":1,\"c\":2}}}",
                cell(2, 1, "b3"));
        mockData("sales", rowOf("name", "a"), rowOf("name", "b"), rowOf("name", "c"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：兩個起始格都下移到第 3 行，合併定義完整
        JSONObject sheet = sheets.get(0);
        assertEquals(JSON.parseObject("{\"3_0\":{\"r\":3,\"c\":0,\"rs\":1,\"cs\":2},\"3_2\":{\"r\":3,\"c\":2,\"rs\":1,\"cs\":2}}"),
                sheet.getJSONObject("config").getJSONObject("merge"));
        Map<String, JSONObject> cells = cells(sheet);
        // 斷言（反例）：兩列下移的行數不同，隱藏的 B2 不輸出（既不留在 (1,1)，也不落到 (3,1)），第 1 列的 b1、b3 原位不變
        assertFalse(cells.containsKey("1,1"));
        assertFalse(cells.containsKey("3,1"));
        assertFalse(sheet.getJSONArray("celldata").toJSONString().contains("隱藏B2"));
        assertEquals("b1", text(cells, 0, 1));
        assertEquals("b3", text(cells, 2, 1));
        // 斷言（正例）：兩列下移的行數相同，隱藏的 D2 跟著起始格下移到 (3,3)，值、格式原樣，mc 指向 (3,2)
        assertEquals(JSON.parseObject("{\"v\":\"隱藏D2\",\"ct\":{\"fa\":\"General\",\"t\":\"g\"},\"mc\":{\"r\":3,\"c\":2}}"),
                cells.get("3,3").getJSONObject("v"));
        assertEquals(Arrays.asList("0,0", "1,0", "2,0", "0,1", "0,2", "1,2", "2,2", "0,3", "1,3", "2,3", "3,0", "3,2", "3,3", "2,1"),
                new ArrayList<>(cells.keySet()));
    }

    @Test
    public void testExpand_coveredCellWithHiddenValue_verticalMerge() {
        // 準備引數（反例）：(0,0) 起 2 行 1 列的動態合併單元格（3 行資料），被覆蓋的 (1,0) 帶隱藏值；
        // (0,2) 起 2 行 1 列、勾選自動擴充套件的合併單元格（右側 (0,3) 是 3 行資料的動態單元格，擴充套件後變成 3 行），被覆蓋的 (1,2) 帶隱藏值
        // 準備引數（正例）：(0,1) 是 3 行資料的動態單元格（第 1 列下移 2 行）；(1,1) 起 2 行 1 列的靜態合併區域，被覆蓋的 (2,1) 帶隱藏值和背景色
        List<JSONObject> sheets = sheets(
                "{\"r\":0,\"c\":0,\"v\":{\"v\":\"#{sales.name}\",\"mc\":{\"r\":0,\"c\":0,\"rs\":2,\"cs\":1}}}",
                cell(0, 1, "#{sales.name}"),
                "{\"r\":0,\"c\":2,\"v\":{\"v\":\"分組\",\"auto\":\"1\",\"mc\":{\"r\":0,\"c\":2,\"rs\":2,\"cs\":1}}}",
                cell(0, 3, "#{sales.name}"),
                "{\"r\":1,\"c\":0,\"v\":{\"v\":\"隱藏A2\",\"mc\":{\"r\":0,\"c\":0}}}",
                "{\"r\":1,\"c\":1,\"v\":{\"v\":\"備註\",\"mc\":{\"r\":1,\"c\":1,\"rs\":2,\"cs\":1}}}",
                "{\"r\":1,\"c\":2,\"v\":{\"v\":\"隱藏C2\",\"mc\":{\"r\":0,\"c\":2}}}",
                "{\"r\":2,\"c\":1,\"v\":{\"v\":\"隱藏B3\",\"bg\":\"#00ff00\",\"mc\":{\"r\":1,\"c\":1}}}");
        mockData("sales", rowOf("name", "a"), rowOf("name", "b"), rowOf("name", "c"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：動態合併每行資料一個 2 行區域，自動擴充套件的區域變成 3 行，靜態合併區域下移 2 行
        JSONObject sheet = sheets.get(0);
        assertEquals(JSON.parseObject("{\"0_0\":{\"r\":0,\"c\":0,\"rs\":2,\"cs\":1},\"2_0\":{\"r\":2,\"c\":0,\"rs\":2,\"cs\":1},"
                        + "\"4_0\":{\"r\":4,\"c\":0,\"rs\":2,\"cs\":1},\"0_2\":{\"r\":0,\"c\":2,\"rs\":3,\"cs\":1},"
                        + "\"3_1\":{\"r\":3,\"c\":1,\"rs\":2,\"cs\":1}}"),
                sheet.getJSONObject("config").getJSONObject("merge"));
        // 斷言（反例）：起始格是動態、自動擴充套件的（區域形狀已變、本列已按起始格擴充套件），隱藏的 A2、C2 不輸出
        String output = sheet.getJSONArray("celldata").toJSONString();
        assertFalse(output.contains("隱藏A2"), output);
        assertFalse(output.contains("隱藏C2"), output);
        // 斷言（正例）：靜態合併的起始格下移到 (3,1)，隱藏的 B3 跟著下移到 (4,1)，值、背景色原樣，mc 指向 (3,1)
        Map<String, JSONObject> cells = cells(sheet);
        assertEquals("備註", text(cells, 3, 1));
        assertEquals(JSON.parseObject("{\"v\":\"隱藏B3\",\"bg\":\"#00ff00\",\"mc\":{\"r\":3,\"c\":1}}"),
                cells.get("4,1").getJSONObject("v"));
        assertEquals(Arrays.asList("0,0", "2,0", "4,0", "0,1", "1,1", "2,1", "0,2", "0,3", "1,3", "2,3", "3,1", "4,1"),
                new ArrayList<>(cells.keySet()));
    }

    @Test
    public void testExpand_styledCellWithoutValue_ignoresAuto() {
        // 準備引數：無值、有背景色、勾選了自動擴充套件的 (0,0)，右側是 3 行資料的動態單元格
        List<JSONObject> sheets = sheets(
                "{\"r\":0,\"c\":0,\"v\":{\"bg\":\"#ff0000\",\"auto\":\"1\"}}",
                cell(0, 1, "#{sales.name}"));
        mockData("sales", rowOf("name", "a"), rowOf("name", "b"), rowOf("name", "c"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：無值的單元格按普通靜態單元格輸出，不向下合併
        JSONObject sheet = sheets.get(0);
        Map<String, JSONObject> cells = cells(sheet);
        assertFalse(cells.get("0,0").getJSONObject("v").containsKey("mc"));
        assertTrue(sheet.getJSONObject("config").getJSONObject("merge").isEmpty());
        assertEquals("c", text(cells, 2, 1));
    }

    static String resource(String name) {
        try (java.io.InputStream in = AjExcelSheetExpanderTest.class.getResourceAsStream("/ajreport/excel/" + name)) {
            assertNotNull(in, name);
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }

    // ========== 動態單元格 ==========

    @Test
    public void testExpand_dynamicByRow_shiftsCellsBelow() {
        // 準備引數
        // 表頭在第 0 行，佔位符在第 1 行，“合計”在第 2 行
        List<JSONObject> sheets = sheets(
                cell(0, 0, "姓名"), cell(0, 1, "年齡"),
                cell(1, 0, "#{emp.name}"), cell(1, 1, "#{emp.age}"),
                cell(2, 0, "合計"));
        // mock 方法：資料集 emp 返回 3 行
        mockData("emp", rowOf("name", "張三", "age", 20), rowOf("name", "李四", "age", 30), rowOf("name", "王五", "age", 40));
        AjExcelSheetExpander expander = expander(null);

        // 呼叫
        expander.expand(sheets);

        // 斷言：動態單元格按行向下展開，下方單元格下移
        Map<String, JSONObject> cells = cells(sheets.get(0));
        // 2 個表頭 + 3 行 × 2 列 + 合計 = 9 個單元格
        assertEquals(9, cells.size());
        assertEquals("姓名", text(cells, 0, 0));
        assertEquals("張三", text(cells, 1, 0));
        assertEquals("李四", text(cells, 2, 0));
        assertEquals("王五", text(cells, 3, 0));
        assertEquals("20", text(cells, 1, 1));
        assertEquals("30", text(cells, 2, 1));
        assertEquals("40", text(cells, 3, 1));
        // 第 0 列已向下擴充套件 3 - 1 = 2 行：合計從第 2 行下移到第 4 行
        assertEquals("合計", text(cells, 4, 0));
        assertEquals("王五", text(cells, 3, 0)); // 原第 2 行的位置已被資料佔用，合計不在第 2 行
        assertNotEquals("合計", text(cells, 2, 0));
        // 展開出來的單元格 m 與 v 一致
        assertEquals("張三", cells.get("1,0").getJSONObject("v").getString("m"));
        // 同一個資料集一次展開只取一次數
        verify(dataSetService, times(1)).getDataSetDataPage(eq("emp"), any());
    }

    @Test
    public void testExpand_dynamicColumnsAreIndependent() {
        // 準備引數
        // 第 0 列展開 3 行，第 1 列的“合計”不受第 0 列影響
        List<JSONObject> sheets = sheets(cell(0, 0, "#{emp.name}"), cell(1, 1, "底部"), cell(1, 0, "尾"));
        // mock 方法
        mockData("emp", rowOf("name", "a"), rowOf("name", "b"), rowOf("name", "c"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：各列獨立展開
        Map<String, JSONObject> cells = cells(sheets.get(0));
        assertEquals("a", text(cells, 0, 0));
        assertEquals("c", text(cells, 2, 0));
        assertEquals("底部", text(cells, 1, 1)); // 第 1 列沒有擴充套件，保持第 1 行
        assertEquals("尾", text(cells, 3, 0)); // 第 0 列擴充套件了 2 行：1 -> 3
    }

    @Test
    public void testExpand_textAroundPlaceholder_isKept_onlyFirstPlaceholderReplaced() {
        // 準備引數：佔位符前後帶文字，且同一佔位符出現兩次
        List<JSONObject> sheets = sheets(cell(0, 0, "姓名：#{emp.name}！#{emp.name}"));
        // mock 方法
        mockData("emp", rowOf("name", "張三"));

        // 呼叫
        expander(null).expand(sheets);

        // 同源：String.replace 會替換同一佔位符的所有出現
        // 斷言：前後文字保留，同一佔位符的所有出現都被替換
        assertEquals("姓名：張三！張三", text(cells(sheets.get(0)), 0, 0));
    }

    @Test
    public void testExpand_nullAndBlankField_becomeEmptyString() {
        // 準備引數
        List<JSONObject> sheets = sheets(cell(0, 0, "#{emp.name}"));
        // mock 方法：三行，欄位值分別為 null、欄位不存在、空白文字
        mockData("emp", rowOf("name", null), rowOf("other", 1), rowOf("name", "  "));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：三行都展開成空字串
        Map<String, JSONObject> cells = cells(sheets.get(0));
        assertEquals(3, cells.size());
        assertEquals("", text(cells, 0, 0));
        assertEquals("", text(cells, 1, 0));
        assertEquals("", text(cells, 2, 0));
    }

    @Test
    public void testExpand_emptyDataset_cellVanishesAndNothingShifts() {
        // 準備引數
        List<JSONObject> sheets = sheets(cell(0, 0, "#{emp.name}"), cell(1, 0, "下面"));
        // mock 方法：資料集返回空列表
        mockData("emp");

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：動態單元格消失，下方單元格不下移
        Map<String, JSONObject> cells = cells(sheets.get(0));
        assertEquals(1, cells.size());
        assertEquals("下面", text(cells, 1, 0)); // 同源：資料集為空時，下方單元格不下移
    }

    @Test
    public void testExpand_invalidPlaceholder_keptAsStaticTextWithoutFetch() {
        // 沒有 "."、欄位為空，都不是合法佔位符：原樣輸出，不取數
        List<JSONObject> sheets = sheets(cell(0, 0, "#{abc}"), cell(1, 0, "#{emp.}"), cell(2, 0, "}#{emp.name}"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：非法佔位符原樣輸出，不取數
        Map<String, JSONObject> cells = cells(sheets.get(0));
        assertEquals("#{abc}", text(cells, 0, 0));
        assertEquals("#{emp.}", text(cells, 1, 0));
        assertEquals("}#{emp.name}", text(cells, 2, 0));
        Mockito.verifyNoInteractions(dataSetService);
    }

    // ========== 合併單元格 ==========

    @Test
    public void testExpand_staticMerge_positionAndMergeConfigFollowTheColumn() {
        // (0,0) 動態展開 2 行；(1,1) 無關；(2,0) 靜態合併 2 行 1 列
        // 準備引數
        List<JSONObject> sheets = sheets(
                cell(0, 0, "#{emp.name}"),
                cell(2, 0, "合併", "\"mc\":{\"r\":2,\"c\":0,\"rs\":2,\"cs\":1}"));
        // mock 方法
        mockData("emp", rowOf("name", "a"), rowOf("name", "b"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：靜態合併單元格隨所在列下移，mc 與 config.merge 同步
        JSONObject sheet = sheets.get(0);
        Map<String, JSONObject> cells = cells(sheet);
        // 第 0 列擴充套件 2 - 1 = 1 行：合併單元格從第 2 行下移到第 3 行，mc.r 同步
        JSONObject merged = cells.get("3,0");
        assertNotNull(merged);
        assertEquals(3, merged.getJSONObject("v").getJSONObject("mc").getIntValue("r"));
        assertEquals(2, merged.getJSONObject("v").getJSONObject("mc").getIntValue("rs"));
        JSONObject mergeConfig = sheet.getJSONObject("config").getJSONObject("merge");
        assertEquals(new HashSet<>(Collections.singletonList("3_0")), mergeConfig.keySet());
        assertEquals(2, mergeConfig.getJSONObject("3_0").getIntValue("rs"));
    }

    @Test
    public void testExpand_dynamicMerge_eachRowOccupiesRsRows_sameQuirkAsSource() {
        // (1,0) 動態合併單元格，佔 2 行；資料 2 行；(3,0) 在其下方
        // 準備引數
        List<JSONObject> sheets = sheets(
                cell(1, 0, "#{emp.name}", "\"mc\":{\"r\":1,\"c\":0,\"rs\":2,\"cs\":1}"),
                cell(3, 0, "結尾"));
        // mock 方法
        mockData("emp", rowOf("name", "a"), rowOf("name", "b"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：動態合併單元格每行佔 rs 行，與源的行為一致
        JSONObject sheet = sheets.get(0);
        Map<String, JSONObject> cells = cells(sheet);
        // 第 j 行資料的位置是 cnt + r + rs * j：1、3
        assertEquals("a", text(cells, 1, 0));
        assertEquals("b", text(cells, 3, 0));
        assertEquals(1, cells.get("1,0").getJSONObject("v").getJSONObject("mc").getIntValue("r"));
        assertEquals(3, cells.get("3,0").getJSONObject("v").getJSONObject("mc").getIntValue("r"));
        assertEquals(new HashSet<>(Arrays.asList("1_0", "3_0")), sheet.getJSONObject("config").getJSONObject("merge").keySet());
        // 同源：列擴充套件行數記為 cnt + rs * 行數 - 1 = 3（嚴格應是 rs * 行數 - rs = 2），所以結尾從 3 下移到 6
        assertEquals("結尾", text(cells, 6, 0));
    }

    @Test
    public void testExpand_staticAuto_mergesDownByRightDynamicRows() {
        // 部門列 (1,0) 是靜態擴充套件（auto=1），右側 (1,1) 是動態單元格，資料 3 行
        // 準備引數
        List<JSONObject> sheets = sheets(
                cell(1, 0, "研發部", "\"auto\":\"1\""),
                cell(1, 1, "#{emp.name}"),
                cell(2, 0, "尾巴"));
        // mock 方法
        mockData("emp", rowOf("name", "a"), rowOf("name", "b"), rowOf("name", "c"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：靜態擴充套件單元格按右側動態行數向下合併
        JSONObject sheet = sheets.get(0);
        Map<String, JSONObject> cells = cells(sheet);
        // 右側動態單元格 3 行 -> 靜態單元格變為向下合併 3 行 1 列
        JSONObject dept = cells.get("1,0");
        assertEquals("研發部", dept.getJSONObject("v").getString("v"));
        JSONObject mc = dept.getJSONObject("v").getJSONObject("mc");
        assertEquals(3, mc.getIntValue("rs"));
        assertEquals(1, mc.getIntValue("cs"));
        assertEquals(1, mc.getIntValue("r"));
        assertEquals(0, mc.getIntValue("c"));
        assertEquals(new HashSet<>(Collections.singletonList("1_0")), sheet.getJSONObject("config").getJSONObject("merge").keySet());
        // 右側 3 個值
        assertEquals("a", text(cells, 1, 1));
        assertEquals("b", text(cells, 2, 1));
        assertEquals("c", text(cells, 3, 1));
        // 第 0 列擴充套件 3 - 1 = 2 行：原來第 2 行的單元格下移到第 4 行
        assertEquals("尾巴", text(cells, 4, 0));
    }

    @Test
    public void testExpand_staticAuto_singleRightRow_staysUnmerged() {
        // 準備引數
        List<JSONObject> sheets = sheets(cell(1, 0, "研發部", "\"auto\":\"1\""), cell(1, 1, "#{emp.name}"));
        // mock 方法
        mockData("emp", rowOf("name", "only"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：右側只有 1 行時不合並，config.merge 為空
        JSONObject dept = cells(sheets.get(0)).get("1,0");
        assertFalse(dept.getJSONObject("v").containsKey("mc"), "右側只有 1 行時不合並");
        assertTrue(sheets.get(0).getJSONObject("config").getJSONObject("merge").isEmpty());
    }

    @Test
    public void testExpand_staticMergeAuto_rsReplacedByRightRows() {
        // (1,0) 靜態合併擴充套件，原本合併 2 行；右側 (1,1) 動態 3 行，(2,1) 靜態
        // rows = 3（動態，size>1 取 size）+ 1（靜態）= 4
        // 準備引數
        List<JSONObject> sheets = sheets(
                cell(1, 0, "組", "\"auto\":\"1\",\"mc\":{\"r\":1,\"c\":0,\"rs\":2,\"cs\":1}"),
                cell(1, 1, "#{emp.name}"),
                cell(2, 1, "靜態"),
                cell(3, 0, "尾"));
        // mock 方法
        mockData("emp", rowOf("name", "a"), rowOf("name", "b"), rowOf("name", "c"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：合併行數被右側行數取代，下方單元格按擴充套件行數下移
        JSONObject sheet = sheets.get(0);
        Map<String, JSONObject> cells = cells(sheet);
        JSONObject group = cells.get("1,0");
        assertEquals(4, group.getJSONObject("v").getJSONObject("mc").getIntValue("rs"));
        assertEquals(4, sheet.getJSONObject("config").getJSONObject("merge").getJSONObject("1_0").getIntValue("rs"));
        // 第 0 列擴充套件 cnt + rows - 原 rs = 4 - 2 = 2 行：尾從 3 下移到 5
        assertEquals("尾", text(cells, 5, 0));
        // 第 1 列：動態 3 行佔 1..3，擴充套件 2 行，原第 2 行的靜態單元格下移到第 4 行
        assertEquals("c", text(cells, 3, 1));
        assertEquals("靜態", text(cells, 4, 1));
    }

    @Test
    public void testExpand_horizontalMergedDynamic_coveredColumnsShiftWithIt() {
        // 準備引數：表一兩層表頭，資料行的姓名 (2,0) 橫向合併 2 列（合併列），(2,2) 是成績；
        // 表二（第二表頭）在第 4 行，A、B、C 三列各一個表頭，第 5 行是資料和引用表一成績的合計
        List<JSONObject> sheets = sheets(
                cell(0, 0, "學生", "\"mc\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":2}"), cell(0, 2, "成績"),
                cell(1, 0, "姓名", "\"mc\":{\"r\":1,\"c\":0,\"rs\":1,\"cs\":2}"), cell(1, 2, "分數"),
                cell(2, 0, "#{s.name}", "\"mc\":{\"r\":2,\"c\":0,\"rs\":1,\"cs\":2}"),
                "{\"r\":2,\"c\":1,\"v\":{\"mc\":{\"r\":2,\"c\":0}}}",
                cell(2, 2, "#{s.score}"),
                cell(4, 0, "班級"), cell(4, 1, "說明"), cell(4, 2, "人數"),
                cell(5, 1, "備註"), cell(5, 2, "=SUM(B3:C3)", "\"f\":\"=SUM(B3:C3)\""));
        // mock 方法：3 行資料
        mockData("s", rowOf("name", "a", "score", 10), rowOf("name", "b", "score", 20), rowOf("name", "c", "score", 30));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：每行資料橫向合併 2 列
        JSONObject sheet = sheets.get(0);
        Map<String, JSONObject> cells = cells(sheet);
        assertEquals(new HashSet<>(Arrays.asList("0_0", "1_0", "2_0", "3_0", "4_0")),
                sheet.getJSONObject("config").getJSONObject("merge").keySet());
        assertEquals("c", text(cells, 4, 0));
        // 斷言：被合併覆蓋的第 1 列與第 0、2 列同樣下移 2 行，第二表頭仍在同一行（源只下移第 0 列，「說明」留在第 4 行被遮住）
        assertEquals("班級", text(cells, 6, 0));
        assertEquals("說明", text(cells, 6, 1));
        assertEquals("人數", text(cells, 6, 2));
        assertEquals("備註", text(cells, 7, 1));
        assertFalse(cells.containsKey("4,1"), "第 4 行第 1 列在合併區域裡，不應有單元格");
        // 斷言：引用第 1 列的公式區域同樣按擴充套件改寫
        assertEquals("=SUM(B3:C5)", cells.get("7,2").getJSONObject("v").getString("f"));
    }

    // ========== 資料集與查詢引數 ==========

    @Test
    public void testExpand_twoDataSets_withQueryParams() {
        // 準備引數
        List<JSONObject> sheets = sheets(cell(0, 0, "#{a.x}"), cell(0, 1, "#{b.y}"));
        // mock 方法
        mockData("a", rowOf("x", "a1"), rowOf("x", "a2"));
        mockData("b", rowOf("y", "b1"));
        // 準備引數：為 a、b 配置各自的查詢引數，另有未用到的 c
        AjExcelSheetExpander expander = expander("{\"a\":{\"year\":\"2024\"},\"b\":{\"dept\":\"R&D\"},\"c\":{\"unused\":1}}");

        // 呼叫
        expander.expand(sheets);

        // 斷言：兩個資料集各自展開
        Map<String, JSONObject> cells = cells(sheets.get(0));
        assertEquals("a1", text(cells, 0, 0));
        assertEquals("a2", text(cells, 1, 0));
        assertEquals("b1", text(cells, 0, 1));
        assertEquals(3, cells.size());
        // 每個資料集只拿到自己的查詢引數
        verify(dataSetService).getDataSetDataPage("a", Collections.singletonMap("year", "2024"));
        verify(dataSetService).getDataSetDataPage("b", Collections.singletonMap("dept", "R&D"));
        verify(dataSetService, never()).getDataSetDataPage(eq("c"), any());
    }

    @Test
    public void testExpand_withoutSetParam_contextDataIsNull_withParamButNoEntry_isEmptyMap() {
        // 準備引數：沒有查詢引數
        List<JSONObject> sheets = sheets(cell(0, 0, "#{a.x}"));
        // mock 方法
        mockData("a", rowOf("x", "1"));
        // 呼叫
        expander(null).expand(sheets);
        // 斷言：沒有查詢引數時，取數引數為 null
        verify(dataSetService).getDataSetDataPage("a", null);

        Mockito.clearInvocations(dataSetService);
        // 準備引數：配置了查詢引數，但沒有資料集 a 的條目
        sheets = sheets(cell(0, 0, "#{a.x}"));
        // 呼叫
        expander("{\"other\":{\"k\":\"v\"}}").expand(sheets);
        // 斷言：取數引數為空 Map
        verify(dataSetService).getDataSetDataPage("a", new HashMap<>());
    }

    @Test
    public void testExpand_setCodeFilter_deniedSetIsNotFetchedAndKeptAsText() {
        // 準備引數
        List<JSONObject> sheets = sheets(cell(0, 0, "#{a.x}"), cell(0, 1, "#{secret.y}"));
        // mock 方法
        mockData("a", rowOf("x", "ok"));
        // 準備引數：資料集過濾器只放行 a
        AjExcelSheetExpander expander = new AjExcelSheetExpander(dataSetService, null, "a"::equals);

        // 呼叫
        expander.expand(sheets);

        // 斷言：被拒絕的資料集不取數，佔位符保留為文字
        Map<String, JSONObject> cells = cells(sheets.get(0));
        assertEquals("ok", text(cells, 0, 0));
        assertEquals("#{secret.y}", text(cells, 0, 1));
        verify(dataSetService, never()).getDataSetDataPage(eq("secret"), any());
    }

    @Test
    public void testExpand_mergedResultSerializesWithoutRefs() {
        // 合併資訊與單元格共用同一個 mc 物件，序列化時不能出現 $ref
        // 準備引數
        List<JSONObject> sheets = sheets(
                cell(1, 0, "研發部", "\"auto\":\"1\""),
                cell(1, 1, "#{emp.name}"));
        // mock 方法
        mockData("emp", rowOf("name", "a"), rowOf("name", "b"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：序列化結果沒有 $ref，重新解析後合併資訊正確
        String json = JSON.toJSONString(sheets);
        assertFalse(json.contains("$ref"), json);
        JSONArray reparsed = JSON.parseArray(json);
        assertEquals(2, reparsed.getJSONObject(0).getJSONObject("config").getJSONObject("merge").getJSONObject("1_0").getIntValue("rs"));
    }

    // ========== 上游跟進：欄位名帶點號、數值型別、公式引用 ==========

    @Test
    public void testExpand_fieldLabelWithDots_splitAtFirstDot() {
        // 準備引數：欄位名本身帶點號（未起別名的表字首、函式表示式），以及普通別名、帶字首文字的佔位符（上游跟進 UP-05）
        List<JSONObject> sheets = sheets(
                cell(0, 0, "#{s.t.name}"),
                cell(0, 1, "#{s.FROM_UNIXTIME(t.c/1000)}"),
                cell(0, 2, "#{s.alias_name}"),
                cell(0, 3, "時間：#{s.FROM_UNIXTIME(t.c/1000)}"));
        // mock 方法
        mockData("s", rowOf("t.name", "張三", "FROM_UNIXTIME(t.c/1000)", "2024-01-02 03:04:05", "alias_name", "別名"));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：只按第一個點號切出資料集編碼，其後整段是欄位名；同一資料集只取一次
        Map<String, JSONObject> cells = cells(sheets.get(0));
        assertEquals("張三", text(cells, 0, 0));
        assertEquals("2024-01-02 03:04:05", text(cells, 0, 1));
        assertEquals("別名", text(cells, 0, 2));
        assertEquals("時間：2024-01-02 03:04:05", text(cells, 0, 3));
        verify(dataSetService, times(1)).getDataSetDataPage(eq("s"), any());
    }

    @Test
    public void testExpand_numericFields_writtenAsNumbersAndTextKept() {
        // 準備引數：同一組欄位放在不同格式的單元格里（上游跟進 UP-30）
        List<JSONObject> sheets = sheets(
                cell(0, 0, "#{s.amount}"), // 沒有格式：數值，常規顯示
                cell(0, 1, "#{s.amount}", "\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"}"), // 數值格式：按格式顯示
                cell(0, 2, "#{s.code}"), // 前導零的文字：保持文字
                cell(0, 3, "#{s.amount}", "\"ct\":{\"fa\":\"@\",\"t\":\"s\"}"), // 文字格式：保持文字
                cell(0, 4, "金額#{s.amount}"), // 帶前字尾：文字
                cell(0, 5, "#{s.text}", "\"ct\":{\"fa\":\"0.0\",\"t\":\"n\"}"), // 數值格式下的數字文字：數值
                cell(0, 6, "#{s.big}")); // 超過 15 位有效數字：文字
        // mock 方法
        mockData("s",
                rowOf("amount", new BigDecimal("1234.5"), "code", "007", "text", "12", "big", new BigDecimal("1234567890123456.7")),
                rowOf("amount", 2000, "code", null, "text", "x", "big", 1L));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：第一行
        Map<String, JSONObject> cells = cells(sheets.get(0));
        JSONObject number = cells.get("0,0").getJSONObject("v");
        assertEquals(1234.5, ((Number) number.get("v")).doubleValue());
        assertEquals("1234.5", number.getString("m"));
        assertEquals("n", number.getJSONObject("ct").getString("t"));
        assertEquals("General", number.getJSONObject("ct").getString("fa"));
        assertEquals("1,234.50", cells.get("0,1").getJSONObject("v").getString("m"));
        assertEquals("#,##0.00", cells.get("0,1").getJSONObject("v").getJSONObject("ct").getString("fa"));
        assertEquals("007", cells.get("0,2").getJSONObject("v").get("v"));
        assertNull(cells.get("0,2").getJSONObject("v").get("ct"));
        assertEquals("1234.5", cells.get("0,3").getJSONObject("v").get("v"));
        assertEquals("s", cells.get("0,3").getJSONObject("v").getJSONObject("ct").getString("t"));
        assertEquals("金額1234.5", cells.get("0,4").getJSONObject("v").get("v"));
        assertEquals(12L, cells.get("0,5").getJSONObject("v").get("v"));
        assertEquals("12.0", cells.get("0,5").getJSONObject("v").getString("m"));
        assertEquals("1234567890123456.7", cells.get("0,6").getJSONObject("v").get("v"));
        // 斷言：第二行，整數存成整數；數值格式下的非數字文字、空值仍是文字
        assertEquals(2000L, cells.get("1,0").getJSONObject("v").get("v"));
        assertEquals("2000", cells.get("1,0").getJSONObject("v").getString("m"));
        assertEquals("", cells.get("1,2").getJSONObject("v").get("v"));
        assertEquals("x", cells.get("1,5").getJSONObject("v").get("v"));
        assertEquals(1L, cells.get("1,6").getJSONObject("v").get("v"));
    }

    @Test
    public void testExpand_largeIntegersAsDouble_highPrecisionKeptAsText() {
        // 準備引數：同一個金額佔位符（數值格式）展開多行；另一列是文字格式（上游跟進 UP-30）
        List<JSONObject> sheets = sheets(cell(0, 0, "#{s.amount}", "\"ct\":{\"fa\":\"General\",\"t\":\"n\"}"),
                cell(0, 1, "#{s.amount}", "\"ct\":{\"fa\":\"@\",\"t\":\"s\"}"));
        // mock 方法：DECIMAL(20) 的 ±10^19（BigDecimal、BigInteger 兩種 JDBC 型別）、真正超過 15 位有效數字的數、
        // double 溢位與下溢、Infinity、15 位整數、小數
        mockData("s",
                rowOf("amount", new BigDecimal("10000000000000000000")),
                rowOf("amount", new java.math.BigInteger("-10000000000000000000")),
                rowOf("amount", new BigDecimal("10000000000000000001")),
                rowOf("amount", new BigDecimal("1E+400")),
                rowOf("amount", new BigDecimal("1E-400")),
                rowOf("amount", Double.POSITIVE_INFINITY),
                rowOf("amount", new BigDecimal("999999999999999")),
                rowOf("amount", new BigDecimal("-0.000001")));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：±10^19 超出 long 但 Excel 能準確表示，存成 double 數值，不溢位成負數
        Map<String, JSONObject> cells = cells(sheets.get(0));
        JSONObject positive = cells.get("0,0").getJSONObject("v");
        assertEquals(1e19, positive.get("v"));
        assertEquals("10000000000000000000", positive.getString("m")); // 常規格式顯示完整數字（POI NumberToTextConverter）
        assertEquals("n", positive.getJSONObject("ct").getString("t"));
        assertEquals(-1e19, cells.get("1,0").getJSONObject("v").get("v"));
        // 斷言：真正超過 15 位有效數字、double 溢位或下溢、Infinity 的保持原值文字
        assertEquals("10000000000000000001", cells.get("2,0").getJSONObject("v").get("v"));
        assertTrue(cells.get("3,0").getJSONObject("v").get("v") instanceof String);
        assertTrue(cells.get("4,0").getJSONObject("v").get("v") instanceof String);
        assertEquals("Infinity", cells.get("5,0").getJSONObject("v").get("v"));
        // 斷言：15 位整數仍是整數，小數仍是數值
        assertEquals(999999999999999L, cells.get("6,0").getJSONObject("v").get("v"));
        assertEquals(-0.000001, ((Number) cells.get("7,0").getJSONObject("v").get("v")).doubleValue());
        // 斷言：文字格式的列不變，仍為原值文字
        assertEquals("10000000000000000000", cells.get("0,1").getJSONObject("v").get("v"));
        assertEquals("s", cells.get("0,1").getJSONObject("v").getJSONObject("ct").getString("t"));
    }

    /**
     * 公式引用隨展開改寫的範本：A2 展開；A3 合計、A4 引用合計、B1 引用上方、B2 引用展開格本身、C3 跨兩列的區域；第二個工作表跨表引用
     */
    private static List<JSONObject> formulaSheets() {
        String sheet1 = "{\"name\":\"明細\",\"config\":{},\"calcChain\":[{\"r\":2,\"c\":0,\"index\":0},{\"r\":3,\"c\":0,\"index\":0},"
                + "{\"r\":0,\"c\":1,\"index\":0},{\"r\":2,\"c\":2,\"index\":0}],\"celldata\":["
                + cell(0, 0, "金額") + "," + cell(1, 0, "#{s.amount}") + ","
                + "{\"r\":2,\"c\":0,\"v\":{\"v\":0,\"f\":\"=SUM(A2:A2)\"}},"
                + "{\"r\":3,\"c\":0,\"v\":{\"v\":0,\"f\":\"=A3*2\"}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"金額\",\"f\":\"=A1\"}},"
                + "{\"r\":1,\"c\":1,\"v\":{\"v\":0,\"f\":\"=A2\"}},"
                + "{\"r\":2,\"c\":2,\"v\":{\"v\":0,\"f\":\"=SUM(A2:B2)\"}},"
                + "{\"r\":3,\"c\":2,\"v\":{\"v\":0,\"f\":\"=SUM(A3\"}}]}";
        String sheet2 = "{\"name\":\"彙總\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":0,\"f\":\"=SUM(明細!A2:A2)\"}},"
                + "{\"r\":1,\"c\":0,\"v\":{\"v\":0,\"f\":\"=明細!A3+A1\"}}]}";
        return new ArrayList<>(JSON.parseArray("[" + sheet1 + "," + sheet2 + "]").toJavaList(JSONObject.class));
    }

    private static String formula(Map<String, JSONObject> cells, int r, int c) {
        JSONObject cell = cells.get(r + "," + c);
        assertNotNull(cell, "(" + r + "," + c + ") 應該有單元格，實際有 " + cells.keySet());
        return cell.getJSONObject("v").getString("f");
    }

    @Test
    public void testExpand_formulaReferencesFollowExpandedRows() {
        // 準備引數：A2 展開 3 行（上游跟進 UP-30）
        List<JSONObject> sheets = formulaSheets();
        // mock 方法
        mockData("s", rowOf("amount", 10), rowOf("amount", 20), rowOf("amount", 30));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：展開的數值
        Map<String, JSONObject> cells = cells(sheets.get(0));
        assertEquals(30L, cells.get("3,0").getJSONObject("v").get("v"));
        // 斷言：下方的公式單元格下移 2 行；合計區間延伸到展開後的最後一行，引用合計的公式跟著下移
        assertEquals("=SUM(A2:A4)", formula(cells, 4, 0));
        assertEquals("=A5*2", formula(cells, 5, 0));
        // 斷言：引用上方單元格、引用展開格本身（第一行）的公式不變
        assertEquals("=A1", formula(cells, 0, 1));
        assertEquals("=A2", formula(cells, 1, 1));
        // 斷言：跨兩列的區域取最晚的結束行；無法解析的公式原樣保留
        assertEquals("=SUM(A2:B4)", formula(cells, 2, 2));
        assertEquals("=SUM(A3", formula(cells, 3, 2));
        // 斷言：跨工作表引用按被引用工作表的擴充套件改寫，本表引用不變
        Map<String, JSONObject> summary = cells(sheets.get(1));
        assertEquals("=SUM(明細!A2:A4)", formula(summary, 0, 0));
        assertEquals("=明細!A5+A1", formula(summary, 1, 0));
        // 斷言：計算鏈的行號同公式單元格的新位置
        JSONArray calcChain = sheets.get(0).getJSONArray("calcChain");
        assertEquals(Arrays.asList(4, 5, 0, 2), calcChain.stream().map(o -> ((JSONObject) o).getInteger("r"))
                .collect(java.util.stream.Collectors.toList()));
    }

    @Test
    public void testExpand_formulaReferences_noRowsOrSingleRow_unchanged() {
        // 準備引數、mock 方法：資料集 0 行（展開格消失、下方不上移）
        List<JSONObject> empty = formulaSheets();
        mockData("s");
        expander(null).expand(empty);
        // 斷言：沒有擴充套件，公式與位置都不變
        Map<String, JSONObject> cells = cells(empty.get(0));
        assertEquals("=SUM(A2:A2)", formula(cells, 2, 0));
        assertEquals("=A3*2", formula(cells, 3, 0));
        assertEquals("=SUM(明細!A2:A2)", formula(cells(empty.get(1)), 0, 0));

        // 準備引數、mock 方法：資料集 1 行
        List<JSONObject> single = formulaSheets();
        mockData("s", rowOf("amount", 10));
        expander(null).expand(single);
        // 斷言：1 行不擴充套件，公式與位置都不變
        cells = cells(single.get(0));
        assertEquals("=SUM(A2:A2)", formula(cells, 2, 0));
        assertEquals("=A3*2", formula(cells, 3, 0));
    }

    @Test
    public void testExpand_formulaReferences_mergedDynamicAndAutoCells() {
        // 準備引數：A2 是縱向合併 2 行的動態單元格；B2 是自動擴充套件的靜態格，右側 C2 動態；A6 合計 A2:A3，C6 合計 C2
        List<JSONObject> sheets = sheets(
                cell(1, 0, "#{s.v}", "\"mc\":{\"r\":1,\"c\":0,\"rs\":2,\"cs\":1}"),
                "{\"r\":2,\"c\":0,\"v\":{\"mc\":{\"r\":1,\"c\":0}}}",
                cell(1, 1, "分組", "\"auto\":\"1\""),
                cell(1, 2, "#{s.v}"),
                "{\"r\":5,\"c\":0,\"v\":{\"v\":0,\"f\":\"=SUM(A2:A3)\"}}",
                "{\"r\":5,\"c\":2,\"v\":{\"v\":0,\"f\":\"=SUM(C2:C2)\"}}");
        // mock 方法
        mockData("s", rowOf("v", 1), rowOf("v", 2));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：合併的動態格每行佔 2 行，A 列擴充套件 2 * 2 - 1 = 3 行（同源）；合計跟著下移，區間到展開後實際佔到的最後一行（A5，
        // 第二行資料的合併 A4:A5），引用的 A3 在範本合併範圍內，同樣取實際的最後一行
        Map<String, JSONObject> cells = cells(sheets.get(0));
        assertEquals(2L, cells.get("3,0").getJSONObject("v").get("v"));
        assertEquals("=SUM(A2:A5)", formula(cells, 8, 0));
        // 斷言：C 列擴充套件 1 行
        assertEquals("=SUM(C2:C3)", formula(cells, 6, 2));
    }

    /**
     * 展開後 A 列的公式單元格（按行號）：同一位置可能有合併留下的空格子，只取帶公式的
     */
    private static String formulaInColumn(JSONObject sheet, int r, int c) {
        for (Object o : sheet.getJSONArray("celldata")) {
            JSONObject cell = (JSONObject) o;
            if (cell.getIntValue("r") == r && cell.getIntValue("c") == c && cell.getJSONObject("v").get("f") != null) {
                return cell.getJSONObject("v").getString("f");
            }
        }
        return fail("(" + r + "," + c + ") 應該有公式單元格");
    }

    @Test
    public void testExpand_formulaReferences_sheetNameCaseAndDuplicateNames() {
        // 準備引數：Data 表 A2 展開；Summary 表用小寫的 data! 跨表引用；兩個沒有名稱（預設名）的工作表各自展開不同行數（上游跟進 UP-30）
        String data = "{\"name\":\"Data\",\"celldata\":[" + cell(1, 0, "#{s.v}") + "]}";
        String summary = "{\"name\":\"Summary\",\"celldata\":[{\"r\":0,\"c\":0,\"v\":{\"v\":0,\"f\":\"=SUM(data!A2:A2)\"}}]}";
        String unnamed1 = "{\"celldata\":[" + cell(1, 0, "#{s.v}") + ",{\"r\":2,\"c\":0,\"v\":{\"v\":0,\"f\":\"=SUM(A2:A2)\"}}]}";
        String unnamed2 = "{\"celldata\":[" + cell(1, 0, "#{t.v}") + ",{\"r\":2,\"c\":0,\"v\":{\"v\":0,\"f\":\"=SUM(A2:A2)\"}}]}";
        List<JSONObject> sheets = new ArrayList<>(JSON.parseArray("[" + data + "," + summary + "," + unnamed1 + "," + unnamed2 + "]")
                .toJavaList(JSONObject.class));
        // mock 方法：s 3 行、t 2 行
        mockData("s", rowOf("v", 1), rowOf("v", 2), rowOf("v", 3));
        mockData("t", rowOf("v", 1), rowOf("v", 2));

        // 呼叫
        expander(null).expand(sheets);

        // 斷言：跨表引用的表名大小寫不同也按 Data 的擴充套件改寫，表名原樣保留
        assertEquals("=SUM(data!A2:A4)", formula(cells(sheets.get(1)), 0, 0));
        // 斷言：兩個預設名工作表各按自己的擴充套件改寫，互不覆蓋
        assertEquals("=SUM(A2:A4)", formula(cells(sheets.get(2)), 4, 0));
        assertEquals("=SUM(A2:A3)", formula(cells(sheets.get(3)), 3, 0));
    }

    @Test
    public void testExpand_formulaReferences_staticAutoMergeShrinkAndGrow() {
        // 準備引數：A2 是自動擴充套件的靜態合併格（範本佔 A2:A4），右側 B2 動態；A5 引用合併起始格與整個合併範圍
        String merged = cell(1, 0, "分組", "\"auto\":\"1\",\"mc\":{\"r\":1,\"c\":0,\"rs\":3,\"cs\":1}");
        String covered1 = "{\"r\":2,\"c\":0,\"v\":{\"mc\":{\"r\":1,\"c\":0}}}";
        String covered2 = "{\"r\":3,\"c\":0,\"v\":{\"mc\":{\"r\":1,\"c\":0}}}";
        String formulas = "{\"r\":4,\"c\":0,\"v\":{\"v\":0,\"f\":\"=COUNTA(A2:A2)+COUNTA(A2:A4)\"}}";
        // mock 方法：B2 只有 1 行，合併縮短為 1 行（A 列上移 2 行）
        List<JSONObject> shrink = sheets(merged, covered1, covered2, cell(1, 1, "#{s.v}"), formulas);
        mockData("s", rowOf("v", 1));
        expander(null).expand(shrink);
        // 斷言：合計上移到第 3 行；引用合併範圍的都落在實際的 A2，沒有負的、倒序的行號
        assertEquals("=COUNTA(A2:A2)+COUNTA(A2:A2)", formulaInColumn(shrink.get(0), 2, 0));

        // mock 方法：B2 有 5 行，合併變長為 5 行（A 列下移 2 行）
        List<JSONObject> grow = sheets(merged, covered1, covered2, cell(1, 1, "#{s.v}"), formulas);
        mockData("s", rowOf("v", 1), rowOf("v", 2), rowOf("v", 3), rowOf("v", 4), rowOf("v", 5));
        expander(null).expand(grow);
        // 斷言：合計下移到第 7 行；引用合併起始格的區間也延伸到實際的最後一行 A6
        assertEquals("=COUNTA(A2:A6)+COUNTA(A2:A6)", formulaInColumn(grow.get(0), 6, 0));
    }

    // ========== 上游跟進：展開超過工作表行數 ==========

    @Test
    public void testExpand_rowCount_coversExpandedMergesAndKeepsLargerTemplate() {
        // 準備引數：A1 動態、每行資料合併 2 行；範本行數 10，另有不帶 row 的同樣範本
        String dynamicMerge = cell(0, 0, "#{s.v}", "\"mc\":{\"r\":0,\"c\":0,\"rs\":2,\"cs\":1}");
        // mock 方法：s 有 100 行，A 列佔到第 200 行（末行資料合併在 A199:A200，最後一個單元格在第 199 行）
        JSONObject[] rows = new JSONObject[100];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = rowOf("v", i);
        }
        mockData("s", rows);

        // 呼叫：範本行數 10，小於展開後佔到的行數
        List<JSONObject> small = sheets(dynamicMerge);
        small.get(0).put("row", 10);
        expander(null).expand(small);
        // 斷言：行數擴到末行合併的最後一行，不只到最後一個單元格
        assertEquals(198, small.get(0).getJSONArray("celldata").getJSONObject(99).getIntValue("r"));
        assertEquals(200, small.get(0).getIntValue("row"));

        // 呼叫：範本行數 1000，大於展開後佔到的行數
        List<JSONObject> large = sheets(dynamicMerge);
        large.get(0).put("row", 1000);
        expander(null).expand(large);
        // 斷言：保持範本的行數，留出的空白行照常顯示
        assertEquals(1000, large.get(0).getIntValue("row"));

        // 呼叫：沒有 row，按 Luckysheet 預設的 84 行比較
        List<JSONObject> missing = sheets(dynamicMerge);
        expander(null).expand(missing);
        // 斷言：超過預設行數時寫入
        assertEquals(200, missing.get(0).getIntValue("row"));

        // 呼叫：沒有 row、展開後不超過預設行數
        List<JSONObject> fits = sheets(cell(0, 0, "a"), cell(83, 0, "b"));
        expander(null).expand(fits);
        // 斷言：不寫入 row，同源
        assertFalse(fits.get(0).containsKey("row"));
    }

    // ========== 上游 I9AKF7：延遲生成，與流式寫出的結果同逐格展開、記憶體寫出 ==========

    /**
     * 延遲生成、流式寫出用的純表格範本：兩層帶樣式的表頭（合併、邊框、行高、列寬）、數值 / 文字 / 日期格式 / 前字尾的動態列、
     * 靜態自動擴充套件列、縱向合併的動態列（不延遲）、表格下方的靜態單元格與第二個資料集的表格
     */
    private static List<JSONObject> deferTemplate() {
        String json = "[{\"name\":\"明細\",\"status\":1,\"row\":40,\"config\":{"
                + "\"columnlen\":{\"0\":120,\"1\":90,\"3\":140},\"rowlen\":{\"0\":32,\"2\":24,\"12\":28},"
                + "\"borderInfo\":["
                + "{\"rangeType\":\"range\",\"borderType\":\"border-all\",\"style\":1,\"color\":\"#333333\",\"range\":[{\"row\":[0,2],\"column\":[0,5]}]},"
                + "{\"rangeType\":\"cell\",\"value\":{\"row_index\":4,\"col_index\":6,\"b\":{\"style\":2,\"color\":\"#ff0000\"}}}]},"
                + "\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"銷售明細\",\"m\":\"銷售明細\",\"bl\":1,\"fs\":16,\"ht\":0,\"bg\":\"#ffcc00\",\"mc\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":6}}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"mc\":{\"r\":0,\"c\":0}}},"
                + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"地區\",\"m\":\"地區\",\"bl\":1}},"
                + "{\"r\":1,\"c\":1,\"v\":{\"v\":\"名稱\",\"m\":\"名稱\",\"bl\":1}},"
                + "{\"r\":1,\"c\":2,\"v\":{\"v\":\"金額\",\"m\":\"金額\",\"bl\":1,\"ht\":2}},"
                + "{\"r\":1,\"c\":3,\"v\":{\"v\":\"日期\",\"m\":\"日期\",\"bl\":1}},"
                + "{\"r\":1,\"c\":4,\"v\":{\"v\":\"說明\",\"m\":\"說明\",\"bl\":1}},"
                + "{\"r\":1,\"c\":5,\"v\":{\"v\":\"編號\",\"m\":\"編號\",\"bl\":1}},"
                // 靜態自動擴充套件列：按右側動態列的行數向下合併
                + "{\"r\":2,\"c\":0,\"v\":{\"v\":\"華東\",\"m\":\"華東\",\"auto\":\"1\",\"vt\":0}},"
                + "{\"r\":2,\"c\":1,\"v\":{\"v\":\"#{big.name}\",\"m\":\"#{big.name}\",\"fc\":\"#0000ff\"}},"
                + "{\"r\":2,\"c\":2,\"v\":{\"v\":\"#{big.amount}\",\"m\":\"#{big.amount}\",\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"},\"ht\":2}},"
                + "{\"r\":2,\"c\":3,\"v\":{\"v\":\"#{big.day}\",\"m\":\"#{big.day}\",\"ct\":{\"fa\":\"yyyy-MM-dd\",\"t\":\"d\"}}},"
                + "{\"r\":2,\"c\":4,\"v\":{\"v\":\"備註：#{big.memo}\",\"m\":\"備註：#{big.memo}\",\"tb\":\"2\"}},"
                + "{\"r\":2,\"c\":5,\"v\":{\"v\":\"#{big.code}\",\"m\":\"#{big.code}\",\"ct\":{\"fa\":\"@\",\"t\":\"s\"}}},"
                // 縱向合併的動態列（每行佔 2 行，不延遲生成）
                + "{\"r\":2,\"c\":7,\"v\":{\"v\":\"#{sub.label}\",\"m\":\"#{sub.label}\",\"mc\":{\"r\":2,\"c\":7,\"rs\":2,\"cs\":1}}},"
                + "{\"r\":3,\"c\":7,\"v\":{\"mc\":{\"r\":2,\"c\":7}}},"
                // 表格下方：靜態單元格（隨擴充套件下移）、第二個資料集
                + "{\"r\":4,\"c\":0,\"v\":{\"v\":\"合計行（靜態）\",\"m\":\"合計行（靜態）\",\"it\":1}},"
                + "{\"r\":4,\"c\":6,\"v\":{\"v\":\"只有邊框的右側格\",\"m\":\"只有邊框的右側格\"}},"
                + "{\"r\":6,\"c\":1,\"v\":{\"v\":\"#{sub.label}\",\"m\":\"#{sub.label}\",\"bg\":\"#eeeeee\"}},"
                + "{\"r\":6,\"c\":2,\"v\":{\"v\":\"#{sub.value}\",\"m\":\"#{sub.value}\"}},"
                + "{\"r\":12,\"c\":0,\"v\":{\"v\":\"頁尾\",\"m\":\"頁尾\"}}"
                + "]}]";
        return new ArrayList<>(JSON.parseArray(json).toJavaList(JSONObject.class));
    }

    private void mockBigData(int bigRows) {
        List<JSONObject> big = new ArrayList<>();
        for (int i = 0; i < bigRows; i++) {
            JSONObject row = new JSONObject();
            row.put("name", "名稱" + i);
            row.put("amount", i % 7 == 0 ? new BigDecimal(i + ".25") : (Object) (i * 3));
            row.put("day", "2026-11-" + String.format("%02d", i % 28 + 1));
            row.put("memo", i % 5 == 0 ? null : "第" + i + "行");
            row.put("code", String.format("%05d", i));
            big.add(row);
        }
        Mockito.when(dataSetService.getDataSetDataPage(eq("big"), any())).thenReturn(new PageResult<>(big, 0L));
        List<JSONObject> sub = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            JSONObject row = new JSONObject();
            row.put("label", "子" + i);
            row.put("value", i * 1.5);
            sub.add(row);
        }
        Mockito.when(dataSetService.getDataSetDataPage(eq("sub"), any())).thenReturn(new PageResult<>(sub, 0L));
    }

    private List<JSONObject> expandBig(boolean defer) {
        List<JSONObject> sheets = deferTemplate();
        new AjExcelSheetExpander(dataSetService, null, null).setDeferDynamicCells(defer).expand(sheets);
        return sheets;
    }

    private static XSSFWorkbook streamingXlsx(List<JSONObject> sheets) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        AjXlsExportUtil.writeXlsxStreaming(sheets, out);
        return new XSSFWorkbook(new ByteArrayInputStream(out.toByteArray()));
    }

    private static XSSFWorkbook inMemoryXlsx(List<JSONObject> sheets) throws IOException {
        return new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(sheets)));
    }

    @Test
    public void testExpand_deferred_materializeSameAsEager() {
        // 準備引數
        mockBigData(50);

        // 呼叫：不延遲、延遲後原位展開
        List<JSONObject> eager = expandBig(false);
        List<JSONObject> deferred = expandBig(true);
        long deferredCells = AjExcelSheetExpander.countDeferredCells(deferred);
        AjExcelSheetExpander.materialize(deferred);

        // 斷言：5 個不合並的動態列 × 50 行延遲生成；縱向合併、第二個資料集的 2 列 × 3 行也延遲（各 3 行），合併的不延遲
        assertEquals(5 * 50 + 2 * 3, deferredCells);
        // 斷言：原位展開後的工作表（celldata 順序、合併、行數）與不延遲時完全相同
        assertEquals(JSON.toJSONString(eager),
                JSON.toJSONString(deferred));
        assertEquals(0, AjExcelSheetExpander.countDeferredCells(deferred));
    }

    @Test
    public void testExpand_deferred_streamingSameAsInMemory() throws IOException {
        // 準備引數：範本可流式寫出；資料跨過刷盤間隔
        assertTrue(AjXlsExportUtil.isStreamable(deferTemplate()));
        mockBigData(2600);

        // 呼叫：原來的逐格展開 + 記憶體寫出、延遲生成 + 流式寫出
        try (XSSFWorkbook expected = inMemoryXlsx(expandBig(false));
             XSSFWorkbook actual = streamingXlsx(expandBig(true))) {
            // 斷言：逐個單元格的值、顯示文字、樣式一致
            assertWorkbookEquals(expected, actual);
            // 斷言：抽查幾個位置
            Sheet sheet = actual.getSheetAt(0);
            DataFormatter formatter = new DataFormatter(Locale.CHINA);
            assertEquals("名稱2599", sheet.getRow(2 + 2599).getCell(1).getStringCellValue());
            assertEquals(CellType.NUMERIC, sheet.getRow(2 + 7).getCell(2).getCellType());
            assertEquals("7.25", formatter.formatCellValue(sheet.getRow(2 + 7).getCell(2)).replace(",", ""));
            assertEquals("00005", sheet.getRow(2 + 5).getCell(5).getStringCellValue());
            assertEquals("備註：", sheet.getRow(2 + 5).getCell(4).getStringCellValue());
            assertEquals("合計行（靜態）", sheet.getRow(2 + 2600 + 1).getCell(0).getStringCellValue());
            assertTrue(sheet.getMergedRegions().contains(CellRangeAddress.valueOf("A3:A2602")));
        }
    }

    @Test
    public void testExpand_deferred_streamingBordersBeyondContentSameAsInMemory() throws IOException {
        // 準備引數：邊框逐行疊加，範圍遠超內容（跨過刷盤間隔）、彼此交疊、有清除、有隻落在空白位置的單格邊框、有不合法的
        mockBigData(120);
        List<JSONObject> eager = expandBig(false);
        List<JSONObject> deferred = expandBig(true);
        for (List<JSONObject> sheets : Arrays.asList(eager, deferred)) {
            sheets.get(0).getJSONObject("config").put("borderInfo", JSON.parseArray("["
                    + "{\"rangeType\":\"range\",\"borderType\":\"border-all\",\"style\":1,\"color\":\"#333333\",\"range\":[{\"row\":[0,3500],\"column\":[0,3]}]},"
                    + "{\"rangeType\":\"range\",\"borderType\":\"border-outside\",\"style\":5,\"color\":\"#ff0000\",\"range\":[{\"row\":[10,2999],\"column\":[1,6]}]},"
                    + "{\"rangeType\":\"range\",\"borderType\":\"border-inside\",\"style\":2,\"range\":[{\"row\":[50,60],\"column\":[2,4]}]},"
                    + "{\"rangeType\":\"range\",\"borderType\":\"border-none\",\"range\":[{\"row\":[100,105],\"column\":[0,1]}]},"
                    + "{\"rangeType\":\"cell\",\"value\":{\"row_index\":3200,\"col_index\":8,\"t\":{\"style\":2,\"color\":\"#00ff00\"}}},"
                    + "{\"rangeType\":\"cell\",\"value\":{\"row_index\":20,\"col_index\":2,\"l\":{\"style\":99}}},"
                    + "{\"rangeType\":\"range\",\"borderType\":\"border-all\",\"range\":\"bad\"},"
                    + "{\"rangeType\":\"range\",\"borderType\":\"border-bottom\",\"style\":1,\"range\":[{\"row\":[4000,4001],\"column\":[0,0]}]}"
                    + "]"));
        }

        // 呼叫、斷言：逐個單元格（含只有邊框的行）的值、樣式、行高與記憶體寫出一致
        try (XSSFWorkbook expected = inMemoryXlsx(eager);
             XSSFWorkbook actual = streamingXlsx(deferred)) {
            assertWorkbookEquals(expected, actual);
            assertEquals(4001, actual.getSheetAt(0).getLastRowNum());
            assertEquals(BorderStyle.MEDIUM, actual.getSheetAt(0).getRow(3200).getCell(8).getCellStyle().getBorderTop());
        }
    }

    @Test
    public void testExpand_deferred_streamingHiddenRowsSameAsInMemory() throws IOException {
        // 準備引數：120 行資料展開後，資料在第 3..122 行，合計行 124、第二個表格 126..128、頁尾 132（下標從 0 起為 123、125..127、131）；
        // 隱藏：有內容的資料行 5、兩表之間的空白行 124、頁尾前的空白行 129、頁尾之後的空白行 200 與跨過刷盤間隔的 3000；
        // 空白行 124 另設行高（建出的隱藏行同非流式不設行高），不隱藏的空白行 122、128、130 不建
        mockBigData(120);
        List<JSONObject> eager = expandBig(false);
        List<JSONObject> deferred = expandBig(true);
        for (List<JSONObject> sheets : Arrays.asList(eager, deferred)) {
            JSONObject config = sheets.get(0).getJSONObject("config");
            config.put("rowhidden", JSON.parseObject("{\"5\":0,\"124\":0,\"129\":0,\"200\":0,\"3000\":0,\"bad\":0,\"-1\":0}"));
            config.getJSONObject("rowlen").put("5", 30);
            config.getJSONObject("rowlen").put("124", 40);
        }

        // 呼叫：原來的逐格展開 + 記憶體寫出、延遲生成 + 流式寫出
        try (XSSFWorkbook expected = inMemoryXlsx(eager);
             XSSFWorkbook actual = streamingXlsx(deferred)) {
            // 斷言：逐行一致（含隱藏、行高、只建隱藏行的空白行）
            assertWorkbookEquals(expected, actual);
            Sheet sheet = actual.getSheetAt(0);
            assertEquals(3000, sheet.getLastRowNum());
            for (int r : new int[]{5, 124, 129, 200, 3000}) {
                assertTrue(sheet.getRow(r).getZeroHeight(), "隱藏行 " + r);
            }
            assertEquals("名稱3", sheet.getRow(5).getCell(1).getStringCellValue());
            assertEquals(30f, sheet.getRow(5).getHeightInPoints());
            assertEquals(0, sheet.getRow(124).getPhysicalNumberOfCells());
            assertEquals(sheet.getDefaultRowHeightInPoints(), sheet.getRow(124).getHeightInPoints());
            assertFalse(sheet.getRow(4).getZeroHeight());
            // 斷言：不隱藏的空白行不建
            assertNull(sheet.getRow(122));
            assertNull(sheet.getRow(128));
            assertNull(sheet.getRow(130));
            assertNull(sheet.getRow(201));
        }
        // 斷言：PDF 的工作簿只隱藏最後一行之前的行（AjXlsPdfWriter 不畫隱藏行，見 AjXlsExportUtil 的差異 12），之後的不建，不會多畫空白行
        AjExcelSheetExpander.materialize(deferred);
        try (XSSFWorkbook pdf = AjXlsExportUtil.buildPdfWorkbook(deferred)) {
            assertEquals(131, pdf.getSheetAt(0).getLastRowNum());
            assertTrue(pdf.getSheetAt(0).getRow(5).getZeroHeight());
            assertTrue(pdf.getSheetAt(0).getRow(124).getZeroHeight());
            assertTrue(pdf.getSheetAt(0).getRow(129).getZeroHeight());
            assertFalse(pdf.getSheetAt(0).getRow(4).getZeroHeight());
        }
    }

    /**
     * 不能流式寫出的範本：在 {@link #deferTemplate} 上加公式（同表整列求和、跨工作表引用）、富文字、嵌入圖片、圖表，
     * 以及第二個工作表裡帶公式的動態單元格（不延遲生成）
     */
    private static List<JSONObject> complexTemplate() {
        List<JSONObject> sheets = deferTemplate();
        JSONObject sheet = sheets.get(0);
        JSONArray cellData = sheet.getJSONArray("celldata");
        cellData.add(JSON.parseObject("{\"r\":4,\"c\":2,\"v\":{\"f\":\"=SUM(C3:C3)\",\"v\":0,\"m\":\"0\",\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"},\"bl\":1}}"));
        cellData.add(JSON.parseObject("{\"r\":12,\"c\":3,\"v\":{\"ct\":{\"fa\":\"General\",\"t\":\"inlineStr\",\"s\":[{\"v\":\"粗\",\"bl\":1},{\"v\":\"體\"}]}}}"));
        sheet.put("images", JSON.parseObject("{\"img\":{\"type\":\"3\",\"src\":\"data:image/png;base64,"
                + "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==\","
                + "\"default\":{\"left\":500,\"top\":30,\"width\":40,\"height\":20}}}"));
        sheet.put("chart", JSON.parseArray("[{\"chart_id\":\"c1\",\"width\":400,\"height\":250,\"left\":600,\"top\":0,"
                + "\"chartOptions\":{\"chart_id\":\"c1\",\"chartAllType\":\"echarts|column|default\",\"rangeTxt\":\"B2:C3\","
                + "\"rangeArray\":[{\"row\":[1,2],\"column\":[1,2]}],"
                + "\"rangeColCheck\":{\"exits\":true,\"range\":[0,0]},\"rangeRowCheck\":{\"exits\":true,\"range\":[0,0]},"
                + "\"defaultOption\":{\"title\":{\"show\":true,\"text\":\"金額\"},\"legend\":{\"show\":true}}}}]"));
        sheets.add(JSON.parseObject("{\"name\":\"彙總\",\"config\":{},\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"明細合計\",\"m\":\"明細合計\"}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"f\":\"=SUM(明細!C3:C3)\",\"v\":0,\"m\":\"0\"}},"
                + "{\"r\":1,\"c\":0,\"v\":{\"v\":\"#{sub.label}\",\"m\":\"#{sub.label}\"}},"
                + "{\"r\":1,\"c\":1,\"v\":{\"v\":\"#{sub.value}\",\"m\":\"#{sub.value}\",\"f\":\"=A2\"}}]}"));
        return sheets;
    }

    @Test
    public void testExpand_deferred_complexInMemorySameAsEager() throws IOException {
        // 準備引數：有公式、富文字、圖片、圖表，不能流式寫出
        assertFalse(AjXlsExportUtil.isStreamable(complexTemplate()));
        mockBigData(300);

        // 呼叫：原來的逐格展開 + 記憶體寫出、延遲生成 + 記憶體寫出（建到哪一行才生成）
        List<JSONObject> eager = complexTemplate();
        new AjExcelSheetExpander(dataSetService, null, null).expand(eager);
        List<JSONObject> deferred = complexTemplate();
        new AjExcelSheetExpander(dataSetService, null, null).setDeferDynamicCells(true).expand(deferred);
        // 斷言：不合並的動態列延遲生成；帶公式的動態單元格（彙總!B2）不延遲，同公式一樣逐個改寫引用
        assertEquals(5 * 300 + 2 * 3 + 3, AjExcelSheetExpander.countDeferredCells(deferred));
        try (XSSFWorkbook expected = inMemoryXlsx(eager);
             XSSFWorkbook actual = inMemoryXlsx(deferred)) {
            // 斷言：逐個單元格的值（公式單元格比公式文字）、樣式、合併、行高列寬一致
            assertWorkbookEquals(expected, actual);
            // 斷言：公式按展開後的資料改寫、快取值一致
            for (int i = 0; i < expected.getNumberOfSheets(); i++) {
                for (Row row : expected.getSheetAt(i)) {
                    for (Cell cell : row) {
                        if (cell.getCellType() != CellType.FORMULA) {
                            continue;
                        }
                        Cell other = actual.getSheetAt(i).getRow(cell.getRowIndex()).getCell(cell.getColumnIndex());
                        assertEquals(cell.getCachedFormulaResultType(), other.getCachedFormulaResultType());
                        assertEquals(String.valueOf(cell), String.valueOf(other));
                        if (cell.getCachedFormulaResultType() == CellType.NUMERIC) {
                            assertEquals(cell.getNumericCellValue(), other.getNumericCellValue(), 0.000001);
                        }
                    }
                }
            }
            Sheet detail = actual.getSheetAt(0);
            double total = 0;
            for (int r = 2; r < 2 + 300; r++) {
                total += detail.getRow(r).getCell(2).getNumericCellValue();
            }
            Cell sum = null;
            boolean richText = false;
            for (Row row : detail) {
                Cell amount = row.getCell(2);
                if (amount != null && amount.getCellType() == CellType.FORMULA) {
                    sum = amount;
                }
                Cell memo = row.getCell(3);
                richText |= memo != null && memo.getCellType() == CellType.STRING && "粗體".equals(memo.getStringCellValue());
            }
            assertNotNull(sum);
            assertEquals("SUM(C3:C302)", sum.getCellFormula());
            assertEquals(total, sum.getNumericCellValue(), 0.000001);
            assertEquals(total, actual.getSheetAt(1).getRow(0).getCell(1).getNumericCellValue(), 0.000001);
            assertTrue(richText);
            // 斷言：圖片、圖表一致，圖表的資料區域隨展開延伸
            assertEquals(1, actual.getAllPictures().size());
            List<XSSFChart> expectedCharts = ((XSSFSheet) expected.getSheetAt(0)).getDrawingPatriarch().getCharts();
            List<XSSFChart> actualCharts = ((XSSFSheet) detail).getDrawingPatriarch().getCharts();
            assertEquals(1, actualCharts.size());
            assertEquals(expectedCharts.get(0).getCTChart().toString(), actualCharts.get(0).getCTChart().toString());
            assertTrue(actualCharts.get(0).getCTChart().toString().contains("$C$3:$C$302"));
        }
        // 斷言：PDF 的工作簿同樣直接按延遲生成的單元格建，與逐格展開時一致
        try (XSSFWorkbook expected = AjXlsExportUtil.buildPdfWorkbook(eager);
             XSSFWorkbook actual = AjXlsExportUtil.buildPdfWorkbook(deferred)) {
            assertWorkbookEquals(expected, actual);
        }
    }

    private static void assertWorkbookEquals(XSSFWorkbook expected, XSSFWorkbook actual) {
        assertEquals(expected.getNumberOfSheets(), actual.getNumberOfSheets());
        DataFormatter formatter = new DataFormatter(Locale.CHINA);
        for (int i = 0; i < expected.getNumberOfSheets(); i++) {
            Sheet e = expected.getSheetAt(i);
            Sheet a = actual.getSheetAt(i);
            assertEquals(e.getSheetName(), a.getSheetName());
            assertEquals(e.isSelected(), a.isSelected());
            assertEquals(new HashSet<>(e.getMergedRegions()), new HashSet<>(a.getMergedRegions()), "合併區域");
            for (int col = 0; col < 10; col++) {
                assertEquals(e.getColumnWidth(col), a.getColumnWidth(col), "列寬 " + col);
            }
            assertEquals(e.getLastRowNum(), a.getLastRowNum(), "最後一行");
            int compared = 0;
            for (int r = 0; r <= e.getLastRowNum(); r++) {
                Row er = e.getRow(r);
                Row ar = a.getRow(r);
                assertEquals(er == null, ar == null, "行 " + r);
                if (er == null) {
                    continue;
                }
                assertEquals(er.getHeightInPoints(), ar.getHeightInPoints(), "行高 " + r);
                assertEquals(er.getZeroHeight(), ar.getZeroHeight(), "隱藏 " + r);
                assertEquals(cellKeys(er), cellKeys(ar), "行 " + r + " 的單元格");
                for (Cell ec : er) {
                    Cell ac = ar.getCell(ec.getColumnIndex());
                    String where = ec.getAddress().formatAsString();
                    assertEquals(ec.getCellType(), ac.getCellType(), where);
                    assertEquals(formatter.formatCellValue(ec), formatter.formatCellValue(ac), where);
                    assertEquals(styleKey((XSSFCellStyle) ec.getCellStyle()), styleKey((XSSFCellStyle) ac.getCellStyle()), where);
                    compared++;
                }
            }
            assertTrue(compared > 0);
        }
    }

    private static Set<Integer> cellKeys(Row row) {
        Set<Integer> keys = new TreeSet<>();
        row.forEach(cell -> keys.add(cell.getColumnIndex()));
        return keys;
    }

    private static String styleKey(XSSFCellStyle style) {
        XSSFFont font = style.getFont();
        return Arrays.stream(new Object[]{style.getDataFormatString(), style.getAlignment(), style.getVerticalAlignment(),
                style.getWrapText(), style.getRotation(), style.getFillPattern(), hex(style.getFillForegroundColorColor()),
                style.getBorderLeft(), style.getBorderRight(), style.getBorderTop(), style.getBorderBottom(),
                hex(style.getBottomBorderXSSFColor()), font.getFontName(), font.getFontHeightInPoints(), font.getBold(),
                font.getItalic(), font.getStrikeout(), font.getUnderline(), hex(font.getXSSFColor())})
                .map(String::valueOf).collect(Collectors.joining("|"));
    }

    private static String hex(XSSFColor color) {
        return color == null ? null : color.getARGBHex();
    }

    // TODO @AI：AjExcelSheetExpander 所愛 的 Test 噢。DONE：（原 AjExcelSheetExpanderLayoutTest，併入為本類的 @Nested LayoutTest；用例測的都是 AjExcelSheetExpander 的展開）
    /**
     * {@link AjExcelSheetExpander} 的主從、橫向擴充套件、分組與交叉表、條件隱藏行（類註解的差異 11，上游跟進 UP-F05）的單元測試；
     * 範本按上游 issue 的場景手寫：I5YB0O 主從、IC1MSV 橫向排列、IDP517 交叉表、IIB434 按條件隱藏行
     */
    @Nested
    class LayoutTest {

        private AjDataSetService dataSetService;

        @BeforeEach
        public void setUp() {
            dataSetService = Mockito.mock(AjDataSetService.class);
        }

        // ========== 構造工具 ==========

        private static String cell(int r, int c, String text) {
            return "{\"r\":" + r + ",\"c\":" + c + ",\"v\":{\"v\":\"" + text + "\",\"m\":\"" + text + "\"}}";
        }

        private static String cell(int r, int c, String text, String extra) {
            return "{\"r\":" + r + ",\"c\":" + c + ",\"v\":{\"v\":\"" + text + "\",\"m\":\"" + text + "\"," + extra + "}}";
        }

        private static List<JSONObject> sheets(String config, String... cells) {
            String json = "[{\"name\":\"Sheet1\",\"index\":\"1\",\"row\":20,\"column\":4,\"config\":" + config + ","
                    + "\"celldata\":[" + String.join(",", cells) + "]}]";
            return new ArrayList<>(JSON.parseArray(json).toJavaList(JSONObject.class));
        }

        private static JSONObject rowOf(Object... keyValues) {
            JSONObject row = new JSONObject();
            for (int i = 0; i < keyValues.length; i += 2) {
                row.put((String) keyValues[i], keyValues[i + 1]);
            }
            return row;
        }

        private void mockData(String setCode, JSONObject... rows) {
            Mockito.when(dataSetService.getDataSetDataPage(eq(setCode), any()))
                    .thenReturn(new PageResult<>(Arrays.asList(rows), 0L));
        }

        private List<JSONObject> expand(List<JSONObject> sheets) {
            new AjExcelSheetExpander(dataSetService, null, null).expand(sheets);
            return sheets;
        }

        private static Map<String, JSONObject> cells(JSONObject sheet) {
            Map<String, JSONObject> map = new LinkedHashMap<>();
            for (Object o : sheet.getJSONArray("celldata")) {
                JSONObject cell = (JSONObject) o;
                assertNull(map.put(cell.getInteger("r") + "," + cell.getInteger("c"), cell), "位置重複：" + cell);
            }
            return map;
        }

        private static Object value(Map<String, JSONObject> cells, int r, int c) {
            JSONObject cell = cells.get(r + "," + c);
            assertNotNull(cell, "(" + r + "," + c + ") 應該有單元格，實際有 " + cells.keySet());
            return cell.getJSONObject("v").get("v");
        }

        private static List<JSONObject> salesRows() {
            return Arrays.asList(rowOf("region", "華東", "month", "1月", "amount", 10),
                    rowOf("region", "華東", "month", "2月", "amount", 20),
                    rowOf("region", "華北", "month", "1月", "amount", 5),
                    rowOf("region", "華東", "month", "1月", "amount", new BigDecimal("1.5")),
                    rowOf("region", "華南", "month", "2月", "amount", 7));
        }

        // ========== 主從（已可表達） ==========

        @Test
        public void testExpand_masterDetail_twoDataSets() {
            // 準備引數：I5YB0O 的主從——主表一行（家庭地址、成員數量），明細兩行（姓名、年齡），下方還有備註
            mockData("family", rowOf("address", "XX 路 1 號", "members", 2));
            mockData("member", rowOf("name", "張三", "age", 10), rowOf("name", "李四", "age", 20));
            List<JSONObject> sheets = sheets("{}",
                    cell(0, 0, "家庭地址"), cell(0, 1, "#{family.address}"),
                    cell(1, 0, "家庭成員數量"), cell(1, 1, "#{family.members}"),
                    cell(2, 0, "姓名"), cell(2, 1, "年齡"),
                    cell(3, 0, "#{member.name}"), cell(3, 1, "#{member.age}"),
                    cell(5, 0, "備註"));

            // 呼叫
            Map<String, JSONObject> cells = cells(expand(sheets).get(0));

            // 斷言：主表欄位各一格，明細向下兩行，備註隨明細下移一行
            assertEquals("XX 路 1 號", value(cells, 0, 1));
            assertEquals(2L, ((Number) value(cells, 1, 1)).longValue());
            assertEquals("張三", value(cells, 3, 0));
            assertEquals("李四", value(cells, 4, 0));
            assertEquals(20L, ((Number) value(cells, 4, 1)).longValue());
            assertEquals("備註", value(cells, 6, 0));
        }

        // ========== 橫向擴充套件 ==========

        @Test
        public void testExpand_horizontal_shiftsRightCellsAndMerges() {
            // 準備引數：IC1MSV 的橫向排列——姓名、分數兩行都橫向擴充套件，右側有「合計」和一個橫向合併的靜態單元格
            mockData("score", rowOf("name", "甲", "score", 80), rowOf("name", "乙", "score", 50),
                    rowOf("name", "丙", "score", 70));
            List<JSONObject> sheets = sheets("{\"merge\":{\"1_3\":{\"r\":1,\"c\":3,\"rs\":1,\"cs\":2}},\"columnlen\":{\"1\":120}}",
                    cell(0, 0, "姓名"), cell(0, 1, "#{score.name}", "\"expand\":\"h\""), cell(0, 2, "合計"),
                    cell(1, 0, "分數"), cell(1, 1, "#{score.score}", "\"expand\":\"h\""),
                    cell(1, 3, "說明", "\"mc\":{\"r\":1,\"c\":3,\"rs\":1,\"cs\":2}"),
                    cell(3, 1, "下方"));

            // 呼叫
            JSONObject sheet = expand(sheets).get(0);
            Map<String, JSONObject> cells = cells(sheet);

            // 斷言：B..D 依次為三行資料，「合計」右移到 E，合併單元格右移到 F 並按新位置登記，下方不動
            assertEquals("甲", value(cells, 0, 1));
            assertEquals("乙", value(cells, 0, 2));
            assertEquals("丙", value(cells, 0, 3));
            assertEquals("合計", value(cells, 0, 4));
            assertEquals(50L, ((Number) value(cells, 1, 2)).longValue());
            assertEquals("說明", value(cells, 1, 5));
            JSONObject merge = sheet.getJSONObject("config").getJSONObject("merge");
            assertEquals(Collections.singleton("1_5"), merge.keySet());
            assertEquals(5, merge.getJSONObject("1_5").getIntValue("c"));
            assertEquals(5, cells.get("1,5").getJSONObject("v").getJSONObject("mc").getIntValue("c"));
            assertEquals("下方", value(cells, 3, 1));
            // 列數擴到實際佔到的列數，擴充套件出的列沿用範本列寬
            assertEquals(7, sheet.getIntValue("column"));
            JSONObject columnLen = sheet.getJSONObject("config").getJSONObject("columnlen");
            assertEquals(120, columnLen.getIntValue("2"));
            assertEquals(120, columnLen.getIntValue("3"));
            assertFalse(columnLen.containsKey("4"));
        }

        @Test
        public void testExpand_horizontal_formulasBordersCoveredCells() throws Exception {
            // 準備引數：A1 橫向擴充套件 3 格；同一行右側 B1 常量 10、C1 =B1*2、D1:E1 橫向合併（E1 帶隱藏值）、F1:F2 跨行合併（F2 帶隱藏值）；
            // 第 2 行沒有橫向擴充套件：A2 常量 5、C2 =B1+A2；第 3 行引用第 1 行：=C1、SUM(A1:A1)（跨行且各行右移不同的區域見 testExpand_horizontal_reshapedRangeRejected）
            mockData("score", rowOf("name", "甲"), rowOf("name", "乙"), rowOf("name", "丙"));
            String border = "\"borderInfo\":["
                    + "{\"rangeType\":\"cell\",\"value\":{\"row_index\":0,\"col_index\":1,\"l\":{\"style\":1,\"color\":\"#000000\"}}},"
                    + "{\"rangeType\":\"range\",\"borderType\":\"border-all\",\"style\":1,\"range\":[{\"row\":[0,0],\"column\":[1,2]}]},"
                    + "{\"rangeType\":\"range\",\"borderType\":\"border-all\",\"style\":1,\"range\":[{\"row\":[0,1],\"column\":[1,1]}]},"
                    + "{\"rangeType\":\"range\",\"borderType\":\"border-all\",\"range\":\"bad\"}]";
            List<JSONObject> sheets = sheets("{" + border + "}",
                    cell(0, 0, "#{score.name}", "\"expand\":\"h\""),
                    "{\"r\":0,\"c\":1,\"v\":{\"v\":10,\"m\":\"10\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}}",
                    "{\"r\":0,\"c\":2,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=B1*2\"}}",
                    cell(0, 3, "合併", "\"mc\":{\"r\":0,\"c\":3,\"rs\":1,\"cs\":2}"),
                    cell(0, 4, "隱藏E", "\"mc\":{\"r\":0,\"c\":3}"),
                    cell(0, 5, "跨行", "\"mc\":{\"r\":0,\"c\":5,\"rs\":2,\"cs\":1}"),
                    "{\"r\":1,\"c\":0,\"v\":{\"v\":5,\"m\":\"5\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}}",
                    "{\"r\":1,\"c\":2,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=B1+A2\"}}",
                    cell(1, 5, "隱藏F", "\"mc\":{\"r\":0,\"c\":5}"),
                    "{\"r\":2,\"c\":0,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=C1\"}}",
                    "{\"r\":2,\"c\":1,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=SUM(A1:A1)\"}}");
            sheets.get(0).put("calcChain", JSON.parseArray("[{\"r\":0,\"c\":2,\"index\":\"1\"},{\"r\":2,\"c\":0,\"index\":\"1\"}]"));

            // 呼叫
            JSONObject sheet = expand(sheets).get(0);
            Map<String, JSONObject> cells = cells(sheet);

            // 斷言：A1..C1 為三行資料；常量、公式、合併整體右移 2 列，公式引用同一行右移後的常量（不是填進舊 B1 的資料）
            assertEquals("丙", value(cells, 0, 2));
            assertEquals(10, ((Number) value(cells, 0, 3)).intValue());
            assertEquals("=D1*2", formula(cells, 0, 4));
            // 斷言：橫向合併 D1:E1 → F1:G1，被覆蓋的 G1 的 mc 指向新起始格；跨行合併 F1:F2 → H1:H2，下方被覆蓋的 H2 跟隨起始格
            JSONObject merge = sheet.getJSONObject("config").getJSONObject("merge");
            assertEquals(new HashSet<>(Arrays.asList("0_5", "0_7")), merge.keySet());
            assertEquals(2, merge.getJSONObject("0_5").getIntValue("cs"));
            assertEquals(5, cells.get("0,6").getJSONObject("v").getJSONObject("mc").getIntValue("c"));
            assertEquals(7, cells.get("1,7").getJSONObject("v").getJSONObject("mc").getIntValue("c"));
            assertEquals(0, cells.get("1,7").getJSONObject("v").getJSONObject("mc").getIntValue("r"));
            assertNull(cells.get("1,5"));
            // 斷言：第 2、3 行不右移；交叉引用按被引用格所在行的右移改寫
            assertEquals(5, ((Number) value(cells, 1, 0)).intValue());
            assertEquals("=D1+A2", formula(cells, 1, 2));
            assertEquals("=E1", formula(cells, 2, 0));
            assertEquals("=SUM(A1:C1)", formula(cells, 2, 1));
            // 斷言：計算鏈、邊框的列號同樣右移；跨兩行右移不同的選區邊框、不合法的邊框原樣保留
            assertEquals(Arrays.asList(4, 0), Arrays.asList(sheet.getJSONArray("calcChain").getJSONObject(0).getIntValue("c"),
                    sheet.getJSONArray("calcChain").getJSONObject(1).getIntValue("c")));
            JSONArray borders = sheet.getJSONObject("config").getJSONArray("borderInfo");
            assertEquals(3, borders.getJSONObject(0).getJSONObject("value").getIntValue("col_index"));
            assertEquals("[3,4]", borders.getJSONObject(1).getJSONArray("range").getJSONObject(0).getString("column"));
            assertEquals("[1,1]", borders.getJSONObject(2).getJSONArray("range").getJSONObject(0).getString("column"));
            assertEquals("bad", borders.getJSONObject(3).getString("range"));

            // 呼叫、斷言：匯出 xlsx 的公式快取值按右移後的位置計算（E1 = D1 * 2 = 20，C2 = D1 + A2 = 15），合併區域、邊框在新位置
            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(sheets)))) {
                Sheet xlsx = workbook.getSheetAt(0);
                assertEquals(20, xlsx.getRow(0).getCell(4).getNumericCellValue());
                assertEquals(15, xlsx.getRow(1).getCell(2).getNumericCellValue());
                assertTrue(xlsx.getMergedRegions().contains(CellRangeAddress.valueOf("F1:G1")));
                assertTrue(xlsx.getMergedRegions().contains(CellRangeAddress.valueOf("H1:H2")));
                assertEquals(BorderStyle.THIN, xlsx.getRow(0).getCell(3).getCellStyle().getBorderLeft());
                assertEquals(BorderStyle.THIN, xlsx.getRow(0).getCell(4).getCellStyle().getBorderTop());
            }
        }

        @Test
        public void testExpand_horizontal_crossRowMergeShiftsSpannedRows() throws Exception {
            // 準備引數：A1 橫向擴充套件 3 格；B1:B2 跨兩行合併（常量 10）；第 2 行沒有橫向擴充套件，D2 是獨立的值、E2 =B1，B2 左邊框
            //（Codex codex-f05-cross-row 的場景：合併區域右移到 D1:D2 後，第 2 行原來的 D2 被蓋住）
            mockData("score", rowOf("score", 80), rowOf("score", 50), rowOf("score", 70));
            List<JSONObject> sheets = sheets("{\"merge\":{\"0_1\":{\"r\":0,\"c\":1,\"rs\":2,\"cs\":1}},\"borderInfo\":["
                            + "{\"rangeType\":\"cell\",\"value\":{\"row_index\":1,\"col_index\":1,\"l\":{\"style\":1,\"color\":\"#000000\"}}}]}",
                    cell(0, 0, "#{score.score}", "\"expand\":\"h\""),
                    "{\"r\":0,\"c\":1,\"v\":{\"v\":10,\"m\":\"10\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"},\"mc\":{\"r\":0,\"c\":1,\"rs\":2,\"cs\":1}}}",
                    "{\"r\":1,\"c\":1,\"v\":{\"mc\":{\"r\":0,\"c\":1}}}",
                    cell(1, 3, "在第二行的獨立值"),
                    "{\"r\":1,\"c\":4,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"=B1\"}}");

            // 呼叫
            JSONObject sheet = expand(sheets).get(0);
            Map<String, JSONObject> cells = cells(sheet);

            // 斷言：合併區域右移到 D1:D2；它跨到的第 2 行，原來在 B 列及右側的單元格同樣右移 2 列，不被蓋住；公式、邊框同樣右移
            JSONObject merge = sheet.getJSONObject("config").getJSONObject("merge");
            assertEquals(Collections.singleton("0_3"), merge.keySet());
            assertEquals(2, merge.getJSONObject("0_3").getIntValue("rs"));
            assertNull(cells.get("1,3"));
            assertEquals("在第二行的獨立值", value(cells, 1, 5));
            assertEquals("=D1", formula(cells, 1, 6));
            assertEquals(3, sheet.getJSONObject("config").getJSONArray("borderInfo").getJSONObject(0)
                    .getJSONObject("value").getIntValue("col_index"));

            // 呼叫、斷言：匯出 xlsx 同樣（合併 D1:D2、F2 的值還在、G2 = D1 = 10）
            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(sheets)))) {
                Sheet xlsx = workbook.getSheetAt(0);
                assertTrue(xlsx.getMergedRegions().contains(CellRangeAddress.valueOf("D1:D2")));
                assertEquals("在第二行的獨立值", xlsx.getRow(1).getCell(5).getStringCellValue());
                assertEquals(10, xlsx.getRow(1).getCell(6).getNumericCellValue());
                assertEquals(BorderStyle.THIN, xlsx.getRow(1).getCell(3).getCellStyle().getBorderLeft());
            }
        }

        @Test
        public void testExpand_horizontal_reshapedRangeRejected() {
            // 準備引數：A1 橫向擴充套件 3 格（80、50、70），B1 = 10、B2 = 5，C3 引用 B1:B2；B1 右移到 D1、B2 不動，區域不再是矩形
            //（Codex codex-f05-reshaped-range 的場景：原公式保留時讀到 A1 擴充套件出的 50，算成 55 而不是 15）
            mockData("score", rowOf("score", 80), rowOf("score", 50), rowOf("score", 70));
            for (String f : Arrays.asList("=SUM(B1:B2)", "=INDEX(B1:B2,2)")) {
                List<JSONObject> sheets = sheets("{}",
                        cell(0, 0, "#{score.score}", "\"expand\":\"h\""),
                        "{\"r\":0,\"c\":1,\"v\":{\"v\":10,\"m\":\"10\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}}",
                        "{\"r\":1,\"c\":1,\"v\":{\"v\":5,\"m\":\"5\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}}",
                        "{\"r\":2,\"c\":2,\"v\":{\"v\":0,\"m\":\"0\",\"f\":\"" + f + "\"}}");

                // 呼叫，並斷言：明確報錯，不靜默返回舊公式
                ServiceException ex = assertThrows(ServiceException.class, () -> expand(sheets));
                assertEquals(AJ_EXCEL_LAYOUT_UNSUPPORTED.getCode(), ex.getCode());
                assertEquals("範本暫不支援：公式 " + f + " 引用的區域 B1:B2 橫向擴充套件後各行錯位，請調整範本後重試", ex.getMessage());
            }
        }

        @Test
        public void testExpand_horizontal_crossRowMergeOverlapsOwnExpansionRejected() {
            // 準備引數：A1 橫向擴充套件 3 格使 B1:B2 合併右移到 D1:D2；第 2 行 A2 自身橫向擴充套件
            mockData("score", rowOf("score", 80), rowOf("score", 50), rowOf("score", 70));
            mockData("five", rowOf("n", 1), rowOf("n", 2), rowOf("n", 3), rowOf("n", 4), rowOf("n", 5));
            mockData("two", rowOf("n", 1), rowOf("n", 2));
            String merge = "{\"merge\":{\"0_1\":{\"r\":0,\"c\":1,\"rs\":2,\"cs\":1}}}";
            String mergeStart = "{\"r\":0,\"c\":1,\"v\":{\"v\":10,\"m\":\"10\",\"mc\":{\"r\":0,\"c\":1,\"rs\":2,\"cs\":1}}}";
            String covered = "{\"r\":1,\"c\":1,\"v\":{\"mc\":{\"r\":0,\"c\":1}}}";

            // 呼叫、斷言：A2 擴 5 格到 A2:E2，第 4 格 D2 落進合併區域 D1:D2，明確報錯（不吞值）
            ServiceException ex = assertThrows(ServiceException.class, () -> expand(sheets(merge,
                    cell(0, 0, "#{score.score}", "\"expand\":\"h\""), mergeStart, covered,
                    cell(1, 0, "#{five.n}", "\"expand\":\"h\""))));
            assertEquals(AJ_EXCEL_LAYOUT_UNSUPPORTED.getCode(), ex.getCode());
            assertEquals("範本暫不支援：A2 橫向擴充套件後與合併區域 B1:B2 重疊，請調整範本後重試", ex.getMessage());
            // 呼叫、斷言：合併區域不右移時，A2 擴到 B2 同樣被蓋住，同樣報錯
            assertThrows(ServiceException.class, () -> expand(sheets(merge, mergeStart, covered,
                    cell(1, 0, "#{five.n}", "\"expand\":\"h\""))));

            // 呼叫、斷言：A2 只擴 2 格到 A2:B2，在右移後的 D1:D2 左側，不重疊，照常展開
            JSONObject sheet = expand(sheets(merge, cell(0, 0, "#{score.score}", "\"expand\":\"h\""), mergeStart, covered,
                    cell(1, 0, "#{two.n}", "\"expand\":\"h\""))).get(0);
            Map<String, JSONObject> cells = cells(sheet);
            assertEquals(Collections.singleton("0_3"), sheet.getJSONObject("config").getJSONObject("merge").keySet());
            assertEquals(1, ((Number) value(cells, 1, 0)).intValue());
            assertEquals(2, ((Number) value(cells, 1, 1)).intValue());
        }

        private static String formula(Map<String, JSONObject> cells, int r, int c) {
            JSONObject cell = cells.get(r + "," + c);
            assertNotNull(cell, "(" + r + "," + c + ") 應該有單元格，實際有 " + cells.keySet());
            return cell.getJSONObject("v").getString("f");
        }

        // ========== 分組與交叉表 ==========

        @Test
        public void testExpand_crossTab() {
            // 準備引數：IDP517 的交叉表——月份橫向分組、地區縱向分組、金額在交叉處；下方 B、C 列的說明在交叉表覆蓋的列，D 列不在
            mockData("sales", salesRows().toArray(new JSONObject[0]));
            List<JSONObject> sheets = sheets("{}",
                    cell(0, 0, "地區"), cell(0, 1, "#{sales.month}", "\"expand\":\"h\",\"group\":\"1\""),
                    cell(1, 0, "#{sales.region}", "\"group\":\"1\""), cell(1, 1, "#{sales.amount}"),
                    cell(3, 0, "合計行"), cell(3, 1, "說明B"), cell(3, 2, "說明C"), cell(3, 3, "說明D"));

            // 呼叫
            Map<String, JSONObject> cells = cells(expand(sheets).get(0));

            // 斷言：表頭 1月、2月；地區按出現順序；交叉處為求和，沒有資料的格子為空
            assertEquals("1月", value(cells, 0, 1));
            assertEquals("2月", value(cells, 0, 2));
            assertEquals("華東", value(cells, 1, 0));
            assertEquals("華北", value(cells, 2, 0));
            assertEquals("華南", value(cells, 3, 0));
            assertEquals(11.5, ((Number) value(cells, 1, 1)).doubleValue());
            assertEquals(20L, ((Number) value(cells, 1, 2)).longValue());
            assertEquals(5L, ((Number) value(cells, 2, 1)).longValue());
            assertEquals("", value(cells, 2, 2));
            assertEquals("", value(cells, 3, 1));
            assertEquals(7L, ((Number) value(cells, 3, 2)).longValue());
            // 下方：A、B、C 列隨交叉表下移兩行，D 列不在交叉表覆蓋的列裡、不動
            assertEquals("合計行", value(cells, 5, 0));
            assertEquals("說明B", value(cells, 5, 1));
            assertEquals("說明C", value(cells, 5, 2));
            assertEquals("說明D", value(cells, 3, 3));
        }

        @Test
        public void testExpand_groupedVerticalSum() {
            // 準備引數：地區縱向分組，金額按地區彙總；左側自動擴充套件的靜態單元格按分組的行數合併
            mockData("sales", salesRows().toArray(new JSONObject[0]));
            List<JSONObject> sheets = sheets("{}",
                    cell(0, 0, "銷售", "\"auto\":\"1\""), cell(0, 1, "#{sales.region}", "\"group\":\"1\""),
                    cell(0, 2, "#{sales.amount}"));

            // 呼叫
            JSONObject sheet = expand(sheets).get(0);
            Map<String, JSONObject> cells = cells(sheet);

            // 斷言：三個地區三行，金額為各地區之和；自動擴充套件的單元格合併 3 行（不是資料集的 5 行）
            assertEquals("華東", value(cells, 0, 1));
            assertEquals(31.5, ((Number) value(cells, 0, 2)).doubleValue());
            assertEquals(5L, ((Number) value(cells, 1, 2)).longValue());
            assertEquals(7L, ((Number) value(cells, 2, 2)).longValue());
            assertEquals(3, cells.get("0,0").getJSONObject("v").getJSONObject("mc").getIntValue("rs"));
            assertEquals(7, cells.size());
        }

        // ========== 條件隱藏行 ==========

        @Test
        public void testExpand_hideIf() {
            // 準備引數：IIB434 的按條件隱藏行——分數低於 60 的行隱藏；另一張表按地區彙總，金額為 5 的行隱藏
            mockData("score", rowOf("name", "甲", "score", 80), rowOf("name", "乙", "score", 50),
                    rowOf("name", "丙", "score", 70));
            mockData("sales", salesRows().toArray(new JSONObject[0]));
            List<JSONObject> sheets = sheets("{}",
                    cell(0, 0, "#{score.name}"), cell(0, 1, "#{score.score}", "\"hideIf\":\"<60\""),
                    cell(4, 0, "#{sales.region}", "\"group\":\"1\""), cell(4, 1, "#{sales.amount}", "\"hideIf\":\"=5\""));

            // 呼叫
            JSONObject sheet = expand(sheets).get(0);

            // 斷言：第 2 行（乙）隱藏；彙總表從第 6 行起（上方下移 2 行），華北（第 7 行）隱藏；單元格照常輸出
            JSONObject rowHidden = sheet.getJSONObject("config").getJSONObject("rowhidden");
            assertEquals(new HashSet<>(Arrays.asList("1", "7")), rowHidden.keySet());
            assertEquals("乙", value(cells(sheet), 1, 0));
            assertEquals("華北", value(cells(sheet), 7, 0));
        }

        @Test
        public void testMatchesCondition() {
            assertTrue(AjExcelSheetExpander.matchesCondition("空", null));
            assertTrue(AjExcelSheetExpander.matchesCondition("為空", " "));
            assertFalse(AjExcelSheetExpander.matchesCondition("空", 0));
            assertTrue(AjExcelSheetExpander.matchesCondition("非空", "a"));
            assertTrue(AjExcelSheetExpander.matchesCondition(">=10", 10));
            assertTrue(AjExcelSheetExpander.matchesCondition("< 0", new BigDecimal("-0.5")));
            assertFalse(AjExcelSheetExpander.matchesCondition("<0", "abc"));
            assertTrue(AjExcelSheetExpander.matchesCondition("=0", new BigDecimal("0.00")));
            assertTrue(AjExcelSheetExpander.matchesCondition("!=作廢", "正常"));
            assertTrue(AjExcelSheetExpander.matchesCondition("=作廢", "作廢"));
            assertFalse(AjExcelSheetExpander.matchesCondition("作廢", "作廢"));
            assertFalse(AjExcelSheetExpander.matchesCondition("", "作廢"));
        }

        @Test
        public void testExport_hiddenRows_xlsxAndStreaming() throws Exception {
            // 準備引數：隱藏第 2 行（乙）
            mockData("score", rowOf("name", "甲", "score", 80), rowOf("name", "乙", "score", 50),
                    rowOf("name", "丙", "score", 70));
            String[] template = {cell(0, 0, "#{score.name}"), cell(0, 1, "#{score.score}", "\"hideIf\":\"<60\"")};

            // 呼叫、斷言：記憶體寫出與流式寫出（延遲生成）都把第 2 行寫成隱藏行，其他行不隱藏
            List<JSONObject> eager = expand(sheets("{}", template));
            assertHiddenRow(AjXlsExportUtil.toXlsxBytes(eager));
            List<JSONObject> deferred = sheets("{}", template);
            new AjExcelSheetExpander(dataSetService, null, null).setDeferDynamicCells(true).expand(deferred);
            assertEquals(6, AjExcelSheetExpander.countDeferredCells(deferred));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            AjXlsExportUtil.writeXlsxStreaming(deferred, out);
            assertHiddenRow(out.toByteArray());
        }

        private static void assertHiddenRow(byte[] xlsx) throws Exception {
            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
                Sheet sheet = workbook.getSheetAt(0);
                assertFalse(sheet.getRow(0).getZeroHeight());
                assertTrue(sheet.getRow(1).getZeroHeight());
                assertEquals("乙", sheet.getRow(1).getCell(0).getStringCellValue());
                assertFalse(sheet.getRow(2).getZeroHeight());
            }
        }
    }

}
