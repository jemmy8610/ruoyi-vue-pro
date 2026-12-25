package cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - AJ 資料報表儲存設計 Request VO")
@Data
public class AjDocumentDesignReqVO {

    @Schema(description = "報表編號，取自設計詳情：報表刪除後同編碼重建時，舊設計器的儲存被拒絕", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "1024")
    @NotNull(message = "報表編號不能為空")
    private Long reportId;

    @Schema(description = "報表編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "excel_demo")
    @NotBlank(message = "報表編碼不能為空")
    @Size(max = 50, message = "報表編碼長度不能超過 50")
    private String reportCode;

    @Schema(description = "資料集編碼", example = "[\"set_a\", \"set_b\"]")
    private List<String> setCodes;

    @Schema(description = "資料集查詢引數 JSON，形如 {\"資料集編碼\":{\"引數名\":\"值\"}}", example = "{\"set_a\":{\"year\":\"2024\"}}")
    @Size(max = 1024, message = "查詢引數長度不能超過 1024")
    private String setParam;

    @Schema(description = "設計內容：報表型別對應的 Univer 快照（Excel 工作簿、Word 文件、PDF）的 JSON 串，UTF-8 編碼後 ≤ 16777215 位元組",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "報表內容不能為空")
    private String content;

    @Schema(description = "版本號，必填：帶回設計詳情或上次儲存返回的版本號（還沒儲存過內容的報表也返回版本號）", example = "0")
    private Integer version;

    @AssertTrue(message = "資料集編碼不能為空白，首尾不能有空白字元（含全形空格），且不能包含逗號")
    @JsonIgnore
    public boolean isSetCodesValid() {
        return CollUtil.isEmpty(setCodes) || setCodes.stream().allMatch(code -> StrUtil.isNotBlank(code)
                && code.equals(StrUtil.trim(code)) && !code.contains(StrUtil.COMMA));
    }

    @AssertTrue(message = "資料集編碼長度不能超過 255")
    @JsonIgnore
    public boolean isSetCodesLengthValid() {
        return setCodes == null || CollUtil.join(setCodes, StrUtil.COMMA).length() <= 255;
    }

}
