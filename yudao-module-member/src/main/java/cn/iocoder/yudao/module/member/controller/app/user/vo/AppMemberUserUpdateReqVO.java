package cn.iocoder.yudao.module.member.controller.app.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

import java.time.LocalDateTime;

@Schema(description = "使用者 App - 會員使用者更新 Request VO")
@Data
public class AppMemberUserUpdateReqVO {

    @Schema(description = "使用者暱稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "李四")
    private String nickname;

    @Schema(description = "個人簡介", example = "熱愛閱讀與分享")
    @Size(max = 500, message = "個人簡介長度不能超過 500 個字元")
    private String introduction;

    @Schema(description = "頭像", requiredMode = Schema.RequiredMode.REQUIRED, example = "https://www.iocoder.cn/x.png")
    @URL(message = "頭像必須是 URL 格式")
    private String avatar;

    @Schema(description = "信箱", example = "member@iocoder.cn")
    @Email(message = "信箱格式不正確")
    @Size(max = 50, message = "信箱長度不能超過 50 個字元")
    private String email;

    @Schema(description = "性別", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer sex;

    @Schema(description = "生日，毫秒時間戳", example = "1786032000000")
    private LocalDateTime birthday;

}
