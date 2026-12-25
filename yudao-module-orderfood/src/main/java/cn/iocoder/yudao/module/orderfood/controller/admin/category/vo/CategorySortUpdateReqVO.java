package cn.iocoder.yudao.module.orderfood.controller.admin.category.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - 商品分類批次排序修改 Request VO")
@Data
public class CategorySortUpdateReqVO {

    @Schema(description = "排序項列表", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "排序項不能為空")
    @Valid
    private List<Item> items;

    @Schema(description = "單筆分類排序項")
    @Data
    public static class Item {

        @Schema(description = "分類編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
        @NotNull(message = "分類編號不能為空")
        private Long id;

        @Schema(description = "分類排序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
        @NotNull(message = "分類排序不能為空")
        private Integer sort;

    }

}
