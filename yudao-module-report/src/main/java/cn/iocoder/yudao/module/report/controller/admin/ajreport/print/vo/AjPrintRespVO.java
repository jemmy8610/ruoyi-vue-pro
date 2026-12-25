package cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - AJ 列印範本 Response VO")
@Data
public class AjPrintRespVO {

    @Schema(description = "編號", example = "1024")
    private Long id;

    @Schema(description = "範本編碼", example = "delivery_note")
    private String code;

    @Schema(description = "範本名稱", example = "發貨單")
    private String name;

    @Schema(description = "範本內容 JSON；分頁列表不返回")
    private String content;

    @Schema(description = "關聯的資料集編碼；為空時資料只由呼叫方傳入", example = "order_list")
    private String setCode;

    @Schema(description = "備註")
    private String remark;

    @Schema(description = "版本號", example = "0")
    private Integer version;

    @Schema(description = "建立時間")
    private LocalDateTime createTime;

    @Schema(description = "更新時間")
    private LocalDateTime updateTime;

}
