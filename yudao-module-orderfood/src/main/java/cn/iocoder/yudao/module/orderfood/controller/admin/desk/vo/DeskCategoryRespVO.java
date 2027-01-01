package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 桌號分類 Response VO")
@Data
@ExcelIgnoreUnannotated
public class DeskCategoryRespVO {

    @Schema(description = "分類編號", example = "1")
    @ExcelProperty("分類編號")
    private Long id;

    @Schema(description = "所屬門店", example = "總店")
    @ExcelProperty("門店名稱")
    private String storeName;

    @Schema(description = "分類名稱", example = "雙人桌")
    @ExcelProperty("分類名稱")
    private String name;

    @Schema(description = "人數", example = "2")
    @ExcelProperty("人數")
    private Integer peopleCount;

    @Schema(description = "分類排序", example = "0")
    @ExcelProperty("分類排序")
    private Integer sort;

    @Schema(description = "開啟狀態（0 開啟 1 關閉）", example = "0")
    private Integer status;

    @JsonIgnore
    @ExcelProperty("開啟狀態")
    private String statusText;

    @Schema(description = "建立時間")
    @ExcelProperty("建立時間")
    private LocalDateTime createTime;

}
