package cn.iocoder.yudao.module.infra.controller.admin.db.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "管理後台 - 資料來源設定建立/修改 Request VO")
@Data
public class DataSourceConfigSaveReqVO {

    @Schema(description = "主鍵編號", example = "1024")
    private Long id;

    @Schema(description = "資料來源名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "test")
    @NotNull(message = "資料來源名稱不能為空")
    private String name;

    @Schema(description = "資料來源連線", requiredMode = Schema.RequiredMode.REQUIRED, example = "jdbc:mysql://127.0.0.1:3306/ruoyi-vue-pro")
    @NotNull(message = "資料來源連線不能為空")
    private String url;

    @Schema(description = "使用者名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "root")
    @NotNull(message = "使用者名稱不能為空")
    private String username;

    @Schema(description = "密碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
    @NotNull(message = "密碼不能為空")
    private String password;

}
