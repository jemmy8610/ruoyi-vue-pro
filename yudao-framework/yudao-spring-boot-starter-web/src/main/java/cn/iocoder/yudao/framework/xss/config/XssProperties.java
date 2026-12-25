package cn.iocoder.yudao.framework.xss.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.Collections;
import java.util.List;

/**
 * Xss 配置屬性
 *
 * @author 芋道原始碼
 */
@ConfigurationProperties(prefix = "yudao.xss")
@Validated
@Data
public class XssProperties {

    /**
     * 是否開啟，預設為 true
     */
    private boolean enable = true;
    /**
     * 需要排除的 URL，預設為空
     */
    private List<String> excludeUrls = Collections.emptyList();

}
