package cn.iocoder.yudao.module.infra.controller.admin.logger.vo.apiaccesslog;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後台 - API 存取日誌分頁 Request VO")
@Data
public class ApiAccessLogPageReqVO extends PageParam {

    @Schema(description = "使用者編號", example = "666")
    private Long userId;

    @Schema(description = "使用者型別", example = "2")
    private Integer userType;

    @Schema(description = "應用名", example = "dashboard")
    private String applicationName;

    @Schema(description = "請求地址，模糊匹配", example = "/xxx/yyy")
    private String requestUrl;

    @Schema(description = "開始時間", example = "[2022-07-01 00:00:00, 2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] beginTime;

    @Schema(description = "執行時長,大於等於，單位：毫秒", example = "100")
    private Integer duration;

    @Schema(description = "結果碼", example = "0")
    private Integer resultCode;

}
