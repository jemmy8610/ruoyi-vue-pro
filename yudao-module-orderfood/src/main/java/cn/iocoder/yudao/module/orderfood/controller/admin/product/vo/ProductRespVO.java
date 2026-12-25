package cn.iocoder.yudao.module.orderfood.controller.admin.product.vo;

import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecItemVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後台 - 商品 Response VO")
@Data
public class ProductRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "所屬門店", example = "總店")
    private String storeName;

    @Schema(description = "商品名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "黑糖珍珠鮮奶")
    private String name;

    @Schema(description = "商品分類編號", example = "1")
    private Long categoryId;

    @Schema(description = "商品分類名稱", example = "人氣招牌")
    private String categoryName;

    @Schema(description = "封面圖")
    private String picUrl;

    @Schema(description = "輪播圖列表")
    private List<String> sliderPicUrls;

    @Schema(description = "商品簡介")
    private String introduction;

    @Schema(description = "商品詳情（HTML）")
    private String description;

    @Schema(description = "售價")
    private BigDecimal price;

    @Schema(description = "成本價")
    private BigDecimal costPrice;

    @Schema(description = "原價")
    private BigDecimal marketPrice;

    @Schema(description = "規格型別（0 單規格 1 多規格）")
    private Integer specType;

    @Schema(description = "多規格組定義")
    private List<SpecItemVO> specItems;

    @Schema(description = "獲得積分")
    private Integer giveIntegral;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "上架狀態（1 上架 0 下架）")
    private Integer status;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
