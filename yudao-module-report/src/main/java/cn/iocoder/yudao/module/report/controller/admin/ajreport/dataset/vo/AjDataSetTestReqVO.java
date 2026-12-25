package cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetSaveReqVO.Param;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetSaveReqVO.Transform;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - AJ 資料集測試預覽 Request VO")
@Data
public class AjDataSetTestReqVO {

    @Schema(description = "資料集編號；修改已有資料集時傳入，沒有指令碼許可權的使用者在指令碼未改動時也能測試預覽", example = "1024")
    private Long id;

    @Schema(description = "資料來源編碼；http 型別不需要", example = "mysql_ajreport")
    @Size(max = 50, message = "資料來源編碼長度不能超過 50")
    private String sourceCode;

    @Schema(description = "查詢內容：sql 型別為查詢 SQL；http 型別為請求資訊 JSON")
    @Size(max = AjDataSetSaveReqVO.QUERY_MAX_LENGTH, message = "查詢內容長度不能超過 " + AjDataSetSaveReqVO.QUERY_MAX_LENGTH)
    private String query;

    @Schema(description = "資料集型別，參見 AjDataSetTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "sql")
    @NotBlank(message = "資料集型別不能為空")
    @InEnum(value = AjDataSetTypeEnum.class, message = "資料集型別必須是 {value}")
    private String type;

    @Schema(description = "查詢引數，引數值取示例值 sampleValue；帶驗證規則時需要指令碼許可權")
    @Valid
    @Size(max = 200, message = "查詢引數不能超過 200 個")
    private List<@NotNull(message = "查詢引數不能為空") Param> params;

    @Schema(description = "資料轉換；含 js、javaBean 指令碼時需要指令碼許可權")
    @Valid
    @Size(max = 50, message = "資料轉換不能超過 50 個")
    private List<@NotNull(message = "資料轉換不能為空") Transform> transforms;

}
