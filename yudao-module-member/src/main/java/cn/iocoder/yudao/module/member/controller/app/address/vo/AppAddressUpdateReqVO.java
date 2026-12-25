package cn.iocoder.yudao.module.member.controller.app.address.vo;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import jakarta.validation.constraints.*;

@Schema(description = "使用者 APP - 使用者收件地址更新 Request VO")
@Data
public class AppAddressUpdateReqVO extends AppAddressBaseVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "編號不能為空")
    private Long id;

}
