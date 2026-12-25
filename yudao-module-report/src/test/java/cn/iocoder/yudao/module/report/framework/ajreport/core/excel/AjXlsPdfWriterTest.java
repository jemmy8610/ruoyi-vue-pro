package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjXlsPdfWriter}、{@link AjPdfFontLoader} 的單元測試：用 PDFBox 讀回 PDF 斷言
 *
 * 需要系統裡有中文字型；找不到任何可用的中文字型時用 Assumptions 跳過並在日誌裡說明，不因換機器而失敗
 *
 * @author 芋道原始碼
 */
@Slf4j
public class AjXlsPdfWriterTest {

    /**
     * 系統探測到的、真正能載入的中文字型；找不到時跳過測試
     */
    private static AjPdfSystemFontFinder requireSystemFont() {
        List<File> candidates = AjPdfSystemFontFinder.defaultFinder().find();
        for (File candidate : candidates) {
            try (PDDocument document = new PDDocument();
                 AjPdfFont font = AjPdfFontLoader.load(document, candidate.getPath(), Collections::emptyList)) {
                log.info("[requireSystemFont][測試使用系統字型：{}]", font.getDescription());
                return () -> Collections.singletonList(candidate);
            } catch (ServiceException | IOException ex) {
                log.info("[requireSystemFont][候選字型({}) 不可用：{}]", candidate, ex.getMessage());
            }
        }
        log.warn("[requireSystemFont][本機找不到可用的中文字型（候選 {} 個），跳過 PDF 內容測試；"
                + "如需執行請安裝中文字型，或配置 yudao.report.ajreport.excel.pdf-font-path]", candidates.size());
        Assumptions.assumeTrue(false, "本機找不到可用的中文字型，跳過 PDF 內容測試");
        return null;
    }

    /**
     * 同生產的 PDF 匯出：{@link AjXlsExportUtil#buildPdfWorkbook}
     */
    private static XSSFWorkbook workbook(String json) {
        return AjXlsExportUtil.buildPdfWorkbook(sheets(json));
    }

    private static List<JSONObject> sheets(String json) {
        return new ArrayList<>(JSON.parseArray(json).toJavaList(JSONObject.class));
    }

    /**
     * 表頭、標題合併單元格、rows 行資料（姓名 + 金額）、一個縱向合併 rows 行的“分組”列
     */
    private static String reportJson(int rows, int extraColumns) {
        StringBuilder cells = new StringBuilder();
        cells.append("{\"r\":0,\"c\":0,\"v\":{\"v\":\"銷售報表\",\"bl\":1,\"fs\":16,\"ht\":0,\"bg\":\"#d9e1f2\",\"mc\":{\"r\":0,\"c\":0,\"rs\":1,\"cs\":3}}},");
        cells.append("{\"r\":1,\"c\":0,\"v\":{\"v\":\"分組\",\"bl\":1,\"ht\":0,\"bg\":\"#f2f2f2\"}},");
        cells.append("{\"r\":1,\"c\":1,\"v\":{\"v\":\"姓名\",\"bl\":1,\"ht\":0,\"bg\":\"#f2f2f2\"}},");
        cells.append("{\"r\":1,\"c\":2,\"v\":{\"v\":\"銷售額\",\"bl\":1,\"ht\":0,\"bg\":\"#f2f2f2\"}},");
        cells.append("{\"r\":2,\"c\":0,\"v\":{\"v\":\"華東大區\",\"ht\":0,\"vt\":0,\"mc\":{\"r\":2,\"c\":0,\"rs\":").append(rows).append(",\"cs\":1}}}");
        for (int i = 0; i < rows; i++) {
            cells.append(",{\"r\":").append(2 + i).append(",\"c\":1,\"v\":{\"v\":\"員工").append(i + 1).append("號\"}}");
            cells.append(",{\"r\":").append(2 + i).append(",\"c\":2,\"v\":{\"v\":").append(1234.5 + i)
                    .append(",\"ht\":2,\"ct\":{\"fa\":\"#,##0.00\",\"t\":\"n\"}}}");
        }
        for (int c = 0; c < extraColumns; c++) {
            cells.append(",{\"r\":1,\"c\":").append(3 + c).append(",\"v\":{\"v\":\"擴充套件列").append(c).append("\"}}");
        }
        return "[{\"name\":\"銷售報表\",\"config\":{\"columnlen\":{\"0\":90,\"1\":120,\"2\":100}},\"celldata\":[" + cells + "]},"
                + "{\"name\":\"第二個工作表\",\"celldata\":[{\"r\":0,\"c\":0,\"v\":{\"v\":\"不應出現在 PDF\"}}]}]";
    }

    private static String text(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    /**
     * @return 按內容流順序的全部字形
     */
    private static List<TextPosition> glyphs(PDDocument document) throws IOException {
        List<TextPosition> glyphs = new ArrayList<>();
        PDFTextStripper stripper = new PDFTextStripper() {

            @Override
            protected void processTextPosition(TextPosition text) {
                glyphs.add(text);
            }

        };
        stripper.getText(document);
        return glyphs;
    }

    /**
     * @return 連續組成 text 的字形（換行後的多行也按順序相連）
     */
    private static List<TextPosition> find(List<TextPosition> glyphs, String text) {
        for (int i = 0; i < glyphs.size(); i++) {
            StringBuilder sb = new StringBuilder();
            int j = i;
            while (j < glyphs.size() && sb.length() < text.length() && text.startsWith(sb + glyphs.get(j).getUnicode())) {
                sb.append(glyphs.get(j).getUnicode());
                j++;
            }
            if (sb.toString().equals(text)) {
                return glyphs.subList(i, j);
            }
        }
        throw new AssertionError("PDF 裡找不到文字：" + text);
    }

    /**
     * @return 文字的 {最左, 最右} 橫座標
     */
    private static float[] span(List<TextPosition> glyphs, String text) {
        float[] span = {Float.MAX_VALUE, -Float.MAX_VALUE};
        for (TextPosition g : find(glyphs, text)) {
            span[0] = Math.min(span[0], g.getXDirAdj());
            span[1] = Math.max(span[1], g.getXDirAdj() + g.getWidthDirAdj());
        }
        return span;
    }

    private static void assertA4Portrait(PDPage page) {
        assertEquals(PDRectangle.A4.getWidth(), page.getMediaBox().getWidth(), 0.01);
        assertEquals(PDRectangle.A4.getHeight(), page.getMediaBox().getHeight(), 0.01);
    }

    @Test
    public void testWrite_chineseTextNumbersFontEmbeddedAndFirstSheetOnly() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）
        AjPdfSystemFontFinder finder = requireSystemFont();
        // 準備引數：5 行資料的報表，另帶第二個工作表
        try (XSSFWorkbook wb = workbook(reportJson(5, 0))) {
            // 呼叫：寫出 PDF（不配置字型路徑，用系統字型）
            byte[] pdf = AjXlsPdfWriter.write(wb, null, finder);

            // 斷言：是 PDF，文字與數字格式正確，只轉第一個工作表，字型以子集形式嵌入
            assertTrue(new String(pdf, 0, 5).startsWith("%PDF"));
            try (PDDocument document = Loader.loadPDF(pdf)) {
                assertTrue(document.getNumberOfPages() >= 1);
                String text = new PDFTextStripper().getText(document);
                // 中文與數字
                assertTrue(text.contains("銷售報表"), text);
                assertTrue(text.contains("姓名"), text);
                assertTrue(text.contains("員工1號") && text.contains("員工5號"), text);
                assertTrue(text.contains("1,234.50"), text); // 數字格式 #,##0.00
                assertTrue(text.contains("1,238.50"), text);
                assertTrue(text.contains("華東大區"), text);
                // 只轉第一個工作表
                assertFalse(text.contains("第二個工作表"), text);
                assertFalse(text.contains("不應出現在 PDF"), text);
                // 字型已嵌入，並且是子集（名稱帶 6 位標籤字首 ABCDEF+）
                int fonts = 0;
                for (PDPage page : document.getPages()) {
                    for (org.apache.pdfbox.cos.COSName name : page.getResources().getFontNames()) {
                        PDFont font = page.getResources().getFont(name);
                        fonts++;
                        assertTrue(font.isEmbedded(), "字型未嵌入：" + font.getName());
                        assertTrue(font.getName().matches("[A-Z]{6}\\+.*"), "不是子集嵌入：" + font.getName());
                    }
                }
                assertTrue(fonts >= 1);
            }
        }
    }

    @Test
    public void testWrite_manyRows_paginatesAndMergedCellTextAppearsOnce() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）
        AjPdfSystemFontFinder finder = requireSystemFont();
        // 120 行資料，“分組”列縱向合併 120 行，跨越多頁
        try (XSSFWorkbook wb = workbook(reportJson(120, 0))) {
            // 呼叫：寫出 PDF
            byte[] pdf = AjXlsPdfWriter.write(wb, null, finder);

            // 斷言：分成多頁且均為 A4 縱向，首末行都在，合併單元格的文字只出現一次
            try (PDDocument document = Loader.loadPDF(pdf)) {
                assertTrue(document.getNumberOfPages() >= 3, "頁數：" + document.getNumberOfPages());
                document.getPages().forEach(AjXlsPdfWriterTest::assertA4Portrait);
                String text = new PDFTextStripper().getText(document);
                assertTrue(text.contains("員工1號"));
                assertTrue(text.contains("員工120號"), "最後一行應該在最後一頁");
                // 合併單元格的文字只畫在起始頁，一次
                assertEquals(1, text.split("華東大區", -1).length - 1);
            }
        }
    }

    /**
     * 同源：始終 A4 縱向，各列等寬（不看 Excel 列寬），不還原合併（A1:C1 的標題只佔 A 列）。
     * 第一行只有 A1（稀疏首行）：源只取第一行的列數，會丟掉後面的列；這裡取各行列數的最大值，13 列都保留
     */
    @Test
    public void testWrite_wideTable_a4PortraitEqualColumnsAndMergeNotExpanded() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）
        AjPdfSystemFontFinder finder = requireSystemFont();
        // 3 + 10 列，列寬合計遠大於縱向 A4 的可用寬度
        try (XSSFWorkbook wb = workbook(reportJson(3, 10))) {
            // 斷言：源工作簿首行只有 A1 一個單元格（稀疏首行）
            assertEquals(1, wb.getSheetAt(0).getRow(0).getLastCellNum());
            // 呼叫：寫出 PDF
            byte[] pdf = AjXlsPdfWriter.write(wb, null, finder);
            try (PDDocument document = Loader.loadPDF(pdf)) {
                // 斷言：單頁 A4 縱向，13 列等寬，標題合併未展開
                assertEquals(1, document.getNumberOfPages());
                assertA4Portrait(document.getPage(0));
                List<TextPosition> glyphs = glyphs(document);
                float columnWidth = (PDRectangle.A4.getWidth() - 72) / 13;
                // 標題只在 A 列，字號 16 按單元格樣式
                float[] title = span(glyphs, "銷售報表");
                assertTrue(title[0] >= 36 && title[1] <= 36 + columnWidth, Arrays.toString(title));
                assertEquals(16f, find(glyphs, "銷售報表").get(0).getFontSizeInPt(), 0.01);
                // 等寬列：第 2 列“姓名”、最後一列“擴充套件列9”都在各自列內
                float[] name = span(glyphs, "姓名");
                assertEquals(36 + columnWidth * 1.5f, (name[0] + name[1]) / 2, 1f);
                float[] last = span(glyphs, "擴充套件列9");
                assertTrue(last[0] >= 36 + columnWidth * 12 && last[1] <= 36 + columnWidth * 13 + 0.01f, Arrays.toString(last));
            }
        }
    }

    /**
     * 同源：沒有 ht 時居中，顯式 ht=0/1/2 為居中、左、右；沒有 fs 時 10pt。xlsx 的工作簿不受影響（沒有 ht 左對齊，POI 預設字號）
     */
    @Test
    public void testWrite_alignmentAndDefaultFontSize_sameAsSource() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）
        AjPdfSystemFontFinder finder = requireSystemFont();
        // 準備引數：靠左、靠右、未設定對齊、居中且 12 號字的四個單元格
        String json = "[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"靠左\",\"ht\":1}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"靠右\",\"ht\":2}},"
                + "{\"r\":0,\"c\":2,\"v\":{\"v\":\"預設\"}},"
                + "{\"r\":0,\"c\":3,\"v\":{\"v\":\"居中\",\"ht\":0,\"fs\":12}}]}]";
        try (XSSFWorkbook wb = workbook(json)) {
            // 呼叫：寫出 PDF
            byte[] pdf = AjXlsPdfWriter.write(wb, null, finder);
            try (PDDocument document = Loader.loadPDF(pdf)) {
                List<TextPosition> glyphs = glyphs(document);
                float w = (PDRectangle.A4.getWidth() - 72) / 4;
                // 斷言：各單元格按對齊方式落在對應位置，預設居中
                assertEquals(36 + 2, span(glyphs, "靠左")[0], 0.5f);
                assertEquals(36 + 2 * w - 2, span(glyphs, "靠右")[1], 0.5f);
                float[] center = span(glyphs, "預設");
                assertEquals(36 + 2.5f * w, (center[0] + center[1]) / 2, 0.5f);
                center = span(glyphs, "居中");
                assertEquals(36 + 3.5f * w, (center[0] + center[1]) / 2, 0.5f);
                // 斷言：未設定字號為 10pt，設定了 fs 的為 12pt
                assertEquals(10f, find(glyphs, "預設").get(0).getFontSizeInPt(), 0.01);
                assertEquals(12f, find(glyphs, "居中").get(0).getFontSizeInPt(), 0.01);
                // 行高按內容：12pt 一行 + 上下內邊距 2pt，垂直居中；10pt 的單元格在 16pt 高的行里居中
                assertEquals(36 + 2 + 12, find(glyphs, "居中").get(0).getYDirAdj(), 0.5f);
                assertEquals(36 + 3 + 10, find(glyphs, "預設").get(0).getYDirAdj(), 0.5f);
            }
        }
        // 斷言：同一資料匯出的 xlsx 不受影響，預設左對齊、POI 預設字號
        try (XSSFWorkbook xlsx = AjXlsExportUtil.buildWorkbook(sheets(json))) {
            Cell cell = xlsx.getSheetAt(0).getRow(0).getCell(2);
            assertEquals(HorizontalAlignment.LEFT, cell.getCellStyle().getAlignment());
            assertEquals(XSSFFont.DEFAULT_FONT_SIZE, xlsx.getFontAt(cell.getCellStyle().getFontIndex()).getFontHeightInPoints());
        }
    }

    /**
     * 第一行不存在（源會報錯）、中間有空行：不報錯，空行保留一行預設字號的高度（10 + 2 × 2 = 14pt）
     */
    @Test
    public void testWrite_firstRowMissingAndEmptyRows_keepsRows() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）
        AjPdfSystemFontFinder finder = requireSystemFont();
        // 準備引數：只有第 3 行 B 列有內容，第一行不存在、中間有空行
        String json = "[{\"name\":\"s\",\"celldata\":[{\"r\":2,\"c\":1,\"v\":{\"v\":\"第三行\"}}]}]";
        try (XSSFWorkbook wb = workbook(json)) {
            // 呼叫：寫出 PDF
            byte[] pdf = AjXlsPdfWriter.write(wb, null, finder);
            try (PDDocument document = Loader.loadPDF(pdf)) {
                // 斷言：不報錯，單頁；空行保留預設高度，文字的縱向與 B 列居中位置正確
                assertEquals(1, document.getNumberOfPages());
                TextPosition first = find(glyphs(document), "第三行").get(0);
                assertEquals(36 + 14 * 2 + 12, first.getYDirAdj(), 0.5f);
                // 2 列等寬，B 列居中
                float[] span = span(glyphs(document), "第三行");
                assertEquals(36 + (PDRectangle.A4.getWidth() - 72) * 0.75f, (span[0] + span[1]) / 2, 0.5f);
            }
        }
    }

    @Test
    public void testWrite_emptyWorkbook_producesOnePage() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）
        AjPdfSystemFontFinder finder = requireSystemFont();
        // 準備引數：只有名稱、沒有資料的工作表
        try (XSSFWorkbook wb = workbook("[{\"name\":\"空\"}]")) {
            // 呼叫：寫出 PDF
            byte[] pdf = AjXlsPdfWriter.write(wb, null, finder);
            try (PDDocument document = Loader.loadPDF(pdf)) {
                // 斷言：仍生成一頁 A4 縱向
                assertEquals(1, document.getNumberOfPages());
                assertA4Portrait(document.getPage(0));
            }
        }
    }

    @Test
    public void testWrite_hiddenRows_skipped() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）
        AjPdfSystemFontFinder finder = requireSystemFont();
        // 準備引數：三行，第 2 行在 config.rowhidden 裡（Excel 報表按條件隱藏的行）
        String json = "[{\"name\":\"s\",\"config\":{\"rowhidden\":{\"1\":0}},\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"第一行\"}},{\"r\":1,\"c\":0,\"v\":{\"v\":\"隱藏行\"}},{\"r\":2,\"c\":0,\"v\":{\"v\":\"第三行\"}}]}]";
        float hiddenRowY;
        try (XSSFWorkbook wb = workbook(json.replace("\"rowhidden\":{\"1\":0}", ""));
             PDDocument document = Loader.loadPDF(AjXlsPdfWriter.write(wb, null, finder))) {
            hiddenRowY = find(glyphs(document), "隱藏行").get(0).getYDirAdj();
        }
        try (XSSFWorkbook wb = workbook(json)) {
            // 呼叫：寫出 PDF
            byte[] pdf = AjXlsPdfWriter.write(wb, null, finder);
            try (PDDocument document = Loader.loadPDF(pdf)) {
                // 斷言：隱藏行不輸出，第三行佔到隱藏行原來的位置（不隱藏時第二行的位置）
                String text = new PDFTextStripper().getText(document);
                assertTrue(text.contains("第一行") && text.contains("第三行"), text);
                assertFalse(text.contains("隱藏行"), text);
                assertEquals(hiddenRowY, find(glyphs(document), "第三行").get(0).getYDirAdj(), 0.5f);
            }
        }
    }

    @Test
    public void testWrite_formulaIsEvaluated_andUnsupportedCharsDoNotFail() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）
        AjPdfSystemFontFinder finder = requireSystemFont();
        // 準備引數：兩個數字加 SUM 公式，另有含控制符、零寬字元、表情的文字
        String json = "[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":10,\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
                + "{\"r\":1,\"c\":0,\"v\":{\"v\":32,\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
                + "{\"r\":2,\"c\":0,\"v\":{\"v\":\"\",\"f\":\"=SUM(A1:A2)\",\"ct\":{\"fa\":\"General\",\"t\":\"n\"}}},"
                + "{\"r\":3,\"c\":0,\"v\":{\"v\":\"含控制符\\u0001和\\u200b零寬，以及表情😀\"}}]}]";
        try (XSSFWorkbook wb = workbook(json)) {
            // 呼叫：寫出 PDF 並提取文字
            String text = text(AjXlsPdfWriter.write(wb, null, finder));
            // 斷言：公式被計算，含不支援字元的文字照常輸出
            assertTrue(text.contains("42"), text); // 公式 SUM 的計算結果
            assertTrue(text.contains("含控制符"), text);
        }
    }

    @Test
    public void testWrite_formulaSameAsPreview_crossSheetAndFailed() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）；同一份公式工作簿先按預覽重算，得到預覽的顯示文字
        AjPdfSystemFontFinder finder = requireSystemFont();
        List<JSONObject> preview = sheets(AjXlsExportUtilTest.FORMULA_WORKBOOK);
        AjXlsExportUtil.recalculateFormulas(preview);

        try (XSSFWorkbook wb = workbook(AjXlsExportUtilTest.FORMULA_WORKBOOK)) {
            // 呼叫：只畫第一個工作表，公式引用的第二個工作表也參與計算
            String text = text(AjXlsPdfWriter.write(wb, null, finder));
            // 斷言：PDF 顯示的公式結果與預覽一致：跨工作表、日期、無法計算統一 #VALUE!、Excel 錯誤值
            for (Object item : preview.get(0).getJSONArray("celldata")) {
                String display = ((JSONObject) item).getJSONObject("v").getString("m");
                assertTrue(text.contains(display), display + " 不在 PDF 中：" + text);
            }
            assertTrue(text.contains("2,469.00") && text.contains("2026-01-02") && text.contains("#VALUE!")
                    && text.contains("#DIV/0!"), text);
            assertFalse(text.contains("NO_SUCH_FUNC"), text); // 無法計算時不再顯示公式文字
        }
    }

    @Test
    public void testWrite_noCellLimit_rendersAllRows() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）
        AjPdfSystemFontFinder finder = requireSystemFont();
        // 同源，不限制行數、單元格數
        try (XSSFWorkbook wb = workbook(reportJson(50, 0))) {
            // 呼叫：寫出 PDF 並提取文字
            String text = text(AjXlsPdfWriter.write(wb, null, finder));
            // 斷言：50 行全部渲染
            assertTrue(text.contains("員工1號") && text.contains("員工50號"), text);
        }
    }

    // ========== 字型 ==========

    @Test
    public void testLoad_noFontAnywhere_throwsFontNotFound() throws IOException {
        // 配置的字型檔案不存在，系統探測也返回空：明確的錯誤碼（不依賴本機字型）
        try (XSSFWorkbook wb = workbook(reportJson(2, 0))) {
            // 呼叫，並斷言異常：配置路徑不存在，以及不配置路徑且系統探測為空
            assertServiceException(() -> AjXlsPdfWriter.write(wb, "/no/such/dir/missing-font.ttf", Collections::emptyList),
                    AJ_EXCEL_PDF_FONT_NOT_FOUND);
            assertServiceException(() -> AjXlsPdfWriter.write(wb, null, Collections::emptyList),
                    AJ_EXCEL_PDF_FONT_NOT_FOUND);
        }
        // 斷言：錯誤資訊提示設定項名稱
        assertTrue(AJ_EXCEL_PDF_FONT_NOT_FOUND.getMsg().contains("yudao.report.ajreport.excel.pdf-font-path"));
    }

    @Test
    public void testLoad_configuredFileIsNotAFont_throwsFontInvalid(@TempDir File dir) throws IOException {
        // 準備引數：內容不是字型的 .ttf 檔案
        File fake = new File(dir, "fake.ttf");
        Files.write(fake.toPath(), "this is not a font".getBytes());
        try (PDDocument document = new PDDocument()) {
            // 呼叫，並斷言異常
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> AjPdfFontLoader.load(document, fake.getPath(), Collections::emptyList));
            // 斷言：錯誤碼為字型無效，錯誤資訊含檔名
            assertEquals(AJ_EXCEL_PDF_FONT_INVALID.getCode(), ex.getCode());
            assertTrue(ex.getMessage().contains("fake.ttf"), ex.getMessage());
        }
    }

    @Test
    public void testLoad_configuredFontWinsOverSystemFonts() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）
        AjPdfSystemFontFinder finder = requireSystemFont();
        // 準備引數：取探測到的第一個字型檔案作為配置路徑
        File font = finder.find().get(0);
        // 系統探測返回空，只靠配置路徑
        // 呼叫：載入字型
        try (PDDocument document = new PDDocument();
             AjPdfFont loaded = AjPdfFontLoader.load(document, font.getPath(), Collections::emptyList)) {
            // 斷言：字型描述以配置路徑開頭，且含中文字形
            assertTrue(loaded.getDescription().startsWith(font.getPath()), loaded.getDescription());
            assertTrue(loaded.hasGlyph('中'));
        }
    }

    @Test
    public void testWrite_landscapePageSetup_a4Landscape() throws IOException {
        // 準備引數：檢視設定選了橫向（上游跟進 UP-F03），同生產經 buildPdfWorkbook 寫入頁面設定
        AjPdfSystemFontFinder finder = requireSystemFont();
        String json = reportJson(3, 10).replaceFirst("\\{\"name\":\"銷售報表\",", "{\"name\":\"銷售報表\",\"ajViewConfig\":{\"pageOrientation\":\"landscape\"},");
        try (XSSFWorkbook workbook = workbook(json)) {
            // 呼叫
            byte[] pdf = AjXlsPdfWriter.write(workbook, null, finder);
            // 斷言：A4 橫向，各列按橫向的可用寬度等分，內容同縱向
            try (PDDocument document = Loader.loadPDF(pdf)) {
                assertEquals(1, document.getNumberOfPages());
                PDPage page = document.getPage(0);
                assertEquals(PDRectangle.A4.getHeight(), page.getMediaBox().getWidth(), 0.01);
                assertEquals(PDRectangle.A4.getWidth(), page.getMediaBox().getHeight(), 0.01);
            }
            assertTrue(text(pdf).contains("員工3號"));
        }
    }

    @Test
    public void testWrite_lineBreaks_crlfAndLoneCr() throws IOException {
        // 準備引數：取本機可用的中文字型（沒有則跳過）
        AjPdfSystemFontFinder finder = requireSystemFont();
        // 準備引數：CRLF、單獨 CR 的換行（上游 ICC9BM、ICCAAJ）
        String json = "[{\"name\":\"s\",\"celldata\":["
                + "{\"r\":0,\"c\":0,\"v\":{\"v\":\"上行\\r\\n下行\"}},"
                + "{\"r\":0,\"c\":1,\"v\":{\"v\":\"左段\\r右段\"}}]}]";
        try (XSSFWorkbook wb = workbook(json)) {
            // 呼叫
            byte[] pdf = AjXlsPdfWriter.write(wb, null, finder);
            try (PDDocument document = Loader.loadPDF(pdf)) {
                List<TextPosition> glyphs = glyphs(document);
                // 斷言：兩種換行都分成兩行，第二行低一個行距（10pt）
                assertEquals(10f, find(glyphs, "下行").get(0).getYDirAdj() - find(glyphs, "上行").get(0).getYDirAdj(), 0.5f);
                assertEquals(10f, find(glyphs, "右段").get(0).getYDirAdj() - find(glyphs, "左段").get(0).getYDirAdj(), 0.5f);
            }
        }
    }

}
