package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - 門店樓層新增/修改 Request VO")
@Data
public class DeskFloorSaveReqVO {

    @Schema(description = "樓層編號", example = "1")
    private Long id;

    @Schema(description = "所屬門店", requiredMode = Schema.RequiredMode.REQUIRED, example = "總店")
    @NotBlank(message = "請選擇門店")
    @Size(max = 100, message = "所屬門店長度不可超過 100 個字元")
    private String storeName;

    @Schema(description = "樓層名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "1F")
    @NotBlank(message = "請輸入樓層名稱")
    @Size(max = 50, message = "樓層名稱長度不可超過 50 個字元")
    private String name;

    @Schema(description = "排序", example = "0")
    @Min(value = 0, message = "排序不可小於 0")
    @Max(value = 99999, message = "排序不可超過 99999")
    private Integer sortOrder;

    @Schema(description = "狀態（1 啟用 0 停用）", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "請選擇樓層狀態")
    @Min(value = 0, message = "樓層狀態無效")
    @Max(value = 1, message = "樓層狀態無效")
    private Integer status;

}
