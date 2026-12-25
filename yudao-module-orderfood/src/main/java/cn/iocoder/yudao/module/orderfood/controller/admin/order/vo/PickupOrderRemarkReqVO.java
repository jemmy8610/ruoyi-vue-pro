package cn.iocoder.yudao.module.orderfood.controller.admin.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - 自取訂單備註修改 Request VO")
@Data
public class PickupOrderRemarkReqVO {

    @Schema(description = "訂單編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "訂單編號不能為空")
    private Long id;

    @Schema(description = "訂單備註", example = "顧客指定少冰去糖")
    @Size(max = 200, message = "訂單備註長度不能超過 200 個字元")
    private String remark;

}
