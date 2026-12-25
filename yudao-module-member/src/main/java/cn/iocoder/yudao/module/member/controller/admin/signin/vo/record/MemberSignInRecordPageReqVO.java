package cn.iocoder.yudao.module.member.controller.admin.signin.vo.record;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後台 - 簽到記錄分頁 Request VO")
@Data
public class MemberSignInRecordPageReqVO extends PageParam {

    @Schema(description = "簽到使用者", example = "土豆")
    private String nickname;

    @Schema(description = "第幾天簽到", example = "10")
    private Integer day;

    @Schema(description = "使用者編號", example = "123")
    private Long userId;

    @Schema(description = "簽到時間")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
