package cn.iocoder.yudao.module.infra.framework.file.core.client.ftp;

import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClientConfig;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

/**
 * Ftp 檔案客戶端的配置類
 *
 * @author 芋道原始碼
 */
@Data
public class FtpFileClientConfig implements FileClientConfig {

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

    /**
     * 主機地址
     */
    @NotEmpty(message = "host 不能為空")
    private String host;
    /**
     * 主機埠
     */
    @NotNull(message = "port 不能為空")
    private Integer port;
    /**
     * 使用者名稱
     */
    @NotEmpty(message = "使用者名稱不能為空")
    private String username;
    /**
     * 密碼
     */
    @NotEmpty(message = "密碼不能為空")
    private String password;
    /**
     * 連線模式
     *
     * 使用 {@link  cn.hutool.extra.ftp.FtpMode} 對應的字串
     */
    @NotEmpty(message = "連線模式不能為空")
    private String mode;

}
