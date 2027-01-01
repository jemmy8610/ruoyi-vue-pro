package cn.iocoder.yudao.module.orderfood.service.category;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategoryPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategorySaveReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategorySortUpdateReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategoryStatusUpdateReqVO;
import cn.iocoder.yudao.module.orderfood.controller.app.category.vo.AppCategoryWithProductsRespVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.category.CategoryDO;
import jakarta.validation.Valid;

import java.util.Collection;
import java.util.List;

/**
 * 商品分類 Service 介面
 */
public interface CategoryService {

    /**
     * 新增商品分類
     */
    Long createCategory(@Valid CategorySaveReqVO createReqVO);

    /**
     * 修改商品分類
     */
    void updateCategory(@Valid CategorySaveReqVO updateReqVO);

    /**
     * 修改商品分類開啟狀態
     */
    void updateCategoryStatus(@Valid CategoryStatusUpdateReqVO updateReqVO);

    /**
     * 批次修改商品分類排序
     */
    void updateCategorySort(@Valid CategorySortUpdateReqVO updateReqVO);

    /**
     * 刪除商品分類
     */
    void deleteCategory(Long id);

    /**
     * 取得商品分類
     */
    CategoryDO getCategory(Long id);

    /**
     * 取得商品分類分頁
     */
    PageResult<CategoryDO> getCategoryPage(CategoryPageReqVO pageReqVO);

    /**
     * 取得已開啟的商品分類精簡列表
     */
    List<CategoryDO> getSimpleCategoryList();

    /**
     * 取得門店名稱列表（去重排序，必含總店）
     */
    List<String> getStoreNameList();

    /**
     * 依編號集合批次取得商品分類列表
     */
    List<CategoryDO> getCategoryList(Collection<Long> ids);

    /**
     * 驗證商品分類是否存在
     */
    CategoryDO validateCategoryExists(Long id);

    /**
     * 取得顧客端分類與上架商品列表（批次查詢，避免 N+1）
     */
    List<AppCategoryWithProductsRespVO> getAppCategoryListWithProducts();

}
