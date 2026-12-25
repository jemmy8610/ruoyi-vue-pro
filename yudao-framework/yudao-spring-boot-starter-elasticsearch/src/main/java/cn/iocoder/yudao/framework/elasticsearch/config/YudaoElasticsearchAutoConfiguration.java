package cn.iocoder.yudao.framework.elasticsearch.config;

import org.dromara.easyes.spring.annotation.EsMapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;

/**
 * Elasticsearch 配置類
 */
@AutoConfiguration
@EsMapperScan("${yudao.info.base-package}.module.*.dal.es") // Easy-ES 會載入掃描範圍內的類，避免掃描整個基礎包
public class YudaoElasticsearchAutoConfiguration {
}
