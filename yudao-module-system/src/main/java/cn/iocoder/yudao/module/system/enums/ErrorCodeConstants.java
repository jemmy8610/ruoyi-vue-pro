package cn.iocoder.yudao.module.system.enums;

import cn.iocoder.yudao.framework.common.exception.ErrorCode;

/**
 * System 錯誤碼列舉類
 *
 * system 系統，使用 1-002-000-000 段
 */
public interface ErrorCodeConstants {

    // ========== AUTH 模組 1-002-000-000 ==========
    ErrorCode AUTH_LOGIN_BAD_CREDENTIALS = new ErrorCode(1_002_000_000, "登入失敗，帳號密碼不正確");
    ErrorCode AUTH_LOGIN_USER_DISABLED = new ErrorCode(1_002_000_001, "登入失敗，帳號被禁用");
    ErrorCode AUTH_LOGIN_CAPTCHA_CODE_ERROR = new ErrorCode(1_002_000_004, "驗證碼不正確，原因：{}");
    ErrorCode AUTH_THIRD_LOGIN_NOT_BIND = new ErrorCode(1_002_000_005, "未繫結帳號，需要進行繫結");
    ErrorCode AUTH_MOBILE_NOT_EXISTS = new ErrorCode(1_002_000_007, "手機號碼不存在");
    ErrorCode AUTH_REGISTER_CAPTCHA_CODE_ERROR = new ErrorCode(1_002_000_008, "驗證碼不正確，原因：{}");
    ErrorCode AUTH_QRCODE_INVALID = new ErrorCode(1_002_000_009, "QR Code已失效或領取憑證不正確，請重新掃碼");
    ErrorCode AUTH_QRCODE_ALREADY_CONFIRMED = new ErrorCode(1_002_000_010, "QR Code已被其他使用者確認，請重新掃碼");

    // ========== 選單模組 1-002-001-000 ==========
    ErrorCode MENU_NAME_DUPLICATE = new ErrorCode(1_002_001_000, "已經存在該名字的選單");
    ErrorCode MENU_PARENT_NOT_EXISTS = new ErrorCode(1_002_001_001, "父選單不存在");
    ErrorCode MENU_PARENT_ERROR = new ErrorCode(1_002_001_002, "不能設定自己為父選單");
    ErrorCode MENU_NOT_EXISTS = new ErrorCode(1_002_001_003, "選單不存在");
    ErrorCode MENU_EXISTS_CHILDREN = new ErrorCode(1_002_001_004, "存在子選單，無法刪除");
    ErrorCode MENU_PARENT_NOT_DIR_OR_MENU = new ErrorCode(1_002_001_005, "父選單的型別必須是目錄或者選單");
    ErrorCode MENU_COMPONENT_NAME_DUPLICATE = new ErrorCode(1_002_001_006, "已經存在該元件名的選單");

    // ========== 角色模組 1-002-002-000 ==========
    ErrorCode ROLE_NOT_EXISTS = new ErrorCode(1_002_002_000, "角色不存在");
    ErrorCode ROLE_NAME_DUPLICATE = new ErrorCode(1_002_002_001, "已經存在名為【{}】的角色");
    ErrorCode ROLE_CODE_DUPLICATE = new ErrorCode(1_002_002_002, "已經存在標識為【{}】的角色");
    ErrorCode ROLE_CAN_NOT_UPDATE_SYSTEM_TYPE_ROLE = new ErrorCode(1_002_002_003, "不能操作型別為系統內建的角色");
    ErrorCode ROLE_IS_DISABLE = new ErrorCode(1_002_002_004, "名字為【{}】的角色已被禁用");
    ErrorCode ROLE_ADMIN_CODE_ERROR = new ErrorCode(1_002_002_005, "標識【{}】不能使用");

    // ========== 使用者模組 1-002-003-000 ==========
    ErrorCode USER_USERNAME_EXISTS = new ErrorCode(1_002_003_000, "使用者帳號已經存在");
    ErrorCode USER_MOBILE_EXISTS = new ErrorCode(1_002_003_001, "手機號碼已經存在");
    ErrorCode USER_EMAIL_EXISTS = new ErrorCode(1_002_003_002, "信箱已經存在");
    ErrorCode USER_NOT_EXISTS = new ErrorCode(1_002_003_003, "使用者不存在");
    ErrorCode USER_IMPORT_LIST_IS_EMPTY = new ErrorCode(1_002_003_004, "匯入使用者資料不能為空！");
    ErrorCode USER_PASSWORD_FAILED = new ErrorCode(1_002_003_005, "使用者密碼驗證失敗");
    ErrorCode USER_IS_DISABLE = new ErrorCode(1_002_003_006, "名字為【{}】的使用者已被禁用");
    ErrorCode USER_COUNT_MAX = new ErrorCode(1_002_003_008, "建立使用者失敗，原因：超過租戶最大租戶配額({})！");
    ErrorCode USER_IMPORT_INIT_PASSWORD = new ErrorCode(1_002_003_009, "初始密碼不能為空");
    ErrorCode USER_MOBILE_NOT_EXISTS = new ErrorCode(1_002_003_010, "該手機號碼尚未註冊");
    ErrorCode USER_REGISTER_DISABLED = new ErrorCode(1_002_003_011, "註冊功能已關閉");
    ErrorCode USER_ADMIN_NOT_ALLOW_DISABLE = new ErrorCode(1_002_003_012, "超級管理員或租戶管理員帳號不能禁用");
    ErrorCode USER_ADMIN_NOT_ALLOW_DELETE = new ErrorCode(1_002_003_013, "超級管理員或租戶管理員帳號不能刪除");

    // ========== 部門模組 1-002-004-000 ==========
    ErrorCode DEPT_NAME_DUPLICATE = new ErrorCode(1_002_004_000, "已經存在該名字的部門");
    ErrorCode DEPT_PARENT_NOT_EXITS = new ErrorCode(1_002_004_001,"父級部門不存在");
    ErrorCode DEPT_NOT_FOUND = new ErrorCode(1_002_004_002, "目前部門不存在");
    ErrorCode DEPT_EXITS_CHILDREN = new ErrorCode(1_002_004_003, "存在子部門，無法刪除");
    ErrorCode DEPT_PARENT_ERROR = new ErrorCode(1_002_004_004, "不能設定自己為父部門");
    ErrorCode DEPT_NOT_ENABLE = new ErrorCode(1_002_004_006, "部門({})不處於開啟狀態，不允許選擇");
    ErrorCode DEPT_PARENT_IS_CHILD = new ErrorCode(1_002_004_007, "不能設定自己的子部門為父部門");
    ErrorCode DEPT_NOT_IN_SCOPE = new ErrorCode(1_002_004_008, "部門({})不在資料許可權範圍內，禁止操作");

    // ========== 崗位模組 1-002-005-000 ==========
    ErrorCode POST_NOT_FOUND = new ErrorCode(1_002_005_000, "目前崗位不存在");
    ErrorCode POST_NOT_ENABLE = new ErrorCode(1_002_005_001, "崗位({}) 不處於開啟狀態，不允許選擇");
    ErrorCode POST_NAME_DUPLICATE = new ErrorCode(1_002_005_002, "已經存在該名字的崗位");
    ErrorCode POST_CODE_DUPLICATE = new ErrorCode(1_002_005_003, "已經存在該標識的崗位");

    // ========== 字典型別 1-002-006-000 ==========
    ErrorCode DICT_TYPE_NOT_EXISTS = new ErrorCode(1_002_006_001, "目前字典型別不存在");
    ErrorCode DICT_TYPE_NOT_ENABLE = new ErrorCode(1_002_006_002, "字典型別不處於開啟狀態，不允許選擇");
    ErrorCode DICT_TYPE_NAME_DUPLICATE = new ErrorCode(1_002_006_003, "已經存在該名字的字典型別");
    ErrorCode DICT_TYPE_TYPE_DUPLICATE = new ErrorCode(1_002_006_004, "已經存在該型別的字典型別");
    ErrorCode DICT_TYPE_HAS_CHILDREN = new ErrorCode(1_002_006_005, "無法刪除，該字典型別還有字典資料");

    // ========== 字典資料 1-002-007-000 ==========
    ErrorCode DICT_DATA_NOT_EXISTS = new ErrorCode(1_002_007_001, "目前字典資料不存在");
    ErrorCode DICT_DATA_NOT_ENABLE = new ErrorCode(1_002_007_002, "字典資料({})不處於開啟狀態，不允許選擇");
    ErrorCode DICT_DATA_VALUE_DUPLICATE = new ErrorCode(1_002_007_003, "已經存在該值的字典資料");

    // ========== 通知公告 1-002-008-000 ==========
    ErrorCode NOTICE_NOT_FOUND = new ErrorCode(1_002_008_001, "目前通知公告不存在");

    // ========== 簡訊渠道 1-002-011-000 ==========
    ErrorCode SMS_CHANNEL_NOT_EXISTS = new ErrorCode(1_002_011_000, "簡訊渠道不存在");
    ErrorCode SMS_CHANNEL_DISABLE = new ErrorCode(1_002_011_001, "簡訊渠道不處於開啟狀態，不允許選擇");
    ErrorCode SMS_CHANNEL_HAS_CHILDREN = new ErrorCode(1_002_011_002, "無法刪除，該簡訊渠道還有簡訊範本");

    // ========== 簡訊範本 1-002-012-000 ==========
    ErrorCode SMS_TEMPLATE_NOT_EXISTS = new ErrorCode(1_002_012_000, "簡訊範本不存在");
    ErrorCode SMS_TEMPLATE_CODE_DUPLICATE = new ErrorCode(1_002_012_001, "已經存在編碼為【{}】的簡訊範本");
    ErrorCode SMS_TEMPLATE_API_ERROR = new ErrorCode(1_002_012_002, "簡訊 API 範本呼叫失敗，原因是：{}");
    ErrorCode SMS_TEMPLATE_API_AUDIT_CHECKING = new ErrorCode(1_002_012_003, "簡訊 API 範本無法使用，原因：審批中");
    ErrorCode SMS_TEMPLATE_API_AUDIT_FAIL = new ErrorCode(1_002_012_004, "簡訊 API 範本無法使用，原因：審批不透過，{}");
    ErrorCode SMS_TEMPLATE_API_NOT_FOUND = new ErrorCode(1_002_012_005, "簡訊 API 範本無法使用，原因：範本不存在");

    // ========== 簡訊傳送 1-002-013-000 ==========
    ErrorCode SMS_SEND_MOBILE_NOT_EXISTS = new ErrorCode(1_002_013_000, "手機號碼不存在");
    ErrorCode SMS_SEND_MOBILE_TEMPLATE_PARAM_MISS = new ErrorCode(1_002_013_001, "範本引數({})缺失");
    ErrorCode SMS_SEND_TEMPLATE_NOT_EXISTS = new ErrorCode(1_002_013_002, "簡訊範本不存在");

    // ========== 簡訊驗證碼 1-002-014-000 ==========
    ErrorCode SMS_CODE_NOT_FOUND = new ErrorCode(1_002_014_000, "驗證碼不存在");
    ErrorCode SMS_CODE_EXPIRED = new ErrorCode(1_002_014_001, "驗證碼已過期");
    ErrorCode SMS_CODE_USED = new ErrorCode(1_002_014_002, "驗證碼已使用");
    ErrorCode SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_DAY = new ErrorCode(1_002_014_004, "超過每日簡訊傳送數量");
    ErrorCode SMS_CODE_SEND_TOO_FAST = new ErrorCode(1_002_014_005, "簡訊傳送過於頻繁");
    ErrorCode SMS_CODE_EXCEED_VALIDATE_MAXIMUM_QUANTITY = new ErrorCode(1_002_014_006, "驗證碼錯誤次數過多，請重新取得");
    ErrorCode SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_IP_PER_DAY = new ErrorCode(1_002_014_007, "超過目前 IP 每日簡訊傳送數量");
    ErrorCode SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_IP_PER_HOUR = new ErrorCode(1_002_014_008, "超過目前 IP 每小時簡訊傳送數量");

    // ========== 租戶資訊 1-002-015-000 ==========
    ErrorCode TENANT_NOT_EXISTS = new ErrorCode(1_002_015_000, "租戶不存在");
    ErrorCode TENANT_DISABLE = new ErrorCode(1_002_015_001, "名字為【{}】的租戶已被禁用");
    ErrorCode TENANT_EXPIRE = new ErrorCode(1_002_015_002, "名字為【{}】的租戶已過期");
    ErrorCode TENANT_CAN_NOT_UPDATE_SYSTEM = new ErrorCode(1_002_015_003, "系統租戶不能進行修改、刪除等操作！");
    ErrorCode TENANT_NAME_DUPLICATE = new ErrorCode(1_002_015_004, "名字為【{}】的租戶已存在");
    ErrorCode TENANT_WEBSITE_DUPLICATE = new ErrorCode(1_002_015_005, "域名為【{}】的租戶已存在");

    // ========== 租戶套餐 1-002-016-000 ==========
    ErrorCode TENANT_PACKAGE_NOT_EXISTS = new ErrorCode(1_002_016_000, "租戶套餐不存在");
    ErrorCode TENANT_PACKAGE_USED = new ErrorCode(1_002_016_001, "租戶正在使用該套餐，請給租戶重新設定套餐後再嘗試刪除");
    ErrorCode TENANT_PACKAGE_DISABLE = new ErrorCode(1_002_016_002, "名字為【{}】的租戶套餐已被禁用");
    ErrorCode TENANT_PACKAGE_NAME_DUPLICATE = new ErrorCode(1_002_016_003, "已經存在該名字的租戶套餐");

    // ========== 社交使用者 1-002-018-000 ==========
    ErrorCode SOCIAL_USER_AUTH_FAILURE = new ErrorCode(1_002_018_000, "社交授權失敗，原因是：{}");
    ErrorCode SOCIAL_USER_NOT_FOUND = new ErrorCode(1_002_018_001, "社交授權失敗，找不到對應的使用者");

    ErrorCode SOCIAL_CLIENT_WEIXIN_MINI_APP_PHONE_CODE_ERROR = new ErrorCode(1_002_018_200, "獲得手機號碼失敗");
    ErrorCode SOCIAL_CLIENT_WEIXIN_MINI_APP_QRCODE_ERROR = new ErrorCode(1_002_018_201, "獲得小程式碼失敗");
    ErrorCode SOCIAL_CLIENT_WEIXIN_MINI_APP_SUBSCRIBE_TEMPLATE_ERROR = new ErrorCode(1_002_018_202, "獲得小程式訂閱訊息範本失敗");
    ErrorCode SOCIAL_CLIENT_WEIXIN_MINI_APP_SUBSCRIBE_MESSAGE_ERROR = new ErrorCode(1_002_018_203, "傳送小程式訂閱訊息失敗");
    ErrorCode SOCIAL_CLIENT_WEIXIN_MINI_APP_ORDER_UPLOAD_SHIPPING_INFO_ERROR = new ErrorCode(1_002_018_204, "上傳微信小程式發貨資訊失敗");
    ErrorCode SOCIAL_CLIENT_WEIXIN_MINI_APP_ORDER_NOTIFY_CONFIRM_RECEIVE_ERROR = new ErrorCode(1_002_018_205, "上傳微信小程式訂單收貨資訊失敗");
    ErrorCode SOCIAL_CLIENT_NOT_EXISTS = new ErrorCode(1_002_018_210, "社交客戶端不存在");
    ErrorCode SOCIAL_CLIENT_UNIQUE = new ErrorCode(1_002_018_211, "社交客戶端已存在配置");

    // ========== OAuth2 客戶端 1-002-020-000 =========
    ErrorCode OAUTH2_CLIENT_NOT_EXISTS = new ErrorCode(1_002_020_000, "OAuth2 客戶端不存在");
    ErrorCode OAUTH2_CLIENT_EXISTS = new ErrorCode(1_002_020_001, "OAuth2 客戶端編號已存在");
    ErrorCode OAUTH2_CLIENT_DISABLE = new ErrorCode(1_002_020_002, "OAuth2 客戶端已禁用");
    ErrorCode OAUTH2_CLIENT_AUTHORIZED_GRANT_TYPE_NOT_EXISTS = new ErrorCode(1_002_020_003, "不支援該授權型別");
    ErrorCode OAUTH2_CLIENT_SCOPE_OVER = new ErrorCode(1_002_020_004, "授權範圍過大");
    ErrorCode OAUTH2_CLIENT_REDIRECT_URI_NOT_MATCH = new ErrorCode(1_002_020_005, "無效 redirect_uri: {}");
    ErrorCode OAUTH2_CLIENT_CLIENT_SECRET_ERROR = new ErrorCode(1_002_020_006, "無效 client_secret: {}");

    // ========== OAuth2 授權 1-002-021-000 =========
    ErrorCode OAUTH2_GRANT_CLIENT_ID_MISMATCH = new ErrorCode(1_002_021_000, "client_id 不匹配");
    ErrorCode OAUTH2_GRANT_REDIRECT_URI_MISMATCH = new ErrorCode(1_002_021_001, "redirect_uri 不匹配");
    ErrorCode OAUTH2_GRANT_STATE_MISMATCH = new ErrorCode(1_002_021_002, "state 不匹配");

    // ========== OAuth2 授權 1-002-022-000 =========
    ErrorCode OAUTH2_CODE_NOT_EXISTS = new ErrorCode(1_002_022_000, "code 不存在");
    ErrorCode OAUTH2_CODE_EXPIRE = new ErrorCode(1_002_022_001, "code 已過期");

    // ========== 信箱帳號 1-002-023-000 ==========
    ErrorCode MAIL_ACCOUNT_NOT_EXISTS = new ErrorCode(1_002_023_000, "信箱帳號不存在");
    ErrorCode MAIL_ACCOUNT_RELATE_TEMPLATE_EXISTS = new ErrorCode(1_002_023_001, "無法刪除，該信箱帳號還有郵件範本");

    // ========== 郵件範本 1-002-024-000 ==========
    ErrorCode MAIL_TEMPLATE_NOT_EXISTS = new ErrorCode(1_002_024_000, "郵件範本不存在");
    ErrorCode MAIL_TEMPLATE_CODE_EXISTS = new ErrorCode(1_002_024_001, "郵件範本 code({}) 已存在");

    // ========== 郵件傳送 1-002-025-000 ==========
    ErrorCode MAIL_SEND_TEMPLATE_PARAM_MISS = new ErrorCode(1_002_025_000, "範本引數({})缺失");
    ErrorCode MAIL_SEND_MAIL_NOT_EXISTS = new ErrorCode(1_002_025_001, "信箱不存在");

    // ========== 站內信範本 1-002-026-000 ==========
    ErrorCode NOTIFY_TEMPLATE_NOT_EXISTS = new ErrorCode(1_002_026_000, "站內信範本不存在");
    ErrorCode NOTIFY_TEMPLATE_CODE_DUPLICATE = new ErrorCode(1_002_026_001, "已經存在編碼為【{}】的站內信範本");

    // ========== 站內信範本 1-002-027-000 ==========

    // ========== 站內信傳送 1-002-028-000 ==========
    ErrorCode NOTIFY_SEND_TEMPLATE_PARAM_MISS = new ErrorCode(1_002_028_000, "範本引數({})缺失");

}
