package cn.iocoder.yudao.module.infra.controller.admin.demo.demo02.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "管理後台 - 示例分類新增/修改 Request VO")
@Data
public class Demo02CategorySaveReqVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "10304")
    private Long id;

    @Schema(description = "名字", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋艿")
    @NotEmpty(message = "名字不能為空")
    private String name;

    @Schema(description = "父級編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "6080")
    @NotNull(message = "父級編號不能為空")
    private Long parentId;

}