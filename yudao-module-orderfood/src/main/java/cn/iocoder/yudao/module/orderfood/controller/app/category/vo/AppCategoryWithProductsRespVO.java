package cn.iocoder.yudao.module.orderfood.controller.app.category.vo;

import cn.iocoder.yudao.module.orderfood.controller.app.product.vo.AppProductRespVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "使用者 APP - 商品分類含上架商品 Response VO")
@Data
public class AppCategoryWithProductsRespVO {

    @Schema(description = "分類編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "分類名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "人氣招牌")
    private String name;

    @Schema(description = "分類圖片")
    private String picUrl;

    @Schema(description = "分類下的上架商品列表", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<AppProductRespVO> products;

}
