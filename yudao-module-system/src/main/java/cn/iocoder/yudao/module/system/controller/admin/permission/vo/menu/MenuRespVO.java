package cn.iocoder.yudao.module.system.controller.admin.permission.vo.menu;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

@Schema(description = "管理後臺 - 選單資訊 Response VO")
@Data
public class MenuRespVO {

    @Schema(description = "選單編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "選單名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道")
    @NotBlank(message = "選單名稱不能為空")
    @Size(max = 50, message = "選單名稱長度不能超過50個字元")
    private String name;

    @Schema(description = "許可權標識,僅選單型別為按鈕時，才需要傳遞", example = "sys:menu:add")
    @Size(max = 100)
    private String permission;

    @Schema(description = "型別，參見 MenuTypeEnum 列舉類", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "選單型別不能為空")
    private Integer type;

    @Schema(description = "顯示順序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "顯示順序不能為空")
    private Integer sort;

    @Schema(description = "父選單 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "父選單 ID 不能為空")
    private Long parentId;

    @Schema(description = "路由地址,僅選單型別為選單或者目錄時，才需要傳", example = "post")
    @Size(max = 200, message = "路由地址不能超過200個字元")
    private String path;

    @Schema(description = "選單圖示,僅選單型別為選單或者目錄時，才需要傳", example = "/menu/list")
    private String icon;

    @Schema(description = "元件路徑,僅選單型別為選單時，才需要傳", example = "system/post/index")
    @Size(max = 200, message = "元件路徑不能超過255個字元")
    private String component;

    @Schema(description = "元件名", example = "SystemUser")
    private String componentName;

    @Schema(description = "狀態,見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "狀態不能為空")
    private Integer status;

    @Schema(description = "是否可見", example = "false")
    private Boolean visible;

    @Schema(description = "是否快取", example = "false")
    private Boolean keepAlive;

    @Schema(description = "是否總是顯示", example = "false")
    private Boolean alwaysShow;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED, example = "時間戳格式")
    private LocalDateTime createTime;

}
