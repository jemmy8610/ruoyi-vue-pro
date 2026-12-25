package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "匿名訪問 - AJ 分享基本資訊 Response VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AjShareInfoRespVO {

    @Schema(description = "報表型別，參見 AjReportTypeEnum 列舉", example = "screen")
    private String reportType;

    @Schema(description = "報表名稱", example = "銷售大屏")
    private String reportName;

    @Schema(description = "是否需要輸入分享碼", example = "true")
    private boolean passwordRequired;

}
