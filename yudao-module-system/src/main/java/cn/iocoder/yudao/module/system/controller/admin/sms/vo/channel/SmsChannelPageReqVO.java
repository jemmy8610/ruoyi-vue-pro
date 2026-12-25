package cn.iocoder.yudao.module.system.controller.admin.sms.vo.channel;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後台 - 簡訊渠道分頁 Request VO")
@Data
public class SmsChannelPageReqVO extends PageParam {

    @Schema(description = "啟用狀態，參見 CommonStatusEnum 列舉", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "啟用狀態必須是 {value}")
    private Integer status;

    @Schema(description = "簡訊簽名，模糊匹配", example = "芋道原始碼")
    private String signature;

    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    @Schema(description = "建立時間")
    private LocalDateTime[] createTime;

}
