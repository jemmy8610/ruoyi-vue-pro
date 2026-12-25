package cn.iocoder.yudao.module.member.controller.admin.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後台 - 使用者修改積分 Request VO")
@Data
@ToString(callSuper = true)
public class MemberUserUpdatePointReqVO {

    @Schema(description = "使用者編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "23788")
    @NotNull(message = "使用者編號不能為空")
    private Long id;

    @Schema(description = "變動積分，正數為增加，負數為減少", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    @NotNull(message = "變動積分不能為空")
    private Integer point;

}
