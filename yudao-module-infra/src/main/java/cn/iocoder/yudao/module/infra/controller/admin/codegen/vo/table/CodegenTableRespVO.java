package cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.table;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - 程式碼產生表定義 Response VO")
@Data
public class CodegenTableRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "生成場景，參見 CodegenSceneEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer scene;

    @Schema(description = "表名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao")
    private String tableName;

    @Schema(description = "表描述", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道")
    private String tableComment;

    @Schema(description = "備註", example = "我是備註")
    private String remark;

    @Schema(description = "模組名", requiredMode = Schema.RequiredMode.REQUIRED, example = "system")
    private String moduleName;

    @Schema(description = "業務名", requiredMode = Schema.RequiredMode.REQUIRED, example = "codegen")
    private String businessName;

    @Schema(description = "類名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "CodegenTable")
    private String className;

    @Schema(description = "類描述", requiredMode = Schema.RequiredMode.REQUIRED, example = "程式碼產生器的表定義")
    private String classComment;

    @Schema(description = "作者", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道原始碼")
    private String author;

    @Schema(description = "範本型別，參見 CodegenTemplateTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer templateType;

    @Schema(description = "前端型別，參見 CodegenFrontTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "20")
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

    @Schema(description = "主鍵編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Integer dataSourceConfigId;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

    @Schema(description = "更新時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime updateTime;

}
