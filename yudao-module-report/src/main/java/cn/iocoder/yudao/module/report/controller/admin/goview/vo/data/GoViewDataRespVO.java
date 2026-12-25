package cn.iocoder.yudao.module.report.controller.admin.goview.vo.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Schema(description = "管理後台 - GoView 資料 Response VO")
@Data
public class GoViewDataRespVO {

    @Schema(description = "資料維度", requiredMode = Schema.RequiredMode.REQUIRED, example = "['product', 'data1', 'data2']")
    private List<String> dimensions;

    @Schema(description = "資料明細列表", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<Map<String, Object>> source;

}
