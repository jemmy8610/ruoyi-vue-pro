package cn.iocoder.yudao.module.report.framework.ureport2.core.provider;

import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.report.controller.admin.ureport2.vo.UReport2FileSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ureport2.UReport2FileDO;
import cn.iocoder.yudao.module.report.framework.ureport2.core.cache.UReport2ReportDefinitionCache;
import cn.iocoder.yudao.module.report.service.ureport2.UReport2FileService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.util.StreamUtils;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.UREPORT2_FILE_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link UReport2DatabaseReportProvider} 的單元測試類
 *
 * @author 芋道原始碼
 */
public class UReport2DatabaseReportProviderTest extends BaseMockitoUnitTest {

    @InjectMocks
    private UReport2DatabaseReportProvider provider;

    @Mock
    private UReport2FileService ureport2FileService;
    @Mock
    private UReport2ReportDefinitionCache reportDefinitionCache;

    @Test
    public void testLoadReport_success() throws Exception {
        // mock 方法：按去掉儲存字首的名稱查詢
        String content = "<ureport>銷售報表</ureport>";
        when(ureport2FileService.getFileByName(eq("demo.ureport.xml")))
                .thenReturn(new UReport2FileDO().setName("demo.ureport.xml").setContent(content));

        // 呼叫
        InputStream inputStream = provider.loadReport("db:demo.ureport.xml");
        // 斷言
        assertEquals(content, StreamUtils.copyToString(inputStream, StandardCharsets.UTF_8));
    }

    @Test
    public void testLoadReport_notExists() {
        // 呼叫，並斷言
        assertServiceException(() -> provider.loadReport("db:demo.ureport.xml"), UREPORT2_FILE_NOT_EXISTS);
        verify(ureport2FileService).getFileByName(eq("demo.ureport.xml"));
    }

    @Test
    public void testDeleteReport() {
        // 呼叫
        provider.deleteReport("db:demo.ureport.xml");
        // 斷言：按去掉儲存字首的名稱刪除
        verify(ureport2FileService).deleteFileByName(eq("demo.ureport.xml"));
    }

    @Test
    public void testSaveReport() {
        // mock 方法
        when(ureport2FileService.saveFile(any())).thenReturn("v1");

        // 呼叫
        provider.saveReport("db:demo.ureport.xml", "<ureport/>");
        // 斷言：按去掉儲存字首的名稱儲存
        ArgumentCaptor<UReport2FileSaveReqVO> saveReqVOCaptor = ArgumentCaptor.forClass(UReport2FileSaveReqVO.class);
        verify(ureport2FileService).saveFile(saveReqVOCaptor.capture());
        assertEquals("demo.ureport.xml", saveReqVOCaptor.getValue().getName());
        assertEquals("<ureport/>", saveReqVOCaptor.getValue().getContent());
        // 斷言：使用包含儲存字首的名稱，與本次釋出的版本號，通知範本快取
        verify(reportDefinitionCache).onFileSaved(eq("db:demo.ureport.xml"), eq("v1"));
    }

    @Test
    public void testGetPrefix() {
        assertEquals("db:", provider.getPrefix());
    }

}
