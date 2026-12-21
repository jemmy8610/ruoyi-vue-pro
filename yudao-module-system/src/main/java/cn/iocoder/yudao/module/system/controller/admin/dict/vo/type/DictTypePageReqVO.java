package cn.iocoder.yudao.module.system.controller.admin.dict.vo.type;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理後臺 - 字典型別分頁列表 Request VO")
@Data
public class DictTypePageReqVO extends PageParam {

    @Schema(description = "字典型別名稱，模糊匹配", example = "芋道")
    private String name;

    @Schema(description = "字典型別，模糊匹配", example = "sys_common_sex")
    @Size(max = 100, message = "字典型別型別長度不能超過100個字元")
    private String type;

    @Schema(description = "展示狀態，參見 CommonStatusEnum 列舉類", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "展示狀態必須是 {value}")
    private Integer status;

    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    @Schema(description = "建立時間")
    private LocalDateTime[] createTime;

}
