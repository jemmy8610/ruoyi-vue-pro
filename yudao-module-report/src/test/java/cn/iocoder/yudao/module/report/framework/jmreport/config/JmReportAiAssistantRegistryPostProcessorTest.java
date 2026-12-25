package cn.iocoder.yudao.module.report.framework.jmreport.config;

import cn.iocoder.yudao.module.report.framework.jmreport.core.service.JmReportAiAssistantDisabledServiceImpl;
import org.jeecg.modules.jmreport.ai.service.IJimuAiAssistantService;
import org.jeecg.modules.jmreport.common.expetion.JimuReportException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.annotation.ClassPathBeanDefinitionScanner;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link JmReportAiAssistantRegistryPostProcessor} 的單元測試
 *
 * @author 芋道原始碼
 */
public class JmReportAiAssistantRegistryPostProcessorTest {

    /**
     * 積木自帶 AI 助手實現的 Bean 名，見其 @Service 註解
     */
    private static final String JIMU_BEAN_NAME = "jimuSpringAiAssistantServiceImpl";

    @Test
    public void testPostProcessBeanDefinitionRegistry_jimuAiUnavailable() {
        DefaultListableBeanFactory registry = scanJimuAiAssistantService();

        new JmReportAiAssistantRegistryPostProcessor(false).postProcessBeanDefinitionRegistry(registry);

        assertFalse(registry.containsBeanDefinition(JIMU_BEAN_NAME));
        assertTrue(registry.containsBeanDefinition(JmReportAiAssistantRegistryPostProcessor.DISABLED_BEAN_NAME));
        IJimuAiAssistantService service = registry.getBean(IJimuAiAssistantService.class);
        assertInstanceOf(JmReportAiAssistantDisabledServiceImpl.class, service);
        assertFalse(service.isConfigured());
        assertThrows(JimuReportException.class, () -> service.callAi("system", "user"));
        assertThrows(JimuReportException.class, () -> service.callAiService("type", "content", "ddl", "extra"));
        assertThrows(JimuReportException.class, () -> service.routeStream("type", Collections.emptyMap()));
    }

    @Test
    public void testPostProcessBeanDefinitionRegistry_jimuAiAvailable() {
        DefaultListableBeanFactory registry = scanJimuAiAssistantService();

        new JmReportAiAssistantRegistryPostProcessor(true).postProcessBeanDefinitionRegistry(registry);

        assertTrue(registry.containsBeanDefinition(JIMU_BEAN_NAME));
        assertFalse(registry.containsBeanDefinition(JmReportAiAssistantRegistryPostProcessor.DISABLED_BEAN_NAME));
    }

    @Test
    public void testIsJimuAiAvailable() {
        // 測試 classpath 有 Spring AI 2.x 的 ChatClient，但不含 Spring AI 1.x 的 OpenAiApi（積木依賴已排除 org.springframework.ai）
        assertFalse(JmReportAiAssistantRegistryPostProcessor.isJimuAiAvailable(getClass().getClassLoader()));
    }

    /**
     * 與積木自身的 @ComponentScan 一樣，按類後設資料掃描出它的 AI 助手實現，不載入實現類
     */
    private static DefaultListableBeanFactory scanJimuAiAssistantService() {
        DefaultListableBeanFactory registry = new DefaultListableBeanFactory();
        ClassPathBeanDefinitionScanner scanner = new ClassPathBeanDefinitionScanner(registry);
        scanner.setIncludeAnnotationConfig(false);
        scanner.scan("org.jeecg.modules.jmreport.ai.service");
        assertTrue(registry.containsBeanDefinition(JIMU_BEAN_NAME));
        return registry;
    }

}
