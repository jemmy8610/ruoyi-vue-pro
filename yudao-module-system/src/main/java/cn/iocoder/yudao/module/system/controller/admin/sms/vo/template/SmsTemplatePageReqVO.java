package cn.iocoder.yudao.module.system.controller.admin.sms.vo.template;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.sms.SmsTemplateTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後臺 - 簡訊模板分頁 Request VO")
@Data
public class SmsTemplatePageReqVO extends PageParam {

    @Schema(description = "簡訊型別，參見 SmsTemplateTypeEnum 列舉類", example = "1")
    @InEnum(value = SmsTemplateTypeEnum.class, message = "簡訊型別必須是 {value}")
    private Integer type;

    @Schema(description = "開啟狀態，參見 CommonStatusEnum 列舉類", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "開啟狀態必須是 {value}")
    private Integer status;

    @Schema(description = "模板編碼，模糊匹配", example = "test_01")
    private String code;

    @Schema(description = "模板內容，模糊匹配", example = "你好，{name}。你長的太{like}啦！")
    private String content;

    @Schema(description = "簡訊 API 的模板編號，模糊匹配", example = "4383920")
    private String apiTemplateId;

    @Schema(description = "簡訊渠道編號", example = "10")
    private Long channelId;

    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    @Schema(description = "建立時間")
    private LocalDateTime[] createTime;

}
