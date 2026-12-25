package cn.iocoder.yudao.module.member.controller.app.auth.vo;

import cn.iocoder.yudao.framework.common.validation.Mobile;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

@Schema(description = "使用者 APP - 手機號碼註冊 Request VO")
@Data
public class AppAuthRegisterReqVO {

    @Schema(description = "手機號碼", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "手機號碼不能為空")
    @Mobile
    private String mobile;

    @Schema(description = "手機驗證碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
    @NotBlank(message = "手機驗證碼不能為空")
    @Length(min = 4, max = 6, message = "手機驗證碼長度為 4-6 位")
    @Pattern(regexp = "^[0-9]+$", message = "手機驗證碼必須都是數字")
    private String code;

    @Schema(description = "暱稱")
    @Length(max = 30, message = "暱稱長度不能超過 30 個字元")
    private String nickname;

    @Schema(description = "密碼", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "密碼不能為空")
    @Length(min = 4, max = 16, message = "密碼長度為 4-16 位")
    private String password;

}
