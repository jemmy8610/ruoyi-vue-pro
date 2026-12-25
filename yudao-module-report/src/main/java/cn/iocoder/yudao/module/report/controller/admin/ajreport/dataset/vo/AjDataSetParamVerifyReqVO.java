package cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - AJ 資料集引數驗證 Request VO；欄位同查詢引數，整行提交，作為驗證指令碼的入參")
@Data
public class AjDataSetParamVerifyReqVO {

    @Schema(description = "資料集編碼", example = "order_list")
    @Size(max = 50, message = "資料集編碼長度不能超過 50")
    private String setCode;

    @Schema(description = "引數名", example = "orderNo")
    @Size(max = 50, message = "引數名長度不能超過 50")
    private String name;

    @Schema(description = "引數描述", example = "訂單號")
    @Size(max = 100, message = "引數描述長度不能超過 100")
    private String description;

    @Schema(description = "引數型別", example = "string")
    @Size(max = 255, message = "引數型別長度不能超過 255")
    private String type;

    @Schema(description = "示例值", example = "10001")
    @Size(max = 1080, message = "示例值長度不能超過 1080")
    private String sampleValue;

    @Schema(description = "是否必填", example = "true")
    private Boolean required;

    @Schema(description = "驗證指令碼（JS）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "驗證指令碼不能為空")
    @Size(max = 2048, message = "驗證指令碼長度不能超過 2048")
    private String validationScript;

    @Schema(description = "排序", example = "1")
    private Integer sort;

}
