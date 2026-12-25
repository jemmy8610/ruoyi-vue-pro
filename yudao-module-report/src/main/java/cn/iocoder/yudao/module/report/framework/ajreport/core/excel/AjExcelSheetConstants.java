package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

/**
 * 內部工作表模型（工作表陣列，結構沿用源 AJ-Report 的工作簿 JSON）裡的常用鍵，{@link AjExcelSheetExpander} 展開資料集、
 * {@link AjXlsExportUtil} 寫 xlsx、{@link AjUniverSnapshotReader} 與 {@link AjUniverSnapshotWriter} 讀寫快照共用
 *
 * 只收錄兩邊都要讀寫的結構鍵；字型、對齊、邊框等樣式鍵只在匯出處使用一次，就近寫在註解旁
 *
 * @author 芋道原始碼
 */
interface AjExcelSheetConstants {

    /**
     * 工作表：單元格陣列，每個元素是 {r, c, v}
     */
    String KEY_CELL_DATA = "celldata";
    /**
     * 工作表：配置，含 merge、borderInfo、columnlen、rowlen
     */
    String KEY_CONFIG = "config";
    /**
     * 配置：合併單元格，鍵為 "行_列"，值同單元格的 mc
     */
    String KEY_MERGE = "merge";

    /**
     * 單元格：行號，從 0 開始
     */
    String KEY_ROW = "r";
    /**
     * 單元格：列號，從 0 開始
     */
    String KEY_COLUMN = "c";
    /**
     * 單元格的值物件；值物件裡同名的 v 是原始值
     */
    String KEY_VALUE = "v";
    /**
     * 值物件：顯示文字
     */
    String KEY_DISPLAY = "m";
    /**
     * 值物件：合併資訊 {r, c, rs, cs}；只有合併區域左上角的單元格帶 rs、cs
     */
    String KEY_MERGE_CELL = "mc";
    /**
     * 合併資訊：合併的行數
     */
    String KEY_ROW_SPAN = "rs";
    /**
     * 合併資訊：合併的列數
     */
    String KEY_COLUMN_SPAN = "cs";
    /**
     * 值物件：是否自動擴充套件，AJ-Report 設計器加的欄位
     */
    String KEY_AUTO = "auto";
    /**
     * 值物件：動態單元格的擴充套件方向，h 為橫向（向右），其他為縱向（向下），芋道新增（上游跟進 UP-F05）
     */
    String KEY_EXPAND = "expand";
    /**
     * 擴充套件方向：橫向
     */
    String EXPAND_HORIZONTAL = "h";
    /**
     * 值物件：動態單元格是否分組（相同的值只出一格），1 為是，芋道新增（上游跟進 UP-F05）
     */
    String KEY_GROUP = "group";
    /**
     * 值物件：動態單元格的隱藏行條件，如 {@code <0}、{@code =0}、{@code 空}，滿足時隱藏展開出的這一行，芋道新增（上游跟進 UP-F05）
     */
    String KEY_HIDE_IF = "hideIf";
    /**
     * 工作表 config：隱藏的行，{行號: 0}
     */
    String KEY_ROW_HIDDEN = "rowhidden";
    /**
     * 值物件：單元格格式 {fa, t}；富文字單元格另帶內聯文欄位 s
     */
    String KEY_CELL_TYPE = "ct";
    /**
     * 單元格格式：富文字的內聯文欄位陣列，每段 {v, 字型樣式}；富文字單元格可以沒有 v.v
     */
    String KEY_INLINE_STRINGS = "s";
    /**
     * 工作表：插入的圖片，{圖片編號: {src, default: {left, top, width, height}, crop: {...}}}，位置、大小單位是畫素
     */
    String KEY_IMAGES = "images";
    /**
     * 工作表：名稱
     */
    String KEY_NAME = "name";
    /**
     * 工作表：公式計算鏈，每項 {r, c, index, ...} 是一個公式單元格的位置
     */
    String KEY_CALC_CHAIN = "calcChain";
    /**
     * 值物件：公式，如 =SUM(A1:A3)
     */
    String KEY_FORMULA = "f";
    /**
     * 工作表：Excel 報表的檢視設定（芋道新增；快照裡在 custom 上，讀取器掛到第一個工作表），只放在第一個帶它的工作表上，作用於整個工作簿：
     * 1. params：查詢引數的控制元件，{資料集編碼: {引數名: {label 顯示名, type 控制元件（text、number、date、datetime、select）,
     *    multiple 多選, dictType 字典型別, options 固定選項 [{label, value}]}}}；引數本身及預設值仍是 setParam（上游跟進 UP-F01）
     * 2. pageOrientation：列印、匯出的紙張方向，portrait 或 landscape，紙張為 A4；沒有時不寫頁面設定、PDF 為 A4 縱向（上游跟進 UP-F03）
     * 3. hideHeaders、hideBlank：檢視器隱藏行號列標、收起有內容區域以外的空白（上游跟進 UP-F04），隻影響檢視器
     */
    String KEY_VIEW_CONFIG = "ajViewConfig";

    /**
     * 開關類欄位（auto、工作表的 hide、status）的「是」，Luckysheet 存成字串或數字 1
     */
    String FLAG_TRUE = "1";

}
