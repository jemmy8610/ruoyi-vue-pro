package cn.iocoder.yudao.module.member.controller.admin.point.vo.recrod;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後台 - 使用者積分記錄分頁 Request VO")
@Data
public class MemberPointRecordPageReqVO extends PageParam {

    @Schema(description = "使用者暱稱", example = "張三")
    private String nickname;

    @Schema(description = "使用者編號", example = "123")
    private Long userId;

    @Schema(description = "業務型別", example = "1")
    private Integer bizType;

    @Schema(description = "積分標題", example = "呵呵")
    private String title;

    @Schema(description = "建立時間")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
