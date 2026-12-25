package cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - AJ 資料來源分頁 Request VO")
@Data
public class AjDataSourcePageReqVO extends PageParam {

    @Schema(description = "資料來源編碼，模糊匹配", example = "mysql_ajreport")
    private String code;

    @Schema(description = "資料來源名稱，模糊匹配", example = "業務庫")
    private String name;

    @Schema(description = "資料來源型別，精確匹配，參見 AjDataSourceTypeEnum 列舉", example = "mysql")
    @InEnum(value = AjDataSourceTypeEnum.class, message = "資料來源型別必須是 {value}")
    private String type;

}
