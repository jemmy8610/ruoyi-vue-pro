package cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Schema(description = "管理後台 - AJ 資料來源測試連線 Request VO")
@Data
public class AjDataSourceTestReqVO {

    @Schema(description = "資料來源型別，參見 AjDataSourceTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "mysql")
    @NotBlank(message = "資料來源型別不能為空")
    @Size(max = 50, message = "資料來源型別長度不能超過 50")
    @InEnum(value = AjDataSourceTypeEnum.class, message = "資料來源型別必須是 {value}")
    private String type;

    @Schema(description = "連線配置 JSON；password 按提交的值測試，不沿用已儲存的口令", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "連線配置不能為空")
    @Size(max = AjDataSourceDO.CONFIG_MAX_LENGTH, message = "連線配置長度不能超過 {max}")
    @ToString.Exclude // 含口令，不進日誌
    private String config;

}
