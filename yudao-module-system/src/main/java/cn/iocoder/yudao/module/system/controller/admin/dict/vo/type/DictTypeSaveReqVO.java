package cn.iocoder.yudao.module.system.controller.admin.dict.vo.type;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "管理後台 - 字典型別建立/修改 Request VO")
@Data
public class DictTypeSaveReqVO {

    @Schema(description = "字典型別編號", example = "1024")
    private Long id;

    @Schema(description = "字典名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "性別")
    @NotBlank(message = "字典名稱不能為空")
    @Size(max = 100, message = "字典型別名稱長度不能超過100個字元")
    private String name;

    @Schema(description = "字典型別", requiredMode = Schema.RequiredMode.REQUIRED, example = "sys_common_sex")
    @NotNull(message = "字典型別不能為空")
    @Size(max = 100, message = "字典型別型別長度不能超過 100 個字元")
    private String type;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉類", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

    @Schema(description = "備註", example = "快樂的備註")
    private String remark;

}
