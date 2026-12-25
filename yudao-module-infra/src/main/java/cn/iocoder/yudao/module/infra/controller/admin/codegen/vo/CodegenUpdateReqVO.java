package cn.iocoder.yudao.module.infra.controller.admin.codegen.vo;

import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.column.CodegenColumnSaveReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.table.CodegenTableSaveReqVO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - 程式碼產生表和欄位的修改 Request VO")
@Data
public class CodegenUpdateReqVO {

    @Valid // 驗證內嵌的欄位
    @NotNull(message = "表定義不能為空")
    private CodegenTableSaveReqVO table;

    @Valid // 驗證內嵌的欄位
    @NotNull(message = "欄位定義不能為空")
    private List<CodegenColumnSaveReqVO> columns;

}
