package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.hutool.core.io.resource.ResourceUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjUniverSnapshotReader}、{@link AjUniverSnapshotWriter}、{@link AjUniverSnapshotUtil} 的單元測試（上游跟進 AF.24）
 *
 * 往返判據不是「規範化後的 JSON 相等」，而是匯出檔案逐格相同：舊內容直接匯出的 xlsx，與「舊內容 → 快照 → 內部模型」後匯出的 xlsx，
 * 值、公式、樣式、合併、行高列寬、圖片、圖表都一致，見 {@link AjXlsxAssert}
 *
 * @author 芋道原始碼
 */
class AjUniverSnapshotAdapterTest {

    /**
     * 樣例快照：設計器儲存的真實快照；帶圖表、圖片、跨表公式的兩張表；樣式、邊框、富文字、隱藏行；大量合併；凍結與公式；
     * 條件格式、資料驗證、篩選與超連結；裁剪過的圖片
     */
    static Stream<String> snapshotFixtures() {
        return Stream.of("ajreport/excel/univer-saved-snapshot.json", "ajreport/excel/snapshot/sales-chart-image.json",
                "ajreport/excel/snapshot/styles-rich.json", "ajreport/excel/snapshot/merged-tall.json",
                "ajreport/excel/snapshot/frozen-hidden-formula.json", "ajreport/excel/snapshot/features.json",
                "ajreport/excel/snapshot/cropped-image.json");
    }

    /**
     * 樣例快照讀成內部模型
     */
    static List<JSONObject> readSheets(String resource) {
        return AjUniverSnapshotReader.read(AjUniverSnapshotUtil.parse(ResourceUtil.readUtf8Str(resource)));
    }

    /**
     * 內部模型寫成快照，並把公式放回 f：寫出器只有預覽這一種寫法（公式格只帶值，公式文字在 custom.ajFormula），
     * 放回之後與設計器儲存的範本同形，可以再讀一遍比較
     */
    private static JSONObject write(List<JSONObject> sheets) {
        JSONObject snapshot = AjUniverSnapshotWriter.writePreview(sheets);
        for (Object sheet : snapshot.getJSONObject("sheets").values()) {
            JSONObject cellData = ((JSONObject) sheet).getJSONObject("cellData");
            if (cellData == null) {
                continue;
            }
            for (Object row : cellData.values()) {
                for (Object item : ((JSONObject) row).values()) {
                    JSONObject cell = (JSONObject) item;
                    JSONObject custom = cell.getJSONObject("custom");
                    if (custom != null && custom.get(AjUniverSnapshotUtil.KEY_PREVIEW_FORMULA) != null) {
                        cell.put("f", custom.remove(AjUniverSnapshotUtil.KEY_PREVIEW_FORMULA));
                        if (custom.isEmpty()) {
                            cell.remove("custom");
                        }
                    }
                }
            }
        }
        return snapshot;
    }

    /**
     * 快照 → 內部模型 → 快照（JSON 文字）→ 內部模型
     */
    private static List<JSONObject> roundTrip(String resource) {
        String content = JSON.toJSONString(write(readSheets(resource)));
        return AjUniverSnapshotReader.read(AjUniverSnapshotUtil.parse(content));
    }

    @ParameterizedTest
    @MethodSource("snapshotFixtures")
    void testRoundTrip_exportedXlsxUnchanged(String resource) throws IOException {
        // 準備引數：同一份快照各讀一次，匯出會改寫工作表物件
        byte[] expected = AjXlsExportUtil.toXlsxBytes(readSheets(resource));

        // 呼叫：讀入、寫出、再讀入之後匯出
        byte[] actual = AjXlsExportUtil.toXlsxBytes(roundTrip(resource));

        // 斷言：逐格相同
        AjXlsxAssert.assertSameWorkbook(expected, actual, resource);
    }

    @ParameterizedTest
    @MethodSource("snapshotFixtures")
    void testRoundTrip_previewWorkbookUnchanged(String resource) throws IOException {
        // 準備引數：PDF、Word 用的工作簿（隱式對齊等口徑與 xlsx 不同），重算公式後比較
        List<JSONObject> direct = readSheets(resource);
        List<JSONObject> converted = roundTrip(resource);
        AjXlsExportUtil.recalculateFormulas(direct);
        AjXlsExportUtil.recalculateFormulas(converted);

        // 呼叫
        byte[] expected;
        byte[] actual;
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = AjXlsExportUtil.buildPdfWorkbook(direct)) {
            expected = toBytes(workbook);
        }
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = AjXlsExportUtil.buildPdfWorkbook(converted)) {
            actual = toBytes(workbook);
        }

        // 斷言
        AjXlsxAssert.assertSameWorkbook(expected, actual, resource);
    }

    private static byte[] toBytes(org.apache.poi.xssf.usermodel.XSSFWorkbook workbook) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        workbook.write(out);
        return out.toByteArray();
    }

    @ParameterizedTest
    @MethodSource("snapshotFixtures")
    void testRoundTrip_secondPassStable(String resource) {
        // 準備引數：第一遍 快照 → 內部模型 → 快照
        String first = JSON.toJSONString(write(readSheets(resource)));

        // 呼叫：第二、三遍
        String second = JSON.toJSONString(write(
                AjUniverSnapshotReader.read(AjUniverSnapshotUtil.parse(first))));
        String third = JSON.toJSONString(write(
                AjUniverSnapshotReader.read(AjUniverSnapshotUtil.parse(second))));

        // 斷言：讀回再寫出不再變化（第一遍會把樣式編號重排、把常規對齊寫成顯式對齊等，之後穩定）
        assertEquals(second, third, resource);
    }

    @Test
    void testRead_univerSavedSnapshot() {
        // 準備引數：真實 Univer 1.6.2 的 save() 結果（瀏覽器裡編輯後儲存，見 fable-delivery/progress.md）
        JSONObject snapshot = AjUniverSnapshotUtil.parse(ResourceUtil.readUtf8Str("ajreport/excel/univer-saved-snapshot.json"));

        // 呼叫
        List<JSONObject> sheets = AjUniverSnapshotReader.read(snapshot);

        // 斷言：工作表
        assertEquals(1, sheets.size());
        JSONObject sheet = sheets.get(0);
        assertEquals("銷售", sheet.getString("name"));
        assertEquals(30, sheet.getIntValue("row"));
        assertEquals(12, sheet.getIntValue("column"));
        assertEquals(23, sheet.getIntValue("defaultRowHeight"), "快照的 24 是整格間距，內部模型不含 1 畫素網格線");
        assertEquals(87, sheet.getIntValue("defaultColWidth"));
        // 斷言：檢視設定回到第一個工作表
        assertEquals("landscape", sheet.getJSONObject("ajViewConfig").getString("pageOrientation"));
        assertTrue(sheet.getJSONObject("ajViewConfig").getBooleanValue("hideHeaders"));
        // 斷言：合併，左上角帶 rs、cs；被蓋住的格在快照裡沒有內容，不補單元格
        JSONObject config = sheet.getJSONObject("config");
        assertEquals("{\"r\":0,\"c\":0,\"rs\":1,\"cs\":3}", com.alibaba.fastjson2.JSON.toJSONString(config.getJSONObject("merge").get("0_0")));
        assertEquals("{\"r\":0,\"c\":0,\"rs\":1,\"cs\":3}", com.alibaba.fastjson2.JSON.toJSONString(cell(sheet, 0, 0).getJSONObject("mc")));
        assertEquals(14, sheet.getJSONArray("celldata").size());
        // 斷言：行高、列寬、隱藏行
        assertEquals(31, config.getJSONObject("rowlen").getIntValue("1"));
        assertEquals(139, config.getJSONObject("columnlen").getIntValue("2"));
        assertTrue(config.getJSONObject("rowhidden").containsKey("8"));
        // 斷言：值、型別、樣式
        JSONObject title = cell(sheet, 0, 0);
        assertEquals("銷售明細", title.getString("v"));
        assertEquals(1, title.getIntValue("bl"));
        assertEquals(14, title.getIntValue("fs"));
        assertEquals(0, title.getIntValue("ht"), "Univer 的居中 2 是內部模型的 0");
        assertFalse(title.containsKey("vt"), "工作表預設垂直居中，是內部模型的預設值，不寫");
        assertEquals("#ddeeff", cell(sheet, 1, 1).getString("bg"));
        JSONObject amount = cell(sheet, 2, 2);
        assertEquals("#{sales.amount}", amount.getString("v"));
        assertEquals("#,##0.00", amount.getJSONObject("ct").getString("fa"));
        assertEquals("#ff0000", amount.getString("fc"));
        assertEquals("宋體", amount.getString("ff"));
        assertEquals(12.5, cell(sheet, 5, 0).getDoubleValue("v"));
        assertEquals("n", cell(sheet, 5, 0).getJSONObject("ct").getString("t"));
        assertEquals(Boolean.TRUE, cell(sheet, 5, 1).get("v"));
        assertEquals(1, cell(sheet, 5, 2).getIntValue("vt"), "靠上");
        assertEquals(2, cell(sheet, 5, 2).getIntValue("tb"), "自動換行");
        // 斷言：擴充套件屬性
        assertEquals("v", cell(sheet, 2, 0).getString("expand"));
        assertEquals("1", cell(sheet, 2, 0).getString("group"));
        assertEquals("1", cell(sheet, 3, 0).getString("auto"));
        // 斷言：公式與計算鏈
        assertEquals("=SUM(B3:B3)", cell(sheet, 3, 1).getString("f"));
        assertEquals("=SUM(C3)", cell(sheet, 3, 2).getString("f"));
        assertEquals(2, sheet.getJSONArray("calcChain").size());
        // 斷言：富文字
        assertEquals("[{\"v\":\"粗體\",\"bl\":1,\"fc\":\"#ff0000\"},{\"v\":\"普通\"}]",
                com.alibaba.fastjson2.JSON.toJSONString(cell(sheet, 6, 0).getJSONObject("ct").getJSONArray("s")));
        assertEquals("inlineStr", cell(sheet, 6, 0).getJSONObject("ct").getString("t"));
        // 斷言：邊框攤成單格條目，表頭三格各四條邊
        JSONArray borderInfo = config.getJSONArray("borderInfo");
        assertEquals(3, borderInfo.size());
        JSONObject border = borderInfo.getJSONObject(0).getJSONObject("value");
        assertEquals(1, border.getIntValue("row_index"));
        assertEquals(1, border.getJSONObject("l").getIntValue("style"));
        assertEquals("#000000", border.getJSONObject("b").getString("color"));
        // 斷言：圖片、圖表，畫素位置原樣
        JSONObject image = (JSONObject) sheet.getJSONObject("images").values().iterator().next();
        assertTrue(image.getString("src").startsWith("data:image/png;base64,"));
        assertEquals(2, image.getJSONObject("default").getIntValue("width"));
        JSONObject chart = sheet.getJSONArray("chart").getJSONObject(0);
        assertEquals("chart_fx", chart.getString("chart_id"));
        assertEquals(374, chart.getIntValue("left"), "快照裡快取的 420 含行號欄的 46 畫素；內部模型從 A1 的左上角算起");
        assertEquals(140, chart.getIntValue("top"), "同理，160 含列標欄的 20 畫素");
        assertEquals(400, chart.getIntValue("width"));
        assertEquals("echarts|column|default", chart.getJSONObject("chartOptions").getString("chartAllType"));
    }

    @Test
    void testRead_univerSavedSnapshot_writeBackKeepsUniverContent() {
        // 準備引數
        JSONObject snapshot = AjUniverSnapshotUtil.parse(ResourceUtil.readUtf8Str("ajreport/excel/univer-saved-snapshot.json"));

        // 呼叫：讀入再寫出（預覽走的路徑，這裡不展開資料）
        JSONObject written = write(
                AjUniverSnapshotReader.read(snapshot));

        // 斷言：凍結、工作表預設樣式、其他外掛的資源、格式版本標記都還在
        AjUniverSnapshotUtil.validate(written);
        JSONObject sheet = written.getJSONObject("sheets").getJSONObject("s1");
        assertEquals(snapshot.getJSONObject("sheets").getJSONObject("s1").getJSONObject("freeze"), sheet.getJSONObject("freeze"));
        assertEquals(2, sheet.getJSONObject("defaultStyle").getIntValue("vt"));
        assertEquals(24, sheet.getIntValue("defaultRowHeight"));
        assertEquals(88, sheet.getIntValue("defaultColumnWidth"));
        assertEquals(snapshot.getJSONArray("resources").size(), written.getJSONArray("resources").size());
        assertEquals("landscape", written.getJSONObject("custom").getJSONObject("ajViewConfig").getString("pageOrientation"));
        // 斷言：單元格、合併、行列與原快照一致（樣式編號會重排，按樣式內容比較）。
        // 這個工作表沒有預設水平對齊，沒設對齊的數值、邏輯值在 Univer 裡按「常規」顯示為靠右、居中；讀入時把它寫成顯式的對齊
        //（匯出才能與顯示一致），所以寫回後這些格多了顯式的靠右（3）、居中（2），顯示不變。比較前把原快照按同樣的規則補上
        assertEquals(resolveStyles(snapshot, "s1", true), resolveStyles(written, "s1", false));
        assertEquals(mergeKeys(snapshot.getJSONObject("sheets").getJSONObject("s1").getJSONArray("mergeData")), mergeKeys(sheet.getJSONArray("mergeData")));
        assertEquals(snapshot.getJSONObject("sheets").getJSONObject("s1").getJSONObject("rowData"), sheet.getJSONObject("rowData"));
        assertEquals(snapshot.getJSONObject("sheets").getJSONObject("s1").getJSONObject("columnData"), sheet.getJSONObject("columnData"));
        // 斷言：圖片、圖表的位置與內容不變
        JSONObject before = drawingData(snapshot);
        JSONObject after = drawingData(written);
        assertEquals(before.keySet(), after.keySet());
        for (String id : before.keySet()) {
            assertEquals(before.getJSONObject(id).getJSONObject("transform").getDoubleValue("left"),
                    after.getJSONObject(id).getJSONObject("transform").getDoubleValue("left"), id);
            assertEquals(before.getJSONObject(id).getJSONObject("transform").getDoubleValue("top"),
                    after.getJSONObject(id).getJSONObject("transform").getDoubleValue("top"), id);
            assertEquals(before.getJSONObject(id).getJSONObject("axisAlignSheetTransform").getJSONObject("from"),
                    after.getJSONObject(id).getJSONObject("axisAlignSheetTransform").getJSONObject("from"), id + " 的起點錨點");
            assertEquals(before.getJSONObject(id).get("data"), after.getJSONObject(id).get("data"), id);
            assertEquals(before.getJSONObject(id).get("source"), after.getJSONObject(id).get("source"), id);
        }
    }

    /**
     * 單元格矩陣裡的樣式編號換成樣式內容，去掉 Univer 的展示快取類欄位，便於比較兩份快照
     */
    private static String resolveStyles(JSONObject snapshot, String sheetId, boolean explicitGeneralAlign) {
        JSONObject styles = snapshot.getJSONObject("styles");
        JSONObject cellData = (JSONObject) AjUniverSnapshotUtil.copy(snapshot.getJSONObject("sheets").getJSONObject(sheetId).getJSONObject("cellData"));
        java.util.TreeMap<String, Object> sorted = new java.util.TreeMap<>();
        for (String r : cellData.keySet()) {
            JSONObject row = cellData.getJSONObject(r);
            for (String c : row.keySet()) {
                JSONObject cell = row.getJSONObject(c);
                JSONObject style = cell.get("s") instanceof String
                        ? (JSONObject) AjUniverSnapshotUtil.copy(styles.getJSONObject(cell.getString("s"))) : new JSONObject();
                style.remove("stf");
                if (explicitGeneralAlign && !style.containsKey("ht") && cell.get("v") != null && cell.getIntValue("t") != 1) {
                    style.put("ht", cell.getIntValue("t") == 3 ? 2 : 3);
                }
                if (!style.isEmpty()) {
                    cell.put("s", sorted(style));
                }
                cell.remove("si"); // 共享公式編號：讀入時已還原成公式文字
                JSONObject document = cell.getJSONObject("p");
                if (document != null) { // 富文字只比較文字與文字區間
                    JSONObject body = document.getJSONObject("body");
                    cell.put("p", body.getString("dataStream") + body.getJSONArray("textRuns"));
                }
                sorted.put(r + "_" + c, new java.util.TreeMap<>(cell));
            }
        }
        return JSON.toJSONString(sorted);
    }

    /**
     * 物件的鍵逐層排序，比較時不受鍵順序影響
     */
    private static Object sorted(Object value) {
        if (value instanceof java.util.Map) {
            java.util.TreeMap<String, Object> map = new java.util.TreeMap<>();
            for (java.util.Map.Entry<?, ?> entry : ((java.util.Map<?, ?>) value).entrySet()) {
                map.put(String.valueOf(entry.getKey()), sorted(entry.getValue()));
            }
            return map;
        }
        return value;
    }

    private static List<String> mergeKeys(JSONArray mergeData) {
        List<String> keys = new ArrayList<>();
        for (int i = 0; i < mergeData.size(); i++) {
            JSONObject range = mergeData.getJSONObject(i);
            keys.add(range.get("startRow") + "," + range.get("endRow") + "," + range.get("startColumn") + "," + range.get("endColumn"));
        }
        return keys;
    }

    private static JSONObject drawingData(JSONObject snapshot) {
        for (Object item : snapshot.getJSONArray("resources")) {
            JSONObject resource = (JSONObject) item;
            if ("SHEET_DRAWING_PLUGIN".equals(resource.get("name"))) {
                return JSON.parseObject(resource.getString("data")).getJSONObject("s1").getJSONObject("data");
            }
        }
        return new JSONObject();
    }

    private static JSONObject cell(JSONObject sheet, int r, int c) {
        for (Object item : sheet.getJSONArray("celldata")) {
            JSONObject cell = (JSONObject) item;
            if (cell.getIntValue("r") == r && cell.getIntValue("c") == c) {
                return cell.getJSONObject("v");
            }
        }
        return fail("沒有單元格 " + r + "," + c);
    }

    @Test
    void testWritePreview_formulaCellsCarryValuesOnly() {
        // 準備引數：公式格帶重算後的值
        List<JSONObject> sheets = com.alibaba.fastjson2.JSON.parseArray("[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":3,\"m\":\"3\",\"f\":\"=1+2\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"#VALUE!\",\"m\":\"#VALUE!\",\"f\":\"=NOPE()\"}}]}]", JSONObject.class);

        // 呼叫
        JSONObject preview = AjUniverSnapshotWriter.writePreview(sheets);

        // 斷言：預覽不帶公式，只有值，公式文字在 custom 裡供檢視
        JSONObject previewRow = preview.getJSONObject("sheets").getJSONObject("sheet-1").getJSONObject("cellData").getJSONObject("0");
        assertFalse(previewRow.getJSONObject("0").containsKey("f"));
        assertEquals("=1+2", previewRow.getJSONObject("0").getJSONObject("custom").getString("ajFormula"));
        assertEquals(3, previewRow.getJSONObject("0").getIntValue("v"));
        assertEquals("#VALUE!", previewRow.getJSONObject("1").getString("v"));
    }

    @Test
    void testRead_withoutSheetDefault_verticalBottom() {
        // 準備引數：Univer 裡新加的工作表沒有預設樣式，沒設定垂直對齊的單元格顯示為靠下
        JSONObject snapshot = JSON.parseObject("{\"id\":\"w\",\"sheetOrder\":[\"a\"],\"styles\":{},\"custom\":{\"ajFormat\":{\"type\":\"univer\",\"version\":1}},"
                + "\"sheets\":{\"a\":{\"id\":\"a\",\"name\":\"A\",\"cellData\":{\"0\":{\"0\":{\"v\":\"x\",\"t\":1},\"1\":{\"v\":\"y\",\"t\":1,\"s\":{\"vt\":2}}}}}}}");

        // 呼叫
        List<JSONObject> sheets = AjUniverSnapshotReader.read(snapshot);

        // 斷言：沒設定的按 Univer 的靠下寫成 2；顯式居中寫成 0（工作表沒有預設居中，不能省，否則寫回後會變成靠下）
        assertEquals(2, cell(sheets.get(0), 0, 0).getIntValue("vt"));
        assertEquals(0, cell(sheets.get(0), 0, 1).get("vt"));
        // 斷言：水平對齊同理，這個工作表沒有預設水平對齊：文字靠左是預設不寫
        assertFalse(cell(sheets.get(0), 0, 0).containsKey("ht"));
    }

    @Test
    void testRead_withoutSheetDefault_generalAlignByValueType() {
        // 準備引數：沒有預設樣式的工作表裡，數值、邏輯值、文字都沒設水平對齊；另一個工作表預設靠左（遷移來的、設計器新建的）
        String cells = "{\"0\":{\"0\":{\"v\":12.5,\"t\":2},\"1\":{\"v\":1,\"t\":3},\"2\":{\"v\":\"文字\",\"t\":1},\"3\":{\"v\":7,\"t\":2,\"s\":{\"ht\":1}}}}";
        JSONObject snapshot = JSON.parseObject("{\"id\":\"w\",\"sheetOrder\":[\"a\",\"b\"],\"styles\":{},\"custom\":{\"ajFormat\":{\"type\":\"univer\",\"version\":1}},"
                + "\"sheets\":{\"a\":{\"id\":\"a\",\"name\":\"A\",\"cellData\":" + cells + "},"
                + "\"b\":{\"id\":\"b\",\"name\":\"B\",\"defaultStyle\":{\"vt\":2,\"ht\":1},\"cellData\":" + cells + "}}}");

        // 呼叫
        List<JSONObject> sheets = AjUniverSnapshotReader.read(snapshot);

        // 斷言：沒有預設水平對齊時，數值靠右、邏輯值居中、文字不寫（靠左）、顯式靠左保留，匯出與 Univer 裡看到的一致
        assertEquals(2, cell(sheets.get(0), 0, 0).get("ht"));
        assertEquals(0, cell(sheets.get(0), 0, 1).get("ht"));
        assertFalse(cell(sheets.get(0), 0, 2).containsKey("ht"));
        assertEquals(1, cell(sheets.get(0), 0, 3).get("ht"));
        // 斷言：工作表預設靠左時不換算，匯出仍按沒有設定處理
        assertFalse(cell(sheets.get(1), 0, 0).containsKey("ht"));
        assertFalse(cell(sheets.get(1), 0, 1).containsKey("ht"));
        assertEquals(1, cell(sheets.get(1), 0, 3).get("ht"));
    }

    @Test
    void testParse_invalid() {
        // 呼叫並斷言：頂層是陣列（如改造前的工作表陣列）、沒有格式版本標記、版本不認識、工作表缺失
        assertEquals("頂層不是 JSON 物件", assertThrows(IllegalArgumentException.class,
                () -> AjUniverSnapshotUtil.parse("[{\"name\":\"s\"}]")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> AjUniverSnapshotUtil.parse("{bad"));
        assertThrows(IllegalArgumentException.class, () -> AjUniverSnapshotUtil.parse("\"text\""));
        assertThrows(IllegalArgumentException.class, () -> AjUniverSnapshotUtil.parse("{\"sheetOrder\":[\"a\"],\"sheets\":{\"a\":{}}}"));
        assertThrows(IllegalArgumentException.class, () -> AjUniverSnapshotUtil.parse(
                "{\"custom\":{\"ajFormat\":{\"type\":\"univer\",\"version\":2}},\"sheetOrder\":[\"a\"],\"sheets\":{\"a\":{}}}"));
        assertThrows(IllegalArgumentException.class, () -> AjUniverSnapshotUtil.parse(
                "{\"custom\":{\"ajFormat\":{\"type\":\"univer\",\"version\":1}},\"sheetOrder\":[\"a\",\"b\"],\"sheets\":{\"a\":{}}}"));
        assertThrows(IllegalArgumentException.class, () -> AjUniverSnapshotUtil.parse(
                "{\"custom\":{\"ajFormat\":{\"type\":\"univer\",\"version\":1}},\"sheetOrder\":[],\"sheets\":{}}"));
        // 斷言：合法的最小快照
        assertNotNull(AjUniverSnapshotUtil.parse(
                "{\"custom\":{\"ajFormat\":{\"type\":\"univer\",\"version\":1}},\"sheetOrder\":[\"a\"],\"sheets\":{\"a\":{}}}"));
    }

    @Test
    void testShiftFormula() {
        // 呼叫並斷言：相對引用平移，絕對引用、字串、函式名、帶引號的工作表名不動
        assertEquals("=A8*2", AjUniverSnapshotReader.shiftFormula("=A7*2", 1, 0));
        assertEquals("=SUM(C3:C9)+$B$1+B$1+$A3", AjUniverSnapshotReader.shiftFormula("=SUM(B2:B8)+$B$1+A$1+$A2", 1, 1));
        assertEquals("=IF(B2>0,\"A1\",LOG10(B2))", AjUniverSnapshotReader.shiftFormula("=IF(A1>0,\"A1\",LOG10(A1))", 1, 1));
        assertEquals("='Sheet A1'!B3+Sheet2!B3", AjUniverSnapshotReader.shiftFormula("='Sheet A1'!A2+Sheet2!A2", 1, 1));
        assertEquals("=#REF!+1", AjUniverSnapshotReader.shiftFormula("=A1+1", -1, 0));
        assertEquals("=A1", AjUniverSnapshotReader.shiftFormula("=A1", 0, 0));
        // 結構化引用裡的列名不是單元格引用
        assertEquals("=SUM(Table1[Q1])+A2", AjUniverSnapshotReader.shiftFormula("=SUM(Table1[Q1])+A1", 1, 0));
    }

    @Test
    void testRoundTrip_rowColumnDefaultStyleIds() {
        // 準備引數：真實 Univer 快照上加整行樣式、整列樣式、工作表預設樣式，都用樣式編號；列樣式與行樣式內容相同、鍵的先後不同
        JSONObject snapshot = JSON.parseObject(ResourceUtil.readUtf8Str("ajreport/excel/univer-saved-snapshot.json"));
        String sheetId = snapshot.getJSONArray("sheetOrder").getString(0);
        JSONObject sheet = snapshot.getJSONObject("sheets").getJSONObject(sheetId);
        snapshot.getJSONObject("styles").put("wholeRowBg", JSON.parseObject("{\"bg\":{\"rgb\":\"#123456\"},\"bl\":1}"));
        snapshot.getJSONObject("styles").put("wholeColumnBg", JSON.parseObject("{\"bl\":1,\"bg\":{\"rgb\":\"#123456\"}}"));
        snapshot.getJSONObject("styles").put("sheetDefault", JSON.parseObject("{\"vt\":2,\"ht\":1,\"fs\":12}"));
        if (sheet.getJSONObject("rowData") == null) {
            sheet.put("rowData", new JSONObject());
        }
        if (sheet.getJSONObject("columnData") == null) {
            sheet.put("columnData", new JSONObject());
        }
        sheet.getJSONObject("rowData").put("40", JSON.parseObject("{\"s\":\"wholeRowBg\"}"));
        sheet.getJSONObject("rowData").put("41", JSON.parseObject("{\"s\":\"missing\",\"h\":30}"));
        sheet.getJSONObject("columnData").put("20", JSON.parseObject("{\"s\":\"wholeColumnBg\"}"));
        sheet.put("defaultStyle", "sheetDefault");

        // 呼叫：讀成內部模型再寫出（預覽、範本兩種）
        for (boolean preview : new boolean[]{true, false}) {
            List<JSONObject> internal = AjUniverSnapshotReader.read(snapshot);
            JSONObject written = preview ? AjUniverSnapshotWriter.writePreview(internal) : write(internal);

            // 斷言：行、列、預設樣式仍是編號，都能在新的樣式表裡查到，內容不變；內容相同的行列樣式共用一個編號；查不到的編號去掉
            JSONObject styles = written.getJSONObject("styles");
            JSONObject out = written.getJSONObject("sheets").getJSONObject(sheetId);
            String rowStyle = out.getJSONObject("rowData").getJSONObject("40").getString("s");
            String columnStyle = out.getJSONObject("columnData").getJSONObject("20").getString("s");
            assertEquals(sorted(JSON.parseObject("{\"bg\":{\"rgb\":\"#123456\"},\"bl\":1}")), sorted(styles.get(rowStyle)));
            assertEquals(rowStyle, columnStyle, "內容相同的樣式只存一份");
            assertTrue(out.get("defaultStyle") instanceof String, "預設樣式仍是編號");
            assertEquals(sorted(JSON.parseObject("{\"vt\":2,\"ht\":1,\"fs\":12}")), sorted(styles.get(out.getString("defaultStyle"))));
            assertFalse(out.getJSONObject("rowData").getJSONObject("41").containsKey("s"));
            assertFalse(out.containsKey("ajStyleRef"));
            // 斷言：快照裡所有的樣式編號都查得到
            for (Object row : out.getJSONObject("cellData").values()) {
                for (Object cell : ((JSONObject) row).values()) {
                    Object s = ((JSONObject) cell).get("s");
                    assertTrue(!(s instanceof String) || styles.containsKey(s), "單元格樣式 " + s);
                }
            }
            // 斷言：再讀再寫不變
            JSONObject again = write(AjUniverSnapshotReader.read(AjUniverSnapshotUtil.parse(JSON.toJSONString(write(internal)))));
            assertEquals(JSON.toJSONString(write(internal)), JSON.toJSONString(again));
        }
    }

    @Test
    void testRoundTrip_featureResourcesAndHyperlink() throws IOException {
        // 準備引數：帶條件格式、資料驗證、篩選三種資源的快照，F1 是帶超連結的文字
        String resource = "ajreport/excel/snapshot/features.json";
        JSONObject snapshot = AjUniverSnapshotUtil.parse(ResourceUtil.readUtf8Str(resource));

        // 呼叫：讀成內部模型再寫出（預覽走的路徑）
        List<JSONObject> internal = readSheets(resource);
        JSONObject written = AjUniverSnapshotWriter.writePreview(internal);

        // 斷言：三種資源原樣帶出
        for (String name : new String[]{"SHEET_CONDITIONAL_FORMATTING_PLUGIN", "SHEET_DATA_VALIDATION_PLUGIN", "SHEET_FILTER_PLUGIN"}) {
            assertEquals(resource(snapshot, name), resource(written, name), name);
        }
        assertEquals(3, resource(written, "SHEET_CONDITIONAL_FORMATTING_PLUGIN").getJSONArray("s1").size());
        assertEquals(3, resource(written, "SHEET_DATA_VALIDATION_PLUGIN").getJSONArray("s1").size());
        // 斷言：超連結在內部模型裡是普通文字（匯出不變成富文字），寫出後連結區間還在、覆蓋整段文字
        JSONObject link = cell(readSheets(resource).get(0), 0, 5);
        assertEquals("官網", link.get("v"));
        assertNotEquals("inlineStr", link.getJSONObject("ct").getString("t"));
        JSONObject body = written.getJSONObject("sheets").getJSONObject("s1").getJSONObject("cellData").getJSONObject("0")
                .getJSONObject("5").getJSONObject("p").getJSONObject("body");
        assertEquals("官網\r\n", body.getString("dataStream"));
        JSONObject range = body.getJSONArray("customRanges").getJSONObject(0);
        assertEquals(0, range.getIntValue("startIndex"));
        assertEquals(1, range.getIntValue("endIndex"));
        assertEquals("https://example.com/a?b=1", range.getJSONObject("properties").getString("url"));
        // 斷言：匯出的 xlsx 裡這一格是文字「官網」
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook(
                new java.io.ByteArrayInputStream(AjXlsExportUtil.toXlsxBytes(readSheets(resource))))) {
            assertEquals("官網", workbook.getSheetAt(0).getRow(0).getCell(5).getStringCellValue());
        }
    }

    @Test
    void testRoundTrip_croppedImage() throws IOException {
        // 準備引數：快照裡裁剪過的圖片：繪圖項的位置是可見區域 120×60，裁剪框是整張圖在四邊各超出的畫素（Univer 的口徑）
        String resource = "ajreport/excel/snapshot/cropped-image.json";
        JSONObject drawing = drawingData(AjUniverSnapshotUtil.parse(ResourceUtil.readUtf8Str(resource))).getJSONObject("img1");
        assertEquals(120d, drawing.getJSONObject("transform").getDoubleValue("width"));
        assertEquals("{\"bottom\":30,\"left\":20,\"right\":60,\"top\":10}", JSON.toJSONString(sorted(drawing.getJSONObject("srcRect"))));

        // 呼叫
        List<JSONObject> sheets = readSheets(resource);

        // 斷言：內部模型裡是整張圖 200×100 放在 (50,40)，可見區域是其中 (20,10) 起的 120×60
        JSONObject image = sheets.get(0).getJSONObject("images").getJSONObject("img1");
        assertEquals(200d, image.getJSONObject("default").getDoubleValue("width"));
        assertEquals(100d, image.getJSONObject("default").getDoubleValue("height"));
        assertEquals(50d, image.getJSONObject("default").getDoubleValue("left"));
        assertEquals(40d, image.getJSONObject("default").getDoubleValue("top"));
        assertEquals(120d, image.getJSONObject("crop").getDoubleValue("width"));
        assertEquals(20d, image.getJSONObject("crop").getDoubleValue("offsetLeft"));
        assertEquals(10d, image.getJSONObject("crop").getDoubleValue("offsetTop"));
        // 斷言：寫出後裁剪框不變
        assertEquals(sorted(drawing.getJSONObject("srcRect")),
                sorted(drawingData(AjUniverSnapshotWriter.writePreview(readSheets(resource))).getJSONObject("img1").getJSONObject("srcRect")));
        // 斷言：匯出的 xlsx 帶裁剪比例
        byte[] exported = AjXlsExportUtil.toXlsxBytes(sheets);
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(exported))) {
            String description = AjXlsxAssert.describe(workbook);
            assertTrue(description.contains("l=\"10000\"") && description.contains("t=\"10000\"")
                    && description.contains("r=\"30000\"") && description.contains("b=\"30000\""), "匯出的裁剪比例\n" + description);
        }
        // 斷言：匯出的檔案再匯入，裁剪仍在，再匯出相同
        JSONObject imported = AjXlsxSnapshotImporter.importXlsx(exported);
        JSONObject importedDrawing = JSON.parseObject(((JSONObject) imported.getJSONArray("resources").get(0)).getString("data"))
                .getJSONObject("sheet-1").getJSONObject("data");
        JSONObject importedRect = ((JSONObject) importedDrawing.values().iterator().next()).getJSONObject("srcRect");
        assertEquals(20d, importedRect.getDoubleValue("left"), 0.01);
        assertEquals(60d, importedRect.getDoubleValue("right"), 0.01);
        AjXlsxAssert.assertSameWorkbook(exported, AjXlsExportUtil.toXlsxBytes(
                AjUniverSnapshotReader.read(imported)), "裁剪過的圖片匯出後再匯入");
    }

    private static JSONObject resource(JSONObject snapshot, String name) {
        for (Object item : snapshot.getJSONArray("resources")) {
            if (name.equals(((JSONObject) item).get("name"))) {
                return JSON.parseObject(((JSONObject) item).getString("data"));
            }
        }
        return fail("沒有資源 " + name);
    }

}
