package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Schema(description = "管理後台 - 桌號分頁 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class DeskPageReqVO extends PageParam {

    @Schema(description = "所屬門店", example = "總店")
    private String storeName;

    @Schema(description = "桌號分類編號", example = "1")
    private Long categoryId;

    @Schema(description = "樓層編號", example = "1")
    private Long floorId;

    @Schema(description = "是否僅查未分樓層（floor_id IS NULL）", example = "false")
    private Boolean unassignedFloorOnly;

    @Schema(description = "桌號", example = "A1")
    private String number;

    @Schema(description = "狀態（1 啟用 0 停用）", example = "1")
    private Integer status;

}
