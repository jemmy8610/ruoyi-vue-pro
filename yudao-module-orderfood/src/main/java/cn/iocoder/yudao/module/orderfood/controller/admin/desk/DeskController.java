package cn.iocoder.yudao.module.orderfood.controller.admin.desk;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.excel.core.util.ExcelUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.*;
import cn.iocoder.yudao.module.orderfood.service.desk.DeskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理後台 - 桌號管理")
@RestController
@RequestMapping("/orderfood/desk")
@Validated
public class DeskController {

    private static final int MAX_IMPORT_ROWS = 1000;

    @Resource
    private DeskService deskService;

    @PostMapping("/create")
    @Operation(summary = "新增桌號")
    @PreAuthorize("@ss.hasPermission('orderfood:desk:create')")
    public CommonResult<Long> createDesk(@Valid @RequestBody DeskSaveReqVO createReqVO) {
        return success(deskService.createDesk(createReqVO));
    }

    @PostMapping("/batch-create")
    @Operation(summary = "批次新增桌號")
    @PreAuthorize("@ss.hasPermission('orderfood:desk:create')")
    public CommonResult<Integer> batchCreateDesks(@Valid @RequestBody DeskBatchCreateReqVO batchReqVO) {
        return success(deskService.batchCreateDesks(batchReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "修改桌號")
    @PreAuthorize("@ss.hasPermission('orderfood:desk:update')")
    public CommonResult<Boolean> updateDesk(@Valid @RequestBody DeskSaveReqVO updateReqVO) {
        deskService.updateDesk(updateReqVO);
        return success(true);
    }

    @PutMapping("/batch-assign-floor")
    @Operation(summary = "批次指定桌號樓層")
    @PreAuthorize("@ss.hasPermission('orderfood:desk:update')")
    public CommonResult<Integer> batchAssignFloor(@Valid @RequestBody DeskBatchAssignFloorReqVO reqVO) {
        return success(deskService.batchAssignFloor(reqVO));
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除桌號")
    @Parameter(name = "id", description = "桌號編號", required = true)
    @PreAuthorize("@ss.hasPermission('orderfood:desk:delete')")
    public CommonResult<Boolean> deleteDesk(@RequestParam("id") Long id) {
        deskService.deleteDesk(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "取得桌號詳情")
    @Parameter(name = "id", description = "桌號編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:desk:query')")
    public CommonResult<DeskRespVO> getDesk(@RequestParam("id") Long id) {
        return success(deskService.getDesk(id));
    }

    @GetMapping("/page")
    @Operation(summary = "取得桌號分頁")
    @PreAuthorize("@ss.hasPermission('orderfood:desk:query')")
    public CommonResult<PageResult<DeskRespVO>> getDeskPage(@Valid DeskPageReqVO pageReqVO) {
        return success(deskService.getDeskPage(pageReqVO));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "匯出桌號 Excel")
    @PreAuthorize("@ss.hasPermission('orderfood:desk:export')")
    public void exportDeskExcel(@Valid DeskPageReqVO exportReqVO,
                                HttpServletResponse response) throws IOException {
        List<DeskRespVO> list = deskService.getDeskExportList(exportReqVO);
        list.forEach(item -> item.setStatusText(Integer.valueOf(1).equals(item.getStatus()) ? "啟用" : "停用"));
        ExcelUtils.write(response, "桌號管理.xlsx", "桌號列表", DeskRespVO.class, list);
    }

    @GetMapping("/get-import-template")
    @Operation(summary = "下載桌號匯入範本")
    @PreAuthorize("@ss.hasPermission('orderfood:desk:import')")
    public void importTemplate(HttpServletResponse response) throws IOException {
        List<DeskImportExcelVO> examples = Arrays.asList(
                DeskImportExcelVO.builder()
                        .storeName("總店").floorName("").categoryName("雙人桌")
                        .number("A1").name("窗邊雙人桌").remark("靠窗").statusText("啟用").build(),
                DeskImportExcelVO.builder()
                        .storeName("總店").floorName("").categoryName("四人桌")
                        .number("A2").name("大廳四人桌").remark("").statusText("啟用").build()
        );
        ExcelUtils.write(response, "桌號匯入範本.xlsx", "桌號匯入", DeskImportExcelVO.class, examples);
    }

    @PostMapping("/import")
    @Operation(summary = "匯入桌號 Excel")
    @PreAuthorize("@ss.hasPermission('orderfood:desk:import')")
    public CommonResult<DeskImportRespVO> importDesks(@RequestParam("file") MultipartFile file) throws IOException {
        List<DeskImportExcelVO> list = ExcelUtils.read(file, DeskImportExcelVO.class, MAX_IMPORT_ROWS);
        return success(deskService.importDesks(list));
    }

}
