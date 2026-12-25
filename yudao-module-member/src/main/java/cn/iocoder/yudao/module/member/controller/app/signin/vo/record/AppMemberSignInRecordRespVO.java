package cn.iocoder.yudao.module.member.controller.app.signin.vo.record;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "使用者 App - 簽到記錄 Response VO")
@Data
public class AppMemberSignInRecordRespVO {

    @Schema(description = "第幾天簽到", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer day;

    @Schema(description = "簽到的分數", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    private Integer point;

    @Schema(description = "簽到的經驗", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    private Integer experience;

    @Schema(description = "簽到時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
