package cn.iocoder.yudao.module.report.framework.ajreport.core.pdf;

import cn.hutool.core.codec.Base64;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfSystemFontFinder;
import cn.iocoder.yudao.module.report.framework.ajreport.core.word.AjWordTestFixtures;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.*;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDAppearanceContentStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDFormContentStream;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.pdf.AjPdfSnapshotFillerTest.element;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjPdfWriter} 的單元測試：用 PDFBox 讀回 PDF，斷言頁序、頁尺寸、底圖、疊加的文字、圖形、圖片，以及不支援的寫法報錯
 *
 * 畫文字的用例要系統裡有中文字型，找不到時跳過，見 {@link AjWordTestFixtures#requireSystemFont()}；只畫圖形、圖片的用例不載入字型
 *
 * @author 芋道原始碼
 */
public class AjPdfWriterTest {

    /**
     * 沒有任何字型：只畫圖形、圖片時不應載入字型
     */
    private static final AjPdfSystemFontFinder NO_FONT = Collections::emptyList;

    /**
     * 快照：頁面按順序給出（id、頁屬性），元素按頁給出
     */
    private static JSONObject snapshot(byte[] base, JSONObject[] pages, JSONObject[][] elements) {
        JSONObject pageMap = new JSONObject();
        JSONArray pageOrder = new JSONArray();
        JSONObject elementsByPage = new JSONObject();
        JSONObject elementOrderByPage = new JSONObject();
        for (int p = 0; p < pages.length; p++) {
            String pageId = pages[p].getString("id");
            pageMap.put(pageId, pages[p]);
            pageOrder.add(pageId);
            JSONObject byId = new JSONObject();
            JSONArray order = new JSONArray();
            for (JSONObject element : elements[p]) {
                byId.put(element.getString("id"), element);
                order.add(element.getString("id"));
            }
            elementsByPage.put(pageId, byId);
            elementOrderByPage.put(pageId, order);
        }
        JSONObject snapshot = new JSONObject().fluentPut("schema", "univer-pdf-unit").fluentPut("schemaVersion", 1).fluentPut("id", "pdf-1")
                .fluentPut("document", new JSONObject().fluentPut("pageSize", new JSONObject().fluentPut("width", 595.28).fluentPut("height", 841.89))
                        .fluentPut("pages", pageMap).fluentPut("pageOrder", pageOrder))
                .fluentPut("editState", new JSONObject().fluentPut("elementsByPage", elementsByPage).fluentPut("elementOrderByPage", elementOrderByPage))
                .fluentPut("resourceBindings", new JSONObject()).fluentPut("metadata", new JSONObject());
        if (base != null) {
            snapshot.put("sourceDocumentRef", new JSONObject().fluentPut("id", "src-1").fluentPut("mimeType", "application/pdf")
                    .fluentPut("dataUri", "data:application/pdf;base64," + Base64.encode(base)).fluentPut("pageCount", 2));
        }
        return snapshot;
    }

    private static JSONObject page(String id, Integer sourcePageNumber) {
        return new JSONObject().fluentPut("id", id).fluentPut("sourcePageNumber", sourcePageNumber);
    }

    private static JSONObject text(String id, String content, JSONObject style) {
        return element(id, "text").fluentPut("content", content).fluentPut("style", style);
    }

    private static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static int imageCount(PDPage page) throws IOException {
        int count = 0;
        PDResources resources = page.getResources();
        for (COSName name : resources.getXObjectNames()) {
            if (resources.getXObject(name) instanceof PDImageXObject) {
                count++;
            }
        }
        return count;
    }

    @Test
    public void testWrite_baseReorderedOverlayTextAndPageTokens() throws Exception {
        // 準備引數：底圖帶活動內容；頁序為底圖第 2 頁、第 1 頁、空白頁（自定尺寸、紅色背景）
        AjPdfSystemFontFinder fontFinder = AjWordTestFixtures.requireSystemFont();
        JSONObject snapshot = snapshot(AjPdfImporterTest.basePdf(true), new JSONObject[]{
                page("p-a", 2), page("p-b", 1),
                page("p-c", null).fluentPut("pageSize", new JSONObject().fluentPut("width", 200).fluentPut("height", 100))
                        .fluentPut("backgroundColor", "#ff0000")}, new JSONObject[][]{
                {text("t1", "客戶張三 第{{page}}/{{totalPages}}頁", new JSONObject().fluentPut("fontSize", 10))},
                {text("t2", "合計 ¥1,234.50", new JSONObject().fluentPut("fontWeight", "bold").fluentPut("underline", true)
                        .fluentPut("textAlign", "right").fluentPut("verticalAlign", "middle").fluentPut("color", "#1e3a8a"))
                        .fluentPut("transform", new JSONObject().fluentPut("left", 300).fluentPut("top", 100).fluentPut("width", 200)
                                .fluentPut("height", 30).fluentPut("angle", 15)),
                        text("hidden", "不顯示", null).fluentPut("hidden", true)},
                {element("l1", "list").fluentPut("listType", "ordered").fluentPut("items", JSONArray.of("第一項", "共 {{totalPages}} 頁"))}});
        snapshot.getJSONObject("metadata").put("startPageNumber", 5);

        // 呼叫
        byte[] pdf = AjPdfWriter.write(snapshot, null, null, fontFinder);

        // 斷言：頁序、頁尺寸（底圖頁以底圖為準）
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(3, document.getNumberOfPages());
            assertEquals(300, document.getPage(0).getMediaBox().getWidth(), 0.01);
            assertEquals(200, document.getPage(0).getMediaBox().getHeight(), 0.01);
            assertEquals(595.28, document.getPage(1).getMediaBox().getWidth(), 0.01);
            assertEquals(200, document.getPage(2).getMediaBox().getWidth(), 0.01);
            assertEquals(100, document.getPage(2).getMediaBox().getHeight(), 0.01);
            // 斷言：底圖內容保留（含拍平的表單值），疊加文字在對應頁，頁碼從 startPageNumber 開始
            String first = AjPdfImporterTest.text(document, 1);
            assertTrue(first.contains("BASE-2") && first.contains("客戶張三 第5/7頁"), first);
            String second = AjPdfImporterTest.text(document, 2);
            assertTrue(second.contains("BASE-1") && second.contains("FORM-VALUE") && second.contains("合計 ¥1,234.50"), second);
            assertFalse(second.contains("不顯示"), second);
            String third = AjPdfImporterTest.text(document, 3);
            assertTrue(third.contains("1. 第一項") && third.contains("2. 共 7 頁"), third);
            // 斷言：沒有活動內容；中文字型子集嵌入
            COSDictionary catalog = document.getDocumentCatalog().getCOSObject();
            assertNull(catalog.getDictionaryObject(COSName.OPEN_ACTION));
            assertNull(catalog.getDictionaryObject(COSName.ACRO_FORM));
            assertNull(catalog.getDictionaryObject(COSName.NAMES));
            for (PDPage page : document.getPages()) {
                assertFalse(page.getCOSObject().containsKey(COSName.AA));
                for (int i = 0; i < page.getAnnotations().size(); i++) {
                    assertFalse(page.getAnnotations().get(i).getCOSObject().containsKey(COSName.A));
                    assertNotEquals("Link", page.getAnnotations().get(i).getSubtype());
                }
            }
            PDResources resources = document.getPage(2).getResources();
            assertTrue(resources.getFont(resources.getFontNames().iterator().next()) instanceof PDType0Font);
        }
    }

    @Test
    public void testWrite_shapesAndImages_noFontNeeded() throws Exception {
        // 準備引數：空白頁上的形狀、直線、橢圓、多邊形、內嵌圖片、資源圖片、檔案服務圖片；沒有文字
        Map<String, byte[]> files = new HashMap<>();
        files.put("https://files.example.com/stamp.png", png(8, 8));
        Function<String, byte[]> loader = files::get;
        JSONObject snapshot = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{{
                element("rect", "shape").fluentPut("shapeType", "rect").fluentPut("fillColor", "#eef2ff").fluentPut("strokeColor", "#1e3a8a")
                        .fluentPut("dashArray", JSONArray.of(3, 2)),
                element("hl", "shape").fluentPut("shapeType", "highlight"),
                element("sl", "shape").fluentPut("shapeType", "line").fluentPut("endArrow", true),
                element("line", "line").fluentPut("strokeColor", "#000").fluentPut("startArrow", true).fluentPut("opacity", 0.5),
                element("ellipse", "ellipse").fluentPut("fillColor", "#ffcc00"),
                element("star", "polygon").fluentPut("sides", 5).fluentPut("innerRadiusRatio", 0.5).fluentPut("fillColor", "#ff0000"),
                element("img1", "image").fluentPut("src", "data:image/png;base64," + Base64.encode(png(4, 2))).fluentPut("fit", "contain")
                        .fluentPut("borderColor", "#000000").fluentPut("borderWidth", 1),
                element("img2", "image").fluentPut("resourceId", "res-1").fluentPut("fit", "cover"),
                element("img3", "image").fluentPut("src", "https://files.example.com/stamp.png?v=1"),
                element("empty", "image").fluentPut("src", "")}});
        snapshot.getJSONObject("resourceBindings").put("res-1", new JSONObject().fluentPut("id", "res-1").fluentPut("type", "image")
                .fluentPut("mimeType", "image/png").fluentPut("dataUri", "data:image/png;base64," + Base64.encode(png(2, 4))));
        files.put("https://files.example.com/stamp.png?v=1", files.get("https://files.example.com/stamp.png"));

        // 呼叫：沒有可用字型
        byte[] pdf = AjPdfWriter.write(snapshot, loader, null, NO_FONT);

        // 斷言：A4 一頁，三張圖片，沒有字型
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(1, document.getNumberOfPages());
            assertEquals(841.89, document.getPage(0).getMediaBox().getHeight(), 0.01);
            assertEquals(3, imageCount(document.getPage(0)));
            assertFalse(document.getPage(0).getResources().getFontNames().iterator().hasNext());
        }
    }

    @Test
    public void testWrite_tableFormattedRows() throws Exception {
        // 準備引數：表格兩行資料，金額、百分比、數字格式
        AjPdfSystemFontFinder fontFinder = AjWordTestFixtures.requireSystemFont();
        JSONObject table = element("tb", "table").fluentPut("columns", JSONArray.of(
                        new JSONObject().fluentPut("header", "品名").fluentPut("field", "name").fluentPut("widthRatio", 2),
                        new JSONObject().fluentPut("header", "金額").fluentPut("field", "amount").fluentPut("format", "currency").fluentPut("align", "right"),
                        new JSONObject().fluentPut("header", "佔比").fluentPut("field", "rate").fluentPut("format", "percent")))
                .fluentPut("rows", JSONArray.of(JSONArray.of("鋼筆", "1234.5", "0.125"), JSONArray.of("本子", "-20", "50%")))
                .fluentPut("zebraStripeColor", "#f8fafc");
        table.getJSONObject("transform").fluentPut("width", 400).put("height", 100);
        JSONObject snapshot = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{{table}});

        // 呼叫
        byte[] pdf = AjPdfWriter.write(snapshot, null, null, fontFinder);

        // 斷言：表頭、格式化後的單元格
        try (PDDocument document = Loader.loadPDF(pdf)) {
            String text = AjPdfImporterTest.text(document, 1);
            assertTrue(text.contains("品名") && text.contains("金額") && text.contains("佔比"), text);
            assertTrue(text.contains("鋼筆") && text.contains("¥1,234.50") && text.contains("12.50%"), text);
            assertTrue(text.contains("本子") && text.contains("-¥20.00") && text.contains("50.00%"), text);
        }
    }

    /**
     * 表格：兩列（單號、金額），資料行 R-01 ~ R-n，位置尺寸同 yudao-univer 的 S5 樣例
     */
    private static JSONObject pagedTable(String id, int rowCount, float top, float height) {
        JSONArray rows = new JSONArray();
        for (int i = 1; i <= rowCount; i++) {
            rows.add(JSONArray.of(String.format("R-%02d", i), i * 10));
        }
        JSONObject table = element(id, "table").fluentPut("columns", JSONArray.of(
                        new JSONObject().fluentPut("header", "訂單編號").fluentPut("field", "no"),
                        new JSONObject().fluentPut("header", "金額").fluentPut("field", "amt").fluentPut("format", "number")))
                .fluentPut("rows", rows).fluentPut("zebraStripeColor", "#f1f5f9");
        table.getJSONObject("transform").fluentPut("left", 40).fluentPut("top", top).fluentPut("width", 515.28).put("height", height);
        return table;
    }

    private static JSONObject placed(JSONObject element, float top, float height) {
        element.getJSONObject("transform").fluentPut("left", 40).fluentPut("top", top).fluentPut("width", 515.28).put("height", height);
        return element;
    }

    /**
     * 每頁出現的資料行編號
     */
    private static List<String> rowsOnPage(String text, int rowCount) {
        List<String> result = new ArrayList<>();
        for (int i = 1; i <= rowCount; i++) {
            if (text.contains(String.format("R-%02d", i))) {
                result.add(String.format("R-%02d", i));
            }
        }
        return result;
    }

    @Test
    public void testWrite_tablePaginated_sameAsBrowser() throws Exception {
        // 準備引數：同 yudao-univer 1.6.216 的 S5 樣例：A4、頁邊距 40，表格高 362（容納 14 行）、35 行；
        // 表格上方標題（單欄，columns 為數字），下方簽收欄，頁面底部頁碼文字
        AjPdfSystemFontFinder fontFinder = AjWordTestFixtures.requireSystemFont();
        JSONObject snapshot = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{{
                placed(text("title", "銷售明細核驗表", null), 42, 26).fluentPut("columns", 1),
                pagedTable("tb", 35, 106, 362),
                placed(text("footer", "表後簽收欄", null), 486, 32),
                placed(text("pager", "第{{page}}/{{totalPages}}頁", null), 800, 20)}});
        snapshot.getJSONObject("document").put("margins", JSONArray.of(40, 40, 40, 40));

        // 呼叫：後台、公開輸出都分頁
        for (boolean publicOutput : new boolean[]{false, true}) {
            byte[] pdf = AjPdfWriter.write(snapshot, null, null, fontFinder, publicOutput);

            // 斷言：14 / 14 / 7 行，每頁重複表頭，沒有遺漏、重複；標題只在首頁，簽收欄只在末頁，頁碼按物理頁
            try (PDDocument document = Loader.loadPDF(pdf)) {
                assertEquals(3, document.getNumberOfPages());
                List<String> all = new ArrayList<>();
                int[] expectedCounts = {14, 14, 7};
                for (int p = 1; p <= 3; p++) {
                    String text = AjPdfImporterTest.text(document, p);
                    List<String> rows = rowsOnPage(text, 35);
                    assertEquals(expectedCounts[p - 1], rows.size(), text);
                    all.addAll(rows);
                    assertTrue(text.contains("訂單編號") && text.contains("金額"), text);
                    assertEquals(p == 1, text.contains("銷售明細核驗表"), text);
                    assertEquals(p == 3, text.contains("表後簽收欄"), text);
                    assertTrue(text.contains("第" + p + "/3頁"), text);
                }
                assertEquals(35, all.size());
                assertEquals(35, new HashSet<>(all).size());
                assertEquals("R-15", rowsOnPage(AjPdfImporterTest.text(document, 2), 35).get(0));
                assertEquals("R-29", rowsOnPage(AjPdfImporterTest.text(document, 3), 35).get(0));
            }
        }
    }

    @Test
    public void testWrite_tablePaginated_basePageRepeatedAndTrailingOnNewPage() throws Exception {
        // 準備引數：底圖第 1 頁（A4）上的表格高 650（容納 26 行）、75 行；簽收欄放不進末頁，另起一頁
        AjPdfSystemFontFinder fontFinder = AjWordTestFixtures.requireSystemFont();
        JSONObject snapshot = snapshot(AjPdfImporterTest.basePdf(false), new JSONObject[]{page("p-1", 1)}, new JSONObject[][]{{
                placed(text("title", "明細標題", null), 40, 26),
                pagedTable("tb", 75, 100, 650),
                placed(text("footer", "末頁簽收欄", null), 760, 230)}});

        // 呼叫：後台
        byte[] pdf = AjPdfWriter.write(snapshot, null, null, fontFinder);

        // 斷言：26 / 26 / 23 行加一頁簽收欄；每頁都是底圖第 1 頁
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(4, document.getNumberOfPages());
            int[] expectedCounts = {26, 26, 23, 0};
            for (int p = 1; p <= 4; p++) {
                String text = AjPdfImporterTest.text(document, p);
                assertTrue(text.contains("BASE-1"), text);
                assertEquals(expectedCounts[p - 1], rowsOnPage(text, 75).size(), text);
                assertEquals(p <= 3, text.contains("訂單編號"), text);
                assertEquals(p == 1, text.contains("明細標題"), text);
                assertEquals(p == 4, text.contains("末頁簽收欄"), text);
            }
        }
        // 呼叫：公開輸出；斷言：同樣 4 頁，每頁一張底圖圖片，底圖文字不可檢索
        try (PDDocument document = Loader.loadPDF(AjPdfWriter.write(snapshot, null, null, fontFinder, true))) {
            assertEquals(4, document.getNumberOfPages());
            for (int p = 1; p <= 4; p++) {
                assertEquals(1, imageCount(document.getPage(p - 1)));
                assertFalse(AjPdfImporterTest.text(document, p).contains("BASE-1"));
            }
        }
    }

    @Test
    public void testWrite_tablePaginated_partialCropBoxRejected() throws Exception {
        // 呼叫，並斷言異常：空白頁裁剪框只覆蓋區域性，表格需要分頁（新增各頁會裁掉已有明細）
        JSONObject cropped = snapshot(null, new JSONObject[]{page("p-1", null).fluentPut("cropBox", new JSONObject()
                .fluentPut("left", 10).fluentPut("top", 20).fluentPut("width", 300).fluentPut("height", 400))},
                new JSONObject[][]{{pagedTable("tb", 35, 106, 362)}});
        assertServiceException(() -> AjPdfWriter.write(cropped, null, null, NO_FONT), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "第 1 頁的表格需要分頁，但頁面設定了裁剪（cropBox）：新增的各頁會裁掉已有明細，請去掉裁剪");
        // 呼叫：裁剪框覆蓋整頁，等於不裁剪；斷言：正常分頁匯出 3 頁
        AjPdfSystemFontFinder fontFinder = AjWordTestFixtures.requireSystemFont();
        JSONObject whole = snapshot(null, new JSONObject[]{page("p-1", null).fluentPut("cropBox", new JSONObject()
                .fluentPut("left", 0).fluentPut("top", 0).fluentPut("width", 600).fluentPut("height", 850))},
                new JSONObject[][]{{pagedTable("tb", 35, 106, 362)}});
        whole.getJSONObject("document").put("margins", JSONArray.of(40, 40, 40, 40));
        try (PDDocument document = Loader.loadPDF(AjPdfWriter.write(whole, null, null, fontFinder))) {
            assertEquals(3, document.getNumberOfPages());
        }
    }

    @Test
    public void testWrite_tablePaginated_unsupportedStillRejected() {
        // 準備引數：各種不支援分頁的寫法，表格都是 3 行、只容納 1 行
        JSONObject[][] cases = {
                {pagedTable("tb", 3, 10, 60).fluentPut("pagination", "none")},
                {pagedTable("tb", 3, 10, 60), pagedTable("tb2", 1, 400, 60)},
                {pagedTable("tb", 3, 10, 60).fluentPut("repeatHeader", false)},
                {pagedTable("tb", 3, 10, 60), placed(text("t", "x", null), 300, 20).fluentPut("overflow", "expand")},
                {pagedTable("tb", 3, 10, 60).fluentPut("merges", JSONArray.of(new JSONObject().fluentPut("row", 0)
                        .fluentPut("col", 0).fluentPut("rowSpan", 2).fluentPut("colSpan", 1)))},
                // 表後元素另起一頁後仍超出頁面
                {pagedTable("tb", 3, 10, 60), placed(text("t", "x", null), 300, 800)}};
        String[] reasons = {"表格設定了不分頁", "同一頁還有其他表格或列表", "不顯示或不重複表頭", "自動撐高", "合併單元格",
                "表後元素 t 另起一頁後仍超出頁面"};
        for (int i = 0; i < cases.length; i++) {
            JSONObject snapshot = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{cases[i]});
            // 呼叫，並斷言異常：不截斷，列出行數與原因
            ServiceException ex = assertThrows(ServiceException.class, () -> AjPdfWriter.write(snapshot, null, null, NO_FONT));
            assertEquals(AJ_PDF_TEMPLATE_UNSUPPORTED.getCode(), ex.getCode());
            assertTrue(ex.getMessage().contains("元素 tb（table） 有 3 行資料，超過元素高度可容納的 1 行"), ex.getMessage());
            assertTrue(ex.getMessage().contains(reasons[i]), ex.getMessage());
        }
        // 呼叫，並斷言異常：表格頂部高於續頁的上邊距（36），續頁放不下每頁 33 行
        JSONObject high = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{{pagedTable("tb", 70, 10, 820)}});
        ServiceException ex = assertThrows(ServiceException.class, () -> AjPdfWriter.write(high, null, null, NO_FONT));
        assertTrue(ex.getMessage().contains("有 70 行資料，超過元素高度可容納的 33 行（續頁表格從頂部 36 磅開始放不下每頁 33 行"),
                ex.getMessage());
    }

    @Test
    public void testWrite_pageRotationCropBoxAndExcludeBase() throws Exception {
        // 準備引數：不畫底圖；第 1 頁沒有尺寸，取底圖第 2 頁的尺寸；旋轉 90 度、裁剪框
        JSONObject snapshot = snapshot(AjPdfImporterTest.basePdf(false), new JSONObject[]{
                page("p-1", 2).fluentPut("rotation", 90).fluentPut("cropBox", new JSONObject().fluentPut("left", 10)
                        .fluentPut("top", 20).fluentPut("width", 100).fluentPut("height", 50))}, new JSONObject[][]{{}});
        snapshot.getJSONObject("metadata").put("excludeBasePdfOnExport", true);

        // 呼叫
        byte[] pdf = AjPdfWriter.write(snapshot, null, null, NO_FONT);

        // 斷言：空白頁、尺寸同底圖第 2 頁；旋轉、裁剪框（左上角原點換成 PDF 座標）
        try (PDDocument document = Loader.loadPDF(pdf)) {
            PDPage page = document.getPage(0);
            assertEquals(300, page.getMediaBox().getWidth(), 0.01);
            assertEquals(200, page.getMediaBox().getHeight(), 0.01);
            assertFalse(AjPdfImporterTest.text(document, 1).contains("BASE-2"));
            assertEquals(90, page.getRotation());
            assertEquals(10, page.getCropBox().getLowerLeftX(), 0.01);
            assertEquals(130, page.getCropBox().getLowerLeftY(), 0.01);
            assertEquals(100, page.getCropBox().getWidth(), 0.01);
            assertEquals(50, page.getCropBox().getHeight(), 0.01);
        }
    }

    @Test
    public void testWrite_unsupportedListedNotDropped() throws Exception {
        // 準備引數：QR Code、條碼、帶富文字的文字、帶連結的形狀、超出高度的表格、帶小計的表格；水印；隱藏的不支援元素不算
        JSONObject overflow = element("tb", "table").fluentPut("columns", JSONArray.of(new JSONObject().fluentPut("header", "a")))
                .fluentPut("rows", JSONArray.of(JSONArray.of("1"), JSONArray.of("2"), JSONArray.of("3")));
        overflow.getJSONObject("transform").put("height", 60);
        JSONObject snapshot = snapshot(null, new JSONObject[]{page("p-1", null), page("p-2", null)}, new JSONObject[][]{{
                element("qr", "qrcode").fluentPut("content", "x"),
                element("rich", "text").fluentPut("content", "x").fluentPut("richSpans", JSONArray.of(new JSONObject().fluentPut("text", "x"))),
                element("link", "shape").fluentPut("shapeType", "rect").fluentPut("linkUrl", "https://example.com"),
                element("hiddenQr", "qrcode").fluentPut("hidden", true)}, {
                element("bar", "barcode"), overflow,
                element("sum", "table").fluentPut("columns", JSONArray.of(new JSONObject())).fluentPut("showGrandTotal", true)}});
        snapshot.getJSONObject("metadata").put("watermarkText", "機密");

        // 呼叫，並斷言異常：一次列出全部問題
        ServiceException ex = assertThrows(ServiceException.class, () -> AjPdfWriter.write(snapshot, null, null, NO_FONT));
        assertEquals(AJ_PDF_TEMPLATE_UNSUPPORTED.getCode(), ex.getCode());
        String message = ex.getMessage();
        assertTrue(message.contains("水印"), message);
        assertTrue(message.contains("第 1 頁的「QR Code」元素 qr（qrcode）"), message);
        assertTrue(message.contains("元素 rich（text） 的富文字片段"), message);
        assertTrue(message.contains("元素 link（shape） 的連結"), message);
        assertTrue(message.contains("第 2 頁的「條碼」元素 bar（barcode）"), message);
        assertTrue(message.contains("有 3 行資料，超過元素高度可容納的 1 行"), message);
        assertTrue(message.contains("元素 sum（table） 的小計、總計行"), message);
        assertFalse(message.contains("hiddenQr"), message);
    }

    @Test
    public void testWrite_baseAndImageErrors() throws Exception {
        // 呼叫，並斷言異常：底圖是外部地址，不下載
        JSONObject remote = snapshot(null, new JSONObject[]{page("p-1", 1)}, new JSONObject[][]{{}});
        remote.put("sourceDocumentRef", new JSONObject().fluentPut("dataUri", "https://example.com/base.pdf"));
        assertServiceException(() -> AjPdfWriter.write(remote, null, null, NO_FONT), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "底圖只支援內嵌的 PDF（data:application/pdf;base64），不讀取外部地址");
        // 呼叫，並斷言異常：引用的底圖頁不存在、沒有底圖
        JSONObject outOfRange = snapshot(AjPdfImporterTest.basePdf(false), new JSONObject[]{page("p-1", 3)}, new JSONObject[][]{{}});
        assertServiceException(() -> AjPdfWriter.write(outOfRange, null, null, NO_FONT), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "第 1 頁引用的底圖第 3 頁不存在（底圖共 2 頁）");
        JSONObject noBase = snapshot(null, new JSONObject[]{page("p-1", 1)}, new JSONObject[][]{{}});
        assertServiceException(() -> AjPdfWriter.write(noBase, null, null, NO_FONT), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "第 1 頁引用了底圖第 1 頁，但快照裡沒有底圖");
        // 呼叫，並斷言異常：圖片地址讀不到（不屬於檔案服務）、格式不支援
        JSONObject unreadable = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{{
                element("img", "image").fluentPut("src", "http://10.0.0.1/a.png")}});
        assertServiceException(() -> AjPdfWriter.write(unreadable, url -> null, null, NO_FONT), AJ_PDF_EXPORT_FAILED,
                "圖片元素 img 的圖片讀取失敗（地址只能是檔案服務裡的檔案）");
        JSONObject svg = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{{
                element("img", "image").fluentPut("src", "data:image/svg+xml;base64," + Base64.encode("<svg/>"))}});
        assertServiceException(() -> AjPdfWriter.write(svg, null, null, NO_FONT), AJ_PDF_EXPORT_FAILED,
                "圖片元素 img 的格式不支援（支援 PNG、JPEG、GIF、BMP）");
        // 呼叫，並斷言異常：不是 PDF 快照、沒有頁面、頁記錄缺失
        assertServiceException(() -> AjPdfWriter.write(new JSONObject().fluentPut("schema", "univer-doc"), null, null, NO_FONT),
                AJ_PDF_TEMPLATE_UNSUPPORTED, "不是 PDF 快照（schema 為 univer-doc）");
        assertServiceException(() -> AjPdfWriter.write(new JSONObject(), null, null, NO_FONT), AJ_PDF_TEMPLATE_UNSUPPORTED, "快照沒有頁面");
        JSONObject missingPage = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{{}});
        missingPage.getJSONObject("document").getJSONArray("pageOrder").add("p-x");
        assertServiceException(() -> AjPdfWriter.write(missingPage, null, null, NO_FONT), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "第 2 頁（p-x）沒有頁面記錄");
        // 呼叫，並斷言異常：有文字但找不到中文字型，同 Excel、Word 匯出 PDF
        JSONObject withText = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{{text("t", "文字", null)}});
        assertServiceException(() -> AjPdfWriter.write(withText, null, null, NO_FONT), AJ_EXCEL_PDF_FONT_NOT_FOUND);
    }

    @Test
    public void testFormatCell() {
        // 斷言：同 yudao-univer 的 formatPdfTableCell
        JSONObject text = new JSONObject();
        JSONObject number = new JSONObject().fluentPut("format", "number");
        JSONObject fixed = new JSONObject().fluentPut("format", "number").fluentPut("decimals", 1);
        JSONObject currency = new JSONObject().fluentPut("format", "currency").fluentPut("currencySymbol", "$");
        JSONObject percent = new JSONObject().fluentPut("format", "percent").fluentPut("decimals", 0);
        assertEquals("", AjPdfWriter.formatCell(null, text));
        assertEquals("abc", AjPdfWriter.formatCell("abc", number));
        assertEquals("1,234,567", AjPdfWriter.formatCell("1234567", number));
        assertEquals("1,234.5679", AjPdfWriter.formatCell(1234.56789, number));
        assertEquals("-1,234.6", AjPdfWriter.formatCell("¥-1,234.56", fixed));
        assertEquals("-$1,000.00", AjPdfWriter.formatCell(-1000, currency));
        assertEquals("13%", AjPdfWriter.formatCell("0.125", percent));
        assertEquals("50%", AjPdfWriter.formatCell("50%", percent));
        assertEquals("", AjPdfWriter.formatCell("  ", number));
    }

    @Test
    public void testPolygonPointsAndAutoFit() {
        // 斷言：正五角星 10 個頂點，第一個在正上方
        List<float[]> star = AjPdfWriter.polygonPoints(null, 5, 0.5f);
        assertEquals(10, star.size());
        assertEquals(0.5f, star.get(0)[0], 0.0001);
        assertEquals(0f, star.get(0)[1], 0.0001);
        // 斷言：顯式頂點優先，超出 0..1 的截斷
        assertEquals(1f, AjPdfWriter.polygonPoints(JSONArray.of(new JSONObject().fluentPut("x", 2).fluentPut("y", 0),
                new JSONObject().fluentPut("x", 0).fluentPut("y", 1), new JSONObject().fluentPut("x", 0).fluentPut("y", 0)), 6, null).get(0)[0]);
        // 斷言：自動縮小字號同 yudao-univer 的 computeAutoFitFontSize
        assertEquals(12f, AjPdfWriter.autoFitFontSize("短", 100, 40, 12, 6, 4, 1.4f));
        assertEquals(6f, AjPdfWriter.autoFitFontSize("很長很長很長很長很長很長很長很長很長很長很長很長", 40, 20, 12, 6, 4, 1.4f));
        assertNull(AjPdfWriter.color("transparent"));
        assertArrayEquals(new float[]{1f, 0f, 0f}, AjPdfWriter.color("#f00"), 0.0001f);
    }

    /**
     * 底圖：第 1 頁 BASE-1，資源裡另有沒用到的表單物件（SECRET-FORM，模擬各頁共用的資源字典），註解兩個：
     * 可見的方框（外觀文字 NOTE-AP，/P 指向第 2 頁）、隱藏的方框（外觀文字 HIDDEN-AP）；第 2 頁 BASE-2
     */
    private static byte[] linkedBasePdf() throws IOException {
        try (PDDocument document = Loader.loadPDF(AjPdfImporterTest.basePdf(false))) {
            PDType1Font helvetica = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDPage first = document.getPage(0);
            PDPage second = document.getPage(1);
            PDFormXObject secret = new PDFormXObject(document);
            secret.setBBox(new PDRectangle(200, 20));
            secret.setResources(new PDResources());
            try (PDFormContentStream cs = new PDFormContentStream(secret)) {
                cs.beginText();
                cs.setFont(helvetica, 10);
                cs.showText("SECRET-FORM");
                cs.endText();
            }
            first.getResources().add(secret);
            first.getAnnotations().add(squareAnnotation(document, helvetica, "NOTE-AP", second, false));
            first.getAnnotations().add(squareAnnotation(document, helvetica, "HIDDEN-AP", second, true));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        }
    }

    private static PDAnnotation squareAnnotation(PDDocument document, PDType1Font font, String text, PDPage page, boolean hidden)
            throws IOException {
        COSDictionary dict = new COSDictionary();
        dict.setItem(COSName.TYPE, COSName.ANNOT);
        dict.setName(COSName.SUBTYPE, "Square");
        PDAnnotation annotation = PDAnnotation.createAnnotation(dict);
        annotation.setRectangle(new PDRectangle(50, 500, 200, 40)); // 外觀 BBox 100x20，對映時放大一倍
        annotation.setPage(page);
        annotation.setHidden(hidden);
        PDAppearanceStream appearance = new PDAppearanceStream(document);
        appearance.setBBox(new PDRectangle(100, 20));
        appearance.setResources(new PDResources());
        try (PDAppearanceContentStream cs = new PDAppearanceContentStream(appearance)) {
            cs.beginText();
            cs.setFont(font, 8);
            cs.newLineAtOffset(2, 6);
            cs.showText(text);
            cs.endText();
        }
        PDAppearanceDictionary appearances = new PDAppearanceDictionary();
        appearances.setNormalAppearance(appearance);
        annotation.setAppearance(appearances);
        return annotation;
    }

    /**
     * 輸出檔案裡全部物件：解碼後的流內容拼在一起；頁面物件的個數
     */
    private static String allStreams(PDDocument document, int[] pageObjects) throws IOException {
        StringBuilder sb = new StringBuilder();
        COSDocument cos = document.getDocument();
        for (COSObjectKey key : new ArrayList<>(cos.getXrefTable().keySet())) {
            COSBase object = cos.getObjectFromPool(key).getObject();
            if (object instanceof COSStream && COSName.IMAGE.equals(((COSStream) object).getCOSName(COSName.SUBTYPE))) {
                continue; // 圖片的畫素不解碼
            }
            if (object instanceof COSStream) {
                try (InputStream in = ((COSStream) object).createInputStream()) {
                    sb.append(new String(IOUtils.toByteArray(in), StandardCharsets.ISO_8859_1)).append('\n');
                }
            } else if (object instanceof COSDictionary && COSName.PAGE.equals(((COSDictionary) object).getCOSName(COSName.TYPE))) {
                pageObjects[0]++;
            }
        }
        return sb.toString();
    }

    /**
     * 輸出檔案裡任一物件（含直接巢狀的字典、陣列）是否有某個鍵
     */
    private static boolean anyObjectHasKey(PDDocument document, COSName key) throws IOException {
        COSDocument cos = document.getDocument();
        for (COSObjectKey objectKey : new ArrayList<>(cos.getXrefTable().keySet())) {
            if (hasKey(cos.getObjectFromPool(objectKey).getObject(), key)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasKey(COSBase base, COSName key) {
        if (base instanceof COSDictionary) {
            if (((COSDictionary) base).containsKey(key)) {
                return true;
            }
            for (COSBase value : ((COSDictionary) base).getValues()) {
                if (!(value instanceof COSObject) && hasKey(value, key)) {
                    return true;
                }
            }
        } else if (base instanceof COSArray) {
            for (COSBase value : (COSArray) base) {
                if (!(value instanceof COSObject) && hasKey(value, key)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 在 {@link #linkedBasePdf()} 的基礎上，第 1 頁內容畫一個表單物件，其資源裡巢狀的表單物件帶關聯檔案（AF，內容 AF-PAYLOAD）：
     * 匯入消毒只看頁面直接引用的一層，巢狀的保留
     */
    private static byte[] nestedAssociatedFileBasePdf() throws IOException {
        try (PDDocument document = Loader.loadPDF(linkedBasePdf())) {
            PDPage first = document.getPage(0);
            COSStream payload = document.getDocument().createCOSStream();
            try (java.io.OutputStream out = payload.createOutputStream()) {
                out.write("AF-PAYLOAD".getBytes(StandardCharsets.ISO_8859_1));
            }
            COSDictionary fileSpec = new COSDictionary();
            fileSpec.setItem(COSName.TYPE, COSName.FILESPEC);
            COSDictionary embedded = new COSDictionary();
            embedded.setItem(COSName.F, payload);
            fileSpec.setItem(COSName.EF, embedded);
            COSArray associatedFiles = new COSArray();
            associatedFiles.add(fileSpec);
            PDFormXObject inner = new PDFormXObject(document);
            inner.setBBox(new PDRectangle(10, 10));
            inner.getCOSObject().setItem(COSName.getPDFName("AF"), associatedFiles);
            PDFormXObject outer = new PDFormXObject(document);
            outer.setBBox(new PDRectangle(100, 100));
            outer.setResources(new PDResources());
            try (PDFormContentStream cs = new PDFormContentStream(outer)) {
                cs.drawForm(inner);
            }
            try (PDPageContentStream cs = new PDPageContentStream(document, first, PDPageContentStream.AppendMode.APPEND, true)) {
                cs.drawForm(outer);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        }
    }

    @Test
    public void testWrite_publicOutput_baseRasterizedNoSourceObjects() throws Exception {
        // 準備引數：只用底圖第 1 頁（註解 /P 指向第 2 頁、共用資源裡有沒用到的物件、用到的表單物件裡巢狀帶 AF 的物件），疊加文字
        AjPdfSystemFontFinder fontFinder = AjWordTestFixtures.requireSystemFont();
        JSONObject snapshot = snapshot(nestedAssociatedFileBasePdf(), new JSONObject[]{page("p-1", 1)},
                new JSONObject[][]{{text("t", "公開疊加 第{{page}}頁", null)}});

        // 呼叫：公開輸出
        byte[] pdf = AjPdfWriter.write(snapshot, null, null, fontFinder, true);

        // 斷言：一頁，尺寸同底圖；底圖（含可見註解）為一張 144 DPI 的圖片，疊加的文字可檢索，底圖文字不再是文字
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(1, document.getNumberOfPages());
            PDPage page = document.getPage(0);
            assertEquals(595.28, page.getMediaBox().getWidth(), 0.01);
            assertEquals(1, imageCount(page));
            PDImageXObject image = (PDImageXObject) page.getResources().getXObject(page.getResources().getXObjectNames().iterator().next());
            assertEquals(Math.round(595.28 * 2), image.getWidth(), 1);
            String text = AjPdfImporterTest.text(document, 1);
            assertTrue(text.contains("公開疊加 第1頁"), text);
            assertFalse(text.contains("BASE-1") || text.contains("NOTE-AP"), text);
            assertTrue(page.getAnnotations().isEmpty());
            // 斷言：逐個物件檢查，沒有底圖的任何原始內容、表單物件、關聯檔案
            int[] pageObjects = new int[1];
            String streams = allStreams(document, pageObjects);
            assertEquals(1, pageObjects[0]);
            for (String secret : Arrays.asList("BASE-1", "BASE-2", "SECRET-FORM", "NOTE-AP", "HIDDEN-AP", "AF-PAYLOAD")) {
                assertFalse(streams.contains(secret), secret);
            }
            assertFalse(anyObjectHasKey(document, COSName.getPDFName("AF")));
            assertFalse(anyObjectHasKey(document, COSName.EF));
            for (COSName name : page.getResources().getXObjectNames()) {
                assertFalse(page.getResources().getXObject(name) instanceof PDFormXObject);
            }
        }
    }

    @Test
    public void testWrite_publicOutput_rawBoxesSameAsImport() throws Exception {
        // 準備引數：頁面框 [0 0 600 800]、裁剪框 [0 0 599.99001 800]（原始十進位制文字，差 0.00999；單精度會算成 0.010009…），
        // 第 2 頁旋轉 360.0；經服務端匯入（去掉活動內容後重新儲存）得到快照
        byte[] file = AjPdfImporterTest.edit(document -> {
            document.getPage(0).getCOSObject().setItem(COSName.MEDIA_BOX, AjPdfImporterTest.box("0", "0", "600", "800"));
            document.getPage(0).getCOSObject().setItem(COSName.CROP_BOX, AjPdfImporterTest.box("0", "0", "599.99001", "800"));
            document.getPage(1).getCOSObject().setItem(COSName.ROTATE, new COSFloat("360.0"));
        });
        JSONObject imported = AjPdfImporter.read(file, "a.pdf").getSnapshot();

        // 呼叫：匿名分享輸出（底圖柵格化）；斷言：同匯入接受，不因單精度誤差按裁剪拒絕
        try (PDDocument document = Loader.loadPDF(AjPdfWriter.write(imported, null, null, NO_FONT, true))) {
            assertEquals(2, document.getNumberOfPages());
            assertEquals(600, document.getPage(0).getMediaBox().getWidth(), 0.01);
            assertEquals(0, document.getPage(1).getRotation());
        }

        // 準備引數：裁剪框 599.98999（確實裁掉 0.01001pt）、旋轉 45°（PDPage#getRotation 會當 0）的底圖，
        // 不經匯入直接作為快照底圖（同匯入收緊前儲存的快照）
        byte[] stale = AjPdfImporterTest.edit(document -> {
            document.getPage(0).getCOSObject().setItem(COSName.MEDIA_BOX, AjPdfImporterTest.box("0", "0", "600", "800"));
            document.getPage(0).getCOSObject().setItem(COSName.CROP_BOX, AjPdfImporterTest.box("0", "0", "599.98999", "800"));
            document.getPage(1).getCOSObject().setInt(COSName.ROTATE, 45);
        });
        JSONObject cropped = snapshot(stale, new JSONObject[]{page("p-1", 1)}, new JSONObject[][]{{}});
        JSONObject rotated = snapshot(stale, new JSONObject[]{page("p-1", 2)}, new JSONObject[][]{{}});
        // 呼叫，並斷言異常：匿名輸出照常拒絕，判定同匯入
        assertServiceException(() -> AjPdfWriter.write(cropped, null, null, NO_FONT, true), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "底圖第 1 頁自帶裁剪框（CropBox）：裁掉的內容仍在底圖裡，匿名分享暫不支援，請把底圖裁好（或去掉裁剪）後重新匯入");
        assertServiceException(() -> AjPdfWriter.write(rotated, null, null, NO_FONT, true), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "底圖第 2 頁帶旋轉（/Rotate 45）：匿名分享暫不支援，請把底圖轉正後重新匯入");
        // 斷言：後台輸出照常（底圖原樣保留裁剪框）
        try (PDDocument document = Loader.loadPDF(AjPdfWriter.write(cropped, null, null, NO_FONT))) {
            assertEquals(599.99, document.getPage(0).getCropBox().getWidth(), 0.01);
        }
    }

    @Test
    public void testWrite_savedBaseShiftedMediaBox_exportedAsBefore() throws Exception {
        // 準備引數：底圖第 1 頁頁面框 [12 24 607 866]（原點不是 (0, 0)，匯入已拒絕），不經匯入直接作為快照底圖（同匯入收緊前儲存的快照）
        byte[] base = AjPdfImporterTest.edit(document -> document.getPage(0).getCOSObject()
                .setItem(COSName.MEDIA_BOX, AjPdfImporterTest.box("12", "24", "607", "866")));
        JSONObject snapshot = snapshot(base, new JSONObject[]{page("p-1", 1)}, new JSONObject[][]{{}});

        // 呼叫：後台輸出；斷言：底圖頁原樣保留頁面框
        try (PDDocument document = Loader.loadPDF(AjPdfWriter.write(snapshot, null, null, NO_FONT))) {
            PDRectangle mediaBox = document.getPage(0).getMediaBox();
            assertEquals(12, mediaBox.getLowerLeftX(), 0.01);
            assertEquals(24, mediaBox.getLowerLeftY(), 0.01);
            assertEquals(595, mediaBox.getWidth(), 0.01);
        }
        // 呼叫：匿名分享輸出；斷言：照常柵格化，不因原點報錯，新頁尺寸同底圖頁面框
        try (PDDocument document = Loader.loadPDF(AjPdfWriter.write(snapshot, null, null, NO_FONT, true))) {
            PDPage page = document.getPage(0);
            assertEquals(1, document.getNumberOfPages());
            assertEquals(595, page.getMediaBox().getWidth(), 0.01);
            assertEquals(842, page.getMediaBox().getHeight(), 0.01);
            assertEquals(1, imageCount(page));
        }
    }

    @Test
    public void testWrite_publicOutput_cropAndRotationRejected() throws Exception {
        // 準備引數：底圖第 1 頁自帶裁剪框、第 2 頁帶旋轉
        byte[] base;
        try (PDDocument document = Loader.loadPDF(AjPdfImporterTest.basePdf(false))) {
            document.getPage(0).setCropBox(new PDRectangle(0, 0, 300, 300));
            document.getPage(1).setRotation(90);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            base = out.toByteArray();
        }
        JSONObject cropped = snapshot(base, new JSONObject[]{page("p-1", 1)}, new JSONObject[][]{{}});
        JSONObject rotated = snapshot(base, new JSONObject[]{page("p-1", 2)}, new JSONObject[][]{{}});

        // 呼叫，並斷言異常：公開輸出時底圖自帶裁剪框、旋轉報錯（裁掉、轉走的部分與疊加座標對不上）
        assertServiceException(() -> AjPdfWriter.write(cropped, null, null, NO_FONT, true), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "底圖第 1 頁自帶裁剪框（CropBox）：裁掉的內容仍在底圖裡，匿名分享暫不支援，請把底圖裁好（或去掉裁剪）後重新匯入");
        assertServiceException(() -> AjPdfWriter.write(rotated, null, null, NO_FONT, true), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "底圖第 2 頁帶旋轉（/Rotate 90）：匿名分享暫不支援，請把底圖轉正後重新匯入");
        // 斷言：後台輸出照常（底圖原樣保留裁剪框、旋轉）
        try (PDDocument document = Loader.loadPDF(AjPdfWriter.write(cropped, null, null, NO_FONT))) {
            assertEquals(300, document.getPage(0).getCropBox().getHeight(), 0.01);
        }
        try (PDDocument document = Loader.loadPDF(AjPdfWriter.write(rotated, null, null, NO_FONT))) {
            assertEquals(90, document.getPage(0).getRotation());
        }

        // 呼叫，並斷言異常：公開輸出時空白頁的裁剪同樣報錯（裁掉的業務資料仍在檔案裡）；後台照常寫裁剪框
        JSONObject blank = snapshot(null, new JSONObject[]{page("p-1", null).fluentPut("cropBox", new JSONObject()
                .fluentPut("left", 10).fluentPut("top", 20).fluentPut("width", 100).fluentPut("height", 50))}, new JSONObject[][]{{}});
        assertServiceException(() -> AjPdfWriter.write(blank, null, null, NO_FONT, true), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "第 1 頁設定了裁剪（cropBox）：匿名分享不支援頁面裁剪，裁掉的內容仍會留在檔案裡，請去掉裁剪");
        try (PDDocument document = Loader.loadPDF(AjPdfWriter.write(blank, null, null, NO_FONT))) {
            assertEquals(100, document.getPage(0).getCropBox().getWidth(), 0.01);
        }
        // 呼叫：公開輸出沒有底圖時同後台（不渲染，疊加照常）
        JSONObject plain = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{{
                element("r", "shape").fluentPut("shapeType", "rect").fluentPut("fillColor", "#ff0000")}});
        try (PDDocument document = Loader.loadPDF(AjPdfWriter.write(plain, null, null, NO_FONT, true))) {
            assertEquals(0, imageCount(document.getPage(0)));
        }
    }

    @Test
    public void testPublicBaseDpi_limitPixels() {
        // 常規頁面：144 DPI
        assertEquals(144f, AjPdfWriter.publicBaseDpi(1, 595.28f, 841.89f)); // A4
        assertEquals(144f, AjPdfWriter.publicBaseDpi(1, 1684f, 2384f)); // A1
        // 超大頁面：降低解析度，點陣圖（按 PDFBox 的取整算）不超過畫素上限
        float[][] sizes = {{14400, 14400}, {14400, 0.5f}, {0.5f, 14400}, {3e38f, 3e38f}, {3e38f, 1e-30f}, {1e-30f, 1e-30f}};
        for (float[] size : sizes) {
            float dpi = AjPdfWriter.publicBaseDpi(1, size[0], size[1]);
            assertTrue(dpi > 0 && dpi <= 144f, size[0] + "x" + size[1] + " dpi=" + dpi);
            float scale = dpi / 72f;
            long width = (long) Math.max(Math.floor(size[0] * scale), 1);
            long height = (long) Math.max(Math.floor(size[1] * scale), 1);
            assertTrue(width <= AjPdfWriter.PUBLIC_BASE_MAX_SIDE && height <= AjPdfWriter.PUBLIC_BASE_MAX_SIDE
                    && width * height <= AjPdfWriter.PUBLIC_BASE_MAX_PIXELS, size[0] + "x" + size[1] + " -> " + width + "x" + height);
        }
        assertTrue(AjPdfWriter.publicBaseDpi(1, 14400, 14400) > 20f); // 14400pt 見方約 20 DPI，不是降到不可用
        // 無效尺寸：報錯
        float[][] invalid = {{0, 100}, {100, -1}, {Float.NaN, 100}, {100, Float.POSITIVE_INFINITY}};
        for (float[] size : invalid) {
            assertServiceException(() -> AjPdfWriter.publicBaseDpi(2, size[0], size[1]), AJ_PDF_TEMPLATE_UNSUPPORTED,
                    "底圖第 2 頁的頁面尺寸（MediaBox）無效");
        }
    }

    @Test
    public void testWrite_basePageIndependent_noUnselectedPageData() throws Exception {
        // 準備引數：只用底圖第 1 頁（其註解的 /P 指向第 2 頁，資源裡有沒用到的物件）
        JSONObject snapshot = snapshot(linkedBasePdf(), new JSONObject[]{page("p-1", 1)}, new JSONObject[][]{{}});

        // 呼叫：只畫底圖、註解外觀，不需要字型
        byte[] pdf = AjPdfWriter.write(snapshot, null, null, NO_FONT);

        // 斷言：只有一頁；底圖內容、可見註解的外觀畫進頁面，隱藏註解不畫；頁面上不再有註解物件
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(1, document.getNumberOfPages());
            String text = AjPdfImporterTest.text(document, 1);
            assertTrue(text.contains("BASE-1") && text.contains("NOTE-AP"), text);
            assertFalse(text.contains("HIDDEN-AP"), text);
            assertTrue(document.getPage(0).getAnnotations().isEmpty());
            // 斷言：檔案裡沒有底圖第 2 頁、沒用到的資源：逐個物件檢查
            int[] pageObjects = new int[1];
            String streams = allStreams(document, pageObjects);
            assertEquals(1, pageObjects[0]);
            assertTrue(streams.contains("BASE-1"));
            assertFalse(streams.contains("BASE-2"));
            assertFalse(streams.contains("SECRET-FORM"));
            assertFalse(streams.contains("HIDDEN-AP"));
        }
    }

    @Test
    public void testWrite_sameBasePageTwice_overlaysIndependent() throws Exception {
        // 準備引數：底圖第 1 頁（拍平表單後內容流為陣列）用在兩頁，各疊加不同的文字
        AjPdfSystemFontFinder fontFinder = AjWordTestFixtures.requireSystemFont();
        JSONObject snapshot = snapshot(AjPdfImporterTest.basePdf(true), new JSONObject[]{page("p-1", 1), page("p-2", 1)},
                new JSONObject[][]{{text("one", "第一份", null)}, {text("two", "第二份", null)}});

        // 呼叫
        byte[] pdf = AjPdfWriter.write(snapshot, null, null, fontFinder);

        // 斷言：兩頁都有底圖，疊加的文字互不串頁
        try (PDDocument document = Loader.loadPDF(pdf)) {
            String first = AjPdfImporterTest.text(document, 1);
            String second = AjPdfImporterTest.text(document, 2);
            assertTrue(first.contains("BASE-1") && first.contains("第一份") && !first.contains("第二份"), first);
            assertTrue(second.contains("BASE-1") && second.contains("第二份") && !second.contains("第一份"), second);
        }
    }

    @Test
    public void testWrite_baseCropAndTableFirstRowRejected() throws Exception {
        // 呼叫，並斷言異常：底圖頁的裁剪框裁掉了內容（裁掉的底圖內容仍在檔案裡）
        JSONObject cropped = snapshot(AjPdfImporterTest.basePdf(false), new JSONObject[]{page("p-1", 2).fluentPut("cropBox",
                new JSONObject().fluentPut("left", 10).fluentPut("top", 20).fluentPut("width", 100).fluentPut("height", 50))},
                new JSONObject[][]{{}});
        assertServiceException(() -> AjPdfWriter.write(cropped, null, null, NO_FONT), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "第 1 頁裁剪了底圖頁（cropBox）：裁剪只改變顯示範圍，裁掉的底圖內容仍會留在匯出檔案裡，請去掉裁剪，或把底圖裁好後重新匯入");
        // 呼叫：裁剪框覆蓋整頁，等於不裁剪；斷言：正常匯出，不寫裁剪框
        JSONObject whole = snapshot(AjPdfImporterTest.basePdf(false), new JSONObject[]{page("p-1", 2).fluentPut("cropBox",
                new JSONObject().fluentPut("left", 0).fluentPut("top", 0).fluentPut("width", 300).fluentPut("height", 200))},
                new JSONObject[][]{{}});
        try (PDDocument document = Loader.loadPDF(AjPdfWriter.write(whole, null, null, NO_FONT))) {
            assertEquals(300, document.getPage(0).getCropBox().getWidth(), 0.01);
            assertFalse(document.getPage(0).getCOSObject().containsKey(COSName.CROP_BOX));
        }
        // 呼叫，並斷言異常：表格高度放不下表頭和一行（不再按 1 行算而壓到下方元素）；貼近頁面底部同樣
        JSONObject columns = new JSONObject().fluentPut("header", "名稱").fluentPut("field", "name");
        JSONObject low = element("tb", "table").fluentPut("columns", JSONArray.of(columns)).fluentPut("rows", JSONArray.of(JSONArray.of("A")));
        low.getJSONObject("transform").put("height", 40);
        JSONObject shortTable = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{{low}});
        assertServiceException(() -> AjPdfWriter.write(shortTable, null, null, NO_FONT), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "第 1 頁的元素 tb（table） 的高度（或到頁面底部的空間）放不下表頭和一行資料，請加大表格高度或上移表格");
        JSONObject bottom = element("tb", "table").fluentPut("columns", JSONArray.of(columns)).fluentPut("rows", JSONArray.of(JSONArray.of("A")));
        bottom.getJSONObject("transform").fluentPut("top", 800).put("height", 200);
        JSONObject bottomTable = snapshot(null, new JSONObject[]{page("p-1", null)}, new JSONObject[][]{{bottom}});
        assertServiceException(() -> AjPdfWriter.write(bottomTable, null, null, NO_FONT), AJ_PDF_TEMPLATE_UNSUPPORTED,
                "第 1 頁的元素 tb（table） 的高度（或到頁面底部的空間）放不下表頭和一行資料，請加大表格高度或上移表格");
    }

}
