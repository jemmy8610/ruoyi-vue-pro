package cn.iocoder.yudao.module.member.controller.admin.level.vo.record;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

/**
 * 會員等級記錄 Base VO，提供給新增、修改、詳細的子 VO 使用
 * 如果子 VO 存在差異的欄位，請不要新增到這裡，影響 Swagger 文件生成
 */
@Data
public class MemberLevelRecordBaseVO {

    @Schema(description = "使用者編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "25923")
    @NotNull(message = "使用者編號不能為空")
    private Long userId;

    @Schema(description = "等級編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "25985")
    @NotNull(message = "等級編號不能為空")
    private Long levelId;

    @Schema(description = "會員等級", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "會員等級不能為空")
    private Integer level;

    @Schema(description = "享受折扣", requiredMode = Schema.RequiredMode.REQUIRED, example = "13319")
    @NotNull(message = "享受折扣不能為空")
    private Integer discountPercent;

    @Schema(description = "升級經驗", requiredMode = Schema.RequiredMode.REQUIRED, example = "13319")
    @NotNull(message = "升級經驗不能為空")
    private Integer experience;

    @Schema(description = "會員此時的經驗", requiredMode = Schema.RequiredMode.REQUIRED, example = "13319")
    @NotNull(message = "會員此時的經驗不能為空")
    private Integer userExperience;

    @Schema(description = "備註", requiredMode = Schema.RequiredMode.REQUIRED, example = "推廣需要")
    @NotNull(message = "備註不能為空")
    private String remark;

    @Schema(description = "描述", requiredMode = Schema.RequiredMode.REQUIRED, example = "升級為金牌會員")
    @NotNull(message = "描述不能為空")
    private String description;

}
