package cn.iocoder.yudao.module.report.framework.ajreport.core.word;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.*;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_WORD_TEMPLATE_UNSUPPORTED;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordTestFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjWordSnapshotFiller} 的單元測試：範本為 yudao-univer 生成的標準快照，填好的正文同 yudao-univer fillDatasetIntoDocSnapshot 的結果
 *
 * @author 芋道原始碼
 */
public class AjWordSnapshotFillerTest {

    @Test
    public void testCollectSetCodes() {
        // 呼叫，並斷言：佔位符、SDT 繫結、明細行 listKey 引用的資料集
        assertEquals(new HashSet<>(Arrays.asList("summary", "sales", "other")),
                AjWordSnapshotFiller.collectSetCodes(template()));
    }

    @Test
    public void testFill_manyRows() throws Exception {
        // 呼叫：明細 3 行
        JSONObject snapshot = AjWordSnapshotFiller.fill(template(), data(salesRows()));
        writeSample("filled-many.json", snapshot.toJSONString());

        // 斷言：正文同 yudao-univer；序號從 1 開始；明細行外取第一行；未取數的資料集原樣保留
        JSONObject body = snapshot.getJSONObject("body");
        assertEquals(filledStream(new String[]{"1", "張三", "300"}, new String[]{"2", "李四", "200"},
                new String[]{"3", "王五", "100"}), body.getString("dataStream"));
        // 斷言：頁首同樣填數
        assertEquals("頁首 華東 銷售報告\r\n", snapshot.getJSONObject("headers").getJSONObject("header_1")
                .getJSONObject("body").getString("dataStream"));
        // 斷言：表格 5 行，第一行為跨頁重複的表頭，複製的行不是表頭
        JSONArray rows = snapshot.getJSONObject("tableSource").getJSONObject("tbl_sales").getJSONArray("tableRows");
        assertEquals(5, rows.size());
        assertEquals(1, rows.getJSONObject(0).getIntValue("repeatHeaderRow"));
        assertEquals(1, rows.getJSONObject(0).getIntValue("isFirstRow"));
        for (int r = 1; r < rows.size(); r++) {
            assertEquals(0, rows.getJSONObject(r).getIntValue("repeatHeaderRow"));
        }
        // 斷言：複製的行保留單元格樣式（姓名列紅色），每個單元格有自己的段落
        String stream = body.getString("dataStream");
        for (String name : new String[]{"張三", "李四", "王五"}) {
            assertEquals("#C00000", styleAt(body, stream.indexOf(name)).getJSONObject("cl").getString("rgb"), name);
        }
        assertEquals(count(stream, '\r'), body.getJSONArray("paragraphs").size());
        // 斷言：標題格式保留，佔位符替換後的文字沿用佔位符的樣式
        assertEquals(1, styleAt(body, stream.indexOf("2024")).getIntValue("bl"));
        assertEquals("#1F4E79", styleAt(body, stream.indexOf("王經理")).getJSONObject("cl").getString("rgb"));
        // 斷言：SDT 寫入值、不再顯示佔位提示，區間覆蓋寫入的文字；樣式換成已填寫（深色字、繫結資料的淺綠底），同 yudao-univer
        JSONObject sdt = body.getJSONArray("customRanges").getJSONObject(0);
        assertEquals("600", stream.substring(sdt.getIntValue("startIndex"), sdt.getIntValue("endIndex") + 1));
        assertEquals("600", sdt.getJSONObject("properties").getString("sdtValue"));
        assertFalse(sdt.getJSONObject("properties").getBooleanValue("showingPlaceholder"));
        assertEquals("{\"bg\":{\"rgb\":\"#ecfdf5\"},\"cl\":{\"rgb\":\"#0f172a\"},\"bl\":0}",
                styleAt(body, sdt.getIntValue("startIndex")).toJSONString());
        // 斷言：結果去掉範本後設資料；表格區間與 dataStream 一致
        assertTrue(snapshot.getJSONArray("resources").isEmpty());
        JSONObject table = body.getJSONArray("tables").getJSONObject(0);
        assertEquals('\u001A', stream.charAt(table.getIntValue("startIndex")));
        assertEquals('\u000F', stream.charAt(table.getIntValue("endIndex") - 1));
    }

    @Test
    public void testFill_oneRowAndEmpty() {
        // 呼叫，並斷言：明細 1 行
        JSONObject one = AjWordSnapshotFiller.fill(template(), data(Collections.singletonList(salesRows().get(0))));
        assertEquals(filledStream(new String[]{"1", "張三", "300"}), one.getJSONObject("body").getString("dataStream"));

        // 呼叫，並斷言：明細沒有資料，按範本的 placeholder 留一行寫「暫無明細資料」，同 yudao-univer
        JSONObject empty = AjWordSnapshotFiller.fill(template(), data(Collections.emptyList()));
        assertEquals(filledStream(new String[]{"暫無明細資料", "", ""}), empty.getJSONObject("body").getString("dataStream"));
        assertEquals(3, empty.getJSONObject("tableSource").getJSONObject("tbl_sales").getJSONArray("tableRows").size());

        // 呼叫，並斷言：改為 remove 時刪掉明細行
        JSONObject removed = AjWordSnapshotFiller.fill(withLoop("emptyStrategy", "remove"), data(Collections.emptyList()));
        assertEquals(filledStream(), removed.getJSONObject("body").getString("dataStream"));
        assertEquals(2, removed.getJSONObject("tableSource").getJSONObject("tbl_sales").getJSONArray("tableRows").size());
        // 呼叫，並斷言：改為 keep-blank 時留一行、佔位符填空
        JSONObject blank = AjWordSnapshotFiller.fill(withLoop("emptyStrategy", "keep-blank"), data(Collections.emptyList()));
        assertEquals(filledStream(new String[]{"", "", ""}), blank.getJSONObject("body").getString("dataStream"));
    }

    @Test
    public void testFill_setNotQueried_keptAsIs() {
        // 呼叫：沒有取數（資料集不在登記範圍）
        JSONObject snapshot = AjWordSnapshotFiller.fill(template(), new HashMap<>());

        // 斷言：佔位符、明細行原樣保留
        String stream = snapshot.getJSONObject("body").getString("dataStream");
        assertTrue(stream.contains("銷售報告 #{summary.year}"), stream);
        assertTrue(stream.contains("#{sales.name}"), stream);
        assertEquals(3, snapshot.getJSONObject("tableSource").getJSONObject("tbl_sales").getJSONArray("tableRows").size());
    }

    @Test
    public void testFill_mergedLoopRowRejected() {
        // 準備引數：明細行的第一格跨兩行
        JSONObject snapshot = template();
        snapshot.getJSONObject("tableSource").getJSONObject("tbl_sales").getJSONArray("tableRows").getJSONObject(1)
                .getJSONArray("tableCells").getJSONObject(0).put("rowSpan", 2);

        // 呼叫，並斷言異常：不猜測合併怎麼延伸
        assertServiceException(() -> AjWordSnapshotFiller.fill(snapshot, data(salesRows())), AJ_WORD_TEMPLATE_UNSUPPORTED,
                "明細行（第 2 行）裡不能有跨行合併的單元格");
    }

    @Test
    public void testFill_pathsHashTokenAndNullRows() {
        // 準備引數：負責人改成物件、陣列路徑與帶點號的列名；明細行姓名改成 #{#sales.name}
        JSONObject snapshot = template();
        AjWordDocBody body = AjWordDocBody.parse(snapshot.getJSONObject("body"));
        replaceText(body, "${summary.owner}", "${summary.boss.name}|#{summary.tags[1]}|#{summary.ext.label}");
        replaceText(body, "#{sales.name}", "#{#sales.name}");
        replaceText(body, "#{other.name}", "#{#other.name}");
        snapshot.put("body", body.toJSON());
        // 斷言：明細行外的 #{#other.name} 不取 other 資料集，缺集時不影響整份報表
        assertEquals(new HashSet<>(Arrays.asList("summary", "sales")), AjWordSnapshotFiller.collectSetCodes(snapshot));
        JSONObject summary = new JSONObject(summaryRows().get(0));
        summary.put("boss", new JSONObject().fluentPut("name", "劉總"));
        summary.put("tags", Arrays.asList("甲", "乙"));
        summary.put("ext", new JSONObject().fluentPut("label", "次選"));
        summary.put("ext.label", "精確列名");
        Map<String, List<JSONObject>> data = new HashMap<>();
        data.put("summary", Collections.singletonList(summary));
        data.put("sales", Arrays.asList(salesRows().get(0), null, salesRows().get(1))); // 為 null 的行跳過
        data.put("other", Collections.singletonList(new JSONObject().fluentPut("name", "x")));

        // 呼叫
        JSONObject filled = AjWordSnapshotFiller.fill(snapshot, data);

        // 斷言：先按完整列名，再按物件、陣列路徑，同 yudao-univer 的 resolvePathValue
        String stream = filled.getJSONObject("body").getString("dataStream");
        assertTrue(stream.contains("負責人：劉總|乙|精確列名，地區：華東"), stream);
        // 斷言：明細行裡 #{#sales.name} 同 #{sales.name}；明細行外的 #{#…} 原樣保留；null 行不產生明細
        assertTrue(stream.contains("\u001C張三\r\n\u001D") && stream.contains("\u001C李四\r\n\u001D"), stream);
        assertTrue(stream.contains("#{#other.name}"), stream);
        assertEquals(4, filled.getJSONObject("tableSource").getJSONObject("tbl_sales").getJSONArray("tableRows").size());
    }

    @Test
    public void testFill_emptyPlaceholderOverSdt() {
        // 準備引數：明細行第一格是繫結資料的 SDT；空資料時的提示有兩行
        JSONObject snapshot = withLoop("emptyPlaceholderText", "暫無\n明細");
        AjWordDocBody body = AjWordDocBody.parse(snapshot.getJSONObject("body"));
        int index = body.text().indexOf("#{sales._index}");
        body.markRange(index, index + "#{sales._index}".length() - 1, new JSONObject().fluentPut("rangeId", "sdt_index")
                .fluentPut("rangeType", 2).fluentPut("properties", new JSONObject().fluentPut("kind", "text")
                        .fluentPut("alias", "序號").fluentPut("bindingPath", "summary.year")));
        snapshot.put("body", body.toJSON());

        // 呼叫：明細沒有資料
        JSONObject filled = AjWordSnapshotFiller.fill(snapshot, data(Collections.emptyList()));

        // 斷言：第一格是兩段提示，不再被 SDT 的值覆蓋；段落都有定義
        JSONObject filledBody = filled.getJSONObject("body");
        String stream = filledBody.getString("dataStream");
        assertTrue(stream.contains("\u001C暫無\r明細\r\n\u001D"), stream);
        assertEquals(count(stream, '\r'), filledBody.getJSONArray("paragraphs").size());
        assertFalse(filledBody.toJSONString().contains("sdt_index"));
    }

    // ========== 工具 ==========

    /**
     * 把正文裡第一次出現的 text 換成 replacement（找不到時斷言失敗）
     */
    private static void replaceText(AjWordDocBody body, String text, String replacement) {
        int index = body.text().indexOf(text);
        assertTrue(index >= 0, text);
        body.replace(index, index + text.length(), replacement);
    }

    /**
     * 修改範本後設資料裡明細行的設定
     */
    private static JSONObject withLoop(String key, Object value) {
        JSONObject snapshot = template();
        JSONObject resource = snapshot.getJSONArray("resources").getJSONObject(0);
        JSONObject metadata = JSONObject.parseObject(resource.getString("data"));
        metadata.getJSONObject("tableRowLoops").getJSONObject("tbl_sales:1").put(key, value);
        resource.put("data", metadata.toJSONString());
        return snapshot;
    }

    /**
     * 位置 index 上的文字樣式（ts），沒有樣式時為空物件
     */
    private static JSONObject styleAt(JSONObject body, int index) {
        for (Object item : body.getJSONArray("textRuns")) {
            JSONObject run = (JSONObject) item;
            if (run.getIntValue("st") <= index && index < run.getIntValue("ed")) {
                return run.getJSONObject("ts");
            }
        }
        return new JSONObject();
    }

    private static int count(String text, char c) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            count += text.charAt(i) == c ? 1 : 0;
        }
        return count;
    }

}
