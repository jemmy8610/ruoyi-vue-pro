package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Schema(description = "匿名訪問 - AJ 分享驗證 Request VO")
@Data
public class AjShareVerifyReqVO {

    @Schema(description = "分享編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "aB3dE5gH")
    @NotBlank(message = "分享編碼不能為空")
    @Size(max = 50, message = "分享編碼長度不能超過 50")
    private String code;

    @Schema(description = "分享碼（口令），沒有設定分享碼的分享可不填", example = "a1b2")
    @Size(max = 64, message = "分享碼長度不能超過 64")
    @ToString.Exclude // 口令，不進日誌
    private String password;

}
