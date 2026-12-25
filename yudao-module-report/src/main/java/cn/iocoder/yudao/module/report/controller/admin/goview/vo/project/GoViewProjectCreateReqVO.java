package cn.iocoder.yudao.module.report.controller.admin.goview.vo.project;

import lombok.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

@Schema(description = "管理後台 - GoView 專案建立 Request VO")
@Data
public class GoViewProjectCreateReqVO {

    @Schema(description = "專案名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "王五")
    @NotEmpty(message = "專案名稱不能為空")
    private String name;

}
