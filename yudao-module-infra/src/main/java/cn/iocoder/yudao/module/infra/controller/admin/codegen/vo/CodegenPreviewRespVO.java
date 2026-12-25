package cn.iocoder.yudao.module.infra.controller.admin.codegen.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - 程式碼產生預覽 Response VO，注意，每個檔案都是一個該物件")
@Data
public class CodegenPreviewRespVO {

    @Schema(description = "檔案路徑", requiredMode = Schema.RequiredMode.REQUIRED, example = "java/cn/iocoder/yudao/adminserver/modules/system/controller/test/SysTestDemoController.java")
    private String filePath;

    @Schema(description = "程式碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "Hello World")
    private String code;

}
