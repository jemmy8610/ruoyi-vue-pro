package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "匿名訪問 - AJ 分享驗證 Response VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AjShareVerifyRespVO {

    @Schema(description = "訪問權杖，後續請求放在請求頭 Aj-Share-Token")
    private String accessToken;

    @Schema(description = "訪問權杖有效秒數", example = "900")
    private long expiresIn;

}
