package cn.iocoder.yudao.module.orderfood.controller.admin.desk;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskFloorRespVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskFloorSaveReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskFloorSummaryRespVO;
import cn.iocoder.yudao.module.orderfood.service.desk.DeskFloorService;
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

@Tag(name = "管理後台 - 門店樓層")
@RestController
@RequestMapping("/orderfood/desk-floor")
@Validated
public class DeskFloorController {

    @Resource
    private DeskFloorService deskFloorService;

    @PostMapping("/create")
    @Operation(summary = "新增門店樓層")
    @PreAuthorize("@ss.hasPermission('orderfood:desk-floor:manage')")
    public CommonResult<Long> createDeskFloor(@Valid @RequestBody DeskFloorSaveReqVO createReqVO) {
        return success(deskFloorService.createDeskFloor(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "修改門店樓層")
    @PreAuthorize("@ss.hasPermission('orderfood:desk-floor:manage')")
    public CommonResult<Boolean> updateDeskFloor(@Valid @RequestBody DeskFloorSaveReqVO updateReqVO) {
        deskFloorService.updateDeskFloor(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除門店樓層")
    @Parameter(name = "id", description = "樓層編號", required = true)
    @PreAuthorize("@ss.hasPermission('orderfood:desk-floor:manage')")
    public CommonResult<Boolean> deleteDeskFloor(@RequestParam("id") Long id) {
        deskFloorService.deleteDeskFloor(id);
        return success(true);
    }

    @GetMapping("/list")
    @Operation(summary = "取得門店樓層列表")
    @PreAuthorize("@ss.hasPermission('orderfood:desk:query') or @ss.hasPermission('orderfood:desk-floor:manage')")
    public CommonResult<List<DeskFloorRespVO>> getDeskFloorList(
            @RequestParam(value = "storeName", required = false) String storeName,
            @RequestParam(value = "status", required = false) Integer status) {
        return success(deskFloorService.getDeskFloorList(storeName, status));
    }

    @GetMapping("/summary")
    @Operation(summary = "取得門店樓層啟用摘要", description = "回傳該門店是否有啟用中的樓層、啟用樓層列表與未分樓層桌號數")
    @PreAuthorize("@ss.hasPermission('orderfood:desk:query')")
    public CommonResult<DeskFloorSummaryRespVO> getDeskFloorSummary(
            @RequestParam(value = "storeName", required = false) String storeName) {
        return success(deskFloorService.getDeskFloorSummary(storeName));
    }

}
