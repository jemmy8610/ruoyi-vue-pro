package cn.iocoder.yudao.module.member.controller.app.point.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "使用者 App - 使用者積分記錄分頁 Request VO")
@Data
public class AppMemberPointRecordPageReqVO extends PageParam {

    @Schema(description = "是否增加積分", example = "true")
    private Boolean addStatus; // true - 增加；false - 減少；null - 不篩選

    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    @Schema(description = "建立時間")
    private LocalDateTime[] createTime;

}
