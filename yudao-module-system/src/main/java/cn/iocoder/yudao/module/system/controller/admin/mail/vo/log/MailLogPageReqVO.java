package cn.iocoder.yudao.module.system.controller.admin.mail.vo.log;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.mail.MailSendStatusEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後臺 - 郵箱日誌分頁 Request VO")
@Data
public class MailLogPageReqVO extends PageParam {

    @Schema(description = "使用者編號", example = "30883")
    private Long userId;

    @Schema(description = "使用者型別，參見 UserTypeEnum 列舉", example = "2")
    @InEnum(value = UserTypeEnum.class, message = "使用者型別必須是 {value}")
    private Integer userType;

    @Schema(description = "接收郵箱地址，模糊匹配", example = "76854@qq.com")
    private String toMail;

    @Schema(description = "郵箱帳號編號", example = "18107")
    private Long accountId;

    @Schema(description = "模板編號", example = "5678")
    private Long templateId;

    @Schema(description = "傳送狀態，參見 MailSendStatusEnum 列舉", example = "10")
    @InEnum(value = MailSendStatusEnum.class, message = "傳送狀態必須是 {value}")
    private Integer sendStatus;

    @Schema(description = "傳送時間")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] sendTime;

}
