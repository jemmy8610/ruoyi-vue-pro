package cn.iocoder.yudao.module.member.service.group;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.member.controller.admin.group.vo.MemberGroupCreateReqVO;
import cn.iocoder.yudao.module.member.controller.admin.group.vo.MemberGroupPageReqVO;
import cn.iocoder.yudao.module.member.controller.admin.group.vo.MemberGroupUpdateReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.group.MemberGroupDO;

import jakarta.validation.Valid;
import java.util.Collection;
import java.util.List;

/**
 * 使用者分組 Service 介面
 *
 * @author owen
 */
public interface MemberGroupService {

    /**
     * 建立使用者分組
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createGroup(@Valid MemberGroupCreateReqVO createReqVO);

    /**
     * 更新使用者分組
     *
     * @param updateReqVO 更新資訊
     */
    void updateGroup(@Valid MemberGroupUpdateReqVO updateReqVO);

    /**
     * 刪除使用者分組
     *
     * @param id 編號
     */
    void deleteGroup(Long id);

    /**
     * 獲得使用者分組
     *
     * @param id 編號
     * @return 使用者分組
     */
    MemberGroupDO getGroup(Long id);

    /**
     * 獲得使用者分組列表
     *
     * @param ids 編號
     * @return 使用者分組列表
     */
    List<MemberGroupDO> getGroupList(Collection<Long> ids);

    /**
     * 獲得使用者分組分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 使用者分組分頁
     */
    PageResult<MemberGroupDO> getGroupPage(MemberGroupPageReqVO pageReqVO);

    /**
     * 獲得指定狀態的使用者分組列表
     *
     * @param status 狀態
     * @return 使用者分組列表
     */
    List<MemberGroupDO> getGroupListByStatus(Integer status);

    /**
     * 獲得開啟狀態的使用者分組列表
     *
     * @return 使用者分組列表
     */
    default List<MemberGroupDO> getEnableGroupList() {
        return getGroupListByStatus(CommonStatusEnum.ENABLE.getStatus());
    }

}
