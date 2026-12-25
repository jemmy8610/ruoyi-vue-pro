package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.ObjectUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.formula.FormulaParser;
import org.apache.poi.ss.formula.FormulaRenderer;
import org.apache.poi.ss.formula.FormulaType;
import org.apache.poi.ss.formula.ptg.AreaPtgBase;
import org.apache.poi.ss.formula.ptg.Ptg;
import org.apache.poi.ss.formula.ptg.Pxg;
import org.apache.poi.ss.formula.ptg.Pxg3D;
import org.apache.poi.ss.formula.ptg.RefPtgBase;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.ss.util.NumberToTextConverter;
import org.apache.poi.xssf.usermodel.XSSFEvaluationWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_EXCEL_LAYOUT_UNSUPPORTED;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjExcelSheetConstants.*;

/**
 * Excel 報表的資料集展開器：把工作簿 JSON（Luckysheet 格式）裡的 {@code #{資料集編碼.欄位}} 佔位單元格，
 * 按資料集的資料行向下展開，並處理合並單元格與自動擴充套件（auto）。移植自 AJ-Report ReportExcelServiceImpl 的
 * analysisReportData、analysisSheetCellData、analysisCellData、handleDynamicCellObject、handleStaticCellObject 等方法
 *
 * 一個例項只用於一次展開（內部快取本次取到的資料集）。演算法與源保持一致：
 * 1. 只處理 celldata（二維的 data 丟棄）；config.merge 清空後由展開過程重建，原來沒有 merge 時不加；空白單元格（v.v 為空）不輸出，
 *    包括值為空串或空白、只有顯示文字 m 或格式 ct、合併區域裡被覆蓋的格子（與源一致；無值但有樣式等的單元格見差異 3）。
 *    「空白」同源 commons-lang3 StringUtils.isBlank：只認 Character.isWhitespace，NBSP 等不算空白
 * 2. 單元格按 celldata 裡的順序處理，同一列上已經向下擴充套件的行數累計在 colAddCntMap 裡，後面的單元格整體下移
 * 3. 動態單元格：每行資料一個新單元格；有合併時每行佔 rs 行，列的擴充套件行數記為 cnt + rs * 行數 - 1（同源）
 * 4. 靜態擴充套件單元格（auto=1）：行數 = 右側相鄰單元格的擴充套件行數之和，大於 1 時變為向下合併的單元格
 * 5. 資料集為空（0 行）時，該動態單元格消失，下方單元格不下移
 *
 * 與源的差異（只在源會出錯或存在越權風險的位置）：
 * 1. 佔位符不合法（如 {@code #{abc}}）或資料集編碼不被允許時，按靜態單元格原樣輸出，不報錯、不取數
 *    為什麼不對齊？源在佔位符不合法時拋 NPE，整張報表打不開；「不被允許」是匿名分享只取 set_codes 裡登記過的資料集，對齊就會越權取數
 * 2. 缺少 config 時建立；缺少 config.merge 而展開出了合併單元格時建立 merge；缺少行號、列號的單元格丟棄
 *    為什麼不對齊？源缺少 config、或缺少 merge 卻有合併單元格時拋 NPE；非空白單元格缺少行號時拋 NPE，缺少列號時輸出沒有列號的單元格
 * 3. v.v 為空、但有樣式（背景色、字型等）、富文欄位（ct.s）、公式，或是合併區域起始格（mc 帶 rs）的單元格，按靜態單元格輸出，
 *    位置隨本列的擴充套件下移，合併資訊照常登記；不參與自動擴充套件（auto 不生效）
 *    為什麼不對齊？源把它們當空白丟棄：只設背景色的格子、只有富文欄位的格子在預覽和匯出裡消失，左上角為空的合併區域失去合併
 * 4. 合併區域裡被覆蓋、但仍帶隱藏值的格子（mc 只有 r、c）：不登記到 config.merge，隱藏的佔位符不取數、auto 不生效；
 *    只在起始格按靜態合併原樣輸出、本格仍在區域內、兩者下移的行數相同時，跟著起始格原樣輸出（mc 指向起始格的新位置），
 *    否則不輸出，同沒有值的被覆蓋格（起始格是動態、自動擴充套件的，或兩列擴充套件的行數不同，區域形狀無法確定）
 *    為什麼不對齊？源把它只有 r、c 的 mc 登記到 config.merge，覆蓋起始格的合併定義（丟掉 rs、cs），合併區域失效；
 *    源按本格所在列下移，與起始格所在列擴充套件的行數不同時，隱藏值落在合併區域外，可能覆蓋其他單元格
 * 5. 單元格只有一個佔位符、欄位值是數值時寫成數值（v 為數字、ct.t 為 n、m 按格式顯示），見 {@link #putNumber}
 *    為什麼不對齊？源一律寫成文字，預覽、匯出的公式對它求和為 0（上游跟進 UP-30）
 * 6. 展開後按各列擴充套件的行數改寫公式引用（含跨工作表引用），見 {@link #shiftFormulas}
 *    為什麼不對齊？源原樣保留公式，引用仍指向範本裡的位置，合計算到錯誤的區間（上游跟進 UP-30）
 * 7. 佔位符按第一個點號切分資料集編碼與欄位，見 {@link #parseRef}
 *    為什麼不對齊？源按全部點號切分，欄位名帶點號時取不到值（上游跟進 UP-05）
 * 8. 展開後超過工作表的行數 row 時，row 擴到實際佔到的行數（含合併區域），見 {@link #expandRowCount}
 *    為什麼不對齊？源不改 row，靠下的合併區域超出 Luckysheet 的表格範圍，預覽報錯、整張表打不開（上游跟進 UP-27）
 * 9. 橫向合併（cs > 1）的動態、自動擴充套件單元格擴充套件時，被它覆蓋的右側各列按同樣的行數下移（含公式引用的改寫）
 *    為什麼不對齊？源只下移起始格所在的列，右側各列下方的單元格（如下方第二個表格的表頭）留在原位，
 *    落進展開出的合併區域裡被遮住，同一行的表頭錯開（上游 I504ZB）
 * 10. 可選的「延遲生成」：匯出 xlsx、PDF 時，不合並、不帶公式的動態單元格不再逐行深複製出單元格，只在 celldata 的原位置放一個 {@link DeferredCells}，
 *    由呼叫方按需逐個生成（流式寫出）或用 {@link #materialize} 原位展開，見 {@link #setDeferDynamicCells}；位置、擴充套件行數與不延遲時相同
 *    為什麼不對齊？源逐格深複製 JSON，大表（數十萬個單元格）展開的中間結果佔用數百 MB 記憶體，匯出 xlsx 時記憶體溢位（上游 I9AKF7）
 * 11. 動態單元格（不合並的）的擴充套件方式，單元格上的 expand、group、hideIf 設定（芋道新增，源沒有這些欄位，不設定時行為不變），見 {@link #handleGroupedCell}：
 *    1）橫向擴充套件（expand=h）：每行資料一個單元格向右排列，同一範本行右側的單元格整體右移，擴充套件出的列沿用範本列的列寬；
 *    2）分組（group=1）：相同的值只出一格，縱向向下或橫向向右；同一範本行左側有同一資料集的縱向分組、或同一範本列上方有橫向分組的單元格，
 *       按分組彙總（數值求和，否則取第一個非空值），兩者都有時即交叉表；交叉表向下擴充套件時，它覆蓋的列在更下方的單元格同樣下移；
 *    3）條件隱藏行（hideIf，如 <0、=0、空）：縱向展開出的某一行滿足條件時寫入 config.rowhidden，預覽隱藏、匯出 xlsx 為隱藏行、PDF 不輸出。
 *    主從（主表欄位一行、明細向下展開）用兩個共享查詢引數的資料集即可表達，不另加設定。
 *    4）橫向擴充套件使同一範本行右側的單元格右移時，合併區域整體隨起始格右移（被覆蓋的格子同起始格）；跨行的合併區域右移時，
 *       它跨到的下方各行在該列及右側的單元格同樣右移，不被移來的合併區域蓋住，見 {@link ColumnShifts}；
 *       公式引用、計算鏈、config.borderInfo 按右移改寫列號，見 {@link #mapColumn}、{@link #shiftBorders}；
 *       選區邊框跨多個範本行且各行右移不同（不再是矩形）時不改寫，保持範本原樣。
 *    不支援、預覽與匯出明確報錯（AJ_EXCEL_LAYOUT_UNSUPPORTED，不靜默算錯、吞值）：公式的區域引用跨多個範本行且各行右移不同，
 *       見 {@link #shiftFormulas} 的規則 5；跨行合併區域跨到的行，左側自身的橫向擴充套件伸進合併區域，見 {@link #prepareLayout}。
 *    限制：邊框不隨擴充套件延伸（同縱向）；合併的動態單元格只支援縱向擴充套件、不分組（設計器不允許儲存這種設定）；
 *       交叉表只支援同一資料集的一個行分組、一個列分組
 *    為什麼不對齊？源只支援縱向擴充套件，交叉表、橫向排列、按條件隱藏行都做不了（上游 IDP517、IC1MSV、IIB434）
 * 12. 展開後改寫工作表裡插入的圖表：資料區域按各列擴充套件的行數、橫向擴充套件的右移改寫（只有部分列擴充套件或各行右移不同時另記各單元格的有效位置），
 *    圖表位於擴充套件單元格下方時隨之下移，見 {@link AjExcelChartUtil#expandCharts}；chartData、標題行列由預覽在公式重算後、xlsx 按計算後的工作簿得出（PDF 不畫圖表，不生成）
 *    為什麼不對齊？源原樣透傳圖表，資料區域仍是範本裡的佔位符行，圖表顯示佔位符（空白），也不隨表格下移（上游 IB74GZ）
 *
 * @author 芋道原始碼
 */
@RequiredArgsConstructor
public class AjExcelSheetExpander {

    /**
     * 資料集佔位符 #{資料集編碼.欄位} 的開始標記
     */
    private static final String PLACEHOLDER_START = "#{";
    /**
     * 資料集佔位符的結束標記
     */
    private static final String PLACEHOLDER_END = "}";
    /**
     * 純數字文字：數值格式的單元格按數值寫入，同匯出 xlsx（AjXlsExportUtil#toNumber）
     */
    private static final Pattern NUMBER_TEXT = Pattern.compile("-?\\d+(\\.\\d+)?");
    /**
     * xlsx 的最大行下標（從 0 開始）：公式引用改寫後不超過它
     */
    private static final int MAX_ROW_INDEX = 1_048_575;
    /**
     * xlsx 的最大列號（從 0 開始），公式改寫後超出時不改寫
     */
    private static final int MAX_COLUMN_INDEX = 16_383;
    /**
     * 工作表：行數，Luckysheet 按它建表格，見 {@link #expandRowCount}
     */
    private static final String KEY_SHEET_ROW = "row";
    /**
     * 工作表沒有 row 時 Luckysheet 的預設行數（Store.defaultrowNum）
     */
    private static final int LUCKYSHEET_DEFAULT_ROW_COUNT = 84;
    /**
     * 工作表：列數，Luckysheet 按它建表格，見 {@link #expandColumnCount}
     */
    private static final String KEY_SHEET_COLUMN = "column";
    /**
     * 工作表沒有 column 時 Luckysheet 的預設列數（Store.defaultcolumnNum）
     */
    private static final int LUCKYSHEET_DEFAULT_COLUMN_COUNT = 60;
    /**
     * 工作表 config：列寬，{列號: 畫素}
     */
    private static final String KEY_COLUMN_LEN = "columnlen";
    /**
     * 隱藏行條件：比較運算子與比較值，見 {@link #matchesCondition}
     */
    private static final Pattern CONDITION = Pattern.compile("^(>=|<=|!=|<>|==|=|>|<)\\s*(.*)$");

    /**
     * 資料集服務，按資料集編碼取數
     */
    private final AjDataSetService dataSetService;

    /**
     * 查詢引數，形如 {資料集編碼: {引數名: 值}}；為 null 表示沒有傳查詢引數
     */
    private final JSONObject setParam;
    /**
     * 允許取數的資料集編碼；為 null 表示不限制
     */
    private final Predicate<String> setCodeFilter;

    /**
     * 本次展開取到的資料集資料，key 為資料集編碼
     */
    private final Map<String, PageResult<JSONObject>> setMap = new LinkedHashMap<>();
    /**
     * 目前工作表已按靜態合併輸出的起始格：key 為原位置 "r,c"，value 為輸出後的 mc（行號已下移）；每個工作表開始時清空
     */
    private final Map<String, JSONObject> staticMergeStarts = new HashMap<>();
    /**
     * 各工作表每一列的擴充套件記錄，改寫公式引用用，見 {@link #shiftFormulas}：下標同工作表的順序（不按名稱：名稱可能重複、
     * 為空，引用時大小寫也可能不同），value 為「列號 -> (原行號 -> 擴充套件記錄)」，只記擴充套件行數有變化的單元格；
     * 擴充套件記錄為 {此單元格之前本列已擴充套件的行數, 之後, 範本裡縱向佔的行數（合併的 rs）, 展開後實際佔到的最後一行}
     */
    private final List<Map<Integer, TreeMap<Integer, int[]>>> sheetRowShifts = new ArrayList<>();
    /**
     * 各工作表橫向擴充套件造成的右移（見 {@link ColumnShifts}），下標同 {@link #sheetRowShifts}，改寫公式引用的列號用
     */
    private final List<ColumnShifts> sheetColumnShifts = new ArrayList<>();
    /**
     * 擴充套件記錄（見 {@link #sheetRowShifts}）的下標：此單元格之前本列已擴充套件的行數
     */
    private static final int SHIFT_BEFORE = 0;
    /**
     * 擴充套件記錄的下標：此單元格展開之後本列已擴充套件的行數
     */
    private static final int SHIFT_AFTER = 1;
    /**
     * 擴充套件記錄的下標：範本裡縱向佔的行數（合併的 rs）
     */
    static final int SHIFT_SPAN = 2;
    /**
     * 擴充套件記錄的下標：展開後實際佔到的最後一行
     */
    private static final int SHIFT_LAST_ROW = 3;
    /**
     * 數值單元格的顯示文字，同匯出 xlsx、PDF 的格式化（Locale.CHINA）
     */
    private final DataFormatter numberFormatter = new DataFormatter(Locale.CHINA);
    /**
     * 是否延遲生成不合並的動態單元格，見類註解的差異 10
     */
    private boolean deferDynamicCells;
    /**
     * 目前工作表的分組單元格（見類註解的差異 11）：縱向分組為「範本行號 -> (列號 -> 單元格)」，橫向分組為「範本列號 -> (行號 -> 單元格)」
     */
    private final Map<Integer, TreeMap<Integer, JSONObject>> rowGroupCells = new HashMap<>();
    /**
     * 目前工作表的橫向分組單元格：「範本列號 -> (行號 -> 單元格)」，見 {@link #rowGroupCells}
     */
    private final Map<Integer, TreeMap<Integer, JSONObject>> columnGroupCells = new HashMap<>();
    /**
     * 目前工作表橫向佔多列的範本單元格：「範本行號 -> (列號 -> 列數)」，同一範本行右側的單元格按它右移
     */
    private final Map<Integer, TreeMap<Integer, Integer>> rowWidths = new HashMap<>();
    /**
     * 目前工作表跨行合併區域右移帶動的下方各行：「範本行號 -> (起始列號 -> 右移列數)」，該列及右側的單元格右移，見 {@link #prepareLayout}
     */
    private final Map<Integer, TreeMap<Integer, Integer>> rowExtraShifts = new HashMap<>();
    /**
     * 目前工作表的右移，即 {@link #rowWidths} 與 {@link #rowExtraShifts}
     */
    private final ColumnShifts columnShifts = new ColumnShifts(rowWidths, rowExtraShifts);
    /**
     * 目前工作表交叉表向下擴充套件後，被它覆蓋的其他列待下移的行數：「範本列號 -> [範本行號, 行數, 最後一行]」，處理到更下方的單元格時生效
     */
    private final Map<Integer, List<int[]>> pendingShifts = new HashMap<>();
    /**
     * 分組單元格按值分好的資料行，key 為分組單元格（按物件）
     */
    private final Map<JSONObject, LinkedHashMap<String, List<JSONObject>>> groupCache = new IdentityHashMap<>();
    /**
     * 目前工作表的 config.rowhidden，條件隱藏行寫入；每個工作表開始時設定
     */
    private JSONObject rowHidden;

    /**
     * 設定是否延遲生成不合並的動態單元格（見類註解的差異 10）：開啟後 celldata 裡會有 {@link DeferredCells}，
     * 只適合直接建工作簿的匯出（xlsx、PDF，AjXlsExportUtil 建工作簿、流式寫出時逐個生成），其他讀取 celldata 的呼叫方要先呼叫
     * {@link #materialize}；預覽不要開啟（要把單元格 JSON 返回給前端）
     */
    public AjExcelSheetExpander setDeferDynamicCells(boolean deferDynamicCells) {
        this.deferDynamicCells = deferDynamicCells;
        return this;
    }

    /**
     * 展開全部工作表（原地修改），再按各列擴充套件的行數改寫公式引用、圖表
     *
     * @param sheets 工作簿 JSON 的工作表陣列
     */
    public void expand(List<JSONObject> sheets) {
        if (sheets == null) {
            return;
        }
        sheetRowShifts.clear();
        sheetColumnShifts.clear();
        for (JSONObject sheet : sheets) {
            rowWidths.clear();
            rowExtraShifts.clear();
            sheetRowShifts.add(expandSheet(sheet));
            sheetColumnShifts.add(new ColumnShifts(new HashMap<>(rowWidths), new HashMap<>(rowExtraShifts)));
        }
        shiftFormulas(sheets);
        AjExcelChartUtil.expandCharts(sheets, sheetRowShifts, sheetColumnShifts);
        // 延遲生成時，DeferredCells 持有本展開器直到寫出，但只用到自己的資料行（rows）：展開完成後清掉資料集與分組快取，
        // 只被逐格展開用到的資料集結果不必留到寫出（上游 I9AKF7）
        if (deferDynamicCells) {
            setMap.clear();
            groupCache.clear();
        }
    }

    // ========== 單個工作表 ==========

    /**
     * 展開一個工作表：按 celldata 的順序逐個展開單元格，重建 celldata 與 config.merge
     *
     * @return 各列的擴充套件記錄，見 {@link #sheetRowShifts}
     */
    @SuppressWarnings("unchecked")
    private Map<Integer, TreeMap<Integer, int[]>> expandSheet(JSONObject sheet) {
        Map<Integer, TreeMap<Integer, int[]>> rowShifts = new HashMap<>();
        // 1.1 取出 celldata 裡的單元格
        if (!(sheet.get(KEY_CELL_DATA) instanceof List)) {
            return rowShifts;
        }
        List<JSONObject> cellData = new ArrayList<>();
        for (Object item : (List<?>) sheet.get(KEY_CELL_DATA)) {
            if (item instanceof JSONObject) {
                cellData.add((JSONObject) item);
            } else if (item instanceof Map) {
                cellData.add(new JSONObject((Map<String, Object>) item));
            }
        }
        // 1.2 位置 -> 單元格，方便按行列取右側相鄰的單元格
        Map<String, JSONObject> cellDataMap = new HashMap<>();
        for (JSONObject cell : cellData) {
            cellDataMap.put(cell.getString(KEY_ROW) + "," + cell.getString(KEY_COLUMN), cell);
        }

        // 2. 清除原有的資料：celldata 換成新陣列；config 缺少時建立，已有的合併資訊清空後由展開過程重建
        JSONArray output = new JSONArray();
        sheet.put(KEY_CELL_DATA, output);
        JSONObject config = sheet.getJSONObject(KEY_CONFIG);
        if (config == null) {
            config = new JSONObject();
            sheet.put(KEY_CONFIG, config);
        }
        JSONObject merge = config.getJSONObject(KEY_MERGE);
        boolean mergeMissing = merge == null;
        if (mergeMissing) {
            merge = new JSONObject();
        } else {
            merge.clear();
        }

        // 2.1 橫向擴充套件、分組與交叉表、條件隱藏行的準備，見類註解的差異 11
        rowHidden = config.get(KEY_ROW_HIDDEN) instanceof JSONObject ? config.getJSONObject(KEY_ROW_HIDDEN) : new JSONObject();
        prepareLayout(cellData);

        // 3. 逐個展開單元格；缺少行號、列號的單元格丟棄；記下改變了本列擴充套件行數的單元格，改寫公式引用用
        Map<Integer, Integer> colAddCntMap = new HashMap<>(); // 每一列已經動態擴充套件的行數
        staticMergeStarts.clear();
        for (JSONObject cellObj : cellData) {
            Integer r = cellObj.getInteger(KEY_ROW);
            Integer c = cellObj.getInteger(KEY_COLUMN);
            if (r == null || c == null) {
                continue;
            }
            applyPendingShifts(r, c, colAddCntMap, rowShifts);
            int before = colAddCntMap.getOrDefault(c, 0);
            int outputStart = output.size();
            // 同一範本行左側有橫向擴充套件時，本格輸出後整體右移；合併資訊先記在臨時物件裡，右移後再登記。
            // 合併區域裡被覆蓋的格子跟隨起始格的位置（見 handleCoveredCell），不按本行右移
            int columnShift = isCoveredCell(cellObj) ? 0 : columnShift(r, c);
            JSONObject cellMerge = columnShift == 0 ? merge : new JSONObject();
            expandCell(cellObj, cellObj.toJSONString(), colAddCntMap, cellMerge, output, cellDataMap);
            if (columnShift != 0) {
                shiftColumns(output, outputStart, columnShift, cellMerge, merge);
            }
            int after = colAddCntMap.getOrDefault(c, 0);
            if (after != before) {
                // 展開後實際佔到的最後一行：本次輸出的單元格（含合併的 rs）最靠下的一行；合併縮短時不會小於第一行
                int lastRow = r + before;
                for (int i = outputStart; i < output.size(); i++) {
                    if (output.get(i) instanceof DeferredCells) {
                        lastRow = Math.max(lastRow, ((DeferredCells) output.get(i)).getLastRow());
                        continue;
                    }
                    JSONObject added = output.getJSONObject(i);
                    JSONObject mc = added.get(KEY_VALUE) instanceof Map ? added.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL) : null;
                    lastRow = Math.max(lastRow, added.getIntValue(KEY_ROW) + Math.max(getInt(mc, KEY_ROW_SPAN, 1), 1) - 1);
                }
                JSONObject templateValue = cellObj.get(KEY_VALUE) instanceof Map ? cellObj.getJSONObject(KEY_VALUE) : null;
                JSONObject templateMc = templateValue == null ? null : templateValue.getJSONObject(KEY_MERGE_CELL);
                int span = Math.max(getInt(templateMc, KEY_ROW_SPAN, 1), 1);
                rowShifts.computeIfAbsent(c, k -> new TreeMap<>()).put(r, new int[]{before, after, span, lastRow});
                // 橫向合併（cs > 1）的擴充套件單元格：被它覆蓋的右側各列同樣下移，見類註解的差異 9
                int columnSpan = Math.max(getInt(templateMc, KEY_COLUMN_SPAN, 1), 1);
                for (int coveredColumn = c + 1; coveredColumn < c + columnSpan; coveredColumn++) {
                    int coveredBefore = colAddCntMap.getOrDefault(coveredColumn, 0);
                    int coveredAfter = coveredBefore + after - before;
                    colAddCntMap.put(coveredColumn, coveredAfter);
                    rowShifts.computeIfAbsent(coveredColumn, k -> new TreeMap<>())
                            .put(r, new int[]{coveredBefore, coveredAfter, span, lastRow});
                }
                // 交叉表橫向佔多列、向下擴充套件時：它覆蓋的其他列在更下方的單元格同樣下移，見類註解的差異 11
                int width = rowWidths.containsKey(r) ? rowWidths.get(r).getOrDefault(c, 1) : 1;
                for (int coveredColumn = c + columnShift; coveredColumn < c + columnShift + width; coveredColumn++) {
                    if (coveredColumn != c) {
                        pendingShifts.computeIfAbsent(coveredColumn, k -> new ArrayList<>()).add(new int[]{r, after - before, lastRow});
                    }
                }
            }
        }
        // 4. 原來沒有 config.merge：展開出了合併單元格才加上（源在這種情況下拋 NPE），否則保持沒有，同源
        if (mergeMissing && !merge.isEmpty()) {
            config.put(KEY_MERGE, merge);
        }
        if (!rowHidden.isEmpty()) {
            config.put(KEY_ROW_HIDDEN, rowHidden);
        }
        shiftBorders(config);
        // 5. 工作表的行數、列數擴到展開後實際佔到的行數、列數
        expandRowCount(sheet, output, merge);
        expandColumnCount(sheet, output, merge, config);
        return rowShifts;
    }

    /**
     * 工作表的行數 row 擴到展開後單元格、合併區域實際佔到的行數（上游跟進 UP-27），預覽與匯出共用；
     * 原來的行數更大時保持不變（範本留出的空白行照常顯示）；沒有 row 時按 Luckysheet 預設的行數比較，不超過時不寫入
     *
     * 與源的差異：源不改 row，展開後超過範本行數時，Luckysheet 只按 celldata 補到最後一個單元格所在的行，
     * 更靠下的合併區域（末行資料的縱向合併、尾部沒有值的被覆蓋格）在 mergeCalculation 裡訪問不存在的行而報錯，整張表打不開
     */
    private static void expandRowCount(JSONObject sheet, JSONArray output, JSONObject merge) {
        // 1. 展開後佔到的行數：單元格所在的行、合併區域的最後一行
        int usedRows = 0;
        for (int i = 0; i < output.size(); i++) {
            usedRows = Math.max(usedRows, output.get(i) instanceof DeferredCells
                    ? ((DeferredCells) output.get(i)).getLastRow() + 1 : output.getJSONObject(i).getIntValue(KEY_ROW) + 1);
        }
        for (Object item : merge.values()) {
            JSONObject mc = (JSONObject) item;
            usedRows = Math.max(usedRows, mc.getIntValue(KEY_ROW) + Math.max(getInt(mc, KEY_ROW_SPAN, 1), 1));
        }
        // 2. 超過原來的行數時才改
        if (usedRows > Convert.toInt(sheet.get(KEY_SHEET_ROW), LUCKYSHEET_DEFAULT_ROW_COUNT)) {
            sheet.put(KEY_SHEET_ROW, usedRows);
        }
    }

    /**
     * 橫向擴充套件後（見類註解的差異 11）：工作表的列數 column 擴到實際佔到的列數，同 {@link #expandRowCount}；
     * 橫向擴充套件出的列沒有列寬時，沿用範本單元格所在列的列寬
     */
    private void expandColumnCount(JSONObject sheet, JSONArray output, JSONObject merge, JSONObject config) {
        if (rowWidths.isEmpty()) {
            return;
        }
        // 1. 列數：單元格所在的列、合併區域的最後一列
        int usedColumns = 0;
        for (Object item : output) {
            usedColumns = Math.max(usedColumns, (item instanceof DeferredCells ? ((DeferredCells) item).getColumn()
                    : ((JSONObject) item).getIntValue(KEY_COLUMN)) + 1);
        }
        for (Object item : merge.values()) {
            JSONObject mc = (JSONObject) item;
            usedColumns = Math.max(usedColumns, mc.getIntValue(KEY_COLUMN) + Math.max(getInt(mc, KEY_COLUMN_SPAN, 1), 1));
        }
        if (usedColumns > Convert.toInt(sheet.get(KEY_SHEET_COLUMN), LUCKYSHEET_DEFAULT_COLUMN_COUNT)) {
            sheet.put(KEY_SHEET_COLUMN, usedColumns);
        }
        // 2. 列寬：橫向擴充套件出的列（範本單元格右移後的位置之後）沿用範本列的列寬
        JSONObject columnLen = config.get(KEY_COLUMN_LEN) instanceof JSONObject ? config.getJSONObject(KEY_COLUMN_LEN) : null;
        if (columnLen == null) {
            return;
        }
        for (Map.Entry<Integer, TreeMap<Integer, Integer>> row : rowWidths.entrySet()) {
            for (Map.Entry<Integer, Integer> cell : row.getValue().entrySet()) {
                Object len = columnLen.get(String.valueOf(cell.getKey()));
                int start = cell.getKey() + columnShift(row.getKey(), cell.getKey());
                for (int col = start + 1; len != null && col < start + cell.getValue(); col++) {
                    columnLen.putIfAbsent(String.valueOf(col), len);
                }
            }
        }
    }

    /**
     * 展開一個單元格：按單元格型別分到動態、靜態兩種處理
     *
     * @param cellStr 單元格的 JSON 文字，用來深複製出新單元格
     */
    private void expandCell(JSONObject cellObj, String cellStr, Map<Integer, Integer> colAddCntMap, JSONObject merge,
                            JSONArray output, Map<String, JSONObject> cellDataMap) {
        int r = cellObj.getInteger(KEY_ROW);
        int c = cellObj.getInteger(KEY_COLUMN);
        // 此列已經動態增加的行數，預設 0 行
        int cnt = colAddCntMap.getOrDefault(c, 0);
        AjExcelCellTypeEnum cellType = getCellType(cellObj);
        // 合併區域裡被覆蓋、仍帶隱藏值的格子：跟著起始格輸出，見類註解的差異 4
        if (cellType == AjExcelCellTypeEnum.STATIC_MERGE && !isMergeStart(cellObj.getJSONObject(KEY_VALUE))) {
            handleCoveredCell(cellObj, cellStr, cnt, r, c, output);
            return;
        }
        switch (cellType) {
            case BLANK:
                // 空白單元格不處理
                break;
            case DYNAMIC_MERGE:
            case DYNAMIC:
                String text = cellObj.getJSONObject(KEY_VALUE).getString(KEY_VALUE);
                DataRef ref = parseRef(text);
                if (ref == null) {
                    // 佔位符不合法或資料集不被允許：按靜態單元格輸出
                    AjExcelCellTypeEnum staticType = cellType == AjExcelCellTypeEnum.DYNAMIC_MERGE
                            ? AjExcelCellTypeEnum.STATIC_MERGE : AjExcelCellTypeEnum.STATIC;
                    handleStaticCell(cellStr, cnt, r, c, cellDataMap, merge, colAddCntMap, staticType, output);
                } else if (cellType == AjExcelCellTypeEnum.DYNAMIC
                        && handleGroupedCell(ref, text, cellStr, cellObj, cnt, r, c, colAddCntMap, output)) {
                    // 橫向擴充套件、分組、按分組彙總的動態單元格已處理，見類註解的差異 11
                    break;
                } else {
                    handleDynamicCell(ref, text, cellStr, cnt, r, c, merge, colAddCntMap, output);
                }
                break;
            default:
                handleStaticCell(cellStr, cnt, r, c, cellDataMap, merge, colAddCntMap, cellType, output);
                break;
        }
    }

    // ========== 動態單元格 ==========

    /**
     * 展開動態單元格：資料集的每一行生成一個新單元格，向下排列；資料集為空時不輸出
     *
     * @param ref  佔位符引用的資料集與欄位
     * @param text 單元格原文，可能是「字首#{資料集.欄位}字尾」
     */
    private void handleDynamicCell(DataRef ref, String text, String cellStr, int cnt, int r, int c, JSONObject merge,
                                   Map<Integer, Integer> colAddCntMap, JSONArray output) {
        // 1. 取資料集的資料行
        List<JSONObject> rows = getDataRows(ref.setCode);
        if (rows == null) {
            return;
        }

        // 2. 條件隱藏行：欄位值滿足條件時，隱藏展開出的這一行（合併時為這幾行），見類註解的差異 11
        JSONObject templateValue = JSON.parseObject(cellStr).getJSONObject(KEY_VALUE);
        String hideIf = templateValue.getString(KEY_HIDE_IF);
        if (StrUtil.isNotBlank(hideIf)) {
            JSONObject templateMc = templateValue.getJSONObject(KEY_MERGE_CELL);
            int rs = Math.max(getInt(templateMc, KEY_ROW_SPAN, 1), 1);
            for (int j = 0; j < rows.size(); j++) {
                if (matchesCondition(hideIf, rows.get(j) == null ? null : rows.get(j).get(ref.fieldLabel))) {
                    hideRows(cnt + r + rs * j, rs);
                }
            }
        }

        // 3. 不合並、不帶公式的單元格可延遲生成：原位置只放一個 DeferredCells，擴充套件行數照常記錄，見類註解的差異 10
        String placeholder = ref.placeholder();
        if (deferDynamicCells && !rows.isEmpty() && isDeferrable(cellStr)) {
            output.add(new DeferredCells(this, ref, text, cellStr, cnt + r, c, rows));
            colAddCntMap.put(c, cnt + rows.size() - 1);
            return;
        }
        // 4. 每行資料一個新單元格：佔位符替換成欄位值，空值替換成空串；單元格只有佔位符、欄位值是數值時寫成數值，見 putNumber
        for (int j = 0; j < rows.size(); j++) {
            JSONObject addCell = newDynamicCell(ref, text, placeholder, cellStr, rows.get(j), cnt + r + j, c);
            // 5. 記錄此列擴充套件的行數
            JSONObject cellMc = addCell.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL);
            if (cellMc != null) {
                // 合併單元格：每行資料佔 rs 行
                int rs = getInt(cellMc, KEY_ROW_SPAN, 1);
                cellMc.put(KEY_ROW, cnt + r + rs * j);
                cellMc.put(KEY_COLUMN, c);
                addCell.put(KEY_ROW, cnt + r + rs * j);
                merge.put(cellMc.getString(KEY_ROW) + "_" + cellMc.getString(KEY_COLUMN), cellMc);
                // 同源：此列擴充套件的總行數記為 cnt + rs * 行數 - 1
                colAddCntMap.put(c, cnt + rs * rows.size() - 1);
            } else {
                colAddCntMap.put(c, cnt + rows.size() - 1);
            }
            output.add(addCell);
        }
    }

    /**
     * 按一行資料生成動態單元格（深複製範本）：佔位符替換成欄位值，空值替換成空串；單元格只有佔位符、欄位值是數值時寫成數值，見 {@link #putNumber}
     *
     * @param row    資料行
     * @param rowNum 新單元格的行號
     */
    private JSONObject newDynamicCell(DataRef ref, String text, String placeholder, String cellStr, JSONObject row,
                                      int rowNum, int c) {
        Object rawValue = row == null ? null : row.get(ref.fieldLabel);
        String fieldValue = row == null ? null : row.getString(ref.fieldLabel);
        if (isBlank(fieldValue)) {
            fieldValue = "";
        }
        String replace = text.replace(placeholder, fieldValue);
        // 轉字串再解析，實現深複製
        JSONObject addCell = JSON.parseObject(cellStr);
        addCell.put(KEY_ROW, rowNum);
        addCell.put(KEY_COLUMN, c);
        if (!text.equals(placeholder) || !putNumber(addCell.getJSONObject(KEY_VALUE), rawValue)) {
            addCell.getJSONObject(KEY_VALUE).put(KEY_VALUE, replace);
            addCell.getJSONObject(KEY_VALUE).put(KEY_DISPLAY, replace);
        }
        return addCell;
    }

    /**
     * 單元格範本能否延遲生成：不帶合併資訊 mc（合併要登記到 config.merge）、不帶公式 f（展開後的公式要逐個改寫引用，見 {@link #shiftFormulas}）
     */
    private static boolean isDeferrable(String cellStr) {
        JSONObject v = JSON.parseObject(cellStr).getJSONObject(KEY_VALUE);
        return v == null || (v.get(KEY_MERGE_CELL) == null && StrUtil.isEmpty(v.getString(KEY_FORMULA)));
    }

    /**
     * 把 celldata 裡延遲生成的 {@link DeferredCells} 原位展開成單元格，結果與不延遲時相同
     *
     * @param sheets 用延遲生成展開過的工作表陣列，就地修改
     */
    public static void materialize(List<JSONObject> sheets) {
        if (sheets == null) {
            return;
        }
        for (JSONObject sheet : sheets) {
            if (sheet == null || !(sheet.get(KEY_CELL_DATA) instanceof JSONArray)) {
                continue;
            }
            JSONArray cellData = sheet.getJSONArray(KEY_CELL_DATA);
            if (cellData.stream().noneMatch(item -> item instanceof DeferredCells)) {
                continue;
            }
            JSONArray output = new JSONArray(cellData.size());
            for (Object item : cellData) {
                if (item instanceof DeferredCells) {
                    DeferredCells deferred = (DeferredCells) item;
                    for (int i = 0; i < deferred.size(); i++) {
                        output.add(deferred.cell(i));
                    }
                } else {
                    output.add(item);
                }
            }
            sheet.put(KEY_CELL_DATA, output);
        }
    }

    /**
     * 統計 celldata 裡延遲生成的單元格總數
     */
    public static long countDeferredCells(List<JSONObject> sheets) {
        long count = 0;
        if (sheets == null) {
            return count;
        }
        for (JSONObject sheet : sheets) {
            if (sheet != null && sheet.get(KEY_CELL_DATA) instanceof List) {
                for (Object item : (List<?>) sheet.get(KEY_CELL_DATA)) {
                    if (item instanceof DeferredCells) {
                        count += ((DeferredCells) item).size();
                    }
                }
            }
        }
        return count;
    }

    /**
     * 一個不合並的動態單元格按資料行向下展開出的一列單元格，延遲生成：第 i 個單元格在 (startRow + i, column)，
     * 內容與不延遲時逐行深複製出的單元格相同，見類註解的差異 10
     *
     * @author 芋道原始碼
     */
    public static final class DeferredCells {

        /**
         * 生成單元格的展開器（取數值格式化等設定）
         */
        private final AjExcelSheetExpander expander;
        /**
         * 佔位符引用的資料集欄位
         */
        private final DataRef ref;
        /**
         * 範本單元格的文字（含佔位符）
         */
        private final String text;
        /**
         * 範本單元格的 JSON 文字，生成時深複製
         */
        private final String cellStr;
        /**
         * 第一個單元格所在的行
         */
        private final int startRow;
        /**
         * 所在的列；同一範本行左側有橫向擴充套件時整體右移，見 {@link #shiftColumn}
         */
        private int column;
        /**
         * 資料行，第 i 行生成第 i 個單元格
         */
        private final List<JSONObject> rows;

        private DeferredCells(AjExcelSheetExpander expander, DataRef ref, String text, String cellStr, int startRow,
                              int column, List<JSONObject> rows) {
            this.expander = expander;
            this.ref = ref;
            this.text = text;
            this.cellStr = cellStr;
            this.startRow = startRow;
            this.column = column;
            this.rows = rows;
        }

        public int getStartRow() {
            return startRow;
        }

        public int getLastRow() {
            return startRow + rows.size() - 1;
        }

        public int getColumn() {
            return column;
        }

        public int size() {
            return rows.size();
        }

        /**
         * 整體右移（同一範本行左側有橫向擴充套件時），見類註解的差異 11
         */
        private void shiftColumn(int shift) {
            column += shift;
        }

        /**
         * 生成第 index 個單元格（每次呼叫都是新的物件）
         */
        public JSONObject cell(int index) {
            return expander.newDynamicCell(ref, text, ref.placeholder(), cellStr, rows.get(index), startRow + index, column);
        }

    }

    /**
     * 把數值欄位寫成數值單元格（上游跟進 UP-30）：v 為數字，m 按單元格的格式 ct.fa 顯示（同匯出 xlsx、PDF），ct.t 改為 n。
     * 只處理兩種值：資料集返回的數字（JDBC 的數值列等）；範本把單元格設成數值格式（ct.t 為 n）時的純數字文字（同匯出 xlsx）。
     * 其他文字（含 007 這樣的前導零）、文字格式（ct.t 為 s）及日期等格式的單元格不處理；
     * xlsx 存不準的數保持文字、顯示原值：去掉末尾的 0 後超過 15 位有效數字（如 10000000000000000001），
     * 以及 double 表示不了的極大、極小數（Infinity、下溢為 0）或轉成 double 後值變了的數。
     * 超出 long 但 Excel 能準確表示的整數（如 DECIMAL(20) 的 ±10^19，只有 1 位有效數字）存成 double，可參與 SUM
     *
     * 與源的差異：源一律寫成文字，型別沿用範本，預覽的公式按文字計算（SUM 為 0），匯出 xlsx 也是文字
     *
     * @param v        新單元格的值物件
     * @param rawValue 欄位的原始值
     * @return 是否已寫成數值；否則呼叫方按文字寫入
     */
    private boolean putNumber(JSONObject v, Object rawValue) {
        // 1. 單元格格式：沒有格式、常規或數值才寫成數值
        JSONObject ct = v.get(KEY_CELL_TYPE) instanceof Map ? v.getJSONObject(KEY_CELL_TYPE) : null;
        String t = ct == null ? null : ct.getString("t");
        if (t != null && !ObjectUtils.equalsAny(t, "g", "n", "u")) {
            return false;
        }
        // 2. 取數值：數字，或數值格式下的純數字文字；最多 15 位有效數字，double 能準確表示（不溢位、不下溢、往返值不變）
        BigDecimal number = null;
        try {
            if (rawValue instanceof Number) {
                number = new BigDecimal(rawValue.toString());
            } else if ("n".equals(t) && rawValue instanceof String && NUMBER_TEXT.matcher(((String) rawValue).trim()).matches()) {
                number = new BigDecimal(((String) rawValue).trim());
            }
        } catch (NumberFormatException ex) { // NaN、Infinity
            return false;
        }
        if (number == null) {
            return false;
        }
        BigDecimal stripped = number.stripTrailingZeros();
        if (stripped.precision() > 15) {
            return false;
        }
        double value = number.doubleValue();
        if (Double.isInfinite(value) || BigDecimal.valueOf(value).compareTo(number) != 0) {
            return false;
        }
        // 3. 寫入：整數在 long 範圍記憶體成整數，超出 long 的存成 double（不溢位成負數）；顯示文字按格式 ct.fa（沒有或常規時同 Excel 的常規顯示）
        String fa = ct == null ? null : ct.getString("fa");
        Object cellValue = value;
        if (number.signum() == 0 || stripped.scale() <= 0) {
            try {
                cellValue = number.longValueExact();
            } catch (ArithmeticException ex) {
                cellValue = value;
            }
        }
        v.put(KEY_VALUE, cellValue);
        v.put(KEY_DISPLAY, StrUtil.isEmpty(fa) || "General".equalsIgnoreCase(fa) ? NumberToTextConverter.toText(value)
                : numberFormatter.formatRawCellContents(value, -1, fa));
        if (ct == null) {
            ct = new JSONObject();
            ct.put("fa", "General");
            v.put(KEY_CELL_TYPE, ct);
        }
        ct.put("t", "n");
        return true;
    }

    // ========== 橫向擴充套件、分組與交叉表、條件隱藏行（上游跟進 UP-F05） ==========

    /**
     * 展開一個工作表之前：找出分組單元格，算出橫向佔多列的範本單元格，見類註解的差異 11；
     * 橫向擴充套件伸進跨行合併區域（展開出的值會被蓋住）時丟擲 AJ_EXCEL_LAYOUT_UNSUPPORTED
     */
    private void prepareLayout(List<JSONObject> cellData) {
        rowGroupCells.clear();
        columnGroupCells.clear();
        rowWidths.clear();
        rowExtraShifts.clear();
        pendingShifts.clear();
        groupCache.clear();
        // 1. 分組單元格：帶 group=1 的動態單元格，橫向的按列登記、縱向的按行登記
        for (JSONObject cell : cellData) {
            Integer r = cell.getInteger(KEY_ROW);
            Integer c = cell.getInteger(KEY_COLUMN);
            JSONObject v = r == null || c == null || getCellType(cell) != AjExcelCellTypeEnum.DYNAMIC ? null : cell.getJSONObject(KEY_VALUE);
            if (v == null || !FLAG_TRUE.equals(v.getString(KEY_GROUP)) || parseRef(v.getString(KEY_VALUE)) == null) {
                continue;
            }
            if (isHorizontal(v)) {
                columnGroupCells.computeIfAbsent(c, k -> new TreeMap<>()).put(r, cell);
            } else {
                rowGroupCells.computeIfAbsent(r, k -> new TreeMap<>()).put(c, cell);
            }
        }
        // 2. 橫向佔的列數：橫向擴充套件的單元格為資料行數（分組時為不同值的個數），交叉表的資料格為列分組的值的個數
        for (JSONObject cell : cellData) {
            Integer r = cell.getInteger(KEY_ROW);
            Integer c = cell.getInteger(KEY_COLUMN);
            if (r == null || c == null || getCellType(cell) != AjExcelCellTypeEnum.DYNAMIC) {
                continue;
            }
            // 不帶橫向、分組，上方也沒有橫向分組的普通單元格不涉及，不提前取數
            JSONObject v = cell.getJSONObject(KEY_VALUE);
            if (!isHorizontal(v) && !FLAG_TRUE.equals(v.getString(KEY_GROUP)) && !columnGroupCells.containsKey(c)) {
                continue;
            }
            DataRef ref = parseRef(v.getString(KEY_VALUE));
            List<JSONObject> rows = ref == null ? null : getDataRows(ref.setCode);
            if (rows == null) {
                continue;
            }
            int width = 1;
            if (FLAG_TRUE.equals(v.getString(KEY_GROUP))) {
                width = isHorizontal(v) ? groupRows(cell).size() : 1;
            } else if (findColumnGroup(r, c, ref.setCode) != null) {
                width = groupRows(findColumnGroup(r, c, ref.setCode)).size();
            } else if (isHorizontal(v)) {
                width = rows.size();
            }
            if (width > 1) {
                rowWidths.computeIfAbsent(r, k -> new TreeMap<>()).put(c, width);
            }
        }
        // 3. 跨行的合併區域隨橫向擴充套件右移時：它跨到的下方各行，該列及右側的單元格同樣右移，不被移來的合併區域蓋住；
        //    按起始行從上到下算，被帶動右移的跨行合併區域再帶動更下方的行
        if (rowWidths.isEmpty()) {
            return;
        }
        List<JSONObject> mergeStarts = new ArrayList<>();
        for (JSONObject cell : cellData) {
            JSONObject v = cell.get(KEY_VALUE) instanceof Map ? cell.getJSONObject(KEY_VALUE) : null;
            if (cell.getInteger(KEY_ROW) != null && cell.getInteger(KEY_COLUMN) != null && v != null && isMergeStart(v)
                    && getInt(v.getJSONObject(KEY_MERGE_CELL), KEY_ROW_SPAN, 1) > 1) {
                mergeStarts.add(cell);
            }
        }
        mergeStarts.sort(Comparator.comparingInt(cell -> cell.getIntValue(KEY_ROW)));
        for (JSONObject cell : mergeStarts) {
            int r = cell.getIntValue(KEY_ROW);
            int c = cell.getIntValue(KEY_COLUMN);
            int shift = columnShift(r, c);
            int rs = getInt(cell.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL), KEY_ROW_SPAN, 1);
            for (int row = r + 1; shift != 0 && row < r + rs; row++) {
                rowExtraShifts.computeIfAbsent(row, k -> new TreeMap<>()).merge(c, shift, Integer::sum);
            }
        }
        // 4. 跨行合併區域跨到的行，左側自身的橫向擴充套件伸進合併區域時，展開出的值會被合併區域蓋住：不支援，明確報錯
        for (JSONObject cell : mergeStarts) {
            int r = cell.getIntValue(KEY_ROW);
            int c = cell.getIntValue(KEY_COLUMN);
            JSONObject mc = cell.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL);
            int rs = getInt(mc, KEY_ROW_SPAN, 1);
            int mergeColumn = mapColumn(columnShifts, r, c, false);
            for (int row = r + 1; row < r + rs; row++) {
                TreeMap<Integer, Integer> widths = rowWidths.get(row);
                for (Integer column : widths == null ? Collections.<Integer>emptySet() : widths.headMap(c, false).keySet()) {
                    if (mapColumn(columnShifts, row, column, true) >= mergeColumn) {
                        throw exception(AJ_EXCEL_LAYOUT_UNSUPPORTED, new CellReference(row, column).formatAsString()
                                + " 橫向擴充套件後與合併區域 " + new CellRangeAddress(r, r + rs - 1, c,
                                c + Math.max(getInt(mc, KEY_COLUMN_SPAN, 1), 1) - 1).formatAsString() + " 重疊");
                    }
                }
            }
        }
    }

    /**
     * 展開橫向擴充套件、分組，或要按分組彙總的動態單元格（不合並的），見類註解的差異 11：
     * 1. 分組單元格：資料集裡每個不同的值一個單元格，縱向向下、橫向向右排列（按第一次出現的順序）
     * 2. 橫向擴充套件、沒有分組的：每行資料一個單元格，向右排列
     * 3. 同一範本行左側有同一資料集的縱向分組單元格（行分組）、或同一範本列上方有橫向分組單元格（列分組）的：
     *    行分組的每個值一行、列分組的每個值一列，值為同時屬於這一行、這一列的資料行的彙總（數值求和，否則取第一個非空值），
     *    兩者都有時即交叉表；沒有對應資料的格子輸出空值（保留樣式）
     *
     * @return 是否已處理；不屬於以上情況時返回 false，按普通動態單元格向下展開
     */
    private boolean handleGroupedCell(DataRef ref, String text, String cellStr, JSONObject cellObj, int cnt, int r, int c,
                                      Map<Integer, Integer> colAddCntMap, JSONArray output) {
        // 1. 判斷型別
        JSONObject v = cellObj.getJSONObject(KEY_VALUE);
        boolean group = FLAG_TRUE.equals(v.getString(KEY_GROUP));
        boolean horizontal = isHorizontal(v);
        JSONObject rowGroup = group ? null : findRowGroup(r, c, ref.setCode);
        JSONObject columnGroup = group ? null : findColumnGroup(r, c, ref.setCode);
        if (!group && !horizontal && rowGroup == null && columnGroup == null) {
            return false;
        }
        List<JSONObject> rows = getDataRows(ref.setCode);
        if (rows == null) {
            return true;
        }
        String placeholder = ref.placeholder();
        String hideIf = v.getString(KEY_HIDE_IF);
        int top = cnt + r;

        // 2. 分組單元格：每個不同的值一個單元格，用該值第一次出現的資料行生成
        if (group) {
            int index = 0;
            for (List<JSONObject> groupRows : groupRows(cellObj).values()) {
                JSONObject row = groupRows.get(0);
                output.add(newDynamicCell(ref, text, placeholder, cellStr, row,
                        horizontal ? top : top + index, horizontal ? c + index : c));
                if (!horizontal && matchesCondition(hideIf, row == null ? null : row.get(ref.fieldLabel))) {
                    hideRows(top + index, 1);
                }
                index++;
            }
            if (!horizontal && index > 0) {
                colAddCntMap.put(c, cnt + index - 1);
            }
            return true;
        }
        // 3. 橫向擴充套件、沒有分組：每行資料一個單元格，向右排列
        if (rowGroup == null && columnGroup == null) {
            for (int j = 0; j < rows.size(); j++) {
                output.add(newDynamicCell(ref, text, placeholder, cellStr, rows.get(j), top, c + j));
            }
            return true;
        }
        // 4. 按行分組、列分組彙總：先把資料行按 (行分組的值, 列分組的值) 歸類
        DataRef rowRef = rowGroup == null ? null : parseRef(rowGroup.getJSONObject(KEY_VALUE).getString(KEY_VALUE));
        DataRef columnRef = columnGroup == null ? null : parseRef(columnGroup.getJSONObject(KEY_VALUE).getString(KEY_VALUE));
        List<String> rowKeys = rowGroup == null ? Collections.singletonList(null) : new ArrayList<>(groupRows(rowGroup).keySet());
        List<String> columnKeys = columnGroup == null ? Collections.singletonList(null) : new ArrayList<>(groupRows(columnGroup).keySet());
        Map<List<String>, List<JSONObject>> buckets = new HashMap<>();
        for (JSONObject row : rows) {
            List<String> key = Arrays.asList(rowRef == null ? null : groupKey(row, rowRef.fieldLabel),
                    columnRef == null ? null : groupKey(row, columnRef.fieldLabel));
            buckets.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
        }
        // 5. 逐格輸出彙總值；只有行分組時可按條件隱藏行
        for (int i = 0; i < rowKeys.size(); i++) {
            for (int j = 0; j < columnKeys.size(); j++) {
                Object value = aggregate(buckets.get(Arrays.asList(rowKeys.get(i), columnKeys.get(j))), ref.fieldLabel);
                JSONObject row = new JSONObject();
                row.put(ref.fieldLabel, value);
                output.add(newDynamicCell(ref, text, placeholder, cellStr, row, top + i, c + j));
                if (columnGroup == null && matchesCondition(hideIf, value)) {
                    hideRows(top + i, 1);
                }
            }
        }
        if (rowGroup != null && !rowKeys.isEmpty() && !columnKeys.isEmpty()) {
            colAddCntMap.put(c, cnt + rowKeys.size() - 1);
        }
        return true;
    }

    /**
     * 是否橫向擴充套件的單元格
     */
    private static boolean isHorizontal(JSONObject v) {
        return EXPAND_HORIZONTAL.equals(v.getString(KEY_EXPAND));
    }

    /**
     * 同一範本行、左側最近的同一資料集的縱向分組單元格
     */
    private JSONObject findRowGroup(int r, int c, String setCode) {
        TreeMap<Integer, JSONObject> cells = rowGroupCells.get(r);
        return cells == null ? null : findGroup(cells.headMap(c, false), setCode);
    }

    /**
     * 同一範本列、上方最近的同一資料集的橫向分組單元格
     */
    private JSONObject findColumnGroup(int r, int c, String setCode) {
        TreeMap<Integer, JSONObject> cells = columnGroupCells.get(c);
        return cells == null ? null : findGroup(cells.headMap(r, false), setCode);
    }

    /**
     * 在候選的分組單元格里，從靠近目前位置的一端往遠處找，第一個繫結同一資料集的單元格
     */
    private JSONObject findGroup(NavigableMap<Integer, JSONObject> cells, String setCode) {
        for (JSONObject cell : cells.descendingMap().values()) {
            DataRef ref = parseRef(cell.getJSONObject(KEY_VALUE).getString(KEY_VALUE));
            if (ref != null && ref.setCode.equals(setCode)) {
                return cell;
            }
        }
        return null;
    }

    /**
     * 分組單元格的資料行按欄位值分組，按值第一次出現的順序；空值歸為一組
     */
    private LinkedHashMap<String, List<JSONObject>> groupRows(JSONObject groupCell) {
        return groupCache.computeIfAbsent(groupCell, cell -> {
            LinkedHashMap<String, List<JSONObject>> groups = new LinkedHashMap<>();
            DataRef ref = parseRef(cell.getJSONObject(KEY_VALUE).getString(KEY_VALUE));
            List<JSONObject> rows = ref == null ? null : getDataRows(ref.setCode);
            if (rows != null) {
                for (JSONObject row : rows) {
                    groups.computeIfAbsent(groupKey(row, ref.fieldLabel), k -> new ArrayList<>()).add(row);
                }
            }
            return groups;
        });
    }

    /**
     * 資料行在分組欄位上的值；行或值為空時返回空串，即空值歸為一組
     */
    private static String groupKey(JSONObject row, String field) {
        String value = row == null ? null : row.getString(field);
        return isBlank(value) ? "" : value;
    }

    /**
     * 彙總資料行的欄位值：非空值都是數字時求和，否則取第一個非空值；沒有非空值時為 null
     */
    static Object aggregate(List<JSONObject> rows, String field) {
        if (rows == null) {
            return null;
        }
        Object first = null;
        BigDecimal sum = BigDecimal.ZERO;
        boolean numeric = true;
        for (JSONObject row : rows) {
            Object value = row == null ? null : row.get(field);
            if (value == null || isBlank(value.toString())) {
                continue;
            }
            if (first == null) {
                first = value;
            }
            if (numeric && value instanceof Number) {
                try {
                    sum = sum.add(new BigDecimal(value.toString()));
                    continue;
                } catch (NumberFormatException ignored) { // NaN、Infinity
                }
            }
            numeric = false;
        }
        return first == null ? null : numeric ? sum : first;
    }

    /**
     * 是否滿足隱藏行條件，見類註解的差異 11：空 / 為空 / empty、非空 / 不為空 / notEmpty，或「運算子 值」
     * （= == != <> > >= < <=）；兩邊都是數字時按數值比較，否則只支援按文字判斷相等、不等；條件為空或無法識別時不滿足
     */
    static boolean matchesCondition(String condition, Object value) {
        if (StrUtil.isBlank(condition)) {
            return false;
        }
        String cond = condition.trim();
        String text = value == null ? "" : (value instanceof BigDecimal ? ((BigDecimal) value).toPlainString() : value.toString()).trim();
        if (ObjectUtils.equalsAny(cond, "空", "為空", "为空", "empty")) {
            return text.isEmpty();
        }
        if (ObjectUtils.equalsAny(cond, "非空", "不為空", "不为空", "notEmpty")) {
            return !text.isEmpty();
        }
        Matcher matcher = CONDITION.matcher(cond);
        if (!matcher.matches()) {
            return false;
        }
        String op = matcher.group(1);
        String expected = matcher.group(2).trim();
        BigDecimal left = NUMBER_TEXT.matcher(text).matches() ? new BigDecimal(text) : null;
        BigDecimal right = NUMBER_TEXT.matcher(expected).matches() ? new BigDecimal(expected) : null;
        if (left != null && right != null) {
            int cmp = left.compareTo(right);
            switch (op) {
                case ">": return cmp > 0;
                case ">=": return cmp >= 0;
                case "<": return cmp < 0;
                case "<=": return cmp <= 0;
                case "!=":
                case "<>": return cmp != 0;
                default: return cmp == 0;
            }
        }
        switch (op) {
            case "=":
            case "==": return text.equals(expected);
            case "!=":
            case "<>": return !text.equals(expected);
            default: return false;
        }
    }

    /**
     * 隱藏展開後的行：寫入 config.rowhidden（Luckysheet 預覽隱藏，匯出 xlsx 為隱藏行，PDF 不輸出）
     */
    private void hideRows(int from, int count) {
        for (int i = 0; i < count; i++) {
            rowHidden.put(String.valueOf(from + i), 0);
        }
    }

    /**
     * 同一範本行、本格左側的橫向擴充套件使本格右移的列數
     */
    private int columnShift(int r, int c) {
        return mapColumn(columnShifts, r, c, false) - c;
    }

    /**
     * 是否合併區域裡被覆蓋的格子（mc 不帶 rs）
     */
    private static boolean isCoveredCell(JSONObject cellObj) {
        JSONObject v = cellObj.get(KEY_VALUE) instanceof Map ? cellObj.getJSONObject(KEY_VALUE) : null;
        return v != null && v.get(KEY_MERGE_CELL) instanceof Map && !isMergeStart(v);
    }

    /**
     * 範本裡 (row, column) 在橫向擴充套件後的列號（見類註解的差異 11）：同一範本行、左側橫向佔多列的單元格累計右移，
     * 再加上跨行合併區域帶動的右移（起始列不在右側的）；它就是橫向擴充套件的單元格時，end 為 false 取展開後的第一列，為 true 取展開後的最後一列
     *
     * @param shifts 工作表橫向擴充套件造成的右移，見 {@link ColumnShifts}
     */
    static int mapColumn(ColumnShifts shifts, int row, int column, boolean end) {
        int result = column;
        TreeMap<Integer, Integer> rowWidth = shifts.widths.get(row);
        if (rowWidth != null) {
            for (int width : rowWidth.headMap(column, false).values()) {
                result += width - 1;
            }
            if (end && rowWidth.containsKey(column)) {
                result += rowWidth.get(column) - 1;
            }
        }
        TreeMap<Integer, Integer> rowExtra = shifts.extras.get(row);
        if (rowExtra != null) {
            for (int shift : rowExtra.headMap(column, true).values()) {
                result += shift;
            }
        }
        return result;
    }

    /**
     * 一個工作表橫向擴充套件造成的右移，見類註解的差異 11：
     * widths 為橫向佔多列的範本單元格「範本行號 -> (列號 -> 列數)」，同一範本行右側的單元格按它右移；
     * extras 為跨行合併區域右移帶動的下方各行「範本行號 -> (起始列號 -> 右移列數)」，該列及右側的單元格右移
     *
     * @author 芋道原始碼
     */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    static final class ColumnShifts {

        /**
         * 橫向佔多列的範本單元格：「範本行號 -> (列號 -> 列數)」
         */
        private final Map<Integer, TreeMap<Integer, Integer>> widths;
        /**
         * 跨行合併區域右移帶動的下方各行：「範本行號 -> (起始列號 -> 右移列數)」
         */
        private final Map<Integer, TreeMap<Integer, Integer>> extras;

        boolean isEmpty() {
            return widths.isEmpty() && extras.isEmpty();
        }

        /**
         * 有右移的範本行（其他行的列號不變），圖表按行對映列號用，見 AjExcelChartUtil#layoutRuns
         */
        Set<Integer> rows() {
            Set<Integer> rows = new HashSet<>(widths.keySet());
            rows.addAll(extras.keySet());
            return rows;
        }

    }

    /**
     * 範本裡 [firstRow, lastRow] × [firstColumn, lastColumn] 的區域在橫向擴充套件後的起止列：各行的右移相同時返回 {起始列, 結束列}；
     * 跨多個範本行且各行右移不同（不再是矩形）時返回 null
     *
     * @param endExtend 結束列落在橫向擴充套件的單元格上時，是否延伸到展開後的最後一列（公式引用是，邊框否）
     */
    private static int[] mapAreaColumns(ColumnShifts shifts, int firstRow, int lastRow,
                                        int firstColumn, int lastColumn, boolean endExtend) {
        int[] result = null;
        int rowsWithShifts = 0;
        Set<Integer> shiftedRows = new HashSet<>(shifts.widths.keySet());
        shiftedRows.addAll(shifts.extras.keySet());
        for (Integer row : shiftedRows) {
            if (row < firstRow || row > lastRow) {
                continue;
            }
            rowsWithShifts++;
            int[] columns = {mapColumn(shifts, row, firstColumn, false), mapColumn(shifts, row, lastColumn, endExtend)};
            if (result != null && !Arrays.equals(result, columns)) {
                return null;
            }
            result = columns;
        }
        // 區域裡還有沒有右移的行：列號不變，也要一致
        if ((long) lastRow - firstRow + 1 > rowsWithShifts) {
            int[] columns = {firstColumn, lastColumn};
            if (result != null && !Arrays.equals(result, columns)) {
                return null;
            }
            result = columns;
        }
        return result;
    }

    /**
     * 橫向擴充套件後，config.borderInfo 裡的列號按右移改寫（見類註解的差異 11）：單格邊框按所在行右移；選區邊框各行右移相同時整體右移，
     * 不同時保持原樣；邊框不隨擴充套件延伸（同縱向擴充套件，邊框留在範本位置）。不合法的邊框資訊原樣保留，匯出時跳過
     */
    private void shiftBorders(JSONObject config) {
        if (columnShifts.isEmpty() || !(config.get("borderInfo") instanceof List)) {
            return;
        }
        for (Object item : (List<?>) config.get("borderInfo")) {
            if (!(item instanceof JSONObject)) {
                continue;
            }
            JSONObject info = (JSONObject) item;
            try {
                if ("cell".equals(info.getString("rangeType"))) {
                    JSONObject value = info.getJSONObject("value");
                    Integer row = value == null ? null : value.getInteger("row_index");
                    Integer column = value == null ? null : value.getInteger("col_index");
                    if (row != null && column != null) {
                        value.put("col_index", mapColumn(columnShifts, row, column, false));
                    }
                } else if ("range".equals(info.getString("rangeType")) && info.get("range") instanceof List) {
                    for (Object rangeItem : info.getJSONArray("range")) {
                        JSONObject range = (JSONObject) rangeItem;
                        JSONArray rows = range.getJSONArray("row");
                        JSONArray columns = range.getJSONArray("column");
                        int[] mapped = mapAreaColumns(columnShifts, rows.getIntValue(0), rows.getIntValue(rows.size() - 1),
                                columns.getIntValue(0), columns.getIntValue(columns.size() - 1), false);
                        if (mapped != null) {
                            columns.set(0, mapped[0]);
                            columns.set(columns.size() - 1, mapped[1]);
                        }
                    }
                }
            } catch (RuntimeException ignored) { // 邊框資訊不合法：原樣保留，匯出時跳過並記日誌（見 AjXlsExportUtil#applyBorders）
            }
        }
    }

    /**
     * 本次輸出的單元格整體右移，合併資訊按新位置登記到 config.merge
     */
    private static void shiftColumns(JSONArray output, int from, int shift, JSONObject cellMerge, JSONObject merge) {
        for (int i = from; i < output.size(); i++) {
            if (output.get(i) instanceof DeferredCells) {
                ((DeferredCells) output.get(i)).shiftColumn(shift);
                continue;
            }
            JSONObject cell = output.getJSONObject(i);
            cell.put(KEY_COLUMN, cell.getIntValue(KEY_COLUMN) + shift);
            JSONObject mc = cell.get(KEY_VALUE) instanceof Map ? cell.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL) : null;
            if (mc != null && mc.get(KEY_ROW_SPAN) != null) {
                mc.put(KEY_COLUMN, mc.getIntValue(KEY_COLUMN) + shift);
            }
        }
        // 合併資訊與單元格的 mc 是同一個物件，列號已改，按新位置重新登記
        for (Object item : cellMerge.values()) {
            JSONObject mc = (JSONObject) item;
            merge.put(mc.getString(KEY_ROW) + "_" + mc.getString(KEY_COLUMN), mc);
        }
    }

    /**
     * 交叉表覆蓋的列：處理到它下方的單元格時，本列按交叉表擴充套件的行數下移
     */
    private void applyPendingShifts(int r, int c, Map<Integer, Integer> colAddCntMap,
                                    Map<Integer, TreeMap<Integer, int[]>> rowShifts) {
        List<int[]> shifts = pendingShifts.get(c);
        if (shifts == null) {
            return;
        }
        for (Iterator<int[]> it = shifts.iterator(); it.hasNext(); ) {
            int[] shift = it.next();
            if (shift[0] >= r) {
                continue;
            }
            it.remove();
            int before = colAddCntMap.getOrDefault(c, 0);
            colAddCntMap.put(c, before + shift[1]);
            rowShifts.computeIfAbsent(c, k -> new TreeMap<>()).put(shift[0], new int[]{before, before + shift[1], 1, shift[2]});
        }
    }

    // ========== 靜態單元格 ==========

    /**
     * 輸出靜態單元格：位置下移本列已擴充套件的行數；自動擴充套件的單元格按右側單元格的行數向下合併
     *
     * @param cellType 靜態型別：STATIC、STATIC_MERGE、STATIC_AUTO、STATIC_MERGE_AUTO
     */
    private void handleStaticCell(String cellStr, int cnt, int r, int c, Map<String, JSONObject> cellDataMap,
                                  JSONObject merge, Map<Integer, Integer> colAddCntMap, AjExcelCellTypeEnum cellType,
                                  JSONArray output) {
        JSONObject addCell = JSON.parseObject(cellStr);
        switch (cellType) {
            case STATIC_AUTO: {
                // 右側動態單元格的總行數
                int rows = getRightDynamicCellRows(addCell, cellDataMap, 0, cellType);
                initCellPosition(addCell, cnt, merge);
                if (rows > 1) {
                    // 靜態擴充套件單元格變為靜態合併擴充套件單元格：增加 mc 與 config.merge
                    JSONObject mc = new JSONObject();
                    mc.put(KEY_ROW_SPAN, rows);
                    mc.put(KEY_COLUMN_SPAN, 1);
                    mc.put(KEY_ROW, addCell.getIntValue(KEY_ROW));
                    mc.put(KEY_COLUMN, addCell.getIntValue(KEY_COLUMN));
                    addCell.getJSONObject(KEY_VALUE).put(KEY_MERGE_CELL, mc);
                    merge.put(mc.getInteger(KEY_ROW) + "_" + mc.getString(KEY_COLUMN), mc);
                    colAddCntMap.put(c, cnt + rows - 1);
                }
                break;
            }
            case STATIC_MERGE_AUTO: {
                int rows = getRightDynamicCellRows(addCell, cellDataMap, 0, cellType);
                initCellPosition(addCell, cnt, merge);
                if (rows > 0) {
                    // 修改 mc 裡的 rs
                    JSONObject cellMc = addCell.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL);
                    int addCnt = getInt(cellMc, KEY_ROW_SPAN, 1);
                    cellMc.put(KEY_ROW_SPAN, rows);
                    merge.put(cellMc.getInteger(KEY_ROW) + "_" + cellMc.getString(KEY_COLUMN), cellMc);
                    colAddCntMap.put(c, cnt + rows - addCnt);
                }
                break;
            }
            default:
                // STATIC、STATIC_MERGE：不擴充套件，只需要初始化位置
                initCellPosition(addCell, cnt, merge);
                // 記下靜態合併起始格的原位置，被覆蓋的格子據此跟著下移
                if (cellType == AjExcelCellTypeEnum.STATIC_MERGE) {
                    staticMergeStarts.put(r + "," + c, addCell.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL));
                }
                break;
        }
        output.add(addCell);
    }

    /**
     * 初始化單元格位置：加上這一列已經動態增加的行數；有合併時同步 mc 與 config.merge
     */
    private void initCellPosition(JSONObject addCell, int cnt, JSONObject merge) {
        // 1. 行號下移本列已擴充套件的行數
        addCell.put(KEY_ROW, cnt + addCell.getInteger(KEY_ROW));
        // 2. 合併單元格：mc 的行號跟著下移，並登記到 config.merge
        JSONObject mc = addCell.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL);
        if (mc != null) {
            mc.put(KEY_ROW, addCell.getInteger(KEY_ROW));
            merge.put(mc.getInteger(KEY_ROW) + "_" + mc.getString(KEY_COLUMN), mc);
        }
    }

    // ========== 被覆蓋的格子 ==========

    /**
     * 輸出合併區域裡被覆蓋、仍帶隱藏值的格子，見類註解的差異 4：只在起始格已按靜態合併原樣輸出（區域不變）、本格仍在該區域內、
     * 且本格所在列與起始格下移的行數相同時，跟著起始格下移，mc 指向起始格的新位置。
     * 其他情況不輸出，同沒有值的被覆蓋格：起始格不存在或在本格之後、是動態或自動擴充套件的（區域形狀已變），或兩列擴充套件的行數不同
     *
     * @param cnt 本格所在列已經動態增加的行數
     */
    private void handleCoveredCell(JSONObject cellObj, String cellStr, int cnt, int r, int c, JSONArray output) {
        // 1. 找到已輸出的靜態合併起始格
        JSONObject mc = cellObj.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL);
        Integer startRow = mc.getInteger(KEY_ROW);
        Integer startColumn = mc.getInteger(KEY_COLUMN);
        JSONObject startMc = startRow == null || startColumn == null ? null : staticMergeStarts.get(startRow + "," + startColumn);
        if (startMc == null) {
            return;
        }
        // 2. 本格仍在起始格的區域內，且與起始格下移的行數相同
        int rs = getInt(startMc, KEY_ROW_SPAN, 1);
        int cs = getInt(startMc, KEY_COLUMN_SPAN, 1);
        if (r < startRow || r >= startRow + rs || c < startColumn || c >= startColumn + cs
                || startMc.getIntValue(KEY_ROW) - startRow != cnt) {
            return;
        }
        // 3. 跟著起始格下移輸出；起始格因橫向擴充套件右移時，同樣右移（見類註解的差異 11）
        JSONObject addCell = JSON.parseObject(cellStr);
        addCell.put(KEY_ROW, r + cnt);
        addCell.put(KEY_COLUMN, c + startMc.getIntValue(KEY_COLUMN) - startColumn);
        addCell.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL).put(KEY_ROW, startMc.getIntValue(KEY_ROW));
        addCell.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL).put(KEY_COLUMN, startMc.getIntValue(KEY_COLUMN));
        output.add(addCell);
    }

    /**
     * 取得靜態擴充套件單元格右側相鄰單元格的擴充套件行數之和，用來設定目前單元格實際合併的行數
     *
     * @param sumRows 已累計的行數，遞迴時傳入
     */
    private int getRightDynamicCellRows(JSONObject addCell, Map<String, JSONObject> cellDataMap, int sumRows,
                                        AjExcelCellTypeEnum cellType) {
        for (JSONObject rightCell : getRightCells(addCell, cellDataMap, cellType)) {
            AjExcelCellTypeEnum rightType = getCellType(rightCell);
            switch (rightType) {
                case STATIC_AUTO:
                case STATIC_MERGE_AUTO:
                    // 右側也是靜態擴充套件單元格：遞迴
                    sumRows = getRightDynamicCellRows(rightCell, cellDataMap, sumRows, rightType);
                    break;
                case BLANK:
                case STATIC:
                    // 不擴充套件的單元格佔 1 行
                    sumRows++;
                    break;
                case STATIC_MERGE:
                    // 靜態合併單元格佔 rs 行
                    sumRows += getInt(rightCell.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL), KEY_ROW_SPAN, 1);
                    break;
                default:
                    // 動態單元格佔資料集的行數（分組、按行分組彙總時為分組的個數，橫向擴充套件時為 1 行），至少 1 行
                    sumRows += Math.max(dynamicRowCount(rightCell, rightType), 1);
                    break;
            }
        }
        return sumRows;
    }

    /**
     * 動態單元格向下展開的行數（不計合併的 rs，同源）：資料集的行數；縱向分組為不同值的個數，按行分組彙總為行分組的個數，
     * 橫向擴充套件、只按列分組彙總為 1 行，見類註解的差異 11；取不到資料時為 0
     */
    private int dynamicRowCount(JSONObject cell, AjExcelCellTypeEnum cellType) {
        JSONObject v = cell.getJSONObject(KEY_VALUE);
        DataRef ref = parseRef(v.getString(KEY_VALUE));
        List<JSONObject> rows = ref == null ? null : getDataRows(ref.setCode);
        if (rows == null) {
            return 0;
        }
        Integer r = cell.getInteger(KEY_ROW);
        Integer c = cell.getInteger(KEY_COLUMN);
        if (cellType != AjExcelCellTypeEnum.DYNAMIC || r == null || c == null) {
            return rows.size();
        }
        if (FLAG_TRUE.equals(v.getString(KEY_GROUP))) {
            return isHorizontal(v) ? 1 : groupRows(cell).size();
        }
        JSONObject rowGroup = findRowGroup(r, c, ref.setCode);
        if (rowGroup != null) {
            return groupRows(rowGroup).size();
        }
        return isHorizontal(v) || findColumnGroup(r, c, ref.setCode) != null ? 1 : rows.size();
    }

    /**
     * 取得擴充套件單元格右側相鄰的所有單元格：自身位置 (r, c)、合併 rs 行 cs 列時，取 (r .. r+rs-1, c+cs) 這些位置上存在的單元格
     */
    private List<JSONObject> getRightCells(JSONObject addCell, Map<String, JSONObject> cellDataMap,
                                           AjExcelCellTypeEnum cellType) {
        // 1. 自身佔的行數、列數：不合並的擴充套件單元格佔 1 行 1 列，合併的取 mc 的 rs、cs
        int cellR = addCell.getInteger(KEY_ROW);
        int cellC = addCell.getInteger(KEY_COLUMN);
        int rs = 0;
        int cs = 0;
        if (cellType == AjExcelCellTypeEnum.STATIC_AUTO) {
            rs = 1;
            cs = 1;
        } else if (cellType == AjExcelCellTypeEnum.STATIC_MERGE_AUTO) {
            JSONObject mc = addCell.getJSONObject(KEY_VALUE).getJSONObject(KEY_MERGE_CELL);
            rs = getInt(mc, KEY_ROW_SPAN, 1);
            cs = getInt(mc, KEY_COLUMN_SPAN, 1);
        }
        // 2. 緊挨著右邊一列、同樣行範圍裡存在的單元格
        List<JSONObject> rightCells = new ArrayList<>();
        for (int i = 0; i < rs; i++) {
            JSONObject cell = cellDataMap.get((cellR + i) + "," + (cellC + cs));
            if (cell != null) {
                rightCells.add(cell);
            }
        }
        return rightCells;
    }

    // ========== 公式引用 ==========

    /**
     * 按各列擴充套件的行數改寫公式的引用（上游跟進 UP-30），在全部工作表展開之後執行；跨工作表的引用按被引用工作表的擴充套件改寫：
     * 1. 引用的單元格在擴充套件單元格的下方：行號跟著下移，與單元格展開後的實際位置一致；擴充套件單元格上方、沒有擴充套件的列不變
     * 2. 區域引用：起始行取起始格的新位置；結束行落在擴充套件的單元格上時延伸到展開後實際佔到的最後一行，如 B2 展開 10 行後
     *    SUM(B2:B2) 改為 SUM(B2:B11)、SUM(B2:B3) 改為 SUM(B2:B12)；跨多列的區域取各列中最早的起始行、最晚的結束行。
     *    引用落在擴充套件單元格範本裡的合併範圍內（含自動擴充套件的合併縮短、變長）時，起始取展開後的第一行、結束取實際的最後一行，
     *    不會出現負的、倒序的行號；改寫後仍倒序或越界時整個公式不改寫
     * 3. 單格引用擴充套件單元格本身時指向展開後的第一行；整列引用（A:A）、引用其他工作簿或多個工作表的不變；
     *    跨工作表的引用按工作表名稱找被引用的工作表（不區分大小寫，同 Excel），擴充套件記錄按工作表的順序取，名稱重複或為空的工作表互不影響
     * 4. 改寫後的區域會包含公式單元格自身時（範本裡就引用到自身，是按展開後的位置手寫的舊公式，如合計行寫 SUM(C3:C5)），整個公式不改寫，
     *    保持舊範本的結果；跨多列的區域取外接矩形後包含自身時同樣不改寫
     * 5. 區域引用跨多個範本行、各行橫向右移不同（如 A1 橫向擴充套件後 B1 移到 D1、B2 不動，SUM(B1:B2) 不再是矩形）：
     *    保留原公式會讀到擴充套件出的值，拆成多段又會改變 INDEX、ROWS 等函式的語義，丟擲 AJ_EXCEL_LAYOUT_UNSUPPORTED，預覽與匯出都報錯
     * 公式無法解析（POI 不支援的寫法、引用不存在的工作表等）時原樣保留，重算時按 AjXlsExportUtil 的規則顯示；引用沒有變化的公式文字不變。
     * 公式單元格自身的位置已在展開時下移；Luckysheet 的計算鏈 calcChain 記的是公式單元格的位置，同步改行號
     *
     * 與源的差異：源原樣保留公式，展開後引用仍指向範本裡的位置，合計等公式算到錯誤的區間
     */
    private void shiftFormulas(List<JSONObject> sheets) {
        // 1. 沒有任何列擴充套件、也沒有橫向右移時不改
        if (sheetRowShifts.stream().allMatch(Map::isEmpty) && sheetColumnShifts.stream().allMatch(ColumnShifts::isEmpty)) {
            return;
        }
        // 2. 解析公式用的工作簿：按工作表名稱建空工作表，供跨工作表的引用解析；名稱不合法或重名時換成佔位名稱，引用它的公式無法解析、原樣保留
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            for (int i = 0; i < sheets.size(); i++) {
                String name = StrUtil.toStringOrNull(sheets.get(i).get(KEY_NAME));
                try {
                    workbook.createSheet(name);
                } catch (RuntimeException ex) {
                    workbook.createSheet("aj_sheet_" + i);
                }
            }
            XSSFEvaluationWorkbook evaluationWorkbook = XSSFEvaluationWorkbook.create(workbook);
            // 3. 逐個工作表改寫公式單元格的 f、計算鏈的行號
            for (int i = 0; i < sheets.size(); i++) {
                JSONObject sheet = sheets.get(i);
                if (sheet.get(KEY_CELL_DATA) instanceof List) {
                    for (Object item : (List<?>) sheet.get(KEY_CELL_DATA)) {
                        JSONObject cell = item instanceof JSONObject ? (JSONObject) item : null;
                        JSONObject v = cell != null && cell.get(KEY_VALUE) instanceof JSONObject ? cell.getJSONObject(KEY_VALUE) : null;
                        String formula = v == null || !(v.get(KEY_FORMULA) instanceof String) ? null : v.getString(KEY_FORMULA);
                        String shifted = StrUtil.isEmpty(formula) ? null : shiftFormula(evaluationWorkbook, i, formula,
                                cell.getIntValue(KEY_ROW), cell.getIntValue(KEY_COLUMN));
                        if (shifted != null) {
                            v.put(KEY_FORMULA, shifted);
                        }
                    }
                }
                // 圖表的顯式系列：各引用按同一規則改寫（位置傳 -1，不算引用到自身）
                int sheetIndex = i;
                AjExcelChartUtil.shiftSeriesRefs(sheet, ref -> shiftFormula(evaluationWorkbook, sheetIndex, ref, -1, -1));
                shiftCalcChain(sheet, sheetRowShifts.get(i), sheetColumnShifts.get(i));
            }
        } catch (IOException ex) {
            // 記憶體工作簿的 close 不會丟擲
            throw new IllegalStateException(ex);
        }
    }

    /**
     * 改寫一個公式的引用，規則見 {@link #shiftFormulas}
     *
     * @param row    公式單元格展開後的行號
     * @param column 公式單元格的列號
     * @return 改寫後的公式（帶 =）；無法解析、引用沒有變化或改寫後會引用到自身時返回 null
     */
    private String shiftFormula(XSSFEvaluationWorkbook workbook, int sheetIndex, String formula, int row, int column) {
        // 1. 解析
        Ptg[] ptgs;
        try {
            ptgs = FormulaParser.parse(formula.startsWith("=") ? formula.substring(1) : formula, workbook, FormulaType.CELL, sheetIndex);
        } catch (RuntimeException ex) {
            return null;
        }
        // 2. 逐個改寫單格引用、區域引用
        boolean changed = false;
        for (Ptg ptg : ptgs) {
            if (!(ptg instanceof RefPtgBase) && !(ptg instanceof AreaPtgBase)) {
                continue;
            }
            // 引用的工作表：帶工作表名的取它，引用其他工作簿或多個工作表的不改
            if (ptg instanceof Pxg && (((Pxg) ptg).getExternalWorkbookNumber() > 0
                    || (ptg instanceof Pxg3D && ((Pxg3D) ptg).getLastSheetName() != null))) {
                continue;
            }
            int targetSheet = ptg instanceof Pxg ? workbook.getSheetIndex(((Pxg) ptg).getSheetName()) : sheetIndex;
            Map<Integer, TreeMap<Integer, int[]>> shifts = targetSheet < 0 || targetSheet >= sheetRowShifts.size()
                    ? null : sheetRowShifts.get(targetSheet);
            ColumnShifts columns = shifts == null ? null : sheetColumnShifts.get(targetSheet);
            if (shifts == null || (shifts.isEmpty() && columns.isEmpty())) {
                continue;
            }
            if (ptg instanceof RefPtgBase) {
                // 行號按範本列、列號按範本行改寫（橫向右移，見類註解的差異 11）
                RefPtgBase ref = (RefPtgBase) ptg;
                int newRow = mapRow(shifts, ref.getColumn(), ref.getRow(), false);
                int newColumn = mapColumn(columns, ref.getRow(), ref.getColumn(), false);
                if (newColumn > MAX_COLUMN_INDEX) {
                    return null;
                }
                if (newRow != ref.getRow() || newColumn != ref.getColumn()) {
                    ref.setRow(newRow);
                    ref.setColumn(newColumn);
                    changed = true;
                }
                continue;
            }
            AreaPtgBase area = (AreaPtgBase) ptg;
            if (area.getFirstRow() == 0 && area.getLastRow() >= MAX_ROW_INDEX) { // 整列引用
                continue;
            }
            // 區域：各列中最早的起始行、最晚的結束行；區域裡有沒擴充套件的列時，原行號也參與比較
            int firstRow = Integer.MAX_VALUE;
            int lastRow = Integer.MIN_VALUE;
            int shiftedColumns = 0;
            for (Integer shiftedColumn : shifts.keySet()) {
                if (shiftedColumn >= area.getFirstColumn() && shiftedColumn <= area.getLastColumn()) {
                    firstRow = Math.min(firstRow, mapRow(shifts, shiftedColumn, area.getFirstRow(), false));
                    lastRow = Math.max(lastRow, mapRow(shifts, shiftedColumn, area.getLastRow(), true));
                    shiftedColumns++;
                }
            }
            if (shiftedColumns < area.getLastColumn() - area.getFirstColumn() + 1) {
                firstRow = Math.min(firstRow, area.getFirstRow());
                lastRow = Math.max(lastRow, area.getLastRow());
            }
            // 改寫後包含公式單元格自身：按展開後的位置手寫的舊公式，整個公式不改寫，見 shiftFormulas 的規則 4
            if (firstRow < 0 || firstRow > lastRow) { // 倒序、越界：不改寫，見 shiftFormulas 的規則 2
                return null;
            }
            // 列號按橫向右移（見類註解的差異 11）：結束列落在橫向擴充套件的單元格上時延伸到展開後的最後一列；
            // 各行右移不同時區域不再是矩形，保留原公式會靜默算錯、拆開又會改變函式語義，明確報錯，見 shiftFormulas 的規則 5
            int[] areaColumns = mapAreaColumns(columns, area.getFirstRow(), area.getLastRow(),
                    area.getFirstColumn(), area.getLastColumn(), true);
            if (areaColumns == null) {
                throw exception(AJ_EXCEL_LAYOUT_UNSUPPORTED, "公式 " + formula + " 引用的區域 "
                        + area.toFormulaString() + " 橫向擴充套件後各行錯位");
            }
            if (areaColumns[1] > MAX_COLUMN_INDEX) {
                return null;
            }
            if (targetSheet == sheetIndex && row >= firstRow && row <= lastRow
                    && column >= areaColumns[0] && column <= areaColumns[1]) {
                return null;
            }
            if (firstRow != area.getFirstRow() || lastRow != area.getLastRow()
                    || areaColumns[0] != area.getFirstColumn() || areaColumns[1] != area.getLastColumn()) {
                area.setFirstRow(firstRow);
                area.setLastRow(lastRow);
                area.setFirstColumn(areaColumns[0]);
                area.setLastColumn(areaColumns[1]);
                changed = true;
            }
        }
        // 3. 有變化時重新生成公式文字
        return changed ? "=" + FormulaRenderer.toFormulaString(workbook, ptgs) : null;
    }

    /**
     * 計算鏈裡公式單元格的行號，按本列擴充套件的行數下移；列號按橫向右移（見類註解的差異 11），同公式單元格自身展開後的位置
     */
    private static void shiftCalcChain(JSONObject sheet, Map<Integer, TreeMap<Integer, int[]>> shifts,
                                       ColumnShifts columns) {
        if ((shifts.isEmpty() && columns.isEmpty()) || !(sheet.get(KEY_CALC_CHAIN) instanceof List)) {
            return;
        }
        for (Object item : (List<?>) sheet.get(KEY_CALC_CHAIN)) {
            if (!(item instanceof JSONObject)) {
                continue;
            }
            JSONObject chain = (JSONObject) item;
            Integer r = chain.getInteger(KEY_ROW);
            Integer c = chain.getInteger(KEY_COLUMN);
            if (r != null && c != null) {
                chain.put(KEY_ROW, mapRow(shifts, c, r, false));
                chain.put(KEY_COLUMN, mapColumn(columns, r, c, false));
            }
        }
    }

    /**
     * 範本裡 (row, column) 在展開後的行號：本列在它上方擴充套件的行數累計下移；它落在擴充套件的單元格（含範本裡該單元格合併的範圍）上時，
     * end 為 false 取展開後的第一行，為 true 取展開後實際佔到的最後一行
     */
    static int mapRow(Map<Integer, TreeMap<Integer, int[]>> shifts, int column, int row, boolean end) {
        TreeMap<Integer, int[]> columnShifts = shifts.get(column);
        if (columnShifts == null) {
            return row;
        }
        Map.Entry<Integer, int[]> floor = columnShifts.floorEntry(row);
        int result;
        if (floor != null && row < floor.getKey() + floor.getValue()[SHIFT_SPAN]) {
            int[] shift = floor.getValue();
            result = end ? shift[SHIFT_LAST_ROW] : floor.getKey() + shift[SHIFT_BEFORE];
        } else {
            result = floor == null ? row : row + floor.getValue()[SHIFT_AFTER];
        }
        return Math.min(result, MAX_ROW_INDEX);
    }

    // ========== 單元格型別、佔位符、取數 ==========

    /**
     * 判斷單元格型別，同源：
     * 1. 沒有值物件或 v.v 為空：空白；但有樣式、富文欄位、公式或是合併起始格的，為靜態（合併起始格為靜態合併），見類註解的差異 3
     * 2. 合併區域裡被覆蓋、仍帶隱藏值的格子：靜態合併，見類註解的差異 4
     * 3. 文字里有 #{ 和 }：動態（有 mc 時為動態合併）
     * 4. auto 為 1（設計器勾選了自動擴充套件）：靜態擴充套件（有 mc 時為靜態合併擴充套件）
     * 5. 其他：靜態（有 mc 時為靜態合併）
     */
    AjExcelCellTypeEnum getCellType(JSONObject cellObject) {
        JSONObject value = cellObject.get(KEY_VALUE) instanceof Map ? cellObject.getJSONObject(KEY_VALUE) : null;
        if (value == null) {
            return AjExcelCellTypeEnum.BLANK;
        }
        if (!value.containsKey(KEY_VALUE) || isBlank(value.getString(KEY_VALUE))) {
            if (!hasContentWithoutValue(value)) {
                return AjExcelCellTypeEnum.BLANK;
            }
            return isMergeStart(value) ? AjExcelCellTypeEnum.STATIC_MERGE : AjExcelCellTypeEnum.STATIC;
        }
        String text = value.getString(KEY_VALUE);
        boolean auto = FLAG_TRUE.equals(value.getString(KEY_AUTO));
        boolean merged = value.get(KEY_MERGE_CELL) instanceof Map;
        // 合併區域裡被覆蓋、仍帶隱藏值的格子：不取數、不自動擴充套件，由 handleCoveredCell 決定是否跟著起始格輸出，見類註解的差異 4
        if (merged && !isMergeStart(value)) {
            return AjExcelCellTypeEnum.STATIC_MERGE;
        }
        if (text.contains(PLACEHOLDER_START) && text.contains(PLACEHOLDER_END)) {
            return merged ? AjExcelCellTypeEnum.DYNAMIC_MERGE : AjExcelCellTypeEnum.DYNAMIC;
        }
        if (auto) {
            return merged ? AjExcelCellTypeEnum.STATIC_MERGE_AUTO : AjExcelCellTypeEnum.STATIC_AUTO;
        }
        return merged ? AjExcelCellTypeEnum.STATIC_MERGE : AjExcelCellTypeEnum.STATIC;
    }

    /**
     * 沒有值（v.v 為空）的單元格是否仍要輸出：有樣式（背景色、字型、對齊等）、富文欄位（ct.s）、公式，或是合併區域的起始格。
     * 只有顯示文字 m、格式 ct（不帶 s）、auto（及 expand、group、hideIf）的不算；合併區域裡被覆蓋的格子（mc 不帶 rs）不輸出，由起始格的合併資訊覆蓋，
     * 否則輸出後會用不完整的 mc 改寫 config.merge
     */
    private static boolean hasContentWithoutValue(JSONObject value) {
        if (value.get(KEY_MERGE_CELL) instanceof Map && !isMergeStart(value)) {
            return false;
        }
        for (Map.Entry<String, Object> entry : value.entrySet()) {
            String key = entry.getKey();
            if (entry.getValue() == null || ObjectUtils.equalsAny(key, KEY_VALUE, KEY_DISPLAY, KEY_AUTO, KEY_EXPAND, KEY_GROUP, KEY_HIDE_IF)) {
                continue;
            }
            if (KEY_CELL_TYPE.equals(key)) {
                Object ct = entry.getValue();
                Object inline = ct instanceof Map ? ((Map<?, ?>) ct).get(KEY_INLINE_STRINGS) : null;
                if (inline instanceof Collection && !((Collection<?>) inline).isEmpty()) {
                    return true;
                }
                continue;
            }
            // 樣式、公式（f）、合併起始格的 mc 等
            return true;
        }
        return false;
    }

    /**
     * 是否合併區域的起始格：mc 帶 rs（被覆蓋的格子只有 r、c）
     */
    private static boolean isMergeStart(JSONObject value) {
        Object mc = value.get(KEY_MERGE_CELL);
        return mc instanceof Map && ((Map<?, ?>) mc).get(KEY_ROW_SPAN) != null;
    }

    /**
     * 解析 #{資料集編碼.欄位}：取第一個 "#{" 與第一個 "}" 之間的內容，按第一個 "." 切成資料集編碼與欄位（上游跟進 UP-05）
     *
     * 與源的差異：源按全部 "." 切分、欄位只取第二段，SQL 列標籤本身帶點號（未起別名的 t.name、FROM_UNIXTIME(t.c/1000) 等）時取不到值；
     * 資料集編碼同源取第一個點號之前的部分，之後整段都是欄位名；不帶點號的欄位與源相同
     *
     * @return 資料集編碼與欄位；不合法或資料集編碼不被允許時為 null
     */
    private DataRef parseRef(String text) {
        // 1. 取 #{ 與 } 之間的內容
        if (text == null || !text.contains(PLACEHOLDER_START) || !text.contains(PLACEHOLDER_END)) {
            return null;
        }
        int start = text.indexOf(PLACEHOLDER_START) + PLACEHOLDER_START.length();
        int end = text.indexOf(PLACEHOLDER_END);
        if (start >= end) {
            return null;
        }
        // 2. 按第一個 . 切成資料集編碼、欄位，任一為空視為不合法
        String substring = text.substring(start, end);
        int dot = substring.indexOf('.');
        if (dot < 0) {
            return null;
        }
        String setCode = substring.substring(0, dot);
        String fieldLabel = substring.substring(dot + 1);
        if (StrUtil.isBlank(setCode) || StrUtil.isBlank(fieldLabel)) {
            return null;
        }
        // 3. 資料集編碼不在允許範圍（匿名分享時只允許 set_codes 裡登記過的）
        if (setCodeFilter != null && !setCodeFilter.test(setCode)) {
            return null;
        }
        return new DataRef(setCode, fieldLabel);
    }

    /**
     * 取資料集的資料行，同一個資料集一次展開只取一次
     */
    private List<JSONObject> getDataRows(String setCode) {
        if (!setMap.containsKey(setCode)) {
            setMap.put(setCode, dataSetService.getDataSetDataPage(setCode, getContextData(setCode)));
        }
        PageResult<JSONObject> data = setMap.get(setCode);
        return data == null ? null : data.getList();
    }

    /**
     * 本資料集的查詢引數；沒有傳查詢引數時返回 null
     */
    private Map<String, Object> getContextData(String setCode) {
        if (setParam == null) {
            return null;
        }
        Map<String, Object> map = new HashMap<>();
        if (setParam.get(setCode) instanceof Map) {
            map.putAll(setParam.getJSONObject(setCode));
        }
        return map;
    }

    /**
     * 是否空白，同源 commons-lang3 StringUtils.isBlank：null、空串，或全部字元滿足 Character.isWhitespace。
     * 與 hutool StrUtil.isBlank 不同，NBSP（U+00A0）、零寬不換行空格（U+FEFF）等不算空白
     */
    static boolean isBlank(String text) {
        return text == null || text.chars().allMatch(ch -> Character.isWhitespace((char) ch));
    }

    /**
     * 讀取整數，物件為空或沒有該鍵時返回預設值
     */
    private static int getInt(JSONObject object, String key, int defaultValue) {
        return object == null ? defaultValue : ObjUtil.defaultIfNull(object.getInteger(key), defaultValue);
    }

    /**
     * 佔位符 #{資料集編碼.欄位} 的解析結果
     */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class DataRef {

        /**
         * 資料集編碼
         */
        private final String setCode;
        /**
         * 欄位名
         */
        private final String fieldLabel;

        /**
         * @return 還原出的佔位符，用來在單元格原文裡替換
         */
        private String placeholder() {
            return PLACEHOLDER_START + setCode + "." + fieldLabel + PLACEHOLDER_END;
        }

    }

}
