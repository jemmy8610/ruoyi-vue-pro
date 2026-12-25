package cn.iocoder.yudao.module.member.service.signin;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.member.controller.admin.signin.vo.record.MemberSignInRecordPageReqVO;
import cn.iocoder.yudao.module.member.controller.app.signin.vo.record.AppMemberSignInRecordSummaryRespVO;
import cn.iocoder.yudao.module.member.dal.dataobject.signin.MemberSignInRecordDO;

/**
 * 簽到記錄 Service 介面
 *
 * @author 芋道原始碼
 */
public interface MemberSignInRecordService {

    /**
     * 【管理員】獲得簽到記錄分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 簽到記錄分頁
     */
    PageResult<MemberSignInRecordDO> getSignInRecordPage(MemberSignInRecordPageReqVO pageReqVO);

    /**
     * 【會員】獲得簽到記錄分頁
     *
     * @param userId    使用者編號
     * @param pageParam 分頁查詢
     * @return 簽到記錄分頁
     */
    PageResult<MemberSignInRecordDO> getSignInRecordPage(Long userId, PageParam pageParam);

    /**
     * 建立簽到記錄
     *
     * @param userId 使用者編號
     * @return 簽到記錄
     */
    MemberSignInRecordDO createSignInRecord(Long userId);

    /**
     * 根據使用者編號，獲得個人簽到統計資訊
     *
     * @param userId 使用者編號
     * @return 個人簽到統計資訊
     */
    AppMemberSignInRecordSummaryRespVO getSignInRecordSummary(Long userId);

}
