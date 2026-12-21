package cn.iocoder.yudao.module.system.controller.admin.permission.vo.role;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後臺 - 角色分頁 Request VO")
@Data
public class RolePageReqVO extends PageParam {

    @Schema(description = "角色名稱，模糊匹配", example = "芋道")
    private String name;

    @Schema(description = "角色標識，模糊匹配", example = "yudao")
    private String code;

    @Schema(description = "展示狀態，參見 CommonStatusEnum 列舉類", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "展示狀態必須是 {value}")
    private Integer status;

    @Schema(description = "建立時間", example = "[2022-07-01 00:00:00,2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
