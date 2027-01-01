package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - 桌號批次指定樓層 Request VO")
@Data
public class DeskBatchAssignFloorReqVO {

    @Schema(description = "所屬門店", requiredMode = Schema.RequiredMode.REQUIRED, example = "總店")
    @NotBlank(message = "請選擇門店")
    @Size(max = 100, message = "所屬門店長度不可超過 100 個字元")
    private String storeName;

    @Schema(description = "目標樓層編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "請選擇目標樓層")
    private Long floorId;

    @Schema(description = "要指定樓層的桌號編號列表（與 assignAllUnassigned 二選一）")
    private List<Long> deskIds;

    @Schema(description = "是否將該門店全部「未分樓層」桌號批次指定至目標樓層", example = "false")
    private Boolean assignAllUnassigned;

}
