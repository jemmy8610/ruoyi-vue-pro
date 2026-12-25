package cn.iocoder.yudao.framework.web.config;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@ConfigurationProperties(prefix = "yudao.web")
@Validated
@Data
public class WebProperties {

    @NotNull(message = "APP API 不能為空")
    @Valid
    private Api appApi = new Api("/app-api", "**.controller.app.**");
    @NotNull(message = "Admin API 不能為空")
    @Valid
    private Api adminApi = new Api("/admin-api", "**.controller.admin.**");

    @NotNull(message = "Admin UI 不能為空")
    @Valid
    private Ui adminUi;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Api {

        /**
         * API 字首，實現所有 Controller 提供的 RESTFul API 的統一字首
         *
         *
         * 意義：透過該字首，避免 Swagger、Actuator 意外透過 Nginx 暴露出來給外部，帶來安全性問題
         *      這樣，Nginx 只需要配置轉發到 /api/* 的所有介面即可。
         *
         * @see YudaoWebAutoConfiguration#configurePathMatch(PathMatchConfigurer)
         */
        @NotEmpty(message = "API 字首不能為空")
        private String prefix;

        /**
         * Controller 所在包的 Ant 路徑規則
         *
         * 主要目的是，給該 Controller 設定指定的 {@link #prefix}
         */
        @NotEmpty(message = "Controller 所在包不能為空")
        private String controller;

    }

    @Data
    public static class Ui {

        /**
         * 訪問地址
         */
        private String url;

    }

}
