package cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - AJ 資料集分頁 Request VO")
@Data
public class AjDataSetPageReqVO extends PageParam {

    @Schema(description = "資料集編碼，模糊匹配", example = "order_list")
    private String code;

    @Schema(description = "資料集名稱，模糊匹配", example = "訂單列表")
    private String name;

    @Schema(description = "資料來源編碼，精確匹配", example = "mysql_ajreport")
    private String sourceCode;

    @Schema(description = "資料集型別，精確匹配，參見 AjDataSetTypeEnum 列舉", example = "sql")
    @InEnum(value = AjDataSetTypeEnum.class, message = "資料集型別必須是 {value}")
    private String type;

}
