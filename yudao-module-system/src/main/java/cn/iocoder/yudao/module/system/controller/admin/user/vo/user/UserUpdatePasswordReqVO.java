package cn.iocoder.yudao.module.system.controller.admin.user.vo.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後台 - 使用者更新密碼 Request VO")
@Data
public class UserUpdatePasswordReqVO {

    @Schema(description = "使用者編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "使用者編號不能為空")
    private Long id;

    @Schema(description = "密碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
    @NotEmpty(message = "密碼不能為空")
    @Length(min = 4, max = 16, message = "密碼長度為 4-16 位")
    private String password;

}
