package cn.iocoder.yudao.module.system.service.member;

/**
 * Member Service 介面
 *
 * @author 芋道原始碼
 */
public interface MemberService {

    /**
     * 獲得會員使用者的手機號碼
     *
     * @param id 會員使用者編號
     * @return 手機號碼
     */
    String getMemberUserMobile(Long id);

    /**
     * 獲得會員使用者的郵箱
     *
     * @param id 會員使用者編號
     * @return 郵箱
     */
    String getMemberUserEmail(Long id);

}
