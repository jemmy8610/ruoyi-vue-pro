package cn.iocoder.yudao.module.orderfood.controller.admin.category.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 商品分類 Response VO")
@Data
public class CategoryRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "分類名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "人氣招牌")
    private String name;

    @Schema(description = "所屬門店", example = "總店")
    private String storeName;

    @Schema(description = "分類圖片")
    private String picUrl;

    @Schema(description = "分類排序", example = "0")
    private Integer sort;

    @Schema(description = "開啟狀態（0 開啟 1 關閉）", example = "0")
    private Integer status;

    @Schema(description = "分類描述")
    private String description;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
