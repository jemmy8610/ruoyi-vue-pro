package cn.iocoder.yudao.module.member.controller.admin.signin.vo.config;

import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * 簽到規則 Base VO，提供給新增、修改、詳細的子 VO 使用
 * 如果子 VO 存在差異的欄位，請不要新增到這裡，影響 Swagger 文件生成
 */
@Data
public class MemberSignInConfigBaseVO {

    @Schema(description = "簽到第 x 天", requiredMode = Schema.RequiredMode.REQUIRED, example = "7")
    @NotNull(message = "簽到天數不能為空")
    private Integer day;

    @Schema(description = "獎勵積分", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "獎勵積分不能為空")
    @PositiveOrZero(message = "獎勵積分不能小於 0")
    private Integer point;

    @Schema(description = "獎勵經驗", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "獎勵經驗不能為空")
    @PositiveOrZero(message = "獎勵經驗不能小於 0")
    private Integer experience;

    @Schema(description = "狀態", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "狀態不能為空")
    @InEnum(CommonStatusEnum.class)
    private Integer status;

    @AssertTrue(message = "簽到獎勵積分和經驗不能同時為空")
    @JsonIgnore
    public boolean isConfigAward() {
        return ObjUtil.notEqual(point, 0) || ObjUtil.notEqual(experience, 0);
    }
}
