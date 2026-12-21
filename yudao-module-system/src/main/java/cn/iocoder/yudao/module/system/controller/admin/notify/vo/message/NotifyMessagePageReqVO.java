package cn.iocoder.yudao.module.system.controller.admin.notify.vo.message;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後臺 - 站內信分頁 Request VO")
@Data
public class NotifyMessagePageReqVO extends PageParam {

    @Schema(description = "使用者編號", example = "25025")
    private Long userId;

    @Schema(description = "使用者型別，參見 UserTypeEnum 列舉", example = "1")
    @InEnum(value = UserTypeEnum.class, message = "使用者型別必須是 {value}")
    private Integer userType;

    @Schema(description = "模板編碼", example = "test_01")
    private String templateCode;

    @Schema(description = "模版型別，對應 system_notify_template_type 字典", example = "2")
    private Integer templateType;

    @Schema(description = "建立時間")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
