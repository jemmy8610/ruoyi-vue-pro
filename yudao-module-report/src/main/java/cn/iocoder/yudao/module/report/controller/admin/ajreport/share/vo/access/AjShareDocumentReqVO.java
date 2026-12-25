package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.excel.AjExcelExportTypeEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "匿名訪問 - AJ 資料報表預覽、匯出、列印 Request VO：只接受查詢引數和匯出型別，報表、資料範圍以庫裡儲存的為準")
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class AjShareDocumentReqVO {

    @Schema(description = "查詢引數 JSON 字串，可為空", example = "{\"sales\":{\"region\":\"華東\"}}")
    @Size(max = 8192, message = "查詢引數長度不能超過 8192")
    private String setParam;

    @Schema(description = "匯出的檔案格式，僅匯出使用：Excel 報表必填，可以是 excel、pdf、word；Word、PDF 報表只匯出本格式，可不傳",
            example = "excel")
    @InEnum(value = AjExcelExportTypeEnum.class, message = "匯出型別必須是 {value}")
    private String exportType;

}
