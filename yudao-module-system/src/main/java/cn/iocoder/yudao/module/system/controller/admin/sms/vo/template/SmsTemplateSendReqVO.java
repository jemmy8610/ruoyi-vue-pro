package cn.iocoder.yudao.module.system.controller.admin.sms.vo.template;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.util.Map;

@Schema(description = "管理後台 - 簡訊範本的傳送 Request VO")
@Data
public class SmsTemplateSendReqVO {

    @Schema(description = "手機號碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "15601691300")
    @NotNull(message = "手機號碼不能為空")
    private String mobile;

    @Schema(description = "範本編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "test_01")
    @NotNull(message = "範本編碼不能為空")
    private String templateCode;

    @Schema(description = "範本引數")
    private Map<String, Object> templateParams;

}
