package cn.iocoder.yudao.module.system.controller.admin.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 手機確認掃碼登入 Request VO
 *
 * @author 芋道原始碼
 */
@Schema(description = "管理後臺 - 手機確認掃碼登入 Request VO")
@Data
public class AuthQrcodeConfirmReqVO {

    @Schema(description = "二維碼編號", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "二維碼編號不能為空")
    @Pattern(regexp = "[a-f0-9]{32}", message = "二維碼編號格式不正確")
    private String qrcodeId;

}
