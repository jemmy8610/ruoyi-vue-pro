package cn.iocoder.yudao.module.system.api.social.dto;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.NoArgsConstructor;

/**
 * 社交繫結 Request DTO，使用 code 授權碼
 *
 * @author 芋道原始碼
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SocialUserUnbindReqDTO {

    /**
     * 使用者編號
     */
    @NotNull(message = "使用者編號不能為空")
    private Long userId;
    /**
     * 使用者型別
     */
    @InEnum(UserTypeEnum.class)
    @NotNull(message = "使用者型別不能為空")
    private Integer userType;

    /**
     * 社交平台的型別
     */
    @InEnum(SocialTypeEnum.class)
    @NotNull(message = "社交平台的型別不能為空")
    private Integer socialType;

    /**
     * 社交平台的 openid
     */
    @NotEmpty(message = "社交平台的 openid 不能為空")
    private String openid;

}
