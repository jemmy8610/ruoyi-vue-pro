package cn.iocoder.yudao.module.infra.framework.file.core.client;

import cn.iocoder.yudao.module.infra.framework.file.core.client.db.DBFileClientConfig;
import cn.iocoder.yudao.module.infra.framework.file.core.client.ftp.FtpFileClientConfig;
import cn.iocoder.yudao.module.infra.framework.file.core.client.local.LocalFileClientConfig;
import cn.iocoder.yudao.module.infra.framework.file.core.client.sftp.SftpFileClientConfig;
import cn.iocoder.yudao.module.infra.framework.file.core.client.s3.S3FileClientConfig;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/**
 * 檔案客戶端的配置
 * 不同實現的客戶端，需要不同的配置，透過子類來定義
 *
 * @author 芋道原始碼
 */
// 型別名沿用完整類名，相容已有資料庫配置；僅允許顯式註冊的配置型別，不按輸入載入任意類。
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "@class")
@JsonSubTypes({
        @JsonSubTypes.Type(value = DBFileClientConfig.class, name = "cn.iocoder.yudao.module.infra.framework.file.core.client.db.DBFileClientConfig"),
        @JsonSubTypes.Type(value = FtpFileClientConfig.class, name = "cn.iocoder.yudao.module.infra.framework.file.core.client.ftp.FtpFileClientConfig"),
        @JsonSubTypes.Type(value = LocalFileClientConfig.class, name = "cn.iocoder.yudao.module.infra.framework.file.core.client.local.LocalFileClientConfig"),
        @JsonSubTypes.Type(value = SftpFileClientConfig.class, name = "cn.iocoder.yudao.module.infra.framework.file.core.client.sftp.SftpFileClientConfig"),
        @JsonSubTypes.Type(value = S3FileClientConfig.class, name = "cn.iocoder.yudao.module.infra.framework.file.core.client.s3.S3FileClientConfig")
})
public interface FileClientConfig {
}
