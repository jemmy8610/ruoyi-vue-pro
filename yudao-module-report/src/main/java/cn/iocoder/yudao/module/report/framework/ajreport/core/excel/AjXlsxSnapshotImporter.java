package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.iocoder.yudao.framework.common.enums.ContentTypeEnum;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.PaneInformation;
import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.util.Units;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFPicture;
import org.apache.poi.xssf.usermodel.XSSFPictureData;
import org.apache.poi.xssf.usermodel.XSSFRichTextString;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFShape;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import org.openxmlformats.schemas.drawingml.x2006.main.CTBlipFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTRelativeRect;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjUniverSnapshotUtil.*;

/**
 * 匯入 xlsx：用 POI 讀取檔案，直接寫成 Univer 工作簿快照（上游跟進 AF.24）。只做轉換，不落庫；
 * 不依賴 Univer 需另行部署轉換服務的官方匯入
 *
 * 讀取的內容：
 * 1. 工作表：名稱、隱藏、凍結窗格
 * 2. 單元格：數值、文字、邏輯、錯誤、公式（帶檔案裡快取的結果）、富文字（各段字型）
 * 3. 樣式：字型（名稱、字號、粗體、斜體、刪除線、下劃線、顏色）、純色背景、水平與垂直對齊、自動換行、旋轉、數字格式、四條邊框
 * 4. 合併區域、行高、列寬、隱藏的行列
 * 5. 插入的圖片（PNG、JPEG、GIF），嵌入為 data 地址，位置按錨點換算成畫素
 *
 * 換算口徑：
 * 1. 行高、列寬取本模組匯出時的反方向（匯出把畫素值直接當磅值寫行高、乘 32 寫列寬，見 AjXlsExportUtil#setColumnAndRow），
 *    本模組匯出的檔案再匯入後行高列寬不變；只讀取檔案裡顯式設定的行高、列寬，其餘用預設值
 * 2. 邊框線型按含義換成 Univer 的編號（細線、虛線、粗線等一一對應）
 * 3. 垂直對齊：Excel 與 Univer 的預設都是靠下，靠下不寫；居中、靠上寫出。換行總是寫出（自動換行或溢位）：
 *    匯出對沒有設定換行、文字裡帶換行符的單元格會自動換行，不寫出的話原本不換行的單元格再匯出就變了
 * 4. 圖片：起點按錨點在所在格里的比例換算，大小按檔案裡的列寬行高累計，都是匯出時的反方向（AjXlsExportUtil#writeImage）
 *
 * 不讀取：圖表、條件格式、資料驗證、批註、超連結、篩選、分組、頁面設定；帶圖案、漸變的背景只取前景色
 *
 * @author 芋道原始碼
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AjXlsxSnapshotImporter {

    /**
     * 1904 日期系統與 1900 日期系統的序列值相差的天數
     */
    private static final int DATE_1904_OFFSET_DAYS = 1462;
    /**
     * 數字格式裡累計時長的格式符：方括號裡的時、分、秒
     */
    private static final Pattern ELAPSED_TIME = Pattern.compile("\\[(h+|m+|s+)\\]");

    /**
     * POI 的邊框線型 → Univer 的線型編號；不在表裡的（NONE）不寫邊框
     */
    private static final Map<BorderStyle, Integer> BORDER_STYLES = new HashMap<>();

    static {
        BORDER_STYLES.put(BorderStyle.THIN, 1);
        BORDER_STYLES.put(BorderStyle.HAIR, 2);
        BORDER_STYLES.put(BorderStyle.DOTTED, 3);
        BORDER_STYLES.put(BorderStyle.DASHED, 4);
        BORDER_STYLES.put(BorderStyle.DASH_DOT, 5);
        BORDER_STYLES.put(BorderStyle.DASH_DOT_DOT, 6);
        BORDER_STYLES.put(BorderStyle.DOUBLE, 7);
        BORDER_STYLES.put(BorderStyle.MEDIUM, 8);
        BORDER_STYLES.put(BorderStyle.MEDIUM_DASHED, 9);
        BORDER_STYLES.put(BorderStyle.MEDIUM_DASH_DOT, 10);
        BORDER_STYLES.put(BorderStyle.MEDIUM_DASH_DOT_DOT, 11);
        BORDER_STYLES.put(BorderStyle.SLANTED_DASH_DOT, 12);
        BORDER_STYLES.put(BorderStyle.THICK, 13);
    }

    /**
     * xlsx 檔案內容讀成快照
     *
     * @param content xlsx 檔案內容
     * @return 快照，帶格式版本標記
     * @throws IOException 不是有效的 xlsx 檔案
     */
    public static JSONObject importXlsx(byte[] content) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            return read(workbook);
        }
    }

    /**
     * 工作簿讀成快照：工作表編號按順序生成 sheet-1、sheet-2…，樣式表、圖片在各工作表間共用；
     * 檔案裡沒有工作表時補一個空白的 Sheet1，保證快照能透過 {@link AjUniverSnapshotUtil#validate} 驗證
     *
     * @param workbook 已開啟的工作簿，由呼叫方關閉
     * @return 快照，帶格式版本標記
     */
    static JSONObject read(XSSFWorkbook workbook) {
        // 1. 工作簿頭：編號固定為 aj-excel，繪圖項的 unitId 同它；appVersion 同前端鎖定的 Univer 版本
        String unitId = "aj-excel";
        JSONObject snapshot = new JSONObject();
        snapshot.put("id", unitId);
        snapshot.put("name", "");
        snapshot.put("appVersion", APP_VERSION);
        snapshot.put("locale", "zhCN");
        // 2. 逐個工作表：單元格樣式登記進共用的樣式表，圖片按工作表收進 drawings
        Styles styles = new Styles();
        JSONArray sheetOrder = new JSONArray();
        JSONObject sheets = new JSONObject();
        JSONObject drawings = new JSONObject();
        for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
            String sheetId = "sheet-" + (i + 1);
            sheetOrder.add(sheetId);
            sheets.put(sheetId, readSheet(workbook, i, sheetId, unitId, styles, drawings));
        }
        if (sheetOrder.isEmpty()) {
            sheetOrder.add("sheet-1");
            sheets.put("sheet-1", new JSONObject().fluentPut("id", "sheet-1").fluentPut("name", "Sheet1")
                    .fluentPut("rowCount", INTERNAL_DEFAULT_ROW_COUNT).fluentPut("columnCount", INTERNAL_DEFAULT_COLUMN_COUNT)
                    .fluentPut("cellData", new JSONObject()));
        }
        snapshot.put("styles", styles.table);
        snapshot.put("sheetOrder", sheetOrder);
        snapshot.put("sheets", sheets);
        // 3. 資源：繪圖外掛的資料在快照裡是 JSON 文字，不是物件
        JSONArray resources = new JSONArray();
        if (!drawings.isEmpty()) {
            resources.add(new JSONObject().fluentPut("name", RESOURCE_DRAWING).fluentPut("data", JSON.toJSONString(drawings)));
        }
        snapshot.put("resources", resources);
        // 4. 格式版本標記
        JSONObject custom = new JSONObject();
        markFormat(custom);
        snapshot.put("custom", custom);
        return snapshot;
    }

    /**
     * 一個工作表讀成快照的工作表：單元格、行高列寬與隱藏、合併、凍結；圖片寫進 drawings[sheetId]
     *
     * 行數、列數至少是內部模型的預設值（同設計器新建的工作表），有內容、合併、顯式行列設定超出時取到最後一行一列
     *
     * @param drawings 繪圖外掛的資料，按工作表編號收集，由 {@link #read} 寫進資源
     */
    private static JSONObject readSheet(XSSFWorkbook workbook, int index, String sheetId, String unitId, Styles styles, JSONObject drawings) {
        XSSFSheet sheet = workbook.getSheetAt(index);
        JSONObject out = new JSONObject();
        out.put("id", sheetId);
        out.put("name", sheet.getSheetName());
        out.put("hidden", workbook.isSheetHidden(index) || workbook.isSheetVeryHidden(index) ? 1 : 0);
        out.put("defaultRowHeight", INTERNAL_DEFAULT_ROW_HEIGHT + 1);
        out.put("defaultColumnWidth", INTERNAL_DEFAULT_COLUMN_WIDTH + 1);

        // 1. 單元格、行高、隱藏行
        JSONObject cellData = new JSONObject();
        JSONObject rowData = new JSONObject();
        TreeMap<Integer, Integer> rowPitches = new TreeMap<>(); // 行 → 整格間距（隱藏為 0）
        int maxRow = -1;
        int maxColumn = -1;
        for (Row row : sheet) {
            int r = row.getRowNum();
            JSONObject rowObject = new JSONObject();
            for (Cell cell : row) {
                JSONObject cellObject = readCell((XSSFCell) cell, styles, workbook.isDate1904());
                if (!cellObject.isEmpty()) {
                    rowObject.put(String.valueOf(cell.getColumnIndex()), cellObject);
                    maxColumn = Math.max(maxColumn, cell.getColumnIndex());
                }
            }
            if (!rowObject.isEmpty()) {
                cellData.put(String.valueOf(r), rowObject);
                maxRow = Math.max(maxRow, r);
            }
            JSONObject rowInfo = new JSONObject();
            if (((XSSFRow) row).getCTRow().isSetHt()) {
                int height = Math.max(0, Math.round(row.getHeightInPoints())) + 1;
                rowInfo.put("h", height);
                rowInfo.put("ia", 0);
                rowPitches.put(r, height);
            }
            if (row.getZeroHeight()) {
                rowInfo.put("hd", 1);
                rowPitches.put(r, 0);
            }
            if (!rowInfo.isEmpty()) {
                rowData.put(String.valueOf(r), rowInfo);
                maxRow = Math.max(maxRow, r);
            }
        }

        // 2. 合併
        JSONArray mergeData = new JSONArray();
        for (CellRangeAddress range : sheet.getMergedRegions()) {
            mergeData.add(new JSONObject().fluentPut("startRow", range.getFirstRow()).fluentPut("endRow", range.getLastRow())
                    .fluentPut("startColumn", range.getFirstColumn()).fluentPut("endColumn", range.getLastColumn()));
            maxRow = Math.max(maxRow, range.getLastRow());
            maxColumn = Math.max(maxColumn, range.getLastColumn());
        }

        // 3. 列寬、隱藏列：只取顯式設定的
        JSONObject columnData = new JSONObject();
        TreeMap<Integer, Integer> columnPitches = new TreeMap<>();
        int defaultWidth = sheet.getDefaultColumnWidth() * 256;
        for (int c = 0; c <= Math.max(maxColumn, lastStyledColumn(sheet)); c++) {
            JSONObject columnInfo = new JSONObject();
            int width = sheet.getColumnWidth(c);
            if (width != defaultWidth) {
                int pixels = Math.max(0, Math.round(width / 32f)) + 1;
                columnInfo.put("w", pixels);
                columnPitches.put(c, pixels);
            }
            if (sheet.isColumnHidden(c)) {
                columnInfo.put("hd", 1);
                columnPitches.put(c, 0);
            }
            if (!columnInfo.isEmpty()) {
                columnData.put(String.valueOf(c), columnInfo);
                maxColumn = Math.max(maxColumn, c);
            }
        }

        out.put("rowCount", Math.max(INTERNAL_DEFAULT_ROW_COUNT, maxRow + 1));
        out.put("columnCount", Math.max(INTERNAL_DEFAULT_COLUMN_COUNT, maxColumn + 1));
        out.put("mergeData", mergeData);
        out.put("cellData", cellData);
        out.put("rowData", rowData);
        out.put("columnData", columnData);

        // 4. 凍結窗格
        PaneInformation pane = sheet.getPaneInformation();
        if (pane != null && pane.isFreezePane()) {
            int xSplit = pane.getVerticalSplitPosition();
            int ySplit = pane.getHorizontalSplitPosition();
            if (xSplit > 0 || ySplit > 0) {
                out.put("freeze", new JSONObject().fluentPut("xSplit", xSplit).fluentPut("ySplit", ySplit)
                        .fluentPut("startRow", ySplit > 0 ? ySplit : -1).fluentPut("startColumn", xSplit > 0 ? xSplit : -1));
            }
        }

        // 5. 圖片
        JSONObject data = new JSONObject();
        JSONArray order = new JSONArray();
        XSSFDrawing drawing = sheet.getDrawingPatriarch();
        if (drawing != null) {
            int sequence = 0;
            for (XSSFShape shape : drawing.getShapes()) {
                if (!(shape instanceof XSSFPicture)) {
                    continue;
                }
                JSONObject image = readPicture(sheet, (XSSFPicture) shape, unitId, sheetId, "image-" + sheetId + "-" + (++sequence),
                        rowPitches, columnPitches);
                if (image != null) {
                    data.put(image.getString("drawingId"), image);
                    order.add(image.getString("drawingId"));
                }
            }
        }
        if (!data.isEmpty()) {
            drawings.put(sheetId, new JSONObject().fluentPut("data", data).fluentPut("order", order));
        }
        return out;
    }

    /**
     * 檔案裡設定過寬度、隱藏的最大列號：列資訊可能超出有單元格的範圍
     */
    private static int lastStyledColumn(XSSFSheet sheet) {
        int last = -1;
        for (org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCols cols : sheet.getCTWorksheet().getColsArray()) {
            for (org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCol col : cols.getColArray()) {
                if (col.isSetWidth() || col.getHidden()) {
                    last = (int) Math.max(last, Math.min(col.getMax() - 1, MAX_COLUMN_INDEX));
                }
            }
        }
        // 整表統一設定的列（到最後一列）不逐列展開，只處理到預設列數
        return last >= MAX_COLUMN_INDEX ? INTERNAL_DEFAULT_COLUMN_COUNT - 1 : last;
    }

    // ========== 單元格 ==========

    /**
     * @return 錯誤單元格的錯誤文字，如 #DIV/0!、#N/A；編號不認識時按 #VALUE!
     */
    private static String errorText(XSSFCell cell) {
        try {
            return FormulaError.forInt(cell.getErrorCellValue()).getString();
        } catch (RuntimeException ex) {
            return FormulaError.VALUE.getString(); // 不認識的錯誤編號
        }
    }

    /**
     * 單元格的數字格式是否帶年、月、日的日曆日期格式；只有時分秒的時刻、累計時長不算（它們與日期系統無關）
     */
    private static boolean isCalendarFormat(XSSFCell cell) {
        XSSFCellStyle style = cell.getCellStyle();
        String format = style == null ? null : style.getDataFormatString();
        return format != null && DateUtil.isADateFormat(style.getDataFormat(), format) && isCalendarPattern(format);
    }

    /**
     * 按格式符判斷日期時間格式是不是日曆日期：
     * 1. 引號裡的文字、反斜槓轉義的字元不是格式符，先去掉
     * 2. 方括號裡是時、分、秒的（[h]、[hh]、[m]、[mm]、[s]、[ss]）是累計時長，如 [h]:mm 的 36:00，不是日曆日期
     * 3. 其餘方括號（顏色、條件、區域）去掉後：有年 y 或日 d 的是日曆日期；只有 m 而沒有時 h、秒 s 的，m 是月份，也是日曆日期；
     *    其餘（h:mm、mm:ss 等）是時刻
     */
    static boolean isCalendarPattern(String format) {
        String pattern = format.replaceAll("\"[^\"]*\"", "").replaceAll("\\\\.", "").toLowerCase();
        if (ELAPSED_TIME.matcher(pattern).find()) {
            return false;
        }
        pattern = pattern.replaceAll("\\[[^\\]]*\\]", "");
        if (pattern.indexOf('y') >= 0 || pattern.indexOf('d') >= 0) {
            return true;
        }
        return pattern.indexOf('m') >= 0 && pattern.indexOf('h') < 0 && pattern.indexOf('s') < 0;
    }

    /**
     * 單元格 → 快照的單元格 {v, t, f, p, s, custom}：
     * 1. 公式寫 f（帶 =），值取檔案裡快取的結果，按結果型別寫 v、t
     * 2. 值型別 t：2 數值、1 文字、3 邏輯（v 為 1、0）；帶分段字型的文字寫成文件 p，不寫 v
     * 3. 樣式寫樣式表裡的編號 s
     *
     * @param date1904 工作簿是否 1904 日期系統，是時日期的序列值換成 1900 系統
     * @return 單元格；空單元格且沒有樣式時為空物件，呼叫方不寫出
     */
    private static JSONObject readCell(XSSFCell cell, Styles styles, boolean date1904) {
        JSONObject out = new JSONObject();
        // 1. 公式：公式文字與快取的結果都寫出，後面按結果型別取值
        CellType type = cell.getCellType();
        if (type == CellType.FORMULA) {
            try {
                out.put("f", "=" + cell.getCellFormula());
            } catch (RuntimeException ex) {
                // 公式文字讀不出來（如損壞的共享公式）：只留快取的結果
            }
            type = cell.getCachedFormulaResultType();
        }
        // 2. 值
        switch (type) {
            case NUMERIC:
                double number = cell.getNumericCellValue();
                if (date1904 && isCalendarFormat(cell)) {
                    // 1904 日期系統的工作簿：日期的序列值比 1900 系統小 1462 天；快照與匯出都按 1900 系統，統一換過來
                    number += DATE_1904_OFFSET_DAYS;
                }
                // 整數寫成 long，JSON 裡不帶 .0；超出 double 精確整數範圍的仍按小數寫
                out.put("v", number == Math.rint(number) && Math.abs(number) < 1e15 ? (Object) (long) number : (Object) number);
                out.put("t", 2);
                break;
            case STRING:
                XSSFRichTextString text = cell.getRichStringCellValue();
                JSONObject document = text == null ? null : richText(text);
                if (document != null) {
                    out.put("p", document);
                } else if (text != null && !text.getString().isEmpty()) {
                    out.put("v", text.getString());
                    out.put("t", 1);
                }
                break;
            case BOOLEAN:
                out.put("v", cell.getBooleanCellValue() ? 1 : 0);
                out.put("t", 3);
                break;
            case ERROR:
                // 錯誤值：Univer 沒有錯誤這種值型別，值寫錯誤文字，型別記在 custom 裡；讀取器據此還原成錯誤單元格，
                // 重算、匯出時仍是錯誤（ISERROR 等為真），不是同樣文字的文字
                out.put("v", errorText(cell));
                out.put("t", 1);
                out.put("custom", new JSONObject().fluentPut(KEY_CELL_TYPE_MARK, "e"));
                break;
            default:
                break;
        }
        // 3. 樣式：空白但帶樣式（背景、邊框）的單元格也要寫出
        String styleId = styles.intern(cell.getCellStyle());
        if (styleId != null) {
            out.put("s", styleId);
        }
        return out;
    }

    /**
     * 帶分段字型的文字 → 文件；沒有分段字型時返回 null，按普通文字處理
     */
    private static JSONObject richText(XSSFRichTextString text) {
        if (text.numFormattingRuns() <= 1 && !text.hasFormatting()) {
            return null;
        }
        String content = text.getString().replace("\r\n", "\r").replace('\n', '\r');
        if (content.isEmpty()) {
            return null;
        }
        JSONArray textRuns = new JSONArray();
        String raw = text.getString();
        int offset = 0; // \r\n 合併成 \r 後，後面的位置前移
        int rawPosition = 0;
        for (int i = 0; i < text.numFormattingRuns(); i++) {
            int start = text.getIndexOfFormattingRun(i);
            int length = text.getLengthOfFormattingRun(i);
            for (; rawPosition < start && rawPosition < raw.length() - 1; rawPosition++) {
                if (raw.charAt(rawPosition) == '\r' && raw.charAt(rawPosition + 1) == '\n') {
                    offset++;
                }
            }
            int runOffset = 0;
            for (int k = start; k < start + length - 1 && k < raw.length() - 1; k++) {
                if (raw.charAt(k) == '\r' && raw.charAt(k + 1) == '\n') {
                    runOffset++;
                }
            }
            XSSFFont font = text.getFontOfFormattingRun(i);
            JSONObject style = font == null ? new JSONObject() : fontStyle(font);
            if (!style.isEmpty() && length > 0) {
                textRuns.add(new JSONObject().fluentPut("st", start - offset).fluentPut("ed", start - offset + length - runOffset)
                        .fluentPut("ts", style));
            }
        }
        String stream = content + "\r\n";
        JSONArray paragraphs = new JSONArray();
        for (int i = 0; i < stream.length(); i++) {
            if (stream.charAt(i) == '\r') {
                paragraphs.add(new JSONObject().fluentPut("startIndex", i));
            }
        }
        JSONObject body = new JSONObject().fluentPut("dataStream", stream).fluentPut("textRuns", textRuns)
                .fluentPut("paragraphs", paragraphs)
                .fluentPut("sectionBreaks", new JSONArray().fluentAdd(new JSONObject().fluentPut("startIndex", stream.length() - 1)));
        return new JSONObject().fluentPut("id", "d").fluentPut("documentStyle", new JSONObject()).fluentPut("body", body);
    }

    /**
     * 字型 → Univer 的文字樣式 {ff, fs, bl, it, st, ul, cl}，單元格樣式與富文字的文欄位共用
     *
     * @return 樣式；只寫與預設不同的項，全是預設時為空物件
     */
    private static JSONObject fontStyle(XSSFFont font) {
        JSONObject style = new JSONObject();
        // 1. 字型名、字號（磅）
        if (font.getFontName() != null && !font.getFontName().isEmpty()) {
            style.put("ff", font.getFontName());
        }
        if (font.getFontHeightInPoints() > 0) {
            style.put("fs", (int) font.getFontHeightInPoints());
        }
        // 2. 粗體、斜體、刪除線、下劃線：Univer 用 1 表示開，刪除線、下劃線是 {s: 1}；下劃線不區分單線、雙線
        if (font.getBold()) {
            style.put("bl", 1);
        }
        if (font.getItalic()) {
            style.put("it", 1);
        }
        if (font.getStrikeout()) {
            style.put("st", new JSONObject().fluentPut("s", 1));
        }
        if (font.getUnderline() != org.apache.poi.ss.usermodel.Font.U_NONE) {
            style.put("ul", new JSONObject().fluentPut("s", 1));
        }
        // 3. 顏色：黑色是預設，不寫
        String color = rgb(font.getXSSFColor());
        if (color != null && !"#000000".equals(color)) {
            style.put("cl", new JSONObject().fluentPut("rgb", color));
        }
        return style;
    }

    /**
     * @return #RRGGBB；沒有顏色、自動色時返回 null
     */
    private static String rgb(XSSFColor color) {
        if (color == null || color.isAuto()) {
            return null;
        }
        // 1. 取 RGB：主題色要按明暗調整（tint）換算；POI 解析不了主題時按沒有顏色
        byte[] rgb;
        try {
            rgb = color.getRGBWithTint(); // 主題色帶明暗調整
            if (rgb == null) {
                rgb = color.getRGB();
            }
        } catch (RuntimeException ex) {
            return null;
        }
        if (rgb == null || rgb.length < 3) {
            return null;
        }
        // 2. 帶透明度時是 ARGB 四個位元組，取後三個
        return String.format("#%02x%02x%02x", rgb[rgb.length - 3] & 0xFF, rgb[rgb.length - 2] & 0xFF, rgb[rgb.length - 1] & 0xFF);
    }

    /**
     * 快照的 styles 表：POI 的同一個單元格樣式只轉換一次，內容相同的共用一個編號
     */
    private static final class Styles {

        /**
         * 樣式表：{編號: 樣式}，即快照的 styles
         */
        private final JSONObject table = new JSONObject();
        /**
         * POI 單元格樣式下標 → 編號；沒有內容的樣式記 null，不再重複轉換
         */
        private final Map<Short, String> byIndex = new HashMap<>();
        /**
         * 樣式內容（JSON 文字）→ 編號：POI 裡不同下標、內容相同的樣式共用一個編號
         */
        private final Map<String, String> byContent = new HashMap<>();

        /**
         * @return 樣式編號；樣式裡沒有任何需要寫出的內容時返回 null
         */
        private String intern(XSSFCellStyle cellStyle) {
            if (cellStyle == null) {
                return null;
            }
            // 1. 同一個 POI 樣式已轉換過：直接複用（含 null）
            Short index = cellStyle.getIndex();
            if (byIndex.containsKey(index)) {
                return byIndex.get(index);
            }
            // 2. 轉換後按內容去重，新內容按序號分配編號 aj1、aj2…（序號寫成 36 進位制）
            JSONObject style = convert(cellStyle);
            String id = null;
            if (!style.isEmpty()) {
                String key = JSON.toJSONString(style);
                id = byContent.get(key);
                if (id == null) {
                    id = "aj" + Integer.toString(byContent.size() + 1, 36);
                    byContent.put(key, id);
                    table.put(id, style);
                }
            }
            byIndex.put(index, id);
            return id;
        }

        /**
         * 單元格樣式 → Univer 樣式：字型、背景、對齊、換行、旋轉、數字格式、邊框，口徑見類註解的「換算口徑」
         */
        private static JSONObject convert(XSSFCellStyle cellStyle) {
            JSONObject style = cellStyle.getFont() == null ? new JSONObject() : fontStyle(cellStyle.getFont());
            if (cellStyle.getFillPattern() != FillPatternType.NO_FILL) {
                String bg = rgb(cellStyle.getFillForegroundColorColor());
                if (bg != null) {
                    style.put("bg", new JSONObject().fluentPut("rgb", bg));
                }
            }
            HorizontalAlignment horizontal = cellStyle.getAlignment();
            if (horizontal == HorizontalAlignment.LEFT || horizontal == HorizontalAlignment.CENTER || horizontal == HorizontalAlignment.RIGHT) {
                style.put("ht", horizontal == HorizontalAlignment.LEFT ? 1 : horizontal == HorizontalAlignment.CENTER ? 2 : 3);
            }
            VerticalAlignment vertical = cellStyle.getVerticalAlignment();
            if (vertical == VerticalAlignment.TOP || vertical == VerticalAlignment.CENTER) {
                style.put("vt", vertical == VerticalAlignment.TOP ? 1 : 2);
            }
            style.put("tb", cellStyle.getWrapText() ? 3 : 1);
            // 旋轉：0 到 90 是向上的角度，91 到 180 是向下的「值 - 90」度，255 是豎排
            int rotation = cellStyle.getRotation();
            if (rotation == 255) {
                style.put("tr", new JSONObject().fluentPut("a", 0).fluentPut("v", 1));
            } else if (rotation > 0 && rotation <= 180) {
                style.put("tr", new JSONObject().fluentPut("a", rotation <= 90 ? -rotation : rotation - 90));
            }
            String format = cellStyle.getDataFormatString();
            if (format != null && !format.isEmpty() && !"General".equalsIgnoreCase(format)) {
                style.put("n", new JSONObject().fluentPut("pattern", format));
            }
            JSONObject borders = new JSONObject();
            border(borders, "l", cellStyle.getBorderLeft(), cellStyle.getLeftBorderXSSFColor());
            border(borders, "r", cellStyle.getBorderRight(), cellStyle.getRightBorderXSSFColor());
            border(borders, "t", cellStyle.getBorderTop(), cellStyle.getTopBorderXSSFColor());
            border(borders, "b", cellStyle.getBorderBottom(), cellStyle.getBottomBorderXSSFColor());
            if (!borders.isEmpty()) {
                style.put("bd", borders);
            }
            return style;
        }

        /**
         * 一條邊框寫進 bd：{s 線型編號, cl {rgb}}
         *
         * @param side 邊：l 左、r 右、t 上、b 下
         */
        private static void border(JSONObject borders, String side, BorderStyle style, XSSFColor color) {
            // 沒有邊框（NONE）不寫
            Integer code = BORDER_STYLES.get(style);
            if (code == null) {
                return;
            }
            // 沒有顏色、自動色時按黑色，同 Excel 的顯示
            String rgb = rgb(color);
            borders.put(side, new JSONObject().fluentPut("s", code)
                    .fluentPut("cl", new JSONObject().fluentPut("rgb", rgb == null ? "#000000" : rgb)));
        }

    }

    // ========== 圖片 ==========

    /**
     * 圖片 → 浮動圖片：內容嵌入為 data 地址。位置是匯出（AjXlsExportUtil#writeImage）的反方向：
     * 起點取錨點在所在格里的比例，乘以快照裡這一格的間距；大小取錨點起止之間在檔案的列寬、行高上的實際距離
     *
     * @return 繪圖項；格式不支援（只讀 PNG、JPEG、GIF）或錨點不完整時返回 null
     */
    private static JSONObject readPicture(XSSFSheet sheet, XSSFPicture picture, String unitId, String sheetId, String id,
                                          TreeMap<Integer, Integer> rowPitches, TreeMap<Integer, Integer> columnPitches) {
        XSSFPictureData data = picture.getPictureData();
        XSSFClientAnchor anchor = picture.getClientAnchor();
        String mime = data == null ? null : data.getMimeType();
        if (anchor == null || mime == null || !(mime.equals(ContentTypeEnum.PNG.getType())
                || mime.equals(ContentTypeEnum.JPEG.getType()) || mime.equals(ContentTypeEnum.GIF.getType()))) {
            return null;
        }
        // 1. 起點：所在格及格內偏移
        int column = anchor.getCol1();
        int row = anchor.getRow1();
        long columnEmu = columnEmu(sheet, column);
        long rowEmu = rowEmu(sheet, row);
        double columnOffset = columnEmu <= 0 ? 0 : Math.min(1, anchor.getDx1() / (double) columnEmu) * pitch(columnPitches, column, INTERNAL_DEFAULT_COLUMN_WIDTH + 1);
        double rowOffset = rowEmu <= 0 ? 0 : Math.min(1, anchor.getDy1() / (double) rowEmu) * pitch(rowPitches, row, INTERNAL_DEFAULT_ROW_HEIGHT + 1);
        double left = offset(columnPitches, column, INTERNAL_DEFAULT_COLUMN_WIDTH + 1) + columnOffset;
        double top = offset(rowPitches, row, INTERNAL_DEFAULT_ROW_HEIGHT + 1) + rowOffset;
        // 2. 大小：起止之間在檔案裡的實際距離
        long widthEmu = anchor.getDx2() - anchor.getDx1();
        for (int c = column; c < anchor.getCol2(); c++) {
            widthEmu += columnEmu(sheet, c);
        }
        long heightEmu = anchor.getDy2() - anchor.getDy1();
        for (int r = row; r < anchor.getRow2(); r++) {
            heightEmu += rowEmu(sheet, r);
        }
        double width = widthEmu / (double) Units.EMU_PER_PIXEL;
        double height = heightEmu / (double) Units.EMU_PER_PIXEL;
        if (width <= 0 || height <= 0) {
            return null;
        }
        double right = left + width;
        double bottom = top + height;
        // 3. 錨點：終點按畫素大小在快照的行列上走出。起點偏移與大小不取整，再匯出時錨點才能分毫不差
        double[] toColumn = locate(columnPitches, right, INTERNAL_DEFAULT_COLUMN_WIDTH + 1, MAX_COLUMN_INDEX);
        double[] toRow = locate(rowPitches, bottom, INTERNAL_DEFAULT_ROW_HEIGHT + 1, MAX_ROW_INDEX);
        JSONObject position = new JSONObject()
                .fluentPut("from", new JSONObject().fluentPut("column", column).fluentPut("columnOffset", columnOffset)
                        .fluentPut("row", row).fluentPut("rowOffset", rowOffset))
                .fluentPut("to", new JSONObject().fluentPut("column", (int) toColumn[0]).fluentPut("columnOffset", round(toColumn[1]))
                        .fluentPut("row", (int) toRow[0]).fluentPut("rowOffset", round(toRow[1])));
        JSONObject drawing = new JSONObject().fluentPut("unitId", unitId).fluentPut("subUnitId", sheetId).fluentPut("drawingId", id)
                .fluentPut("drawingType", DRAWING_TYPE_IMAGE).fluentPut("imageSourceType", "BASE64")
                .fluentPut("source", "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(data.getData()))
                .fluentPut("transform", new JSONObject().fluentPut("left", round(left + 46)).fluentPut("top", round(top + 20))
                        .fluentPut("width", width).fluentPut("height", height)
                        .fluentPut("angle", 0).fluentPut("flipX", false).fluentPut("flipY", false).fluentPut("skewX", 0).fluentPut("skewY", 0))
                .fluentPut("sheetTransform", position).fluentPut("axisAlignSheetTransform", copy(position));
        JSONObject srcRect = srcRect(picture, width, height);
        if (srcRect != null) {
            drawing.put("srcRect", srcRect);
        }
        return drawing;
    }

    /**
     * 圖片的裁剪：檔案裡是四邊各裁掉整張圖的比例（十萬分之一），錨點是裁剪後的可見區域；
     * 快照裡是整張圖在四邊各超出可見區域的畫素，見 AjUniverSnapshotReader 讀圖片處。沒有裁剪時返回 null
     */
    private static JSONObject srcRect(XSSFPicture picture, double width, double height) {
        CTBlipFillProperties fill = picture.getCTPicture().getBlipFill();
        if (fill == null || !fill.isSetSrcRect()) {
            return null;
        }
        CTRelativeRect rect = fill.getSrcRect();
        double l = rect.isSetL() ? POIXMLUnits.parsePercent(rect.xgetL()) / 100_000d : 0;
        double t = rect.isSetT() ? POIXMLUnits.parsePercent(rect.xgetT()) / 100_000d : 0;
        double r = rect.isSetR() ? POIXMLUnits.parsePercent(rect.xgetR()) / 100_000d : 0;
        double b = rect.isSetB() ? POIXMLUnits.parsePercent(rect.xgetB()) / 100_000d : 0;
        if (l < 0 || t < 0 || r < 0 || b < 0 || l + r >= 1 || t + b >= 1 || (l == 0 && t == 0 && r == 0 && b == 0)) {
            return null;
        }
        double fullWidth = width / (1 - l - r);
        double fullHeight = height / (1 - t - b);
        return new JSONObject().fluentPut("left", round(fullWidth * l)).fluentPut("top", round(fullHeight * t))
                .fluentPut("right", round(fullWidth * r)).fluentPut("bottom", round(fullHeight * b));
    }

    /**
     * 第 index 格左（上）邊的畫素位置：前面各格的整格間距之和，沒有顯式長度的按預設
     */
    private static double offset(TreeMap<Integer, Integer> pitches, int index, int defaultPitch) {
        double offset = (double) index * defaultPitch;
        for (Map.Entry<Integer, Integer> entry : pitches.headMap(index, false).entrySet()) {
            offset += entry.getValue() - defaultPitch;
        }
        return offset;
    }

    private static int pitch(TreeMap<Integer, Integer> pitches, int index, int defaultPitch) {
        Integer pitch = pitches.get(index);
        return pitch == null ? defaultPitch : pitch;
    }

    /**
     * 畫素位置所在的格及格內偏移：{格下標, 偏移}
     */
    private static double[] locate(TreeMap<Integer, Integer> pitches, double position, int defaultPitch, int maxIndex) {
        double start = 0;
        for (int index = 0; index < maxIndex; index++) {
            int pitch = pitch(pitches, index, defaultPitch);
            if (position < start + pitch) {
                return new double[]{index, Math.max(0, position - start)};
            }
            start += pitch;
        }
        return new double[]{maxIndex, 0};
    }

    /**
     * 檔案裡一列的寬度（EMU），同 AjXlsExportUtil#columnWidthEmu
     */
    private static long columnEmu(XSSFSheet sheet, int column) {
        return Math.round(sheet.getColumnWidthInPixels(column) * Units.EMU_PER_PIXEL);
    }

    /**
     * 檔案裡一行的高度（EMU），同 AjXlsExportUtil#rowHeightEmu
     */
    private static long rowEmu(XSSFSheet sheet, int rowIndex) {
        Row row = sheet.getRow(rowIndex);
        float points = row != null ? row.getHeightInPoints() : sheet.getDefaultRowHeightInPoints();
        return Math.round(points * Units.EMU_PER_POINT);
    }

}
