package cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - AJ 報表複製 Request VO")
@Data
public class AjReportCopyReqVO {

    @Schema(description = "被複制的報表編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "報表編號不能為空")
    private Long id;

    @Schema(description = "新報表名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "銷售大屏副本")
    @NotBlank(message = "報表名稱不能為空")
    @Size(max = 100, message = "報表名稱長度不能超過 100")
    private String name;

    @Schema(description = "新報表編碼，全域性唯一", requiredMode = Schema.RequiredMode.REQUIRED, example = "sales_screen_copy")
    @NotBlank(message = "報表編碼不能為空")
    @Size(max = 50, message = "報表編碼長度不能超過 50")
    private String code;

}
