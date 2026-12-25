package cn.iocoder.yudao.module.member.enums;

import cn.iocoder.yudao.framework.common.exception.ErrorCode;

/**
 * Member 錯誤碼列舉類
 * <p>
 * member 系統，使用 1-004-000-000 段
 */
public interface ErrorCodeConstants {

    // ========== 使用者相關  1-004-001-000 ============
    ErrorCode USER_NOT_EXISTS = new ErrorCode(1_004_001_000, "使用者不存在");
    ErrorCode USER_MOBILE_NOT_EXISTS = new ErrorCode(1_004_001_001, "手機號碼未註冊使用者");
    ErrorCode USER_MOBILE_USED = new ErrorCode(1_004_001_002, "修改手機失敗，該手機號碼({})已經被使用");
    ErrorCode USER_POINT_NOT_ENOUGH = new ErrorCode(1_004_001_003, "使用者積分餘額不足");
    ErrorCode USER_EMAIL_USED = new ErrorCode(1_004_001_004, "修改信箱失敗，該信箱({})已經被使用");

    // ========== AUTH 模組 1-004-003-000 ==========
    ErrorCode AUTH_LOGIN_BAD_CREDENTIALS = new ErrorCode(1_004_003_000, "登入失敗，帳號密碼不正確");
    ErrorCode AUTH_LOGIN_USER_DISABLED = new ErrorCode(1_004_003_001, "登入失敗，帳號被禁用");
    ErrorCode AUTH_SOCIAL_USER_NOT_FOUND = new ErrorCode(1_004_003_005, "登入失敗，解析不到三方登入資訊");
    ErrorCode AUTH_MOBILE_USED = new ErrorCode(1_004_003_007, "手機號碼已經被使用");

    // ========== 使用者收件地址 1-004-004-000 ==========
    ErrorCode ADDRESS_NOT_EXISTS = new ErrorCode(1_004_004_000, "使用者收件地址不存在");

    //========== 使用者標籤 1-004-006-000 ==========
    ErrorCode TAG_NOT_EXISTS = new ErrorCode(1_004_006_000, "使用者標籤不存在");
    ErrorCode TAG_NAME_EXISTS = new ErrorCode(1_004_006_001, "使用者標籤已經存在");
    ErrorCode TAG_HAS_USER = new ErrorCode(1_004_006_002, "使用者標籤下存在使用者，無法刪除");

    //========== 積分配置 1-004-007-000 ==========

    //========== 積分記錄 1-004-008-000 ==========
    ErrorCode POINT_RECORD_BIZ_NOT_SUPPORT = new ErrorCode(1_004_008_000, "使用者積分記錄業務型別不支援");

    //========== 簽到設定 1-004-009-000 ==========
    ErrorCode SIGN_IN_CONFIG_NOT_EXISTS = new ErrorCode(1_004_009_000, "簽到天數規則不存在");
    ErrorCode SIGN_IN_CONFIG_EXISTS = new ErrorCode(1_004_009_001, "簽到天數規則已存在");

    //========== 簽到記錄 1-004-010-000 ==========
    ErrorCode SIGN_IN_RECORD_TODAY_EXISTS = new ErrorCode(1_004_010_000, "今日已簽到，請勿重複簽到");

    //========== 使用者等級 1-004-011-000 ==========
    ErrorCode LEVEL_NOT_EXISTS = new ErrorCode(1_004_011_000, "使用者等級不存在");
    ErrorCode LEVEL_NAME_EXISTS = new ErrorCode(1_004_011_001, "使用者等級名稱[{}]已被使用");
    ErrorCode LEVEL_VALUE_EXISTS = new ErrorCode(1_004_011_002, "使用者等級值[{}]已被[{}]使用");
    ErrorCode LEVEL_EXPERIENCE_MIN = new ErrorCode(1_004_011_003, "升級經驗必須大於上一個等級[{}]設定的升級經驗[{}]");
    ErrorCode LEVEL_EXPERIENCE_MAX = new ErrorCode(1_004_011_004, "升級經驗必須小於下一個等級[{}]設定的升級經驗[{}]");
    ErrorCode LEVEL_HAS_USER = new ErrorCode(1_004_011_005, "使用者等級下存在使用者，無法刪除");

    ErrorCode EXPERIENCE_BIZ_NOT_SUPPORT = new ErrorCode(1_004_011_201, "使用者經驗業務型別不支援");

    //========== 使用者分組 1-004-012-000 ==========
    ErrorCode GROUP_NOT_EXISTS = new ErrorCode(1_004_012_000, "使用者分組不存在");
    ErrorCode GROUP_HAS_USER = new ErrorCode(1_004_012_001, "使用者分組下存在使用者，無法刪除");

}
