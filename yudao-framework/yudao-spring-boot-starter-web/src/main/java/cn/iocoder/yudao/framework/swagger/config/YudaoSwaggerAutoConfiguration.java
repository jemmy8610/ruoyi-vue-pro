package cn.iocoder.yudao.framework.swagger.config;

import com.github.xiaoymin.knife4j.spring.configuration.Knife4jAutoConfiguration;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiBuilderCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.customizers.ServerBaseUrlCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.providers.JavadocProvider;
import org.springdoc.core.service.OpenAPIService;
import org.springdoc.core.service.SecurityService;
import org.springdoc.core.utils.PropertyResolverUtils;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils.HEADER_TENANT_ID;

/**
 * Swagger 自動配置類，基於 OpenAPI + Springdoc 實現。
 *
 * 友情提示：
 * 1. Springdoc 文件地址：<a href="https://github.com/springdoc/springdoc-openapi">倉庫</a>
 * 2. Swagger 規範，於 2015 更名為 OpenAPI 規範，本質是一個東西
 *
 * @author 芋道原始碼
 */
@AutoConfiguration(before = Knife4jAutoConfiguration.class) // before 原因，保證覆寫的 Knife4jOpenApiCustomizer 先生效！相關 https://github.com/YunaiV/ruoyi-vue-pro/issues/954 討論
@ConditionalOnClass({OpenAPI.class})
@EnableConfigurationProperties(SwaggerProperties.class)
@ConditionalOnProperty(prefix = "springdoc.api-docs", name = "enabled", havingValue = "true", matchIfMissing = true) // 設定為 false 時，禁用
@Import(Knife4jOpenApiCustomizer.class)
public class YudaoSwaggerAutoConfiguration {

    // ========== 全域性 OpenAPI 配置 ==========

    @Bean
    public OpenAPI createApi(SwaggerProperties properties) {
        Map<String, SecurityScheme> securitySchemas = buildSecuritySchemes();
        OpenAPI openAPI = new OpenAPI()
                // 介面資訊
                .info(buildInfo(properties))
                // 介面安全配置
                .components(new Components().securitySchemes(securitySchemas))
                .addSecurityItem(new SecurityRequirement().addList(HttpHeaders.AUTHORIZATION));
        securitySchemas.keySet().forEach(key -> openAPI.addSecurityItem(new SecurityRequirement().addList(key)));
        return openAPI;
    }

    /**
     * API 摘要資訊
     */
    private Info buildInfo(SwaggerProperties properties) {
        return new Info()
                .title(properties.getTitle())
                .description(properties.getDescription())
                .version(properties.getVersion())
                .contact(new Contact().name(properties.getAuthor()).url(properties.getUrl()).email(properties.getEmail()))
                .license(new License().name(properties.getLicense()).url(properties.getLicenseUrl()));
    }

    /**
     * 安全模式，這裡配置透過請求頭 Authorization 傳遞 token 引數
     */
    private Map<String, SecurityScheme> buildSecuritySchemes() {
        Map<String, SecurityScheme> securitySchemes = new HashMap<>();
        SecurityScheme securityScheme = new SecurityScheme()
                .type(SecurityScheme.Type.APIKEY) // 型別
                .name(HttpHeaders.AUTHORIZATION) // 請求頭的 name
                .in(SecurityScheme.In.HEADER); // token 所在位置
        securitySchemes.put(HttpHeaders.AUTHORIZATION, securityScheme);
        return securitySchemes;
    }

    /**
     * 自定義 OpenAPI 處理器
     */
    @Bean
    @Primary // 目的：以我們建立的 OpenAPIService Bean 為主，避免一鍵改包後，啟動報錯！
    public OpenAPIService openApiBuilder(Optional<OpenAPI> openAPI,
                                         SecurityService securityParser,
                                         SpringDocConfigProperties springDocConfigProperties,
                                         PropertyResolverUtils propertyResolverUtils,
                                         Optional<List<OpenApiBuilderCustomizer>> openApiBuilderCustomizers,
                                         Optional<List<ServerBaseUrlCustomizer>> serverBaseUrlCustomizers,
                                         Optional<JavadocProvider> javadocProvider) {
        return new OpenAPIService(openAPI, securityParser, springDocConfigProperties,
                propertyResolverUtils, openApiBuilderCustomizers, serverBaseUrlCustomizers, javadocProvider);
    }

    // ========== 分組 OpenAPI 配置 ==========

    /**
     * 所有模組的 API 分組
     */
    @Bean
    public GroupedOpenApi allGroupedOpenApi() {
        return buildGroupedOpenApi("all", "");
    }

    public static GroupedOpenApi buildGroupedOpenApi(String group) {
        return buildGroupedOpenApi(group, group);
    }

    public static GroupedOpenApi buildGroupedOpenApi(String group, String path) {
        return GroupedOpenApi.builder()
                .group(group)
                .pathsToMatch("/admin-api/" + path + "/**", "/app-api/" + path + "/**")
                .addOperationCustomizer((operation, handlerMethod) -> operation
                        .addParametersItem(buildTenantHeaderParameter())
                        .addParametersItem(buildSecurityHeaderParameter()))
                .addOperationCustomizer(buildOperationIdCustomizer())
                .build();
    }

    /**
     * 構建 Tenant 租戶編號請求頭引數
     *
     * @return 多租戶引數
     */
    private static Parameter buildTenantHeaderParameter() {
        return new Parameter()
                .name(HEADER_TENANT_ID) // header 名
                .description("租戶編號") // 描述
                .in(String.valueOf(SecurityScheme.In.HEADER)) // 請求 header
                .schema(new IntegerSchema()._default(1L).name(HEADER_TENANT_ID).description("租戶編號")); // 預設：使用租戶編號為 1
    }

    /**
     * 構建 Authorization 認證請求頭引數
     *
     * 解決 Knife4j <a href="https://gitee.com/xiaoym/knife4j/issues/I69QBU">Authorize 未生效，請求header裡未包含引數</a>
     *
     * @return 認證引數
     */
    private static Parameter buildSecurityHeaderParameter() {
        return new Parameter()
                .name(HttpHeaders.AUTHORIZATION) // header 名
                .description("認證 Token") // 描述
                .in(String.valueOf(SecurityScheme.In.HEADER)) // 請求 header
                .schema(new StringSchema()._default("Bearer test1").name(HEADER_TENANT_ID).description("認證 Token")); // 預設：使用使用者編號為 1
    }

    /**
     * 核心：自定義OperationId生成規則，組合「類名字首 + 方法名」
     *
     * @see <a href="https://github.com/YunaiV/ruoyi-vue-pro/issues/957">app-api 字首不生效，都是使用 admin-api</a>
     */
    private static OperationCustomizer buildOperationIdCustomizer() {
        return (operation, handlerMethod) -> {
            // 1. 取得控制器類名（如 UserController）
            String className = handlerMethod.getBeanType().getSimpleName();
            // 2. 提取類名字首（去除 Controller 字尾，如 UserController -> User）
            String classPrefix = className.replaceAll("Controller$", "");
            // 3. 取得方法名（如 list）
            String methodName = handlerMethod.getMethod().getName();
            // 4. 組合生成 operationId（如 User_list）
            String operationId = classPrefix + "_" + methodName;
            // 5. 設定自定義 operationId
            operation.setOperationId(operationId);
            return operation;
        };
    }

}

