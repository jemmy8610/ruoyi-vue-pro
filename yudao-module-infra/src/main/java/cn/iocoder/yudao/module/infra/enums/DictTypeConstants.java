package cn.iocoder.yudao.module.infra.enums;

/**
 * Infra 字典型別的列舉類
 *
 * @author 芋道原始碼
 */
public interface DictTypeConstants {

    String USER_TYPE = "user_type"; // 使用者型別

    String JOB_STATUS = "infra_job_status"; // 排程任務狀態的列舉
    String JOB_LOG_STATUS = "infra_job_log_status"; // 排程任務日誌狀態的列舉

    String API_ERROR_LOG_PROCESS_STATUS = "infra_api_error_log_process_status"; // API 錯誤日誌的處理狀態的列舉

    String CONFIG_TYPE = "infra_config_type"; // 參數設定型別
    String BOOLEAN_STRING = "infra_boolean_string"; // Boolean 是否型別

    String OPERATE_TYPE = "infra_operate_type"; // 操作型別

}
