package cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.table;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenSceneEnum;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenTemplateTypeEnum;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Schema(description = "管理後台 - 程式碼產生表定義建立/修改 Response VO")
@Data
public class CodegenTableSaveReqVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "生成場景，參見 CodegenSceneEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "匯入型別不能為空")
    private Integer scene;

    @Schema(description = "表名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao")
    @NotNull(message = "表名稱不能為空")
    private String tableName;

    @Schema(description = "表描述", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道")
    @NotNull(message = "表描述不能為空")
    private String tableComment;

    @Schema(description = "備註", example = "我是備註")
    private String remark;

    @Schema(description = "模組名", requiredMode = Schema.RequiredMode.REQUIRED, example = "system")
    @NotNull(message = "模組名不能為空")
    @Pattern(regexp = "^[a-z][a-z0-9]*$", message = "模組名只能由小寫字母和數字組成，且不能以數字開頭")
    private String moduleName;

    @Schema(description = "業務名", requiredMode = Schema.RequiredMode.REQUIRED, example = "codegen")
    @NotNull(message = "業務名不能為空")
    @Pattern(regexp = "^[a-z][a-z0-9]*$", message = "業務名只能由小寫字母和數字組成，且不能以數字開頭")
    private String businessName;

    @Schema(description = "類名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "CodegenTable")
    @NotNull(message = "類名稱不能為空")
    @Pattern(regexp = "^[A-Z][A-Za-z0-9]*$", message = "類名稱必須以大寫字母開頭，且只能由字母和數字組成")
    private String className;

    @Schema(description = "類描述", requiredMode = Schema.RequiredMode.REQUIRED, example = "程式碼產生器的表定義")
    @NotNull(message = "類描述不能為空")
    private String classComment;

    @Schema(description = "作者", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道原始碼")
    @NotNull(message = "作者不能為空")
    private String author;

    @Schema(description = "範本型別，參見 CodegenTemplateTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "範本型別不能為空")
    private Integer templateType;

    @Schema(description = "前端型別，參見 CodegenFrontTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "20")
    @NotNull(message = "前端型別不能為空")
    private Integer frontType;

    @Schema(description = "父選單編號", example = "1024")
    private Long parentMenuId;

    @Schema(description = "主表的編號", example = "2048")
    private Long masterTableId;
    @Schema(description = "子表關聯主表的欄位編號", example = "4096")
    private Long subJoinColumnId;
    @Schema(description = "主表與子表是否一對多", example = "4096")
    private Boolean subJoinMany;

    @Schema(description = "樹表的父欄位編號", example = "8192")
    private Long treeParentColumnId;
    @Schema(description = "樹表的名字欄位編號", example = "16384")
    private Long treeNameColumnId;

    @AssertTrue(message = "上級選單不能為空，請前往 [修改產生設定 -> 生成資訊] 介面，設定“上級選單”欄位")
    @JsonIgnore
    public boolean isParentMenuIdValid() {
        // 生成場景為管理後台時，必須設定上級選單，不然生成的選單 SQL 是無父級選單的
        return ObjUtil.notEqual(getScene(), CodegenSceneEnum.ADMIN.getScene())
                || getParentMenuId() != null;
    }

    @AssertTrue(message = "關聯的父表資訊不全")
    @JsonIgnore
    public boolean isSubValid() {
        return ObjUtil.notEqual(getTemplateType(), CodegenTemplateTypeEnum.SUB.getType())
                || (ObjectUtil.isAllNotEmpty(masterTableId, subJoinColumnId, subJoinMany));
    }

    @AssertTrue(message = "關聯的樹表資訊不全")
    @JsonIgnore
    public boolean isTreeValid() {
        return ObjUtil.notEqual(templateType, CodegenTemplateTypeEnum.TREE.getType())
                || (ObjectUtil.isAllNotEmpty(treeParentColumnId, treeNameColumnId));
    }

}
