package cn.iocoder.yudao.module.report.controller.admin.goview.vo.project;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - GoView 專案 Response VO")
@Data
public class GoViewProjectRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "18993")
    private Long id;

    @Schema(description = "專案名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "王五")
    private String name;

    @Schema(description = "釋出狀態", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer status;

    @Schema(description = "報表內容") // JSON 格式
    private String content;

    @Schema(description = "預覽圖片 URL", example = "https://www.iocoder.cn")
    private String picUrl;

    @Schema(description = "專案備註", example = "你猜")
    private String remark;

    @Schema(description = "建立人編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private String creator;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
