package cn.iocoder.yudao.module.member.api.level;

import cn.iocoder.yudao.module.member.api.level.dto.MemberLevelRespDTO;
import cn.iocoder.yudao.module.member.enums.MemberExperienceBizTypeEnum;

/**
 * 會員等級 API 介面
 *
 * @author owen
 */
public interface MemberLevelApi {

    /**
     * 獲得會員等級
     *
     * @param id 會員等級編號
     * @return 會員等級
     */
    MemberLevelRespDTO getMemberLevel(Long id);

    /**
     * 增加會員經驗
     *
     * @param userId     會員ID
     * @param experience 經驗
     * @param bizType    業務型別 {@link MemberExperienceBizTypeEnum}
     * @param bizId      業務編號
     */
    void addExperience(Long userId, Integer experience, Integer bizType, String bizId);

    /**
     * 扣減會員經驗
     *
     * @param userId     會員ID
     * @param experience 經驗
     * @param bizType    業務型別 {@link MemberExperienceBizTypeEnum}
     * @param bizId      業務編號
     */
    void reduceExperience(Long userId, Integer experience, Integer bizType, String bizId);

}
