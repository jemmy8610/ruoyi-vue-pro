package cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Schema(description = "管理後台 - AJ 資料來源新增/修改 Request VO")
@Data
public class AjDataSourceSaveReqVO {

    @Schema(description = "編號，修改時必填", example = "1024")
    private Long id;

    @Schema(description = "資料來源編碼，全域性唯一，建立後不可修改", requiredMode = Schema.RequiredMode.REQUIRED, example = "mysql_ajreport")
    @NotBlank(message = "資料來源編碼不能為空")
    @Size(max = 100, message = "資料來源編碼長度不能超過 100")
    private String code;

    @Schema(description = "資料來源名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "業務庫")
    @NotBlank(message = "資料來源名稱不能為空")
    @Size(max = 100, message = "資料來源名稱長度不能超過 100")
    private String name;

    @Schema(description = "資料來源描述", example = "訂單業務庫")
    @Size(max = 255, message = "資料來源描述長度不能超過 255")
    private String description;

    @Schema(description = "資料來源型別，建立後不可修改，參見 AjDataSourceTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "mysql")
    @NotBlank(message = "資料來源型別不能為空")
    @Size(max = 50, message = "資料來源型別長度不能超過 50")
    @InEnum(value = AjDataSourceTypeEnum.class, message = "資料來源型別必須是 {value}")
    private String type;

    @Schema(description = "連線配置 JSON，直接以 JSON 原文儲存。password 不回顯，修改時需重新輸入，留空即儲存為空口令；HTTP 資料來源第三方權限驗證 auth 的請求頭 header、請求體 body 同樣不回顯，修改時需重新輸入",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "{\"driverName\":\"com.mysql.cj.jdbc.Driver\"}")
    @NotBlank(message = "連線配置不能為空")
    @Size(max = AjDataSourceDO.CONFIG_MAX_LENGTH, message = "連線配置長度不能超過 {max}")
    @ToString.Exclude // 含口令，不進日誌
    private String config;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

    @Schema(description = "版本號，修改時必填，取自詳情", example = "1")
    private Integer version;

}
