package cn.iocoder.yudao.module.system.controller.admin.tenant.vo.tenant;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後臺 - 租戶分頁 Request VO")
@Data
public class TenantPageReqVO extends PageParam {

    @Schema(description = "租戶名", example = "芋道")
    private String name;

    @Schema(description = "聯絡人", example = "芋艿")
    private String contactName;

    @Schema(description = "聯絡手機", example = "15601691300")
    private String contactMobile;

    @Schema(description = "租戶狀態，參見 CommonStatusEnum 列舉", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "租戶狀態必須是 {value}")
    private Integer status;

    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    @Schema(description = "建立時間")
    private LocalDateTime[] createTime;

}
