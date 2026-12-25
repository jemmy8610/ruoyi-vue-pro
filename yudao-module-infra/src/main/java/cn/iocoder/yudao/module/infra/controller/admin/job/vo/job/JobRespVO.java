package cn.iocoder.yudao.module.infra.controller.admin.job.vo.job;

import cn.iocoder.yudao.framework.excel.core.annotations.DictFormat;
import cn.iocoder.yudao.framework.excel.core.convert.DictConvert;
import cn.iocoder.yudao.module.infra.enums.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 排程任務 Response VO")
@Data
@ExcelIgnoreUnannotated
public class JobRespVO {

    @Schema(description = "任務編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("任務編號")
    private Long id;

    @Schema(description = "任務名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "測試任務")
    @ExcelProperty("任務名稱")
    private String name;

    @Schema(description = "任務狀態", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty(value = "任務狀態", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.JOB_STATUS)
    private Integer status;

    @Schema(description = "處理器的名字", requiredMode = Schema.RequiredMode.REQUIRED, example = "sysUserSessionTimeoutJob")
    @ExcelProperty("處理器的名字")
    private String handlerName;

    @Schema(description = "處理器的引數", example = "yudao")
    @ExcelProperty("處理器的引數")
    private String handlerParam;

    @Schema(description = "CRON 表示式", requiredMode = Schema.RequiredMode.REQUIRED, example = "0/10 * * * * ? *")
    @ExcelProperty("CRON 表示式")
    private String cronExpression;

    @Schema(description = "重試次數", requiredMode = Schema.RequiredMode.REQUIRED, example = "3")
    @NotNull(message = "重試次數不能為空")
    private Integer retryCount;

    @Schema(description = "重試間隔", requiredMode = Schema.RequiredMode.REQUIRED, example = "1000")
    private Integer retryInterval;

    @Schema(description = "監控超時時間", example = "1000")
    @ExcelProperty("監控超時時間")
    private Integer monitorTimeout;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("建立時間")
    private LocalDateTime createTime;

}
