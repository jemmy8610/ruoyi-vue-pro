package cn.iocoder.yudao.module.infra.controller.admin.job.vo.job;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "管理後台 - 排程任務建立/修改 Request VO")
@Data
public class JobSaveReqVO {

    @Schema(description = "任務編號", example = "1024")
    private Long id;

    @Schema(description = "任務名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "測試任務")
    @NotEmpty(message = "任務名稱不能為空")
    private String name;

    @Schema(description = "處理器的名字", requiredMode = Schema.RequiredMode.REQUIRED, example = "sysUserSessionTimeoutJob")
    @NotEmpty(message = "處理器的名字不能為空")
    private String handlerName;

    @Schema(description = "處理器的引數", example = "yudao")
    private String handlerParam;

    @Schema(description = "CRON 表示式", requiredMode = Schema.RequiredMode.REQUIRED, example = "0/10 * * * * ? *")
    @NotEmpty(message = "CRON 表示式不能為空")
    private String cronExpression;

    @Schema(description = "重試次數", requiredMode = Schema.RequiredMode.REQUIRED, example = "3")
    @NotNull(message = "重試次數不能為空")
    private Integer retryCount;

    @Schema(description = "重試間隔", requiredMode = Schema.RequiredMode.REQUIRED, example = "1000")
    @NotNull(message = "重試間隔不能為空")
    private Integer retryInterval;

    @Schema(description = "監控超時時間", example = "1000")
    private Integer monitorTimeout;

}
