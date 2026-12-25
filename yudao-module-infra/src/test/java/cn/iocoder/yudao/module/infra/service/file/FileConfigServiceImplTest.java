package cn.iocoder.yudao.module.infra.service.file;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.map.MapUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.config.FileConfigPageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.config.FileConfigSaveReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.file.FileConfigDO;
import cn.iocoder.yudao.module.infra.dal.mysql.file.FileConfigMapper;
import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClient;
import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClientConfig;
import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClientFactory;
import cn.iocoder.yudao.module.infra.framework.file.core.client.local.LocalFileClient;
import cn.iocoder.yudao.module.infra.framework.file.core.client.local.LocalFileClientConfig;
import cn.iocoder.yudao.module.infra.framework.file.core.enums.FileStorageEnum;
import jakarta.annotation.Resource;
import jakarta.validation.Validator;
import lombok.Data;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

import static cn.hutool.core.util.RandomUtil.randomEle;
import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.buildTime;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomLongId;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomPojo;
import static cn.iocoder.yudao.module.infra.enums.ErrorCodeConstants.FILE_CONFIG_DELETE_FAIL_MASTER;
import static cn.iocoder.yudao.module.infra.enums.ErrorCodeConstants.FILE_CONFIG_NOT_EXISTS;
import static cn.iocoder.yudao.module.infra.enums.ErrorCodeConstants.FILE_CONFIG_STORAGE_INVALID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link FileConfigServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import(FileConfigServiceImpl.class)
public class FileConfigServiceImplTest extends BaseDbUnitTest {

    @Resource
    private FileConfigServiceImpl fileConfigService;

    @Resource
    private FileConfigMapper fileConfigMapper;

    @MockitoBean
    private Validator validator;
    @MockitoBean
    private FileClientFactory fileClientFactory;

    @Test
    public void testCreateFileConfig_success() {
        // 準備引數
        Map<String, Object> config = MapUtil.<String, Object>builder().put("basePath", "/yunai")
                .put("domain", "https://www.iocoder.cn").build();
        FileConfigSaveReqVO reqVO = randomPojo(FileConfigSaveReqVO.class,
                o -> o.setStorage(FileStorageEnum.LOCAL.getStorage()).setConfig(config))
                .setId(null); // 避免 id 被賦值

        // 呼叫
        Long fileConfigId = fileConfigService.createFileConfig(reqVO);
        // 斷言
        assertNotNull(fileConfigId);
        // 驗證記錄的屬性是否正確
        FileConfigDO fileConfig = fileConfigMapper.selectById(fileConfigId);
        assertPojoEquals(reqVO, fileConfig, "id", "config");
        assertFalse(fileConfig.getMaster());
        assertEquals("/yunai", ((LocalFileClientConfig) fileConfig.getConfig()).getBasePath());
        assertEquals("https://www.iocoder.cn", ((LocalFileClientConfig) fileConfig.getConfig()).getDomain());
        // 驗證 cache
        assertNull(fileConfigService.getClientCache().getIfPresent(fileConfigId));
    }

    @Test
    public void testUpdateFileConfig_success() {
        // mock 資料
        FileConfigDO dbFileConfig = randomPojo(FileConfigDO.class, o -> o.setStorage(FileStorageEnum.LOCAL.getStorage())
                .setConfig(new LocalFileClientConfig().setBasePath("/yunai").setDomain("https://www.iocoder.cn")));
        fileConfigMapper.insert(dbFileConfig);// @Sql: 先插入出一條存在的資料
        // 準備引數
        FileConfigSaveReqVO reqVO = randomPojo(FileConfigSaveReqVO.class, o -> {
            o.setId(dbFileConfig.getId()); // 設定更新的 ID
            o.setStorage(FileStorageEnum.LOCAL.getStorage());
            Map<String, Object> config = MapUtil.<String, Object>builder().put("basePath", "/yunai2")
                    .put("domain", "https://doc.iocoder.cn").build();
            o.setConfig(config);
        });

        // 呼叫
        fileConfigService.updateFileConfig(reqVO);
        // 驗證是否更新正確
        FileConfigDO fileConfig = fileConfigMapper.selectById(reqVO.getId()); // 取得最新的
        assertPojoEquals(reqVO, fileConfig, "config");
        assertEquals("/yunai2", ((LocalFileClientConfig) fileConfig.getConfig()).getBasePath());
        assertEquals("https://doc.iocoder.cn", ((LocalFileClientConfig) fileConfig.getConfig()).getDomain());
        // 驗證 cache
        assertNull(fileConfigService.getClientCache().getIfPresent(fileConfig.getId()));
    }

    @Test
    public void testUpdateFileConfig_storageNotChanged() {
        // mock 資料
        FileConfigDO dbFileConfig = randomPojo(FileConfigDO.class, o -> o.setStorage(FileStorageEnum.LOCAL.getStorage())
                .setConfig(new LocalFileClientConfig().setBasePath("/yunai").setDomain("https://www.iocoder.cn")));
        fileConfigMapper.insert(dbFileConfig);
        // 準備引數（請求裡的儲存器與原配置不同）
        FileConfigSaveReqVO reqVO = randomPojo(FileConfigSaveReqVO.class, o -> o.setId(dbFileConfig.getId())
                .setStorage(FileStorageEnum.DB.getStorage())
                .setConfig(MapUtil.<String, Object>builder().put("basePath", "/yunai2")
                        .put("domain", "https://doc.iocoder.cn").build()));

        // 呼叫
        fileConfigService.updateFileConfig(reqVO);
        // 斷言：儲存器沿用原值，配置按原儲存器解析
        FileConfigDO fileConfig = fileConfigMapper.selectById(reqVO.getId());
        assertEquals(FileStorageEnum.LOCAL.getStorage(), fileConfig.getStorage());
        assertEquals("/yunai2", ((LocalFileClientConfig) fileConfig.getConfig()).getBasePath());
        assertEquals(reqVO.getName(), fileConfig.getName());
    }

    @Test
    public void testUpdateFileConfig_storageInvalid() {
        // mock 資料（歷史資料：殘留不合法的儲存器）
        FileConfigDO dbFileConfig = randomPojo(FileConfigDO.class, o -> o.setStorage(99)
                .setConfig(new LocalFileClientConfig().setBasePath("/yunai").setDomain("https://www.iocoder.cn")));
        fileConfigMapper.insert(dbFileConfig);
        // 準備引數
        FileConfigSaveReqVO reqVO = randomPojo(FileConfigSaveReqVO.class, o -> o.setId(dbFileConfig.getId())
                .setStorage(FileStorageEnum.LOCAL.getStorage())
                .setConfig(MapUtil.<String, Object>builder().put("basePath", "/yunai2")
                        .put("domain", "https://doc.iocoder.cn").build()));

        // 呼叫，並斷言異常
        assertServiceException(() -> fileConfigService.updateFileConfig(reqVO), FILE_CONFIG_STORAGE_INVALID, 99);
        // 斷言：資料未被修改
        FileConfigDO fileConfig = fileConfigMapper.selectById(dbFileConfig.getId());
        assertEquals(99, fileConfig.getStorage());
        assertEquals(dbFileConfig.getName(), fileConfig.getName());
        assertEquals("/yunai", ((LocalFileClientConfig) fileConfig.getConfig()).getBasePath());
    }

    @Test
    public void testUpdateFileConfig_notExists() {
        // 準備引數
        FileConfigSaveReqVO reqVO = randomPojo(FileConfigSaveReqVO.class);

        // 呼叫, 並斷言異常
        assertServiceException(() -> fileConfigService.updateFileConfig(reqVO), FILE_CONFIG_NOT_EXISTS);
    }

    @Test
    public void testUpdateFileConfigMaster_success() {
        // mock 資料
        FileConfigDO dbFileConfig = randomFileConfigDO().setMaster(false);
        fileConfigMapper.insert(dbFileConfig);// @Sql: 先插入出一條存在的資料
        FileConfigDO masterFileConfig = randomFileConfigDO().setMaster(true);
        fileConfigMapper.insert(masterFileConfig);// @Sql: 先插入出一條存在的資料

        // 呼叫
        fileConfigService.updateFileConfigMaster(dbFileConfig.getId());
        // 斷言資料
        assertTrue(fileConfigMapper.selectById(dbFileConfig.getId()).getMaster());
        assertFalse(fileConfigMapper.selectById(masterFileConfig.getId()).getMaster());
        // 驗證 cache
        assertNull(fileConfigService.getClientCache().getIfPresent(0L));
    }

    @Test
    public void testUpdateFileConfigMaster_notExists() {
        // 呼叫, 並斷言異常
        assertServiceException(() -> fileConfigService.updateFileConfigMaster(randomLongId()), FILE_CONFIG_NOT_EXISTS);
    }

    @Test
    public void testDeleteFileConfig_success() {
        // mock 資料
        FileConfigDO dbFileConfig = randomFileConfigDO().setMaster(false);
        fileConfigMapper.insert(dbFileConfig);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbFileConfig.getId();

        // 呼叫
        fileConfigService.deleteFileConfig(id);
        // 驗證資料不存在了
        assertNull(fileConfigMapper.selectById(id));
        // 驗證 cache
        assertNull(fileConfigService.getClientCache().getIfPresent(id));
    }

    @Test
    public void testDeleteFileConfig_notExists() {
        // 準備引數
        Long id = randomLongId();

        // 呼叫, 並斷言異常
        assertServiceException(() -> fileConfigService.deleteFileConfig(id), FILE_CONFIG_NOT_EXISTS);
    }

    @Test
    public void testDeleteFileConfig_master() {
        // mock 資料
        FileConfigDO dbFileConfig = randomFileConfigDO().setMaster(true);
        fileConfigMapper.insert(dbFileConfig);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbFileConfig.getId();

        // 呼叫, 並斷言異常
        assertServiceException(() -> fileConfigService.deleteFileConfig(id), FILE_CONFIG_DELETE_FAIL_MASTER);
    }

    @Test
    public void testGetFileConfigPage() {
        // mock 資料
        FileConfigDO dbFileConfig = randomFileConfigDO().setName("芋道原始碼")
                .setStorage(FileStorageEnum.LOCAL.getStorage());
        dbFileConfig.setCreateTime(LocalDateTimeUtil.parse("2020-01-23", DatePattern.NORM_DATE_PATTERN));// 等會查詢到
        fileConfigMapper.insert(dbFileConfig);
        // 測試 name 不匹配
        fileConfigMapper.insert(BeanUtils.toBean(dbFileConfig, FileConfigDO.class, copy -> copy.setId(null).setName("原始碼")));
        // 測試 storage 不匹配
        fileConfigMapper.insert(BeanUtils.toBean(dbFileConfig, FileConfigDO.class, copy -> copy.setId(null).setStorage(FileStorageEnum.DB.getStorage())));
        // 測試 createTime 不匹配
        fileConfigMapper.insert(BeanUtils.toBean(dbFileConfig, FileConfigDO.class, copy -> copy.setId(null)
                .setCreateTime(LocalDateTimeUtil.parse("2020-11-23", DatePattern.NORM_DATE_PATTERN))));
        // 準備引數
        FileConfigPageReqVO reqVO = new FileConfigPageReqVO();
        reqVO.setName("芋道");
        reqVO.setStorage(FileStorageEnum.LOCAL.getStorage());
        reqVO.setCreateTime((new LocalDateTime[]{buildTime(2020, 1, 1),
                buildTime(2020, 1, 24)}));

        // 呼叫
        PageResult<FileConfigDO> pageResult = fileConfigService.getFileConfigPage(reqVO);
        // 斷言
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertPojoEquals(dbFileConfig, pageResult.getList().get(0));
    }

    @Test
    public void testFileConfig() throws Exception {
        // mock 資料
        FileConfigDO dbFileConfig = randomFileConfigDO().setMaster(false);
        fileConfigMapper.insert(dbFileConfig);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbFileConfig.getId();
        // mock 獲得 Client
        FileClient fileClient = mock(FileClient.class);
        when(fileClientFactory.getFileClient(eq(id))).thenReturn(fileClient);
        when(fileClient.upload(any(), any(), any())).thenReturn("https://www.iocoder.cn");

        // 呼叫，並斷言
        assertEquals("https://www.iocoder.cn", fileConfigService.testFileConfig(id));
    }

    @Test
    public void testGetFileConfig() {
        // mock 資料
        FileConfigDO dbFileConfig = randomFileConfigDO().setMaster(false);
        fileConfigMapper.insert(dbFileConfig);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbFileConfig.getId();

        // 呼叫，並斷言
        assertPojoEquals(dbFileConfig, fileConfigService.getFileConfig(id));
    }

    @Test
    public void testGetFileClient() {
        // mock 資料
        FileConfigDO fileConfig = randomFileConfigDO().setMaster(false);
        fileConfigMapper.insert(fileConfig);
        // 準備引數
        Long id = fileConfig.getId();
        // mock 獲得 Client
        FileClient fileClient = new LocalFileClient(id, new LocalFileClientConfig());
        when(fileClientFactory.getFileClient(eq(id))).thenReturn(fileClient);

        // 呼叫，並斷言
        assertSame(fileClient, fileConfigService.getFileClient(id));
        // 斷言快取
        verify(fileClientFactory).createOrUpdateFileClient(eq(id), eq(fileConfig.getStorage()),
                eq(fileConfig.getConfig()));
    }

    @Test
    public void testGetMasterFileClient() {
        // mock 資料
        FileConfigDO fileConfig = randomFileConfigDO().setMaster(true);
        fileConfigMapper.insert(fileConfig);
        // 準備引數
        Long id = fileConfig.getId();
        // mock 獲得 Client
        FileClient fileClient = new LocalFileClient(id, new LocalFileClientConfig());
        when(fileClientFactory.getFileClient(eq(fileConfig.getId()))).thenReturn(fileClient);

        // 呼叫，並斷言
        assertSame(fileClient, fileConfigService.getMasterFileClient());
        // 斷言快取
        verify(fileClientFactory).createOrUpdateFileClient(eq(fileConfig.getId()), eq(fileConfig.getStorage()),
                eq(fileConfig.getConfig()));
    }

    @Test
    public void testFileConfigTypeHandler_currentAndLegacyTypes() throws Exception {
        // 準備引數
        FileConfigDO.FileClientConfigTypeHandler handler = new FileConfigDO.FileClientConfigTypeHandler(FileClientConfig.class);
        for (FileStorageEnum storage : FileStorageEnum.values()) {
            FileClientConfig config = storage.getConfigClass().getDeclaredConstructor().newInstance();
            // 呼叫
            String json = handler.toJson(config);
            Object parsedConfig = handler.parse(json);
            String legacyJson = json.replace(config.getClass().getName(), "legacy.package." + config.getClass().getSimpleName());
            Object legacyConfig = handler.parse(legacyJson);

            // 斷言
            assertEquals(config.getClass().getName(), JsonUtils.parseObject(json, "@class", String.class));
            assertEquals(config.getClass(), parsedConfig.getClass());
            assertEquals(config, parsedConfig);
            assertEquals(config, legacyConfig);
        }
    }

    @Test
    public void testFileConfigTypeHandler_rejectsUnregisteredTypeWithoutConstruction() {
        // 準備引數
        FileConfigDO.FileClientConfigTypeHandler handler = new FileConfigDO.FileClientConfigTypeHandler(FileClientConfig.class);
        EmptyFileClientConfig.constructed = 0;
        String json = "{\"@class\":\"" + EmptyFileClientConfig.class.getName() + "\",\"secret\":\"synthetic-secret\"}";

        // 呼叫，並斷言異常
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> handler.parse(json));

        // 斷言
        assertEquals(0, EmptyFileClientConfig.constructed);
        assertFalse(error.getMessage().contains("synthetic-secret"));
    }

    @Test
    public void testFileConfigTypeHandler_rejectsMissingUnknownAndNonConfigType() {
        // 準備引數
        FileConfigDO.FileClientConfigTypeHandler handler = new FileConfigDO.FileClientConfigTypeHandler(FileClientConfig.class);
        for (String json : new String[]{"{}", "{\"@class\":42}", "not-json", "{\"@class\":\"unknown.MissingConfig\"}", "{\"@class\":\"java.lang.String\"}"}) {
            // 呼叫，並斷言異常
            assertThrows(IllegalArgumentException.class, () -> handler.parse(json));
        }
    }

    private FileConfigDO randomFileConfigDO() {
        return randomPojo(FileConfigDO.class).setStorage(randomEle(FileStorageEnum.values()).getStorage())
                .setConfig(new LocalFileClientConfig().setBasePath("/test").setDomain("https://example.invalid"));
    }

    @Data
    public static class EmptyFileClientConfig implements FileClientConfig, Serializable {

        private static int constructed;

        public EmptyFileClientConfig() {
            constructed++;
        }

    }

}
