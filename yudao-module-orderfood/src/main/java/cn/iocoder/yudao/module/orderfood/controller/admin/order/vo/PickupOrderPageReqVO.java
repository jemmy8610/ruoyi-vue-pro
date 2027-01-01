package cn.iocoder.yudao.module.orderfood.controller.admin.order.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後台 - 自取訂單分頁 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class PickupOrderPageReqVO extends PageParam {

    @Schema(description = "訂單號", example = "OD202612220001")
    private String orderNo;

    @Schema(description = "買家暱稱", example = "王小明")
    private String userNickname;

    @Schema(description = "買家電話", example = "0912345678")
    private String userMobile;

    @Schema(description = "桌號編號", example = "1")
    private Long deskId;

    @Schema(description = "支付方式：1微信支付 2支付寶支付 3餘額支付 4現金支付", example = "1")
    private Integer payType;

    @Schema(description = "訂單狀態：null全部 0未支付 10備餐中 20待取餐 30已完成 40退款單(含40與50)", example = "10")
    private Integer status;

    @Schema(description = "建立時間")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
