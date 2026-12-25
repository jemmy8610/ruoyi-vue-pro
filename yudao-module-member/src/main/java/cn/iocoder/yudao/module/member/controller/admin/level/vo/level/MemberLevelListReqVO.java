package cn.iocoder.yudao.module.member.controller.admin.level.vo.level;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

@Schema(description = "管理後台 - 會員等級列表篩選 Request VO")
@Data
@ToString(callSuper = true)
public class MemberLevelListReqVO {

    @Schema(description = "等級名稱", example = "芋艿")
    private String name;

    @Schema(description = "狀態", example = "1")
    private Integer status;

}
