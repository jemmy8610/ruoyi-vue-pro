package cn.iocoder.yudao.module.infra.controller.admin.codegen.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - 基於資料庫的表結構，建立程式碼產生器的表和欄位定義 Request VO")
@Data
public class CodegenCreateListReqVO {

    @Schema(description = "資料來源設定的編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "資料來源設定的編號不能為空")
    private Long dataSourceConfigId;

    @Schema(description = "表名陣列", requiredMode = Schema.RequiredMode.REQUIRED, example = "[1, 2, 3]")
    @NotNull(message = "表名陣列不能為空")
    private List<String> tableNames;

}
