package cn.iocoder.yudao.module.system.api.sms.dto.code;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.framework.common.validation.Mobile;
import cn.iocoder.yudao.module.system.enums.sms.SmsSceneEnum;
import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 簡訊驗證碼的校驗 Request DTO
 *
 * @author 芋道原始碼
 */
@Data
public class SmsCodeValidateReqDTO {

    /**
     * 手機號
     */
    @Mobile
    @NotEmpty(message = "手機號不能為空")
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

}
