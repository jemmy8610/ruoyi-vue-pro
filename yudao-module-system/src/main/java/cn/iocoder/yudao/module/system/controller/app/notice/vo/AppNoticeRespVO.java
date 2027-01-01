package cn.iocoder.yudao.module.system.controller.app.notice.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "使用者 App - 通知公告 Response VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AppNoticeRespVO {

    @Schema(description = "公告編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "公告標題", requiredMode = Schema.RequiredMode.REQUIRED, example = "營業時間公告")
    private String title;

    @Schema(description = "公告內容", requiredMode = Schema.RequiredMode.REQUIRED, example = "本週六正常營業")
    private String content;

    @Schema(description = "公告型別", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer type;

}
