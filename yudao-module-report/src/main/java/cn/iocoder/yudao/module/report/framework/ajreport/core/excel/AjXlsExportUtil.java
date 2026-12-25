package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.NumberToTextConverter;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.Units;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFPicture;
import org.apache.poi.xssf.usermodel.XSSFRichTextString;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openxmlformats.schemas.drawingml.x2006.main.CTRelativeRect;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Function;

import static cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjExcelSheetConstants.*;

/**
 * 用 POI 把（已展開資料集的）工作簿 JSON 寫成 xlsx，移植自 AJ-Report 的 XlsUtil.exportXlsFile、XlsSheetUtil、ConstantUtil、ColorUtil
 * （原作 Luckysheet Server）
 *
 * 同源只生成 xlsx（源呼叫 XlsUtil.exportXlsFile 時固定傳 xlsx）；樣式、取值的寫法與源一致
 *
 * 與源的差異：
 * 1. POI 由 4.1.2 升到 5.5.x，不呼叫 setCellType，按單元格值格式 ct.t 直接寫入對應型別的值
 *    為什麼不對齊？宿主用 POI 5.5.x，setCellType 已棄用
 * 2. 單元格樣式、字型按內容去重後複用（源每個單元格新建一個樣式）；邊框疊加在各單元格自己的樣式規格上，不改其他單元格共用的樣式
 *    為什麼不對齊？xlsx 的樣式數上限是 64000，源在單元格多時會因樣式數超限匯出失敗
 * 3. 字型顏色、邊框顏色、背景色都用精確的 RGB（源近似到 HSSF 調色盤，且把 rgb(...) 的十進位制分量按十六進位制解析）
 *    為什麼不對齊？源的顏色會偏色，rgb(...) 寫法的顏色解析錯誤
 * 4. 數值單元格（ct.t 為 n，值是數字或資料集展開出來的數字文字）寫成數值（源轉成文字）
 *    為什麼不對齊？寫成文字後，Excel 裡的公式無法對其求和
 * 5. 超界的行列、非法的邊框樣式、重疊或單格的合併區域、非法的工作表名稱與重名，跳過或修正
 *    為什麼不對齊？源遇到這類資料拋異常，一處髒資料就讓整個匯出失敗
 * 6. 設定強制重算公式，並按展開後的資料重算公式單元格的快取值（源都不做）；預覽、xlsx、PDF 共用這一條計算路徑，
 *    無法解析、無法計算的公式統一顯示 {@link #FORMULA_FAILED_ERROR}，見 {@link #evaluateFormulas}、{@link #recalculateFormulas}
 *    為什麼不對齊？公式引用的是展開後的單元格，不重算時快取值與資料不一致，不重新計算的讀取方會看到錯誤結果
 * 7. 富文字（ct.s）在 v.v 預設、為 null 或空白時寫入全部段落拼成的文字，各段保留自己的字型；不改寫單元格 JSON 的 v.v
 *    （源只在沒有 v.v 鍵時取第一段文字，並寫回 v.v）
 *    為什麼不對齊？源丟掉後續段落；預覽重算公式時會把截斷的文字寫進返回給前端的 JSON，公式（如 LEN）按截斷的文字計算
 * 8. xlsx 寫入工作表插入的圖片（源不寫），位置、大小同預覽；PDF 仍不畫圖片，見 {@link #writeImages}；芋道新增的 Word 匯出同樣寫入，見 {@link #buildDocxWorkbook}
 *    為什麼不對齊？預覽能看到的圖片匯出後消失（上游跟進 UP-06）
 * 9. 檢視設定選了紙張方向時，各工作表寫入 A4 頁面設定，PDF 按同一方向畫，見 {@link #applyPageSetup}
 *    為什麼不對齊？源匯出沒有頁面設定，寬表無法按 A4 橫向列印（上游跟進 UP-F03）；沒選時同源
 * 10. 純表格（沒有公式、圖片、圖表、富文字）按行流式寫出 xlsx（SXSSF，臨時檔案壓縮），延遲生成的動態單元格逐行生成後即釋放，
 *    見 {@link #writeXlsxStreaming}；單元格的值、格式、樣式、合併、邊框、列寬行高的寫法與 {@link #toXlsxBytes} 相同。
 *    其他範本在記憶體裡建工作簿時，延遲生成的動態單元格同樣建到哪一行才生成，見 {@link #exportSheet}
 *    為什麼不對齊？源用 XSSFWorkbook 在記憶體裡建整個工作簿，十萬行層級的匯出記憶體溢位，並拖垮整個服務（上游 I9AKF7）
 * 11. 匯出 xlsx 時，config.rowhidden 裡的行寫成隱藏行：有內容的行設為隱藏；沒有內容的行（空白夾行、最後一個單元格之後的行）只建一個空的隱藏行，
 *    流式與非流式寫出相同，見 {@link #setHiddenRows}；不隱藏的空白行不建。預覽重算公式、PDF 的工作簿不處理隱藏行，同原來
 *    為什麼不對齊？源不處理隱藏行，預覽裡隱藏的行匯出後顯示出來
 * 12. PDF 的工作簿同樣寫入 config.rowhidden 的隱藏行（只到最後一行，之後的不建，否則 PDF 多畫空白行），{@link AjXlsPdfWriter} 不畫隱藏行，
 *    見 {@link #buildPdfWorkbook}
 *    為什麼不對齊？Excel 報表按條件隱藏的行（AjExcelSheetExpander 的差異 11）預覽、xlsx 裡隱藏，PDF 裡不應出現（上游跟進 UP-F05）
 * 13. 沒有設定換行方式（tb）、文字裡帶換行（\r\n、\n、\r）的單元格開啟自動換行，值原樣寫入；tb 明確為 0、1 時仍不換行；行高仍按 config.rowlen
 *    為什麼不對齊？源不開換行，Excel 裡多行文字擠在一行顯示，與預覽（見 AjExcelPreviewUtil）、PDF 按換行分行不一致（上游 ICC9BM、ICCAAJ）
 * 14. xlsx 寫入工作表插入的圖表（折線、柱狀、條形、面積、餅圖），資料引用展開後的資料區域，見 AjExcelChartUtil#writeCharts
 *    為什麼不對齊？源不寫圖表，預覽裡有的圖表匯出後消失（上游 IB74GZ）
 *
 * @author 芋道原始碼
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AjXlsExportUtil {

    /**
     * xlsx 的最大行下標（從 0 開始），超出的單元格忽略
     */
    private static final int MAX_ROW_INDEX = 1_048_575;
    /**
     * xlsx 的最大列下標（從 0 開始），超出的單元格忽略
     */
    private static final int MAX_COLUMN_INDEX = 16_383;
    /**
     * POI 列寬上限：255 個字元
     */
    private static final int MAX_COLUMN_WIDTH = 255 * 256;
    /**
     * Excel 工作表名稱的長度上限
     */
    private static final int MAX_SHEET_NAME_LENGTH = 31;
    /**
     * 預覽（Luckysheet）的預設列寬、行高，單位：畫素；工作表沒有 defaultColWidth、defaultRowHeight 時使用，換算圖片位置用
     */
    private static final int PREVIEW_DEFAULT_COLUMN_WIDTH = 73;
    /**
     * 預覽的預設行高，單位：畫素，用法同 {@link #PREVIEW_DEFAULT_COLUMN_WIDTH}
     */
    private static final int PREVIEW_DEFAULT_ROW_HEIGHT = 19;
    /**
     * 畫 PDF 時單元格沒有指定字號的預設字號；同 AJ-Report PDF 匯出的 new Font(baseFont, 10)
     */
    private static final short PDF_IMPLICIT_FONT_SIZE = 10;
    /**
     * 公式無法計算時（POI 不支援的函式、迴圈引用等）統一的結果：預覽、xlsx 快取值、PDF 都顯示 #VALUE!
     */
    public static final FormulaError FORMULA_FAILED_ERROR = FormulaError.VALUE;

    /**
     * 字型 ff 的編號與名稱
     */
    private static final Map<Integer, String> FONT_NAMES = new HashMap<>();
    /**
     * 內建數字格式，下標即 POI 的內建格式編號，同源 ConstantUtil
     */
    private static final Map<String, Integer> NUMBER_FORMAT_MAP = new HashMap<>();

    static {
        // 字型識別名稱，必須與系統字型名稱一致，不可轉為繁體
        String[] names = {"微软雅黑", "宋体", "黑体", "楷体", "仿宋", "新宋体", "华文新魏", "华文行楷", "华文隶书",
                "Arial", "Times New Roman", "Tahoma", "Verdana"};
        for (int i = 0; i < names.length; i++) {
            FONT_NAMES.put(i, names[i]);
        }
        String[] formats = {
                "General", "0", "0.00", "#,##0", "#,##0.00", "$#,##0;($#,##0)", "$#,##0;[Red]($#,##0)", "$#,##0.00;($#,##0.00)", "$#,##0.00;[Red]($#,##0.00)",
                "0%", "0.00%", "0.00E+00", "# ?/?", "# ??/??", "m/d/yyyy", "d-mmm-yy", "d-mmm", "mmm-yy",
                "h:mm AM/PM", "h:mm:ss AM/PM", "h:mm", "h:mm:ss", "m/d/yyyy h:mm",
                "", "", "", "", "", "", "", "", "", "", "", "", "", "",
                "#,##0;(#,##0)", "#,##0;[Red](#,##0)", "#,##0.00;(#,##0.00)", "#,##0.00;[Red](#,##0.00)", "_ * #,##0_ ;_ * (#,##0)_ ;_ * \"-\"_ ;_ @_",
                "_ $* #,##0_ ;_ $* (#,##0)_ ;_ $* \"-\"_ ;_ @_", "_ * #,##0.00_ ;_ * (#,##0.00)_ ;_ * \"-\"??_ ;_ @_", "_ $* #,##0.00_ ;_ $* (#,##0.00)_ ;_ $* \"-\"??_ ;_ @_",
                "mm:ss", "[h]:mm:ss", "mm:ss.0", "##0.0E+00", "@"};
        for (int i = 0; i < formats.length; i++) {
            if (!formats[i].isEmpty()) {
                NUMBER_FORMAT_MAP.put(formats[i].toLowerCase(), i);
            }
        }
    }

    /**
     * 把工作簿 JSON 寫成 xlsx 位元組
     *
     * @param sheets 工作表陣列
     * @return xlsx 內容
     */
    public static byte[] toXlsxBytes(List<JSONObject> sheets) throws IOException {
        return toXlsxBytes(sheets, null);
    }

    /**
     * 把工作簿 JSON 寫成 xlsx 位元組
     *
     * @param sheets      工作表陣列
     * @param imageReader 讀取圖片地址（不是 data: 嵌入的圖片）的內容，讀不到返回 null；為 null 時只寫嵌入的圖片，見 {@link #writeImages}
     * @return xlsx 內容
     */
    public static byte[] toXlsxBytes(List<JSONObject> sheets, Function<String, byte[]> imageReader) throws IOException {
        try (XSSFWorkbook workbook = buildWorkbook(sheets);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            // 1. 按展開後的資料重算公式的快取值
            evaluateFormulas(workbook);
            // 2. 寫入插入的圖片、圖表：只有 xlsx 需要，預覽重算公式、PDF 不建圖片、圖表
            writeImages(workbook, sheets, imageReader);
            // 3. 隱藏行：只有 xlsx 需要，放在最後，不影響上面按行計算的內容，見類註解的差異 11
            if (sheets != null) {
                for (int i = 0; i < sheets.size() && i < workbook.getNumberOfSheets(); i++) {
                    setHiddenRows(workbook.getSheetAt(i), hiddenRows(sheets.get(i)));
                }
            }
            // 4. 圖表，見類註解的差異 14
            AjExcelChartUtil.writeCharts(workbook, sheets);
            // 5. 寫出 xlsx
            workbook.write(out);
            return out.toByteArray();
        }
    }

    // ========== 流式寫出 ==========

    /**
     * 流式寫出時，每寫這麼多行刷一次到臨時檔案
     */
    private static final int STREAM_FLUSH_ROWS = 1000;

    /**
     * 工作簿範本能否流式寫出 xlsx，見類註解的差異 10：沒有公式（f）、富文字（ct.s）、插入的圖片、圖表。
     * 有這些內容的仍走 {@link #toXlsxBytes} 在記憶體裡建整本工作簿，流式寫出（已刷盤的行讀不回來）做不到：
     * 1. 公式：快取值要按整本工作簿重算，引用可指向任意行、其他工作表，見 {@link #evaluateFormulas}
     * 2. 富文字：流式寫出關閉了共享字串表，內聯字串只能寫純文字，各段的字型會丟失
     * 3. 圖片：錨點按各行的行高換算位置，見 {@link #writeImages}
     * 4. 圖表：資料取寫好的（公式計算後的）單元格，見 AjExcelChartUtil#writeCharts
     * 判斷口徑與上面各處寫出時相同或更寬，有這些內容的範本不會誤走流式寫出
     *
     * @param sheets 展開前的工作表陣列
     */
    public static boolean isStreamable(List<JSONObject> sheets) {
        if (sheets == null) {
            return false;
        }
        for (JSONObject sheetObj : sheets) {
            if (sheetObj == null) {
                continue;
            }
            // 1. 工作表上插入的圖片、圖表
            JSONObject images = toJson(sheetObj.get(KEY_IMAGES));
            Object chart = sheetObj.get("chart");
            if (CollUtil.isNotEmpty(images) || (chart instanceof Collection && !((Collection<?>) chart).isEmpty())) {
                return false;
            }
            // 2. 逐個單元格：公式、富文字
            Object cellData = sheetObj.get(KEY_CELL_DATA);
            if (!(cellData instanceof List)) {
                continue;
            }
            for (Object item : (List<?>) cellData) {
                JSONObject cellObj = toJson(item);
                JSONObject v = cellObj == null ? null : toJson(cellObj.get(KEY_VALUE));
                if (v == null) {
                    continue;
                }
                JSONObject ct = toJson(v.get(KEY_CELL_TYPE));
                Object inline = ct == null ? null : ct.get(KEY_INLINE_STRINGS);
                if (StrUtil.isNotEmpty(getString(v, "f")) || (inline instanceof Collection && !((Collection<?>) inline).isEmpty())) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * 流式寫出 xlsx（見類註解的差異 10），只用於 {@link #isStreamable} 的工作簿：
     * 1. 按行號從小到大逐行建行、寫單元格；celldata 裡延遲生成的 {@link AjExcelSheetExpander.DeferredCells} 寫到哪一行才生成那一行的單元格，
     *    同一位置有多個單元格時按 celldata 的順序後寫的覆蓋先寫的，同 {@link #toXlsxBytes}
     * 2. 邊框（config.borderInfo）的位置是範本裡的位置：各條邊框按涉及的行範圍排隊，寫到哪一行才把覆蓋這一行的邊框
     *    （按 borderInfo 的順序）疊加到這一行的單元格上（只有邊框的位置建行、建單元格），隨即落樣式；不預先建出整個邊框範圍的單元格，
     *    每 {@link #STREAM_FLUSH_ROWS} 行刷到臨時檔案。結果同 {@link #toXlsxBytes} 整表疊加邊框
     * 3. 行高隨建行設定（只設定有內容的行，同 {@link #toXlsxBytes}）；config.rowhidden 裡的行（含沒有內容、在最後一個單元格之後的行）寫成隱藏行，
     *    見類註解的差異 11；列寬、頁面設定、工作表名稱與顯示狀態同 {@link #toXlsxBytes}
     *
     * @param sheets 展開後的工作表陣列
     * @param out    輸出流，呼叫方負責關閉
     */
    public static void writeXlsxStreaming(List<JSONObject> sheets, OutputStream out) throws IOException {
        // 共享字串表關閉（字串內聯寫入），臨時檔案壓縮
        SXSSFWorkbook workbook = new SXSSFWorkbook(null, -1, true, false);
        try {
            Context ctx = new Context(workbook.getXSSFWorkbook());
            ctx.implicitHorizontal = HorizontalAlignment.LEFT;
            if (sheets != null) {
                for (JSONObject sheet : sheets) {
                    exportSheetStreaming(ctx, workbook, sheet);
                }
            }
            if (workbook.getNumberOfSheets() == 0) {
                workbook.createSheet();
            }
            workbook.setForceFormulaRecalculation(true);
            Boolean landscape = getLandscape(sheets);
            if (landscape != null) {
                for (Sheet sheet : workbook) {
                    applyPageSetup(sheet, landscape);
                }
            }
            workbook.write(out);
        } finally {
            workbook.close(); // 同時刪除臨時檔案
        }
    }

    /**
     * 流式寫一個工作表，見 {@link #writeXlsxStreaming}
     */
    private static void exportSheetStreaming(Context ctx, SXSSFWorkbook wb, JSONObject sheetObj) throws IOException {
        // 1. 建立工作表：同 exportSheet
        int sheetIndex = wb.getNumberOfSheets();
        SXSSFSheet sheet = wb.createSheet(uniqueSheetName(wb, sheetObj.get("name"), sheetIndex));
        if (sheetObj.get("hide") != null && FLAG_TRUE.equals(sheetObj.get("hide").toString())) {
            wb.setSheetHidden(sheetIndex, true);
        }
        if (sheetObj.get("status") != null && FLAG_TRUE.equals(sheetObj.get("status").toString())) {
            sheet.setSelected(true);
        }
        JSONObject config = sheetObj.get(KEY_CONFIG) instanceof Map ? sheetObj.getJSONObject(KEY_CONFIG) : null;
        JSONArray borderInfo = config != null && config.get("borderInfo") instanceof List
                ? new JSONArray((List<Object>) config.get("borderInfo")) : null;
        Map<Integer, Integer> rowHeights = rowHeights(config);
        TreeSet<Integer> hiddenRows = hiddenRows(sheetObj);

        // 2. 單元格按行分組：普通單元格按行號登記（帶 celldata 裡的序號），延遲生成的按起始行排隊
        TreeMap<Integer, List<Object[]>> staticRows = new TreeMap<>();
        List<Object[]> deferredList = new ArrayList<>();
        int maxRow = -1;
        if (sheetObj.get(KEY_CELL_DATA) instanceof List) {
            List<?> cellData = (List<?>) sheetObj.get(KEY_CELL_DATA);
            for (int i = 0; i < cellData.size(); i++) {
                Object item = cellData.get(i);
                if (item instanceof AjExcelSheetExpander.DeferredCells) {
                    AjExcelSheetExpander.DeferredCells deferred = (AjExcelSheetExpander.DeferredCells) item;
                    if (deferred.getStartRow() >= 0 && deferred.getStartRow() <= MAX_ROW_INDEX) {
                        deferredList.add(new Object[]{i, deferred});
                        maxRow = Math.max(maxRow, Math.min(deferred.getLastRow(), MAX_ROW_INDEX));
                    }
                    continue;
                }
                JSONObject cellObj = toJson(item);
                Integer r = cellObj == null ? null : toInt(cellObj.get(KEY_ROW));
                if (r != null && r >= 0 && r <= MAX_ROW_INDEX) {
                    staticRows.computeIfAbsent(r, k -> new ArrayList<>()).add(new Object[]{i, cellObj});
                    maxRow = Math.max(maxRow, r);
                }
            }
        }
        deferredList.sort(Comparator.comparingInt(o -> ((AjExcelSheetExpander.DeferredCells) o[1]).getStartRow()));
        // 邊框按起始行排隊；邊框涉及的行在最後一個單元格之後時，同樣寫到那一行
        List<BorderRows> borderQueue = borderRows(borderInfo);
        for (BorderRows border : borderQueue) {
            maxRow = Math.max(maxRow, border.lastRow);
        }
        // 隱藏行在最後一個單元格、邊框之後時，同樣寫到那一行，見類註解的差異 11
        if (!hiddenRows.isEmpty()) {
            maxRow = Math.max(maxRow, hiddenRows.last());
        }

        // 3. 逐行寫：取本行的普通單元格與覆蓋本行的延遲單元格，按 celldata 的順序寫；再疊加覆蓋本行的邊框
        Map<Long, Slot> rowSlots = new HashMap<>();
        List<Object[]> active = new ArrayList<>();
        List<BorderRows> activeBorders = new ArrayList<>();
        int nextDeferred = 0;
        int nextBorder = 0;
        for (int r = 0; r <= maxRow; r++) {
            // 3.1 本行開始的延遲單元格、邊框加入，已結束的移出；邊框保持 borderInfo 的順序
            while (nextDeferred < deferredList.size()
                    && ((AjExcelSheetExpander.DeferredCells) deferredList.get(nextDeferred)[1]).getStartRow() <= r) {
                active.add(deferredList.get(nextDeferred++));
            }
            final int rowNum = r;
            active.removeIf(o -> ((AjExcelSheetExpander.DeferredCells) o[1]).getLastRow() < rowNum);
            if (nextBorder < borderQueue.size() && borderQueue.get(nextBorder).firstRow <= r) {
                while (nextBorder < borderQueue.size() && borderQueue.get(nextBorder).firstRow <= r) {
                    activeBorders.add(borderQueue.get(nextBorder++));
                }
                activeBorders.sort(Comparator.comparingInt(o -> o.order));
            }
            activeBorders.removeIf(o -> o.lastRow < rowNum);
            List<Object[]> statics = staticRows.remove(r);
            boolean hidden = hiddenRows.contains(r);
            if (statics == null && active.isEmpty() && activeBorders.isEmpty() && !hidden) {
                continue;
            }
            // 3.2 建行、寫單元格
            if (statics != null || !active.isEmpty()) {
                List<Object[]> sources = new ArrayList<>(active.size() + (statics == null ? 0 : statics.size()));
                if (statics != null) {
                    sources.addAll(statics);
                }
                sources.addAll(active);
                if (sources.size() > 1) {
                    sources.sort(Comparator.comparingInt(o -> (Integer) o[0]));
                }
                Row row = sheet.getRow(r) != null ? sheet.getRow(r) : sheet.createRow(r);
                for (Object[] source : sources) {
                    JSONObject cellObj = source[1] instanceof AjExcelSheetExpander.DeferredCells
                            ? ((AjExcelSheetExpander.DeferredCells) source[1]).cell(r - ((AjExcelSheetExpander.DeferredCells) source[1]).getStartRow())
                            : (JSONObject) source[1];
                    createCell(ctx, sheet, row, cellObj, rowSlots);
                }
            }
            // 3.3 疊加覆蓋本行的邊框（只有邊框的位置會建行、建單元格），行高隨建行設定，落樣式；定期刷盤
            for (BorderRows border : activeBorders) {
                applyBorder(sheet, border.info, rowSlots, r);
            }
            // 3.4 行高只設定有內容的行；隱藏行沒有內容時只建一個空的隱藏行，同 toXlsxBytes 的 setHiddenRows
            Row written = sheet.getRow(r);
            setRowHeight(written, rowHeights.get(r));
            if (hidden) {
                (written != null ? written : sheet.createRow(r)).setZeroHeight(true);
            }
            for (Slot slot : rowSlots.values()) {
                slot.cell.setCellStyle(ctx.getStyle(slot.spec));
            }
            rowSlots.clear();
            if (r % STREAM_FLUSH_ROWS == 0) {
                sheet.flushRows(0);
            }
        }
        // 4. 列寬
        if (config != null) {
            setColumnWidths(config, sheet);
        }
    }

    /**
     * 流式寫出用：各條邊框資訊涉及的行範圍（只認 cell 的 row_index 與 range 第一個範圍的起止行，截到 xlsx 的行範圍），按起始行排序；
     * 不合法（range 的首尾行、首尾列取不出整數等，同 {@link #applyRangeBorder} 的取值）、不涉及任何行的邊框資訊在入隊前跳過，
     * 只記一次日誌（同 {@link #applyBorders}）
     */
    private static List<BorderRows> borderRows(JSONArray borderInfo) {
        List<BorderRows> rows = new ArrayList<>();
        if (borderInfo == null) {
            return rows;
        }
        for (int i = 0; i < borderInfo.size(); i++) {
            JSONObject info = toJson(borderInfo.get(i));
            if (info == null) {
                continue;
            }
            try {
                int first;
                int last;
                String rangeType = String.valueOf(info.get("rangeType"));
                if ("cell".equals(rangeType)) {
                    JSONObject value = info.getJSONObject("value");
                    Integer rowIndex = value == null ? null : getInt(value, "row_index");
                    if (rowIndex == null) {
                        continue;
                    }
                    first = rowIndex;
                    last = rowIndex;
                } else if ("range".equals(rangeType)) {
                    JSONArray ranges = info.getJSONArray("range");
                    if (info.getString("borderType") == null || CollUtil.isEmpty(ranges)) {
                        continue;
                    }
                    JSONArray rowList = toJson(ranges.get(0)).getJSONArray("row");
                    first = rowList.getIntValue(0);
                    last = rowList.getIntValue(rowList.size() - 1);
                    // 首尾列同 applyRangeBorder 先取一次：不合法時在這裡跳過、只記一次日誌，不在逐行疊加時每行記一次
                    JSONArray columnList = toJson(ranges.get(0)).getJSONArray("column");
                    columnList.getIntValue(0);
                    columnList.getIntValue(columnList.size() - 1);
                } else {
                    continue;
                }
                first = Math.max(first, 0);
                last = Math.min(last, MAX_ROW_INDEX);
                if (first <= last) {
                    rows.add(new BorderRows(i, info, first, last));
                }
            } catch (RuntimeException ex) { // 邊框資訊不合法，跳過
                log.warn("[borderRows][邊框資訊({}) 不合法，已忽略：{}]", info, ex.getMessage());
            }
        }
        rows.sort(Comparator.comparingInt(o -> o.firstRow));
        return rows;
    }

    /**
     * 一條邊框資訊涉及的行範圍，見 {@link #borderRows}
     *
     * @author 芋道原始碼
     */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class BorderRows {

        /**
         * 在 borderInfo 裡的順序，同一單元格按它依次疊加
         */
        private final int order;
        /**
         * 邊框資訊：borderInfo 裡的一條
         */
        private final JSONObject info;
        /**
         * 涉及的第一行，已截到 xlsx 的行範圍
         */
        private final int firstRow;
        /**
         * 涉及的最後一行，已截到 xlsx 的行範圍
         */
        private final int lastRow;

    }

    /**
     * 按展開後的資料計算所有公式並寫入快取值，這樣不重新計算的讀取方（預覽、openpyxl、WPS/Quick Look 等）也能看到正確結果；
     * Excel 開啟時仍會強制重算。預覽、xlsx、PDF 都經這裡計算，跨工作表的引用在同一個工作簿內計算。
     * 單個公式無法計算（不支援的函式、迴圈引用等）只記日誌，快取值寫為 {@link #FORMULA_FAILED_ERROR}，不影響匯出
     */
    static void evaluateFormulas(Workbook workbook) {
        // 逐個工作表、逐個公式單元格計算；單個失敗不中斷
        FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
        for (Sheet sheet : workbook) {
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() != CellType.FORMULA) {
                        continue;
                    }
                    try {
                        evaluator.evaluateFormulaCell(cell);
                        // 迴圈引用、未實現函式是 POI 內部的錯誤值，不是 Excel 的錯誤值，按無法計算處理
                        if (cell.getCachedFormulaResultType() == CellType.ERROR
                                && (cell.getErrorCellValue() == FormulaError.CIRCULAR_REF.getCode()
                                || cell.getErrorCellValue() == FormulaError.FUNCTION_NOT_IMPLEMENTED.getCode())) {
                            cell.setCellErrorValue(FORMULA_FAILED_ERROR.getCode());
                        }
                    } catch (RuntimeException ex) {
                        log.warn("[evaluateFormulas][工作表({}) 單元格({}) 公式計算失敗，顯示為 {}：{}]",
                                sheet.getSheetName(), cell.getAddress(), FORMULA_FAILED_ERROR.getString(), ex.getMessage());
                        cell.setCellErrorValue(FORMULA_FAILED_ERROR.getCode());
                    }
                }
            }
        }
    }

    /**
     * 顯示公式結果的格式化器：只讀 {@link #evaluateFormulas} 寫入的快取值，不再計算；預覽與 PDF 共用，顯示文字一致
     */
    static DataFormatter newFormulaResultFormatter() {
        DataFormatter formatter = new DataFormatter(Locale.CHINA);
        formatter.setUseCachedValuesForFormulaCells(true);
        return formatter;
    }

    /**
     * 預覽用：與 xlsx、PDF 走同一條 POI 計算路徑重算公式，把結果寫回單元格的 v.v（值）、v.m（顯示文字），替換設計器儲存的舊結果；
     * 公式 f、值格式 ct.fa 保留。沒有公式的工作簿不重算
     *
     * @param sheets 已展開資料集的工作表陣列，就地修改
     */
    public static void recalculateFormulas(List<JSONObject> sheets) {
        // 1. 沒有公式時不建工作簿
        if (!hasFormula(sheets)) {
            return;
        }
        // 2. 建工作簿並計算；第 i 個工作表 JSON 對應工作簿的第 i 個工作表，單元格按 r、c 對應
        //    只為公式單元格設定樣式（寫回的顯示文字按它的值格式），其他單元格只寫值、不疊加邊框：計算只用到值，
        //    大表預覽時不再為每個單元格留著樣式規格（上游 I9AKF7）
        XSSFWorkbook workbook = buildWorkbook(sheets, HorizontalAlignment.LEFT, null, true);
        try {
            evaluateFormulas(workbook);
            DataFormatter formatter = newFormulaResultFormatter();
            for (int i = 0; i < sheets.size(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                Object cellData = sheets.get(i).get(KEY_CELL_DATA);
                if (!(cellData instanceof List)) {
                    continue;
                }
                for (Object item : (List<?>) cellData) {
                    JSONObject cellObj = toJson(item);
                    JSONObject v = cellObj == null ? null : toJson(cellObj.get(KEY_VALUE));
                    Integer r = cellObj == null ? null : toInt(cellObj.get(KEY_ROW));
                    Integer c = cellObj == null ? null : toInt(cellObj.get(KEY_COLUMN));
                    if (v == null || StrUtil.isEmpty(getString(v, "f")) || r == null || c == null
                            || r < 0 || r > MAX_ROW_INDEX || c < 0 || c > MAX_COLUMN_INDEX) {
                        continue;
                    }
                    Row row = sheet.getRow(r);
                    Cell cell = row == null ? null : row.getCell(c);
                    // 公式單元格寫回計算結果；無法解析的公式在建工作簿時已寫成錯誤值，同樣寫回
                    if (cell != null && (cell.getCellType() == CellType.FORMULA || cell.getCellType() == CellType.ERROR)) {
                        writeFormulaResult(v, cell, formatter);
                    }
                }
            }
        } finally {
            IOUtils.closeQuietly(workbook);
        }
    }

    private static boolean hasFormula(List<JSONObject> sheets) {
        if (sheets == null) {
            return false;
        }
        for (JSONObject sheetObj : sheets) {
            Object cellData = sheetObj == null ? null : sheetObj.get(KEY_CELL_DATA);
            if (!(cellData instanceof List)) {
                continue;
            }
            for (Object item : (List<?>) cellData) {
                JSONObject cellObj = toJson(item);
                JSONObject v = cellObj == null ? null : toJson(cellObj.get(KEY_VALUE));
                if (v != null && StrUtil.isNotEmpty(getString(v, "f"))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 錯誤文字對應的錯誤值；不是錯誤文字時返回 #VALUE!
     */
    private static FormulaError toFormulaError(Object value) {
        try {
            return FormulaError.forString(value.toString().trim());
        } catch (IllegalArgumentException ex) {
            return FormulaError.VALUE;
        }
    }

    /**
     * 把公式單元格的快取結果寫回 Luckysheet 的值物件：v 為原始值（數字、日期序列號、布林、文字、錯誤值），m 為按值格式顯示的文字；
     * 值型別 ct.t 只在結果與錯誤值之間變化時修正
     *
     * @param cell 公式單元格，或無法解析的公式寫成的錯誤值單元格
     */
    private static void writeFormulaResult(JSONObject v, Cell cell, DataFormatter formatter) {
        String text = formatter.formatCellValue(cell);
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        if (type == CellType.NUMERIC) {
            v.put(KEY_VALUE, cell.getNumericCellValue());
        } else if (type == CellType.BOOLEAN) {
            v.put(KEY_VALUE, cell.getBooleanCellValue());
        } else {
            v.put(KEY_VALUE, text);
        }
        v.put("m", text);
        JSONObject ct = toJson(v.get("ct"));
        if (ct == null) {
            return;
        }
        if (type == CellType.ERROR) {
            ct.put("t", "e");
        } else if ("e".equals(getString(ct, "t"))) {
            ct.put("t", type == CellType.NUMERIC ? (DateUtil.isCellDateFormatted(cell) ? "d" : "n")
                    : type == CellType.BOOLEAN ? "b" : "s");
        }
    }

    /**
     * 構建工作簿；呼叫方負責關閉
     */
    public static XSSFWorkbook buildWorkbook(List<JSONObject> sheets) {
        return buildWorkbook(sheets, HorizontalAlignment.LEFT, null, false);
    }

    /**
     * 構建給 {@link AjXlsPdfWriter} 畫 PDF 的工作簿；呼叫方負責關閉
     *
     * 與匯出 xlsx 的區別只在單元格沒有指定的樣式：沒有 ht 時水平對齊為 GENERAL，由 PDF 寫出按 AJ-Report 的 PDF 行為居中；
     * 沒有 fs 時字號 10（AJ-Report 的 PDF 匯出預設 new Font(baseFont, 10)，xlsx 用 POI 預設字號）
     */
    public static XSSFWorkbook buildPdfWorkbook(List<JSONObject> sheets) {
        return buildPdfWorkbook(sheets, null, false);
    }

    /**
     * 構建給 {@link AjXlsDocxWriter} 寫 Word 的工作簿；呼叫方負責關閉
     *
     * 同 {@link #buildPdfWorkbook}（沒有指定的對齊、字號與隱藏行的處理相同），另寫入插入的圖片（同 xlsx，見 {@link #writeImages}），圖表不寫
     *
     * @param imageReader 讀取圖片地址的內容，同 {@link #toXlsxBytes(List, Function)}
     */
    public static XSSFWorkbook buildDocxWorkbook(List<JSONObject> sheets, Function<String, byte[]> imageReader) {
        return buildPdfWorkbook(sheets, imageReader, true);
    }

    /**
     * 構建 PDF、Word 共用的工作簿：對齊、字號按 PDF 的規則，不寫圖表，隱藏行只設到最後一行
     *
     * @param withImages 是否寫入圖片：Word 需要，PDF 不需要
     */
    private static XSSFWorkbook buildPdfWorkbook(List<JSONObject> sheets, Function<String, byte[]> imageReader, boolean withImages) {
        XSSFWorkbook workbook = buildWorkbook(sheets, HorizontalAlignment.GENERAL, PDF_IMPLICIT_FONT_SIZE, false);
        // 圖片：只有 Word 需要，在隱藏行之前寫，同 toXlsxBytes
        if (withImages) {
            writeImages(workbook, sheets, imageReader);
        }
        // 隱藏行：PDF 不畫，見類註解的差異 12；只到最後一行（之後的空白隱藏行不建，PDF 按最後一行排版，建出來會多畫空白行）；放在最後，同 toXlsxBytes
        if (sheets != null) {
            for (int i = 0; i < sheets.size() && i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                setHiddenRows(sheet, new TreeSet<>(hiddenRows(sheets.get(i)).headSet(sheet.getLastRowNum(), true)));
            }
        }
        return workbook;
    }

    /**
     * 構建工作簿；呼叫方負責關閉
     *
     * @param implicitHorizontal 單元格沒有指定水平對齊（ht）時使用的對齊方式
     * @param implicitFontSize   單元格沒有指定字號（fs）時使用的字號；為空時用 POI 預設字號
     * @param formulaStylesOnly  是否只為公式單元格設定樣式，見 {@link Context#formulaStylesOnly}
     */
    private static XSSFWorkbook buildWorkbook(List<JSONObject> sheets, HorizontalAlignment implicitHorizontal,
                                              Short implicitFontSize, boolean formulaStylesOnly) {
        // 1. 逐個寫入工作表，樣式、字型在整個工作簿內去重
        XSSFWorkbook workbook = new XSSFWorkbook();
        Context ctx = new Context(workbook);
        ctx.implicitHorizontal = implicitHorizontal;
        ctx.implicitFontSize = implicitFontSize;
        ctx.formulaStylesOnly = formulaStylesOnly;
        if (sheets != null) {
            for (JSONObject sheet : sheets) {
                exportSheet(ctx, sheet);
            }
        }
        // 2. Excel 要求至少有一個工作表；開啟時強制重算公式
        if (workbook.getNumberOfSheets() == 0) {
            workbook.createSheet();
        }
        workbook.setForceFormulaRecalculation(true);
        // 3. 頁面設定：檢視設定選了紙張方向時才寫，見 applyPageSetup
        Boolean landscape = getLandscape(sheets);
        if (landscape != null) {
            for (Sheet sheet : workbook) {
                applyPageSetup(sheet, landscape);
            }
        }
        return workbook;
    }

    /**
     * 檢視設定，見 {@link AjExcelSheetConstants#KEY_VIEW_CONFIG}：取第一個帶它的工作表上的
     *
     * @return 檢視設定；沒有時返回 null
     */
    public static JSONObject getViewConfig(List<JSONObject> sheets) {
        if (sheets == null) {
            return null;
        }
        for (JSONObject sheet : sheets) {
            JSONObject config = sheet == null ? null : toJson(sheet.get(KEY_VIEW_CONFIG));
            if (config != null) {
                return config;
            }
        }
        return null;
    }

    /**
     * @return 檢視設定裡的紙張方向是否橫向；沒有設定（或不是 portrait、landscape）時返回 null
     */
    private static Boolean getLandscape(List<JSONObject> sheets) {
        JSONObject viewConfig = getViewConfig(sheets);
        String orientation = viewConfig == null ? null : getString(viewConfig, "pageOrientation");
        return "landscape".equals(orientation) ? Boolean.TRUE : "portrait".equals(orientation) ? Boolean.FALSE : null;
    }

    /**
     * 頁面設定（上游跟進 UP-F03）：A4、指定的紙張方向，寬度縮放到一頁、高度按內容自動分頁，同 PDF 匯出佔滿頁寬的版面。
     * 只在檢視設定選了紙張方向時呼叫；沒選時不寫頁面設定，列印按 Excel 的預設值，同源
     */
    private static void applyPageSetup(Sheet sheet, boolean landscape) {
        PrintSetup printSetup = sheet.getPrintSetup();
        printSetup.setPaperSize(PrintSetup.A4_PAPERSIZE);
        printSetup.setLandscape(landscape);
        sheet.setFitToPage(true);
        printSetup.setFitWidth((short) 1);
        printSetup.setFitHeight((short) 0);
    }

    // ========== 工作表 ==========

    /**
     * 寫一個工作表：名稱與顯示狀態、單元格（值、格式、樣式、合併）、邊框、列寬行高
     */
    private static void exportSheet(Context ctx, JSONObject sheetObj) {
        // 1. 建立工作表：名稱去重、修正非法字元；hide 為 1 隱藏，status 為 1 是目前選中的工作表
        XSSFWorkbook wb = ctx.wb;
        int sheetIndex = wb.getNumberOfSheets();
        Sheet sheet = wb.createSheet(uniqueSheetName(wb, sheetObj.get("name"), sheetIndex));
        if (sheetObj.get("hide") != null && FLAG_TRUE.equals(sheetObj.get("hide").toString())) {
            wb.setSheetHidden(sheetIndex, true);
        }
        if (sheetObj.get("status") != null && FLAG_TRUE.equals(sheetObj.get("status").toString())) {
            sheet.setSelected(true);
        }

        // 2. 單元格：按行分組後逐行建立，樣式規格先記在 slots 裡
        Map<Long, Slot> slots = new HashMap<>();
        if (sheetObj.get(KEY_CELL_DATA) instanceof List) {
            // 按行分組，行號升序，同一行內保持 celldata 的順序（同一位置後寫的覆蓋先寫的）；
            // 延遲生成的單元格（見 AjExcelSheetExpander 的差異 10）登記到覆蓋的每一行，寫到那一行才生成、寫完即釋放，
            // 不必在記憶體裡同時留著整份展開後的 JSON 與工作簿，結果同原位展開（AjExcelSheetExpander#materialize）後再寫（上游 I9AKF7）
            Map<Integer, List<Object>> rowMap = new TreeMap<>();
            for (Object item : (List<?>) sheetObj.get(KEY_CELL_DATA)) {
                if (item instanceof AjExcelSheetExpander.DeferredCells) {
                    AjExcelSheetExpander.DeferredCells deferred = (AjExcelSheetExpander.DeferredCells) item;
                    for (int r = Math.max(deferred.getStartRow(), 0); r <= Math.min(deferred.getLastRow(), MAX_ROW_INDEX); r++) {
                        rowMap.computeIfAbsent(r, k -> new ArrayList<>()).add(deferred);
                    }
                    continue;
                }
                JSONObject cellObj = toJson(item);
                Integer r = cellObj == null ? null : toInt(cellObj.get(KEY_ROW));
                if (r != null && r >= 0 && r <= MAX_ROW_INDEX) {
                    rowMap.computeIfAbsent(r, k -> new ArrayList<>()).add(cellObj);
                }
            }
            for (Map.Entry<Integer, List<Object>> entry : rowMap.entrySet()) {
                Row row = sheet.createRow(entry.getKey());
                for (Object item : entry.getValue()) {
                    JSONObject cellObj = item instanceof AjExcelSheetExpander.DeferredCells
                            ? ((AjExcelSheetExpander.DeferredCells) item).cell(entry.getKey() - ((AjExcelSheetExpander.DeferredCells) item).getStartRow())
                            : (JSONObject) item;
                    createCell(ctx, sheet, row, cellObj, slots);
                }
            }
        }
        // 3. 邊框：疊加到各單元格自己的樣式規格上
        JSONObject config = sheetObj.get(KEY_CONFIG) instanceof Map ? sheetObj.getJSONObject(KEY_CONFIG) : null;
        if (config != null && config.get("borderInfo") instanceof List && !ctx.formulaStylesOnly) {
            applyBorders(sheet, new JSONArray((List<Object>) config.get("borderInfo")), slots);
        }
        // 4. 樣式在邊框處理完之後統一落到單元格上，規格相同的共用一個 POI 樣式
        for (Slot slot : slots.values()) {
            slot.cell.setCellStyle(ctx.getStyle(slot.spec));
        }
        // 5. 列寬、行高
        if (config != null) {
            setColumnAndRow(config, sheet);
        }
    }

    /**
     * 工作表 config.rowhidden（「行號 -> 0」）裡隱藏的行號，升序；行號不合法、超出 xlsx 行範圍的忽略
     */
    private static TreeSet<Integer> hiddenRows(JSONObject sheetObj) {
        // 1. 沒有 config.rowhidden 時沒有隱藏行
        TreeSet<Integer> rows = new TreeSet<>();
        JSONObject config = sheetObj != null && sheetObj.get(KEY_CONFIG) instanceof Map ? sheetObj.getJSONObject(KEY_CONFIG) : null;
        JSONObject rowHidden = config != null ? toJson(config.get(KEY_ROW_HIDDEN)) : null;
        if (rowHidden == null) {
            return rows;
        }
        // 2. 鍵是行號（值固定為 0，不看）；不是整數、負數、超出 xlsx 行範圍的忽略
        for (String k : rowHidden.keySet()) {
            Integer rowIndex = toInt(k);
            if (rowIndex != null && rowIndex >= 0 && rowIndex <= MAX_ROW_INDEX) {
                rows.add(rowIndex);
            }
        }
        return rows;
    }

    /**
     * 隱藏行（見類註解的差異 11）：已有的行設為隱藏；沒有的行建一個空的隱藏行（不設行高、不建單元格），同流式寫出
     */
    private static void setHiddenRows(Sheet sheet, TreeSet<Integer> hiddenRows) {
        for (int rowIndex : hiddenRows) {
            Row row = sheet.getRow(rowIndex) != null ? sheet.getRow(rowIndex) : sheet.createRow(rowIndex);
            row.setZeroHeight(true);
        }
    }

    /**
     * 工作表名稱：去掉 Excel 不允許的字元；為空時用 sheet{序號}；重名時追加 (1)、(2)，總長不超過 31
     */
    private static String uniqueSheetName(Workbook wb, Object rawName, int sheetIndex) {
        // 1. 修正非法字元，空名稱用預設名
        String name = rawName == null ? "sheet" + sheetIndex : rawName.toString();
        name = WorkbookUtil.createSafeSheetName(name);
        if (name.trim().isEmpty()) {
            name = "sheet" + sheetIndex;
        }
        // 2. 與已有工作表重名時追加序號，截斷字首保證不超長
        String candidate = name;
        for (int i = 1; wb.getSheetIndex(candidate) >= 0; i++) {
            String suffix = "(" + i + ")";
            candidate = name.substring(0, Math.min(name.length(), MAX_SHEET_NAME_LENGTH - suffix.length())) + suffix;
        }
        return candidate;
    }

    // ========== 單元格 ==========

    /**
     * 建立單元格：寫入值、值格式，並把字型、背景、對齊、旋轉、換行記到樣式規格；有公式時寫公式
     */
    private static void createCell(Context ctx, Sheet sheet, Row row, JSONObject cellObj, Map<Long, Slot> slots) {
        // 1. 列號超界的單元格跳過
        Integer c = toInt(cellObj.get(KEY_COLUMN));
        if (c == null || c < 0 || c > MAX_COLUMN_INDEX) {
            return;
        }
        // 2. v 為空、字串或其他簡單值：直接寫值，不帶樣式
        Cell cell = row.createCell(c);
        Object obj = cellObj.get(KEY_VALUE);
        if (obj == null) {
            return;
        }
        if (obj instanceof String) {
            // v 直接是字串
            if (!((String) obj).isEmpty()) {
                cell.setCellValue((String) obj);
            }
            return;
        }
        if (!(obj instanceof Map)) {
            writeDefault(cell, obj);
            return;
        }
        // 3. v 是值物件：登記樣式規格，再按各欄位設定
        JSONObject v = toJson(obj);
        StyleSpec spec = new StyleSpec();
        if (!ctx.formulaStylesOnly || StrUtil.isNotEmpty(getString(v, "f"))) {
            slots.put(slotKey(row.getRowNum(), c), new Slot(cell, spec));
        }

        // mc 合併單元格
        if (v.containsKey(KEY_MERGE_CELL) && v.get(KEY_MERGE_CELL) instanceof Map) {
            JSONObject mc = v.getJSONObject(KEY_MERGE_CELL);
            if (mc.containsKey(KEY_ROW_SPAN) && mc.containsKey(KEY_COLUMN_SPAN)) {
                // 合併的第一個單元格
                if (mc.containsKey(KEY_ROW) && mc.containsKey(KEY_COLUMN)) {
                    addMergedRegion(sheet, getInt(mc, KEY_ROW), getInt(mc, KEY_COLUMN), getInt(mc, KEY_ROW_SPAN),
                            getInt(mc, KEY_COLUMN_SPAN));
                }
            } else {
                // 不是合併的第一個單元格
                return;
            }
        }
        // 值與值格式（ct）
        setValueAndFormat(ctx, cell, spec, v);
        // 字型
        setFont(spec, v);
        // bg 背景顏色
        if (v.containsKey("bg")) {
            int rgb = parseColor(getString(v, "bg"));
            if (rgb >= 0) {
                spec.bg = rgb;
            }
        }
        // vt 垂直對齊（0=居中，1=上，2=下），預設居中
        if (v.containsKey("vt")) {
            Integer vt = getInt(v, "vt");
            if (vt != null && vt >= 0 && vt <= 2) {
                spec.vertical = vt == 1 ? VerticalAlignment.TOP : vt == 2 ? VerticalAlignment.BOTTOM : VerticalAlignment.CENTER;
            }
        } else {
            spec.vertical = VerticalAlignment.CENTER;
        }
        // ht 水平對齊（0=居中，1=左對齊，2=右對齊），預設左對齊
        if (v.containsKey("ht")) {
            Integer ht = getInt(v, "ht");
            if (ht != null && ht >= 0 && ht <= 2) {
                spec.horizontal = ht == 0 ? HorizontalAlignment.CENTER : ht == 1 ? HorizontalAlignment.LEFT : HorizontalAlignment.RIGHT;
            }
        } else {
            spec.horizontal = ctx.implicitHorizontal;
        }
        // tr 文字旋轉（0=0，1=45，2=-45，3=豎排文字，4=90，5=-90）
        if (v.containsKey("tr")) {
            Integer tr = getInt(v, "tr");
            if (tr != null) {
                spec.rotation = rotation(tr);
            }
        }
        // tb 文字換行：0 截斷、1 溢位、2 自動換行；沒有設定 tb、文字裡帶換行時自動換行，見類註解的差異 13
        if (v.containsKey("tb")) {
            Integer tb = getInt(v, "tb");
            if (tb != null) {
                spec.wrap = tb >= 2;
            }
        } else if (cell.getCellType() == CellType.STRING && AjExcelPreviewUtil.lineBreaks(cell.getStringCellValue()) > 0) {
            spec.wrap = true;
        }
        // f 公式
        String formula = getString(v, "f");
        if (formula != null && !formula.isEmpty()) {
            try {
                // 先清掉前面寫入的值：設計器裡存的公式結果是對著未展開的佔位符算出來的（0、#VALUE!），
                // 不清的話 POI 會把它留作公式的快取值；快取值由 toXlsxBytes 展開資料後重新計算
                cell.setBlank();
                cell.setCellFormula(formula.startsWith("=") ? formula.substring(1) : formula);
            } catch (RuntimeException ex) {
                // POI 無法解析的公式：同無法計算的公式顯示 FORMULA_FAILED_ERROR，不保留設計器存的舊結果（它是對著未展開的資料算的）
                log.warn("[createCell][公式({}) 無法解析，顯示為 {}：{}]", formula, FORMULA_FAILED_ERROR.getString(), ex.getMessage());
                cell.setCellErrorValue(FORMULA_FAILED_ERROR.getCode());
            }
        }
    }

    /**
     * 新增合併區域：單格、超界的區域跳過；與已有區域重疊時 POI 會報錯，記日誌後跳過
     */
    private static void addMergedRegion(Sheet sheet, Integer r, Integer c, Integer rs, Integer cs) {
        // 1. 驗證區域：取值不全、只有一格、超出 Excel 行列上限都不合並
        if (r == null || c == null || rs == null || cs == null || rs < 1 || cs < 1 || (rs == 1 && cs == 1)) {
            return;
        }
        int lastRow = r + rs - 1;
        int lastCol = c + cs - 1;
        if (r < 0 || c < 0 || lastRow > MAX_ROW_INDEX || lastCol > MAX_COLUMN_INDEX) {
            return;
        }
        // 2. 新增
        try {
            sheet.addMergedRegion(new CellRangeAddress(r, lastRow, c, lastCol));
        } catch (RuntimeException ex) { // 與已有合併區域重疊
            log.warn("[addMergedRegion][合併區域({},{},{},{}) 無效，已忽略：{}]", r, c, rs, cs, ex.getMessage());
        }
    }

    /**
     * 設定單元格的值與值格式（ct.fa、ct.t）：t 取值 s 字串、d 日期、b 邏輯、n 數值、u/g 常規、e 錯誤
     */
    private static void setValueAndFormat(Context ctx, Cell cell, StyleSpec spec, JSONObject v) {
        // 1. 沒有值的富文字：寫入 ct.s 各段拼成的完整文字，並自動換行，見類註解的差異 7
        List<JSONObject> runs = getInlineRuns(v);
        if (!runs.isEmpty()) {
            cell.setCellValue(buildRichText(ctx, v, runs));
            spec.wrap = true;
            return;
        }
        // 2. 沒有值格式（ct.fa、ct.t）：按值本身的型別寫入
        boolean hasValue = v.containsKey(KEY_VALUE);
        Object value = hasValue && v.get(KEY_VALUE) != null ? v.get(KEY_VALUE) : "";
        JSONObject ct = v.get("ct") instanceof Map ? v.getJSONObject("ct") : null;
        String fa = ct == null ? null : getString(ct, "fa");
        String t = ct == null ? null : getString(ct, "t");
        if (fa == null || t == null) {
            if (hasValue) {
                writeDefault(cell, value);
            }
            return;
        }
        // 3. 按值型別 t 寫入值，格式 fa 是內建格式時用內建編號，否則作為自定義格式
        Integer builtin = NUMBER_FORMAT_MAP.get(fa.toLowerCase());
        switch (t) {
            case "s": // 字串：數字也轉成文字
                if (hasValue) {
                    cell.setCellValue(value instanceof Number
                            ? NumberToTextConverter.toText(((Number) value).doubleValue()) : value.toString());
                }
                spec.builtinFormat = builtin != null ? builtin : 0;
                break;
            case "d": { // 日期
                Date date = hasValue ? parseDate(v, value) : null;
                if (date != null) {
                    cell.setCellValue(date);
                    spec.customFormat = fa;
                } else {
                    if (hasValue) {
                        writeDefault(cell, value);
                    }
                    spec.builtinFormat = builtin != null ? builtin : 0;
                }
                break;
            }
            case "b": // 邏輯
                if (hasValue) {
                    cell.setCellValue(toBoolean(value));
                }
                setFormat(spec, builtin, fa);
                break;
            case "e": // 錯誤：值是錯誤文字（如 #N/A）時寫成對應的錯誤，認不出的寫 #VALUE!
                if (hasValue) {
                    cell.setCellErrorValue(toFormulaError(value).getCode());
                }
                setFormat(spec, builtin, fa);
                break;
            case "n": // 數值：數字、以及資料集展開出來的數字文字寫成數值（源寫成文字，公式無法對其求和），其他保持文字
                if (hasValue) {
                    Double number = value instanceof String ? toNumber((String) value) : null;
                    if (number != null) {
                        cell.setCellValue(number);
                    } else {
                        writeDefault(cell, value);
                    }
                }
                setFormat(spec, builtin, fa);
                break;
            case "u":
            case "g": // 常規
                if (hasValue) {
                    writeDefault(cell, value);
                }
                setFormat(spec, builtin, fa);
                break;
            default:
                if (hasValue) {
                    writeDefault(cell, value);
                }
                break;
        }
    }

    /**
     * 取得富文字的各段：只在 v.v 預設、為 null 或空白時取 ct.s（形如 {"ct":{"s":[{"v":"文字","bl":1}],"t":"inlineStr"}}），
     * 跳過不是物件的段
     *
     * @return 各段；有值或不是富文字時為空列表
     */
    private static List<JSONObject> getInlineRuns(JSONObject v) {
        Object ct = v.get(KEY_CELL_TYPE);
        Object inline = ct instanceof Map ? ((Map<?, ?>) ct).get(KEY_INLINE_STRINGS) : null;
        if (!(inline instanceof List) || !AjExcelSheetExpander.isBlank(v.getString(KEY_VALUE))) {
            return Collections.emptyList();
        }
        List<JSONObject> runs = new ArrayList<>();
        for (Object item : (List<?>) inline) {
            JSONObject run = toJson(item);
            if (run != null) {
                runs.add(run);
            }
        }
        return runs;
    }

    /**
     * 富文字各段拼成的文字；各段字型按單元格字型疊加該段的 ff、fc、fs、bl、it、cl、ul，複用樣式規格的字型快取
     */
    private static XSSFRichTextString buildRichText(Context ctx, JSONObject v, List<JSONObject> runs) {
        // 1. 拼接文字，記下各段的起止位置
        StringBuilder text = new StringBuilder();
        int[] ends = new int[runs.size()];
        for (int i = 0; i < runs.size(); i++) {
            Object runValue = runs.get(i).get(KEY_VALUE);
            if (runValue != null) {
                text.append(runValue);
            }
            ends[i] = text.length();
        }
        // 2. 各段設定字型
        XSSFRichTextString richText = new XSSFRichTextString(text.toString());
        int start = 0;
        for (int i = 0; i < runs.size(); i++) {
            if (ends[i] > start) {
                StyleSpec runSpec = new StyleSpec();
                setFont(runSpec, v);
                setFont(runSpec, runs.get(i));
                richText.applyFont(start, ends[i], ctx.getFont(runSpec));
            }
            start = ends[i];
        }
        return richText;
    }

    /**
     * @return 純十進位制數字文字（最多 15 位有效數字，不會丟精度）對應的數值；其他返回 null
     */
    private static Double toNumber(String text) {
        String trimmed = text.trim();
        if (!trimmed.matches("-?\\d+(\\.\\d+)?") || trimmed.replace("-", "").replace(".", "").length() > 15) {
            return null;
        }
        return Double.valueOf(trimmed);
    }

    private static void writeDefault(Cell cell, Object value) {
        if (value instanceof Number) {
            cell.setCellValue(((Number) value).doubleValue());
        } else {
            cell.setCellValue(value.toString());
        }
    }

    private static void setFormat(StyleSpec spec, Integer builtin, String fa) {
        if (builtin != null) {
            spec.builtinFormat = builtin;
        } else {
            spec.customFormat = fa;
        }
    }

    private static boolean toBoolean(Object value) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof Number) {
            return ((Number) value).doubleValue() != 0;
        }
        return "true".equalsIgnoreCase(String.valueOf(value).trim());
    }

    /**
     * 解析日期：優先取顯示值 m，其次取 v；含 "-" 按日期時間或日期解析，否則按 Excel 序列值解析，同源
     */
    private static Date parseDate(JSONObject v, Object value) {
        String text = v.get(KEY_DISPLAY) instanceof String ? (String) v.get(KEY_DISPLAY) : "";
        if (text.isEmpty()) {
            text = value.toString();
        }
        if (text.isEmpty()) {
            return null;
        }
        if (text.contains("-")) {
            return text.contains(":") ? parseDate("yyyy-MM-dd HH:mm:ss", text) : parseDate("yyyy-MM-dd", text);
        }
        try {
            double serial = Double.parseDouble(text);
            String formatted = serialToString(serial);
            return text.contains(".") ? parseDate("yyyy-MM-dd", formatted) : parseDate("yyyy-MM-dd HH:mm:ss", formatted);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Date parseDate(String pattern, String text) {
        try {
            return new SimpleDateFormat(pattern).parse(text);
        } catch (ParseException ex) {
            return null;
        }
    }

    private static String serialToString(double serial) {
        int wholeDays = (int) Math.floor(serial);
        int millisInDay = (int) ((serial - wholeDays) * 24 * 60 * 60 * 1000L + 0.5);
        Calendar calendar = new GregorianCalendar();
        // Excel 認為 1900-02-29 存在：3 月 1 日之前要調整
        int dayAdjust = wholeDays < 61 ? 0 : -1;
        calendar.set(1900, 0, wholeDays + dayAdjust, 0, 0, 0);
        calendar.set(Calendar.MILLISECOND, millisInDay);
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(calendar.getTime());
    }

    private static void setFont(StyleSpec spec, JSONObject v) {
        // ff 字型：數字編號或名稱
        Object ff = v.get("ff");
        if (ff instanceof Number) {
            spec.fontName = FONT_NAMES.get(((Number) ff).intValue());
        } else if (ff instanceof String && !((String) ff).isEmpty()) {
            Integer index = NumberUtil.isInteger((String) ff) ? Integer.valueOf((String) ff) : null;
            spec.fontName = index != null && FONT_NAMES.containsKey(index) ? FONT_NAMES.get(index) : (String) ff;
        }
        // fc 字型顏色
        if (v.containsKey("fc")) {
            int rgb = parseColor(getString(v, "fc"));
            if (rgb >= 0) {
                spec.fontColor = rgb;
            }
        }
        if (v.containsKey("bl")) {
            Integer bl = getInt(v, "bl");
            spec.bold = bl != null && bl == 1;
        }
        if (v.containsKey("it")) {
            Integer it = getInt(v, "it");
            spec.italic = it != null && it == 1;
        }
        if (v.containsKey("fs")) {
            Integer fs = getInt(v, "fs");
            if (fs != null && fs > 0 && fs <= 409) {
                spec.fontSize = fs.shortValue();
            }
        }
        if (v.containsKey("cl")) {
            Integer cl = getInt(v, "cl");
            spec.strike = cl != null && cl == 1;
        }
        if (v.containsKey("ul")) {
            Integer ul = getInt(v, "ul");
            spec.underline = ul != null && ul == 1;
        }
    }

    private static short rotation(int tr) {
        switch (tr) {
            case 1:
                return 45;
            case 2:
                return -45;
            case 3:
                return 255;
            case 4:
                return 90;
            case 5:
                return -90;
            default:
                return 0;
        }
    }

    // ========== 邊框 ==========

    /**
     * 處理 config.borderInfo：rangeType 為 cell 是單個單元格，為 range 是選區
     */
    private static void applyBorders(Sheet sheet, JSONArray borderInfo, Map<Long, Slot> slots) {
        // 單條邊框資訊不合法時跳過，不影響其他
        for (int i = 0; i < borderInfo.size(); i++) {
            JSONObject info = toJson(borderInfo.get(i));
            if (info != null) {
                applyBorder(sheet, info, slots, -1);
            }
        }
    }

    /**
     * 疊加一條邊框資訊；不合法時跳過並記日誌
     *
     * @param onlyRow 只處理這一行（流式寫出逐行疊加）；為 -1 時處理全部行
     */
    private static void applyBorder(Sheet sheet, JSONObject info, Map<Long, Slot> slots, int onlyRow) {
        String rangeType = String.valueOf(info.get("rangeType"));
        try {
            if ("cell".equals(rangeType)) {
                applyCellBorder(sheet, info, slots, onlyRow);
            } else if ("range".equals(rangeType)) {
                applyRangeBorder(sheet, info, slots, onlyRow);
            }
        } catch (RuntimeException ex) { // 邊框資訊不合法，跳過
            log.warn("[applyBorders][邊框資訊({}) 不合法，已忽略：{}]", info, ex.getMessage());
        }
    }

    /**
     * 單個單元格的邊框：value 裡分別給出左（l）、右（r）、上（t）、下（b）四條邊的樣式和顏色
     */
    private static void applyCellBorder(Sheet sheet, JSONObject info, Map<Long, Slot> slots, int onlyRow) {
        // 1. 定位單元格，必要時建立
        JSONObject value = info.getJSONObject("value");
        if (value == null) {
            return;
        }
        Integer rowIndex = getInt(value, "row_index");
        Integer colIndex = getInt(value, "col_index");
        if (onlyRow >= 0 && (rowIndex == null || rowIndex != onlyRow)) {
            return;
        }
        Slot slot = ensureSlot(sheet, rowIndex, colIndex, slots);
        if (slot == null) {
            return;
        }
        // 2. 四條邊依次設定；樣式編號非法的邊跳過
        String[] sides = {"l", "r", "t", "b"};
        for (int side = 0; side < sides.length; side++) {
            JSONObject border = value.get(sides[side]) instanceof Map ? value.getJSONObject(sides[side]) : null;
            if (border == null) {
                continue;
            }
            BorderStyle style = borderStyle(getInt(border, "style"));
            if (style == null) {
                continue;
            }
            slot.spec.borders()[side].style = style;
            int rgb = parseColor(getString(border, "color"));
            if (rgb >= 0) {
                slot.spec.borders()[side].color = rgb;
            }
        }
    }

    /**
     * 選區邊框：對選區第一個範圍內的每個單元格，按 borderType（全部、外框、內部、左右上下、清除）設定相應的邊；
     * 選區不限大小（同源），只擷取在 xlsx 行列範圍內的部分
     */
    private static void applyRangeBorder(Sheet sheet, JSONObject info, Map<Long, Slot> slots, int onlyRow) {
        // 1. 解析樣式、顏色和選區範圍
        BorderStyle style = borderStyle(getInt(info, "style"));
        String borderType = info.getString("borderType");
        int color = parseColor(info.getString("color"));
        JSONArray ranges = info.getJSONArray("range");
        if (borderType == null || ranges == null || ranges.isEmpty()) {
            return;
        }
        JSONObject range = toJson(ranges.get(0));
        JSONArray rowList = range.getJSONArray("row");
        JSONArray columnList = range.getJSONArray("column");
        int firstRow = rowList.getIntValue(0);
        int lastRow = rowList.getIntValue(rowList.size() - 1);
        int firstCol = columnList.getIntValue(0);
        int lastCol = columnList.getIntValue(columnList.size() - 1);
        // 2. 逐個單元格設定邊：外框只設在選區邊緣，內部橫豎線只設在非最後一行、一列；超出 xlsx 行列範圍的部分不遍歷；
        //    只處理一行時只遍歷這一行
        int startRow = Math.max(firstRow, 0);
        int endRow = Math.min(lastRow, MAX_ROW_INDEX);
        if (onlyRow >= 0) {
            startRow = Math.max(startRow, onlyRow);
            endRow = Math.min(endRow, onlyRow);
        }
        int endCol = Math.min(lastCol, MAX_COLUMN_INDEX);
        for (int row = startRow; row <= endRow; row++) {
            for (int col = Math.max(firstCol, 0); col <= endCol; col++) {
                Slot slot = ensureSlot(sheet, row, col, slots);
                if (slot == null) {
                    continue;
                }
                Border[] borders = slot.spec.borders(); // 左、右、上、下，同 applyCellBorder 的 l、r、t、b
                if ("border-left".equals(borderType) || "border-all".equals(borderType)) {
                    borders[0].set(style, color);
                }
                if ("border-right".equals(borderType) || "border-all".equals(borderType)) {
                    borders[1].set(style, color);
                }
                if ("border-top".equals(borderType) || "border-all".equals(borderType)) {
                    borders[2].set(style, color);
                }
                if ("border-bottom".equals(borderType) || "border-all".equals(borderType)) {
                    borders[3].set(style, color);
                }
                if ("border-outside".equals(borderType)) {
                    if (row == firstRow) {
                        borders[2].set(style, color);
                    }
                    if (col == firstCol) {
                        borders[0].set(style, color);
                    }
                    if (row == lastRow) {
                        borders[3].set(style, color);
                    }
                    if (col == lastCol) {
                        borders[1].set(style, color);
                    }
                }
                if (("border-horizontal".equals(borderType) || "border-inside".equals(borderType)) && row < lastRow) {
                    borders[3].set(style, color); // 內部橫線
                }
                if (("border-vertical".equals(borderType) || "border-inside".equals(borderType)) && col < lastCol) {
                    borders[1].set(style, color); // 內部豎線
                }
                if ("border-none".equals(borderType)) {
                    for (Border border : borders) {
                        border.style = BorderStyle.NONE;
                    }
                }
            }
        }
    }

    /**
     * 取得（必要時建立）指定位置的單元格和樣式規格；源會直接改單元格的共用樣式，這裡改單元格自己的規格
     */
    private static Slot ensureSlot(Sheet sheet, Integer rowIndex, Integer colIndex, Map<Long, Slot> slots) {
        // 1. 超界返回 null；已登記過的直接返回
        if (rowIndex == null || colIndex == null || rowIndex < 0 || rowIndex > MAX_ROW_INDEX
                || colIndex < 0 || colIndex > MAX_COLUMN_INDEX) {
            return null;
        }
        long key = slotKey(rowIndex, colIndex);
        Slot slot = slots.get(key);
        if (slot != null) {
            return slot;
        }
        // 2. 邊框落在沒有內容的位置：建立行、單元格，登記一個空的樣式規格
        Row row = sheet.getRow(rowIndex);
        if (row == null) {
            row = sheet.createRow(rowIndex);
        }
        Cell cell = row.getCell(colIndex);
        if (cell == null) {
            cell = row.createCell(colIndex);
        }
        slot = new Slot(cell, new StyleSpec());
        slots.put(key, slot);
        return slot;
    }

    /**
     * Luckysheet 的邊框樣式編號與 POI 的 BorderStyle 編號一致，直接轉換
     *
     * @return 邊框樣式；為空或編號非法時返回 null
     */
    private static BorderStyle borderStyle(Integer code) {
        if (code == null) {
            return null;
        }
        try {
            return BorderStyle.valueOf(code.shortValue());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    // ========== 列寬、行高 ==========

    /**
     * 列寬、行高：config.columnlen、config.rowlen 是「列號或行號 -> 畫素」
     */
    private static void setColumnAndRow(JSONObject config, Sheet sheet) {
        // 1. 列寬，不超過 POI 上限
        setColumnWidths(config, sheet);
        // 2. 行高，只設定已有的行，不超過 Excel 上限 409 磅
        if (config.get("rowlen") instanceof Map) {
            JSONObject rowLen = config.getJSONObject("rowlen");
            for (String k : rowLen.keySet()) {
                Integer rowIndex = toInt(k);
                Row row = rowIndex == null ? null : sheet.getRow(rowIndex);
                if (row != null) {
                    setRowHeight(row, rowLen.get(k));
                }
            }
        }
    }

    /**
     * 列寬：config.columnlen 是「列號 -> 畫素」，同源畫素值乘以 32 近似為列寬單位，不超過 POI 上限
     */
    private static void setColumnWidths(JSONObject config, Sheet sheet) {
        if (config.get("columnlen") instanceof Map) {
            JSONObject columnLen = config.getJSONObject("columnlen");
            for (String k : columnLen.keySet()) {
                Integer col = toInt(k);
                Integer len = toInt(columnLen.get(k));
                if (col != null && len != null && col >= 0 && col <= MAX_COLUMN_INDEX) {
                    sheet.setColumnWidth(col, Math.max(0, Math.min(len * 32, MAX_COLUMN_WIDTH)));
                }
            }
        }
    }

    /**
     * 行高：config.rowlen 裡這一行的畫素值為正數時設定，不超過 Excel 上限 409 磅
     */
    private static void setRowHeight(Row row, Object rawLen) {
        Integer len = toInt(rawLen);
        if (row != null && len != null && len > 0) {
            row.setHeightInPoints(Math.min(len, 409));
        }
    }

    /**
     * 流式寫出用：config.rowlen 按行號歸一，口徑同 {@link #setColumnAndRow}：鍵按 toInt 解析（相容 "0.0"、"00"、"4px" 等舊存法），
     * 只收正數的行高；同一行號有多個鍵時取遍歷順序上最後一個有效值，同記憶體寫出逐個設定、後設的覆蓋先設的
     */
    private static Map<Integer, Integer> rowHeights(JSONObject config) {
        Map<Integer, Integer> heights = new HashMap<>();
        JSONObject rowLen = config != null && config.get("rowlen") instanceof Map ? config.getJSONObject("rowlen") : null;
        if (rowLen == null) {
            return heights;
        }
        for (String k : rowLen.keySet()) {
            Integer rowIndex = toInt(k);
            Integer len = toInt(rowLen.get(k));
            if (rowIndex != null && len != null && len > 0) {
                heights.put(rowIndex, len);
            }
        }
        return heights;
    }

    // ========== 圖片 ==========

    /**
     * 寫入各工作表插入的圖片（上游跟進 UP-06；源匯出 xlsx、PDF 都不寫圖片，與預覽不一致）。圖片在工作表 JSON 的 images 裡，
     * 位置、大小是預覽裡的畫素，與單元格的展開無關，預覽也按這個畫素位置顯示
     *
     * 1. 來源：data: 嵌入的 base64（設計器插入、匯入 xlsx 時 Luckysheet 的預設存法）直接解碼；其他地址只交給 imageReader
     *    （服務端傳入宿主檔案服務登記過的檔案，見 AjDashboardImageUtils），這裡不按地址發起任何下載。按檔案頭只認 PNG、JPEG、GIF
     * 2. 位置：左上角按預覽的列寬、行高（每格另加 1 畫素網格線，隱藏的行列不佔位，同 Luckysheet）換算成所在單元格及格內的比例，
     *    再落到 xlsx 的列寬、行高上；大小按預覽的畫素原樣換算，不隨 xlsx 列寬、行高與預覽的差別拉伸。
     *    裁剪過的圖片（crop 與 default 大小不同）按可見區域擺放，並寫入裁剪比例，同 Luckysheet 的顯示
     * 3. 單張圖片讀不到、格式不支援或位置資料有誤時跳過並記日誌，不中斷匯出
     *
     * PDF 不畫圖片，同源與已驗收的 PDF 版面
     */
    private static void writeImages(XSSFWorkbook workbook, List<JSONObject> sheets, Function<String, byte[]> imageReader) {
        if (sheets == null) {
            return;
        }
        // 第 i 個工作表 JSON 對應工作簿的第 i 個工作表，見 buildWorkbook
        for (int i = 0; i < sheets.size() && i < workbook.getNumberOfSheets(); i++) {
            JSONObject sheetObj = sheets.get(i);
            JSONObject images = sheetObj == null ? null : toJson(sheetObj.get(KEY_IMAGES));
            if (images == null || images.isEmpty()) {
                continue;
            }
            XSSFSheet sheet = workbook.getSheetAt(i);
            JSONObject config = sheetObj.get(KEY_CONFIG) instanceof Map ? sheetObj.getJSONObject(KEY_CONFIG) : new JSONObject();
            PreviewAxis columns = new PreviewAxis(toJson(config.get("columnlen")), toJson(config.get("colhidden")),
                    ObjectUtil.defaultIfNull(toInt(sheetObj.get("defaultColWidth")), PREVIEW_DEFAULT_COLUMN_WIDTH), MAX_COLUMN_INDEX);
            PreviewAxis rows = new PreviewAxis(toJson(config.get("rowlen")), toJson(config.get("rowhidden")),
                    ObjectUtil.defaultIfNull(toInt(sheetObj.get("defaultRowHeight")), PREVIEW_DEFAULT_ROW_HEIGHT), MAX_ROW_INDEX);
            for (Map.Entry<String, Object> entry : images.entrySet()) {
                try {
                    writeImage(workbook, sheet, columns, rows, toJson(entry.getValue()), imageReader);
                } catch (RuntimeException ex) {
                    log.warn("[writeImages][工作表({}) 圖片({}) 寫入失敗，已跳過：{}]", sheet.getSheetName(), entry.getKey(), ex.getMessage());
                }
            }
        }
    }

    /**
     * 寫入一張圖片，見 {@link #writeImages}；資料不完整、讀不到或格式不支援時跳過
     */
    private static void writeImage(XSSFWorkbook workbook, XSSFSheet sheet, PreviewAxis columns, PreviewAxis rows,
                                   JSONObject image, Function<String, byte[]> imageReader) {
        // 1. 位置、大小：預設是整張圖片；裁剪過時取可見區域，同 Luckysheet 的 getImgItemParam
        JSONObject box = image == null ? null : toJson(image.get("default"));
        JSONObject crop = image == null ? null : toJson(image.get("crop"));
        Double left = box == null ? null : toDouble(box.get("left"));
        Double top = box == null ? null : toDouble(box.get("top"));
        Double width = box == null ? null : toDouble(box.get("width"));
        Double height = box == null ? null : toDouble(box.get("height"));
        if (left == null || top == null || width == null || height == null || width <= 0 || height <= 0) {
            return;
        }
        double cropLeft = 0;
        double cropTop = 0;
        double visibleWidth = width;
        double visibleHeight = height;
        Double cropWidth = crop == null ? null : toDouble(crop.get("width"));
        Double cropHeight = crop == null ? null : toDouble(crop.get("height"));
        boolean cropped = cropWidth != null && cropHeight != null && cropWidth > 0 && cropHeight > 0
                && (!cropWidth.equals(width) || !cropHeight.equals(height));
        if (cropped) {
            cropLeft = ObjectUtil.defaultIfNull(toDouble(crop.get("offsetLeft")), 0d);
            cropTop = ObjectUtil.defaultIfNull(toDouble(crop.get("offsetTop")), 0d);
            visibleWidth = cropWidth;
            visibleHeight = cropHeight;
        }
        // 2. 圖片內容：嵌入的直接解碼，其他地址交給 imageReader；按檔案頭判斷格式
        byte[] content = readImage(image.getString("src"), imageReader);
        int pictureType = content == null ? -1 : pictureType(content);
        if (pictureType < 0) {
            log.warn("[writeImage][工作表({}) 的圖片讀不到或格式不支援（只寫 PNG、JPEG、GIF），已跳過]", sheet.getSheetName());
            return;
        }

        // 3. 錨點：左上角落在預覽的哪一格、格內比例，換算到 xlsx 的單元格；右下角按畫素大小在 xlsx 的列寬、行高上走出
        double x = Math.max(0, left + cropLeft);
        double y = Math.max(0, top + cropTop);
        int col1 = columns.indexOf(x);
        int row1 = rows.indexOf(y);
        long dx1 = Math.round(columns.fraction(x, col1) * columnWidthEmu(sheet, col1));
        long dy1 = Math.round(rows.fraction(y, row1) * rowHeightEmu(sheet, row1));
        long[] colEnd = walkColumns(sheet, col1, dx1 + Math.round(visibleWidth * Units.EMU_PER_PIXEL));
        long[] rowEnd = walkRows(sheet, row1, dy1 + Math.round(visibleHeight * Units.EMU_PER_PIXEL));
        XSSFClientAnchor anchor = new XSSFClientAnchor((int) dx1, (int) dy1, (int) colEnd[1], (int) rowEnd[1],
                col1, row1, (int) colEnd[0], (int) rowEnd[0]);
        XSSFPicture picture = sheet.createDrawingPatriarch().createPicture(anchor, workbook.addPicture(content, pictureType));
        // 4. 裁剪比例：單位是 1/1000 個百分點，分別是左、上、右、下被裁掉的部分佔原圖的比例
        if (cropped) {
            CTRelativeRect rect = picture.getCTPicture().getBlipFill().addNewSrcRect();
            rect.setL((int) Math.round(cropLeft / width * 100_000));
            rect.setT((int) Math.round(cropTop / height * 100_000));
            rect.setR((int) Math.round((width - cropLeft - visibleWidth) / width * 100_000));
            rect.setB((int) Math.round((height - cropTop - visibleHeight) / height * 100_000));
        }
    }

    /**
     * 圖片內容：data:...;base64, 嵌入的直接解碼；其他地址交給 imageReader，沒有時不讀
     *
     * @return 內容；讀不到返回 null
     */
    private static byte[] readImage(String src, Function<String, byte[]> imageReader) {
        if (StrUtil.isBlank(src)) {
            return null;
        }
        String text = src.trim();
        if (StrUtil.startWithIgnoreCase(text, "data:")) {
            int comma = text.indexOf(',');
            if (comma < 0 || !StrUtil.endWithIgnoreCase(text.substring(0, comma), ";base64")) {
                return null;
            }
            try {
                return Base64.getMimeDecoder().decode(text.substring(comma + 1));
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
        return imageReader == null ? null : imageReader.apply(text);
    }

    /**
     * @return 按檔案頭判斷的 POI 圖片型別；不是 PNG、JPEG、GIF 時返回 -1
     */
    private static int pictureType(byte[] content) {
        if (content.length >= 4 && (content[0] & 0xFF) == 0x89 && content[1] == 'P' && content[2] == 'N' && content[3] == 'G') {
            return Workbook.PICTURE_TYPE_PNG;
        }
        if (content.length >= 3 && (content[0] & 0xFF) == 0xFF && (content[1] & 0xFF) == 0xD8 && (content[2] & 0xFF) == 0xFF) {
            return Workbook.PICTURE_TYPE_JPEG;
        }
        if (content.length >= 4 && content[0] == 'G' && content[1] == 'I' && content[2] == 'F' && content[3] == '8') {
            return XSSFWorkbook.PICTURE_TYPE_GIF;
        }
        return -1;
    }

    /**
     * 預覽裡的畫素位置、大小換算成 xlsx 的錨點，同 {@link #writeImage}：左上角按預覽的列寬、行高找到所在單元格及格內比例，
     * 右下角按畫素大小在 xlsx 的列寬、行高上走出
     */
    static XSSFClientAnchor previewAnchor(XSSFSheet sheet, JSONObject sheetObj, double left, double top, double width, double height) {
        JSONObject config = sheetObj.get(KEY_CONFIG) instanceof Map ? sheetObj.getJSONObject(KEY_CONFIG) : new JSONObject();
        PreviewAxis columns = new PreviewAxis(toJson(config.get("columnlen")), toJson(config.get("colhidden")),
                ObjectUtil.defaultIfNull(toInt(sheetObj.get("defaultColWidth")), PREVIEW_DEFAULT_COLUMN_WIDTH), MAX_COLUMN_INDEX);
        PreviewAxis rows = new PreviewAxis(toJson(config.get("rowlen")), toJson(config.get("rowhidden")),
                ObjectUtil.defaultIfNull(toInt(sheetObj.get("defaultRowHeight")), PREVIEW_DEFAULT_ROW_HEIGHT), MAX_ROW_INDEX);
        double x = Math.max(0, left);
        double y = Math.max(0, top);
        int col1 = columns.indexOf(x);
        int row1 = rows.indexOf(y);
        long dx1 = Math.round(columns.fraction(x, col1) * columnWidthEmu(sheet, col1));
        long dy1 = Math.round(rows.fraction(y, row1) * rowHeightEmu(sheet, row1));
        long[] colEnd = walkColumns(sheet, col1, dx1 + Math.round(width * Units.EMU_PER_PIXEL));
        long[] rowEnd = walkRows(sheet, row1, dy1 + Math.round(height * Units.EMU_PER_PIXEL));
        return new XSSFClientAnchor((int) dx1, (int) dy1, (int) colEnd[1], (int) rowEnd[1], col1, row1, (int) colEnd[0], (int) rowEnd[0]);
    }

    private static long columnWidthEmu(Sheet sheet, int col) {
        return Math.round(sheet.getColumnWidthInPixels(col) * Units.EMU_PER_PIXEL);
    }

    private static long rowHeightEmu(Sheet sheet, int rowIndex) {
        Row row = sheet.getRow(rowIndex);
        float points = row != null ? row.getHeightInPoints() : sheet.getDefaultRowHeightInPoints();
        return Math.round(points * Units.EMU_PER_POINT);
    }

    /**
     * 從 col 列的起點向右走過 length（EMU），列寬為 0 的列跳過
     *
     * @return {結束列, 結束列內的偏移}
     */
    private static long[] walkColumns(Sheet sheet, int col, long length) {
        while (col < MAX_COLUMN_INDEX && length > columnWidthEmu(sheet, col)) {
            length -= columnWidthEmu(sheet, col);
            col++;
        }
        return new long[]{col, length};
    }

    /**
     * 從 row 行的起點向下走過 length（EMU）
     *
     * @return {結束行, 結束行內的偏移}
     */
    private static long[] walkRows(Sheet sheet, int row, long length) {
        while (row < MAX_ROW_INDEX && length > rowHeightEmu(sheet, row)) {
            length -= rowHeightEmu(sheet, row);
            row++;
        }
        return new long[]{row, length};
    }

    /**
     * 預覽（Luckysheet）裡一個方向上的格子尺寸：列寬或行高取 columnlen/rowlen，沒有時取預設值（不是數字的 auto 等也按預設值），
     * 每格另佔 1 畫素網格線；隱藏的行列（colhidden/rowhidden）不佔位
     */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class PreviewAxis {

        /**
         * 各格的列寬或行高（columnlen、rowlen），「下標 -> 畫素」；為 null 時都取預設值
         */
        private final JSONObject lengths;
        /**
         * 隱藏的列或行（colhidden、rowhidden），「下標 -> 0」；為 null 時沒有隱藏
         */
        private final JSONObject hidden;
        /**
         * 沒有設定時的列寬或行高，單位：畫素，不含網格線
         */
        private final int defaultLength;
        /**
         * 最大下標（xlsx 的最大列、行下標），按位置找格子時不超過它
         */
        private final int maxIndex;

        /**
         * @return 第 index 格佔的畫素（含網格線），隱藏時為 0
         */
        private int size(int index) {
            String key = String.valueOf(index);
            if (hidden != null && hidden.get(key) != null) {
                return 0;
            }
            Object length = lengths == null ? null : lengths.get(key);
            Integer value = length instanceof Number ? toInt(length) : null;
            return (value != null && value >= 0 ? value : defaultLength) + 1;
        }

        /**
         * @return 畫素位置所在的格子
         */
        private int indexOf(double position) {
            int index = 0;
            double start = 0;
            while (index < maxIndex && start + size(index) <= position) {
                start += size(index);
                index++;
            }
            return index;
        }

        /**
         * @return 畫素位置在第 index 格里的比例，0 ~ 1
         */
        private double fraction(double position, int index) {
            double start = 0;
            for (int i = 0; i < index; i++) {
                start += size(i);
            }
            int size = size(index);
            return size <= 0 ? 0 : Math.min(1, Math.max(0, (position - start) / size));
        }

    }

    // ========== 取值工具 ==========

    /**
     * 轉小數：只認數字，其他返回 null
     */
    private static Double toDouble(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : null;
    }

    /**
     * @return 顏色的 RGB 值；無法解析返回 -1。支援 #rgb、#rrggbb、#aarrggbb、rrggbb、rgb(r, g, b)、rgba(r, g, b, a)
     */
    static int parseColor(String text) {
        if (StrUtil.isBlank(text)) {
            return -1;
        }
        String s = text.trim().toLowerCase();
        try {
            // 1. rgb(r, g, b)、rgba(r, g, b, a)：取前三個分量，透明度忽略
            if (s.startsWith("rgb")) {
                String[] parts = s.substring(s.indexOf('(') + 1, s.indexOf(')')).split(",");
                if (parts.length < 3) {
                    return -1;
                }
                int r = Integer.parseInt(parts[0].trim());
                int g = Integer.parseInt(parts[1].trim());
                int b = Integer.parseInt(parts[2].trim());
                if (r < 0 || r > 255 || g < 0 || g > 255 || b < 0 || b > 255) {
                    return -1;
                }
                return (r << 16) | (g << 8) | b;
            }
            // 2. 十六進位制：#rgb 展開成 6 位，#aarrggbb 去掉透明度
            if (s.startsWith("#")) {
                s = s.substring(1);
            }
            if (s.length() == 3) {
                s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
            } else if (s.length() == 8) {
                s = s.substring(2);
            }
            return s.length() == 6 ? Integer.parseInt(s, 16) : -1;
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    /**
     * @return JSONObject；是普通 Map 時包裝成 JSONObject，其他型別返回 null
     */
    private static JSONObject toJson(Object obj) {
        if (obj instanceof JSONObject) {
            return (JSONObject) obj;
        }
        if (obj instanceof Map) {
            return new JSONObject((Map<String, Object>) obj);
        }
        return null;
    }

    /**
     * @return 值是字串時返回它，其他型別（含數字）返回 null；不同於 fastjson 的 getString 會把數字轉成字串
     */
    private static String getString(JSONObject object, String key) {
        Object value = object.get(key);
        return value instanceof String ? (String) value : null;
    }

    /**
     * 沒有、無法轉換返回 null；相容 "12px"、"12.0"
     */
    private static Integer getInt(JSONObject object, String key) {
        return toInt(object.get(key));
    }

    /**
     * 轉整數：數字取整；文字去掉 px 後按小數解析再取整；無法轉換返回 null
     */
    private static Integer toInt(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return (int) Double.parseDouble(value.toString().replace("px", "").trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /**
     * 單元格位置的鍵：行號 * 16384 + 列號，Excel 最多 16384 列，不會衝突
     */
    private static long slotKey(int row, int col) {
        return row * 16384L + col;
    }

    // ========== 樣式 ==========

    /**
     * 一個單元格與它的樣式規格；規格在邊框處理完之後才轉成 POI 樣式
     */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class Slot {

        /**
         * 單元格
         */
        private final Cell cell;
        /**
         * 樣式規格，邊框處理完之後轉成 POI 樣式
         */
        private final StyleSpec spec;

    }

    /**
     * 一條邊：樣式為 null 表示未設定，顏色 -1 表示未設定
     */
    private static final class Border {

        /**
         * 邊框樣式；null 表示未設定
         */
        private BorderStyle style;
        /**
         * 邊框顏色（RGB）；-1 表示未設定
         */
        private int color = -1;

        /**
         * 疊加設定：樣式、顏色只在給出時覆蓋，選區邊框多次疊加到同一條邊時不會被空值清掉
         */
        private void set(BorderStyle style, int color) {
            if (style != null) {
                this.style = style;
            }
            if (color >= 0) {
                this.color = color;
            }
        }

    }

    /**
     * 一個單元格的樣式規格；規格相同的單元格共用一個 POI 樣式
     */
    private static final class StyleSpec {

        /**
         * 共用的 4 條未設定的邊，見 {@link #bordersOrUnset()}
         */
        private static final Border[] UNSET_BORDERS = {new Border(), new Border(), new Border(), new Border()};

        /**
         * 內建的值格式編號（ct.fa 是內建格式時，0 為常規）；customFormat 有值時以 customFormat 為準
         */
        private Integer builtinFormat;
        /**
         * 自定義的值格式（ct.fa 不是內建格式、日期等）；為 null 時用 builtinFormat
         */
        private String customFormat;
        /**
         * 字型名稱（ff）；為 null 時用 POI 預設字型
         */
        private String fontName;
        /**
         * 字型顏色（fc，RGB）；-1 表示未設定
         */
        private int fontColor = -1;
        /**
         * 是否加粗（bl）
         */
        private boolean bold;
        /**
         * 是否斜體（it）
         */
        private boolean italic;
        /**
         * 是否刪除線（cl）
         */
        private boolean strike;
        /**
         * 是否下劃線（ul）
         */
        private boolean underline;
        /**
         * 字號（fs）；為 null 時用 Context#implicitFontSize，再沒有時用 POI 預設字號
         */
        private Short fontSize;
        /**
         * 背景顏色（bg，RGB）；-1 表示未設定
         */
        private int bg = -1;
        /**
         * 垂直對齊（vt），沒有 vt 時居中；vt 不合法時為 null
         */
        private VerticalAlignment vertical;
        /**
         * 水平對齊（ht），沒有 ht 時為 Context#implicitHorizontal
         */
        private HorizontalAlignment horizontal;
        /**
         * 文字旋轉角度（tr，見 rotation）；null 表示未設定
         */
        private Short rotation;
        /**
         * 是否自動換行（tb，或文字裡帶換行，見類註解的差異 13）；null 表示未設定
         */
        private Boolean wrap;
        /**
         * 四條邊：左、右、上、下；沒有設定邊框時為 null，用到時才建立，見 {@link #borders()}
         *
         * 大表（數十萬個單元格）的樣式規格在邊框處理完之前都留在記憶體裡，多數單元格沒有邊框，不為每個單元格都建 4 條邊（上游 I9AKF7）
         */
        private Border[] borders;

        /**
         * @return 四條邊，沒有時建立；只讀時用 {@link #bordersOrUnset()}
         */
        private Border[] borders() {
            if (borders == null) {
                borders = new Border[]{new Border(), new Border(), new Border(), new Border()};
            }
            return borders;
        }

        /**
         * @return 四條邊；沒有設定時返回共用的 4 條未設定的邊，只讀、不能修改
         */
        private Border[] bordersOrUnset() {
            return borders != null ? borders : UNSET_BORDERS;
        }

        /**
         * @return 樣式去重的鍵：值格式、字型、背景、對齊、旋轉、換行、四條邊
         */
        private String key() {
            StringBuilder sb = new StringBuilder();
            sb.append(builtinFormat).append('|').append(customFormat).append('|');
            sb.append(fontKey()).append('|').append(bg).append('|').append(vertical).append('|').append(horizontal)
                    .append('|').append(rotation).append('|').append(wrap);
            for (Border border : bordersOrUnset()) {
                sb.append('|').append(border.style).append(':').append(border.color);
            }
            return sb.toString();
        }

        /**
         * @return 字型去重的鍵，只含字型相關的欄位
         */
        private String fontKey() {
            return fontName + "," + fontColor + "," + bold + "," + italic + "," + strike + "," + underline + "," + fontSize;
        }

    }

    /**
     * 一次匯出的上下文：工作簿，以及按規格去重後的樣式、字型快取
     */
    private static final class Context {

        /**
         * 正在寫的工作簿
         */
        private final XSSFWorkbook wb;
        /**
         * 工作簿的值格式表，自定義格式按文字登記
         */
        private final DataFormat dataFormat;
        /**
         * 已建立的字型，key 為 StyleSpec#fontKey
         */
        private final Map<String, XSSFFont> fonts = new HashMap<>();
        /**
         * 已建立的樣式，key 為 StyleSpec#key
         */
        private final Map<String, XSSFCellStyle> styles = new HashMap<>();
        /**
         * 單元格沒有指定水平對齊時使用的對齊方式
         */
        private HorizontalAlignment implicitHorizontal = HorizontalAlignment.LEFT;
        /**
         * 單元格沒有指定字號時使用的字號；為空時用 POI 預設字號
         */
        private Short implicitFontSize;
        /**
         * 是否只為公式單元格設定樣式、不疊加邊框：預覽重算公式用，計算只用到值，寫回的顯示文字只按公式單元格自己的值格式，
         * 見 {@link #recalculateFormulas}
         */
        private boolean formulaStylesOnly;

        private Context(XSSFWorkbook wb) {
            this.wb = wb;
            this.dataFormat = wb.createDataFormat();
        }

        /**
         * @return 規格對應的 POI 樣式，相同規格只建立一次
         */
        private XSSFCellStyle getStyle(StyleSpec spec) {
            return styles.computeIfAbsent(spec.key(), k -> createStyle(spec));
        }

        private XSSFCellStyle createStyle(StyleSpec spec) {
            // 1. 字型、值格式
            XSSFCellStyle style = wb.createCellStyle();
            style.setFont(getFont(spec));
            if (spec.customFormat != null) {
                style.setDataFormat(dataFormat.getFormat(spec.customFormat));
            } else if (spec.builtinFormat != null) {
                style.setDataFormat(spec.builtinFormat.shortValue());
            }
            // 2. 背景、對齊、旋轉、換行
            if (spec.bg >= 0) {
                style.setFillForegroundColor(color(spec.bg));
                style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            if (spec.vertical != null) {
                style.setVerticalAlignment(spec.vertical);
            }
            if (spec.horizontal != null) {
                style.setAlignment(spec.horizontal);
            }
            if (spec.rotation != null) {
                style.setRotation(spec.rotation);
            }
            if (spec.wrap != null) {
                style.setWrapText(spec.wrap);
            }
            // 3. 四條邊：左、右、上、下
            Border[] borders = spec.bordersOrUnset();
            if (borders[0].style != null) {
                style.setBorderLeft(borders[0].style);
                if (borders[0].color >= 0) {
                    style.setLeftBorderColor(color(borders[0].color));
                }
            }
            if (borders[1].style != null) {
                style.setBorderRight(borders[1].style);
                if (borders[1].color >= 0) {
                    style.setRightBorderColor(color(borders[1].color));
                }
            }
            if (borders[2].style != null) {
                style.setBorderTop(borders[2].style);
                if (borders[2].color >= 0) {
                    style.setTopBorderColor(color(borders[2].color));
                }
            }
            if (borders[3].style != null) {
                style.setBorderBottom(borders[3].style);
                if (borders[3].color >= 0) {
                    style.setBottomBorderColor(color(borders[3].color));
                }
            }
            return style;
        }

        /**
         * @return 規格里字型部分對應的 POI 字型，相同字型只建立一次
         */
        private XSSFFont getFont(StyleSpec spec) {
            return fonts.computeIfAbsent(spec.fontKey(), k -> createFont(spec));
        }

        private XSSFFont createFont(StyleSpec spec) {
            XSSFFont font = wb.createFont();
            if (spec.fontName != null) {
                font.setFontName(spec.fontName);
            }
            if (spec.fontColor >= 0) {
                font.setColor(color(spec.fontColor));
            }
            font.setBold(spec.bold);
            font.setItalic(spec.italic);
            if (spec.fontSize != null) {
                font.setFontHeightInPoints(spec.fontSize);
            } else if (implicitFontSize != null) {
                font.setFontHeightInPoints(implicitFontSize);
            }
            font.setStrikeout(spec.strike);
            if (spec.underline) {
                font.setUnderline(Font.U_SINGLE);
            }
            return font;
        }

        private static XSSFColor color(int rgb) {
            return new XSSFColor(new byte[]{(byte) (rgb >> 16), (byte) (rgb >> 8), (byte) rgb}, null);
        }

    }

}
