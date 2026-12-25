package cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

@Schema(description = "管理後台 - AJ 大屏圖表取數 Request VO，對應 AJ-Report 的 ChartDto")
@Data
public class AjDashboardGetDataReqVO implements Serializable {

    @Schema(description = "報表編碼：登入取數必填，用來驗證可見範圍和資料集歸屬；匿名分享由分享記錄確定報表，忽略它", example = "sales_screen")
    private String reportCode;

    @Schema(description = "圖表型別；前端按它整形資料。普通取數（get-data）不按它區分；分頁取數（get-data-page）用它確認是表格元件（widget-table）",
            example = "widget-barchart")
    private String chartType;

    @Schema(description = "資料集編碼", example = "order_amount")
    private String setCode;

    @Schema(description = "查詢引數")
    private Map<String, Object> contextData;

    @Schema(description = "圖表屬性：欄位名 -> 屬性，例如 xAxis-day")
    private Map<String, String> chartProperties;

    @Schema(description = "時間軸的時間區間：[起點, 終點]；contextData 同時帶 startTime、endTime 時以 contextData 為準",
            example = "[1704067200000, 1706630400000]")
    private LocalDateTime[] times;

}
