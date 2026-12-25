package cn.iocoder.yudao.module.orderfood.controller.admin.product.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Schema(description = "管理後台 - 商品分頁 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class ProductPageReqVO extends PageParam {

    @Schema(description = "商品名稱", example = "黑糖珍珠鮮奶")
    private String name;

    @Schema(description = "所屬門店", example = "總店")
    private String storeName;

    @Schema(description = "商品分類編號", example = "1")
    private Long categoryId;

    @Schema(description = "上架狀態（1 上架 0 下架）", example = "1")
    private Integer status;

}
