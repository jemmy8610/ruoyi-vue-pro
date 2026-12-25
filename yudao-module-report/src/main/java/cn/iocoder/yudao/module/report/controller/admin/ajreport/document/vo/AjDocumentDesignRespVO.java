package cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後台 - AJ 資料報表設計詳情、預覽 Response VO：Excel、Word、PDF 共用")
@Data
public class AjDocumentDesignRespVO {

    @Schema(description = "編號", example = "1024")
    private Long id;

    @Schema(description = "報表編號；還沒儲存過內容時也返回，儲存設計時帶回", example = "1024")
    private Long reportId;

    @Schema(description = "報表名稱", example = "銷售報表")
    private String reportName;

    @Schema(description = "報表編碼", example = "excel_demo")
    private String reportCode;

    @Schema(description = "報表型別，參見 AjReportTypeEnum 列舉：頁面按它判斷是不是本設計器、檢視器的報表", example = "excel")
    private String reportType;

    @Schema(description = "資料集編碼", example = "[\"set_a\", \"set_b\"]")
    private List<String> setCodes;

    @Schema(description = "資料集查詢引數 JSON；預覽時是本次實際使用的引數")
    private String setParam;

    @Schema(description = "設計內容：報表型別對應的 Univer 快照的 JSON 串；設計詳情原樣返回儲存的內容，預覽返回填好資料的快照")
    private String content;

    @Schema(description = "版本號，儲存設計時帶回", example = "0")
    private Integer version;

    @Schema(description = "建立時間")
    private LocalDateTime createTime;

    @Schema(description = "更新時間")
    private LocalDateTime updateTime;

}
