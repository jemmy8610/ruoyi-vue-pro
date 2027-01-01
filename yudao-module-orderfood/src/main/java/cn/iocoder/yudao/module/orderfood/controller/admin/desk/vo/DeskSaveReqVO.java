package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - 桌號新增/修改 Request VO")
@Data
public class DeskSaveReqVO {

    @Schema(description = "編號", example = "1")
    private Long id;

    @Schema(description = "所屬門店", requiredMode = Schema.RequiredMode.REQUIRED, example = "總店")
    @NotBlank(message = "請選擇門店")
    @Size(max = 100, message = "所屬門店長度不可超過 100 個字元")
    private String storeName;

    @Schema(description = "桌號分類編號", example = "1")
    private Long categoryId;

    @Schema(description = "樓層編號（門店啟用樓層時必填）", example = "1")
    private Long floorId;

    @Schema(description = "桌號（全店唯一）", requiredMode = Schema.RequiredMode.REQUIRED, example = "A1")
    @NotBlank(message = "請輸入桌號")
    @Size(max = 50, message = "桌號長度不可超過 50 個字元")
    private String number;

    @Schema(description = "桌位名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "窗邊雙人桌")
    @NotBlank(message = "請輸入桌位名稱")
    @Size(max = 100, message = "桌位名稱長度不可超過 100 個字元")
    private String name;

    @Schema(description = "桌面圖片", example = "https://example.com/desk.png")
    @Size(max = 512, message = "圖片網址長度不可超過 512 個字元")
    private String picUrl;

    @Schema(description = "備註", example = "靠窗位置")
    @Size(max = 255, message = "備註長度不可超過 255 個字元")
    private String remark;

    @Schema(description = "狀態（1 啟用 0 停用）", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "請選擇狀態")
    @Min(value = 0, message = "狀態無效")
    @Max(value = 1, message = "狀態無效")
    private Integer status;

}
