package cn.iocoder.yudao.module.infra.framework.file.core.client.ftp;

import cn.hutool.core.io.IORuntimeException;
import cn.hutool.extra.ftp.Ftp;
import cn.hutool.extra.ftp.FtpException;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPReply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * {@link FtpFileClient} 檔案流讀寫的單元測試：使用獨立連線，關閉時釋放
 *
 * @author 芋道原始碼
 */
public class FtpFileClientStreamTest {

    private FtpFileClient client;
    private Ftp sharedFtp;

    @BeforeEach
    public void setUp() {
        // 不建立真實連線：跳過構造方法，只注入配置和共享連線
        client = mock(FtpFileClient.class, CALLS_REAL_METHODS);
        sharedFtp = mock(Ftp.class);
        FtpFileClientConfig config = new FtpFileClientConfig();
        config.setBasePath("/home/ftp");
        config.setDomain("http://127.0.0.1:48080");
        ReflectionTestUtils.setField(client, "id", 0L);
        ReflectionTestUtils.setField(client, "config", config);
        ReflectionTestUtils.setField(client, "ftp", sharedFtp);
    }

    @Test
    public void testGetStream_dedicatedConnectionReleasedOnClose() throws Exception {
        // 準備引數：獨立連線返回資料流
        Ftp streamFtp = mock(Ftp.class);
        FTPClient ftpClient = mock(FTPClient.class);
        doReturn(streamFtp).when(client).createFtp();
        when(streamFtp.cd("/home/ftp/docs/")).thenReturn(true);
        when(streamFtp.getClient()).thenReturn(ftpClient);
        when(ftpClient.retrieveFileStream("a.txt")).thenReturn(new ByteArrayInputStream(new byte[]{1, 2}));

        // 呼叫
        try (InputStream input = client.getStream("docs/a.txt")) {
            assertArrayEquals(new byte[]{1, 2}, input.readAllBytes());
            verify(streamFtp, never()).close();
        }

        // 斷言：關閉流時結束傳輸並釋放獨立連線，不佔用共享連線，也不整檔案讀取
        verify(ftpClient).setFileType(FTPClient.BINARY_FILE_TYPE);
        verify(ftpClient).completePendingCommand();
        verify(streamFtp).close();
        verifyNoInteractions(sharedFtp);
        verify(client, never()).getContent(anyString());
    }

    @Test
    public void testGetStream_returnNullWhenFileMissing() throws Exception {
        // 準備引數：檔案不存在時資料流為空，服務端回覆 550
        Ftp streamFtp = mock(Ftp.class);
        FTPClient ftpClient = mock(FTPClient.class);
        doReturn(streamFtp).when(client).createFtp();
        when(streamFtp.getClient()).thenReturn(ftpClient);
        when(streamFtp.cd("/home/ftp/docs/")).thenReturn(true);
        when(ftpClient.retrieveFileStream("missing.txt")).thenReturn(null);
        when(ftpClient.getReplyCode()).thenReturn(FTPReply.FILE_UNAVAILABLE);

        // 呼叫，並斷言：返回 null 交給呼叫方按 404 處理，獨立連線已釋放，不使用共享連線
        assertNull(client.getStream("docs/missing.txt"));
        verify(streamFtp).close();
        verifyNoInteractions(sharedFtp);
    }

    @Test
    public void testGetStream_returnNullWhenDirectoryMissing() throws Exception {
        // 準備引數：目錄不存在，切換目錄失敗且服務端回覆 550
        Ftp streamFtp = mock(Ftp.class);
        FTPClient ftpClient = mock(FTPClient.class);
        doReturn(streamFtp).when(client).createFtp();
        when(streamFtp.getClient()).thenReturn(ftpClient);
        when(streamFtp.cd("/home/ftp/missing/")).thenReturn(false);
        when(ftpClient.getReplyCode()).thenReturn(FTPReply.FILE_UNAVAILABLE);

        // 呼叫，並斷言：返回 null，不再讀取檔案，獨立連線已釋放
        assertNull(client.getStream("missing/a.txt"));
        verify(ftpClient, never()).retrieveFileStream(anyString());
        verify(streamFtp).close();
    }

    @Test
    public void testGetStream_throwWhenRetrieveFailsForOtherReason() throws Exception {
        // 準備引數：資料連線無法建立（425），不屬於檔案不存在
        Ftp streamFtp = mock(Ftp.class);
        FTPClient ftpClient = mock(FTPClient.class);
        doReturn(streamFtp).when(client).createFtp();
        when(streamFtp.getClient()).thenReturn(ftpClient);
        when(streamFtp.cd("/home/ftp/docs/")).thenReturn(true);
        when(ftpClient.retrieveFileStream("a.txt")).thenReturn(null);
        when(ftpClient.getReplyCode()).thenReturn(FTPReply.CANNOT_OPEN_DATA_CONNECTION);

        // 呼叫，並斷言：仍按讀取失敗丟擲，獨立連線已釋放
        assertThrows(FtpException.class, () -> client.getStream("docs/a.txt"));
        verify(streamFtp).close();
    }

    @Test
    public void testGetStream_throwWhenChangeDirectoryFailsForOtherReason() throws Exception {
        // 準備引數：切換目錄因未登入（530）失敗，不屬於目錄不存在
        Ftp streamFtp = mock(Ftp.class);
        FTPClient ftpClient = mock(FTPClient.class);
        doReturn(streamFtp).when(client).createFtp();
        when(streamFtp.getClient()).thenReturn(ftpClient);
        when(streamFtp.cd("/home/ftp/docs/")).thenReturn(false);
        when(ftpClient.getReplyCode()).thenReturn(FTPReply.NOT_LOGGED_IN);

        // 呼叫，並斷言：丟擲異常，獨立連線已釋放
        assertThrows(FtpException.class, () -> client.getStream("docs/a.txt"));
        verify(ftpClient, never()).retrieveFileStream(anyString());
        verify(streamFtp).close();
    }

    @Test
    public void testGetStream_releaseConnectionWhenRetrieveThrows() throws Exception {
        // 準備引數：讀取時網路中斷
        Ftp streamFtp = mock(Ftp.class);
        FTPClient ftpClient = mock(FTPClient.class);
        doReturn(streamFtp).when(client).createFtp();
        when(streamFtp.getClient()).thenReturn(ftpClient);
        when(streamFtp.cd("/home/ftp/docs/")).thenReturn(true);
        when(ftpClient.retrieveFileStream("a.txt")).thenThrow(new IOException("Connection reset"));

        // 呼叫，並斷言：網路異常向上丟擲，獨立連線已釋放
        assertThrows(IOException.class, () -> client.getStream("docs/a.txt"));
        verify(streamFtp).close();
    }

    @Test
    public void testUpload_streamOnDedicatedConnection() throws Exception {
        // 準備引數
        Ftp streamFtp = mock(Ftp.class);
        doReturn(streamFtp).when(client).createFtp();
        InputStream content = new ByteArrayInputStream(new byte[]{1, 2, 3});
        when(streamFtp.upload("/home/ftp/docs/", "a.txt", content)).thenReturn(true);

        // 呼叫
        String url = client.upload(content, 3, "docs/a.txt", "text/plain");

        // 斷言：獨立連線邊讀邊寫後釋放，不使用共享連線
        assertEquals("http://127.0.0.1:48080/admin-api/infra/file/0/get/docs/a.txt", url);
        verify(streamFtp).close();
        verifyNoInteractions(sharedFtp);
    }

    @Test
    public void testUpload_releaseConnectionWhenFailed() throws Exception {
        // 準備引數：上傳中斷
        Ftp streamFtp = mock(Ftp.class);
        doReturn(streamFtp).when(client).createFtp();
        when(streamFtp.upload(anyString(), anyString(), any(InputStream.class)))
                .thenThrow(new IORuntimeException("Broken pipe"));

        // 呼叫，並斷言：異常向上丟擲，獨立連線已釋放
        assertThrows(IORuntimeException.class, () -> client.upload(new ByteArrayInputStream(new byte[]{1}),
                1, "docs/a.txt", "text/plain"));
        verify(streamFtp).close();
    }

}
