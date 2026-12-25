package cn.iocoder.yudao.module.infra.enums;

import cn.iocoder.yudao.framework.common.exception.ErrorCode;

/**
 * Infra 錯誤碼列舉類
 *
 * infra 系統，使用 1-001-000-000 段
 */
public interface ErrorCodeConstants {

    // ========== 參數設定 1-001-000-000 ==========
    ErrorCode CONFIG_NOT_EXISTS = new ErrorCode(1_001_000_001, "參數設定不存在");
    ErrorCode CONFIG_KEY_DUPLICATE = new ErrorCode(1_001_000_002, "參數設定 key 重複");
    ErrorCode CONFIG_CAN_NOT_DELETE_SYSTEM_TYPE = new ErrorCode(1_001_000_003, "不能刪除型別為系統內建的參數設定");
    ErrorCode CONFIG_GET_VALUE_ERROR_IF_VISIBLE = new ErrorCode(1_001_000_004, "取得參數設定失敗，原因：不允許取得不可見設定");

    // ========== 排程任務 1-001-001-000 ==========
    ErrorCode JOB_NOT_EXISTS = new ErrorCode(1_001_001_000, "排程任務不存在");
    ErrorCode JOB_HANDLER_EXISTS = new ErrorCode(1_001_001_001, "排程任務的處理器已經存在");
    ErrorCode JOB_CHANGE_STATUS_INVALID = new ErrorCode(1_001_001_002, "只允許修改為開啟或者關閉狀態");
    ErrorCode JOB_CHANGE_STATUS_EQUALS = new ErrorCode(1_001_001_003, "排程任務已經處於該狀態，無需修改");
    ErrorCode JOB_UPDATE_ONLY_NORMAL_STATUS = new ErrorCode(1_001_001_004, "只有開啟狀態的任務，才可以修改");
    ErrorCode JOB_CRON_EXPRESSION_VALID = new ErrorCode(1_001_001_005, "CRON 表示式不正確");
    ErrorCode JOB_HANDLER_BEAN_NOT_EXISTS = new ErrorCode(1_001_001_006, "排程任務的處理器 Bean 不存在，注意 Bean 預設首字母小寫");
    ErrorCode JOB_HANDLER_BEAN_TYPE_ERROR = new ErrorCode(1_001_001_007, "排程任務的處理器 Bean 型別不正確，未實現 JobHandler 介面");

    // ========== API 錯誤日誌 1-001-002-000 ==========
    ErrorCode API_ERROR_LOG_NOT_FOUND = new ErrorCode(1_001_002_000, "API 錯誤日誌不存在");
    ErrorCode API_ERROR_LOG_PROCESSED = new ErrorCode(1_001_002_001, "API 錯誤日誌已處理");
    ErrorCode API_ERROR_LOG_PROCESS_STATUS_INVALID = new ErrorCode(1_001_002_002, "API 錯誤日誌的處理狀態只能是已處理或已忽略");

    // ========= 檔案相關 1-001-003-000 =================
    ErrorCode FILE_PATH_EXISTS = new ErrorCode(1_001_003_000, "檔案路徑已存在");
    ErrorCode FILE_NOT_EXISTS = new ErrorCode(1_001_003_001, "檔案不存在");
    ErrorCode FILE_IS_EMPTY = new ErrorCode(1_001_003_002, "檔案為空");
    ErrorCode FILE_PATH_INVALID = new ErrorCode(1_001_003_003, "檔案路徑不正確");
    ErrorCode FILE_TYPE_NOT_ALLOWED = new ErrorCode(1_001_003_004, "不支援的檔案型別");

    // ========== 程式碼產生器 1-001-004-000 ==========
    ErrorCode CODEGEN_TABLE_EXISTS = new ErrorCode(1_001_004_002, "表定義已經存在");
    ErrorCode CODEGEN_IMPORT_TABLE_NULL = new ErrorCode(1_001_004_001, "匯入的表不存在");
    ErrorCode CODEGEN_IMPORT_COLUMNS_NULL = new ErrorCode(1_001_004_002, "匯入的欄位不存在");
    ErrorCode CODEGEN_TABLE_NOT_EXISTS = new ErrorCode(1_001_004_004, "表定義不存在");
    ErrorCode CODEGEN_COLUMN_NOT_EXISTS = new ErrorCode(1_001_004_005, "欄位定義不存在");
    ErrorCode CODEGEN_SYNC_COLUMNS_NULL = new ErrorCode(1_001_004_006, "同步的欄位不存在");
    ErrorCode CODEGEN_SYNC_NONE_CHANGE = new ErrorCode(1_001_004_007, "同步失敗，不存在改變");
    ErrorCode CODEGEN_TABLE_INFO_TABLE_COMMENT_IS_NULL = new ErrorCode(1_001_004_008, "資料庫的表註解未填寫");
    ErrorCode CODEGEN_TABLE_INFO_COLUMN_COMMENT_IS_NULL = new ErrorCode(1_001_004_009, "資料庫的表欄位({})註解未填寫");
    ErrorCode CODEGEN_MASTER_TABLE_NOT_EXISTS = new ErrorCode(1_001_004_010, "主表(id={})定義不存在，請檢查");
    ErrorCode CODEGEN_SUB_COLUMN_NOT_EXISTS = new ErrorCode(1_001_004_011, "子表的欄位(id={})不存在，請檢查");
    ErrorCode CODEGEN_MASTER_GENERATION_FAIL_NO_SUB_TABLE = new ErrorCode(1_001_004_012, "主表生成程式碼失敗，原因：它沒有子表");
    ErrorCode CODEGEN_MASTER_TABLE_NAME_DUPLICATE = new ErrorCode(1_001_004_013,
            "主子表規範化類名({})重複，請調整主表或子表類名");
    ErrorCode CODEGEN_MASTER_TABLE_FIELD_DUPLICATE = new ErrorCode(1_001_004_014,
            "主子表屬性名({})重複，請調整主表欄位、子表類名或關聯關係");
    ErrorCode CODEGEN_TREE_COLUMN_NOT_EXISTS = new ErrorCode(1_001_004_015, "樹表的欄位(id={})不存在，請檢查");
    ErrorCode CODEGEN_SYNC_DELETE_COLUMN_REFERENCED = new ErrorCode(1_001_004_016,
            "同步失敗，資料庫已刪除的欄位({})仍被樹表或子表的關聯配置引用，請先修改產生設定");

    // ========== 檔案設定 1-001-006-000 ==========
    ErrorCode FILE_CONFIG_NOT_EXISTS = new ErrorCode(1_001_006_000, "檔案設定不存在");
    ErrorCode FILE_CONFIG_DELETE_FAIL_MASTER = new ErrorCode(1_001_006_001, "該檔案設定不允許刪除，原因：它是主設定，刪除會導致無法上傳檔案");
    ErrorCode FILE_CONFIG_STORAGE_INVALID = new ErrorCode(1_001_006_002, "檔案設定的儲存器({})不合法，儲存器不允許修改，請刪除後重新建立");

    // ========== 資料來源設定 1-001-007-000 ==========
    ErrorCode DATA_SOURCE_CONFIG_NOT_EXISTS = new ErrorCode(1_001_007_000, "資料來源設定不存在");
    ErrorCode DATA_SOURCE_CONFIG_NOT_OK = new ErrorCode(1_001_007_001, "資料來源設定不正確，無法進行連線");

    // ========== 學生 1-001-201-000 ==========
    ErrorCode DEMO01_CONTACT_NOT_EXISTS = new ErrorCode(1_001_201_000, "示例聯絡人不存在");
    ErrorCode DEMO02_CATEGORY_NOT_EXISTS = new ErrorCode(1_001_201_001, "示例分類不存在");
    ErrorCode DEMO02_CATEGORY_EXITS_CHILDREN = new ErrorCode(1_001_201_002, "存在存在子示例分類，無法刪除");
    ErrorCode DEMO02_CATEGORY_PARENT_NOT_EXITS = new ErrorCode(1_001_201_003,"父級示例分類不存在");
    ErrorCode DEMO02_CATEGORY_PARENT_ERROR = new ErrorCode(1_001_201_004, "不能設定自己為父示例分類");
    ErrorCode DEMO02_CATEGORY_NAME_DUPLICATE = new ErrorCode(1_001_201_005, "已經存在該名字的示例分類");
    ErrorCode DEMO02_CATEGORY_PARENT_IS_CHILD = new ErrorCode(1_001_201_006, "不能設定自己的子示例分類為父示例分類");
    ErrorCode DEMO03_STUDENT_NOT_EXISTS = new ErrorCode(1_001_201_007, "學生不存在");
    ErrorCode DEMO03_COURSE_NOT_EXISTS = new ErrorCode(1_001_201_008, "學生課程不存在");
    ErrorCode DEMO03_GRADE_NOT_EXISTS = new ErrorCode(1_001_201_009, "學生班級不存在");
    ErrorCode DEMO03_GRADE_EXISTS = new ErrorCode(1_001_201_010, "學生班級已存在");

}
