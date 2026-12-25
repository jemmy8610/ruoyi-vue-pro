package cn.iocoder.yudao.module.report.controller.admin.goview.vo.project;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import jakarta.validation.constraints.*;

@Schema(description = "管理後台 - GoView 專案更新 Request VO")
@Data
public class GoViewProjectUpdateReqVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "18993")
    @NotNull(message = "編號不能為空")
    private Long id;

    @Schema(description = "專案名稱", example = "王五")
    private String name;

    @Schema(description = "釋出狀態", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "釋出狀態必須是 {value}")
    private Integer status;

    @Schema(description = "報表內容") // JSON 格式
    private String content;

    @Schema(description = "預覽圖片 URL", example = "https://www.iocoder.cn")
    private String picUrl;

    @Schema(description = "專案備註", example = "你猜")
    private String remark;

}
