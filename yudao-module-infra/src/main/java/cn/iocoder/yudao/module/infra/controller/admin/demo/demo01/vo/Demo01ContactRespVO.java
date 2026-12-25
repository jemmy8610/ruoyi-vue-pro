package cn.iocoder.yudao.module.infra.controller.admin.demo.demo01.vo;

import cn.iocoder.yudao.framework.excel.core.annotations.DictFormat;
import cn.iocoder.yudao.framework.excel.core.convert.DictConvert;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 示例聯絡人 Response VO")
@Data
@ExcelIgnoreUnannotated
public class Demo01ContactRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "21555")
    @ExcelProperty("編號")
    private Long id;

    @Schema(description = "名字", requiredMode = Schema.RequiredMode.REQUIRED, example = "張三")
    @ExcelProperty("名字")
    private String name;

    @Schema(description = "性別", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty(value = "性別", converter = DictConvert.class)
    @DictFormat("system_user_sex") // TODO 程式碼最佳化：建議設定到對應的 DictTypeConstants 列舉類中
    private Integer sex;

    @Schema(description = "出生年", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("出生年")
    private LocalDateTime birthday;

    @Schema(description = "簡介", requiredMode = Schema.RequiredMode.REQUIRED, example = "你說的對")
    @ExcelProperty("簡介")
    private String description;

    @Schema(description = "頭像")
    @ExcelProperty("頭像")
    private String avatar;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("建立時間")
    private LocalDateTime createTime;

}
