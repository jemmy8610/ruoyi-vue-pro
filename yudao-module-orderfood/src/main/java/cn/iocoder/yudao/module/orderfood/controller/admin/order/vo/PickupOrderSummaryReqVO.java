package cn.iocoder.yudao.module.orderfood.controller.admin.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後台 - 自取訂單即時概況 Request VO")
@Data
public class PickupOrderSummaryReqVO {

    @Schema(description = "支付方式：1微信支付 2支付寶支付 3餘額支付 4現金支付", example = "1")
    private Integer payType;

    @Schema(description = "建立時間")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
