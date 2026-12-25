package cn.iocoder.yudao.module.system.controller.admin.auth.vo;


import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

import jakarta.validation.constraints.*;

@Schema(description = "管理後台 - Register Request VO")
@Data
public class AuthRegisterReqVO extends CaptchaVerificationReqVO {

    @Schema(description = "使用者帳號", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao")
    @NotBlank(message = "使用者帳號不能為空")
    @Pattern(regexp = "^[a-zA-Z0-9]{4,30}$", message = "使用者帳號由 數字、字母 組成")
    @Size(min = 4, max = 30, message = "使用者帳號長度為 4-30 個字元")
    private String username;

    @Schema(description = "使用者暱稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋艿")
    @NotBlank(message = "使用者暱稱不能為空")
    @Size(max = 30, message = "使用者暱稱長度不能超過 30 個字元")
    private String nickname;

    @Schema(description = "密碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
    @NotEmpty(message = "密碼不能為空")
    @Length(min = 4, max = 16, message = "密碼長度為 4-16 位")
    private String password;
}