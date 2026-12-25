package cn.iocoder.yudao.module.system.framework.sms.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;

@ConfigurationProperties(prefix = "yudao.sms-code")
@Validated
@Data
public class SmsCodeProperties {

    /**
     * 過期時間
     */
    @NotNull(message = "過期時間不能為空")
    private Duration expireTimes;
    /**
     * 簡訊傳送頻率
     */
    @NotNull(message = "簡訊傳送頻率不能為空")
    private Duration sendFrequency;
    /**
     * 每日傳送最大數量
     */
    @NotNull(message = "每日傳送最大數量不能為空")
    private Integer sendMaximumQuantityPerDay;
    /**
     * 每個 IP 每日傳送最大數量，跨手機號碼累計
     */
    @NotNull(message = "每個 IP 每日傳送最大數量不能為空")
    private Integer sendMaximumQuantityPerIpPerDay = 20;
    /**
     * 每個 IP 每小時傳送最大數量，跨手機號碼累計，按自然小時計算
     *
     * 預設為每日數量的一半，避免短時間內耗盡當日額度
     */
    @NotNull(message = "每個 IP 每小時傳送最大數量不能為空")
    private Integer sendMaximumQuantityPerIpPerHour = 10;
    /**
     * 每個驗證碼最大驗證錯誤次數，達到後驗證碼作廢，需要重新取得
     */
    @NotNull(message = "驗證碼最大驗證錯誤次數不能為空")
    private Integer validateMaximumQuantity = 5;
    /**
     * 驗證碼最小值
     */
    @NotNull(message = "驗證碼最小值不能為空")
    private Integer beginCode;
    /**
     * 驗證碼最大值
     */
    @NotNull(message = "驗證碼最大值不能為空")
    private Integer endCode;

}
