package cn.iocoder.yudao.module.infra.controller.admin.job.vo.job;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - 排程任務分頁 Request VO")
@Data
public class JobPageReqVO extends PageParam {

    @Schema(description = "任務名稱，模糊匹配", example = "測試任務")
    private String name;

    @Schema(description = "任務狀態，參見 JobStatusEnum 列舉", example = "1")
    private Integer status;

    @Schema(description = "處理器的名字，模糊匹配", example = "sysUserSessionTimeoutJob")
    private String handlerName;

}
