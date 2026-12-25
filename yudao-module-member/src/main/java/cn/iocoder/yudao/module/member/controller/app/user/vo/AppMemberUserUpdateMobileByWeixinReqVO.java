package cn.iocoder.yudao.module.member.controller.app.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Schema(description = "使用者 APP - 基於微信小程式的授權碼，修改手機 Request VO")
@Data
public class AppMemberUserUpdateMobileByWeixinReqVO {

    @Schema(description = "手機 code，小程式透過 wx.getPhoneNumber 方法獲得",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "hello")
    @NotEmpty(message = "手機 code 不能為空")
    private String code;

}
