package cn.iocoder.yudao.module.member.controller.app.address.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "使用者 APP - 使用者收件地址 Response VO")
@Data
public class AppAddressRespVO extends AppAddressBaseVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "地區名字", requiredMode = Schema.RequiredMode.REQUIRED, example = "上海上海市普陀區")
    private String areaName;

}
