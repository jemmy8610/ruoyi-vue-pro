package cn.iocoder.yudao.module.system.controller.admin.sms.vo.channel;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.framework.sms.core.enums.SmsChannelEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後台 - 簡訊渠道建立/修改 Request VO")
@Data
public class SmsChannelSaveReqVO {

    @Schema(description = "編號", example = "1024")
    private Long id;

    @Schema(description = "簡訊簽名", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道原始碼")
    @NotNull(message = "簡訊簽名不能為空")
    private String signature;

    @Schema(description = "渠道編碼，參見 SmsChannelEnum 列舉類", requiredMode = Schema.RequiredMode.REQUIRED, example = "ALIYUN")
    @NotNull(message = "渠道編碼不能為空")
    @InEnum(value = SmsChannelEnum.class, message = "渠道編碼必須是 {value}")
    private String code;

    @Schema(description = "啟用狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "啟用狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "啟用狀態必須是 {value}")
    private Integer status;

    @Schema(description = "備註", example = "好吃！")
    private String remark;

    @Schema(description = "簡訊 API 的帳號", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao")
    @NotNull(message = "簡訊 API 的帳號不能為空")
    private String apiKey;

    @Schema(description = "簡訊 API 的金鑰", example = "yuanma")
    private String apiSecret;

    @Schema(description = "簡訊傳送回撥 URL", example = "http://www.iocoder.cn")
    @URL(message = "回撥 URL 格式不正確")
    private String callbackUrl;

}
