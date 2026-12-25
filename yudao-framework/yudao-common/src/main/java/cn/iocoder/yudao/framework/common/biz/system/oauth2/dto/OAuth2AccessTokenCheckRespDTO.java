package cn.iocoder.yudao.framework.common.biz.system.oauth2.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * OAuth2.0 訪問權杖的驗證 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class OAuth2AccessTokenCheckRespDTO implements Serializable {

    /**
     * 使用者編號
     */
    private Long userId;
    /**
     * 使用者型別
     */
    private Integer userType;
    /**
     * 使用者資訊
     */
    private Map<String, String> userInfo;
    /**
     * 租戶編號
     */
    private Long tenantId;
    /**
     * 授權範圍的陣列
     */
    private List<String> scopes;
    /**
     * 過期時間
     */
    private LocalDateTime expiresTime;

}
