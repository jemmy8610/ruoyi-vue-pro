package cn.iocoder.yudao.module.member.controller.admin.config.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

/**
 * 會員設定 Base VO，提供給新增、修改、詳細的子 VO 使用
 * 如果子 VO 存在差異的欄位，請不要新增到這裡，影響 Swagger 文件生成
 */
@Data
public class MemberConfigBaseVO {

    @Schema(description = "積分抵扣開關", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @NotNull(message = "積分抵扣開發不能為空")
    private Boolean pointTradeDeductEnable;

    @Schema(description = "積分抵扣，單位：分", requiredMode = Schema.RequiredMode.REQUIRED, example = "13506")
    @NotNull(message = "積分抵扣不能為空")
    private Integer pointTradeDeductUnitPrice;

    @Schema(description = "積分抵扣最大值", requiredMode = Schema.RequiredMode.REQUIRED, example = "32428")
    @NotNull(message = "積分抵扣最大值不能為空")
    private Integer pointTradeDeductMaxPrice;

    @Schema(description = "1 元贈送多少分", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    @NotNull(message = "1 元贈送積分不能為空")
    private Integer pointTradeGivePoint;

}
