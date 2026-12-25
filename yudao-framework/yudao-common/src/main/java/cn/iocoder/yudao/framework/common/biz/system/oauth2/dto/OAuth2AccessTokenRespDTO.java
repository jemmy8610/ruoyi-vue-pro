package cn.iocoder.yudao.framework.common.biz.system.oauth2.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OAuth2.0 訪問權杖的資訊 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class OAuth2AccessTokenRespDTO implements Serializable {

    /**
     * 訪問權杖
     */
    private String accessToken;
    /**
     * 重新整理權杖
     */
    private String refreshToken;
    /**
     * 使用者編號
     */
    private Long userId;
    /**
     * 使用者型別
     */
    private Integer userType;
    /**
     * 過期時間
     */
    private LocalDateTime expiresTime;

}
