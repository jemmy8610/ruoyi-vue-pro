package cn.iocoder.yudao.module.system.controller.admin.dict.vo.data;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "管理後台 - 字典資料建立/修改 Request VO")
@Data
public class DictDataSaveReqVO {

    @Schema(description = "字典資料編號", example = "1024")
    private Long id;

    @Schema(description = "顯示順序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "顯示順序不能為空")
    private Integer sort;

    @Schema(description = "字典標籤", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道")
    @NotBlank(message = "字典標籤不能為空")
    @Size(max = 100, message = "字典標籤長度不能超過100個字元")
    private String label;

    @Schema(description = "字典值", requiredMode = Schema.RequiredMode.REQUIRED, example = "iocoder")
    @NotBlank(message = "字典鍵值不能為空")
    @Size(max = 100, message = "字典鍵值長度不能超過100個字元")
    private String value;

    @Schema(description = "字典型別", requiredMode = Schema.RequiredMode.REQUIRED, example = "sys_common_sex")
    @NotBlank(message = "字典型別不能為空")
    @Size(max = 100, message = "字典型別長度不能超過100個字元")
    private String dictType;

    @Schema(description = "狀態,見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "修改狀態必須是 {value}")
    private Integer status;

    @Schema(description = "顏色型別,default、primary、success、info、warning、danger", example = "default")
    private String colorType;

    @Schema(description = "css 樣式", example = "btn-visible")
    private String cssClass;

    @Schema(description = "備註", example = "我是一個角色")
    private String remark;

}
