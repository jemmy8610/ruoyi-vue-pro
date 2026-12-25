package cn.iocoder.yudao.module.orderfood.controller.admin.product;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductRespVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductSaveReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductStatusUpdateReqVO;
import cn.iocoder.yudao.module.orderfood.service.product.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理後台 - 商品管理")
@RestController
@RequestMapping("/orderfood/product")
@Validated
public class ProductController {

    @Resource
    private ProductService productService;

    @PostMapping("/create")
    @Operation(summary = "新增商品")
    @PreAuthorize("@ss.hasPermission('orderfood:product:create')")
    public CommonResult<Long> createProduct(@Valid @RequestBody ProductSaveReqVO createReqVO) {
        return success(productService.createProduct(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "修改商品")
    @PreAuthorize("@ss.hasPermission('orderfood:product:update')")
    public CommonResult<Boolean> updateProduct(@Valid @RequestBody ProductSaveReqVO updateReqVO) {
        productService.updateProduct(updateReqVO);
        return success(true);
    }

    @PutMapping("/update-status")
    @Operation(summary = "修改商品上下架狀態")
    @PreAuthorize("@ss.hasPermission('orderfood:product:update')")
    public CommonResult<Boolean> updateProductStatus(@Valid @RequestBody ProductStatusUpdateReqVO updateReqVO) {
        productService.updateProductStatus(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除商品")
    @Parameter(name = "id", description = "編號", required = true)
    @PreAuthorize("@ss.hasPermission('orderfood:product:delete')")
    public CommonResult<Boolean> deleteProduct(@RequestParam("id") Long id) {
        productService.deleteProduct(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "取得商品詳情")
    @Parameter(name = "id", description = "編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:product:query')")
    public CommonResult<ProductRespVO> getProduct(@RequestParam("id") Long id) {
        return success(productService.getProductDetail(id));
    }

    @GetMapping("/page")
    @Operation(summary = "取得商品分頁")
    @PreAuthorize("@ss.hasPermission('orderfood:product:query')")
    public CommonResult<PageResult<ProductRespVO>> getProductPage(@Valid ProductPageReqVO pageReqVO) {
        return success(productService.getProductPage(pageReqVO));
    }

}
