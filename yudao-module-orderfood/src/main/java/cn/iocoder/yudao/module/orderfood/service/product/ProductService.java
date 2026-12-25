package cn.iocoder.yudao.module.orderfood.service.product;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductRespVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductSaveReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductStatusUpdateReqVO;
import jakarta.validation.Valid;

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

}
