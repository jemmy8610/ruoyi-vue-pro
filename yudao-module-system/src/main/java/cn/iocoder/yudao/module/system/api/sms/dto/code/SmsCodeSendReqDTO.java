package cn.iocoder.yudao.module.system.api.sms.dto.code;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.framework.common.validation.Mobile;
import cn.iocoder.yudao.module.system.enums.sms.SmsSceneEnum;
import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 簡訊驗證碼的傳送 Request DTO
 *
 * @author 芋道原始碼
 */
@Data
public class SmsCodeSendReqDTO {

    /**
     * 手機號碼
     */
    @Mobile
    @NotEmpty(message = "手機號碼不能為空")
    private String mobile;
    /**
     * 傳送場景
     */
    @NotNull(message = "傳送場景不能為空")
    @InEnum(SmsSceneEnum.class)
    private Integer scene;
    /**
     * 傳送 IP
     */
    @NotEmpty(message = "傳送 IP 不能為空")
    private String createIp;

}
