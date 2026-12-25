package cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - AJ 列印範本複製 Request VO")
@Data
public class AjPrintCopyReqVO {

    @Schema(description = "源範本編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "源範本編號不能為空")
    private Long id;

    @Schema(description = "新範本編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "delivery_note_copy")
    @NotBlank(message = "範本編碼不能為空")
    @Size(max = 50, message = "範本編碼長度不能超過 50")
    @Pattern(regexp = "^[A-Za-z0-9_.-]+$", message = "範本編碼只能包含字母、數字、下劃線、點、短橫線")
    private String code;

    @Schema(description = "新範本名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "發貨單（副本）")
    @NotBlank(message = "範本名稱不能為空")
    @Size(max = 100, message = "範本名稱長度不能超過 100")
    private String name;

}
