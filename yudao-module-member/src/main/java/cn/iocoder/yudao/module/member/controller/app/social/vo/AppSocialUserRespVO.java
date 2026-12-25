package cn.iocoder.yudao.module.member.controller.app.social.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "使用者 APP - 社交使用者 Response VO")
@Data
public class AppSocialUserRespVO {

    @Schema(description = "社交使用者的 openid", requiredMode = Schema.RequiredMode.REQUIRED, example = "IPRmJ0wvBptiPIlGEZiPewGwiEiE")
    private String openid;

    @Schema(description = "社交使用者的暱稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道原始碼")
    private String nickname;

    @Schema(description = "社交使用者的頭像", requiredMode = Schema.RequiredMode.REQUIRED, example = "https://www.iocoder.cn/1.png")
    private String avatar;

}
