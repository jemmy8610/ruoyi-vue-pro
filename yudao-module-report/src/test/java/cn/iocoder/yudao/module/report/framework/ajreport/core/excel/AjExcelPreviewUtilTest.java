package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// TODO @AI：AjExcelPreviewUtil 所愛 的 Test 噢。DONE：本類即 AjExcelPreviewUtil 對應的測試類，用例都只測它的 applyLineBreaks、lineBreaks、lineHeight，保持原位
/**
 * {@link AjExcelPreviewUtil} 的單元測試：預覽裡單元格換行的顯示（上游 ICC9BM、ICCAAJ）
 *
 * @author 芋道原始碼
 */
public class AjExcelPreviewUtilTest {

    private static List<JSONObject> sheets(String extra, String... cells) {
        String json = "[{\"name\":\"s\"," + (extra == null ? "" : extra + ",")
                + "\"celldata\":[" + String.join(",", cells) + "]}]";
        return new ArrayList<>(JSON.parseArray(json).toJavaList(JSONObject.class));
    }

    private static JSONObject v(List<JSONObject> sheets, int index) {
        return sheets.get(0).getJSONArray("celldata").getJSONObject(index).getJSONObject("v");
    }

    private static JSONObject rowLen(List<JSONObject> sheets) {
        return sheets.get(0).getJSONObject("config").getJSONObject("rowlen");
    }

    @Test
    public void testApplyLineBreaks_plainTextToInlineStr() {
        // 準備引數：CRLF（自動換行、帶字型）、LF（未設 tb）、單獨的 CR、單行文字
        List<JSONObject> sheets = sheets(null,
                "{\"r\":1,\"c\":0,\"v\":{\"v\":\"甲行\\r\\n乙行\\r\\n丙行\",\"m\":\"甲行\\r\\n乙行\\r\\n丙行\",\"tb\":\"2\",\"fs\":12,\"bl\":1,\"fc\":\"#ff0000\",\"ct\":{\"fa\":\"General\",\"t\":\"g\"}}}",
                "{\"r\":2,\"c\":1,\"v\":{\"v\":\"一\\n二\",\"m\":\"一\\n二\"}}",
                "{\"r\":3,\"c\":0,\"v\":{\"v\":\"a\\rb\"}}",
                "{\"r\":4,\"c\":0,\"v\":{\"v\":\"單行\",\"m\":\"單行\"}}");

        // 呼叫
        AjExcelPreviewUtil.applyLineBreaks(sheets);

        // 斷言：轉成一段富文字，換行統一為 \r\n，字型同單元格，格式 fa 為文字（Luckysheet 才保留富文字），v、m 原樣保留
        JSONObject first = v(sheets, 0);
        assertEquals("inlineStr", first.getJSONObject("ct").getString("t"));
        assertEquals("@", first.getJSONObject("ct").getString("fa"));
        JSONObject run = first.getJSONObject("ct").getJSONArray("s").getJSONObject(0);
        assertEquals("甲行\r\n乙行\r\n丙行", run.getString("v"));
        assertEquals(12, run.getIntValue("fs"));
        assertEquals(1, run.getIntValue("bl"));
        assertEquals("#ff0000", run.getString("fc"));
        assertEquals("甲行\r\n乙行\r\n丙行", first.getString("v"));
        JSONObject second = v(sheets, 1);
        assertEquals("一\r\n二", second.getJSONObject("ct").getJSONArray("s").getJSONObject(0).getString("v"));
        assertEquals(AjExcelPreviewUtil.DEFAULT_FONT_SIZE, second.getJSONObject("ct").getJSONArray("s").getJSONObject(0).getIntValue("fs"));
        assertEquals("@", second.getJSONObject("ct").getString("fa"));
        assertEquals("一\n二", second.getString("v"));
        assertEquals("一\n二", second.getString("m"));
        JSONObject third = v(sheets, 2);
        assertEquals("a\r\nb", third.getJSONObject("ct").getJSONArray("s").getJSONObject(0).getString("v"));
        assertEquals("a\rb", third.getString("v"));
        assertNull(v(sheets, 3).get("ct"));
        // 斷言：按行數撐高：3 行 12 號、2 行 10 號；單行的不寫
        assertEquals(AjExcelPreviewUtil.lineHeight(12) * 3 + 4, rowLen(sheets).getIntValue("1"));
        assertEquals(AjExcelPreviewUtil.lineHeight(10) * 2 + 4, rowLen(sheets).getIntValue("2"));
        assertEquals(AjExcelPreviewUtil.lineHeight(10) * 2 + 4, rowLen(sheets).getIntValue("3"));
        assertFalse(rowLen(sheets).containsKey("4"));
    }

    @Test
    public void testApplyLineBreaks_keepsExplicitNoWrapAndFormula() {
        // 準備引數：tb 為 1（溢位）、0（截斷）、有公式；另有一個不帶換行的工作表
        List<JSONObject> sheets = sheets("\"config\":{\"rowlen\":{\"0\":40}}",
                "{\"r\":0,\"c\":0,\"v\":{\"v\":\"a\\nb\",\"tb\":\"1\"}}",
                "{\"r\":1,\"c\":0,\"v\":{\"v\":\"a\\r\\nb\",\"tb\":0}}",
                "{\"r\":2,\"c\":0,\"v\":{\"v\":\"a\\nb\",\"f\":\"=A1\"}}");
        sheets.addAll(sheets(null, "{\"r\":0,\"c\":0,\"v\":{\"v\":\"單行\"}}"));

        // 呼叫
        AjExcelPreviewUtil.applyLineBreaks(sheets);

        // 斷言：都不轉、不改行高；沒有換行的工作表不加 config
        for (int i = 0; i < 3; i++) {
            assertNull(v(sheets, i).get("ct"), "第 " + i + " 個");
        }
        assertEquals(1, rowLen(sheets).size());
        assertNull(sheets.get(1).get("config"));
    }

    @Test
    public void testApplyLineBreaks_existingInlineStrAndRowHeight() {
        // 準備引數：已經是富文字（兩段，第二段 14 號帶單獨的 LF）、原行高更高的行、隱藏的行、縱向合併
        List<JSONObject> sheets = sheets("\"config\":{\"rowlen\":{\"1\":200},\"rowhidden\":{\"2\":0}}",
                "{\"r\":0,\"c\":0,\"v\":{\"ct\":{\"t\":\"inlineStr\",\"s\":[{\"v\":\"甲\\r\\n\",\"bl\":1},{\"v\":\"乙\\n丙\",\"fs\":14}]}}}",
                "{\"r\":1,\"c\":0,\"v\":{\"v\":\"a\\nb\"}}",
                "{\"r\":2,\"c\":0,\"v\":{\"v\":\"a\\nb\"}}",
                "{\"r\":3,\"c\":0,\"v\":{\"v\":\"a\\nb\",\"mc\":{\"r\":3,\"c\":0,\"rs\":2,\"cs\":1}}}",
                "{\"r\":4,\"c\":0,\"v\":{\"mc\":{\"r\":3,\"c\":0}}}");

        // 呼叫
        AjExcelPreviewUtil.applyLineBreaks(sheets);

        // 斷言：富文欄位原樣（文字、樣式不改），按 3 行、最大字號 14 撐高
        JSONArray runs = v(sheets, 0).getJSONObject("ct").getJSONArray("s");
        assertEquals(2, runs.size());
        assertEquals("甲\r\n", runs.getJSONObject(0).getString("v"));
        assertEquals(1, runs.getJSONObject(0).getIntValue("bl"));
        assertEquals("乙\n丙", runs.getJSONObject(1).getString("v"));
        assertEquals(AjExcelPreviewUtil.lineHeight(14) * 3 + 4, rowLen(sheets).getIntValue("0"));
        // 斷言：原行高更高的保持；隱藏的行、縱向合併的單元格只轉富文字、不撐高；被合併的格子不動
        assertEquals(200, rowLen(sheets).getIntValue("1"));
        assertFalse(rowLen(sheets).containsKey("2"));
        assertEquals("inlineStr", v(sheets, 3).getJSONObject("ct").getString("t"));
        assertFalse(rowLen(sheets).containsKey("3"));
        assertFalse(rowLen(sheets).containsKey("4"));
        assertNull(v(sheets, 4).get("ct"));
    }

    @Test
    public void testApplyLineBreaks_shiftsChartsAndImagesBelowGrownRow() {
        // 準備引數：第 0 行隱藏（不佔位），第 1 行兩行文字（19 -> 38 畫素）；撐高前第 1 行的下邊緣是 19 + 1 = 20
        List<JSONObject> sheets = sheets("\"config\":{\"rowhidden\":{\"0\":0}},"
                        + "\"chart\":[{\"chart_id\":\"in\",\"top\":5},{\"chart_id\":\"below\",\"top\":20}],"
                        + "\"images\":{\"in\":{\"default\":{\"top\":19.5}},\"below\":{\"default\":{\"top\":60}},"
                        + "\"fixed\":{\"isFixedPos\":true,\"default\":{\"top\":60}}}",
                "{\"r\":1,\"c\":0,\"v\":{\"v\":\"a\\nb\"}}");

        // 呼叫
        AjExcelPreviewUtil.applyLineBreaks(sheets);

        // 斷言：撐高行之下的圖表、圖片下移 19 畫素；撐高行內的、固定位置的不動
        int grow = AjExcelPreviewUtil.lineHeight(10) * 2 + 4 - AjExcelPreviewUtil.DEFAULT_ROW_HEIGHT;
        JSONObject sheet = sheets.get(0);
        assertEquals(5, sheet.getJSONArray("chart").getJSONObject(0).getDoubleValue("top"), 1e-9);
        assertEquals(20 + grow, sheet.getJSONArray("chart").getJSONObject(1).getDoubleValue("top"), 1e-9);
        JSONObject images = sheet.getJSONObject("images");
        assertEquals(19.5, images.getJSONObject("in").getJSONObject("default").getDoubleValue("top"), 1e-9);
        assertEquals(60 + grow, images.getJSONObject("below").getJSONObject("default").getDoubleValue("top"), 1e-9);
        assertEquals(60, images.getJSONObject("fixed").getJSONObject("default").getDoubleValue("top"), 1e-9);
    }

    @Test
    public void testApplyLineBreaks_skipsMergeCoveredHiddenText() {
        // 準備引數：被覆蓋的格子留著合併前的多行文字（v、m 普通文字，或富文字），mc 只有起始格的 r、c：
        // B2 被 A2 橫向合併覆蓋；A4、A5 被 A3 縱向合併覆蓋；起始格都是單行；下方有圖表、圖片
        List<JSONObject> sheets = sheets("\"chart\":[{\"chart_id\":\"below\",\"top\":200}],"
                        + "\"images\":{\"below\":{\"default\":{\"top\":200}}}",
                "{\"r\":1,\"c\":0,\"v\":{\"v\":\"標題\",\"mc\":{\"r\":1,\"c\":0,\"rs\":1,\"cs\":2}}}",
                "{\"r\":1,\"c\":1,\"v\":{\"v\":\"舊\\n隱藏\",\"m\":\"舊\\n隱藏\",\"mc\":{\"r\":1,\"c\":0}}}",
                "{\"r\":2,\"c\":0,\"v\":{\"v\":\"合併\",\"mc\":{\"r\":2,\"c\":0,\"rs\":3,\"cs\":1}}}",
                "{\"r\":3,\"c\":0,\"v\":{\"v\":\"a\\r\\nb\\rc\",\"m\":\"a\\r\\nb\\rc\",\"mc\":{\"r\":2,\"c\":0}}}",
                "{\"r\":4,\"c\":0,\"v\":{\"ct\":{\"t\":\"inlineStr\",\"s\":[{\"v\":\"x\\ny\"}]},\"mc\":{\"r\":2,\"c\":0}}}");

        // 呼叫
        AjExcelPreviewUtil.applyLineBreaks(sheets);

        // 斷言：被覆蓋格子的隱藏文字不轉富文字，v、m 原樣；富文字也不計行數
        assertNull(v(sheets, 1).get("ct"));
        assertEquals("舊\n隱藏", v(sheets, 1).getString("v"));
        assertEquals("舊\n隱藏", v(sheets, 1).getString("m"));
        assertNull(v(sheets, 3).get("ct"));
        assertEquals("a\r\nb\rc", v(sheets, 3).getString("m"));
        assertEquals("x\ny", v(sheets, 4).getJSONObject("ct").getJSONArray("s").getJSONObject(0).getString("v"));
        // 斷言：不撐高行（不加 config）、不移動圖表與圖片
        JSONObject sheet = sheets.get(0);
        assertNull(sheet.get("config"));
        assertEquals(200, sheet.getJSONArray("chart").getJSONObject(0).getDoubleValue("top"), 1e-9);
        assertEquals(200, sheet.getJSONObject("images").getJSONObject("below").getJSONObject("default").getDoubleValue("top"), 1e-9);
    }

    @Test
    public void testApplyLineBreaks_horizontalMergeStartStillGrows() {
        // 準備引數：橫向合併起始格 A1 兩行文字，被覆蓋的 B1 留著三行的隱藏文字
        List<JSONObject> sheets = sheets(null,
                "{\"r\":0,\"c\":0,\"v\":{\"v\":\"a\\nb\",\"mc\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":2}}}",
                "{\"r\":0,\"c\":1,\"v\":{\"v\":\"x\\ny\\nz\",\"mc\":{\"r\":0,\"c\":0}}}");

        // 呼叫
        AjExcelPreviewUtil.applyLineBreaks(sheets);

        // 斷言：起始格照常轉富文字、按兩行撐高；被覆蓋的 B1 不轉，不按三行撐高
        assertEquals("a\r\nb", v(sheets, 0).getJSONObject("ct").getJSONArray("s").getJSONObject(0).getString("v"));
        assertNull(v(sheets, 1).get("ct"));
        assertEquals(AjExcelPreviewUtil.lineHeight(10) * 2 + 4, rowLen(sheets).getIntValue("0"));
    }

    @Test
    public void testLineBreaks() {
        assertEquals(0, AjExcelPreviewUtil.lineBreaks(null));
        assertEquals(0, AjExcelPreviewUtil.lineBreaks("abc"));
        assertEquals(1, AjExcelPreviewUtil.lineBreaks("a\r\nb"));
        assertEquals(2, AjExcelPreviewUtil.lineBreaks("a\rb\nc"));
        assertEquals(1, AjExcelPreviewUtil.lineBreaks("a\r"));
        assertEquals(2, AjExcelPreviewUtil.lineBreaks("a\n\rb"));
    }

}
