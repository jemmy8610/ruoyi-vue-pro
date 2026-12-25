package cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - AJ 列印範本儲存設計 Request VO")
@Data
public class AjPrintDesignReqVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "編號不能為空")
    private Long id;

    @Schema(description = "範本內容 JSON（paper 紙張、template 為 HiPrint 範本），儲存時按最低安全規則驗證",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "範本內容不能為空")
    private String content;

    @Schema(description = "關聯的資料集編碼：為空（null）沿用原關聯，空串解除關聯", example = "order_list")
    @Size(max = 50, message = "資料集編碼長度不能超過 50")
    private String setCode;

    @Schema(description = "版本號，必填：取自詳情或上次儲存設計返回的版本號", example = "0")
    private Integer version;

}
