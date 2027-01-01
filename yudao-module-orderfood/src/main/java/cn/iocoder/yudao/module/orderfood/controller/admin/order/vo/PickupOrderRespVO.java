package cn.iocoder.yudao.module.orderfood.controller.admin.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後台 - 自取訂單 Response VO")
@Data
public class PickupOrderRespVO {

    @Schema(description = "訂單編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "訂單號", example = "OD202612220001")
    private String orderNo;

    @Schema(description = "取餐號", example = "A001")
    private String pickupCode;

    @Schema(description = "門店名稱", example = "總店")
    private String storeName;

    @Schema(description = "買家使用者編號", example = "1001")
    private Long userId;

    @Schema(description = "買家暱稱", example = "王小明")
    private String userNickname;

    @Schema(description = "買家電話", example = "0912345678")
    private String userMobile;

    @Schema(description = "商品總價", example = "180.00")
    private BigDecimal totalPrice;

    @Schema(description = "優惠券金額", example = "20.00")
    private BigDecimal couponPrice;

    @Schema(description = "積分折抵金額", example = "0.00")
    private BigDecimal pointPrice;

    @Schema(description = "會員折扣金額", example = "10.00")
    private BigDecimal vipPrice;

    @Schema(description = "實際支付金額", example = "150.00")
    private BigDecimal payPrice;

    @Schema(description = "退款金額", example = "0.00")
    private BigDecimal refundPrice;

    @Schema(description = "支付方式：1微信支付 2支付寶支付 3餘額支付 4現金支付", example = "1")
    private Integer payType;

    @Schema(description = "支付狀態：0未付款 1已支付", example = "1")
    private Integer payStatus;

    @Schema(description = "支付時間")
    private LocalDateTime payTime;

    @Schema(description = "支付流水號", example = "WX202612220001")
    private String paySerialNo;

    @Schema(description = "預約取餐時間")
    private LocalDateTime pickupTime;

    @Schema(description = "訂單狀態：0未支付 10備餐中 20待取餐 30已完成 40退款中 50已退款", example = "10")
    private Integer status;

    @Schema(description = "訂單備註", example = "不要香菜")
    private String remark;

    @Schema(description = "桌號編號", example = "1")
    private Long deskId;

    @Schema(description = "桌號快照", example = "A1")
    private String deskNumber;

    @Schema(description = "樓層名稱快照", example = "1F")
    private String floorName;

    @Schema(description = "建立時間")
    private LocalDateTime createTime;

    @Schema(description = "餐點明細列表")
    private List<PickupOrderItemVO> items;

    @Schema(description = "操作紀錄列表")
    private List<PickupOrderLogVO> logs;

}
