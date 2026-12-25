package cn.iocoder.yudao.framework.security.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Collections;
import java.util.List;

@ConfigurationProperties(prefix = "yudao.security")
@Validated
@Data
public class SecurityProperties {

    /**
     * HTTP 請求時，訪問權杖的請求 Header
     */
    @NotEmpty(message = "Token Header 不能為空")
    private String tokenHeader = "Authorization";
    /**
     * HTTP 請求時，訪問權杖的請求引數
     *
     * 初始目的：解決 WebSocket 無法透過 header 傳參，只能透過 token 引數拼接
     */
    @NotEmpty(message = "Token Parameter 不能為空")
    private String tokenParameter = "token";

    /**
     * mock 模式的開關
     */
    @NotNull(message = "mock 模式的開關不能為空")
    private Boolean mockEnable = false;
    /**
     * mock 模式的金鑰
     * 一定要配置金鑰，保證安全性
     */
    @NotEmpty(message = "mock 模式的金鑰不能為空") // 這裡設定了一個預設值，因為實際上只有 mockEnable 為 true 時才需要配置。
    private String mockSecret = "test";

    /**
     * 免登入的 URL 列表
     */
    private List<String> permitAllUrls = Collections.emptyList();

    /**
     * PasswordEncoder 加密複雜度，越高開銷越大
     */
    private Integer passwordEncoderLength = 4;
}
