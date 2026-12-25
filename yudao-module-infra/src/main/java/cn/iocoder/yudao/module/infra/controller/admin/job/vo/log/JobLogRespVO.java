package cn.iocoder.yudao.module.infra.controller.admin.job.vo.log;

import cn.iocoder.yudao.framework.excel.core.annotations.DictFormat;
import cn.iocoder.yudao.framework.excel.core.convert.DictConvert;
import cn.iocoder.yudao.module.infra.enums.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 排程任務日誌 Response VO")
@Data
@ExcelIgnoreUnannotated
public class JobLogRespVO {

    @Schema(description = "日誌編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("日誌編號")
    private Long id;

    @Schema(description = "任務編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("任務編號")
    private Long jobId;

    @Schema(description = "處理器的名字", requiredMode = Schema.RequiredMode.REQUIRED, example = "sysUserSessionTimeoutJob")
    @ExcelProperty("處理器的名字")
    private String handlerName;

    @Schema(description = "處理器的引數", example = "yudao")
    @ExcelProperty("處理器的引數")
    private String handlerParam;

    @Schema(description = "第幾次執行", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("第幾次執行")
    private Integer executeIndex;

    @Schema(description = "開始執行時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("開始執行時間")
    private LocalDateTime beginTime;

    @Schema(description = "結束執行時間")
    @ExcelProperty("結束執行時間")
    private LocalDateTime endTime;

    @Schema(description = "執行時長", example = "123")
    @ExcelProperty("執行時長")
    private Integer duration;

    @Schema(description = "任務狀態，參見 JobLogStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty(value = "任務狀態", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.JOB_LOG_STATUS)
    private Integer status;

    @Schema(description = "結果資料", example = "執行成功")
    @ExcelProperty("結果資料")
    private String result;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("建立時間")
    private LocalDateTime createTime;

}
