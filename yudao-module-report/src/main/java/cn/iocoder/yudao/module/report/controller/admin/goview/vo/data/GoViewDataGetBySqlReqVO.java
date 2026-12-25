package cn.iocoder.yudao.module.report.controller.admin.goview.vo.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;

@Schema(description = "管理後台 - GoView 使用 SQL 查詢資料 Request VO")
@Data
public class GoViewDataGetBySqlReqVO {

    @Schema(description = "SQL 語句", requiredMode = Schema.RequiredMode.REQUIRED, example = "SELECT * FROM user")
    @NotBlank(message = "SQL 語句不能為空")
    private String sql;

}
