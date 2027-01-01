package cn.iocoder.yudao.module.orderfood.controller.app.product.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Schema(description = "使用者 APP - 商品分頁 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class AppProductPageReqVO extends PageParam {

    @Schema(description = "商品名稱關鍵字", example = "鮮奶")
    private String name;

    @Schema(description = "商品分類編號", example = "1")
    private Long categoryId;

    @Schema(description = "排序方式（price_asc / price_desc）", example = "price_asc")
    private String sort;

}
