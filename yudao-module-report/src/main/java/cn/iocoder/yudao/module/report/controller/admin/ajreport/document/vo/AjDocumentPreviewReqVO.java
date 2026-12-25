package cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.excel.AjExcelExportTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - AJ 資料報表預覽、匯出、列印 Request VO")
@Data
public class AjDocumentPreviewReqVO {

    @Schema(description = "報表編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "excel_demo")
    @NotBlank(message = "報表編碼不能為空")
    @Size(max = 50, message = "報表編碼長度不能超過 50")
    private String reportCode;

    @Schema(description = "資料集查詢引數 JSON，形如 {\"資料集編碼\":{\"引數名\":\"值\"}}", example = "{\"set_a\":{\"year\":\"2024\"}}")
    @Size(max = 8192, message = "查詢引數長度不能超過 8192") // 預覽、匯出時訪問者可以改引數值，比儲存時的 1024 寬
    private String setParam;

    @Schema(description = "匯出的檔案格式，僅匯出使用：Excel 報表必填，可以是 excel、pdf、word；Word、PDF 報表只匯出本格式，可不傳",
            example = "excel")
    @InEnum(value = AjExcelExportTypeEnum.class, message = "匯出型別必須是 {value}")
    private String exportType;

}
