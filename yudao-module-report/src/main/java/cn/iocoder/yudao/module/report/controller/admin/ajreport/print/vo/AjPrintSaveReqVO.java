package cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - AJ 列印範本新增/修改 Request VO")
@Data
public class AjPrintSaveReqVO {

    @Schema(description = "編號，修改時必填", example = "1024")
    private Long id;

    @Schema(description = "範本編碼，同租戶唯一，建立後不可修改", requiredMode = Schema.RequiredMode.REQUIRED, example = "delivery_note")
    @NotBlank(message = "範本編碼不能為空")
    @Size(max = 50, message = "範本編碼長度不能超過 50")
    @Pattern(regexp = "^[A-Za-z0-9_.-]+$", message = "範本編碼只能包含字母、數字、下劃線、點、短橫線")
    private String code;

    @Schema(description = "範本名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "發貨單")
    @NotBlank(message = "範本名稱不能為空")
    @Size(max = 100, message = "範本名稱長度不能超過 100")
    private String name;

    @Schema(description = "範本內容 JSON（paper 紙張、template 為 HiPrint 範本），按最低安全規則驗證：新增時必填；修改時不使用，版式在儲存設計的介面裡改")
    private String content;

    @Schema(description = "關聯的資料集編碼：新增時為空不關聯；修改時不使用，關聯在儲存設計的介面裡改", example = "order_list")
    @Size(max = 50, message = "資料集編碼長度不能超過 50")
    private String setCode;

    @Schema(description = "備註")
    @Size(max = 255, message = "備註長度不能超過 255")
    private String remark;

    @Schema(description = "版本號，修改時必填，取自詳情", example = "0")
    private Integer version;

}
