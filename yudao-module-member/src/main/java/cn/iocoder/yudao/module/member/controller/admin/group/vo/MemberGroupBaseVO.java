package cn.iocoder.yudao.module.member.controller.admin.group.vo;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

/**
 * 使用者分組 Base VO，提供給新增、修改、詳細的子 VO 使用
 * 如果子 VO 存在差異的欄位，請不要新增到這裡，影響 Swagger 文件生成
 */
@Data
public class MemberGroupBaseVO {

    @Schema(description = "名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "購物達人")
    @NotNull(message = "名稱不能為空")
    private String name;

    @Schema(description = "備註", requiredMode = Schema.RequiredMode.REQUIRED, example = "你猜")
    private String remark;

    @Schema(description = "狀態", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "狀態不能為空")
    @InEnum(CommonStatusEnum.class)
    private Integer status;

}
