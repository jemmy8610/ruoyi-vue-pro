package cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - AJ 資料集匯入 Response VO")
@Data
public class AjDataSetImportRespVO {

    @Schema(description = "新建的資料集編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "[\"order_list\"]")
    private List<String> createCodes;

    @Schema(description = "已存在、跳過的資料集編碼（同 AJ-Report，不覆蓋）", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "[\"order_detail\"]")
    private List<String> existCodes;

}
