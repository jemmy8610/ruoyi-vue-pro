package cn.iocoder.yudao.module.member.controller.admin.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後台 - 使用者修改等級 Request VO")
@Data
@ToString(callSuper = true)
public class MemberUserUpdateLevelReqVO {

    @Schema(description = "使用者編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "23788")
    @NotNull(message = "使用者編號不能為空")
    private Long id;

    /**
     * 取消使用者等級時，值為空
     */
    @Schema(description = "使用者等級編號", example = "1")
    private Long levelId;

    @Schema(description = "修改原因", requiredMode = Schema.RequiredMode.REQUIRED, example = "推廣需要")
    @NotBlank(message = "修改原因不能為空")
    private String reason;

}
