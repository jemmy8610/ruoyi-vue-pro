package cn.iocoder.yudao.module.member.controller.admin.level.vo.level;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

@Schema(description = "管理後台 - 會員等級 Response VO")
@Data
@ToString(callSuper = true)
public class MemberLevelSimpleRespVO {

    @Schema(description = "編號", example = "6103")
    private Long id;

    @Schema(description = "等級名稱", example = "芋艿")
    private String name;

    @Schema(description = "等級圖示", example = "https://www.iocoder.cn/yudao.jpg")
    private String icon;

}
