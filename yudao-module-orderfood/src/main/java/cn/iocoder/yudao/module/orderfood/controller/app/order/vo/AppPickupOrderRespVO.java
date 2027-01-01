package cn.iocoder.yudao.module.orderfood.controller.app.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "使用者 APP - 自取訂單 Response VO（不含操作紀錄與訪客識別碼）")
@Data
public class AppPickupOrderRespVO {

    @Schema(description = "訂單編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "訂單號", requiredMode = Schema.RequiredMode.REQUIRED, example = "OF20261230120000001")
    private String orderNo;

    @Schema(description = "取餐號", requiredMode = Schema.RequiredMode.REQUIRED, example = "A001")
    private String pickupCode;

    @Schema(description = "門店名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "總店")
    private String storeName;

    @Schema(description = "商品總價", requiredMode = Schema.RequiredMode.REQUIRED, example = "130.00")
    private BigDecimal totalPrice;

    @Schema(description = "應付金額", requiredMode = Schema.RequiredMode.REQUIRED, example = "130.00")
    private BigDecimal payPrice;

    @Schema(description = "支付方式：1微信支付 2支付寶支付 3餘額支付 4現金支付", requiredMode = Schema.RequiredMode.REQUIRED, example = "4")
    private Integer payType;

    @Schema(description = "支付狀態：0未付款 1已支付", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    private Integer payStatus;

    @Schema(description = "支付時間")
    private LocalDateTime payTime;

    @Schema(description = "訂單狀態：0未支付 10備餐中 20待取餐 30已完成 40退款中 50已退款 60已取消", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    private Integer status;

    @Schema(description = "訂單備註", example = "去冰")
    private String remark;

    @Schema(description = "桌號編號", example = "4")
    private Long deskId;

    @Schema(description = "桌號快照", example = "A1")
    private String deskNumber;

    @Schema(description = "樓層名稱快照", example = "1F")
    private String floorName;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

    @Schema(description = "餐點明細列表", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<AppPickupOrderItemRespVO> items;

}
