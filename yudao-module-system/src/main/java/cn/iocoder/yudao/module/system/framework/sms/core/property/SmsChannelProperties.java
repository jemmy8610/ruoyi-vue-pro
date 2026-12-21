package cn.iocoder.yudao.module.system.framework.sms.core.property;

import cn.iocoder.yudao.module.system.framework.sms.core.enums.SmsChannelEnum;
import lombok.Data;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 簡訊渠道配置類
 *
 * @author zzf
 * @since 2021/1/25 17:01
 */
@Data
@Validated
public class SmsChannelProperties {

    /**
     * 渠道編號
     */
    @NotNull(message = "簡訊渠道 ID 不能為空")
    private Long id;
    /**
     * 簡訊簽名
     */
    @NotEmpty(message = "簡訊簽名不能為空")
    private String signature;
    /**
     * 渠道編碼
     *
     * 列舉 {@link SmsChannelEnum}
     */
    @NotEmpty(message = "渠道編碼不能為空")
    private String code;
    /**
     * 簡訊 API 的帳號
     */
    @NotEmpty(message = "簡訊 API 的帳號不能為空")
    private String apiKey;
    /**
     * 簡訊 API 的金鑰
     */
    @NotEmpty(message = "簡訊 API 的金鑰不能為空")
    private String apiSecret;
    /**
     * 簡訊傳送回撥 URL
     */
    private String callbackUrl;

}
