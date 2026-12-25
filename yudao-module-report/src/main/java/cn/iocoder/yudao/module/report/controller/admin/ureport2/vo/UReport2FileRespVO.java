package cn.iocoder.yudao.module.report.controller.admin.ureport2.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理後台 - UReport2 報表範本 Response VO
 *
 * 不返回範本內容，設計、預覽由 UReport2 自帶的頁面載入
 *
 * @author 芋道原始碼
 */
@Schema(description = "管理後台 - UReport2 報表範本 Response VO")
@Data
public class UReport2FileRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "範本名稱，不包含儲存字首", requiredMode = Schema.RequiredMode.REQUIRED, example = "demo.ureport.xml")
    private String name;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

    @Schema(description = "更新時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime updateTime;

}
