package cn.iocoder.yudao.module.member.controller.admin.level.vo.level;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.hibernate.validator.constraints.Range;
import org.hibernate.validator.constraints.URL;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 會員等級 Base VO，提供給新增、修改、詳細的子 VO 使用
 * 如果子 VO 存在差異的欄位，請不要新增到這裡，影響 Swagger 文件生成
 */
@Data
public class MemberLevelBaseVO {

    @Schema(description = "等級名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋艿")
    @NotBlank(message = "等級名稱不能為空")
    private String name;

    @Schema(description = "升級經驗", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    @NotNull(message = "升級經驗不能為空")
    @Positive(message = "升級經驗必須大於 0")
    private Integer experience;

    @Schema(description = "等級", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "等級不能為空")
    @Positive(message = "等級必須大於 0")
    private Integer level;

    @Schema(description = "享受折扣", requiredMode = Schema.RequiredMode.REQUIRED, example = "98")
    @NotNull(message = "享受折扣不能為空")
    @Range(min = 0, max = 100, message = "享受折扣的範圍為 0-100")
    private Integer discountPercent;

    @Schema(description = "等級圖示", example = "https://www.iocoder.cn/yudao.jpg")
    @URL(message = "等級圖示必須是 URL 格式")
    private String icon;

    @Schema(description = "等級背景圖", example = "https://www.iocoder.cn/yudao.jpg")
    @URL(message = "等級背景圖必須是 URL 格式")
    private String backgroundUrl;

    @Schema(description = "狀態", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "狀態不能為空")
    @InEnum(CommonStatusEnum.class)
    private Integer status;

}
