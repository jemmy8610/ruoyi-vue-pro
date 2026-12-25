package cn.iocoder.yudao.module.infra.framework.file.core.client.s3;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * {@link S3FileClient} 檔案流讀寫的單元測試
 *
 * @author 芋道原始碼
 */
public class S3FileClientStreamTest {

    private S3FileClient fileClient;
    private S3Client s3Client;

    @BeforeEach
    public void setUp() {
        // 不建立真實連線：公開訪問不需要簽名，只注入 SDK 客戶端
        S3FileClientConfig config = new S3FileClientConfig();
        config.setDomain("https://static.iocoder.cn");
        config.setBucket("test");
        config.setEnablePublicAccess(true);
        fileClient = new S3FileClient(0L, config);
        s3Client = mock(S3Client.class);
        ReflectionTestUtils.setField(fileClient, "client", s3Client);
    }

    @Test
    public void testUpload_stream() {
        // 準備引數：超過 SDK 預設可回退長度（128KB）的內容
        byte[] content = new byte[512 * 1024];
        Arrays.fill(content, (byte) 'x');
        AtomicReference<byte[]> uploaded = new AtomicReference<>();
        AtomicReference<PutObjectRequest> requestRef = new AtomicReference<>();
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenAnswer(invocation -> {
            RequestBody body = invocation.getArgument(1);
            requestRef.set(invocation.getArgument(0));
            // SDK 計算簽名或驗證和、傳送時會多次讀取請求體，每次都要得到完整內容
            body.contentStreamProvider().newStream().readAllBytes();
            try (InputStream input = body.contentStreamProvider().newStream()) {
                uploaded.set(input.readAllBytes());
            }
            return PutObjectResponse.builder().build();
        });

        // 呼叫
        String url = fileClient.upload(new ByteArrayInputStream(content), content.length, "docs/a.txt", "text/plain");

        // 斷言：按實際長度上傳完整內容，不走位元組陣列上傳
        assertEquals("https://static.iocoder.cn/docs/a.txt", url);
        assertArrayEquals(content, uploaded.get());
        assertEquals(content.length, requestRef.get().contentLength());
        assertEquals("text/plain", requestRef.get().contentType());
        assertEquals("docs/a.txt", requestRef.get().key());
        assertNull(requestRef.get().contentDisposition());
    }

    @Test
    public void testUpload_stream_scriptableAttachment() {
        // 準備引數
        byte[] content = new byte[]{1, 2};
        AtomicReference<PutObjectRequest> requestRef = new AtomicReference<>();
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenAnswer(invocation -> {
            requestRef.set(invocation.getArgument(0));
            return PutObjectResponse.builder().build();
        });

        // 呼叫
        fileClient.upload(new ByteArrayInputStream(content), content.length, "docs/a.svg", "image/svg+xml");
        // 斷言：可攜帶指令碼的型別，直鏈按附件下載
        assertEquals("attachment", requestRef.get().contentDisposition());
        assertEquals("image/svg+xml", requestRef.get().contentType());
        assertEquals(content.length, requestRef.get().contentLength());
    }

    @Test
    public void testUpload_bytes_scriptableAttachment() {
        // 準備引數
        byte[] content = new byte[]{1, 2};
        AtomicReference<PutObjectRequest> requestRef = new AtomicReference<>();
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenAnswer(invocation -> {
            requestRef.set(invocation.getArgument(0));
            return PutObjectResponse.builder().build();
        });

        // 呼叫
        fileClient.upload(content, "docs/a.svg", "image/svg+xml");
        // 斷言：與流式上傳使用同一規則
        assertEquals("attachment", requestRef.get().contentDisposition());
        assertEquals(content.length, requestRef.get().contentLength());
    }

    @Test
    public void testGetStream_returnSdkResponseStream() throws Exception {
        // 準備引數
        InputStream content = spy(new ByteArrayInputStream(new byte[]{1, 2}));
        ResponseInputStream<GetObjectResponse> response = new ResponseInputStream<>(
                GetObjectResponse.builder().contentLength(2L).build(), AbortableInputStream.create(content));
        when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(response);

        // 呼叫
        try (InputStream input = fileClient.getStream("docs/a.txt")) {
            assertSame(response, input);
            assertArrayEquals(new byte[]{1, 2}, input.readAllBytes());
        }

        // 斷言：呼叫方關閉時釋放 SDK 響應流
        verify(content).close();
    }

    @Test
    public void testGetContent_closeResponseStream() throws Exception {
        // 準備引數
        InputStream content = spy(new ByteArrayInputStream(new byte[]{1, 2}));
        when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(new ResponseInputStream<>(
                GetObjectResponse.builder().build(), AbortableInputStream.create(content)));

        // 呼叫，並斷言：位元組陣列讀取完成後關閉響應流
        assertArrayEquals(new byte[]{1, 2}, fileClient.getContent("docs/a.txt"));
        verify(content).close();
    }

}
