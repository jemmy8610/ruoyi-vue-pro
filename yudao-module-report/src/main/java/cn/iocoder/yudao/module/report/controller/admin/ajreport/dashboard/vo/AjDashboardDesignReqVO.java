package cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - AJ 大屏儲存設計 Request VO")
@Data
public class AjDashboardDesignReqVO {

    @Schema(description = "報表編號，取自設計詳情：報表刪除後同編碼重建時，舊設計器的儲存被拒絕", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "1024")
    @NotNull(message = "報表編號不能為空")
    private Long reportId;

    @Schema(description = "報表編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "sales_screen")
    @NotBlank(message = "報表編碼不能為空")
    @Size(max = 50, message = "報表編碼長度不能超過 50")
    private String reportCode;

    @Schema(description = "設計內容：設計器生成的 {dashboard, widgets} JSON 串，原樣儲存，讀設計時原樣放在 AjDashboardDesignRespVO 的 content 裡",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "設計內容不能為空")
    private String content;

    @Schema(description = "版本號，必填：帶回設計詳情或上次儲存返回的版本號（還沒儲存過設計的報表也返回版本號）", example = "0")
    private Integer version;

}
