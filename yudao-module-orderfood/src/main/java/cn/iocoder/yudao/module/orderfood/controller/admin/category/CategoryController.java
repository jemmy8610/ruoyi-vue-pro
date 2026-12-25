package cn.iocoder.yudao.module.orderfood.controller.admin.category;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategoryPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategoryRespVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategorySaveReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategorySortUpdateReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategoryStatusUpdateReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.category.CategoryDO;
import cn.iocoder.yudao.module.orderfood.service.category.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理後台 - 商品分類")
@RestController
@RequestMapping("/orderfood/category")
@Validated
public class CategoryController {

    @Resource
    private CategoryService categoryService;

    @PostMapping("/create")
    @Operation(summary = "新增商品分類")
    @PreAuthorize("@ss.hasPermission('orderfood:category:create')")
    public CommonResult<Long> createCategory(@Valid @RequestBody CategorySaveReqVO createReqVO) {
        return success(categoryService.createCategory(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "修改商品分類")
    @PreAuthorize("@ss.hasPermission('orderfood:category:update')")
    public CommonResult<Boolean> updateCategory(@Valid @RequestBody CategorySaveReqVO updateReqVO) {
        categoryService.updateCategory(updateReqVO);
        return success(true);
    }

    @PutMapping("/update-status")
    @Operation(summary = "修改商品分類開啟狀態")
    @PreAuthorize("@ss.hasPermission('orderfood:category:update')")
    public CommonResult<Boolean> updateCategoryStatus(@Valid @RequestBody CategoryStatusUpdateReqVO updateReqVO) {
        categoryService.updateCategoryStatus(updateReqVO);
        return success(true);
    }

    @PutMapping("/update-sort")
    @Operation(summary = "批次修改商品分類排序")
    @PreAuthorize("@ss.hasPermission('orderfood:category:update')")
    public CommonResult<Boolean> updateCategorySort(@Valid @RequestBody CategorySortUpdateReqVO updateReqVO) {
        categoryService.updateCategorySort(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除商品分類")
    @Parameter(name = "id", description = "編號", required = true)
    @PreAuthorize("@ss.hasPermission('orderfood:category:delete')")
    public CommonResult<Boolean> deleteCategory(@RequestParam("id") Long id) {
        categoryService.deleteCategory(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "取得商品分類")
    @Parameter(name = "id", description = "編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:category:query')")
    public CommonResult<CategoryRespVO> getCategory(@RequestParam("id") Long id) {
        CategoryDO category = categoryService.getCategory(id);
        return success(BeanUtils.toBean(category, CategoryRespVO.class));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "取得已開啟的商品分類精簡列表", description = "僅包含開啟狀態的商品分類，主要供下拉選單與分類篩選使用")
    public CommonResult<List<CategoryRespVO>> getSimpleCategoryList() {
        List<CategoryDO> list = categoryService.getSimpleCategoryList();
        return success(BeanUtils.toBean(list, CategoryRespVO.class));
    }

    @GetMapping("/store-list")
    @Operation(summary = "取得門店名稱列表", description = "彙整商品分類與商品中已使用的門店名稱（必含總店），供下拉篩選使用")
    public CommonResult<List<String>> getStoreNameList() {
        return success(categoryService.getStoreNameList());
    }

    @GetMapping("/page")
    @Operation(summary = "取得商品分類分頁")
    @PreAuthorize("@ss.hasPermission('orderfood:category:query')")
    public CommonResult<PageResult<CategoryRespVO>> getCategoryPage(@Valid CategoryPageReqVO pageReqVO) {
        PageResult<CategoryDO> pageResult = categoryService.getCategoryPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, CategoryRespVO.class));
    }

}
