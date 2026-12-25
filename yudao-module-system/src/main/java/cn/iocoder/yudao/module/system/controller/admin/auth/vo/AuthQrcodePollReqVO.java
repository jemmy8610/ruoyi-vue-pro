package cn.iocoder.yudao.module.system.controller.admin.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.ToString;

/**
 * 電腦輪詢領取掃碼登入結果 Request VO
 *
 * @author 芋道原始碼
 */
@Schema(description = "管理後台 - 電腦輪詢掃碼登入 Request VO")
@Data
public class AuthQrcodePollReqVO extends AuthQrcodeConfirmReqVO {

    @Schema(description = "生成QR Code時獲得的領取憑證", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "領取憑證不能為空")
    @Pattern(regexp = "[a-f0-9]{32}", message = "領取憑證格式不正確")
    @ToString.Exclude
    private String secret;

}
