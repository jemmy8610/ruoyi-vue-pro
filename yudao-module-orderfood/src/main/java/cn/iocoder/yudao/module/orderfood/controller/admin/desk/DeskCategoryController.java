package cn.iocoder.yudao.module.orderfood.controller.admin.desk;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.excel.core.util.ExcelUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskCategoryPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskCategoryRespVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskCategorySaveReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskCategoryDO;
import cn.iocoder.yudao.module.orderfood.service.desk.DeskCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理後台 - 桌號分類")
@RestController
@RequestMapping("/orderfood/desk-category")
@Validated
public class DeskCategoryController {

    @Resource
    private DeskCategoryService deskCategoryService;

    @PostMapping("/create")
    @Operation(summary = "新增桌號分類")
    @PreAuthorize("@ss.hasPermission('orderfood:desk-category:create')")
    public CommonResult<Long> createDeskCategory(@Valid @RequestBody DeskCategorySaveReqVO createReqVO) {
        return success(deskCategoryService.createDeskCategory(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "修改桌號分類")
    @PreAuthorize("@ss.hasPermission('orderfood:desk-category:update')")
    public CommonResult<Boolean> updateDeskCategory(@Valid @RequestBody DeskCategorySaveReqVO updateReqVO) {
        deskCategoryService.updateDeskCategory(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除桌號分類")
    @Parameter(name = "id", description = "分類編號", required = true)
    @PreAuthorize("@ss.hasPermission('orderfood:desk-category:delete')")
    public CommonResult<Boolean> deleteDeskCategory(@RequestParam("id") Long id) {
        deskCategoryService.deleteDeskCategory(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "取得桌號分類")
    @Parameter(name = "id", description = "分類編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:desk-category:query')")
    public CommonResult<DeskCategoryRespVO> getDeskCategory(@RequestParam("id") Long id) {
        DeskCategoryDO category = deskCategoryService.getDeskCategory(id);
        return success(BeanUtils.toBean(category, DeskCategoryRespVO.class));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "取得已開啟的桌號分類精簡列表", description = "可依門店篩選，供桌號管理表單連動下拉選單使用")
    public CommonResult<List<DeskCategoryRespVO>> getSimpleDeskCategoryList(
            @RequestParam(value = "storeName", required = false) String storeName) {
        List<DeskCategoryDO> list = deskCategoryService.getSimpleDeskCategoryList(storeName);
        return success(BeanUtils.toBean(list, DeskCategoryRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "取得桌號分類分頁")
    @PreAuthorize("@ss.hasPermission('orderfood:desk-category:query')")
    public CommonResult<PageResult<DeskCategoryRespVO>> getDeskCategoryPage(@Valid DeskCategoryPageReqVO pageReqVO) {
        PageResult<DeskCategoryDO> pageResult = deskCategoryService.getDeskCategoryPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, DeskCategoryRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "匯出桌號分類 Excel")
    @PreAuthorize("@ss.hasPermission('orderfood:desk-category:export')")
    public void exportDeskCategoryExcel(@Valid DeskCategoryPageReqVO exportReqVO,
                                        HttpServletResponse response) throws IOException {
        List<DeskCategoryRespVO> list = BeanUtils.toBean(
                deskCategoryService.getDeskCategoryExportList(exportReqVO), DeskCategoryRespVO.class);
        list.forEach(item -> item.setStatusText(Integer.valueOf(0).equals(item.getStatus()) ? "開啟" : "關閉"));
        ExcelUtils.write(response, "桌號分類.xlsx", "桌號分類", DeskCategoryRespVO.class, list);
    }

}
