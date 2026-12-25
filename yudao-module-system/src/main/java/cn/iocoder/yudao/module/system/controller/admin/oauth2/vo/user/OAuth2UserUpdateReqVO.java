package cn.iocoder.yudao.module.system.controller.admin.oauth2.vo.user;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.common.SexEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Length;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

@Schema(description = "管理後台 - OAuth2 更新使用者基本資訊 Request VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OAuth2UserUpdateReqVO {

    @Schema(description = "使用者暱稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋艿")
    @Size(max = 30, message = "使用者暱稱長度不能超過 30 個字元")
    private String nickname;

    @Schema(description = "使用者信箱", example = "yudao@iocoder.cn")
    @Email(message = "信箱格式不正確")
    @Size(max = 50, message = "信箱長度不能超過 50 個字元")
    private String email;

    @Schema(description = "手機號碼", example = "15601691300")
    @Length(min = 11, max = 11, message = "手機號碼長度必須 11 位")
    private String mobile;

    @Schema(description = "使用者性別，參見 SexEnum 列舉類", example = "1")
    @InEnum(value = SexEnum.class, message = "使用者性別必須是 {value}")
    private Integer sex;

}
