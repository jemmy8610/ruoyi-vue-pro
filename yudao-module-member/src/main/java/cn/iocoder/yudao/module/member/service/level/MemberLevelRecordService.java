package cn.iocoder.yudao.module.member.service.level;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.member.controller.admin.level.vo.record.MemberLevelRecordPageReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.level.MemberLevelRecordDO;

/**
 * 會員等級記錄 Service 介面
 *
 * @author owen
 */
public interface MemberLevelRecordService {

    /**
     * 獲得會員等級記錄
     *
     * @param id 編號
     * @return 會員等級記錄
     */
    MemberLevelRecordDO getLevelRecord(Long id);

    /**
     * 獲得會員等級記錄分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 會員等級記錄分頁
     */
    PageResult<MemberLevelRecordDO> getLevelRecordPage(MemberLevelRecordPageReqVO pageReqVO);

    /**
     * 建立會員等級記錄
     *
     * @param levelRecord 會員等級記錄
     */
    void createLevelRecord(MemberLevelRecordDO levelRecord);

}
