package cn.iocoder.yudao.module.report.framework.jmreport.config;

import cn.iocoder.yudao.module.report.framework.jmreport.core.service.JmReportAiAssistantDisabledServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.modules.jmreport.ai.service.IJimuAiAssistantService;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.util.ClassUtils;
import org.springframework.util.ObjectUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 積木報表內建 AI 助手的相容處理
 *
 * 積木 boot3 starter 的 JimuAiAutoConfiguration 基於 Spring AI 1.x，條件是 ChatClient 和 OpenAiApi 同時存在。
 * Spring AI 2.x 移除了 OpenAiApi，這個配置被跳過；但積木自身 @ComponentScan 掃描到的 {@link IJimuAiAssistantService} 實現沒有條件，
 * 會因為缺少該配置建立的 Bean 而啟動失敗。
 *
 * 只在上述條件不滿足時，把積木的實現替換為 {@link JmReportAiAssistantDisabledServiceImpl}，也就是積木未配置 AI 時的狀態。
 * 按 BeanDefinition 的類後設資料識別，不載入積木的實現類。條件滿足時不做任何處理。
 *
 * @author 芋道原始碼
 */
@Slf4j
@RequiredArgsConstructor
public class JmReportAiAssistantRegistryPostProcessor implements BeanDefinitionRegistryPostProcessor {

    static final String DISABLED_BEAN_NAME = "jmReportAiAssistantDisabledService";

    private static final String JIMU_PACKAGE_PREFIX = "org.jeecg.";

    /**
     * 積木內建 AI 是否可用，即 JimuAiAutoConfiguration 的 @ConditionalOnClass 是否滿足
     */
    private final boolean jimuAiAvailable;

    public static boolean isJimuAiAvailable(ClassLoader classLoader) {
        return ClassUtils.isPresent("org.springframework.ai.chat.client.ChatClient", classLoader)
                && ClassUtils.isPresent("org.springframework.ai.openai.api.OpenAiApi", classLoader);
    }

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
        if (jimuAiAvailable) {
            return;
        }
        List<String> removedBeanNames = new ArrayList<>();
        for (String beanName : registry.getBeanDefinitionNames()) {
            if (isJimuAiAssistantService(registry.getBeanDefinition(beanName))) {
                registry.removeBeanDefinition(beanName);
                removedBeanNames.add(beanName);
            }
        }
        if (removedBeanNames.isEmpty()) {
            return;
        }
        registry.registerBeanDefinition(DISABLED_BEAN_NAME,
                new RootBeanDefinition(JmReportAiAssistantDisabledServiceImpl.class));
        log.warn("[postProcessBeanDefinitionRegistry][積木報表內建 AI 依賴的 Spring AI 1.x 不可用，" +
                "已將 {} 替換為未配置狀態，普通報表、大屏不受影響]", removedBeanNames);
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
    }

    private static boolean isJimuAiAssistantService(BeanDefinition beanDefinition) {
        if (!(beanDefinition instanceof AnnotatedBeanDefinition)) {
            return false;
        }
        AnnotationMetadata metadata = ((AnnotatedBeanDefinition) beanDefinition).getMetadata();
        return metadata.getClassName().startsWith(JIMU_PACKAGE_PREFIX)
                && ObjectUtils.containsElement(metadata.getInterfaceNames(), IJimuAiAssistantService.class.getName());
    }

}
