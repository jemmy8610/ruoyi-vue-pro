package cn.iocoder.yudao.module.member.controller.admin.user.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.List;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後台 - 會員使用者分頁 Request VO")
@Data
public class MemberUserPageReqVO extends PageParam {

    @Schema(description = "會員編號", example = "1024")
    private Long id;

    @Schema(description = "手機號碼", example = "15601691300")
    private String mobile;

    @Schema(description = "信箱", example = "member@iocoder.cn")
    private String email;

    @Schema(description = "使用者暱稱", example = "李四")
    private String nickname;

    @Schema(description = "狀態", example = "0")
    private Integer status;

    @Schema(description = "最後登入時間")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] loginDate;

    @Schema(description = "建立時間")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "會員標籤編號列表", example = "[1, 2]")
    private List<Long> tagIds;

    @Schema(description = "會員等級編號", example = "1")
    private Long levelId;

    @Schema(description = "使用者分組編號", example = "1")
    private Long groupId;

    // TODO 芋艿：註冊使用者型別；

    // TODO 芋艿：登入使用者型別；

}
