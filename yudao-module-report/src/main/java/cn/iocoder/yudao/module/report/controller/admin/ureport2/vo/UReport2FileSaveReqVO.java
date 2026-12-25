package cn.iocoder.yudao.module.report.controller.admin.ureport2.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理後台 - UReport2 報表範本儲存 Request VO
 *
 * @author 芋道原始碼
 */
@Schema(description = "管理後台 - UReport2 報表範本儲存 Request VO")
@Data
public class UReport2FileSaveReqVO {

    @Schema(description = "範本名稱，不包含儲存字首", requiredMode = Schema.RequiredMode.REQUIRED, example = "demo.ureport.xml")
    @NotBlank(message = "範本名稱不能為空")
    @Size(max = 128, message = "範本名稱長度不能超過 128 個字元") // 與 report_ureport_file.name 欄位長度一致
    private String name;

    @Schema(description = "範本內容，UReport2 的 XML 格式", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "範本內容不能為空")
    private String content;

}
