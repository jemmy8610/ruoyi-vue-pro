package cn.iocoder.yudao.module.member.controller.admin.signin.vo.config;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.time.LocalDateTime;

@Schema(description = "管理後台 - 簽到規則 Response VO")
@Data
public class MemberSignInConfigRespVO extends MemberSignInConfigBaseVO {

    @Schema(description = "自增主鍵", requiredMode = Schema.RequiredMode.REQUIRED, example = "20937")
    private Integer id;

    @Schema(description = "建立時間")
    private LocalDateTime createTime;

}
