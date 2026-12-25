package cn.iocoder.yudao.module.member.controller.admin.address.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.time.LocalDateTime;
import java.util.*;
import jakarta.validation.constraints.*;

/**
 * 使用者收件地址 Base VO，提供給新增、修改、詳細的子 VO 使用
 * 如果子 VO 存在差異的欄位，請不要新增到這裡，影響 Swagger 文件生成
 */
@Data
public class AddressBaseVO {

    @Schema(description = "收件人名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "張三")
    @NotNull(message = "收件人名稱不能為空")
    private String name;

    @Schema(description = "手機號碼", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "手機號碼不能為空")
    private String mobile;

    @Schema(description = "地區編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "15716")
    @NotNull(message = "地區編碼不能為空")
    private Long areaId;

    @Schema(description = "收件詳細地址", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "收件詳細地址不能為空")
    private String detailAddress;

    @Schema(description = "是否預設", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "是否預設不能為空")
    private Boolean defaultStatus;

}
