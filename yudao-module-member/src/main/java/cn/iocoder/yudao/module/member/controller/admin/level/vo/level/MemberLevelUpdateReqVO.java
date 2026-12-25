package cn.iocoder.yudao.module.member.controller.admin.level.vo.level;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後台 - 會員等級更新 Request VO")
@Data
public class MemberLevelUpdateReqVO extends MemberLevelBaseVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "6103")
    @NotNull(message = "編號不能為空")
    private Long id;

}
