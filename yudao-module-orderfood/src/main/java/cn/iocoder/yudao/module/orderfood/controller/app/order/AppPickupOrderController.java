package cn.iocoder.yudao.module.orderfood.controller.app.order;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.idempotent.core.annotation.Idempotent;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.module.orderfood.controller.app.order.vo.AppPickupOrderCreateReqVO;
import cn.iocoder.yudao.module.orderfood.controller.app.order.vo.AppPickupOrderPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.app.order.vo.AppPickupOrderRespVO;
import cn.iocoder.yudao.module.orderfood.framework.protection.GuestTokenIdempotentKeyResolver;
import cn.iocoder.yudao.module.orderfood.framework.protection.MethodIpRateLimiterKeyResolver;
import cn.iocoder.yudao.module.orderfood.service.order.PickupOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.TimeUnit;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.orderfood.framework.protection.GuestTokenIdempotentKeyResolver.HEADER_GUEST_TOKEN;

@Tag(name = "使用者 APP - 自取訂單")
@RestController
@RequestMapping("/orderfood/pickup-order")
@Validated
public class AppPickupOrderController {

    @Resource
    private PickupOrderService pickupOrderService;

    @PostMapping("/create")
    @Operation(summary = "建立自取訂單")
    @Parameter(name = HEADER_GUEST_TOKEN, in = ParameterIn.HEADER, description = "訪客識別碼（32 位小寫十六進位）", required = true)
    @PermitAll
    @RateLimiter(time = 60, count = 20, keyResolver = MethodIpRateLimiterKeyResolver.class,
            message = "下單過於頻繁，請稍後再試")
    @Idempotent(timeout = 3, timeUnit = TimeUnit.SECONDS, keyResolver = GuestTokenIdempotentKeyResolver.class,
            message = "訂單提交中，請勿重複點擊")
    public CommonResult<Long> createPickupOrder(@Valid @RequestBody AppPickupOrderCreateReqVO reqVO) {
        // 從 ServletUtils 讀取請求頭，避免 guest-token 出現在方法引數而被 AOP 限流/冪等日誌記錄
        return success(pickupOrderService.createAppOrder(obtainGuestToken(), reqVO));
    }

    @GetMapping("/page")
    @Operation(summary = "取得自取訂單分頁")
    @PermitAll
    public CommonResult<PageResult<AppPickupOrderRespVO>> getPickupOrderPage(
            @RequestHeader(value = HEADER_GUEST_TOKEN, required = false) String guestToken,
            @Valid AppPickupOrderPageReqVO pageReqVO) {
        return success(pickupOrderService.getAppOrderPage(guestToken, pageReqVO));
    }

    @GetMapping("/get")
    @Operation(summary = "取得自取訂單詳情")
    @Parameter(name = "id", description = "訂單編號", required = true, example = "1")
    @PermitAll
    public CommonResult<AppPickupOrderRespVO> getPickupOrder(
            @RequestHeader(value = HEADER_GUEST_TOKEN, required = false) String guestToken,
            @RequestParam("id") Long id) {
        return success(pickupOrderService.getAppOrder(guestToken, id));
    }

    @PutMapping("/cancel")
    @Operation(summary = "取消自取訂單")
    @Parameter(name = "id", description = "訂單編號", required = true, example = "1")
    @PermitAll
    public CommonResult<Boolean> cancelPickupOrder(
            @RequestHeader(value = HEADER_GUEST_TOKEN, required = false) String guestToken,
            @RequestParam("id") Long id) {
        pickupOrderService.cancelAppOrder(guestToken, id);
        return success(true);
    }

    private String obtainGuestToken() {
        HttpServletRequest request = ServletUtils.getRequest();
        return request != null ? request.getHeader(HEADER_GUEST_TOKEN) : null;
    }

}
