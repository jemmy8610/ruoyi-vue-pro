package cn.iocoder.yudao.module.infra.framework.web.config;

import cn.iocoder.yudao.framework.swagger.config.YudaoSwaggerAutoConfiguration;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * infra 模組的 web 元件的 Configuration
 *
 * @author 芋道原始碼
 */
@Configuration(proxyBeanMethods = false)
public class InfraWebConfiguration {

    /**
     * infra 模組的 API 分組
     */
    @Bean
    public GroupedOpenApi infraGroupedOpenApi() {
        return YudaoSwaggerAutoConfiguration.buildGroupedOpenApi("infra");
    }

}
