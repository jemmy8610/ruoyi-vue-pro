package cn.iocoder.yudao.framework.common.biz.system.oauth2.dto;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * OAuth2.0 訪問權杖建立 Request DTO
 *
 * @author 芋道原始碼
 */
@Data
public class OAuth2AccessTokenCreateReqDTO implements Serializable {

    /**
     * 使用者編號
     */
    @NotNull(message = "使用者編號不能為空")
    private Long userId;
    /**
     * 使用者型別
     */
    @NotNull(message = "使用者型別不能為空")
    @InEnum(value = UserTypeEnum.class, message = "使用者型別必須是 {value}")
    private Integer userType;
    /**
     * 客戶端編號
     */
    @NotNull(message = "客戶端編號不能為空")
    private String clientId;
    /**
     * 授權範圍
     */
    private List<String> scopes;

}
