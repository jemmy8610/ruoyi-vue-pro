package cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後台 - AJ 報表 Response VO")
@Data
public class AjReportRespVO {

    @Schema(description = "編號", example = "1024")
    private Long id;

    @Schema(description = "報表名稱", example = "銷售大屏")
    private String name;

    @Schema(description = "報表編碼", example = "sales_screen")
    private String code;

    @Schema(description = "分組")
    private String groupName;

    @Schema(description = "報表型別，參見 AjReportTypeEnum 列舉", example = "screen")
    private String type;

    @Schema(description = "縮圖，宿主檔案服務返回的完整地址")
    private String picUrl;

    @Schema(description = "報表描述")
    private String description;

    @Schema(description = "報表作者")
    private String author;

    @Schema(description = "下載次數", example = "0")
    private Long downloadCount;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", example = "0")
    private Integer status;

    @Schema(description = "關聯的資料集編碼；列印範本至多 1 個", example = "[\"order_list\"]")
    private List<String> setCodes;

    @Schema(description = "版本號，修改時帶回", example = "0")
    private Integer version;

    @Schema(description = "建立時間")
    private LocalDateTime createTime;

    @Schema(description = "更新時間")
    private LocalDateTime updateTime;

    @Schema(description = "可見範圍：0 全部、1 指定；只在詳情返回，列表、按編碼取得時為空", example = "0")
    private Integer viewScope;

    @Schema(description = "指定可見的使用者編號；只在詳情返回", example = "[1, 100]")
    private List<Long> viewUserIds;

    @Schema(description = "指定可見的角色編號；只在詳情返回", example = "[2]")
    private List<Long> viewRoleIds;

}
