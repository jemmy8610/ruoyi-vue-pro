package cn.iocoder.yudao.module.infra.sentineldemo;

import cn.hutool.core.io.resource.ResourceUtil;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import com.alibaba.csp.sentinel.annotation.aspectj.SentinelResourceAspect;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRule;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRuleManager;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Sentinel 限流熔斷示例的配置類
 *
 * 1. 註冊 {@link SentinelResourceAspect} 切面，讓 @SentinelResource 註解生效。單體專案沒有引入 Spring Cloud Alibaba，需要自己註冊
 * 2. 啟動時，從 classpath 的 sentinel 目錄載入示例的限流、熔斷規則
 *
 * @author 芋道原始碼
 */
@Configuration(value = "demoSentinelConfiguration", proxyBeanMethods = false)
@Slf4j
public class DemoSentinelConfiguration {

    /**
     * 限流規則的 JSON 檔案，資源名與 DemoSentinelController 中 @SentinelResource 的 value 一致
     */
    private static final String FLOW_RULES_PATH = "sentinel/demo-flow-rules.json";
    /**
     * 熔斷規則的 JSON 檔案
     */
    private static final String DEGRADE_RULES_PATH = "sentinel/demo-degrade-rules.json";

    @Bean
    public SentinelResourceAspect sentinelResourceAspect() {
        return new SentinelResourceAspect();
    }

    /**
     * 載入示例的規則：在所有單例 Bean 初始化之後、Web 伺服器開始接收請求之前執行
     *
     * 注意，規則只儲存在目前 JVM 的記憶體中：
     * 1. loadRules 會替換同一型別的全部規則，自己的業務有其它規則來源時，需要合併後再載入
     * 2. 透過 Sentinel Dashboard 修改的規則，重啟後會恢復成 JSON 檔案中的規則
     */
    @Bean
    public SmartInitializingSingleton demoSentinelRuleLoader() {
        return () -> {
            FlowRuleManager.loadRules(parseRules(FLOW_RULES_PATH, FlowRule.class));
            DegradeRuleManager.loadRules(parseRules(DEGRADE_RULES_PATH, DegradeRule.class));
            // 列印實際生效的規則數：不合法的規則（例如說 count 小於 0）會被 Sentinel 忽略，此時數量會少於 JSON 檔案中的
            log.info("[demoSentinelRuleLoader][載入 Sentinel 規則完成，限流規則({}) 條，熔斷規則({}) 條]",
                    FlowRuleManager.getRules().size(), DegradeRuleManager.getRules().size());
        };
    }

    private static <T> List<T> parseRules(String path, Class<T> clazz) {
        return JsonUtils.parseArray(ResourceUtil.readUtf8Str(path), clazz);
    }

}
