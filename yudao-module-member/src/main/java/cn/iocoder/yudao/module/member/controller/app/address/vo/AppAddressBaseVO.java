package cn.iocoder.yudao.module.member.controller.app.address.vo;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

// TODO 芋艿：example 缺失
/**
* 使用者收件地址 Base VO，提供給新增、修改、詳細的子 VO 使用
* 如果子 VO 存在差異的欄位，請不要新增到這裡，影響 Swagger 文件生成
*/
@Data
public class AppAddressBaseVO {

    @Schema(description = "收件人名稱", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "收件人名稱不能為空")
    private String name;

    @Schema(description = "手機號碼", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "手機號碼不能為空")
    private String mobile;

    @Schema(description = "地區編號", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "地區編號不能為空")
    private Long areaId;

    @Schema(description = "收件詳細地址", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "收件詳細地址不能為空")
    private String detailAddress;

    @Schema(description = "是否預設地址", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "是否預設地址不能為空")
    private Boolean defaultStatus;

}
