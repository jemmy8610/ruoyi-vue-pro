package cn.iocoder.yudao.module.infra.sentineldemo.controller.admin;

import cn.hutool.core.thread.ThreadUtil;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.TOO_MANY_REQUESTS;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/**
 * 管理後台 - Sentinel 限流熔斷示例
 *
 * 1. 每個介面透過 @SentinelResource 定義一個資源，資源名與 sentinel 目錄下 JSON 規則中的 resource 一一對應
 * 2. 被限流、熔斷時，呼叫同一個類中的 blockHandler 方法，返回 CommonResult 錯誤碼，與 @RateLimiter 被限流時的返回格式一致
 *
 * 放在 controller.admin 包下，才會和專案其它管理後台介面一樣，新增 /admin-api 字首
 *
 * @author 芋道原始碼
 */
@Tag(name = "管理後台 - Sentinel 示例")
@RestController
@RequestMapping("/infra/sentinel-demo")
public class DemoSentinelController {

    @GetMapping("/flow")
    @Operation(summary = "限流示例", description = "資源 demo-sentinel-flow，每秒最多透過 2 個請求")
    @SentinelResource(value = "demo-sentinel-flow", blockHandler = "flowBlockHandler")
    public CommonResult<String> flow() {
        return success("flow");
    }

    @GetMapping("/degrade")
    @Operation(summary = "熔斷示例", description = "資源 demo-sentinel-degrade，慢呼叫比例超過閾值時熔斷 10 秒")
    @Parameter(name = "slow", description = "是否模擬慢呼叫", example = "false")
    @SentinelResource(value = "demo-sentinel-degrade", blockHandler = "degradeBlockHandler",
            exceptionsToIgnore = ServiceException.class) // 業務異常不計入異常比例、異常數的熔斷統計，由全域性異常處理器照常返回錯誤碼
    public CommonResult<String> degrade(@RequestParam(value = "slow", defaultValue = "false") Boolean slow) {
        if (Boolean.TRUE.equals(slow)) {
            ThreadUtil.sleep(500); // 模擬慢呼叫：超過熔斷規則中 200 毫秒的最大響應時間
            return success("slow");
        }
        return success("ok");
    }

    // ========== blockHandler：被 Sentinel 阻斷時呼叫。引數為原方法的引數 + BlockException，返回值型別與原方法相同 ==========

    public CommonResult<String> flowBlockHandler(BlockException ex) {
        return buildBlockResult(ex);
    }

    public CommonResult<String> degradeBlockHandler(Boolean slow, BlockException ex) {
        return buildBlockResult(ex);
    }

    /**
     * 將 BlockException 轉換成 CommonResult：熔斷返回 503，限流等其它阻斷返回 429
     */
    private static <T> CommonResult<T> buildBlockResult(BlockException ex) {
        if (ex instanceof DegradeException) {
            return CommonResult.error(HttpStatus.SERVICE_UNAVAILABLE.value(), "服務暫時不可用，請稍後重試");
        }
        return CommonResult.error(TOO_MANY_REQUESTS);
    }

}
