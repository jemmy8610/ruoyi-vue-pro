package cn.iocoder.yudao.module.infra.framework.file.core.client;

import cn.iocoder.yudao.module.infra.framework.file.core.enums.FileStorageEnum;

public interface FileClientFactory {

    /**
     * 獲得檔案客戶端
     *
     * @param configId 配置編號
     * @return 檔案客戶端
     */
    FileClient getFileClient(Long configId);

    /**
     * 建立檔案客戶端
     *
     * @param configId 配置編號
     * @param storage 儲存器的列舉 {@link FileStorageEnum}
     * @param config 檔案設定
     */
    <Config extends FileClientConfig> void createOrUpdateFileClient(Long configId, Integer storage, Config config);

}
