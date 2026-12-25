package cn.iocoder.yudao.module.member.controller.app.auth.vo;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.framework.common.validation.Mobile;
import cn.iocoder.yudao.module.system.enums.sms.SmsSceneEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Length;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

// TODO 芋艿：code review 相關邏輯
@Schema(description = "使用者 APP - 驗證驗證碼 Request VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppAuthCheckCodeReqVO {

    @Schema(description = "手機號碼", example = "15601691234")
    @NotBlank(message = "手機號碼不能為空")
    @Mobile
    private String mobile;

    @Schema(description = "手機驗證碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotBlank(message = "手機驗證碼不能為空")
    @Length(min = 4, max = 6, message = "手機驗證碼長度為 4-6 位")
    @Pattern(regexp = "^[0-9]+$", message = "手機驗證碼必須都是數字")
    private String code;

    @Schema(description = "傳送場景,對應 SmsSceneEnum 列舉", example = "1")
    @NotNull(message = "傳送場景不能為空")
    @InEnum(SmsSceneEnum.class)
    private Integer scene;

}
