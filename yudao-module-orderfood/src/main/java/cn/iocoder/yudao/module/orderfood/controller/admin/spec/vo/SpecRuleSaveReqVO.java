package cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - 商品規格新增/修改 Request VO")
@Data
public class SpecRuleSaveReqVO {

    @Schema(description = "編號", example = "1")
    private Long id;

    @Schema(description = "規格名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "手搖飲品規格")
    @NotBlank(message = "規格名稱不能為空")
    private String ruleName;

    @Schema(description = "規格值列表", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "規格值不能為空")
    private List<SpecItemVO> ruleValue;

}
