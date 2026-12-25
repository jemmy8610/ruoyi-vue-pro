package cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - AJ 資料來源 Response VO")
@Data
@Accessors(chain = true)
public class AjDataSourceRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "資料來源編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "mysql_ajreport")
    private String code;

    @Schema(description = "資料來源名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "業務庫")
    private String name;

    @Schema(description = "資料來源描述", example = "訂單業務庫")
    private String description;

    @Schema(description = "資料來源型別，參見 AjDataSourceTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "mysql")
    private String type;

    @Schema(description = "連線配置 JSON（庫裡直接以 JSON 原文儲存）：password 始終為空串；有詳情查詢許可權即返回 HTTP 類請求頭 header、請求體 body 的原文；HTTP 資料來源第三方權限驗證 auth 的請求頭 header、請求體 body（帳號、金鑰）同 password 為空串。分頁不返回")
    private String config;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    private Integer status;

    @Schema(description = "建立時間")
    private LocalDateTime createTime;

    @Schema(description = "更新時間")
    private LocalDateTime updateTime;

    @Schema(description = "版本號，修改時帶回", example = "1")
    private Integer version;

}
