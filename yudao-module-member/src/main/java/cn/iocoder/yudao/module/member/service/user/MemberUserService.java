package cn.iocoder.yudao.module.member.service.user;

import cn.iocoder.yudao.framework.common.enums.TerminalEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.validation.Mobile;
import cn.iocoder.yudao.module.member.controller.admin.user.vo.MemberUserPageReqVO;
import cn.iocoder.yudao.module.member.controller.admin.user.vo.MemberUserUpdateReqVO;
import cn.iocoder.yudao.module.member.controller.app.user.vo.*;
import cn.iocoder.yudao.module.member.dal.dataobject.user.MemberUserDO;

import jakarta.validation.Valid;
import java.util.Collection;
import java.util.List;

/**
 * 會員使用者 Service 介面
 *
 * @author 芋道原始碼
 */
public interface MemberUserService {

    /**
     * 透過手機查詢使用者
     *
     * @param mobile 手機
     * @return 使用者物件
     */
    MemberUserDO getUserByMobile(String mobile);

    /**
     * 基於使用者暱稱，模糊匹配使用者列表
     *
     * @param nickname 使用者暱稱，模糊匹配
     * @return 使用者資訊的列表
     */
    List<MemberUserDO> getUserListByNickname(String nickname);

    /**
     * 基於手機號碼建立使用者。
     * 如果使用者已經存在，則直接進行返回
     *
     * @param mobile     手機號碼
     * @param registerIp 註冊 IP
     * @param terminal   終端 {@link TerminalEnum}
     * @return 使用者物件
     */
    MemberUserDO createUserIfAbsent(@Mobile String mobile, String registerIp, Integer terminal);

    /**
     * 建立使用者
     * 目的：三方登入時，如果未繫結使用者時，自動建立對應使用者
     *
     * @param nickname   暱稱
     * @param avtar      頭像
     * @param registerIp 註冊 IP
     * @param terminal   終端 {@link TerminalEnum}
     * @return 使用者物件
     */
    MemberUserDO createUser(String nickname, String avtar, String registerIp, Integer terminal);

    /**
     * 建立註冊會員
     *
     * @param mobile     手機號碼
     * @param nickname   暱稱
     * @param password   明文密碼
     * @param registerIp 註冊 IP
     * @param terminal   終端 {@link TerminalEnum}
     * @return 使用者物件
     */
    MemberUserDO createUserForRegister(@Mobile String mobile, String nickname, String password,
                                       String registerIp, Integer terminal);

    /**
     * 更新使用者的最後登陸資訊
     *
     * @param id      使用者編號
     * @param loginIp 登陸 IP
     */
    void updateUserLogin(Long id, String loginIp);

    /**
     * 透過使用者 ID 查詢使用者
     *
     * @param id 使用者ID
     * @return 使用者物件資訊
     */
    MemberUserDO getUser(Long id);

    /**
     * 透過使用者 ID 查詢使用者們
     *
     * @param ids 使用者 ID
     * @return 使用者物件資訊陣列
     */
    List<MemberUserDO> getUserList(Collection<Long> ids);

    /**
     * 【會員】修改基本資訊
     *
     * @param userId 使用者編號
     * @param reqVO  基本資訊
     */
    void updateUser(Long userId, AppMemberUserUpdateReqVO reqVO);

    /**
     * 【會員】修改手機，基於手機驗證碼
     *
     * @param userId 使用者編號
     * @param reqVO  請求資訊
     */
    void updateUserMobile(Long userId, AppMemberUserUpdateMobileReqVO reqVO);

    /**
     * 【會員】修改手機，基於微信小程式的授權碼
     *
     * @param userId 使用者編號
     * @param reqVO 請求資訊
     */
    void updateUserMobileByWeixin(Long userId, AppMemberUserUpdateMobileByWeixinReqVO reqVO);

    /**
     * 【會員】修改密碼
     *
     * @param userId 使用者編號
     * @param reqVO  請求資訊
     */
    void updateUserPassword(Long userId, AppMemberUserUpdatePasswordReqVO reqVO);

    /**
     * 【會員】忘記密碼
     *
     * @param reqVO 請求資訊
     */
    void resetUserPassword(AppMemberUserResetPasswordReqVO reqVO);

    /**
     * 判斷密碼是否匹配
     *
     * @param rawPassword     未加密的密碼
     * @param encodedPassword 加密後的密碼
     * @return 是否匹配
     */
    boolean isPasswordMatch(String rawPassword, String encodedPassword);

    /**
     * 【管理員】更新會員使用者
     *
     * @param updateReqVO 更新資訊
     */
    void updateUser(@Valid MemberUserUpdateReqVO updateReqVO);

    /**
     * 【管理員】獲得會員使用者分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 會員使用者分頁
     */
    PageResult<MemberUserDO> getUserPage(MemberUserPageReqVO pageReqVO);

    /**
     * 更新使用者的等級和經驗
     *
     * @param id         使用者編號
     * @param levelId    使用者等級
     * @param experience 使用者經驗
     */
    void updateUserLevel(Long id, Long levelId, Integer experience);

    /**
     * 獲得指定使用者分組下的使用者數量
     *
     * @param groupId 使用者分組編號
     * @return 使用者數量
     */
    Long getUserCountByGroupId(Long groupId);

    /**
     * 獲得指定使用者等級下的使用者數量
     *
     * @param levelId 使用者等級編號
     * @return 使用者數量
     */
    Long getUserCountByLevelId(Long levelId);

    /**
     * 獲得指定會員標籤下的使用者數量
     *
     * @param tagId 使用者標籤編號
     * @return 使用者數量
     */
    Long getUserCountByTagId(Long tagId);

    /**
     * 更新使用者的積分
     *
     * @param userId 使用者編號
     * @param point  積分數量
     * @return 更新結果
     */
    boolean updateUserPoint(Long userId, Integer point);

}
