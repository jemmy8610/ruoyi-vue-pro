package cn.iocoder.yudao.module.member.controller.admin.signin.vo.record;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 簽到記錄 Response VO")
@Data
public class MemberSignInRecordRespVO {

    @Schema(description = "簽到自增 id", requiredMode = Schema.RequiredMode.REQUIRED, example = "11903")
    private Long id;

    @Schema(description = "簽到使用者", requiredMode = Schema.RequiredMode.REQUIRED, example = "6507")
    private Long userId;

    @Schema(description = "暱稱", example = "張三")
    private String nickname;

    @Schema(description = "第幾天簽到", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer day;

    @Schema(description = "簽到的積分", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    private Integer point;

    @Schema(description = "簽到時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
