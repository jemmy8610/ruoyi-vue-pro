package cn.iocoder.yudao.module.orderfood.controller.app.product;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.orderfood.controller.app.product.vo.AppProductPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.app.product.vo.AppProductRespVO;
import cn.iocoder.yudao.module.orderfood.service.product.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "使用者 APP - 商品")
@RestController
@RequestMapping("/orderfood/product")
@Validated
public class AppProductController {

    @Resource
    private ProductService productService;

    @GetMapping("/page")
    @Operation(summary = "取得上架商品分頁")
    @PermitAll
    public CommonResult<PageResult<AppProductRespVO>> getProductPage(@Valid AppProductPageReqVO pageReqVO) {
        return success(productService.getAppProductPage(pageReqVO));
    }

    @GetMapping("/get")
    @Operation(summary = "取得上架商品詳情")
    @Parameter(name = "id", description = "商品編號", required = true, example = "1")
    @PermitAll
    public CommonResult<AppProductRespVO> getProduct(@RequestParam("id") Long id) {
        return success(productService.getAppProduct(id));
    }

    @GetMapping("/list")
    @Operation(summary = "依編號批次取得上架商品列表")
    @Parameter(name = "ids", description = "商品編號列表", required = true, example = "1,2,3")
    @PermitAll
    public CommonResult<List<AppProductRespVO>> getProductList(@RequestParam("ids") Collection<Long> ids) {
        return success(productService.getAppProductList(ids));
    }

}
