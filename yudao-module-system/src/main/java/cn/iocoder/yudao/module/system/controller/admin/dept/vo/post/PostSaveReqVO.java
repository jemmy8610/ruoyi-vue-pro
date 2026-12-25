package cn.iocoder.yudao.module.system.controller.admin.dept.vo.post;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "管理後台 - 崗位建立/修改 Request VO")
@Data
public class PostSaveReqVO {

    @Schema(description = "崗位編號", example = "1024")
    private Long id;

    @Schema(description = "崗位名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "小土豆")
    @NotBlank(message = "崗位名稱不能為空")
    @Size(max = 50, message = "崗位名稱長度不能超過 50 個字元")
    private String name;

    @Schema(description = "崗位編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao")
    @NotBlank(message = "崗位編碼不能為空")
    @Size(max = 64, message = "崗位編碼長度不能超過64個字元")
    private String code;

    @Schema(description = "顯示順序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "顯示順序不能為空")
    private Integer sort;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @InEnum(CommonStatusEnum.class)
    private Integer status;

    @Schema(description = "備註", example = "快樂的備註")
    private String remark;

}