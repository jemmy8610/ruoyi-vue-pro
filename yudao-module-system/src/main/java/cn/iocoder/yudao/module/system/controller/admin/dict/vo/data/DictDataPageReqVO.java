package cn.iocoder.yudao.module.system.controller.admin.dict.vo.data;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.Size;

@Schema(description = "管理後台 - 字典型別分頁列表 Request VO")
@Data
public class DictDataPageReqVO extends PageParam {

    @Schema(description = "字典標籤", example = "芋道")
    @Size(max = 100, message = "字典標籤長度不能超過100個字元")
    private String label;

    @Schema(description = "字典型別，模糊匹配", example = "sys_common_sex")
    @Size(max = 100, message = "字典型別型別長度不能超過100個字元")
    private String dictType;

    @Schema(description = "展示狀態，參見 CommonStatusEnum 列舉類", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "修改狀態必須是 {value}")
    private Integer status;

}
