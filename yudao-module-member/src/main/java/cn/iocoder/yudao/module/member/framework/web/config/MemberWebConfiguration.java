package cn.iocoder.yudao.module.member.framework.web.config;

import cn.iocoder.yudao.framework.swagger.config.YudaoSwaggerAutoConfiguration;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * member 模組的 web 元件的 Configuration
 *
 * @author 芋道原始碼
 */
@Configuration(proxyBeanMethods = false)
public class MemberWebConfiguration {

    /**
     * member 模組的 API 分組
     */
    @Bean
    public GroupedOpenApi memberGroupedOpenApi() {
        return YudaoSwaggerAutoConfiguration.buildGroupedOpenApi("member");
    }

}
