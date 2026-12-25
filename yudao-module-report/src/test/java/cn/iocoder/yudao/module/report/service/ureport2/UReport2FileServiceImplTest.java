package cn.iocoder.yudao.module.report.service.ureport2;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.util.MyBatisUtils;
import cn.iocoder.yudao.framework.tenant.config.TenantProperties;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.db.TenantDatabaseInterceptor;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.report.controller.admin.ureport2.vo.UReport2FilePageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ureport2.vo.UReport2FileSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ureport2.UReport2FileDO;
import cn.iocoder.yudao.module.report.dal.mysql.ureport2.UReport2FileMapper;
import cn.iocoder.yudao.module.report.dal.redis.ureport2.UReport2FileVersionRedisDAO;
import cn.iocoder.yudao.module.report.framework.ureport2.core.cache.UReport2ReportDefinitionCache;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.bstek.ureport.definition.ReportDefinition;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.UREPORT2_FILE_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link UReport2FileServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import({UReport2FileServiceImpl.class, UReport2ReportDefinitionCache.class,
        UReport2FileServiceImplTest.TenantTestConfiguration.class})
public class UReport2FileServiceImplTest extends BaseDbUnitTest {

    private static final Long TENANT_ID = 2L;
    private static final Long OTHER_TENANT_ID = 3L;
    private static final String NAME = "demo.ureport.xml";
    private static final String FILE = "db:" + NAME;
    private static final String VERSION = "test-version";

    /**
     * 多租戶的測試配置：為 MyBatis Plus 增加租戶外掛，按租戶隔離範本
     *
     * @author 芋道原始碼
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class TenantTestConfiguration {

        @Bean
        static BeanPostProcessor tenantMybatisPlusInterceptorPostProcessor() {
            return new BeanPostProcessor() {

                @Override
                public Object postProcessBeforeInitialization(Object bean, String beanName) {
                    if (bean instanceof MybatisPlusInterceptor) {
                        TenantLineInnerInterceptor inner = new TenantLineInnerInterceptor(
                                new TenantDatabaseInterceptor(new TenantProperties()));
                        MyBatisUtils.addInterceptor((MybatisPlusInterceptor) bean, inner, 0);
                    }
                    return bean;
                }

            };
        }

    }

    @Resource
    private UReport2FileServiceImpl ureport2FileService;

    @Resource
    private UReport2FileMapper ureport2FileMapper;

    @MockitoBean
    private UReport2FileVersionRedisDAO ureport2FileVersionRedisDAO;

    @Resource
    private UReport2ReportDefinitionCache reportDefinitionCache;

    @BeforeEach
    public void setUp() {
        TenantContextHolder.setTenantId(TENANT_ID);
        // mock 版本號
        when(ureport2FileVersionRedisDAO.refresh(anyLong(), anyString())).thenReturn(VERSION);
        clearReportDefinitionCache();
    }

    @AfterEach
    public void tearDown() {
        clearReportDefinitionCache();
        TenantContextHolder.clear();
    }

    /**
     * 清理測試用到的範本快取：快取是 Spring 容器中的單例，各測試之間共享，部分測試會保留其它租戶的快取
     */
    private void clearReportDefinitionCache() {
        TenantUtils.execute(TENANT_ID, () -> reportDefinitionCache.onFileDeleted(FILE));
        TenantUtils.execute(OTHER_TENANT_ID, () -> reportDefinitionCache.onFileDeleted(FILE));
        UReport2ReportDefinitionCache.clearPendingVersions();
    }

    @Test
    public void testSaveFile_create() {
        // 呼叫
        String version = ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>中文</ureport>"));
        // 斷言
        assertEquals(VERSION, version);
        UReport2FileDO file = ureport2FileMapper.selectByName(NAME);
        assertNotNull(file);
        assertEquals("<ureport>中文</ureport>", file.getContent());
        assertEquals(TENANT_ID, file.getTenantId());
        // 斷言：按目前租戶、包含儲存字首的範本名稱，釋出版本號
        verify(ureport2FileVersionRedisDAO).refresh(eq(TENANT_ID), eq(FILE));
    }

    @Test
    public void testSaveFile_update() {
        // mock 資料
        ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>v1</ureport>"));
        Long id = ureport2FileMapper.selectByName(NAME).getId();

        // 呼叫
        ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>v2</ureport>"));
        // 斷言：更新原記錄，不新增
        assertEquals(1L, ureport2FileMapper.selectCount());
        UReport2FileDO file = ureport2FileMapper.selectById(id);
        assertEquals("<ureport>v2</ureport>", file.getContent());
    }

    @Test
    public void testSaveFile_trailingSpaceAlias() {
        // mock 資料：透過帶尾部空格的別名儲存
        ureport2FileService.saveFile(buildSaveReqVO(NAME + "  ", "<ureport>v1</ureport>"));

        // 呼叫：透過原名稱儲存
        ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>v2</ureport>"));
        // 斷言：規範化為同一個名稱，只有一條記錄
        assertEquals(1L, ureport2FileMapper.selectCount());
        assertEquals(NAME, ureport2FileMapper.selectByName(NAME).getName());
        assertEquals("<ureport>v2</ureport>", ureport2FileService.getFileByName(NAME + " ").getContent());

        // 呼叫：透過別名刪除
        ureport2FileService.deleteFileByName(NAME + " ");
        // 斷言：原名稱也查詢不到，並且版本號都按規範化後的名稱釋出
        assertNull(ureport2FileService.getFileByName(NAME));
        verify(ureport2FileVersionRedisDAO, times(3)).refresh(eq(TENANT_ID), eq(FILE));
    }

    @Test
    public void testSaveFile_sameNameInOtherTenant() {
        // mock 資料：其它租戶已有同名範本
        TenantUtils.execute(OTHER_TENANT_ID, () -> ureport2FileService.saveFile(
                buildSaveReqVO(NAME, "<ureport>other</ureport>")));

        // 呼叫：目前租戶儲存同名範本
        ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>mine</ureport>"));
        // 斷言：各自獨立，互不覆蓋
        assertEquals("<ureport>mine</ureport>", ureport2FileService.getFileByName(NAME).getContent());
        assertEquals("<ureport>other</ureport>", TenantUtils.execute(OTHER_TENANT_ID,
                () -> ureport2FileService.getFileByName(NAME).getContent()));
        assertEquals(2L, TenantUtils.executeIgnore(() -> ureport2FileMapper.selectCount()));
    }

    @Test
    public void testGetFileList() {
        // mock 資料
        ureport2FileService.saveFile(buildSaveReqVO("b.ureport.xml", "<ureport>b</ureport>"));
        ureport2FileService.saveFile(buildSaveReqVO("a.ureport.xml", "<ureport>a</ureport>"));
        TenantUtils.execute(OTHER_TENANT_ID, () -> ureport2FileService.saveFile(
                buildSaveReqVO("c.ureport.xml", "<ureport>c</ureport>")));

        // 呼叫
        List<UReport2FileDO> list = ureport2FileService.getFileList();
        // 斷言：只返回目前租戶，按名稱排序，不查詢範本內容
        assertEquals(2, list.size());
        assertEquals("a.ureport.xml", list.get(0).getName());
        assertEquals("b.ureport.xml", list.get(1).getName());
        assertNull(list.get(0).getContent());
        assertNotNull(list.get(0).getUpdateTime());
    }

    @Test
    public void testGetFilePage() {
        // mock 資料：目前租戶
        ureport2FileService.saveFile(buildSaveReqVO("demo-a.ureport.xml", "<ureport>a</ureport>"));
        ureport2FileService.saveFile(buildSaveReqVO("other.ureport.xml", "<ureport>other</ureport>"));
        ureport2FileService.saveFile(buildSaveReqVO("demo-b.ureport.xml", "<ureport>b</ureport>"));
        // mock 資料：已刪除的範本、其它租戶的範本，都不返回
        ureport2FileService.saveFile(buildSaveReqVO("demo-deleted.ureport.xml", "<ureport>deleted</ureport>"));
        ureport2FileService.deleteFileByName("demo-deleted.ureport.xml");
        TenantUtils.execute(OTHER_TENANT_ID, () -> ureport2FileService.saveFile(
                buildSaveReqVO("demo-c.ureport.xml", "<ureport>c</ureport>")));
        // 準備引數
        UReport2FilePageReqVO reqVO = new UReport2FilePageReqVO();
        reqVO.setName("demo");
        reqVO.setPageNo(1);
        reqVO.setPageSize(1);

        // 呼叫：第一頁
        PageResult<UReport2FileDO> pageResult = ureport2FileService.getFilePage(reqVO);
        // 斷言：按名稱模糊匹配，只返回目前租戶未刪除的範本；按編號倒序，不查詢範本內容
        assertEquals(2L, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        UReport2FileDO file = pageResult.getList().get(0);
        assertEquals("demo-b.ureport.xml", file.getName());
        assertNull(file.getContent());
        assertNotNull(file.getCreateTime());
        assertNotNull(file.getUpdateTime());

        // 呼叫：第二頁
        reqVO.setPageNo(2);
        pageResult = ureport2FileService.getFilePage(reqVO);
        // 斷言
        assertEquals(2L, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertEquals("demo-a.ureport.xml", pageResult.getList().get(0).getName());
    }

    @Test
    public void testDeleteFileByName_success() {
        // mock 資料
        ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>v1</ureport>"));
        Long oldId = ureport2FileMapper.selectByName(NAME).getId();

        // 呼叫
        ureport2FileService.deleteFileByName(NAME);
        // 斷言：邏輯刪除後，查詢不到
        assertNull(ureport2FileService.getFileByName(NAME));
        assertNull(ureport2FileMapper.selectById(oldId));
        // 斷言：儲存、刪除各發布一次版本號
        verify(ureport2FileVersionRedisDAO, times(2)).refresh(eq(TENANT_ID), eq(FILE));
        // 斷言：可以重新建立同名範本，並且是新的記錄
        ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>v2</ureport>"));
        UReport2FileDO file = ureport2FileService.getFileByName(NAME);
        assertEquals("<ureport>v2</ureport>", file.getContent());
        assertNotEquals(oldId, file.getId());
    }

    @Test
    public void testDeleteFile_success() {
        // mock 資料
        ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>v1</ureport>"));
        Long id = ureport2FileMapper.selectByName(NAME).getId();

        // 呼叫
        ureport2FileService.deleteFile(id);
        // 斷言：邏輯刪除後，查詢不到；儲存、刪除各發布一次版本號
        assertNull(ureport2FileService.getFileByName(NAME));
        assertNull(ureport2FileMapper.selectById(id));
        verify(ureport2FileVersionRedisDAO, times(2)).refresh(eq(TENANT_ID), eq(FILE));
    }

    @Test
    public void testDeleteFile_legacyTrailingSpaces() {
        // mock 資料：規範化之前儲存的舊資料，名稱帶有尾部空格
        UReport2FileDO legacyFile = new UReport2FileDO().setName(NAME + "  ").setContent("<ureport>legacy</ureport>");
        ureport2FileMapper.insert(legacyFile);

        // 呼叫
        ureport2FileService.deleteFile(legacyFile.getId());
        // 斷言：按規範化後的名稱釋出版本號，與範本快取使用的名稱一致
        assertNull(ureport2FileMapper.selectById(legacyFile.getId()));
        verify(ureport2FileVersionRedisDAO).refresh(eq(TENANT_ID), eq(FILE));
    }

    @Test
    public void testDeleteFile_notExists() {
        // 呼叫，並斷言異常
        assertServiceException(() -> ureport2FileService.deleteFile(1024L), UREPORT2_FILE_NOT_EXISTS);
        // 斷言：沒有刪除，不釋出版本號
        verify(ureport2FileVersionRedisDAO, never()).refresh(anyLong(), anyString());
    }

    @Test
    public void testDeleteFile_otherTenant() {
        // mock 資料：只有其它租戶存在該範本
        Long id = TenantUtils.execute(OTHER_TENANT_ID, () -> {
            ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>other</ureport>"));
            return ureport2FileMapper.selectByName(NAME).getId();
        });

        // 呼叫，並斷言異常：目前租戶無法按編號刪除其它租戶的範本
        assertServiceException(() -> ureport2FileService.deleteFile(id), UREPORT2_FILE_NOT_EXISTS);
        assertNotNull(TenantUtils.execute(OTHER_TENANT_ID, () -> ureport2FileMapper.selectById(id)));
        verify(ureport2FileVersionRedisDAO, never()).refresh(eq(TENANT_ID), anyString());
    }

    @Test
    public void testDeleteFileByName_notExists() {
        // 呼叫，並斷言異常
        assertServiceException(() -> ureport2FileService.deleteFileByName(NAME), UREPORT2_FILE_NOT_EXISTS);
        // 斷言：沒有刪除，不釋出版本號
        verify(ureport2FileVersionRedisDAO, never()).refresh(anyLong(), anyString());
    }

    @Test
    public void testDeleteFileByName_otherTenant() {
        // mock 資料：只有其它租戶存在該範本
        TenantUtils.execute(OTHER_TENANT_ID, () -> ureport2FileService.saveFile(
                buildSaveReqVO(NAME, "<ureport>other</ureport>")));

        // 呼叫，並斷言異常：目前租戶無法刪除其它租戶的範本
        assertServiceException(() -> ureport2FileService.deleteFileByName(NAME), UREPORT2_FILE_NOT_EXISTS);
        assertNotNull(TenantUtils.execute(OTHER_TENANT_ID, () -> ureport2FileService.getFileByName(NAME)));
    }

    @Test
    public void testDeleteFile_evictReportDefinitionCache() {
        // mock 資料：目前租戶、其它租戶的同名範本，都已快取
        ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>v1</ureport>"));
        Long id = ureport2FileMapper.selectByName(NAME).getId();
        cacheReportDefinition();
        ReportDefinition otherDefinition = TenantUtils.execute(OTHER_TENANT_ID, () -> cacheReportDefinition());

        // 呼叫：管理後台按編號刪除
        ureport2FileService.deleteFile(id);
        // 斷言：移除本例專案前租戶的快取，其它租戶的快取不受影響
        assertReportDefinitionEvicted(otherDefinition);
    }

    @Test
    public void testDeleteFileByName_evictReportDefinitionCache() {
        // mock 資料：目前租戶、其它租戶的同名範本，都已快取
        ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>v1</ureport>"));
        cacheReportDefinition();
        ReportDefinition otherDefinition = TenantUtils.execute(OTHER_TENANT_ID, () -> cacheReportDefinition());

        // 呼叫：設計器按名稱刪除（UReport2DatabaseReportProvider#deleteReport）
        ureport2FileService.deleteFileByName(NAME);
        // 斷言：移除本例專案前租戶的快取，其它租戶的快取不受影響
        assertReportDefinitionEvicted(otherDefinition);
    }

    @Test
    public void testDeleteFile_evictReportDefinitionCacheWhenPublishFail() {
        // mock 資料：目前租戶、其它租戶的同名範本，都已快取
        ureport2FileService.saveFile(buildSaveReqVO(NAME, "<ureport>v1</ureport>"));
        Long id = ureport2FileMapper.selectByName(NAME).getId();
        cacheReportDefinition();
        ReportDefinition otherDefinition = TenantUtils.execute(OTHER_TENANT_ID, () -> cacheReportDefinition());
        // mock 方法：釋出版本號失敗，例如說 Redis 不可用
        when(ureport2FileVersionRedisDAO.refresh(eq(TENANT_ID), eq(FILE))).thenThrow(new IllegalStateException("Redis 不可用"));

        // 呼叫，並斷言異常
        assertThrows(IllegalStateException.class, () -> ureport2FileService.deleteFile(id));
        // 斷言：資料庫已刪除，本例項也不再保留已刪除範本的快取
        assertNull(ureport2FileMapper.selectById(id));
        assertReportDefinitionEvicted(otherDefinition);
    }

    /**
     * 按 UReport2 讀取範本的流程（未命中、載入並解析、寫入快取），快取目前租戶的範本定義
     *
     * @return 快取的範本定義
     */
    private ReportDefinition cacheReportDefinition() {
        // mock 版本號：刪除前後保持不變，用於驗證快取物件本身被移除，而不只是版本號失效
        when(ureport2FileVersionRedisDAO.get(anyLong(), eq(FILE))).thenReturn(VERSION);
        ReportDefinition definition = new ReportDefinition();
        assertNull(reportDefinitionCache.getReportDefinition(FILE));
        reportDefinitionCache.cacheReportDefinition(FILE, definition);
        assertSame(definition, reportDefinitionCache.getReportDefinition(FILE));
        return definition;
    }

    private void assertReportDefinitionEvicted(ReportDefinition otherDefinition) {
        // 目前租戶：版本號不變，也讀取不到快取
        assertNull(reportDefinitionCache.getReportDefinition(FILE));
        // 其它租戶：仍然命中原快取
        assertSame(otherDefinition, TenantUtils.execute(OTHER_TENANT_ID, () -> reportDefinitionCache.getReportDefinition(FILE)));
        // 本地快取只剩其它租戶的範本定義，已刪除範本的物件已釋放
        Map<?, ?> reportDefinitions = (Map<?, ?>) ReflectionTestUtils.getField(reportDefinitionCache, "reportDefinitions");
        assertNotNull(reportDefinitions);
        assertEquals(1, reportDefinitions.size());
    }

    private static UReport2FileSaveReqVO buildSaveReqVO(String name, String content) {
        return new UReport2FileSaveReqVO().setName(name).setContent(content);
    }

}
