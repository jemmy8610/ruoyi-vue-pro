package cn.iocoder.yudao.module.system.controller.admin.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

/**
 * 掃碼登入二維碼 Response VO
 *
 * @author 芋道原始碼
 */
@Schema(description = "管理後臺 - 掃碼登入二維碼 Response VO")
@Data
public class AuthQrcodeCreateRespVO {

    @Schema(description = "二維碼編號", requiredMode = Schema.RequiredMode.REQUIRED)
    private String qrcodeId;

    @Schema(description = "電腦領取憑證，僅儲存在生成二維碼的頁面", requiredMode = Schema.RequiredMode.REQUIRED)
    @ToString.Exclude
    private String secret;

    @Schema(description = "二維碼內容，不含領取憑證", requiredMode = Schema.RequiredMode.REQUIRED)
    private String qrContent;

    @Schema(description = "有效期，單位：秒", requiredMode = Schema.RequiredMode.REQUIRED, example = "180")
    private Integer expiresIn;

}
