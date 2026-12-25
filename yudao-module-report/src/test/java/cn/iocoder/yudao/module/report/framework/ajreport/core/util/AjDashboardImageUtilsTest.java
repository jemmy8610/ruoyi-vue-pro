package cn.iocoder.yudao.module.report.framework.ajreport.core.util;

import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.infra.dal.dataobject.file.FileDO;
import cn.iocoder.yudao.module.infra.dal.mysql.file.FileMapper;
import cn.iocoder.yudao.module.infra.service.file.FileService;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link AjDashboardImageUtils} 的單元測試類：只讀取屬於宿主檔案服務的地址，內容經檔案服務讀取
 *
 * @author 芋道原始碼
 */
public class AjDashboardImageUtilsTest extends BaseMockitoUnitTest {

    private static final String URL = "http://files.test/a.png";
    private static final byte[] CONTENT = {1, 2, 3};

    @Mock
    private FileMapper fileMapper;
    @Mock
    private FileService fileService;

    /**
     * 工具類透過 SpringUtil 取得 FileMapper、FileService
     */
    private MockedStatic<SpringUtil> springUtilMock;

    @BeforeEach
    public void setUp() {
        springUtilMock = mockStatic(SpringUtil.class);
        springUtilMock.when(() -> SpringUtil.getBean(FileMapper.class)).thenReturn(fileMapper);
        springUtilMock.when(() -> SpringUtil.getBean(FileService.class)).thenReturn(fileService);
    }

    @AfterEach
    public void tearDown() {
        springUtilMock.close();
    }

    private static FileDO file(Long configId, String path, Long size) {
        return new FileDO().setConfigId(configId).setName("a.png").setPath(path).setUrl(URL).setSize(size);
    }

    private void mockFile(Long size) throws Exception {
        when(fileMapper.selectList(anyFunction(), eq(URL))).thenReturn(Collections.singletonList(file(7L, "2026/a.png", size)));
        lenient().when(fileService.getFileContent(7L, "2026/a.png")).thenReturn(CONTENT);
    }

    @SuppressWarnings("unchecked")
    private static SFunction<FileDO, ?> anyFunction() {
        return any(SFunction.class);
    }

    @Test
    public void testRead_hostFile() throws Exception {
        // mock 方法：檔案服務中有該地址的記錄，大小 3 位元組
        mockFile(3L);

        // 呼叫，並斷言：讀取到檔案內容
        assertArrayEquals(CONTENT, AjDashboardImageUtils.read(URL, 1024));
        // 恰好等於上限也可以讀取
        assertArrayEquals(CONTENT, AjDashboardImageUtils.read(URL, CONTENT.length));
    }

    @Test
    public void testRead_queryStringAndAnchorStripped() throws Exception {
        // mock 方法：檔案服務中有該地址的記錄
        mockFile(3L);

        // 呼叫，並斷言：首尾空格、查詢串、錨點被去掉後仍能命中
        assertArrayEquals(CONTENT, AjDashboardImageUtils.read(" " + URL + "?X-Amz-Signature=abc#frag ", 1024));
        // 錨點在查詢串之前：從錨點處截斷
        assertArrayEquals(CONTENT, AjDashboardImageUtils.read(URL + "#frag?X-Amz-Signature=abc", 1024));
    }

    @Test
    public void testRead_sameUrlMultipleRecords_usesLatest() throws Exception {
        // mock 方法：同一地址有兩條記錄（id 1 較舊、id 2 較新）
        when(fileMapper.selectList(anyFunction(), eq(URL))).thenReturn(Arrays.asList(
                file(1L, "old/a.png", 3L), file(2L, "new/a.png", 3L)));
        when(fileService.getFileContent(2L, "new/a.png")).thenReturn(CONTENT);

        // 呼叫，並斷言：讀取的是最新一條記錄的內容
        assertArrayEquals(CONTENT, AjDashboardImageUtils.read(URL, 1024));
        // 斷言：舊記錄的內容從未被讀取
        verify(fileService, never()).getFileContent(eq(1L), any());
    }

    @Test
    public void testRead_notHostFile_neverReads() throws Exception {
        // 檔案服務沒有記錄的地址（含內網地址、其他域名）：不讀取，也不發起任何請求
        // 呼叫，並斷言：各種非宿主檔案地址（含空串、null）均返回 null
        for (String url : new String[]{"http://169.254.169.254/latest/meta-data", "http://evil.example/x.png",
                "file:///etc/passwd", "image/abc", "", "  ", null}) {
            assertNull(AjDashboardImageUtils.read(url, 1024), String.valueOf(url));
        }
        // 斷言：從未讀取任何檔案內容
        verify(fileService, never()).getFileContent(any(), any());
    }

    @Test
    public void testRead_tooLongUrl_noQuery() throws Exception {
        // 準備引數：地址長度超過上限
        String url = "http://files.test/" + String.join("", Collections.nCopies(1024, "a"));

        // 呼叫，並斷言：返回 null
        assertNull(AjDashboardImageUtils.read(url, 1024));
        // 斷言：不查詢檔案表，也不讀取檔案內容
        verifyNoInteractions(fileMapper, fileService);
    }

    @Test
    public void testRead_tooLarge() throws Exception {
        // 記錄的大小超限：不讀取
        mockFile(2048L);
        assertNull(AjDashboardImageUtils.read(URL, 1024));
        verify(fileService, never()).getFileContent(any(), any());
        // 記錄沒有大小、實際內容超限：讀取後丟棄
        mockFile(null);
        assertNull(AjDashboardImageUtils.read(URL, CONTENT.length - 1));
    }

    @Test
    public void testRead_readFailureKeepsAddress() throws Exception {
        // mock 方法：記錄存在，但讀取檔案內容時拋異常
        mockFile(3L);
        when(fileService.getFileContent(7L, "2026/a.png")).thenThrow(new IllegalStateException("儲存不可用"));

        // 呼叫，並斷言：讀取失敗時返回 null，不向外拋異常
        assertNull(AjDashboardImageUtils.read(URL, 1024));
    }

}
