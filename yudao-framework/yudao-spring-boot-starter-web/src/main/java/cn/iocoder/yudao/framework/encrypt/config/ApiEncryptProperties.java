package cn.iocoder.yudao.framework.encrypt.config;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * HTTP API 加解密配置
 *
 * @author 芋道原始碼
 */
@ConfigurationProperties(prefix = "yudao.api-encrypt")
@Validated
@Data
public class ApiEncryptProperties {

    /**
     * 是否開啟
     */
    @NotNull(message = "是否開啟不能為空")
    private Boolean enable;

    /**
     * 請求頭（響應頭）名稱
     *
     * 1. 如果該請求頭非空，則表示請求引數已被「前端」加密，「後端」需要解密
     * 2. 如果該響應頭非空，則表示響應結果已被「後端」加密，「前端」需要解密
     */
    @NotEmpty(message = "請求頭（響應頭）名稱不能為空")
    private String header = "X-Api-Encrypt";

    /**
     * 對稱加密演算法，用於請求/響應的加解密
     *
     * 目前支援
     * 【對稱加密】：
     *      1. {@link cn.hutool.crypto.symmetric.SymmetricAlgorithm#AES}
     *      2. {@link cn.hutool.crypto.symmetric.SM4#ALGORITHM_NAME} （需要自己二次開發，成本低）
     * 【非對稱加密】
     *      1. {@link cn.hutool.crypto.asymmetric.AsymmetricAlgorithm#RSA}
     *      2. {@link cn.hutool.crypto.asymmetric.SM2} （需要自己二次開發，成本低）
     *
     * @see <a href="https://help.aliyun.com/zh/ssl-certificate/what-are-a-public-key-and-a-private-key">什麼是公鑰和私鑰？</a>
     */
    @NotEmpty(message = "對稱加密演算法不能為空")
    private String algorithm;

    /**
     * 請求的解密金鑰
     *
     * 注意：
     * 1. 如果是【對稱加密】時，它「後端」對應的是“金鑰”。對應的，「前端」也對應的也是“金鑰”。
     * 2. 如果是【非對稱加密】時，它「後端」對應的是“私鑰”。對應的，「前端」對應的是“公鑰”。（重要！！！）
     */
    @NotEmpty(message = "請求的解密金鑰不能為空")
    private String requestKey;

    /**
     * 響應的加密金鑰
     *
     * 注意：
     * 1. 如果是【對稱加密】時，它「後端」對應的是“金鑰”。對應的，「前端」也對應的也是“金鑰”。
     * 2. 如果是【非對稱加密】時，它「後端」對應的是“公鑰”。對應的，「前端」對應的是“私鑰”。（重要！！！）
     */
    @NotEmpty(message = "響應的加密金鑰不能為空")
    private String responseKey;

}
