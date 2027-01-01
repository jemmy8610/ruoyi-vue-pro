package cn.iocoder.yudao.module.orderfood.controller.app.product.vo;

import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecItemVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "使用者 APP - 商品 Response VO（不含成本價）")
@Data
public class AppProductRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "商品名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "黑糖珍珠鮮奶")
    private String name;

    @Schema(description = "商品分類編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "3")
    private Long categoryId;

    @Schema(description = "封面圖")
    private String picUrl;

    @Schema(description = "輪播圖列表")
    private List<String> sliderPicUrls;

    @Schema(description = "商品簡介")
    private String introduction;

    @Schema(description = "商品詳情（HTML）")
    private String description;

    @Schema(description = "售價", requiredMode = Schema.RequiredMode.REQUIRED, example = "65.00")
    private BigDecimal price;

    @Schema(description = "原價", example = "75.00")
    private BigDecimal marketPrice;

    @Schema(description = "規格型別（0 單規格 1 多規格）", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer specType;

    @Schema(description = "多規格組定義")
    private List<SpecItemVO> specItems;

}
