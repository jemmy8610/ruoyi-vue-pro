package cn.iocoder.yudao.framework.common.biz.infra.logger.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * API 存取日誌
 *
 * @author 芋道原始碼
 */
@Data
public class ApiAccessLogCreateReqDTO {

    /**
     * 鏈路追蹤編號
     */
    private String traceId;
    /**
     * 使用者編號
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
    private String requestParams;
    /**
     * 響應結果
     */
    private String responseBody;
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
     * 操作模組
     */
    private String operateModule;
    /**
     * 操作名
     */
    private String operateName;
    /**
     * 操作分類
     *
     * 列舉，參見 OperateTypeEnum 類
     */
    private Integer operateType;

    /**
     * 開始請求時間
     */
    @NotNull(message = "開始請求時間不能為空")
    private LocalDateTime beginTime;
    /**
     * 結束請求時間
     */
    @NotNull(message = "結束請求時間不能為空")
    private LocalDateTime endTime;
    /**
     * 執行時長，單位：毫秒
     */
    @NotNull(message = "執行時長不能為空")
    private Integer duration;
    /**
     * 結果碼
     */
    @NotNull(message = "錯誤碼不能為空")
    private Integer resultCode;
    /**
     * 結果提示
     */
    private String resultMsg;

}
