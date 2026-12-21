package cn.iocoder.yudao.module.system.controller.admin.social.vo.client;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理後臺 - 社交客戶端 Response VO")
@Data
public class SocialClientRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "27162")
    private Long id;

    @Schema(description = "應用名", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao商城")
    private String name;

    @Schema(description = "社交平臺的型別，參見 SocialTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "31")
    private Integer socialType;

    @Schema(description = "使用者型別，參見 UserTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    private Integer userType;

    @Schema(description = "客戶端編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "wwd411c69a39ad2e54")
    private String clientId;

    @Schema(description = "客戶端金鑰", requiredMode = Schema.RequiredMode.REQUIRED, example = "peter")
    private String clientSecret;

    @Schema(description = "授權方的網頁應用編號", example = "2000045")
    private String agentId;

    @Schema(description = "publicKey 公鑰", example = "2000045")
    private String publicKey;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer status;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
