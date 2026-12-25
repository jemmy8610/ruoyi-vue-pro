package cn.iocoder.yudao.framework.common.exception.enums;

import cn.iocoder.yudao.framework.common.exception.ErrorCode;

/**
 * 全域性錯誤碼列舉
 * 0-999 系統異常編碼保留
 *
 * 一般情況下，使用 HTTP 響應狀態碼 https://developer.mozilla.org/zh-CN/docs/Web/HTTP/Status
 * 雖然說，HTTP 響應狀態碼作為業務使用表達能力偏弱，但是使用在系統層面還是非常不錯的
 * 比較特殊的是，因為之前一直使用 0 作為成功，就不使用 200 啦。
 *
 * @author 芋道原始碼
 */
public interface GlobalErrorCodeConstants {

    ErrorCode SUCCESS = new ErrorCode(0, "成功");

    // ========== 客戶端錯誤段 ==========

    ErrorCode BAD_REQUEST = new ErrorCode(400, "請求引數不正確");
    ErrorCode UNAUTHORIZED = new ErrorCode(401, "帳號未登入");
    ErrorCode FORBIDDEN = new ErrorCode(403, "沒有該操作許可權");
    ErrorCode NOT_FOUND = new ErrorCode(404, "請求未找到");
    ErrorCode METHOD_NOT_ALLOWED = new ErrorCode(405, "請求方法不正確");
    ErrorCode LOCKED = new ErrorCode(423, "請求失敗，請稍後重試"); // 併發請求，不允許
    ErrorCode TOO_MANY_REQUESTS = new ErrorCode(429, "請求過於頻繁，請稍後重試");

    // ========== 服務端錯誤段 ==========

    ErrorCode INTERNAL_SERVER_ERROR = new ErrorCode(500, "系統異常");
    ErrorCode NOT_IMPLEMENTED = new ErrorCode(501, "功能未實現/未開啟");
    ErrorCode ERROR_CONFIGURATION = new ErrorCode(502, "錯誤的設定項");

    // ========== 自定義錯誤段 ==========
    ErrorCode REPEATED_REQUESTS = new ErrorCode(900, "重複請求，請稍後重試"); // 重複請求
    ErrorCode DEMO_DENY = new ErrorCode(901, "演示模式，禁止寫操作");

    ErrorCode UNKNOWN = new ErrorCode(999, "未知錯誤");

}
