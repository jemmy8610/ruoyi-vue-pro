package cn.iocoder.yudao.module.member.controller.admin.tag.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

/**
 * 會員標籤 Base VO，提供給新增、修改、詳細的子 VO 使用
 * 如果子 VO 存在差異的欄位，請不要新增到這裡，影響 Swagger 文件生成
 */
@Data
public class MemberTagBaseVO {

    @Schema(description = "標籤名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "李四")
    @NotNull(message = "標籤名稱不能為空")
    private String name;

}
