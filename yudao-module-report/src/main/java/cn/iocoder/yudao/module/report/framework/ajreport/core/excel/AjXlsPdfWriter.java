package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import org.apache.pdfbox.util.Matrix;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFColor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_EXCEL_EXPORT_FAILED;

/**
 * 用 PDFBox 把工作簿的第一個工作表畫成 PDF，重寫自 AJ-Report ReportExcelServiceImpl 的 convertExcelToPdf（源用 iText 的 PdfPTable）
 *
 * 版面同源：
 * 1. A4 縱向、36pt 頁邊距；表格佔滿可用寬度，各列等寬，不看 Excel 列寬、行高。
 *    差異：第一個工作表的頁面設定是橫向時（檢視設定選了橫向，見 AjXlsExportUtil#applyPageSetup）畫成 A4 橫向，其餘版面不變（上游跟進 UP-F03）
 * 2. 列數取行的物理列數（getLastCellNum）；不還原合併單元格：合併的起始格按普通單元格畫在自己那一列，被覆蓋的格子是空白格
 * 3. 單元格內邊距 2pt、行距 1 倍字號，文字按列寬自動換行，行高按文字所需高度
 * 4. 每個單元格（含空白格）畫 0.5pt 黑色細邊框（iText 的單元格預設帶邊框）；單元格自己設定了邊框時再按其樣式、顏色疊加
 * 5. 水平對齊：沒有指定（GENERAL）或居中時居中（源的樣式物件 ht 預設 0，即居中），顯式左、右對齊保留；
 *    字型大小、顏色、粗體、斜體、刪除線、背景色按單元格樣式還原
 * 6. 自動分頁：一行放不下剩餘高度就換到下一頁；不重複表頭（源也沒有）
 *
 * 與源的差異：
 * 1. 列數取各行物理列數的最大值（源只取第一行，後面的行更寬時多出的列被丟掉，第一行不存在時報錯）；第一行最寬時與源相同
 *    為什麼不對齊？源會丟資料或報錯
 * 2. 沒有單元格的空行保留一行預設字號的高度（源只剩內邊距）；空表輸出一張空白 A4（源報錯）
 *    為什麼不對齊？源的空行看不出是一行，空表直接匯出失敗
 * 3. 垂直對齊按單元格的 vt，沒有時居中（源按 ht 推斷）；範本沒有指定時兩者都是居中
 *    為什麼不對齊？源按 ht 推斷是缺陷，顯式左、右對齊的單元格會被畫成頂部、底部對齊
 * 4. 中文字型由 {@link AjPdfFontLoader} 子集嵌入（源用不嵌入的 STSong-Light）；字型裡沒有的字元用 ? 代替
 *    為什麼不對齊？宿主用 PDFBox，沒有 iText 的亞洲字型包；字形寬度不同，個別文字的換行位置可能與源不同
 * 5. 文字裡單獨的 \r 同 \n、\r\n 換行（源丟掉單獨的 \r，前後兩行連成一行）；換行方式 tb 為 0、1 的單元格同樣按換行與列寬分行（版面 3，同源）
 *    為什麼不對齊？預覽把單獨的 \r 當作換行（見 AjExcelPreviewUtil），PDF 應與之一致（上游 ICC9BM、ICCAAJ）
 *
 * 公式單元格與預覽、xlsx 走同一條 POI 計算路徑（{@link AjXlsExportUtil#evaluateFormulas}），全部工作表都參與計算，
 * 跨工作表的引用可以算出；無法計算時顯示 {@link AjXlsExportUtil#FORMULA_FAILED_ERROR}
 *
 * @author 芋道原始碼
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AjXlsPdfWriter {

    /**
     * 頁邊距，單位：磅（36 磅 = 0.5 英寸）
     */
    private static final float MARGIN = 36f;
    /**
     * 單元格內邊距，單位：磅；同 iText PdfPCell 的預設值
     */
    private static final float PADDING = 2f;
    /**
     * 行距相對字號的倍數；同 iText Phrase 的預設行距
     */
    private static final float LINE_HEIGHT_FACTOR = 1f;
    /**
     * 單元格沒有設定字號時的預設字號，單位：磅
     */
    private static final float DEFAULT_FONT_SIZE = 10f;

    /**
     * 把工作簿的第一個工作表畫成 PDF
     *
     * @param workbook       工作簿，只畫第一個工作表；公式按全部工作表計算後寫入快取值
     * @param configuredPath 配置的字型檔案路徑，可為空
     * @param fontFinder     系統字型探測
     * @return PDF 內容
     */
    public static byte[] write(Workbook workbook, String configuredPath, AjPdfSystemFontFinder fontFinder) {
        // 公式先按展開後的資料計算，繪製時只讀快取值
        AjXlsExportUtil.evaluateFormulas(workbook);
        try (PDDocument document = new PDDocument()) {
            // 1. 載入並子集嵌入中文字型；字型資源要在文件儲存之後才關閉
            AjPdfFont font = AjPdfFontLoader.load(document, configuredPath, fontFinder);
            try {
                // 2. 排版、分頁、繪製，再儲存
                new Renderer(workbook, document, font).render();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                document.save(out);
                return out.toByteArray();
            } finally {
                font.close();
            }
        } catch (IOException ex) {
            throw exception(AJ_EXCEL_EXPORT_FAILED, ex.getMessage());
        }
    }

    // ========== 繪製 ==========

    /**
     * 單元格的版面資訊
     */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class CellLayout {

        /**
         * 單元格
         */
        private final Cell cell;
        /**
         * 按寬度換行後的文字行
         */
        private List<String> lines = Collections.emptyList();
        /**
         * 字號
         */
        private float fontSize = DEFAULT_FONT_SIZE;

    }

    /**
     * 一次繪製的排版狀態：已用區域、列寬、行高
     */
    private static final class Renderer {

        /**
         * 工作簿
         */
        private final Workbook workbook;
        /**
         * PDF 文件
         */
        private final PDDocument document;
        /**
         * PDF 字型
         */
        private final AjPdfFont font;
        /**
         * 單元格顯示文字的格式化器
         */
        private final DataFormatter formatter = AjXlsExportUtil.newFormulaResultFormatter();

        /**
         * 已用區域的行數
         */
        private int rowCount;
        /**
         * 已用區域的列數
         */
        private int colCount;
        /**
         * 列寬
         */
        private float columnWidth;
        /**
         * 各行行高
         */
        private float[] rowHeight;
        /**
         * 目前繪製的工作表
         */
        private Sheet sheet;
        /**
         * 紙張：A4 縱向；頁面設定是橫向時為 A4 橫向
         */
        private PDRectangle pageSize = PDRectangle.A4;

        private Renderer(Workbook workbook, PDDocument document, AjPdfFont font) {
            this.workbook = workbook;
            this.document = document;
            this.font = font;
        }

        /**
         * 繪製第一個工作表：計算已用區域，排版列寬與行高，分頁後逐頁繪製
         */
        private void render() throws IOException {
            // 1. 已用區域；空表輸出一張空白 A4
            sheet = workbook.getNumberOfSheets() > 0 ? workbook.getSheetAt(0) : null;
            if (sheet != null && sheet.getPrintSetup().getLandscape()) {
                pageSize = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
            }
            computeUsedRange();
            if (rowCount == 0 || colCount == 0) {
                document.addPage(new PDPage(pageSize));
                return;
            }
            // 2. 排版：各列等寬（同源 PdfPTable 寬度 100%），再排各單元格的文字行與行高
            columnWidth = (pageSize.getWidth() - 2 * MARGIN) / colCount;
            Map<Long, CellLayout> layouts = layoutCells();
            // 3. 分頁並逐頁繪製
            List<int[]> pages = paginate();
            for (int[] page : pages) {
                drawPage(page[0], page[1], layouts);
            }
        }

        // ---------- 版面計算 ----------

        /**
         * 計算已用的行數、列數：列數取各行物理列數的最大值，合併區域不額外擴列（同源不還原合併）
         */
        private void computeUsedRange() {
            rowCount = 0;
            colCount = 0;
            if (sheet == null) {
                return;
            }
            for (Row row : sheet) {
                rowCount = Math.max(rowCount, row.getRowNum() + 1);
                if (row.getLastCellNum() > 0) {
                    colCount = Math.max(colCount, row.getLastCellNum());
                }
            }
        }

        /**
         * 排版各單元格的文字，算出行高：取本行各單元格文字所需高度的最大值；沒有單元格的行保留一行預設字號的高度；
         * 隱藏的行（xlsx 的隱藏行，如 Excel 報表按條件隱藏的行）高度為 0、不排版，繪製時跳過
         *
         * @return 位置 -> 單元格版面
         */
        private Map<Long, CellLayout> layoutCells() {
            Map<Long, CellLayout> layouts = new HashMap<>();
            rowHeight = new float[rowCount];
            for (int r = 0; r < rowCount; r++) {
                float height = 0;
                Row row = sheet.getRow(r);
                if (row != null && row.getZeroHeight()) {
                    rowHeight[r] = 0;
                    continue;
                }
                if (row != null) {
                    for (Cell cell : row) {
                        CellLayout layout = new CellLayout(cell);
                        prepareText(layout, columnWidth - 2 * PADDING);
                        layouts.put(key(r, cell.getColumnIndex()), layout);
                        height = Math.max(height, layout.lines.size() * layout.fontSize * LINE_HEIGHT_FACTOR + 2 * PADDING);
                    }
                }
                rowHeight[r] = height > 0 ? height : DEFAULT_FONT_SIZE * LINE_HEIGHT_FACTOR + 2 * PADDING;
            }
            return layouts;
        }

        /**
         * 計算單元格的字號和換行後的文字行
         */
        private void prepareText(CellLayout layout, float maxWidth) {
            Cell cell = layout.cell;
            org.apache.poi.ss.usermodel.Font poiFont = workbook.getFontAt(cell.getCellStyle().getFontIndex());
            layout.fontSize = poiFont.getFontHeightInPoints() > 0 ? poiFont.getFontHeightInPoints() : DEFAULT_FONT_SIZE;
            String text = sanitize(displayText(cell));
            layout.lines = wrap(text, layout.fontSize, Math.max(1f, maxWidth));
        }

        /**
         * @return 單元格的顯示文字，公式取已計算的快取值
         */
        private String displayText(Cell cell) {
            try {
                return formatter.formatCellValue(cell);
            } catch (RuntimeException ex) {
                return cell.toString();
            }
        }

        /**
         * 去掉控制字元，字型裡沒有的字元換成 ?；\r\n、單獨的 \r 都按 \n 換行，見類註解的差異 5
         */
        private String sanitize(String text) {
            StringBuilder sb = new StringBuilder(text.length());
            text.replace("\r\n", "\n").replace('\r', '\n').codePoints().forEach(cp -> {
                if (cp == '\n') {
                    sb.append('\n');
                } else if (cp == '\t') {
                    sb.append(' ');
                } else if (Character.isISOControl(cp) || Character.getType(cp) == Character.FORMAT) {
                    // 丟棄
                } else if (font.hasGlyph(cp)) {
                    sb.appendCodePoint(cp);
                } else if (font.hasGlyph('?')) {
                    sb.append('?');
                } else {
                    sb.append(' ');
                }
            });
            return sb.toString();
        }

        /**
         * 按寬度換行：中文逐字，西文儘量在空格處斷開
         */
        private List<String> wrap(String text, float fontSize, float maxWidth) {
            List<String> lines = new ArrayList<>();
            for (String paragraph : text.split("\n", -1)) {
                StringBuilder line = new StringBuilder();
                float width = 0;
                int lastSpaceLength = -1; // 最近一個空格之後在 line 裡的長度
                int[] codePoints = paragraph.codePoints().toArray();
                for (int cp : codePoints) {
                    float w = font.width(cp) * fontSize;
                    if (width + w > maxWidth && line.length() > 0) {
                        if (lastSpaceLength > 0 && lastSpaceLength < line.length()) {
                            lines.add(line.substring(0, lastSpaceLength).replaceAll("\\s+$", ""));
                            String rest = line.substring(lastSpaceLength);
                            line = new StringBuilder(rest);
                            width = measure(rest, fontSize);
                        } else {
                            lines.add(line.toString());
                            line = new StringBuilder();
                            width = 0;
                        }
                        lastSpaceLength = -1;
                    }
                    line.appendCodePoint(cp);
                    width += w;
                    if (cp == ' ') {
                        lastSpaceLength = line.length();
                    }
                }
                lines.add(line.toString());
            }
            // 去掉末尾的空行，至少保留一行
            while (lines.size() > 1 && lines.get(lines.size() - 1).isEmpty()) {
                lines.remove(lines.size() - 1);
            }
            return lines;
        }

        /**
         * @return 文字在指定字號下的寬度
         */
        private float measure(String text, float fontSize) {
            float width = 0;
            for (int cp : text.codePoints().toArray()) {
                width += font.width(cp) * fontSize;
            }
            return width;
        }

        /**
         * @return 每頁的 {起始行, 結束行}
         */
        private List<int[]> paginate() {
            List<int[]> pages = new ArrayList<>();
            float usable = pageSize.getHeight() - 2 * MARGIN;
            int start = 0;
            float used = 0;
            for (int r = 0; r < rowCount; r++) {
                if (used + rowHeight[r] > usable && r > start) {
                    pages.add(new int[]{start, r - 1});
                    start = r;
                    used = 0;
                }
                used += rowHeight[r];
            }
            pages.add(new int[]{start, rowCount - 1});
            return pages;
        }

        // ---------- 繪製 ----------

        /**
         * 繪製一頁：本頁各行的全部單元格（含空白格）
         */
        private void drawPage(int firstRow, int lastRow, Map<Long, CellLayout> layouts) throws IOException {
            PDPage page = new PDPage(pageSize);
            document.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float yTop = pageSize.getHeight() - MARGIN;
                for (int r = firstRow; r <= lastRow; r++) {
                    if (rowHeight[r] == 0) {
                        continue;
                    }
                    for (int c = 0; c < colCount; c++) {
                        drawCell(cs, layouts.get(key(r, c)), MARGIN + c * columnWidth, yTop, columnWidth, rowHeight[r]);
                    }
                    yTop -= rowHeight[r];
                }
            }
        }

        /**
         * 畫一個單元格：背景、邊框、文字
         *
         * @param layout 可為 null：沒有單元格物件的空白位置
         */
        private void drawCell(PDPageContentStream cs, CellLayout layout, float x, float yTop, float width, float height)
                throws IOException {
            CellStyle style = layout == null ? null : layout.cell.getCellStyle();
            // 背景
            int[] fill = style == null ? null : fillColor(style);
            if (fill != null) {
                cs.setNonStrokingColor(fill[0] / 255f, fill[1] / 255f, fill[2] / 255f);
                cs.addRect(x, yTop - height, width, height);
                cs.fill();
            }
            // 預設細邊框
            cs.setStrokingColor(0f, 0f, 0f);
            cs.setLineWidth(0.5f);
            cs.addRect(x, yTop - height, width, height);
            cs.stroke();
            if (style != null) {
                drawStyleBorders(cs, style, x, yTop, width, height);
            }
            // 文字
            if (layout != null) {
                drawText(cs, layout, style, x, yTop, width, height);
            }
        }

        /**
         * 按單元格樣式疊加四條邊框
         */
        private void drawStyleBorders(PDPageContentStream cs, CellStyle style, float x, float yTop, float width, float height)
                throws IOException {
            float yBottom = yTop - height;
            XSSFColor left = style instanceof org.apache.poi.xssf.usermodel.XSSFCellStyle
                    ? ((org.apache.poi.xssf.usermodel.XSSFCellStyle) style).getLeftBorderXSSFColor() : null;
            XSSFColor right = style instanceof org.apache.poi.xssf.usermodel.XSSFCellStyle
                    ? ((org.apache.poi.xssf.usermodel.XSSFCellStyle) style).getRightBorderXSSFColor() : null;
            XSSFColor topColor = style instanceof org.apache.poi.xssf.usermodel.XSSFCellStyle
                    ? ((org.apache.poi.xssf.usermodel.XSSFCellStyle) style).getTopBorderXSSFColor() : null;
            XSSFColor bottom = style instanceof org.apache.poi.xssf.usermodel.XSSFCellStyle
                    ? ((org.apache.poi.xssf.usermodel.XSSFCellStyle) style).getBottomBorderXSSFColor() : null;
            drawBorderLine(cs, style.getBorderLeft(), left, x, yTop, x, yBottom);
            drawBorderLine(cs, style.getBorderRight(), right, x + width, yTop, x + width, yBottom);
            drawBorderLine(cs, style.getBorderTop(), topColor, x, yTop, x + width, yTop);
            drawBorderLine(cs, style.getBorderBottom(), bottom, x, yBottom, x + width, yBottom);
        }

        /**
         * 畫一條邊框：線寬、虛線按 POI 的邊框樣式近似，沒有顏色時用黑色
         */
        private void drawBorderLine(PDPageContentStream cs, BorderStyle style, XSSFColor color, float x1, float y1,
                                    float x2, float y2) throws IOException {
            if (style == null || style == BorderStyle.NONE) {
                return;
            }
            int[] rgb = rgb(color);
            if (rgb == null) {
                rgb = new int[]{0, 0, 0};
            }
            cs.setStrokingColor(rgb[0] / 255f, rgb[1] / 255f, rgb[2] / 255f);
            float lineWidth;
            switch (style) {
                case HAIR:
                    lineWidth = 0.25f;
                    break;
                case MEDIUM:
                case MEDIUM_DASHED:
                case MEDIUM_DASH_DOT:
                case MEDIUM_DASH_DOT_DOT:
                case SLANTED_DASH_DOT:
                    lineWidth = 1f;
                    break;
                case THICK:
                case DOUBLE:
                    lineWidth = 1.5f;
                    break;
                default:
                    lineWidth = 0.5f;
                    break;
            }
            cs.setLineWidth(lineWidth);
            boolean dashed = style == BorderStyle.DASHED || style == BorderStyle.MEDIUM_DASHED || style == BorderStyle.DASH_DOT
                    || style == BorderStyle.MEDIUM_DASH_DOT || style == BorderStyle.DASH_DOT_DOT
                    || style == BorderStyle.MEDIUM_DASH_DOT_DOT || style == BorderStyle.SLANTED_DASH_DOT;
            boolean dotted = style == BorderStyle.DOTTED || style == BorderStyle.HAIR;
            if (dashed) {
                cs.setLineDashPattern(new float[]{3f, 2f}, 0);
            } else if (dotted) {
                cs.setLineDashPattern(new float[]{1f, 1f}, 0);
            }
            cs.moveTo(x1, y1);
            cs.lineTo(x2, y2);
            cs.stroke();
            if (dashed || dotted) {
                cs.setLineDashPattern(new float[]{}, 0);
            }
            cs.setStrokingColor(0f, 0f, 0f);
        }

        /**
         * 畫單元格文字：按垂直、水平對齊定位每一行，裁剪在單元格內；粗體用描邊模擬，斜體用傾斜矩陣，刪除線、下劃線單獨畫線
         */
        private void drawText(PDPageContentStream cs, CellLayout layout, CellStyle style, float x, float yTop, float width,
                              float height) throws IOException {
            if (layout.lines.size() == 1 && layout.lines.get(0).isEmpty()) {
                return;
            }
            org.apache.poi.ss.usermodel.Font poiFont = workbook.getFontAt(style.getFontIndex());
            float size = layout.fontSize;
            float lineHeight = size * LINE_HEIGHT_FACTOR;
            int[] color = poiFont instanceof org.apache.poi.xssf.usermodel.XSSFFont
                    ? rgb(((org.apache.poi.xssf.usermodel.XSSFFont) poiFont).getXSSFColor()) : null;
            if (color == null) {
                color = new int[]{0, 0, 0};
            }
            float textHeight = layout.lines.size() * lineHeight;
            float firstBaseline;
            VerticalAlignment vertical = style.getVerticalAlignment();
            if (vertical == VerticalAlignment.TOP) {
                firstBaseline = yTop - PADDING - size;
            } else if (vertical == VerticalAlignment.CENTER || vertical == VerticalAlignment.JUSTIFY
                    || vertical == VerticalAlignment.DISTRIBUTED) {
                firstBaseline = yTop - (height - textHeight) / 2 - size;
            } else {
                firstBaseline = yTop - height + PADDING + textHeight - size;
            }
            boolean numeric = layout.cell.getCellType() == CellType.NUMERIC
                    || (layout.cell.getCellType() == CellType.FORMULA && layout.cell.getCachedFormulaResultType() == CellType.NUMERIC)
                    || (layout.cell.getCellType() == CellType.FORMULA && !layout.lines.isEmpty() && isNumber(layout.lines.get(0)));
            HorizontalAlignment horizontal = style.getAlignment();
            cs.saveGraphicsState();
            cs.addRect(x, yTop - height, width, height);
            cs.clip();
            cs.setNonStrokingColor(color[0] / 255f, color[1] / 255f, color[2] / 255f);
            boolean bold = poiFont.getBold();
            boolean italic = poiFont.getItalic();
            for (int i = 0; i < layout.lines.size(); i++) {
                String line = layout.lines.get(i);
                if (line.isEmpty()) {
                    continue;
                }
                float lineWidth = measure(line, size);
                float tx;
                // GENERAL 表示單元格沒有指定水平對齊：AJ-Report 的 PDF 匯出在這種情況下是居中（它的樣式物件裡 ht 預設值是 0，即居中）
                if (horizontal == HorizontalAlignment.CENTER || horizontal == HorizontalAlignment.CENTER_SELECTION
                        || horizontal == HorizontalAlignment.GENERAL) {
                    tx = x + (width - lineWidth) / 2;
                } else if (horizontal == HorizontalAlignment.RIGHT) {
                    tx = x + width - PADDING - lineWidth;
                } else {
                    tx = x + PADDING;
                }
                float ty = firstBaseline - i * lineHeight;
                cs.beginText();
                cs.setFont(font.getFont(), size);
                if (bold) {
                    // 單一字型：用填充加描邊模擬粗體
                    cs.setRenderingMode(RenderingMode.FILL_STROKE);
                    cs.setStrokingColor(color[0] / 255f, color[1] / 255f, color[2] / 255f);
                    cs.setLineWidth(size * 0.03f);
                }
                cs.setTextMatrix(new Matrix(1, 0, italic ? 0.2f : 0, 1, tx, ty));
                cs.showText(line);
                cs.endText();
                if (bold) {
                    cs.setRenderingMode(RenderingMode.FILL);
                }
                if (poiFont.getStrikeout() || poiFont.getUnderline() != org.apache.poi.ss.usermodel.Font.U_NONE) {
                    cs.setStrokingColor(color[0] / 255f, color[1] / 255f, color[2] / 255f);
                    cs.setLineWidth(0.5f);
                    float ly = poiFont.getStrikeout() ? ty + size * 0.3f : ty - size * 0.12f;
                    cs.moveTo(tx, ly);
                    cs.lineTo(tx + lineWidth, ly);
                    cs.stroke();
                }
            }
            cs.restoreGraphicsState();
        }

        private static boolean isNumber(String text) {
            try {
                Double.parseDouble(text.replace(",", ""));
                return true;
            } catch (NumberFormatException ex) {
                return false;
            }
        }

        // ---------- 顏色 ----------

        /**
         * @return 純色填充的背景色 RGB；沒有填充返回 null
         */
        private static int[] fillColor(CellStyle style) {
            if (style.getFillPattern() != FillPatternType.SOLID_FOREGROUND) {
                return null;
            }
            Color color = style.getFillForegroundColorColor();
            return color instanceof XSSFColor ? rgb((XSSFColor) color) : null;
        }

        private static int[] rgb(XSSFColor color) {
            if (color == null) {
                return null;
            }
            byte[] rgb = color.getRGB();
            if (rgb == null || rgb.length < 3) {
                return null;
            }
            return new int[]{rgb[0] & 0xFF, rgb[1] & 0xFF, rgb[2] & 0xFF};
        }

        /**
         * 單元格位置的鍵：行號 * 16384 + 列號
         */
        private static long key(int row, int col) {
            return row * 16384L + col;
        }

    }

}
