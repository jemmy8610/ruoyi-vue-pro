package cn.iocoder.yudao.module.orderfood.controller.admin.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Schema(description = "管理後台 - 自取訂單即時概況 Response VO")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PickupOrderSummaryRespVO {

    @Schema(description = "營業總額", requiredMode = Schema.RequiredMode.REQUIRED, example = "1280.00")
    private BigDecimal totalTurnover;

    @Schema(description = "預計收入", requiredMode = Schema.RequiredMode.REQUIRED, example = "1160.00")
    private BigDecimal estimatedIncome;

    @Schema(description = "有效訂單數", requiredMode = Schema.RequiredMode.REQUIRED, example = "15")
    private Long validOrderCount;

    @Schema(description = "退款金額", requiredMode = Schema.RequiredMode.REQUIRED, example = "120.00")
    private BigDecimal refundAmount;

}
