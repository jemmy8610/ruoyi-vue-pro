package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "管理後台 - 桌號 Response VO")
@Data
@ExcelIgnoreUnannotated
public class DeskRespVO {

    @Schema(description = "編號", example = "1")
    @ExcelProperty("ID")
    private Long id;

    @Schema(description = "所屬門店", example = "總店")
    @ExcelProperty("門店名稱")
    private String storeName;

    @Schema(description = "樓層編號", example = "1")
    private Long floorId;

    @Schema(description = "樓層名稱", example = "1F")
    @ExcelProperty("樓層")
    private String floorName;

    @Schema(description = "桌號分類編號", example = "1")
    private Long categoryId;

    @Schema(description = "桌號分類名稱", example = "雙人桌")
    @ExcelProperty("桌號分類")
    private String categoryName;

    @Schema(description = "桌號", example = "A1")
    @ExcelProperty("桌號")
    private String number;

    @Schema(description = "桌號名稱", example = "窗邊雙人桌")
    @ExcelProperty("桌號名稱")
    private String name;

    @Schema(description = "桌面圖片")
    private String picUrl;

    @Schema(description = "備註")
    @ExcelProperty("備註")
    private String remark;

    @Schema(description = "下單數", example = "0")
    @ExcelProperty("下單數")
    private Integer orderCount;

    @Schema(description = "消費金額", example = "0.00")
    @ExcelProperty("消費金額")
    private BigDecimal consumeAmount;

    @Schema(description = "上次下單時間")
    @ExcelProperty("上次下單時間")
    private LocalDateTime lastOrderTime;

    @Schema(description = "狀態（1 啟用 0 停用）", example = "1")
    private Integer status;

    @JsonIgnore
    @ExcelProperty("狀態")
    private String statusText;

    @Schema(description = "新增時間")
    @ExcelProperty("新增時間")
    private LocalDateTime createTime;

}
