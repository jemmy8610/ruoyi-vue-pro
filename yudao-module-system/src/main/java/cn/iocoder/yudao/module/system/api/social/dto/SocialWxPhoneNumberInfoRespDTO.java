package cn.iocoder.yudao.module.system.api.social.dto;

import lombok.Data;

/**
 * 微信小程式的手機資訊 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class SocialWxPhoneNumberInfoRespDTO {

    /**
     * 使用者繫結的手機號碼（國外手機號碼會有區號）
     */
    private String phoneNumber;

    /**
     * 沒有區號的手機號碼
     */
    private String purePhoneNumber;
    /**
     * 區號
     */
    private String countryCode;

}
