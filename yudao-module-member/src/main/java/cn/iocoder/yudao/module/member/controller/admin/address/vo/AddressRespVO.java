package cn.iocoder.yudao.module.member.controller.admin.address.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.time.LocalDateTime;

@Schema(description = "管理後台 - 使用者收件地址 Response VO")
@Data
public class AddressRespVO extends AddressBaseVO {

    @Schema(description = "收件地址編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "7380")
    private Long id;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

    @Schema(description = "地區名稱", example = "上海上海市普陀區")
    private String areaName;

}
