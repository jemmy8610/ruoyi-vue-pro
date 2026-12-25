package cn.iocoder.yudao.module.infra.service.file;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.resource.ResourceUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.validation.ValidationUtils;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.config.FileConfigPageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.config.FileConfigSaveReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.file.FileConfigDO;
import cn.iocoder.yudao.module.infra.dal.mysql.file.FileConfigMapper;
import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClient;
import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClientConfig;
import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClientFactory;
import cn.iocoder.yudao.module.infra.framework.file.core.enums.FileStorageEnum;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import jakarta.annotation.Resource;
import jakarta.validation.Validator;
import lombok.Getter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.cache.CacheUtils.buildAsyncReloadingCache;
import static cn.iocoder.yudao.module.infra.enums.ErrorCodeConstants.FILE_CONFIG_DELETE_FAIL_MASTER;
import static cn.iocoder.yudao.module.infra.enums.ErrorCodeConstants.FILE_CONFIG_NOT_EXISTS;
import static cn.iocoder.yudao.module.infra.enums.ErrorCodeConstants.FILE_CONFIG_STORAGE_INVALID;

/**
 * 檔案設定 Service 實現類
 *
 * @author 芋道原始碼
 */
@Service
@Validated
public class FileConfigServiceImpl implements FileConfigService {

    private static final Long CACHE_MASTER_ID = 0L;

    /**
     * {@link FileClient} 快取，透過它非同步重新整理 fileClientFactory
     */
    @Getter
    private final LoadingCache<Long, FileClient> clientCache = buildAsyncReloadingCache(Duration.ofSeconds(10L),
            new CacheLoader<Long, FileClient>() {

                @Override
                public FileClient load(Long id) {
                    FileConfigDO config = ObjUtil.equals(CACHE_MASTER_ID, id) ?
                            fileConfigMapper.selectByMaster() : fileConfigMapper.selectById(id);
                    if (config != null) {
                        fileClientFactory.createOrUpdateFileClient(config.getId(), config.getStorage(), config.getConfig());
                    }
                    return fileClientFactory.getFileClient(null == config ? id : config.getId());
                }

            });

    @Resource
    private FileClientFactory fileClientFactory;

    @Resource
    private FileConfigMapper fileConfigMapper;

    @Resource
    private Validator validator;

    @Override
    public Long createFileConfig(FileConfigSaveReqVO createReqVO) {
        // 1. 構建檔案設定：config 不能按同名欄位複製，需要按儲存器解析成對應的配置類並驗證
        FileConfigDO fileConfig = new FileConfigDO().setId(createReqVO.getId())
                .setName(createReqVO.getName()).setStorage(createReqVO.getStorage()).setRemark(createReqVO.getRemark())
                .setConfig(parseClientConfig(createReqVO.getStorage(), createReqVO.getConfig()))
                .setMaster(false); // 預設非 master

        // 2. 儲存檔案設定
        fileConfigMapper.insert(fileConfig);
        return fileConfig.getId();
    }

    @Override
    public void updateFileConfig(FileConfigSaveReqVO updateReqVO) {
        // 驗證存在
        FileConfigDO config = validateFileConfigExists(updateReqVO.getId());
        // 更新：儲存器不允許修改，沿用原值，保證 config 與 storage 的型別一致（執行期客戶端只會重新整理原例項）
        FileConfigDO updateObj = new FileConfigDO().setId(updateReqVO.getId())
                .setName(updateReqVO.getName()).setRemark(updateReqVO.getRemark())
                .setStorage(config.getStorage())
                .setConfig(parseClientConfig(config.getStorage(), updateReqVO.getConfig()));
        fileConfigMapper.updateById(updateObj);

        // 清空快取
        clearCache(config.getId(), config.getMaster());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateFileConfigMaster(Long id) {
        // 驗證存在
        validateFileConfigExists(id);
        // 更新其它為非 master
        fileConfigMapper.updateBatch(new FileConfigDO().setMaster(false));
        // 更新
        fileConfigMapper.updateById(new FileConfigDO().setId(id).setMaster(true));

        // 清空快取
        clearCache(null, true);
    }

    /**
     * 按儲存器解析並驗證客戶端配置
     *
     * 歷史資料可能殘留不合法的儲存器，此時丟擲 FILE_CONFIG_STORAGE_INVALID。
     * 配置不滿足儲存器對應配置類的驗證規則時，丟擲引數驗證異常。
     *
     * @param storage 儲存器
     * @param config  前端提交的配置
     * @return 儲存器對應的客戶端配置
     */
    private FileClientConfig parseClientConfig(Integer storage, Map<String, Object> config) {
        // 取得配置類（歷史資料可能殘留不合法的儲存器，明確報錯，避免 NPE）
        FileStorageEnum storageEnum = FileStorageEnum.getByStorage(storage);
        if (storageEnum == null) {
            throw exception(FILE_CONFIG_STORAGE_INVALID, storage);
        }
        FileClientConfig clientConfig = JsonUtils.parseObject2(JsonUtils.toJsonString(config), storageEnum.getConfigClass());
        // 引數驗證
        ValidationUtils.validate(validator, clientConfig);
        return clientConfig;
    }

    @Override
    public void deleteFileConfig(Long id) {
        // 驗證存在
        FileConfigDO config = validateFileConfigExists(id);
        if (Boolean.TRUE.equals(config.getMaster())) {
            throw exception(FILE_CONFIG_DELETE_FAIL_MASTER);
        }
        // 刪除
        fileConfigMapper.deleteById(id);

        // 清空快取
        clearCache(id, config.getMaster());
    }

    @Override
    public void deleteFileConfigList(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        // 驗證是否有主設定
        List<FileConfigDO> configs = fileConfigMapper.selectByIds(ids);
        for (FileConfigDO config : configs) {
            if (Boolean.TRUE.equals(config.getMaster())) {
                throw exception(FILE_CONFIG_DELETE_FAIL_MASTER);
            }
        }

        // 批次刪除
        fileConfigMapper.deleteByIds(ids);

        // 清空快取
        ids.forEach(id -> clearCache(id, false));
    }

    /**
     * 清空指定檔案設定
     *
     * @param id     配置編號
     * @param master 是否主設定
     */
    private void clearCache(Long id, Boolean master) {
        if (id != null) {
            clientCache.invalidate(id);
        }
        if (Boolean.TRUE.equals(master)) {
            clientCache.invalidate(CACHE_MASTER_ID);
        }
    }

    private FileConfigDO validateFileConfigExists(Long id) {
        FileConfigDO config = fileConfigMapper.selectById(id);
        if (config == null) {
            throw exception(FILE_CONFIG_NOT_EXISTS);
        }
        return config;
    }

    @Override
    public FileConfigDO getFileConfig(Long id) {
        return fileConfigMapper.selectById(id);
    }

    @Override
    public PageResult<FileConfigDO> getFileConfigPage(FileConfigPageReqVO pageReqVO) {
        return fileConfigMapper.selectPage(pageReqVO);
    }

    @Override
    public String testFileConfig(Long id) throws Exception {
        // 驗證存在
        validateFileConfigExists(id);
        // 上傳檔案
        byte[] content = ResourceUtil.readBytes("file/erweima.jpg");
        return getFileClient(id).upload(content, "public" + StrUtil.SLASH + IdUtil.fastSimpleUUID() + ".jpg", "image/jpeg");
    }

    @Override
    public FileClient getFileClient(Long id) {
        return clientCache.getUnchecked(id);
    }

    @Override
    public FileClient getMasterFileClient() {
        return clientCache.getUnchecked(CACHE_MASTER_ID);
    }

}
