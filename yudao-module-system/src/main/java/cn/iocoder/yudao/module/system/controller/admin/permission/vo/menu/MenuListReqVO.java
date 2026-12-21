package cn.iocoder.yudao.module.system.controller.admin.permission.vo.menu;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後臺 - 選單列表 Request VO")
@Data
public class MenuListReqVO {

    @Schema(description = "選單名稱，模糊匹配", example = "芋道")
    private String name;

    @Schema(description = "展示狀態，參見 CommonStatusEnum 列舉類", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "展示狀態必須是 {value}")
    private Integer status;

}
