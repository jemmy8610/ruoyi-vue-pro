package cn.iocoder.yudao.module.infra.framework.file.core.client;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.util.http.HttpUtils;
import lombok.extern.slf4j.Slf4j;

/**
 * 檔案客戶端的抽象類，提供範本方法，減少子類的冗餘程式碼
 *
 * @author 芋道原始碼
 */
@Slf4j
public abstract class AbstractFileClient<Config extends FileClientConfig> implements FileClient {

    /**
     * 配置編號
     */
    private final Long id;
    /**
     * 檔案設定
     */
    protected Config config;
    /**
     * 原始的檔案設定
     *
     * 原因：{@link #config} 可能被子類所修改，無法用於判斷配置是否變更
     * @link <a href="https://t.zsxq.com/29wkW">相關案例</a>
     */
    private Config originalConfig;

    public AbstractFileClient(Long id, Config config) {
        this.id = id;
        this.config = config;
        this.originalConfig = config;
    }

    /**
     * 初始化
     */
    public final void init() {
        doInit();
        log.debug("[init][配置({}) 初始化完成]", config);
    }

    /**
     * 自定義初始化
     */
    protected abstract void doInit();

    public final void refresh(Config config) {
        // 判斷是否更新
        if (config.equals(this.originalConfig)) {
            return;
        }
        log.info("[refresh][配置({})發生變化，重新初始化]", config);
        this.config = config;
        this.originalConfig = config;
        // 初始化
        this.init();
    }

    @Override
    public Long getId() {
        return id;
    }

    /**
     * 格式化檔案的 URL 訪問地址
     * 使用場景：local、ftp、db，透過 FileController 的 getFile 來取得檔案內容
     *
     * @param domain 自定義域名
     * @param path 檔案路徑
     * @return URL 訪問地址
     */
    protected String formatFileUrl(String domain, String path) {
        return StrUtil.format("{}/admin-api/infra/file/{}/get/{}", domain, getId(), HttpUtils.encodeUrlPath(path));
    }

}
