package cn.iocoder.yudao.module.system.framework.sms.core.client.dto;

import lombok.Data;

/**
 * 簡訊傳送 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class SmsSendRespDTO {

    /**
     * 是否成功
     */
    private Boolean success;

    /**
     * API 請求編號
     */
    private String apiRequestId;

    // ==================== 成功時欄位 ====================

    /**
     * 簡訊 API 傳送返回的序號
     */
    private String serialNo;

    // ==================== 失敗時欄位 ====================

    /**
     * API 返回錯誤碼
     *
     * 由於第三方的錯誤碼可能是字串，所以使用 String 型別
     */
    private String apiCode;
    /**
     * API 返回提示
     */
    private String apiMsg;

}
