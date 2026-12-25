package cn.iocoder.yudao.module.member.controller.app.point.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "使用者 App - 使用者積分記錄 Response VO")
@Data
public class AppMemberPointRecordRespVO {

    @Schema(description = "自增主鍵", requiredMode = Schema.RequiredMode.REQUIRED, example = "31457")
    private Long id;

    @Schema(description = "積分標題", requiredMode = Schema.RequiredMode.REQUIRED, example = "你猜")
    private String title;

    @Schema(description = "積分描述", example = "你猜")
    private String description;

    @Schema(description = "積分", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    private Integer point;

    @Schema(description = "發生時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
