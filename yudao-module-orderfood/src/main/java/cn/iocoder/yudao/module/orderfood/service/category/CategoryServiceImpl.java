package cn.iocoder.yudao.module.orderfood.service.category;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategoryPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategorySaveReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategorySortUpdateReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategoryStatusUpdateReqVO;
import cn.iocoder.yudao.module.orderfood.controller.app.category.vo.AppCategoryWithProductsRespVO;
import cn.iocoder.yudao.module.orderfood.controller.app.product.vo.AppProductRespVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.category.CategoryDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskCategoryDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskFloorDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.product.ProductDO;
import cn.iocoder.yudao.module.orderfood.dal.mysql.category.CategoryMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskCategoryMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskFloorMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.product.ProductMapper;
import cn.iocoder.yudao.module.orderfood.service.product.ProductServiceImpl;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.CATEGORY_HAS_PRODUCTS;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.CATEGORY_NOT_EXISTS;

/**
 * 商品分類 Service 實作類
 */
@Service
@Validated
public class CategoryServiceImpl implements CategoryService {

    private static final String DEFAULT_STORE_NAME = "總店";

    @Resource
    private CategoryMapper categoryMapper;

    @Resource
    private ProductMapper productMapper;

    @Resource
    private DeskCategoryMapper deskCategoryMapper;

    @Resource
    private DeskFloorMapper deskFloorMapper;

    @Resource
    private DeskMapper deskMapper;

    @Override
    public Long createCategory(CategorySaveReqVO createReqVO) {
        CategoryDO category = BeanUtils.toBean(createReqVO, CategoryDO.class);
        fillDefaults(category);
        categoryMapper.insert(category);
        return category.getId();
    }

    @Override
    public void updateCategory(CategorySaveReqVO updateReqVO) {
        validateCategoryExists(updateReqVO.getId());
        CategoryDO updateObj = BeanUtils.toBean(updateReqVO, CategoryDO.class);
        fillDefaults(updateObj);
        categoryMapper.updateById(updateObj);
    }

    @Override
    public void updateCategoryStatus(CategoryStatusUpdateReqVO updateReqVO) {
        validateCategoryExists(updateReqVO.getId());
        CategoryDO updateObj = CategoryDO.builder()
                .id(updateReqVO.getId())
                .status(updateReqVO.getStatus())
                .build();
        categoryMapper.updateById(updateObj);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCategorySort(CategorySortUpdateReqVO updateReqVO) {
        for (CategorySortUpdateReqVO.Item item : updateReqVO.getItems()) {
            validateCategoryExists(item.getId());
            CategoryDO updateObj = CategoryDO.builder()
                    .id(item.getId())
                    .sort(item.getSort())
                    .build();
            categoryMapper.updateById(updateObj);
        }
    }

    @Override
    public void deleteCategory(Long id) {
        validateCategoryExists(id);
        Long productCount = productMapper.selectCountByCategoryId(id);
        if (productCount != null && productCount > 0) {
            throw exception(CATEGORY_HAS_PRODUCTS);
        }
        categoryMapper.deleteById(id);
    }

    @Override
    public CategoryDO getCategory(Long id) {
        return categoryMapper.selectById(id);
    }

    @Override
    public PageResult<CategoryDO> getCategoryPage(CategoryPageReqVO pageReqVO) {
        return categoryMapper.selectPage(pageReqVO);
    }

    @Override
    public List<CategoryDO> getSimpleCategoryList() {
        return categoryMapper.selectListByStatus(0);
    }

    @Override
    public List<String> getStoreNameList() {
        Set<String> storeNames = new TreeSet<>();
        storeNames.add(DEFAULT_STORE_NAME);
        for (CategoryDO category : categoryMapper.selectStoreNameList()) {
            if (category != null && StrUtil.isNotBlank(category.getStoreName())) {
                storeNames.add(category.getStoreName().trim());
            }
        }
        for (ProductDO product : productMapper.selectStoreNameList()) {
            if (product != null && StrUtil.isNotBlank(product.getStoreName())) {
                storeNames.add(product.getStoreName().trim());
            }
        }
        for (DeskCategoryDO deskCategory : deskCategoryMapper.selectStoreNameList()) {
            if (deskCategory != null && StrUtil.isNotBlank(deskCategory.getStoreName())) {
                storeNames.add(deskCategory.getStoreName().trim());
            }
        }
        for (DeskFloorDO deskFloor : deskFloorMapper.selectStoreNameList()) {
            if (deskFloor != null && StrUtil.isNotBlank(deskFloor.getStoreName())) {
                storeNames.add(deskFloor.getStoreName().trim());
            }
        }
        for (DeskDO desk : deskMapper.selectStoreNameList()) {
            if (desk != null && StrUtil.isNotBlank(desk.getStoreName())) {
                storeNames.add(desk.getStoreName().trim());
            }
        }
        return new ArrayList<>(storeNames);
    }

    @Override
    public List<CategoryDO> getCategoryList(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyList();
        }
        return categoryMapper.selectByIds(ids);
    }

    @Override
    public CategoryDO validateCategoryExists(Long id) {
        CategoryDO category = id == null ? null : categoryMapper.selectById(id);
        if (category == null) {
            throw exception(CATEGORY_NOT_EXISTS);
        }
        return category;
    }

    @Override
    public List<AppCategoryWithProductsRespVO> getAppCategoryListWithProducts() {
        List<CategoryDO> categories = categoryMapper.selectListByStatus(0);
        if (CollUtil.isEmpty(categories)) {
            return Collections.emptyList();
        }
        List<Long> categoryIds = CollectionUtils.convertList(categories, CategoryDO::getId);
        List<ProductDO> products = productMapper.selectListByCategoryIdsAndStatus(categoryIds, 1);
        Map<Long, List<AppProductRespVO>> productMap = CollectionUtils.convertMultiMap(
                products, ProductDO::getCategoryId, product -> ProductServiceImpl.convertToAppRespVO(product, false));
        return CollectionUtils.convertList(categories, category -> {
            AppCategoryWithProductsRespVO vo = new AppCategoryWithProductsRespVO();
            vo.setId(category.getId());
            vo.setName(category.getName());
            vo.setPicUrl(category.getPicUrl());
            vo.setProducts(productMap.getOrDefault(category.getId(), Collections.emptyList()));
            return vo;
        });
    }

    private void fillDefaults(CategoryDO category) {
        if (StrUtil.isBlank(category.getStoreName())) {
            category.setStoreName(DEFAULT_STORE_NAME);
        }
        if (category.getSort() == null) {
            category.setSort(0);
        }
        if (category.getStatus() == null) {
            category.setStatus(0);
        }
    }

}
