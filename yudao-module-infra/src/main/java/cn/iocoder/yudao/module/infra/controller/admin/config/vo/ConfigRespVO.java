package cn.iocoder.yudao.module.infra.controller.admin.config.vo;

import cn.iocoder.yudao.framework.excel.core.annotations.DictFormat;
import cn.iocoder.yudao.framework.excel.core.convert.DictConvert;
import cn.iocoder.yudao.module.infra.enums.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 參數設定資訊 Response VO")
@Data
@ExcelIgnoreUnannotated
public class ConfigRespVO {

    @Schema(description = "參數設定序號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("參數設定序號")
    private Long id;

    @Schema(description = "引數分類", requiredMode = Schema.RequiredMode.REQUIRED, example = "biz")
    @ExcelProperty("引數分類")
    private String category;

    @Schema(description = "引數名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "資料庫名")
    @ExcelProperty("引數名稱")
    private String name;

    @Schema(description = "參數鍵名", requiredMode = Schema.RequiredMode.REQUIRED, example = "yunai.db.username")
    @ExcelProperty("參數鍵名")
    private String key;

    @Schema(description = "參數鍵值", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("參數鍵值")
    private String value;

    @Schema(description = "引數型別，參見 SysConfigTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty(value = "引數型別", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.CONFIG_TYPE)
    private Integer type;

    @Schema(description = "是否可見", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @ExcelProperty(value = "是否可見", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.BOOLEAN_STRING)
    private Boolean visible;

    @Schema(description = "備註", example = "備註一下很帥氣！")
    @ExcelProperty("備註")
    private String remark;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED, example = "時間戳格式")
    @ExcelProperty("建立時間")
    private LocalDateTime createTime;

}
