package cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Set;

@Schema(description = "管理後台 - AJ 資料集按編碼查詢（最少披露）Response VO")
@Data
public class AjDataSetCodeRespVO {

    @Schema(description = "資料集編碼", example = "order_list")
    private String code;
    @Schema(description = "資料集名稱", example = "訂單列表")
    private String name;
    @Schema(description = "資料集描述")
    private String description;
    @Schema(description = "資料集型別，參見 AjDataSetTypeEnum 列舉", example = "sql")
    private String type;
    @Schema(description = "樣例欄位：結果樣例第一行的欄位名集合")
    private Set<String> sampleFields;
    @Schema(description = "查詢引數，不含驗證指令碼")
    private List<Param> dataSetParams;

    @Schema(description = "管理後台 - AJ 資料集查詢引數（最少披露）")
    @Data
    public static class Param {

        @Schema(description = "引數名")
        private String name;

        @Schema(description = "引數描述")
        private String description;

        @Schema(description = "引數型別")
        private String type;

        @Schema(description = "示例值")
        private String sampleValue;

        @Schema(description = "是否必填")
        private Boolean required;

    }

}
