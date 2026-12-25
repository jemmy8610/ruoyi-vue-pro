package cn.iocoder.yudao.module.infra.framework.file.core.client.local;

import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClientConfig;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

import jakarta.validation.constraints.NotEmpty;

/**
 * 本地檔案客戶端的配置類
 *
 * @author 芋道原始碼
 */
@Data
public class LocalFileClientConfig implements FileClientConfig {

    /**
     * 基礎路徑
     */
    @NotEmpty(message = "基礎路徑不能為空")
    private String basePath;

    /**
     * 自定義域名
     */
    @NotEmpty(message = "domain 不能為空")
    @URL(message = "domain 必須是 URL 格式")
    private String domain;

}
