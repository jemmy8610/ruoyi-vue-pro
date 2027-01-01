package cn.iocoder.yudao.module.orderfood.service.desk;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskCategoryPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskCategorySaveReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskCategoryDO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 桌號分類 Service 介面
 */
public interface DeskCategoryService {

    Long createDeskCategory(@Valid DeskCategorySaveReqVO createReqVO);

    void updateDeskCategory(@Valid DeskCategorySaveReqVO updateReqVO);

    void deleteDeskCategory(Long id);

    DeskCategoryDO getDeskCategory(Long id);

    PageResult<DeskCategoryDO> getDeskCategoryPage(DeskCategoryPageReqVO pageReqVO);

    List<DeskCategoryDO> getDeskCategoryExportList(DeskCategoryPageReqVO pageReqVO);

    List<DeskCategoryDO> getSimpleDeskCategoryList(String storeName);

}
