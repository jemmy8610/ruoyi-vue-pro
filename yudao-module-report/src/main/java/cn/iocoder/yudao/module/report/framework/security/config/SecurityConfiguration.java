package cn.iocoder.yudao.module.report.framework.security.config;

import cn.iocoder.yudao.framework.security.config.AuthorizeRequestsCustomizer;
import cn.iocoder.yudao.module.report.framework.ureport2.core.web.UReport2SecurityFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;

/**
 * Report 模組的 Security 配置
 */
@Configuration("reportSecurityConfiguration")
public class SecurityConfiguration {

    @Bean("reportAuthorizeRequestsCustomizer")
    public AuthorizeRequestsCustomizer authorizeRequestsCustomizer() {
        return new AuthorizeRequestsCustomizer() {

            @Override
            public void customize(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry) {
                // 積木報表
                registry.requestMatchers("/jmreport/**").permitAll();
                // 積木儀表盤
                registry.requestMatchers("/drag/**").permitAll();
                registry.requestMatchers("/jimubi/**").permitAll();
                // UReport2 報表：僅放行設計器、預覽頁的靜態資源；其它 /ureport/** 請求需要登入，並由 UReport2SecurityFilter 驗證租戶與許可權
                registry.requestMatchers(HttpMethod.GET, UReport2SecurityFilter.STATIC_RESOURCE_PREFIX + "**").permitAll();
            }

        };
    }

}
