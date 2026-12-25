package cn.iocoder.yudao.module.report.framework.ajreport.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * AJ-Report 的配置類
 *
 * 預設生效（AJ-Report 沒有功能開關）。AJ 各表都有 tenant_id，由宿主的租戶外掛按目前租戶隔離（分享繼承 TenantBaseDO 以讀取歸屬，其餘繼承 BaseDO）；
 * 宿主關閉多租戶前，須先用 aj-report-tenant-single-space-precheck.sql 確認沒有租戶資料，應用執行時不再檢查
 *
 * @author 芋道原始碼
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AjReportProperties.class)
public class AjReportConfiguration {
}
