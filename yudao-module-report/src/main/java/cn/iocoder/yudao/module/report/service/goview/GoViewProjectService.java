package cn.iocoder.yudao.module.report.service.goview;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.controller.admin.goview.vo.project.GoViewProjectCreateReqVO;
import cn.iocoder.yudao.module.report.controller.admin.goview.vo.project.GoViewProjectUpdateReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.goview.GoViewProjectDO;

import jakarta.validation.Valid;

/**
 * GoView 專案 Service 介面
 *
 * @author 芋道原始碼
 */
public interface GoViewProjectService {

    /**
     * 建立專案
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createProject(@Valid GoViewProjectCreateReqVO createReqVO);

    /**
     * 更新專案
     *
     * @param updateReqVO 更新資訊
     */
    void updateProject(@Valid GoViewProjectUpdateReqVO updateReqVO);

    /**
     * 刪除專案
     *
     * @param id 編號
     */
    void deleteProject(Long id);

    /**
     * 獲得專案
     *
     * @param id 編號
     * @return 專案
     */
    GoViewProjectDO getProject(Long id);

    /**
     * 獲得我的專案分頁
     *
     * @param pageReqVO 分頁查詢
     * @param userId 使用者編號
     * @return GoView 專案分頁
     */
    PageResult<GoViewProjectDO> getMyProjectPage(PageParam pageReqVO, Long userId);

}
