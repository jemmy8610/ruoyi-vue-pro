package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - 桌號批次新增 Request VO")
@Data
public class DeskBatchCreateReqVO {

    @Schema(description = "所屬門店", requiredMode = Schema.RequiredMode.REQUIRED, example = "總店")
    @NotBlank(message = "請選擇門店")
    @Size(max = 100, message = "所屬門店長度不可超過 100 個字元")
    private String storeName;

    @Schema(description = "樓層編號（門店啟用樓層時必填）", example = "1")
    private Long floorId;

    @Schema(description = "桌號前綴", requiredMode = Schema.RequiredMode.REQUIRED, example = "A")
    @NotBlank(message = "請輸入桌號前綴")
    @Size(max = 30, message = "桌號前綴長度不可超過 30 個字元")
    private String prefix;

    @Schema(description = "起始編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "請輸入起始編號")
    @Min(value = 1, message = "起始編號不可小於 1")
    @Max(value = 99999, message = "起始編號不可超過 99999")
    private Integer startNumber;

    @Schema(description = "結束編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "20")
    @NotNull(message = "請輸入結束編號")
    @Min(value = 1, message = "結束編號不可小於 1")
    @Max(value = 99999, message = "結束編號不可超過 99999")
    private Integer endNumber;

    @Schema(description = "備註", example = "大廳桌位")
    @Size(max = 255, message = "備註長度不可超過 255 個字元")
    private String remark;

    @Schema(description = "狀態（1 啟用 0 停用）", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "請選擇狀態")
    @Min(value = 0, message = "狀態無效")
    @Max(value = 1, message = "狀態無效")
    private Integer status;

}
