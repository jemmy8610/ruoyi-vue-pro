package cn.iocoder.yudao.framework.common.biz.infra.logger.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * API 錯誤日誌
 *
 * @author 芋道原始碼
 */
@Data
public class ApiErrorLogCreateReqDTO {

    /**
     * 鏈路編號
     */
    private String traceId;
    /**
     * 帳號編號
     */
    private Long userId;
    /**
     * 使用者型別
     */
    private Integer userType;
    /**
     * 應用名
     */
    @NotNull(message = "應用名不能為空")
    private String applicationName;

    /**
     * 請求方法名
     */
    @NotNull(message = "http 請求方法不能為空")
    private String requestMethod;
    /**
     * 訪問地址
     */
    @NotNull(message = "訪問地址不能為空")
    private String requestUrl;
    /**
     * 請求引數
     */
    @NotNull(message = "請求引數不能為空")
    private String requestParams;
    /**
     * 使用者 IP
     */
    @NotNull(message = "ip 不能為空")
    private String userIp;
    /**
     * 瀏覽器 UA
     */
    @NotNull(message = "User-Agent 不能為空")
    private String userAgent;

    /**
     * 異常時間
     */
    @NotNull(message = "異常時間不能為空")
    private LocalDateTime exceptionTime;
    /**
     * 異常名
     */
    @NotNull(message = "異常名不能為空")
    private String exceptionName;
    /**
     * 異常發生的類全名
     */
    @NotNull(message = "異常發生的類全名不能為空")
    private String exceptionClassName;
    /**
     * 異常發生的類檔案
     */
    @NotNull(message = "異常發生的類檔案不能為空")
    private String exceptionFileName;
    /**
     * 異常發生的方法名
     */
    @NotNull(message = "異常發生的方法名不能為空")
    private String exceptionMethodName;
    /**
     * 異常發生的方法所在行
     */
    @NotNull(message = "異常發生的方法所在行不能為空")
    private Integer exceptionLineNumber;
    /**
     * 異常的棧軌跡異常的棧軌跡
     */
    @NotNull(message = "異常的棧軌跡不能為空")
    private String exceptionStackTrace;
    /**
     * 異常導致的根訊息
     */
    @NotNull(message = "異常導致的根訊息不能為空")
    private String exceptionRootCauseMessage;
    /**
     * 異常導致的訊息
     */
    @NotNull(message = "異常導致的訊息不能為空")
    private String exceptionMessage;


}
