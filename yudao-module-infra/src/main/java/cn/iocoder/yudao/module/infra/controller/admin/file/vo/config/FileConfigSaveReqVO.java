package cn.iocoder.yudao.module.infra.controller.admin.file.vo.config;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.infra.framework.file.core.enums.FileStorageEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

@Schema(description = "管理後台 - 檔案設定建立/修改 Request VO")
@Data
public class FileConfigSaveReqVO {

    @Schema(description = "編號", example = "1")
    private Long id;

    @Schema(description = "配置名", requiredMode = Schema.RequiredMode.REQUIRED, example = "S3 - 阿里雲")
    @NotNull(message = "配置名不能為空")
    private String name;

    @Schema(description = "儲存器，參見 FileStorageEnum 列舉類", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "儲存器不能為空")
    @InEnum(value = FileStorageEnum.class, message = "儲存器必須是 {value}")
    private Integer storage;

    @Schema(description = "儲存配置,配置是動態引數，所以使用 Map 接收", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "儲存配置不能為空")
    private Map<String, Object> config;

    @Schema(description = "備註", example = "我是備註")
    private String remark;

}
