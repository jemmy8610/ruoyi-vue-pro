package cn.iocoder.yudao.module.member.controller.app.auth.vo;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.framework.common.validation.Mobile;
import cn.iocoder.yudao.module.system.enums.sms.SmsSceneEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

@Schema(description = "使用者 APP - 傳送手機驗證碼 Request VO")
@Data
public class AppAuthSmsSendReqVO {

    @Schema(description = "手機號碼", example = "15601691234")
    @Mobile
    private String mobile;

    @Schema(description = "傳送場景,對應 SmsSceneEnum 列舉", example = "1")
    @NotNull(message = "傳送場景不能為空")
    @InEnum(SmsSceneEnum.class)
    private Integer scene;

}
