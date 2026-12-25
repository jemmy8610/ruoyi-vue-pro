package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - AJ 報表分享分頁 Request VO")
@Data
public class AjSharePageReqVO extends PageParam {

    @Schema(description = "分享編碼，等值匹配", example = "aB3dE5gH")
    private String code;

    @Schema(description = "報表編碼，模糊匹配", example = "sales_screen")
    private String reportCode;

    @Schema(description = "報表名稱，模糊匹配", example = "銷售大屏")
    private String reportName;

    @Schema(description = "有效天數，等值匹配；參見 report_aj_share_valid_days 資料字典", example = "7")
    private Integer validDays;

}
