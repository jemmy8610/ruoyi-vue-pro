package cn.iocoder.yudao.module.system.api.social.dto;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 取消繫結社交使用者 Request DTO
 *
 * @author 芋道原始碼
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SocialUserBindReqDTO {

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
     * 社交平臺的型別
     */
    @InEnum(SocialTypeEnum.class)
    @NotNull(message = "社交平臺的型別不能為空")
    private Integer socialType;
    /**
     * 授權碼
     */
    @NotEmpty(message = "授權碼不能為空")
    private String code;
    /**
     * state
     */
    @NotNull(message = "state 不能為空")
    private String state;
    /**
     * 發起授權時的回撥地址
     *
     * 網頁授權換取令牌時需與發起授權時一致；小程式等直接使用 code 的平臺為空
     */
    private String redirectUri;

}
