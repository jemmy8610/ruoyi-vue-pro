package cn.iocoder.yudao.module.member.controller.admin.config.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - 會員設定 Response VO")
@Data
public class MemberConfigRespVO extends MemberConfigBaseVO {

    @Schema(description = "自增主鍵", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

}
