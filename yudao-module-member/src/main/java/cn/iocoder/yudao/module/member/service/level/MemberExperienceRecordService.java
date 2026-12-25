package cn.iocoder.yudao.module.member.service.level;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.member.controller.admin.level.vo.experience.MemberExperienceRecordPageReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.level.MemberExperienceRecordDO;
import cn.iocoder.yudao.module.member.enums.MemberExperienceBizTypeEnum;

/**
 * 會員經驗記錄 Service 介面
 *
 * @author owen
 */
public interface MemberExperienceRecordService {

    /**
     * 獲得會員經驗記錄
     *
     * @param id 編號
     * @return 會員經驗記錄
     */
    MemberExperienceRecordDO getExperienceRecord(Long id);

    /**
     * 【管理員】獲得會員經驗記錄分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 會員經驗記錄分頁
     */
    PageResult<MemberExperienceRecordDO> getExperienceRecordPage(MemberExperienceRecordPageReqVO pageReqVO);

    /**
     * 【會員】獲得會員經驗記錄分頁
     *
     * @param userId 使用者編號
     * @param pageParam 分頁查詢
     * @return 會員經驗記錄分頁
     */
    PageResult<MemberExperienceRecordDO> getExperienceRecordPage(Long userId, PageParam pageParam);

    /**
     * 根據業務型別, 建立 經驗變動記錄
     *
     * @param userId          會員編號
     * @param experience      變動經驗值
     * @param totalExperience 會員目前的經驗
     * @param bizType         業務型別
     * @param bizId           業務ID
     */
    void createExperienceRecord(Long userId, Integer experience, Integer totalExperience,
                                MemberExperienceBizTypeEnum bizType, String bizId);

}
