package cn.iocoder.yudao.module.system.controller.admin.mail.vo.template;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後台 - 郵件範本分頁 Request VO")
@Data
public class MailTemplatePageReqVO extends PageParam {

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

    @Schema(description = "標識，模糊匹配", example = "code_1024")
    private String code;

    @Schema(description = "名稱，模糊匹配", example = "芋頭")
    private String name;

    @Schema(description = "帳號編號", example = "2048")
    private Long accountId;

    @Schema(description = "建立時間")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
