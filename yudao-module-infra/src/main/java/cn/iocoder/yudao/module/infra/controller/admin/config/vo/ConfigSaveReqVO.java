package cn.iocoder.yudao.module.infra.controller.admin.config.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - 參數設定建立/修改 Request VO")
@Data
public class ConfigSaveReqVO {

    @Schema(description = "參數設定序號", example = "1024")
    private Long id;

    @Schema(description = "引數分組", requiredMode = Schema.RequiredMode.REQUIRED, example = "biz")
    @NotEmpty(message = "引數分組不能為空")
    @Size(max = 50, message = "引數名稱不能超過 50 個字元")
    private String category;

    @Schema(description = "引數名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "資料庫名")
    @NotBlank(message = "引數名稱不能為空")
    @Size(max = 100, message = "引數名稱不能超過 100 個字元")
    private String name;

    @Schema(description = "參數鍵名", requiredMode = Schema.RequiredMode.REQUIRED, example = "yunai.db.username")
    @NotBlank(message = "參數鍵名長度不能為空")
    @Size(max = 100, message = "參數鍵名長度不能超過 100 個字元")
    private String key;

    @Schema(description = "參數鍵值", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotBlank(message = "參數鍵值不能為空")
    @Size(max = 500, message = "參數鍵值長度不能超過 500 個字元")
    private String value;

    @Schema(description = "是否可見", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @NotNull(message = "是否可見不能為空")
    private Boolean visible;

    @Schema(description = "備註", example = "備註一下很帥氣！")
    private String remark;

}
