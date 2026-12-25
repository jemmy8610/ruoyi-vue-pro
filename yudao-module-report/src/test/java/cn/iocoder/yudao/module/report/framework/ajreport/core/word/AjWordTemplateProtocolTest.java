package cn.iocoder.yudao.module.report.framework.ajreport.core.word;

import cn.hutool.core.io.resource.ResourceUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.apache.xmlbeans.XmlObject;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTc;

import java.io.ByteArrayInputStream;
import java.util.*;

import static cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordTestFixtures.writeSample;
import static org.junit.jupiter.api.Assertions.*;

// TODO @AI：對應的哪個類的測試？還是純粹的測試噢？
// 答（待確認）：沒有單一被測類，是 yudao-univer Word 範本協議的黃金樣本測試，每個樣本都串起 AjWordSnapshotFiller 填數 +
// AjWordDocxWriter 匯出再讀回 docx 斷言。若要按「一個類一個 Test」，可併入 AjWordDocxWriterTest 作 @Nested ProtocolTest
// （同 AjExcelChartUtilTest 的處理），本輪未動
/**
 * yudao-univer 公開的 Word 範本協議黃金樣本（ajreport/word/word-template-protocol-v1.json，原樣複製自
 * yudao-univer packages/docs/fixtures，1.6.211）：按 expectedAssertions 驗證 {@link AjWordSnapshotFiller} 填數、
 * {@link AjWordDocxWriter} 匯出的真實 docx 的表格行、單元格文字與 w:tblHeader
 *
 * 樣本的 data 是 yudao-univer 的通用 runtime 輸入，AJ 的資料是「資料集編碼 → 資料行（物件）列表」，按宿主現有的等價方式傳入：
 * 陣列原樣作為資料行；物件作為只有一行的資料集（正文 ${contract.no} 取第一行，同 yudao-univer 按物件路徑取值）；
 * 字串等根級標量不是資料集，不傳入，單獨記錄（AJ 不支援根級標量欄位，正文裡的 ${欄位} 原樣保留）
 *
 * @author HUIHUI
 */
public class AjWordTemplateProtocolTest {

    private static final String W = "declare namespace w='http://schemas.openxmlformats.org/wordprocessingml/2006/main' ";

    /**
     * 根級標量欄位：AJ 沒有對應的資料集，正文裡原樣保留的佔位符，key 為樣本編號
     */
    private static final Map<String, String> ROOT_SCALAR_BODY = Collections.singletonMap(
            "explicit-listkey-zero-rows-remove", "備註：${remark}");

    @TestFactory
    public List<DynamicTest> testGoldenCases() {
        JSONObject fixture = JSON.parseObject(ResourceUtil.readUtf8Str("ajreport/word/word-template-protocol-v1.json"));
        assertEquals("yudao-word-template-protocol", fixture.getString("protocol"));
        List<DynamicTest> tests = new ArrayList<>();
        for (Object item : fixture.getJSONArray("cases")) {
            final JSONObject testCase = (JSONObject) item;
            tests.add(DynamicTest.dynamicTest(testCase.getString("id"), () -> assertCase(testCase)));
        }
        assertEquals(7, tests.size());
        return tests;
    }

    private static void assertCase(JSONObject testCase) throws Exception {
        // 準備引數：樣本資料按 AJ 的資料集傳入，根級標量單獨記錄
        String id = testCase.getString("id");
        JSONObject expected = testCase.getJSONObject("expectedAssertions");
        Map<String, List<JSONObject>> data = new HashMap<>();
        Set<String> rootScalars = new TreeSet<>();
        for (Map.Entry<String, Object> entry : testCase.getJSONObject("data").entrySet()) {
            if (entry.getValue() instanceof JSONArray) {
                data.put(entry.getKey(), ((JSONArray) entry.getValue()).toJavaList(JSONObject.class));
            } else if (entry.getValue() instanceof JSONObject) {
                data.put(entry.getKey(), Collections.singletonList((JSONObject) entry.getValue()));
            } else {
                rootScalars.add(entry.getKey());
            }
        }
        assertEquals(ROOT_SCALAR_BODY.containsKey(id) ? Collections.singleton("remark") : Collections.emptySet(), rootScalars);

        // 呼叫：填數、匯出 docx
        JSONObject filled = AjWordSnapshotFiller.fill(JSON.parseObject(testCase.getJSONObject("inputSnapshot").toJSONString()), data);
        byte[] docx = AjWordDocxWriter.write(filled, null);
        writeSample("protocol-" + id + ".json", filled.toJSONString());
        writeSample("protocol-" + id + ".docx", docx);

        // 斷言：快照的表格行數、第一行的跨頁重複表頭標記；段落與 \r 一一對應
        JSONArray tableRows = filled.getJSONObject("tableSource").getJSONObject(expected.getString("tableId")).getJSONArray("tableRows");
        assertEquals(expected.getIntValue("tableRowCount"), tableRows.size(), id);
        assertEquals(expected.getIntValue("firstRowRepeatHeaderFlag"), tableRows.getJSONObject(0).getIntValue("repeatHeaderRow"), id);
        String stream = filled.getJSONObject("body").getString("dataStream");
        assertEquals(stream.length() - stream.replace("\r", "").length(), filled.getJSONObject("body").getJSONArray("paragraphs").size(), id);

        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            // 斷言：docx 只有一個表格，行、單元格文字同 cellTexts
            assertEquals(1, document.getTables().size(), id);
            XWPFTable table = document.getTables().get(0);
            List<List<String>> cellTexts = new ArrayList<>();
            List<Integer> headerRows = new ArrayList<>();
            for (int r = 0; r < table.getRows().size(); r++) {
                XWPFTableRow row = table.getRows().get(r);
                List<String> cells = new ArrayList<>();
                for (CTTc cell : row.getCtRow().getTcList()) {
                    cells.add(text(cell));
                }
                cellTexts.add(cells);
                if (hasTblHeader(row.getCtRow())) {
                    headerRows.add(r);
                }
            }
            assertEquals(JSON.toJSONString(expected.getJSONArray("cellTexts")), JSON.toJSONString(cellTexts), id);
            // 斷言：w:tblHeader 只在表頭行（明細行上面的行，明細行是第一行時沒有）
            assertEquals(expected.getBooleanValue("docxHasTblHeader") ? Collections.singletonList(0) : Collections.emptyList(),
                    headerRows, id);

            // 斷言：表格外的段落同 yudao-univer 的結果；根級標量欄位原樣保留
            List<String> paragraphs = new ArrayList<>();
            for (XWPFParagraph paragraph : document.getParagraphs()) {
                paragraphs.add(text(paragraph.getCTP()));
            }
            List<String> expectedParagraphs = bodyParagraphs(testCase.getJSONObject("expectedSnapshot"));
            if (ROOT_SCALAR_BODY.containsKey(id)) {
                assertTrue(expectedParagraphs.remove("備註：無明細附件"), id);
                assertTrue(paragraphs.remove(ROOT_SCALAR_BODY.get(id)), id + " " + paragraphs);
            }
            assertEquals(expectedParagraphs, paragraphs, id);
        }
    }

    /**
     * 期望快照裡表格外的段落文字（去掉 SDT 區間外的控制字元），同 docx 的 w:body/w:p
     */
    private static List<String> bodyParagraphs(JSONObject snapshot) {
        String stream = snapshot.getJSONObject("body").getString("dataStream");
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        for (int i = 0; i < stream.length(); i++) {
            char c = stream.charAt(i);
            if (c == AjWordDocBody.TABLE_START) {
                depth++;
            } else if (c == AjWordDocBody.TABLE_END) {
                depth--;
            } else if (depth == 0 && c == AjWordDocBody.PARAGRAPH) {
                result.add(current.toString());
                current.setLength(0);
            } else if (depth == 0 && c >= ' ') {
                current.append(c);
            }
        }
        return result;
    }

    private static String text(XmlObject element) {
        StringBuilder sb = new StringBuilder();
        for (XmlObject t : element.selectPath(W + ".//w:t")) {
            sb.append(((org.openxmlformats.schemas.wordprocessingml.x2006.main.CTText) t).getStringValue());
        }
        return sb.toString();
    }

    private static boolean hasTblHeader(CTRow row) {
        return row.getTrPr() != null && row.getTrPr().selectPath(W + "./w:tblHeader").length > 0;
    }

}
