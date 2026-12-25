package cn.iocoder.yudao.module.member.controller.app.social.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;


@Schema(description = "使用者 APP - 獲得取得小程式碼 Request VO")
@Data
public class AppSocialWxaQrcodeReqVO {

    /**
     * 頁面路徑不能攜帶引數（引數請放在scene欄位裡）
     */
    @Schema(description = "場景值", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    private String scene;

    /**
     * 預設是主頁，頁面 page，例如 pages/index/index，根路徑前不要填加 /，不能攜帶引數（引數請放在scene欄位裡），
     * 如果不填寫這個欄位，預設跳主頁面。scancode_time為系統保留引數，不允許配置
     */
    @Schema(description = "頁面路徑", requiredMode = Schema.RequiredMode.REQUIRED, example = "pages/goods/index")
    @NotEmpty(message = "頁面路徑不能為空")
    private String path;

    @Schema(description = "QR Code寬度", requiredMode = Schema.RequiredMode.REQUIRED, example = "430")
    private Integer width;

    @Schema(description = "是/否自動配置線條顏色", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    private Boolean autoColor;

    @Schema(description = "是/否檢查 page 是否存在", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    private Boolean checkPath;

    @Schema(description = "是/否需要透明底色", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    private Boolean hyaline;

}
