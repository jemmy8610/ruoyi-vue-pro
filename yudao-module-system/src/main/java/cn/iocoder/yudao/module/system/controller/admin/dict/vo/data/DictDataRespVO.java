package cn.iocoder.yudao.module.system.controller.admin.dict.vo.data;

import cn.iocoder.yudao.framework.excel.core.annotations.DictFormat;
import cn.iocoder.yudao.framework.excel.core.convert.DictConvert;
import cn.iocoder.yudao.module.system.enums.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;

@Schema(description = "管理後臺 - 字典資料資訊 Response VO")
@Data
@ExcelIgnoreUnannotated
public class DictDataRespVO {

    @Schema(description = "字典資料編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("字典編碼")
    private Long id;

    @Schema(description = "顯示順序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("字典排序")
    private Integer sort;

    @Schema(description = "字典標籤", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道")
    @ExcelProperty("字典標籤")
    private String label;

    @Schema(description = "字典值", requiredMode = Schema.RequiredMode.REQUIRED, example = "iocoder")
    @ExcelProperty("字典鍵值")
    private String value;

    @Schema(description = "字典型別", requiredMode = Schema.RequiredMode.REQUIRED, example = "sys_common_sex")
    @ExcelProperty("字典型別")
    private String dictType;

    @Schema(description = "狀態,見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty(value = "狀態", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.COMMON_STATUS)
    private Integer status;

    @Schema(description = "顏色型別,default、primary、success、info、warning、danger", example = "default")
    private String colorType;

    @Schema(description = "css 樣式", example = "btn-visible")
    private String cssClass;

    @Schema(description = "備註", example = "我是一個角色")
    private String remark;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED, example = "時間戳格式")
    private LocalDateTime createTime;

}
