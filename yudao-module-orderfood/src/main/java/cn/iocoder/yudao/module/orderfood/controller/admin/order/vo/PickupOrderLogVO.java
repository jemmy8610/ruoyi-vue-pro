package cn.iocoder.yudao.module.orderfood.controller.admin.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 自取訂單操作紀錄 VO")
@Data
public class PickupOrderLogVO {

    @Schema(description = "紀錄編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "自取訂單編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long orderId;

    @Schema(description = "操作內容", example = "訂單已完成出單，等待顧客取餐")
    private String content;

    @Schema(description = "操作人", example = "管理員")
    private String operator;

    @Schema(description = "建立時間")
    private LocalDateTime createTime;

}
