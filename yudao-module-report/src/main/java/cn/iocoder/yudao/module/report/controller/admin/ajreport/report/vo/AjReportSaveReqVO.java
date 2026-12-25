package cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportViewScopeEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - AJ 報表新增/修改 Request VO")
@Data
public class AjReportSaveReqVO {

    @Schema(description = "編號，修改時必填", example = "1024")
    private Long id;

    @Schema(description = "報表名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "銷售大屏")
    @NotBlank(message = "報表名稱不能為空")
    @Size(max = 100, message = "報表名稱長度不能超過 100")
    private String name;

    @Schema(description = "報表編碼，唯一，建立後不可修改", requiredMode = Schema.RequiredMode.REQUIRED, example = "sales_screen")
    @NotBlank(message = "報表編碼不能為空")
    @Size(max = 50, message = "報表編碼長度不能超過 50")
    private String code;

    @Schema(description = "分組", example = "銷售")
    @Size(max = 100, message = "分組長度不能超過 100")
    private String groupName;

    @Schema(description = "報表型別，建立後不可修改，參見 AjReportTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "screen")
    @NotBlank(message = "報表型別不能為空")
    @InEnum(value = AjReportTypeEnum.class, message = "報表型別必須是 {value}")
    private String type;

    @Schema(description = "縮圖，宿主檔案服務返回的完整地址")
    @Size(max = 512, message = "縮圖地址長度不能超過 512")
    private String picUrl;

    @Schema(description = "報表描述")
    @Size(max = 255, message = "報表描述長度不能超過 255")
    private String description;

    @Schema(description = "報表作者")
    @Size(max = 512, message = "報表作者長度不能超過 512")
    private String author;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

    @Schema(description = "版本號，修改時必填，取自詳情", example = "1")
    private Integer version;

    @Schema(description = "可見範圍，參見 AjReportViewScopeEnum 列舉；修改時與兩個名單都不傳表示不修改可見範圍", example = "0")
    @InEnum(value = AjReportViewScopeEnum.class, message = "可見範圍必須是 {value}")
    private Integer viewScope;

    @Schema(description = "指定可見的使用者編號", example = "[1, 100]")
    private List<Long> viewUserIds;

    @Schema(description = "指定可見的角色編號", example = "[2]")
    private List<Long> viewRoleIds;

}
