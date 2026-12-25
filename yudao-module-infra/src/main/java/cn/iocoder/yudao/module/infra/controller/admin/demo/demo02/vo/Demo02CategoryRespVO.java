package cn.iocoder.yudao.module.infra.controller.admin.demo.demo02.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 示例分類 Response VO")
@Data
@ExcelIgnoreUnannotated
public class Demo02CategoryRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "10304")
    @ExcelProperty("編號")
    private Long id;

    @Schema(description = "名字", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋艿")
    @ExcelProperty("名字")
    private String name;

    @Schema(description = "父級編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "6080")
    @ExcelProperty("父級編號")
    private Long parentId;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("建立時間")
    private LocalDateTime createTime;

}
