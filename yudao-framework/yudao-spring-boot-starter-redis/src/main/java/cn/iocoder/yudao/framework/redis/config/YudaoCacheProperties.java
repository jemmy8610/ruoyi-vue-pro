package cn.iocoder.yudao.framework.redis.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Cache 設定項
 *
 * @author Wanwan
 */
@ConfigurationProperties("yudao.cache")
@Data
@Validated
public class YudaoCacheProperties {

    /**
     * {@link #redisScanBatchSize} 預設值
     */
    private static final Integer REDIS_SCAN_BATCH_SIZE_DEFAULT = 30;

    /**
     * redis scan 一次返回數量
     */
    private Integer redisScanBatchSize = REDIS_SCAN_BATCH_SIZE_DEFAULT;

}
