package cn.iocoder.yudao.module.orderfood.controller.admin.product.vo;

import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecItemVO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "管理後台 - 商品新增/修改 Request VO")
@Data
public class ProductSaveReqVO {

    @Schema(description = "編號", example = "1")
    private Long id;

    @Schema(description = "所屬門店", example = "總店")
    @Size(max = 100, message = "所屬門店長度不能超過 100 個字元")
    private String storeName;

    @Schema(description = "商品名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "黑糖珍珠鮮奶")
    @NotBlank(message = "商品名稱不能為空")
    @Size(max = 200, message = "商品名稱長度不能超過 200 個字元")
    private String name;

    @Schema(description = "商品分類編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "商品分類不能為空")
    private Long categoryId;

    @Schema(description = "封面圖")
    @Size(max = 512, message = "封面圖 URL 長度不能超過 512 個字元")
    private String picUrl;

    @Schema(description = "輪播圖列表")
    private List<String> sliderPicUrls;

    @Schema(description = "商品簡介")
    @Size(max = 500, message = "商品簡介長度不能超過 500 個字元")
    private String introduction;

    @Schema(description = "商品詳情（HTML）")
    private String description;

    @Schema(description = "售價", requiredMode = Schema.RequiredMode.REQUIRED, example = "65.00")
    @NotNull(message = "售價不能為空")
    @DecimalMin(value = "0", message = "售價不能小於 0")
    @Digits(integer = 8, fraction = 2, message = "售價格式不正確（最多 8 位整數與 2 位小數）")
    private BigDecimal price;

    @Schema(description = "成本價", example = "24.00")
    @DecimalMin(value = "0", message = "成本價不能小於 0")
    @Digits(integer = 8, fraction = 2, message = "成本價格式不正確（最多 8 位整數與 2 位小數）")
    private BigDecimal costPrice;

    @Schema(description = "原價", example = "75.00")
    @DecimalMin(value = "0", message = "原價不能小於 0")
    @Digits(integer = 8, fraction = 2, message = "原價格式不正確（最多 8 位整數與 2 位小數）")
    private BigDecimal marketPrice;

    @Schema(description = "規格型別（0 單規格 1 多規格）", example = "0")
    @Min(value = 0, message = "規格型別必須為 0 或 1")
    @Max(value = 1, message = "規格型別必須為 0 或 1")
    private Integer specType;

    @Schema(description = "多規格組定義")
    private List<SpecItemVO> specItems;

    @Schema(description = "獲得積分", example = "10")
    private Integer giveIntegral;

    @Schema(description = "排序", example = "0")
    private Integer sort;

    @Schema(description = "上架狀態（1 上架 0 下架）", example = "1")
    @Min(value = 0, message = "上架狀態必須為 0 或 1")
    @Max(value = 1, message = "上架狀態必須為 0 或 1")
    private Integer status;

}
