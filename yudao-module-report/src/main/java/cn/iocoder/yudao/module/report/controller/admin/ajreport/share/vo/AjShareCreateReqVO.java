package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Schema(description = "管理後台 - AJ 報表分享建立 Request VO")
@Data
public class AjShareCreateReqVO {

    @Schema(description = "報表編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "sales_screen")
    @NotBlank(message = "報表編碼不能為空")
    @Size(max = 50, message = "報表編碼長度不能超過 50")
    private String reportCode;

    @Schema(description = "有效天數：0 永久有效，其他為有效天數；參見 report_aj_share_valid_days 資料字典", requiredMode = Schema.RequiredMode.REQUIRED, example = "7")
    @NotNull(message = "有效天數不能為空")
    @Min(value = 0, message = "有效天數不能小於 0")
    @Max(value = 3650, message = "有效天數不能超過 3650")
    private Integer validDays;

    @Schema(description = "是否設定分享碼（口令）", example = "true")
    private boolean passwordEnabled = false;

    @Schema(description = "自定義分享碼：開啟分享碼時生效，4 ~ 10 位字母或數字，區分大小寫；不填時隨機生成 4 位", example = "a1b2")
    @Pattern(regexp = "^([0-9a-zA-Z]{4,10})?$", message = "分享碼為 4 ~ 10 位字母或數字")
    @ToString.Exclude // 口令，不進日誌
    private String password;

}
