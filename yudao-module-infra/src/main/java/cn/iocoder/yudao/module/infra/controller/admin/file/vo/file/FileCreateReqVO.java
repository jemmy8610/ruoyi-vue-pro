package cn.iocoder.yudao.module.infra.controller.admin.file.vo.file;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "管理後台 - 檔案建立 Request VO")
@Data
public class FileCreateReqVO {

    @NotNull(message = "檔案設定編號不能為空")
    @Schema(description = "檔案設定編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "11")
    private Long configId;

    @NotNull(message = "檔案路徑不能為空")
    @Schema(description = "檔案路徑", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao.jpg")
    private String path;

    @NotNull(message = "原檔名不能為空")
    @Schema(description = "原檔名", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao.jpg")
    private String name;

    @NotNull(message = "檔案 URL不能為空")
    @Schema(description = "檔案 URL", requiredMode = Schema.RequiredMode.REQUIRED, example = "https://www.iocoder.cn/yudao.jpg")
    private String url;

    @Schema(description = "檔案 MIME 型別", example = "application/octet-stream")
    private String type;

    @Schema(description = "檔案大小", example = "2048", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long size;

}
