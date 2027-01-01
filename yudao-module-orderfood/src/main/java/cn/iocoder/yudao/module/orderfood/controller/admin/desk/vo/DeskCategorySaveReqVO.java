package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - 桌號分類新增/修改 Request VO")
@Data
public class DeskCategorySaveReqVO {

    @Schema(description = "分類編號", example = "1")
    private Long id;

    @Schema(description = "所屬門店", requiredMode = Schema.RequiredMode.REQUIRED, example = "總店")
    @NotBlank(message = "請選擇門店")
    @Size(max = 100, message = "所屬門店長度不可超過 100 個字元")
    private String storeName;

    @Schema(description = "分類名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "雙人桌")
    @NotBlank(message = "請輸入分類名稱")
    @Size(max = 100, message = "分類名稱長度不可超過 100 個字元")
    private String name;

    @Schema(description = "人數", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "請輸入人數")
    @Min(value = 1, message = "人數不可小於 1")
    @Max(value = 999, message = "人數不可超過 999")
    private Integer peopleCount;

    @Schema(description = "分類排序", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "請輸入分類排序")
    @Min(value = 0, message = "分類排序不可小於 0")
    @Max(value = 99999, message = "分類排序不可超過 99999")
    private Integer sort;

    @Schema(description = "開啟狀態（0 開啟 1 關閉）", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "請選擇開啟狀態")
    @Min(value = 0, message = "開啟狀態無效")
    @Max(value = 1, message = "開啟狀態無效")
    private Integer status;

}
