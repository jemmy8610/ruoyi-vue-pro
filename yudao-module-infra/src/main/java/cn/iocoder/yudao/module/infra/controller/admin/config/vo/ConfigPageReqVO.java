package cn.iocoder.yudao.module.infra.controller.admin.config.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後台 - 參數設定分頁 Request VO")
@Data
public class ConfigPageReqVO extends PageParam {

    @Schema(description = "資料來源名稱，模糊匹配", example = "名稱")
    private String name;

    @Schema(description = "參數鍵名，模糊匹配", example = "yunai.db.username")
    private String key;

    @Schema(description = "引數型別，參見 SysConfigTypeEnum 列舉", example = "1")
    private Integer type;

    @Schema(description = "建立時間", example = "[2022-07-01 00:00:00,2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
