package cn.iocoder.yudao.module.report.enums;

import cn.iocoder.yudao.framework.common.exception.ErrorCode;

/**
 * Report 錯誤碼列舉類
 *
 * report 系統，使用 1-003-000-000 段
 *
 * @author 芋道原始碼
 */
public interface ErrorCodeConstants {

    // ========== GoView 模組 1-003-000-000 ==========
    ErrorCode GO_VIEW_PROJECT_NOT_EXISTS = new ErrorCode(1_003_000_000, "GoView 專案不存在");
    ErrorCode GO_VIEW_SQL_INVALID = new ErrorCode(1_003_000_001, "GoView SQL 不合法：{}");
    ErrorCode GO_VIEW_SQL_DB_NOT_SUPPORTED = new ErrorCode(1_003_000_002,
            "GoView SQL 查詢不支援目前資料庫（{}），僅支援 MySQL、MariaDB、PostgreSQL");
    ErrorCode GO_VIEW_SQL_TRANSACTION_NOT_SUPPORTED = new ErrorCode(1_003_000_003,
            "GoView SQL 查詢不能在多資料來源本地事務（@DSTransactional）中執行");
    ErrorCode GO_VIEW_SQL_ROWS_EXCEED = new ErrorCode(1_003_000_004, "GoView SQL 查詢結果超過 {} 行，請縮小查詢範圍");

    // ========== UReport2 模組 1-003-001-000 ==========
    ErrorCode UREPORT2_FILE_NOT_EXISTS = new ErrorCode(1_003_001_000, "UReport2 報表範本不存在");

    // ========== AJ-Report 通用 1-003-002-000 ==========
    // AJ-Report 使用 1-003-002-000 ~ 1-003-002-279 段，按小模組再分：通用 000–019、資料來源 020–049、資料集 050–089、
    // 資料集指令碼 090–109、報表 110–129、大屏 130–159、Excel 160–189、分享 190–219、Word 220–249、PDF 250–279
    ErrorCode AJ_DATA_VERSION_CONFLICT = new ErrorCode(1_003_002_001, "資料已被他人修改，請重新整理後重試");
    ErrorCode AJ_PARAM_TOO_LONG = new ErrorCode(1_003_002_002, "{} 長度不能超過 {}");
    ErrorCode AJ_PARAM_REQUIRED = new ErrorCode(1_003_002_003, "{} 不能為空");
    ErrorCode AJ_HTTP_RESPONSE_TOO_LARGE = new ErrorCode(1_003_002_009, "響應體超過 {} 位元組，請縮小查詢範圍");

    // ========== AJ-Report 資料來源 1-003-002-020 ==========
    ErrorCode AJ_DATA_SOURCE_NOT_EXISTS = new ErrorCode(1_003_002_020, "資料來源不存在");
    ErrorCode AJ_DATA_SOURCE_CODE_DUPLICATE = new ErrorCode(1_003_002_021, "資料來源編碼已存在");
    ErrorCode AJ_DATA_SOURCE_TYPE_NOT_SUPPORTED = new ErrorCode(1_003_002_022, "資料來源型別 {} 不支援");
    ErrorCode AJ_DATA_SOURCE_CONFIG_INVALID = new ErrorCode(1_003_002_023, "資料來源連線配置不合法：{}");
    ErrorCode AJ_DATA_SOURCE_CONNECTION_FAILED = new ErrorCode(1_003_002_025, "資料來源連線失敗：{}");
    ErrorCode AJ_DATA_SOURCE_EXECUTE_FAILED = new ErrorCode(1_003_002_026, "資料來源執行失敗：{}");
    ErrorCode AJ_DATA_SOURCE_QUERY_TIMEOUT = new ErrorCode(1_003_002_027, "資料來源查詢超時（{} 秒），請縮小查詢範圍");
    ErrorCode AJ_DATA_SOURCE_ROWS_EXCEED = new ErrorCode(1_003_002_028, "資料來源查詢結果超過 {} 行，請縮小查詢範圍");
    ErrorCode AJ_DATA_SOURCE_IMMUTABLE = new ErrorCode(1_003_002_029, "資料來源的編碼和型別建立後不可修改");
    ErrorCode AJ_DATA_SOURCE_VERSION_REQUIRED = new ErrorCode(1_003_002_031, "缺少版本號，請重新整理後重試");
    ErrorCode AJ_DATA_SOURCE_TYPE_DISABLED = new ErrorCode(1_003_002_032, "資料來源型別 {} 未啟用，請在字典 report_aj_data_source_type 中啟用");
    ErrorCode AJ_DATA_SOURCE_AUTH_FAILED = new ErrorCode(1_003_002_033, "HTTP 資料來源權限驗證失敗：{}");

    // ========== AJ-Report 資料集 1-003-002-050 ==========
    ErrorCode AJ_DATA_SET_NOT_EXISTS = new ErrorCode(1_003_002_050, "資料集不存在");
    ErrorCode AJ_DATA_SET_CODE_DUPLICATE = new ErrorCode(1_003_002_051, "資料集編碼已存在");
    ErrorCode AJ_DATA_SET_IMMUTABLE = new ErrorCode(1_003_002_052, "資料集的編碼建立後不可修改");
    ErrorCode AJ_DATA_SET_VERSION_REQUIRED = new ErrorCode(1_003_002_053, "缺少版本號，請重新整理後重試");
    ErrorCode AJ_DATA_SET_TYPE_NOT_SUPPORTED = new ErrorCode(1_003_002_054, "資料集型別 {} 不支援，僅支援 sql、http");
    ErrorCode AJ_DATA_SET_TRANSFORM_TYPE_NOT_SUPPORTED = new ErrorCode(1_003_002_055, "資料轉換型別 {} 不支援，僅支援 js、javaBean、dict");
    ErrorCode AJ_DATA_SET_SCRIPT_FORBIDDEN = new ErrorCode(1_003_002_056, "沒有指令碼許可權（report:aj:data-set:script），不能新增、修改含 JS/Groovy 指令碼的內容");
    ErrorCode AJ_DATA_SET_PARAM_VERIFY_FAILED = new ErrorCode(1_003_002_058, "查詢引數驗證未透過");
    ErrorCode AJ_DATA_SET_PARAM_INCOMPLETE = new ErrorCode(1_003_002_059, "查詢引數替換不完整，請檢查佔位符對應的引數");
    ErrorCode AJ_DATA_SET_SQL_TEMPLATE_INVALID = new ErrorCode(1_003_002_060, "SQL 裡的引數無法繫結：{}");
    ErrorCode AJ_DATA_SET_SQL_DYNAMIC_INVALID = new ErrorCode(1_003_002_061, "動態 SQL 指令不合法：{}");
    ErrorCode AJ_DATA_SET_PAGE_INVALID = new ErrorCode(1_003_002_064, "分頁引數不合法：{}");
    ErrorCode AJ_DATA_SET_PAGE_NOT_SUPPORTED = new ErrorCode(1_003_002_065, "資料來源型別 {} 不支援分頁取數");
    ErrorCode AJ_DATA_SET_HTTP_CONFIG_INVALID = new ErrorCode(1_003_002_066, "HTTP 資料集配置不合法：{}");
    ErrorCode AJ_DATA_SET_RESULT_PARSE_FAILED = new ErrorCode(1_003_002_067, "解析返回資料失敗：{}");
    ErrorCode AJ_DATA_SET_DICT_INVALID = new ErrorCode(1_003_002_068, "字典轉換配置不合法：{}");
    ErrorCode AJ_DATA_SET_DEFINITION_INVALID = new ErrorCode(1_003_002_069, "資料集定義不合法：{}");
    ErrorCode AJ_DATA_SET_CHILD_ID_DUPLICATE = new ErrorCode(1_003_002_070, "資料集{}的編號 {} 重複，請重新整理後重試");
    ErrorCode AJ_DATA_SET_TRANSFORM_STAGE_INVALID = new ErrorCode(1_003_002_071, "資料轉換的執行階段不合法：{}");
    ErrorCode AJ_DATA_SET_QUERY_INVALID = new ErrorCode(1_003_002_072, "資料集查詢配置不合法：{}");
    ErrorCode AJ_DATA_SET_PAGE_ORDER_REQUIRED = new ErrorCode(1_003_002_073,
            "資料來源型別 {} 分頁取數需要 SQL 帶最外層的 ORDER BY，請按唯一鍵（或含唯一鍵的列組合）排序後重試");
    ErrorCode AJ_DATA_SET_PAGE_ORDER_NOT_COLUMN = new ErrorCode(1_003_002_074,
            "資料來源型別 {} 的 SQL 已用 TOP 或 OFFSET 限定行數，分頁取數時最外層 ORDER BY 須是查詢結果裡的列（列名、別名或序號；庫區分大小寫時須與查詢中的大小寫相同）");
    ErrorCode AJ_DATA_SET_SQL_XML_INVALID = new ErrorCode(1_003_002_075, "SQL 的 MyBatis 動態標籤不合法：{}");

    // ========== AJ-Report 資料集指令碼 1-003-002-090 ==========
    ErrorCode AJ_SCRIPT_EXECUTE_ERROR = new ErrorCode(1_003_002_091, "指令碼執行錯誤：{}");

    // ========== AJ-Report 報表 1-003-002-110 ==========
    ErrorCode AJ_REPORT_NOT_EXISTS = new ErrorCode(1_003_002_110, "報表不存在");
    ErrorCode AJ_REPORT_CODE_DUPLICATE = new ErrorCode(1_003_002_111, "報表編碼已存在");
    ErrorCode AJ_REPORT_TYPE_NOT_SUPPORTED = new ErrorCode(1_003_002_112, "報表型別 {} 不支援");
    ErrorCode AJ_REPORT_IMMUTABLE = new ErrorCode(1_003_002_113, "報表的編碼和型別建立後不可修改");
    ErrorCode AJ_REPORT_VERSION_REQUIRED = new ErrorCode(1_003_002_114, "缺少版本號，請重新整理後重試");
    ErrorCode AJ_REPORT_NO_ACCESS = new ErrorCode(1_003_002_115, "沒有該報表的訪問許可權");

    // ========== AJ-Report 大屏 1-003-002-130 ==========
    ErrorCode AJ_DASHBOARD_REPORT_TYPE_INVALID = new ErrorCode(1_003_002_130, "報表 {} 不是大屏報表");
    ErrorCode AJ_DASHBOARD_NOT_DESIGNED = new ErrorCode(1_003_002_131, "大屏尚未儲存設計內容，無法匯出");
    ErrorCode AJ_DASHBOARD_IMPORT_FILE_INVALID = new ErrorCode(1_003_002_132, "匯入檔案不合法：{}");
    ErrorCode AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED = new ErrorCode(1_003_002_133, "匯入檔案超出限制：{}");
    ErrorCode AJ_DASHBOARD_IMPORT_PERMISSION_DENIED = new ErrorCode(1_003_002_134,
            "匯入檔案包含資料集定義，需要許可權 {}，目前帳號沒有該許可權，已拒絕整個匯入");
    ErrorCode AJ_DASHBOARD_EXPORT_FAILED = new ErrorCode(1_003_002_135, "匯出大屏失敗：{}");
    ErrorCode AJ_DASHBOARD_EXPORT_TYPE_INVALID = new ErrorCode(1_003_002_136, "匯出方式 {} 不支援，只能是 0、1、2");
    ErrorCode AJ_DASHBOARD_EXPORT_PERMISSION_DENIED = new ErrorCode(1_003_002_137,
            "匯出完整包（含資料集定義）需要許可權 {}，目前帳號沒有該許可權");
    ErrorCode AJ_DASHBOARD_DATA_PAGE_TABLE_ONLY = new ErrorCode(1_003_002_138, "只有表格元件支援分頁取數");
    ErrorCode AJ_DASHBOARD_DATA_SET_NOT_ALLOWED = new ErrorCode(1_003_002_139, "資料集不在該大屏的訪問範圍內");
    ErrorCode AJ_DASHBOARD_CONTENT_INVALID = new ErrorCode(1_003_002_129, "大屏設計內容不是合法的 JSON 物件");

    // ========== AJ-Report 資料報表（Excel、Word、PDF 共用） 1-003-002-140 ==========
    ErrorCode AJ_DOCUMENT_PRINT_UNSUPPORTED = new ErrorCode(1_003_002_140, "該型別的報表不支援列印");
    ErrorCode AJ_DOCUMENT_EXPORT_TYPE_UNSUPPORTED = new ErrorCode(1_003_002_141, "該型別的報表不支援匯出為 {}");

    // ========== AJ-Report Excel 1-003-002-160 ==========
    ErrorCode AJ_EXCEL_CONTENT_NOT_EXISTS = new ErrorCode(1_003_002_162, "報表尚未儲存內容，請先在設計器中儲存");
    ErrorCode AJ_EXCEL_JSON_INVALID = new ErrorCode(1_003_002_163, "報表內容不是合法的工作簿 JSON");
    ErrorCode AJ_EXCEL_JSON_TOO_LARGE = new ErrorCode(1_003_002_164, "報表內容過大（{} 位元組），不能超過 {} 位元組");
    ErrorCode AJ_EXCEL_SET_PARAM_INVALID = new ErrorCode(1_003_002_165, "查詢引數不是合法的 JSON 物件：{}");
    ErrorCode AJ_EXCEL_EXPORT_TYPE_UNSUPPORTED = new ErrorCode(1_003_002_166, "不支援的匯出型別：{}");
    ErrorCode AJ_EXCEL_EXPORT_FAILED = new ErrorCode(1_003_002_168, "報表匯出失敗：{}");
    ErrorCode AJ_EXCEL_PDF_FONT_NOT_FOUND = new ErrorCode(1_003_002_169,
            "匯出 PDF 找不到可用的中文字型，請在伺服器安裝中文字型，或配置 yudao.report.ajreport.excel.pdf-font-path 指向一個帶 TrueType 輪廓的中文字型檔案（.ttf、.ttc，如文泉驛微米黑；CFF 輪廓的 .otf、Noto Sans CJK 不支援子集嵌入）");
    ErrorCode AJ_EXCEL_PDF_FONT_INVALID = new ErrorCode(1_003_002_170,
            "yudao.report.ajreport.excel.pdf-font-path 配置的字型檔案無法使用：{}");
    ErrorCode AJ_EXCEL_LAYOUT_UNSUPPORTED = new ErrorCode(1_003_002_171, "範本暫不支援：{}，請調整範本後重試");
    ErrorCode AJ_EXCEL_IMPORT_FAILED = new ErrorCode(1_003_002_172, "Excel 檔案匯入失敗：{}");

    // ========== AJ-Report 分享 1-003-002-190 ==========
    ErrorCode AJ_SHARE_NOT_EXISTS = new ErrorCode(1_003_002_190, "分享不存在");
    ErrorCode AJ_SHARE_LINK_INVALID = new ErrorCode(1_003_002_191, "分享連結已失效");
    ErrorCode AJ_SHARE_NO_PERMISSION = new ErrorCode(1_003_002_192, "沒有許可權分享該型別的報表");
    ErrorCode AJ_SHARE_CODE_GENERATE_FAILED = new ErrorCode(1_003_002_194, "生成分享編碼失敗，請重試");
    ErrorCode AJ_SHARE_VERIFY_FAILED = new ErrorCode(1_003_002_195, "分享碼輸入不正確");
    ErrorCode AJ_SHARE_VERIFY_LOCKED = new ErrorCode(1_003_002_196, "分享碼輸錯次數過多，請稍後再試");
    ErrorCode AJ_SHARE_DATA_SET_NOT_ALLOWED = new ErrorCode(1_003_002_197, "資料集不在該分享的訪問範圍內");

    // ========== AJ-Report Word 1-003-002-220 ==========
    ErrorCode AJ_WORD_JSON_INVALID = new ErrorCode(1_003_002_222, "報表內容不是合法的文件 JSON");
    ErrorCode AJ_WORD_JSON_TOO_LARGE = new ErrorCode(1_003_002_223, "報表內容過大（{} 位元組），不能超過 {} 位元組");
    ErrorCode AJ_WORD_SET_PARAM_INVALID = new ErrorCode(1_003_002_224, "查詢引數不是合法的 JSON 物件：{}");
    ErrorCode AJ_WORD_CONTENT_NOT_EXISTS = new ErrorCode(1_003_002_225, "報表尚未儲存內容，請先在設計器中儲存");
    ErrorCode AJ_WORD_TEMPLATE_UNSUPPORTED = new ErrorCode(1_003_002_226, "範本暫不支援：{}，請調整範本後重試");
    ErrorCode AJ_WORD_EXPORT_FAILED = new ErrorCode(1_003_002_227, "報表匯出失敗：{}");
    ErrorCode AJ_WORD_IMPORT_FAILED = new ErrorCode(1_003_002_228, "Word 檔案匯入失敗：{}");

    // ========== AJ-Report PDF 1-003-002-250 ==========
    ErrorCode AJ_PDF_JSON_INVALID = new ErrorCode(1_003_002_252, "報表內容不是合法的 PDF 快照 JSON");
    ErrorCode AJ_PDF_JSON_TOO_LARGE = new ErrorCode(1_003_002_253, "報表內容過大（{} 位元組），不能超過 {} 位元組");
    ErrorCode AJ_PDF_SET_PARAM_INVALID = new ErrorCode(1_003_002_254, "查詢引數不是合法的 JSON 物件：{}");
    ErrorCode AJ_PDF_CONTENT_NOT_EXISTS = new ErrorCode(1_003_002_255, "報表尚未儲存內容，請先在設計器中儲存");
    ErrorCode AJ_PDF_TEMPLATE_UNSUPPORTED = new ErrorCode(1_003_002_256, "範本暫不支援：{}，請調整範本後重試");
    ErrorCode AJ_PDF_EXPORT_FAILED = new ErrorCode(1_003_002_257, "報表匯出失敗：{}");
    ErrorCode AJ_PDF_IMPORT_FAILED = new ErrorCode(1_003_002_258, "PDF 檔案匯入失敗：{}");

    // ========== AJ 列印範本（HiPrint）1-003-003-000 ==========
    ErrorCode AJ_PRINT_NOT_EXISTS = new ErrorCode(1_003_003_000, "列印範本不存在");
    ErrorCode AJ_PRINT_CODE_DUPLICATE = new ErrorCode(1_003_003_001, "列印範本編碼已存在");
    ErrorCode AJ_PRINT_VERSION_CONFLICT = new ErrorCode(1_003_003_002, "列印範本已被他人修改，請重新整理後重試");
    ErrorCode AJ_PRINT_CONTENT_INVALID = new ErrorCode(1_003_003_003, "列印範本內容不合法：{}（{}）");
    ErrorCode AJ_PRINT_DATA_SET_NOT_BOUND = new ErrorCode(1_003_003_004, "列印範本未關聯資料集，請先在設計器中選擇並儲存");
    ErrorCode AJ_PRINT_SET_PARAM_INVALID = new ErrorCode(1_003_003_006, "查詢引數不是合法的 JSON 物件：{}");
    ErrorCode AJ_PRINT_DATA_VERSION_CHANGED = new ErrorCode(1_003_003_007, "列印範本已被修改（如更換了資料集），請重新開啟後再取數");

}
