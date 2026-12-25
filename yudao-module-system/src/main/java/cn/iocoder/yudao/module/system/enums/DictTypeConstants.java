package cn.iocoder.yudao.module.system.enums;

/**
 * System 字典型別的列舉類
 *
 * @author 芋道原始碼
 */
public interface DictTypeConstants {

    String USER_TYPE = "user_type"; // 使用者型別
    String COMMON_STATUS = "common_status"; // 系統狀態

    // ========== SYSTEM 模組 ==========

    String USER_SEX = "system_user_sex"; // 使用者性別
    String DATA_SCOPE = "system_data_scope"; // 資料範圍

    String LOGIN_TYPE = "system_login_type"; // 登入日誌的型別
    String LOGIN_RESULT = "system_login_result"; // 登入結果

    String SMS_CHANNEL_CODE = "system_sms_channel_code"; // 簡訊渠道編碼
    String SMS_TEMPLATE_TYPE = "system_sms_template_type"; // 簡訊範本型別
    String SMS_SEND_STATUS = "system_sms_send_status"; // 簡訊傳送狀態
    String SMS_RECEIVE_STATUS = "system_sms_receive_status"; // 簡訊接收狀態

}
