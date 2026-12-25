package cn.iocoder.yudao.module.member.controller.admin.group.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後台 - 使用者分組更新 Request VO")
@Data
public class MemberGroupUpdateReqVO extends MemberGroupBaseVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "20357")
    @NotNull(message = "編號不能為空")
    private Long id;

}
