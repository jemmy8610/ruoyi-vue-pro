package cn.iocoder.yudao.module.system.controller.admin.notify.vo.template;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - 站內信範本的精簡 Response VO")
@Data
public class NotifyTemplateSimpleRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "範本名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "系統通知")
    private String name;

    @Schema(description = "範本編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "notify_001")
    private String code;

}
