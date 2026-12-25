package cn.iocoder.yudao.module.member.controller.app.level.vo.experience;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "使用者 App - 會員經驗記錄 Response VO")
@Data
public class AppMemberExperienceRecordRespVO {

    @Schema(description = "標題", requiredMode = Schema.RequiredMode.REQUIRED, example = "增加經驗")
    private String title;

    @Schema(description = "經驗", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    private Integer experience;

    @Schema(description = "描述", requiredMode = Schema.RequiredMode.REQUIRED, example = "下單增加 100 經驗")
    private String description;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
