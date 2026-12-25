package cn.iocoder.yudao.framework.tenant.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 多租戶配置
 *
 * @author 芋道原始碼
 */
@ConfigurationProperties(prefix = "yudao.tenant")
@Data
public class TenantProperties {

    /**
     * 租戶是否開啟
     */
    private static final Boolean ENABLE_DEFAULT = true;

    /**
     * 是否開啟
     */
    private Boolean enable = ENABLE_DEFAULT;

    /**
     * 需要忽略多租戶的請求
     *
     * 預設情況下，每個請求需要帶上 tenant-id 的請求頭。但是，部分請求是無需帶上的，例如說簡訊回撥、支付回撥等 Open API！
     */
    private Set<String> ignoreUrls = new HashSet<>();

    /**
     * 需要忽略跨（切換）租戶訪問的請求
     *
     * 原因是：某些介面，訪問的是個人資訊，在跨租戶是取得不到的！
     */
    private Set<String> ignoreVisitUrls = Collections.emptySet();

    /**
     * 需要忽略多租戶的表
     *
     * 即預設所有表都開啟多租戶的功能，所以記得新增對應的 tenant_id 欄位喲
     */
    private Set<String> ignoreTables = Collections.emptySet();

    /**
     * 需要忽略多租戶的 Spring Cache 快取
     *
     * 即預設所有快取都開啟多租戶的功能，所以記得新增對應的 tenant_id 欄位喲
     */
    private Set<String> ignoreCaches = Collections.emptySet();

}
