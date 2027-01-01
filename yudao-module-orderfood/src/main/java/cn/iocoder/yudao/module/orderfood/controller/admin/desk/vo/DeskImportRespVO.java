package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Schema(description = "管理後台 - 桌號匯入結果 Response VO")
@Data
@Builder
public class DeskImportRespVO {

    @Schema(description = "新增成功的桌號列表")
    private List<String> createNumbers;

    @Schema(description = "匯入失敗的桌號與原因，key 為列號或桌號，value 為失敗原因")
    private Map<String, String> failureReasons;

}
