package cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - AJ 資料集複製 Request VO")
@Data
public class AjDataSetCopyReqVO {

    @Schema(description = "被複制的資料集編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "編號不能為空")
    private Long id;

    @Schema(description = "新資料集編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "order_list_copy")
    @NotBlank(message = "資料集編碼不能為空")
    @Size(max = 50, message = "資料集編碼長度不能超過 50")
    private String code;

    @Schema(description = "新資料集名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "訂單列表（副本）")
    @NotBlank(message = "資料集名稱不能為空")
    @Size(max = 100, message = "資料集名稱長度不能超過 100")
    private String name;

}
