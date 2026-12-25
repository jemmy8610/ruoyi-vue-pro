package cn.iocoder.yudao.module.infra.framework.file.core.client.sftp;

import cn.hutool.extra.ssh.JschRuntimeException;
import cn.hutool.extra.ssh.Sftp;
import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.SftpException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * {@link SftpFileClient} 檔案流讀寫的單元測試：使用同一會話下的獨立通道，關閉時斷開
 *
 * @author 芋道原始碼
 */
public class SftpFileClientStreamTest {

    private SftpFileClient client;
    private Sftp sharedSftp;
    private Sftp streamSftp;

    @BeforeEach
    public void setUp() {
        // 不建立真實連線：跳過構造方法，只注入配置和共享會話
        client = mock(SftpFileClient.class, CALLS_REAL_METHODS);
        sharedSftp = mock(Sftp.class);
        streamSftp = mock(Sftp.class);
        SftpFileClientConfig config = new SftpFileClientConfig();
        config.setBasePath("/upload");
        config.setDomain("http://127.0.0.1:48080");
        ReflectionTestUtils.setField(client, "id", 0L);
        ReflectionTestUtils.setField(client, "config", config);
        ReflectionTestUtils.setField(client, "sftp", sharedSftp);
        doReturn(streamSftp).when(client).openStreamSftp();
    }

    @Test
    public void testGetStream_dedicatedChannelClosedOnClose() throws Exception {
        // 準備引數：獨立通道返回檔案流
        ChannelSftp channel = mock(ChannelSftp.class);
        when(streamSftp.getClient()).thenReturn(channel);
        when(channel.get("/upload/docs/a.txt")).thenReturn(new ByteArrayInputStream(new byte[]{1, 2}));

        // 呼叫
        try (InputStream input = client.getStream("docs/a.txt")) {
            assertArrayEquals(new byte[]{1, 2}, input.readAllBytes());
            verify(streamSftp, never()).close();
        }

        // 斷言：關閉流時斷開獨立通道，不使用共享通道讀取，也不整檔案讀取
        verify(streamSftp).close();
        verifyNoInteractions(sharedSftp);
        verify(client, never()).getContent(anyString());
    }

    @Test
    public void testGetStream_closeChannelWhenFileMissing() throws Exception {
        // 準備引數：檔案不存在
        ChannelSftp channel = mock(ChannelSftp.class);
        when(streamSftp.getClient()).thenReturn(channel);
        when(channel.get(anyString())).thenThrow(new SftpException(ChannelSftp.SSH_FX_NO_SUCH_FILE, "No such file"));

        // 呼叫，並斷言：丟擲異常並斷開獨立通道
        assertThrows(JschRuntimeException.class, () -> client.getStream("docs/missing.txt"));
        verify(streamSftp).close();
    }

    @Test
    public void testUpload_streamOnDedicatedChannel() {
        // 準備引數
        InputStream content = new ByteArrayInputStream(new byte[]{1, 2, 3});
        String dir = "/upload/docs/";

        // 呼叫
        String url = client.upload(content, 3, "docs/a.txt", "text/plain");

        // 斷言：建立目錄後透過獨立通道邊讀邊寫，完成後斷開，不使用共享通道
        assertEquals("http://127.0.0.1:48080/admin-api/infra/file/0/get/docs/a.txt", url);
        verify(streamSftp).mkDirs(dir);
        verify(streamSftp).upload(dir, "a.txt", content);
        verify(streamSftp).close();
        verifyNoInteractions(sharedSftp);
    }

    @Test
    public void testUpload_closeChannelWhenFailed() {
        // 準備引數：上傳中斷
        when(streamSftp.upload(anyString(), anyString(), any(InputStream.class)))
                .thenThrow(new JschRuntimeException("Broken pipe"));

        // 呼叫，並斷言：異常向上丟擲，獨立通道已斷開
        assertThrows(JschRuntimeException.class, () -> client.upload(new ByteArrayInputStream(new byte[]{1}),
                1, "docs/a.txt", "text/plain"));
        verify(streamSftp).close();
    }

}
