package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "管理後台 - AJ 報表分享延期 Request VO")
@Data
public class AjShareDelayReqVO {

    @Schema(description = "分享編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "分享編號不能為空")
    private Long id;

    @Schema(description = "延期天數：正數為在原過期時間上順延的天數，只改過期時間、不改分享原有的有效期型別（已永久有效的保持永久）；傳 0 改為永久有效，有效期型別同步標為永久（0）", requiredMode = Schema.RequiredMode.REQUIRED, example = "7")
    @NotNull(message = "有效天數不能為空")
    @Min(value = 0, message = "有效天數不能小於 0")
    @Max(value = 3650, message = "有效天數不能超過 3650")
    private Integer validDays;

}
