package cn.iocoder.yudao.module.member.controller.admin.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後台 - 會員使用者 Response VO")
@Data
public class MemberUserRespVO extends MemberUserBaseVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "23788")
    private Long id;

    @Schema(description = "註冊 IP", requiredMode = Schema.RequiredMode.REQUIRED, example = "127.0.0.1")
    private String registerIp;

    @Schema(description = "最後登入IP", requiredMode = Schema.RequiredMode.REQUIRED, example = "127.0.0.1")
    private String loginIp;

    @Schema(description = "最後登入時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime loginDate;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

    // ========== 其它資訊 ==========

    @Schema(description = "積分", requiredMode  = Schema.RequiredMode.REQUIRED, example = "100")
    private Integer point;

    @Schema(description = "總積分", requiredMode = Schema.RequiredMode.REQUIRED, example = "2000")
    private Integer totalPoint;

    @Schema(description = "會員標籤", example = "[紅色, 快樂]")
    private List<String> tagNames;

    @Schema(description = "會員等級", example = "黃金會員")
    private String levelName;

    @Schema(description = "使用者分組", example = "購物達人")
    private String groupName;

    @Schema(description = "使用者經驗值", requiredMode  = Schema.RequiredMode.REQUIRED, example = "200")
    private Integer experience;

}
