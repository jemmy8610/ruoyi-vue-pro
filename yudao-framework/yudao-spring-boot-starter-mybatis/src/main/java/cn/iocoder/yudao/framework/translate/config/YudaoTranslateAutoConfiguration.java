package cn.iocoder.yudao.framework.translate.config;

import cn.iocoder.yudao.framework.translate.core.TranslateUtils;
import org.dromara.trans.config.EasyTransMybatisPlusConfig;
import org.dromara.trans.config.TransServiceConfig;
import org.dromara.trans.service.impl.TransService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;

// 解決 Easy-Trans 自動配置順序問題，詳見 https://t.zsxq.com/nX3vi
@AutoConfiguration(after = {
        EasyTransMybatisPlusConfig.class,
        TransServiceConfig.class
})
public class YudaoTranslateAutoConfiguration {

    @Bean
    @ConditionalOnBean(TransService.class)
    @SuppressWarnings("InstantiationOfUtilityClass")
    public TranslateUtils translateUtils(TransService transService) {
        TranslateUtils.init(transService);
        return new TranslateUtils();
    }

}
