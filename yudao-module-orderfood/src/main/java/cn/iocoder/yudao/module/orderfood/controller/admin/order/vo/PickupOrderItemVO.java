package cn.iocoder.yudao.module.orderfood.controller.admin.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Schema(description = "管理後台 - 自取訂單餐點明細 VO")
@Data
public class PickupOrderItemVO {

    @Schema(description = "明細編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "自取訂單編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long orderId;

    @Schema(description = "商品編號", example = "101")
    private Long productId;

    @Schema(description = "商品名稱", example = "招牌珍珠奶茶")
    private String productName;

    @Schema(description = "規格名稱", example = "微糖,少冰")
    private String skuName;

    @Schema(description = "商品圖片", example = "https://example.com/tea.jpg")
    private String picUrl;

    @Schema(description = "商品單價", example = "65.00")
    private BigDecimal price;

    @Schema(description = "購買數量", example = "2")
    private Integer quantity;

    @Schema(description = "出餐狀態：0待出餐 1已出餐", example = "0")
    private Integer serveStatus;

}
