package cn.iocoder.yudao.module.orderfood.controller.admin.category.vo;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - 商品分類新增/修改 Request VO")
@Data
public class CategorySaveReqVO {

    @Schema(description = "編號", example = "1")
    private Long id;

    @Schema(description = "分類名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "人氣招牌")
    @NotBlank(message = "分類名稱不能為空")
    @Size(max = 100, message = "分類名稱長度不能超過 100 個字元")
    private String name;

    @Schema(description = "所屬門店", example = "總店")
    @Size(max = 100, message = "所屬門店長度不能超過 100 個字元")
    private String storeName;

    @Schema(description = "分類圖片", example = "https://example.com/category.png")
    @Size(max = 512, message = "分類圖片 URL 長度不能超過 512 個字元")
    private String picUrl;

    @Schema(description = "分類排序", example = "0")
    private Integer sort;

    @Schema(description = "開啟狀態（0 開啟 1 關閉）", example = "0")
    @InEnum(value = CommonStatusEnum.class, message = "開啟狀態必須是 {value}")
    private Integer status;

    @Schema(description = "分類描述", example = "精選人氣推薦餐點")
    @Size(max = 500, message = "分類描述長度不能超過 500 個字元")
    private String description;

}
