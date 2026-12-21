package cn.iocoder.yudao.module.system.controller.admin.permission.vo.permission;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.util.Collections;
import java.util.Set;

@Schema(description = "管理後臺 - 賦予使用者角色 Request VO")
@Data
public class PermissionAssignUserRoleReqVO {

    @Schema(description = "使用者編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "使用者編號不能為空")
    private Long userId;

    @Schema(description = "角色編號列表", example = "1,3,5")
    private Set<Long> roleIds = Collections.emptySet(); // 兜底

}
