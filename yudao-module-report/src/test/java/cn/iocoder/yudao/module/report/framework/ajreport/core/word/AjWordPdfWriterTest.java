package cn.iocoder.yudao.module.report.framework.ajreport.core.word;

import cn.hutool.core.codec.Base64;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfSystemFontFinder;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.PDFStreamEngine;
import org.apache.pdfbox.contentstream.operator.Operator;
import org.apache.pdfbox.contentstream.operator.state.Concatenate;
import org.apache.pdfbox.contentstream.operator.state.Restore;
import org.apache.pdfbox.contentstream.operator.state.Save;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSNumber;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.pdfbox.util.Matrix;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.*;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_EXCEL_PDF_FONT_NOT_FOUND;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordTestFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjWordPdfWriter} 的單元測試：用 PDFBox 讀回 PDF，斷言文字層、分頁、頁首、表格、圖片
 *
 * 需要系統裡有中文字型，找不到時跳過，見 {@link AjWordTestFixtures#requireSystemFont()}
 *
 * @author 芋道原始碼
 */
public class AjWordPdfWriterTest {

    @Test
    public void testWrite_filledTemplate_chineseTextLayerAndHeader() throws Exception {
        // 準備引數：同預覽填好資料的範本（明細 3 行）
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        JSONObject snapshot = AjWordSnapshotFiller.fill(template(), data(salesRows()));

        // 呼叫
        byte[] pdf = AjWordPdfWriter.write(snapshot, null, null, fontFinder);
        writeSample("print-filled.pdf", pdf);

        // 斷言：A4 一頁；中文是可提取的文字，字型子集嵌入
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(1, document.getNumberOfPages());
            PDPage page = document.getPage(0);
            assertEquals(595.28, page.getMediaBox().getWidth(), 0.01);
            assertEquals(841.89, page.getMediaBox().getHeight(), 0.01);
            String text = text(document, 1);
            assertTrue(text.contains("銷售報告 2024"), text);
            assertTrue(text.contains("負責人：王經理，地區：華東"), text);
            assertTrue(text.contains("頁首 華東 銷售報告"), text);
            assertTrue(text.contains("序號") && text.contains("張三") && text.contains("王五") && text.contains("合計"), text);
            PDFont font = page.getResources().getFont(page.getResources().getFontNames().iterator().next());
            assertTrue(font instanceof PDType0Font, String.valueOf(font));
            assertTrue(font.isEmbedded());
        }
    }

    @Test
    public void testWrite_manyRows_paginatedWithRepeatedTableHeader() throws Exception {
        // 準備引數：明細 200 行，範本的表頭行跨頁重複（明細行不是第一行，填數時設為重複表頭）
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        List<JSONObject> rows = new ArrayList<>();
        for (int i = 1; i <= 200; i++) {
            rows.add(new JSONObject().fluentPut("name", "員工" + i + "號").fluentPut("amount", i));
        }
        JSONObject snapshot = AjWordSnapshotFiller.fill(template(), data(rows));

        // 呼叫
        byte[] pdf = AjWordPdfWriter.write(snapshot, null, null, fontFinder);
        writeSample("print-200-rows.pdf", pdf);

        // 斷言：分成多頁；每頁都有頁首，有明細的頁都先有表頭；所有明細行、合計都在，且只出現一次
        try (PDDocument document = Loader.loadPDF(pdf)) {
            int pages = document.getNumberOfPages();
            assertTrue(pages >= 3, "頁數：" + pages);
            StringBuilder all = new StringBuilder();
            for (int p = 1; p <= pages; p++) {
                String text = text(document, p);
                all.append(text);
                assertTrue(text.contains("頁首 華東 銷售報告"), "第 " + p + " 頁：" + text);
                if (text.contains("員工")) {
                    assertTrue(text.contains("序號") && text.contains("姓名") && text.contains("金額"), "第 " + p + " 頁：" + text);
                    assertTrue(text.indexOf("序號") < text.indexOf("員工"), "第 " + p + " 頁：" + text);
                }
            }
            for (int i = 1; i <= 200; i++) {
                assertEquals(1, count(all.toString(), "員工" + i + "號"), "員工" + i + "號");
            }
            // 斷言：合計行與最後一條明細同頁（表格後的段落可以落到下一頁）
            assertEquals(1, count(all.toString(), "合計"));
            for (int p = 1; p <= pages; p++) {
                String text = text(document, p);
                assertEquals(text.contains("員工200號"), text.contains("合計"), "第 " + p + " 頁：" + text);
            }
        }
    }

    @Test
    public void testWrite_mergedCellsImageBreaksHeadersLandscape() throws Exception {
        // 準備引數：橫向紙張、首頁不同的頁首；跨列、跨行合併的表格；圖片；軟分頁（不分頁）、硬分頁；一段很長的文字
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        Doc doc = new Doc();
        doc.paragraph("標題甲");
        doc.table("t1", new String[][]{{"合併標題", ""}, {"跨行", "B1"}, {"", "B2"}});
        doc.image("img1");
        doc.paragraph("長文" + repeat("排版換行測試，", 60));
        int soft = doc.paragraph("軟\f分頁") + 1;
        doc.paragraph("\f");
        doc.paragraph("第二頁正文");
        JSONObject body = doc.body();
        body.put("renderedPageBreaks", new JSONArray().fluentAdd(soft));
        JSONObject tableSource = new JSONObject().fluentPut("t1", new JSONObject().fluentPut("tableId", "t1")
                .fluentPut("tableColumns", new JSONArray()
                        .fluentAdd(new JSONObject().fluentPut("size", new JSONObject().fluentPut("width", new JSONObject().fluentPut("v", 120))))
                        .fluentAdd(new JSONObject().fluentPut("size", new JSONObject().fluentPut("width", new JSONObject().fluentPut("v", 120)))))
                .fluentPut("tableRows", new JSONArray()
                        .fluentAdd(row(cell(1, 2), cell(1, 0)))
                        .fluentAdd(row(cell(2, 1), cell(1, 1)))
                        .fluentAdd(row(cell(0, 1), cell(1, 1)))));
        JSONObject drawings = new JSONObject().fluentPut("img1", new JSONObject().fluentPut("drawingId", "img1")
                .fluentPut("source", "data:image/png;base64," + Base64.encode(png()))
                .fluentPut("docTransform", new JSONObject().fluentPut("size", new JSONObject().fluentPut("width", 50).fluentPut("height", 40))));
        JSONObject snapshot = new JSONObject().fluentPut("body", body).fluentPut("tableSource", tableSource).fluentPut("drawings", drawings)
                .fluentPut("documentStyle", new JSONObject()
                        .fluentPut("pageSize", new JSONObject().fluentPut("width", 841.89).fluentPut("height", 595.28))
                        .fluentPut("marginLeft", 50).fluentPut("marginRight", 50)
                        .fluentPut("useFirstPageHeaderFooter", 1).fluentPut("firstPageHeaderId", "h_first").fluentPut("defaultHeaderId", "h_default"))
                .fluentPut("headers", new JSONObject()
                        .fluentPut("h_first", story("首頁頁首")).fluentPut("h_default", story("預設頁首")));

        // 呼叫
        byte[] pdf = AjWordPdfWriter.write(snapshot, null, null, fontFinder);
        writeSample("print-edge.pdf", pdf);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            // 斷言：軟分頁不分頁，硬分頁另起一頁；橫向紙張
            assertEquals(2, document.getNumberOfPages());
            PDPage first = document.getPage(0);
            assertEquals(841.89, first.getMediaBox().getWidth(), 0.01);
            assertEquals(595.28, first.getMediaBox().getHeight(), 0.01);
            // 斷言：第一頁用首頁頁首，第二頁用預設頁首
            String page1 = text(document, 1);
            String page2 = text(document, 2);
            assertTrue(page1.contains("首頁頁首") && !page1.contains("預設頁首"), page1);
            assertTrue(page2.contains("預設頁首") && !page2.contains("首頁頁首"), page2);
            assertTrue(page2.contains("第二頁正文") && !page1.contains("第二頁正文"), page1);
            // 斷言：合併單元格的內容只畫一次；軟分頁前後的文字在同一頁
            assertEquals(1, count(page1, "合併標題"));
            assertEquals(1, count(page1, "跨行"));
            assertTrue(page1.contains("B1") && page1.contains("B2"), page1);
            assertTrue(page1.contains("軟") && page1.contains("分頁"), page1);
            // 斷言：圖片畫在第一頁
            int images = 0;
            for (COSName name : first.getResources().getXObjectNames()) {
                if (first.getResources().isImageXObject(name)) {
                    images++;
                }
            }
            assertEquals(1, images);
            // 斷言：長段落按寬度換行，行首沒有逗號（避頭），文字都在左右頁邊距之內
            for (String line : page1.split("\n")) {
                assertFalse(line.startsWith("，"), line);
            }
            assertTrue(page1.contains("排版換行測試，排版換行測試，"), page1);
            for (TextPosition position : positions(document, 1)) {
                assertTrue(position.getXDirAdj() >= 50 - 0.5, position.getUnicode() + "@" + position.getXDirAdj());
                assertTrue(position.getXDirAdj() + position.getWidthDirAdj() <= 841.89 - 50 + 0.5,
                        position.getUnicode() + "@" + position.getXDirAdj());
            }
        }
    }

    @Test
    public void testWrite_longWord_splitInOnePass() throws Exception {
        // 準備引數：20 萬個字母連成的一個詞（沒有空格）
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        StringBuilder word = new StringBuilder();
        for (int i = 0; i < 200000; i++) {
            word.append((char) ('a' + i % 10));
        }
        Doc doc = new Doc();
        doc.paragraph(word.toString());
        JSONObject snapshot = new JSONObject().fluentPut("body", doc.body());

        // 呼叫：按行寬一次拆開，不隨長度平方變慢
        byte[] pdf = assertTimeout(Duration.ofSeconds(30), () -> AjWordPdfWriter.write(snapshot, null, null, fontFinder));

        // 斷言：字母一個不少；每頁的字都在左右頁邊距之內
        try (PDDocument document = Loader.loadPDF(pdf)) {
            int letters = 0;
            for (int p = 1; p <= document.getNumberOfPages(); p++) {
                for (char c : text(document, p).toCharArray()) {
                    letters += c >= 'a' && c <= 'j' ? 1 : 0;
                }
            }
            assertEquals(200000, letters);
            for (TextPosition position : positions(document, 1)) {
                assertTrue(position.getXDirAdj() >= 64 - 0.5, position.getUnicode() + "@" + position.getXDirAdj());
                assertTrue(position.getXDirAdj() + position.getWidthDirAdj() <= 595.28 - 64 + 0.5,
                        position.getUnicode() + "@" + position.getXDirAdj());
            }
        }
    }

    @Test
    public void testWrite_tableRowsAfterRepeatedHeader_notOverFooter() throws Exception {
        // 準備引數：表頭行（重複、固定 100 磅）；一組跨行合併的兩行（各固定 330 磅，單獨放得下一頁，加上表頭放不下，
        // 第二行的字靠下）；一行比一頁還高（90 段文字）；頁尾 3 行
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        StringBuilder tall = new StringBuilder();
        for (int i = 1; i <= 90; i++) {
            tall.append(i > 1 ? "\r" : "").append("長行").append(i).append("號");
        }
        Doc doc = new Doc();
        doc.table("t1", new String[][]{{"表頭甲", "表頭乙"}, {"首行", "首行乙"}, {"合併組", "組行1"}, {"", "組行2"},
                {tall.toString(), "高行乙"}, {"末行", "末行乙"}});
        JSONObject tableSource = new JSONObject().fluentPut("t1", new JSONObject().fluentPut("tableId", "t1")
                .fluentPut("tableColumns", columns(200, 200))
                .fluentPut("tableRows", new JSONArray()
                        .fluentAdd(exact(row(cell(1, 1), cell(1, 1)), 100).fluentPut("repeatHeaderRow", 1))
                        .fluentAdd(row(cell(1, 1), cell(1, 1)))
                        .fluentAdd(exact(row(cell(2, 1), cell(1, 1)), 330))
                        .fluentAdd(exact(row(cell(0, 1), cell(1, 1).fluentPut("vAlign", 4)), 330))
                        .fluentAdd(row(cell(1, 1), cell(1, 1)))
                        .fluentAdd(row(cell(1, 1), cell(1, 1)))));
        JSONObject snapshot = new JSONObject().fluentPut("body", doc.body()).fluentPut("tableSource", tableSource)
                .fluentPut("documentStyle", new JSONObject().fluentPut("marginFooter", 20).fluentPut("defaultFooterId", "f1"))
                .fluentPut("footers", new JSONObject().fluentPut("f1", story("頁尾一\r頁尾二\r頁尾三")));

        // 呼叫
        byte[] pdf = AjWordPdfWriter.write(snapshot, null, null, fontFinder);
        writeSample("print-tall-rows.pdf", pdf);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            // 斷言：正文的字都在正文區域內：頁尾第一行之上（至少隔開 7 磅，約一行的上升高度），不超出頁面
            StringBuilder all = new StringBuilder();
            for (int p = 1; p <= document.getNumberOfPages(); p++) {
                String text = text(document, p);
                all.append(text);
                assertTrue(text.contains("頁尾三"), "第 " + p + " 頁：" + text);
                float footerBaseline = baselines(document, p, "頁尾").get(0);
                for (TextPosition position : positions(document, p)) {
                    if (!"頁尾一二三".contains(position.getUnicode())) {
                        assertTrue(position.getYDirAdj() <= footerBaseline - 7 && position.getYDirAdj() >= 56,
                                "第 " + p + " 頁 " + position.getUnicode() + "@" + position.getYDirAdj() + " / " + footerBaseline);
                    }
                }
                // 斷言：續頁先重複表頭
                if (p > 1 && (text.contains("組行") || text.contains("長行") || text.contains("末行"))) {
                    assertTrue(text.contains("表頭甲") && text.indexOf("表頭甲") < text.indexOf(text.contains("組行") ? "組行"
                            : text.contains("長行") ? "長行" : "末行"), "第 " + p + " 頁：" + text);
                }
            }
            // 斷言：每行內容都在，且只出現一次（超高的行切開續頁，不丟、不重複）
            for (int i = 1; i <= 90; i++) {
                assertEquals(1, count(all.toString(), "長行" + i + "號"), "長行" + i + "號");
            }
            for (String part : new String[]{"首行乙", "合併組", "組行1", "組行2", "高行乙", "末行乙"}) {
                assertEquals(1, count(all.toString(), part), part);
            }
        }
    }

    @Test
    public void testWrite_imagesFitLineWidthAndBodyHeight() throws Exception {
        // 準備引數：左右各縮排 100 磅的段落裡很寬的圖片；很高的圖片；頁首、頁尾各 3 行佔去正文高度
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        Doc doc = new Doc();
        doc.paragraph("前文");
        doc.image("wide", new JSONObject().fluentPut("indentStart", new JSONObject().fluentPut("v", 100))
                .fluentPut("indentEnd", new JSONObject().fluentPut("v", 100)));
        doc.image("tall", null);
        String source = "data:image/png;base64," + Base64.encode(png());
        JSONObject drawings = new JSONObject()
                .fluentPut("wide", drawing(source, 2000, 200))
                .fluentPut("tall", drawing(source, 300, 3000));
        JSONObject snapshot = new JSONObject().fluentPut("body", doc.body()).fluentPut("drawings", drawings)
                .fluentPut("documentStyle", new JSONObject().fluentPut("marginTop", 30).fluentPut("marginBottom", 30)
                        .fluentPut("marginHeader", 20).fluentPut("marginFooter", 20)
                        .fluentPut("defaultHeaderId", "h1").fluentPut("defaultFooterId", "f1"))
                .fluentPut("headers", new JSONObject().fluentPut("h1", story("頁首一\r頁首二\r頁首三")))
                .fluentPut("footers", new JSONObject().fluentPut("f1", story("頁尾一\r頁尾二\r頁尾三")));

        // 呼叫
        byte[] pdf = AjWordPdfWriter.write(snapshot, null, null, fontFinder);
        writeSample("print-images-fit.pdf", pdf);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            // 斷言：兩張圖都畫了；寬圖在縮排之間；每張圖都在頁首最後一行之下、頁尾第一行之上（按距頁面頂邊比較）
            List<float[]> images = new ArrayList<>();
            for (int p = 1; p <= document.getNumberOfPages(); p++) {
                List<Float> headers = baselines(document, p, "頁首");
                float headerBaseline = headers.get(headers.size() - 1);
                float footerBaseline = baselines(document, p, "頁尾").get(0);
                for (float[] image : imageBounds(document, p)) {
                    float top = 841.89f - image[1] - image[3];
                    float bottom = 841.89f - image[1];
                    assertTrue(top >= headerBaseline && bottom <= footerBaseline,
                            "第 " + p + " 頁 " + Arrays.toString(image) + " / " + headerBaseline + " - " + footerBaseline);
                    images.add(image);
                }
            }
            assertEquals(2, images.size());
            float[] wide = images.get(0);
            assertTrue(wide[0] >= 64 + 100 - 0.5 && wide[0] + wide[2] <= 595.28 - 64 - 100 + 0.5, Arrays.toString(wide));
            assertEquals(10, wide[2] / wide[3], 0.01); // 等比
            float[] tallImage = images.get(1);
            assertEquals(0.1, tallImage[2] / tallImage[3], 0.001);
            assertTrue(tallImage[3] > 500, Arrays.toString(tallImage)); // 只縮到正文可用高度，不過度縮小
        }
    }

    @Test
    public void testWrite_mergedCellsLastRowExact_extraHeightToFlexibleRow() throws Exception {
        // 準備引數：第一列跨 3 行、內容 10 段；最後一行固定 20 磅，前兩行不固定；表格後一段
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        StringBuilder merged = new StringBuilder();
        for (int i = 1; i <= 10; i++) {
            merged.append(i > 1 ? "\r" : "").append("合併內容").append(i);
        }
        Doc doc = new Doc();
        doc.table("t1", new String[][]{{merged.toString(), "右1"}, {"", "右2"}, {"", "右3"}});
        doc.paragraph("表後");
        JSONObject tableSource = new JSONObject().fluentPut("t1", new JSONObject().fluentPut("tableId", "t1")
                .fluentPut("tableColumns", columns(150, 150))
                .fluentPut("tableRows", new JSONArray()
                        .fluentAdd(row(cell(3, 1), cell(1, 1)))
                        .fluentAdd(row(cell(0, 1), cell(1, 1)))
                        .fluentAdd(exact(row(cell(0, 1), cell(1, 1)), 20))));
        JSONObject snapshot = new JSONObject().fluentPut("body", doc.body()).fluentPut("tableSource", tableSource);

        // 呼叫
        byte[] pdf = AjWordPdfWriter.write(snapshot, null, null, fontFinder);

        // 斷言：合併單元格的內容都在表格之內（表後的段落之上），沒有被固定行高裁掉
        try (PDDocument document = Loader.loadPDF(pdf)) {
            float mergedBottom = 0;
            float after = Float.MAX_VALUE;
            String text = text(document, 1);
            assertTrue(text.contains("合併內容10") && text.contains("右3"), text);
            List<TextPosition> positions = positions(document, 1);
            for (int k = 0; k < positions.size(); k++) {
                TextPosition position = positions.get(k);
                if ("表".equals(position.getUnicode()) && k + 1 < positions.size() && "後".equals(positions.get(k + 1).getUnicode())) {
                    after = Math.min(after, position.getYDirAdj());
                } else if ("合".equals(position.getUnicode())) {
                    mergedBottom = Math.max(mergedBottom, position.getYDirAdj());
                }
            }
            assertTrue(mergedBottom > 0 && mergedBottom < after - 5, mergedBottom + " / " + after);
        }
    }

    @Test
    public void testWrite_sharedBorders_explicitWinsOverNeighbourDefault() throws Exception {
        // 準備引數：沒有 borderDefaults（預設細線網格）的三個表格
        // t1：2×2，第二行第一格的上邊為虛線；t2：第一格的右邊為虛線；t3：第二格的左邊宣告為無邊框
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        Doc doc = new Doc();
        doc.table("t1", new String[][]{{"A", "B"}, {"C", "D"}});
        doc.paragraph("間隔");
        doc.table("t2", new String[][]{{"E", "F"}});
        doc.paragraph("間隔");
        doc.table("t3", new String[][]{{"G", "H"}});
        JSONObject dashed = new JSONObject().fluentPut("dashStyle", 3).fluentPut("width", new JSONObject().fluentPut("v", 1));
        JSONObject none = new JSONObject().fluentPut("width", new JSONObject().fluentPut("v", 0));
        JSONObject tableSource = new JSONObject()
                .fluentPut("t1", new JSONObject().fluentPut("tableId", "t1").fluentPut("tableColumns", columns(100, 100))
                        .fluentPut("tableRows", new JSONArray().fluentAdd(row(cell(1, 1), cell(1, 1)))
                                .fluentAdd(row(cell(1, 1).fluentPut("borderTop", dashed), cell(1, 1)))))
                .fluentPut("t2", new JSONObject().fluentPut("tableId", "t2").fluentPut("tableColumns", columns(120, 120))
                        .fluentPut("tableRows", new JSONArray().fluentAdd(row(cell(1, 1).fluentPut("borderRight", dashed), cell(1, 1)))))
                .fluentPut("t3", new JSONObject().fluentPut("tableId", "t3").fluentPut("tableColumns", columns(150, 150))
                        .fluentPut("tableRows", new JSONArray().fluentAdd(row(cell(1, 1), cell(1, 1).fluentPut("borderLeft", none)))));
        JSONObject snapshot = new JSONObject().fluentPut("body", doc.body()).fluentPut("tableSource", tableSource);

        // 呼叫
        byte[] pdf = AjWordPdfWriter.write(snapshot, null, null, fontFinder);
        writeSample("print-borders.pdf", pdf);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            List<float[]> strokes = strokes(document, 1);
            // 斷言：t1 兩行之間第一格的橫線只畫一次，為虛線；中間的豎線各段不重疊（每段只畫一次）
            List<float[]> t1Dashed = new ArrayList<>();
            for (float[] stroke : strokes) {
                if (stroke[4] == 1 && near(stroke[1], stroke[3]) && near(Math.min(stroke[0], stroke[2]), 64)
                        && near(Math.max(stroke[0], stroke[2]), 164)) {
                    t1Dashed.add(stroke);
                }
            }
            assertEquals(1, t1Dashed.size());
            for (float[] stroke : strokes) {
                if (near(stroke[1], stroke[3]) && near(stroke[1], t1Dashed.get(0)[1]) && stroke[4] == 0) {
                    assertTrue(Math.min(stroke[0], stroke[2]) >= 164 - 0.01, Arrays.toString(stroke)); // 第一格上沒有實線
                }
            }
            List<float[]> t1Middle = verticalAt(strokes, 164);
            float length = 0;
            float top = -Float.MAX_VALUE;
            float bottom = Float.MAX_VALUE;
            for (float[] stroke : t1Middle) {
                length += Math.abs(stroke[1] - stroke[3]);
                top = Math.max(top, Math.max(stroke[1], stroke[3]));
                bottom = Math.min(bottom, Math.min(stroke[1], stroke[3]));
            }
            assertFalse(t1Middle.isEmpty());
            assertEquals(top - bottom, length, 0.01);
            // 斷言：t2 共用的豎線只有虛線一條，沒有被右邊格的預設實線蓋住
            List<float[]> t2 = verticalAt(strokes, 184);
            assertEquals(1, t2.size());
            assertEquals(1, t2.get(0)[4]);
            // 斷言：t3 共用的豎線宣告為無邊框，左邊格的預設邊框不畫
            assertEquals(0, verticalAt(strokes, 214).size());
            assertFalse(verticalAt(strokes, 364).isEmpty());
        }
    }

    @Test
    public void testWrite_pageBreakParagraphs_noExtraBlankPage() throws Exception {
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        // 1. 單獨一段的分頁符放在第 k 行之後（覆蓋頁面剛好排滿的位置）：不多出空白頁，後文在分頁符後的下一頁
        for (int k = 40; k <= 75; k++) {
            Doc doc = new Doc();
            for (int i = 1; i <= k; i++) {
                doc.paragraph("填充" + i);
            }
            doc.paragraph("\f");
            doc.paragraph("後文");
            byte[] pdf = AjWordPdfWriter.write(new JSONObject().fluentPut("body", doc.body()), null, null, fontFinder);
            try (PDDocument document = Loader.loadPDF(pdf)) {
                int pages = document.getNumberOfPages();
                for (int p = 1; p <= pages; p++) {
                    assertFalse(text(document, p).trim().isEmpty(), "k=" + k + " 第 " + p + " 頁為空白頁");
                }
                assertTrue(text(document, pages).contains("後文") && text(document, pages - 1).contains("填充" + k), "k=" + k);
            }
        }

        // 2. 連續兩個分頁符：中間留一頁空白頁（顯式分頁的語義不變）；段首分頁符的列表項，符號隨文字到下一頁
        Doc doc = new Doc();
        doc.paragraph("前文");
        doc.paragraph("\f\f");
        doc.paragraph("\f列表項");
        doc.last().put("bullet", new JSONObject().fluentPut("listId", "l1").fluentPut("listType", "ORDER_LIST"));
        byte[] pdf = AjWordPdfWriter.write(new JSONObject().fluentPut("body", doc.body()), null, null, fontFinder);
        writeSample("print-page-breaks.pdf", pdf);
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(4, document.getNumberOfPages());
            assertEquals("前文", text(document, 1).trim());
            assertTrue(text(document, 2).trim().isEmpty());
            assertTrue(text(document, 3).trim().isEmpty()); // 第二段分頁符後的段落標記（空行）
            assertTrue(text(document, 4).contains("1.") && text(document, 4).contains("列表項"), text(document, 4));
        }
    }

    @Test
    public void testWrite_headerMergeCrossingHeader_notRepeatedHalf() throws Exception {
        // 準備引數：前兩行都設為重複表頭，第二行第一格跨到第三行（跨出表頭）；之後 120 行資料，分成多頁
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"表頭一", "表頭一乙"});
        rows.add(new String[]{"跨表頭", "表頭二乙"});
        rows.add(new String[]{"", "資料0"});
        JSONArray rowDefinitions = new JSONArray()
                .fluentAdd(row(cell(1, 1), cell(1, 1)).fluentPut("repeatHeaderRow", 1))
                .fluentAdd(row(cell(2, 1), cell(1, 1)).fluentPut("repeatHeaderRow", 1))
                .fluentAdd(row(cell(0, 1), cell(1, 1)));
        for (int i = 1; i <= 120; i++) {
            rows.add(new String[]{"行" + i, "資料" + i});
            rowDefinitions.add(row(cell(1, 1), cell(1, 1)));
        }
        Doc doc = new Doc();
        doc.table("t1", rows.toArray(new String[0][]));
        JSONObject tableSource = new JSONObject().fluentPut("t1", new JSONObject().fluentPut("tableId", "t1")
                .fluentPut("tableColumns", columns(150, 150)).fluentPut("tableRows", rowDefinitions));
        JSONObject snapshot = new JSONObject().fluentPut("body", doc.body()).fluentPut("tableSource", tableSource);

        // 呼叫
        byte[] pdf = AjWordPdfWriter.write(snapshot, null, null, fontFinder);

        // 斷言：多頁；續頁只重複跨界合併之前的第一行表頭，跨表頭的合併單元格、第二行只出現一次
        try (PDDocument document = Loader.loadPDF(pdf)) {
            int pages = document.getNumberOfPages();
            assertTrue(pages >= 2, "頁數：" + pages);
            StringBuilder all = new StringBuilder();
            for (int p = 1; p <= pages; p++) {
                String text = text(document, p);
                all.append(text);
                assertTrue(text.contains("表頭一乙") && text.indexOf("表頭一乙") < text.indexOf("資料"), "第 " + p + " 頁：" + text);
            }
            assertEquals(1, count(all.toString(), "跨表頭"));
            assertEquals(1, count(all.toString(), "表頭二乙"));
            assertEquals(pages, count(all.toString(), "表頭一乙"));
        }
    }

    @Test
    public void testWrite_longParagraphInTableAcrossPages_eachLineOnce() throws Exception {
        // 準備引數：窄列表格里一個很長的段落（單行比一頁還高，切開續頁）
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        Doc doc = new Doc();
        doc.table("t1", new String[][]{{repeat("段落文字", 200)}});
        JSONObject tableSource = new JSONObject().fluentPut("t1", new JSONObject().fluentPut("tableId", "t1")
                .fluentPut("tableColumns", columns(120)).fluentPut("tableRows", new JSONArray().fluentAdd(row(cell(1, 1)))));
        JSONObject snapshot = new JSONObject().fluentPut("body", doc.body()).fluentPut("tableSource", tableSource);

        // 呼叫
        byte[] pdf = AjWordPdfWriter.write(snapshot, null, null, fontFinder);
        writeSample("print-long-cell-paragraph.pdf", pdf);

        // 斷言：跨多頁；每頁只寫本頁的行：全文的字數不多不少，且都在正文區域內
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertTrue(document.getNumberOfPages() >= 2, "頁數：" + document.getNumberOfPages());
            int total = 0;
            for (int p = 1; p <= document.getNumberOfPages(); p++) {
                total += count(text(document, p), "段");
                for (TextPosition position : positions(document, p)) {
                    assertTrue(position.getYDirAdj() >= 56 && position.getYDirAdj() <= 841.89 - 56,
                            "第 " + p + " 頁 " + position.getUnicode() + "@" + position.getYDirAdj());
                }
            }
            assertEquals(200, total);
        }
    }

    @Test
    public void testWrite_imageInExactLineSpacing_scaledToLineHeight() throws Exception {
        // 準備引數：上一行文字；行距固定 20 磅的段落裡 100×300 的圖片
        AjPdfSystemFontFinder fontFinder = requireSystemFont();
        Doc doc = new Doc();
        doc.paragraph("上一行");
        doc.image("img1", new JSONObject().fluentPut("lineSpacing", 20).fluentPut("spacingRule", 2));
        JSONObject drawings = new JSONObject().fluentPut("img1", drawing("data:image/png;base64," + Base64.encode(png()), 100, 300));
        JSONObject snapshot = new JSONObject().fluentPut("body", doc.body()).fluentPut("drawings", drawings);

        // 呼叫
        byte[] pdf = AjWordPdfWriter.write(snapshot, null, null, fontFinder);

        // 斷言：圖片等比縮到行高之內，頂邊不高過上一行的基線（不蓋住上一行）
        try (PDDocument document = Loader.loadPDF(pdf)) {
            List<float[]> images = imageBounds(document, 1);
            assertEquals(1, images.size());
            float[] image = images.get(0);
            assertTrue(image[3] <= 20 + 0.01, Arrays.toString(image));
            assertEquals(1 / 3f, image[2] / image[3], 0.001);
            float previousBaseline = baselines(document, 1, "上一").get(0);
            assertTrue(841.89f - image[1] - image[3] >= previousBaseline, Arrays.toString(image) + " / " + previousBaseline);
        }
    }

    @Test
    public void testWrite_noChineseFont_rejected() {
        // 呼叫，並斷言異常：沒有配置字型、系統也找不到時，同 Excel 匯出 PDF 提示安裝或配置字型
        assertServiceException(() -> AjWordPdfWriter.write(template(), null, null, Collections::emptyList), AJ_EXCEL_PDF_FONT_NOT_FOUND);
    }

    // ========== 工具 ==========

    /**
     * 第 page 頁（從 1 開始）抽出的文字，驗證文字是真實文字
     */
    private static String text(PDDocument document, int page) throws IOException {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setStartPage(page);
        stripper.setEndPage(page);
        return stripper.getText(document);
    }

    /**
     * 第 page 頁每個字元的位置資訊，按繪製順序
     */
    private static List<TextPosition> positions(PDDocument document, int page) throws IOException {
        List<TextPosition> result = new ArrayList<>();
        PDFTextStripper stripper = new PDFTextStripper() {

            @Override
            protected void writeString(String text, List<TextPosition> textPositions) {
                result.addAll(textPositions);
            }

        };
        stripper.setStartPage(page);
        stripper.setEndPage(page);
        stripper.getText(document);
        return result;
    }

    /**
     * 以 prefix（兩個字）開頭的文字的基線距頁面頂邊的距離，從小到大
     */
    private static List<Float> baselines(PDDocument document, int page, String prefix) throws IOException {
        List<TextPosition> positions = positions(document, page);
        List<Float> result = new ArrayList<>();
        for (int k = 0; k + 1 < positions.size(); k++) {
            if (positions.get(k).getUnicode().equals(prefix.substring(0, 1))
                    && positions.get(k + 1).getUnicode().equals(prefix.substring(1, 2))) {
                result.add(positions.get(k).getYDirAdj());
            }
        }
        Collections.sort(result);
        assertFalse(result.isEmpty(), "第 " + page + " 頁沒有：" + prefix);
        return result;
    }

    /**
     * 頁上畫的圖片：{x, y, 寬, 高}（PDF 座標，y 為底邊）
     */
    private static List<float[]> imageBounds(PDDocument document, int page) throws IOException {
        List<float[]> result = new ArrayList<>();
        PDFStreamEngine engine = new PDFStreamEngine() {

            {
                addOperator(new Concatenate(this));
                addOperator(new Save(this));
                addOperator(new Restore(this));
            }

            @Override
            protected void processOperator(Operator operator, List<COSBase> operands) throws IOException {
                if ("Do".equals(operator.getName())) {
                    Matrix matrix = getGraphicsState().getCurrentTransformationMatrix();
                    result.add(new float[]{matrix.getTranslateX(), matrix.getTranslateY(),
                            matrix.getScalingFactorX(), matrix.getScalingFactorY()});
                }
                super.processOperator(operator, operands);
            }

        };
        engine.processPage(document.getPage(page - 1));
        return result;
    }

    /**
     * 頁上畫的直線：{x1, y1, x2, y2, 是否虛線（1、0）}
     */
    private static List<float[]> strokes(PDDocument document, int page) throws IOException {
        List<float[]> result = new ArrayList<>();
        PDFStreamEngine engine = new PDFStreamEngine() {

            private boolean dashed;
            private float[] start = new float[2];
            private float[] line;

            @Override
            protected void processOperator(Operator operator, List<COSBase> operands) throws IOException {
                switch (operator.getName()) {
                    case "d":
                        dashed = ((COSArray) operands.get(0)).size() > 0;
                        break;
                    case "m":
                        start = new float[]{number(operands, 0), number(operands, 1)};
                        break;
                    case "l":
                        line = new float[]{start[0], start[1], number(operands, 0), number(operands, 1), 0};
                        break;
                    case "S":
                        if (line != null) {
                            line[4] = dashed ? 1 : 0;
                            result.add(line);
                        }
                        line = null;
                        break;
                    default:
                        break;
                }
                super.processOperator(operator, operands);
            }

        };
        engine.processPage(document.getPage(page - 1));
        return result;
    }

    private static float number(List<COSBase> operands, int index) {
        return ((COSNumber) operands.get(index)).floatValue();
    }

    /**
     * 取 x 位置上的豎線（兩端 x 相同、y 不同的線段）
     */
    private static List<float[]> verticalAt(List<float[]> strokes, float x) {
        List<float[]> result = new ArrayList<>();
        for (float[] stroke : strokes) {
            if (near(stroke[0], x) && near(stroke[2], x) && !near(stroke[1], stroke[3])) {
                result.add(stroke);
            }
        }
        return result;
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.01f;
    }

    /**
     * 表格列寬（tableColumns），單位磅
     */
    private static JSONArray columns(int... widths) {
        JSONArray columns = new JSONArray();
        for (int width : widths) {
            columns.add(new JSONObject().fluentPut("size", new JSONObject().fluentPut("width", new JSONObject().fluentPut("v", width))));
        }
        return columns;
    }

    /**
     * 行高設為固定值
     */
    private static JSONObject exact(JSONObject row, int height) {
        return row.fluentPut("trHeight", new JSONObject().fluentPut("val", new JSONObject().fluentPut("v", height)).fluentPut("hRule", 2));
    }

    /**
     * 圖片定義（drawings 的一項）：來源為 data URI 或地址，docTransform.size 為寬高
     */
    private static JSONObject drawing(String source, int width, int height) {
        return new JSONObject().fluentPut("source", source)
                .fluentPut("docTransform", new JSONObject().fluentPut("size", new JSONObject().fluentPut("width", width).fluentPut("height", height)));
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + part.length())) {
            count++;
        }
        return count;
    }

    private static String repeat(String text, int times) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < times; i++) {
            sb.append(text);
        }
        return sb.toString();
    }

    private static JSONObject row(JSONObject... cells) {
        return new JSONObject().fluentPut("tableCells", new JSONArray().fluentAddAll(Arrays.asList(cells)));
    }

    /**
     * 單元格定義：跨行數、跨列數（被合併覆蓋的格為 0）
     */
    private static JSONObject cell(int rowSpan, int columnSpan) {
        return new JSONObject().fluentPut("rowSpan", rowSpan).fluentPut("columnSpan", columnSpan);
    }

    /**
     * 只有一個段落的頁首或頁尾 body
     */
    private static JSONObject story(String text) {
        return new JSONObject().fluentPut("body", new JSONObject().fluentPut("dataStream", text + "\r\n")
                .fluentPut("paragraphs", new JSONArray().fluentAdd(new JSONObject().fluentPut("startIndex", text.length()))));
    }

    /**
     * 拼正文：段落、表格、圖片段落，記下各結構的位置
     */
    private static final class Doc {

        private final StringBuilder stream = new StringBuilder();
        private final JSONArray paragraphs = new JSONArray();
        private final JSONArray tables = new JSONArray();
        private final JSONArray customBlocks = new JSONArray();

        /**
         * @return 段落開始的位置
         */
        private int paragraph(String text) {
            int start = stream.length();
            stream.append(text);
            paragraphs.add(new JSONObject().fluentPut("startIndex", stream.length()));
            stream.append('\r');
            return start;
        }

        /**
         * @return 最後一個段落的定義，用來補段落格式、列表
         */
        private JSONObject last() {
            return paragraphs.getJSONObject(paragraphs.size() - 1);
        }

        private void table(String tableId, String[][] rows) {
            tables.add(new JSONObject().fluentPut("tableId", tableId).fluentPut("startIndex", stream.length()));
            stream.append(AjWordTestFixtures.table(rows));
        }

        private void image(String blockId) {
            image(blockId, null);
        }

        /**
         * @param paragraphStyle 圖片所在段落的格式，可為 null
         */
        private void image(String blockId, JSONObject paragraphStyle) {
            customBlocks.add(new JSONObject().fluentPut("startIndex", stream.length()).fluentPut("blockId", blockId));
            paragraph("\b");
            if (paragraphStyle != null) {
                paragraphs.getJSONObject(paragraphs.size() - 1).put("paragraphStyle", paragraphStyle);
            }
        }

        private JSONObject body() {
            stream.append('\n');
            return new JSONObject().fluentPut("dataStream", stream.toString()).fluentPut("paragraphs", paragraphs)
                    .fluentPut("tables", tables).fluentPut("customBlocks", customBlocks);
        }

    }

}
