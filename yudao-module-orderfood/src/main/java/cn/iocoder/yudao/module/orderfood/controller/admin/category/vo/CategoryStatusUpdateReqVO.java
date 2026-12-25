package cn.iocoder.yudao.module.orderfood.controller.admin.category.vo;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "管理後台 - 商品分類開啟狀態修改 Request VO")
@Data
public class CategoryStatusUpdateReqVO {

    @Schema(description = "分類編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "分類編號不能為空")
    private Long id;

    @Schema(description = "開啟狀態（0 開啟 1 關閉）", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "開啟狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "開啟狀態必須是 {value}")
    private Integer status;

}
