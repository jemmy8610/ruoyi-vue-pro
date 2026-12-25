package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.hutool.core.util.StrUtil;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.common.usermodel.PictureType;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.util.Units;
import org.apache.poi.xssf.usermodel.*;
import org.apache.poi.xwpf.usermodel.*;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPoint2D;
import org.openxmlformats.schemas.drawingml.x2006.wordprocessingDrawing.CTAnchor;
import org.openxmlformats.schemas.drawingml.x2006.wordprocessingDrawing.CTEffectExtent;
import org.openxmlformats.schemas.drawingml.x2006.wordprocessingDrawing.CTInline;
import org.openxmlformats.schemas.drawingml.x2006.wordprocessingDrawing.STRelFromH;
import org.openxmlformats.schemas.drawingml.x2006.wordprocessingDrawing.STRelFromV;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.util.*;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_EXCEL_EXPORT_FAILED;

/**
 * 用 POI XWPF 把工作簿的第一個工作表寫成 Word（docx）裡可編輯的表格
 *
 * 芋道新增：AJ-Report 只匯出 xlsx、PDF；產品行為參考積木報表的「匯出 Word」（預覽頁對同一份報表選 Word，服務端生成 docx），獨立實現。
 * 工作簿同 PDF 由 {@link AjXlsExportUtil#buildDocxWorkbook} 按展開後的資料構建，樣式、公式結果、圖片都取自它
 *
 * 版面：
 * 1. 範圍同 PDF（見 {@link AjXlsPdfWriter}）：只寫第一個工作表，行數、列數取已用區域（各行物理列數的最大值），另含合併區域、插入的圖片覆蓋到的單元格；
 *    隱藏的行（Excel 報表按條件隱藏的行）不寫
 * 2. 紙張 A4，方向同 PDF：第一個工作表的頁面設定是橫向時（檢視設定選了橫向）為 A4 橫向；頁邊距 36 磅同 PDF；超出一頁時由 Word 分頁，一行不跨頁
 * 3. 列寬、行高取工作簿的，同匯出的 xlsx（由預覽的 columnlen、rowlen 換算，見 AjXlsExportUtil#setColumnAndRow），表格固定佈局：
 *    總寬超過可用寬度時各列按比例縮到一頁寬（同 xlsx 頁面設定的寬度縮放到一頁），不超過時保持原寬；
 *    行高是最小值，文字放不下時由 Word 撐高，不截斷
 * 4. 單元格：顯示文字同 PDF（公式取 POI 計算後的快取值，按值格式格式化）；字型、字號、顏色、粗體、斜體、下劃線、刪除線、富文字各段的字型，
 *    背景色、水平與垂直對齊、四邊邊框、合併（跨列、跨行）按工作簿樣式寫入；文字裡的換行（\r\n、\n、\r）寫成換行符；
 *    沒有指定水平對齊時數字靠右、布林值與錯誤值居中、其他靠左（同 Excel、預覽）
 * 5. 圖片：插入的圖片（讀取同 xlsx，見 AjXlsExportUtil#writeImages）放在錨點左上角所在的單元格里，浮於文字上方，格內偏移、大小按錨點換算，
 *    列寬縮放時同比縮放；裁剪比例保留
 *
 * 不支援（能力邊界，不與積木報表的 Word 匯出完全對齊）：
 * 1. 圖表不寫：xlsx 裡的原生圖表引用工作表的資料區域，Word 裡需要另建圖表與資料，沒有實現
 * 2. 只寫第一個工作表；文字旋轉、不換行文字溢位到相鄰空白單元格、條件格式、凍結不還原，Word 裡文字總按列寬換行
 * 3. 字型按名稱寫入，由開啟文件的 Word、WPS 取用；本機沒有該字型時由其替換
 *
 * @author 芋道原始碼
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AjXlsDocxWriter {

    /**
     * A4 紙張的寬，單位：twip（1/20 磅）；210 毫米
     */
    private static final int A4_WIDTH = 11906;
    /**
     * A4 紙張的高，單位：twip；297 毫米。橫向時與寬互換
     */
    private static final int A4_HEIGHT = 16838;
    /**
     * 頁邊距，單位：twip；36 磅，同 PDF
     */
    private static final int MARGIN = 720;
    /**
     * 單元格左、右內邊距，單位：twip；2 磅，同 PDF
     */
    private static final int CELL_PADDING = 40;
    /**
     * 每畫素的 twip 數：96 DPI 下 1 畫素 = 0.75 磅 = 15 twip
     */
    private static final int TWIPS_PER_PIXEL = 15;

    /**
     * 把工作簿的第一個工作表寫成 docx
     *
     * @param workbook 工作簿，只寫第一個工作表；公式按全部工作表計算後寫入快取值
     * @return docx 內容
     */
    public static byte[] write(XSSFWorkbook workbook) {
        // 公式先按展開後的資料計算，寫出時只讀快取值，同 PDF
        AjXlsExportUtil.evaluateFormulas(workbook);
        try (XWPFDocument document = new XWPFDocument()) {
            new Renderer(workbook, document).render();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw exception(AJ_EXCEL_EXPORT_FAILED, ex.getMessage());
        }
    }

    /**
     * 一次寫出的狀態：已用區域、可見的行列、列寬、合併區域
     */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class Renderer {

        /**
         * 工作簿
         */
        private final XSSFWorkbook workbook;
        /**
         * Word 文件
         */
        private final XWPFDocument document;
        /**
         * 單元格顯示文字的格式化器，同 PDF
         */
        private final DataFormatter formatter = AjXlsExportUtil.newFormulaResultFormatter();

        /**
         * 寫出的工作表：第一個工作表
         */
        private XSSFSheet sheet;
        /**
         * 可見的行號，升序；隱藏的行不寫
         */
        private final List<Integer> rows = new ArrayList<>();
        /**
         * 可見的列號，升序；隱藏的列不寫
         */
        private final List<Integer> columns = new ArrayList<>();
        /**
         * 各可見列的寬度，單位：twip，已按頁寬縮放；下標同 {@link #columns}
         */
        private int[] columnTwips;
        /**
         * 列寬的縮放比例：總寬超過可用寬度時小於 1
         */
        private double scale = 1;
        /**
         * 單元格位置 -> 所在的合併區域
         */
        private final Map<Long, CellRangeAddress> regions = new HashMap<>();
        /**
         * 單元格位置 -> 寫出的 Word 單元格；被合併覆蓋的位置指向合併後的單元格。放圖片用，沒有圖片時不記
         */
        private final Map<Long, XWPFTableCell> tableCells = new HashMap<>();
        /**
         * 第一個工作表插入的圖片（不含圖表）
         */
        private List<XSSFPicture> pictures = Collections.emptyList();

        /**
         * 寫第一個工作表：計算已用區域與列寬，逐行寫表格、放圖片，最後設定紙張
         */
        private void render() {
            // 1. 已用區域；空表輸出一張空白 A4
            sheet = workbook.getNumberOfSheets() > 0 ? workbook.getSheetAt(0) : null;
            boolean landscape = sheet != null && sheet.getPrintSetup().getLandscape();
            int pageWidth = landscape ? A4_HEIGHT : A4_WIDTH;
            computeUsedRange();
            if (rows.isEmpty() || columns.isEmpty()) {
                document.createParagraph();
                setPage(landscape);
                return;
            }
            // 2. 列寬：超過可用寬度時按比例縮到一頁寬
            computeColumnWidths(pageWidth - 2 * MARGIN);
            // 3. 表格、圖片
            writeTable();
            writePictures();
            // 4. 紙張：放在正文之後，sectPr 是 body 的最後一個元素
            setPage(landscape);
        }

        // ---------- 版面計算 ----------

        /**
         * 計算已用區域與其中可見的行列：行數、列數取各行物理列數的最大值（同 PDF），另含合併區域與圖片覆蓋到的單元格；隱藏的行不寫
         */
        private void computeUsedRange() {
            if (sheet == null) {
                return;
            }
            // 1. 單元格
            int rowCount = 0;
            int colCount = 0;
            for (Row row : sheet) {
                rowCount = Math.max(rowCount, row.getRowNum() + 1);
                if (row.getLastCellNum() > 0) {
                    colCount = Math.max(colCount, row.getLastCellNum());
                }
            }
            // 2. 合併區域
            for (CellRangeAddress region : sheet.getMergedRegions()) {
                rowCount = Math.max(rowCount, region.getLastRow() + 1);
                colCount = Math.max(colCount, region.getLastColumn() + 1);
                for (int r = region.getFirstRow(); r <= region.getLastRow(); r++) {
                    for (int c = region.getFirstColumn(); c <= region.getLastColumn(); c++) {
                        regions.put(key(r, c), region);
                    }
                }
            }
            // 3. 圖片：右下角落在格子起點（偏移為 0）時不佔那一格
            pictures = listPictures();
            for (XSSFPicture picture : pictures) {
                XSSFClientAnchor anchor = picture.getClientAnchor();
                rowCount = Math.max(rowCount, anchor.getDy2() > 0 ? anchor.getRow2() + 1 : anchor.getRow2());
                colCount = Math.max(colCount, anchor.getDx2() > 0 ? anchor.getCol2() + 1 : anchor.getCol2());
            }
            // 4. 可見的行列
            for (int r = 0; r < rowCount; r++) {
                Row row = sheet.getRow(r);
                if (row == null || !row.getZeroHeight()) {
                    rows.add(r);
                }
            }
            for (int c = 0; c < colCount; c++) {
                if (!sheet.isColumnHidden(c)) {
                    columns.add(c);
                }
            }
        }

        /**
         * 各可見列的寬度：取工作簿的列寬（畫素），總寬超過可用寬度時按比例縮小
         */
        private void computeColumnWidths(int usableWidth) {
            columnTwips = new int[columns.size()];
            long total = 0;
            for (int i = 0; i < columns.size(); i++) {
                columnTwips[i] = Math.max(1, Math.round(sheet.getColumnWidthInPixels(columns.get(i)) * TWIPS_PER_PIXEL));
                total += columnTwips[i];
            }
            if (total > usableWidth) {
                scale = (double) usableWidth / total;
                for (int i = 0; i < columnTwips.length; i++) {
                    columnTwips[i] = Math.max(1, (int) Math.floor(columnTwips[i] * scale));
                }
            }
        }

        // ---------- 表格 ----------

        /**
         * 寫表格：固定列寬、無預設邊框（同 Excel 列印不畫網格線），逐行寫可見的單元格
         */
        private void writeTable() {
            // 1. 表格屬性：總寬、固定佈局、去掉預設邊框、單元格內邊距
            XWPFTable table = document.createTable();
            table.removeRow(0);
            table.removeBorders();
            table.setCellMargins(0, CELL_PADDING, 0, CELL_PADDING);
            CTTblPr tblPr = table.getCTTbl().getTblPr();
            CTTblWidth tblWidth = tblPr.isSetTblW() ? tblPr.getTblW() : tblPr.addNewTblW();
            tblWidth.setType(STTblWidth.DXA);
            tblWidth.setW(BigInteger.valueOf(Arrays.stream(columnTwips).asLongStream().sum()));
            (tblPr.isSetTblLayout() ? tblPr.getTblLayout() : tblPr.addNewTblLayout()).setType(STTblLayoutType.FIXED);
            // 2. 列寬
            CTTblGrid grid = table.getCTTbl().getTblGrid() != null ? table.getCTTbl().getTblGrid() : table.getCTTbl().addNewTblGrid();
            while (grid.sizeOfGridColArray() > 0) {
                grid.removeGridCol(0);
            }
            for (int width : columnTwips) {
                grid.addNewGridCol().setW(BigInteger.valueOf(width));
            }
            // 3. 逐行寫
            for (int i = 0; i < rows.size(); i++) {
                writeRow(table.insertNewTableRow(i), rows.get(i));
            }
        }

        /**
         * 寫一行：行高為最小值、不跨頁；合併區域只在左上角寫一個跨列單元格，下面的行寫跨行的續格
         */
        private void writeRow(XWPFTableRow tableRow, int r) {
            Row row = sheet.getRow(r);
            float points = row != null ? row.getHeightInPoints() : sheet.getDefaultRowHeightInPoints();
            tableRow.setHeight(Math.max(1, Math.round(points * 20)));
            tableRow.setHeightRule(TableRowHeightRule.AT_LEAST);
            tableRow.setCantSplitRow(true);
            for (int i = 0; i < columns.size(); i++) {
                int c = columns.get(i);
                CellRangeAddress region = regions.get(key(r, c));
                // 1. 被合併覆蓋、不在左邊第一列的格子由跨列單元格佔位
                if (region != null && c != firstVisible(columns, region.getFirstColumn(), region.getLastColumn())) {
                    continue;
                }
                // 2. 跨列數、寬度
                int span = 1;
                int width = columnTwips[i];
                while (region != null && i + span < columns.size() && columns.get(i + span) <= region.getLastColumn()) {
                    width += columnTwips[i + span];
                    span++;
                }
                // 3. 寫單元格：合併區域的內容、背景取左上角，跨行時下面的行是續格
                boolean restart = region == null || r == firstVisible(rows, region.getFirstRow(), region.getLastRow());
                Cell source = region == null ? cell(r, c) : cell(region.getFirstRow(), region.getFirstColumn());
                int lastColumn = columns.get(i + span - 1);
                XWPFTableCell tableCell = tableRow.createCell();
                writeCellProperties(tableCell, region, restart, span, width, source, r, c, lastColumn);
                if (restart && source != null) {
                    writeText(tableCell.getParagraphs().get(0), source);
                }
                for (int k = 0; k < span && !pictures.isEmpty(); k++) {
                    tableCells.put(key(r, columns.get(i + k)), tableCell);
                }
            }
        }

        /**
         * 單元格屬性：寬度、跨列、跨行、背景、垂直對齊、四邊邊框
         *
         * @param source     提供內容、背景、對齊的單元格（合併區域的左上角）；可為 null
         * @param r          所在行
         * @param c          左邊第一列，左、上、下邊框取它的樣式
         * @param lastColumn 右邊最後一列，右邊框取它的樣式
         */
        private void writeCellProperties(XWPFTableCell tableCell, CellRangeAddress region, boolean restart, int span, int width,
                                         Cell source, int r, int c, int lastColumn) {
            // 1. 寬度：跨列時是各列之和，固定佈局下 Word 按它排版
            CTTcPr tcPr = tableCell.getCTTc().isSetTcPr() ? tableCell.getCTTc().getTcPr() : tableCell.getCTTc().addNewTcPr();
            CTTblWidth tcWidth = tcPr.addNewTcW();
            tcWidth.setType(STTblWidth.DXA);
            tcWidth.setW(BigInteger.valueOf(width));
            // 2. 合併：跨列用 gridSpan；跨行用 vMerge，區域第一個可見行 restart，下面的行 continue
            if (span > 1) {
                tcPr.addNewGridSpan().setVal(BigInteger.valueOf(span));
            }
            if (region != null && region.getFirstRow() != region.getLastRow()) {
                tcPr.addNewVMerge().setVal(restart ? STMerge.RESTART : STMerge.CONTINUE);
            }
            // 3. 背景、垂直對齊：取合併區域左上角的樣式
            CellStyle sourceStyle = source != null ? source.getCellStyle() : null;
            if (sourceStyle != null) {
                String fill = fillColor(sourceStyle);
                if (fill != null) {
                    tableCell.setColor(fill);
                }
                tableCell.setVerticalAlignment(verticalAlignment(sourceStyle.getVerticalAlignment()));
            }
            // 4. 邊框：左、上、下取左邊第一格，右取右邊最後一格；兩格都沒有時不寫，表格本身已去掉預設邊框
            XSSFCellStyle style = styleAt(r, c);
            XSSFCellStyle rightStyle = lastColumn == c ? style : styleAt(r, lastColumn);
            if (style == null && rightStyle == null) {
                return;
            }
            CTTcBorders borders = tcPr.addNewTcBorders();
            if (style != null) {
                setBorder(borders.addNewTop(), style.getBorderTop(), style.getTopBorderXSSFColor());
                setBorder(borders.addNewLeft(), style.getBorderLeft(), style.getLeftBorderXSSFColor());
                setBorder(borders.addNewBottom(), style.getBorderBottom(), style.getBottomBorderXSSFColor());
            }
            if (rightStyle != null) {
                setBorder(borders.addNewRight(), rightStyle.getBorderRight(), rightStyle.getRightBorderXSSFColor());
            }
        }

        /**
         * 寫單元格文字：普通文字整段用單元格字型；富文字各段用自己的字型，沒有字型的段用單元格字型
         */
        private void writeText(XWPFParagraph paragraph, Cell cell) {
            // 1. 段落：對齊，段前段後不留空
            paragraph.setAlignment(horizontalAlignment(cell));
            paragraph.setSpacingBefore(0);
            paragraph.setSpacingAfter(0);
            XSSFFont cellFont = ((XSSFCellStyle) cell.getCellStyle()).getFont();
            // 2. 富文字：按格式段寫
            if (cell.getCellType() == CellType.STRING && cell.getRichStringCellValue() instanceof XSSFRichTextString) {
                XSSFRichTextString rich = (XSSFRichTextString) cell.getRichStringCellValue();
                String text = rich.getString();
                if (rich.numFormattingRuns() > 0 && text != null) {
                    int first = rich.getIndexOfFormattingRun(0);
                    if (first > 0) {
                        writeRuns(paragraph, text.substring(0, first), cellFont);
                    }
                    for (int i = 0; i < rich.numFormattingRuns(); i++) {
                        int start = rich.getIndexOfFormattingRun(i);
                        int end = Math.min(text.length(), start + rich.getLengthOfFormattingRun(i));
                        XSSFFont font = rich.getFontOfFormattingRun(i);
                        writeRuns(paragraph, text.substring(start, end), font != null ? font : cellFont);
                    }
                    return;
                }
            }
            // 3. 普通文字：顯示文字同 PDF
            writeRuns(paragraph, displayText(cell), cellFont);
        }

        /**
         * 按換行拆成多段寫入，段間寫換行符：同一段落裡用軟換行（w:br），不拆成多個段落，單元格行高與對齊保持一致
         */
        private void writeRuns(XWPFParagraph paragraph, String text, XSSFFont font) {
            if (StrUtil.isEmpty(text)) {
                return;
            }
            // limit 為 -1：保留末尾的空行，"a\n" 寫成 a 加一個換行
            String[] lines = sanitize(text).split("\n", -1);
            for (int i = 0; i < lines.length; i++) {
                // 空行也建 run 並帶字型：換行符的高度按這一行的字號算
                XWPFRun run = paragraph.createRun();
                applyFont(run, font);
                if (!lines[i].isEmpty()) {
                    run.setText(lines[i]);
                }
                if (i < lines.length - 1) {
                    run.addBreak();
                }
            }
        }

        /**
         * 字型：名稱（中文字型名同時寫入東亞字型，西文字型名只寫西文字型，中文由 Word 用預設東亞字型顯示）、字號、顏色、粗體、斜體、刪除線、下劃線
         */
        private void applyFont(XWPFRun run, XSSFFont font) {
            if (font == null) {
                return;
            }
            // 1. 字型名：純 ASCII 的視為西文字型，只寫 ascii、hAnsi、cs；否則 setFontFamily 一併寫入東亞字型
            String name = font.getFontName();
            if (StrUtil.isNotBlank(name)) {
                if (name.chars().allMatch(ch -> ch < 128)) {
                    run.setFontFamily(name, XWPFRun.FontCharRange.ascii);
                    run.setFontFamily(name, XWPFRun.FontCharRange.hAnsi);
                    run.setFontFamily(name, XWPFRun.FontCharRange.cs);
                } else {
                    run.setFontFamily(name);
                }
            }
            // 2. 字號：POI 的字高單位是 1/20 磅
            if (font.getFontHeight() > 0) {
                run.setFontSize(font.getFontHeight() / 20d);
            }
            // 3. 顏色、粗體、斜體、刪除線：只寫「有」的，沒有時沿用 Word 預設
            String color = hex(font.getXSSFColor());
            if (color != null) {
                run.setColor(color);
            }
            if (font.getBold()) {
                run.setBold(true);
            }
            if (font.getItalic()) {
                run.setItalic(true);
            }
            if (font.getStrikeout()) {
                run.setStrikeThrough(true);
            }
            // 4. 下劃線：雙線（含會計用雙線）寫雙線，其他各種下劃線都寫單線
            byte underline = font.getUnderline();
            if (underline == org.apache.poi.ss.usermodel.Font.U_DOUBLE || underline == org.apache.poi.ss.usermodel.Font.U_DOUBLE_ACCOUNTING) {
                run.setUnderline(UnderlinePatterns.DOUBLE);
            } else if (underline != org.apache.poi.ss.usermodel.Font.U_NONE) {
                run.setUnderline(UnderlinePatterns.SINGLE);
            }
        }

        /**
         * @return 單元格的顯示文字，公式取已計算的快取值，同 PDF
         */
        private String displayText(Cell cell) {
            try {
                return formatter.formatCellValue(cell);
            } catch (RuntimeException ex) {
                return cell.toString();
            }
        }

        // ---------- 圖片 ----------

        /**
         * @return 工作表插入的圖片，不含圖表
         */
        private List<XSSFPicture> listPictures() {
            XSSFDrawing drawing = sheet.getDrawingPatriarch();
            if (drawing == null) {
                return Collections.emptyList();
            }
            List<XSSFPicture> result = new ArrayList<>();
            for (XSSFShape shape : drawing.getShapes()) {
                if (shape instanceof XSSFPicture && ((XSSFPicture) shape).getClientAnchor() != null) {
                    result.add((XSSFPicture) shape);
                }
            }
            return result;
        }

        /**
         * 放圖片：單張失敗時跳過並記日誌，不中斷匯出
         */
        private void writePictures() {
            int index = 0;
            for (XSSFPicture picture : pictures) {
                index++;
                try {
                    writePicture(picture, index);
                } catch (IOException | InvalidFormatException | RuntimeException ex) {
                    log.warn("[writePictures][工作表({}) 第 {} 張圖片寫入 Word 失敗，已跳過：{}]", sheet.getSheetName(), index, ex.getMessage());
                }
            }
        }

        /**
         * 放一張圖片：浮在錨點左上角所在的單元格里，格內偏移、大小按錨點在列寬、行高上換算，列寬縮放時同比縮放
         */
        private void writePicture(XSSFPicture picture, int index) throws IOException, InvalidFormatException {
            // 1. 圖片格式：只有 PNG、JPEG、GIF，同 xlsx
            XSSFPictureData data = picture.getPictureData();
            PictureType type = data == null ? null : pictureType(data.getPictureType());
            if (type == null) {
                return;
            }
            // 2. 大小：按錨點在列寬、行高上量出，單位 EMU
            XSSFClientAnchor anchor = picture.getClientAnchor();
            long width = columnsEmu(anchor.getCol1(), anchor.getCol2()) - anchor.getDx1() + anchor.getDx2();
            long height = rowsEmu(anchor.getRow1(), anchor.getRow2()) - anchor.getDy1() + anchor.getDy2();
            if (width <= 0 || height <= 0) {
                return;
            }
            // 3. 所在單元格：左上角在隱藏行時順延到下一個可見行；在合併區域裡時放在合併後的單元格，偏移加上區域內前面的行列
            int row = anchor.getRow1();
            long dy = anchor.getDy1();
            while (row < sheet.getLastRowNum() + 1 && isHidden(row)) {
                row++;
                dy = 0;
            }
            int col = anchor.getCol1();
            long dx = anchor.getDx1();
            CellRangeAddress region = regions.get(key(row, col));
            if (region != null) {
                int firstRow = firstVisible(rows, region.getFirstRow(), region.getLastRow());
                dx += columnsEmu(region.getFirstColumn(), col);
                dy += rowsEmu(firstRow, row);
                row = firstRow;
                col = firstVisible(columns, region.getFirstColumn(), region.getLastColumn());
            }
            XWPFTableCell tableCell = tableCells.get(key(row, col));
            if (tableCell == null) {
                return;
            }
            // 4. 插入圖片，再改成浮動：相對單元格定位、不環繞文字
            XWPFRun run = tableCell.getParagraphs().get(0).createRun();
            XWPFPicture docxPicture = run.addPicture(new ByteArrayInputStream(data.getData()), type, "image" + index,
                    (int) Math.round(width * scale), (int) Math.round(height * scale));
            if (picture.getCTPicture().getBlipFill() != null && picture.getCTPicture().getBlipFill().isSetSrcRect()) {
                docxPicture.getCTPicture().getBlipFill().setSrcRect(picture.getCTPicture().getBlipFill().getSrcRect());
            }
            toFloating(run, Math.round(dx * scale), dy, index);
        }

        /**
         * 把 run 裡的嵌入圖片改成浮動圖片：相對單元格（layoutInCell）定位，浮於文字上方
         *
         * @param x 相對單元格左邊的偏移，單位 EMU
         * @param y 相對單元格首段頂部的偏移，單位 EMU
         */
        private void toFloating(XWPFRun run, long x, long y, int index) {
            // 1. addPicture 生成的是嵌入（wp:inline）圖片，在同一個 drawing 裡新建浮動錨點（wp:anchor）
            CTDrawing drawing = run.getCTR().getDrawingArray(0);
            CTInline inline = drawing.getInlineArray(0);
            CTAnchor anchor = drawing.addNewAnchor();
            // 2. 錨點屬性：與文字無間距，層疊順序按圖片序號，浮於文字上方，隨單元格定位，允許圖片互相重疊
            anchor.setDistT(0);
            anchor.setDistB(0);
            anchor.setDistL(0);
            anchor.setDistR(0);
            anchor.setSimplePos2(false);
            anchor.setRelativeHeight(index);
            anchor.setBehindDoc(false);
            anchor.setLocked(false);
            anchor.setLayoutInCell(true);
            anchor.setAllowOverlap(true);
            // 3. 位置：simplePos 是 schema 必填項、不啟用；水平相對單元格（layoutInCell 下 column 即單元格），垂直相對所在段落
            CTPoint2D simplePos = anchor.addNewSimplePos();
            simplePos.setX(0L);
            simplePos.setY(0L);
            anchor.addNewPositionH().setRelativeFrom(STRelFromH.COLUMN);
            anchor.getPositionH().setPosOffset((int) x);
            anchor.addNewPositionV().setRelativeFrom(STRelFromV.PARAGRAPH);
            anchor.getPositionV().setPosOffset((int) y);
            // 4. 大小、圖形取自嵌入圖片；不環繞文字（wrapNone），最後刪掉嵌入圖片
            anchor.setExtent(inline.getExtent());
            CTEffectExtent effectExtent = anchor.addNewEffectExtent();
            effectExtent.setL(0L);
            effectExtent.setT(0L);
            effectExtent.setR(0L);
            effectExtent.setB(0L);
            anchor.addNewWrapNone();
            anchor.setDocPr(inline.getDocPr());
            anchor.getDocPr().setId(index); // 文件內唯一，不沿用 addPicture 的 0
            anchor.addNewCNvGraphicFramePr();
            anchor.setGraphic(inline.getGraphic());
            drawing.removeInline(0);
        }

        /**
         * @return [from, to) 列的總寬，單位 EMU；隱藏的列不計
         */
        private long columnsEmu(int from, int to) {
            long total = 0;
            for (int c = from; c < to; c++) {
                if (!sheet.isColumnHidden(c)) {
                    total += Math.round(sheet.getColumnWidthInPixels(c) * Units.EMU_PER_PIXEL);
                }
            }
            return total;
        }

        /**
         * @return [from, to) 行的總高，單位 EMU；隱藏的行不計
         */
        private long rowsEmu(int from, int to) {
            long total = 0;
            for (int r = from; r < to; r++) {
                if (isHidden(r)) {
                    continue;
                }
                Row row = sheet.getRow(r);
                float points = row != null ? row.getHeightInPoints() : sheet.getDefaultRowHeightInPoints();
                total += Math.round(points * Units.EMU_PER_POINT);
            }
            return total;
        }

        // ---------- 紙張 ----------

        /**
         * 紙張 A4、方向同 PDF，頁邊距同 PDF
         */
        private void setPage(boolean landscape) {
            // 1. 紙張：橫向時寬高互換，並標記 orient，否則 Word 仍按縱向顯示頁面方向
            CTBody body = document.getDocument().getBody();
            CTSectPr sectPr = body.isSetSectPr() ? body.getSectPr() : body.addNewSectPr();
            CTPageSz pageSize = sectPr.isSetPgSz() ? sectPr.getPgSz() : sectPr.addNewPgSz();
            pageSize.setW(BigInteger.valueOf(landscape ? A4_HEIGHT : A4_WIDTH));
            pageSize.setH(BigInteger.valueOf(landscape ? A4_WIDTH : A4_HEIGHT));
            if (landscape) {
                pageSize.setOrient(STPageOrientation.LANDSCAPE);
            }
            // 2. 頁邊距：四邊同 PDF；頁首頁尾距取一半，裝訂線為 0
            CTPageMar margin = sectPr.isSetPgMar() ? sectPr.getPgMar() : sectPr.addNewPgMar();
            margin.setTop(BigInteger.valueOf(MARGIN));
            margin.setBottom(BigInteger.valueOf(MARGIN));
            margin.setLeft(BigInteger.valueOf(MARGIN));
            margin.setRight(BigInteger.valueOf(MARGIN));
            margin.setHeader(BigInteger.valueOf(MARGIN / 2));
            margin.setFooter(BigInteger.valueOf(MARGIN / 2));
            margin.setGutter(BigInteger.ZERO);
        }

        // ---------- 工具 ----------

        private Cell cell(int r, int c) {
            Row row = sheet.getRow(r);
            return row == null ? null : row.getCell(c);
        }

        private XSSFCellStyle styleAt(int r, int c) {
            Cell cell = cell(r, c);
            return cell == null ? null : (XSSFCellStyle) cell.getCellStyle();
        }

        private boolean isHidden(int r) {
            Row row = sheet.getRow(r);
            return row != null && row.getZeroHeight();
        }

        /**
         * 去掉 XML 不允許的控制字元；\r\n、單獨的 \r 都按 \n 換行，製表符換成空格，同 PDF
         */
        private static String sanitize(String text) {
            StringBuilder sb = new StringBuilder(text.length());
            text.replace("\r\n", "\n").replace('\r', '\n').codePoints().forEach(cp -> {
                if (cp == '\n') {
                    sb.append('\n');
                } else if (cp == '\t') {
                    sb.append(' ');
                } else if (!Character.isISOControl(cp) && cp != 0xFFFE && cp != 0xFFFF) {
                    sb.appendCodePoint(cp);
                }
            });
            return sb.toString();
        }

        /**
         * 水平對齊：沒有指定（GENERAL）時數字靠右、布林值與錯誤值居中、其他靠左，同 Excel
         */
        private static ParagraphAlignment horizontalAlignment(Cell cell) {
            switch (cell.getCellStyle().getAlignment()) {
                case LEFT:
                case FILL:
                    return ParagraphAlignment.LEFT;
                case CENTER:
                case CENTER_SELECTION:
                    return ParagraphAlignment.CENTER;
                case RIGHT:
                    return ParagraphAlignment.RIGHT;
                case JUSTIFY:
                    return ParagraphAlignment.BOTH;
                case DISTRIBUTED:
                    return ParagraphAlignment.DISTRIBUTE;
                default:
                    break;
            }
            CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
            if (type == CellType.NUMERIC) {
                return ParagraphAlignment.RIGHT;
            }
            return type == CellType.BOOLEAN || type == CellType.ERROR ? ParagraphAlignment.CENTER : ParagraphAlignment.LEFT;
        }

        /**
         * 垂直對齊：靠上、靠下照寫；居中、兩端、分散及未指定都按居中，Word 單元格沒有對應的兩端、分散對齊
         */
        private static XWPFTableCell.XWPFVertAlign verticalAlignment(VerticalAlignment alignment) {
            if (alignment == VerticalAlignment.TOP) {
                return XWPFTableCell.XWPFVertAlign.TOP;
            }
            if (alignment == VerticalAlignment.BOTTOM) {
                return XWPFTableCell.XWPFVertAlign.BOTTOM;
            }
            return XWPFTableCell.XWPFVertAlign.CENTER;
        }

        /**
         * 一條邊框：線型、粗細按 POI 的邊框樣式近似（粗細單位 1/8 磅），沒有顏色時用黑色；沒有邊框時寫 nil，不繼承表格邊框
         */
        private static void setBorder(CTBorder border, BorderStyle style, XSSFColor color) {
            if (style == null || style == BorderStyle.NONE) {
                border.setVal(STBorder.NIL);
                return;
            }
            STBorder.Enum val;
            int size;
            switch (style) {
                case HAIR:
                    val = STBorder.DOTTED;
                    size = 2;
                    break;
                case DOTTED:
                    val = STBorder.DOTTED;
                    size = 4;
                    break;
                case DASHED:
                    val = STBorder.DASHED;
                    size = 4;
                    break;
                case DASH_DOT:
                    val = STBorder.DOT_DASH;
                    size = 4;
                    break;
                case DASH_DOT_DOT:
                    val = STBorder.DOT_DOT_DASH;
                    size = 4;
                    break;
                case MEDIUM:
                    val = STBorder.SINGLE;
                    size = 12;
                    break;
                case MEDIUM_DASHED:
                    val = STBorder.DASHED;
                    size = 12;
                    break;
                case MEDIUM_DASH_DOT:
                case SLANTED_DASH_DOT:
                    val = STBorder.DOT_DASH;
                    size = 12;
                    break;
                case MEDIUM_DASH_DOT_DOT:
                    val = STBorder.DOT_DOT_DASH;
                    size = 12;
                    break;
                case THICK:
                    val = STBorder.SINGLE;
                    size = 18;
                    break;
                case DOUBLE:
                    val = STBorder.DOUBLE;
                    size = 4;
                    break;
                default:
                    val = STBorder.SINGLE;
                    size = 4;
                    break;
            }
            border.setVal(val);
            border.setSz(BigInteger.valueOf(size));
            border.setSpace(BigInteger.ZERO);
            String hex = hex(color);
            border.setColor(hex != null ? hex : "000000");
        }

        /**
         * @return 純色填充的背景色；沒有填充返回 null
         */
        private static String fillColor(CellStyle style) {
            if (style.getFillPattern() != FillPatternType.SOLID_FOREGROUND) {
                return null;
            }
            Color color = style.getFillForegroundColorColor();
            return color instanceof XSSFColor ? hex((XSSFColor) color) : null;
        }

        /**
         * @return 顏色的 RRGGBB；沒有 RGB 時返回 null
         */
        private static String hex(XSSFColor color) {
            byte[] rgb = color == null ? null : color.getRGB();
            if (rgb == null || rgb.length < 3) {
                return null;
            }
            return String.format("%02X%02X%02X", rgb[0] & 0xFF, rgb[1] & 0xFF, rgb[2] & 0xFF);
        }

        /**
         * 工作簿圖片型別 → Word 圖片型別
         *
         * @return 只認 PNG、JPEG、GIF（同 xlsx 寫入的圖片）；其他返回 null，呼叫方跳過該圖片
         */
        private static PictureType pictureType(int type) {
            switch (type) {
                case Workbook.PICTURE_TYPE_PNG:
                    return PictureType.PNG;
                case Workbook.PICTURE_TYPE_JPEG:
                    return PictureType.JPEG;
                case XSSFWorkbook.PICTURE_TYPE_GIF:
                    return PictureType.GIF;
                default:
                    return null;
            }
        }

        /**
         * @return [from, to] 裡第一個可見的行號或列號；都不可見時返回 from
         */
        private static int firstVisible(List<Integer> visible, int from, int to) {
            int position = Collections.binarySearch(visible, from);
            position = position >= 0 ? position : -position - 1;
            return position < visible.size() && visible.get(position) <= to ? visible.get(position) : from;
        }

        /**
         * 單元格位置的鍵：行號 * 16384 + 列號
         */
        private static long key(int row, int col) {
            return row * 16384L + col;
        }

    }

}
