package cn.iocoder.yudao.framework.swagger.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import jakarta.validation.constraints.NotEmpty;

/**
 * Swagger 配置屬性
 *
 * @author 芋道原始碼
 */
@ConfigurationProperties("yudao.swagger")
@Data
public class SwaggerProperties {

    /**
     * 標題
     */
    @NotEmpty(message = "標題不能為空")
    private String title;
    /**
     * 描述
     */
    @NotEmpty(message = "描述不能為空")
    private String description;
    /**
     * 作者
     */
    @NotEmpty(message = "作者不能為空")
    private String author;
    /**
     * 版本
     */
    @NotEmpty(message = "版本不能為空")
    private String version;
    /**
     * url
     */
    @NotEmpty(message = "掃描的 package 不能為空")
    private String url;
    /**
     * email
     */
    @NotEmpty(message = "掃描的 email 不能為空")
    private String email;

    /**
     * license
     */
    @NotEmpty(message = "掃描的 license 不能為空")
    private String license;

    /**
     * license-url
     */
    @NotEmpty(message = "掃描的 license-url 不能為空")
    private String licenseUrl;

}
