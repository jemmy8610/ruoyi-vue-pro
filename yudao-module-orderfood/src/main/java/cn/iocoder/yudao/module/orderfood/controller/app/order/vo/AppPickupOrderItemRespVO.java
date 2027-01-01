package cn.iocoder.yudao.module.orderfood.controller.app.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Schema(description = "使用者 APP - 自取訂單餐點明細 Response VO")
@Data
public class AppPickupOrderItemRespVO {

    @Schema(description = "明細編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "商品編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long productId;

    @Schema(description = "商品名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "黑糖珍珠鮮奶")
    private String productName;

    @Schema(description = "規格名稱", example = "大杯,微糖")
    private String skuName;

    @Schema(description = "商品圖片")
    private String picUrl;

    @Schema(description = "單價", requiredMode = Schema.RequiredMode.REQUIRED, example = "65.00")
    private BigDecimal price;

    @Schema(description = "數量", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    private Integer quantity;

}
