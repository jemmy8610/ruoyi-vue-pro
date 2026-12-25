package cn.iocoder.yudao.module.infra.controller.admin.codegen.vo;

import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.column.CodegenColumnRespVO;
import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.table.CodegenTableRespVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - 程式碼產生表和欄位的明細 Response VO")
@Data
public class CodegenDetailRespVO {

    @Schema(description = "表定義")
    private CodegenTableRespVO table;

    @Schema(description = "欄位定義")
    private List<CodegenColumnRespVO> columns;

}
