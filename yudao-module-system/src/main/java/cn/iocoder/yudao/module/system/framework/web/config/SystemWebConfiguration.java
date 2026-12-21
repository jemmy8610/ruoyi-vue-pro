package cn.iocoder.yudao.module.system.framework.web.config;

import cn.iocoder.yudao.framework.swagger.config.YudaoSwaggerAutoConfiguration;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * system 模組的 web 元件的 Configuration
 *
 * @author 芋道原始碼
 */
@Configuration(proxyBeanMethods = false)
public class SystemWebConfiguration {

    /**
     * system 模組的 API 分組
     */
    @Bean
    public GroupedOpenApi systemGroupedOpenApi() {
        return YudaoSwaggerAutoConfiguration.buildGroupedOpenApi("system");
    }

}
