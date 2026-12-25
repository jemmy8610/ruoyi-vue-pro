package cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Schema(description = "管理後台 - AJ 資料來源型別的連線表單 Response VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AjDataSourceTypeRespVO {

    @Schema(description = "資料來源型別，參見 AjDataSourceTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "mysql")
    private String type;

    @Schema(description = "連線表單的欄位", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<Field> fields;

    @Schema(description = "連線表單的欄位")
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Field {

        @Schema(description = "在連線配置 JSON 裡的鍵", requiredMode = Schema.RequiredMode.REQUIRED, example = "jdbcUrl")
        private String name;

        @Schema(description = "顯示名", requiredMode = Schema.RequiredMode.REQUIRED, example = "連線串")
        private String label;

        @Schema(description = "是否必填", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        private Boolean required;

        @Schema(description = "輸入提示")
        private String placeholder;

        @Schema(description = "輸入框型別：text、password、textarea", requiredMode = Schema.RequiredMode.REQUIRED, example = "text")
        private String inputType;

        @Schema(description = "預設值")
        private String defaultValue;

    }

}
