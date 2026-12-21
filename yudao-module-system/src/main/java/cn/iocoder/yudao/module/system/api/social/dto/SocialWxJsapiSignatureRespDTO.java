package cn.iocoder.yudao.module.system.api.social.dto;

import lombok.Data;

/**
 * 微信公眾號 JSAPI 簽名 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class SocialWxJsapiSignatureRespDTO {

    /**
     * 微信公眾號的 appId
     */
    private String appId;
    /**
     * 匿名串
     */
    private String nonceStr;
    /**
     * 時間戳
     */
    private Long timestamp;
    /**
     * URL
     */
    private String url;
    /**
     * 簽名
     */
    private String signature;

}
