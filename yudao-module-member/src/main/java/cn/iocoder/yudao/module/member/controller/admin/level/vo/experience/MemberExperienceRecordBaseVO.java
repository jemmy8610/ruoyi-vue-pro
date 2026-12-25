package cn.iocoder.yudao.module.member.controller.admin.level.vo.experience;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

/**
 * 會員經驗記錄 Base VO，提供給新增、修改、詳細的子 VO 使用
 * 如果子 VO 存在差異的欄位，請不要新增到這裡，影響 Swagger 文件生成
 */
@Data
public class MemberExperienceRecordBaseVO {

    @Schema(description = "使用者編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "3638")
    @NotNull(message = "使用者編號不能為空")
    private Long userId;

    @Schema(description = "業務編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "12164")
    @NotNull(message = "業務編號不能為空")
    private String bizId;

    @Schema(description = "業務型別", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "業務型別不能為空")
    private Integer bizType;

    @Schema(description = "標題", requiredMode = Schema.RequiredMode.REQUIRED, example = "增加經驗")
    @NotNull(message = "標題不能為空")
    private String title;

    @Schema(description = "經驗", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    @NotNull(message = "經驗不能為空")
    private Integer experience;

    @Schema(description = "變更後的經驗", requiredMode = Schema.RequiredMode.REQUIRED, example = "200")
    @NotNull(message = "變更後的經驗不能為空")
    private Integer totalExperience;

    @Schema(description = "描述", requiredMode = Schema.RequiredMode.REQUIRED, example = "下單增加 100 經驗")
    @NotNull(message = "描述不能為空")
    private String description;

}
