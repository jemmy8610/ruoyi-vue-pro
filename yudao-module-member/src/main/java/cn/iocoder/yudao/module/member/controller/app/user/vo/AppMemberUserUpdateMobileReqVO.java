package cn.iocoder.yudao.module.member.controller.app.user.vo;

import cn.iocoder.yudao.framework.common.validation.Mobile;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Length;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

@Schema(description = "使用者 APP - 修改手機 Request VO")
@Data
public class AppMemberUserUpdateMobileReqVO {

    @Schema(description = "手機驗證碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotEmpty(message = "手機驗證碼不能為空")
    @Length(min = 4, max = 6, message = "手機驗證碼長度為 4-6 位")
    @Pattern(regexp = "^[0-9]+$", message = "手機驗證碼必須都是數字")
    private String code;

    @Schema(description = "手機號碼",requiredMode = Schema.RequiredMode.REQUIRED, example = "15823654487")
    @NotBlank(message = "手機號碼不能為空")
    @Length(min = 8, max = 11, message = "手機號碼長度為 8-11 位")
    @Mobile
    private String mobile;

    @Schema(description = "原手機驗證碼", example = "1024")
    @Length(min = 4, max = 6, message = "手機驗證碼長度為 4-6 位")
    @Pattern(regexp = "^[0-9]+$", message = "手機驗證碼必須都是數字")
    private String oldCode;

}
