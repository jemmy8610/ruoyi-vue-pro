package cn.iocoder.yudao.module.member.controller.admin.signin.vo.config;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import jakarta.validation.constraints.*;

@Schema(description = "管理後台 - 簽到規則更新 Request VO")
@Data
public class MemberSignInConfigUpdateReqVO extends MemberSignInConfigBaseVO {

    @Schema(description = "規則自增主鍵", requiredMode = Schema.RequiredMode.REQUIRED, example = "13653")
    @NotNull(message = "規則自增主鍵不能為空")
    private Long id;

}
