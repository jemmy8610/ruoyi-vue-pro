package cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後台 - 商品規格 Response VO")
@Data
public class SpecRuleRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "規格名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "手搖飲品規格")
    private String ruleName;

    @Schema(description = "規格值列表", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<SpecItemVO> ruleValue;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
