package cn.iocoder.yudao.module.system.api.logger.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 登入日誌建立 Request DTO
 *
 * @author 芋道原始碼
 */
@Data
public class LoginLogCreateReqDTO {

    /**
     * 日誌型別
     */
    @NotNull(message = "日誌型別不能為空")
    private Integer logType;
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
    @NotNull(message = "使用者型別不能為空")
    private Integer userType;
    /**
     * 使用者帳號
     *
     * 不再強制驗證 username 非空，因為 Member 社交登入時，此時暫時沒有 username(mobile）！
     */
    private String username;

    /**
     * 登入結果
     */
    @NotNull(message = "登入結果不能為空")
    private Integer result;

    /**
     * 使用者 IP
     */
    @NotEmpty(message = "使用者 IP 不能為空")
    private String userIp;
    /**
     * 瀏覽器 UserAgent
     *
     * 允許空，原因：Job 過期登出時，是無法傳遞 UserAgent 的
     */
    private String userAgent;

}
