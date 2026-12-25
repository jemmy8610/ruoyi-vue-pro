package cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - AJ 大屏設計內容 Response VO：讀設計、預覽、匿名分享共用")
@Data
public class AjDashboardDesignRespVO {

    @Schema(description = "報表編號：報表存在時返回（還沒儲存過設計時也有），報表不存在時為空；儲存設計時帶回", example = "1024")
    private Long reportId;

    @Schema(description = "報表編碼", example = "sales_screen")
    private String reportCode;

    @Schema(description = "報表版本號：報表存在時返回（還沒儲存過設計時為 0）；儲存設計時帶回", example = "0")
    private Integer version;

    @Schema(description = "設計內容：原樣返回儲存設計請求裡的 content（{dashboard, widgets} JSON 串）；還沒儲存過設計時為空")
    private String content;

}
