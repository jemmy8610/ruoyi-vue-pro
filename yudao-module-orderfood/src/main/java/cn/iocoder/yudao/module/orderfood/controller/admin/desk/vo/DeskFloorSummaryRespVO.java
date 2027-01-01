package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - 門店樓層啟用摘要 Response VO")
@Data
public class DeskFloorSummaryRespVO {

    @Schema(description = "是否有啟用中的樓層（前端據此自動顯示或隱藏樓層頁籤與欄位）", example = "true")
    private Boolean hasActiveFloors;

    @Schema(description = "啟用中的樓層列表（依排序升冪）")
    private List<DeskFloorRespVO> floors;

    @Schema(description = "未分樓層的桌號數量", example = "3")
    private Long unassignedDeskCount;

}
