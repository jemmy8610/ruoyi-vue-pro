package cn.iocoder.yudao.module.system.controller.admin.user.vo.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "管理後台 - 使用者精簡資訊 Response VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserSimpleRespVO {

    @Schema(description = "使用者編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "使用者暱稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道")
    private String nickname;

    @Schema(description = "頭像")
    private String avatar;
    @Schema(description = "使用者性別，參見 SexEnum 列舉類", example = "1")
    private Integer sex;

    @Schema(description = "部門ID", example = "我是一個使用者")
    private Long deptId;
    @Schema(description = "部門名稱", example = "IT 部")
    private String deptName;

}
