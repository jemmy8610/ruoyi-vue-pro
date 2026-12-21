package cn.iocoder.yudao.module.system.controller.admin.notify.vo.template;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後臺 - 站內信模版分頁 Request VO")
@Data
public class NotifyTemplatePageReqVO extends PageParam {

    @Schema(description = "模版編碼", example = "test_01")
    private String code;

    @Schema(description = "模版名稱", example = "我是名稱")
    private String name;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉類", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

    @Schema(description = "建立時間")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
