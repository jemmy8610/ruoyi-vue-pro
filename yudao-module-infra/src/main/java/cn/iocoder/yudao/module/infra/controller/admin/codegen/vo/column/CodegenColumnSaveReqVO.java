package cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.column;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "管理後台 - 程式碼產生欄位定義建立/修改 Request VO")
@Data
public class CodegenColumnSaveReqVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "表編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "表編號不能為空")
    private Long tableId;

    @Schema(description = "欄位名", requiredMode = Schema.RequiredMode.REQUIRED, example = "user_age")
    @NotNull(message = "欄位名不能為空")
    private String columnName;

    @Schema(description = "欄位型別", requiredMode = Schema.RequiredMode.REQUIRED, example = "int(11)")
    @NotNull(message = "欄位型別不能為空")
    private String dataType;

    @Schema(description = "欄位描述", requiredMode = Schema.RequiredMode.REQUIRED, example = "年齡")
    @NotNull(message = "欄位描述不能為空")
    private String columnComment;

    @Schema(description = "是否允許為空", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @NotNull(message = "是否允許為空不能為空")
    private Boolean nullable;

    @Schema(description = "是否主鍵", requiredMode = Schema.RequiredMode.REQUIRED, example = "false")
    @NotNull(message = "是否主鍵不能為空")
    private Boolean primaryKey;

    @Schema(description = "排序", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "排序不能為空")
    private Integer ordinalPosition;

    @Schema(description = "Java 屬性型別", requiredMode = Schema.RequiredMode.REQUIRED, example = "userAge")
    @NotNull(message = "Java 屬性型別不能為空")
    private String javaType;

    @Schema(description = "Java 屬性名", requiredMode = Schema.RequiredMode.REQUIRED, example = "Integer")
    @NotNull(message = "Java 屬性名不能為空")
    private String javaField;

    @Schema(description = "字典型別", example = "sys_gender")
    private String dictType;

    @Schema(description = "資料示例", example = "1024")
    private String example;

    @Schema(description = "是否為 Create 建立操作的欄位", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @NotNull(message = "是否為 Create 建立操作的欄位不能為空")
    private Boolean createOperation;

    @Schema(description = "是否為 Update 更新操作的欄位", requiredMode = Schema.RequiredMode.REQUIRED, example = "false")
    @NotNull(message = "是否為 Update 更新操作的欄位不能為空")
    private Boolean updateOperation;

    @Schema(description = "是否為 List 查詢操作的欄位", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @NotNull(message = "是否為 List 查詢操作的欄位不能為空")
    private Boolean listOperation;

    @Schema(description = "List 查詢操作的條件型別，參見 CodegenColumnListConditionEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "LIKE")
    @NotNull(message = "List 查詢操作的條件型別不能為空")
    private String listOperationCondition;

    @Schema(description = "是否為 List 查詢操作的返回欄位", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @NotNull(message = "是否為 List 查詢操作的返回欄位不能為空")
    private Boolean listOperationResult;

    @Schema(description = "顯示型別", requiredMode = Schema.RequiredMode.REQUIRED, example = "input")
    @NotNull(message = "顯示型別不能為空")
    private String htmlType;

}
