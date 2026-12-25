package cn.iocoder.yudao.module.orderfood.controller.admin.order;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.*;
import cn.iocoder.yudao.module.orderfood.service.order.PickupOrderService;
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

@Tag(name = "管理後台 - 自取訂單")
@RestController
@RequestMapping("/orderfood/pickup-order")
@Validated
public class PickupOrderController {

    @Resource
    private PickupOrderService pickupOrderService;

    @GetMapping("/page")
    @Operation(summary = "取得自取訂單分頁")
    @PreAuthorize("@ss.hasPermission('orderfood:pickup-order:query')")
    public CommonResult<PageResult<PickupOrderRespVO>> getOrderPage(@Valid PickupOrderPageReqVO pageReqVO) {
        return success(pickupOrderService.getOrderPage(pageReqVO));
    }

    @GetMapping("/summary")
    @Operation(summary = "取得自取訂單即時概況")
    @PreAuthorize("@ss.hasPermission('orderfood:pickup-order:query')")
    public CommonResult<PickupOrderSummaryRespVO> getOrderSummary(@Valid PickupOrderSummaryReqVO reqVO) {
        return success(pickupOrderService.getOrderSummary(reqVO));
    }

    @GetMapping("/get")
    @Operation(summary = "取得自取訂單詳情")
    @Parameter(name = "id", description = "訂單編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:pickup-order:query')")
    public CommonResult<PickupOrderRespVO> getOrderDetail(@RequestParam("id") Long id) {
        return success(pickupOrderService.getOrderDetail(id));
    }

    @GetMapping("/logs")
    @Operation(summary = "取得自取訂單操作紀錄")
    @Parameter(name = "orderId", description = "訂單編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:pickup-order:query')")
    public CommonResult<List<PickupOrderLogVO>> getOrderLogs(@RequestParam("orderId") Long orderId) {
        return success(pickupOrderService.getOrderLogs(orderId));
    }

    @PutMapping("/serve-item")
    @Operation(summary = "單品出餐")
    @Parameter(name = "itemId", description = "餐點明細編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:pickup-order:update')")
    public CommonResult<Boolean> serveOrderItem(@RequestParam("itemId") Long itemId) {
        pickupOrderService.serveOrderItem(itemId);
        return success(true);
    }

    @PutMapping("/complete-prepare")
    @Operation(summary = "訂單出單")
    @Parameter(name = "id", description = "訂單編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:pickup-order:update')")
    public CommonResult<Boolean> completePrepare(@RequestParam("id") Long id) {
        pickupOrderService.completePrepare(id);
        return success(true);
    }

    @PutMapping("/complete-pickup")
    @Operation(summary = "核銷取餐")
    @Parameter(name = "id", description = "訂單編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:pickup-order:update')")
    public CommonResult<Boolean> completePickup(@RequestParam("id") Long id) {
        pickupOrderService.completePickup(id);
        return success(true);
    }

    @PutMapping("/confirm-refund")
    @Operation(summary = "標記為已線下退款")
    @Parameter(name = "id", description = "訂單編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:pickup-order:refund')")
    public CommonResult<Boolean> confirmRefund(@RequestParam("id") Long id) {
        pickupOrderService.confirmRefund(id);
        return success(true);
    }

    @PutMapping("/update-remark")
    @Operation(summary = "修改訂單備註")
    @PreAuthorize("@ss.hasPermission('orderfood:pickup-order:update')")
    public CommonResult<Boolean> updateOrderRemark(@Valid @RequestBody PickupOrderRemarkReqVO reqVO) {
        pickupOrderService.updateOrderRemark(reqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除自取訂單")
    @Parameter(name = "id", description = "訂單編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:pickup-order:delete')")
    public CommonResult<Boolean> deleteOrder(@RequestParam("id") Long id) {
        pickupOrderService.deleteOrder(id);
        return success(true);
    }

}
