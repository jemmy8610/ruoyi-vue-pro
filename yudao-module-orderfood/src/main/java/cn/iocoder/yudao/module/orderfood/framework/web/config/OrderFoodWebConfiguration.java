package cn.iocoder.yudao.module.orderfood.framework.web.config;

import cn.iocoder.yudao.framework.swagger.config.YudaoSwaggerAutoConfiguration;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * orderfood 模組的 Web 元件配置
 */
@Configuration(proxyBeanMethods = false)
public class OrderFoodWebConfiguration {

    /**
     * orderfood 模組的 API 分組
     */
    @Bean
    public GroupedOpenApi orderfoodGroupedOpenApi() {
        return YudaoSwaggerAutoConfiguration.buildGroupedOpenApi("orderfood");
    }

}
