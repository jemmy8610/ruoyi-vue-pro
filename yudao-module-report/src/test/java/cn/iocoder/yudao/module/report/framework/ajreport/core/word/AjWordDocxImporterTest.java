package cn.iocoder.yudao.module.report.framework.ajreport.core.word;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.xwpf.usermodel.*;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_WORD_IMPORT_FAILED;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordTestFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjWordDocxImporter} 的單元測試：匯入 POI 現場生成的 docx、yudao-univer 實際匯出的 docx、手寫的邊界 docx，
 * 檢查快照與清單；再寫回 docx 檢查往返
 *
 * @author 芋道原始碼
 */
public class AjWordDocxImporterTest {

    @Test
    public void testRead_supportedElementsAndWarnings() throws Exception {
        // 準備引數
        byte[] docx = buildDocx();
        writeSample("import-fixture.docx", docx);

        // 呼叫
        AjWordDocxImporter.Result result = AjWordDocxImporter.read(docx, "匯入樣例");
        JSONObject snapshot = result.getSnapshot();
        writeSample("import-fixture.json", snapshot.toJSONString());

        // 斷言：清單隻有巢狀表格、頁碼域
        assertEquals(Arrays.asList("NESTED_TABLE_FLATTENED", "UNSUPPORTED_FIELD"),
                result.getWarnings().stream().map(AjWordDocxImporter.Warning::getCode).sorted().collect(Collectors.toList()));
        // 斷言：正文文字；軟換行拆成兩段；巢狀表格的內容展開到外層單元格
        JSONObject body = snapshot.getJSONObject("body");
        String stream = body.getString("dataStream");
        assertTrue(stream.startsWith("年度銷售報告\r粗體紅字斜體下劃線\t芋道連結\r換行後的文字\r第一項\r第二項\r\u001A"), stream);
        assertTrue(stream.contains("\u001C華東\r巢狀內容\r\r\n\u001D"), stream);
        assertTrue(stream.endsWith("\r\n"), stream);
        assertEquals("匯入樣例", snapshot.getString("title"));
        // 斷言：段落格式：標題 1、居中；首行縮排 21 磅、段後 12 磅，軟換行拆成兩段：首行縮排只在第一段、段後距只在最後一段
        JSONObject titleStyle = paragraphAt(body, stream.indexOf('\r')).getJSONObject("paragraphStyle");
        assertEquals(4, titleStyle.getIntValue("namedStyleType"));
        assertEquals(2, titleStyle.getIntValue("horizontalAlign"));
        JSONObject textStyle = paragraphAt(body, stream.indexOf("\r換行")).getJSONObject("paragraphStyle");
        assertEquals(21, textStyle.getJSONObject("indentFirstLine").getDoubleValue("v"), 0.001);
        assertFalse(textStyle.containsKey("spaceBelow"));
        JSONObject continuedStyle = paragraphAt(body, stream.indexOf("\r第一項")).getJSONObject("paragraphStyle");
        assertFalse(continuedStyle.containsKey("indentFirstLine"));
        assertEquals(12, continuedStyle.getJSONObject("spaceBelow").getDoubleValue("v"), 0.001);
        // 斷言：文字格式：樣式繼承（標題 16 磅加粗）、直接格式（粗體、紅色、宋體、14 磅；斜體、下劃線）
        assertEquals(16, styleAt(body, 0).getDoubleValue("fs"), 0.001);
        assertEquals(1, styleAt(body, 0).getIntValue("bl"));
        JSONObject boldRed = styleAt(body, stream.indexOf("粗體"));
        assertEquals(1, boldRed.getIntValue("bl"));
        assertEquals("#C00000", boldRed.getJSONObject("cl").getString("rgb"));
        assertEquals("宋體", boldRed.getString("eastAsiaFontFamily"));
        assertEquals(14, boldRed.getDoubleValue("fs"), 0.001);
        JSONObject italic = styleAt(body, stream.indexOf("斜體"));
        assertEquals(1, italic.getIntValue("it"));
        assertEquals(1, italic.getJSONObject("ul").getIntValue("s"));
        // 斷言：超連結
        JSONObject link = body.getJSONArray("customRanges").getJSONObject(0);
        assertEquals(0, link.getIntValue("rangeType"));
        assertEquals("https://www.iocoder.cn", link.getJSONObject("properties").getString("url"));
        assertEquals("芋道連結", stream.substring(link.getIntValue("startIndex"), link.getIntValue("endIndex") + 1));
        // 斷言：列表：專案符號，同一列表
        JSONObject bullet1 = paragraphAt(body, stream.indexOf("第一項") + 3).getJSONObject("bullet");
        JSONObject bullet2 = paragraphAt(body, stream.indexOf("第二項") + 3).getJSONObject("bullet");
        assertEquals("BULLET_LIST", bullet1.getString("listType"));
        assertEquals(bullet1.getString("listId"), bullet2.getString("listId"));
        // 斷言：表格：3 行 3 列網格；首行跨兩列（被覆蓋的格 columnSpan 為 0）、重複表頭、底紋；第 3 列跨兩行（續格 rowSpan 為 0）
        JSONObject table = snapshot.getJSONObject("tableSource").values().stream().map(o -> (JSONObject) o).findFirst().get();
        JSONArray rows = table.getJSONArray("tableRows");
        assertEquals(3, rows.size());
        assertEquals(Arrays.asList("2/1", "0/1", "1/1"), spans(rows.getJSONObject(0)));
        assertEquals(Arrays.asList("1/1", "1/1", "1/2"), spans(rows.getJSONObject(1)));
        assertEquals(Arrays.asList("1/1", "1/1", "1/0"), spans(rows.getJSONObject(2)));
        assertEquals(1, rows.getJSONObject(0).getIntValue("repeatHeaderRow"));
        assertEquals("#D9E1F2", rows.getJSONObject(0).getJSONArray("tableCells").getJSONObject(0)
                .getJSONObject("backgroundColor").getString("rgb"));
        assertEquals(Arrays.asList(100.0, 150.0, 125.0), table.getJSONArray("tableColumns").stream()
                .map(c -> ((JSONObject) c).getJSONObject("size").getJSONObject("width").getDouble("v")).collect(Collectors.toList()));
        // 斷言：圖片：嵌入、40×30 磅
        JSONObject drawing = (JSONObject) snapshot.getJSONObject("drawings").values().iterator().next();
        assertTrue(drawing.getString("source").startsWith("data:image/png;base64,"));
        assertEquals(40, drawing.getJSONObject("docTransform").getJSONObject("size").getDoubleValue("width"), 0.01);
        assertEquals(30, drawing.getJSONObject("docTransform").getJSONObject("size").getDoubleValue("height"), 0.01);
        assertEquals(drawing.getString("drawingId"), body.getJSONArray("customBlocks").getJSONObject(0).getString("blockId"));
        // 斷言：頁首頁尾（頁碼域按顯示的文字）；頁面：A4 橫向、頁邊距 72 磅
        JSONObject style = snapshot.getJSONObject("documentStyle");
        assertEquals("頁首文字\r\n", storyStream(snapshot, "headers", style.getString("defaultHeaderId")));
        assertEquals("第 1 頁\r\n", storyStream(snapshot, "footers", style.getString("defaultFooterId")));
        assertEquals(841.9, style.getJSONObject("pageSize").getDoubleValue("width"), 0.01);
        assertEquals(595.3, style.getJSONObject("pageSize").getDoubleValue("height"), 0.01);
        assertEquals(1, style.getIntValue("pageOrient"));
        assertEquals(72, style.getDoubleValue("marginLeft"), 0.01);
    }

    @Test
    public void testRead_thenWrite_roundTrip() throws Exception {
        // 呼叫：匯入後再寫回 docx
        JSONObject snapshot = AjWordDocxImporter.read(buildDocx(), null).getSnapshot();
        byte[] docx = AjWordDocxWriter.write(snapshot, null);
        writeSample("import-roundtrip.docx", docx);

        // 斷言：用 POI 開啟，合併、表頭、底紋、圖片、超連結、列表、頁首頁尾、橫向紙張都還在
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            XWPFTable table = document.getTables().get(0);
            assertTrue(table.getRow(0).isRepeatHeader());
            assertEquals(2, table.getRow(0).getTableCells().size());
            assertEquals(2, table.getRow(0).getCell(0).getCTTc().getTcPr().getGridSpan().getVal().intValue());
            assertEquals("D9E1F2", table.getRow(0).getCell(0).getColor());
            CTTcPr restart = table.getRow(1).getCell(2).getCTTc().getTcPr();
            CTTcPr cont = table.getRow(2).getCell(2).getCTTc().getTcPr();
            assertEquals(STMerge.RESTART, restart.getVMerge().getVal());
            assertTrue(cont.getVMerge().getVal() == null || cont.getVMerge().getVal() == STMerge.CONTINUE);
            assertEquals("合併 300", table.getRow(1).getCell(2).getText());
            // 製表符寫在原來的位置（文字與製表符按順序）
            assertEquals("粗體紅字斜體下劃線\t芋道連結", document.getParagraphs().get(1).getText());
            assertEquals(1, document.getAllPictures().size());
            assertEquals("https://www.iocoder.cn", document.getHyperlinks()[0].getURL());
            assertNotNull(document.getNumbering());
            assertEquals("頁首文字", document.getHeaderFooterPolicy().getDefaultHeader().getText().trim());
            assertEquals("第 1 頁", document.getHeaderFooterPolicy().getDefaultFooter().getText().trim());
            assertEquals("landscape", document.getDocument().getBody().getSectPr().getPgSz().getOrient().toString());
        }
    }

    @Test
    public void testRead_univerReference_thenWrite() throws Exception {
        // 呼叫：yudao-univer 實際匯出的 docx（沒有 settings.xml，夾具檔案內容為簡體中文）
        AjWordDocxImporter.Result result = AjWordDocxImporter.read(univerReferenceDocx(), "采购合同");
        JSONObject snapshot = result.getSnapshot();
        writeSample("univer-reference-import.json", snapshot.toJSONString());

        // 斷言：正文、內容控制元件、表格（重複表頭、最後一行跨兩列）、分頁符、圖片、頁首頁尾、頁邊距
        assertEquals(Collections.emptyList(), result.getWarnings());
        JSONObject body = snapshot.getJSONObject("body");
        String stream = body.getString("dataStream");
        assertTrue(stream.startsWith("采购合同\r合同号：HT-0001；客户：华东集团\r\u001A"), stream);
        assertTrue(stream.contains("\u000F\f附件：\b\r\n"), stream);
        JSONObject sdt = body.getJSONArray("customRanges").getJSONObject(0);
        assertEquals("header.customer", sdt.getJSONObject("properties").getString("tag"));
        assertEquals("华东集团", stream.substring(sdt.getIntValue("startIndex"), sdt.getIntValue("endIndex") + 1));
        JSONArray rows = snapshot.getJSONObject("tableSource").values().stream().map(o -> (JSONObject) o).findFirst().get()
                .getJSONArray("tableRows");
        assertEquals(4, rows.size());
        assertEquals(1, rows.getJSONObject(0).getIntValue("repeatHeaderRow"));
        assertEquals(Arrays.asList("2/1", "0/1", "1/1"), spans(rows.getJSONObject(3)));
        JSONObject drawing = (JSONObject) snapshot.getJSONObject("drawings").values().iterator().next();
        assertEquals(80, drawing.getJSONObject("docTransform").getJSONObject("size").getDoubleValue("width"), 0.01);
        JSONObject style = snapshot.getJSONObject("documentStyle");
        assertEquals("芋道合同页眉\r\n", storyStream(snapshot, "headers", style.getString("defaultHeaderId")));
        assertEquals("芋道合同页脚\r\n", storyStream(snapshot, "footers", style.getString("defaultFooterId")));
        assertEquals(64, style.getDoubleValue("marginLeft"), 0.01);
        assertEquals(56, style.getDoubleValue("marginTop"), 0.01);
        assertNull(style.get("evenAndOddHeaders"));

        // 呼叫：寫回 docx
        byte[] docx = AjWordDocxWriter.write(snapshot, null);
        writeSample("univer-reference-roundtrip.docx", docx);
        // 斷言：表格、圖片、頁首頁尾都在；表格預設邊框每邊只有一項，單元格邊框按原文四邊
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            XWPFTable table = document.getTables().get(0);
            assertEquals(4, table.getNumberOfRows());
            assertEquals("产品2", table.getRow(2).getCell(0).getText());
            assertEquals(1, document.getAllPictures().size());
            assertEquals(1, document.getHeaderList().size());
            assertEquals(1, document.getFooterList().size());
            String tblBorders = table.getCTTbl().getTblPr().getTblBorders().xmlText();
            for (String side : new String[]{"top", "left", "bottom", "right", "insideH", "insideV"}) {
                assertEquals(1, count(tblBorders, "<w:" + side + " "), tblBorders);
            }
            assertTrue(tblBorders.contains("CBD5E1"), tblBorders);
            String tcBorders = table.getRow(1).getCell(0).getCTTc().getTcPr().getTcBorders().xmlText();
            assertEquals(4, count(tcBorders, "w:color=\"CBD5E1\""), tcBorders);
        }
    }

    @Test
    public void testRead_edgeCases() throws Exception {
        // 呼叫：兩節、分欄符、不安全的超連結、軟分頁、空內容控制元件、塊級內容控制元件、包在 w:sdt 裡且含巢狀表格的行（沒有 settings.xml）
        AjWordDocxImporter.Result result = AjWordDocxImporter.read(edgeDocx(), null);
        JSONObject snapshot = result.getSnapshot();

        // 斷言：清單如實列出不保留的部分
        Map<String, Integer> warnings = new LinkedHashMap<>();
        result.getWarnings().forEach(warning -> warnings.put(warning.getCode(), warning.getCount()));
        assertEquals(2, warnings.get("MULTI_SECTION_FLATTENED"));
        assertEquals(2, warnings.get("UNSUPPORTED_COLUMNS")); // 第一節的分欄符、第二節不帶 num 的不等寬兩欄
        assertEquals(1, warnings.get("UNSUPPORTED_HYPERLINK"));
        assertEquals(2, warnings.get("BLOCK_SDT_FLATTENED")); // 塊級內容控制元件、包住表格行的控制元件各一處
        assertEquals(1, warnings.get("NESTED_TABLE_FLATTENED"));
        // 斷言：頁面、頁首取第一節
        JSONObject style = snapshot.getJSONObject("documentStyle");
        assertEquals(36, style.getDoubleValue("marginLeft"), 0.01);
        assertEquals(595.3, style.getJSONObject("pageSize").getDoubleValue("width"), 0.01);
        assertNull(style.get("pageOrient"));
        assertEquals("第一節頁首\r\n", storyStream(snapshot, "headers", style.getString("defaultHeaderId")));
        assertEquals(1, snapshot.getJSONObject("headers").size());
        // 斷言：不安全的連結按普通文字；軟分頁不匯入；空內容控制元件寫佔位提示；塊級控制元件按內容
        JSONObject body = snapshot.getJSONObject("body");
        String stream = body.getString("dataStream");
        assertTrue(stream.startsWith("第一節危險連結軟分頁後【請輸入空控制元件】\r塊級內容\r\u001A"), stream);
        JSONArray ranges = body.getJSONArray("customRanges");
        assertEquals(1, ranges.size());
        assertEquals(2, ranges.getJSONObject(0).getIntValue("rangeType"));
        assertTrue(ranges.getJSONObject(0).getJSONObject("properties").getBooleanValue("showingPlaceholder"));
        // 斷言：w:sdt 裡的行屬於外層表格，巢狀表格的行不提升到外層
        JSONObject table = snapshot.getJSONObject("tableSource").values().stream().map(o -> (JSONObject) o).findFirst().get();
        assertEquals(1, table.getJSONArray("tableRows").size());
        assertEquals(2, table.getJSONArray("tableRows").getJSONObject(0).getJSONArray("tableCells").size());
        assertTrue(stream.contains("\u001C內層\r\r\n\u001D"), stream);
        assertTrue(stream.endsWith("第二節\r\n"), stream);
    }

    @Test
    public void testRead_notDocx() throws Exception {
        // 準備引數：.doc（OLE2）
        ByteArrayOutputStream ole2 = new ByteArrayOutputStream();
        try (POIFSFileSystem fs = new POIFSFileSystem()) {
            fs.writeFilesystem(ole2);
        }

        // 呼叫，並斷言異常：.doc、加密檔案、其他格式都給出明確原因
        assertServiceException(() -> AjWordDocxImporter.read(ole2.toByteArray(), null), AJ_WORD_IMPORT_FAILED,
                "不支援 .doc 或加密的 Word 檔案，請在 Word 中另存為未加密的 .docx 後匯入");
        assertServiceException(() -> AjWordDocxImporter.read("not a docx".getBytes(StandardCharsets.UTF_8), null),
                AJ_WORD_IMPORT_FAILED, "檔案不是 .docx 格式");
    }

    // ========== 工具 ==========

    /**
     * 段落結束符在 index 的段落定義，沒有時斷言失敗
     */
    private static JSONObject paragraphAt(JSONObject body, int index) {
        for (Object item : body.getJSONArray("paragraphs")) {
            if (((JSONObject) item).getIntValue("startIndex") == index) {
                return (JSONObject) item;
            }
        }
        throw new AssertionError("位置 " + index + " 沒有段落");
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

    /**
     * 每個單元格的「跨列/跨行」
     */
    private static List<String> spans(JSONObject row) {
        List<String> result = new ArrayList<>();
        for (Object cell : row.getJSONArray("tableCells")) {
            result.add(((JSONObject) cell).getIntValue("columnSpan") + "/" + ((JSONObject) cell).getIntValue("rowSpan"));
        }
        return result;
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + part.length())) {
            count++;
        }
        return count;
    }

    /**
     * 頁首（headers）或頁尾（footers）裡編號為 id 的 dataStream
     */
    private static String storyStream(JSONObject snapshot, String key, String id) {
        return snapshot.getJSONObject(key).getJSONObject(id).getJSONObject("body").getString("dataStream");
    }

}
