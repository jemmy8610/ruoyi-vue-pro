package cn.iocoder.yudao.module.infra.framework.monitor.config;

import de.codecentric.boot.admin.server.config.EnableAdminServer;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

/**
 * Spring Boot Admin Server 配置
 *
 * 包含 Admin Server 的啟用配置和安全配置
 * 安全配置獨立於 {@link cn.iocoder.yudao.framework.security.config.YudaoWebSecurityConfigurerAdapter}，
 * 使用 HTTP Basic 認證保護 Admin Server 端點，不影響現有的 Token 認證機制
 *
 * @author 芋道原始碼
 */
@Configuration(proxyBeanMethods = false)
@EnableAdminServer
@ConditionalOnClass(name = "de.codecentric.boot.admin.server.config.AdminServerProperties") // 目的：按需啟動 spring boot admin 監控服務
public class AdminServerConfiguration {

    @Value("${spring.boot.admin.context-path:''}")
    private String adminSeverContextPath;

    @Value("${spring.boot.admin.client.username:admin}")
    private String username;

    @Value("${spring.boot.admin.client.password:admin}")
    private String password;

    @Value("${spring.boot.admin.frame-ancestors:'self'}")
    private String frameAncestors;

    /**
     * Spring Boot Admin 專用的 InMemoryUserDetailsManager
     * 使用記憶體儲存，與系統使用者隔離
     */
    @Bean("adminUserDetailsManager")
    public InMemoryUserDetailsManager adminUserDetailsManager(PasswordEncoder passwordEncoder) {
        UserDetails adminUser = User.builder()
                .username(username)
                .password(passwordEncoder.encode(password))
                .roles("ADMIN_SERVER")
                .build();
        return new InMemoryUserDetailsManager(adminUser);
    }

    /**
     * Spring Boot Admin Server 的 SecurityFilterChain
     * 使用 @Order(1) 確保優先於預設的 SecurityFilterChain 匹配
     */
    @Bean("adminServerSecurityFilterChain")
    @Order(1)
    public SecurityFilterChain adminServerSecurityFilterChain(HttpSecurity httpSecurity,
                                                               InMemoryUserDetailsManager adminUserDetailsManager) throws Exception {
        // 登入成功後的處理器
        SavedRequestAwareAuthenticationSuccessHandler successHandler = new SavedRequestAwareAuthenticationSuccessHandler();
        successHandler.setTargetUrlParameter("redirectTo");
        successHandler.setDefaultTargetUrl(adminSeverContextPath + "/");

        // 配置 HttpSecurity 物件
        httpSecurity
                // 僅匹配 Admin Server 的路徑
                .securityMatcher(adminSeverContextPath + "/**")
                // 使用獨立的 UserDetailsManager
                .userDetailsService(adminUserDetailsManager)
                // 授權配置
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(adminSeverContextPath + "/assets/**").permitAll() // 靜態資源允許匿名訪問
                        .requestMatchers(adminSeverContextPath + "/login").permitAll() // 登入頁面允許匿名訪問
                        .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll() // 非同步請求允許
                        .anyRequest().authenticated() // 其他請求需要認證
                )
                // 表單登入配置（用於 Admin UI 訪問）
                .formLogin(form -> form
                        .loginPage(adminSeverContextPath + "/login")
                        .successHandler(successHandler)
                        .permitAll()
                )
                // 登出配置
                .logout(logout -> logout
                        .logoutUrl(adminSeverContextPath + "/logout")
                        .logoutSuccessUrl(adminSeverContextPath + "/login")
                )
                // HTTP Basic 認證（用於 Admin Client 註冊）
                .httpBasic(Customizer.withDefaults())
                // CSRF 配置
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .ignoringRequestMatchers(
                                adminSeverContextPath + "/instances", // Admin Client 註冊端點忽略 CSRF
                                adminSeverContextPath + "/actuator/**" // Actuator 端點忽略 CSRF
                        )
                )
                .headers(headers -> headers
                        // 特殊：Spring Boot Admin 前端基於 Vue，需 unsafe-inline ／ unsafe-eval 支援內聯指令碼與表示式
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'self'; "
                                        + "script-src 'self' 'unsafe-inline' 'unsafe-eval'; "
                                        + "style-src 'self' 'unsafe-inline'; "
                                        + "frame-ancestors " + frameAncestors))
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin) // 顯式設定 X-Frame-Options 為 SAMEORIGIN
                        .cacheControl(HeadersConfigurer.CacheControlConfig::disable) // 禁用快取，避免舊配置生效
                );
        return httpSecurity.build();
    }

}
