package cn.iocoder.yudao.module.member.controller.admin.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後台 - 會員使用者更新 Request VO")
@Data
public class MemberUserUpdateReqVO extends MemberUserBaseVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "23788")
    @NotNull(message = "編號不能為空")
    private Long id;

}
