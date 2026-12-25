package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "匿名訪問 - AJ 資料報表詳情、預覽 Response VO：只含可以公開的欄位，不含編號、版本號、審計欄位；各型別給哪些欄位見欄位說明")
@Data
public class AjShareDocumentRespVO {

    @Schema(description = "報表名稱", example = "銷售報表")
    private String reportName;

    @Schema(description = "報表型別，參見 AjReportTypeEnum 列舉", example = "excel")
    private String reportType;

    @Schema(description = "報表編碼，僅 Excel 報表返回", example = "excel_demo")
    private String reportCode;

    @Schema(description = "資料集編碼，僅 Excel 報表返回", example = "[\"set_a\", \"set_b\"]")
    private List<String> setCodes;

    @Schema(description = "資料集查詢引數 JSON，僅 Excel 報表返回；預覽時是本次實際使用的引數")
    private String setParam;

    @Schema(description = "Excel 報表：Univer 工作簿快照的 JSON 串，詳情是範本，預覽是展開資料集之後可直接渲染的快照；"
            + "Word 報表：僅預覽返回，填好資料的 Univer 文件快照；PDF 報表：僅預覽返回，按渲染白名單組裝的公開快照")
    private String content;

}
