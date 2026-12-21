package cn.iocoder.yudao.module.system.service.dept;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.dept.vo.post.PostPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.dept.vo.post.PostSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.PostDO;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/**
 * 崗位 Service 介面
 *
 * @author 芋道原始碼
 */
public interface PostService {

    /**
     * 建立崗位
     *
     * @param createReqVO 崗位資訊
     * @return 崗位編號
     */
    Long createPost(PostSaveReqVO createReqVO);

    /**
     * 更新崗位
     *
     * @param updateReqVO 崗位資訊
     */
    void updatePost(PostSaveReqVO updateReqVO);

    /**
     * 刪除崗位資訊
     *
     * @param id 崗位編號
     */
    void deletePost(Long id);

    /**
     * 批次刪除崗位資訊
     *
     * @param ids 崗位編號陣列
     */
    void deletePostList(List<Long> ids);

    /**
     * 獲得崗位列表
     *
     * @param ids 崗位編號陣列
     * @return 部門列表
     */
    List<PostDO> getPostList(@Nullable Collection<Long> ids);

    /**
     * 獲得符合條件的崗位列表
     *
     * @param ids 崗位編號陣列。如果為空，不進行篩選
     * @param statuses 狀態陣列。如果為空，不進行篩選
     * @return 部門列表
     */
    List<PostDO> getPostList(@Nullable Collection<Long> ids,
                             @Nullable Collection<Integer> statuses);

    /**
     * 獲得崗位分頁列表
     *
     * @param reqVO 分頁條件
     * @return 部門分頁列表
     */
    PageResult<PostDO> getPostPage(PostPageReqVO reqVO);

    /**
     * 獲得崗位資訊
     *
     * @param id 崗位編號
     * @return 崗位資訊
     */
    PostDO getPost(Long id);

    /**
     * 校驗崗位們是否有效。如下情況，視為無效：
     * 1. 崗位編號不存在
     * 2. 崗位被禁用
     *
     * @param ids 崗位編號陣列
     */
    void validatePostList(Collection<Long> ids);

}
