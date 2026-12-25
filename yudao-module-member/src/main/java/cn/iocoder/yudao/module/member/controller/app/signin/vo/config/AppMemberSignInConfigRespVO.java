package cn.iocoder.yudao.module.member.controller.app.signin.vo.config;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "使用者 App - 簽到規則 Response VO")
@Data
public class AppMemberSignInConfigRespVO {

    @Schema(description = "簽到第 x 天", requiredMode = Schema.RequiredMode.REQUIRED, example = "7")
    private Integer day;

    @Schema(description = "獎勵積分", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    private Integer point;

}
