package cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - AJ 列印範本取數 Request VO")
@Data
public class AjPrintDataReqVO {

    @Schema(description = "範本編號：按庫裡儲存的範本關聯的資料集取數", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "範本編號不能為空")
    private Long id;

    @Schema(description = "範本版本號：取自開啟預覽、設計器時的詳情（或設計器儲存後返回的）；與庫裡的不一致時拒絕，提示重新開啟",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "範本版本號不能為空")
    private Integer version;

    @Schema(description = "資料集查詢引數 JSON，形如 {\"資料集編碼\":{\"引數名\":\"值\"}}，同 Word、PDF 預覽；"
            + "只取範本關聯的資料集、且資料集宣告過的引數，其餘忽略", example = "{\"order_list\":{\"orderNo\":\"SO001\"}}")
    @Size(max = 8192, message = "查詢引數長度不能超過 8192")
    private String setParam;

}
