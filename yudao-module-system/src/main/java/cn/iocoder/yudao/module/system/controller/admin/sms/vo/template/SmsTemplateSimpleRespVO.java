package cn.iocoder.yudao.module.system.controller.admin.sms.vo.template;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - 簡訊範本的精簡 Response VO")
@Data
public class SmsTemplateSimpleRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "範本名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "驗證碼")
    private String name;

    @Schema(description = "範本編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "sms_001")
    private String code;

}
