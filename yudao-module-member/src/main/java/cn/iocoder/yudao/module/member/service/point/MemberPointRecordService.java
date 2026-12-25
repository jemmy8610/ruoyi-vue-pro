package cn.iocoder.yudao.module.member.service.point;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.member.controller.admin.point.vo.recrod.MemberPointRecordPageReqVO;
import cn.iocoder.yudao.module.member.controller.app.point.vo.AppMemberPointRecordPageReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.point.MemberPointRecordDO;
import cn.iocoder.yudao.module.member.enums.point.MemberPointBizTypeEnum;

/**
 * 使用者積分記錄 Service 介面
 *
 * @author QingX
 */
public interface MemberPointRecordService {

    /**
     * 【管理員】獲得積分記錄分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 積分記錄分頁
     */
    PageResult<MemberPointRecordDO> getPointRecordPage(MemberPointRecordPageReqVO pageReqVO);

    /**
     * 【會員】獲得積分記錄分頁
     *
     * @param userId 使用者編號
     * @param pageReqVO 分頁查詢
     * @return 積分記錄分頁
     */
    PageResult<MemberPointRecordDO> getPointRecordPage(Long userId, AppMemberPointRecordPageReqVO pageReqVO);

    /**
     * 建立使用者積分記錄
     *
     * @param userId  使用者ID
     * @param point   變動積分
     * @param bizType 業務型別
     * @param bizId   業務編號
     */
    void createPointRecord(Long userId, Integer point, MemberPointBizTypeEnum bizType, String bizId);
}
