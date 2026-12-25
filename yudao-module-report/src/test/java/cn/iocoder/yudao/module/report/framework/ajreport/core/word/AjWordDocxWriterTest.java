package cn.iocoder.yudao.module.report.framework.ajreport.core.word;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.apache.poi.xwpf.usermodel.*;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTR;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSdtRun;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STFldCharType;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordTestFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjWordDocxWriter} 的單元測試：寫出填好資料的快照，再用 POI 開啟檢查內容
 *
 * @author 芋道原始碼
 */
public class AjWordDocxWriterTest {

    @Test
    public void testWrite_filledTemplate() throws Exception {
        // 準備引數：填好 3 行明細的快照
        JSONObject snapshot = AjWordSnapshotFiller.fill(template(), data(salesRows()));

        // 呼叫
        byte[] docx = AjWordDocxWriter.write(snapshot, null);
        writeSample("filled-many.docx", docx);

        // 斷言：用 POI 開啟
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            // 段落：標題為標題 1、居中、加粗；佔位符已替換；SDT 寫成 w:sdt，保留別名、繫結路徑
            List<XWPFParagraph> paragraphs = document.getParagraphs();
            XWPFParagraph title = paragraphs.get(0);
            assertEquals("銷售報告 2024", title.getText());
            assertEquals("Heading1", title.getStyle());
            assertEquals(ParagraphAlignment.CENTER, title.getAlignment());
            assertTrue(title.getRuns().get(0).isBold());
            assertEquals("負責人：王經理，地區：華東", paragraphs.get(1).getText());
            CTSdtRun sdt = paragraphs.get(2).getCTP().getSdtArray(0);
            assertEquals("銷售總額", sdt.getSdtPr().getAlias().getVal());
            assertEquals("summary.total", sdt.getSdtPr().getDataBinding().getXpath());
            assertEquals("銷售總額：600 元", paragraphs.get(2).getText().replace("\n", ""));
            // 表格：表頭 + 3 行明細 + 合計；表頭跨頁重複，明細保留姓名列的紅色
            XWPFTable table = document.getTables().get(0);
            assertEquals(5, table.getRows().size());
            assertTrue(table.getRow(0).isRepeatHeader());
            assertFalse(table.getRow(1).isRepeatHeader());
            assertEquals(java.util.Arrays.asList("序號", "姓名", "金額"), texts(table.getRow(0)));
            assertEquals(java.util.Arrays.asList("2", "李四", "200"), texts(table.getRow(2)));
            assertEquals(java.util.Arrays.asList("合計", "", "600"), texts(table.getRow(4)));
            assertEquals("C00000", table.getRow(3).getCell(1).getParagraphs().get(0).getRuns().get(0).getColor());
            assertEquals("D9E1F2", table.getRow(0).getCell(0).getColor());
            // 頁首：已填數
            assertEquals("頁首 華東 銷售報告", document.getHeaderFooterPolicy().getDefaultHeader().getText().trim());
            // 頁面：A4 縱向
            CTSectPr sectPr = document.getDocument().getBody().getSectPr();
            assertEquals(11906, ((Number) sectPr.getPgSz().getW()).intValue());
            assertEquals(16838, ((Number) sectPr.getPgSz().getH()).intValue());
        }
    }

    @Test
    public void testWrite_inlineControlsSoftBreaksAndLinks() throws Exception {
        // 準備引數：同一樣式段裡的製表符、軟分頁（renderedPageBreaks 記錄的 \f）、硬分頁；不安全的連結、文件內書籤；日期控制元件
        // 位置：甲0 \t1 乙2 \f3 丙4 \f5 丁6 \r7 壞8 鏈9 書10 籤11 \r12 日13 期14 \r15 \n16
        String stream = "甲\t乙\f丙\f丁\r壞鏈書籤\r日期\r\n";
        JSONObject body = new JSONObject();
        body.put("dataStream", stream);
        body.put("textRuns", JSON.parseArray("[{\"st\":0,\"ed\":7,\"ts\":{\"bl\":1}}]"));
        body.put("paragraphs", JSON.parseArray("[{\"startIndex\":7},{\"startIndex\":12},{\"startIndex\":15}]"));
        body.put("sectionBreaks", JSON.parseArray("[{\"startIndex\":16}]"));
        body.put("renderedPageBreaks", JSON.parseArray("[3]"));
        body.put("customRanges", JSON.parseArray("[{\"rangeId\":\"l1\",\"rangeType\":0,\"startIndex\":8,\"endIndex\":9,"
                + "\"properties\":{\"url\":\"javascript:alert(1)\"}},{\"rangeId\":\"l2\",\"rangeType\":0,\"startIndex\":10,"
                + "\"endIndex\":11,\"properties\":{\"url\":\"#bm\"}},{\"rangeId\":\"d1\",\"rangeType\":2,\"startIndex\":13,"
                + "\"endIndex\":14,\"properties\":{\"kind\":\"date\",\"alias\":\"簽訂日期\",\"tag\":\"signDate\","
                + "\"bindingPath\":\"header.signDate\",\"date\":{\"format\":\"YYYY年MM月DD日\",\"fullDate\":\"2020-01-01\"}}}]"));
        JSONObject snapshot = new JSONObject().fluentPut("id", "inline").fluentPut("body", body).fluentPut("documentStyle", new JSONObject());
        JSONObject filled = AjWordSnapshotFiller.fill(snapshot, java.util.Collections.singletonMap("header",
                java.util.Collections.singletonList(new JSONObject().fluentPut("signDate", " 2024-5-1 "))));
        // 斷言：填數後軟分頁隨字元保留；日期按格式顯示，date.fullDate 同步更新
        JSONObject filledBody = filled.getJSONObject("body");
        assertEquals(java.util.Collections.singletonList(3), filledBody.getJSONArray("renderedPageBreaks"));
        assertTrue(filledBody.getString("dataStream").contains("\r2024年05月01日\r"), filledBody.getString("dataStream"));
        JSONObject date = filledBody.getJSONArray("customRanges").stream().map(o -> (JSONObject) o)
                .filter(o -> o.getIntValue("rangeType") == 2).findFirst().get().getJSONObject("properties");
        assertEquals("2024-5-1", date.getString("sdtValue"));
        assertEquals("2024-5-1", date.getJSONObject("date").getString("fullDate"));

        // 呼叫
        byte[] docx = AjWordDocxWriter.write(filled, null);

        // 斷言：文字與製表符、分頁按順序；軟分頁寫成 w:lastRenderedPageBreak，只有一個硬分頁
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            String xml = document.getDocument().xmlText();
            int tab = xml.indexOf("<w:tab/>");
            int soft = xml.indexOf("<w:lastRenderedPageBreak/>");
            int hard = xml.indexOf("w:type=\"page\"");
            assertTrue(xml.indexOf("甲") < tab && tab < xml.indexOf("乙") && xml.indexOf("乙") < soft && soft < xml.indexOf("丙"), xml);
            assertTrue(xml.indexOf("丙") < hard && hard < xml.indexOf("丁") && hard == xml.lastIndexOf("w:type=\"page\""), xml);
            // 不安全的連結按普通文字寫出，書籤連結寫成 w:anchor
            assertFalse(xml.contains("javascript"), xml);
            assertEquals(0, document.getHyperlinks().length);
            assertTrue(xml.contains("w:anchor=\"bm\""), xml);
            assertEquals("壞鏈書籤", document.getParagraphs().get(1).getText());
        }
    }

    @Test
    public void testWrite_dateFullDate() throws Exception {
        // 準備引數：日期控制元件的 date.fullDate 為 ISO 日期
        JSONObject snapshot = AjWordSnapshotFiller.fill(template(), data(salesRows()));
        JSONObject sdt = snapshot.getJSONObject("body").getJSONArray("customRanges").getJSONObject(0);
        sdt.getJSONObject("properties").fluentPut("kind", "date").fluentPut("yudaoKind", "date")
                .put("date", new JSONObject().fluentPut("fullDate", "2024-05-01").fluentPut("format", "YYYY/MM/DD"));

        // 呼叫
        byte[] docx = AjWordDocxWriter.write(snapshot, null);

        // 斷言：w:date 帶 w:fullDate、格式，導回時日期不丟
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            String xml = document.getParagraphs().get(2).getCTP().xmlText();
            assertTrue(xml.contains("w:fullDate=\"2024-05-01T00:00:00"), xml);
            assertTrue(xml.contains("YYYY/MM/DD"), xml);
        }
        JSONObject imported = AjWordDocxImporter.read(docx, null).getSnapshot();
        JSONObject properties = imported.getJSONObject("body").getJSONArray("customRanges").stream().map(o -> (JSONObject) o)
                .filter(o -> o.getIntValue("rangeType") == 2).findFirst().get().getJSONObject("properties");
        assertEquals("2024-05-01", properties.getJSONObject("date").getString("fullDate"));
    }

    @Test
    public void testWrite_invalidFullDate() throws Exception {
        // 準備引數：日期控制元件的 date.fullDate 格式像日期，但不是有效日期
        JSONObject snapshot = AjWordSnapshotFiller.fill(template(), data(salesRows()));
        JSONObject sdt = snapshot.getJSONObject("body").getJSONArray("customRanges").getJSONObject(0);
        sdt.getJSONObject("properties").fluentPut("kind", "date").fluentPut("yudaoKind", "date")
                .put("date", new JSONObject().fluentPut("fullDate", "2024-02-30").fluentPut("format", "YYYY-MM-DD"));

        // 呼叫：不因單個日期失敗
        byte[] docx = AjWordDocxWriter.write(snapshot, null);

        // 斷言：省略 w:fullDate，可見文字照常
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            String xml = document.getParagraphs().get(2).getCTP().xmlText();
            assertTrue(xml.contains("w:date"), xml);
            assertFalse(xml.contains("w:fullDate"), xml);
            assertFalse(document.getParagraphs().get(2).getText().isEmpty(), xml);
        }
    }

    @Test
    public void testWrite_pageFields() throws Exception {
        // 準備引數：頁尾同瀏覽器匯入的真實快照（頁碼快取文字沒有樣式段，複合域），預設、首頁、偶數頁共用這一個頁尾；
        // 頁首為只有 field.fieldType 的複合域；正文為帶樣式的簡單域，指令帶 \* MERGEFORMAT、小寫
        // 頁尾位置：內0 … 第10 空11 1(12) 空13 頁14 空15 /16 空17 共18 空19 1(20) 空21 頁22 \r23 \n24
        JSONObject footer = new JSONObject();
        footer.put("dataStream", "內部資料·請勿外傳　第 1 頁 / 共 1 頁\r\n");
        footer.put("textRuns", JSON.parseArray("[{\"st\":0,\"ed\":12,\"ts\":{\"fs\":9}},{\"st\":13,\"ed\":20,\"ts\":{\"fs\":9}},"
                + "{\"st\":21,\"ed\":23,\"ts\":{\"fs\":9}}]"));
        footer.put("paragraphs", JSON.parseArray("[{\"startIndex\":23,\"paragraphStyle\":{\"horizontalAlign\":2}}]"));
        footer.put("sectionBreaks", JSON.parseArray("[{\"startIndex\":24}]"));
        footer.put("customRanges", JSON.parseArray("[" + docField("fld_page", 12, 12, "\"fieldInstr\":\"PAGE\",\"fieldSimple\":false,"
                + "\"field\":{\"fieldType\":\"PAGE\",\"instrText\":\"PAGE\",\"value\":\"1\",\"sourceKind\":\"complex\",\"startIndex\":99,\"endIndex\":99}")
                + "," + docField("fld_pages", 20, 20, "\"fieldInstr\":\"NUMPAGES\",\"fieldSimple\":false,"
                + "\"field\":{\"fieldType\":\"NUMPAGES\",\"instrText\":\"NUMPAGES\",\"value\":\"1\",\"sourceKind\":\"complex\"}") + "]"));
        // 頁首位置：共0 2(1) 頁2 \r3 \n4
        JSONObject header = new JSONObject();
        header.put("dataStream", "共2頁\r\n");
        header.put("paragraphs", JSON.parseArray("[{\"startIndex\":3}]"));
        header.put("sectionBreaks", JSON.parseArray("[{\"startIndex\":4}]"));
        header.put("customRanges", JSON.parseArray("[" + docField("fld_h", 1, 1,
                "\"fieldSimple\":false,\"field\":{\"fieldType\":\"NUMPAGES\"}") + "]"));
        // 正文位置：第0 3(1) 頁2 \r3 \n4
        JSONObject body = new JSONObject();
        body.put("dataStream", "第3頁\r\n");
        body.put("textRuns", JSON.parseArray("[{\"st\":0,\"ed\":3,\"ts\":{\"bl\":1}}]"));
        body.put("paragraphs", JSON.parseArray("[{\"startIndex\":3}]"));
        body.put("sectionBreaks", JSON.parseArray("[{\"startIndex\":4}]"));
        body.put("customRanges", JSON.parseArray("[" + docField("fld_b", 1, 1,
                "\"field\":{\"fieldType\":\"PAGE\",\"instrText\":\" page \\\\* MERGEFORMAT \",\"sourceKind\":\"simple\"}") + "]"));
        JSONObject documentStyle = new JSONObject().fluentPut("defaultHeaderId", "h1").fluentPut("defaultFooterId", "f1")
                .fluentPut("firstPageFooterId", "f1").fluentPut("evenPageFooterId", "f1")
                .fluentPut("useFirstPageHeaderFooter", 1).fluentPut("evenAndOddHeaders", 1);
        JSONObject snapshot = new JSONObject().fluentPut("id", "fields").fluentPut("body", body).fluentPut("documentStyle", documentStyle)
                .fluentPut("headers", new JSONObject().fluentPut("h1", new JSONObject().fluentPut("headerId", "h1").fluentPut("body", header)))
                .fluentPut("footers", new JSONObject().fluentPut("f1", new JSONObject().fluentPut("footerId", "f1").fluentPut("body", footer)));
        // 同匯出：先經過填數
        JSONObject filled = AjWordSnapshotFiller.fill(snapshot, java.util.Collections.emptyMap());

        // 呼叫
        byte[] docx = AjWordDocxWriter.write(filled, null);
        writeSample("page-fields.docx", docx);

        // 斷言
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            // 頁尾：預設、首頁、偶數頁三個頁尾各寫一遍，每個都是 PAGE、NUMPAGES 兩個複合域；前後文字、快取結果各一次，順序不變
            assertEquals(3, document.getFooterList().size());
            for (XWPFFooter item : document.getFooterList()) {
                String xml = item._getHdrFtr().xmlText();
                assertEquals(2, count(xml, "w:fldCharType=\"begin\""), xml);
                assertEquals(2, count(xml, "w:fldCharType=\"separate\""), xml);
                assertEquals(2, count(xml, "w:fldCharType=\"end\""), xml);
                assertEquals(1, count(xml, ">內部資料·請勿外傳　第 </w:t>"), xml);
                assertEquals(1, count(xml, "> 頁 / 共 </w:t>"), xml);
                assertEquals(1, count(xml, "> 頁</w:t>"), xml);
                assertEquals(2, count(xml, ">1</w:t>"), xml);
                assertFalse(xml.contains("w:fldSimple"), xml);
                int[] order = {xml.indexOf("第 </w:t>"), xml.indexOf("w:fldCharType=\"begin\""), xml.indexOf("> PAGE </w:instrText>"),
                        xml.indexOf("w:fldCharType=\"separate\""), xml.indexOf(">1</w:t>"), xml.indexOf("w:fldCharType=\"end\""),
                        xml.indexOf("> 頁 / 共 </w:t>"), xml.indexOf("> NUMPAGES </w:instrText>"), xml.lastIndexOf(">1</w:t>"),
                        xml.lastIndexOf("w:fldCharType=\"end\""), xml.indexOf("> 頁</w:t>")};
                for (int k = 1; k < order.length; k++) {
                    assertTrue(order[k - 1] >= 0 && order[k - 1] < order[k], k + " " + xml);
                }
                // 前後文字保留 9 磅，頁碼快取文字沒有樣式段時不寫樣式（同瀏覽器匯出）
                assertEquals(3, count(xml, "<w:sz w:val=\"18\"/>"), xml);
                assertEquals("內部資料·請勿外傳　第 1 頁 / 共 1 頁", item.getText().trim());
            }
            // 頁首：只有 field.fieldType 時按它寫 NUMPAGES 複合域
            String headerXml = document.getHeaderList().get(0)._getHdrFtr().xmlText();
            assertEquals(1, count(headerXml, "> NUMPAGES </w:instrText>"), headerXml);
            assertEquals(1, count(headerXml, ">2</w:t>"), headerXml);
            // 正文：簡單域寫 w:fldSimple，指令按匹配結果寫固定的 PAGE \* MERGEFORMAT，快取結果保留加粗；前後文字各一次
            XWPFParagraph paragraph = document.getParagraphs().get(0);
            String bodyXml = paragraph.getCTP().xmlText();
            assertEquals(1, paragraph.getCTP().sizeOfFldSimpleArray(), bodyXml);
            assertEquals(" PAGE \\* MERGEFORMAT ", paragraph.getCTP().getFldSimpleArray(0).getInstr());
            assertTrue(bodyXml.substring(bodyXml.indexOf("<w:fldSimple"), bodyXml.indexOf("</w:fldSimple>")).contains("<w:b w:val=\"on\"/>"), bodyXml);
            assertTrue(bodyXml.indexOf(">第</w:t>") < bodyXml.indexOf("w:fldSimple") && bodyXml.indexOf(">3</w:t>") < bodyXml.indexOf(">頁</w:t>"), bodyXml);
            assertEquals(1, count(bodyXml, ">3</w:t>"), bodyXml);
        }
    }

    @Test
    public void testWrite_pageFieldCachedStyles() throws Exception {
        // 準備引數：快取的多位頁碼分兩個樣式段；簡單域 12（1 加粗、2 斜體），複合域 34（3 紅色、4 無樣式段）
        // 位置：第0 1(1) 2(2) 頁3 \r4 共5 3(6) 4(7) 頁8 \r9 \n10
        JSONObject body = new JSONObject();
        body.put("dataStream", "第12頁\r共34頁\r\n");
        body.put("textRuns", JSON.parseArray("[{\"st\":1,\"ed\":2,\"ts\":{\"bl\":1}},{\"st\":2,\"ed\":3,\"ts\":{\"it\":1}},"
                + "{\"st\":6,\"ed\":7,\"ts\":{\"cl\":{\"rgb\":\"#FF0000\"}}}]"));
        body.put("paragraphs", JSON.parseArray("[{\"startIndex\":4},{\"startIndex\":9}]"));
        body.put("sectionBreaks", JSON.parseArray("[{\"startIndex\":10}]"));
        body.put("customRanges", JSON.parseArray("[" + docField("s", 1, 2, "\"fieldInstr\":\"PAGE\",\"fieldSimple\":true") + ","
                + docField("c", 6, 7, "\"fieldInstr\":\"numpages  \\\\*mergeformat\",\"fieldSimple\":false") + "]"));
        JSONObject snapshot = new JSONObject().fluentPut("id", "styles").fluentPut("body", body).fluentPut("documentStyle", new JSONObject());
        JSONObject filled = AjWordSnapshotFiller.fill(snapshot, java.util.Collections.emptyMap());

        // 呼叫
        byte[] docx = AjWordDocxWriter.write(filled, null);

        // 斷言
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            // 簡單域：w:fldSimple 裡兩個 run，各自保留加粗、斜體
            XWPFParagraph simple = document.getParagraphs().get(0);
            assertEquals(1, simple.getCTP().sizeOfFldSimpleArray(), simple.getCTP().xmlText());
            org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSimpleField simpleField = simple.getCTP().getFldSimpleArray(0);
            assertEquals(" PAGE ", simpleField.getInstr());
            assertEquals(2, simpleField.sizeOfRArray(), simpleField.xmlText());
            XWPFRun one = new XWPFRun(simpleField.getRArray(0), simple);
            XWPFRun two = new XWPFRun(simpleField.getRArray(1), simple);
            assertEquals("1", one.text());
            assertTrue(one.isBold() && !one.isItalic(), simpleField.xmlText());
            assertEquals("2", two.text());
            assertTrue(two.isItalic() && !two.isBold(), simpleField.xmlText());
            // 複合域：MERGEFORMAT 按固定寫法寫回；separate 與 end 之間兩個 run，3 紅色、4 不帶顏色
            XWPFParagraph complex = document.getParagraphs().get(1);
            String complexXml = complex.getCTP().xmlText();
            assertEquals(1, count(complexXml, "> NUMPAGES \\* MERGEFORMAT </w:instrText>"), complexXml);
            List<XWPFRun> runs = complex.getRuns();
            int separate = -1;
            int end = -1;
            for (int k = 0; k < runs.size(); k++) {
                CTR ctr = runs.get(k).getCTR();
                if (ctr.sizeOfFldCharArray() > 0 && ctr.getFldCharArray(0).getFldCharType() == STFldCharType.SEPARATE) {
                    separate = k;
                } else if (ctr.sizeOfFldCharArray() > 0 && ctr.getFldCharArray(0).getFldCharType() == STFldCharType.END) {
                    end = k;
                }
            }
            assertTrue(separate >= 0 && end == separate + 3, complexXml);
            assertEquals("3", runs.get(separate + 1).text());
            assertEquals("FF0000", runs.get(separate + 1).getColor(), complexXml);
            assertEquals("4", runs.get(separate + 2).text());
            assertNull(runs.get(separate + 2).getColor(), complexXml);
            // 原快取文字：各只出現一次
            assertEquals("第12頁", simple.getText());
            assertEquals("共34頁", complex.getText());
        }
    }

    @Test
    public void testWrite_pageFieldInvalidIndexes() throws Exception {
        // 準備引數：頁碼域的外層起止缺失、為小數、為字串時，若按 getIntValue 解析都會落到位置 0 的 5 上；
        // 另一個不是 docField 的 rangeType 5 區間同樣缺起止，保持原有處理
        // 位置：5(0) 頁1 \r2 \n3
        JSONObject body = new JSONObject();
        body.put("dataStream", "5頁\r\n");
        body.put("textRuns", JSON.parseArray("[{\"st\":0,\"ed\":2,\"ts\":{\"bl\":1}}]"));
        body.put("paragraphs", JSON.parseArray("[{\"startIndex\":2}]"));
        body.put("sectionBreaks", JSON.parseArray("[{\"startIndex\":3}]"));
        body.put("customRanges", JSON.parseArray("["
                + "{\"rangeId\":\"missing\",\"rangeType\":5,\"properties\":{\"yudaoBlockKind\":\"docField\",\"fieldInstr\":\"PAGE\"}},"
                + "{\"rangeId\":\"decimal\",\"rangeType\":5,\"startIndex\":0,\"endIndex\":0.5,"
                + "\"properties\":{\"yudaoBlockKind\":\"docField\",\"fieldInstr\":\"PAGE\",\"fieldSimple\":false}},"
                + "{\"rangeId\":\"text\",\"rangeType\":5,\"startIndex\":\"0\",\"endIndex\":0,"
                + "\"properties\":{\"yudaoBlockKind\":\"docField\",\"fieldInstr\":\"NUMPAGES\"}},"
                + "{\"rangeId\":\"other\",\"rangeType\":5,\"properties\":{\"fieldInstr\":\"PAGE\"}}]"));
        JSONObject snapshot = new JSONObject().fluentPut("id", "indexes").fluentPut("body", body).fluentPut("documentStyle", new JSONObject());
        JSONObject plain = JSON.parseObject(snapshot.toJSONString());
        plain.getJSONObject("body").remove("customRanges");
        // 對照：外層起止明確為 0 時是合法的頁碼域
        JSONObject valid = JSON.parseObject(snapshot.toJSONString());
        valid.getJSONObject("body").put("customRanges", JSON.parseArray("[" + docField("zero", 0, 0, "\"fieldInstr\":\"PAGE\"") + "]"));

        // 呼叫：同匯出，先經過填數
        JSONObject filled = AjWordSnapshotFiller.fill(snapshot, java.util.Collections.emptyMap());
        byte[] docx = AjWordDocxWriter.write(filled, null);
        byte[] plainDocx = AjWordDocxWriter.write(AjWordSnapshotFiller.fill(plain, java.util.Collections.emptyMap()), null);
        byte[] validDocx = AjWordDocxWriter.write(AjWordSnapshotFiller.fill(valid, java.util.Collections.emptyMap()), null);

        // 斷言：填數後只留下非 docField 的區間（仍按原處理落在 0），三個無效的頁碼域不掛區間
        List<Object> ranges = filled.getJSONObject("body").getJSONArray("customRanges");
        assertEquals(1, ranges.size(), filled.toJSONString());
        assertEquals("other", ((JSONObject) ranges.get(0)).getString("rangeId"));
        assertEquals(0, ((JSONObject) ranges.get(0)).getIntValue("startIndex"));
        // 斷言：不寫域，快取的 5 與沒有這些區間時完全相同，按普通文字寫出
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx));
             XWPFDocument plainDocument = new XWPFDocument(new ByteArrayInputStream(plainDocx));
             XWPFDocument validDocument = new XWPFDocument(new ByteArrayInputStream(validDocx))) {
            String xml = document.getDocument().xmlText();
            assertFalse(xml.contains("fldChar") || xml.contains("fldSimple") || xml.contains("instrText"), xml);
            assertEquals(plainDocument.getDocument().xmlText(), xml);
            assertEquals("5頁", document.getParagraphs().get(0).getText());
            // 對照：位置 0 的合法頁碼域寫成 w:fldSimple
            XWPFParagraph validParagraph = validDocument.getParagraphs().get(0);
            assertEquals(1, validParagraph.getCTP().sizeOfFldSimpleArray(), validParagraph.getCTP().xmlText());
            assertEquals(" PAGE ", validParagraph.getCTP().getFldSimpleArray(0).getInstr());
        }
    }

    @Test
    public void testWrite_pageFieldFallback() throws Exception {
        // 準備引數：不認識的域、帶其他指令或開關的頁碼、缺 yudaoBlockKind、field 不是物件、跨段、缺 endIndex、區間裡有製表符，都不寫成域
        String stream = "日期2024-01-01；注入9；羅馬ii；無類7；串8\r跨\r缺5；表\t6\r\n";
        JSONObject body = new JSONObject();
        body.put("dataStream", stream);
        body.put("textRuns", JSON.parseArray("[{\"st\":0,\"ed\":" + stream.indexOf('\r') + ",\"ts\":{\"bl\":1}}]"));
        body.put("paragraphs", JSON.parseArray("[{\"startIndex\":" + stream.indexOf('\r') + "},{\"startIndex\":" + stream.indexOf("\r缺")
                + "},{\"startIndex\":" + stream.lastIndexOf('\r') + "}]"));
        body.put("sectionBreaks", JSON.parseArray("[{\"startIndex\":" + stream.indexOf('\n') + "}]"));
        int date = stream.indexOf("2024");
        int inject = stream.indexOf('9');
        int roman = stream.indexOf("ii");
        int cross = stream.indexOf('8');
        int missing = stream.indexOf('5');
        int tab = stream.indexOf('\t');
        body.put("customRanges", JSON.parseArray("["
                + docField("u1", date, date + 9, "\"fieldInstr\":\"DATE\",\"field\":{\"fieldType\":\"DATE\",\"sourceKind\":\"complex\"}") + ","
                + docField("u2", inject, inject, "\"fieldInstr\":\"PAGE INCLUDETEXT \\\"c:/secret.txt\\\"\",\"fieldSimple\":false") + ","
                + docField("u3", roman, roman + 1, "\"field\":{\"fieldType\":\"PAGE\",\"instrText\":\"PAGE \\\\* roman\",\"sourceKind\":\"complex\"}") + ","
                + "{\"rangeId\":\"u4\",\"rangeType\":5,\"startIndex\":" + stream.indexOf('7') + ",\"endIndex\":" + stream.indexOf('7')
                + ",\"properties\":{\"fieldInstr\":\"PAGE\"}},"
                + docField("u5", stream.indexOf('期'), stream.indexOf('期'), "\"field\":\"PAGE\"") + ","
                + docField("u6", cross, stream.indexOf('跨'), "\"fieldInstr\":\"PAGE\"") + ","
                + "{\"rangeId\":\"u7\",\"rangeType\":5,\"startIndex\":" + missing + ",\"properties\":{\"yudaoBlockKind\":\"docField\",\"fieldInstr\":\"PAGE\"}},"
                + docField("u8", tab, tab + 1, "\"fieldInstr\":\"NUMPAGES\"") + "]"));
        JSONObject snapshot = new JSONObject().fluentPut("id", "fallback").fluentPut("body", body).fluentPut("documentStyle", new JSONObject());
        JSONObject plain = JSON.parseObject(snapshot.toJSONString());
        plain.getJSONObject("body").remove("customRanges");

        // 呼叫
        byte[] docx = AjWordDocxWriter.write(snapshot, null);
        byte[] plainDocx = AjWordDocxWriter.write(plain, null);

        // 斷言：不寫域，也不輸出快照裡的指令；快取文字、樣式段的合併與沒有這些區間時完全相同
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx));
             XWPFDocument plainDocument = new XWPFDocument(new ByteArrayInputStream(plainDocx))) {
            String xml = document.getDocument().xmlText();
            assertFalse(xml.contains("fldChar") || xml.contains("fldSimple") || xml.contains("instrText"), xml);
            assertFalse(xml.contains("INCLUDETEXT") || xml.contains("secret") || xml.contains("roman"), xml);
            assertEquals(plainDocument.getDocument().xmlText(), xml);
            assertEquals("日期2024-01-01；注入9；羅馬ii；無類7；串8", document.getParagraphs().get(0).getText());
            assertEquals(1, document.getParagraphs().get(0).getRuns().size());
        }
    }

    /**
     * 頁碼等文件域的自定義區間（rangeType 5、yudaoBlockKind 為 docField），properties 的其餘欄位為 extra
     */
    private static String docField(String id, int start, int end, String extra) {
        return "{\"rangeId\":\"" + id + "\",\"rangeType\":5,\"startIndex\":" + start + ",\"endIndex\":" + end
                + ",\"properties\":{\"yudaoBlockKind\":\"docField\"," + extra + "}}";
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + part.length())) {
            count++;
        }
        return count;
    }

    private static List<String> texts(XWPFTableRow row) {
        return row.getTableCells().stream().map(XWPFTableCell::getText).collect(Collectors.toList());
    }

}
