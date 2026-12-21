package cn.iocoder.yudao.module.system.controller.admin.logger.vo.loginlog;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後臺 - 登入日誌分頁列表 Request VO")
@Data
public class LoginLogPageReqVO extends PageParam {

    @Schema(description = "使用者 IP，模擬匹配", example = "127.0.0.1")
    private String userIp;

    @Schema(description = "使用者帳號，模擬匹配", example = "芋道")
    private String username;

    @Schema(description = "操作狀態", example = "true")
    private Boolean status;

    @Schema(description = "登入時間", example = "[2022-07-01 00:00:00,2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
