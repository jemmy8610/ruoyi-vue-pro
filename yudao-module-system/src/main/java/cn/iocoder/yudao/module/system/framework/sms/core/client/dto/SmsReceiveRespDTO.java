package cn.iocoder.yudao.module.system.framework.sms.core.client.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 訊息接收 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class SmsReceiveRespDTO {

    /**
     * 是否接收成功
     */
    private Boolean success;
    /**
     * API 接收結果的編碼
     */
    private String errorCode;
    /**
     * API 接收結果的說明
     */
    private String errorMsg;

    /**
     * 手機號碼
     */
    private String mobile;
    /**
     * 使用者接收時間
     */
    private LocalDateTime receiveTime;

    /**
     * 簡訊 API 傳送返回的序號
     */
    private String serialNo;
    /**
     * 簡訊日誌編號
     *
     * 對應 SysSmsLogDO 的編號
     */
    private Long logId;

}
