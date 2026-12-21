package cn.iocoder.yudao.module.system.controller.admin.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

/**
 * 電腦領取掃碼登入結果 Response VO
 *
 * @author 芋道原始碼
 */
@Schema(description = "管理後臺 - 掃碼登入結果 Response VO")
@Data
public class AuthQrcodePollRespVO {

    @Schema(description = "掃碼狀態，參見 AuthQrcodeStatusEnum", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer status;

    @Schema(description = "電腦獨立登入結果，僅確認成功時返回")
    @ToString.Exclude
    private AuthLoginRespVO login;

}
