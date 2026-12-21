package cn.iocoder.yudao.module.system.controller.admin.tenant.vo.tenant;

import cn.iocoder.yudao.framework.excel.core.annotations.DictFormat;
import cn.iocoder.yudao.framework.excel.core.convert.DictConvert;
import cn.iocoder.yudao.module.system.enums.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後臺 - 租戶 Response VO")
@Data
@ExcelIgnoreUnannotated
public class TenantRespVO {

    @Schema(description = "租戶編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("租戶編號")
    private Long id;

    @Schema(description = "租戶名", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道")
    @ExcelProperty("租戶名")
    private String name;

    @Schema(description = "聯絡人", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋艿")
    @ExcelProperty("聯絡人")
    private String contactName;

    @Schema(description = "聯絡手機", example = "15601691300")
    @ExcelProperty("聯絡手機")
    private String contactMobile;

    @Schema(description = "租戶狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty(value = "狀態", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.COMMON_STATUS)
    private Integer status;

    @Schema(description = "繫結域名陣列", example = "https://www.iocoder.cn")
    private List<String> websites;

    @Schema(description = "租戶套餐編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long packageId;

    @Schema(description = "過期時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime expireTime;

    @Schema(description = "帳號數量", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Integer accountCount;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("建立時間")
    private LocalDateTime createTime;

}
