package cn.iocoder.yudao.module.infra.controller.admin.demo.demo01.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 示例聯絡人新增/修改 Request VO")
@Data
public class Demo01ContactSaveReqVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "21555")
    private Long id;

    @Schema(description = "名字", requiredMode = Schema.RequiredMode.REQUIRED, example = "張三")
    @NotEmpty(message = "名字不能為空")
    private String name;

    @Schema(description = "性別", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "性別不能為空")
    private Integer sex;

    @Schema(description = "出生年", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "出生年不能為空")
    private LocalDateTime birthday;

    @Schema(description = "簡介", requiredMode = Schema.RequiredMode.REQUIRED, example = "你說的對")
    @NotEmpty(message = "簡介不能為空")
    private String description;

    @Schema(description = "頭像")
    private String avatar;

}