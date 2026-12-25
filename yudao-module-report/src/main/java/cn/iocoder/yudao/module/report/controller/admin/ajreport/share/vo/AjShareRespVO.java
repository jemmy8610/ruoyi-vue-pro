package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - AJ 報表分享 Response VO；不含分享碼（口令）和權杖種子，只有 passwordEnabled")
@Data
public class AjShareRespVO {

    @Schema(description = "編號", example = "1024")
    private Long id;

    @Schema(description = "分享編碼")
    private String code;

    @Schema(description = "有效天數，0 表示永久；參見 report_aj_share_valid_days 資料字典")
    private Integer validDays;

    @Schema(description = "過期時間")
    private LocalDateTime expireTime;

    @Schema(description = "分享連結：應用內路徑，前端按目前站點和部署路徑補全為完整地址", example = "/report/aj/share-link/aB3dE5gH")
    private String url;

    @Schema(description = "是否設定了分享碼（4 位口令）：分享碼本身只在建立時返回一次，列表只告訴前端訪問時要不要輸入")
    private boolean passwordEnabled;

    @Schema(description = "報表編碼")
    private String reportCode;

    @Schema(description = "報表名稱")
    private String reportName;

    @Schema(description = "報表型別，參見 AjReportTypeEnum 列舉：建立分享時記錄的型別", example = "print")
    private String reportType;

    @Schema(description = "建立時間")
    private LocalDateTime createTime;

    @Schema(description = "更新時間（建立或最近一次延期）")
    private LocalDateTime updateTime;

}
