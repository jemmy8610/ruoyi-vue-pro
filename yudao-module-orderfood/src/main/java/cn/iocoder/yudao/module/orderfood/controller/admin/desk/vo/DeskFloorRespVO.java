package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 門店樓層 Response VO")
@Data
public class DeskFloorRespVO {

    @Schema(description = "樓層編號", example = "1")
    private Long id;

    @Schema(description = "所屬門店", example = "總店")
    private String storeName;

    @Schema(description = "樓層名稱", example = "1F")
    private String name;

    @Schema(description = "排序", example = "0")
    private Integer sortOrder;

    @Schema(description = "狀態（1 啟用 0 停用）", example = "1")
    private Integer status;

    @Schema(description = "該樓層下的桌號數", example = "8")
    private Long deskCount;

    @Schema(description = "建立時間")
    private LocalDateTime createTime;

}
