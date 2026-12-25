package cn.iocoder.yudao.module.system.controller.admin.permission.vo.menu;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - 選單精簡資訊 Response VO")
@Data
public class MenuSimpleRespVO {

    @Schema(description = "選單編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "選單名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道")
    private String name;

    @Schema(description = "父選單 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long parentId;

    @Schema(description = "型別，參見 MenuTypeEnum 列舉類", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer type;

}
