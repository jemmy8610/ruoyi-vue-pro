package cn.iocoder.yudao.module.orderfood.controller.app.category;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.orderfood.controller.app.category.vo.AppCategoryWithProductsRespVO;
import cn.iocoder.yudao.module.orderfood.service.category.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.annotation.security.PermitAll;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "使用者 APP - 商品分類")
@RestController
@RequestMapping("/orderfood/category")
@Validated
public class AppCategoryController {

    @Resource
    private CategoryService categoryService;

    @GetMapping("/list-with-products")
    @Operation(summary = "取得商品分類與上架商品列表")
    @PermitAll
    public CommonResult<List<AppCategoryWithProductsRespVO>> getCategoryListWithProducts() {
        return success(categoryService.getAppCategoryListWithProducts());
    }

}
