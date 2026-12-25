package cn.iocoder.yudao.module.system.api.social;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.system.api.social.dto.SocialUserBindReqDTO;
import cn.iocoder.yudao.module.system.api.social.dto.SocialUserRespDTO;
import cn.iocoder.yudao.module.system.api.social.dto.SocialUserUnbindReqDTO;
import jakarta.validation.Valid;

/**
 * 社交使用者的 API 介面
 *
 * @author 芋道原始碼
 */
public interface SocialUserApi {

    /**
     * 繫結社交使用者
     *
     * @param reqDTO 繫結資訊
     * @return 社交使用者 openid
     */
    String bindSocialUser(@Valid SocialUserBindReqDTO reqDTO);

    /**
     * 取消繫結社交使用者
     *
     * @param reqDTO 解綁
     */
    void unbindSocialUser(@Valid SocialUserUnbindReqDTO reqDTO);

    /**
     * 獲得社交使用者，基於 userId
     *
     * @param userType   使用者型別
     * @param userId     使用者編號
     * @param socialType 社交平台的型別
     * @return 社交使用者
     */
    SocialUserRespDTO getSocialUserByUserId(Integer userType, Long userId, Integer socialType);

    /**
     * 獲得社交使用者
     *
     * 在認證資訊不正確的情況下，也會丟擲 {@link ServiceException} 業務異常
     *
     * @param userType   使用者型別
     * @param socialType 社交平台的型別
     * @param code       授權碼
     * @param state      state
     * @param redirectUri 發起授權時的回撥地址，換取權杖時需與其一致；為空時使用配置中的回撥地址
     * @return 社交使用者
     */
    SocialUserRespDTO getSocialUserByCode(Integer userType, Integer socialType, String code, String state, String redirectUri);

}
