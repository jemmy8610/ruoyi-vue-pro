package cn.iocoder.yudao.module.member.controller.app.level.vo.level;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "使用者 App - 會員等級 Response VO")
@Data
public class AppMemberLevelRespVO {

    @Schema(description = "等級名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋艿")
    private String name;

    @Schema(description = "等級", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer level;

    @Schema(description = "升級經驗", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    private Integer experience;

    @Schema(description = "享受折扣", requiredMode = Schema.RequiredMode.REQUIRED, example = "98")
    private Integer discountPercent;

    @Schema(description = "等級圖示", example = "https://www.iocoder.cn/yudao.jpg")
    private String icon;

    @Schema(description = "等級背景圖", example = "https://www.iocoder.cn/yudao.jpg")
    private String backgroundUrl;

}
