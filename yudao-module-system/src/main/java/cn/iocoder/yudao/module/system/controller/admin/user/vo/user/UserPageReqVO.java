package cn.iocoder.yudao.module.system.controller.admin.user.vo.user;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後臺 - 使用者分頁 Request VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserPageReqVO extends PageParam {

    @Schema(description = "使用者帳號，模糊匹配", example = "yudao")
    private String username;

    @Schema(description = "使用者暱稱，模糊匹配", example = "芋艿")
    private String nickname;

    @Schema(description = "手機號碼，模糊匹配", example = "yudao")
    private String mobile;

    @Schema(description = "展示狀態，參見 CommonStatusEnum 列舉類", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "展示狀態必須是 {value}")
    private Integer status;

    @Schema(description = "建立時間", example = "[2022-07-01 00:00:00, 2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "部門編號，同時篩選子部門", example = "1024")
    private Long deptId;

    @Schema(description = "角色編號", example = "1024")
    private Long roleId;

}
