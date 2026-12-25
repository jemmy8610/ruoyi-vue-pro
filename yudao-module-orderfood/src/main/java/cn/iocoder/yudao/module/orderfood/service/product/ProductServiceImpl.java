package cn.iocoder.yudao.module.orderfood.service.product;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductRespVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductSaveReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductStatusUpdateReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecItemVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.category.CategoryDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.product.ProductDO;
import cn.iocoder.yudao.module.orderfood.dal.mysql.product.ProductMapper;
import cn.iocoder.yudao.module.orderfood.service.category.CategoryService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.PRODUCT_NOT_EXISTS;

/**
 * 商品管理 Service 實作類
 */
@Service
@Validated
public class ProductServiceImpl implements ProductService {

    private static final String DEFAULT_STORE_NAME = "總店";

    @Resource
    private ProductMapper productMapper;

    @Resource
    private CategoryService categoryService;

    @Override
    public Long createProduct(ProductSaveReqVO createReqVO) {
        categoryService.validateCategoryExists(createReqVO.getCategoryId());
        ProductDO product = buildProductDO(createReqVO);
        productMapper.insert(product);
        return product.getId();
    }

    @Override
    public void updateProduct(ProductSaveReqVO updateReqVO) {
        validateProductExists(updateReqVO.getId());
        categoryService.validateCategoryExists(updateReqVO.getCategoryId());
        ProductDO updateObj = buildProductDO(updateReqVO);
        productMapper.updateById(updateObj);
    }

    @Override
    public void updateProductStatus(ProductStatusUpdateReqVO updateReqVO) {
        validateProductExists(updateReqVO.getId());
        ProductDO updateObj = ProductDO.builder()
                .id(updateReqVO.getId())
                .status(updateReqVO.getStatus())
                .build();
        productMapper.updateById(updateObj);
    }

    @Override
    public void deleteProduct(Long id) {
        validateProductExists(id);
        productMapper.deleteById(id);
    }

    @Override
    public ProductRespVO getProductDetail(Long id) {
        ProductDO product = productMapper.selectById(id);
        if (product == null) {
            return null;
        }
        CategoryDO category = product.getCategoryId() != null
                ? categoryService.getCategory(product.getCategoryId()) : null;
        String categoryName = category != null ? category.getName() : null;
        return convertToRespVO(product, categoryName);
    }

    @Override
    public PageResult<ProductRespVO> getProductPage(ProductPageReqVO pageReqVO) {
        PageResult<ProductDO> pageResult = productMapper.selectPage(pageReqVO);
        if (CollUtil.isEmpty(pageResult.getList())) {
            return new PageResult<>(Collections.emptyList(), pageResult.getTotal());
        }
        Set<Long> categoryIds = CollectionUtils.convertSet(pageResult.getList(), ProductDO::getCategoryId);
        Map<Long, String> categoryNameMap = CollectionUtils.convertMap(
                categoryService.getCategoryList(categoryIds), CategoryDO::getId, CategoryDO::getName);

        List<ProductRespVO> voList = CollectionUtils.convertList(pageResult.getList(),
                product -> convertToRespVO(product, categoryNameMap.get(product.getCategoryId())));
        return new PageResult<>(voList, pageResult.getTotal());
    }

    private ProductDO validateProductExists(Long id) {
        ProductDO product = id == null ? null : productMapper.selectById(id);
        if (product == null) {
            throw exception(PRODUCT_NOT_EXISTS);
        }
        return product;
    }

    private ProductDO buildProductDO(ProductSaveReqVO reqVO) {
        return ProductDO.builder()
                .id(reqVO.getId())
                .storeName(StrUtil.isNotBlank(reqVO.getStoreName()) ? reqVO.getStoreName() : DEFAULT_STORE_NAME)
                .name(reqVO.getName())
                .categoryId(reqVO.getCategoryId())
                .picUrl(reqVO.getPicUrl())
                .sliderPicUrls(JsonUtils.toJsonString(
                        reqVO.getSliderPicUrls() != null ? reqVO.getSliderPicUrls() : Collections.emptyList()))
                .introduction(reqVO.getIntroduction())
                .description(reqVO.getDescription())
                .price(reqVO.getPrice() != null ? reqVO.getPrice() : BigDecimal.ZERO)
                .costPrice(reqVO.getCostPrice() != null ? reqVO.getCostPrice() : BigDecimal.ZERO)
                .marketPrice(reqVO.getMarketPrice() != null ? reqVO.getMarketPrice() : BigDecimal.ZERO)
                .specType(reqVO.getSpecType() != null ? reqVO.getSpecType() : 0)
                .specItems(JsonUtils.toJsonString(
                        reqVO.getSpecItems() != null ? reqVO.getSpecItems() : Collections.emptyList()))
                .giveIntegral(reqVO.getGiveIntegral() != null ? reqVO.getGiveIntegral() : 0)
                .sort(reqVO.getSort() != null ? reqVO.getSort() : 0)
                .status(reqVO.getStatus() != null ? reqVO.getStatus() : 1)
                .build();
    }

    private ProductRespVO convertToRespVO(ProductDO product, String categoryName) {
        ProductRespVO respVO = new ProductRespVO();
        respVO.setId(product.getId());
        respVO.setStoreName(product.getStoreName());
        respVO.setName(product.getName());
        respVO.setCategoryId(product.getCategoryId());
        respVO.setCategoryName(categoryName);
        respVO.setPicUrl(product.getPicUrl());
        respVO.setSliderPicUrls(JsonUtils.parseArray(product.getSliderPicUrls(), String.class));
        respVO.setIntroduction(product.getIntroduction());
        respVO.setDescription(product.getDescription());
        respVO.setPrice(product.getPrice());
        respVO.setCostPrice(product.getCostPrice());
        respVO.setMarketPrice(product.getMarketPrice());
        respVO.setSpecType(product.getSpecType());
        respVO.setSpecItems(JsonUtils.parseArray(product.getSpecItems(), SpecItemVO.class));
        respVO.setGiveIntegral(product.getGiveIntegral());
        respVO.setSort(product.getSort());
        respVO.setStatus(product.getStatus());
        respVO.setCreateTime(product.getCreateTime());
        return respVO;
    }

}
