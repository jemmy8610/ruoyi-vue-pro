package cn.iocoder.yudao.module.report.framework.ureport2.config;

import cn.iocoder.yudao.framework.common.enums.WebFilterOrderEnum;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.web.core.handler.GlobalExceptionHandler;
import cn.iocoder.yudao.module.report.dal.redis.ureport2.UReport2FileVersionRedisDAO;
import cn.iocoder.yudao.module.report.framework.ureport2.core.cache.UReport2ReportDefinitionCache;
import cn.iocoder.yudao.module.report.framework.ureport2.core.provider.UReport2DatabaseReportProvider;
import cn.iocoder.yudao.module.report.framework.ureport2.core.web.UReport2SecurityFilter;
import cn.iocoder.yudao.module.report.service.ureport2.UReport2FileService;
import com.bstek.ureport.console.UReportServlet;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * UReport2 報表的配置類
 *
 * UReport2 本身由 ureport2-spring-boot-starter 自動配置，這裡只補充芋道相關的擴充套件：
 * 1. 基於資料庫、按租戶隔離的範本儲存
 * 2. 按租戶隔離、支援多例項的範本快取
 * 3. /ureport/** 請求的租戶與許可權驗證
 *
 * @author 芋道原始碼
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "ureport", name = "enabled", havingValue = "true", matchIfMissing = true)
public class UReport2Configuration {

    @Bean
    public UReport2ReportDefinitionCache ureport2ReportDefinitionCache(UReport2FileVersionRedisDAO fileVersionRedisDAO) {
        return new UReport2ReportDefinitionCache(fileVersionRedisDAO);
    }

    @Bean
    public UReport2DatabaseReportProvider ureport2DatabaseReportProvider(UReport2FileService ureport2FileService,
                                                                         UReport2ReportDefinitionCache reportDefinitionCache) {
        return new UReport2DatabaseReportProvider(ureport2FileService, reportDefinitionCache);
    }

    @Bean
    public FilterRegistrationBean<UReport2SecurityFilter> ureport2SecurityFilter(SecurityFrameworkService securityFrameworkService,
                                                                                 ObjectProvider<TenantFrameworkService> tenantFrameworkService,
                                                                                 GlobalExceptionHandler globalExceptionHandler) {
        FilterRegistrationBean<UReport2SecurityFilter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(new UReport2SecurityFilter(securityFrameworkService,
                tenantFrameworkService.getIfAvailable(), globalExceptionHandler));
        registrationBean.addUrlPatterns(UReportServlet.URL + "/*");
        // 需要在 Spring Security 過濾器之後，保證已經完成 token 認證；與 TenantSecurityWebFilter 同序，二者處理的 URL 不重疊
        registrationBean.setOrder(WebFilterOrderEnum.TENANT_SECURITY_FILTER);
        return registrationBean;
    }

}
