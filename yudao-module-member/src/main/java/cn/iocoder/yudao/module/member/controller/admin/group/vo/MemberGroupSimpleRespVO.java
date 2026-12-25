package cn.iocoder.yudao.module.member.controller.admin.group.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

@Schema(description = "管理後台 - 使用者分組 Response VO")
@Data
@ToString(callSuper = true)
public class MemberGroupSimpleRespVO {

    @Schema(description = "編號", example = "6103")
    private Long id;

    @Schema(description = "等級名稱", example = "芋艿")
    private String name;

}
