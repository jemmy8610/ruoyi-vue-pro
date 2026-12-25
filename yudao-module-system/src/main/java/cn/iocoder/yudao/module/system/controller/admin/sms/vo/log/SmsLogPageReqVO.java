package cn.iocoder.yudao.module.system.controller.admin.sms.vo.log;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.sms.SmsReceiveStatusEnum;
import cn.iocoder.yudao.module.system.enums.sms.SmsSendStatusEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後台 - 簡訊日誌分頁 Request VO")
@Data
public class SmsLogPageReqVO extends PageParam {

    @Schema(description = "簡訊渠道編號", example = "10")
    private Long channelId;

    @Schema(description = "範本編號", example = "20")
    private Long templateId;

    @Schema(description = "手機號碼", example = "15601691300")
    private String mobile;

    @Schema(description = "傳送狀態，參見 SmsSendStatusEnum 列舉類", example = "10")
    @InEnum(value = SmsSendStatusEnum.class, message = "傳送狀態必須是 {value}")
    private Integer sendStatus;

    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    @Schema(description = "傳送時間")
    private LocalDateTime[] sendTime;

    @Schema(description = "接收狀態，參見 SmsReceiveStatusEnum 列舉類", example = "0")
    @InEnum(value = SmsReceiveStatusEnum.class, message = "接收狀態必須是 {value}")
    private Integer receiveStatus;

    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    @Schema(description = "接收時間")
    private LocalDateTime[] receiveTime;

}
