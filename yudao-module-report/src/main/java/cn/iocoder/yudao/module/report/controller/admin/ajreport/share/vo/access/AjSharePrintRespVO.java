package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "匿名訪問 - AJ 列印範本 Response VO：只讀預覽用，不含資料集編碼、編號、版本號、審計欄位")
@Data
public class AjSharePrintRespVO {

    @Schema(description = "範本名稱", example = "條碼標籤")
    private String reportName;

    @Schema(description = "報表型別，固定為 print", example = "print")
    private String reportType;

    @Schema(description = "範本內容 JSON：paper 紙張、template HiPrint 範本")
    private String content;

    @Schema(description = "範本是否關聯了資料集：關聯了才需要再取數", example = "true")
    private boolean dataSetBound;

}
