package cn.iocoder.yudao.module.member.controller.admin.group.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 使用者分組 Response VO")
@Data
public class MemberGroupRespVO extends MemberGroupBaseVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "20357")
    private Long id;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
