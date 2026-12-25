package cn.iocoder.yudao.module.member.service.tag;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.member.controller.admin.tag.vo.MemberTagCreateReqVO;
import cn.iocoder.yudao.module.member.controller.admin.tag.vo.MemberTagPageReqVO;
import cn.iocoder.yudao.module.member.controller.admin.tag.vo.MemberTagUpdateReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.tag.MemberTagDO;

import jakarta.validation.Valid;
import java.util.Collection;
import java.util.List;

/**
 * 會員標籤 Service 介面
 *
 * @author 芋道原始碼
 */
public interface MemberTagService {

    /**
     * 建立會員標籤
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createTag(@Valid MemberTagCreateReqVO createReqVO);

    /**
     * 更新會員標籤
     *
     * @param updateReqVO 更新資訊
     */
    void updateTag(@Valid MemberTagUpdateReqVO updateReqVO);

    /**
     * 刪除會員標籤
     *
     * @param id 編號
     */
    void deleteTag(Long id);

    /**
     * 獲得會員標籤
     *
     * @param id 編號
     * @return 會員標籤
     */
    MemberTagDO getTag(Long id);

    /**
     * 獲得會員標籤列表
     *
     * @param ids 編號
     * @return 會員標籤列表
     */
    List<MemberTagDO> getTagList(Collection<Long> ids);

    /**
     * 獲得會員標籤分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 會員標籤分頁
     */
    PageResult<MemberTagDO> getTagPage(MemberTagPageReqVO pageReqVO);

    /**
     * 取得標籤列表
     *
     * @return 標籤列表
     */
    List<MemberTagDO> getTagList();

}
