package cn.iocoder.yudao.module.orderfood.service.product;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductRespVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductSaveReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductStatusUpdateReqVO;
import cn.iocoder.yudao.module.orderfood.controller.app.product.vo.AppProductPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.app.product.vo.AppProductRespVO;
import jakarta.validation.Valid;

import java.util.Collection;
import java.util.List;

/**
 * 商品管理 Service 介面
 */
public interface ProductService {

    /**
     * 新增商品
     */
    Long createProduct(@Valid ProductSaveReqVO createReqVO);

    /**
     * 修改商品
     */
    void updateProduct(@Valid ProductSaveReqVO updateReqVO);

    /**
     * 修改商品上下架狀態
     */
    void updateProductStatus(@Valid ProductStatusUpdateReqVO updateReqVO);

    /**
     * 刪除商品
     */
    void deleteProduct(Long id);

    /**
     * 取得商品詳情（含分類名稱）
     */
    ProductRespVO getProductDetail(Long id);

    /**
     * 取得商品分頁列表（含分類名稱）
     */
    PageResult<ProductRespVO> getProductPage(ProductPageReqVO pageReqVO);

    /**
     * 取得顧客端商品分頁（僅上架商品，不含成本價）
     */
    PageResult<AppProductRespVO> getAppProductPage(AppProductPageReqVO pageReqVO);

    /**
     * 取得顧客端商品詳情（不存在或已下架則丟出 PRODUCT_NOT_EXISTS）
     */
    AppProductRespVO getAppProduct(Long id);

    /**
     * 依編號批次取得顧客端上架商品列表（上限 100 筆）
     */
    List<AppProductRespVO> getAppProductList(Collection<Long> ids);

}
