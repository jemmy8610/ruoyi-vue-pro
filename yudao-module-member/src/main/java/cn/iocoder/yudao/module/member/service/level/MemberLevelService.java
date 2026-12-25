package cn.iocoder.yudao.module.member.service.level;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.module.member.controller.admin.level.vo.level.MemberLevelCreateReqVO;
import cn.iocoder.yudao.module.member.controller.admin.level.vo.level.MemberLevelListReqVO;
import cn.iocoder.yudao.module.member.controller.admin.level.vo.level.MemberLevelUpdateReqVO;
import cn.iocoder.yudao.module.member.controller.admin.user.vo.MemberUserUpdateLevelReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.level.MemberLevelDO;
import cn.iocoder.yudao.module.member.enums.MemberExperienceBizTypeEnum;

import jakarta.validation.Valid;
import java.util.Collection;
import java.util.List;

/**
 * 會員等級 Service 介面
 *
 * @author owen
 */
public interface MemberLevelService {

    /**
     * 建立會員等級
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createLevel(@Valid MemberLevelCreateReqVO createReqVO);

    /**
     * 更新會員等級
     *
     * @param updateReqVO 更新資訊
     */
    void updateLevel(@Valid MemberLevelUpdateReqVO updateReqVO);

    /**
     * 刪除會員等級
     *
     * @param id 編號
     */
    void deleteLevel(Long id);

    /**
     * 獲得會員等級
     *
     * @param id 編號
     * @return 會員等級
     */
    MemberLevelDO getLevel(Long id);

    /**
     * 獲得會員等級列表
     *
     * @param ids 編號
     * @return 會員等級列表
     */
    List<MemberLevelDO> getLevelList(Collection<Long> ids);

    /**
     * 獲得會員等級列表
     *
     * @param listReqVO 查詢引數
     * @return 會員等級列表
     */
    List<MemberLevelDO> getLevelList(MemberLevelListReqVO listReqVO);

    /**
     * 獲得指定狀態的會員等級列表
     *
     * @param status 狀態
     * @return 會員等級列表
     */
    List<MemberLevelDO> getLevelListByStatus(Integer status);

    /**
     * 獲得開啟狀態的會員等級列表
     *
     * @return 會員等級列表
     */
    default List<MemberLevelDO> getEnableLevelList() {
        return getLevelListByStatus(CommonStatusEnum.ENABLE.getStatus());
    }

    /**
     * 修改會員的等級
     *
     * @param updateReqVO 修改引數
     */
    void updateUserLevel(MemberUserUpdateLevelReqVO updateReqVO);

    /**
     * 增加會員經驗
     *
     * @param userId     會員ID
     * @param experience 經驗
     * @param bizType    業務型別
     * @param bizId      業務編號
     */
    void addExperience(Long userId, Integer experience, MemberExperienceBizTypeEnum bizType, String bizId);

}
