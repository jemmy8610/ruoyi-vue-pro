package cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - AJ 報表分頁 Request VO")
@Data
public class AjReportPageReqVO extends PageParam {

    @Schema(description = "報表名稱，模糊匹配", example = "銷售大屏")
    private String name;

    @Schema(description = "報表作者，模糊匹配", example = "admin")
    private String author;

    @Schema(description = "報表編碼，模糊匹配", example = "sales_screen")
    private String code;

    @Schema(description = "報表型別，精確匹配，參見 AjReportTypeEnum 列舉", example = "screen")
    @InEnum(value = AjReportTypeEnum.class, message = "報表型別必須是 {value}")
    private String type;

}
