package cn.iocoder.yudao.module.system.controller.admin.notify.vo.template;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

@Schema(description = "管理後臺 - 站內信模板的傳送 Request VO")
@Data
public class NotifyTemplateSendReqVO {

    @Schema(description = "使用者id", requiredMode = Schema.RequiredMode.REQUIRED, example = "01")
    @NotNull(message = "使用者id不能為空")
    private Long userId;

    @Schema(description = "使用者型別，參見 UserTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "使用者型別不能為空")
    @InEnum(value = UserTypeEnum.class, message = "使用者型別必須是 {value}")
    private Integer userType;

    @Schema(description = "模板編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "01")
    @NotEmpty(message = "模板編碼不能為空")
    private String templateCode;

    @Schema(description = "模板引數")
    private Map<String, Object> templateParams;

}
