package cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - AJ 資料報表匯入檔案 Response VO")
@Data
public class AjDocumentImportRespVO {

    @Schema(description = "轉換出的設計內容：目標報表型別對應的 Univer 快照的 JSON 串，未儲存", requiredMode = Schema.RequiredMode.REQUIRED)
    private String content;

    @Schema(description = "檔名，僅 PDF 返回", example = "invoice.pdf")
    private String fileName;

    @Schema(description = "頁數，僅 PDF 返回", example = "2")
    private Integer pageCount;

    @Schema(description = "不保留、降級、去掉的內容；沒有時為空陣列", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<Warning> warnings;

    @Schema(description = "匯入時不保留、降級、去掉的內容")
    @Data
    public static class Warning {

        @Schema(description = "型別，Word 同 yudao-univer 的 IDocImportWarning.code", requiredMode = Schema.RequiredMode.REQUIRED,
                example = "UNSUPPORTED_SHAPE")
        private String code;

        @Schema(description = "說明", requiredMode = Schema.RequiredMode.REQUIRED, example = "檢測到 2 處向量形狀 (Shape)，匯入不保留該元素")
        private String message;

        @Schema(description = "個數", example = "2")
        private Integer count;

    }

}
