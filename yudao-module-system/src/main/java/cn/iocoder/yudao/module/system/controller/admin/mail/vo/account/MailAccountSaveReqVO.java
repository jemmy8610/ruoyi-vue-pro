package cn.iocoder.yudao.module.system.controller.admin.mail.vo.account;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後台 - 信箱帳號建立/修改 Request VO")
@Data
public class MailAccountSaveReqVO {

    @Schema(description = "編號", example = "1024")
    private Long id;

    @Schema(description = "信箱", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudaoyuanma@123.com")
    @NotNull(message = "信箱不能為空")
    @Email(message = "必須是 Email 格式")
    private String mail;

    @Schema(description = "使用者名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao")
    @NotNull(message = "使用者名稱不能為空")
    private String username;

    @Schema(description = "密碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
    @NotNull(message = "密碼必填")
    private String password;

    @Schema(description = "SMTP 伺服器域名", requiredMode = Schema.RequiredMode.REQUIRED, example = "www.iocoder.cn")
    @NotNull(message = "SMTP 伺服器域名不能為空")
    private String host;

    @Schema(description = "SMTP 伺服器埠", requiredMode = Schema.RequiredMode.REQUIRED, example = "80")
    @NotNull(message = "SMTP 伺服器埠不能為空")
    private Integer port;

    @Schema(description = "是否開啟 ssl", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @NotNull(message = "是否開啟 ssl 必填")
    private Boolean sslEnable;

    @Schema(description = "是否開啟 starttls", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @NotNull(message = "是否開啟 starttls 必填")
    private Boolean starttlsEnable;

    @Schema(description = "SMTP 讀取超時，單位：毫秒，0 表示不限制", requiredMode = Schema.RequiredMode.REQUIRED, example = "10000")
    @NotNull(message = "SMTP 讀取超時不能為空")
    @Min(value = 0, message = "SMTP 讀取超時不能小於 0")
    @Max(value = 65535, message = "SMTP 讀取超時不能大於 65535")
    private Integer timeout;

}
