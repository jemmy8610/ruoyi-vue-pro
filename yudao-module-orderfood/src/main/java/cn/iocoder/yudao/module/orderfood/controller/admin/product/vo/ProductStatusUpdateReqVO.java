package cn.iocoder.yudao.module.orderfood.controller.admin.product.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "管理後台 - 商品上下架狀態修改 Request VO")
@Data
public class ProductStatusUpdateReqVO {

    @Schema(description = "商品編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "商品編號不能為空")
    private Long id;

    @Schema(description = "上架狀態（1 上架 0 下架）", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "商品狀態不能為空")
    @Min(value = 0, message = "商品狀態必須為 0 或 1")
    @Max(value = 1, message = "商品狀態必須為 0 或 1")
    private Integer status;

}
