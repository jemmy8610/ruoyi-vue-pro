package cn.iocoder.yudao.module.member.controller.admin.tag.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後台 - 會員標籤更新 Request VO")
@Data
public class MemberTagUpdateReqVO extends MemberTagBaseVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "907")
    @NotNull(message = "編號不能為空")
    private Long id;

}
