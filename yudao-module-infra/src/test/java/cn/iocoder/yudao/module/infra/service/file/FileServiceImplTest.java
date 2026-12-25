package cn.iocoder.yudao.module.infra.service.file;

import cn.hutool.core.io.resource.ResourceUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.ObjectUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.framework.test.core.util.AssertUtils;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FileCreateReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FilePageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FilePresignedUrlRespVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.file.FileDO;
import cn.iocoder.yudao.module.infra.dal.mysql.file.FileMapper;
import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClient;
import jakarta.annotation.Resource;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.buildTime;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.*;
import static cn.iocoder.yudao.module.infra.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.*;

@Import({FileServiceImpl.class})
public class FileServiceImplTest extends BaseDbUnitTest {

    @Resource
    private FileServiceImpl fileService;

    @Resource
    private FileMapper fileMapper;

    @MockitoBean
    private FileConfigService fileConfigService;

    @BeforeEach
    public void setUp() {
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_AS_DIRECTORY = true;
    }

    @Test
    public void testGetFilePage() {
        // mock 資料
        FileDO dbFile = randomPojo(FileDO.class, o -> { // 等會查詢到
            o.setPath("yunai");
            o.setType("image/jpg");
            o.setCreateTime(buildTime(2021, 1, 15));
        });
        fileMapper.insert(dbFile);
        // 測試 path 不匹配
        fileMapper.insert(ObjectUtils.cloneIgnoreId(dbFile, o -> o.setPath("tudou")));
        // 測試 type 不匹配
        fileMapper.insert(ObjectUtils.cloneIgnoreId(dbFile, o -> {
            o.setType("image/png");
        }));
        // 測試 createTime 不匹配
        fileMapper.insert(ObjectUtils.cloneIgnoreId(dbFile, o -> {
            o.setCreateTime(buildTime(2020, 1, 15));
        }));
        // 準備引數
        FilePageReqVO reqVO = new FilePageReqVO();
        reqVO.setPath("yunai");
        reqVO.setType("jp");
        reqVO.setCreateTime((new LocalDateTime[]{buildTime(2021, 1, 10), buildTime(2021, 1, 20)}));

        // 呼叫
        PageResult<FileDO> pageResult = fileService.getFilePage(reqVO);
        // 斷言
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        AssertUtils.assertPojoEquals(dbFile, pageResult.getList().get(0));
    }

    /**
     * content、name、directory、type 都非空
     */
    @Test
    public void testCreateFile_success_01() throws Exception {
        // 準備引數
        byte[] content = ResourceUtil.readBytes("file/erweima.jpg");
        String name = "單測檔名";
        String directory = randomString();
        String type = "image/jpeg";
        // mock Master 檔案客戶端
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getMasterFileClient()).thenReturn(client);
        String url = randomString();
        AtomicReference<String> pathRef = new AtomicReference<>();
        when(client.upload(same(content), argThat(path -> {
            assertTrue(path.matches(directory + "/\\d{8}/\\d+/" + name + ".jpg"));
            pathRef.set(path);
            return true;
        }), eq(type))).thenReturn(url);
        when(client.getId()).thenReturn(10L);
        // 呼叫
        String result = fileService.createFile(content, name, directory, type);
        // 斷言
        assertEquals(result, url);
        // 驗證資料
        FileDO file = fileMapper.selectOne(FileDO::getUrl, url);
        assertEquals(10L, file.getConfigId());
        assertEquals(pathRef.get(), file.getPath());
        assertEquals(url, file.getUrl());
        assertEquals(type, file.getType());
        assertEquals(content.length, file.getSize());
    }

    /**
     * content 非空，其它都空
     */
    @Test
    public void testCreateFile_success_02() throws Exception {
        // 準備引數
        byte[] content = ResourceUtil.readBytes("file/erweima.jpg");
        // mock Master 檔案客戶端
        String type = "image/jpeg";
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getMasterFileClient()).thenReturn(client);
        String url = randomString();
        AtomicReference<String> pathRef = new AtomicReference<>();
        when(client.upload(same(content), argThat(path -> {
            assertTrue(path.matches("\\d{8}/\\d+/6318848e882d8a7e7e82789d87608f684ee52d41966bfc8cad3ce15aad2b970e\\.jpg"));
            pathRef.set(path);
            return true;
        }), eq(type))).thenReturn(url);
        when(client.getId()).thenReturn(10L);
        // 呼叫
        String result = fileService.createFile(content, null, null, null);
        // 斷言
        assertEquals(result, url);
        // 驗證資料
        FileDO file = fileMapper.selectOne(FileDO::getUrl, url);
        assertEquals(10L, file.getConfigId());
        assertEquals(pathRef.get(), file.getPath());
        assertEquals(url, file.getUrl());
        assertEquals(type, file.getType());
        assertEquals(content.length, file.getSize());
    }

    @Test
    public void testCreateFile_success_image() throws Exception {
        for (String extension : new String[]{"jpg", "png", "gif", "bmp"}) {
            // 準備引數
            String type = "jpg".equals(extension) ? "image/jpeg" : "image/" + extension;
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            assertTrue(ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), extension, outputStream));
            byte[] content = outputStream.toByteArray();
            String name = "頭像." + extension.toUpperCase(Locale.ROOT);
            // mock 方法
            FileClient client = mock(FileClient.class);
            when(fileConfigService.getMasterFileClient()).thenReturn(client);
            String url = randomString();
            when(client.upload(same(content), anyString(), eq(type))).thenReturn(url);

            // 呼叫
            String result = fileService.createFile(content, name, null, "application/octet-stream");
            // 斷言
            assertEquals(url, result);
            FileDO file = fileMapper.selectOne(FileDO::getUrl, url);
            assertEquals(name, file.getName());
            assertEquals(type, file.getType());
        }
    }

    @Test
    public void testCreateFile_success_excel() throws Exception {
        for (String extension : new String[]{"xls", "xlsx"}) {
            // 準備引數
            String type = "xls".equals(extension) ? "application/vnd.ms-excel"
                    : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            byte[] content;
            try (Workbook workbook = "xls".equals(extension) ? new HSSFWorkbook() : new XSSFWorkbook();
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
                workbook.createSheet("使用者").createRow(0).createCell(0).setCellValue("芋道原始碼");
                workbook.write(outputStream);
                content = outputStream.toByteArray();
            }
            // mock 方法
            FileClient client = mock(FileClient.class);
            when(fileConfigService.getMasterFileClient()).thenReturn(client);
            String url = randomString();
            when(client.upload(same(content), anyString(), eq(type))).thenReturn(url);

            // 呼叫
            String result = fileService.createFile(content, "使用者." + extension, null, null);
            // 斷言
            assertEquals(url, result);
            assertEquals(type, fileMapper.selectOne(FileDO::getUrl, url).getType());
        }
    }

    @Test
    public void testCreateFile_success_detectType() throws Exception {
        for (String declaredType : new String[]{null, "", "image/jpg", "text/html", "application/octet-stream"}) {
            // 準備引數
            byte[] content = ResourceUtil.readBytes("file/erweima.jpg");
            // mock 方法
            FileClient client = mock(FileClient.class);
            when(fileConfigService.getMasterFileClient()).thenReturn(client);
            String url = randomString();
            when(client.upload(same(content), anyString(), eq("image/jpeg"))).thenReturn(url);

            // 呼叫
            String result = fileService.createFile(content, "頭像.jpg", null, declaredType);
            // 斷言
            assertEquals(url, result);
            assertEquals("image/jpeg", fileMapper.selectOne(FileDO::getUrl, url).getType());
        }
    }

    @Test
    public void testCreateFile_success_document() throws Exception {
        for (String[] document : new String[][]{
                {"test.svg", "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>", "image/svg+xml"},
                {"test.html", "<html><script>alert(1)</script></html>", "text/html"},
                {"test.xml", "<?xml version=\"1.0\"?><root>test</root>", "application/xml"},
                {"test.markdown", "# test\n\nhello", "text/markdown"},
                {"test.eml", "From: a@example.com\r\nTo: b@example.com\r\nSubject: test\r\n\r\nhello", "message/rfc822"}}) {
            // 準備引數
            String name = document[0];
            byte[] content = document[1].getBytes(StandardCharsets.UTF_8);
            String type = document[2];
            // mock 方法
            FileClient client = mock(FileClient.class);
            when(fileConfigService.getMasterFileClient()).thenReturn(client);
            String url = randomString();
            when(client.upload(same(content), anyString(), eq(type))).thenReturn(url);

            // 呼叫
            String result = fileService.createFile(content, name, null, "application/octet-stream");
            // 斷言
            assertEquals(url, result);
            assertEquals(type, fileMapper.selectOne(FileDO::getUrl, url).getType());
        }
    }

    @Test
    public void testCreateFile_success_fakeExtensionDetectContent() throws Exception {
        for (String name : new String[]{"圖示.xml", "圖示.txt"}) {
            // 準備引數：SVG 內容偽裝成其他副檔名
            byte[] content = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>"
                    .getBytes(StandardCharsets.UTF_8);
            // mock 方法
            FileClient client = mock(FileClient.class);
            when(fileConfigService.getMasterFileClient()).thenReturn(client);
            String url = randomString();
            when(client.upload(same(content), anyString(), eq("image/svg+xml"))).thenReturn(url);

            // 呼叫
            String result = fileService.createFile(content, name, null, "text/plain");
            // 斷言：以內容識別的型別上傳，檔案儲存器據此按附件下載
            assertEquals(url, result);
            FileDO file = fileMapper.selectOne(FileDO::getUrl, url);
            assertEquals(name, file.getName());
            assertEquals("image/svg+xml", file.getType());
        }
    }

    @Test
    public void testCreateFile_success_opus() throws Exception {
        // 準備引數
        byte[] content = new byte[64];
        System.arraycopy("OggS".getBytes(StandardCharsets.US_ASCII), 0, content, 0, 4);
        System.arraycopy("OpusHead".getBytes(StandardCharsets.US_ASCII), 0, content, 28, 8);
        // mock 方法
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getMasterFileClient()).thenReturn(client);
        String url = randomString();
        when(client.upload(same(content), anyString(), eq("audio/opus"))).thenReturn(url);

        // 呼叫
        String result = fileService.createFile(content, "voice.ogg", null, "audio/ogg;codecs=opus");
        // 斷言
        assertEquals(url, result);
        assertEquals("audio/opus", fileMapper.selectOne(FileDO::getUrl, url).getType());
    }

    @Test
    public void testCreateFile_typeNotAllowed_fakeImage() {
        for (String text : new String[]{"<html><script>alert(1)</script></html>",
                "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>", "普通文字"}) {
            // 準備引數
            byte[] content = text.getBytes(StandardCharsets.UTF_8);

            // 呼叫，並斷言異常
            assertServiceException(() -> fileService.createFile(content, "頭像.jpg", null, "image/jpeg"),
                    FILE_TYPE_NOT_ALLOWED);
            // 斷言未上傳檔案、未儲存記錄
            verifyNoInteractions(fileConfigService);
            assertEquals(0L, fileMapper.selectCount());
        }
    }

    @Test
    public void testCreateFile_typeNotAllowed_extension() {
        for (String name : new String[]{"頭像.svg", "頭像.js", "頭像.exe", "頭像.unknown", "頭像.png"}) {
            // 準備引數
            byte[] content = ResourceUtil.readBytes("file/erweima.jpg");

            // 呼叫，並斷言異常
            assertServiceException(() -> fileService.createFile(content, name, null, "image/jpeg"), FILE_TYPE_NOT_ALLOWED);
            // 驗證呼叫
            verifyNoInteractions(fileConfigService);
        }
    }

    @Test
    public void testCreateFile_success_bin() throws Exception {
        for (String name : new String[]{"韌體.bin", "FIRMWARE.BIN", "firmware.Bin"}) {
            // 準備引數：IoT OTA 韌體，Tika 無法識別的二進位制內容
            byte[] content = buildFirmwareContent();
            // mock 方法
            FileClient client = mock(FileClient.class);
            when(fileConfigService.getMasterFileClient()).thenReturn(client);
            String url = randomString();
            when(client.upload(same(content), anyString(), eq("application/octet-stream"))).thenReturn(url);

            // 呼叫：不信任客戶端傳入的 type
            String result = fileService.createFile(content, name, "iot/ota", "image/png");
            // 斷言
            assertEquals(url, result);
            FileDO file = fileMapper.selectOne(FileDO::getUrl, url);
            assertEquals(name, file.getName());
            assertEquals("application/octet-stream", file.getType());
            assertEquals((long) content.length, file.getSize());
        }
    }

    @Test
    public void testCreateFile_typeNotAllowed_binContent() {
        byte[] elf = buildFirmwareContent();
        System.arraycopy(new byte[]{0x7F, 'E', 'L', 'F', 2, 1, 1}, 0, elf, 0, 7);
        elf[16] = 2; // e_type = ET_EXEC
        byte[] exe = buildFirmwareContent();
        exe[0] = 'M';
        exe[1] = 'Z';
        for (byte[] content : new byte[][]{elf, exe,
                "#!/bin/sh\nrm -rf /tmp/test\n".getBytes(StandardCharsets.UTF_8),
                "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8),
                "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>".getBytes(StandardCharsets.UTF_8),
                ResourceUtil.readBytes("file/erweima.jpg")}) {
            // 呼叫，並斷言異常：.bin 的內容，必須是無法識別為其他型別的二進位制
            assertServiceException(() -> fileService.createFile(content, "韌體.bin", null, "application/octet-stream"),
                    FILE_TYPE_NOT_ALLOWED);
            // 斷言未上傳檔案、未儲存記錄
            verifyNoInteractions(fileConfigService);
            assertEquals(0L, fileMapper.selectCount());
        }
    }

    @Test
    public void testCreateFile_typeNotAllowed_binaryOtherExtension() {
        for (String name : new String[]{"韌體.so", "韌體.dump", "韌體.unknown", "韌體"}) {
            // 準備引數：同樣識別為 application/octet-stream 的其它字尾，不放行
            byte[] content = buildFirmwareContent();

            // 呼叫，並斷言異常
            assertServiceException(() -> fileService.createFile(content, name, null, "application/octet-stream"),
                    FILE_TYPE_NOT_ALLOWED);
            // 斷言未上傳檔案、未儲存記錄
            verifyNoInteractions(fileConfigService);
            assertEquals(0L, fileMapper.selectCount());
        }
    }

    /**
     * 構造韌體內容：類似 ARM Cortex-M 的向量表開頭，包含 0x00 等不可列印位元組，Tika 無法識別
     */
    private static byte[] buildFirmwareContent() {
        byte[] content = new byte[256];
        byte[] header = new byte[]{0x00, 0x50, 0x00, 0x20, (byte) 0xC1, 0x01, 0x00, 0x08,
                (byte) 0xC9, 0x01, 0x00, 0x08, (byte) 0xCB, 0x01, 0x00, 0x08};
        System.arraycopy(header, 0, content, 0, header.length);
        for (int i = header.length; i < content.length; i++) {
            content[i] = (byte) (i * 7);
        }
        return content;
    }

    @Test
    public void testCreateFile_fileIsEmpty() {
        // 準備引數
        byte[] content = new byte[0];

        // 呼叫，並斷言異常
        assertServiceException(() -> fileService.createFile(content, "頭像.jpg", null, null), FILE_IS_EMPTY);
        // 驗證呼叫
        verifyNoInteractions(fileConfigService);
    }

    @Test
    public void testPresignPutUrl_success() {
        for (String extension : new String[]{"jpg", "JPEG", "jfif", "png", "gif", "webp", "bmp", "ico", "tiff",
                "avif", "heic", "heif", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "md",
                "zip", "rar", "mp3", "mp4", "svg", "html", "htm", "xml", "markdown", "eml", "msg", "epub",
                "json", "opus", "ogg", "m4a", "webm", "amr", "wma", "wmv", "flv", "mkv", "bin", "BIN"}) {
            // 準備引數
            String name = "測試檔案." + extension;
            // mock 方法
            FileClient client = mock(FileClient.class);
            when(fileConfigService.getMasterFileClient()).thenReturn(client);
            when(client.getId()).thenReturn(10L);
            when(client.presignPutUrl(anyString())).thenReturn("upload-url");
            when(client.presignGetUrl(anyString(), isNull())).thenReturn("visit-url");

            // 呼叫
            FilePresignedUrlRespVO result = fileService.presignPutUrl(name, "avatar");
            // 斷言
            assertEquals(10L, result.getConfigId());
            assertTrue(result.getPath().endsWith("/" + name));
            assertEquals("upload-url", result.getUploadUrl());
            assertEquals("visit-url", result.getUrl());
        }
    }

    @Test
    public void testPresignPutUrl_typeNotAllowed() {
        // 準備引數
        for (String name : new String[]{"test.php", "test.jsp", "test.js", "test.exe", "test.unknown", "test",
                "test.so", "test.dump", "test.sh", "test.bin.exe"}) {
            // 呼叫，並斷言異常
            assertServiceException(() -> fileService.presignPutUrl(name, null), FILE_TYPE_NOT_ALLOWED);
            // 驗證呼叫
            verifyNoInteractions(fileConfigService);
        }
    }

    @Test
    public void testPresignGetUrlList() {
        // 準備引數
        String first = "https://example.com/docs/a,b.jpg";
        String second = "https://example.com/docs/c.png";
        List<String> urls = List.of(first, second, first);
        // mock 方法
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getMasterFileClient()).thenReturn(client);
        when(client.presignGetUrl(first, 300)).thenReturn("signed-first");
        when(client.presignGetUrl(second, 300)).thenReturn("signed-second");

        // 呼叫
        List<String> result = fileService.presignGetUrlList(urls, 300);
        // 斷言
        assertEquals(List.of("signed-first", "signed-second", "signed-first"), result);
        verify(fileConfigService).getMasterFileClient();
    }

    @Test
    public void testDeleteFile_success() throws Exception {
        // mock 資料
        FileDO dbFile = randomPojo(FileDO.class, o -> o.setConfigId(10L).setPath("tudou.jpg"));
        fileMapper.insert(dbFile);// @Sql: 先插入出一條存在的資料
        // mock Master 檔案客戶端
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getFileClient(eq(10L))).thenReturn(client);
        // 準備引數
        Long id = dbFile.getId();

        // 呼叫
        fileService.deleteFile(id);
        // 驗證資料不存在了
        assertNull(fileMapper.selectById(id));
        // 驗證呼叫
        verify(client).delete(eq("tudou.jpg"));
    }

    @Test
    public void testDeleteFile_notExists() {
        // 準備引數
        Long id = randomLongId();

        // 呼叫, 並斷言異常
        assertServiceException(() -> fileService.deleteFile(id), FILE_NOT_EXISTS);
    }

    @Test
    public void testDeleteFile_pathInvalid() {
        // mock 資料
        FileDO dbFile = randomPojo(FileDO.class, o -> o.setConfigId(10L).setPath("../tudou.jpg"));
        fileMapper.insert(dbFile);

        // 呼叫，並斷言異常
        assertServiceException(() -> fileService.deleteFile(dbFile.getId()), FILE_PATH_INVALID);
        // 斷言：沒有取得儲存客戶端去刪除檔案，記錄仍在
        verify(fileConfigService, never()).getFileClient(any());
        assertNotNull(fileMapper.selectById(dbFile.getId()));
    }

    @Test
    public void testDeleteFileList_success() throws Exception {
        // mock 資料
        FileDO dbFile01 = randomPojo(FileDO.class, o -> o.setConfigId(10L).setPath("tudou.jpg"));
        fileMapper.insert(dbFile01);
        FileDO dbFile02 = randomPojo(FileDO.class, o -> o.setConfigId(10L).setPath("yudao.jpg"));
        fileMapper.insert(dbFile02);
        // 準備引數
        List<Long> ids = Arrays.asList(dbFile01.getId(), dbFile02.getId());
        // mock 方法（檔案客戶端）
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getFileClient(eq(10L))).thenReturn(client);

        // 呼叫
        fileService.deleteFileList(ids);
        // 斷言
        assertNull(fileMapper.selectById(dbFile01.getId()));
        assertNull(fileMapper.selectById(dbFile02.getId()));
        verify(client).delete(eq("tudou.jpg"));
        verify(client).delete(eq("yudao.jpg"));
    }

    @Test
    public void testDeleteFileList_pathInvalid() throws Exception {
        // mock 資料（合法路徑在前，非法路徑在後）
        FileDO dbFile01 = randomPojo(FileDO.class, o -> o.setConfigId(10L).setPath("tudou.jpg"));
        fileMapper.insert(dbFile01);
        FileDO dbFile02 = randomPojo(FileDO.class, o -> o.setConfigId(10L).setPath("../yudao.jpg"));
        fileMapper.insert(dbFile02);
        // 準備引數
        List<Long> ids = Arrays.asList(dbFile01.getId(), dbFile02.getId());
        // mock 方法（檔案客戶端）
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getFileClient(eq(10L))).thenReturn(client);

        // 呼叫，並斷言異常
        assertServiceException(() -> fileService.deleteFileList(ids), FILE_PATH_INVALID);
        // 斷言：沒有刪除任何儲存檔案，記錄仍在
        verify(client, never()).delete(any());
        assertNotNull(fileMapper.selectById(dbFile01.getId()));
        assertNotNull(fileMapper.selectById(dbFile02.getId()));
    }

    @Test
    public void testDeleteFileList_empty() {
        // 呼叫
        fileService.deleteFileList(Collections.emptyList());
        // 斷言
        verify(fileConfigService, never()).getFileClient(any());
    }

    @Test
    public void testGetFileContent() throws Exception {
        // 準備引數
        Long configId = 10L;
        String path = "tudou.jpg";
        // mock 方法
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getFileClient(eq(10L))).thenReturn(client);
        byte[] content = new byte[]{};
        when(client.getContent(eq("tudou.jpg"))).thenReturn(content);

        // 呼叫
        byte[] result = fileService.getFileContent(configId, path);
        // 斷言
        assertSame(result, content);
    }

    @Test
    public void testGetFileContent_pathInvalid() {
        // 準備引數
        Long configId = 10L;
        String path = "../tudou.jpg";

        // 呼叫，並斷言異常
        assertServiceException(() -> fileService.getFileContent(configId, path), FILE_PATH_INVALID);
    }

    @Test
    public void testGetFileByConfigIdAndPath() {
        // mock 資料
        FileDO dbFile = randomPojo(FileDO.class, o -> o.setConfigId(10L).setPath("avatar/中文 100%+檔案.jpg"));
        fileMapper.insert(dbFile);
        FileDO latestFile = ObjectUtils.cloneIgnoreId(dbFile, o -> o.setName("最新檔名.jpg"));
        fileMapper.insert(latestFile);
        fileMapper.insert(ObjectUtils.cloneIgnoreId(dbFile, o -> o.setPath("avatar/other.jpg")));
        fileMapper.insert(ObjectUtils.cloneIgnoreId(dbFile, o -> o.setConfigId(20L)));

        // 呼叫
        FileDO result = fileService.getFileByConfigIdAndPath(10L, "avatar/中文 100%+檔案.jpg");

        // 斷言
        AssertUtils.assertPojoEquals(latestFile, result);
    }

    @Test
    public void testCreateFileByPresignedPath_success() {
        // 準備引數
        FileCreateReqVO reqVO = randomPojo(FileCreateReqVO.class, o -> {
            o.setPath("avatar/test.jpg");
            o.setName("test.jpg");
            o.setUrl("https://www.iocoder.cn/test.jpg?token=123");
        });

        // 呼叫
        Long fileId = fileService.createFile(reqVO);

        // 斷言
        FileDO file = fileMapper.selectById(fileId);
        assertEquals("avatar/test.jpg", file.getPath());
        assertEquals("test.jpg", file.getName());
        assertEquals("https://www.iocoder.cn/test.jpg", file.getUrl());
        assertEquals("image/jpeg", file.getType());
    }

    @Test
    public void testCreateFileByPresignedPath_typeNotAllowed() {
        for (String[] file : new String[][]{{"test.js", "avatar/test.js"}, {"test.jpg", "avatar/test.html"},
                {"test.html", "avatar/test.jpg"}, {"test.jpg", "avatar/test.png"}}) {
            // 準備引數
            String name = file[0];
            String path = file[1];
            FileCreateReqVO reqVO = randomPojo(FileCreateReqVO.class, o -> {
                o.setName(name);
                o.setPath(path);
                o.setType("image/jpeg");
            });

            // 呼叫，並斷言異常
            assertServiceException(() -> fileService.createFile(reqVO), FILE_TYPE_NOT_ALLOWED);
            // 斷言未儲存記錄
            assertEquals(0L, fileMapper.selectCount());
        }
    }

    @Test
    public void testCreateFileByPresignedPath_success_bin() {
        // 準備引數：IoT OTA 韌體，字尾大小寫不敏感
        FileCreateReqVO reqVO = randomPojo(FileCreateReqVO.class, o -> {
            o.setPath("iot/ota/firmware.bin");
            o.setName("FIRMWARE.BIN");
            o.setUrl("https://www.iocoder.cn/iot/ota/firmware.bin");
            o.setType("text/html"); // 不信任客戶端傳入的 type
        });

        // 呼叫
        Long fileId = fileService.createFile(reqVO);

        // 斷言
        FileDO file = fileMapper.selectById(fileId);
        assertEquals("iot/ota/firmware.bin", file.getPath());
        assertEquals("FIRMWARE.BIN", file.getName());
        assertEquals("application/octet-stream", file.getType());
    }

    @Test
    public void testCreateFileByPresignedPath_typeNotAllowed_bin() {
        for (String[] file : new String[][]{{"firmware.bin", "iot/firmware.exe"}, {"firmware.bin", "iot/firmware.so"},
                {"firmware.so", "iot/firmware.so"}, {"firmware.exe", "iot/firmware.bin"},
                {"firmware.bin", "iot/firmware.html"}, {"firmware", "iot/firmware.bin"}}) {
            // 準備引數
            String name = file[0];
            String path = file[1];
            FileCreateReqVO reqVO = randomPojo(FileCreateReqVO.class, o -> {
                o.setName(name);
                o.setPath(path);
                o.setType("application/octet-stream");
            });

            // 呼叫，並斷言異常
            assertServiceException(() -> fileService.createFile(reqVO), FILE_TYPE_NOT_ALLOWED);
            // 斷言未儲存記錄
            assertEquals(0L, fileMapper.selectCount());
        }
    }

    @Test
    public void testCreateFileByPresignedPath_nameInvalid() {
        // 準備引數
        FileCreateReqVO reqVO = randomPojo(FileCreateReqVO.class, o -> {
            o.setPath("avatar/test.jpg");
            o.setName("../test.jpg");
        });

        // 呼叫，並斷言異常
        assertServiceException(() -> fileService.createFile(reqVO), FILE_PATH_INVALID);
    }

    @Test
    public void testCreateFileByPresignedPath_pathInvalid() {
        // 準備引數
        FileCreateReqVO reqVO = randomPojo(FileCreateReqVO.class, o -> {
            o.setPath("../test.jpg");
            o.setName("test.jpg");
        });

        // 呼叫，並斷言異常
        assertServiceException(() -> fileService.createFile(reqVO), FILE_PATH_INVALID);
    }

    @Test
    public void testGenerateUploadPath_AllEnabled() {
        // 準備引數
        String name = "test.jpg";
        String directory = "avatar";
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = true;

        // 呼叫
        String path = fileService.generateUploadPath(name, directory);

        // 斷言
        // 格式為：avatar/yyyyMMdd/{時間戳+隨機數}/test.jpg
        assertTrue(path.startsWith(directory + "/"));
        // 包含日期格式：8 位數字，如 20240517
        assertTrue(path.matches(directory + "/\\d{8}/\\d+/test\\.jpg"));
    }

    @Test
    public void testGenerateUploadPath_PrefixEnabled_SuffixDisabled() {
        // 準備引數
        String name = "test.jpg";
        String directory = "avatar";
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = false;

        // 呼叫
        String path = fileService.generateUploadPath(name, directory);

        // 斷言
        // 格式為：avatar/yyyyMMdd/test.jpg
        assertTrue(path.startsWith(directory + "/"));
        // 包含日期格式：8 位數字，如 20240517
        assertTrue(path.matches(directory + "/\\d{8}/test\\.jpg"));
    }

    @Test
    public void testGenerateUploadPath_PrefixDisabled_SuffixEnabled() {
        // 準備引數
        String name = "test.jpg";
        String directory = "avatar";
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = false;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = true;

        // 呼叫
        String path = fileService.generateUploadPath(name, directory);

        // 斷言
        // 格式為：avatar/{時間戳+隨機數}/test.jpg
        assertTrue(path.startsWith(directory + "/"));
        assertTrue(path.matches(directory + "/\\d+/test\\.jpg"));
    }

    @Test
    public void testGenerateUploadPath_AllDisabled() {
        // 準備引數
        String name = "test.jpg";
        String directory = "avatar";
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = false;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = false;

        // 呼叫
        String path = fileService.generateUploadPath(name, directory);

        // 斷言
        // 格式為：avatar/test.jpg
        assertEquals(directory + "/" + name, path);
    }

    @Test
    public void testGenerateUploadPath_NoExtension() {
        // 準備引數
        String name = "test";
        String directory = "avatar";
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = true;

        // 呼叫
        String path = fileService.generateUploadPath(name, directory);

        // 斷言
        // 格式為：avatar/yyyyMMdd/{時間戳+隨機數}/test
        assertTrue(path.startsWith(directory + "/"));
        assertTrue(path.matches(directory + "/\\d{8}/\\d+/test"));
    }

    @Test
    public void testGenerateUploadPath_DirectoryNull() {
        // 準備引數
        String name = "test.jpg";
        String directory = null;
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = true;

        // 呼叫
        String path = fileService.generateUploadPath(name, directory);

        // 斷言
        // 格式為：yyyyMMdd/{時間戳+隨機數}/test.jpg
        assertTrue(path.matches("\\d{8}/\\d+/test\\.jpg"));
    }

    @Test
    public void testGenerateUploadPath_SuffixAsName_AllEnabled() {
        // 準備引數
        String name = "test.jpg";
        String directory = "avatar";
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_AS_DIRECTORY = false;

        // 呼叫
        String path = fileService.generateUploadPath(name, directory);

        // 斷言
        // 格式為：avatar/yyyyMMdd/test_{時間戳+隨機數}.jpg
        assertTrue(path.matches(directory + "/\\d{8}/test_\\d+\\.jpg"));
    }

    @Test
    public void testGenerateUploadPath_SuffixAsName_PrefixDisabled() {
        // 準備引數
        String name = "test.jpg";
        String directory = "avatar";
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = false;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_AS_DIRECTORY = false;

        // 呼叫
        String path = fileService.generateUploadPath(name, directory);

        // 斷言
        // 格式為：avatar/test_{時間戳+隨機數}.jpg
        assertTrue(path.matches(directory + "/test_\\d+\\.jpg"));
    }

    @Test
    public void testGenerateUploadPath_SuffixAsName_NoExtension() {
        // 準備引數
        String name = "test";
        String directory = "avatar";
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_AS_DIRECTORY = false;

        // 呼叫
        String path = fileService.generateUploadPath(name, directory);

        // 斷言
        // 格式為：avatar/yyyyMMdd/test_{時間戳+隨機數}
        assertTrue(path.matches(directory + "/\\d{8}/test_\\d+"));
    }

    @Test
    public void testGenerateUploadPath_FileNameInvalid() {
        // 準備引數
        String name = "../test.jpg";
        String directory = "avatar";
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = false;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = false;

        // 呼叫，並斷言異常
        assertServiceException(() -> fileService.generateUploadPath(name, directory), FILE_PATH_INVALID);
    }

    @Test
    public void testGenerateUploadPath_DirectoryInvalid() {
        // 準備引數
        String name = "test.jpg";
        String directory = "../avatar";

        // 呼叫，並斷言異常
        assertServiceException(() -> fileService.generateUploadPath(name, directory), FILE_PATH_INVALID);
    }

    @Test
    public void testGenerateUploadPath_DirectoryEmpty() {
        // 準備引數
        String name = "test.jpg";
        String directory = "";
        FileServiceImpl.PATH_PREFIX_DATE_ENABLE = true;
        FileServiceImpl.PATH_SUFFIX_TIMESTAMP_ENABLE = true;

        // 呼叫
        String path = fileService.generateUploadPath(name, directory);

        // 斷言
        // 格式為：yyyyMMdd/{時間戳+隨機數}/test.jpg
        assertTrue(path.matches("\\d{8}/\\d+/test\\.jpg"));
    }

    @Test
    public void testCreateFileStream_success() throws Exception {
        // 準備引數：圖片後追加 3MB 內容，模擬大檔案；記錄源流已被讀取的位元組數
        byte[] image = ResourceUtil.readBytes("file/erweima.jpg");
        byte[] content = Arrays.copyOf(image, image.length + 3 * 1024 * 1024);
        AtomicLong readCount = new AtomicLong();
        InputStream source = new FilterInputStream(new ByteArrayInputStream(content)) {

            @Override
            public int read() throws IOException {
                int b = super.read();
                readCount.addAndGet(b < 0 ? 0 : 1);
                return b;
            }

            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                int n = super.read(b, off, len);
                readCount.addAndGet(Math.max(n, 0));
                return n;
            }

        };
        // mock Master 檔案客戶端：上傳時驗證此前只讀取了頭部，並讀取上傳的完整內容
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getMasterFileClient()).thenReturn(client);
        when(client.getId()).thenReturn(10L);
        AtomicLong readBeforeUpload = new AtomicLong();
        AtomicReference<byte[]> uploaded = new AtomicReference<>();
        when(client.upload(any(InputStream.class), eq((long) content.length),
                argThat(path -> path.matches("\\d{8}/\\d+/大檔案\\.jpg")), eq("image/jpeg"))).thenAnswer(invocation -> {
            readBeforeUpload.set(readCount.get());
            uploaded.set(invocation.<InputStream>getArgument(0).readAllBytes());
            return "https://www.iocoder.cn/大檔案.jpg";
        });

        // 呼叫
        String url = fileService.createFile(source, content.length, "大檔案.jpg", null, "text/plain");

        // 斷言：上傳前只讀取了有限的頭部，上傳內容完整且頭部未丟失；不走位元組陣列上傳
        assertEquals("https://www.iocoder.cn/大檔案.jpg", url);
        assertTrue(readBeforeUpload.get() < content.length / 2, "上傳前不應整體讀取檔案：" + readBeforeUpload.get());
        assertArrayEquals(content, uploaded.get());
        verify(client, never()).upload(any(byte[].class), anyString(), anyString());
        // 驗證資料：型別以實際內容為準，不信任傳入的 type
        FileDO file = fileMapper.selectOne(FileDO::getUrl, url);
        assertEquals(10L, file.getConfigId());
        assertEquals("image/jpeg", file.getType());
        assertEquals(content.length, file.getSize());
    }

    @Test
    public void testCreateFileStream_nameEmpty() throws Exception {
        // 準備引數
        byte[] content = ResourceUtil.readBytes("file/erweima.jpg");
        // mock Master 檔案客戶端
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getMasterFileClient()).thenReturn(client);
        when(client.getId()).thenReturn(10L);
        AtomicReference<byte[]> uploaded = new AtomicReference<>();
        when(client.upload(any(InputStream.class), eq((long) content.length), argThat(path -> path.matches(
                "\\d{8}/\\d+/6318848e882d8a7e7e82789d87608f684ee52d41966bfc8cad3ce15aad2b970e\\.jpg")),
                eq("image/jpeg"))).thenAnswer(invocation -> {
            uploaded.set(invocation.<InputStream>getArgument(0).readAllBytes());
            return "https://www.iocoder.cn/sha256.jpg";
        });

        // 呼叫：與位元組陣列入口一致，name 為空時按內容摘要命名
        String url = fileService.createFile(new ByteArrayInputStream(content), content.length, null, null, null);

        // 斷言
        assertEquals("https://www.iocoder.cn/sha256.jpg", url);
        assertArrayEquals(content, uploaded.get());
        assertEquals(content.length, fileMapper.selectOne(FileDO::getUrl, url).getSize());
    }

    @Test
    public void testCreateFileStream_typeNotAllowed_fakeImage() {
        for (String text : new String[]{"<html><script>alert(1)</script></html>", "普通文字"}) {
            // 準備引數：字尾和傳入型別都是圖片，實際內容不是
            byte[] content = text.getBytes(StandardCharsets.UTF_8);

            // 呼叫，並斷言異常
            assertServiceException(() -> fileService.createFile(new ByteArrayInputStream(content), content.length,
                    "頭像.jpg", null, "image/jpeg"), FILE_TYPE_NOT_ALLOWED);
            // 斷言未上傳檔案、未儲存記錄
            verifyNoInteractions(fileConfigService);
            assertEquals(0L, fileMapper.selectCount());
        }
    }

    @Test
    public void testCreateFileStream_fileIsEmpty() {
        // 呼叫，並斷言異常：宣告大小為 0，或宣告大小與實際內容不符且內容為空
        assertServiceException(() -> fileService.createFile(new ByteArrayInputStream(new byte[0]), 0,
                "頭像.jpg", null, null), FILE_IS_EMPTY);
        assertServiceException(() -> fileService.createFile(new ByteArrayInputStream(new byte[0]), 10,
                "頭像.jpg", null, null), FILE_IS_EMPTY);
        // 驗證呼叫
        verifyNoInteractions(fileConfigService);
    }

    @Test
    public void testCreateFileStream_uploadFailed() throws Exception {
        // 準備引數
        byte[] content = ResourceUtil.readBytes("file/erweima.jpg");
        // mock 上傳失敗
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getMasterFileClient()).thenReturn(client);
        when(client.upload(any(InputStream.class), anyLong(), anyString(), anyString()))
                .thenThrow(new IOException("upload failed"));

        // 呼叫，並斷言異常
        assertThrows(IOException.class, () -> fileService.createFile(new ByteArrayInputStream(content),
                content.length, "test.jpg", null, null));
        // 斷言未儲存記錄
        assertEquals(0L, fileMapper.selectCount());
    }

    @Test
    public void testGetFileStream() throws Exception {
        // mock 方法
        FileClient client = mock(FileClient.class);
        when(fileConfigService.getFileClient(eq(10L))).thenReturn(client);
        InputStream content = new ByteArrayInputStream(new byte[]{1});
        when(client.getStream(eq("tudou.jpg"))).thenReturn(content);

        // 呼叫，並斷言：直接返回客戶端的檔案流，不讀取整個內容
        assertSame(content, fileService.getFileStream(10L, "tudou.jpg"));
        verify(client, never()).getContent(anyString());
        // 路徑不合法
        assertServiceException(() -> fileService.getFileStream(10L, "../tudou.jpg"), FILE_PATH_INVALID);
    }

}
