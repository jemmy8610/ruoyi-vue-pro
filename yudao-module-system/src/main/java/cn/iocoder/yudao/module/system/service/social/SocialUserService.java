package cn.iocoder.yudao.module.system.service.social;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.api.social.dto.SocialUserBindReqDTO;
import cn.iocoder.yudao.module.system.api.social.dto.SocialUserRespDTO;
import cn.iocoder.yudao.module.system.controller.admin.social.vo.user.SocialUserPageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.social.SocialUserDO;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;

import jakarta.validation.Valid;
import java.util.List;

/**
 * 社交使用者 Service 介面，例如說社交平臺的授權登入
 *
 * @author 芋道原始碼
 */
public interface SocialUserService {

    /**
     * 獲得指定使用者的社交使用者列表
     *
     * @param userId   使用者編號
     * @param userType 使用者型別
     * @return 社交使用者列表
     */
    List<SocialUserDO> getSocialUserList(Long userId, Integer userType);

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
     * @param userId 使用者編號
     * @param userType 全域性使用者型別
     * @param socialType 社交平臺的型別 {@link SocialTypeEnum}
     * @param openid 社交平臺的 openid
     */
    void unbindSocialUser(Long userId, Integer userType, Integer socialType, String openid);

    /**
     * 獲得社交使用者，基於 userId
     *
     * @param userType 使用者型別
     * @param userId 使用者編號
     * @param socialType 社交平臺的型別
     * @return 社交使用者
     */
    SocialUserRespDTO getSocialUserByUserId(Integer userType, Long userId, Integer socialType);

    /**
     * 獲得社交使用者
     *
     * 在認證資訊不正確的情況下，也會丟擲 {@link ServiceException} 業務異常
     *
     * @param userType 使用者型別
     * @param socialType 社交平臺的型別
     * @param code 授權碼
     * @param state state
     * @param redirectUri 發起授權時的回撥地址，換取令牌時需與其一致；為空時使用配置中的回撥地址
     * @return 社交使用者
     */
    SocialUserRespDTO getSocialUserByCode(Integer userType, Integer socialType, String code, String state, String redirectUri);

    // ==================== 社交使用者 CRUD ====================

    /**
     * 獲得社交使用者
     *
     * @param id 編號
     * @return 社交使用者
     */
    SocialUserDO getSocialUser(Long id);

    /**
     * 獲得社交使用者分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 社交使用者分頁
     */
    PageResult<SocialUserDO> getSocialUserPage(SocialUserPageReqVO pageReqVO);

}
