package cn.iocoder.yudao.module.system.api.sms.dto.code;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.framework.common.validation.Mobile;
import cn.iocoder.yudao.module.system.enums.sms.SmsSceneEnum;
import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 簡訊驗證碼的使用 Request DTO
 *
 * @author 芋道原始碼
 */
@Data
public class SmsCodeUseReqDTO {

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
     * 驗證碼
     */
    @NotEmpty(message = "驗證碼")
    private String code;
    /**
     * 使用 IP
     */
    @NotEmpty(message = "使用 IP 不能為空")
    private String usedIp;

}
